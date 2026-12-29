package com.example

import com.example.data.db.CategoryEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import com.example.domain.AnalyticsEngine
import com.example.domain.CurrencyFormatter
import com.example.domain.DuplicateMatcher
import com.example.domain.MatchOutcome
import com.example.domain.SmsParser
import com.example.domain.TransactionClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseEngineUnitTest {

    @Test
    fun currencyFormatterUsesIndianGrouping() {
        assertEquals("₹1,24,500.00", CurrencyFormatter.format(124500_00L))
        assertEquals("₹999.50", CurrencyFormatter.format(999_50L))
        assertEquals(1499_00L, CurrencyFormatter.parseRupeesToMinorUnits("1,499"))
        assertEquals(1250_75L, CurrencyFormatter.parseRupeesToMinorUnits("₹1250.75"))
    }

    @Test
    fun smsParserRejectsOtpPromosStatementsAndDeclines() {
        assertNull(SmsParser.parse("1", "VK-HDFCBK", "Your OTP for Rs. 1,499 txn is 482910. Do not share.", 1000L))
        assertNull(SmsParser.parse("2", "VM-SHOP", "Flash offer! Flat 50% discount, save up to Rs. 2,000 today.", 2000L))
        assertNull(SmsParser.parse("3", "VK-ICICIB", "Statement generated for your ICICI Credit Card XX9012. Total amount due Rs 18,450.00 due date is 12-Jan.", 3000L))
        assertNull(SmsParser.parse("4", "AD-HDFCBK", "Transaction declined for Rs 2,500 on HDFC Card XX4821 due to insufficient funds.", 4000L))
    }

    @Test
    fun smsParserDistinguishesCreditCardSpendFromBillPayment() {
        val spend = SmsParser.parse(
            "cc1", "VK-HDFCBK",
            "Spent Rs.1,299.00 on HDFC Bank Card x4821 at AMAZON on 29-12-26. Avl Limit: Rs 84,200.",
            1_700_000_000_000L
        )
        assertNotNull(spend)
        assertEquals(TransactionType.EXPENSE, spend!!.transactionType)
        assertEquals(AccountType.CREDIT_CARD, spend.accountType)
        assertEquals(PaymentMethod.CREDIT_CARD, spend.paymentMethod)
        assertEquals("cat_shopping", spend.suggestedCategoryId)
        assertEquals("Amazon", spend.merchantDisplayName)

        val billPay = SmsParser.parse(
            "cc2", "VK-ICICIB",
            "Payment of Rs.15,000.00 received towards your ICICI Credit Card XX9012 via UPI Ref 712345678901.",
            1_700_000_100_000L
        )
        assertNotNull(billPay)
        assertEquals(TransactionType.CARD_BILL_PAYMENT, billPay!!.transactionType)
        assertEquals(AccountType.CREDIT_CARD, billPay.accountType)
        assertNull(billPay.suggestedCategoryId)

        val credPay = SmsParser.parse(
            "cc3", "VK-HDFCBK",
            "Rs.8,500.00 debited from A/c XX4821 towards CRED credit card bill payment Ref 881234567890.",
            1_700_000_200_000L
        )
        assertNotNull(credPay)
        assertEquals(TransactionType.CARD_BILL_PAYMENT, credPay!!.transactionType)
        assertEquals(AccountType.SAVINGS_ACCOUNT, credPay.accountType)
        assertNull(credPay.suggestedCategoryId)
    }

    @Test
    fun smsParserDetectsSelfTransferUpiAndAtmWithdrawal() {
        val selfTrf = SmsParser.parse(
            "st1", "VK-HDFCBK",
            "Rs.12,000.00 transferred from A/c XX4821 to your A/c XX9012 via IMPS Ref 998877665544.",
            1_700_000_000_000L
        )
        assertNotNull(selfTrf)
        assertEquals(TransactionType.SELF_TRANSFER, selfTrf!!.transactionType)
        assertNull(selfTrf.suggestedCategoryId)
        assertEquals(AccountType.SAVINGS_ACCOUNT, selfTrf.accountType)

        val upi = SmsParser.parse(
            "u1", "VK-HDFCBK",
            "Rs.640.00 debited from A/c XX4821 on 29-12-26 to SWIGGY via UPI Ref No 612345678901.",
            1_700_000_000_000L
        )
        assertNotNull(upi)
        assertEquals(640_00L, upi!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, upi.transactionType)
        assertEquals(AccountType.SAVINGS_ACCOUNT, upi.accountType)
        assertEquals(PaymentMethod.UPI, upi.paymentMethod)
        assertEquals(PurchaseChannel.ONLINE, upi.purchaseChannel)
        assertEquals("cat_food", upi.suggestedCategoryId)

        val atm = SmsParser.parse(
            "a1", "AD-HDFCBK",
            "Rs 2,000 withdrawn at ATM from A/c XX4821. Avl bal Rs 15,000.",
            1_700_000_000_000L
        )
        assertNotNull(atm)
        assertEquals(TransactionType.CASH_WITHDRAWAL, atm!!.transactionType)
        assertEquals(PurchaseChannel.CASH, atm.purchaseChannel)
        assertNull(atm.suggestedCategoryId)

        val sip = SmsParser.parse(
            "i1", "VK-HDFCBK",
            "Rs.5,000.00 debited from A/c XX4821 for Zerodha Coin Mutual Fund SIP Ref 554433221100.",
            1_700_000_000_000L
        )
        assertNotNull(sip)
        assertEquals(TransactionType.INVESTMENT, sip!!.transactionType)
    }

    @Test
    fun crossAccountSelfTransferPairingRequiresDifferentAccounts() {
        val now = 1_700_000_000_000L
        val debit = TransactionEntity(
            id = "d1",
            amountMinorUnits = 10000_00L,
            transactionType = TransactionType.TRANSFER.name,
            accountType = AccountType.SAVINGS_ACCOUNT.name,
            accountLabel = "HDFC ••4821",
            transactionAt = now,
            detectedAt = now
        )
        val creditOther = TransactionEntity(
            id = "c1",
            amountMinorUnits = 10000_00L,
            transactionType = TransactionType.INCOME.name,
            accountType = AccountType.SAVINGS_ACCOUNT.name,
            accountLabel = "ICICI ••3344",
            transactionAt = now + 45_000L,
            detectedAt = now + 45_000L
        )
        val creditSame = creditOther.copy(id = "c2", accountLabel = "HDFC ••4821")

        assertTrue(TransactionClassifier.isSelfTransferPair(debit, creditOther, emptySet(), emptySet()))
        assertFalse(TransactionClassifier.isSelfTransferPair(debit, creditSame, emptySet(), emptySet()))
    }

    @Test
    fun duplicateMatcherDoesNotAutoMergeOnAmountOnly() {
        val now = 1_700_000_000_000L
        val existing = listOf(
            TransactionEntity(
                id = "t1",
                amountMinorUnits = 500_00L,
                transactionType = TransactionType.EXPENSE.name,
                merchantDisplayName = "Cafe A",
                transactionAt = now,
                detectedAt = now
            )
        )
        val noMatch = DuplicateMatcher.findBestMatch(
            amountMinorUnits = 500_00L,
            currencyCode = "INR",
            transactionAt = now + 36L * 3_600_000L,
            merchantName = "Bookshop Z",
            referenceNumber = "",
            accountLabel = "",
            existingTransactions = existing,
            existingReferences = emptyMap()
        )
        assertEquals(MatchOutcome.NO_MATCH, noMatch.outcome)

        val exact = DuplicateMatcher.findBestMatch(
            amountMinorUnits = 500_00L,
            currencyCode = "INR",
            transactionAt = now + 5 * 60_000L,
            merchantName = "CAFE A INDIA",
            referenceNumber = "UPI123456",
            accountLabel = "",
            existingTransactions = existing,
            existingReferences = mapOf("t1" to setOf("UPI123456"))
        )
        assertEquals(MatchOutcome.EXACT_MATCH, exact.outcome)
    }

    @Test
    fun analyticsRulesExcludeSelfTransfersCardBillsInvestmentsAndHonorSplits() {
        val now = System.currentTimeMillis()
        val range = AnalyticsEngine.computePeriodRange(PeriodFilter.THIS_MONTH, nowMillis = now)
        val cats = listOf(
            CategoryEntity("c_groc", "Groceries"),
            CategoryEntity("c_house", "Household"),
            CategoryEntity("c_inc", "Income")
        )
        val txns = listOf(
            TransactionEntity("inc1", 50000_00L, transactionType = TransactionType.INCOME.name, categoryId = "c_inc", transactionAt = now, detectedAt = now),
            TransactionEntity("exp1", 2000_00L, transactionType = TransactionType.EXPENSE.name, categoryId = "c_groc", transactionAt = now, detectedAt = now),
            TransactionEntity("ref1", 500_00L, transactionType = TransactionType.REFUND.name, categoryId = "c_groc", transactionAt = now, detectedAt = now),
            TransactionEntity("st1", 10000_00L, transactionType = TransactionType.SELF_TRANSFER.name, categoryId = null, transactionAt = now, detectedAt = now),
            TransactionEntity("ccbill1", 8500_00L, transactionType = TransactionType.CARD_BILL_PAYMENT.name, categoryId = null, transactionAt = now, detectedAt = now),
            TransactionEntity("inv1", 5000_00L, transactionType = TransactionType.INVESTMENT.name, transactionAt = now, detectedAt = now),
            TransactionEntity("atm1", 3000_00L, transactionType = TransactionType.CASH_WITHDRAWAL.name, categoryId = null, transactionAt = now, detectedAt = now)
        )
        val splits = listOf(
            SplitAllocationEntity("s1", "exp1", "c_groc", null, 1500_00L),
            SplitAllocationEntity("s2", "exp1", "c_house", null, 500_00L)
        )

        val result = AnalyticsEngine.analyze(txns, cats, splits, range)
        assertEquals(2000_00L, result.grossExpenseMinor)
        assertEquals(500_00L, result.refundsMinor)
        assertEquals(1500_00L, result.netExpenseMinor)
        assertEquals(50000_00L, result.incomeMinor)
        assertEquals(48500_00L, result.netCashFlowMinor)
        assertEquals(10000_00L, result.selfTransfersMinor)
        assertEquals(8500_00L, result.cardBillPaymentsMinor)
        assertEquals(5000_00L, result.investmentsMinor)
        assertEquals(3000_00L, result.cashWithdrawalsMinor)

        val grocTotal = result.categoryBreakdown.first { it.categoryId == "c_groc" }.amountMinorUnits
        val houseTotal = result.categoryBreakdown.first { it.categoryId == "c_house" }.amountMinorUnits
        assertEquals(1500_00L, grocTotal)
        assertEquals(500_00L, houseTotal)
        assertTrue(result.categoryBreakdown.sumOf { it.amountMinorUnits } == result.grossExpenseMinor)
    }
}

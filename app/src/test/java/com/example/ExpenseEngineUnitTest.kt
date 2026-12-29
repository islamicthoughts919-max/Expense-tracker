package com.example

import com.example.data.db.CategoryEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import com.example.domain.AnalyticsEngine
import com.example.domain.CurrencyFormatter
import com.example.domain.DuplicateMatcher
import com.example.domain.MatchOutcome
import com.example.domain.SmsParser
import org.junit.Assert.assertEquals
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
    fun smsParserRejectsOtpAndPromos() {
        val otp = SmsParser.parse("1", "VK-HDFCBK", "Your OTP for Rs. 1,499 txn is 482910. Do not share.", 1000L)
        assertNull(otp)

        val promo = SmsParser.parse("2", "VM-SHOP", "Flash offer! Flat 50% discount, save up to Rs. 2,000 today.", 2000L)
        assertNull(promo)
    }

    @Test
    fun smsParserDetectsUpiExpenseAndAtmWithdrawal() {
        val upi = SmsParser.parse(
            "3", "VK-HDFCBK",
            "Rs.640.00 debited from A/c XX4821 on 29-12-26 to SWIGGY via UPI Ref No 612345678901.",
            1_700_000_000_000L
        )
        assertNotNull(upi)
        assertEquals(640_00L, upi!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, upi.transactionType)
        assertEquals(PaymentMethod.UPI, upi.paymentMethod)
        assertEquals(PurchaseChannel.ONLINE, upi.purchaseChannel)

        val atm = SmsParser.parse(
            "4", "AD-HDFCBK",
            "Rs 2,000 withdrawn at ATM from A/c XX4821. Avl bal Rs 15,000.",
            1_700_000_000_000L
        )
        assertNotNull(atm)
        assertEquals(TransactionType.CASH_WITHDRAWAL, atm!!.transactionType)
        assertEquals(PurchaseChannel.CASH, atm.purchaseChannel)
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
        // Different merchant, 36 hours later, no ref -> must NOT match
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

        // Exact reference match -> EXACT_MATCH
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
    fun analyticsRulesExcludeTransfersAtmAndHonorSplits() {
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
            TransactionEntity("trf1", 10000_00L, transactionType = TransactionType.TRANSFER.name, transactionAt = now, detectedAt = now),
            TransactionEntity("atm1", 3000_00L, transactionType = TransactionType.CASH_WITHDRAWAL.name, transactionAt = now, detectedAt = now)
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
        assertEquals(10000_00L, result.transfersMinor)
        assertEquals(3000_00L, result.cashWithdrawalsMinor)

        val grocTotal = result.categoryBreakdown.first { it.categoryId == "c_groc" }.amountMinorUnits
        val houseTotal = result.categoryBreakdown.first { it.categoryId == "c_house" }.amountMinorUnits
        assertEquals(1500_00L, grocTotal)
        assertEquals(500_00L, houseTotal)
        assertTrue(result.categoryBreakdown.sumOf { it.amountMinorUnits } == result.grossExpenseMinor)
    }
}

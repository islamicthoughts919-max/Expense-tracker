package com.example

import com.example.data.db.CategoryEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import com.example.data.model.BillKind
import com.example.domain.AccountSummaryEngine
import com.example.domain.AnalyticsEngine
import com.example.domain.BillSmsDetector
import com.example.domain.CurrencyFormatter
import com.example.domain.DuplicateMatcher
import com.example.domain.MatchOutcome
import com.example.domain.SimilarTransactionMatcher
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

    @Test
    fun smsParserRecognizesIndiaAndHyderabadKeywordsClearly() {
        val now = 1_700_000_000_000L
        val chickenUpi = SmsParser.parse(
            "hy1", "VK-HDFCBK",
            "Rs.380.00 debited from A/c XX4821 to srisaichicken@ybl via UPI Ref 111122223333.",
            now
        )
        assertNotNull(chickenUpi)
        assertEquals("cat_groceries", chickenUpi!!.suggestedCategoryId)
        assertEquals("sub_meat", chickenUpi.suggestedSubcategoryId)
        assertNull(chickenUpi.reviewReason)

        val pharmaUpi = SmsParser.parse(
            "hy2", "VK-ICICIB",
            "Rs.620.00 debited from A/c XX9012 to balajipharma@paytm via UPI Ref 222233334444.",
            now
        )
        assertNotNull(pharmaUpi)
        assertEquals("cat_health", pharmaUpi!!.suggestedCategoryId)
        assertEquals("sub_pharmacy", pharmaUpi.suggestedSubcategoryId)
        assertNull(pharmaUpi.reviewReason)

        val hospital = SmsParser.parse(
            "hy3", "VK-HDFCBK",
            "Spent Rs.1,500.00 on HDFC Bank Card x4821 at YASHODA HOSPITAL on 29-12-26.",
            now
        )
        assertNotNull(hospital)
        assertEquals("cat_health", hospital!!.suggestedCategoryId)
        assertEquals("sub_hospital", hospital.suggestedSubcategoryId)

        val diagnostics = SmsParser.parse(
            "hy4", "VK-HDFCBK",
            "Rs.950.00 debited from A/c XX4821 to VIJAYA DIAGNOSTIC via UPI Ref 333344445555.",
            now
        )
        assertNotNull(diagnostics)
        assertEquals("cat_health", diagnostics!!.suggestedCategoryId)
        assertEquals("sub_diagnostics", diagnostics.suggestedSubcategoryId)

        val supermarket = SmsParser.parse(
            "hy5", "VK-HDFCBK",
            "Spent Rs.2,400.00 on HDFC Bank Card x4821 at RATNADEEP SUPERMARKET on 29-12-26.",
            now
        )
        assertNotNull(supermarket)
        assertEquals("cat_groceries", supermarket!!.suggestedCategoryId)
        assertEquals("sub_supermarket", supermarket.suggestedSubcategoryId)

        val electricity = SmsParser.parse(
            "hy6", "VK-HDFCBK",
            "Rs.1,840.00 debited from A/c XX4821 towards TSSPDCL electricity bill via UPI Ref 444455556666.",
            now
        )
        assertNotNull(electricity)
        assertEquals("cat_bills", electricity!!.suggestedCategoryId)

        val digitalGold = SmsParser.parse(
            "hy7", "VK-HDFCBK",
            "Rs.100.00 debited from A/c XX4821 to JAR APP via UPI Ref 555566667777.",
            now
        )
        assertNotNull(digitalGold)
        assertEquals(TransactionType.INVESTMENT, digitalGold!!.transactionType)
        assertEquals("cat_gold", digitalGold.suggestedCategoryId)
        assertEquals("sub_gold_jewellery", digitalGold.suggestedSubcategoryId)
    }

    @Test
    fun unclearDebitsWaitForUserInputInsteadOfMiscAndShortTokensDoNotFalsePositive() {
        val now = 1_700_000_000_000L
        val unclear = SmsParser.parse(
            "unk1", "VK-HDFCBK",
            "Rs.450.00 debited from A/c XX4821 to RAMESH TRADERS via UPI Ref 666677778888.",
            now
        )
        assertNotNull(unclear)
        assertEquals(TransactionType.EXPENSE, unclear!!.transactionType)
        assertNull(unclear.suggestedCategoryId)
        assertNotNull(unclear.reviewReason)

        val serviceMsg = SmsParser.parse(
            "wb1", "VK-HDFCBK",
            "Rs.700.00 debited from A/c XX4821 to GENERAL SERVICE ADDRESS ACTIVITY UPGRADE via UPI Ref 777788889999.",
            now
        )
        assertNotNull(serviceMsg)
        assertNull(serviceMsg!!.suggestedCategoryId)
        assertNotNull(serviceMsg.reviewReason)
    }

    @Test
    fun similarTransactionMatcherFindsDailyGoldAndExcludesAlreadyCategorized() {
        val now = 1_700_000_000_000L
        val target = TransactionEntity(
            id = "g1",
            amountMinorUnits = 100_00L,
            transactionType = TransactionType.EXPENSE.name,
            merchantDisplayName = "Jar Gold Saving",
            description = "jar@ybl",
            categoryId = null,
            transactionAt = now,
            detectedAt = now
        )
        val sameMerchantSimilarAmt = TransactionEntity(
            id = "g2",
            amountMinorUnits = 100_00L,
            transactionType = TransactionType.EXPENSE.name,
            merchantDisplayName = "Jar Gold Saving",
            description = "jar@ybl",
            categoryId = null,
            transactionAt = now - 86_400_000L,
            detectedAt = now - 86_400_000L
        )
        val sharedKeywordCloseAmt = TransactionEntity(
            id = "g3",
            amountMinorUnits = 120_00L,
            transactionType = TransactionType.EXPENSE.name,
            merchantDisplayName = "Jar Daily Gold",
            description = "jargold@okaxis",
            categoryId = null,
            transactionAt = now - 2 * 86_400_000L,
            detectedAt = now - 2 * 86_400_000L
        )
        val alreadyUpdated = TransactionEntity(
            id = "g4",
            amountMinorUnits = 100_00L,
            transactionType = TransactionType.INVESTMENT.name,
            merchantDisplayName = "Jar Gold Saving",
            description = "jar@ybl",
            categoryId = "cat_gold",
            subcategoryId = "sub_gold_jewellery",
            transactionAt = now - 3 * 86_400_000L,
            detectedAt = now - 3 * 86_400_000L
        )
        val unrelated = TransactionEntity(
            id = "u1",
            amountMinorUnits = 640_00L,
            transactionType = TransactionType.EXPENSE.name,
            merchantDisplayName = "Swiggy",
            description = "swiggy@ybl",
            categoryId = "cat_food",
            transactionAt = now - 4 * 86_400_000L,
            detectedAt = now - 4 * 86_400_000L
        )

        val matches = SimilarTransactionMatcher.findSimilar(
            target = target,
            allTransactions = listOf(target, sameMerchantSimilarAmt, sharedKeywordCloseAmt, alreadyUpdated, unrelated),
            newType = TransactionType.INVESTMENT.name,
            newCategoryId = "cat_gold",
            newSubcategoryId = "sub_gold_jewellery"
        )
        val matchIds = matches.map { it.transaction.id }
        assertTrue(matchIds.contains("g2"))
        assertTrue(matchIds.contains("g3"))
        assertFalse(matchIds.contains("g1"))
        assertFalse(matchIds.contains("g4"))
        assertFalse(matchIds.contains("u1"))
    }

    @Test
    fun billSmsDetectorExtractsCreditCardBillsEmisAndMandates() {
        val now = 1_700_000_000_000L
        val ccBill = BillSmsDetector.detect(
            "VK-ICICIB",
            "Statement generated for your ICICI Credit Card XX9012. Total amount due Rs 18,450.00 due date is 12-Jan.",
            now
        )
        assertNotNull(ccBill)
        assertEquals(BillKind.CREDIT_CARD, ccBill!!.kind)
        assertEquals(18450_00L, ccBill.amountMinorUnits)
        assertTrue(ccBill.accountLabel.contains("9012"))

        val emi = BillSmsDetector.detect(
            "AD-BAJAJF",
            "Reminder: Your Bajaj Finserv EMI of Rs 4,500 is due on 05-01-2027. Kindly maintain balance.",
            now
        )
        assertNotNull(emi)
        assertEquals(BillKind.EMI, emi!!.kind)
        assertEquals(4500_00L, emi.amountMinorUnits)

        val mandate = BillSmsDetector.detect(
            "VK-HDFCBK",
            "Netflix mandate of Rs.649 will be auto-debited on 10-Jan-27 from HDFC A/c XX4821.",
            now
        )
        assertNotNull(mandate)
        assertEquals(BillKind.SUBSCRIPTION, mandate!!.kind)
        assertTrue(mandate.autoPay)
    }

    @Test
    fun accountSummaryEngineGroupsByCardAndBankAccount() {
        val now = 1_700_000_000_000L
        val cats = listOf(
            CategoryEntity("cat_shopping", "Shopping"),
            CategoryEntity("cat_food", "Food")
        )
        val txns = listOf(
            TransactionEntity(
                id = "t1", amountMinorUnits = 1500_00L, transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_shopping", accountType = AccountType.CREDIT_CARD.name,
                accountLabel = "ICICI Card ••9012", paymentMethod = PaymentMethod.CREDIT_CARD.name,
                transactionAt = now, detectedAt = now
            ),
            TransactionEntity(
                id = "t2", amountMinorUnits = 500_00L, transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food", accountType = AccountType.CREDIT_CARD.name,
                accountLabel = "ICICI Card ••9012", paymentMethod = PaymentMethod.CREDIT_CARD.name,
                transactionAt = now - 1000L, detectedAt = now - 1000L
            ),
            TransactionEntity(
                id = "t3", amountMinorUnits = 8500_00L, transactionType = TransactionType.CARD_BILL_PAYMENT.name,
                categoryId = null, accountType = AccountType.CREDIT_CARD.name,
                accountLabel = "ICICI Card ••9012", paymentMethod = PaymentMethod.UPI.name,
                transactionAt = now - 2000L, detectedAt = now - 2000L
            ),
            TransactionEntity(
                id = "t4", amountMinorUnits = 900_00L, transactionType = TransactionType.EXPENSE.name,
                categoryId = "cat_food", accountType = AccountType.SAVINGS_ACCOUNT.name,
                accountLabel = "HDFC A/c ••4821", paymentMethod = PaymentMethod.UPI.name,
                transactionAt = now - 3000L, detectedAt = now - 3000L
            )
        )

        val summaries = AccountSummaryEngine.buildSummaries(txns, cats)
        assertEquals(2, summaries.size)
        val icici = summaries.first { it.lastFourDigits == "9012" }
        assertEquals(2000_00L, icici.totalSpendMinor)
        assertEquals(8500_00L, icici.cardBillPaymentsMinor)
        assertEquals(3, icici.transactionCount)

        val hdfc = summaries.first { it.lastFourDigits == "4821" }
        assertEquals(900_00L, hdfc.totalSpendMinor)
        assertEquals(1, hdfc.transactionCount)
    }

    @Test
    fun analyticsDetectsSingleEmiAndRecurringSubscriptions() {
        val now = System.currentTimeMillis()
        val range = AnalyticsEngine.computePeriodRange(PeriodFilter.THIS_MONTH, nowMillis = now)
        val txns = listOf(
            TransactionEntity(
                id = "emi1", amountMinorUnits = 7500_00L, transactionType = TransactionType.EXPENSE.name,
                merchantDisplayName = "Bajaj Finserv EMI", description = "Auto-debit EMI NACH",
                paymentMethod = PaymentMethod.AUTO_DEBIT.name, accountLabel = "HDFC A/c ••4821",
                transactionAt = now, detectedAt = now
            )
        )
        val result = AnalyticsEngine.analyze(txns, emptyList(), emptyList(), range)
        assertTrue(result.recurringCandidates.any { it.kind == BillKind.EMI && it.merchantName.contains("Bajaj") })
    }

    @Test
    fun smsParserCategorizesInsuranceAndEveryUtilitySeparately() {
        val now = 1_700_000_000_000L
        val lic = SmsParser.parse("ins1", "VK-LICIND", "Rs.12,500.00 debited from A/c XX4821 towards LIC Policy Premium.", now)
        assertEquals("cat_insurance", lic?.suggestedCategoryId)
        assertEquals("sub_life_ins", lic?.suggestedSubcategoryId)

        val starHealth = SmsParser.parse("ins2", "VK-HDFCBK", "Rs.8,400.00 debited from A/c XX4821 to STAR HEALTH INSURANCE via UPI.", now)
        assertEquals("cat_insurance", starHealth?.suggestedCategoryId)
        assertEquals("sub_health_ins", starHealth?.suggestedSubcategoryId)

        val acko = SmsParser.parse("ins3", "VK-HDFCBK", "Rs.3,200.00 spent on HDFC Card XX4821 at ACKO MOTOR INSURANCE.", now)
        assertEquals("cat_insurance", acko?.suggestedCategoryId)
        assertEquals("sub_vehicle_ins", acko?.suggestedSubcategoryId)

        val water = SmsParser.parse("ut1", "VK-HDFCBK", "Rs.650.00 debited from A/c XX4821 towards HMWSSB water bill.", now)
        assertEquals("cat_bills", water?.suggestedCategoryId)
        assertEquals("sub_water", water?.suggestedSubcategoryId)

        val gas = SmsParser.parse("ut2", "VK-HDFCBK", "Rs.920.00 paid from A/c XX4821 to INDANE LPG GAS via UPI.", now)
        assertEquals("cat_bills", gas?.suggestedCategoryId)
        assertEquals("sub_gas", gas?.suggestedSubcategoryId)

        val broadband = SmsParser.parse("ut3", "VK-HDFCBK", "Rs.1,180.00 debited from A/c XX4821 to ACT FIBERNET broadband.", now)
        assertEquals("cat_bills", broadband?.suggestedCategoryId)
        assertEquals("sub_internet", broadband?.suggestedSubcategoryId)

        val mobile = SmsParser.parse("ut4", "VK-HDFCBK", "Rs.299.00 debited from A/c XX4821 for JIO prepaid recharge.", now)
        assertEquals("cat_bills", mobile?.suggestedCategoryId)
        assertEquals("sub_mobile", mobile?.suggestedSubcategoryId)

        val dth = SmsParser.parse("ut5", "VK-HDFCBK", "Rs.420.00 debited from A/c XX4821 to TATA PLAY DTH.", now)
        assertEquals("cat_bills", dth?.suggestedCategoryId)
        assertEquals("sub_dth", dth?.suggestedSubcategoryId)

        val municipal = SmsParser.parse("ut6", "VK-HDFCBK", "Rs.3,800.00 paid from A/c XX4821 to GHMC property tax.", now)
        assertEquals("cat_bills", municipal?.suggestedCategoryId)
        assertEquals("sub_municipal", municipal?.suggestedSubcategoryId)

        val fastag = SmsParser.parse("ut7", "VK-HDFCBK", "Rs.500.00 debited from A/c XX4821 for FASTag recharge.", now)
        assertEquals(TransactionType.EXPENSE, fastag?.transactionType)
        assertEquals("cat_bills", fastag?.suggestedCategoryId)
        assertEquals("sub_fastag", fastag?.suggestedSubcategoryId)
    }

    @Test
    fun smsParserDisambiguatesDebitCreditAndIgnoresBalanceAmount() {
        val now = 1_700_000_000_000L
        // Balance appears before transaction amount — must grab Rs 450, NOT Avl Bal Rs 92,000
        val balFirst = SmsParser.parse(
            "dc1", "VK-SBIINB",
            "Avl Bal Rs.92,000.00. Your A/c XX1234 has been debited by Rs.450.00 UPI/DR/987654/SWIGGY.",
            now
        )
        assertNotNull(balFirst)
        assertEquals(450_00L, balFirst!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, balFirst.transactionType)

        // Spend + cashback mention in same SMS -> primary action is DEBIT spend
        val spendWithCashback = SmsParser.parse(
            "dc2", "VK-HDFCBK",
            "Spent Rs.500.00 on HDFC Card XX4821 at SWIGGY. Get Rs.25 cashback credited next cycle.",
            now
        )
        assertNotNull(spendWithCashback)
        assertEquals(500_00L, spendWithCashback!!.amountMinorUnits)
        assertEquals(TransactionType.EXPENSE, spendWithCashback.transactionType)

        // NEFT Cr rail marker -> INCOME/CREDIT
        val neftCr = SmsParser.parse(
            "dc3", "VK-ICICIB",
            "NEFT Cr INR 15,000.00 into A/c XX3344 from JOHN DOE Ref NEFT123456.",
            now
        )
        assertNotNull(neftCr)
        assertEquals(TransactionType.INCOME, neftCr!!.transactionType)
        assertEquals(15000_00L, neftCr.amountMinorUnits)
    }

    @Test
    fun crossAccountSelfTransferHandlesFormattingDifferencesAndBatchDelay() {
        val now = 1_700_000_000_000L
        val debit = TransactionEntity(
            id = "d_fmt",
            amountMinorUnits = 25000_00L,
            transactionType = TransactionType.TRANSFER.name,
            accountType = AccountType.SAVINGS_ACCOUNT.name,
            accountLabel = "HDFC ••4821",
            transactionAt = now,
            detectedAt = now
        )
        val sameFormattedDifferently = debit.copy(
            id = "c_same_fmt",
            transactionType = TransactionType.INCOME.name,
            accountLabel = "HDFC Bank A/c ••4821",
            transactionAt = now + 60_000L
        )
        val distinctDelayedSixHours = debit.copy(
            id = "c_delay",
            transactionType = TransactionType.INCOME.name,
            accountLabel = "ICICI ••3344",
            transactionAt = now + 6L * 3_600_000L
        )
        val distinctThreeDaysSharedUtr = debit.copy(
            id = "c_utr",
            transactionType = TransactionType.INCOME.name,
            accountLabel = "SBI ••7788",
            transactionAt = now + 72L * 3_600_000L
        )
        val salarySameAmount = distinctDelayedSixHours.copy(
            id = "c_sal",
            subcategoryId = "sub_salary",
            merchantDisplayName = "Salary Credit"
        )

        assertFalse(TransactionClassifier.isSelfTransferPair(debit, sameFormattedDifferently, emptySet(), emptySet()))
        assertTrue(TransactionClassifier.isSelfTransferPair(debit, distinctDelayedSixHours, emptySet(), emptySet()))
        assertTrue(TransactionClassifier.isSelfTransferPair(debit, distinctThreeDaysSharedUtr, setOf("UTR99887766"), setOf("utr99887766")))
        assertFalse(TransactionClassifier.isSelfTransferPair(debit, salarySameAmount, emptySet(), emptySet()))
    }
}

package com.example.domain

import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.PaymentMethod
import com.example.data.model.ReviewStatus
import com.example.data.model.TransactionType
import java.util.Locale

data class AccountSummary(
    val key: String,
    val displayLabel: String,
    val bankOrIssuer: String,
    val lastFourDigits: String?,
    val accountType: AccountType,
    val totalSpendMinor: Long,
    val totalIncomeMinor: Long,
    val refundsMinor: Long,
    val cardBillPaymentsMinor: Long,
    val selfTransfersMinor: Long,
    val investmentsMinor: Long,
    val cashWithdrawalsMinor: Long,
    val transactionCount: Int,
    val lastTransactionAt: Long,
    val topCategoryName: String?
)

/**
 * Aggregates transactions cleanly by card or bank account so users can inspect
 * every expense, refund, bill payment, and transfer per card/account in one place.
 */
object AccountSummaryEngine {
    private val lastFourRegex = Regex("""(\d{3,4})\s*$""")

    fun canonicalKey(txn: TransactionEntity): String {
        val raw = txn.accountLabel.trim()
        val parsedType = runCatching { AccountType.valueOf(txn.accountType) }.getOrDefault(AccountType.UNKNOWN)
        val effectiveType = when {
            parsedType != AccountType.UNKNOWN -> parsedType
            txn.paymentMethod == PaymentMethod.CREDIT_CARD.name -> AccountType.CREDIT_CARD
            txn.paymentMethod == PaymentMethod.CASH.name -> AccountType.CASH
            txn.paymentMethod == PaymentMethod.WALLET.name -> AccountType.WALLET
            else -> AccountType.SAVINGS_ACCOUNT
        }

        if (raw.isBlank()) {
            return when (effectiveType) {
                AccountType.CASH -> "cash_wallet"
                AccountType.CREDIT_CARD -> "unspecified_credit_card"
                AccountType.WALLET -> "unspecified_wallet"
                else -> "unspecified_account"
            }
        }

        val norm = raw.lowercase(Locale.ROOT)
        val suffix = lastFourRegex.find(norm)?.groupValues?.getOrNull(1)
        val issuer = extractIssuer(norm)
        val typeBucket = when {
            effectiveType == AccountType.CREDIT_CARD || norm.contains("card") || norm.contains("cc") -> "CC"
            effectiveType == AccountType.CASH || norm.contains("cash") -> "CASH"
            effectiveType == AccountType.WALLET -> "WALLET"
            else -> "BANK"
        }

        return if (suffix != null && issuer != null) {
            "${issuer}_${typeBucket}_$suffix"
        } else if (suffix != null) {
            "ACCT_${typeBucket}_$suffix"
        } else {
            raw.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9]+"""), "_")
        }
    }

    fun buildSummaries(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>
    ): List<AccountSummary> {
        val catMap = categories.associateBy { it.id }
        val active = transactions.filter {
            !it.isDeleted &&
                it.reviewStatus != ReviewStatus.IGNORED.name &&
                it.reviewStatus != ReviewStatus.DUPLICATE_CANDIDATE.name
        }
        if (active.isEmpty()) return emptyList()

        return active.groupBy { canonicalKey(it) }
            .map { (key, list) ->
                val sample = list.maxByOrNull { it.accountLabel.length } ?: list.first()
                val rawLabel = sample.accountLabel.trim()
                val parsedType = resolveAccountType(list)
                val suffix = lastFourRegex.find(rawLabel)?.groupValues?.getOrNull(1)
                val issuer = extractIssuer(rawLabel.lowercase(Locale.ROOT))
                    ?.replaceFirstChar { it.uppercaseChar() }
                    ?: when (parsedType) {
                        AccountType.CASH -> "Cash Wallet"
                        AccountType.CREDIT_CARD -> "Credit Card"
                        AccountType.WALLET -> "Wallet"
                        else -> "Bank Account"
                    }
                val displayLabel = when {
                    rawLabel.isNotBlank() && parsedType == AccountType.CREDIT_CARD && !rawLabel.contains("card", ignoreCase = true) && suffix != null ->
                        "$issuer Card ••$suffix"
                    rawLabel.isNotBlank() -> rawLabel
                    parsedType == AccountType.CASH -> "Cash Wallet"
                    parsedType == AccountType.CREDIT_CARD -> "Credit Card (Unspecified)"
                    else -> "Bank Account (Unspecified)"
                }

                var spend = 0L
                var income = 0L
                var refunds = 0L
                var cardBills = 0L
                var selfTransfers = 0L
                var investments = 0L
                var cashOut = 0L
                val catTotals = mutableMapOf<String, Long>()

                list.forEach { t ->
                    when (runCatching { TransactionType.valueOf(t.transactionType) }.getOrDefault(TransactionType.OTHER)) {
                        TransactionType.EXPENSE, TransactionType.FEE -> {
                            spend += t.amountMinorUnits
                            t.categoryId?.let { cid ->
                                catTotals[cid] = (catTotals[cid] ?: 0L) + t.amountMinorUnits
                            }
                        }
                        TransactionType.INCOME -> income += t.amountMinorUnits
                        TransactionType.REFUND -> refunds += t.amountMinorUnits
                        TransactionType.CARD_BILL_PAYMENT -> cardBills += t.amountMinorUnits
                        TransactionType.SELF_TRANSFER -> selfTransfers += t.amountMinorUnits
                        TransactionType.INVESTMENT -> investments += t.amountMinorUnits
                        TransactionType.CASH_WITHDRAWAL -> cashOut += t.amountMinorUnits
                        else -> Unit
                    }
                }

                val topCatId = catTotals.maxByOrNull { it.value }?.key
                AccountSummary(
                    key = key,
                    displayLabel = displayLabel,
                    bankOrIssuer = issuer,
                    lastFourDigits = suffix,
                    accountType = parsedType,
                    totalSpendMinor = spend,
                    totalIncomeMinor = income,
                    refundsMinor = refunds,
                    cardBillPaymentsMinor = cardBills,
                    selfTransfersMinor = selfTransfers,
                    investmentsMinor = investments,
                    cashWithdrawalsMinor = cashOut,
                    transactionCount = list.size,
                    lastTransactionAt = list.maxOf { it.transactionAt },
                    topCategoryName = topCatId?.let { catMap[it]?.name }
                )
            }
            .sortedWith(
                compareByDescending<AccountSummary> {
                    it.accountType == AccountType.CREDIT_CARD || it.accountType == AccountType.SAVINGS_ACCOUNT || it.accountType == AccountType.CURRENT_ACCOUNT
                }.thenByDescending { it.totalSpendMinor + it.cardBillPaymentsMinor + it.totalIncomeMinor }
            )
    }

    private fun resolveAccountType(txns: List<TransactionEntity>): AccountType {
        val counts = txns.mapNotNull { t ->
            val explicit = runCatching { AccountType.valueOf(t.accountType) }.getOrDefault(AccountType.UNKNOWN)
            when {
                explicit != AccountType.UNKNOWN -> explicit
                t.paymentMethod == PaymentMethod.CREDIT_CARD.name -> AccountType.CREDIT_CARD
                t.paymentMethod == PaymentMethod.CASH.name -> AccountType.CASH
                t.paymentMethod == PaymentMethod.WALLET.name -> AccountType.WALLET
                t.accountLabel.contains("card", ignoreCase = true) -> AccountType.CREDIT_CARD
                else -> null
            }
        }
        return counts.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: AccountType.SAVINGS_ACCOUNT
    }

    private fun extractIssuer(norm: String): String? {
        val known = listOf(
            "hdfc", "icici", "sbi", "axis", "kotak", "idfc", "yes bank", "yes", "indusind",
            "pnb", "bob", "baroda", "canara", "union", "federal", "rbl", "hsbc", "citi",
            "amex", "onecard", "slice", "jupiter", "fi money", "au bank", "paytm", "phonepe",
            "amazon pay", "cash"
        )
        return known.firstOrNull { norm.contains(it) }
    }
}

package com.example.domain

import com.example.data.model.AccountType
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import java.util.Locale

data class ParsedSmsCandidate(
    val sourceItemId: String,
    val sender: String,
    val timestampMillis: Long,
    val amountMinorUnits: Long,
    val transactionType: TransactionType,
    val accountType: AccountType = AccountType.UNKNOWN,
    val merchantDisplayName: String,
    val merchantType: MerchantType,
    val purchaseChannel: PurchaseChannel,
    val paymentMethod: PaymentMethod,
    val accountLabel: String,
    val counterpartyAccount: String = "",
    val suggestedCategoryId: String? = null,
    val suggestedSubcategoryId: String? = null,
    val referenceNumber: String,
    val snippet: String,
    val confidence: Float,
    val reviewReason: String?
)

/**
 * Deterministic on-device financial SMS parser tailored for Indian banks, credit cards,
 * UPI apps (P2M/P2A), IMPS/NEFT/RTGS, wallets, ATMs, mandates, and self-transfers.
 *
 * Strictly ignores OTPs, promos, loan offers, credit card statement/due reminders,
 * failed/declined non-debit alerts, reward points, and balance-only alerts.
 */
object SmsParser {
    private val otpRegex = Regex(
        """\b(otp|one[\s-]?time[\s-]?password|verification\s+code|do\s+not\s+share|login\s+code|cvv|mpin|secret\s+pin)\b""",
        RegexOption.IGNORE_CASE
    )
    private val promoRegex = Regex(
        """\b(offer|cashback\s+up\s+to|discount|flat\s+\d+%|voucher|pre[\s-]?approved|apply\s+now|win\s+rs|congratulations|eligible\s+for\s+loan|emi\s+available|save\s+up\s+to|unlock|upgrade\s+your\s+card|credit\s+limit\s+increase|instant\s+loan)\b""",
        RegexOption.IGNORE_CASE
    )
    private val statementReminderRegex = Regex(
        """\b(statement\s+(?:has\s+been\s+)?generated|e[\s-]?statement|bill\s+is\s+due|payment\s+due\s+on|due\s+date\s+is|minimum\s+amount\s+due|total\s+amount\s+due|kindly\s+pay|reminder\s+to\s+pay|overdue|upcoming\s+auto[\s-]?debit|mandate\s+(?:registered|created|scheduled|will\s+be\s+debited)|will\s+be\s+auto[\s-]?debited)\b""",
        RegexOption.IGNORE_CASE
    )
    private val failedNoDebitRegex = Regex(
        """\b(declined|could\s+not\s+be\s+processed|transaction\s+failed|payment\s+failed|insufficient\s+(?:funds|balance)|incorrect\s+pin|blocked|expired)\b""",
        RegexOption.IGNORE_CASE
    )
    private val balanceOnlyRegex = Regex(
        """\b(available\s+balance|avl\.?\s*bal|current\s+bal|total\s+bal|closing\s+bal|reward\s+points?)\b""",
        RegexOption.IGNORE_CASE
    )
    private val debitVerbRegex = Regex(
        """\b(debited|amt\s+debited|spent|paid|sent|withdrawn|wdl|w/d|deducted|purchase(?:d)?|charged|auto[\s-]?debit(?:ed)?|dr\.?\s+(?:for|to|from|by)|upi/dr|imps/dr|neft\s+dr|to\s+transfer|chq\s+paid|transferred|trf\s+to|billed)\b""",
        RegexOption.IGNORE_CASE
    )
    private val creditVerbRegex = Regex(
        """\b(credited|amt\s+credited|received|deposited|chq\s+dep|refund(?:ed)?|reversed|reversal|cashback\s+credited|upi/cr|imps/cr|neft\s+cr|rtgs\s+cr|by\s+transfer|cr\.?\s+(?:by|for|to|from)|payment\s+received|credited\s+back|money\s+received)\b""",
        RegexOption.IGNORE_CASE
    )
    private val strongDebitPhraseRegex = Regex(
        """\b(has\s+been\s+debited|is\s+debited|was\s+debited|debited\s+(?:by|from|for|with)|spent\s+(?:rs\.?|inr|₹)?|purchase\s+of|withdrawn\s+from|auto[\s-]?debited|upi/dr|imps/dr|neft\s+dr|to\s+transfer|sent\s+(?:rs\.?|inr|₹))\b""",
        RegexOption.IGNORE_CASE
    )
    private val strongCreditPhraseRegex = Regex(
        """\b(has\s+been\s+credited|is\s+credited|was\s+credited|credited\s+(?:by|with|to|into)|received\s+(?:a\s+)?(?:payment|rs\.?|inr|₹)|payment\s+of\s+(?:rs\.?|inr|₹)?[0-9,.]+\s+(?:has\s+been\s+)?received|refund\s+of|cashback\s+of|credited\s+back|upi/cr|imps/cr|neft\s+cr|rtgs\s+cr|by\s+transfer|deposited\s+(?:in|to|into))\b""",
        RegexOption.IGNORE_CASE
    )
    private val amountRegex = Regex(
        """(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val amountAfterVerbRegex = Regex(
        """(?:debited|credited|spent|paid|withdrawn|received|refund(?:ed)?|sent|deducted|charged|purchase|payment|deposited|cashback)\s+(?:by|for|with|of|amt|amount|rs\.?|inr|₹)?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val balanceContextBeforeRegex = Regex(
        """(?:avl\.?\s*bal|avail(?:able)?\s*bal|bal(?:ance)?|avl\.?\s*lmt|avail(?:able)?\s*limit|credit\s*limit|total\s*lmt|clear\s*bal|closing\s*bal|outstanding|min\.?\s*due|total\s*due)[:\s.-]*$""",
        RegexOption.IGNORE_CASE
    )
    private val accountSuffixRegex = Regex(
        """(?:a/c|acct|account|card(?:\s+ending)?|xx|x{2,}|\*{2,})\s*(?:no\.?|ending|with)?\s*[x*]*(\d{3,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val refRegex = Regex(
        """(?:ref(?:\s*no\.?|\s*id)?|utr(?:\s*no\.?)?|upi\s*ref(?:\s*no\.?)?|rrn|txn\s*id|imps\s*ref)[:\s#-]*([A-Za-z0-9]{6,22})""",
        RegexOption.IGNORE_CASE
    )
    private val upiSlashMerchantRegex = Regex(
        """upi/(?:dr|cr|p2m|p2a)/[0-9a-z]+/([^/\n,;]{2,36})""",
        RegexOption.IGNORE_CASE
    )
    private val merchantPatterns = listOf(
        Regex("""\bat\s+([A-Za-z0-9][A-Za-z0-9 &*'._/-]{1,36}?)(?=\s+(?:on|via|using|ref|avl|avail|bal|not|if|call|txn|info|upi)\b|[.;,]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\btowards\s+([A-Za-z0-9][A-Za-z0-9 &*'._/-]{1,36}?)(?=\s+(?:on|via|using|ref|avl|avail|bal|not|if|call|txn|info)\b|[.;,]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bto\s+([A-Za-z0-9][A-Za-z0-9 &*'._/@-]{1,36}?)(?=\s+(?:on|via|using|ref|avl|avail|bal|not|if|call|txn|info|from|upi)\b|[.;,]|$)""", RegexOption.IGNORE_CASE),
        Regex("""\binfo[:\s]+(?:upi/|imps/|neft/|rtgs/|bil/|pos/)?([^.,;\n]{2,38})""", RegexOption.IGNORE_CASE),
        Regex("""\bvpa\s+([A-Za-z0-9._-]+@[A-Za-z0-9]+)""", RegexOption.IGNORE_CASE),
        Regex("""\bfrom\s+([A-Za-z0-9][A-Za-z0-9 &*'._/-]{1,32}?)(?=\s+(?:on|via|ref|avl|bal|upi|to)\b|[.;,]|$)""", RegexOption.IGNORE_CASE)
    )

    private val bankSenderMap = linkedMapOf(
        "HDFC" to "HDFC Bank",
        "ICICI" to "ICICI Bank",
        "SBI" to "SBI",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Bank",
        "IDFC" to "IDFC First",
        "YESBK" to "Yes Bank",
        "YESBNK" to "Yes Bank",
        "INDUS" to "IndusInd",
        "PNB" to "PNB",
        "BOB" to "Bank of Baroda",
        "CANBNK" to "Canara Bank",
        "CANARA" to "Canara Bank",
        "UNION" to "Union Bank",
        "FEDBK" to "Federal Bank",
        "FEDERAL" to "Federal Bank",
        "RBL" to "RBL Bank",
        "HSBC" to "HSBC",
        "CITI" to "Citibank",
        "AMEX" to "Amex",
        "ONECRD" to "OneCard",
        "ONECARD" to "OneCard",
        "SLICE" to "Slice",
        "JUPITR" to "Jupiter",
        "FIBANK" to "Fi Money",
        "PAYTM" to "Paytm",
        "GPAY" to "Google Pay",
        "PHNPE" to "PhonePe",
        "PHONEPE" to "PhonePe",
        "AMZPAY" to "Amazon Pay",
        "CRED" to "CRED"
    )

    fun parse(
        sourceItemId: String,
        sender: String,
        body: String,
        timestampMillis: Long
    ): ParsedSmsCandidate? {
        val text = body.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        if (text.length < 16) return null

        val lower = text.lowercase(Locale.ROOT)

        // Hard exclusions: OTPs, promos, loan spam, statement/due reminders
        if (otpRegex.containsMatchIn(lower)) return null
        if (promoRegex.containsMatchIn(lower) && !debitVerbRegex.containsMatchIn(lower) && !creditVerbRegex.containsMatchIn(lower)) {
            return null
        }
        // Reject credit card bill generated / due reminders / pre-debit notifications
        if (statementReminderRegex.containsMatchIn(lower) &&
            !lower.contains("payment received") &&
            !lower.contains("has been debited") &&
            !lower.contains("debited from") &&
            !lower.contains("spent on")
        ) {
            return null
        }
        // Reject declined/failed attempts unless explicitly describing a reversal/refund
        if (failedNoDebitRegex.containsMatchIn(lower) &&
            !lower.contains("revers") &&
            !lower.contains("refund")
        ) {
            return null
        }

        val rawDebit = debitVerbRegex.containsMatchIn(lower)
        val rawCredit = creditVerbRegex.containsMatchIn(lower)
        if (!rawDebit && !rawCredit) return null

        val (isDebit, isCredit) = resolveDirection(lower, rawDebit, rawCredit)
        if (!isDebit && !isCredit) return null

        if (balanceOnlyRegex.containsMatchIn(lower) && !isDebit && !isCredit) return null

        // Extract the PRIMARY transaction amount — never grab Available Balance or Credit Limit!
        val amountStr = extractTransactionAmount(text) ?: return null

        val amountMinor = CurrencyFormatter.parseRupeesToMinorUnits(amountStr) ?: return null
        if (amountMinor <= 0L) return null

        val bankLabel = detectBankLabel(sender, text)
        val suffix = accountSuffixRegex.find(text)?.groupValues?.getOrNull(1)?.takeLast(4)
        val prelimAccountType = TransactionClassifier.detectAccountType(lower, sender.uppercase(Locale.ROOT))
        val accountLabel = buildAccountLabel(bankLabel, suffix, prelimAccountType)

        val ref = refRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()
        val rawMerchant = extractMerchant(text, isCredit && !isDebit)

        val classification = TransactionClassifier.classify(
            sender = sender,
            body = text,
            extractedMerchant = rawMerchant,
            bankLabel = bankLabel,
            accountLabel = accountLabel,
            isCredit = isCredit,
            isDebit = isDebit
        )

        val finalAccountLabel = buildAccountLabel(bankLabel, suffix, classification.accountType)

        var confidence = 0.72f
        if (bankLabel.isNotBlank()) confidence += 0.08f
        if (ref.isNotBlank()) confidence += 0.08f
        if (classification.accountType != AccountType.UNKNOWN) confidence += 0.05f
        if (classification.paymentMethod != PaymentMethod.UNKNOWN) confidence += 0.04f
        confidence += classification.confidenceDelta
        confidence = confidence.coerceIn(0.25f, 0.99f)

        val snippet = if (text.length > 200) text.take(200) + "…" else text

        return ParsedSmsCandidate(
            sourceItemId = sourceItemId,
            sender = sender,
            timestampMillis = timestampMillis,
            amountMinorUnits = amountMinor,
            transactionType = classification.transactionType,
            accountType = classification.accountType,
            merchantDisplayName = classification.merchantDisplayName,
            merchantType = classification.merchantType,
            purchaseChannel = classification.purchaseChannel,
            paymentMethod = classification.paymentMethod,
            accountLabel = finalAccountLabel,
            counterpartyAccount = classification.counterpartyAccount,
            suggestedCategoryId = classification.categoryId,
            suggestedSubcategoryId = classification.subcategoryId,
            referenceNumber = ref,
            snippet = snippet,
            confidence = confidence,
            reviewReason = classification.reviewReason
        )
    }

    /**
     * Disambiguates SMS messages that mention BOTH debit and credit words (for example:
     * "Rs.2,500 debited from A/c XX4821 towards Credit Card bill",
     * "Rs.500 spent ... Rs.25 cashback credited", or
     * "Refund of Rs.420 credited for failed purchase").
     */
    private fun resolveDirection(lower: String, rawDebit: Boolean, rawCredit: Boolean): Pair<Boolean, Boolean> {
        if (rawDebit && !rawCredit) return true to false
        if (rawCredit && !rawDebit) return false to true

        // Both matched: check strong unambiguous banking phrases first
        val strongDr = strongDebitPhraseRegex.find(lower)
        val strongCr = strongCreditPhraseRegex.find(lower)
        return when {
            strongDr != null && strongCr == null -> true to false
            strongCr != null && strongDr == null -> false to true
            strongDr != null && strongCr != null -> {
                // Reversal/refund phrases mentioning the original debit are CREDITS
                if (lower.contains("credited back") || lower.contains("refund of") || lower.contains("has been reversed")) {
                    false to true
                } else if (strongDr.range.first < strongCr.range.first) {
                    true to false
                } else {
                    false to true
                }
            }
            // Credit card payment received vs bank account debited
            lower.contains("payment received") -> false to true
            lower.contains("debited") -> true to false
            lower.contains("credited") -> false to true
            else -> rawDebit to rawCredit
        }
    }

    /**
     * Picks the true transaction amount, ignoring numbers preceded by "Avl Bal", "Credit Limit",
     * "Outstanding", "Min Due", or "Total Due".
     */
    private fun extractTransactionAmount(text: String): String? {
        val candidates = amountRegex.findAll(text).toList()
        val nonBalance = candidates.firstOrNull { match ->
            val prefixStart = (match.range.first - 28).coerceAtLeast(0)
            val prefix = text.substring(prefixStart, match.range.first)
            !balanceContextBeforeRegex.containsMatchIn(prefix)
        }
        if (nonBalance != null) return nonBalance.groupValues.getOrNull(1)
        return amountAfterVerbRegex.find(text)?.groupValues?.getOrNull(1)
            ?: candidates.firstOrNull()?.groupValues?.getOrNull(1)
    }

    private fun buildAccountLabel(bankLabel: String, suffix: String?, accountType: AccountType): String {
        val typeTag = when (accountType) {
            AccountType.CREDIT_CARD -> "Card"
            AccountType.WALLET -> "Wallet"
            else -> ""
        }
        return when {
            bankLabel.isNotBlank() && typeTag.isNotBlank() && suffix != null -> "$bankLabel $typeTag ••$suffix"
            bankLabel.isNotBlank() && suffix != null -> "$bankLabel ••$suffix"
            bankLabel.isNotBlank() && typeTag.isNotBlank() -> "$bankLabel $typeTag"
            bankLabel.isNotBlank() -> bankLabel
            suffix != null && typeTag.isNotBlank() -> "$typeTag ••$suffix"
            suffix != null -> "A/c ••$suffix"
            else -> ""
        }
    }

    private fun detectBankLabel(sender: String, body: String): String {
        val senderUpper = sender.uppercase(Locale.ROOT)
        for ((token, name) in bankSenderMap) {
            if (senderUpper.contains(token)) return name
        }
        val bodyUpper = body.uppercase(Locale.ROOT)
        for ((token, name) in bankSenderMap) {
            if (token != "CRED" && Regex("""\b${Regex.escape(token)}\b""").containsMatchIn(bodyUpper)) {
                return name
            }
        }
        return ""
    }

    private fun extractMerchant(text: String, isCreditOnly: Boolean): String {
        upiSlashMerchantRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.let { slashMerchant ->
            if (slashMerchant.length >= 2 && !slashMerchant.all(Char::isDigit)) {
                return slashMerchant
            }
        }
        // For credit-only SMS prefer "from X" before "to X"
        val orderedPatterns = if (isCreditOnly) {
            listOf(merchantPatterns[5], merchantPatterns[1], merchantPatterns[3], merchantPatterns[4], merchantPatterns[0])
        } else {
            merchantPatterns
        }
        for (pattern in orderedPatterns) {
            val hit = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!hit.isNullOrBlank() && hit.length >= 2) {
                val lowerHit = hit.lowercase(Locale.ROOT)
                // Skip useless captured phrases like "your a/c" or "avl bal"
                if (lowerHit.startsWith("your a/c") || lowerHit.startsWith("your acct") ||
                    lowerHit.startsWith("a/c ") || lowerHit.startsWith("rs.") || lowerHit.startsWith("inr ")
                ) {
                    continue
                }
                return hit
            }
        }
        return ""
    }
}

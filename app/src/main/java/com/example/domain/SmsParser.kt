package com.example.domain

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
    val merchantDisplayName: String,
    val merchantType: MerchantType,
    val purchaseChannel: PurchaseChannel,
    val paymentMethod: PaymentMethod,
    val accountLabel: String,
    val referenceNumber: String,
    val snippet: String,
    val confidence: Float,
    val reviewReason: String?
)

/**
 * Deterministic on-device financial SMS parser tailored for Indian banks, UPI apps, cards,
 * wallets, ATMs, and utility providers. Strictly excludes OTPs, promos, and balance-only alerts.
 */
object SmsParser {
    private val otpRegex = Regex("""\b(otp|one[\s-]?time[\s-]?password|verification\s+code|do\s+not\s+share|login\s+code)\b""", RegexOption.IGNORE_CASE)
    private val promoRegex = Regex("""\b(offer|cashback\s+up\s+to|discount|flat\s+\d+%|voucher|pre[\s-]?approved|apply\s+now|win\s+rs|congratulations|eligible\s+for\s+loan|emi\s+available|save\s+up\s+to)\b""", RegexOption.IGNORE_CASE)
    private val balanceOnlyRegex = Regex("""\b(available\s+balance|avl\.?\s*bal|current\s+bal|total\s+bal|closing\s+bal)\b""", RegexOption.IGNORE_CASE)
    private val transactionVerbRegex = Regex(
        """\b(debited|credited|spent|paid|sent|received|withdrawn|atm|refund(?:ed)?|reversed|reversal|failed|charged|purchase|txn|transaction|deducted|auto[\s-]?debit|upi\s+ref)\b""",
        RegexOption.IGNORE_CASE
    )
    private val amountRegex = Regex(
        """(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val amountAfterVerbRegex = Regex(
        """(?:debited|credited|spent|paid|withdrawn|received|refund(?:ed)?)\s+(?:by|for|with|of)?\s*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val accountSuffixRegex = Regex(
        """(?:a/c|acct|account|card|xx|x{2,})\s*([x*]*\d{3,4})""",
        RegexOption.IGNORE_CASE
    )
    private val refRegex = Regex(
        """(?:ref(?:\s*no\.?|\s*id)?|utr|upi\s*ref|txn\s*id)[:\s#-]*([A-Za-z0-9]{6,22})""",
        RegexOption.IGNORE_CASE
    )
    private val merchantAtRegex = Regex(
        """(?:at|to|towards|for|via\s+upi\s+to|info[:\s]+(?:upi/)?|vpa\s+)\s*([A-Za-z0-9][A-Za-z0-9 &*._-]{2,34})""",
        RegexOption.IGNORE_CASE
    )
    private val bankSenderMap = mapOf(
        "HDFC" to "HDFC Bank",
        "ICICI" to "ICICI Bank",
        "SBI" to "SBI",
        "AXIS" to "Axis Bank",
        "KOTAK" to "Kotak Bank",
        "IDFC" to "IDFC First",
        "YES" to "Yes Bank",
        "INDUS" to "IndusInd",
        "PNB" to "PNB",
        "BOB" to "Bank of Baroda",
        "CANARA" to "Canara Bank",
        "PAYTM" to "Paytm",
        "GPAY" to "Google Pay",
        "PHONEPE" to "PhonePe",
        "AMEX" to "Amex",
        "ONECRD" to "OneCard"
    )

    fun parse(
        sourceItemId: String,
        sender: String,
        body: String,
        timestampMillis: Long
    ): ParsedSmsCandidate? {
        val text = body.replace("\n", " ").replace(Regex("\\s+"), " ").trim()
        if (text.length < 16) return null

        // Hard exclusions: OTPs and promos
        if (otpRegex.containsMatchIn(text)) return null
        if (promoRegex.containsMatchIn(text) && !text.contains("debited", true) && !text.contains("spent", true)) {
            return null
        }

        // Must have a transaction verb (not just balance-only)
        val hasTxnVerb = transactionVerbRegex.containsMatchIn(text)
        if (!hasTxnVerb) return null
        if (balanceOnlyRegex.containsMatchIn(text) &&
            !Regex("""\b(debited|credited|spent|paid|sent|withdrawn|refund|reversed|charged|deducted|purchase)\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)
        ) {
            return null
        }

        val amountStr = amountRegex.find(text)?.groupValues?.getOrNull(1)
            ?: amountAfterVerbRegex.find(text)?.groupValues?.getOrNull(1)
            ?: return null

        val amountMinor = CurrencyFormatter.parseRupeesToMinorUnits(amountStr) ?: return null
        if (amountMinor <= 0L) return null

        val lower = text.lowercase(Locale.ROOT)

        // Transaction type detection
        val type = when {
            lower.contains("reversed") || lower.contains("reversal") || lower.contains("failed") && lower.contains("debit") ->
                TransactionType.REVERSAL
            lower.contains("refund") || lower.contains("cashback credited") ->
                TransactionType.REFUND
            lower.contains("atm") && (lower.contains("withdrawn") || lower.contains("withdrawal") || lower.contains("wdl")) ->
                TransactionType.CASH_WITHDRAWAL
            lower.contains("fee") || lower.contains("charges") || lower.contains("penalty") ->
                TransactionType.FEE
            lower.contains("self transfer") || lower.contains("own account") ->
                TransactionType.TRANSFER
            lower.contains("credited") || lower.contains("received") || lower.contains("deposited") ->
                TransactionType.INCOME
            lower.contains("debited") || lower.contains("spent") || lower.contains("paid") ||
                lower.contains("sent") || lower.contains("deducted") || lower.contains("purchase") ||
                lower.contains("charged") || lower.contains("auto-debit") ->
                TransactionType.EXPENSE
            else -> TransactionType.OTHER
        }

        // Payment method inference (only when supported by evidence)
        val paymentMethod = when {
            lower.contains("auto-debit") || lower.contains("autopay") || lower.contains("mandate") || lower.contains("nach") ->
                PaymentMethod.AUTO_DEBIT
            lower.contains("upi") || lower.contains("vpa") || lower.contains("@ok") || lower.contains("@ybl") || lower.contains("@paytm") ->
                PaymentMethod.UPI
            lower.contains("credit card") || lower.contains("cc ") ->
                PaymentMethod.CREDIT_CARD
            lower.contains("debit card") || lower.contains("dc ") || lower.contains("atm") ->
                PaymentMethod.DEBIT_CARD
            lower.contains("netbanking") || lower.contains("net banking") || lower.contains("imps") || lower.contains("neft") || lower.contains("rtgs") ->
                PaymentMethod.NET_BANKING
            lower.contains("wallet") ->
                PaymentMethod.WALLET
            else -> PaymentMethod.UNKNOWN
        }

        val bankLabel = detectBankLabel(sender, text)
        val suffix = accountSuffixRegex.find(text)?.groupValues?.getOrNull(1)?.takeLast(4)
        val accountLabel = when {
            bankLabel.isNotBlank() && suffix != null -> "$bankLabel ••$suffix"
            bankLabel.isNotBlank() -> bankLabel
            suffix != null -> "Acct ••$suffix"
            else -> ""
        }

        val ref = refRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()
        val rawMerchant = extractMerchant(text, type, bankLabel)
        val (merchantType, channel) = inferMerchantHints(rawMerchant, lower, type)

        val isGatewayOrGeneric = rawMerchant.equals("Unknown Merchant", true) ||
            rawMerchant.contains("razorpay", true) ||
            rawMerchant.contains("payu", true) ||
            rawMerchant.contains("cashfree", true) ||
            rawMerchant.contains("billdesk", true)

        var confidence = 0.72f
        if (bankLabel.isNotBlank()) confidence += 0.10f
        if (ref.isNotBlank()) confidence += 0.08f
        if (paymentMethod != PaymentMethod.UNKNOWN) confidence += 0.06f
        if (isGatewayOrGeneric) confidence -= 0.28f
        if (type == TransactionType.OTHER) confidence -= 0.25f
        confidence = confidence.coerceIn(0.25f, 0.99f)

        val reviewReason = when {
            type == TransactionType.OTHER -> "Unclear transaction type — please verify"
            type == TransactionType.REVERSAL -> "Reversal detected — check matching debit"
            isGatewayOrGeneric -> "Generic or gateway payee — please assign category"
            confidence < 0.70f -> "Low parse confidence — please review details"
            else -> null
        }

        val snippet = if (text.length > 180) text.take(180) + "…" else text

        return ParsedSmsCandidate(
            sourceItemId = sourceItemId,
            sender = sender,
            timestampMillis = timestampMillis,
            amountMinorUnits = amountMinor,
            transactionType = type,
            merchantDisplayName = rawMerchant,
            merchantType = merchantType,
            purchaseChannel = channel,
            paymentMethod = paymentMethod,
            accountLabel = accountLabel,
            referenceNumber = ref,
            snippet = snippet,
            confidence = confidence,
            reviewReason = reviewReason
        )
    }

    private fun detectBankLabel(sender: String, body: String): String {
        val hay = "${sender.uppercase(Locale.ROOT)} ${body.uppercase(Locale.ROOT)}"
        for ((token, name) in bankSenderMap) {
            if (hay.contains(token)) return name
        }
        return ""
    }

    private fun extractMerchant(text: String, type: TransactionType, bankLabel: String): String {
        if (type == TransactionType.CASH_WITHDRAWAL) {
            return if (bankLabel.isNotBlank()) "$bankLabel ATM" else "ATM Withdrawal"
        }
        val match = merchantAtRegex.find(text)?.groupValues?.getOrNull(1)
        val cleaned = match
            ?.replace(Regex("""\b(on|ref|avl|bal|using|via|upi|not|you|if|call)\b.*$""", RegexOption.IGNORE_CASE), "")
            ?.replace(Regex("""[.;,:\s]+$"""), "")
            ?.trim()
            .orEmpty()
        return when {
            cleaned.length in 2..36 -> cleaned
            bankLabel.isNotBlank() -> bankLabel
            else -> "Unknown Merchant"
        }
    }

    private fun inferMerchantHints(
        merchant: String,
        lowerBody: String,
        type: TransactionType
    ): Pair<MerchantType, PurchaseChannel> {
        if (type == TransactionType.CASH_WITHDRAWAL) {
            return MerchantType.BANK to PurchaseChannel.CASH
        }
        if (type == TransactionType.TRANSFER || type == TransactionType.INCOME) {
            return MerchantType.UNKNOWN to PurchaseChannel.NOT_APPLICABLE
        }
        val m = merchant.lowercase(Locale.ROOT)
        return when {
            m.contains("amazon") || m.contains("flipkart") || m.contains("myntra") || m.contains("meesho") ->
                MerchantType.MARKETPLACE to PurchaseChannel.ONLINE
            m.contains("swiggy") || m.contains("zomato") || m.contains("blinkit") || m.contains("zepto") ->
                MerchantType.FOOD_DELIVERY to PurchaseChannel.ONLINE
            m.contains("dmart") || m.contains("d-mart") || m.contains("reliance smart") || m.contains("more ") ->
                MerchantType.SUPERMARKET to PurchaseChannel.OFFLINE
            m.contains("bigbasket") ->
                MerchantType.SUPERMARKET to PurchaseChannel.ONLINE
            m.contains("hpcl") || m.contains("bpcl") || m.contains("indian oil") || m.contains("petrol") || m.contains("fuel") ->
                MerchantType.FUEL_STATION to PurchaseChannel.OFFLINE
            m.contains("uber") || m.contains("ola") || m.contains("rapido") ->
                MerchantType.TRANSPORT_PROVIDER to PurchaseChannel.ONLINE
            m.contains("netflix") || m.contains("spotify") || m.contains("hotstar") || m.contains("prime") ->
                MerchantType.SUBSCRIPTION to PurchaseChannel.ONLINE
            m.contains("airtel") || m.contains("jio") || m.contains("bescom") || m.contains("electricity") ->
                MerchantType.UTILITY_PROVIDER to PurchaseChannel.ONLINE
            m.contains("apollo") || m.contains("medplus") || m.contains("pharmacy") ->
                MerchantType.PHARMACY to PurchaseChannel.OFFLINE
            lowerBody.contains("pos ") || lowerBody.contains("swipe") ->
                MerchantType.STORE to PurchaseChannel.OFFLINE
            lowerBody.contains("online") || lowerBody.contains("upi") || lowerBody.contains("ecom") ->
                MerchantType.UNKNOWN to PurchaseChannel.ONLINE
            else -> MerchantType.UNKNOWN to PurchaseChannel.UNKNOWN
        }
    }
}

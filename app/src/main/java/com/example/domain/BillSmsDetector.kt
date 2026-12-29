package com.example.domain

import com.example.data.db.BillReminderEntity
import com.example.data.model.BillFrequency
import com.example.data.model.BillKind
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

data class DetectedBillAlert(
    val title: String,
    val kind: BillKind,
    val amountMinorUnits: Long,
    val dueAtMillis: Long,
    val dueDayOfMonth: Int,
    val accountLabel: String,
    val autoPay: Boolean,
    val frequency: BillFrequency = BillFrequency.MONTHLY,
    val sourceSnippet: String
)

/**
 * Parses bank/card/utility SMS reminders that aren't completed debits:
 * - Credit card statements ("Total amount due Rs 18,450.00 due date is 12-Jan")
 * - EMI / Loan due alerts ("EMI of Rs 8,500 due on 05-01-2027")
 * - Upcoming e-mandates / auto-debits ("Netflix mandate of Rs 649 will be auto-debited on 10-Jan-27")
 * - Utility & broadband bills due ("TSSPDCL bill of Rs 1,840 due on 15-Jan")
 * - Insurance premium renewal alerts
 */
object BillSmsDetector {
    private val reminderSignalRegex = Regex(
        """\b(statement\s+(?:has\s+been\s+)?generated|total\s+amount\s+due|total\s+due|bill\s+is\s+due|payment\s+due|due\s+(?:date\s+is|on|by)|upcoming\s+(?:auto[\s-]?debit|emi|mandate|bill)|will\s+be\s+(?:auto[\s-]?)?debited|emi\s+(?:of|due|is\s+due|reminder)|mandate\s+(?:scheduled|will\s+be\s+debited|notification)|pre[\s-]?debit\s+notification|renewal\s+due|premium\s+due)\b""",
        RegexOption.IGNORE_CASE
    )
    private val promoIgnoreRegex = Regex(
        """\b(pre[\s-]?approved|apply\s+now|eligible\s+for\s+loan|instant\s+loan|flat\s+\d+%|voucher|win\s+rs|offer\s+valid)\b""",
        RegexOption.IGNORE_CASE
    )
    private val amountRegex = Regex(
        """(?:total\s+(?:amt|amount)\s+due|amount\s+due|bill\s+amount|emi\s+of|mandate\s+of|debit\s+of|sum\s+of|rs\.?|inr|₹)[:\s]*(?:rs\.?|inr|₹)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val fallbackAmountRegex = Regex(
        """(?:rs\.?|inr|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )
    private val dueDateRegex = Regex(
        """(?:due\s+(?:date\s*(?:is|:)?\s*|on|by)|debited\s+on|scheduled\s+(?:for|on)|payable\s+by)\s*([0-9]{1,2}[-/\s](?:[A-Za-z]{3,9}|[0-9]{1,2})(?:[-/\s][0-9]{2,4})?)""",
        RegexOption.IGNORE_CASE
    )
    private val suffixRegex = Regex(
        """(?:a/c|acct|account|card(?:\s+ending)?|xx|x{2,}|\*{2,})\s*(?:no\.?)?\s*[x*]*(\d{3,4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val bankMap = linkedMapOf(
        "HDFC" to "HDFC",
        "ICICI" to "ICICI",
        "SBI" to "SBI",
        "AXIS" to "Axis",
        "KOTAK" to "Kotak",
        "IDFC" to "IDFC First",
        "YESBK" to "Yes Bank",
        "INDUS" to "IndusInd",
        "RBL" to "RBL",
        "HSBC" to "HSBC",
        "CITI" to "Citi",
        "AMEX" to "Amex",
        "ONECARD" to "OneCard",
        "ONECRD" to "OneCard",
        "SLICE" to "Slice",
        "BAJAJ" to "Bajaj Finserv",
        "TSSPDCL" to "TSSPDCL",
        "TGSPDCL" to "TGSPDCL",
        "BESCOM" to "BESCOM",
        "HMWSSB" to "HMWSSB",
        "AIRTEL" to "Airtel",
        "JIOFIBER" to "JioFiber",
        "JIO" to "Jio",
        "ACTFBR" to "ACT Fibernet",
        "NETFLIX" to "Netflix",
        "SPOTIFY" to "Spotify",
        "HOTSTAR" to "Hotstar",
        "PRIME" to "Amazon Prime",
        "LIC" to "LIC"
    )

    fun detect(sender: String, body: String, smsTimestampMillis: Long): DetectedBillAlert? {
        val text = body.trim()
        if (text.length < 18) return null
        if (!reminderSignalRegex.containsMatchIn(text)) return null
        if (promoIgnoreRegex.containsMatchIn(text)) return null

        val lower = text.lowercase(Locale.ROOT)
        val amountMinor = extractAmount(text) ?: return null
        if (amountMinor <= 0L) return null

        val issuer = detectIssuer(sender, text)
        val suffix = suffixRegex.find(text)?.groupValues?.getOrNull(1)
        val autoPay = lower.contains("auto-debit") || lower.contains("auto debit") ||
            lower.contains("e-mandate") || lower.contains("mandate") || lower.contains("nach") ||
            lower.contains("standing instruction") || lower.contains("will be debited")

        val kind = when {
            lower.contains("credit card") || (lower.contains("statement") && lower.contains("card")) -> BillKind.CREDIT_CARD
            lower.contains("emi") || lower.contains("loan") || lower.contains("bajaj finserv") -> BillKind.EMI
            lower.contains("insurance") || lower.contains("premium") || lower.contains("lic ") -> BillKind.INSURANCE
            lower.contains("sip") || lower.contains("mutual fund") -> BillKind.INVESTMENT
            lower.contains("netflix") || lower.contains("spotify") || lower.contains("hotstar") ||
                lower.contains("prime") || lower.contains("youtube") || lower.contains("icloud") ||
                lower.contains("subscription") || lower.contains("mandate") -> BillKind.SUBSCRIPTION
            lower.contains("rent") -> BillKind.RENT
            else -> BillKind.BILL
        }

        val accountLabel = when {
            kind == BillKind.CREDIT_CARD && suffix != null -> "$issuer Card ••$suffix"
            suffix != null && lower.contains("card") -> "$issuer Card ••$suffix"
            suffix != null -> "$issuer A/c ••$suffix"
            else -> issuer
        }

        val title = when {
            kind == BillKind.CREDIT_CARD && suffix != null -> "$issuer Credit Card ••$suffix"
            kind == BillKind.CREDIT_CARD -> "$issuer Credit Card Bill"
            kind == BillKind.EMI -> if (issuer.isNotBlank()) "$issuer EMI" else "Loan EMI"
            else -> {
                val brand = detectUtilityOrSubscriptionName(text)
                when {
                    brand != null -> brand
                    kind == BillKind.INSURANCE -> "$issuer Insurance Premium"
                    kind == BillKind.SUBSCRIPTION -> "$issuer Subscription"
                    else -> "$issuer Bill".trim()
                }
            }
        }

        val dueMillis = parseDueDate(text, smsTimestampMillis)
            ?: defaultNextDueDate(smsTimestampMillis)
        val cal = Calendar.getInstance().apply { timeInMillis = dueMillis }

        return DetectedBillAlert(
            title = title.trim(),
            kind = kind,
            amountMinorUnits = amountMinor,
            dueAtMillis = dueMillis,
            dueDayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
            accountLabel = accountLabel,
            autoPay = autoPay,
            frequency = if (kind == BillKind.INSURANCE) BillFrequency.YEARLY else BillFrequency.MONTHLY,
            sourceSnippet = text.take(180)
        )
    }

    fun toEntity(alert: DetectedBillAlert): BillReminderEntity {
        val catId = when (alert.kind) {
            BillKind.SUBSCRIPTION -> "cat_entertainment"
            BillKind.RENT -> "cat_housing"
            BillKind.INVESTMENT -> "cat_gold"
            BillKind.EMI -> "cat_financial"
            BillKind.CREDIT_CARD -> null
            BillKind.INSURANCE -> "cat_financial"
            BillKind.BILL -> "cat_bills"
        }
        return BillReminderEntity(
            id = "bill_${UUID.randomUUID().toString().take(10)}",
            title = alert.title,
            kind = alert.kind.name,
            amountMinorUnits = alert.amountMinorUnits,
            frequency = alert.frequency.name,
            dueDayOfMonth = alert.dueDayOfMonth,
            nextDueAt = alert.dueAtMillis,
            accountLabel = alert.accountLabel,
            categoryId = catId,
            remindDaysBefore = if (alert.kind == BillKind.CREDIT_CARD || alert.kind == BillKind.EMI) 3 else 2,
            autoPay = alert.autoPay,
            source = "AUTO_SMS",
            notes = alert.sourceSnippet.take(140),
            enabled = true
        )
    }

    private fun extractAmount(text: String): Long? {
        val raw = amountRegex.find(text)?.groupValues?.getOrNull(1)
            ?: fallbackAmountRegex.find(text)?.groupValues?.getOrNull(1)
            ?: return null
        return CurrencyFormatter.parseRupeesToMinorUnits(raw)
    }

    private fun detectIssuer(sender: String, body: String): String {
        val haystack = "${sender.uppercase(Locale.ROOT)} ${body.uppercase(Locale.ROOT)}"
        for ((token, name) in bankMap) {
            if (haystack.contains(token)) return name
        }
        val cleanSender = sender.replace(Regex("""^[A-Z]{2}-"""), "").trim()
        return if (cleanSender.length in 3..10) cleanSender else "Bank"
    }

    private fun detectUtilityOrSubscriptionName(body: String): String? {
        val lower = body.lowercase(Locale.ROOT)
        val known = listOf(
            "tsspdcl" to "TSSPDCL Electricity",
            "tgspdcl" to "TGSPDCL Electricity",
            "bescom" to "BESCOM Electricity",
            "hmwssb" to "HMWSSB Water Bill",
            "act fibernet" to "ACT Fibernet",
            "jiofiber" to "JioFiber",
            "airtel" to "Airtel Bill",
            "netflix" to "Netflix",
            "spotify" to "Spotify",
            "hotstar" to "JioHotstar",
            "amazon prime" to "Amazon Prime",
            "youtube" to "YouTube Premium",
            "icloud" to "Apple iCloud",
            "google one" to "Google One",
            "bajaj finserv" to "Bajaj Finserv EMI"
        )
        return known.firstOrNull { lower.contains(it.first) }?.second
    }

    private fun parseDueDate(text: String, refMillis: Long): Long? {
        val match = dueDateRegex.find(text)?.groupValues?.getOrNull(1)?.trim() ?: return null
        val refCal = Calendar.getInstance().apply { timeInMillis = refMillis }
        val normalized = match.replace("/", "-").replace(Regex("""\s+"""), "-")
        val formats = listOf("dd-MMM-yyyy", "d-MMM-yyyy", "dd-MMM-yy", "d-MMM-yy", "dd-MM-yyyy", "d-M-yy", "dd-MMM", "d-MMM", "dd-MM")
        for (fmt in formats) {
            val sdf = SimpleDateFormat(fmt, Locale.ENGLISH).apply { isLenient = true }
            val parsed = runCatching { sdf.parse(normalized) }.getOrNull() ?: continue
            val c = Calendar.getInstance().apply {
                time = parsed
                if (!fmt.contains("y")) {
                    set(Calendar.YEAR, refCal.get(Calendar.YEAR))
                    if (timeInMillis < refMillis - 15L * 86_400_000L) {
                        add(Calendar.YEAR, 1)
                    }
                }
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return c.timeInMillis
        }
        return null
    }

    private fun defaultNextDueDate(refMillis: Long): Long {
        return Calendar.getInstance().apply {
            timeInMillis = refMillis
            add(Calendar.DAY_OF_YEAR, 7)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}

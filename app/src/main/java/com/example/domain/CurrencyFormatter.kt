package com.example.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object CurrencyFormatter {
    private val inrLocale = Locale("en", "IN")

    fun format(amountMinorUnits: Long, currencyCode: String = "INR", showDecimals: Boolean = true): String {
        val symbol = when (currencyCode.uppercase(Locale.ROOT)) {
            "INR" -> "₹"
            "USD" -> "$"
            "EUR" -> "€"
            "GBP" -> "£"
            else -> "$currencyCode "
        }
        val sign = if (amountMinorUnits < 0) "-" else ""
        val absMinor = abs(amountMinorUnits)
        val rupees = absMinor / 100
        val paise = absMinor % 100

        val formattedInt = formatIndianGrouping(rupees)
        return if (showDecimals) {
            "$sign$symbol$formattedInt.${paise.toString().padStart(2, '0')}"
        } else {
            val rounded = if (paise >= 50) rupees + 1 else rupees
            "$sign$symbol${formatIndianGrouping(rounded)}"
        }
    }

    fun formatCompact(amountMinorUnits: Long, currencyCode: String = "INR"): String {
        val symbol = if (currencyCode == "INR") "₹" else "$currencyCode "
        val sign = if (amountMinorUnits < 0) "-" else ""
        val value = abs(amountMinorUnits) / 100.0
        return when {
            value >= 10_000_000 -> "$sign$symbol${oneDecimal(value / 10_000_000)}Cr"
            value >= 100_000 -> "$sign$symbol${oneDecimal(value / 100_000)}L"
            value >= 1_000 -> "$sign$symbol${oneDecimal(value / 1_000)}k"
            else -> "$sign$symbol${value.toLong()}"
        }
    }

    fun formatRupeesPlain(amountMinorUnits: Long): String {
        val rupees = amountMinorUnits / 100
        val paise = abs(amountMinorUnits % 100)
        return if (paise == 0L) rupees.toString() else "$rupees.${paise.toString().padStart(2, '0')}"
    }

    fun parseRupeesToMinorUnits(input: String): Long? {
        val cleaned = input.trim().replace(",", "").replace("₹", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toBigDecimalOrNull() ?: return null
        if (parsed < java.math.BigDecimal.ZERO) return null
        return parsed.multiply(java.math.BigDecimal(100))
            .setScale(0, java.math.RoundingMode.HALF_UP)
            .toLong()
    }

    private fun oneDecimal(v: Double): String {
        val df = DecimalFormat("0.#", DecimalFormatSymbols(Locale.US))
        return df.format(v)
    }

    private fun formatIndianGrouping(number: Long): String {
        val s = number.toString()
        if (s.length <= 3) return s
        val lastThree = s.substring(s.length - 3)
        val remaining = s.substring(0, s.length - 3)
        val sb = StringBuilder()
        var i = remaining.length
        while (i > 2) {
            sb.insert(0, ",${remaining.substring(i - 2, i)}")
            i -= 2
        }
        if (i > 0) sb.insert(0, remaining.substring(0, i))
        return "$sb,$lastThree"
    }

    fun formatDateTime(millis: Long): String =
        SimpleDateFormat("d MMM yyyy, h:mm a", inrLocale).format(Date(millis))

    fun formatShortDate(millis: Long): String =
        SimpleDateFormat("d MMM", inrLocale).format(Date(millis))

    fun formatMediumDate(millis: Long): String =
        SimpleDateFormat("EEE, d MMM yyyy", inrLocale).format(Date(millis))

    fun formatTime(millis: Long): String =
        SimpleDateFormat("h:mm a", inrLocale).format(Date(millis))

    fun formatDayMonth(millis: Long): String =
        SimpleDateFormat("d MMM, h:mm a", inrLocale).format(Date(millis))

    fun formatMonthYear(millis: Long): String =
        SimpleDateFormat("MMMM yyyy", inrLocale).format(Date(millis))
}

package com.example.domain

import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Locale

data class CsvPreviewRow(
    val rowIndex: Int,
    val sourceRowId: String,
    val dateMillis: Long,
    val description: String,
    val amountMinorUnits: Long,
    val type: TransactionType,
    val reference: String,
    val paymentMethod: PaymentMethod,
    val channel: PurchaseChannel
)

data class CsvParseResult(
    val headers: List<String>,
    val rows: List<CsvPreviewRow>,
    val skippedRows: Int,
    val errorMessage: String? = null
)

/**
 * Parses bank statement CSV files selected via Android SAF document picker.
 * Auto-detects common Indian bank statement column names (Date, Narration/Description, Debit, Credit, Amount, Ref).
 */
object CsvStatementParser {
    private val dateFormats = listOf(
        "dd/MM/yyyy", "dd-MM-yyyy", "yyyy-MM-dd", "dd/MM/yy", "dd MMM yyyy", "d MMM yyyy"
    ).map { SimpleDateFormat(it, Locale("en", "IN")).apply { isLenient = false } }

    fun parseCsv(content: String, fileTag: String): CsvParseResult {
        val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size < 2) {
            return CsvParseResult(emptyList(), emptyList(), 0, "CSV needs a header row and at least one transaction row.")
        }

        val headers = splitCsvLine(lines.first()).map { it.trim() }
        val lowerHeaders = headers.map { it.lowercase(Locale.ROOT) }

        val dateIdx = lowerHeaders.indexOfFirst { it.contains("date") }
        val descIdx = lowerHeaders.indexOfFirst {
            it.contains("desc") || it.contains("narration") || it.contains("merchant") || it.contains("particular") || it.contains("detail")
        }
        val debitIdx = lowerHeaders.indexOfFirst { it.contains("debit") || it.contains("withdrawal") || it == "dr" }
        val creditIdx = lowerHeaders.indexOfFirst { it.contains("credit") || it.contains("deposit") || it == "cr" }
        val amountIdx = lowerHeaders.indexOfFirst { it.contains("amount") }
        val typeIdx = lowerHeaders.indexOfFirst { it == "type" || it.contains("dr/cr") }
        val refIdx = lowerHeaders.indexOfFirst { it.contains("ref") || it.contains("utr") || it.contains("chq") || it.contains("id") }

        if (dateIdx < 0 || (debitIdx < 0 && creditIdx < 0 && amountIdx < 0)) {
            return CsvParseResult(
                headers, emptyList(), 0,
                "Could not find Date and Amount/Debit/Credit columns."
            )
        }

        val rows = mutableListOf<CsvPreviewRow>()
        var skipped = 0

        for (i in 1 until lines.size) {
            val cols = splitCsvLine(lines[i])
            val dateStr = cols.getOrNull(dateIdx)?.trim().orEmpty()
            val dateMillis = parseDate(dateStr) ?: run {
                skipped++
                continue
            }

            val debitVal = if (debitIdx >= 0) parseMinor(cols.getOrNull(debitIdx)) else null
            val creditVal = if (creditIdx >= 0) parseMinor(cols.getOrNull(creditIdx)) else null
            val amtVal = if (amountIdx >= 0) parseMinor(cols.getOrNull(amountIdx)) else null

            val (amountMinor, type) = when {
                debitVal != null && debitVal > 0 -> debitVal to TransactionType.EXPENSE
                creditVal != null && creditVal > 0 -> creditVal to TransactionType.INCOME
                amtVal != null && amtVal != 0L -> {
                    val rawType = if (typeIdx >= 0) cols.getOrNull(typeIdx)?.lowercase(Locale.ROOT).orEmpty() else ""
                    val isCredit = rawType.contains("cr") || rawType.contains("income") || amtVal > 0 && rawType.contains("credit")
                    val absAmt = kotlin.math.abs(amtVal)
                    val resolvedType = if (isCredit || (amtVal > 0 && rawType.isEmpty() && descIdx >= 0 && cols.getOrNull(descIdx)?.contains("salary", true) == true)) {
                        TransactionType.INCOME
                    } else {
                        TransactionType.EXPENSE
                    }
                    absAmt to resolvedType
                }
                else -> {
                    skipped++
                    continue
                }
            }

            val desc = if (descIdx >= 0) cols.getOrNull(descIdx)?.trim().orEmpty().ifBlank { "Statement item" } else "Statement item"
            val ref = if (refIdx >= 0) cols.getOrNull(refIdx)?.trim().orEmpty() else ""
            val lowerDesc = desc.lowercase(Locale.ROOT)
            val method = when {
                lowerDesc.contains("upi") -> PaymentMethod.UPI
                lowerDesc.contains("neft") || lowerDesc.contains("imps") || lowerDesc.contains("rtgs") -> PaymentMethod.BANK_TRANSFER
                lowerDesc.contains("atm") -> PaymentMethod.DEBIT_CARD
                lowerDesc.contains("pos") -> PaymentMethod.DEBIT_CARD
                lowerDesc.contains("card") -> PaymentMethod.CREDIT_CARD
                else -> PaymentMethod.UNKNOWN
            }
            val finalType = if (lowerDesc.contains("atm")) TransactionType.CASH_WITHDRAWAL else type
            val channel = if (finalType == TransactionType.CASH_WITHDRAWAL) PurchaseChannel.CASH else PurchaseChannel.UNKNOWN

            rows.add(
                CsvPreviewRow(
                    rowIndex = i,
                    sourceRowId = "${fileTag}_row_${i}_${ref.ifBlank { dateMillis.toString() }}",
                    dateMillis = dateMillis,
                    description = desc,
                    amountMinorUnits = amountMinor,
                    type = finalType,
                    reference = ref,
                    paymentMethod = method,
                    channel = channel
                )
            )
        }

        return CsvParseResult(headers, rows, skipped)
    }

    private fun parseDate(raw: String): Long? {
        val trimmed = raw.trim()
        for (fmt in dateFormats) {
            runCatching { return fmt.parse(trimmed)?.time }
        }
        return null
    }

    private fun parseMinor(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(",", "").replace("₹", "").replace("Rs.", "", true).trim()
        val isNeg = cleaned.startsWith("-")
        val absStr = cleaned.removePrefix("-").removePrefix("+")
        val minor = CurrencyFormatter.parseRupeesToMinorUnits(absStr) ?: return null
        return if (isNeg) -minor else minor
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
        }
        out.add(cur.toString())
        return out
    }
}

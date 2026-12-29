package com.example.domain

import com.example.data.db.TransactionEntity
import java.util.Locale
import kotlin.math.abs

enum class MatchOutcome {
    EXACT_MATCH,
    LIKELY_MATCH,
    NO_MATCH
}

data class DuplicateMatchResult(
    val existingTransactionId: String?,
    val outcome: MatchOutcome,
    val score: Float,
    val reason: String?
)

/**
 * Weighted cross-source duplicate matcher.
 * Never auto-merges two records solely because their amounts are equal.
 */
object DuplicateMatcher {
    private const val ONE_HOUR_MS = 3_600_000L
    private const val ONE_DAY_MS = 86_400_000L

    fun findBestMatch(
        amountMinorUnits: Long,
        currencyCode: String,
        transactionAt: Long,
        merchantName: String,
        referenceNumber: String,
        accountLabel: String,
        existingTransactions: List<TransactionEntity>,
        existingReferences: Map<String, Set<String>>
    ): DuplicateMatchResult {
        var bestTxn: TransactionEntity? = null
        var bestScore = 0f
        var bestReason: String? = null
        var exactRefMatch = false

        val cleanMerchant = normalizeName(merchantName)
        val cleanRef = referenceNumber.trim().uppercase(Locale.ROOT)
        val acctSuffix = extractLast4Digits(accountLabel)

        for (candidate in existingTransactions) {
            if (candidate.isDeleted) continue
            if (candidate.currencyCode != currencyCode) continue
            if (candidate.amountMinorUnits != amountMinorUnits) continue

            val timeDiff = abs(candidate.transactionAt - transactionAt)
            if (timeDiff > 2 * ONE_DAY_MS) continue

            var score = 0f
            val reasons = mutableListOf<String>()

            // Amount match alone is NOT enough — contributes 0.25 base
            score += 0.25f

            // Reference number match is strongest deterministic signal
            val candidateRefs = existingReferences[candidate.id].orEmpty()
            if (cleanRef.length >= 6 && candidateRefs.any { it.equals(cleanRef, true) }) {
                score += 0.65f
                exactRefMatch = true
                reasons.add("matching reference $cleanRef")
            }

            // Time proximity
            when {
                timeDiff <= 10 * 60_000L -> {
                    score += 0.30f
                    reasons.add("within 10 min")
                }
                timeDiff <= ONE_HOUR_MS -> {
                    score += 0.22f
                    reasons.add("within 1 hour")
                }
                timeDiff <= ONE_DAY_MS -> {
                    score += 0.12f
                    reasons.add("same day")
                }
            }

            // Merchant similarity
            val candidateMerchant = normalizeName(candidate.merchantDisplayName)
            val sim = tokenSimilarity(cleanMerchant, candidateMerchant)
            if (sim >= 0.6f) {
                score += 0.25f
                reasons.add("matching merchant")
            } else if (sim >= 0.3f) {
                score += 0.12f
                reasons.add("similar merchant")
            }

            // Account suffix
            val candSuffix = extractLast4Digits(candidate.accountLabel)
            if (acctSuffix != null && candSuffix != null && acctSuffix == candSuffix) {
                score += 0.10f
                reasons.add("same account")
            }

            if (score > bestScore) {
                bestScore = score
                bestTxn = candidate
                bestReason = reasons.joinToString(", ")
            }
        }

        val cappedScore = bestScore.coerceIn(0f, 1f)
        val outcome = when {
            bestTxn == null -> MatchOutcome.NO_MATCH
            exactRefMatch || cappedScore >= 0.85f -> MatchOutcome.EXACT_MATCH
            cappedScore >= 0.58f -> MatchOutcome.LIKELY_MATCH
            else -> MatchOutcome.NO_MATCH
        }

        return DuplicateMatchResult(
            existingTransactionId = if (outcome == MatchOutcome.NO_MATCH) null else bestTxn?.id,
            outcome = outcome,
            score = cappedScore,
            reason = if (outcome == MatchOutcome.NO_MATCH) null else "Matched by $bestReason"
        )
    }

    private fun normalizeName(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\b(pvt|ltd|india|pay|upi|order|payments|services|inc)\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun tokenSimilarity(a: String, b: String): Float {
        if (a.isBlank() || b.isBlank()) return 0f
        if (a == b || a.contains(b) || b.contains(a)) return 1f
        val setA = a.split(" ").filter { it.length >= 2 }.toSet()
        val setB = b.split(" ").filter { it.length >= 2 }.toSet()
        if (setA.isEmpty() || setB.isEmpty()) return 0f
        val intersect = setA.intersect(setB).size.toFloat()
        val union = setA.union(setB).size.toFloat()
        return if (union == 0f) 0f else intersect / union
    }

    private fun extractLast4Digits(label: String): String? {
        val m = Regex("""(\d{4})$""").find(label.trim())
        return m?.groupValues?.getOrNull(1)
    }
}

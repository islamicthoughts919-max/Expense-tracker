package com.example.domain

import com.example.data.db.TransactionEntity
import java.util.Locale
import kotlin.math.abs

data class SimilarMatch(
    val transaction: TransactionEntity,
    val score: Float,
    val reason: String
)

/**
 * Finds other transactions that look like the one the user just categorized
 * (same merchant, shared meaningful keywords, and/or recurring similar amount),
 * so the app can ask "Apply to all N similar & remember for future?".
 */
object SimilarTransactionMatcher {

    private val noiseWords = setOf(
        "upi", "vpa", "imps", "neft", "rtgs", "pos", "ecom", "ref", "utr", "rrn", "txn",
        "debited", "credited", "paid", "sent", "received", "spent", "from", "towards",
        "your", "account", "bank", "card", "hdfc", "icici", "sbi", "axis", "kotak",
        "idfc", "yes", "indusind", "pnb", "bob", "canara", "federal", "rbl", "hsbc",
        "india", "pvt", "ltd", "limited", "private", "llp", "online", "payment",
        "payments", "services", "service", "solutions", "avl", "avail", "bal", "balance",
        "info", "via", "using", "not", "you", "call", "sms", "date", "inr", "rs",
        "hyderabad", "secunderabad", "telangana", "bengaluru", "bangalore", "mumbai",
        "delhi", "chennai", "unknown", "merchant", "manual", "entry", "debit", "credit",
        "pay", "transfer", "transferred", "bill", "auto", "order", "purchase"
    )

    fun normalizeMerchantKey(raw: String): String {
        return raw.lowercase(Locale.ROOT)
            .replace(Regex("""\b\d+\b"""), " ")
            .replace(Regex("""[^a-z\s]"""), " ")
            .split(Regex("""\s+"""))
            .filter { it.length >= 2 && it !in noiseWords }
            .joinToString(" ")
            .trim()
    }

    fun extractTokens(raw: String): Set<String> {
        return normalizeMerchantKey(raw)
            .split(" ")
            .filter { it.length >= 3 }
            .toSet()
    }

    /**
     * Suggests a concise, reusable merchant_rules pattern (uppercase) from a transaction
     * so future SMS / CSV imports auto-categorize cleanly.
     */
    fun extractSuggestedRulePattern(merchant: String, description: String = ""): String {
        val cleanMerchant = normalizeMerchantKey(merchant)
        if (cleanMerchant.length >= 3) {
            return cleanMerchant.uppercase(Locale.ROOT).take(24).trim()
        }
        val descTokens = extractTokens(description).take(2)
        if (descTokens.isNotEmpty()) {
            return descTokens.joinToString(" ").uppercase(Locale.ROOT).take(24).trim()
        }
        return merchant.trim().uppercase(Locale.ROOT).take(24)
    }

    /**
     * Returns active transactions similar to [target] that do NOT already share the
     * exact same [newType], [newCategoryId], and [newSubcategoryId].
     */
    fun findSimilar(
        target: TransactionEntity,
        allTransactions: List<TransactionEntity>,
        newType: String,
        newCategoryId: String?,
        newSubcategoryId: String?
    ): List<SimilarMatch> {
        val targetMerchantKey = normalizeMerchantKey(target.merchantDisplayName)
        val targetTokens = extractTokens(target.merchantDisplayName) + extractTokens(target.description).take(3)
        val targetAmt = target.amountMinorUnits

        return allTransactions.mapNotNull { candidate ->
            if (candidate.id == target.id || candidate.isDeleted) return@mapNotNull null

            // Skip items that already match the user's new classification
            val alreadySame = candidate.transactionType == newType &&
                candidate.categoryId == newCategoryId &&
                candidate.subcategoryId == newSubcategoryId
            if (alreadySame) return@mapNotNull null

            val candMerchantKey = normalizeMerchantKey(candidate.merchantDisplayName)
            val candTokens = extractTokens(candidate.merchantDisplayName) + extractTokens(candidate.description).take(3)

            var score = 0f
            val reasons = mutableListOf<String>()

            // 1. Exact or substring normalized merchant name match
            val exactMerchant = targetMerchantKey.length >= 3 && targetMerchantKey == candMerchantKey
            val containsMerchant = targetMerchantKey.length >= 4 && candMerchantKey.length >= 4 &&
                (candMerchantKey.contains(targetMerchantKey) || targetMerchantKey.contains(candMerchantKey))

            if (exactMerchant) {
                score += 0.68f
                reasons.add("Same merchant")
            } else if (containsMerchant) {
                score += 0.56f
                reasons.add("Similar merchant")
            } else {
                // 2. Meaningful token overlap (e.g., "GOLD", "CHICKEN", "JAR", "YASHODA")
                val shared = targetTokens.intersect(candTokens)
                if (shared.isNotEmpty()) {
                    val overlapRatio = shared.size.toFloat() / minOf(targetTokens.size, candTokens.size).coerceAtLeast(1)
                    if (shared.size >= 2 || (shared.size == 1 && shared.first().length >= 4 && overlapRatio >= 0.5f)) {
                        score += (0.42f + 0.14f * overlapRatio).coerceAtMost(0.6f)
                        reasons.add("Matches \"${shared.first()}\"")
                    }
                }
            }

            if (score <= 0f) return@mapNotNull null

            // 3. Amount similarity boost (ideal for daily ₹100 gold / recurring ₹500 milk / SIP)
            val amtDiffRatio = if (targetAmt > 0L) abs(candidate.amountMinorUnits - targetAmt).toFloat() / targetAmt else 1f
            if (amtDiffRatio == 0f) {
                score += 0.25f
                reasons.add("exact amount")
            } else if (amtDiffRatio <= 0.25f) {
                score += 0.18f
                reasons.add("similar amount")
            }

            if (score >= 0.55f) {
                SimilarMatch(
                    transaction = candidate,
                    score = score.coerceAtMost(0.99f),
                    reason = reasons.joinToString(" • ")
                )
            } else {
                null
            }
        }.sortedByDescending { it.score }
    }
}

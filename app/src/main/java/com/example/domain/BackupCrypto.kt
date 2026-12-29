package com.example.domain

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.FieldOverrideEntity
import com.example.data.db.IgnoredSourceEntity
import com.example.data.db.MerchantRuleEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.TransactionEditHistoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSourceEntity
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class LocalBackupSnapshot(
    val exportedAt: Long,
    val transactions: List<TransactionEntity>,
    val sources: List<TransactionSourceEntity>,
    val overrides: List<FieldOverrideEntity>,
    val categories: List<CategoryEntity>,
    val rules: List<MerchantRuleEntity>,
    val splits: List<SplitAllocationEntity>,
    val history: List<TransactionEditHistoryEntity>,
    val ignoredSources: List<IgnoredSourceEntity>,
    val budgets: List<BudgetEntity>
)

/**
 * Uses Android Keystore AES-256-GCM to encrypt and decrypt local app backups.
 * Keys remain hardware-backed / inside Android Keystore and are never hardcoded.
 */
object BackupCrypto {
    private const val KEY_ALIAS = "expenselens_backup_aes_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun encryptBackup(snapshot: LocalBackupSnapshot): String {
        val json = serializeSnapshot(snapshot)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(json.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        return JSONObject()
            .put("format", "EXPENSELENS_ENC_BACKUP_V1")
            .put("alg", "AES-256-GCM")
            .put("iv", iv)
            .put("payload", ct)
            .toString()
    }

    fun decryptBackup(encoded: String): LocalBackupSnapshot {
        val wrapper = JSONObject(encoded)
        require(wrapper.getString("format") == "EXPENSELENS_ENC_BACKUP_V1") {
            "Unrecognised backup file format"
        }
        val iv = Base64.decode(wrapper.getString("iv"), Base64.NO_WRAP)
        val payload = Base64.decode(wrapper.getString("payload"), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val jsonStr = String(cipher.doFinal(payload), Charsets.UTF_8)
        return deserializeSnapshot(jsonStr)
    }

    fun buildCsvExport(
        transactions: List<TransactionEntity>,
        categoryNames: Map<String, String>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("ID,Date,Type,Amount,Currency,Merchant,MerchantType,Category,Subcategory,Channel,PaymentMethod,Account,Source,ReviewStatus,Description,Notes,Tags")
        for (t in transactions.sortedByDescending { it.transactionAt }) {
            val cols = listOf(
                t.id,
                CurrencyFormatter.formatDateTime(t.transactionAt),
                t.transactionType,
                CurrencyFormatter.formatRupeesPlain(t.amountMinorUnits),
                t.currencyCode,
                t.merchantDisplayName,
                t.merchantType,
                t.categoryId?.let { categoryNames[it] } ?: "Uncategorised",
                t.subcategoryId?.let { categoryNames[it] }.orEmpty(),
                t.purchaseChannel,
                t.paymentMethod,
                t.accountLabel,
                t.primarySource,
                t.reviewStatus,
                t.description,
                t.notes,
                t.tagsCsv
            )
            sb.appendLine(cols.joinToString(",") { escapeCsv(it) })
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
        return if (needsQuotes) "\"${value.replace("\"", "\"\"")}\"" else value
    }

    private fun serializeSnapshot(s: LocalBackupSnapshot): String {
        val root = JSONObject()
        root.put("exportedAt", s.exportedAt)

        root.put("transactions", JSONArray().apply {
            s.transactions.forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("amountMinorUnits", t.amountMinorUnits)
                    put("currencyCode", t.currencyCode)
                    put("transactionType", t.transactionType)
                    put("categoryId", t.categoryId ?: JSONObject.NULL)
                    put("subcategoryId", t.subcategoryId ?: JSONObject.NULL)
                    put("merchantDisplayName", t.merchantDisplayName)
                    put("merchantType", t.merchantType)
                    put("purchaseChannel", t.purchaseChannel)
                    put("paymentMethod", t.paymentMethod)
                    put("accountLabel", t.accountLabel)
                    put("transactionAt", t.transactionAt)
                    put("detectedAt", t.detectedAt)
                    put("description", t.description)
                    put("notes", t.notes)
                    put("tagsCsv", t.tagsCsv)
                    put("primarySource", t.primarySource)
                    put("reviewStatus", t.reviewStatus)
                    put("reviewReason", t.reviewReason ?: JSONObject.NULL)
                    put("parseConfidence", t.parseConfidence.toDouble())
                    put("duplicateCandidateOfId", t.duplicateCandidateOfId ?: JSONObject.NULL)
                    put("isExcludedFromAnalytics", t.isExcludedFromAnalytics)
                    put("isDeleted", t.isDeleted)
                    put("deletedAt", t.deletedAt ?: JSONObject.NULL)
                    put("isSampleData", t.isSampleData)
                    put("createdAt", t.createdAt)
                    put("updatedAt", t.updatedAt)
                })
            }
        })

        root.put("categories", JSONArray().apply {
            s.categories.forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("parentCategoryId", c.parentCategoryId ?: JSONObject.NULL)
                    put("iconKey", c.iconKey)
                    put("colorKey", c.colorKey)
                    put("sortOrder", c.sortOrder)
                    put("isArchived", c.isArchived)
                    put("isSystemDefault", c.isSystemDefault)
                })
            }
        })

        root.put("rules", JSONArray().apply {
            s.rules.forEach { r ->
                put(JSONObject().apply {
                    put("id", r.id)
                    put("matchPattern", r.matchPattern)
                    put("canonicalMerchantName", r.canonicalMerchantName ?: JSONObject.NULL)
                    put("categoryId", r.categoryId ?: JSONObject.NULL)
                    put("subcategoryId", r.subcategoryId ?: JSONObject.NULL)
                    put("merchantType", r.merchantType ?: JSONObject.NULL)
                    put("purchaseChannel", r.purchaseChannel ?: JSONObject.NULL)
                    put("paymentMethod", r.paymentMethod ?: JSONObject.NULL)
                    put("enabled", r.enabled)
                })
            }
        })

        root.put("splits", JSONArray().apply {
            s.splits.forEach { sp ->
                put(JSONObject().apply {
                    put("id", sp.id)
                    put("transactionId", sp.transactionId)
                    put("categoryId", sp.categoryId)
                    put("subcategoryId", sp.subcategoryId ?: JSONObject.NULL)
                    put("amountMinorUnits", sp.amountMinorUnits)
                    put("notes", sp.notes)
                })
            }
        })

        root.put("budgets", JSONArray().apply {
            s.budgets.forEach { b ->
                put(JSONObject().apply {
                    put("categoryId", b.categoryId)
                    put("monthlyLimitMinorUnits", b.monthlyLimitMinorUnits)
                    put("enabled", b.enabled)
                })
            }
        })

        root.put("sources", JSONArray().apply {
            s.sources.forEach { src ->
                put(JSONObject().apply {
                    put("id", src.id)
                    put("transactionId", src.transactionId)
                    put("sourceType", src.sourceType)
                    put("sourceItemId", src.sourceItemId)
                    put("sourceTimestamp", src.sourceTimestamp)
                    put("sourceSenderOrLabel", src.sourceSenderOrLabel)
                    put("sourceDescriptionSnippet", src.sourceDescriptionSnippet)
                    put("sourceReferenceNumber", src.sourceReferenceNumber)
                    put("parseConfidence", src.parseConfidence.toDouble())
                })
            }
        })

        root.put("overrides", JSONArray().apply {
            s.overrides.forEach { ov ->
                put(JSONObject().apply {
                    put("transactionId", ov.transactionId)
                    put("fieldName", ov.fieldName)
                    put("detectedValue", ov.detectedValue)
                    put("currentValue", ov.currentValue)
                    put("isUserOverridden", ov.isUserOverridden)
                    put("changeOrigin", ov.changeOrigin)
                })
            }
        })

        return root.toString()
    }

    private fun deserializeSnapshot(jsonStr: String): LocalBackupSnapshot {
        val root = JSONObject(jsonStr)
        val txns = mutableListOf<TransactionEntity>()
        root.optJSONArray("transactions")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                txns.add(
                    TransactionEntity(
                        id = o.getString("id"),
                        amountMinorUnits = o.getLong("amountMinorUnits"),
                        currencyCode = o.optString("currencyCode", "INR"),
                        transactionType = o.optString("transactionType", "EXPENSE"),
                        categoryId = o.optNullableString("categoryId"),
                        subcategoryId = o.optNullableString("subcategoryId"),
                        merchantDisplayName = o.optString("merchantDisplayName", "Unknown"),
                        merchantType = o.optString("merchantType", "UNKNOWN"),
                        purchaseChannel = o.optString("purchaseChannel", "UNKNOWN"),
                        paymentMethod = o.optString("paymentMethod", "UNKNOWN"),
                        accountLabel = o.optString("accountLabel", ""),
                        transactionAt = o.getLong("transactionAt"),
                        detectedAt = o.optLong("detectedAt", o.getLong("transactionAt")),
                        description = o.optString("description", ""),
                        notes = o.optString("notes", ""),
                        tagsCsv = o.optString("tagsCsv", ""),
                        primarySource = o.optString("primarySource", "MANUAL"),
                        reviewStatus = o.optString("reviewStatus", "CONFIRMED"),
                        reviewReason = o.optNullableString("reviewReason"),
                        parseConfidence = o.optDouble("parseConfidence", 1.0).toFloat(),
                        duplicateCandidateOfId = o.optNullableString("duplicateCandidateOfId"),
                        isExcludedFromAnalytics = o.optBoolean("isExcludedFromAnalytics", false),
                        isDeleted = o.optBoolean("isDeleted", false),
                        deletedAt = if (o.isNull("deletedAt")) null else o.optLong("deletedAt"),
                        isSampleData = o.optBoolean("isSampleData", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        }

        val cats = mutableListOf<CategoryEntity>()
        root.optJSONArray("categories")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                cats.add(
                    CategoryEntity(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        parentCategoryId = o.optNullableString("parentCategoryId"),
                        iconKey = o.optString("iconKey", "category"),
                        colorKey = o.optString("colorKey", "slate"),
                        sortOrder = o.optInt("sortOrder", i),
                        isArchived = o.optBoolean("isArchived", false),
                        isSystemDefault = o.optBoolean("isSystemDefault", false)
                    )
                )
            }
        }

        val rules = mutableListOf<MerchantRuleEntity>()
        root.optJSONArray("rules")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                rules.add(
                    MerchantRuleEntity(
                        id = o.getString("id"),
                        matchPattern = o.getString("matchPattern"),
                        canonicalMerchantName = o.optNullableString("canonicalMerchantName"),
                        categoryId = o.optNullableString("categoryId"),
                        subcategoryId = o.optNullableString("subcategoryId"),
                        merchantType = o.optNullableString("merchantType"),
                        purchaseChannel = o.optNullableString("purchaseChannel"),
                        paymentMethod = o.optNullableString("paymentMethod"),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        }

        val splits = mutableListOf<SplitAllocationEntity>()
        root.optJSONArray("splits")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                splits.add(
                    SplitAllocationEntity(
                        id = o.getString("id"),
                        transactionId = o.getString("transactionId"),
                        categoryId = o.getString("categoryId"),
                        subcategoryId = o.optNullableString("subcategoryId"),
                        amountMinorUnits = o.getLong("amountMinorUnits"),
                        notes = o.optString("notes", "")
                    )
                )
            }
        }

        val budgets = mutableListOf<BudgetEntity>()
        root.optJSONArray("budgets")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                budgets.add(
                    BudgetEntity(
                        categoryId = o.getString("categoryId"),
                        monthlyLimitMinorUnits = o.getLong("monthlyLimitMinorUnits"),
                        enabled = o.optBoolean("enabled", true)
                    )
                )
            }
        }

        val sources = mutableListOf<TransactionSourceEntity>()
        root.optJSONArray("sources")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                sources.add(
                    TransactionSourceEntity(
                        id = o.getString("id"),
                        transactionId = o.getString("transactionId"),
                        sourceType = o.getString("sourceType"),
                        sourceItemId = o.getString("sourceItemId"),
                        sourceTimestamp = o.getLong("sourceTimestamp"),
                        sourceSenderOrLabel = o.optString("sourceSenderOrLabel", ""),
                        sourceDescriptionSnippet = o.optString("sourceDescriptionSnippet", ""),
                        sourceReferenceNumber = o.optString("sourceReferenceNumber", ""),
                        parseConfidence = o.optDouble("parseConfidence", 1.0).toFloat()
                    )
                )
            }
        }

        val overrides = mutableListOf<FieldOverrideEntity>()
        root.optJSONArray("overrides")?.let { arr ->
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                overrides.add(
                    FieldOverrideEntity(
                        transactionId = o.getString("transactionId"),
                        fieldName = o.getString("fieldName"),
                        detectedValue = o.getString("detectedValue"),
                        currentValue = o.getString("currentValue"),
                        isUserOverridden = o.getBoolean("isUserOverridden"),
                        changeOrigin = o.optString("changeOrigin", "USER")
                    )
                )
            }
        }

        return LocalBackupSnapshot(
            exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
            transactions = txns,
            sources = sources,
            overrides = overrides,
            categories = cats,
            rules = rules,
            splits = splits,
            history = emptyList(),
            ignoredSources = emptyList(),
            budgets = budgets
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }
}

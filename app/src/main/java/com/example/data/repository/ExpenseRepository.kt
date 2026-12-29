package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.db.BillReminderEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
import com.example.data.db.DefaultData
import com.example.data.db.ExpenseDatabase
import com.example.data.db.FieldOverrideEntity
import com.example.data.db.IgnoredSourceEntity
import com.example.data.db.MerchantRuleEntity
import com.example.data.db.SplitAllocationEntity
import com.example.data.db.SyncLogEntity
import com.example.data.db.SyncStateEntity
import com.example.data.db.TransactionEditHistoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.db.TransactionSourceEntity
import com.example.data.model.AccountType
import com.example.data.model.ChangeOrigin
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.SourceType
import com.example.data.model.TransactionType
import com.example.data.model.BillFrequency
import com.example.domain.BackupCrypto
import com.example.domain.BillSmsDetector
import com.example.domain.CsvPreviewRow
import com.example.domain.DetectedBillAlert
import com.example.domain.DuplicateMatcher
import com.example.domain.LocalBackupSnapshot
import com.example.domain.MatchOutcome
import com.example.domain.ParsedSmsCandidate
import com.example.domain.RecurringCandidate
import com.example.domain.SmsParser
import com.example.domain.TransactionClassifier
import kotlinx.coroutines.flow.Flow
import java.util.Calendar
import java.util.UUID

data class IngestResult(
    val created: Int = 0,
    val matched: Int = 0,
    val duplicatesIgnored: Int = 0,
    val needsReview: Int = 0,
    val skippedIgnored: Int = 0
)

class ExpenseRepository(private val db: ExpenseDatabase) {
    val activeTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeActive()
    val deletedTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeDeleted()
    val categories: Flow<List<CategoryEntity>> = db.categoryDao().observeAll()
    val merchantRules: Flow<List<MerchantRuleEntity>> = db.merchantRuleDao().observeAll()
    val syncStates: Flow<List<SyncStateEntity>> = db.syncDao().observeStates()
    val syncLogs: Flow<List<SyncLogEntity>> = db.syncDao().observeLogs()
    val allSplits: Flow<List<SplitAllocationEntity>> = db.splitDao().observeAll()
    val budgets: Flow<List<BudgetEntity>> = db.budgetDao().observeAll()
    val billReminders: Flow<List<BillReminderEntity>> = db.billReminderDao().observeAll()
    val ignoredSources: Flow<List<IgnoredSourceEntity>> = db.ignoredSourceDao().observeAll()

    fun observeTransaction(id: String): Flow<TransactionEntity?> = db.transactionDao().observeById(id)
    fun observeSources(txnId: String): Flow<List<TransactionSourceEntity>> = db.sourceDao().observeForTransaction(txnId)
    fun observeOverrides(txnId: String): Flow<List<FieldOverrideEntity>> = db.fieldOverrideDao().observeForTransaction(txnId)
    fun observeEditHistory(txnId: String): Flow<List<TransactionEditHistoryEntity>> = db.editHistoryDao().observeForTransaction(txnId)
    fun observeSplits(txnId: String): Flow<List<SplitAllocationEntity>> = db.splitDao().observeForTransaction(txnId)

    suspend fun ensureDefaultsSeeded() {
        db.withTransaction {
            val existingCatIds = db.categoryDao().getAll().map { it.id }.toSet()
            val missingDefaultCats = DefaultData.defaultCategories().filter { it.id !in existingCatIds }
            if (missingDefaultCats.isNotEmpty()) {
                db.categoryDao().upsertAll(missingDefaultCats)
            }
            if (db.merchantRuleDao().getAll().isEmpty()) {
                db.merchantRuleDao().upsertAll(DefaultData.defaultMerchantRules())
            }
            if (db.syncDao().getAllStates().isEmpty()) {
                DefaultData.defaultSyncStates().forEach { db.syncDao().upsertState(it) }
            }
            // Do NOT auto-seed sample transactions or sample budgets; start clean!
        }
    }

    suspend fun upsertBillReminder(entity: BillReminderEntity) {
        db.billReminderDao().upsert(entity.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteBillReminder(id: String) {
        db.billReminderDao().deleteById(id)
    }

    suspend fun markBillPaid(id: String) {
        val current = db.billReminderDao().getById(id) ?: return
        val now = System.currentTimeMillis()
        val freq = runCatching { BillFrequency.valueOf(current.frequency) }.getOrDefault(BillFrequency.MONTHLY)
        val nextDue = Calendar.getInstance().apply {
            timeInMillis = maxOf(current.nextDueAt, now)
            when (freq) {
                BillFrequency.WEEKLY -> add(Calendar.DAY_OF_YEAR, 7)
                BillFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                BillFrequency.QUARTERLY -> add(Calendar.MONTH, 3)
                BillFrequency.YEARLY -> add(Calendar.YEAR, 1)
            }
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val newRemaining = current.remainingInstallments?.let { (it - 1).coerceAtLeast(0) }
        val completedEmi = newRemaining != null && newRemaining == 0
        db.billReminderDao().upsert(
            current.copy(
                nextDueAt = nextDue,
                isPaidThisCycle = false,
                lastPaidAt = now,
                remainingInstallments = newRemaining,
                enabled = if (completedEmi) false else current.enabled,
                updatedAt = now
            )
        )
    }

    suspend fun trackRecurringAsBill(candidate: RecurringCandidate) {
        val existing = db.billReminderDao().getAll()
        val match = existing.firstOrNull {
            it.title.equals(candidate.merchantName, ignoreCase = true)
        }
        if (match != null) return
        val cal = Calendar.getInstance().apply {
            timeInMillis = maxOf(candidate.nextEstimatedMillis, System.currentTimeMillis() + 86_400_000L)
            set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val freq = when (candidate.intervalDays) {
            in 1..10 -> BillFrequency.WEEKLY
            in 80..100 -> BillFrequency.QUARTERLY
            in 350..380 -> BillFrequency.YEARLY
            else -> BillFrequency.MONTHLY
        }
        db.billReminderDao().upsert(
            BillReminderEntity(
                id = "bill_${UUID.randomUUID().toString().take(10)}",
                title = candidate.merchantName,
                kind = candidate.kind.name,
                amountMinorUnits = candidate.averageAmountMinorUnits,
                frequency = freq.name,
                dueDayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                nextDueAt = cal.timeInMillis,
                accountLabel = candidate.accountLabel,
                categoryId = candidate.categoryId,
                remindDaysBefore = if (candidate.kind.name == "EMI" || candidate.kind.name == "CREDIT_CARD") 3 else 2,
                autoPay = candidate.autoPay,
                source = "AUTO_DETECTED"
            )
        )
    }

    suspend fun upsertDetectedBillAlerts(alerts: List<DetectedBillAlert>): Int {
        if (alerts.isEmpty()) return 0
        var saved = 0
        val existing = db.billReminderDao().getAll().toMutableList()
        for (alert in alerts) {
            val dup = existing.firstOrNull {
                it.title.equals(alert.title, ignoreCase = true) &&
                    kotlin.math.abs(it.nextDueAt - alert.dueAtMillis) <= 10L * 86_400_000L
            }
            if (dup != null) {
                // Refresh amount if SMS statement updated the due amount
                if (dup.amountMinorUnits != alert.amountMinorUnits || alert.dueAtMillis > dup.nextDueAt) {
                    val updated = dup.copy(
                        amountMinorUnits = alert.amountMinorUnits,
                        nextDueAt = alert.dueAtMillis,
                        autoPay = dup.autoPay || alert.autoPay,
                        updatedAt = System.currentTimeMillis()
                    )
                    db.billReminderDao().upsert(updated)
                }
            } else {
                val created = BillSmsDetector.toEntity(alert)
                db.billReminderDao().upsert(created)
                existing.add(created)
                saved++
            }
        }
        return saved
    }

    suspend fun loadSampleData() {
        val seed = DefaultData.generateSampleSeed()
        db.withTransaction {
            db.transactionDao().upsertAll(seed.transactions)
            db.sourceDao().upsertAll(seed.sources)
            db.splitDao().upsertAll(seed.splits)
            db.fieldOverrideDao().upsertAll(seed.overrides)
        }
    }

    suspend fun removeSampleData() {
        db.transactionDao().deleteSampleData()
    }

    suspend fun createManualTransaction(
        amountMinorUnits: Long,
        type: TransactionType,
        categoryId: String?,
        subcategoryId: String?,
        merchantName: String,
        merchantType: MerchantType,
        channel: PurchaseChannel,
        paymentMethod: PaymentMethod,
        accountType: AccountType = AccountType.UNKNOWN,
        accountLabel: String,
        counterpartyAccount: String = "",
        transactionAt: Long,
        description: String,
        notes: String,
        tagsCsv: String
    ): String {
        val now = System.currentTimeMillis()
        val id = "txn_${UUID.randomUUID().toString().take(12)}"
        val resolvedCatId = if (type.hidesSpendingCategory) null else categoryId
        val resolvedSubId = if (type.hidesSpendingCategory) null else subcategoryId
        val resolvedMerchant = merchantName.ifBlank {
            when (type) {
                TransactionType.SELF_TRANSFER -> "Self Transfer"
                TransactionType.CARD_BILL_PAYMENT -> "Credit Card Bill Payment"
                else -> "Manual Entry"
            }
        }
        val entity = TransactionEntity(
            id = id,
            amountMinorUnits = amountMinorUnits,
            transactionType = type.name,
            categoryId = resolvedCatId,
            subcategoryId = resolvedSubId,
            merchantDisplayName = resolvedMerchant,
            merchantType = merchantType.name,
            purchaseChannel = channel.name,
            paymentMethod = paymentMethod.name,
            accountType = accountType.name,
            accountLabel = accountLabel.trim(),
            counterpartyAccount = counterpartyAccount.trim(),
            transactionAt = transactionAt,
            detectedAt = now,
            description = description.trim(),
            notes = notes.trim(),
            tagsCsv = tagsCsv.trim(),
            primarySource = SourceType.MANUAL.name,
            reviewStatus = ReviewStatus.CONFIRMED.name,
            parseConfidence = 1f,
            createdAt = now,
            updatedAt = now
        )
        db.withTransaction {
            db.transactionDao().upsert(entity)
            db.editHistoryDao().insert(
                TransactionEditHistoryEntity(
                    id = "hist_${UUID.randomUUID().toString().take(10)}",
                    transactionId = id,
                    fieldName = "created",
                    oldValue = "",
                    newValue = "${type.label} ${entity.merchantDisplayName}",
                    changedAt = now,
                    changeOrigin = ChangeOrigin.USER.name
                )
            )
            // Immediately check if this new manual entry completes a self-transfer or card-bill pair
            val allActive = db.transactionDao().getAllActive().toMutableList()
            val allSources = db.sourceDao().getAll()
            val refMap = allSources.groupBy { it.transactionId }
                .mapValues { (_, list) -> list.map { it.sourceReferenceNumber }.filter { it.isNotBlank() }.toSet() }
            val overridesByTxn = db.fieldOverrideDao().getAll().groupBy { it.transactionId }
                .mapValues { (_, list) -> list.filter { it.isUserOverridden }.map { it.fieldName }.toSet() }
            pairCrossAccountSelfTransfers(allActive, refMap, overridesByTxn, now)
        }
        return id
    }

    /**
     * Saves manual edits to an existing transaction, records field-level override provenance
     * so future syncs NEVER overwrite user corrections, and appends edit history entries.
     */
    suspend fun updateTransactionWithOverrides(
        updated: TransactionEntity,
        createRuleForMerchant: Boolean = false
    ) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val old = db.transactionDao().getById(updated.id) ?: return@withTransaction
            val existingOverrides = db.fieldOverrideDao().getForTransaction(updated.id).associateBy { it.fieldName }

            val trackedFields = listOf(
                Triple("amountMinorUnits", old.amountMinorUnits.toString(), updated.amountMinorUnits.toString()),
                Triple("transactionType", old.transactionType, updated.transactionType),
                Triple("categoryId", old.categoryId.orEmpty(), updated.categoryId.orEmpty()),
                Triple("subcategoryId", old.subcategoryId.orEmpty(), updated.subcategoryId.orEmpty()),
                Triple("merchantDisplayName", old.merchantDisplayName, updated.merchantDisplayName),
                Triple("merchantType", old.merchantType, updated.merchantType),
                Triple("purchaseChannel", old.purchaseChannel, updated.purchaseChannel),
                Triple("paymentMethod", old.paymentMethod, updated.paymentMethod),
                Triple("accountType", old.accountType, updated.accountType),
                Triple("accountLabel", old.accountLabel, updated.accountLabel),
                Triple("counterpartyAccount", old.counterpartyAccount, updated.counterpartyAccount),
                Triple("transactionAt", old.transactionAt.toString(), updated.transactionAt.toString()),
                Triple("description", old.description, updated.description),
                Triple("notes", old.notes, updated.notes),
                Triple("tagsCsv", old.tagsCsv, updated.tagsCsv)
            )

            val historyToInsert = mutableListOf<TransactionEditHistoryEntity>()
            val overridesToUpsert = mutableListOf<FieldOverrideEntity>()

            for ((field, oldVal, newVal) in trackedFields) {
                if (oldVal != newVal) {
                    val prevOv = existingOverrides[field]
                    val detectedOriginal = prevOv?.detectedValue ?: oldVal
                    overridesToUpsert.add(
                        FieldOverrideEntity(
                            transactionId = updated.id,
                            fieldName = field,
                            detectedValue = detectedOriginal,
                            currentValue = newVal,
                            isUserOverridden = true,
                            pendingSourceValue = prevOv?.pendingSourceValue,
                            lastChangedAt = now,
                            changeOrigin = ChangeOrigin.USER.name
                        )
                    )
                    historyToInsert.add(
                        TransactionEditHistoryEntity(
                            id = "hist_${UUID.randomUUID().toString().take(10)}",
                            transactionId = updated.id,
                            fieldName = field,
                            oldValue = oldVal,
                            newValue = newVal,
                            changedAt = now,
                            changeOrigin = ChangeOrigin.USER.name
                        )
                    )
                }
            }

            db.transactionDao().upsert(updated.copy(updatedAt = now, reviewStatus = ReviewStatus.CONFIRMED.name, reviewReason = null))
            if (overridesToUpsert.isNotEmpty()) db.fieldOverrideDao().upsertAll(overridesToUpsert)
            if (historyToInsert.isNotEmpty()) db.editHistoryDao().insertAll(historyToInsert)

            // If parent amount changed and splits existed, check if still valid; clear splits if mismatch to avoid bad math
            val existingSplits = db.splitDao().getForTransaction(updated.id)
            if (existingSplits.isNotEmpty() && existingSplits.sumOf { it.amountMinorUnits } != updated.amountMinorUnits) {
                db.splitDao().deleteForTransaction(updated.id)
            }

            if (createRuleForMerchant && updated.merchantDisplayName.isNotBlank()) {
                val pattern = com.example.domain.SimilarTransactionMatcher.extractSuggestedRulePattern(
                    updated.merchantDisplayName, updated.description
                )
                db.merchantRuleDao().upsert(
                    MerchantRuleEntity(
                        id = "rule_${UUID.randomUUID().toString().take(10)}",
                        matchPattern = pattern,
                        canonicalMerchantName = updated.merchantDisplayName.trim(),
                        transactionType = updated.transactionType,
                        categoryId = updated.categoryId,
                        subcategoryId = updated.subcategoryId,
                        merchantType = updated.merchantType,
                        purchaseChannel = updated.purchaseChannel,
                        paymentMethod = updated.paymentMethod.takeIf { it != PaymentMethod.UNKNOWN.name },
                        enabled = true,
                        createdAt = now
                    )
                )
            }
        }
    }

    /**
     * Applies the chosen category/type to the primary transaction AND any user-confirmed
     * similar transactions in a single atomic batch, recording override protection and
     * optionally saving a merchant rule so future SMS/CSV entries auto-categorize identically.
     */
    suspend fun bulkApplyCategoryAndRule(
        transactionIds: List<String>,
        type: TransactionType,
        categoryId: String?,
        subcategoryId: String?,
        saveRule: Boolean,
        rulePattern: String,
        canonicalMerchantName: String? = null
    ): Int {
        val now = System.currentTimeMillis()
        var updatedCount = 0
        val resolvedCat = if (type.hidesSpendingCategory) null else categoryId
        val resolvedSub = if (type.hidesSpendingCategory) null else subcategoryId

        db.withTransaction {
            for (id in transactionIds.distinct()) {
                val old = db.transactionDao().getById(id) ?: continue
                val existingOverrides = db.fieldOverrideDao().getForTransaction(id).associateBy { it.fieldName }
                val patched = old.copy(
                    transactionType = type.name,
                    categoryId = resolvedCat,
                    subcategoryId = resolvedSub,
                    reviewStatus = ReviewStatus.CONFIRMED.name,
                    reviewReason = null,
                    updatedAt = now
                )
                val tracked = listOf(
                    Triple("transactionType", old.transactionType, patched.transactionType),
                    Triple("categoryId", old.categoryId.orEmpty(), patched.categoryId.orEmpty()),
                    Triple("subcategoryId", old.subcategoryId.orEmpty(), patched.subcategoryId.orEmpty())
                )
                val overrides = mutableListOf<FieldOverrideEntity>()
                val history = mutableListOf<TransactionEditHistoryEntity>()
                for ((field, oldVal, newVal) in tracked) {
                    if (oldVal != newVal) {
                        val prev = existingOverrides[field]
                        overrides.add(
                            FieldOverrideEntity(
                                transactionId = id,
                                fieldName = field,
                                detectedValue = prev?.detectedValue ?: oldVal,
                                currentValue = newVal,
                                isUserOverridden = true,
                                pendingSourceValue = prev?.pendingSourceValue,
                                lastChangedAt = now,
                                changeOrigin = ChangeOrigin.USER.name
                            )
                        )
                        history.add(
                            TransactionEditHistoryEntity(
                                id = "hist_${UUID.randomUUID().toString().take(10)}",
                                transactionId = id,
                                fieldName = field,
                                oldValue = oldVal,
                                newValue = newVal,
                                changedAt = now,
                                changeOrigin = ChangeOrigin.USER.name
                            )
                        )
                    }
                }
                db.transactionDao().upsert(patched)
                if (overrides.isNotEmpty()) db.fieldOverrideDao().upsertAll(overrides)
                if (history.isNotEmpty()) db.editHistoryDao().insertAll(history)
                updatedCount++
            }

            if (saveRule && rulePattern.trim().length >= 3) {
                val normalizedPattern = rulePattern.trim().uppercase().take(24)
                val existingRule = db.merchantRuleDao().getAll()
                    .firstOrNull { it.matchPattern.equals(normalizedPattern, ignoreCase = true) }
                db.merchantRuleDao().upsert(
                    MerchantRuleEntity(
                        id = existingRule?.id ?: "rule_${UUID.randomUUID().toString().take(10)}",
                        matchPattern = normalizedPattern,
                        canonicalMerchantName = canonicalMerchantName?.takeIf { it.isNotBlank() } ?: existingRule?.canonicalMerchantName,
                        transactionType = type.name,
                        categoryId = resolvedCat,
                        subcategoryId = resolvedSub,
                        merchantType = existingRule?.merchantType,
                        purchaseChannel = existingRule?.purchaseChannel,
                        paymentMethod = existingRule?.paymentMethod,
                        enabled = true,
                        createdAt = existingRule?.createdAt ?: now
                    )
                )
            }
        }
        return updatedCount
    }

    suspend fun revertFieldToDetected(transactionId: String, fieldName: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val txn = db.transactionDao().getById(transactionId) ?: return@withTransaction
            val ov = db.fieldOverrideDao().getForTransaction(transactionId).firstOrNull { it.fieldName == fieldName } ?: return@withTransaction
            val restoredVal = ov.detectedValue
            val patched = applyFieldValue(txn, fieldName, restoredVal).copy(updatedAt = now)
            db.transactionDao().upsert(patched)
            db.fieldOverrideDao().deleteField(transactionId, fieldName)
            db.editHistoryDao().insert(
                TransactionEditHistoryEntity(
                    id = "hist_${UUID.randomUUID().toString().take(10)}",
                    transactionId = transactionId,
                    fieldName = fieldName,
                    oldValue = ov.currentValue,
                    newValue = restoredVal,
                    changedAt = now,
                    changeOrigin = ChangeOrigin.DETECTED.name
                )
            )
        }
    }

    suspend fun revertAllToDetected(transactionId: String) {
        val overrides = db.fieldOverrideDao().getForTransaction(transactionId)
        for (ov in overrides) {
            revertFieldToDetected(transactionId, ov.fieldName)
        }
    }

    private fun applyFieldValue(txn: TransactionEntity, fieldName: String, value: String): TransactionEntity {
        return when (fieldName) {
            "amountMinorUnits" -> value.toLongOrNull()?.let { txn.copy(amountMinorUnits = it) } ?: txn
            "transactionType" -> txn.copy(transactionType = value)
            "categoryId" -> txn.copy(categoryId = value.ifBlank { null })
            "subcategoryId" -> txn.copy(subcategoryId = value.ifBlank { null })
            "merchantDisplayName" -> txn.copy(merchantDisplayName = value)
            "merchantType" -> txn.copy(merchantType = value)
            "purchaseChannel" -> txn.copy(purchaseChannel = value)
            "paymentMethod" -> txn.copy(paymentMethod = value)
            "accountType" -> txn.copy(accountType = value)
            "accountLabel" -> txn.copy(accountLabel = value)
            "counterpartyAccount" -> txn.copy(counterpartyAccount = value)
            "transactionAt" -> value.toLongOrNull()?.let { txn.copy(transactionAt = it) } ?: txn
            "description" -> txn.copy(description = value)
            "notes" -> txn.copy(notes = value)
            "tagsCsv" -> txn.copy(tagsCsv = value)
            else -> txn
        }
    }

    suspend fun confirmReviewItem(transactionId: String) {
        val txn = db.transactionDao().getById(transactionId) ?: return
        db.transactionDao().upsert(
            txn.copy(
                reviewStatus = ReviewStatus.CONFIRMED.name,
                reviewReason = null,
                duplicateCandidateOfId = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun mergeDuplicateInto(duplicateTxnId: String, targetTxnId: String) {
        db.withTransaction {
            val dupSources = db.sourceDao().getAll().filter { it.transactionId == duplicateTxnId }
            dupSources.forEach { src ->
                db.sourceDao().upsert(src.copy(transactionId = targetTxnId))
            }
            db.transactionDao().hardDelete(duplicateTxnId)
        }
    }

    suspend fun markNotTransactionAndIgnore(transactionId: String) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val txn = db.transactionDao().getById(transactionId) ?: return@withTransaction
            val sources = db.sourceDao().getAll().filter { it.transactionId == transactionId }
            sources.forEach { src ->
                db.ignoredSourceDao().upsert(
                    IgnoredSourceEntity(
                        sourceType = src.sourceType,
                        sourceItemId = src.sourceItemId,
                        reason = "Marked not a transaction",
                        senderOrLabel = src.sourceSenderOrLabel,
                        snippet = src.sourceDescriptionSnippet,
                        ignoredAt = now
                    )
                )
            }
            db.transactionDao().upsert(
                txn.copy(
                    reviewStatus = ReviewStatus.IGNORED.name,
                    isExcludedFromAnalytics = true,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun toggleExcludeFromAnalytics(transactionId: String) {
        val txn = db.transactionDao().getById(transactionId) ?: return
        db.transactionDao().upsert(
            txn.copy(
                isExcludedFromAnalytics = !txn.isExcludedFromAnalytics,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun softDeleteTransaction(transactionId: String) {
        db.withTransaction {
            val sources = db.sourceDao().getAll().filter { it.transactionId == transactionId }
            sources.forEach { src ->
                // Add tombstone so future sync does not silently recreate deleted record
                db.ignoredSourceDao().upsert(
                    IgnoredSourceEntity(
                        sourceType = src.sourceType,
                        sourceItemId = src.sourceItemId,
                        reason = "Transaction deleted",
                        senderOrLabel = src.sourceSenderOrLabel,
                        snippet = src.sourceDescriptionSnippet
                    )
                )
            }
            db.transactionDao().softDelete(transactionId)
        }
    }

    suspend fun restoreTransaction(transactionId: String) {
        db.withTransaction {
            val sources = db.sourceDao().getAll().filter { it.transactionId == transactionId }
            sources.forEach { src -> db.ignoredSourceDao().remove(src.sourceType, src.sourceItemId) }
            db.transactionDao().restore(transactionId)
        }
    }

    suspend fun permanentlyDeleteTransaction(transactionId: String) {
        db.withTransaction {
            db.splitDao().deleteForTransaction(transactionId)
            db.fieldOverrideDao().deleteForTransaction(transactionId)
            db.editHistoryDao().deleteForTransaction(transactionId)
            db.sourceDao().deleteForTransaction(transactionId)
            db.transactionDao().hardDelete(transactionId)
        }
    }

    suspend fun removeIgnoredSource(sourceType: String, sourceItemId: String) {
        db.ignoredSourceDao().remove(sourceType, sourceItemId)
    }

    /**
     * Validates sum(splits) == parent transaction amount before saving.
     */
    suspend fun saveSplits(transactionId: String, lines: List<SplitAllocationEntity>): Result<Unit> {
        val txn = db.transactionDao().getById(transactionId)
            ?: return Result.failure(IllegalArgumentException("Transaction not found"))
        if (lines.isEmpty()) {
            db.splitDao().deleteForTransaction(transactionId)
            return Result.success(Unit)
        }
        val total = lines.sumOf { it.amountMinorUnits }
        if (total != txn.amountMinorUnits) {
            return Result.failure(IllegalArgumentException("Split total must equal transaction amount"))
        }
        if (lines.any { it.amountMinorUnits <= 0L }) {
            return Result.failure(IllegalArgumentException("Every split line must be greater than zero"))
        }
        db.withTransaction {
            db.splitDao().deleteForTransaction(transactionId)
            db.splitDao().upsertAll(lines)
        }
        return Result.success(Unit)
    }

    // Category Management
    suspend fun upsertCategory(category: CategoryEntity) {
        db.categoryDao().upsert(category.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun archiveCategory(categoryId: String, archived: Boolean) {
        val existing = db.categoryDao().getById(categoryId) ?: return
        db.categoryDao().upsert(existing.copy(isArchived = archived, updatedAt = System.currentTimeMillis()))
    }

    suspend fun mergeCategories(fromCategoryId: String, targetCategoryId: String) {
        if (fromCategoryId == targetCategoryId) return
        db.withTransaction {
            db.transactionDao().reassignCategory(fromCategoryId, targetCategoryId)
            db.splitDao().reassignCategory(fromCategoryId, targetCategoryId)
            db.categoryDao().reparentChildren(fromCategoryId, targetCategoryId)
            db.budgetDao().deleteByCategory(fromCategoryId)
            db.categoryDao().deleteById(fromCategoryId)
        }
    }

    suspend fun deleteCategoryWithReassign(categoryId: String, targetCategoryId: String) {
        db.withTransaction {
            db.transactionDao().reassignCategory(categoryId, targetCategoryId)
            db.transactionDao().clearSubcategory(categoryId)
            db.splitDao().reassignCategory(categoryId, targetCategoryId)
            db.categoryDao().reparentChildren(categoryId, null)
            db.budgetDao().deleteByCategory(categoryId)
            db.categoryDao().deleteById(categoryId)
        }
    }

    suspend fun moveCategoryOrder(categoriesOrdered: List<CategoryEntity>) {
        db.withTransaction {
            categoriesOrdered.forEachIndexed { idx, cat ->
                db.categoryDao().upsert(cat.copy(sortOrder = idx + 1, updatedAt = System.currentTimeMillis()))
            }
        }
    }

    // Merchant Rules
    suspend fun upsertRule(rule: MerchantRuleEntity) = db.merchantRuleDao().upsert(rule)
    suspend fun deleteRule(id: String) = db.merchantRuleDao().deleteById(id)

    // Budgets
    suspend fun upsertBudget(budget: BudgetEntity) = db.budgetDao().upsert(budget)
    suspend fun deleteBudget(categoryId: String) = db.budgetDao().deleteByCategory(categoryId)

    /**
     * Ingests parsed SMS candidates idempotently:
     * - skips ignored/deleted tombstones
     * - skips already-ingested source IDs (preserving manual overrides!)
     * - applies enabled merchant rules
     * - runs weighted duplicate matching across sources
     */
    suspend fun ingestSmsCandidates(candidates: List<ParsedSmsCandidate>): IngestResult {
        var created = 0
        var matched = 0
        var ignoredDup = 0
        var needsReview = 0
        var skippedIgnored = 0
        val now = System.currentTimeMillis()

        db.withTransaction {
            val rules = db.merchantRuleDao().getEnabled()
            val existingTxns = db.transactionDao().getAllActive().toMutableList()
            val allSources = db.sourceDao().getAll()
            val refMap = allSources.groupBy { it.transactionId }
                .mapValues { (_, list) -> list.map { it.sourceReferenceNumber }.filter { it.isNotBlank() }.toSet() }
                .toMutableMap()

            for (c in candidates) {
                if (db.ignoredSourceDao().isIgnored(SourceType.SMS.name, c.sourceItemId)) {
                    skippedIgnored++
                    continue
                }
                val existingSrc = db.sourceDao().findBySource(SourceType.SMS.name, c.sourceItemId)
                if (existingSrc != null) {
                    // Already imported — NEVER overwrite user-overridden fields!
                    ignoredDup++
                    continue
                }

                // Apply merchant rule FIRST (user-taught rules always beat built-in keywords!)
                val matchedRule = rules.firstOrNull { rule ->
                    (rule.sourceConstraint == null || rule.sourceConstraint == SourceType.SMS.name) &&
                        (c.merchantDisplayName.contains(rule.matchPattern, ignoreCase = true) ||
                            c.snippet.contains(rule.matchPattern, ignoreCase = true))
                }

                val resolvedTypeEnum = matchedRule?.transactionType
                    ?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
                    ?: c.transactionType
                val resolvedMerchant = matchedRule?.canonicalMerchantName ?: c.merchantDisplayName
                val isTransferLike = resolvedTypeEnum.hidesSpendingCategory
                val resolvedCategory = when {
                    matchedRule?.categoryId != null -> matchedRule.categoryId
                    isTransferLike -> null
                    else -> c.suggestedCategoryId ?: guessCategoryId(c)
                }
                val resolvedSubcat = when {
                    matchedRule?.subcategoryId != null -> matchedRule.subcategoryId
                    isTransferLike -> null
                    else -> c.suggestedSubcategoryId
                }
                val resolvedMerchantType = matchedRule?.merchantType ?: c.merchantType.name
                val resolvedChannel = matchedRule?.purchaseChannel ?: c.purchaseChannel.name
                val resolvedPayment = matchedRule?.paymentMethod ?: c.paymentMethod.name

                val dupCheck = DuplicateMatcher.findBestMatch(
                    amountMinorUnits = c.amountMinorUnits,
                    currencyCode = "INR",
                    transactionAt = c.timestampMillis,
                    merchantName = resolvedMerchant,
                    referenceNumber = c.referenceNumber,
                    accountLabel = c.accountLabel,
                    existingTransactions = existingTxns,
                    existingReferences = refMap
                )

                when (dupCheck.outcome) {
                    MatchOutcome.EXACT_MATCH -> {
                        val targetId = dupCheck.existingTransactionId!!
                        db.sourceDao().upsert(
                            TransactionSourceEntity(
                                id = "src_${UUID.randomUUID().toString().take(12)}",
                                transactionId = targetId,
                                sourceType = SourceType.SMS.name,
                                sourceItemId = c.sourceItemId,
                                sourceTimestamp = c.timestampMillis,
                                sourceSenderOrLabel = c.sender,
                                sourceDescriptionSnippet = c.snippet,
                                sourceReferenceNumber = c.referenceNumber,
                                parseConfidence = c.confidence
                            )
                        )
                        matched++
                    }
                    MatchOutcome.LIKELY_MATCH, MatchOutcome.NO_MATCH -> {
                        val isDupCandidate = dupCheck.outcome == MatchOutcome.LIKELY_MATCH
                        val needsUserCat = !isTransferLike && resolvedCategory == null
                        val effectiveReviewReason = when {
                            isDupCandidate -> dupCheck.reason
                            matchedRule != null && (matchedRule.categoryId != null || isTransferLike) -> null
                            needsUserCat -> c.reviewReason ?: "Unclear — tap to choose category"
                            else -> c.reviewReason
                        }
                        val shouldReview = isDupCandidate || effectiveReviewReason != null ||
                            (matchedRule == null && c.confidence < 0.72f)
                        val newId = "txn_${UUID.randomUUID().toString().take(12)}"
                        val entity = TransactionEntity(
                            id = newId,
                            amountMinorUnits = c.amountMinorUnits,
                            transactionType = resolvedTypeEnum.name,
                            categoryId = resolvedCategory,
                            subcategoryId = resolvedSubcat,
                            merchantDisplayName = resolvedMerchant,
                            merchantType = resolvedMerchantType,
                            purchaseChannel = resolvedChannel,
                            paymentMethod = resolvedPayment,
                            accountType = c.accountType.name,
                            accountLabel = c.accountLabel,
                            counterpartyAccount = c.counterpartyAccount,
                            transactionAt = c.timestampMillis,
                            detectedAt = now,
                            description = c.snippet,
                            primarySource = SourceType.SMS.name,
                            reviewStatus = when {
                                isDupCandidate -> ReviewStatus.DUPLICATE_CANDIDATE.name
                                shouldReview -> ReviewStatus.NEEDS_REVIEW.name
                                else -> ReviewStatus.CONFIRMED.name
                            },
                            reviewReason = effectiveReviewReason,
                            parseConfidence = if (matchedRule != null) maxOf(c.confidence, 0.96f) else c.confidence,
                            duplicateCandidateOfId = if (isDupCandidate) dupCheck.existingTransactionId else null,
                            isSampleData = false,
                            createdAt = now,
                            updatedAt = now
                        )
                        db.transactionDao().upsert(entity)
                        db.sourceDao().upsert(
                            TransactionSourceEntity(
                                id = "src_${UUID.randomUUID().toString().take(12)}",
                                transactionId = newId,
                                sourceType = SourceType.SMS.name,
                                sourceItemId = c.sourceItemId,
                                sourceTimestamp = c.timestampMillis,
                                sourceSenderOrLabel = c.sender,
                                sourceDescriptionSnippet = c.snippet,
                                sourceReferenceNumber = c.referenceNumber,
                                parseConfidence = c.confidence
                            )
                        )
                        existingTxns.add(entity)
                        if (c.referenceNumber.isNotBlank()) {
                            refMap[newId] = setOf(c.referenceNumber)
                        }
                        created++
                        if (shouldReview) needsReview++
                    }
                }
            }

            // Second pass: detect cross-account self-transfer debit+credit pairs
            val overridesByTxn = db.fieldOverrideDao().getAll().groupBy { it.transactionId }
                .mapValues { (_, list) -> list.map { it.fieldName }.toSet() }
            pairCrossAccountSelfTransfers(existingTxns, refMap, overridesByTxn, now)
        }
        return IngestResult(created, matched, ignoredDup, needsReview, skippedIgnored)
    }

    /**
     * Re-runs the banking-grade classifier and cross-account self-transfer matcher on existing
     * imported transactions. STRICTLY respects field_overrides so user edits are NEVER overwritten.
     */
    suspend fun reclassifyExistingTransactions(): Int {
        var updatedCount = 0
        val now = System.currentTimeMillis()
        db.withTransaction {
            val rules = db.merchantRuleDao().getEnabled()
            val allTxns = db.transactionDao().getAllActive().toMutableList()
            val allSources = db.sourceDao().getAll()
            val sourcesByTxn = allSources.groupBy { it.transactionId }
            val overridesByTxn = db.fieldOverrideDao().getAll().groupBy { it.transactionId }
                .mapValues { (_, list) -> list.filter { it.isUserOverridden }.map { it.fieldName }.toSet() }
            val refMap = allSources.groupBy { it.transactionId }
                .mapValues { (_, list) -> list.map { it.sourceReferenceNumber }.filter { it.isNotBlank() }.toSet() }

            for (i in allTxns.indices) {
                val txn = allTxns[i]
                if (txn.isSampleData || txn.primarySource == SourceType.MANUAL.name) continue
                val lockedFields = overridesByTxn[txn.id].orEmpty()
                val primarySrc = sourcesByTxn[txn.id]?.firstOrNull() ?: continue
                val rawBody = primarySrc.sourceDescriptionSnippet.ifBlank { txn.description }
                if (rawBody.isBlank()) continue

                val parsed = SmsParser.parse(
                    sourceItemId = primarySrc.sourceItemId,
                    sender = primarySrc.sourceSenderOrLabel,
                    body = rawBody,
                    timestampMillis = txn.transactionAt
                ) ?: continue

                val matchedRule = rules.firstOrNull { rule ->
                    (rule.sourceConstraint == null || rule.sourceConstraint == txn.primarySource) &&
                        (parsed.merchantDisplayName.contains(rule.matchPattern, ignoreCase = true) ||
                            txn.merchantDisplayName.contains(rule.matchPattern, ignoreCase = true) ||
                            rawBody.contains(rule.matchPattern, ignoreCase = true))
                }

                val newType = when {
                    "transactionType" in lockedFields -> txn.transactionType
                    matchedRule?.transactionType != null -> matchedRule.transactionType
                    else -> parsed.transactionType.name
                }
                val newTypeEnum = runCatching { TransactionType.valueOf(newType) }.getOrDefault(TransactionType.OTHER)
                val newAccountType = if ("accountType" in lockedFields) txn.accountType else parsed.accountType.name
                val newAccountLabel = if ("accountLabel" in lockedFields || parsed.accountLabel.isBlank()) txn.accountLabel else parsed.accountLabel
                val newCounterparty = if ("counterpartyAccount" in lockedFields) txn.counterpartyAccount else parsed.counterpartyAccount
                val newPayment = if ("paymentMethod" in lockedFields) txn.paymentMethod else (matchedRule?.paymentMethod ?: parsed.paymentMethod.name)
                val newChannel = if ("purchaseChannel" in lockedFields) txn.purchaseChannel else (matchedRule?.purchaseChannel ?: parsed.purchaseChannel.name)
                val newMerchant = if ("merchantDisplayName" in lockedFields) txn.merchantDisplayName else (matchedRule?.canonicalMerchantName ?: parsed.merchantDisplayName)
                val newMerchantType = if ("merchantType" in lockedFields) txn.merchantType else (matchedRule?.merchantType ?: parsed.merchantType.name)
                val newCatId = if ("categoryId" in lockedFields) {
                    txn.categoryId
                } else when {
                    matchedRule?.categoryId != null -> matchedRule.categoryId
                    newTypeEnum.hidesSpendingCategory -> null
                    parsed.suggestedCategoryId != null -> parsed.suggestedCategoryId
                    txn.categoryId == "cat_misc" -> null // Clean out old silent Misc dump so it waits for user input!
                    else -> txn.categoryId
                }
                val newSubCatId = if ("subcategoryId" in lockedFields) {
                    txn.subcategoryId
                } else when {
                    matchedRule?.subcategoryId != null -> matchedRule.subcategoryId
                    newTypeEnum.hidesSpendingCategory -> null
                    else -> parsed.suggestedSubcategoryId
                }
                val isClear = matchedRule != null || newTypeEnum.hidesSpendingCategory || newCatId != null
                val newReviewStatus = when {
                    txn.reviewStatus == ReviewStatus.IGNORED.name || txn.reviewStatus == ReviewStatus.DUPLICATE_CANDIDATE.name -> txn.reviewStatus
                    "categoryId" in lockedFields -> txn.reviewStatus
                    isClear -> ReviewStatus.CONFIRMED.name
                    else -> ReviewStatus.NEEDS_REVIEW.name
                }
                val newReviewReason = when {
                    newReviewStatus == ReviewStatus.CONFIRMED.name -> null
                    newReviewStatus == ReviewStatus.NEEDS_REVIEW.name -> parsed.reviewReason ?: "Unclear — tap to choose category"
                    else -> txn.reviewReason
                }

                val updated = txn.copy(
                    transactionType = newType,
                    accountType = newAccountType,
                    accountLabel = newAccountLabel,
                    counterpartyAccount = newCounterparty,
                    paymentMethod = newPayment,
                    purchaseChannel = newChannel,
                    merchantDisplayName = newMerchant,
                    merchantType = newMerchantType,
                    categoryId = newCatId,
                    subcategoryId = newSubCatId,
                    reviewStatus = newReviewStatus,
                    reviewReason = newReviewReason,
                    parseConfidence = if (matchedRule != null) 0.96f else parsed.confidence,
                    updatedAt = now
                )
                if (updated.copy(updatedAt = txn.updatedAt) != txn) {
                    db.transactionDao().upsert(updated)
                    allTxns[i] = updated
                    updatedCount++
                }
            }

            updatedCount += pairCrossAccountSelfTransfers(allTxns, refMap, overridesByTxn, now)
        }
        return updatedCount
    }

    private suspend fun pairCrossAccountSelfTransfers(
        txns: MutableList<TransactionEntity>,
        refMap: Map<String, Set<String>>,
        overridesByTxn: Map<String, Set<String>>,
        now: Long
    ): Int {
        var paired = 0
        val alreadyLinked = txns.filter { it.linkedTransferTxnId != null }.map { it.id }.toMutableSet()
        for (i in txns.indices) {
            val a = txns[i]
            if (a.id in alreadyLinked || a.isDeleted) continue
            val aType = runCatching { TransactionType.valueOf(a.transactionType) }.getOrNull() ?: continue
            val aIsDebit = aType in setOf(
                TransactionType.EXPENSE,
                TransactionType.TRANSFER,
                TransactionType.SELF_TRANSFER,
                TransactionType.CARD_BILL_PAYMENT
            )
            if (!aIsDebit) continue

            // Find the CLOSEST valid credit leg from a distinct account
            val candidates = txns.indices.filter { j ->
                val b = txns[j]
                b.id != a.id &&
                    b.id !in alreadyLinked &&
                    TransactionClassifier.isSelfTransferPair(
                        debitTxn = a,
                        creditTxn = b,
                        debitRefs = refMap[a.id].orEmpty(),
                        creditRefs = refMap[b.id].orEmpty()
                    )
            }
            if (candidates.isEmpty()) continue
            val matchIdx = candidates.minByOrNull { j ->
                val b = txns[j]
                val sharedRef = refMap[a.id].orEmpty().any { r ->
                    r.length >= 6 && refMap[b.id].orEmpty().any { cr -> cr.equals(r, ignoreCase = true) }
                }
                val diff = kotlin.math.abs(a.transactionAt - b.transactionAt)
                if (sharedRef) diff else diff + 10_000_000_000L
            } ?: continue

            val b = txns[matchIdx]
            val aLocked = overridesByTxn[a.id].orEmpty()
            val bLocked = overridesByTxn[b.id].orEmpty()
            if ("transactionType" in aLocked || "transactionType" in bLocked) continue

            val isCardPayment = a.accountType == AccountType.CREDIT_CARD.name || b.accountType == AccountType.CREDIT_CARD.name
            val targetType = if (isCardPayment) TransactionType.CARD_BILL_PAYMENT else TransactionType.SELF_TRANSFER
            val fromLabel = a.accountLabel.ifBlank { "Account" }
            val toLabel = b.accountLabel.ifBlank { "Account" }
            val pairTitle = if (isCardPayment) {
                "Card Bill Payment • $fromLabel → $toLabel"
            } else {
                "Self Transfer • $fromLabel → $toLabel"
            }

            val updatedA = a.copy(
                transactionType = targetType.name,
                categoryId = if ("categoryId" in aLocked) a.categoryId else null,
                subcategoryId = if ("subcategoryId" in aLocked) a.subcategoryId else null,
                merchantDisplayName = if ("merchantDisplayName" in aLocked) a.merchantDisplayName else pairTitle,
                merchantType = MerchantType.BANK.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                counterpartyAccount = toLabel,
                linkedTransferTxnId = b.id,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                reviewReason = null,
                updatedAt = now
            )
            val updatedB = b.copy(
                transactionType = targetType.name,
                categoryId = if ("categoryId" in bLocked) b.categoryId else null,
                subcategoryId = if ("subcategoryId" in bLocked) b.subcategoryId else null,
                merchantDisplayName = if ("merchantDisplayName" in bLocked) b.merchantDisplayName else pairTitle,
                merchantType = MerchantType.BANK.name,
                purchaseChannel = PurchaseChannel.NOT_APPLICABLE.name,
                counterpartyAccount = fromLabel,
                linkedTransferTxnId = a.id,
                reviewStatus = ReviewStatus.CONFIRMED.name,
                reviewReason = null,
                updatedAt = now
            )
            db.transactionDao().upsert(updatedA)
            db.transactionDao().upsert(updatedB)
            txns[i] = updatedA
            txns[matchIdx] = updatedB
            alreadyLinked.add(a.id)
            alreadyLinked.add(b.id)
            paired += 2
        }
        return paired
    }

    suspend fun importCsvRows(rows: List<CsvPreviewRow>): IngestResult {
        var created = 0
        var matched = 0
        var skipped = 0
        val now = System.currentTimeMillis()

        db.withTransaction {
            val rules = db.merchantRuleDao().getEnabled()
            val existingTxns = db.transactionDao().getAllActive().toMutableList()
            val allSources = db.sourceDao().getAll()
            val refMap = allSources.groupBy { it.transactionId }
                .mapValues { (_, list) -> list.map { it.sourceReferenceNumber }.filter { it.isNotBlank() }.toSet() }
                .toMutableMap()

            for (row in rows) {
                if (db.sourceDao().findBySource(SourceType.STATEMENT.name, row.sourceRowId) != null ||
                    db.ignoredSourceDao().isIgnored(SourceType.STATEMENT.name, row.sourceRowId)
                ) {
                    skipped++
                    continue
                }
                val dup = DuplicateMatcher.findBestMatch(
                    amountMinorUnits = row.amountMinorUnits,
                    currencyCode = "INR",
                    transactionAt = row.dateMillis,
                    merchantName = row.description,
                    referenceNumber = row.reference,
                    accountLabel = "",
                    existingTransactions = existingTxns,
                    existingReferences = refMap
                )
                if (dup.outcome == MatchOutcome.EXACT_MATCH && dup.existingTransactionId != null) {
                    db.sourceDao().upsert(
                        TransactionSourceEntity(
                            id = "src_${UUID.randomUUID().toString().take(12)}",
                            transactionId = dup.existingTransactionId,
                            sourceType = SourceType.STATEMENT.name,
                            sourceItemId = row.sourceRowId,
                            sourceTimestamp = row.dateMillis,
                            sourceSenderOrLabel = "CSV Statement",
                            sourceDescriptionSnippet = row.description,
                            sourceReferenceNumber = row.reference
                        )
                    )
                    matched++
                    continue
                }

                val rule = rules.firstOrNull { row.description.contains(it.matchPattern, ignoreCase = true) }
                val classified = TransactionClassifier.classify(
                    sender = "CSV",
                    body = row.description,
                    extractedMerchant = row.description,
                    bankLabel = "",
                    accountLabel = "",
                    isCredit = row.type == TransactionType.INCOME,
                    isDebit = row.type != TransactionType.INCOME
                )
                val effectiveType = rule?.transactionType
                    ?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() }
                    ?: if (row.type == TransactionType.EXPENSE && classified.transactionType.hidesSpendingCategory) classified.transactionType else row.type
                val resolvedCat = when {
                    rule?.categoryId != null -> rule.categoryId
                    effectiveType.hidesSpendingCategory -> null
                    effectiveType == TransactionType.INCOME -> "cat_income"
                    else -> classified.categoryId
                }
                val resolvedSub = when {
                    rule?.subcategoryId != null -> rule.subcategoryId
                    effectiveType.hidesSpendingCategory -> null
                    else -> classified.subcategoryId
                }
                val isClear = rule != null || effectiveType.hidesSpendingCategory || resolvedCat != null
                val id = "txn_${UUID.randomUUID().toString().take(12)}"
                val entity = TransactionEntity(
                    id = id,
                    amountMinorUnits = row.amountMinorUnits,
                    transactionType = effectiveType.name,
                    categoryId = resolvedCat,
                    subcategoryId = resolvedSub,
                    merchantDisplayName = rule?.canonicalMerchantName ?: classified.merchantDisplayName.ifBlank { row.description.take(40) },
                    merchantType = rule?.merchantType ?: classified.merchantType.name,
                    purchaseChannel = rule?.purchaseChannel ?: row.channel.name,
                    paymentMethod = rule?.paymentMethod ?: row.paymentMethod.name,
                    transactionAt = row.dateMillis,
                    detectedAt = now,
                    description = row.description,
                    primarySource = SourceType.STATEMENT.name,
                    reviewStatus = when {
                        dup.outcome == MatchOutcome.LIKELY_MATCH -> ReviewStatus.DUPLICATE_CANDIDATE.name
                        isClear -> ReviewStatus.CONFIRMED.name
                        else -> ReviewStatus.NEEDS_REVIEW.name
                    },
                    reviewReason = when {
                        dup.outcome == MatchOutcome.LIKELY_MATCH -> dup.reason
                        isClear -> null
                        else -> "Unclear — tap to choose category"
                    },
                    duplicateCandidateOfId = if (dup.outcome == MatchOutcome.LIKELY_MATCH) dup.existingTransactionId else null,
                    createdAt = now,
                    updatedAt = now
                )
                db.transactionDao().upsert(entity)
                db.sourceDao().upsert(
                    TransactionSourceEntity(
                        id = "src_${UUID.randomUUID().toString().take(12)}",
                        transactionId = id,
                        sourceType = SourceType.STATEMENT.name,
                        sourceItemId = row.sourceRowId,
                        sourceTimestamp = row.dateMillis,
                        sourceSenderOrLabel = "CSV Statement",
                        sourceDescriptionSnippet = row.description,
                        sourceReferenceNumber = row.reference
                    )
                )
                existingTxns.add(entity)
                if (row.reference.isNotBlank()) {
                    refMap[id] = setOf(row.reference)
                }
                created++
            }
            val overridesByTxn = db.fieldOverrideDao().getAll().groupBy { it.transactionId }
                .mapValues { (_, list) -> list.filter { it.isUserOverridden }.map { it.fieldName }.toSet() }
            pairCrossAccountSelfTransfers(existingTxns, refMap, overridesByTxn, now)
        }
        return IngestResult(created = created, matched = matched, duplicatesIgnored = skipped)
    }

    private fun guessCategoryId(c: ParsedSmsCandidate): String? = when (c.transactionType) {
        TransactionType.INCOME -> "cat_income"
        TransactionType.FEE -> "cat_financial"
        TransactionType.INVESTMENT -> "cat_gold"
        TransactionType.SELF_TRANSFER, TransactionType.CARD_BILL_PAYMENT, TransactionType.TRANSFER, TransactionType.CASH_WITHDRAWAL -> null
        else -> when (c.merchantType) {
            MerchantType.SUPERMARKET -> "cat_groceries"
            MerchantType.RESTAURANT, MerchantType.FOOD_DELIVERY -> "cat_food"
            MerchantType.MARKETPLACE, MerchantType.STORE -> "cat_shopping"
            MerchantType.FUEL_STATION, MerchantType.TRANSPORT_PROVIDER -> "cat_transport"
            MerchantType.UTILITY_PROVIDER -> "cat_bills"
            MerchantType.PHARMACY -> "cat_health"
            MerchantType.SUBSCRIPTION -> "cat_entertainment"
            MerchantType.EDUCATION -> "cat_education"
            else -> null // Wait for user input when uncertain — never dump into Miscellaneous!
        }
    }

    suspend fun exportCsv(): String {
        val txns = db.transactionDao().getAllActive()
        val cats = db.categoryDao().getAll().associate { it.id to it.name }
        return BackupCrypto.buildCsvExport(txns, cats)
    }

    suspend fun exportEncryptedBackup(): String {
        val snapshot = LocalBackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            transactions = db.transactionDao().getAllIncludingDeleted(),
            sources = db.sourceDao().getAll(),
            overrides = db.fieldOverrideDao().getAll(),
            categories = db.categoryDao().getAll(),
            rules = db.merchantRuleDao().getAll(),
            splits = db.splitDao().getAll(),
            history = db.editHistoryDao().getAll(),
            ignoredSources = db.ignoredSourceDao().getAll(),
            budgets = db.budgetDao().getAll()
        )
        return BackupCrypto.encryptBackup(snapshot)
    }

    suspend fun restoreEncryptedBackup(encoded: String): Int {
        val snapshot = BackupCrypto.decryptBackup(encoded)
        db.withTransaction {
            db.categoryDao().upsertAll(snapshot.categories)
            db.merchantRuleDao().upsertAll(snapshot.rules)
            db.transactionDao().upsertAll(snapshot.transactions)
            db.sourceDao().upsertAll(snapshot.sources)
            db.fieldOverrideDao().upsertAll(snapshot.overrides)
            db.splitDao().upsertAll(snapshot.splits)
            snapshot.budgets.forEach { db.budgetDao().upsert(it) }
        }
        return snapshot.transactions.size
    }

    suspend fun clearSyncLogs() = db.syncDao().clearLogs()

    suspend fun deleteAllUserData(keepCategoriesAndRules: Boolean = true) {
        db.withTransaction {
            db.splitDao().deleteAll()
            db.fieldOverrideDao().deleteAll()
            db.editHistoryDao().deleteAll()
            db.sourceDao().deleteAll()
            db.ignoredSourceDao().deleteAll()
            db.transactionDao().deleteAll()
            db.syncDao().clearLogs()
            db.syncDao().deleteAllStates()
            DefaultData.defaultSyncStates().forEach { db.syncDao().upsertState(it) }
            if (!keepCategoriesAndRules) {
                db.categoryDao().deleteAll()
                db.merchantRuleDao().deleteAll()
                db.budgetDao().deleteAll()
                db.categoryDao().upsertAll(DefaultData.defaultCategories())
                db.merchantRuleDao().upsertAll(DefaultData.defaultMerchantRules())
            }
        }
    }
}

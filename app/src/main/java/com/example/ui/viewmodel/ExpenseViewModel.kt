package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ExpenseLensApp
import com.example.data.db.BillReminderEntity
import com.example.data.db.BudgetEntity
import com.example.data.db.CategoryEntity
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
import com.example.data.model.InitialImportRange
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.SortOrder
import com.example.data.model.SourceType
import com.example.data.model.SyncIntervalOption
import com.example.data.model.SyncTrigger
import com.example.data.model.ThemeMode
import com.example.data.model.TransactionFilters
import com.example.data.model.TransactionType
import com.example.data.preferences.UserPreferences
import com.example.domain.AccountSummary
import com.example.domain.AccountSummaryEngine
import com.example.domain.AnalyticsEngine
import com.example.domain.CsvParseResult
import com.example.domain.CsvPreviewRow
import com.example.domain.CsvStatementParser
import com.example.domain.PeriodAnalytics
import com.example.domain.RecurringCandidate
import com.example.notifications.BillNotificationHelper
import com.example.notifications.BillReminderWorker
import com.example.sync.SyncWorker
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed class SnackbarEvent {
    data class Message(val text: String) : SnackbarEvent()
    data class UndoDelete(val txnId: String, val merchant: String) : SnackbarEvent()
}

data class MainUiState(
    val initialized: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val selectedPeriod: PeriodFilter = PeriodFilter.THIS_MONTH,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val transactions: List<TransactionEntity> = emptyList(),
    val deletedTransactions: List<TransactionEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val rules: List<MerchantRuleEntity> = emptyList(),
    val splits: List<SplitAllocationEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val billReminders: List<BillReminderEntity> = emptyList(),
    val accountSummaries: List<AccountSummary> = emptyList(),
    val syncStates: List<SyncStateEntity> = emptyList(),
    val syncLogs: List<SyncLogEntity> = emptyList(),
    val ignoredSources: List<IgnoredSourceEntity> = emptyList(),
    val filters: TransactionFilters = TransactionFilters(),
    val analytics: PeriodAnalytics = AnalyticsEngine.analyze(
        emptyList(), emptyList(), emptyList(), AnalyticsEngine.computePeriodRange(PeriodFilter.THIS_MONTH)
    ),
    val isSyncing: Boolean = false,
    val hasSmsPermission: Boolean = false,
    val csvPreview: CsvParseResult? = null
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ExpenseLensApp).container
    private val repo = container.repository
    private val prefs = container.preferences
    private val syncCoordinator = container.syncCoordinator
    private val smsReader = container.smsSourceReader

    private val _selectedPeriod = MutableStateFlow(PeriodFilter.THIS_MONTH)
    private val _customRange = MutableStateFlow<Pair<Long?, Long?>>(null to null)
    private val _filters = MutableStateFlow(TransactionFilters())
    private val _isSyncing = MutableStateFlow(false)
    private val _hasSmsPerm = MutableStateFlow(smsReader.hasSmsPermission())
    private val _csvPreview = MutableStateFlow<CsvParseResult?>(null)
    private val _initialized = MutableStateFlow(false)

    private val _events = MutableSharedFlow<SnackbarEvent>()
    val events: SharedFlow<SnackbarEvent> = _events.asSharedFlow()

    val csvPreview: StateFlow<CsvParseResult?> = _csvPreview.asStateFlow()

    private val baseDataFlow = combine(
        repo.activeTransactions,
        repo.deletedTransactions,
        repo.categories,
        repo.merchantRules,
        repo.allSplits
    ) { active, deleted, cats, rules, splits ->
        Quint(active, deleted, cats, rules, splits)
    }

    private val metaDataFlow = combine(
        combine(repo.budgets, repo.billReminders) { budgets, bills -> budgets to bills },
        repo.syncStates,
        repo.syncLogs,
        repo.ignoredSources,
        prefs.preferencesFlow
    ) { (budgets, bills), syncStates, syncLogs, ignored, userPrefs ->
        MetaBundle(budgets, bills, syncStates, syncLogs, ignored, userPrefs)
    }

    private val uiControlFlow = combine(
        _selectedPeriod,
        _customRange,
        _filters,
        _isSyncing,
        combine(_hasSmsPerm, _initialized) { perm, init -> perm to init }
    ) { period, custom, filters, syncing, (perm, init) ->
        ControlState(period, custom, filters, syncing, perm, init)
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        metaDataFlow,
        uiControlFlow
    ) { base, meta, ctrl ->
        val range = AnalyticsEngine.computePeriodRange(
            ctrl.period, ctrl.customRange.first, ctrl.customRange.second
        )
        val analytics = AnalyticsEngine.analyze(
            allTransactions = base.first,
            categories = base.third,
            allSplits = base.fifth,
            range = range
        )
        val accountSummaries = AccountSummaryEngine.buildSummaries(
            transactions = base.first,
            categories = base.third
        )
        MainUiState(
            initialized = ctrl.initialized,
            preferences = meta.preferences,
            selectedPeriod = ctrl.period,
            customStartMillis = ctrl.customRange.first,
            customEndMillis = ctrl.customRange.second,
            transactions = base.first,
            deletedTransactions = base.second,
            categories = base.third,
            rules = base.fourth,
            splits = base.fifth,
            budgets = meta.budgets,
            billReminders = meta.bills,
            accountSummaries = accountSummaries,
            syncStates = meta.syncStates,
            syncLogs = meta.syncLogs,
            ignoredSources = meta.ignored,
            filters = ctrl.filters,
            analytics = analytics,
            isSyncing = ctrl.isSyncing,
            hasSmsPermission = ctrl.hasSmsPermission
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            repo.ensureDefaultsSeeded()
            val hasPerm = smsReader.hasSmsPermission()
            _hasSmsPerm.value = hasPerm
            syncCoordinator.reconcileSmsPermissionState(hasPerm)
            val p = prefs.preferencesFlow.first()
            BillNotificationHelper.ensureChannels(getApplication())
            SyncWorker.schedule(getApplication(), p.autoSyncEnabled, p.syncInterval)
            BillReminderWorker.schedule(getApplication(), p.billRemindersEnabled || p.budgetAlertsEnabled)
            _initialized.value = true
        }
    }

    // Detail observers
    fun observeTransaction(id: String) = repo.observeTransaction(id)
    fun observeSources(id: String) = repo.observeSources(id)
    fun observeOverrides(id: String) = repo.observeOverrides(id)
    fun observeHistory(id: String) = repo.observeEditHistory(id)
    fun observeSplits(id: String) = repo.observeSplits(id)

    fun refreshSmsPermissionStatus() {
        val granted = smsReader.hasSmsPermission()
        _hasSmsPerm.value = granted
        viewModelScope.launch {
            syncCoordinator.reconcileSmsPermissionState(granted)
        }
    }

    // Onboarding
    fun completeOnboarding(loadSampleData: Boolean, enableSms: Boolean, initialRange: InitialImportRange) {
        viewModelScope.launch {
            prefs.setInitialImportRange(initialRange)
            if (loadSampleData) {
                repo.loadSampleData()
                prefs.setSampleDataLoaded(true)
            }
            if (enableSms && smsReader.hasSmsPermission()) {
                syncCoordinator.setSourceEnabled(SourceType.SMS, true)
                _hasSmsPerm.value = true
            }
            prefs.setDbSeeded(true)
            prefs.setOnboardingCompleted(true)
            if (enableSms && smsReader.hasSmsPermission()) {
                triggerManualSync(SyncTrigger.INITIAL_IMPORT)
            }
        }
    }

    fun toggleSampleData(load: Boolean) {
        viewModelScope.launch {
            if (load) {
                repo.loadSampleData()
                prefs.setSampleDataLoaded(true)
                _events.emit(SnackbarEvent.Message("Sample data loaded (labelled 'Sample')"))
            } else {
                repo.removeSampleData()
                prefs.setSampleDataLoaded(false)
                _events.emit(SnackbarEvent.Message("Sample data removed. Your ledger is clean."))
            }
        }
    }

    // Preferences
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefs.setThemeMode(mode) }
    fun setAutoSyncEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setAutoSyncEnabled(enabled)
        val interval = prefs.preferencesFlow.first().syncInterval
        SyncWorker.schedule(getApplication(), enabled, interval)
        _events.emit(SnackbarEvent.Message(if (enabled) "Automatic sync enabled (${interval.label})" else "Automatic sync paused"))
    }
    fun setSyncInterval(option: SyncIntervalOption) = viewModelScope.launch {
        prefs.setSyncInterval(option)
        val enabled = prefs.preferencesFlow.first().autoSyncEnabled
        SyncWorker.schedule(getApplication(), enabled, option)
    }
    fun setInitialImportRange(range: InitialImportRange) = viewModelScope.launch { prefs.setInitialImportRange(range) }
    fun setWifiOnlyEmail(enabled: Boolean) = viewModelScope.launch { prefs.setWifiOnlyEmailSync(enabled) }
    fun setBudgetsEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setBudgetsEnabled(enabled) }
    fun setHapticsEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setHapticsEnabled(enabled) }
    fun setAutoLearnRules(enabled: Boolean) = viewModelScope.launch { prefs.setAutoLearnRules(enabled) }
    fun setBillRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setBillRemindersEnabled(enabled)
        val p = prefs.preferencesFlow.first()
        BillReminderWorker.schedule(getApplication(), enabled || p.budgetAlertsEnabled)
        _events.emit(SnackbarEvent.Message(if (enabled) "Bill & EMI reminders enabled" else "Bill reminders paused"))
    }
    fun setBudgetAlertsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setBudgetAlertsEnabled(enabled)
        val p = prefs.preferencesFlow.first()
        BillReminderWorker.schedule(getApplication(), enabled || p.billRemindersEnabled)
    }

    // Bills, EMIs & Reminders
    fun saveBillReminder(entity: BillReminderEntity) = viewModelScope.launch {
        repo.upsertBillReminder(entity)
        _events.emit(SnackbarEvent.Message("Reminder saved for ${entity.title}"))
    }
    fun deleteBillReminder(id: String) = viewModelScope.launch {
        repo.deleteBillReminder(id)
        _events.emit(SnackbarEvent.Message("Reminder removed"))
    }
    fun markBillPaid(id: String) = viewModelScope.launch {
        repo.markBillPaid(id)
        _events.emit(SnackbarEvent.Message("Marked paid & moved to next cycle"))
    }
    fun trackRecurringAsBill(candidate: RecurringCandidate) = viewModelScope.launch {
        repo.trackRecurringAsBill(candidate)
        _events.emit(SnackbarEvent.Message("Added ${candidate.merchantName} to Bills & Reminders"))
    }
    fun sendTestBillNotification() = viewModelScope.launch {
        val ok = BillNotificationHelper.sendTestNotification(getApplication())
        _events.emit(
            SnackbarEvent.Message(
                if (ok) "Test reminder sent to your notification shade"
                else "Enable notification permission to receive bill alerts"
            )
        )
    }

    // Periods & Filters
    fun selectPeriod(period: PeriodFilter) {
        _selectedPeriod.value = period
    }

    fun setCustomPeriod(start: Long, end: Long) {
        _customRange.value = start to end
        _selectedPeriod.value = PeriodFilter.CUSTOM
    }

    fun updateFilters(transform: (TransactionFilters) -> TransactionFilters) {
        _filters.value = transform(_filters.value)
    }

    fun clearFilters() {
        _filters.value = TransactionFilters(sortOrder = _filters.value.sortOrder)
    }

    fun filteredTransactions(state: MainUiState): List<TransactionEntity> {
        val f = state.filters
        val catNames = state.categories.associate { it.id to it.name.lowercase() }
        val q = f.query.trim().lowercase()

        val filtered = state.transactions.filter { t ->
            if (f.type != null && t.transactionType != f.type.name) return@filter false
            if (f.accountType != null && t.accountType != f.accountType.name) return@filter false
            if (f.accountLabel != null) {
                val targetKey = f.accountLabel
                val matchesKey = AccountSummaryEngine.canonicalKey(t) == targetKey ||
                    t.accountLabel.equals(targetKey, ignoreCase = true)
                if (!matchesKey) return@filter false
            }
            if (f.categoryId != null) {
                val hasMatchingSplit = state.splits.any { it.transactionId == t.id && it.categoryId == f.categoryId }
                if (t.categoryId != f.categoryId && t.subcategoryId != f.categoryId && !hasMatchingSplit) {
                    return@filter false
                }
            }
            if (f.merchant != null && !t.merchantDisplayName.equals(f.merchant, ignoreCase = true)) return@filter false
            if (f.channel != null && t.purchaseChannel != f.channel.name) return@filter false
            if (f.paymentMethod != null && t.paymentMethod != f.paymentMethod.name) return@filter false
            if (f.source != null && t.primarySource != f.source.name) return@filter false
            if (f.reviewStatus != null && t.reviewStatus != f.reviewStatus.name) return@filter false
            if (f.customStartMillis != null && t.transactionAt < f.customStartMillis) return@filter false
            if (f.customEndMillis != null && t.transactionAt > f.customEndMillis) return@filter false
            if (f.minAmountMinor != null && t.amountMinorUnits < f.minAmountMinor) return@filter false
            if (f.maxAmountMinor != null && t.amountMinorUnits > f.maxAmountMinor) return@filter false

            if (q.isNotEmpty()) {
                val catName = t.categoryId?.let { catNames[it] }.orEmpty()
                val amountStr = (t.amountMinorUnits / 100).toString()
                val matches = t.merchantDisplayName.lowercase().contains(q) ||
                    t.description.lowercase().contains(q) ||
                    t.notes.lowercase().contains(q) ||
                    t.tagsCsv.lowercase().contains(q) ||
                    catName.contains(q) ||
                    amountStr.contains(q)
                if (!matches) return@filter false
            }
            true
        }

        return when (f.sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.transactionAt }
            SortOrder.OLDEST -> filtered.sortedBy { it.transactionAt }
            SortOrder.HIGHEST -> filtered.sortedByDescending { it.amountMinorUnits }
            SortOrder.LOWEST -> filtered.sortedBy { it.amountMinorUnits }
        }
    }

    // Transaction CRUD
    fun createManualTransaction(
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
        tagsCsv: String,
        onDone: (String) -> Unit
    ) {
        viewModelScope.launch {
            val id = repo.createManualTransaction(
                amountMinorUnits, type, categoryId, subcategoryId, merchantName,
                merchantType, channel, paymentMethod, accountType, accountLabel,
                counterpartyAccount, transactionAt, description, notes, tagsCsv
            )
            _events.emit(SnackbarEvent.Message("Transaction saved"))
            onDone(id)
        }
    }

    fun updateTransaction(
        updated: TransactionEntity,
        createRule: Boolean,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            repo.updateTransactionWithOverrides(updated, createRuleForMerchant = createRule)
            _events.emit(SnackbarEvent.Message(if (createRule) "Changes saved & rule created" else "Changes saved (protected from sync)"))
            onDone()
        }
    }

    fun applyCategoryToTransactions(
        transactionIds: List<String>,
        type: TransactionType,
        categoryId: String?,
        subcategoryId: String?,
        saveRule: Boolean,
        rulePattern: String,
        canonicalMerchantName: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val count = repo.bulkApplyCategoryAndRule(
                transactionIds = transactionIds,
                type = type,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                saveRule = saveRule,
                rulePattern = rulePattern,
                canonicalMerchantName = canonicalMerchantName
            )
            val msg = when {
                count > 1 && saveRule -> "Updated $count similar transactions & remembered rule"
                count > 1 -> "Updated $count transactions"
                saveRule -> "Categorized & remembered for future"
                else -> "Categorized"
            }
            _events.emit(SnackbarEvent.Message(msg))
            onDone()
        }
    }

    fun revertField(txnId: String, fieldName: String) {
        viewModelScope.launch {
            repo.revertFieldToDetected(txnId, fieldName)
            _events.emit(SnackbarEvent.Message("Reverted field to detected value"))
        }
    }

    fun revertAllFields(txnId: String) {
        viewModelScope.launch {
            repo.revertAllToDetected(txnId)
            _events.emit(SnackbarEvent.Message("Reverted all fields to detected values"))
        }
    }

    fun confirmReview(txnId: String) {
        viewModelScope.launch {
            repo.confirmReviewItem(txnId)
            _events.emit(SnackbarEvent.Message("Marked confirmed"))
        }
    }

    fun mergeDuplicate(dupId: String, targetId: String) {
        viewModelScope.launch {
            repo.mergeDuplicateInto(dupId, targetId)
            _events.emit(SnackbarEvent.Message("Merged duplicate sources safely"))
        }
    }

    fun ignoreTransaction(txnId: String) {
        viewModelScope.launch {
            repo.markNotTransactionAndIgnore(txnId)
            _events.emit(SnackbarEvent.Message("Ignored — won't be re-imported"))
        }
    }

    fun toggleExcludeFromAnalytics(txnId: String) {
        viewModelScope.launch {
            repo.toggleExcludeFromAnalytics(txnId)
        }
    }

    fun deleteTransaction(txn: TransactionEntity, onAfter: (() -> Unit)? = null) {
        viewModelScope.launch {
            repo.softDeleteTransaction(txn.id)
            _events.emit(SnackbarEvent.UndoDelete(txn.id, txn.merchantDisplayName))
            onAfter?.invoke()
        }
    }

    fun restoreTransaction(txnId: String) {
        viewModelScope.launch {
            repo.restoreTransaction(txnId)
            _events.emit(SnackbarEvent.Message("Transaction restored"))
        }
    }

    fun permanentlyDeleteTransaction(txnId: String) {
        viewModelScope.launch {
            repo.permanentlyDeleteTransaction(txnId)
            _events.emit(SnackbarEvent.Message("Permanently deleted"))
        }
    }

    fun unignoreSource(sourceType: String, sourceItemId: String) {
        viewModelScope.launch {
            repo.removeIgnoredSource(sourceType, sourceItemId)
            _events.emit(SnackbarEvent.Message("Source pattern removed from ignore list"))
        }
    }

    fun saveSplits(txnId: String, lines: List<SplitAllocationEntity>, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = repo.saveSplits(txnId, lines)
            if (res.isSuccess) _events.emit(SnackbarEvent.Message("Split saved"))
            onResult(res)
        }
    }

    // Categories
    fun saveCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repo.upsertCategory(category)
            _events.emit(SnackbarEvent.Message("Category saved"))
        }
    }

    fun archiveCategory(id: String, archived: Boolean) {
        viewModelScope.launch {
            repo.archiveCategory(id, archived)
            _events.emit(SnackbarEvent.Message(if (archived) "Category archived" else "Category restored"))
        }
    }

    fun mergeCategories(fromId: String, targetId: String) {
        viewModelScope.launch {
            repo.mergeCategories(fromId, targetId)
            _events.emit(SnackbarEvent.Message("Categories merged safely"))
        }
    }

    fun deleteCategory(categoryId: String, reassignToId: String) {
        viewModelScope.launch {
            repo.deleteCategoryWithReassign(categoryId, reassignToId)
            _events.emit(SnackbarEvent.Message("Category deleted & transactions reassigned"))
        }
    }

    fun reorderCategories(ordered: List<CategoryEntity>) {
        viewModelScope.launch { repo.moveCategoryOrder(ordered) }
    }

    // Rules & Budgets
    fun saveRule(rule: MerchantRuleEntity) {
        viewModelScope.launch {
            repo.upsertRule(rule)
            _events.emit(SnackbarEvent.Message("Merchant rule saved"))
        }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            repo.deleteRule(id)
            _events.emit(SnackbarEvent.Message("Rule deleted"))
        }
    }

    fun saveBudget(categoryId: String, limitMinor: Long, enabled: Boolean) {
        viewModelScope.launch {
            repo.upsertBudget(BudgetEntity(categoryId, limitMinor, enabled))
            _events.emit(SnackbarEvent.Message("Budget updated"))
        }
    }

    fun deleteBudget(categoryId: String) {
        viewModelScope.launch { repo.deleteBudget(categoryId) }
    }

    // Sync
    fun setSmsSourceEnabled(enabled: Boolean) {
        viewModelScope.launch {
            refreshSmsPermissionStatus()
            syncCoordinator.setSourceEnabled(SourceType.SMS, enabled)
            if (enabled && smsReader.hasSmsPermission()) {
                triggerManualSync(SyncTrigger.MANUAL)
            }
        }
    }

    fun triggerManualSync(trigger: SyncTrigger = SyncTrigger.MANUAL) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val granted = smsReader.hasSmsPermission()
                _hasSmsPerm.value = granted
                syncCoordinator.reconcileSmsPermissionState(granted)
                val summary = syncCoordinator.runSync(trigger)
                _events.emit(SnackbarEvent.Message(summary.message))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun clearSyncLogs() {
        viewModelScope.launch {
            repo.clearSyncLogs()
            _events.emit(SnackbarEvent.Message("Sync log cleared (transactions untouched)"))
        }
    }

    fun reclassifyExistingTransactions() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                val updated = repo.reclassifyExistingTransactions()
                val msg = if (updated > 0) {
                    "Re-analyzed & upgraded $updated transaction${if (updated == 1) "" else "s"} (manual edits preserved)"
                } else {
                    "All transactions are already classified with the latest rules"
                }
                _events.emit(SnackbarEvent.Message(msg))
            } finally {
                _isSyncing.value = false
            }
        }
    }

    // CSV Statement Import
    fun previewCsv(content: String, fileName: String) {
        _csvPreview.value = CsvStatementParser.parseCsv(content, fileName.ifBlank { "stmt" })
    }

    fun dismissCsvPreview() {
        _csvPreview.value = null
    }

    fun commitCsvRows(rows: List<CsvPreviewRow>) {
        viewModelScope.launch {
            val res = repo.importCsvRows(rows)
            _csvPreview.value = null
            _events.emit(
                SnackbarEvent.Message("Imported ${res.created} new, ${res.matched} matched, ${res.duplicatesIgnored} skipped")
            )
        }
    }

    // Export / Backup / Clear
    suspend fun buildCsvExport(): String = repo.exportCsv()
    suspend fun buildEncryptedBackup(): String = repo.exportEncryptedBackup()

    fun restoreEncryptedBackup(encoded: String) {
        viewModelScope.launch {
            runCatching { repo.restoreEncryptedBackup(encoded) }
                .onSuccess { count -> _events.emit(SnackbarEvent.Message("Restored $count transactions from encrypted backup")) }
                .onFailure { err -> _events.emit(SnackbarEvent.Message("Restore failed: ${err.message}")) }
        }
    }

    fun clearAllData(resetCategories: Boolean) {
        viewModelScope.launch {
            repo.deleteAllUserData(keepCategoriesAndRules = !resetCategories)
            prefs.setSampleDataLoaded(false)
            _events.emit(SnackbarEvent.Message("All local transaction data deleted"))
        }
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(SnackbarEvent.Message(text)) }
    }
}

private data class Quint<A, B, C, D, E>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E
)

private data class MetaBundle(
    val budgets: List<BudgetEntity>,
    val bills: List<BillReminderEntity>,
    val syncStates: List<SyncStateEntity>,
    val syncLogs: List<SyncLogEntity>,
    val ignored: List<IgnoredSourceEntity>,
    val preferences: UserPreferences
)

private data class ControlState(
    val period: PeriodFilter,
    val customRange: Pair<Long?, Long?>,
    val filters: TransactionFilters,
    val isSyncing: Boolean,
    val hasSmsPermission: Boolean,
    val initialized: Boolean
)

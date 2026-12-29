package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.InitialImportRange
import com.example.data.model.SyncIntervalOption
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "expenselens_prefs")

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val onboardingCompleted: Boolean = false,
    val autoSyncEnabled: Boolean = true,
    val syncInterval: SyncIntervalOption = SyncIntervalOption.HOUR_1,
    val initialImportRange: InitialImportRange = InitialImportRange.DAYS_90,
    val wifiOnlyEmailSync: Boolean = true,
    val sampleDataLoaded: Boolean = false,
    val showSampleDataBanner: Boolean = true,
    val budgetsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val autoLearnRules: Boolean = true,
    val billRemindersEnabled: Boolean = true,
    val budgetAlertsEnabled: Boolean = true
)

class AppPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val SYNC_INTERVAL = stringPreferencesKey("sync_interval")
        val INITIAL_IMPORT_RANGE = stringPreferencesKey("initial_import_range")
        val WIFI_ONLY_EMAIL = booleanPreferencesKey("wifi_only_email")
        val SAMPLE_DATA_LOADED = booleanPreferencesKey("sample_data_loaded")
        val SHOW_SAMPLE_BANNER = booleanPreferencesKey("show_sample_banner")
        val BUDGETS_ENABLED = booleanPreferencesKey("budgets_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val AUTO_LEARN_RULES = booleanPreferencesKey("auto_learn_rules")
        val DB_SEEDED = booleanPreferencesKey("db_seeded")
        val TRASH_RETENTION_DAYS = intPreferencesKey("trash_retention_days")
        val BILL_REMINDERS_ENABLED = booleanPreferencesKey("bill_reminders_enabled")
        val BUDGET_ALERTS_ENABLED = booleanPreferencesKey("budget_alerts_enabled")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.LIGHT,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
            syncInterval = prefs[Keys.SYNC_INTERVAL]?.let { runCatching { SyncIntervalOption.valueOf(it) }.getOrNull() } ?: SyncIntervalOption.HOUR_1,
            initialImportRange = prefs[Keys.INITIAL_IMPORT_RANGE]?.let { runCatching { InitialImportRange.valueOf(it) }.getOrNull() } ?: InitialImportRange.DAYS_90,
            wifiOnlyEmailSync = prefs[Keys.WIFI_ONLY_EMAIL] ?: true,
            sampleDataLoaded = prefs[Keys.SAMPLE_DATA_LOADED] ?: false,
            showSampleDataBanner = prefs[Keys.SHOW_SAMPLE_BANNER] ?: true,
            budgetsEnabled = prefs[Keys.BUDGETS_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            autoLearnRules = prefs[Keys.AUTO_LEARN_RULES] ?: true,
            billRemindersEnabled = prefs[Keys.BILL_REMINDERS_ENABLED] ?: true,
            budgetAlertsEnabled = prefs[Keys.BUDGET_ALERTS_ENABLED] ?: true
        )
    }

    val isDbSeededFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.DB_SEEDED] ?: false }

    suspend fun setDbSeeded(value: Boolean) {
        context.dataStore.edit { it[Keys.DB_SEEDED] = value }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun setSyncInterval(option: SyncIntervalOption) {
        context.dataStore.edit { it[Keys.SYNC_INTERVAL] = option.name }
    }

    suspend fun setInitialImportRange(range: InitialImportRange) {
        context.dataStore.edit { it[Keys.INITIAL_IMPORT_RANGE] = range.name }
    }

    suspend fun setWifiOnlyEmailSync(enabled: Boolean) {
        context.dataStore.edit { it[Keys.WIFI_ONLY_EMAIL] = enabled }
    }

    suspend fun setSampleDataLoaded(loaded: Boolean) {
        context.dataStore.edit {
            it[Keys.SAMPLE_DATA_LOADED] = loaded
            if (loaded) it[Keys.SHOW_SAMPLE_BANNER] = true
        }
    }

    suspend fun setBudgetsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGETS_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setAutoLearnRules(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LEARN_RULES] = enabled }
    }

    suspend fun setBillRemindersEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BILL_REMINDERS_ENABLED] = enabled }
    }

    suspend fun setBudgetAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BUDGET_ALERTS_ENABLED] = enabled }
    }
}

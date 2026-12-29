package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ThemeMode
import com.example.domain.CurrencyFormatter
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    state: MainUiState,
    viewModel: ExpenseViewModel,
    onOpenAccounts: () -> Unit = {},
    onOpenBills: () -> Unit = {},
    onOpenSyncCenter: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenTrash: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val csvPreview by viewModel.csvPreview.collectAsStateWithLifecycle()
    var showClearConfirm by remember { mutableStateOf(false) }

    // SAF CSV Export
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val csv = viewModel.buildCsvExport()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(csv.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess { viewModel.emitMessage("CSV exported locally") }
                    .onFailure { viewModel.emitMessage("Export failed: ${it.message}") }
            }
        }
    }

    // SAF Encrypted Backup Export
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val encrypted = viewModel.buildEncryptedBackup()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(encrypted.toByteArray(Charsets.UTF_8))
                        }
                    }
                }.onSuccess { viewModel.emitMessage("Encrypted backup saved (AES-256-GCM)") }
                    .onFailure { viewModel.emitMessage("Backup failed: ${it.message}") }
            }
        }
    }

    // SAF Encrypted Backup Restore
    val restoreBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                }.onSuccess { encoded ->
                    if (encoded.isNotBlank()) viewModel.restoreEncryptedBackup(encoded)
                }.onFailure { viewModel.emitMessage("Could not read backup file") }
            }
        }
    }

    // SAF CSV Statement Import
    val importCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                }.onSuccess { content ->
                    viewModel.previewCsv(content, uri.lastPathSegment ?: "statement")
                }.onFailure { viewModel.emitMessage("Could not read CSV file") }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Data sources, categories, local backups & privacy",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Core Management Hub
        item {
            VaultCard(contentPadding = 4.dp) {
                SettingsRow(
                    icon = Icons.Rounded.AccountBalance,
                    title = "Cards & Bank Accounts",
                    subtitle = "${state.accountSummaries.size} account${if (state.accountSummaries.size == 1) "" else "s"} detected — view expenses per card",
                    onClick = onOpenAccounts,
                    testTag = "settings_accounts"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Bills, EMIs & Reminders",
                    subtitle = "${state.billReminders.count { it.enabled }} active reminders & due-date alerts",
                    onClick = onOpenBills,
                    testTag = "settings_bills"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Sync,
                    title = "Sync & Data Sources",
                    subtitle = "SMS & Gmail checkpoints, 1h schedule, sync log",
                    onClick = onOpenSyncCenter,
                    testTag = "settings_sync_center"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Category,
                    title = "Categories & Subcategories",
                    subtitle = "${state.categories.count { !it.isArchived }} active categories • merge, archive, reorder",
                    onClick = onOpenCategories,
                    testTag = "settings_categories"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Rule,
                    title = "Merchant Rules",
                    subtitle = "${state.rules.count { it.enabled }} active auto-classification rules",
                    onClick = onOpenRules,
                    testTag = "settings_rules"
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.RestoreFromTrash,
                    title = "Trash & Ignored Sources",
                    subtitle = "${state.deletedTransactions.size} deleted • ${state.ignoredSources.size} ignored patterns",
                    onClick = onOpenTrash,
                    testTag = "settings_trash"
                )
            }
        }

        // Appearance
        item {
            SectionHeader(title = "Appearance & preferences")
            Spacer(Modifier.height(4.dp))
            VaultCard {
                Text("Theme", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.preferences.themeMode == mode
                        Surface(
                            onClick = { viewModel.setThemeMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show Budgets tab", style = MaterialTheme.typography.titleSmall)
                        Text("Optional monthly limits & recurring detection", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.preferences.budgetsEnabled, onCheckedChange = viewModel::setBudgetsEnabled)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Budget overspend alerts", style = MaterialTheme.typography.titleSmall)
                        Text("Notify when a category reaches 80% or 100%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = state.preferences.budgetAlertsEnabled, onCheckedChange = viewModel::setBudgetAlertsEnabled)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sample demo data", style = MaterialTheme.typography.titleSmall)
                        Text("Off by default. Toggle on only to preview charts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = state.transactions.any { it.isSampleData },
                        onCheckedChange = viewModel::toggleSampleData
                    )
                }
            }
        }

        // Import / Export / Encrypted Backup
        item {
            SectionHeader(title = "Local import, export & backup")
            Spacer(Modifier.height(4.dp))
            VaultCard(contentPadding = 4.dp) {
                SettingsRow(
                    icon = Icons.Rounded.UploadFile,
                    title = "Import bank statement (CSV)",
                    subtitle = "Preview rows & deduplicate before saving",
                    onClick = { importCsvLauncher.launch(arrayOf("text/*", "application/csv")) }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Download,
                    title = "Export transactions to CSV",
                    subtitle = "Save portable spreadsheet via Android file picker",
                    onClick = { exportCsvLauncher.launch("expenselens_ledger.csv") }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Backup,
                    title = "Create encrypted backup",
                    subtitle = "AES-256-GCM key stored in Android Keystore",
                    onClick = { exportBackupLauncher.launch("expenselens_backup.enc") }
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                SettingsRow(
                    icon = Icons.Rounded.Security,
                    title = "Restore encrypted backup",
                    subtitle = "Restores records on this same device Keystore",
                    onClick = { restoreBackupLauncher.launch(arrayOf("*/*")) }
                )
            }
        }

        // Privacy & Clear Data
        item {
            VaultCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, tint = ext.income, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Local-first guarantee", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "No raw SMS or transaction records leave this phone. Backups use hardware-backed Android Keystore AES-256-GCM encryption.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                TextButton(
                    onClick = { showClearConfirm = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.DeleteForever, null, tint = ext.expense)
                    Spacer(Modifier.width(6.dp))
                    Text("Delete all local transaction data", color = ext.expense)
                }
            }
        }
    }

    // CSV Import Preview Dialog
    csvPreview?.let { preview ->
        AlertDialog(
            onDismissRequest = viewModel::dismissCsvPreview,
            title = { Text("CSV statement preview") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (preview.errorMessage != null) {
                        Text(preview.errorMessage, color = ext.expense)
                    } else {
                        Text(
                            "Found ${preview.rows.size} valid rows (${preview.skippedRows} skipped). Duplicates will be matched safely.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        preview.rows.take(4).forEach { r ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(r.description.take(22), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(
                                    CurrencyFormatter.format(r.amountMinorUnits, showDecimals = false),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (preview.rows.isNotEmpty()) {
                    Button(onClick = { viewModel.commitCsvRows(preview.rows) }) {
                        Text("Import ${preview.rows.size} rows")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissCsvPreview) { Text("Cancel") }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Delete all transaction data?") },
            text = {
                Text("This permanently deletes all local transactions, sync logs, and source references. Categories and merchant rules can be preserved.")
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ext.expense),
                    onClick = {
                        viewModel.clearAllData(resetCategories = false)
                        showClearConfirm = false
                    }
                ) { Text("Delete ledger") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.InitialImportRange
import com.example.data.model.SourceType
import com.example.data.model.SyncIntervalOption
import com.example.data.model.SyncStatus
import com.example.domain.CurrencyFormatter
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SyncCenterScreen(
    state: MainUiState,
    viewModel: ExpenseViewModel,
    onBack: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val smsState = state.syncStates.firstOrNull { it.sourceType == SourceType.SMS.name }
    val gmailState = state.syncStates.firstOrNull { it.sourceType == SourceType.GMAIL.name }

    val smsPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshSmsPermissionStatus()
        if (granted) viewModel.setSmsSourceEnabled(true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Sync & Data Sources") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .frostedBackdrop(
                    baseColor = MaterialTheme.colorScheme.background,
                    mintGlow = ext.backdropGlowMint,
                    iceGlow = ext.backdropGlowIce,
                    violetGlow = ext.backdropGlowViolet
                )
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Manual Sync Now card
            item {
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Incremental sync", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Each source resumes from its own last successful checkpoint with a 5-min safety overlap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { viewModel.triggerManualSync() },
                            enabled = !state.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sync_center_sync_now")
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            } else {
                                Icon(Icons.Rounded.Sync, null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text("Sync")
                        }
                    }
                }
            }

            // Re-analyze existing transactions card
            item {
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Smart re-classification", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Re-analyze imported SMS for credit card spends, bill payments, UPI, and cross-account self-transfers. Your manual edits stay locked.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Button(
                            onClick = { viewModel.reclassifyExistingTransactions() },
                            enabled = !state.isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sync_center_reclassify")
                        ) {
                            Text("Re-analyze")
                        }
                    }
                }
            }

            // SMS Source Card
            item {
                val status = runCatching { SyncStatus.valueOf(smsState?.lastStatus ?: SyncStatus.PERMISSION_REQUIRED.name) }
                    .getOrDefault(SyncStatus.PERMISSION_REQUIRED)
                val statusLabel = when {
                    status == SyncStatus.IDLE && smsState?.isEnabled == true && state.hasSmsPermission -> "Ready to sync"
                    status == SyncStatus.PERMISSION_REQUIRED && state.hasSmsPermission -> "Ready to sync"
                    else -> status.label
                }
                val statusColor = when {
                    statusLabel == "Ready to sync" -> ext.income
                    status == SyncStatus.SUCCESS -> ext.income
                    status == SyncStatus.FAILED -> ext.expense
                    status == SyncStatus.PERMISSION_REQUIRED -> ext.warning
                    else -> ext.transfer
                }
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Sms, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SMS Inbox", style = MaterialTheme.typography.titleMedium)
                            StatusPill(label = statusLabel, color = statusColor)
                        }
                        Switch(
                            checked = smsState?.isEnabled == true && state.hasSmsPermission,
                            onCheckedChange = { checked ->
                                if (checked && !state.hasSmsPermission) {
                                    smsPermLauncher.launch(Manifest.permission.READ_SMS)
                                } else {
                                    viewModel.setSmsSourceEnabled(checked)
                                }
                            }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Last successful: ${smsState?.lastSuccessfulSyncAt?.let { CurrencyFormatter.formatDateTime(it) } ?: "Never"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Last attempted: ${smsState?.lastAttemptedSyncAt?.let { CurrencyFormatter.formatDateTime(it) } ?: "Never"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Checkpoint: ${smsState?.lastSuccessfulCheckpoint ?: "Initial import pending"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    smsState?.lastError?.let {
                        Spacer(Modifier.height(4.dp))
                        Text("Note: $it", style = MaterialTheme.typography.bodySmall, color = ext.warning)
                    }
                    if (!state.hasSmsPermission) {
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { smsPermLauncher.launch(Manifest.permission.READ_SMS) }) {
                            Text("Grant SMS permission to enable local scanning")
                        }
                    }
                }
            }

            // Gmail Source Card (honest setup status — no fake mock connection!)
            item {
                VaultCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MailOutline, null, tint = MaterialTheme.colorScheme.tertiary)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Gmail Receipts", style = MaterialTheme.typography.titleMedium)
                            StatusPill(label = "OAuth setup required", color = ext.warning)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Live Gmail API incremental history sync requires a Google Cloud OAuth 2.0 Client ID configured with the read-only Gmail scope. Until configured, use on-device SMS detection or CSV bank statement import — no email data is accessed or faked.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Last successful: ${gmailState?.lastSuccessfulSyncAt?.let { CurrencyFormatter.formatDateTime(it) } ?: "Not connected"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Schedule controls
            item {
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Automatic background sync", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Uses WorkManager. Android battery limits may delay exact timing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = state.preferences.autoSyncEnabled,
                            onCheckedChange = viewModel::setAutoSyncEnabled
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Sync interval (default 1 hour)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SyncIntervalOption.entries.forEach { opt ->
                            FilterChip(
                                selected = state.preferences.syncInterval == opt,
                                onClick = { viewModel.setSyncInterval(opt) },
                                label = { Text(opt.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Initial import date range", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        InitialImportRange.entries.forEach { range ->
                            FilterChip(
                                selected = state.preferences.initialImportRange == range,
                                onClick = { viewModel.setInitialImportRange(range) },
                                label = { Text(range.label) }
                            )
                        }
                    }
                }
            }

            // Sync History Log
            item {
                SectionHeader(
                    title = "Sync history",
                    subtitle = "Transactions are separate and kept if you clear logs",
                    actionLabel = if (state.syncLogs.isNotEmpty()) "Clear log" else null,
                    onActionClick = if (state.syncLogs.isNotEmpty()) viewModel::clearSyncLogs else null
                )
            }

            if (state.syncLogs.isEmpty()) {
                item {
                    VaultCard {
                        Text(
                            "No sync runs recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(state.syncLogs, key = { it.id }) { log ->
                    val status = runCatching { SyncStatus.valueOf(log.status) }.getOrDefault(SyncStatus.IDLE)
                    VaultCard(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${log.sourceType} • ${log.triggerType}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (status == SyncStatus.SUCCESS) ext.income else ext.warning
                            )
                        }
                        Text(
                            "${CurrencyFormatter.formatDateTime(log.startedAt)} • ${log.rangeStartLabel} → ${log.rangeEndLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Scanned ${log.itemsScanned} • Found ${log.candidatesFound} • New ${log.transactionsCreated} • Matched ${log.transactionsMatched} • Review ${log.needsReviewCount}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        log.errorSummary?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = ext.expense)
                        }
                    }
                }
            }
        }
    }
}

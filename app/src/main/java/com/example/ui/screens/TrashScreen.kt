package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onRestore: (String) -> Unit,
    onPermanentDelete: (String) -> Unit,
    onUnignore: (sourceType: String, sourceItemId: String) -> Unit
) {
    val ext = ExpenseTheme.extended

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trash & Ignored") },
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(title = "Deleted transactions (${state.deletedTransactions.size})")
            }

            if (state.deletedTransactions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.RestoreFromTrash,
                        title = "Trash is empty",
                        message = "Deleted transactions can be restored here and won't be recreated by sync."
                    )
                }
            } else {
                items(state.deletedTransactions, key = { it.id }) { txn ->
                    VaultCard(contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(txn.merchantDisplayName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${CurrencyFormatter.format(txn.amountMinorUnits)} • ${CurrencyFormatter.formatShortDate(txn.transactionAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = { onRestore(txn.id) }) { Text("Restore") }
                            IconButton(onClick = { onPermanentDelete(txn.id) }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete forever", tint = ext.expense)
                            }
                        }
                    }
                }
            }

            if (state.ignoredSources.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Ignored source tombstones (${state.ignoredSources.size})",
                        subtitle = "Blocked from re-import on future syncs"
                    )
                }
                items(state.ignoredSources, key = { "${it.sourceType}_${it.sourceItemId}" }) { ig ->
                    VaultCard(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${ig.sourceType} • ${ig.senderOrLabel.ifBlank { ig.sourceItemId }}", style = MaterialTheme.typography.titleSmall)
                                Text(ig.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { onUnignore(ig.sourceType, ig.sourceItemId) }) {
                                Text("Unblock")
                            }
                        }
                    }
                }
            }
        }
    }
}

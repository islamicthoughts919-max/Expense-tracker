package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.db.MerchantRuleEntity
import com.example.data.model.PurchaseChannel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onSaveRule: (MerchantRuleEntity) -> Unit,
    onDeleteRule: (String) -> Unit
) {
    val ext = ExpenseTheme.extended
    val catMap = state.categories.associateBy { it.id }
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Merchant rules") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showCreate = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add merchant rule")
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
                    mintGlow = ExpenseTheme.extended.backdropGlowMint,
                    iceGlow = ExpenseTheme.extended.backdropGlowIce,
                    violetGlow = ExpenseTheme.extended.backdropGlowViolet
                )
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.rules.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Rule,
                        title = "No merchant rules",
                        message = "Create rules so patterns like 'DMART' or 'SWIGGY' classify automatically on future syncs.",
                        actionLabel = "Add rule",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(state.rules, key = { it.id }) { rule ->
                    VaultCard(contentPadding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${rule.matchPattern} → ${rule.canonicalMerchantName ?: "Keep"}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val catName = rule.categoryId?.let { catMap[it]?.name } ?: "—"
                                val chName = rule.purchaseChannel?.let {
                                    runCatching { PurchaseChannel.valueOf(it).label }.getOrNull()
                                } ?: "—"
                                Text(
                                    "$catName • $chName",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = rule.enabled,
                                onCheckedChange = { onSaveRule(rule.copy(enabled = it)) }
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete rule", tint = ext.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val topCats = state.categories.filter { it.parentCategoryId == null && !it.isArchived }
        var pattern by remember { mutableStateOf("") }
        var canonical by remember { mutableStateOf("") }
        var catId by remember { mutableStateOf(topCats.firstOrNull()?.id.orEmpty()) }
        var channel by remember { mutableStateOf(PurchaseChannel.ONLINE) }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New merchant rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pattern,
                        onValueChange = { pattern = it },
                        label = { Text("Match pattern (e.g., SWIGGY)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = canonical,
                        onValueChange = { canonical = it },
                        label = { Text("Display name (e.g., Swiggy)") },
                        singleLine = true
                    )
                    Text("Category", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        topCats.take(6).forEach { c ->
                            FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.name) })
                        }
                    }
                    Text("Channel", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PurchaseChannel.ONLINE, PurchaseChannel.OFFLINE, PurchaseChannel.CASH).forEach { ch ->
                            FilterChip(selected = channel == ch, onClick = { channel = ch }, label = { Text(ch.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (pattern.isNotBlank()) {
                        onSaveRule(
                            MerchantRuleEntity(
                                id = "rule_${UUID.randomUUID().toString().take(8)}",
                                matchPattern = pattern.trim().uppercase(),
                                canonicalMerchantName = canonical.trim().ifBlank { null },
                                categoryId = catId.ifBlank { null },
                                purchaseChannel = channel.name,
                                enabled = true
                            )
                        )
                        showCreate = false
                    }
                }) { Text("Save rule") }
            },
            dismissButton = {
                TextButton(onClick = { showCreate = false }) { Text("Cancel") }
            }
        )
    }
}

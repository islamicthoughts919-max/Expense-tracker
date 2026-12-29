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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.RecurringCandidate
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.VaultCard
import com.example.ui.components.colorForKey
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetsScreen(
    state: MainUiState,
    onSaveBudget: (categoryId: String, limitMinor: Long, enabled: Boolean) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onFilterByMerchant: (String) -> Unit,
    onOpenBills: () -> Unit = {},
    onTrackRecurring: (RecurringCandidate) -> Unit = {}
) {
    val ext = ExpenseTheme.extended
    val cal = remember { Calendar.getInstance() }
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val catMap = state.categories.associateBy { it.id }
    val spentMap = state.analytics.categoryBreakdown.associate { it.categoryId to it.amountMinorUnits }
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Budgets & Recurring", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Optional spending limits & detected subscriptions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add category budget")
                }
            }
        }

        if (state.budgets.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.Add,
                    title = "No budgets set",
                    message = "Budgets are completely optional in ExpenseLens. Add one anytime to track monthly limits.",
                    actionLabel = "Add budget",
                    onAction = { showAddDialog = true }
                )
            }
        } else {
            items(state.budgets, key = { it.categoryId }) { budget ->
                val cat = catMap[budget.categoryId]
                val spent = spentMap[budget.categoryId] ?: 0L
                val ratio = if (budget.monthlyLimitMinorUnits > 0) spent.toFloat() / budget.monthlyLimitMinorUnits else 0f
                val over = spent > budget.monthlyLimitMinorUnits
                val nearLimit = !over && ratio >= 0.8f
                val barColor = when {
                    over -> ext.expense
                    nearLimit -> ext.warning
                    else -> colorForKey(cat?.colorKey)
                }
                val projectedMinor = ((spent.toDouble() / dayOfMonth) * daysInMonth).toLong()

                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat?.name ?: "Category", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${CurrencyFormatter.format(spent, showDecimals = false)} of ${CurrencyFormatter.format(budget.monthlyLimitMinorUnits, showDecimals = false)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (over) ext.expense else if (nearLimit) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (spent > 0L && dayOfMonth < daysInMonth) {
                                Text(
                                    text = if (projectedMinor > budget.monthlyLimitMinorUnits) {
                                        "At this pace: ${CurrencyFormatter.format(projectedMinor, showDecimals = false)} (over)"
                                    } else {
                                        "On track · est. ${CurrencyFormatter.format(projectedMinor, showDecimals = false)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (projectedMinor > budget.monthlyLimitMinorUnits) ext.warning else ext.textTertiary
                                )
                            }
                        }
                        Text(
                            "${(ratio * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                        IconButton(onClick = { onDeleteBudget(budget.categoryId) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove budget")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { ratio.coerceIn(0f, 1f) },
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            SectionHeader(
                title = "Detected Bills, EMIs & Recurring",
                subtitle = "Tap Track to add due-date reminders",
                actionLabel = "All reminders",
                onActionClick = onOpenBills
            )
        }

        if (state.analytics.recurringCandidates.isEmpty()) {
            item {
                VaultCard(onClick = onOpenBills) {
                    Text(
                        "No repeating patterns found yet. Tap to manage bills, EMIs, and due-date reminders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val tracked = state.billReminders.map { it.title.lowercase() }.toSet()
            items(state.analytics.recurringCandidates) { rec ->
                VaultCard(onClick = { onFilterByMerchant(rec.merchantName) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Autorenew, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rec.merchantName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${rec.kind.label} • Every ~${rec.intervalDays}d • Next ${CurrencyFormatter.formatShortDate(rec.nextEstimatedMillis)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                CurrencyFormatter.format(rec.averageAmountMinorUnits, showDecimals = false),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (rec.merchantName.lowercase() !in tracked) {
                                TextButton(onClick = { onTrackRecurring(rec) }) {
                                    Text("Track")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        val topCats = state.categories.filter { it.parentCategoryId == null && !it.isArchived }
        var selectedCat by remember { mutableStateOf(topCats.firstOrNull()?.id.orEmpty()) }
        var limitText by remember { mutableStateOf("5000") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Set monthly budget") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        topCats.take(8).forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat.id,
                                onClick = { selectedCat = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = { Text("Monthly limit (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val minor = CurrencyFormatter.parseRupeesToMinorUnits(limitText)
                    if (selectedCat.isNotBlank() && minor != null && minor > 0L) {
                        onSaveBudget(selectedCat, minor, true)
                        showAddDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}

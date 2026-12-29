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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.SplitAllocationEntity
import com.example.domain.CurrencyFormatter
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState
import java.util.UUID

private data class SplitDraft(
    val id: String = "sp_${UUID.randomUUID().toString().take(8)}",
    val categoryId: String,
    val amountText: String,
    val notes: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SplitTransactionScreen(
    txnId: String,
    state: MainUiState,
    viewModel: ExpenseViewModel,
    onBack: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val txn = remember(txnId, state.transactions) { state.transactions.firstOrNull { it.id == txnId } }
    val existingSplits by viewModel.observeSplits(txnId).collectAsStateWithLifecycle(initialValue = emptyList())
    val drafts = remember { mutableStateListOf<SplitDraft>() }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val topCats = remember(state.categories) {
        state.categories.filter { it.parentCategoryId == null && !it.isArchived }
    }

    LaunchedEffect(existingSplits, txn?.id) {
        if (drafts.isEmpty() && txn != null) {
            if (existingSplits.isNotEmpty()) {
                existingSplits.forEach {
                    drafts.add(
                        SplitDraft(
                            id = it.id,
                            categoryId = it.categoryId,
                            amountText = CurrencyFormatter.formatRupeesPlain(it.amountMinorUnits),
                            notes = it.notes
                        )
                    )
                }
            } else {
                val half = txn.amountMinorUnits / 2
                val rem = txn.amountMinorUnits - half
                drafts.add(SplitDraft(categoryId = txn.categoryId ?: topCats.firstOrNull()?.id.orEmpty(), amountText = CurrencyFormatter.formatRupeesPlain(half)))
                drafts.add(SplitDraft(categoryId = topCats.firstOrNull { it.id != txn.categoryId }?.id ?: topCats.firstOrNull()?.id.orEmpty(), amountText = CurrencyFormatter.formatRupeesPlain(rem)))
            }
        }
    }

    val targetMinor = txn?.amountMinorUnits ?: 0L
    val allocatedMinor = drafts.sumOf { CurrencyFormatter.parseRupeesToMinorUnits(it.amountText) ?: 0L }
    val remainingMinor = targetMinor - allocatedMinor

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Split transaction") },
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
                VaultCard {
                    Text(txn?.merchantDisplayName.orEmpty(), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Original total", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(CurrencyFormatter.format(targetMinor), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remaining", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            CurrencyFormatter.format(remainingMinor),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (remainingMinor == 0L) ext.income else ext.expense
                        )
                    }
                    errorMsg?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = ext.expense)
                    }
                }
            }

            itemsIndexed(drafts, key = { _, item -> item.id }) { idx, draft ->
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Split line ${idx + 1}", style = MaterialTheme.typography.titleSmall)
                        if (drafts.size > 1) {
                            IconButton(onClick = { drafts.removeAt(idx) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove split line", tint = ext.expense)
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        topCats.forEach { cat ->
                            FilterChip(
                                selected = draft.categoryId == cat.id,
                                onClick = { drafts[idx] = draft.copy(categoryId = cat.id) },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = draft.amountText,
                        onValueChange = { drafts[idx] = draft.copy(amountText = it); errorMsg = null },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = draft.notes,
                        onValueChange = { drafts[idx] = draft.copy(notes = it) },
                        label = { Text("Note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        val catId = topCats.firstOrNull()?.id.orEmpty()
                        drafts.add(SplitDraft(categoryId = catId, amountText = CurrencyFormatter.formatRupeesPlain(remainingMinor.coerceAtLeast(0L))))
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, null)
                    Text("Add split line")
                }
            }

            item {
                Button(
                    onClick = {
                        val lines = drafts.mapNotNull { d ->
                            val minor = CurrencyFormatter.parseRupeesToMinorUnits(d.amountText) ?: return@mapNotNull null
                            SplitAllocationEntity(
                                id = d.id,
                                transactionId = txnId,
                                categoryId = d.categoryId,
                                amountMinorUnits = minor,
                                notes = d.notes.trim()
                            )
                        }
                        if (lines.size != drafts.size) {
                            errorMsg = "Please enter a valid amount on every split line."
                            return@Button
                        }
                        viewModel.saveSplits(txnId, lines) { res ->
                            res.onSuccess { onBack() }
                                .onFailure { errorMsg = it.message }
                        }
                    },
                    enabled = remainingMinor == 0L,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("split_save_button")
                ) {
                    Text("Save split allocation")
                }
            }
        }
    }
}

package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ReviewStatus
import com.example.domain.CurrencyFormatter
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultCard
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewInboxScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onConfirm: (String) -> Unit,
    onEdit: (String) -> Unit,
    onIgnore: (String) -> Unit,
    onMerge: (dupId: String, targetId: String) -> Unit
) {
    val ext = ExpenseTheme.extended
    val items = state.transactions.filter {
        it.reviewStatus == ReviewStatus.NEEDS_REVIEW.name ||
            it.reviewStatus == ReviewStatus.DUPLICATE_CANDIDATE.name
    }
    val catMap = state.categories.associateBy { it.id }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Needs Review (${items.size})") },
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
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (items.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.CheckCircle,
                        title = "All caught up",
                        message = "No uncertain detections or duplicate candidates waiting for review."
                    )
                }
            } else {
                items(items, key = { it.id }) { txn ->
                    val isDup = txn.reviewStatus == ReviewStatus.DUPLICATE_CANDIDATE.name
                    VaultCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = if (isDup) "Possible Duplicate" else "Confidence ${(txn.parseConfidence * 100).toInt()}%",
                                color = if (isDup) ext.refund else ext.warning
                            )
                            Text(
                                CurrencyFormatter.formatDateTime(txn.transactionAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(txn.merchantDisplayName, style = MaterialTheme.typography.titleMedium)
                                val subLabel = when (txn.transactionType) {
                                    "SELF_TRANSFER" -> "Self Transfer"
                                    "CARD_BILL_PAYMENT" -> "Card Bill Payment"
                                    "TRANSFER" -> "Transfer"
                                    "CASH_WITHDRAWAL" -> "ATM Cash"
                                    else -> catMap[txn.categoryId]?.name ?: "Uncategorised"
                                }
                                Text(
                                    subLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                CurrencyFormatter.format(txn.amountMinorUnits, txn.currencyCode),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!txn.reviewReason.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                txn.reviewReason,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.warning
                            )
                        }
                        if (txn.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                txn.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isDup && txn.duplicateCandidateOfId != null) {
                                Button(
                                    onClick = { onMerge(txn.id, txn.duplicateCandidateOfId) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.MergeType, null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Merge")
                                }
                            } else {
                                Button(
                                    onClick = { onConfirm(txn.id) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Confirm")
                                }
                            }
                            OutlinedButton(
                                onClick = { onEdit(txn.id) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Edit")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (isDup) {
                                TextButton(onClick = { onConfirm(txn.id) }) { Text("Keep separate") }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            TextButton(onClick = { onIgnore(txn.id) }) {
                                Text("Not a transaction", color = ext.expense)
                            }
                        }
                    }
                }
            }
        }
    }
}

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.ReviewStatus
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.SimilarMatch
import com.example.domain.SimilarTransactionMatcher
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.QuickCategorizeSheet
import com.example.ui.components.QuickCategoryChoice
import com.example.ui.components.SimilarTransactionsDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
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
    onMerge: (dupId: String, targetId: String) -> Unit,
    onApplyCategoryBulk: (
        ids: List<String>,
        type: TransactionType,
        categoryId: String?,
        subcategoryId: String?,
        saveRule: Boolean,
        rulePattern: String,
        canonicalMerchant: String?
    ) -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit = {}
) {
    val ext = ExpenseTheme.extended
    val items = state.transactions.filter {
        it.reviewStatus == ReviewStatus.NEEDS_REVIEW.name ||
            it.reviewStatus == ReviewStatus.DUPLICATE_CANDIDATE.name
    }
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    var quickTarget by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingBulk by remember { mutableStateOf<Triple<TransactionEntity, QuickCategoryChoice, List<SimilarMatch>>?>(null) }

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
                                    else -> catMap[txn.categoryId]?.name ?: "Needs category"
                                }
                                Text(
                                    subLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (txn.categoryId == null) ext.warning else MaterialTheme.colorScheme.onSurfaceVariant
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
                                    onClick = { quickTarget = txn },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Categorize")
                                }
                            }
                            OutlinedButton(
                                onClick = { if (isDup) onEdit(txn.id) else onConfirm(txn.id) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (isDup) "Edit" else "Keep")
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

    quickTarget?.let { target ->
        QuickCategorizeSheet(
            transaction = target,
            categories = state.categories,
            onApply = { choice ->
                quickTarget = null
                val similar = SimilarTransactionMatcher.findSimilar(
                    target = target,
                    allTransactions = state.transactions,
                    newType = choice.type.name,
                    newCategoryId = choice.categoryId,
                    newSubcategoryId = choice.subcategoryId
                )
                if (similar.isNotEmpty()) {
                    pendingBulk = Triple(target, choice, similar)
                } else {
                    onApplyCategoryBulk(
                        listOf(target.id),
                        choice.type,
                        choice.categoryId,
                        choice.subcategoryId,
                        choice.rememberRule,
                        choice.rulePattern,
                        target.merchantDisplayName
                    )
                }
            },
            onOpenFullEdit = { onEdit(target.id) },
            onDismiss = { quickTarget = null },
            onSaveCategory = onSaveCategory
        )
    }

    pendingBulk?.let { (target, choice, similar) ->
        val label = if (choice.type.hidesSpendingCategory) {
            choice.type.label
        } else {
            catMap[choice.categoryId]?.name ?: choice.type.label
        }
        SimilarTransactionsDialog(
            targetLabel = label,
            similarMatches = similar,
            categories = state.categories,
            onApplyAll = {
                pendingBulk = null
                onApplyCategoryBulk(
                    listOf(target.id) + similar.map { it.transaction.id },
                    choice.type,
                    choice.categoryId,
                    choice.subcategoryId,
                    true,
                    choice.rulePattern,
                    target.merchantDisplayName
                )
            },
            onOnlyThisOne = {
                pendingBulk = null
                onApplyCategoryBulk(
                    listOf(target.id),
                    choice.type,
                    choice.categoryId,
                    choice.subcategoryId,
                    choice.rememberRule,
                    choice.rulePattern,
                    target.merchantDisplayName
                )
            },
            onDismiss = { pendingBulk = null }
        )
    }
}

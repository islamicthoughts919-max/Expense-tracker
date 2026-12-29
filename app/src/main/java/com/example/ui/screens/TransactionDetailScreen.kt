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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CallSplit
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.db.TransactionEntity
import com.example.data.model.AccountType
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.SourceType
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.SimilarMatch
import com.example.domain.SimilarTransactionMatcher
import com.example.ui.components.HeroVaultCard
import com.example.ui.components.QuickCategorizeSheet
import com.example.ui.components.QuickCategoryChoice
import com.example.ui.components.SimilarTransactionsDialog
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionDetailScreen(
    txnId: String,
    state: MainUiState,
    viewModel: ExpenseViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSplit: () -> Unit,
    onDeleted: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val txn by viewModel.observeTransaction(txnId).collectAsStateWithLifecycle(initialValue = null)
    val sources by viewModel.observeSources(txnId).collectAsStateWithLifecycle(initialValue = emptyList())
    val overrides by viewModel.observeOverrides(txnId).collectAsStateWithLifecycle(initialValue = emptyList())
    val history by viewModel.observeHistory(txnId).collectAsStateWithLifecycle(initialValue = emptyList())
    val splits by viewModel.observeSplits(txnId).collectAsStateWithLifecycle(initialValue = emptyList())

    val catMap = state.categories.associateBy { it.id }
    var showQuickCategorize by remember { mutableStateOf(false) }
    var pendingBulk by remember { mutableStateOf<Pair<QuickCategoryChoice, List<SimilarMatch>>?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Transaction details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("detail_edit_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit transaction")
                    }
                    txn?.let { current ->
                        IconButton(
                            onClick = { viewModel.deleteTransaction(current, onDeleted) },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = ext.expense)
                        }
                    }
                }
            )
        }
    ) { padding ->
        val current = txn
        if (current == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Transaction not found", style = MaterialTheme.typography.titleMedium)
            }
            return@Scaffold
        }

        val type = runCatching { TransactionType.valueOf(current.transactionType) }.getOrDefault(TransactionType.OTHER)
        val accountType = runCatching { AccountType.valueOf(current.accountType) }.getOrDefault(AccountType.UNKNOWN)
        val method = runCatching { PaymentMethod.valueOf(current.paymentMethod) }.getOrDefault(PaymentMethod.UNKNOWN)
        val channel = runCatching { PurchaseChannel.valueOf(current.purchaseChannel) }.getOrDefault(PurchaseChannel.UNKNOWN)
        val mType = runCatching { MerchantType.valueOf(current.merchantType) }.getOrDefault(MerchantType.UNKNOWN)
        val source = runCatching { SourceType.valueOf(current.primarySource) }.getOrDefault(SourceType.MANUAL)
        val overriddenMap = overrides.associateBy { it.fieldName }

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
            item {
                HeroVaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(label = type.label, color = when (type) {
                            TransactionType.INCOME -> ext.income
                            TransactionType.REFUND -> ext.refund
                            TransactionType.CASH_WITHDRAWAL -> ext.warning
                            TransactionType.SELF_TRANSFER, TransactionType.TRANSFER -> ext.transfer
                            TransactionType.CARD_BILL_PAYMENT -> ext.cardBillPay
                            TransactionType.INVESTMENT -> ext.online
                            else -> ext.expense
                        })
                        if (current.isSampleData) {
                            StatusPill(label = "Sample Data", color = ext.warning)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        CurrencyFormatter.format(current.amountMinorUnits, current.currencyCode),
                        style = MaterialTheme.typography.displayLarge,
                        color = androidx.compose.ui.graphics.Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        current.merchantDisplayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.92f)
                    )
                    Text(
                        CurrencyFormatter.formatDateTime(current.transactionAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f)
                    )
                }
            }

            // Quick Actions
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showQuickCategorize = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.2f).testTag("detail_categorize_button")
                    ) {
                        Icon(Icons.Rounded.Category, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Categorize", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onSplit,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.9f).testTag("detail_split_button")
                    ) {
                        Icon(Icons.Rounded.CallSplit, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (splits.isEmpty()) "Split" else "Split (${splits.size})", maxLines = 1)
                    }
                }
            }

            // Properties with manual override protection indicators
            item {
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Classification & details", style = MaterialTheme.typography.titleMedium)
                        if (overrides.isNotEmpty()) {
                            TextButton(onClick = { viewModel.revertAllFields(txnId) }) {
                                Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Revert all")
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val categoryDisplay = when {
                        type == TransactionType.SELF_TRANSFER -> "Self Transfer (excluded from spending)"
                        type == TransactionType.CARD_BILL_PAYMENT -> "Card Bill Payment (no double-counting)"
                        type == TransactionType.TRANSFER -> "Transfer (excluded from spending)"
                        type == TransactionType.CASH_WITHDRAWAL -> "ATM Cash Withdrawal"
                        else -> catMap[current.categoryId]?.name ?: "Needs category"
                    }
                    DetailProp("Category", categoryDisplay, overriddenMap.containsKey("categoryId"))
                    if (!type.hidesSpendingCategory) {
                        DetailProp("Subcategory", catMap[current.subcategoryId]?.name ?: "—", overriddenMap.containsKey("subcategoryId"))
                    }
                    DetailProp("Account type", accountType.label, overriddenMap.containsKey("accountType"))
                    DetailProp("Account", current.accountLabel.ifBlank { "—" }, overriddenMap.containsKey("accountLabel"))
                    if (current.counterpartyAccount.isNotBlank()) {
                        DetailProp("To / Counterparty", current.counterpartyAccount, overriddenMap.containsKey("counterpartyAccount"))
                    }
                    DetailProp("Merchant type", mType.label, overriddenMap.containsKey("merchantType"))
                    DetailProp("Purchase channel", channel.label, overriddenMap.containsKey("purchaseChannel"))
                    DetailProp("Payment method", method.label, overriddenMap.containsKey("paymentMethod"))
                    DetailProp("Source", source.label, false)
                    if (current.notes.isNotBlank()) DetailProp("Notes", current.notes, overriddenMap.containsKey("notes"))
                    if (current.tagsCsv.isNotBlank()) DetailProp("Tags", current.tagsCsv, overriddenMap.containsKey("tagsCsv"))
                    if (current.description.isNotBlank()) DetailProp("Description", current.description, overriddenMap.containsKey("description"))
                }
            }

            // Manual overrides provenance panel
            if (overrides.isNotEmpty()) {
                item {
                    VaultCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, null, tint = ext.income, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Protected manual edits", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            "Future syncs will preserve these fields and never overwrite your changes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        overrides.forEach { ov ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(humanizeField(ov.fieldName), style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "Detected: ${ov.detectedValue.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { viewModel.revertField(txnId, ov.fieldName) }) {
                                    Text("Revert")
                                }
                            }
                        }
                    }
                }
            }

            // Split allocations summary
            if (splits.isNotEmpty()) {
                item {
                    VaultCard(onClick = onSplit) {
                        Text("Split allocations", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        splits.forEach { sp ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(catMap[sp.categoryId]?.name ?: "Category", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    CurrencyFormatter.format(sp.amountMinorUnits, current.currencyCode),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }

            // Source references
            if (sources.isNotEmpty()) {
                item {
                    VaultCard {
                        Text("Source provenance (${sources.size})", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        sources.forEachIndexed { idx, src ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${src.sourceType} • ${src.sourceSenderOrLabel.ifBlank { "Local" }}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (src.sourceReferenceNumber.isNotBlank()) {
                                    Text(
                                        "Ref: ${src.sourceReferenceNumber}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (src.sourceDescriptionSnippet.isNotBlank()) {
                                    Text(
                                        src.sourceDescriptionSnippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (idx < sources.lastIndex) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }
            }

            // Edit history
            if (history.isNotEmpty()) {
                item {
                    VaultCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit history", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(8.dp))
                        history.take(8).forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(humanizeField(entry.fieldName), style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        "${entry.oldValue.ifBlank { "—" }} → ${entry.newValue.ifBlank { "—" }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    CurrencyFormatter.formatDayMonth(entry.changedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Exclude / Ignore controls
            item {
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { viewModel.toggleExcludeFromAnalytics(current.id) }) {
                            Icon(Icons.Rounded.VisibilityOff, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (current.isExcludedFromAnalytics) "Include in totals" else "Exclude from totals")
                        }
                        TextButton(onClick = {
                            viewModel.ignoreTransaction(current.id)
                            onBack()
                        }) {
                            Text("Mark not a txn", color = ext.expense)
                        }
                    }
                }
            }
        }
    }

    val currentForSheet = txn
    if (showQuickCategorize && currentForSheet != null) {
        QuickCategorizeSheet(
            transaction = currentForSheet,
            categories = state.categories,
            onApply = { choice ->
                showQuickCategorize = false
                val similar = SimilarTransactionMatcher.findSimilar(
                    target = currentForSheet,
                    allTransactions = state.transactions,
                    newType = choice.type.name,
                    newCategoryId = choice.categoryId,
                    newSubcategoryId = choice.subcategoryId
                )
                if (similar.isNotEmpty()) {
                    pendingBulk = choice to similar
                } else {
                    viewModel.applyCategoryToTransactions(
                        transactionIds = listOf(currentForSheet.id),
                        type = choice.type,
                        categoryId = choice.categoryId,
                        subcategoryId = choice.subcategoryId,
                        saveRule = choice.rememberRule,
                        rulePattern = choice.rulePattern,
                        canonicalMerchantName = currentForSheet.merchantDisplayName
                    )
                }
            },
            onOpenFullEdit = {
                showQuickCategorize = false
                onEdit()
            },
            onDismiss = { showQuickCategorize = false },
            onSaveCategory = viewModel::saveCategory
        )
    }

    pendingBulk?.let { (choice, similar) ->
        val current = currentForSheet ?: return@let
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
                viewModel.applyCategoryToTransactions(
                    transactionIds = listOf(current.id) + similar.map { it.transaction.id },
                    type = choice.type,
                    categoryId = choice.categoryId,
                    subcategoryId = choice.subcategoryId,
                    saveRule = true,
                    rulePattern = choice.rulePattern,
                    canonicalMerchantName = current.merchantDisplayName
                )
            },
            onOnlyThisOne = {
                pendingBulk = null
                viewModel.applyCategoryToTransactions(
                    transactionIds = listOf(current.id),
                    type = choice.type,
                    categoryId = choice.categoryId,
                    subcategoryId = choice.subcategoryId,
                    saveRule = choice.rememberRule,
                    rulePattern = choice.rulePattern,
                    canonicalMerchantName = current.merchantDisplayName
                )
            },
            onDismiss = { pendingBulk = null }
        )
    }
}

@Composable
private fun DetailProp(label: String, value: String, isOverridden: Boolean) {
    val ext = ExpenseTheme.extended
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (isOverridden) {
                Icon(Icons.Rounded.Lock, contentDescription = "Manually edited", tint = ext.income, modifier = Modifier.size(13.dp))
            }
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        }
    }
}

private fun humanizeField(name: String): String = when (name) {
    "amountMinorUnits" -> "Amount"
    "transactionType" -> "Type"
    "categoryId" -> "Category"
    "subcategoryId" -> "Subcategory"
    "merchantDisplayName" -> "Merchant"
    "merchantType" -> "Merchant type"
    "purchaseChannel" -> "Channel"
    "paymentMethod" -> "Payment method"
    "accountLabel" -> "Account"
    "transactionAt" -> "Date & time"
    "tagsCsv" -> "Tags"
    "created" -> "Created"
    else -> name.replaceFirstChar { it.uppercase() }
}

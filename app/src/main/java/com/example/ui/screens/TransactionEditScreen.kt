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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import com.example.data.model.AccountType
import com.example.data.model.MerchantType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.TransactionType
import com.example.data.db.TransactionEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.SimilarMatch
import com.example.domain.SimilarTransactionMatcher
import com.example.ui.components.CategoryDialogMode
import com.example.ui.components.CategoryQuickEditDialog
import com.example.ui.components.SimilarTransactionsDialog
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.ExpenseViewModel
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditScreen(
    txnId: String?,
    state: MainUiState,
    viewModel: ExpenseViewModel,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val existing = remember(txnId, state.transactions) {
        txnId?.let { id -> state.transactions.firstOrNull { it.id == id } }
    }
    val isEditing = existing != null

    var amountText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var categoryId by remember { mutableStateOf<String?>(null) }
    var subcategoryId by remember { mutableStateOf<String?>(null) }
    var merchant by remember { mutableStateOf("") }
    var merchantType by remember { mutableStateOf(MerchantType.UNKNOWN) }
    var channel by remember { mutableStateOf(PurchaseChannel.OFFLINE) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.UPI) }
    var accountType by remember { mutableStateOf(AccountType.SAVINGS_ACCOUNT) }
    var accountLabel by remember { mutableStateOf("") }
    var counterpartyAccount by remember { mutableStateOf("") }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var tagsCsv by remember { mutableStateOf("") }
    var createRule by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var editCategoriesMode by remember { mutableStateOf(false) }
    var categoryDialogMode by remember { mutableStateOf<CategoryDialogMode?>(null) }
    var pendingBulkSave by remember { mutableStateOf<Pair<TransactionEntity, List<SimilarMatch>>?>(null) }

    LaunchedEffect(existing?.id) {
        if (existing != null) {
            amountText = CurrencyFormatter.formatRupeesPlain(existing.amountMinorUnits)
            type = runCatching { TransactionType.valueOf(existing.transactionType) }.getOrDefault(TransactionType.EXPENSE)
            categoryId = existing.categoryId
            subcategoryId = existing.subcategoryId
            merchant = existing.merchantDisplayName
            merchantType = runCatching { MerchantType.valueOf(existing.merchantType) }.getOrDefault(MerchantType.UNKNOWN)
            channel = runCatching { PurchaseChannel.valueOf(existing.purchaseChannel) }.getOrDefault(PurchaseChannel.UNKNOWN)
            paymentMethod = runCatching { PaymentMethod.valueOf(existing.paymentMethod) }.getOrDefault(PaymentMethod.UNKNOWN)
            accountType = runCatching { AccountType.valueOf(existing.accountType) }.getOrDefault(AccountType.UNKNOWN)
            accountLabel = existing.accountLabel
            counterpartyAccount = existing.counterpartyAccount
            dateMillis = existing.transactionAt
            description = existing.description
            notes = existing.notes
            tagsCsv = existing.tagsCsv
        } else {
            categoryId = state.categories.firstOrNull { it.id == "cat_food" }?.id
                ?: state.categories.firstOrNull { it.parentCategoryId == null && !it.isArchived }?.id
        }
    }

    val topCategories = remember(state.categories) {
        state.categories.filter { it.parentCategoryId == null && !it.isArchived }
    }
    val subCategories = remember(state.categories, categoryId) {
        if (categoryId == null) emptyList()
        else state.categories.filter { it.parentCategoryId == categoryId && !it.isArchived }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit transaction" else "New transaction") },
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
                    mintGlow = ExpenseTheme.extended.backdropGlowMint,
                    iceGlow = ExpenseTheme.extended.backdropGlowIce,
                    violetGlow = ExpenseTheme.extended.backdropGlowViolet
                )
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                VaultCard {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = {
                            amountText = it
                            amountError = null
                        },
                        label = { Text("Amount (₹ INR) *") },
                        prefix = { Text("₹ ") },
                        isError = amountError != null,
                        supportingText = amountError?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("edit_amount_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text("Merchant / payee") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("edit_merchant_input")
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, null)
                        Spacer(Modifier.width(8.dp))
                        Text(CurrencyFormatter.formatDateTime(dateMillis))
                    }
                }
            }

            item {
                VaultCard {
                    Text("Transaction type", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TransactionType.entries.forEach { t ->
                            FilterChip(
                                selected = type == t,
                                onClick = { type = t },
                                label = { Text(t.label) },
                                modifier = Modifier.testTag("type_${t.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (!type.hidesSpendingCategory) {
                item {
                    VaultCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Category", style = MaterialTheme.typography.titleSmall)
                            TextButton(
                                onClick = { editCategoriesMode = !editCategoriesMode },
                                modifier = Modifier.testTag("edit_screen_toggle_cat_edit")
                            ) {
                                Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (editCategoriesMode) "Done" else "Edit")
                            }
                        }
                        if (editCategoriesMode) {
                            Text(
                                "Tap any category or subcategory to rename or customize it.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            topCategories.forEach { cat ->
                                FilterChip(
                                    selected = categoryId == cat.id,
                                    onClick = {
                                        if (editCategoriesMode) {
                                            categoryDialogMode = CategoryDialogMode.Edit(cat)
                                        } else {
                                            categoryId = cat.id
                                            subcategoryId = null
                                        }
                                    },
                                    label = { Text(cat.name) },
                                    leadingIcon = if (editCategoriesMode) {
                                        { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(14.dp)) }
                                    } else null
                                )
                            }
                            FilterChip(
                                selected = false,
                                onClick = { categoryDialogMode = CategoryDialogMode.Create(parentId = null) },
                                label = { Text("New") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp)) },
                                modifier = Modifier.testTag("edit_new_category_chip")
                            )
                        }
                        if (categoryId != null) {
                            Spacer(Modifier.height(10.dp))
                            Text("Subcategory (optional)", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                subCategories.forEach { sub ->
                                    FilterChip(
                                        selected = subcategoryId == sub.id,
                                        onClick = {
                                            if (editCategoriesMode) {
                                                categoryDialogMode = CategoryDialogMode.Edit(sub)
                                            } else {
                                                subcategoryId = if (subcategoryId == sub.id) null else sub.id
                                            }
                                        },
                                        label = { Text(sub.name) },
                                        leadingIcon = if (editCategoriesMode) {
                                            { Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(14.dp)) }
                                        } else null
                                    )
                                }
                                FilterChip(
                                    selected = false,
                                    onClick = { categoryDialogMode = CategoryDialogMode.Create(parentId = categoryId) },
                                    label = { Text("Add sub") },
                                    leadingIcon = { Icon(Icons.Rounded.Add, null, modifier = Modifier.size(15.dp)) },
                                    modifier = Modifier.testTag("edit_new_subcategory_chip")
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    VaultCard {
                        Text(type.label, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Excluded from spending & income totals automatically so your analytics stay accurate.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                VaultCard {
                    Text("Purchase channel", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PurchaseChannel.entries.forEach { ch ->
                            FilterChip(
                                selected = channel == ch,
                                onClick = { channel = ch },
                                label = { Text(ch.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Payment method", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { pm ->
                            FilterChip(
                                selected = paymentMethod == pm,
                                onClick = { paymentMethod = pm },
                                label = { Text(pm.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Merchant type", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MerchantType.entries.forEach { mt ->
                            FilterChip(
                                selected = merchantType == mt,
                                onClick = { merchantType = mt },
                                label = { Text(mt.label) }
                            )
                        }
                    }
                }
            }

            item {
                VaultCard {
                    Text("Account type", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccountType.entries.forEach { at ->
                            FilterChip(
                                selected = accountType == at,
                                onClick = { accountType = at },
                                label = { Text(at.shortLabel) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = accountLabel,
                        onValueChange = { accountLabel = it },
                        label = { Text("Account / Card label (e.g., HDFC ••4821)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (type.hidesSpendingCategory) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = counterpartyAccount,
                            onValueChange = { counterpartyAccount = it },
                            label = { Text("Destination account / card (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Private notes") },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tagsCsv,
                        onValueChange = { tagsCsv = it },
                        label = { Text("Tags (comma separated, e.g. Family, Work)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (isEditing) {
                item {
                    VaultCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Remember rule for this merchant", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Apply category, channel & merchant type automatically to future matches.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = createRule, onCheckedChange = { createRule = it })
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val minor = CurrencyFormatter.parseRupeesToMinorUnits(amountText)
                        if (minor == null || minor <= 0L) {
                            amountError = "Enter a valid amount greater than zero"
                            return@Button
                        }
                        val finalCat = if (type.hidesSpendingCategory) null else categoryId
                        val finalSub = if (type.hidesSpendingCategory) null else subcategoryId
                        if (existing != null) {
                            val updated = existing.copy(
                                amountMinorUnits = minor,
                                transactionType = type.name,
                                categoryId = finalCat,
                                subcategoryId = finalSub,
                                merchantDisplayName = merchant.trim().ifBlank { existing.merchantDisplayName },
                                merchantType = merchantType.name,
                                purchaseChannel = channel.name,
                                paymentMethod = paymentMethod.name,
                                accountType = accountType.name,
                                accountLabel = accountLabel.trim(),
                                counterpartyAccount = counterpartyAccount.trim(),
                                transactionAt = dateMillis,
                                description = description.trim(),
                                notes = notes.trim(),
                                tagsCsv = tagsCsv.trim()
                            )
                            val similar = if (existing.categoryId != finalCat || existing.subcategoryId != finalSub || existing.transactionType != type.name) {
                                SimilarTransactionMatcher.findSimilar(
                                    target = updated,
                                    allTransactions = state.transactions,
                                    newType = type.name,
                                    newCategoryId = finalCat,
                                    newSubcategoryId = finalSub
                                )
                            } else emptyList()
                            if (similar.isNotEmpty()) {
                                pendingBulkSave = updated to similar
                            } else {
                                viewModel.updateTransaction(updated, createRule) { onSaved(updated.id) }
                            }
                        } else {
                            viewModel.createManualTransaction(
                                amountMinorUnits = minor,
                                type = type,
                                categoryId = finalCat,
                                subcategoryId = finalSub,
                                merchantName = merchant.trim(),
                                merchantType = merchantType,
                                channel = channel,
                                paymentMethod = paymentMethod,
                                accountType = accountType,
                                accountLabel = accountLabel,
                                counterpartyAccount = counterpartyAccount,
                                transactionAt = dateMillis,
                                description = description,
                                notes = notes,
                                tagsCsv = tagsCsv,
                                onDone = onSaved
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("edit_save_button")
                ) {
                    Text(
                        if (isEditing) "Save changes" else "Save transaction",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = dateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { dateMillis = it }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    pendingBulkSave?.let { (updated, similar) ->
        val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
        val uType = runCatching { TransactionType.valueOf(updated.transactionType) }.getOrDefault(TransactionType.EXPENSE)
        val targetLabel = if (uType.hidesSpendingCategory) uType.label else (catMap[updated.categoryId]?.name ?: uType.label)
        val rulePattern = SimilarTransactionMatcher.extractSuggestedRulePattern(updated.merchantDisplayName, updated.description)
        SimilarTransactionsDialog(
            targetLabel = targetLabel,
            similarMatches = similar,
            categories = state.categories,
            onApplyAll = {
                pendingBulkSave = null
                viewModel.updateTransaction(updated, true) {
                    viewModel.applyCategoryToTransactions(
                        transactionIds = similar.map { it.transaction.id },
                        type = uType,
                        categoryId = updated.categoryId,
                        subcategoryId = updated.subcategoryId,
                        saveRule = true,
                        rulePattern = rulePattern,
                        canonicalMerchantName = updated.merchantDisplayName,
                        onDone = { onSaved(updated.id) }
                    )
                }
            },
            onOnlyThisOne = {
                pendingBulkSave = null
                viewModel.updateTransaction(updated, createRule) { onSaved(updated.id) }
            },
            onDismiss = { pendingBulkSave = null }
        )
    }

    categoryDialogMode?.let { mode ->
        CategoryQuickEditDialog(
            mode = mode,
            nextSortOrder = state.categories.size + 1,
            onSave = { saved ->
                viewModel.saveCategory(saved)
                if (saved.parentCategoryId == null) {
                    categoryId = saved.id
                    subcategoryId = null
                } else {
                    categoryId = saved.parentCategoryId
                    subcategoryId = saved.id
                }
                editCategoriesMode = false
                categoryDialogMode = null
            },
            onDismiss = { categoryDialogMode = null }
        )
    }
}

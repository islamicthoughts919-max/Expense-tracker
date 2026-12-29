package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.CategoryEntity
import com.example.data.db.TransactionEntity
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.SimilarMatch
import com.example.domain.SimilarTransactionMatcher
import com.example.ui.theme.ExpenseTheme
import java.util.UUID

data class QuickCategoryChoice(
    val type: TransactionType,
    val categoryId: String?,
    val subcategoryId: String?,
    val rememberRule: Boolean,
    val rulePattern: String
)

/**
 * Simple one-tap bottom sheet to categorize an unclear transaction (or re-categorize any transaction)
 * with inline category/subcategory creation and editing right while assigning.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCategorizeSheet(
    transaction: TransactionEntity,
    categories: List<CategoryEntity>,
    onApply: (QuickCategoryChoice) -> Unit,
    onOpenFullEdit: () -> Unit,
    onDismiss: () -> Unit,
    onSaveCategory: ((CategoryEntity) -> Unit)? = null
) {
    val ext = ExpenseTheme.extended
    val initialType = runCatching { TransactionType.valueOf(transaction.transactionType) }.getOrDefault(TransactionType.EXPENSE)
    var selectedType by remember { mutableStateOf(initialType) }
    var selectedCategoryId by remember { mutableStateOf(transaction.categoryId) }
    var selectedSubcategoryId by remember { mutableStateOf(transaction.subcategoryId) }
    var rememberRule by remember { mutableStateOf(true) }
    var editCategoriesMode by remember { mutableStateOf(false) }

    // Inline create / edit category dialog state
    var dialogTarget by remember { mutableStateOf<CategoryDialogMode?>(null) }

    val suggestedPattern = remember(transaction.id) {
        SimilarTransactionMatcher.extractSuggestedRulePattern(
            transaction.merchantDisplayName, transaction.description
        )
    }

    val topCategories = remember(categories) {
        categories.filter { it.parentCategoryId == null && !it.isArchived && it.id != "cat_income" }
    }
    val subCategories = remember(categories, selectedCategoryId) {
        if (selectedCategoryId == null) emptyList()
        else categories.filter { it.parentCategoryId == selectedCategoryId && !it.isArchived }
    }

    val quickTypes = listOf(
        TransactionType.EXPENSE,
        TransactionType.INVESTMENT,
        TransactionType.SELF_TRANSFER,
        TransactionType.CARD_BILL_PAYMENT,
        TransactionType.TRANSFER,
        TransactionType.CASH_WITHDRAWAL,
        TransactionType.INCOME
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = transaction.merchantDisplayName,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = CurrencyFormatter.formatDateTime(transaction.transactionAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = CurrencyFormatter.format(transaction.amountMinorUnits, transaction.currencyCode),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (transaction.description.isNotBlank() && transaction.description != transaction.merchantDisplayName) {
                Text(
                    text = transaction.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text("What kind of transaction?", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                quickTypes.forEach { t ->
                    FilterChip(
                        selected = selectedType == t,
                        onClick = {
                            selectedType = t
                            if (t == TransactionType.INVESTMENT && selectedCategoryId == null) {
                                selectedCategoryId = "cat_gold"
                            } else if (t == TransactionType.INCOME) {
                                selectedCategoryId = "cat_income"
                                selectedSubcategoryId = null
                            } else if (t.hidesSpendingCategory) {
                                selectedCategoryId = null
                                selectedSubcategoryId = null
                            }
                        },
                        label = { Text(t.label) },
                        modifier = Modifier.testTag("quick_type_${t.name.lowercase()}")
                    )
                }
            }

            if (!selectedType.hidesSpendingCategory && selectedType != TransactionType.INCOME) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Category", style = MaterialTheme.typography.titleSmall)
                    if (onSaveCategory != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = { editCategoriesMode = !editCategoriesMode },
                                modifier = Modifier.testTag("quick_toggle_edit_cat")
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (editCategoriesMode) "Done editing" else "Edit")
                            }
                        }
                    }
                }
                if (editCategoriesMode) {
                    Text(
                        text = "Tap any category or subcategory below to rename or customize it.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    topCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                if (editCategoriesMode && onSaveCategory != null) {
                                    dialogTarget = CategoryDialogMode.Edit(cat)
                                } else {
                                    selectedCategoryId = cat.id
                                    selectedSubcategoryId = null
                                }
                            },
                            label = { Text(cat.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (editCategoriesMode) Icons.Rounded.Edit else iconForKey(cat.iconKey),
                                    contentDescription = null,
                                    tint = colorForKey(cat.colorKey),
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("quick_cat_${cat.id}")
                        )
                    }
                    if (onSaveCategory != null) {
                        FilterChip(
                            selected = false,
                            onClick = { dialogTarget = CategoryDialogMode.Create(parentId = null) },
                            label = { Text("New") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Add, contentDescription = "New category", modifier = Modifier.size(16.dp))
                            },
                            modifier = Modifier.testTag("quick_new_category_chip")
                        )
                    }
                }

                if (selectedCategoryId != null && (subCategories.isNotEmpty() || onSaveCategory != null)) {
                    Text("Subcategory (optional)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        subCategories.forEach { sub ->
                            FilterChip(
                                selected = selectedSubcategoryId == sub.id,
                                onClick = {
                                    if (editCategoriesMode && onSaveCategory != null) {
                                        dialogTarget = CategoryDialogMode.Edit(sub)
                                    } else {
                                        selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                    }
                                },
                                label = { Text(sub.name) },
                                leadingIcon = if (editCategoriesMode) {
                                    {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = "Edit ${sub.name}",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                        if (onSaveCategory != null && selectedCategoryId != null) {
                            FilterChip(
                                selected = false,
                                onClick = { dialogTarget = CategoryDialogMode.Create(parentId = selectedCategoryId) },
                                label = { Text("Add sub") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Add, contentDescription = "New subcategory", modifier = Modifier.size(15.dp))
                                },
                                modifier = Modifier.testTag("quick_new_subcategory_chip")
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = if (selectedType.isSelfOrCardMovement) {
                        "Excluded from spending & income totals automatically."
                    } else if (selectedType == TransactionType.INCOME) {
                        "Counted under Income."
                    } else {
                        "Tracked separately from regular expenses."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.income
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Remember for future matches", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (suggestedPattern.isNotBlank()) "Auto-tag \"$suggestedPattern\" next time" else "Learn this merchant automatically",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = rememberRule,
                    onCheckedChange = { rememberRule = it }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenFullEdit()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("More options")
                }
                Button(
                    enabled = selectedType.hidesSpendingCategory || selectedType == TransactionType.INCOME || selectedCategoryId != null,
                    onClick = {
                        onApply(
                            QuickCategoryChoice(
                                type = selectedType,
                                categoryId = if (selectedType.hidesSpendingCategory) null else selectedCategoryId,
                                subcategoryId = if (selectedType.hidesSpendingCategory) null else selectedSubcategoryId,
                                rememberRule = rememberRule,
                                rulePattern = suggestedPattern
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_categorize_save")
                ) {
                    Text("Save")
                }
            }
        }
    }

    dialogTarget?.let { mode ->
        if (onSaveCategory != null) {
            CategoryQuickEditDialog(
                mode = mode,
                nextSortOrder = categories.size + 1,
                onSave = { saved ->
                    onSaveCategory(saved)
                    if (saved.parentCategoryId == null) {
                        selectedCategoryId = saved.id
                        selectedSubcategoryId = null
                    } else {
                        selectedCategoryId = saved.parentCategoryId
                        selectedSubcategoryId = saved.id
                    }
                    editCategoriesMode = false
                    dialogTarget = null
                },
                onDismiss = { dialogTarget = null }
            )
        }
    }
}

sealed interface CategoryDialogMode {
    data class Create(val parentId: String?) : CategoryDialogMode
    data class Edit(val existing: CategoryEntity) : CategoryDialogMode
}

/**
 * Reusable inline dialog to create or rename/customize a category or subcategory
 * right while assigning a transaction (no navigation away required).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryQuickEditDialog(
    mode: CategoryDialogMode,
    nextSortOrder: Int,
    onSave: (CategoryEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val existing = (mode as? CategoryDialogMode.Edit)?.existing
    val isSub = (mode is CategoryDialogMode.Create && mode.parentId != null) ||
        (existing?.parentCategoryId != null)
    var name by remember(mode) { mutableStateOf(existing?.name.orEmpty()) }
    var colorKey by remember(mode) { mutableStateOf(existing?.colorKey ?: "emerald") }
    var iconKey by remember(mode) { mutableStateOf(existing?.iconKey ?: if (isSub) "category" else "receipt_long") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "Edit ${if (isSub) "subcategory" else "category"}"
                    isSub -> "New subcategory"
                    else -> "New category"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isSub) "Subcategory name" else "Category name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("inline_category_name_input")
                )
                Text("Color", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvailableColorKeys.take(10).forEach { ck ->
                        val selected = ck == colorKey
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(colorForKey(ck))
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorKey = ck }
                        )
                    }
                }
                Text("Icon", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvailableIconKeys.take(18).forEach { ik ->
                        val selected = ik == iconKey
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) colorForKey(colorKey).copy(alpha = 0.24f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 0.dp,
                                    color = if (selected) colorForKey(colorKey) else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { iconKey = ik },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForKey(ik),
                                contentDescription = ik,
                                tint = if (selected) colorForKey(colorKey) else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val trimmed = name.trim()
                    val entity = if (existing != null) {
                        existing.copy(name = trimmed, colorKey = colorKey, iconKey = iconKey)
                    } else {
                        val prefix = if (isSub) "sub_" else "cat_"
                        CategoryEntity(
                            id = "${prefix}${UUID.randomUUID().toString().take(8)}",
                            name = trimmed,
                            parentCategoryId = (mode as CategoryDialogMode.Create).parentId,
                            iconKey = iconKey,
                            colorKey = colorKey,
                            sortOrder = nextSortOrder,
                            isArchived = false,
                            isSystemDefault = false
                        )
                    }
                    onSave(entity)
                },
                modifier = Modifier.testTag("inline_category_save_button")
            ) {
                Text(if (existing != null) "Save" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Confirmation prompt displayed when categorizing a transaction finds other similar
 * past transactions (same merchant / shared keyword / similar recurring amount).
 */
@Composable
fun SimilarTransactionsDialog(
    targetLabel: String,
    similarMatches: List<SimilarMatch>,
    categories: List<CategoryEntity>,
    onApplyAll: () -> Unit,
    onOnlyThisOne: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val catMap = remember(categories) { categories.associateBy { it.id } }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(ext.income.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.income)
            }
        },
        title = {
            Text(
                text = "Found ${similarMatches.size} similar transaction${if (similarMatches.size == 1) "" else "s"}",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Update them to $targetLabel too and remember this rule for future transactions?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(2.dp))
                similarMatches.take(4).forEach { match ->
                    val t = match.transaction
                    val currentLabel = catMap[t.categoryId]?.name ?: "Needs category"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t.merchantDisplayName,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${CurrencyFormatter.formatShortDate(t.transactionAt)} · was $currentLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = CurrencyFormatter.format(t.amountMinorUnits, t.currencyCode, showDecimals = false),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (similarMatches.size > 4) {
                    Text(
                        text = "+${similarMatches.size - 4} more similar",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.income
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onApplyAll,
                modifier = Modifier.testTag("similar_apply_all_button")
            ) {
                Text("Update all ${similarMatches.size + 1}")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onOnlyThisOne,
                modifier = Modifier.testTag("similar_only_one_button")
            ) {
                Text("Only this one")
            }
        }
    )
}

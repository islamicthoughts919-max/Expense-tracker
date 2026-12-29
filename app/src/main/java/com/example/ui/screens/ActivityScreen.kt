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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.data.model.PaymentMethod
import com.example.data.model.PurchaseChannel
import com.example.data.model.ReviewStatus
import com.example.data.model.SortOrder
import com.example.data.model.SourceType
import com.example.data.model.TransactionFilters
import com.example.data.model.TransactionType
import com.example.data.model.PeriodFilter
import com.example.domain.AnalyticsEngine
import com.example.domain.CurrencyFormatter
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.DateRangeSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.TransactionRow
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActivityScreen(
    state: MainUiState,
    filteredTransactions: List<com.example.data.db.TransactionEntity>,
    onUpdateFilters: ((TransactionFilters) -> TransactionFilters) -> Unit,
    onClearFilters: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onOpenReviewInbox: () -> Unit,
    onAddTransaction: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val catMap = state.categories.associateBy { it.id }
    val splitTxnIds = state.splits.map { it.transactionId }.toSet()
    var showFilterSheet by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showDateSheet by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    var activeDatePreset by remember(state.filters.customStartMillis, state.filters.customEndMillis) {
        mutableStateOf<PeriodFilter?>(null)
    }

    val grouped = remember(filteredTransactions) {
        filteredTransactions.groupBy { CurrencyFormatter.formatMediumDate(it.transactionAt) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            )
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Activity", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "${filteredTransactions.size} record${if (filteredTransactions.size != 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onAddTransaction,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 4.dp,
                    modifier = Modifier.testTag("activity_add_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "Add expense",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            "Add",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.testTag("activity_sort_button")
                ) {
                    Icon(Icons.Rounded.Sort, contentDescription = "Sort")
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false }
                ) {
                    SortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                onUpdateFilters { it.copy(sortOrder = order) }
                                showSortMenu = false
                            }
                        )
                    }
                }
                Surface(
                    onClick = { showFilterSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    color = if (state.filters.activeFilterCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.testTag("activity_filter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.FilterList,
                            contentDescription = "Filters",
                            tint = if (state.filters.activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if (state.filters.activeFilterCount > 0) "Filter (${state.filters.activeFilterCount})" else "Filter",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // Search box
        OutlinedTextField(
            value = state.filters.query,
            onValueChange = { q -> onUpdateFilters { it.copy(query = q) } },
            placeholder = { Text("Search merchant, amount, category, notes…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.filters.query.isNotEmpty()) {
                    IconButton(onClick = { onUpdateFilters { it.copy(query = "") } }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("activity_search_input")
        )

        Spacer(Modifier.height(10.dp))

        // Quick date range & active filter chips strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val hasDateFilter = state.filters.customStartMillis != null || state.filters.customEndMillis != null
            val dateLabel = if (hasDateFilter) {
                val s = state.filters.customStartMillis?.let { CurrencyFormatter.formatShortDate(it) } ?: "Any"
                val e = state.filters.customEndMillis?.let { CurrencyFormatter.formatShortDate(it) } ?: "Today"
                "$s – $e"
            } else {
                "All dates"
            }
            FilterChip(
                selected = hasDateFilter,
                onClick = { showDateSheet = true },
                label = { Text(dateLabel) },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = "Date range", modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("activity_date_range_chip")
            )
            if (state.filters.activeFilterCount > 0) {
                TextButton(onClick = onClearFilters) {
                    Text("Clear (${state.filters.activeFilterCount})")
                }
            }
            state.filters.merchant?.let { m ->
                Text(m, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            state.filters.categoryId?.let { cid ->
                Text(catMap[cid]?.name ?: "Category", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.analytics.needsReviewCount > 0 && state.filters.activeFilterCount == 0 && state.filters.query.isBlank()) {
                item {
                    VaultCard(
                        onClick = onOpenReviewInbox,
                        backgroundColor = ext.warningContainer.copy(alpha = if (ext.isDark) 0.55f else 0.85f),
                        contentPadding = 12.dp
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = ext.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Needs Review Inbox (${state.analytics.needsReviewCount})",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text("Open", style = MaterialTheme.typography.labelLarge, color = ext.warning)
                        }
                    }
                }
            }

            if (filteredTransactions.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.ReceiptLong,
                        title = "No matching transactions",
                        message = if (state.filters.activeFilterCount > 0 || state.filters.query.isNotBlank())
                            "Try clearing a filter or searching another term."
                        else "Start by adding an expense or importing a bank statement CSV.",
                        actionLabel = if (state.filters.activeFilterCount > 0) "Clear filters" else "Add transaction",
                        onAction = {
                            if (state.filters.activeFilterCount > 0) onClearFilters() else onAddTransaction()
                        }
                    )
                }
            } else {
                grouped.forEach { (dateHeader, dayList) ->
                    item(key = "hdr_$dateHeader") {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }
                    item(key = "grp_$dateHeader") {
                        VaultCard(contentPadding = 4.dp) {
                            dayList.forEachIndexed { idx, txn ->
                                TransactionRow(
                                    txn = txn,
                                    category = txn.categoryId?.let { catMap[it] },
                                    isSplit = splitTxnIds.contains(txn.id),
                                    onClick = { onOpenTransaction(txn.id) }
                                )
                                if (idx < dayList.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter transactions", style = MaterialTheme.typography.headlineMedium)
                    TextButton(onClick = onClearFilters) { Text("Reset") }
                }

                Text("Transaction type", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TransactionType.entries.forEach { t ->
                        FilterChip(
                            selected = state.filters.type == t,
                            onClick = { onUpdateFilters { it.copy(type = if (it.type == t) null else t) } },
                            label = { Text(t.label) }
                        )
                    }
                }

                Text("Account type", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountType.entries.filter { it != AccountType.UNKNOWN }.forEach { at ->
                        FilterChip(
                            selected = state.filters.accountType == at,
                            onClick = { onUpdateFilters { it.copy(accountType = if (it.accountType == at) null else at) } },
                            label = { Text(at.shortLabel) }
                        )
                    }
                }

                Text("Channel", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PurchaseChannel.entries.forEach { ch ->
                        FilterChip(
                            selected = state.filters.channel == ch,
                            onClick = { onUpdateFilters { it.copy(channel = if (it.channel == ch) null else ch) } },
                            label = { Text(ch.label) }
                        )
                    }
                }

                Text("Payment method", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = state.filters.paymentMethod == pm,
                            onClick = { onUpdateFilters { it.copy(paymentMethod = if (it.paymentMethod == pm) null else pm) } },
                            label = { Text(pm.label) }
                        )
                    }
                }

                Text("Source", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SourceType.entries.forEach { src ->
                        FilterChip(
                            selected = state.filters.source == src,
                            onClick = { onUpdateFilters { it.copy(source = if (it.source == src) null else src) } },
                            label = { Text(src.label) }
                        )
                    }
                }

                Text("Review status", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReviewStatus.entries.forEach { rs ->
                        FilterChip(
                            selected = state.filters.reviewStatus == rs,
                            onClick = { onUpdateFilters { it.copy(reviewStatus = if (it.reviewStatus == rs) null else rs) } },
                            label = { Text(rs.label) }
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.categories.filter { it.parentCategoryId == null && !it.isArchived }.forEach { cat ->
                        FilterChip(
                            selected = state.filters.categoryId == cat.id,
                            onClick = { onUpdateFilters { it.copy(categoryId = if (it.categoryId == cat.id) null else cat.id) } },
                            label = { Text(cat.name) }
                        )
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Apply filters")
                }
            }
        }
    }

    if (showDateSheet) {
        DateRangeSheet(
            selectedPeriod = activeDatePreset,
            customStartMillis = state.filters.customStartMillis,
            customEndMillis = state.filters.customEndMillis,
            includeAllDatesOption = true,
            onSelectAllDates = {
                activeDatePreset = null
                onUpdateFilters { it.copy(customStartMillis = null, customEndMillis = null) }
            },
            onSelectPreset = { preset ->
                activeDatePreset = preset
                val range = AnalyticsEngine.computePeriodRange(preset)
                onUpdateFilters { it.copy(customStartMillis = range.startMillis, customEndMillis = range.endMillis) }
            },
            onOpenCustomPicker = { showCustomRangeDialog = true },
            onDismiss = { showDateSheet = false }
        )
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialStartMillis = state.filters.customStartMillis,
            initialEndMillis = state.filters.customEndMillis,
            onConfirm = { start, end ->
                activeDatePreset = PeriodFilter.CUSTOM
                onUpdateFilters { it.copy(customStartMillis = start, customEndMillis = end) }
                showCustomRangeDialog = false
            },
            onDismiss = { showCustomRangeDialog = false }
        )
    }
}

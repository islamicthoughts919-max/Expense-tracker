package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.SourceType
import com.example.data.model.SyncStatus
import com.example.data.model.TransactionType
import com.example.domain.CurrencyFormatter
import com.example.domain.EvidenceInsight
import com.example.ui.components.CategoryRingRow
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.DateRangeSheet
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.FrostedCircleButton
import com.example.ui.components.FrostedSearchPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpendingTrendBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRow
import com.example.ui.components.VaultCard
import com.example.ui.components.frostedBackdrop
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState

@Composable
fun HomeScreen(
    state: MainUiState,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onSetCustomPeriod: (Long, Long) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSyncCenter: () -> Unit,
    onOpenReviewInbox: () -> Unit,
    onOpenTransaction: (String) -> Unit,
    onAddTransaction: () -> Unit,
    onFilterByCategory: (String) -> Unit,
    onFilterByChannel: (PurchaseChannel) -> Unit,
    onFilterByDay: (Long, Long) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenInsights: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val analytics = state.analytics
    val catMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val splitTxnIds = remember(state.splits) { state.splits.map { it.transactionId }.toSet() }
    val smsState = state.syncStates.firstOrNull { it.sourceType == SourceType.SMS.name }
    var searchQuery by remember { mutableStateOf("") }
    var showDateSheet by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val displayedTxns = remember(state.transactions, searchQuery, analytics.range.startMillis, analytics.range.endMillis) {
        val q = searchQuery.trim().lowercase()
        val inPeriod = state.transactions.filter {
            it.transactionAt in analytics.range.startMillis..analytics.range.endMillis
        }
        val base = if (q.isEmpty()) inPeriod else inPeriod.filter { t ->
            t.merchantDisplayName.lowercase().contains(q) ||
                t.accountLabel.lowercase().contains(q) ||
                t.description.lowercase().contains(q) ||
                (catMap[t.categoryId]?.name?.lowercase()?.contains(q) == true)
        }
        base.sortedByDescending { it.transactionAt }.take(15)
    }

    val groupedByDate = remember(displayedTxns) {
        displayedTxns.groupBy { CurrencyFormatter.formatMediumDate(it.transactionAt) }
    }

    val scheduledCount = analytics.recurringCandidates.size
    val scheduledTotal = analytics.recurringCandidates.sumOf { it.averageAmountMinorUnits }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce
            ),
        contentPadding = PaddingValues(top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Frosted Bar: Bell (Review Inbox), Search pill, Filter button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedCircleButton(
                    onClick = onOpenReviewInbox,
                    icon = Icons.Outlined.Notifications,
                    contentDescription = "Review inbox",
                    showBadgeDot = analytics.needsReviewCount > 0,
                    modifier = Modifier.testTag("home_review_bell")
                )
                FrostedSearchPill(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = "Search",
                    modifier = Modifier.weight(1f)
                )
                FrostedCircleButton(
                    onClick = onOpenActivity,
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Filters & Activity",
                    modifier = Modifier.testTag("home_filter_button")
                )
            }
        }

        // Circular Category Progress Rings (exact screenshot rhythm!)
        item {
            CategoryRingRow(
                items = analytics.categoryBreakdown,
                onAllClick = onOpenActivity,
                onCategoryClick = onFilterByCategory
            )
        }

        // Cash Flow Hero Section (crisp bold number + green/red pills)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = CurrencyFormatter.format(analytics.netCashFlowMinor),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.6).sp
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showDateSheet = true }
                                .padding(vertical = 2.dp)
                                .testTag("home_date_range_subtitle")
                        ) {
                            Text(
                                text = "Cash Flow · ${analytics.range.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Change date range",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Compact sync button
                    Surface(
                        onClick = onSyncNow,
                        shape = RoundedCornerShape(50),
                        color = ext.glassSurfaceStrong,
                        modifier = Modifier
                            .shadow(
                                elevation = if (ext.isDark) 6.dp else 6.dp,
                                shape = RoundedCornerShape(50),
                                ambientColor = Color.Black.copy(alpha = 0.06f),
                                spotColor = Color.Black.copy(alpha = 0.07f)
                            )
                            .border(
                                1.dp,
                                Brush.verticalGradient(listOf(ext.cardTopHighlight, ext.cardBorder.copy(alpha = 0.7f))),
                                RoundedCornerShape(50)
                            )
                            .testTag("home_sync_now_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = ext.income
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = "Sync now",
                                    tint = ext.income,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (state.isSyncing) "Syncing" else "Sync",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Paired Emerald (+) Income and Coral (-) Expense Pills
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CashFlowPill(
                        amount = analytics.incomeMinor,
                        color = ext.income,
                        isIncome = true
                    )
                    CashFlowPill(
                        amount = analytics.netExpenseMinor,
                        color = ext.expense,
                        isIncome = false
                    )
                }

                // Clear banking note when self-transfers or card bills exist (never double-counted!)
                if (analytics.selfTransfersMinor > 0L || analytics.cardBillPaymentsMinor > 0L || analytics.investmentsMinor > 0L) {
                    Spacer(Modifier.height(8.dp))
                    val parts = buildList {
                        if (analytics.selfTransfersMinor > 0L) {
                            add("Self transfers ${CurrencyFormatter.format(analytics.selfTransfersMinor, showDecimals = false)}")
                        }
                        if (analytics.cardBillPaymentsMinor > 0L) {
                            add("Card bills ${CurrencyFormatter.format(analytics.cardBillPaymentsMinor, showDecimals = false)}")
                        }
                        if (analytics.investmentsMinor > 0L) {
                            add("Investments ${CurrencyFormatter.format(analytics.investmentsMinor, showDecimals = false)}")
                        }
                    }
                    Text(
                        text = "Excluded from totals: ${parts.joinToString(" · ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textTertiary
                    )
                }
            }
        }

        // Rounded Income vs Expense Bar Chart (Emerald #10C47F / Coral #F45D5D)
        item {
            SpendingTrendBarChart(
                bars = analytics.trendBars,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        // Frosted Pill Period Switcher + Date Range Picker
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val quickPeriods = listOf(PeriodFilter.LAST_MONTH, PeriodFilter.THIS_MONTH)
                quickPeriods.forEach { period ->
                    val selected = state.selectedPeriod == period
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .then(
                                if (selected) {
                                    Modifier
                                        .shadow(
                                            elevation = if (ext.isDark) 6.dp else 8.dp,
                                            shape = RoundedCornerShape(50),
                                            ambientColor = Color.Black.copy(alpha = 0.08f),
                                            spotColor = Color.Black.copy(alpha = 0.08f)
                                        )
                                        .background(ext.glassSurfaceStrong)
                                        .border(1.dp, ext.cardTopHighlight, RoundedCornerShape(50))
                                } else Modifier
                            )
                            .clickable { onSelectPeriod(period) }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("period_${period.name.lowercase()}")
                    ) {
                        Text(
                            text = if (period == PeriodFilter.THIS_MONTH) "This month" else period.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.onBackground else ext.textTertiary
                        )
                    }
                }

                // Full Date Range button (Today / Week / Year / Custom From–To)
                val isOtherRange = state.selectedPeriod != PeriodFilter.LAST_MONTH && state.selectedPeriod != PeriodFilter.THIS_MONTH
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (isOtherRange) {
                                Modifier
                                    .shadow(
                                        elevation = if (ext.isDark) 6.dp else 8.dp,
                                        shape = RoundedCornerShape(50),
                                        ambientColor = Color.Black.copy(alpha = 0.08f),
                                        spotColor = Color.Black.copy(alpha = 0.08f)
                                    )
                                    .background(ext.glassSurfaceStrong)
                                    .border(1.dp, ext.cardTopHighlight, RoundedCornerShape(50))
                            } else {
                                Modifier
                                    .background(ext.glassSurface.copy(alpha = 0.72f))
                                    .border(1.dp, ext.cardBorder.copy(alpha = 0.6f), RoundedCornerShape(50))
                            }
                        )
                        .clickable { showDateSheet = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("home_date_range_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Choose date range",
                            tint = if (isOtherRange) ext.income else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isOtherRange) analytics.range.label else "Dates",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isOtherRange) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isOtherRange) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Calm, clear prompt when uncertain transactions are waiting for user input
        if (analytics.needsReviewCount > 0) {
            item {
                VaultCard(
                    onClick = onOpenReviewInbox,
                    backgroundColor = ext.warningContainer.copy(alpha = if (ext.isDark) 0.45f else 0.78f),
                    cornerRadius = 22.dp,
                    contentPadding = 14.dp,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("home_needs_input_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(ext.warning.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = ext.warning, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${analytics.needsReviewCount} transaction${if (analytics.needsReviewCount == 1) "" else "s"} need your input",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Tap to categorize quickly — we'll learn for next time",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Review",
                            tint = ext.warning,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Sample data pill notice (only if active)
        if (state.preferences.sampleDataLoaded && state.transactions.any { it.isSampleData }) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    StatusPill(
                        label = "Showing Sample Data · Tap to manage sources",
                        color = ext.warning,
                        onClick = onOpenSyncCenter
                    )
                }
            }
        }

        // Frosted Scheduled / Recurring Summary Card (matching screenshot!)
        if (scheduledCount > 0) {
            item {
                VaultCard(
                    onClick = onOpenInsights,
                    cornerRadius = 26.dp,
                    contentPadding = 18.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = "Scheduled",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Scheduled",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$scheduledCount recurring transaction${if (scheduledCount == 1) "" else "s"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "-${CurrencyFormatter.format(scheduledTotal)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Date-grouped frosted transaction cards (matching screenshot Today / Yesterday / Date rhythm)
        if (groupedByDate.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.AutoAwesome,
                    title = if (searchQuery.isNotBlank()) "No matches found" else "Your ledger is ready",
                    message = if (searchQuery.isNotBlank()) {
                        "Try searching another merchant, bank, or category."
                    } else {
                        "Add a transaction manually, import a bank CSV statement, or sync your SMS inbox."
                    },
                    actionLabel = "Add transaction",
                    onAction = onAddTransaction,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            groupedByDate.forEach { (dateLabel, txnsForDay) ->
                val dayNet = txnsForDay.fold(0L) { acc, t ->
                    val tp = runCatching { TransactionType.valueOf(t.transactionType) }.getOrNull()
                    when (tp) {
                        TransactionType.EXPENSE, TransactionType.FEE -> acc - t.amountMinorUnits
                        TransactionType.INCOME, TransactionType.REFUND -> acc + t.amountMinorUnits
                        else -> acc
                    }
                }
                item(key = "hdr_$dateLabel") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (dayNet != 0L) {
                            Text(
                                text = (if (dayNet > 0) "+" else "-") + CurrencyFormatter.format(kotlin.math.abs(dayNet)),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dayNet > 0) ext.income else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item(key = "grp_$dateLabel") {
                    VaultCard(
                        cornerRadius = 26.dp,
                        contentPadding = 6.dp,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        txnsForDay.forEachIndexed { idx, txn ->
                            TransactionRow(
                                txn = txn,
                                category = txn.categoryId?.let { catMap[it] },
                                isSplit = splitTxnIds.contains(txn.id),
                                onClick = { onOpenTransaction(txn.id) }
                            )
                            if (idx < txnsForDay.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Evidence-based Insights
        if (analytics.insights.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(
                        title = "Signals",
                        subtitle = "Derived locally — tap to inspect",
                        actionLabel = "All insights",
                        onActionClick = onOpenInsights
                    )
                    analytics.insights.take(2).forEach { insight ->
                        InsightCard(
                            insight = insight,
                            onClick = {
                                when {
                                    insight.filterCategoryId != null -> onFilterByCategory(insight.filterCategoryId)
                                    insight.filterChannel != null -> onFilterByChannel(insight.filterChannel)
                                    insight.filterDayStart != null && insight.filterDayEnd != null ->
                                        onFilterByDay(insight.filterDayStart, insight.filterDayEnd)
                                }
                            }
                        )
                    }
                }
            }
        }

        // Subtle SMS status hint if permission not granted
        if (smsState?.lastStatus == SyncStatus.PERMISSION_REQUIRED.name && !state.hasSmsPermission) {
            item {
                VaultCard(
                    onClick = onOpenSyncCenter,
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Text(
                        "Automatic SMS sync is paused",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        "Open Sync & Data Sources to enable local SMS detection or import a bank CSV statement.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showDateSheet) {
        DateRangeSheet(
            selectedPeriod = state.selectedPeriod,
            customStartMillis = state.customStartMillis,
            customEndMillis = state.customEndMillis,
            onSelectPreset = onSelectPeriod,
            onOpenCustomPicker = { showCustomRangeDialog = true },
            onDismiss = { showDateSheet = false }
        )
    }

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialStartMillis = state.customStartMillis,
            initialEndMillis = state.customEndMillis,
            onConfirm = { start, end ->
                onSetCustomPeriod(start, end)
                showCustomRangeDialog = false
            },
            onDismiss = { showCustomRangeDialog = false }
        )
    }
}

@Composable
private fun CashFlowPill(
    amount: Long,
    color: Color,
    isIncome: Boolean
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isIncome) Icons.Rounded.Add else Icons.Rounded.Remove,
                contentDescription = if (isIncome) "Income" else "Expense",
                tint = Color.White,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = CurrencyFormatter.format(amount, showDecimals = amount % 100L != 0L),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
    }
}

@Composable
private fun InsightCard(insight: EvidenceInsight, onClick: () -> Unit) {
    val ext = ExpenseTheme.extended
    val accent = if (insight.isPositive) ext.income else ext.warning
    VaultCard(onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(insight.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(insight.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

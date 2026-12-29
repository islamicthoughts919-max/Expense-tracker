package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.data.model.SourceType
import com.example.data.model.SyncStatus
import com.example.domain.CurrencyFormatter
import com.example.domain.EvidenceInsight
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ChannelSplitBar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HeroVaultCard
import com.example.ui.components.PeriodSelectorRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpendingTrendBarChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TransactionRow
import com.example.ui.components.VaultCard
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import kotlin.math.abs

@Composable
fun HomeScreen(
    state: MainUiState,
    onSelectPeriod: (PeriodFilter) -> Unit,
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
    val catMap = state.categories.associateBy { it.id }
    val splitTxnIds = state.splits.map { it.transactionId }.toSet()
    val smsState = state.syncStates.firstOrNull { it.sourceType == SourceType.SMS.name }
    val lastSyncText = smsState?.lastSuccessfulSyncAt?.let {
        "Synced ${CurrencyFormatter.formatTime(it)}"
    } ?: "Local ledger"
    val recentTxns = state.transactions.take(5)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 104.dp, top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top header + Sync shortcut
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "ExpenseLens",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = lastSyncText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.clickable(onClick = onOpenSyncCenter)
                    )
                }

                Surface(
                    onClick = onSyncNow,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.testTag("home_sync_now_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sync now",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (state.isSyncing) "Syncing" else "Sync now",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Sample data pill notice
        if (state.preferences.sampleDataLoaded && state.transactions.any { it.isSampleData }) {
            item {
                Row(modifier = Modifier.padding(horizontal = 16.dp)) {
                    StatusPill(
                        label = "Showing labelled Sample Data • Manage in Settings",
                        color = ext.warning,
                        onClick = onOpenSyncCenter
                    )
                }
            }
        }

        // Period selector
        item {
            PeriodSelectorRow(
                selected = state.selectedPeriod,
                onSelect = onSelectPeriod
            )
        }

        // Hero Financial Summary Card
        item {
            HeroVaultCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "NET EXPENSE • ${analytics.range.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                    analytics.expenseDeltaPercent?.let { delta ->
                        val isDown = delta <= 0f
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = (if (isDown) ext.income else ext.expense).copy(alpha = 0.22f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isDown) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = if (isDown) ext.income else ext.expense,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${abs(delta).toInt()}% vs prev",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDown) ext.income else ext.expense
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text(
                    text = CurrencyFormatter.format(analytics.netExpenseMinor),
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(2.dp))
                val grossText = "Gross spend ${CurrencyFormatter.format(analytics.grossExpenseMinor, showDecimals = false)}"
                val refundText = if (analytics.refundsMinor > 0L) " − Refunds ${CurrencyFormatter.format(analytics.refundsMinor, showDecimals = false)}" else ""
                Text(
                    text = grossText + refundText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.70f)
                )

                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.12f))
                Spacer(Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    HeroMetric(
                        label = "Income",
                        amount = analytics.incomeMinor,
                        color = ext.income,
                        icon = Icons.Rounded.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetric(
                        label = "Net Cash Flow",
                        amount = analytics.netCashFlowMinor,
                        color = if (analytics.netCashFlowMinor >= 0) ext.refund else ext.expense,
                        icon = if (analytics.netCashFlowMinor >= 0) Icons.Rounded.TrendingUp else Icons.Rounded.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (analytics.transfersMinor > 0L || analytics.cashWithdrawalsMinor > 0L) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Transfers (excl.): ${CurrencyFormatter.format(analytics.transfersMinor, showDecimals = false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f),
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "ATM cash: ${CurrencyFormatter.format(analytics.cashWithdrawalsMinor, showDecimals = false)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.58f)
                        )
                    }
                }
            }
        }

        // Needs Review callout
        if (analytics.needsReviewCount > 0) {
            item {
                VaultCard(
                    onClick = onOpenReviewInbox,
                    backgroundColor = ext.warningContainer.copy(alpha = if (ext.isDark) 0.55f else 0.85f),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .testTag("home_review_banner")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ext.warning.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.WarningAmber, null, tint = ext.warning, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${analytics.needsReviewCount} item${if (analytics.needsReviewCount > 1) "s" else ""} need review",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                "Confirm categories, uncertain payees or possible duplicates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, tint = ext.warning)
                    }
                }
            }
        }

        // Category Distribution Donut
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = "Where it went",
                    subtitle = "Tap a category to view matching records",
                    actionLabel = "All insights",
                    onActionClick = onOpenInsights
                )
                Spacer(Modifier.height(6.dp))
                VaultCard {
                    if (analytics.categoryBreakdown.isEmpty()) {
                        Text(
                            "No expense records in ${analytics.range.label}. Tap + to log one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        CategoryDonutChart(
                            items = analytics.categoryBreakdown,
                            totalExpenseMinor = analytics.grossExpenseMinor,
                            onCategoryClick = onFilterByCategory
                        )
                    }
                }
            }
        }

        // Online vs Offline Split
        if (analytics.channelBreakdown.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(title = "Online vs offline")
                    Spacer(Modifier.height(6.dp))
                    VaultCard {
                        ChannelSplitBar(channels = analytics.channelBreakdown)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            analytics.channelBreakdown.take(3).forEach { ch ->
                                val color = when (ch.channel) {
                                    PurchaseChannel.ONLINE -> ext.online
                                    PurchaseChannel.OFFLINE -> ext.offline
                                    PurchaseChannel.CASH -> ext.warning
                                    else -> ext.transfer
                                }
                                Surface(
                                    onClick = { onFilterByChannel(ch.channel) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = color.copy(alpha = 0.12f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            ch.channel.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = color
                                        )
                                        Text(
                                            CurrencyFormatter.formatCompact(ch.totalMinorUnits),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            "${ch.sharePercent.toInt()}% • ${ch.count}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Income vs Expense trend chart
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(title = "Cash flow trend", subtitle = analytics.range.label)
                Spacer(Modifier.height(6.dp))
                VaultCard {
                    SpendingTrendBarChart(bars = analytics.trendBars)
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
                    SectionHeader(title = "Signals from your data", subtitle = "Derived locally — tap to inspect")
                    analytics.insights.forEach { insight ->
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

        // Recent transactions
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(
                    title = "Recent activity",
                    actionLabel = "See all",
                    onActionClick = onOpenActivity
                )
            }
        }

        if (recentTxns.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Your ledger is ready",
                    message = "Add a transaction manually, import a bank CSV statement, or enable SMS scanning in Settings.",
                    actionLabel = "Add transaction",
                    onAction = onAddTransaction,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            item {
                VaultCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentPadding = 6.dp
                ) {
                    recentTxns.forEachIndexed { idx, txn ->
                        TransactionRow(
                            txn = txn,
                            category = txn.categoryId?.let { catMap[it] },
                            isSplit = splitTxnIds.contains(txn.id),
                            onClick = { onOpenTransaction(txn.id) }
                        )
                        if (idx < recentTxns.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )
                        }
                    }
                }
            }
        }

        // Subtle SMS status hint if permission not granted
        if (smsState?.lastStatus == SyncStatus.PERMISSION_REQUIRED.name) {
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
                        "Open Sync & Data Sources to grant SMS access, import a bank CSV statement, or check your sync schedule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(
    label: String,
    amount: Long,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.68f))
            Text(
                CurrencyFormatter.format(amount, showDecimals = false),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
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
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = accent, modifier = Modifier.size(17.dp))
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

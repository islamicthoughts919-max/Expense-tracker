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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.PaymentMethod
import com.example.data.model.PeriodFilter
import com.example.data.model.PurchaseChannel
import com.example.domain.CurrencyFormatter
import androidx.compose.runtime.mutableStateOf
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.ChannelSplitBar
import com.example.ui.components.CustomDateRangeDialog
import com.example.ui.components.PeriodSelectorRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpendingCalendarHeatmap
import com.example.ui.components.VaultCard
import com.example.ui.components.colorForKey
import com.example.ui.components.frostedBackdrop
import com.example.ui.components.iconForKey
import com.example.ui.theme.ExpenseTheme
import com.example.ui.viewmodel.MainUiState
import java.util.Calendar
import kotlin.math.abs

@Composable
fun InsightsScreen(
    state: MainUiState,
    onSelectPeriod: (PeriodFilter) -> Unit,
    onSetCustomPeriod: (Long, Long) -> Unit,
    onFilterByCategory: (String) -> Unit,
    onFilterByMerchant: (String) -> Unit,
    onFilterByChannel: (PurchaseChannel) -> Unit,
    onFilterByPaymentMethod: (PaymentMethod) -> Unit,
    onFilterByDay: (Long, Long) -> Unit
) {
    val ext = ExpenseTheme.extended
    val analytics = state.analytics
    val nowCal = remember { Calendar.getInstance() }
    var calOffsetMonths by remember { mutableIntStateOf(0) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    val displayCal = remember(calOffsetMonths) {
        (nowCal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, calOffsetMonths)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .frostedBackdrop(
                baseColor = MaterialTheme.colorScheme.background,
                mintGlow = ext.backdropGlowMint,
                iceGlow = ext.backdropGlowIce,
                violetGlow = ext.backdropGlowViolet
            ),
        contentPadding = PaddingValues(top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                Text("Insights", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Deep breakdown across categories, merchants, channels & days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            PeriodSelectorRow(
                selected = state.selectedPeriod,
                customLabel = if (state.selectedPeriod == PeriodFilter.CUSTOM) analytics.range.label else null,
                onSelect = { period ->
                    if (period == PeriodFilter.CUSTOM) showCustomRangeDialog = true
                    else onSelectPeriod(period)
                }
            )
        }

        // Category analysis
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(title = "Categories", subtitle = analytics.range.label)
                Spacer(Modifier.height(6.dp))
                VaultCard {
                    CategoryDonutChart(
                        items = analytics.categoryBreakdown,
                        totalExpenseMinor = analytics.grossExpenseMinor,
                        onCategoryClick = onFilterByCategory
                    )
                    if (analytics.categoryBreakdown.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        analytics.categoryBreakdown.forEach { cat ->
                            val cColor = colorForKey(cat.colorKey)
                            val deltaPct = if (cat.previousAmountMinorUnits > 0) {
                                (((cat.amountMinorUnits - cat.previousAmountMinorUnits).toFloat() / cat.previousAmountMinorUnits) * 100f).toInt()
                            } else null

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onFilterByCategory(cat.categoryId) }
                                    .padding(vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(cColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(iconForKey(cat.iconKey), null, tint = cColor, modifier = Modifier.size(18.dp))
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cat.categoryName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${cat.count} txn • ${cat.sharePercent.toInt()}%${deltaPct?.let { " • ${if (it > 0) "+" else ""}$it% vs prev" }.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = deltaPct?.let { if (it > 0) ext.warning else ext.income } ?: MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        CurrencyFormatter.format(cat.amountMinorUnits, showDecimals = false),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (cat.sharePercent / 100f).coerceIn(0f, 1f) },
                                    color = cColor,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Spending Calendar Heatmap
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionHeader(title = "Spending calendar", subtitle = "Tap any day to open its transactions")
                Spacer(Modifier.height(6.dp))
                VaultCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { calOffsetMonths-- }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                        }
                        Text(
                            CurrencyFormatter.formatMonthYear(displayCal.timeInMillis),
                            style = MaterialTheme.typography.titleMedium
                        )
                        IconButton(onClick = { calOffsetMonths++ }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    SpendingCalendarHeatmap(
                        year = displayCal.get(Calendar.YEAR),
                        monthZeroIndexed = displayCal.get(Calendar.MONTH),
                        dailyTotals = analytics.dailyTotals,
                        onDayClick = onFilterByDay
                    )
                }
            }
        }

        // Merchant Ranking
        if (analytics.merchantBreakdown.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(title = "Top merchants", subtitle = "Ranked by gross spend")
                    Spacer(Modifier.height(6.dp))
                    VaultCard {
                        analytics.merchantBreakdown.take(8).forEach { m ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onFilterByMerchant(m.merchantName) }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(m.merchantName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${m.count} txn • avg ${CurrencyFormatter.format(m.averageMinorUnits, showDecimals = false)} • ${m.primaryChannel.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    CurrencyFormatter.format(m.totalMinorUnits, showDecimals = false),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Online vs Offline & Cash
        if (analytics.channelBreakdown.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(title = "Channel breakdown")
                    Spacer(Modifier.height(6.dp))
                    VaultCard {
                        ChannelSplitBar(channels = analytics.channelBreakdown)
                        Spacer(Modifier.height(10.dp))
                        analytics.channelBreakdown.forEach { ch ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onFilterByChannel(ch.channel) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${ch.channel.label} (${ch.count} txn)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${CurrencyFormatter.format(ch.totalMinorUnits, showDecimals = false)} (${ch.sharePercent.toInt()}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Payment Methods
        if (analytics.paymentMethodBreakdown.isNotEmpty()) {
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SectionHeader(title = "Payment methods")
                    Spacer(Modifier.height(6.dp))
                    VaultCard {
                        analytics.paymentMethodBreakdown.forEach { pm ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onFilterByPaymentMethod(pm.method) }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${pm.method.label} (${pm.count} txn)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${CurrencyFormatter.format(pm.totalMinorUnits, showDecimals = false)} (${pm.sharePercent.toInt()}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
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

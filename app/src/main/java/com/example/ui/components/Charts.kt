package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CategoryBreakdownItem
import com.example.domain.ChannelBreakdownItem
import com.example.domain.CurrencyFormatter
import com.example.domain.TimeBucketBar
import com.example.ui.theme.ExpenseTheme
import java.util.Calendar

/**
 * Clean, mathematically accurate donut ring chart (no misleading 3D perspective distortion!).
 * Adjacent interactive chips let the user tap into any category's transactions.
 */
@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdownItem>,
    totalExpenseMinor: Long,
    onCategoryClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val displayed = items.take(6)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier.size(136.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(136.dp)) {
                    val strokeWidth = 20.dp.toPx()
                    val inset = strokeWidth / 2f
                    val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                    if (totalExpenseMinor <= 0L || displayed.isEmpty()) {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )
                    } else {
                        var startAngle = -90f
                        val gap = if (displayed.size > 1) 2.2f else 0f
                        displayed.forEach { item ->
                            val sweep = (item.sharePercent / 100f) * 360f
                            val drawSweep = (sweep - gap).coerceAtLeast(1.5f)
                            drawArc(
                                color = colorForKey(item.colorKey),
                                startAngle = startAngle,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Gross",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = CurrencyFormatter.formatCompact(totalExpenseMinor),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                displayed.take(5).forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onCategoryClick(item.categoryId) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(colorForKey(item.colorKey))
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = item.categoryName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${item.sharePercent.toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Paired Income vs Expense bar chart across 6 time buckets.
 */
@Composable
fun SpendingTrendBarChart(
    bars: List<TimeBucketBar>,
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    val maxVal = bars.maxOfOrNull { maxOf(it.expenseMinorUnits, it.incomeMinorUnits) }?.coerceAtLeast(1L) ?: 1L
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
        ) {
            if (bars.isEmpty()) return@Canvas
            val slotW = size.width / bars.size
            val barW = (slotW * 0.28f).coerceAtMost(24f)
            val gap = 6f
            val chartH = size.height - 8f

            bars.forEachIndexed { idx, bar ->
                val centerX = slotW * idx + slotW / 2f
                // Background subtle slot track
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.55f),
                    topLeft = Offset(centerX - barW - gap / 2f, 0f),
                    size = Size(barW, chartH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = trackColor.copy(alpha = 0.55f),
                    topLeft = Offset(centerX + gap / 2f, 0f),
                    size = Size(barW, chartH),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                // Expense bar
                val expH = ((bar.expenseMinorUnits.toFloat() / maxVal) * chartH).coerceAtLeast(if (bar.expenseMinorUnits > 0) 6f else 0f)
                if (expH > 0f) {
                    drawRoundRect(
                        color = ext.expense,
                        topLeft = Offset(centerX - barW - gap / 2f, chartH - expH),
                        size = Size(barW, expH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
                // Income bar
                val incH = ((bar.incomeMinorUnits.toFloat() / maxVal) * chartH).coerceAtLeast(if (bar.incomeMinorUnits > 0) 6f else 0f)
                if (incH > 0f) {
                    drawRoundRect(
                        color = ext.income,
                        topLeft = Offset(centerX + gap / 2f, chartH - incH),
                        size = Size(barW, incH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            bars.forEach { bar ->
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LegendDot(color = ext.expense, label = "Expense")
            LegendDot(color = ext.income, label = "Income")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Stacked horizontal Online vs Offline vs Cash proportion bar.
 */
@Composable
fun ChannelSplitBar(
    channels: List<ChannelBreakdownItem>,
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    val total = channels.sumOf { it.totalMinorUnits }.coerceAtLeast(1L)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            channels.forEach { item ->
                val weight = (item.totalMinorUnits.toFloat() / total).coerceAtLeast(0.02f)
                val color = when (item.channel) {
                    com.example.data.model.PurchaseChannel.ONLINE -> ext.online
                    com.example.data.model.PurchaseChannel.OFFLINE -> ext.offline
                    com.example.data.model.PurchaseChannel.CASH -> ext.warning
                    else -> ext.transfer
                }
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .height(14.dp)
                        .background(color)
                )
            }
        }
    }
}

/**
 * Spending Calendar Heatmap distinguishing no-record days from low/medium/high spending days.
 */
@Composable
fun SpendingCalendarHeatmap(
    year: Int,
    monthZeroIndexed: Int,
    dailyTotals: Map<Int, Long>,
    onDayClick: (Long, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, monthZeroIndexed)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY + 7) % 7
    val maxDaySpend = (1..daysInMonth).maxOfOrNull { d ->
        val key = year * 10000 + (monthZeroIndexed + 1) * 100 + d
        dailyTotals[key] ?: 0L
    }?.coerceAtLeast(1L) ?: 1L

    val dayHeaders = listOf("M", "T", "W", "T", "F", "S", "S")
    val cells = List(firstDayOffset) { null } + (1..daysInMonth).toList()
    val rows = cells.chunked(7)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        rows.forEach { week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    if (day == null) {
                        Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val key = year * 10000 + (monthZeroIndexed + 1) * 100 + day
                        val spent = dailyTotals[key]
                        val ratio = if (spent != null && spent > 0) (spent.toFloat() / maxDaySpend).coerceIn(0.15f, 1f) else 0f
                        val bg = when {
                            spent == null -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                            ratio > 0.7f -> ext.expense.copy(alpha = 0.85f)
                            ratio > 0.35f -> ext.warning.copy(alpha = 0.72f)
                            else -> ext.income.copy(alpha = 0.48f)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .clickable {
                                    val dc = Calendar.getInstance().apply {
                                        set(year, monthZeroIndexed, day, 0, 0, 0)
                                        set(Calendar.MILLISECOND, 0)
                                    }
                                    onDayClick(dc.timeInMillis, dc.timeInMillis + 86_399_999L)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = day.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (spent != null) FontWeight.Bold else FontWeight.Normal,
                                color = if (ratio > 0.5f) Color.White else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f), "No records")
            LegendDot(ext.income.copy(alpha = 0.6f), "Low")
            LegendDot(ext.warning.copy(alpha = 0.8f), "Medium")
            LegendDot(ext.expense.copy(alpha = 0.9f), "Peak")
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.CategoryBreakdownItem
import com.example.domain.ChannelBreakdownItem
import com.example.domain.CurrencyFormatter
import com.example.domain.TimeBucketBar
import com.example.ui.theme.ExpenseTheme
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Horizontal scrollable row of circular category progress rings with emerald arc,
 * crisp white end-knob dot, and pastel inner glow — matching the reference screenshot.
 */
@Composable
fun CategoryRingRow(
    items: List<CategoryBreakdownItem>,
    onAllClick: () -> Unit,
    onCategoryClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "ring_all") {
            CategoryRingItem(
                label = "All Expenses",
                progress = if (items.isNotEmpty()) 0.78f else 0.12f,
                accentColor = ext.income,
                iconBgColor = ext.incomeContainer.copy(alpha = if (ext.isDark) 0.55f else 0.75f),
                icon = Icons.Rounded.Apps,
                onClick = onAllClick
            )
        }
        items(items.take(8), key = { it.categoryId }) { item ->
            val catColor = colorForKey(item.colorKey)
            CategoryRingItem(
                label = item.categoryName.substringBefore(" &"),
                progress = (item.sharePercent / 100f).coerceIn(0.08f, 1f),
                accentColor = ext.income,
                iconBgColor = catColor.copy(alpha = if (ext.isDark) 0.24f else 0.16f),
                iconTint = catColor,
                icon = iconForKey(item.iconKey),
                onClick = { onCategoryClick(item.categoryId) }
            )
        }
    }
}

@Composable
private fun CategoryRingItem(
    label: String,
    progress: Float,
    accentColor: Color,
    iconBgColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color = accentColor,
    onClick: () -> Unit
) {
    val ext = ExpenseTheme.extended
    val trackColor = if (ext.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFFE3EAE8)

    Column(
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(66.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(66.dp)) {
                val strokeWidth = 3.2.dp.toPx()
                val inset = strokeWidth / 2f + 1.dp.toPx()
                val diameter = size.width - inset * 2f
                val arcSize = Size(diameter, diameter)
                val topLeft = Offset(inset, inset)

                // Soft frosted track
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )

                // Progress arc starting from bottom-right like reference screenshot
                val startAngle = -90f
                val sweep = (progress * 360f).coerceIn(28f, 355f)
                drawArc(
                    color = accentColor,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // White endpoint knob dot
                val endRad = ((startAngle + sweep) * PI / 180.0)
                val r = diameter / 2f
                val cx = size.width / 2f + (r * cos(endRad)).toFloat()
                val cy = size.height / 2f + (r * sin(endRad)).toFloat()
                drawCircle(
                    color = Color.Black.copy(alpha = 0.14f),
                    radius = 5.2.dp.toPx(),
                    center = Offset(cx, cy + 0.8f)
                )
                drawCircle(
                    color = Color.White,
                    radius = 4.4.dp.toPx(),
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = accentColor.copy(alpha = 0.35f),
                    radius = 4.4.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            // Frosted pastel inner disc
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(
                        elevation = if (ext.isDark) 0.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.05f),
                        spotColor = Color.Black.copy(alpha = 0.06f)
                    )
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                if (ext.isDark) iconBgColor else Color.White,
                                iconBgColor
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = if (ext.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.9f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Clean, mathematically accurate donut ring chart (no misleading 3D perspective distortion!).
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
                        val gap = if (displayed.size > 1) 2.5f else 0f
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
 * Paired rounded Income (Emerald #10C47F) vs Expense (Coral Red #F45D5D) bar chart
 * with Y-axis ticks and bold active bucket label matching the reference screenshot.
 */
@Composable
fun SpendingTrendBarChart(
    bars: List<TimeBucketBar>,
    modifier: Modifier = Modifier,
    highlightLastBar: Boolean = true
) {
    val ext = ExpenseTheme.extended
    val rawMax = bars.maxOfOrNull { maxOf(it.expenseMinorUnits, it.incomeMinorUnits) }?.coerceAtLeast(100_00L) ?: 100_00L
    val maxVal = rawMax
    val midVal = rawMax / 2L
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (ext.isDark) 0.35f else 0.55f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            // Compact Y-axis ticks
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .height(132.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatAxisCompact(maxVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = ext.textTertiary
                )
                Text(
                    text = formatAxisCompact(midVal),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = ext.textTertiary
                )
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = ext.textTertiary
                )
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(132.dp)
            ) {
                if (bars.isEmpty()) return@Canvas
                val chartH = size.height - 4.dp.toPx()

                // Hairline horizontal guide lines
                listOf(0f, chartH / 2f, chartH).forEach { y ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val slotW = size.width / bars.size
                val barW = (slotW * 0.23f).coerceIn(8.dp.toPx(), 13.dp.toPx())
                val gap = 3.5.dp.toPx()
                val corner = CornerRadius(barW / 2f, barW / 2f)

                bars.forEachIndexed { idx, bar ->
                    val centerX = slotW * idx + slotW / 2f
                    // Income bar (left, emerald mint)
                    val incH = ((bar.incomeMinorUnits.toFloat() / maxVal) * chartH)
                        .coerceAtLeast(if (bar.incomeMinorUnits > 0) 6.dp.toPx() else 0f)
                    if (incH > 0f) {
                        drawRoundRect(
                            color = ext.income,
                            topLeft = Offset(centerX - barW - gap / 2f, chartH - incH),
                            size = Size(barW, incH),
                            cornerRadius = corner
                        )
                    }
                    // Expense bar (right, coral red)
                    val expH = ((bar.expenseMinorUnits.toFloat() / maxVal) * chartH)
                        .coerceAtLeast(if (bar.expenseMinorUnits > 0) 6.dp.toPx() else 0f)
                    if (expH > 0f) {
                        drawRoundRect(
                            color = ext.expense,
                            topLeft = Offset(centerX + gap / 2f, chartH - expH),
                            size = Size(barW, expH),
                            cornerRadius = corner
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp)
        ) {
            bars.forEachIndexed { idx, bar ->
                val isCurrent = highlightLastBar && idx == bars.lastIndex
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isCurrent) MaterialTheme.colorScheme.onBackground else ext.textTertiary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun formatAxisCompact(minor: Long): String {
    val rupees = minor / 100.0
    return when {
        rupees >= 100_000 -> String.format("%.1fL", rupees / 100_000)
        rupees >= 1_000 -> String.format("%.1fk", rupees / 1_000)
        else -> String.format("%.0f", rupees)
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

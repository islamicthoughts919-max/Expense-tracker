package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PieChartOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ExpenseTheme

enum class TopTab(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    ACTIVITY("activity", "Activity", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    INSIGHTS("insights", "Insights", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    BUDGETS("budgets", "Budgets", Icons.Rounded.PieChart, Icons.Outlined.PieChartOutline),
    SETTINGS("settings", "More", Icons.Rounded.Settings, Icons.Outlined.Settings)
}

/**
 * Floating pill-shaped frosted glass navigation bar matching the reference screenshot.
 * Respects WindowInsets.navigationBars so it never overlaps gesture/3-button system bars.
 */
@Composable
fun ExpenseBottomNavBar(
    currentRoute: String?,
    needsReviewCount: Int,
    showBudgets: Boolean,
    onNavigate: (TopTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    val tabs = if (showBudgets) TopTab.entries else TopTab.entries.filter { it != TopTab.BUDGETS }
    val shape = RoundedCornerShape(34.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(
                    elevation = if (ext.isDark) 24.dp else 20.dp,
                    shape = shape,
                    ambientColor = (if (ext.isDark) Color.Black else Color(0xFF0E2F4A)).copy(alpha = if (ext.isDark) 0.58f else 0.18f),
                    spotColor = (if (ext.isDark) Color.Black else Color(0xFF0E2F4A)).copy(alpha = if (ext.isDark) 0.64f else 0.22f)
                )
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        if (ext.isDark) {
                            listOf(Color(0xC2182C42), Color(0xA8112030))
                        } else {
                            listOf(Color(0xD6FFFFFF), Color(0xAEFFFFFF))
                        }
                    )
                )
                .border(
                    width = 1.3.dp,
                    brush = Brush.linearGradient(
                        if (ext.isDark) {
                            listOf(Color.White.copy(alpha = 0.45f), ext.cardBorder.copy(alpha = 0.20f))
                        } else {
                            listOf(Color.White.copy(alpha = 0.98f), ext.cardBorder.copy(alpha = 0.46f))
                        }
                    ),
                    shape = shape
                )
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f)
                val interaction = remember { MutableInteractionSource() }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onNavigate(tab) }
                        )
                        .padding(vertical = 6.dp)
                        .testTag("nav_${tab.route}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(23.dp)
                        )
                        if (tab == TopTab.ACTIVITY && needsReviewCount > 0) {
                            Box(
                                modifier = Modifier
                                    .offset(x = 5.dp, y = (-2).dp)
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(ext.expense)
                                    .border(1.dp, Color.White, CircleShape)
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = tint,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

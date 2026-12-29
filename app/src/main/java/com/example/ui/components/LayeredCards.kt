package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ExpenseTheme

/**
 * Soft frosted-glass ambient backdrop with subtle mint and cool ice radial washes
 * so translucent glass cards visibly float with depth.
 */
fun Modifier.frostedBackdrop(
    baseColor: Color,
    mintGlow: Color,
    iceGlow: Color
): Modifier = this
    .background(baseColor)
    .drawBehind {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(mintGlow.copy(alpha = 0.85f), Color.Transparent),
                center = Offset(size.width * 0.16f, size.height * 0.09f),
                radius = size.width * 0.85f
            )
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(iceGlow.copy(alpha = 0.80f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.22f),
                radius = size.width * 0.78f
            )
        )
    }

/**
 * Frosted glass card with translucent white fill, crisp specular rim highlight, and soft shadow.
 */
@Composable
fun VaultCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    backgroundColor: Color = ExpenseTheme.extended.glassSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = ExpenseTheme.extended
    val shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            ext.cardTopHighlight,
            ext.cardBorder.copy(alpha = if (ext.isDark) 0.5f else 0.75f)
        )
    )

    val cardModifier = modifier
        .shadow(
            elevation = if (ext.isDark) 14.dp else 10.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = if (ext.isDark) 0.35f else 0.06f),
            spotColor = Color.Black.copy(alpha = if (ext.isDark) 0.45f else 0.07f)
        )
        .clip(shape)
        .background(backgroundColor)
        .border(BorderStroke(1.dp, rimBrush), shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Circular frosted glass icon button (48.dp touch target) matching top-bar bell & filter buttons.
 */
@Composable
fun FrostedCircleButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    showBadgeDot: Boolean = false,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val ext = ExpenseTheme.extended
    Box(
        modifier = modifier
            .size(48.dp)
            .shadow(
                elevation = if (ext.isDark) 8.dp else 8.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = if (ext.isDark) 0.35f else 0.07f),
                spotColor = Color.Black.copy(alpha = if (ext.isDark) 0.40f else 0.08f)
            )
            .clip(CircleShape)
            .background(ext.glassSurfaceStrong)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(ext.cardTopHighlight, ext.cardBorder.copy(alpha = 0.7f))),
                CircleShape
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        if (showBadgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(ext.expense)
                    .border(1.5.dp, Color.White, CircleShape)
            )
        }
    }
}

/**
 * Centered pill frosted glass Search input matching reference screenshot.
 */
@Composable
fun FrostedSearchPill(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String = "Search",
    modifier: Modifier = Modifier
) {
    val ext = ExpenseTheme.extended
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .height(48.dp)
            .shadow(
                elevation = if (ext.isDark) 8.dp else 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (ext.isDark) 0.32f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (ext.isDark) 0.36f else 0.06f)
            )
            .clip(shape)
            .background(ext.glassSurfaceStrong)
            .border(
                1.dp,
                Brush.verticalGradient(listOf(ext.cardTopHighlight, ext.cardBorder.copy(alpha = 0.7f))),
                shape
            )
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            IconButton(
                onClick = { onValueChange("") },
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Clear search",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/**
 * Deep atmospheric layered Hero Card used for primary transaction detail hero banner.
 */
@Composable
fun HeroVaultCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = ExpenseTheme.extended
    val shape = RoundedCornerShape(28.dp)
    val bgBrush = Brush.linearGradient(
        colors = listOf(ext.heroStart, ext.heroEnd)
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f))
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                spotColor = Color.Black.copy(alpha = 0.32f)
            )
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, rimBrush, shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            content = content
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bg = color.copy(alpha = 0.14f)
    val border = color.copy(alpha = 0.32f)
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(5.dp))
            } else {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color)
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = color,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    VaultCard(
        modifier = modifier.fillMaxWidth(),
        contentPadding = 24.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

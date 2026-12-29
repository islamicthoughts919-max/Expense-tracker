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
 * Multi-layer frosted-glass ambient backdrop with vivid mint, ice-blue, and soft violet radial orbs
 * so translucent 3D glass panels visibly refract light and depth.
 */
fun Modifier.frostedBackdrop(
    baseColor: Color,
    mintGlow: Color,
    iceGlow: Color,
    violetGlow: Color = iceGlow
): Modifier = this
    .background(
        Brush.verticalGradient(
            colors = listOf(
                baseColor,
                Color.LerpCompat(baseColor, iceGlow, 0.16f),
                Color.LerpCompat(baseColor, mintGlow, 0.14f),
                baseColor
            )
        )
    )
    .drawBehind {
        // Top-left mint aurora orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(mintGlow.copy(alpha = 0.72f), Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.08f),
                radius = size.width * 0.85f
            )
        )
        // Upper-right cool ice orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(iceGlow.copy(alpha = 0.70f), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.24f),
                radius = size.width * 0.82f
            )
        )
        // Mid-left soft violet prism orb for visible refraction behind scrolled cards
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(violetGlow.copy(alpha = 0.56f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.56f),
                radius = size.width * 0.78f
            )
        )
        // Bottom-right mint glow anchoring the floating glass nav bar
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(mintGlow.copy(alpha = 0.62f), Color.Transparent),
                center = Offset(size.width * 0.84f, size.height * 0.86f),
                radius = size.width * 0.80f
            )
        )
    }

private fun Color.Companion.LerpCompat(start: Color, stop: Color, fraction: Float): Color {
    val t = fraction.coerceIn(0f, 1f)
    return Color(
        red = start.red + (stop.red - start.red) * t,
        green = start.green + (stop.green - start.green) * t,
        blue = start.blue + (stop.blue - start.blue) * t,
        alpha = start.alpha + (stop.alpha - start.alpha) * t
    )
}

/**
 * True 3D frosted glass panel: translucent inner glass gradient sheen, crisp specular
 * top-left bevel highlight, recessed bottom-right edge, and deep navy-tinted elevation shadow.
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

    val sheenBrush = Brush.linearGradient(
        colors = if (ext.isDark) {
            listOf(
                Color.White.copy(alpha = 0.14f),
                backgroundColor,
                backgroundColor.copy(alpha = (backgroundColor.alpha * 0.90f).coerceIn(0.42f, 0.95f))
            )
        } else {
            listOf(
                Color.LerpCompat(backgroundColor, Color.White, 0.45f),
                backgroundColor,
                Color.LerpCompat(backgroundColor, ext.backdropGlowIce, 0.22f)
            )
        },
        start = Offset.Zero,
        end = Offset(700f, 900f)
    )

    val bevelRimBrush = Brush.linearGradient(
        colors = if (ext.isDark) {
            listOf(
                Color.White.copy(alpha = 0.46f),
                ext.cardBorder.copy(alpha = 0.24f),
                Color.Black.copy(alpha = 0.35f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.98f),
                Color.White.copy(alpha = 0.65f),
                ext.cardBorder.copy(alpha = 0.46f)
            )
        },
        start = Offset.Zero,
        end = Offset(600f, 600f)
    )

    val shadowTint = if (ext.isDark) Color.Black else Color(0xFF0E2F4A)

    val cardModifier = modifier
        .shadow(
            elevation = if (ext.isDark) 18.dp else 14.dp,
            shape = shape,
            ambientColor = shadowTint.copy(alpha = if (ext.isDark) 0.55f else 0.16f),
            spotColor = shadowTint.copy(alpha = if (ext.isDark) 0.62f else 0.20f)
        )
        .clip(shape)
        .background(sheenBrush)
        .drawBehind {
            // Subtle inner glass reflection lip along the top face for a tangible 3D panel edge
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (ext.isDark) 0.16f else 0.58f),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.22f
                )
            )
            // Soft bottom bevel shade anchoring the panel thickness
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        (if (ext.isDark) Color.Black else Color(0xFF335B7A)).copy(alpha = if (ext.isDark) 0.22f else 0.06f)
                    ),
                    startY = size.height * 0.78f,
                    endY = size.height
                )
            )
        }
        .border(BorderStroke(if (ext.isDark) 1.dp else 1.35.dp, bevelRimBrush), shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }

    Column(
        modifier = cardModifier.padding(contentPadding),
        content = content
    )
}

/**
 * Circular 3D frosted glass icon button (48.dp touch target) matching top-bar bell & filter buttons.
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
    val shadowTint = if (ext.isDark) Color.Black else Color(0xFF0E2F4A)
    Box(
        modifier = modifier
            .size(48.dp)
            .shadow(
                elevation = if (ext.isDark) 14.dp else 12.dp,
                shape = CircleShape,
                ambientColor = shadowTint.copy(alpha = if (ext.isDark) 0.52f else 0.14f),
                spotColor = shadowTint.copy(alpha = if (ext.isDark) 0.58f else 0.18f)
            )
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        ext.glassSurfaceStrong,
                        ext.glassSurface
                    )
                )
            )
            .border(
                1.25.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (ext.isDark) 0.45f else 0.96f),
                        ext.cardBorder.copy(alpha = if (ext.isDark) 0.22f else 0.42f)
                    )
                ),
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
 * Centered pill 3D frosted glass Search input.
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
    val shadowTint = if (ext.isDark) Color.Black else Color(0xFF0E2F4A)
    Row(
        modifier = modifier
            .height(48.dp)
            .shadow(
                elevation = if (ext.isDark) 12.dp else 11.dp,
                shape = shape,
                ambientColor = shadowTint.copy(alpha = if (ext.isDark) 0.48f else 0.13f),
                spotColor = shadowTint.copy(alpha = if (ext.isDark) 0.54f else 0.17f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(ext.glassSurfaceStrong, ext.glassSurface)
                )
            )
            .border(
                1.25.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = if (ext.isDark) 0.44f else 0.96f),
                        ext.cardBorder.copy(alpha = if (ext.isDark) 0.22f else 0.42f)
                    )
                ),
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
                modifier = Modifier.size(48.dp)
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
 * Deep atmospheric layered 3D Hero Card used for primary transaction detail hero banner.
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
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.48f),
            Color.White.copy(alpha = 0.14f),
            Color.Black.copy(alpha = 0.25f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 22.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                spotColor = Color.Black.copy(alpha = 0.40f)
            )
            .clip(shape)
            .background(bgBrush)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ext.income.copy(alpha = 0.30f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.10f),
                        radius = size.width * 0.72f
                    )
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        startY = 0f,
                        endY = size.height * 0.35f
                    )
                )
            }
            .border(1.25.dp, rimBrush, shape)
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
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f))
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
    val bg = color.copy(alpha = 0.16f)
    val border = color.copy(alpha = 0.36f)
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
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp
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

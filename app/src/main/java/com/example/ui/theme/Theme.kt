package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val expense: Color,
    val expenseContainer: Color,
    val income: Color,
    val incomeContainer: Color,
    val refund: Color,
    val transfer: Color,
    val cardBillPay: Color,
    val warning: Color,
    val warningContainer: Color,
    val online: Color,
    val offline: Color,
    val cardBorder: Color,
    val cardTopHighlight: Color,
    val glassSurface: Color,
    val glassSurfaceStrong: Color,
    val backdropGlowMint: Color,
    val backdropGlowIce: Color,
    val backdropGlowViolet: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val textTertiary: Color
)

private val DarkExtended = ExtendedColors(
    isDark = true,
    expense = CoralExpenseDark,
    expenseContainer = CoralContainerDark,
    income = EmeraldDark,
    incomeContainer = EmeraldContainerDark,
    refund = CyanRefundDark,
    transfer = SlateTransferDark,
    cardBillPay = TealCardPayDark,
    warning = AmberDark,
    warningContainer = AmberContainerDark,
    online = CobaltDark,
    offline = EmeraldDark,
    cardBorder = ObsidianBorder,
    cardTopHighlight = ObsidianBorderHighlight,
    glassSurface = ObsidianSurface,
    glassSurfaceStrong = ObsidianSurfaceElevated,
    backdropGlowMint = ObsidianGlowMint,
    backdropGlowIce = ObsidianGlowIce,
    backdropGlowViolet = ObsidianGlowViolet,
    heroStart = Color(0xFF0E2F42),
    heroEnd = Color(0xFF094436),
    textTertiary = ObsidianTextTertiary
)

private val LightExtended = ExtendedColors(
    isDark = false,
    expense = CoralExpenseLight,
    expenseContainer = CoralContainerLight,
    income = EmeraldLight,
    incomeContainer = EmeraldContainerLight,
    refund = CyanRefundLight,
    transfer = SlateTransferLight,
    cardBillPay = TealCardPayLight,
    warning = AmberLight,
    warningContainer = AmberContainerLight,
    online = CobaltLight,
    offline = EmeraldLight,
    cardBorder = FrostBorder,
    cardTopHighlight = FrostBorderHighlight,
    glassSurface = FrostSurface,
    glassSurfaceStrong = FrostSurfaceElevated,
    backdropGlowMint = FrostGlowMint,
    backdropGlowIce = FrostGlowIce,
    backdropGlowViolet = FrostGlowViolet,
    heroStart = Color(0xFF0B2D3D),
    heroEnd = Color(0xFF075442),
    textTertiary = FrostTextTertiary
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtended }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldDark,
    onPrimary = Color(0xFF04261B),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = AmberDark,
    onSecondary = Color(0xFF2B1C02),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = CobaltDark,
    onTertiary = Color(0xFF071E42),
    tertiaryContainer = CobaltContainerDark,
    onTertiaryContainer = Color(0xFFBFDBFE),
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurfaceElevated,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF27384B),
    outline = ObsidianBorder,
    outlineVariant = Color(0x28FFFFFF),
    error = CoralExpenseDark,
    onError = Color(0xFF2F0810),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFECDD3)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF065F46),
    secondary = AmberLight,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = CobaltLight,
    onTertiary = Color.White,
    tertiaryContainer = CobaltContainerLight,
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = FrostBg,
    onBackground = FrostTextPrimary,
    surface = Color(0xE8F7FBFE),
    onSurface = FrostTextPrimary,
    surfaceVariant = FrostSurfaceHigh,
    onSurfaceVariant = FrostTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = FrostSurfaceElevated,
    surfaceContainer = FrostSurface,
    surfaceContainerHigh = FrostSurfaceHigh,
    surfaceContainerHighest = Color(0xFFD2E1EB),
    outline = FrostBorder.copy(alpha = 0.55f),
    outlineVariant = Color(0x669EB4C8),
    error = CoralExpenseLight,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ExpenseLensTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colors = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) DarkExtended else LightExtended

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object ExpenseTheme {
    val extended: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}

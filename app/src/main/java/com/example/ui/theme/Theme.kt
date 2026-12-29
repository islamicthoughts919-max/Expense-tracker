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
    val warning: Color,
    val warningContainer: Color,
    val online: Color,
    val offline: Color,
    val cardBorder: Color,
    val cardTopHighlight: Color,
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
    warning = AmberDark,
    warningContainer = AmberContainerDark,
    online = CobaltDark,
    offline = EmeraldDark,
    cardBorder = ObsidianBorder,
    cardTopHighlight = ObsidianBorderHighlight,
    heroStart = Color(0xFF17273C),
    heroEnd = Color(0xFF0E2926),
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
    warning = AmberLight,
    warningContainer = AmberContainerLight,
    online = CobaltLight,
    offline = EmeraldLight,
    cardBorder = AlabasterBorder,
    cardTopHighlight = AlabasterBorderHighlight,
    heroStart = Color(0xFF112A3E),
    heroEnd = Color(0xFF0B443B),
    textTertiary = AlabasterTextTertiary
)

val LocalExtendedColors = staticCompositionLocalOf { DarkExtended }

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
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = Color(0xFF27344E),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1E293B),
    error = CoralExpenseDark,
    onError = Color(0xFF2F0810),
    errorContainer = CoralContainerDark,
    onErrorContainer = Color(0xFFFECDD3)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = AmberLight,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = Color(0xFF78350F),
    tertiary = CobaltLight,
    onTertiary = Color.White,
    tertiaryContainer = CobaltContainerLight,
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = AlabasterBg,
    onBackground = AlabasterTextPrimary,
    surface = AlabasterSurface,
    onSurface = AlabasterTextPrimary,
    surfaceVariant = AlabasterSurfaceHigh,
    onSurfaceVariant = AlabasterTextSecondary,
    surfaceContainerLowest = AlabasterSurface,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = AlabasterSurface,
    surfaceContainerHigh = AlabasterSurfaceHigh,
    surfaceContainerHighest = Color(0xFFDDE5F0),
    outline = AlabasterBorder,
    outlineVariant = Color(0xFFE8EEF6),
    error = CoralExpenseLight,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = Color(0xFF881337)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ExpenseLensTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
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

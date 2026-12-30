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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Immutable
data class FinancialColors(
    val income: Color,
    val incomeContainer: Color,
    val expense: Color,
    val expenseContainer: Color,
    val lent: Color,
    val lentContainer: Color,
    val borrowed: Color,
    val borrowedContainer: Color,
    val gold: Color,
    val goldContainer: Color
)

private val LightFinancialColors = FinancialColors(
    income = IncomeLight,
    incomeContainer = IncomeSoftLight,
    expense = ExpenseLight,
    expenseContainer = ExpenseSoftLight,
    lent = LentLight,
    lentContainer = LentSoftLight,
    borrowed = BorrowedLight,
    borrowedContainer = BorrowedSoftLight,
    gold = GoldAccent,
    goldContainer = GoldContainerLight
)

private val DarkFinancialColors = FinancialColors(
    income = IncomeDark,
    incomeContainer = IncomeSoftDark,
    expense = ExpenseDark,
    expenseContainer = ExpenseSoftDark,
    lent = LentDark,
    lentContainer = LentSoftDark,
    borrowed = BorrowedDark,
    borrowedContainer = BorrowedSoftDark,
    gold = GoldLight,
    goldContainer = GoldContainerDark
)

val LocalFinancialColors = staticCompositionLocalOf { LightFinancialColors }

object SmartDaftarColors {
    val financial: FinancialColors
        @Composable
        get() = LocalFinancialColors.current
}

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDeep,
    secondary = SapphirePrimary,
    onSecondary = Color.White,
    secondaryContainer = SapphireContainerLight,
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldContainerLight,
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = ExpenseLight,
    onError = Color.White,
    errorContainer = ExpenseSoftLight,
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = SapphireLight,
    onSecondary = Color(0xFF082F49),
    secondaryContainer = SapphireContainerDark,
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = GoldLight,
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = GoldContainerDark,
    onTertiaryContainer = Color(0xFFFDE68A),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = ExpenseDark,
    onError = Color(0xFF450A0A),
    errorContainer = ExpenseSoftDark,
    onErrorContainer = Color(0xFFFECACA)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartDaftarTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val financialColors = if (isDark) DarkFinancialColors else LightFinancialColors

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalFinancialColors provides financialColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

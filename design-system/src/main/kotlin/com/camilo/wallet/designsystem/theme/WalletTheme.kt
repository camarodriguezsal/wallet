package com.camilo.wallet.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val WalletLightColorScheme = lightColorScheme(
    primary = Color(0xFF1976D2),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E9FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = Color(0xFF475569),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF00897B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC8F3EC),
    onTertiaryContainer = Color(0xFF00201C),
    background = Color(0xFFF4F6F9),
    onBackground = Color(0xFF111418),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111418),
    surfaceVariant = Color(0xFFE8ECF2),
    onSurfaceVariant = Color(0xFF4B5563),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFF0F3F8),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFD32F2F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val WalletDarkColorScheme = darkColorScheme(
    primary = Color(0xFF4DA3FF),
    onPrimary = Color(0xFF002545),
    primaryContainer = Color(0xFF163A5F),
    onPrimaryContainer = Color(0xFFD6E9FF),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF252A33),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF4DD0B8),
    onTertiary = Color(0xFF003730),
    tertiaryContainer = Color(0xFF163B36),
    onTertiaryContainer = Color(0xFFC8F3EC),
    background = Color(0xFF0E1115),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF161920),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF252A33),
    onSurfaceVariant = Color(0xFF9CA3AF),
    surfaceContainerLow = Color(0xFF181C23),
    surfaceContainer = Color(0xFF1C2028),
    surfaceContainerHigh = Color(0xFF232832),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF262C36),
    error = Color(0xFFEF5350),
    onError = Color(0xFF490005),
    errorContainer = Color(0xFF4A181B),
    onErrorContainer = Color(0xFFFFCDD2)
)

@Immutable
data class FinanceExtendedColors(
    val income: Color,
    val onIncomeContainer: Color,
    val incomeContainer: Color,
    val expense: Color,
    val onExpenseContainer: Color,
    val expenseContainer: Color,
    val transfer: Color,
    val transferContainer: Color,
    val reversed: Color
)

private val LightFinanceColors = FinanceExtendedColors(
    income = Color(0xFF16A34A),
    onIncomeContainer = Color(0xFF052E16),
    incomeContainer = Color(0xFFDCFCE7),
    expense = Color(0xFFDC2626),
    onExpenseContainer = Color(0xFF450A0A),
    expenseContainer = Color(0xFFFEE2E2),
    transfer = Color(0xFF1976D2),
    transferContainer = Color(0xFFDBEAFE),
    reversed = Color(0xFFB45309)
)

private val DarkFinanceColors = FinanceExtendedColors(
    income = Color(0xFF4ADE80),
    onIncomeContainer = Color(0xFFDCFCE7),
    incomeContainer = Color(0xFF133522),
    expense = Color(0xFFF87171),
    onExpenseContainer = Color(0xFFFEE2E2),
    expenseContainer = Color(0xFF3F1A1D),
    transfer = Color(0xFF60A5FA),
    transferContainer = Color(0xFF172C47),
    reversed = Color(0xFFFBBF24)
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

@Composable
fun CustomWalletTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> WalletDarkColorScheme
        else -> WalletLightColorScheme
    }
    val financeColors = if (darkTheme) DarkFinanceColors else LightFinanceColors

    CompositionLocalProvider(LocalFinanceColors provides financeColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography(),
            content = content
        )
    }
}

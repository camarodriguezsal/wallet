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
    primary = Color(0xFF0B6B50),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA0F2D1),
    onPrimaryContainer = Color(0xFF002116),
    secondary = Color(0xFF4C6359),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCEE9DC),
    onSecondaryContainer = Color(0xFF082018),
    tertiary = Color(0xFF3E6374),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFC2E8FC),
    onTertiaryContainer = Color(0xFF001F2A),
    background = Color(0xFFF5FBF7),
    onBackground = Color(0xFF171D1A),
    surface = Color(0xFFF5FBF7),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFDBE5DF),
    onSurfaceVariant = Color(0xFF3F4944),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val WalletDarkColorScheme = darkColorScheme(
    primary = Color(0xFF84D6B6),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF00513B),
    onPrimaryContainer = Color(0xFFA0F2D1),
    secondary = Color(0xFFB3CCC0),
    onSecondary = Color(0xFF1E352C),
    secondaryContainer = Color(0xFF354C42),
    onSecondaryContainer = Color(0xFFCEE9DC),
    tertiary = Color(0xFFA6CCE0),
    onTertiary = Color(0xFF093544),
    tertiaryContainer = Color(0xFF254B5C),
    onTertiaryContainer = Color(0xFFC2E8FC),
    background = Color(0xFF0F1512),
    onBackground = Color(0xFFDEE4DF),
    surface = Color(0xFF0F1512),
    onSurface = Color(0xFFDEE4DF),
    surfaceVariant = Color(0xFF3F4944),
    onSurfaceVariant = Color(0xFFBFC9C3),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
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
    income = Color(0xFF146C2E),
    onIncomeContainer = Color(0xFF05210C),
    incomeContainer = Color(0xFFC4EED0),
    expense = Color(0xFFB3261E),
    onExpenseContainer = Color(0xFF3A0907),
    expenseContainer = Color(0xFFF9DEDC),
    transfer = Color(0xFF00639B),
    transferContainer = Color(0xFFD3E3FD),
    reversed = Color(0xFF6D5E0F)
)

private val DarkFinanceColors = FinanceExtendedColors(
    income = Color(0xFF6DD58C),
    onIncomeContainer = Color(0xFFC4EED0),
    incomeContainer = Color(0xFF0F5223),
    expense = Color(0xFFF2B8B5),
    onExpenseContainer = Color(0xFFF9DEDC),
    expenseContainer = Color(0xFF601410),
    transfer = Color(0xFF7FCFFF),
    transferContainer = Color(0xFF004A77),
    reversed = Color(0xFFE5C96B)
)

val LocalFinanceColors = staticCompositionLocalOf { LightFinanceColors }

@Composable
fun CustomWalletTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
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

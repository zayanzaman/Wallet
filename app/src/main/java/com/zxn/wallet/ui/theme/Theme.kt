package com.zxn.wallet.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class WalletExtraColors(val income: Color, val expense: Color, val transfer: Color)

private val LightExtra = WalletExtraColors(IncomeGreen, ExpenseRed, AccentBlue)
private val DarkExtra = WalletExtraColors(IncomeGreenDark, ExpenseRedDark, AccentBlueDark)
private val LocalWalletColors = staticCompositionLocalOf { LightExtra }

private val LightScheme = lightColorScheme(
    primary = Black, onPrimary = White,
    primaryContainer = Gray100, onPrimaryContainer = Black,
    secondary = Gray500, onSecondary = White,
    secondaryContainer = Gray100, onSecondaryContainer = Black,
    background = White, onBackground = Black,
    surface = White, onSurface = Black,
    surfaceVariant = Gray50, onSurfaceVariant = Gray500,
    surfaceContainerLowest = White, surfaceContainerLow = Gray50,
    surfaceContainer = Gray50, surfaceContainerHigh = Gray100, surfaceContainerHighest = Gray200,
    outline = Gray500, outlineVariant = Gray200,
    error = ExpenseRed, onError = White,
)

private val DarkScheme = darkColorScheme(
    primary = White, onPrimary = Black,
    primaryContainer = Dark3, onPrimaryContainer = White,
    secondary = Gray400Dark, onSecondary = Black,
    secondaryContainer = Dark3, onSecondaryContainer = White,
    background = Black, onBackground = White,
    surface = Black, onSurface = White,
    surfaceVariant = Dark2, onSurfaceVariant = Gray400Dark,
    surfaceContainerLowest = Black, surfaceContainerLow = Dark1,
    surfaceContainer = Dark1, surfaceContainerHigh = Dark2, surfaceContainerHighest = Dark3,
    outline = Gray400Dark, outlineVariant = Dark3,
    error = ExpenseRedDark, onError = Black,
)

private val WalletShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

object WalletTheme {
    val colors: WalletExtraColors
        @Composable @ReadOnlyComposable get() = LocalWalletColors.current
}

@Composable
fun WalletTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalWalletColors provides if (darkTheme) DarkExtra else LightExtra) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkScheme else LightScheme,
            typography = WalletTypography,
            shapes = WalletShapes,
            content = content,
        )
    }
}

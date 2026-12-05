package com.finance.myledger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = AccentLight,
    onPrimary = Color.White,
    primaryContainer = AccentLightContainer,
    onPrimaryContainer = AccentLightOnContainer,
    inversePrimary = AccentDark,
    // Secondary drives chip and nav selection: a neutral surface step, not a second hue.
    secondary = InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = PaperRaisedHigh,
    onSecondaryContainer = InkPrimary,
    tertiary = AccentLight,
    onTertiary = Color.White,
    tertiaryContainer = AccentLightContainer,
    onTertiaryContainer = AccentLightOnContainer,
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7F1D1D),
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperBackground,
    onSurface = InkPrimary,
    surfaceVariant = PaperRaised,
    onSurfaceVariant = InkSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF262626),
    inverseOnSurface = Color(0xFFF5F5F5),
    outline = InkMuted,
    outlineVariant = PaperHairline,
    scrim = Color.Black,
    surfaceBright = PaperCard,
    surfaceDim = PaperRaised,
    surfaceContainerLowest = PaperCard,
    surfaceContainerLow = PaperCard,
    surfaceContainer = PaperBackground,
    surfaceContainerHigh = PaperCard,
    surfaceContainerHighest = PaperRaisedHigh,
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentDark,
    onPrimary = Color(0xFF0F2A21),
    primaryContainer = AccentDarkContainer,
    onPrimaryContainer = AccentDarkOnContainer,
    inversePrimary = AccentLight,
    secondary = ChalkSecondary,
    onSecondary = NightBackground,
    secondaryContainer = NightRaisedHigh,
    onSecondaryContainer = ChalkPrimary,
    tertiary = AccentDark,
    onTertiary = Color(0xFF0F2A21),
    tertiaryContainer = AccentDarkContainer,
    onTertiaryContainer = AccentDarkOnContainer,
    error = Color(0xFFE5484D),
    onError = Color(0xFF2A0A0B),
    errorContainer = Color(0xFF3B1517),
    onErrorContainer = Color(0xFFFFD7D8),
    background = NightBackground,
    onBackground = ChalkPrimary,
    surface = NightBackground,
    onSurface = ChalkPrimary,
    surfaceVariant = NightRaised,
    onSurfaceVariant = ChalkSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = ChalkPrimary,
    inverseOnSurface = NightBackground,
    outline = ChalkMuted,
    outlineVariant = NightHairline,
    scrim = Color.Black,
    surfaceBright = NightRaised,
    surfaceDim = NightDeepest,
    surfaceContainerLowest = NightDeepest,
    surfaceContainerLow = NightCard,
    surfaceContainer = NightBackground,
    surfaceContainerHigh = NightCard,
    surfaceContainerHighest = NightRaised,
)

/** Radius by size: controls 8, cards 16, sheets 20. Not everything is a pill. */
private val LedgerShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

/**
 * App theme. Dynamic (wallpaper) colour is deliberately not offered: it would replace the
 * neutral ramp with whatever hue the wallpaper has.
 */
@Composable
fun MyLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLedgerColors provides if (darkTheme) DarkLedgerColors else LightLedgerColors) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
            typography = Typography,
            shapes = LedgerShapes,
            content = content
        )
    }
}

object LedgerTheme {
    val colors: LedgerColors
        @Composable @ReadOnlyComposable get() = LocalLedgerColors.current
}

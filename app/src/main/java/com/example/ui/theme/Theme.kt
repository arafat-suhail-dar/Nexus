package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.AccentPalette
import com.example.data.local.ThemeMode

private val ColorShadeHigh = Color(0xFFE7EAEF)

private fun buildLightScheme(accent: AccentPalette) = lightColorScheme(
    primary = Color(accent.lightHex),
    onPrimary = NexusWhite,
    primaryContainer = Color(accent.containerHex),
    onPrimaryContainer = Color(accent.lightHex),
    secondary = NexusInk,
    onSecondary = NexusWhite,
    secondaryContainer = NexusSurfaceVariant,
    onSecondaryContainer = NexusInk,
    tertiary = NexusEmerald,
    onTertiary = NexusWhite,
    tertiaryContainer = NexusEmeraldLight,
    onTertiaryContainer = NexusEmerald,
    background = NexusCanvas,
    onBackground = NexusInk,
    surface = NexusWhite,
    onSurface = NexusInk,
    surfaceVariant = NexusSurfaceVariant,
    onSurfaceVariant = NexusInkSecondary,
    surfaceContainerLowest = NexusWhite,
    surfaceContainerLow = NexusCanvas,
    surfaceContainer = NexusSurfaceVariant,
    surfaceContainerHigh = ColorShadeHigh,
    outline = NexusBorder,
    outlineVariant = NexusBorderSubtle,
    error = NexusCrimson,
    onError = NexusWhite,
    errorContainer = NexusCrimsonLight,
    onErrorContainer = NexusCrimson
)

private fun buildDarkScheme(accent: AccentPalette) = darkColorScheme(
    primary = Color(accent.darkHex),
    onPrimary = DarkCanvas,
    primaryContainer = Color(accent.lightHex).copy(alpha = 0.25f),
    onPrimaryContainer = DarkInk,
    secondary = DarkInk,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    tertiary = NexusEmerald,
    onTertiary = DarkCanvas,
    tertiaryContainer = Color(0xFF123020),
    onTertiaryContainer = Color(0xFF81D9A4),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF262C38),
    outline = DarkBorder,
    outlineVariant = Color(0xFF212733),
    error = DarkCrimson,
    onError = DarkCanvas,
    errorContainer = DarkCrimsonContainer,
    onErrorContainer = DarkCrimson
)

val NexusShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NexusTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    accentPalette: AccentPalette = AccentPalette.COBALT,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) buildDarkScheme(accentPalette) else buildLightScheme(accentPalette)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * fontScale).coerceIn(0.8f, 1.5f)
    )

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexusTypography,
            shapes = NexusShapes,
            content = content
        )
    }
}

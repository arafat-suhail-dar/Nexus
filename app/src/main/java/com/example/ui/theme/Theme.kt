package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.ThemeMode

private val ColorShadeHigh = androidx.compose.ui.graphics.Color(0xFFE7EAEF)

private val NexusLightColorScheme = lightColorScheme(
    primary = NexusCobalt,
    onPrimary = NexusWhite,
    primaryContainer = NexusCobaltLight,
    onPrimaryContainer = NexusCobaltDark,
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

private val NexusDarkColorScheme = darkColorScheme(
    primary = DarkCobalt,
    onPrimary = DarkCanvas,
    primaryContainer = DarkCobaltContainer,
    onPrimaryContainer = DarkInk,
    secondary = DarkInk,
    onSecondary = DarkCanvas,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInk,
    tertiary = NexusEmerald,
    onTertiary = DarkCanvas,
    tertiaryContainer = androidx.compose.ui.graphics.Color(0xFF123020),
    onTertiaryContainer = androidx.compose.ui.graphics.Color(0xFF81D9A4),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = androidx.compose.ui.graphics.Color(0xFF262C38),
    outline = DarkBorder,
    outlineVariant = androidx.compose.ui.graphics.Color(0xFF212733),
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
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (isDark) NexusDarkColorScheme else NexusLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NexusTypography,
        shapes = NexusShapes,
        content = content
    )
}

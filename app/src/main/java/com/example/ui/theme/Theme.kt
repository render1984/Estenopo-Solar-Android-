package com.example.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkObservatoryScheme = darkColorScheme(
    primary = SolarAmber,
    onPrimary = OnSolarAmber,
    primaryContainer = SolarAmberContainer,
    onPrimaryContainer = SolarGoldBright,
    secondary = CelestialCyan,
    onSecondary = OnCelestialCyan,
    secondaryContainer = CelestialCyanContainer,
    onSecondaryContainer = CelestialCyan,
    tertiary = SafelightRose,
    onTertiary = ObsidianBg,
    tertiaryContainer = SafelightContainer,
    onTertiaryContainer = SafelightRose,
    background = ObsidianBg,
    onBackground = PaperIvory,
    surface = DeepSpaceSurface,
    onSurface = PaperIvory,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = MutedStarText,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = DeepSpaceSurface,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = HighSlate,
    outline = SubtleBorderDark,
    outlineVariant = ElevatedSlate,
    error = SafelightRose,
    onError = ObsidianBg
)

private val DaylightObservatoryScheme = lightColorScheme(
    primary = DaylightAmber,
    onPrimary = DaylightSurface,
    primaryContainer = DaylightAmberContainer,
    onPrimaryContainer = OnSolarAmber,
    secondary = DaylightCyan,
    onSecondary = DaylightSurface,
    secondaryContainer = DaylightCyanContainer,
    onSecondaryContainer = OnCelestialCyan,
    tertiary = DaylightRose,
    onTertiary = DaylightSurface,
    tertiaryContainer = DaylightRoseContainer,
    onTertiaryContainer = DaylightRose,
    background = DaylightBg,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightMuted,
    surfaceContainerLowest = DaylightSurface,
    surfaceContainerLow = DaylightBg,
    surfaceContainer = DaylightSurfaceVariant,
    surfaceContainerHigh = DaylightBorder,
    outline = DaylightBorder,
    outlineVariant = DaylightSurfaceVariant,
    error = DaylightRose,
    onError = DaylightSurface
)

@Composable
fun EstenopoSolarTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkObservatoryScheme else DaylightObservatoryScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}

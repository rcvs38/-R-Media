package com.rmedia.dashboard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RMediaColorScheme = darkColorScheme(
    primary = RmAccent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF4A132B),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = RmRouteCyan,
    onSecondary = Color(0xFF002A32),
    secondaryContainer = Color(0xFF12313B),
    onSecondaryContainer = Color(0xFFB6F5FF),
    tertiary = RmBadgeYellow,
    onTertiary = Color(0xFF1F1600),
    background = RmBg,
    onBackground = RmTextPrimary,
    surface = RmPanel,
    onSurface = RmTextPrimary,
    surfaceVariant = RmPanelRaised,
    onSurfaceVariant = RmTextSecondary,
    surfaceContainer = RmPanelSoft,
    surfaceContainerHigh = RmPanelRaised,
    surfaceContainerHighest = Color(0xFF202544),
    surfaceContainerLow = RmPanel,
    surfaceContainerLowest = RmBg,
    outline = RmBorder,
    outlineVariant = RmBorderSoft,
    error = Color(0xFFFF6B6B),
    onError = Color.White,
    scrim = Color(0xCC000000),
    inverseSurface = RmTextPrimary,
    inverseOnSurface = RmBg,
    inversePrimary = Color(0xFF9E1B4B)
)

@Composable
fun RMediaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RMediaColorScheme,
        typography = RMediaTypography,
        content = content
    )
}

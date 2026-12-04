package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ColorTokensOutlineSubtle = Color(0xFF23232C)

private val LumaCutDarkColorScheme = darkColorScheme(
    primary = CoralRed,
    onPrimary = OnCoral,
    primaryContainer = CoralContainer,
    onPrimaryContainer = CoralBright,
    secondary = SilverMuted,
    onSecondary = ObsidianBg,
    secondaryContainer = ActiveRail,
    onSecondaryContainer = ChalkWhite,
    tertiary = TrackOverlayEmerald,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = ChalkWhite,
    surface = StudioSlate,
    onSurface = ChalkWhite,
    surfaceVariant = InspectorCharcoal,
    onSurfaceVariant = SilverMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = StudioSlate,
    surfaceContainer = StudioSlate,
    surfaceContainerHigh = InspectorCharcoal,
    surfaceContainerHighest = ActiveRail,
    outline = BorderHairline,
    outlineVariant = ColorTokensOutlineSubtle,
    error = ErrorCrimson,
    onError = ChalkWhite
)

@Composable
fun LumaCutTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = LumaCutDarkColorScheme,
        typography = LumaCutTypography,
        content = content
    )
}

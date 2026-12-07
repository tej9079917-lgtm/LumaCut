package com.lumacut.desktop.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Windows Modular 4-Card NLE Palette — Matte Charcoal Cards & Electric Lime Accents
val ObsidianBg = Color(0xFF0E0E10)
val StudioSlate = Color(0xFF17171A)
val InspectorCharcoal = Color(0xFF1A1A1E)
val ActiveRail = Color(0xFF222228)
val BorderHairline = Color(0xFF292931)

// Electric Lime Accent Tokens (matching uploaded Windows Desktop NLE screenshots)
val ElectricLime = Color(0xFFC8F53B)
val ElectricLimeHover = Color(0xFFD5FA61)
val LimeContainer = Color(0xFF26300E)
val OnLime = Color(0xFF0E1104)

// Legacy aliases mapped to Electric Lime so all inspector panels stay unified
val CinemaAmber = ElectricLime
val AmberContainer = LimeContainer
val OnAmber = OnLime

val ChalkWhite = Color(0xFFF5F5F7)
val SilverMuted = Color(0xFF9C9CA8)
val SlateDim = Color(0xFF5D5E6B)

// Track & Stereo dB Meter Accents
val TrackVideoBlue = Color(0xFF3B82F6)
val TrackOverlayEmerald = Color(0xFF10B981)
val TrackAudioRose = Color(0xFFEC4899)
val TrackVfxViolet = Color(0xFFA855F7)
val ProCrimson = Color(0xFFE0483E)
val ErrorCrimson = Color(0xFFEF4444)
val MeterGreen = Color(0xFF22C55E)
val MeterAmber = Color(0xFFEAB308)
val MeterRed = Color(0xFFEF4444)

private val DesktopDarkColors = darkColorScheme(
    primary = ElectricLime,
    onPrimary = OnLime,
    primaryContainer = LimeContainer,
    onPrimaryContainer = ElectricLime,
    secondary = TrackVideoBlue,
    onSecondary = ChalkWhite,
    tertiary = TrackOverlayEmerald,
    background = ObsidianBg,
    onBackground = ChalkWhite,
    surface = StudioSlate,
    onSurface = ChalkWhite,
    surfaceVariant = ActiveRail,
    onSurfaceVariant = SilverMuted,
    outline = BorderHairline,
    error = ErrorCrimson,
    onError = ChalkWhite
)

private val DesktopTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ChalkWhite),
    headlineSmall = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = ChalkWhite),
    titleLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = ChalkWhite),
    titleMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = ChalkWhite),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ChalkWhite),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, color = ChalkWhite),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, color = SilverMuted),
    labelLarge = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ChalkWhite),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = ChalkWhite),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = SilverMuted)
)

@Composable
fun LumaCutDesktopTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DesktopDarkColors,
        typography = DesktopTypography,
        content = content
    )
}

package com.lumacut.desktop.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ObsidianBg = Color(0xFF0D0F14)
val StudioSlate = Color(0xFF161922)
val InspectorCharcoal = Color(0xFF12151C)
val ActiveRail = Color(0xFF1E2330)
val BorderHairline = Color(0xFF2B3140)
val CinemaAmber = Color(0xFFF59E0B)
val AmberContainer = Color(0xFF3A290D)
val OnAmber = Color(0xFF181104)
val ChalkWhite = Color(0xFFF3F4F6)
val SilverMuted = Color(0xFF9CA3AF)
val SlateDim = Color(0xFF525A6D)
val TrackVideoBlue = Color(0xFF3B82F6)
val TrackOverlayEmerald = Color(0xFF10B981)
val TrackAudioRose = Color(0xFFF43F5E)
val ErrorCrimson = Color(0xFFEF4444)

private val DesktopDarkColors = darkColorScheme(
    primary = CinemaAmber,
    onPrimary = OnAmber,
    primaryContainer = AmberContainer,
    onPrimaryContainer = CinemaAmber,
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
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ChalkWhite),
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

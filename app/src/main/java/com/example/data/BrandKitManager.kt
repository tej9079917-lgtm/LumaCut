package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WatermarkCorner(val label: String, val offsetX: Float, val offsetY: Float) {
    TOP_LEFT("Top Left", -0.34f, -0.36f),
    TOP_RIGHT("Top Right", 0.34f, -0.36f),
    BOTTOM_LEFT("Bottom Left", -0.34f, 0.36f),
    BOTTOM_RIGHT("Bottom Right", 0.34f, 0.36f)
}

data class BrandKitConfig(
    val channelName: String = "My Studio",
    val logoUri: String? = null,
    val primaryColorArgb: Long = 0xFFF59E0B,
    val accentColorArgb: Long = 0xFF38BDF8,
    val defaultFontId: String = "bundled_bebas_neue",
    val watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_RIGHT,
    val watermarkOpacity: Float = 0.65f,
    val introHeadline: String = "WELCOME BACK",
    val outroHeadline: String = "SUBSCRIBE & WATCH NEXT"
)

/**
 * Local persistent Creator Brand Kit store enabling 1-tap logo watermark,
 * branded color palette, font defaults, and Intro/Outro card insertion.
 */
object BrandKitManager {
    private const val PREFS_NAME = "lumacut_brand_kit_prefs"
    private const val KEY_CHANNEL = "channel_name"
    private const val KEY_LOGO = "logo_uri"
    private const val KEY_PRIMARY = "primary_color"
    private const val KEY_ACCENT = "accent_color"
    private const val KEY_FONT = "default_font"
    private const val KEY_CORNER = "watermark_corner"
    private const val KEY_OPACITY = "watermark_opacity"
    private const val KEY_INTRO = "intro_headline"
    private const val KEY_OUTRO = "outro_headline"

    private val _brandKit = MutableStateFlow(BrandKitConfig())
    val brandKit: StateFlow<BrandKitConfig> = _brandKit.asStateFlow()

    fun load(context: Context): BrandKitConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cornerName = prefs.getString(KEY_CORNER, WatermarkCorner.BOTTOM_RIGHT.name)
        val loaded = BrandKitConfig(
            channelName = prefs.getString(KEY_CHANNEL, "My Studio") ?: "My Studio",
            logoUri = prefs.getString(KEY_LOGO, null),
            primaryColorArgb = prefs.getLong(KEY_PRIMARY, 0xFFF59E0B),
            accentColorArgb = prefs.getLong(KEY_ACCENT, 0xFF38BDF8),
            defaultFontId = prefs.getString(KEY_FONT, "bundled_bebas_neue") ?: "bundled_bebas_neue",
            watermarkCorner = WatermarkCorner.entries.firstOrNull { it.name == cornerName }
                ?: WatermarkCorner.BOTTOM_RIGHT,
            watermarkOpacity = prefs.getFloat(KEY_OPACITY, 0.65f).coerceIn(0.15f, 1f),
            introHeadline = prefs.getString(KEY_INTRO, "WELCOME BACK") ?: "WELCOME BACK",
            outroHeadline = prefs.getString(KEY_OUTRO, "SUBSCRIBE & WATCH NEXT") ?: "SUBSCRIBE & WATCH NEXT"
        )
        _brandKit.value = loaded
        return loaded
    }

    fun save(context: Context, config: BrandKitConfig) {
        val sanitized = config.copy(
            channelName = config.channelName.trim().ifBlank { "My Studio" },
            watermarkOpacity = config.watermarkOpacity.coerceIn(0.15f, 1f)
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CHANNEL, sanitized.channelName)
            .putString(KEY_LOGO, sanitized.logoUri)
            .putLong(KEY_PRIMARY, sanitized.primaryColorArgb)
            .putLong(KEY_ACCENT, sanitized.accentColorArgb)
            .putString(KEY_FONT, sanitized.defaultFontId)
            .putString(KEY_CORNER, sanitized.watermarkCorner.name)
            .putFloat(KEY_OPACITY, sanitized.watermarkOpacity)
            .putString(KEY_INTRO, sanitized.introHeadline)
            .putString(KEY_OUTRO, sanitized.outroHeadline)
            .apply()
        _brandKit.value = sanitized
    }
}

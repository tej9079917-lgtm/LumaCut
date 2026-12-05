package com.example.data

import android.content.Context
import com.lumacut.shared.SharedOutroTemplate
import com.lumacut.shared.SharedWatermarkPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class WatermarkCorner(val label: String, val offsetX: Float, val offsetY: Float) {
    TOP_LEFT("Top Left", -0.32f, -0.36f),
    TOP_RIGHT("Top Right", 0.32f, -0.36f),
    BOTTOM_LEFT("Bottom Left", -0.32f, 0.36f),
    BOTTOM_RIGHT("Bottom Right", 0.32f, 0.36f),
    YOUTUBE_SAFE("YT 16:9 Safe", 0.34f, 0.34f),
    IG_REELS_SAFE_TOP("IG 9:16 Top", 0f, -0.30f),
    IG_REELS_SAFE_LOWER("IG 9:16 Safe", -0.20f, 0.24f),
    CENTER("Center", 0f, 0f)
}

data class BrandKitConfig(
    val channelName: String = "My Studio",
    val editorName: String = "Edited by Creator",
    val watermarkPlatform: SharedWatermarkPlatform = SharedWatermarkPlatform.YOUTUBE,
    val watermarkText: String = "@MyStudio",
    val instagramHandle: String = "@mystudio.reels",
    val youtubeHandle: String = "@MyStudio",
    val logoUri: String? = null,
    val includeLogoInWatermark: Boolean = true,
    val showWatermarkPill: Boolean = true,
    val watermarkScale: Float = 1.0f,
    val primaryColorArgb: Long = 0xFFFF0033,
    val accentColorArgb: Long = 0xFF38BDF8,
    val defaultFontId: String = "bundled_bebas_neue",
    val watermarkCorner: WatermarkCorner = WatermarkCorner.BOTTOM_RIGHT,
    val watermarkOpacity: Float = 0.78f,
    val introHeadline: String = "WELCOME BACK",
    val outroHeadline: String = "SUBSCRIBE & WATCH NEXT",
    val outroTemplate: SharedOutroTemplate = SharedOutroTemplate.YOUTUBE_SUBSCRIBE,
    val outroDurationMs: Long = 4_000L
) {
    val formattedWatermarkBadge: String
        get() {
            val clean = watermarkText.trim().ifBlank { channelName.trim() }
            if (clean.isEmpty()) return ""
            return when (watermarkPlatform) {
                SharedWatermarkPlatform.INSTAGRAM -> if (clean.startsWith("@")) "IG  $clean" else "IG  @$clean"
                SharedWatermarkPlatform.YOUTUBE -> "YT  $clean"
                SharedWatermarkPlatform.CHANNEL -> clean
                SharedWatermarkPlatform.PAGE -> clean
                SharedWatermarkPlatform.CUSTOM -> clean
            }
        }
}

/**
 * Local persistent Creator Brand Kit store enabling custom Instagram/YouTube/Channel/Page
 * watermark text, logo image placement, brand palette, and 5 Branded Outro templates.
 */
object BrandKitManager {
    private const val PREFS_NAME = "lumacut_brand_kit_prefs"
    private const val KEY_CHANNEL = "channel_name"
    private const val KEY_EDITOR = "editor_name"
    private const val KEY_WM_PLATFORM = "watermark_platform"
    private const val KEY_WM_TEXT = "watermark_text"
    private const val KEY_IG = "instagram_handle"
    private const val KEY_YT = "youtube_handle"
    private const val KEY_LOGO = "logo_uri"
    private const val KEY_INCLUDE_LOGO = "include_logo_in_wm"
    private const val KEY_WM_PILL = "show_wm_pill"
    private const val KEY_WM_SCALE = "watermark_scale"
    private const val KEY_PRIMARY = "primary_color"
    private const val KEY_ACCENT = "accent_color"
    private const val KEY_FONT = "default_font"
    private const val KEY_CORNER = "watermark_corner"
    private const val KEY_OPACITY = "watermark_opacity"
    private const val KEY_INTRO = "intro_headline"
    private const val KEY_OUTRO = "outro_headline"
    private const val KEY_OUTRO_TEMPLATE = "outro_template"
    private const val KEY_OUTRO_DUR = "outro_duration_ms"

    private val _brandKit = MutableStateFlow(BrandKitConfig())
    val brandKit: StateFlow<BrandKitConfig> = _brandKit.asStateFlow()

    fun load(context: Context): BrandKitConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cornerName = prefs.getString(KEY_CORNER, WatermarkCorner.BOTTOM_RIGHT.name)
        val platName = prefs.getString(KEY_WM_PLATFORM, SharedWatermarkPlatform.YOUTUBE.name)
        val tplName = prefs.getString(KEY_OUTRO_TEMPLATE, SharedOutroTemplate.YOUTUBE_SUBSCRIBE.name)
        val channel = prefs.getString(KEY_CHANNEL, "My Studio") ?: "My Studio"
        val loaded = BrandKitConfig(
            channelName = channel,
            editorName = prefs.getString(KEY_EDITOR, "Edited by Creator") ?: "Edited by Creator",
            watermarkPlatform = SharedWatermarkPlatform.entries.firstOrNull { it.name == platName }
                ?: SharedWatermarkPlatform.YOUTUBE,
            watermarkText = prefs.getString(KEY_WM_TEXT, "@${channel.replace(" ", "")}") ?: "@MyStudio",
            instagramHandle = prefs.getString(KEY_IG, "@mystudio.reels") ?: "@mystudio.reels",
            youtubeHandle = prefs.getString(KEY_YT, "@MyStudio") ?: "@MyStudio",
            logoUri = prefs.getString(KEY_LOGO, null),
            includeLogoInWatermark = prefs.getBoolean(KEY_INCLUDE_LOGO, true),
            showWatermarkPill = prefs.getBoolean(KEY_WM_PILL, true),
            watermarkScale = prefs.getFloat(KEY_WM_SCALE, 1.0f).coerceIn(0.5f, 1.8f),
            primaryColorArgb = prefs.getLong(KEY_PRIMARY, 0xFFFF0033),
            accentColorArgb = prefs.getLong(KEY_ACCENT, 0xFF38BDF8),
            defaultFontId = prefs.getString(KEY_FONT, "bundled_bebas_neue") ?: "bundled_bebas_neue",
            watermarkCorner = WatermarkCorner.entries.firstOrNull { it.name == cornerName }
                ?: WatermarkCorner.BOTTOM_RIGHT,
            watermarkOpacity = prefs.getFloat(KEY_OPACITY, 0.78f).coerceIn(0.15f, 1f),
            introHeadline = prefs.getString(KEY_INTRO, "WELCOME BACK") ?: "WELCOME BACK",
            outroHeadline = prefs.getString(KEY_OUTRO, "SUBSCRIBE & WATCH NEXT") ?: "SUBSCRIBE & WATCH NEXT",
            outroTemplate = SharedOutroTemplate.entries.firstOrNull { it.name == tplName }
                ?: SharedOutroTemplate.YOUTUBE_SUBSCRIBE,
            outroDurationMs = prefs.getLong(KEY_OUTRO_DUR, 4_000L).coerceIn(2_000L, 10_000L)
        )
        _brandKit.value = loaded
        return loaded
    }

    fun save(context: Context, config: BrandKitConfig) {
        val sanitized = config.copy(
            channelName = config.channelName.trim().ifBlank { "My Studio" },
            watermarkOpacity = config.watermarkOpacity.coerceIn(0.15f, 1f),
            watermarkScale = config.watermarkScale.coerceIn(0.5f, 1.8f),
            outroDurationMs = config.outroDurationMs.coerceIn(2_000L, 10_000L)
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_CHANNEL, sanitized.channelName)
            .putString(KEY_EDITOR, sanitized.editorName)
            .putString(KEY_WM_PLATFORM, sanitized.watermarkPlatform.name)
            .putString(KEY_WM_TEXT, sanitized.watermarkText)
            .putString(KEY_IG, sanitized.instagramHandle)
            .putString(KEY_YT, sanitized.youtubeHandle)
            .putString(KEY_LOGO, sanitized.logoUri)
            .putBoolean(KEY_INCLUDE_LOGO, sanitized.includeLogoInWatermark)
            .putBoolean(KEY_WM_PILL, sanitized.showWatermarkPill)
            .putFloat(KEY_WM_SCALE, sanitized.watermarkScale)
            .putLong(KEY_PRIMARY, sanitized.primaryColorArgb)
            .putLong(KEY_ACCENT, sanitized.accentColorArgb)
            .putString(KEY_FONT, sanitized.defaultFontId)
            .putString(KEY_CORNER, sanitized.watermarkCorner.name)
            .putFloat(KEY_OPACITY, sanitized.watermarkOpacity)
            .putString(KEY_INTRO, sanitized.introHeadline)
            .putString(KEY_OUTRO, sanitized.outroHeadline)
            .putString(KEY_OUTRO_TEMPLATE, sanitized.outroTemplate.name)
            .putLong(KEY_OUTRO_DUR, sanitized.outroDurationMs)
            .apply()
        _brandKit.value = sanitized
    }
}

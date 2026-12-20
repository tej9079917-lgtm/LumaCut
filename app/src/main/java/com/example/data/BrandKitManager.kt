package com.example.data

import android.content.Context
import com.example.model.KeyframeEasing
import com.example.model.TransformKeyframe
import com.lumacut.shared.SharedOutroTemplate
import com.lumacut.shared.SharedWatermarkPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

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

enum class OutroMotionPreset(val label: String) {
    SLIDE_UP_GLIDE("Slide Up"),
    ELASTIC_POP("Elastic Pop"),
    CINEMA_ZOOM("Cinema Zoom"),
    BLUR_REVEAL("Blur Reveal"),
    SPLIT_CURTAIN("Split Curtain"),
    SPIN_DROP("Spin Drop"),
    SWING_3D("3D Swing"),
    GLITCH_ENTER("Glitch In"),
    NEON_PULSE("Neon Pulse"),
    WAVE_FLOAT("Wave Float"),
    WHIP_PAN("Whip Pan"),
    FADE_DISSOLVE("Soft Fade")
}

enum class OutroExitTransition(val label: String) {
    FADE_OUT("Fade Out"),
    SLIDE_DOWN("Slide Down"),
    ZOOM_OUT("Zoom Out"),
    WIPE_OUT("Wipe Out"),
    BLUR_OUT("Blur Out")
}

enum class OutroTextEffect(val label: String) {
    CLEAN("Clean"),
    NEON_GLOW("Neon Glow"),
    OUTLINE_BOLD("Bold Outline"),
    CINEMA_SHADOW("Cinema Shadow"),
    TYPEWRITER("Typewriter"),
    GLITCH_DECODE("Glitch Decode"),
    GRADIENT_POP("Gradient Pop"),
    KINETIC_PULSE("Kinetic Pulse"),
    SPLIT_REVEAL("Split Reveal"),
    BOUNCE_CASCADE("Bounce Cascade")
}

enum class OutroBgStyle(val label: String) {
    SOLID_DARK("Obsidian Dark"),
    NEON_GRADIENT("Neon Gradient"),
    GLASS_CARD("Glass Card"),
    CYBER_GRID("Cyber Grid"),
    SUNSET_AURORA("Sunset Aurora"),
    CINEMA_BARS("Cinema Bars"),
    FROSTED_PILL("Frosted Pill"),
    VIGNETTE_GLOW("Vignette Glow")
}

enum class OutroIconKind(val label: String, val symbol: String) {
    NONE("None", ""),
    PLAY("Play", "▶"),
    BELL("Bell", "🔔"),
    HEART("Heart", "♥"),
    STAR("Star", "★"),
    CAMERA("Camera", "🎬"),
    CROWN("Crown", "👑"),
    BOLT("Bolt", "⚡"),
    MUSIC("Music", "♪"),
    FIRE("Fire", "🔥"),
    SPARKLE("Sparkle", "✦"),
    VERIFIED("Verified", "✓")
}

enum class LogoFrameShape(val label: String, val cornerDp: Float) {
    ORIGINAL("Original", 0f),
    ROUNDED("Rounded", 16f),
    CIRCLE("Circle", 999f),
    BADGE("Badge Pill", 28f)
}

enum class LogoEntrancePreset(
    val label: String,
    val startScale: Float,
    val startRotationDeg: Float,
    val durationMs: Long,
    val easing: KeyframeEasing
) {
    NONE("None", 1.0f, 0f, 400L, KeyframeEasing.EASE_OUT),
    POP_IN("Pop In", 0.25f, 0f, 520L, KeyframeEasing.SPRING),
    ZOOM_DROP("Zoom Drop", 1.85f, 0f, 560L, KeyframeEasing.EASE_OUT),
    SPIN_IN("Spin In", 0.40f, -180f, 620L, KeyframeEasing.EASE_OUT),
    SPIRAL_POP("Spiral Pop", 0.20f, -360f, 720L, KeyframeEasing.SPRING),
    ELASTIC_TILT("Elastic Tilt", 0.65f, -28f, 680L, KeyframeEasing.BOUNCE)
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
    val outroDurationMs: Long = 4_000L,
    // Upgraded Outro & Standalone Logo Studio fields
    val outroMotion: OutroMotionPreset = OutroMotionPreset.SLIDE_UP_GLIDE,
    val outroExitTransition: OutroExitTransition = OutroExitTransition.FADE_OUT,
    val outroTextEffect: OutroTextEffect = OutroTextEffect.NEON_GLOW,
    val outroBgStyle: OutroBgStyle = OutroBgStyle.GLASS_CARD,
    val outroIcon: OutroIconKind = OutroIconKind.BELL,
    val outroBold: Boolean = true,
    val outroItalic: Boolean = false,
    val outroUppercase: Boolean = false,
    val outroTextColorArgb: Long = 0xFFFFFFFF,
    val outroBgColorArgb: Long = 0xDD0A0C10,
    val logoShape: LogoFrameShape = LogoFrameShape.ROUNDED,
    val logoGlowEnabled: Boolean = true,
    val logoBorderEnabled: Boolean = true,
    val logoOverlayScale: Float = 0.24f,     // 0.05..0.55 standalone logo size
    val logoFadeMs: Long = 400L,             // 0..1500ms logo fade in/out
    // Entrance scaling & rotation for standalone timeline logo overlay
    val logoEntrancePreset: LogoEntrancePreset = LogoEntrancePreset.POP_IN,
    val logoEntranceStartScale: Float = 0.25f,
    val logoEntranceStartRotationDeg: Float = 0f,
    val logoEntranceDurationMs: Long = 520L,
    val logoEntranceEasing: KeyframeEasing = KeyframeEasing.SPRING,
    // Entrance scaling & rotation for Custom Outro uploaded channel logo
    val outroLogoEntrancePreset: LogoEntrancePreset = LogoEntrancePreset.SPIRAL_POP,
    val outroLogoEntranceStartScale: Float = 0.20f,
    val outroLogoEntranceStartRotationDeg: Float = -360f,
    val outroLogoEntranceDurationMs: Long = 720L,
    val outroLogoEntranceEasing: KeyframeEasing = KeyframeEasing.SPRING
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
 * Local persistent Creator Brand Kit, Outro Studio & Standalone Logo store.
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
    private const val KEY_OUTRO_MOTION = "outro_motion"
    private const val KEY_OUTRO_EXIT = "outro_exit"
    private const val KEY_OUTRO_TEXT_FX = "outro_text_fx"
    private const val KEY_OUTRO_BG_STYLE = "outro_bg_style"
    private const val KEY_OUTRO_ICON = "outro_icon"
    private const val KEY_OUTRO_BOLD = "outro_bold"
    private const val KEY_OUTRO_ITALIC = "outro_italic"
    private const val KEY_OUTRO_CAPS = "outro_caps"
    private const val KEY_OUTRO_TEXT_COLOR = "outro_text_color"
    private const val KEY_OUTRO_BG_COLOR = "outro_bg_color"
    private const val KEY_LOGO_SHAPE = "logo_shape"
    private const val KEY_LOGO_GLOW = "logo_glow"
    private const val KEY_LOGO_BORDER = "logo_border"
    private const val KEY_LOGO_SCALE = "logo_overlay_scale"
    private const val KEY_LOGO_FADE = "logo_fade_ms"
    private const val KEY_LOGO_ENT_PRESET = "logo_entrance_preset"
    private const val KEY_LOGO_ENT_SCALE = "logo_entrance_start_scale"
    private const val KEY_LOGO_ENT_ROT = "logo_entrance_start_rot"
    private const val KEY_LOGO_ENT_DUR = "logo_entrance_duration_ms"
    private const val KEY_LOGO_ENT_EASING = "logo_entrance_easing"
    private const val KEY_OUTRO_LOGO_ENT_PRESET = "outro_logo_entrance_preset"
    private const val KEY_OUTRO_LOGO_ENT_SCALE = "outro_logo_entrance_start_scale"
    private const val KEY_OUTRO_LOGO_ENT_ROT = "outro_logo_entrance_start_rot"
    private const val KEY_OUTRO_LOGO_ENT_DUR = "outro_logo_entrance_duration_ms"
    private const val KEY_OUTRO_LOGO_ENT_EASING = "outro_logo_entrance_easing"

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
            watermarkOpacity = prefs.getFloat(KEY_OPACITY, 0.78f).coerceIn(0.10f, 1f),
            introHeadline = prefs.getString(KEY_INTRO, "WELCOME BACK") ?: "WELCOME BACK",
            outroHeadline = prefs.getString(KEY_OUTRO, "SUBSCRIBE & WATCH NEXT") ?: "SUBSCRIBE & WATCH NEXT",
            outroTemplate = SharedOutroTemplate.entries.firstOrNull { it.name == tplName }
                ?: SharedOutroTemplate.YOUTUBE_SUBSCRIBE,
            outroDurationMs = prefs.getLong(KEY_OUTRO_DUR, 4_000L).coerceIn(2_000L, 10_000L),
            outroMotion = OutroMotionPreset.entries.firstOrNull { it.name == prefs.getString(KEY_OUTRO_MOTION, null) }
                ?: OutroMotionPreset.SLIDE_UP_GLIDE,
            outroExitTransition = OutroExitTransition.entries.firstOrNull { it.name == prefs.getString(KEY_OUTRO_EXIT, null) }
                ?: OutroExitTransition.FADE_OUT,
            outroTextEffect = OutroTextEffect.entries.firstOrNull { it.name == prefs.getString(KEY_OUTRO_TEXT_FX, null) }
                ?: OutroTextEffect.NEON_GLOW,
            outroBgStyle = OutroBgStyle.entries.firstOrNull { it.name == prefs.getString(KEY_OUTRO_BG_STYLE, null) }
                ?: OutroBgStyle.GLASS_CARD,
            outroIcon = OutroIconKind.entries.firstOrNull { it.name == prefs.getString(KEY_OUTRO_ICON, null) }
                ?: OutroIconKind.BELL,
            outroBold = prefs.getBoolean(KEY_OUTRO_BOLD, true),
            outroItalic = prefs.getBoolean(KEY_OUTRO_ITALIC, false),
            outroUppercase = prefs.getBoolean(KEY_OUTRO_CAPS, false),
            outroTextColorArgb = prefs.getLong(KEY_OUTRO_TEXT_COLOR, 0xFFFFFFFF),
            outroBgColorArgb = prefs.getLong(KEY_OUTRO_BG_COLOR, 0xDD0A0C10),
            logoShape = LogoFrameShape.entries.firstOrNull { it.name == prefs.getString(KEY_LOGO_SHAPE, null) }
                ?: LogoFrameShape.ROUNDED,
            logoGlowEnabled = prefs.getBoolean(KEY_LOGO_GLOW, true),
            logoBorderEnabled = prefs.getBoolean(KEY_LOGO_BORDER, true),
            logoOverlayScale = prefs.getFloat(KEY_LOGO_SCALE, 0.24f).coerceIn(0.05f, 0.55f),
            logoFadeMs = prefs.getLong(KEY_LOGO_FADE, 400L).coerceIn(0L, 1500L),
            logoEntrancePreset = LogoEntrancePreset.entries.firstOrNull {
                it.name == prefs.getString(KEY_LOGO_ENT_PRESET, null)
            } ?: LogoEntrancePreset.POP_IN,
            logoEntranceStartScale = prefs.getFloat(KEY_LOGO_ENT_SCALE, 0.25f).coerceIn(0.10f, 2.50f),
            logoEntranceStartRotationDeg = prefs.getFloat(KEY_LOGO_ENT_ROT, 0f).coerceIn(-360f, 360f),
            logoEntranceDurationMs = prefs.getLong(KEY_LOGO_ENT_DUR, 520L).coerceIn(150L, 2_000L),
            logoEntranceEasing = KeyframeEasing.entries.firstOrNull {
                it.name == prefs.getString(KEY_LOGO_ENT_EASING, null)
            } ?: KeyframeEasing.SPRING,
            outroLogoEntrancePreset = LogoEntrancePreset.entries.firstOrNull {
                it.name == prefs.getString(KEY_OUTRO_LOGO_ENT_PRESET, null)
            } ?: LogoEntrancePreset.SPIRAL_POP,
            outroLogoEntranceStartScale = prefs.getFloat(KEY_OUTRO_LOGO_ENT_SCALE, 0.20f).coerceIn(0.10f, 2.50f),
            outroLogoEntranceStartRotationDeg = prefs.getFloat(KEY_OUTRO_LOGO_ENT_ROT, -360f).coerceIn(-360f, 360f),
            outroLogoEntranceDurationMs = prefs.getLong(KEY_OUTRO_LOGO_ENT_DUR, 720L).coerceIn(150L, 2_000L),
            outroLogoEntranceEasing = KeyframeEasing.entries.firstOrNull {
                it.name == prefs.getString(KEY_OUTRO_LOGO_ENT_EASING, null)
            } ?: KeyframeEasing.SPRING
        )
        _brandKit.value = loaded
        return loaded
    }

    fun save(context: Context, config: BrandKitConfig) {
        val sanitized = config.copy(
            channelName = config.channelName.trim().ifBlank { "My Studio" },
            watermarkOpacity = config.watermarkOpacity.coerceIn(0.10f, 1f),
            watermarkScale = config.watermarkScale.coerceIn(0.5f, 1.8f),
            outroDurationMs = config.outroDurationMs.coerceIn(2_000L, 10_000L),
            logoOverlayScale = config.logoOverlayScale.coerceIn(0.05f, 0.55f),
            logoFadeMs = config.logoFadeMs.coerceIn(0L, 1500L),
            logoEntranceStartScale = config.logoEntranceStartScale.coerceIn(0.10f, 2.50f),
            logoEntranceStartRotationDeg = config.logoEntranceStartRotationDeg.coerceIn(-360f, 360f),
            logoEntranceDurationMs = config.logoEntranceDurationMs.coerceIn(150L, 2_000L),
            outroLogoEntranceStartScale = config.outroLogoEntranceStartScale.coerceIn(0.10f, 2.50f),
            outroLogoEntranceStartRotationDeg = config.outroLogoEntranceStartRotationDeg.coerceIn(-360f, 360f),
            outroLogoEntranceDurationMs = config.outroLogoEntranceDurationMs.coerceIn(150L, 2_000L)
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
            .putString(KEY_OUTRO_MOTION, sanitized.outroMotion.name)
            .putString(KEY_OUTRO_EXIT, sanitized.outroExitTransition.name)
            .putString(KEY_OUTRO_TEXT_FX, sanitized.outroTextEffect.name)
            .putString(KEY_OUTRO_BG_STYLE, sanitized.outroBgStyle.name)
            .putString(KEY_OUTRO_ICON, sanitized.outroIcon.name)
            .putBoolean(KEY_OUTRO_BOLD, sanitized.outroBold)
            .putBoolean(KEY_OUTRO_ITALIC, sanitized.outroItalic)
            .putBoolean(KEY_OUTRO_CAPS, sanitized.outroUppercase)
            .putLong(KEY_OUTRO_TEXT_COLOR, sanitized.outroTextColorArgb)
            .putLong(KEY_OUTRO_BG_COLOR, sanitized.outroBgColorArgb)
            .putString(KEY_LOGO_SHAPE, sanitized.logoShape.name)
            .putBoolean(KEY_LOGO_GLOW, sanitized.logoGlowEnabled)
            .putBoolean(KEY_LOGO_BORDER, sanitized.logoBorderEnabled)
            .putFloat(KEY_LOGO_SCALE, sanitized.logoOverlayScale)
            .putLong(KEY_LOGO_FADE, sanitized.logoFadeMs)
            .putString(KEY_LOGO_ENT_PRESET, sanitized.logoEntrancePreset.name)
            .putFloat(KEY_LOGO_ENT_SCALE, sanitized.logoEntranceStartScale)
            .putFloat(KEY_LOGO_ENT_ROT, sanitized.logoEntranceStartRotationDeg)
            .putLong(KEY_LOGO_ENT_DUR, sanitized.logoEntranceDurationMs)
            .putString(KEY_LOGO_ENT_EASING, sanitized.logoEntranceEasing.name)
            .putString(KEY_OUTRO_LOGO_ENT_PRESET, sanitized.outroLogoEntrancePreset.name)
            .putFloat(KEY_OUTRO_LOGO_ENT_SCALE, sanitized.outroLogoEntranceStartScale)
            .putFloat(KEY_OUTRO_LOGO_ENT_ROT, sanitized.outroLogoEntranceStartRotationDeg)
            .putLong(KEY_OUTRO_LOGO_ENT_DUR, sanitized.outroLogoEntranceDurationMs)
            .putString(KEY_OUTRO_LOGO_ENT_EASING, sanitized.outroLogoEntranceEasing.name)
            .apply()
        _brandKit.value = sanitized
    }

    /**
     * Generates keyframed entrance scaling and rotation for an OverlayLayer so both
     * real-time Compose preview and Media3 Transformer export animate identically.
     */
    fun buildLogoEntranceKeyframes(
        targetScale: Float,
        targetOpacity: Float,
        offsetX: Float,
        offsetY: Float,
        preset: LogoEntrancePreset,
        startScaleMultiplier: Float,
        startRotationDeg: Float,
        durationMs: Long,
        easing: KeyframeEasing
    ): List<TransformKeyframe> {
        val s0 = startScaleMultiplier.coerceIn(0.10f, 2.50f)
        val r0 = startRotationDeg.coerceIn(-360f, 360f)
        if (preset == LogoEntrancePreset.NONE && abs(s0 - 1.0f) <= 0.01f && abs(r0) <= 0.5f) {
            return emptyList()
        }
        val safeTargetScale = targetScale.coerceIn(0.05f, 4.0f)
        val safeOpacity = targetOpacity.coerceIn(0.05f, 1.0f)
        val dur = durationMs.coerceIn(150L, 2_000L)
        return listOf(
            TransformKeyframe(
                timeOffsetMs = 0L,
                offsetX = offsetX,
                offsetY = offsetY,
                scale = (safeTargetScale * s0).coerceIn(0.05f, 4.0f),
                rotationDegrees = r0,
                opacity = 0f,
                easing = easing
            ),
            TransformKeyframe(
                timeOffsetMs = dur,
                offsetX = offsetX,
                offsetY = offsetY,
                scale = safeTargetScale,
                rotationDegrees = 0f,
                opacity = safeOpacity,
                easing = easing
            )
        )
    }
}

package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID
import kotlin.math.abs
import kotlin.math.pow

enum class AspectRatio(
    val label: String,
    val subtitle: String,
    val ratio: Float,
    val width4k: Int,
    val height4k: Int,
    val width1080: Int,
    val height1080: Int,
    val width720: Int,
    val height720: Int
) {
    PORTRAIT_9_16("9:16", "Reels & Shorts", 9f / 16f, 2160, 3840, 1080, 1920, 720, 1280),
    LANDSCAPE_16_9("16:9", "YouTube Cinema", 16f / 9f, 3840, 2160, 1920, 1080, 1280, 720),
    SQUARE_1_1("1:1", "Social Square", 1f, 2160, 2160, 1080, 1080, 720, 720);

    fun exportDimensions(resolution: ExportResolution): Pair<Int, Int> = when (resolution) {
        ExportResolution.HD_720P -> width720 to height720
        ExportResolution.FHD_1080P -> width1080 to height1080
        ExportResolution.UHD_4K -> width4k to height4k
    }

    companion object {
        fun fromNameOrDefault(name: String?): AspectRatio =
            entries.firstOrNull { it.name == name } ?: PORTRAIT_9_16
    }
}

enum class FilterPreset(
    val displayName: String,
    val swatchHex: Long,
    val requiredPackId: String? = null
) {
    // Built-in cinema looks
    ORIGINAL("Original", 0xFF334155),
    NOIR("Noir", 0xFF475569),
    TEAL_ORANGE("Teal & Amber", 0xFF0E7490),
    VINTAGE_WARM("Vintage", 0xFFB45309),
    KODAK_FADE("Film Fade", 0xFF92400E),
    CRISP_VIVID("Vivid", 0xFF2563EB),
    MIDNIGHT_COOL("Midnight", 0xFF1D4ED8),
    GOLDEN_HOUR("Golden", 0xFFD97706),
    MATTE_FILM("Matte", 0xFF6B7280),

    // Add-On Pack: 35mm Film Stock LUTs
    KODAK_VISION3("Vision3 500T", 0xFFC2410C, "pack_filter_film_stock"),
    FUJI_VELVIA("Fuji Velvia", 0xFF059669, "pack_filter_film_stock"),
    ANALOG_16MM("Analog 16mm", 0xFFA16207, "pack_filter_film_stock"),
    BLEACH_BYPASS("Bleach Bypass", 0xFF64748B, "pack_filter_film_stock"),
    SEPIA_NOIR("Sepia Noir", 0xFF78350F, "pack_filter_film_stock"),

    // Add-On Pack: Neon & Nightlife LUTs
    CYBERPUNK_NEON("Cyberpunk", 0xFF06B6D4, "pack_filter_neon_cyber"),
    TOKYO_NIGHT("Tokyo Night", 0xFF4338CA, "pack_filter_neon_cyber"),
    VAPORWAVE("Vaporwave", 0xFFC026D3, "pack_filter_neon_cyber"),
    ELECTRIC_TEAL("Electric Teal", 0xFF0D9488, "pack_filter_neon_cyber"),
    HYPER_MAGENTA("Hyper Magenta", 0xFFDB2777, "pack_filter_neon_cyber"),

    // Add-On Pack: Creator & Travel Looks
    NORDIC_MATTE("Nordic Matte", 0xFF475569, "pack_filter_travel_creator"),
    BOLLYWOOD_GOLD("Bollywood Gold", 0xFFEAB308, "pack_filter_travel_creator"),
    DESERT_CINEMA("Desert Cinema", 0xFFEA580C, "pack_filter_travel_creator"),
    EMERALD_FOREST("Emerald Forest", 0xFF047857, "pack_filter_travel_creator"),
    PASTEL_DREAM("Pastel Dream", 0xFFF472B6, "pack_filter_travel_creator"),

    // Expanded Built-In Film Stocks (4)
    PORTRA_400("Portra 400", 0xFFE2B184),
    CINESTILL_800T("CineStill 800T", 0xFF0E7490),
    ILFORD_HP5("Ilford HP5", 0xFF94A3B8),
    AGFA_VISTA("Agfa Vista", 0xFFEA580C),

    // Expanded Built-In Travel & Landscapes (4)
    COASTAL_BREEZE("Coastal Breeze", 0xFF0284C7),
    ALPINE_CRISP("Alpine Crisp", 0xFF60A5FA),
    AUTUMN_AMBER("Autumn Amber", 0xFFC2410C),
    TROPICAL_LUSH("Tropical Lush", 0xFF16A34A),

    // Expanded Built-In Moody & Cinema (4)
    SILVER_GELATIN("Silver Gelatin", 0xFF52525B),
    SHADOW_INDIGO("Shadow Indigo", 0xFF312E81),
    CRIMSON_DUSK("Crimson Dusk", 0xFF9F1239),
    AMBER_NOIR("Amber Noir", 0xFF78350F),

    // Expanded Built-In Wedding & Skin-Safe (3)
    WEDDING_AIRY("Wedding Airy", 0xFFFDE68A),
    SOFT_IVORY("Soft Ivory", 0xFFF5E6D3),
    SKIN_WARMTH("Skin Warmth", 0xFFE8A87C),

    // Expanded Built-In Retro & Stylised (3)
    SUPER_8_WARM("Super 8", 0xFFB45309),
    POLAROID_600("Polaroid 600", 0xFFCA8A04),
    FADED_CYANOTYPE("Cyanotype", 0xFF155E75)
}

enum class TransitionCategory(val label: String) {
    ALL("All"),
    FADE("Fade"),
    WIPE("Wipe"),
    SLIDE("Slide"),
    ZOOM("Zoom"),
    SPIN_3D("3D & Spin"),
    FX("Cinema FX"),
    GLITCH("Glitch"),
    SHAPE("Shapes")
}

enum class TransitionType(
    val displayName: String,
    val category: TransitionCategory,
    val requiredPackId: String? = null
) {
    // Fade & Dissolve (8)
    NONE("Cut", TransitionCategory.FADE),
    CROSSFADE("Cross Dissolve", TransitionCategory.FADE),
    DIP_TO_BLACK("Dip Black", TransitionCategory.FADE),
    DIP_TO_WHITE("Dip White", TransitionCategory.FADE),
    CROSS_DISSOLVE_WARM("Warm Dissolve", TransitionCategory.FADE),
    DIP_TO_GOLD("Dip Gold", TransitionCategory.FADE),
    LUMA_FADE("Luma Fade", TransitionCategory.FADE, "pack_trans_cinema_light"),
    FLASH_STROBE("Flash Strobe", TransitionCategory.FADE, "pack_trans_cinema_light"),

    // Wipe (10)
    WIPE_RIGHT("Wipe Right", TransitionCategory.WIPE),
    WIPE_LEFT("Wipe Left", TransitionCategory.WIPE),
    WIPE_UP("Wipe Up", TransitionCategory.WIPE),
    WIPE_DOWN("Wipe Down", TransitionCategory.WIPE),
    WIPE_DIAGONAL_TL("Diag Wipe TL", TransitionCategory.WIPE),
    WIPE_DIAGONAL_BR("Diag Wipe BR", TransitionCategory.WIPE),
    BARN_DOOR_OPEN("Barn Open", TransitionCategory.WIPE),
    BARN_DOOR_CLOSE("Barn Close", TransitionCategory.WIPE),
    SPLIT_VERTICAL("Split Vert", TransitionCategory.WIPE),
    SPLIT_HORIZONTAL("Split Horiz", TransitionCategory.WIPE),

    // Slide & Push (8)
    SLIDE_LEFT("Slide Left", TransitionCategory.SLIDE),
    SLIDE_RIGHT("Slide Right", TransitionCategory.SLIDE),
    SLIDE_UP("Slide Up", TransitionCategory.SLIDE),
    SLIDE_DOWN("Slide Down", TransitionCategory.SLIDE),
    PUSH_LEFT("Push Left", TransitionCategory.SLIDE),
    PUSH_RIGHT("Push Right", TransitionCategory.SLIDE),
    PUSH_UP("Push Up", TransitionCategory.SLIDE),
    PUSH_DOWN("Push Down", TransitionCategory.SLIDE),

    // Zoom (5)
    ZOOM_IN("Zoom In", TransitionCategory.ZOOM),
    ZOOM_OUT("Zoom Out", TransitionCategory.ZOOM),
    ZOOM_PUNCH("Zoom Punch", TransitionCategory.ZOOM),
    ZOOM_ROTATE_IN("Zoom Twist In", TransitionCategory.ZOOM),
    ZOOM_ROTATE_OUT("Zoom Twist Out", TransitionCategory.ZOOM),

    // 3D & Spin (6 - Add-On Pack)
    WHIRL_SPIN_CW("Spin CW", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),
    WHIRL_SPIN_CCW("Spin CCW", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),
    FLIP_HORIZONTAL("Flip Horiz", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),
    FLIP_VERTICAL("Flip Vert", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),
    CUBE_ROTATE("3D Cube", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),
    PAGE_CURL("Page Curl", TransitionCategory.SPIN_3D, "pack_trans_3d_spin"),

    // Cinema FX & Light (8)
    DIRECTIONAL_BLUR("Dir. Blur", TransitionCategory.FX),
    WHIP_PAN("Whip Pan", TransitionCategory.FX),
    WHIP_PAN_UP("Whip Up", TransitionCategory.FX, "pack_trans_cinema_light"),
    FILM_BURN("Film Burn", TransitionCategory.FX),
    LIGHT_LEAK("Light Leak", TransitionCategory.FX),
    PRISM_FLARE("Prism Flare", TransitionCategory.FX, "pack_trans_cinema_light"),
    ANAMORPHIC_STREAK("Anamorphic", TransitionCategory.FX, "pack_trans_cinema_light"),
    CROSS_BLUR("Cross Blur", TransitionCategory.FX, "pack_trans_cinema_light"),

    // Glitch & Cyber (5)
    GLITCH("Glitch RGB", TransitionCategory.GLITCH),
    VHS_STATIC("VHS Static", TransitionCategory.GLITCH, "pack_trans_glitch_shape"),
    RGB_SPLIT("RGB Split", TransitionCategory.GLITCH, "pack_trans_glitch_shape"),
    PIXEL_MELT("Pixel Melt", TransitionCategory.GLITCH, "pack_trans_glitch_shape"),
    CYBER_SCANLINE("Scanline", TransitionCategory.GLITCH, "pack_trans_glitch_shape"),

    // Shape & Iris Wipes (4)
    IRIS_CIRCLE("Iris Circle", TransitionCategory.SHAPE),
    DIAMOND_WIPE("Diamond Wipe", TransitionCategory.SHAPE, "pack_trans_glitch_shape"),
    HEART_WIPE("Heart Wipe", TransitionCategory.SHAPE, "pack_trans_glitch_shape"),
    STARBURST_WIPE("Starburst", TransitionCategory.SHAPE, "pack_trans_glitch_shape")
}

enum class SafeZoneOverlay(val label: String) {
    NONE("Off"),
    TIKTOK("TikTok"),
    REELS("Reels"),
    SHORTS("Shorts"),
    YOUTUBE("YouTube")
}

enum class CanvasBackdropMode(val displayName: String) {
    SOLID_OBSIDIAN("Obsidian"),
    BLURRED_VIDEO("Blur Fill"),
    GRADIENT("Gradient")
}

enum class CanvasGradientPreset(
    val displayName: String,
    val startArgb: Long,
    val endArgb: Long
) {
    MIDNIGHT_EMBER("Midnight Ember", 0xFF1F122B, 0xFF0A0C10),
    STUDIO_TEAL("Studio Teal", 0xFF0B3B49, 0xFF09131B),
    SUNSET_GOLD("Sunset Gold", 0xFF5A2A0C, 0xFF160B18),
    VELVET_DUSK("Velvet Dusk", 0xFF2B133D, 0xFF0F172A),
    POLAR_ICE("Polar Ice", 0xFF112A46, 0xFF0A141F),
    CARBON_MESH("Carbon", 0xFF262B36, 0xFF0C0E12),
    CYBER_AURORA("Cyber Aurora", 0xFF0F766E, 0xFF1E1B4B),
    NEON_HORIZON("Neon Horizon", 0xFF9D174D, 0xFF0F172A),
    FOREST_MIST("Forest Mist", 0xFF064E3B, 0xFF0A1210),
    ROYAL_INDIGO("Royal Indigo", 0xFF312E81, 0xFF090D16),
    TERRACOTTA_WARM("Terracotta", 0xFF7C2D12, 0xFF1C100C),
    CHAMPAGNE_DUSK("Champagne", 0xFF78350F, 0xFF27272A),
    DEEP_OCEAN("Deep Ocean", 0xFF0C4A6E, 0xFF020617),
    PLUM_VELVET("Plum Velvet", 0xFF581C87, 0xFF180A20),
    OBSIDIAN_AMBER("Studio Amber", 0xFF451A03, 0xFF0A0A0C),
    SLATE_FROST("Slate Frost", 0xFF334155, 0xFF0F172A)
}

@JsonClass(generateAdapter = true)
data class CanvasBackdrop(
    val mode: CanvasBackdropMode = CanvasBackdropMode.SOLID_OBSIDIAN,
    val gradientPreset: CanvasGradientPreset = CanvasGradientPreset.MIDNIGHT_EMBER,
    val blurStrength: Float = 0.7f
)

enum class CutoutBackgroundMode(val displayName: String) {
    TRANSPARENT("Transparent"),
    SOLID_COLOR("Solid Color"),
    GAUSSIAN_BLUR("Gaussian Blur"),
    CUSTOM_IMAGE("Custom Image")
}

@JsonClass(generateAdapter = true)
data class AiCutoutSettings(
    val enabled: Boolean = false,
    val threshold: Float = 0.50f,         // 0.10 .. 0.90 mask confidence cutoff
    val featherPx: Float = 4f,            // 0 .. 15 px soft edge feather
    val backgroundMode: CutoutBackgroundMode = CutoutBackgroundMode.TRANSPARENT,
    val solidColorArgb: Long = 0xFF0A0C10,
    val customBackgroundUri: String? = null
)

enum class MaskShape(val displayName: String) {
    NONE("None"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle / Ellipse"),
    LINEAR_SPLIT("Linear Split"),
    FREEHAND_PEN("Pen (Bezier)")
}

@JsonClass(generateAdapter = true)
data class MaskPoint(
    val x: Float, // Normalized 0f .. 1f inside preview stage
    val y: Float  // Normalized 0f .. 1f inside preview stage
)

@JsonClass(generateAdapter = true)
data class MaskKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.56f,
    val height: Float = 0.56f,
    val rotationDegrees: Float = 0f
)

@JsonClass(generateAdapter = true)
data class MaskSettings(
    val shape: MaskShape = MaskShape.NONE,
    val centerX: Float = 0.5f,         // 0f .. 1f
    val centerY: Float = 0.5f,         // 0f .. 1f
    val width: Float = 0.56f,          // 0.05f .. 1.5f
    val height: Float = 0.56f,         // 0.05f .. 1.5f
    val rotationDegrees: Float = 0f,   // -180f .. 180f
    val cornerRadius: Float = 0.08f,   // 0f .. 0.5f for Rectangle
    val invert: Boolean = false,
    val featherPx: Float = 4f,         // 0f .. 50f
    val opacity: Float = 1f,           // 0f .. 1f
    val expansion: Float = 0f,         // -0.25f .. 0.25f
    val penPoints: List<MaskPoint> = emptyList(),
    val penClosed: Boolean = false,
    val keyframes: List<MaskKeyframe> = emptyList()
) {
    val isActive: Boolean
        get() = shape != MaskShape.NONE && (shape != MaskShape.FREEHAND_PEN || penPoints.size >= 3)
}

@JsonClass(generateAdapter = true)
data class TrackedPositionKeyframe(
    val timeMs: Long,
    val normX: Float, // Normalized -0.5 .. 0.5 relative to stage center
    val normY: Float  // Normalized -0.5 .. 0.5 relative to stage center
)

@JsonClass(generateAdapter = true)
data class MotionTrackData(
    val enabled: Boolean = false,
    val targetAnchorX: Float = 0.5f,   // 0f .. 1f initial reticle X on stage
    val targetAnchorY: Float = 0.5f,   // 0f .. 1f initial reticle Y on stage
    val offsetX: Float = 0f,           // Fine-tune offset -0.5 .. 0.5
    val offsetY: Float = 0f,           // Fine-tune offset -0.5 .. 0.5
    val keyframes: List<TrackedPositionKeyframe> = emptyList()
) {
    val hasTrack: Boolean
        get() = enabled && keyframes.isNotEmpty()
}

enum class CaptionAnimationPreset(val displayName: String, val subtitle: String) {
    NONE("None", "Clean static"),
    POP_IN("Pop-In", "Elastic punch"),
    ACTIVE_WORD_HIGHLIGHT("Word Pop", "Active word highlight"),
    SLIDE_UP("Slide Up", "Smooth rise"),
    WORD_GLOW("Word Glow", "Bright accent glow"),
    KARAOKE_FILL("Karaoke Fill", "Progressive word sweep"),
    BOX_POP("Box Pop", "Snappy boxed word"),
    TYPE_REVEAL("Type Reveal", "Typewriter cadence"),
    SLIDE_RISE("Slide Rise", "Float-in line"),
    SHAKE_HYPE("Shake Hype", "Energetic punch"),
    SOFT_FADE("Soft Fade", "Gentle cinema fade"),
    CINEMA_SUB("Cinema Sub", "Classic subtle fade")
}

enum class SubtitleTransitionType(val displayName: String, val badge: String) {
    NONE("None", "Instant"),
    FADE("Fade", "Alpha dissolve"),
    SLIDE_UP("Slide Up", "Rise in"),
    SLIDE_DOWN("Slide Down", "Drop in"),
    SLIDE_LEFT("Slide Left", "Push left"),
    SLIDE_RIGHT("Slide Right", "Push right"),
    POP("Pop", "Elastic snap"),
    ZOOM_IN("Zoom In", "Scale punch"),
    ZOOM_OUT("Zoom Out", "Pull back"),
    BOUNCE("Bounce", "Spring hop"),
    FLIP_3D("3D Flip", "Vertical tilt"),
    ROTATE_SPIN("Spin", "Twist entry"),
    TYPEWRITER("Typewriter", "Char reveal"),
    GLITCH_RGB("Glitch RGB", "Chroma jitter"),
    WAVE_RISE("Wave Rise", "Float swell"),
    BLUR_FOCUS("Blur Focus", "Rack focus")
}

@JsonClass(generateAdapter = true)
data class SubtitleKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val normalizedTime: Float = 0.5f,  // 0f..1f across caption duration
    val offsetX: Float = 0f,           // -0.5..0.5 delta from base offsetX
    val offsetY: Float = 0f,           // -0.5..0.5 delta from base offsetY
    val scale: Float = 1f,             // 0.25..3.0 multiplier
    val rotationDegrees: Float = 0f,   // -180..180
    val opacity: Float = 1f,           // 0..1
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT
)

const val CAPTION_FONT_SIZE_MIN_SP = 6f
const val CAPTION_FONT_SIZE_MAX_SP = 120f
const val CAPTION_FONT_SIZE_DEFAULT_SP = 14f

@JsonClass(generateAdapter = true)
data class CaptionClip(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startTimeMs: Long,
    val endTimeMs: Long,
    val offsetX: Float = 0f,           // -0.45 .. 0.45 from center
    val offsetY: Float = 0.30f,        // Default lower-third subtitle zone
    val fontId: String = "bundled_montserrat",
    val fontSizeSp: Float = CAPTION_FONT_SIZE_DEFAULT_SP,
    val textColorArgb: Long = 0xFFFFFFFF,
    val highlightColorArgb: Long = 0xFFFACC15, // Vibrant yellow active word pop
    val strokeColorArgb: Long = 0xFF000000,
    val strokeWidthDp: Float = 2.5f,
    val hasBackgroundPill: Boolean = true,
    val backgroundPillArgb: Long = 0xCC0A0C10,
    val animationPreset: CaptionAnimationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT,
    val motionTrack: MotionTrackData = MotionTrackData(),
    val secondaryText: String = "",
    val showDualLanguage: Boolean = false,
    val entranceAnimation: SubtitleTransitionType = SubtitleTransitionType.FADE,
    val exitAnimation: SubtitleTransitionType = SubtitleTransitionType.FADE,
    val entranceDurationMs: Long = 320L,
    val exitDurationMs: Long = 260L,
    val animationEasing: KeyframeEasing = KeyframeEasing.EASE_OUT,
    val keyframes: List<SubtitleKeyframe> = emptyList()
) {
    val durationMs: Long
        get() = (endTimeMs - startTimeMs).coerceAtLeast(250L)
}

enum class MainMediaType {
    VIDEO,
    IMAGE
}

enum class OverlayType {
    IMAGE,
    TEXT,
    VIDEO
}

enum class ChromaKeyColor(
    val displayName: String,
    val swatchHex: Long,
    val keyR: Float,
    val keyG: Float,
    val keyB: Float
) {
    GREEN("Green Screen", 0xFF00D26A, 0.0f, 0.85f, 0.25f),
    BLUE("Blue Screen", 0xFF1D6BFF, 0.05f, 0.28f, 0.96f),
    CYAN("Cyan Screen", 0xFF00D4FF, 0.0f, 0.83f, 1.0f),
    MAGENTA("Magenta", 0xFFE60099, 0.90f, 0.0f, 0.60f)
}

enum class OverlayBlendMode(val displayName: String) {
    NORMAL("Normal"),
    SCREEN("Screen"),
    MULTIPLY("Multiply"),
    OVERLAY("Overlay"),
    ADD("Add"),
    SOFT_LIGHT("Soft Light"),
    DIFFERENCE("Difference")
}

@JsonClass(generateAdapter = true)
data class ChromaKeySettings(
    val enabled: Boolean = false,
    val keyColor: ChromaKeyColor = ChromaKeyColor.GREEN,
    val customColorArgb: Long? = null,    // Optional eyedropper-sampled ARGB color overriding keyColor
    val similarity: Float = 0.36f,        // 0.05 .. 0.85 chroma radius threshold
    val smoothness: Float = 0.14f,        // 0.01 .. 0.40 edge feather width
    val spillSuppression: Float = 0.50f   // 0.00 .. 1.00 color-spill removal strength
) {
    val effectiveSwatchHex: Long
        get() = customColorArgb ?: keyColor.swatchHex

    fun effectiveKeyRgb(): Triple<Float, Float, Float> {
        val custom = customColorArgb
        return if (custom != null) {
            val r = ((custom shr 16) and 0xFFL).toFloat() / 255f
            val g = ((custom shr 8) and 0xFFL).toFloat() / 255f
            val b = (custom and 0xFFL).toFloat() / 255f
            Triple(r, g, b)
        } else {
            Triple(keyColor.keyR, keyColor.keyG, keyColor.keyB)
        }
    }
}

enum class TextMotionPreset(
    val displayName: String,
    val subtitle: String,
    val defaultDurationMs: Long
) {
    NONE("Static", "No motion", 0L),
    TYPEWRITER("Typewriter", "Letter reveal", 1400L),
    FADE_IN("Fade In", "Soft dissolve", 850L),
    SLIDE_UP("Slide Up", "Cinema rise", 750L),
    SLIDE_LEFT("Slide In", "Lateral glide", 750L),
    POP_SPRING("Bounce Pop", "Spring scale", 800L),
    TRACKING_EXPAND("Cinema Spread", "Wide tracking", 1100L),
    KINETIC_PULSE("Kinetic Pulse", "Snap & swing", 900L),
    GLITCH_REVEAL("Glitch Reveal", "Digital jitter", 850L),
    WAVE_FLOAT("Wave Float", "Gentle drift", 1200L),
    BOUNCE_DROP("Bounce Drop", "Gravity hop", 900L),
    BLUR_FOCUS("Focus Reveal", "Soft settle", 950L),
    FLIP_3D("3D Flip", "Dynamic twist", 800L),
    CINEMATIC_ZOOM("Cinema Zoom", "Hero scale-out", 1300L),
    STAMP_SLAM("Stamp Slam", "Impact punch", 550L),
    NEON_FLICKER("Neon Flicker", "Electric pulse", 950L),
    WHIP_IN("Whip In", "Fast sweep", 600L),
    SPLIT_MASK("Split Reveal", "Center unfold", 850L),
    RUBBER_BAND("Rubber Band", "Elastic stretch snap", 750L),
    ROTATE_DROP("Spin Drop", "Swinging drop-in", 850L),
    SWING_HINGE("Hinge Swing", "Pendulum settle", 950L),
    ELASTIC_SLIDE_RIGHT("Elastic Slide R", "Right overshoot", 800L),
    ZOOM_OUT_SLAM("Hero Drop", "Massive pull-back", 650L),
    SHUTTER_WIPE("Shutter Wipe", "Tight tracking snap", 700L),
    HEARTBEAT_POP("Heartbeat", "Double rhythmic thump", 950L),
    TILT_STOMP("Tilt Stomp", "Angled impact slam", 650L),
    RIPPLE_CASCADE("Cascade Wave", "Floating letter wave", 1100L),
    FLASH_REVEAL("Flash Pop", "Strobe impact cut", 550L),
    CURTAIN_SPREAD("Curtain Spread", "Symmetrical reveal", 900L),
    SPIRAL_IN("Spiral Entry", "Twirl zoom settle", 900L)
}

@JsonClass(generateAdapter = true)
data class ColorWheelOffset(
    val x: Float = 0f,     // -1f .. 1f horizontal color wheel vector (red-cyan / amber-blue axis)
    val y: Float = 0f,     // -1f .. 1f vertical color wheel vector (green-magenta axis)
    val luma: Float = 0f   // -0.5f .. 0.5f master wheel luminance ring offset
) {
    val isNeutral: Boolean
        get() = abs(x) < 0.005f && abs(y) < 0.005f && abs(luma) < 0.005f
}

@JsonClass(generateAdapter = true)
data class HslBandAdjustment(
    val hueShift: Float = 0f,      // -1f..1f
    val saturation: Float = 0f,    // -1f..1f
    val luminance: Float = 0f      // -1f..1f
) {
    val isNeutral: Boolean
        get() = abs(hueShift) < 0.005f && abs(saturation) < 0.005f && abs(luminance) < 0.005f
}

@JsonClass(generateAdapter = true)
data class ColorAdjustments(
    val brightness: Float = 0f,   // -0.5f .. 0.5f (Exposure / Brightness)
    val contrast: Float = 1f,     // 0.5f .. 1.8f
    val saturation: Float = 1f,   // 0f .. 2.0f
    val temperature: Float = 0f,  // -1.0f (Cool) .. 1.0f (Warm)
    val tint: Float = 0f,         // -1.0f (Green) .. 1.0f (Magenta)
    val highlights: Float = 0f,   // -1.0f .. 1.0f
    val shadows: Float = 0f,      // -1.0f .. 1.0f
    val lift: ColorWheelOffset = ColorWheelOffset(),
    val gamma: ColorWheelOffset = ColorWheelOffset(),
    val gain: ColorWheelOffset = ColorWheelOffset(),
    val curvePoints: List<Float> = DEFAULT_CURVE_POINTS, // 5 control points at x = 0, .25, .5, .75, 1.0
    val cubeLutPath: String? = null,
    val cubeLutName: String? = null,
    val cubeLutIntensity: Float = 1f,
    val filmGrain: Float = 0f,    // 0f .. 1f procedural analog grain
    val halation: Float = 0f,     // 0f .. 1f warm film highlight bloom
    // Pro Color Expansion: HSL Secondary (8 bands: Red, Orange, Yellow, Green, Cyan, Blue, Purple, Magenta)
    val hslBands: List<HslBandAdjustment> = DEFAULT_HSL_BANDS,
    // Split Toning
    val splitShadowHue: Float = 210f,      // 0..360 deg (default cinema teal)
    val splitShadowAmount: Float = 0f,     // 0..1
    val splitHighlightHue: Float = 38f,    // 0..360 deg (default warm gold)
    val splitHighlightAmount: Float = 0f,  // 0..1
    val splitBalance: Float = 0f,          // -1..1
    // Pro Optics
    val vibrance: Float = 0f,              // -1..1
    val clarity: Float = 0f,               // -1..1
    val dehaze: Float = 0f,                // -1..1
    val vignetteStrength: Float = 0f,      // 0..1
    val vignetteFeather: Float = 0.5f      // 0.1..1
) {
    val normalizedCurvePoints: List<Float>
        get() = if (curvePoints.size == 5) curvePoints.map { it.coerceIn(0f, 1f) } else DEFAULT_CURVE_POINTS

    val normalizedHslBands: List<HslBandAdjustment>
        get() = if (hslBands.size == 8) hslBands else DEFAULT_HSL_BANDS

    val hasNonLinearCurve: Boolean
        get() = normalizedCurvePoints.indices.any { i ->
            abs(normalizedCurvePoints[i] - DEFAULT_CURVE_POINTS[i]) > 0.01f
        }

    val hasProExpansionGrade: Boolean
        get() = normalizedHslBands.any { !it.isNeutral } ||
            splitShadowAmount > 0.005f ||
            splitHighlightAmount > 0.005f ||
            abs(vibrance) > 0.005f ||
            abs(clarity) > 0.005f ||
            abs(dehaze) > 0.005f ||
            vignetteStrength > 0.005f

    val hasAdvancedGrade: Boolean
        get() = !lift.isNeutral ||
            !gamma.isNeutral ||
            !gain.isNeutral ||
            abs(highlights) > 0.005f ||
            abs(shadows) > 0.005f ||
            abs(tint) > 0.005f ||
            hasNonLinearCurve ||
            !cubeLutPath.isNullOrBlank() ||
            filmGrain > 0.005f ||
            halation > 0.005f ||
            hasProExpansionGrade

    val isDefault: Boolean
        get() = abs(brightness) < 0.005f &&
            abs(contrast - 1f) < 0.005f &&
            abs(saturation - 1f) < 0.005f &&
            abs(temperature) < 0.005f &&
            !hasAdvancedGrade

    companion object {
        val DEFAULT_CURVE_POINTS: List<Float> = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val DEFAULT_HSL_BANDS: List<HslBandAdjustment> = List(8) { HslBandAdjustment() }
        val HSL_BAND_LABELS: List<String> = listOf("Red", "Orange", "Yellow", "Green", "Cyan", "Blue", "Purple", "Magenta")
        val HSL_BAND_COLORS: List<Long> = listOf(
            0xFFEF4444L, 0xFFF97316L, 0xFFEAB308L, 0xFF22C55EL,
            0xFF06B6D4L, 0xFF3B82F6L, 0xFFA855F7L, 0xFFEC4899L
        )
    }
}

enum class TransitionEasing(val displayName: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In/Out"),
    BEZIER("Smooth Bezier"),
    OVERSHOOT("Overshoot"),
    BOUNCE("Bounce");

    fun evaluate(rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> t
            EASE_IN -> t * t * t
            EASE_OUT -> {
                val inv = 1f - t
                1f - inv * inv * inv
            }
            EASE_IN_OUT -> t * t * (3f - 2f * t)
            BEZIER -> t * t * t * (t * (t * 6f - 15f) + 10f)
            OVERSHOOT -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                val u = t - 1f
                1f + c3 * u * u * u + c1 * u * u
            }
            BOUNCE -> {
                val n1 = 7.5625f
                val d1 = 2.75f
                when {
                    t < 1f / d1 -> n1 * t * t
                    t < 2f / d1 -> {
                        val u = t - 1.5f / d1
                        n1 * u * u + 0.75f
                    }
                    t < 2.5f / d1 -> {
                        val u = t - 2.25f / d1
                        n1 * u * u + 0.9375f
                    }
                    else -> {
                        val u = t - 2.625f / d1
                        n1 * u * u + 0.984375f
                    }
                }
            }
        }
    }
}

@JsonClass(generateAdapter = true)
data class TransitionSpec(
    val type: TransitionType = TransitionType.NONE,
    val durationMs: Long = 600L,
    val easing: TransitionEasing = TransitionEasing.EASE_IN_OUT
)

/**
 * Safely clamps a requested transition duration so neither adjacent clip collapses
 * or allows overlapping incoming/outgoing transitions to collide.
 */
fun clampTransitionDurationMs(requestedMs: Long, clipAMs: Long, clipBMs: Long): Long {
    val shortest = minOf(clipAMs, clipBMs).coerceAtLeast(0L)
    if (shortest < 220L || requestedMs <= 0L) return 0L
    val maxSafe = ((shortest * 0.45).toLong()).coerceAtLeast(100L)
    return requestedMs.coerceIn(100L, maxSafe)
}

/**
 * Resolved transition for a cut seam between consecutive clips or Clip 0 opening.
 */
data class ResolvedTransitionSpec(
    val spec: TransitionSpec,
    val clampedDurationMs: Long,
    val fromIncomingOverride: Boolean = false
)

/**
 * Resolves the active transition between [prevClip] and [nextClip].
 * A non-NONE [MainClip.incomingTransition] on [nextClip] takes precedence over
 * [prevClip.transitionToNext].
 */
fun resolveSeamTransition(prevClip: MainClip, nextClip: MainClip): ResolvedTransitionSpec? {
    val incoming = nextClip.incomingTransition
    if (incoming.type != TransitionType.NONE && incoming.durationMs > 0L) {
        val dur = clampTransitionDurationMs(incoming.durationMs, prevClip.durationMs, nextClip.durationMs)
        if (dur > 0L) {
            return ResolvedTransitionSpec(
                spec = incoming.copy(durationMs = dur),
                clampedDurationMs = dur,
                fromIncomingOverride = true
            )
        }
    }
    val outgoing = prevClip.transitionToNext
    if (outgoing.type != TransitionType.NONE && outgoing.durationMs > 0L) {
        val dur = clampTransitionDurationMs(outgoing.durationMs, prevClip.durationMs, nextClip.durationMs)
        if (dur > 0L) {
            return ResolvedTransitionSpec(
                spec = outgoing.copy(durationMs = dur),
                clampedDurationMs = dur,
                fromIncomingOverride = false
            )
        }
    }
    return null
}

/**
 * Resolves an opening incoming transition on the very first clip (Clip 0).
 */
fun resolveOpeningTransition(firstClip: MainClip): ResolvedTransitionSpec? {
    val incoming = firstClip.incomingTransition
    if (incoming.type == TransitionType.NONE || incoming.durationMs <= 0L) return null
    val dur = clampTransitionDurationMs(incoming.durationMs, firstClip.durationMs, firstClip.durationMs)
    if (dur <= 0L) return null
    return ResolvedTransitionSpec(
        spec = incoming.copy(durationMs = dur),
        clampedDurationMs = dur,
        fromIncomingOverride = true
    )
}

enum class VoiceEffectPreset(
    val displayName: String,
    val pitchFactor: Float,
    val subtitle: String
) {
    NONE("Normal", 1.0f, "Natural voice"),
    CHIPMUNK("Chipmunk", 1.55f, "High & bright"),
    DEEP_BASS("Deep Bass", 0.72f, "Rich baritone"),
    ROBOT("Robot", 1.0f, "Metallic ring-mod"),
    RADIO("Radio", 1.0f, "Walkie-talkie"),
    ECHO_HALL("Echo Hall", 1.0f, "Studio hall delay"),
    MONSTER("Monster", 0.58f, "Ultra-deep growl"),
    STUDIO_CLARITY("Broadcast", 1.02f, "Warm studio mic"),
    PODCAST_WARM("Podcast Warm", 0.98f, "Rich close-mic"),
    DE_MUDDY("De-Muddy", 1.0f, "Crisp vocal cut"),
    TELEPHONE("Telephone", 1.0f, "Vintage landline"),
    MEGAPHONE("Megaphone", 1.0f, "Stadium bullhorn"),
    STADIUM_ECHO("Stadium", 1.0f, "Wide arena slap"),
    UNDERWATER("Underwater", 0.92f, "Muffled submerge"),
    CRISP_ASMR("Crisp ASMR", 1.0f, "Airy bright voice"),
    LOFI_TAPE("Lo-Fi Tape", 0.96f, "Warm vinyl dust")
}

enum class FxType(val displayName: String, val badge: String) {
    MAGNIFIER("Magnifier", "Zoom Lens"),
    MOSAIC("Mosaic", "Pixelate"),
    BLUR("Blur", "Gaussian"),
    GLOW_BLOOM("Glow Bloom", "Dream Halo"),
    CHROMATIC_ABERRATION("RGB Split", "Chroma Fringe"),
    GLITCH_VHS("Glitch VHS", "Scan & Tear"),
    LIGHT_LEAK("Light Leak", "Warm Flare"),
    VIGNETTE_FOCUS("Vignette", "Focus Rim"),
    LENS_DISTORTION("Fisheye", "Optic Warp"),
    CAMERA_SHAKE("Cam Shake", "Handheld"),
    KALEIDOSCOPE("Kaleido", "Mirror Prism"),
    DUOTONE_HALFTONE("Duotone", "Ink Print"),
    FILM_BURN("Film Burn", "Amber Flash"),
    HALATION("Halation", "Red Edge Glow"),
    CRT_SCANLINES("CRT Lines", "Retro Monitor"),
    NIGHT_VISION("Night Vis", "Green Scope"),
    THERMAL("Thermal", "Heat Map"),
    RADIAL_BLUR("Zoom Blur", "Action Spin"),
    PRISM_SPLIT("Prism", "Glass Refract"),
    SHARPEN_CRISP("Sharpen", "Detail Pop"),
    SEPIA_NOIR_FX("Silver Ink", "Archival Tone"),
    BLUEPRINT("Blueprint", "Cyan Edge"),
    NEGATIVE("Negative", "Film Invert"),
    STARLIGHT("Starlight", "Soft Sparkle")
}

enum class FxShape(val displayName: String) {
    CIRCLE("Circle"),
    ROUNDED_RECT("Rectangle")
}

@JsonClass(generateAdapter = true)
data class FxLayer(
    val id: String = UUID.randomUUID().toString(),
    val type: FxType = FxType.BLUR,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 4000L,
    val fullFrame: Boolean = false,
    val shape: FxShape = FxShape.CIRCLE,
    val centerX: Float = 0.5f,          // Normalized 0.05..0.95
    val centerY: Float = 0.5f,          // Normalized 0.05..0.95
    val width: Float = 0.38f,           // Normalized 0.12..0.95
    val height: Float = 0.38f,          // Normalized 0.12..0.95
    val intensity: Float = 0.55f,       // 0.05..1.0 (blur strength or mosaic block size)
    val magnification: Float = 2.0f,    // 1.2..4.0 (used by MAGNIFIER)
    val feather: Float = 0.06f,         // 0.0..0.30 soft edge blend
    val opacity: Float = 1f,            // 0.1..1.0
    val showBorderRing: Boolean = true, // Crisp lens rim on MAGNIFIER
    val blendMode: OverlayBlendMode = OverlayBlendMode.NORMAL,
    val invertMask: Boolean = false,
    val accentColorArgb: Long = 0xFFF59E0B,
    val animationSpeed: Float = 1.0f    // 0.25..3.0 for animated FX like Glitch / Shake / Light Leak
) {
    val endTimeMs: Long
        get() = startTimeMs + durationMs.coerceAtLeast(300L)
}

@JsonClass(generateAdapter = true)
data class CropRect(
    val left: Float = 0f,               // 0f..0.45f
    val top: Float = 0f,                // 0f..0.45f
    val right: Float = 0f,              // 0f..0.45f
    val bottom: Float = 0f,             // 0f..0.45f
    val aspectPreset: String = "Free"
) {
    val isActive: Boolean
        get() = left > 0.002f || top > 0.002f || right > 0.002f || bottom > 0.002f

    val visibleWidthFraction: Float
        get() = (1f - left.coerceIn(0f, 0.45f) - right.coerceIn(0f, 0.45f)).coerceAtLeast(0.1f)

    val visibleHeightFraction: Float
        get() = (1f - top.coerceIn(0f, 0.45f) - bottom.coerceIn(0f, 0.45f)).coerceAtLeast(0.1f)

    fun sanitized(): CropRect {
        val l = left.coerceIn(0f, 0.45f)
        val r = right.coerceIn(0f, (0.90f - l).coerceAtLeast(0f))
        val t = top.coerceIn(0f, 0.45f)
        val b = bottom.coerceIn(0f, (0.90f - t).coerceAtLeast(0f))
        return copy(left = l, top = t, right = r, bottom = b)
    }
}

@JsonClass(generateAdapter = true)
data class PanZoomSpec(
    val enabled: Boolean = false,
    val startScale: Float = 1f,         // 0.5..3.5
    val startOffsetX: Float = 0f,       // -0.6..0.6
    val startOffsetY: Float = 0f,       // -0.6..0.6
    val endScale: Float = 1.25f,        // 0.5..3.5
    val endOffsetX: Float = 0f,         // -0.6..0.6
    val endOffsetY: Float = 0f,         // -0.6..0.6
    val linked: Boolean = false         // When true, start and end framing stay locked together
)

enum class AudioExtensionPreset(
    val displayName: String,
    val subtitle: String,
    val requiredPackId: String? = null
) {
    // Built-in audio extensions
    NONE("Off", "Clean direct signal"),
    VOCAL_ENHANCER("Vocal Boost", "Presence & clarity"),
    BASS_BOOST("Bass Punch", "Warm low-end lift"),

    // Add-On Pack: Studio Mastering Extensions
    VOCAL_COMPRESSOR("Vocal Comp", "Smooth 4:1 dynamics", "pack_audio_mastering"),
    DE_ESSER("De-Esser", "Tames harsh S/T peaks", "pack_audio_mastering"),
    BASS_EXCITER("Bass Exciter", "Harmonic sub punch", "pack_audio_mastering"),
    STEREO_WIDENER("Stereo Wide", "Expanded M/S soundstage", "pack_audio_mastering"),
    BROADCAST_LIMITER("Limiter", "Loudness ceiling -1 dB", "pack_audio_mastering"),

    // Add-On Pack: Spatial & Lo-Fi Audio FX
    CATHEDRAL_REVERB("Cathedral", "Lush cinematic hall", "pack_audio_spatial"),
    STUDIO_ROOM("Studio Room", "Tight acoustic room", "pack_audio_spatial"),
    SLAPBACK_DELAY("Slapback", "Retro 95ms echo", "pack_audio_spatial"),
    LOFI_VINYL("Lo-Fi Vinyl", "Warm tape saturation", "pack_audio_spatial"),
    TELEPHONE_BANDPASS("Telephone", "300Hz-3kHz comms FX", "pack_audio_spatial"),

    // Add-On Pack: Podcast & Cinema Dialogue Pro
    DIALOGUE_PRO("Dialogue Pro", "Crisp cinema voice", "pack_audio_podcast_pro"),
    PODCAST_WARM("Podcast Warm", "Broadcast radio body", "pack_audio_podcast_pro"),
    DE_PLOSIVE("De-Plosive", "Cuts P/B mic pops", "pack_audio_podcast_pro"),
    CINEMA_SUB_BASS("Cinema Sub", "Deep trailer rumble", "pack_audio_podcast_pro")
}

enum class StemIsolationMode(val displayName: String, val subtitle: String) {
    FULL_MIX("Full Mix", "Original stereo audio"),
    VOCALS_ONLY("Vocals Only", "Center voice extraction"),
    INSTRUMENTAL_ONLY("Music / Inst", "Phase-cancelled backing")
}

@JsonClass(generateAdapter = true)
data class AudioVolumeKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val volume: Float = 1f // 0f .. 2f
)

@JsonClass(generateAdapter = true)
data class AudioSettings(
    val volume: Float = 1f,       // 0f .. 2f
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val fadeInMs: Long = 0L,      // 0 .. 5000ms
    val fadeOutMs: Long = 0L,     // 0 .. 5000ms
    val eqLowDb: Float = 0f,      // -12f .. +12f dB (120 Hz shelf)
    val eqMidDb: Float = 0f,      // -12f .. +12f dB (1 kHz peak)
    val eqHighDb: Float = 0f,     // -12f .. +12f dB (6 kHz shelf)
    val voiceIsolation: Boolean = false,  // 85 Hz HPF + vocal presence + compressor
    val noiseGateDb: Float = -60f,        // -60 dB (Off) .. -12 dB
    val autoDuckMusic: Boolean = false,   // Duck background music when voice tracks peak
    val denoiseStrength: Float = 0f,      // 0f .. 1f broadband spectral & rumble denoise
    val voiceEffect: VoiceEffectPreset = VoiceEffectPreset.NONE,
    val audioExtension: AudioExtensionPreset = AudioExtensionPreset.NONE,
    val extensionIntensity: Float = 0.7f, // 0f .. 1f wet/dry intensity for audioExtension
    val reverbMix: Float = 0f,            // 0f .. 1f manual room reverb send
    val bassBoostDb: Float = 0f,          // 0f .. 12f dB extra sub-bass shelf
    val compressorAmount: Float = 0f,     // 0f .. 1f dynamic range compressor
    val stereoWidth: Float = 1f,          // 0f (mono) .. 1f (natural) .. 2f (wide)
    val volumeKeyframes: List<AudioVolumeKeyframe> = emptyList(),
    val normalizeLoudnessLufs: Boolean = false,
    val targetLufs: Float = -14f,         // Broadcast/YouTube/Reels -14 LUFS target
    val stemMode: StemIsolationMode = StemIsolationMode.FULL_MIX,
    // Fairlight Pro Expansion: 7-Band Parametric EQ + Dynamics + Spatial FX
    val eq60HzDb: Float = 0f,             // Sub Bass (-12..12)
    val eq160HzDb: Float = 0f,            // Warmth (-12..12)
    val eq400HzDb: Float = 0f,            // Low Mid (-12..12)
    val eq1kHzDb: Float = 0f,             // Mid (-12..12)
    val eq2k8HzDb: Float = 0f,            // Presence (-12..12)
    val eq6kHzDb: Float = 0f,             // Brilliance (-12..12)
    val eq14kHzDb: Float = 0f,            // Air (-12..12)
    val highPassHz: Float = 20f,          // 20..250 Hz rumble filter
    val lowPassHz: Float = 20_000f,       // 2000..20000 Hz silk / lo-fi cutoff
    val deEsserAmount: Float = 0f,        // 0..1 sibilance tamer
    val compAttackMs: Float = 15f,        // 1..100 ms
    val compReleaseMs: Float = 140f,      // 30..600 ms
    val compMakeupDb: Float = 0f,         // 0..12 dB
    val limiterEnabled: Boolean = false,
    val limiterCeilingDb: Float = -1f,    // -6..-0.1 dB
    val stereoPan: Float = 0f,            // -1 (L) .. 0 (C) .. 1 (R)
    val reverbRoomSize: Float = 0.45f,    // 0.1..1.0
    val echoDelayMs: Float = 0f,          // 0..600 ms
    val echoFeedback: Float = 0.25f,      // 0..0.75
    val autoDuckDepthDb: Float = -10f     // -24..-3 dB
) {
    val hasActive7BandEq: Boolean
        get() = abs(eq60HzDb) > 0.1f || abs(eq160HzDb) > 0.1f || abs(eq400HzDb) > 0.1f ||
            abs(eq1kHzDb) > 0.1f || abs(eq2k8HzDb) > 0.1f || abs(eq6kHzDb) > 0.1f || abs(eq14kHzDb) > 0.1f

    val hasActiveEq: Boolean
        get() = abs(eqLowDb) > 0.1f || abs(eqMidDb) > 0.1f || abs(eqHighDb) > 0.1f || hasActive7BandEq

    val hasActiveAudioExtension: Boolean
        get() = audioExtension != AudioExtensionPreset.NONE ||
            reverbMix > 0.02f ||
            bassBoostDb > 0.2f ||
            compressorAmount > 0.02f ||
            abs(stereoWidth - 1f) > 0.03f ||
            volumeKeyframes.isNotEmpty() ||
            normalizeLoudnessLufs ||
            stemMode != StemIsolationMode.FULL_MIX ||
            highPassHz > 25f ||
            lowPassHz < 19_500f ||
            deEsserAmount > 0.02f ||
            limiterEnabled ||
            abs(stereoPan) > 0.02f ||
            echoDelayMs > 10f

    val hasActiveDsp: Boolean
        get() = hasActiveEq ||
            voiceIsolation ||
            noiseGateDb > -58f ||
            denoiseStrength > 0.02f ||
            voiceEffect != VoiceEffectPreset.NONE ||
            hasActiveAudioExtension
}

enum class KeyframeEasing(val displayName: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Ease In-Out"),
    BEZIER("Cubic Bezier"),
    SPRING("Spring"),
    BOUNCE("Bounce"),
    HOLD("Hold")
}

@JsonClass(generateAdapter = true)
data class ClipTransform(
    val offsetX: Float = 0f,          // Normalized -1.0 .. 1.0 of stage width
    val offsetY: Float = 0f,          // Normalized -1.0 .. 1.0 of stage height
    val scale: Float = 1f,            // 0.25 .. 4.0
    val rotationDegrees: Float = 0f,  // -180 .. 180
    val opacity: Float = 1f,          // 0.0 .. 1.0
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val fullFrameFill: Boolean = false,
    val crop: CropRect = CropRect()
) {
    val isIdentity: Boolean
        get() = abs(offsetX) < 0.002f &&
            abs(offsetY) < 0.002f &&
            abs(scale - 1f) < 0.005f &&
            abs(rotationDegrees) < 0.2f &&
            abs(opacity - 1f) < 0.005f &&
            !flipHorizontal &&
            !flipVertical &&
            !fullFrameFill &&
            !crop.isActive
}

@JsonClass(generateAdapter = true)
data class TransformKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,          // Clip-local timeline time (0 .. clip.durationMs)
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT,
    val bezierX1: Float = 0.25f,
    val bezierY1: Float = 0.1f,
    val bezierX2: Float = 0.25f,
    val bezierY2: Float = 1.0f
) {
    fun toTransform(): ClipTransform = ClipTransform(
        offsetX = offsetX,
        offsetY = offsetY,
        scale = scale,
        rotationDegrees = rotationDegrees,
        opacity = opacity
    )
}

@JsonClass(generateAdapter = true)
data class MainClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val displayName: String,
    val mediaType: MainMediaType,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val audio: AudioSettings = AudioSettings(),
    val filterPreset: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 1f,
    val colorAdjustments: ColorAdjustments = ColorAdjustments(),
    val transitionToNext: TransitionSpec = TransitionSpec(),
    val incomingTransition: TransitionSpec = TransitionSpec(),
    val thumbnailPath: String? = null,
    val playbackSpeed: Float = 1.0f,        // 0.25f .. 4.0f
    val pitchShiftSemitones: Float = 0f,    // -12f .. +12f
    val preservePitch: Boolean = true,
    val opticalFlowSlowMo: Boolean = false,
    val baseTransform: ClipTransform = ClipTransform(),
    val keyframes: List<TransformKeyframe> = emptyList(),
    val panZoom: PanZoomSpec = PanZoomSpec(),
    val aiCutout: AiCutoutSettings = AiCutoutSettings(),
    val mask: MaskSettings = MaskSettings(),
    val isReversed: Boolean = false,
    val compoundGroupId: String? = null,
    val proxyUri: String? = null,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0
) {
    val isHighRes4K: Boolean
        get() = maxOf(sourceWidth, sourceHeight) >= 2560 || minOf(sourceWidth, sourceHeight) >= 1440

    fun previewUri(useProxies: Boolean): String =
        if (useProxies && !proxyUri.isNullOrBlank()) proxyUri else uri

    val rawTrimDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(250L)

    val safeSpeed: Float
        get() = if (mediaType == MainMediaType.VIDEO) playbackSpeed.coerceIn(0.25f, 4.0f) else 1.0f

    val durationMs: Long
        get() = (rawTrimDurationMs.toDouble() / safeSpeed.toDouble()).toLong().coerceAtLeast(250L)

    val effectiveAudioPitch: Float
        get() {
            val semitoneFactor = 2.0.pow(pitchShiftSemitones.coerceIn(-12f, 12f) / 12.0).toFloat()
            val basePitch = if (preservePitch) 1.0f else safeSpeed
            val voicePitch = audio.voiceEffect.pitchFactor
            return (basePitch * semitoneFactor * voicePitch).coerceIn(0.25f, 4.0f)
        }
}

@JsonClass(generateAdapter = true)
data class OverlayLayer(
    val id: String = UUID.randomUUID().toString(),
    val type: OverlayType,
    val zIndex: Int = 1,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 4000L,
    val offsetX: Float = 0f,         // Normalized -0.5..0.5 from canvas center
    val offsetY: Float = 0f,         // Normalized -0.5..0.5 from canvas center
    val scale: Float = 1f,           // 0.25..4.0
    val rotationDegrees: Float = 0f, // -180..180
    val opacity: Float = 1f,         // 0.05..1.0
    val blendMode: OverlayBlendMode = OverlayBlendMode.NORMAL,
    val imageUri: String? = null,
    val videoUri: String? = null,
    val displayName: String = "",
    val sourceDurationMs: Long = 4000L,
    val trimStartMs: Long = 0L,
    val chromaKey: ChromaKeySettings = ChromaKeySettings(),
    val cornerRadiusDp: Float = 12f,
    val text: String = "LumaCut Title",
    val fontId: String = "bundled_bebas_neue",
    val fontSizeSp: Float = 36f,
    val textColorArgb: Long = 0xFFFFFFFF,
    val strokeColorArgb: Long = 0xFF000000,
    val hasStroke: Boolean = true,
    val hasDropShadow: Boolean = false,
    val backgroundColorArgb: Long = 0xAA0B0C0E,
    val hasBackground: Boolean = false,
    val textMotionPreset: TextMotionPreset = TextMotionPreset.NONE,
    val textMotionDurationMs: Long = 900L,
    val subtitle: String = "",
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUppercase: Boolean = false,
    val textAlignment: Int = 1,
    val letterSpacingSp: Float = 0f,
    val strokeWidthPx: Float = 6f,
    val exitMotionPreset: TextMotionPreset = TextMotionPreset.NONE,
    val exitMotionDurationMs: Long = 500L,
    val aiCutout: AiCutoutSettings = AiCutoutSettings(),
    val mask: MaskSettings = MaskSettings(),
    val motionTrack: MotionTrackData = MotionTrackData(),
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val fullFrameFill: Boolean = false,
    val crop: CropRect = CropRect(),
    val keyframes: List<TransformKeyframe> = emptyList(),
    val isVideoMuted: Boolean = true,
    val proxyVideoUri: String? = null,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0
) {
    val isHighRes4K: Boolean
        get() = maxOf(sourceWidth, sourceHeight) >= 2560 || minOf(sourceWidth, sourceHeight) >= 1440

    fun previewVideoUri(useProxies: Boolean): String? =
        if (useProxies && !proxyVideoUri.isNullOrBlank()) proxyVideoUri else videoUri

    val endTimeMs: Long
        get() = startTimeMs + durationMs.coerceAtLeast(300L)
}

@JsonClass(generateAdapter = true)
data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val laneIndex: Int = 0,
    val displayName: String,
    val uri: String,
    val startTimeMs: Long = 0L,
    val sourceDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val audio: AudioSettings = AudioSettings(),
    val waveformPeaks: List<Float> = emptyList(),
    val beatPositionsMs: List<Long> = emptyList()
) {
    val durationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(300L)

    val endTimeMs: Long
        get() = startTimeMs + durationMs

    /**
     * Returns only the detected beat timestamps (in global timeline milliseconds)
     * that fall inside this clip's trimmed window.
     */
    fun timelineBeatPositionsMs(): List<Long> =
        beatPositionsMs
            .filter { it in trimStartMs..trimEndMs }
            .map { startTimeMs + (it - trimStartMs) }
}

data class ClipTimeRange(
    val index: Int,
    val clip: MainClip,
    val startMs: Long,
    val endMs: Long
)

data class ActiveTransitionWindow(
    val fromClip: MainClip?, // null for Clip 0 opening transition
    val toClip: MainClip,
    val transition: TransitionSpec,
    val progress: Float, // linear 0f..1f across the transition window
    val easedProgress: Float = transition.easing.evaluate(progress),
    val isOpening: Boolean = false,
    val fromIncomingOverride: Boolean = false
)

enum class SplitScreenLayout(val displayName: String, val subtitle: String) {
    NONE("Single Frame", "Standard full canvas"),
    SPLIT_2_HORIZONTAL("2-Up Side", "Left & right split"),
    SPLIT_2_VERTICAL("2-Up Stack", "Top & bottom reaction"),
    GRID_3_UP("3-Up Grid", "Main + dual split"),
    PIP_REACTION("PIP Reaction", "Corner webcam box")
}

enum class DoodleTool(val displayName: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlighter"),
    ARROW("Arrow"),
    CIRCLE("Circle"),
    RECTANGLE("Box")
}

@JsonClass(generateAdapter = true)
data class DoodlePoint(
    val x: Float, // Normalized 0f..1f inside preview stage
    val y: Float  // Normalized 0f..1f inside preview stage
)

@JsonClass(generateAdapter = true)
data class DoodleStroke(
    val id: String = UUID.randomUUID().toString(),
    val tool: DoodleTool = DoodleTool.PEN,
    val colorArgb: Long = 0xFFF59E0B,
    val strokeWidthDp: Float = 5f,
    val points: List<DoodlePoint> = emptyList(),
    val startTimeMs: Long = 0L,
    val durationMs: Long = 4000L
) {
    val endTimeMs: Long
        get() = startTimeMs + durationMs.coerceAtLeast(300L)
}

@JsonClass(generateAdapter = true)
data class TimelineChapterMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val title: String,
    val colorArgb: Long = 0xFFF59E0B
)

@JsonClass(generateAdapter = true)
data class CompoundClipGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val clipIds: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TimelineDocument(
    val mainClips: List<MainClip> = emptyList(),
    val overlays: List<OverlayLayer> = emptyList(),
    val audioClips: List<AudioClip> = emptyList(),
    val captions: List<CaptionClip> = emptyList(),
    val fxLayers: List<FxLayer> = emptyList(),
    val canvasBackdrop: CanvasBackdrop = CanvasBackdrop(),
    val safeZoneOverlay: SafeZoneOverlay = SafeZoneOverlay.NONE,
    val splitScreenLayout: SplitScreenLayout = SplitScreenLayout.NONE,
    val splitScreenBorderDp: Float = 3f,
    val chapterMarkers: List<TimelineChapterMarker> = emptyList(),
    val doodleStrokes: List<DoodleStroke> = emptyList(),
    val compoundGroups: List<CompoundClipGroup> = emptyList(),
    val muteAllImportedVideos: Boolean = false,
    val priorVideoMuteStates: Map<String, Boolean> = emptyMap(),
    val videoTrackLocked: Boolean = false,
    val audioTrackLocked: Boolean = false,
    val overlayTrackLocked: Boolean = false,
    val videoTrackSolo: Boolean = false,
    val audioTrackSolo: Boolean = false,
    val magneticSnapEnabled: Boolean = true,
    val rippleSyncEnabled: Boolean = true
) {
    fun allSnapBoundariesMs(): List<Long> = buildList {
        mainClipRanges().forEach {
            add(it.startMs)
            add(it.endMs)
        }
        audioClips.forEach {
            add(it.startTimeMs)
            add(it.endTimeMs)
        }
        overlays.forEach {
            add(it.startTimeMs)
            add(it.endTimeMs)
        }
    }.distinct().sorted()

    fun mainClipRanges(): List<ClipTimeRange> {
        var cursor = 0L
        return mainClips.mapIndexed { idx, clip ->
            val start = cursor
            val end = start + clip.durationMs
            cursor = end
            ClipTimeRange(idx, clip, start, end)
        }
    }

    val mainTrackDurationMs: Long
        get() = mainClips.sumOf { it.durationMs }

    val totalDurationMs: Long
        get() {
            val mainEnd = mainTrackDurationMs
            val overlayEnd = overlays.maxOfOrNull { it.endTimeMs } ?: 0L
            val audioEnd = audioClips.maxOfOrNull { it.endTimeMs } ?: 0L
            val captionEnd = captions.maxOfOrNull { it.endTimeMs } ?: 0L
            val fxEnd = fxLayers.maxOfOrNull { it.endTimeMs } ?: 0L
            return maxOf(mainEnd, overlayEnd, audioEnd, captionEnd, fxEnd)
        }

    fun mainClipAt(timeMs: Long): ClipTimeRange? {
        val ranges = mainClipRanges()
        if (ranges.isEmpty()) return null
        return ranges.firstOrNull { timeMs in it.startMs until it.endMs }
            ?: if (timeMs >= ranges.last().endMs) ranges.last() else ranges.first()
    }

    fun activeTransitionAt(timeMs: Long): ActiveTransitionWindow? {
        val ranges = mainClipRanges()
        if (ranges.isEmpty()) return null
        // 1. Opening incoming transition on Clip 0
        val first = ranges.first()
        val opening = resolveOpeningTransition(first.clip)
        if (opening != null) {
            val windowStart = first.startMs
            val windowEnd = first.startMs + opening.clampedDurationMs
            if (timeMs in windowStart..windowEnd && windowEnd > windowStart) {
                val raw = ((timeMs - windowStart).toFloat() / (windowEnd - windowStart).toFloat()).coerceIn(0f, 1f)
                return ActiveTransitionWindow(
                    fromClip = null,
                    toClip = first.clip,
                    transition = opening.spec,
                    progress = raw,
                    easedProgress = opening.spec.easing.evaluate(raw),
                    isOpening = true,
                    fromIncomingOverride = true
                )
            }
        }
        // 2. Seam transitions between adjacent clips (incoming override wins over outgoing)
        for (i in 0 until ranges.size - 1) {
            val current = ranges[i]
            val next = ranges[i + 1]
            val resolved = resolveSeamTransition(current.clip, next.clip) ?: continue
            val half = resolved.clampedDurationMs / 2L
            if (half <= 0L) continue
            val seam = current.endMs
            val windowStart = seam - half
            val windowEnd = seam + half
            if (timeMs in windowStart..windowEnd && windowEnd > windowStart) {
                val raw = ((timeMs - windowStart).toFloat() / (windowEnd - windowStart).toFloat()).coerceIn(0f, 1f)
                return ActiveTransitionWindow(
                    fromClip = current.clip,
                    toClip = next.clip,
                    transition = resolved.spec,
                    progress = raw,
                    easedProgress = resolved.spec.easing.evaluate(raw),
                    isOpening = false,
                    fromIncomingOverride = resolved.fromIncomingOverride
                )
            }
        }
        return null
    }

    fun activeOverlaysAt(timeMs: Long): List<OverlayLayer> =
        overlays
            .filter { timeMs in it.startTimeMs..it.endTimeMs }
            .sortedBy { it.zIndex }

    fun activeCaptionsAt(timeMs: Long): List<CaptionClip> =
        captions
            .filter { timeMs in it.startTimeMs..it.endTimeMs }
            .sortedBy { it.startTimeMs }

    fun activeFxLayersAt(timeMs: Long): List<FxLayer> =
        fxLayers
            .filter { timeMs in it.startTimeMs..it.endTimeMs }
            .sortedBy { it.startTimeMs }

    fun activeDoodlesAt(timeMs: Long): List<DoodleStroke> =
        doodleStrokes.filter { timeMs in it.startTimeMs..it.endTimeMs }
}

data class StudioFont(
    val id: String,
    val displayName: String,
    val isCustom: Boolean,
    val resId: Int? = null,
    val filePath: String? = null
)

enum class ExportResolution(
    val label: String,
    val badge: String,
    val recommendedBitrateMbps: Int
) {
    HD_720P("720p", "Compact", 8),
    FHD_1080P("1080p", "Full HD", 16),
    UHD_4K("4K", "Ultra HD", 35)
}

enum class ExportBitrateTier(val label: String, val mbps: Int) {
    STANDARD("Standard", 8),
    HIGH("High", 16),
    CINEMA("Cinema", 35),
    MASTER("Master", 50)
}

enum class ExportVideoCodec(
    val label: String,
    val badge: String,
    val mimeType: String,
    val efficiencyFactor: Float
) {
    H264("H.264", "Universal AVC", "video/avc", 1.0f),
    HEVC("HEVC", "H.265 • 10-bit", "video/hevc", 0.72f),
    AV1("AV1", "Next-Gen Open", "video/av01", 0.58f);

    companion object {
        fun fromNameOrDefault(name: String?): ExportVideoCodec =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: H264
    }
}

enum class ExportOutputFormat(val label: String, val badge: String, val extension: String) {
    MP4_VIDEO("MP4 Video", "H.264 / HEVC / AV1", "mp4"),
    ANIMATED_GIF("Animated GIF", "Looping 12fps", "gif"),
    AUDIO_WAV("Audio WAV", "Lossless 48kHz", "wav"),
    FRAME_PNG("PNG Snapshot", "Current frame", "png")
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080P,
    val fps: Int = 30,
    val bitrateMbps: Int = 16,
    val codec: ExportVideoCodec = ExportVideoCodec.H264,
    val tenBitColor: Boolean = false,
    val outputFormat: ExportOutputFormat = ExportOutputFormat.MP4_VIDEO
) {
    fun estimateFileSizeMb(durationMs: Long): Float {
        val seconds = (durationMs.coerceAtLeast(1000L) / 1000f)
        return when (outputFormat) {
            ExportOutputFormat.MP4_VIDEO -> {
                val effectiveVideoBps = bitrateMbps * 1_000_000f * codec.efficiencyFactor * (if (tenBitColor) 1.12f else 1.0f)
                val totalBitsPerSec = effectiveVideoBps + 192_000f
                ((totalBitsPerSec / 8f) * seconds / (1024f * 1024f)).coerceAtLeast(0.1f)
            }
            ExportOutputFormat.ANIMATED_GIF -> (seconds * 0.45f).coerceIn(0.2f, 45f)
            ExportOutputFormat.AUDIO_WAV -> (seconds * 48_000f * 4f / (1024f * 1024f)).coerceAtLeast(0.1f)
            ExportOutputFormat.FRAME_PNG -> when (resolution) {
                ExportResolution.HD_720P -> 1.1f
                ExportResolution.FHD_1080P -> 2.4f
                ExportResolution.UHD_4K -> 6.8f
            }
        }
    }
}

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progressPercent: Int, val stageLabel: String) : ExportState
    data class Success(
        val contentUri: String,
        val displayName: String,
        val sizeMb: Float,
        val savedToGallery: Boolean
    ) : ExportState
    data class Error(val message: String) : ExportState
}

fun formatTimecode(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val centiseconds = (clamped % 1000L) / 10L
    return String.format("%02d:%02d.%02d", minutes, seconds, centiseconds)
}

fun formatShortDuration(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    val totalSeconds = clamped / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%d:%02d", minutes, seconds)
}

data class TitlePreviewSpec(
    val name: String,
    val text: String,
    val subtitle: String = "",
    val fontId: String = "bundled_bebas_neue",
    val fontSizeSp: Float = 36f,
    val textColorArgb: Long = 0xFFFFFFFF,
    val strokeColorArgb: Long = 0xFF000000,
    val hasStroke: Boolean = true,
    val hasDropShadow: Boolean = true,
    val backgroundColorArgb: Long = 0xCC0B0C0E,
    val hasBackground: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0.25f,
    val motionPreset: TextMotionPreset = TextMotionPreset.SLIDE_UP,
    val isBold: Boolean = true,
    val isUppercase: Boolean = false,
    val textAlignment: Int = 1
)

enum class PlaybackSyncAction {
    KEEP_PLAYING,
    SEEK_EXACT,
    LOAD_MEDIA
}

object PlaybackSyncPlanner {
    fun decideClipTransition(
        loadedUri: String?,
        targetUri: String,
        loadedClipId: String?,
        targetClipId: String,
        isPlaying: Boolean,
        currentPlayerPosMs: Long,
        targetSourcePosMs: Long
    ): PlaybackSyncAction {
        if (loadedUri != targetUri) return PlaybackSyncAction.LOAD_MEDIA
        if (loadedClipId != targetClipId) {
            if (isPlaying && kotlin.math.abs(currentPlayerPosMs - targetSourcePosMs) <= 280L) {
                return PlaybackSyncAction.KEEP_PLAYING
            }
            return PlaybackSyncAction.SEEK_EXACT
        }
        return PlaybackSyncAction.KEEP_PLAYING
    }

    fun shouldDriftCorrect(
        isPlaying: Boolean,
        isBuffering: Boolean,
        isPlayerReadyAndPlaying: Boolean,
        currentPlayerPosMs: Long,
        targetSourcePosMs: Long,
        clipSpeed: Float,
        elapsedSinceLastSeekMs: Long
    ): Boolean {
        if (!isPlaying || isBuffering || !isPlayerReadyAndPlaying) return false
        if (elapsedSinceLastSeekMs < 2_000L) return false
        val toleranceMs = (1_200f * clipSpeed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(950L)
        return kotlin.math.abs(currentPlayerPosMs - targetSourcePosMs) > toleranceMs
    }
}


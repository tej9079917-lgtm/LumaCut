package com.lumacut.shared

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class SharedEffectCategory(val label: String) {
    CINEMATIC("Cinematic"),
    RETRO("Retro & Film"),
    IMPACT("Shake & Impact"),
    GLOW("Glow & Neon"),
    BLUR_DISTORT("Blur & Lens"),
    COLOR_MOOD("Color Mood")
}

data class SharedVisualEffect(
    val id: String,
    val name: String,
    val category: SharedEffectCategory,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val ffmpegFilter: String = "",
    val previewAccentHex: String = "#C8FF00"
)

data class SharedTransitionPreset(
    val id: String,
    val name: String,
    val category: String,
    val defaultDurationMs: Long = 600L,
    val xfadeName: String = "fade",
    val accentHex: String = "#38BDF8"
)

enum class SharedAnimationSlot(val label: String) {
    IN("In"),
    OUT("Out"),
    LOOP("Loop")
}

data class SharedAnimationPreset(
    val id: String,
    val name: String,
    val slot: SharedAnimationSlot,
    val accentHex: String = "#C8FF00"
)

data class SharedAnimationTransform(
    val alpha: Float = 1f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val translationXNorm: Float = 0f,
    val translationYNorm: Float = 0f,
    val rotationDeg: Float = 0f
)

data class SharedLanguageTitlePreset(
    val languageCode: String,
    val languageName: String,
    val emojiBadge: String,
    val sampleText: String,
    val colorHex: String,
    val plateColorHex: String,
    val strokeHex: String
)

/**
 * 100% Local Offline Creative Library shared across Android and Windows Desktop:
 * - 60 Visual Effects & Cinematic Looks
 * - 24 Transitions (Wipes, Zooms, Glitches, Slides, Dissolves)
 * - 24 Live-Preview In / Out / Loop Motion Animations
 * - 13 Multilingual Title Presets with Emoji, Plates & Strokes
 * Total = 108+ creative looks & motion presets.
 */
object SharedCreativeCatalog {

    val visualEffects: List<SharedVisualEffect> = listOf(
        // CINEMATIC (10)
        SharedVisualEffect("fx_cine_teal_orange", "Teal & Orange", SharedEffectCategory.CINEMATIC, -0.02f, 1.15f, 1.12f, "colorbalance=rs=-0.06:bs=0.09:rh=0.09:bh=-0.06", "#0EA5E9"),
        SharedVisualEffect("fx_cine_blockbuster", "Blockbuster", SharedEffectCategory.CINEMATIC, -0.01f, 1.22f, 1.05f, "colorbalance=rs=-0.04:bs=0.07:rh=0.06", "#F59E0B"),
        SharedVisualEffect("fx_cine_anamorphic", "Anamorphic Blue", SharedEffectCategory.CINEMATIC, 0.0f, 1.18f, 0.96f, "colorbalance=bs=0.12:bm=0.06", "#38BDF8"),
        SharedVisualEffect("fx_cine_noir", "Noir Shadows", SharedEffectCategory.CINEMATIC, -0.04f, 1.35f, 0.0f, "vignette=PI/4", "#94A3B8"),
        SharedVisualEffect("fx_cine_bleach", "Bleach Bypass", SharedEffectCategory.CINEMATIC, 0.02f, 1.30f, 0.55f, "vignette=PI/5", "#CBD5E1"),
        SharedVisualEffect("fx_cine_golden_hour", "Golden Hour", SharedEffectCategory.CINEMATIC, 0.04f, 1.08f, 1.24f, "colorbalance=rs=0.09:gs=0.03:bs=-0.08:rh=0.11", "#FBBF24"),
        SharedVisualEffect("fx_cine_moonlight", "Moonlight Cool", SharedEffectCategory.CINEMATIC, -0.05f, 1.14f, 0.85f, "colorbalance=rs=-0.08:bs=0.14", "#60A5FA"),
        SharedVisualEffect("fx_cine_desert", "Dune Amber", SharedEffectCategory.CINEMATIC, 0.02f, 1.12f, 1.16f, "colorbalance=rs=0.10:gs=0.04:bs=-0.10", "#D97706"),
        SharedVisualEffect("fx_cine_thriller", "Emerald Thriller", SharedEffectCategory.CINEMATIC, -0.03f, 1.20f, 0.90f, "colorbalance=gs=0.08:gm=0.05:rs=-0.05", "#10B981"),
        SharedVisualEffect("fx_cine_imax", "IMAX Crisp", SharedEffectCategory.CINEMATIC, 0.01f, 1.16f, 1.14f, "unsharp=5:5:0.75", "#22D3EE"),

        // RETRO & FILM (10)
        SharedVisualEffect("fx_retro_vhs", "VHS 1994", SharedEffectCategory.RETRO, 0.02f, 0.95f, 0.82f, "noise=alls=14:allf=t+u", "#EC4899"),
        SharedVisualEffect("fx_retro_super8", "Super 8mm", SharedEffectCategory.RETRO, 0.03f, 1.05f, 0.78f, "colorbalance=rs=0.08:bs=-0.06,vignette=PI/4", "#F97316"),
        SharedVisualEffect("fx_retro_kodak", "Kodak Portra", SharedEffectCategory.RETRO, 0.03f, 0.98f, 1.10f, "colorbalance=rs=0.06:gs=0.02:bh=-0.04", "#FB923C"),
        SharedVisualEffect("fx_retro_fuji", "Fuji Velvia", SharedEffectCategory.RETRO, 0.01f, 1.15f, 1.32f, "colorbalance=gs=0.04:rh=0.05", "#34D399"),
        SharedVisualEffect("fx_retro_sepia", "Classic Sepia", SharedEffectCategory.RETRO, 0.02f, 1.04f, 0.30f, "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131", "#B45309"),
        SharedVisualEffect("fx_retro_camcorder", "MiniDV Cam", SharedEffectCategory.RETRO, 0.01f, 1.06f, 0.92f, "noise=alls=9:allf=t", "#A78BFA"),
        SharedVisualEffect("fx_retro_polaroid", "Instant Fade", SharedEffectCategory.RETRO, 0.05f, 0.88f, 0.86f, "colorbalance=gs=0.03:bs=0.04", "#F472B6"),
        SharedVisualEffect("fx_retro_crt", "CRT Scanlines", SharedEffectCategory.RETRO, -0.02f, 1.18f, 1.08f, "interlace=scan=tff:lowpass=complex", "#38BDF8"),
        SharedVisualEffect("fx_retro_film_grain", "35mm Grain", SharedEffectCategory.RETRO, 0.0f, 1.08f, 0.95f, "noise=alls=10:allf=t+u", "#E2E8F0"),
        SharedVisualEffect("fx_retro_bw_silverscreen", "1950s Silver", SharedEffectCategory.RETRO, 0.01f, 1.24f, 0.0f, "noise=alls=8:allf=t,vignette=PI/4", "#64748B"),

        // SHAKE & IMPACT (10)
        SharedVisualEffect("fx_imp_camera_shake", "Handheld Shake", SharedEffectCategory.IMPACT, 0f, 1.04f, 1.02f, "crop=iw*0.94:ih*0.94:(iw-ow)/2+12*sin(t*22):(ih-oh)/2+8*cos(t*19),scale=iw:ih", "#EF4444"),
        SharedVisualEffect("fx_imp_bass_punch", "Bass Punch", SharedEffectCategory.IMPACT, 0.03f, 1.18f, 1.12f, "vignette=PI/5", "#F97316"),
        SharedVisualEffect("fx_imp_earthquake", "Earthquake Hit", SharedEffectCategory.IMPACT, 0f, 1.10f, 1.04f, "crop=iw*0.92:ih*0.92:(iw-ow)/2+18*sin(t*35):(ih-oh)/2+14*cos(t*31),scale=iw:ih", "#DC2626"),
        SharedVisualEffect("fx_imp_strobe", "Strobe Flash", SharedEffectCategory.IMPACT, 0.08f, 1.22f, 1.05f, "eq=brightness=0.08", "#FACC15"),
        SharedVisualEffect("fx_imp_rgb_split", "RGB Chromatic", SharedEffectCategory.IMPACT, 0f, 1.12f, 1.20f, "rgbashift=rh=-4:bh=4", "#A855F7"),
        SharedVisualEffect("fx_imp_glitch_pulse", "Digital Glitch", SharedEffectCategory.IMPACT, 0f, 1.16f, 1.15f, "rgbashift=rh=-6:bv=3,noise=alls=8:allf=t", "#06B6D4"),
        SharedVisualEffect("fx_imp_zoom_slam", "Zoom Slam", SharedEffectCategory.IMPACT, 0.02f, 1.12f, 1.10f, "unsharp=5:5:0.9", "#FB7185"),
        SharedVisualEffect("fx_imp_whip_blur", "Whip Motion", SharedEffectCategory.IMPACT, 0.01f, 1.05f, 1.05f, "boxblur=4:1", "#38BDF8"),
        SharedVisualEffect("fx_imp_impact_flash", "White Impact", SharedEffectCategory.IMPACT, 0.12f, 1.16f, 0.90f, "eq=brightness=0.10", "#F8FAFC"),
        SharedVisualEffect("fx_imp_action_grit", "Action Grit", SharedEffectCategory.IMPACT, -0.02f, 1.28f, 0.84f, "unsharp=5:5:1.1,vignette=PI/4", "#F59E0B"),

        // GLOW & NEON (10)
        SharedVisualEffect("fx_glow_cyberpunk", "Cyberpunk Neon", SharedEffectCategory.GLOW, 0.02f, 1.20f, 1.48f, "colorbalance=rs=0.06:bs=0.14:rh=0.10:bh=0.12", "#D946EF"),
        SharedVisualEffect("fx_glow_dreamy", "Dreamy Bloom", SharedEffectCategory.GLOW, 0.06f, 0.94f, 1.10f, "gblur=sigma=1.2", "#F472B6"),
        SharedVisualEffect("fx_glow_vaporwave", "Vaporwave", SharedEffectCategory.GLOW, 0.02f, 1.12f, 1.38f, "colorbalance=rs=0.10:gs=-0.04:bs=0.14", "#C084FC"),
        SharedVisualEffect("fx_glow_synth_cyan", "Synthwave Cyan", SharedEffectCategory.GLOW, 0.0f, 1.18f, 1.34f, "colorbalance=rs=-0.08:gs=0.06:bs=0.14", "#22D3EE"),
        SharedVisualEffect("fx_glow_electric_lime", "Electric Lime", SharedEffectCategory.GLOW, 0.02f, 1.15f, 1.30f, "colorbalance=gs=0.10:gh=0.08", "#C8FF00"),
        SharedVisualEffect("fx_glow_halo_soft", "Soft Halo", SharedEffectCategory.GLOW, 0.07f, 0.96f, 1.06f, "gblur=sigma=0.9", "#FDE047"),
        SharedVisualEffect("fx_glow_crimson_edge", "Crimson Neon", SharedEffectCategory.GLOW, -0.01f, 1.24f, 1.30f, "colorbalance=rs=0.14:rh=0.10", "#FF0033"),
        SharedVisualEffect("fx_glow_prism", "Prism Flare", SharedEffectCategory.GLOW, 0.04f, 1.10f, 1.28f, "rgbashift=rh=3:bh=-3", "#818CF8"),
        SharedVisualEffect("fx_glow_ultraviolet", "Ultraviolet", SharedEffectCategory.GLOW, -0.02f, 1.22f, 1.40f, "colorbalance=bs=0.16:rm=0.06", "#7C3AED"),
        SharedVisualEffect("fx_glow_gold_shimmer", "Gold Shimmer", SharedEffectCategory.GLOW, 0.04f, 1.10f, 1.26f, "colorbalance=rs=0.10:gs=0.06:bs=-0.08", "#EAB308"),

        // BLUR & LENS (10)
        SharedVisualEffect("fx_lens_vignette", "Cinema Vignette", SharedEffectCategory.BLUR_DISTORT, -0.01f, 1.08f, 1.02f, "vignette=PI/3.5", "#475569"),
        SharedVisualEffect("fx_lens_soft_focus", "Soft Focus", SharedEffectCategory.BLUR_DISTORT, 0.04f, 0.96f, 1.04f, "gblur=sigma=1.5", "#93C5FD"),
        SharedVisualEffect("fx_lens_tilt_shift", "Miniature Tilt", SharedEffectCategory.BLUR_DISTORT, 0.02f, 1.14f, 1.30f, "unsharp=5:5:0.7", "#38BDF8"),
        SharedVisualEffect("fx_lens_gaussian", "Dream Blur", SharedEffectCategory.BLUR_DISTORT, 0.02f, 0.98f, 1.0f, "gblur=sigma=3.5", "#A5B4FC"),
        SharedVisualEffect("fx_lens_sharp_4k", "Detail Crisp", SharedEffectCategory.BLUR_DISTORT, 0.0f, 1.10f, 1.08f, "unsharp=5:5:1.25", "#C8FF00"),
        SharedVisualEffect("fx_lens_mirror_h", "Mirror Flip", SharedEffectCategory.BLUR_DISTORT, 0f, 1f, 1f, "hflip", "#14B8A6"),
        SharedVisualEffect("fx_lens_edge_detect", "Sketch Edge", SharedEffectCategory.BLUR_DISTORT, 0f, 1.15f, 0.9f, "edgedetect=low=0.1:high=0.35", "#F8FAFC"),
        SharedVisualEffect("fx_lens_negative", "Film Negative", SharedEffectCategory.BLUR_DISTORT, 0f, 1.05f, 1.0f, "negate", "#FB7185"),
        SharedVisualEffect("fx_lens_emboss", "Relief Emboss", SharedEffectCategory.BLUR_DISTORT, 0f, 1.10f, 0.8f, "convolution=-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2", "#94A3B8"),
        SharedVisualEffect("fx_lens_anamorphic_bars", "2.39:1 Letterbox", SharedEffectCategory.BLUR_DISTORT, 0f, 1.08f, 1.04f, "drawbox=x=0:y=0:w=iw:h=ih*0.11:color=black@1:t=fill,drawbox=x=0:y=ih*0.89:w=iw:h=ih*0.11:color=black@1:t=fill", "#1E293B"),

        // COLOR MOOD (10)
        SharedVisualEffect("fx_mood_vivid_pop", "Vivid Pop", SharedEffectCategory.COLOR_MOOD, 0.02f, 1.15f, 1.42f, "", "#22C55E"),
        SharedVisualEffect("fx_mood_pastel", "Pastel Airy", SharedEffectCategory.COLOR_MOOD, 0.07f, 0.90f, 0.85f, "colorbalance=rs=0.03:bs=0.04", "#F9A8D4"),
        SharedVisualEffect("fx_mood_forest", "Forest Moody", SharedEffectCategory.COLOR_MOOD, -0.02f, 1.12f, 0.88f, "colorbalance=gs=0.07:bs=-0.04", "#15803D"),
        SharedVisualEffect("fx_mood_arctic", "Arctic Frost", SharedEffectCategory.COLOR_MOOD, 0.04f, 1.10f, 0.82f, "colorbalance=rs=-0.08:bs=0.12", "#7DD3FC"),
        SharedVisualEffect("fx_mood_sunset_coral", "Sunset Coral", SharedEffectCategory.COLOR_MOOD, 0.03f, 1.08f, 1.24f, "colorbalance=rs=0.10:gs=0.02:bs=-0.06", "#FF5252"),
        SharedVisualEffect("fx_mood_tokyo_night", "Tokyo Night", SharedEffectCategory.COLOR_MOOD, -0.03f, 1.22f, 1.28f, "colorbalance=rs=0.04:bs=0.14", "#6366F1"),
        SharedVisualEffect("fx_mood_coffee", "Espresso Warm", SharedEffectCategory.COLOR_MOOD, -0.01f, 1.12f, 0.78f, "colorbalance=rs=0.07:gs=0.02:bs=-0.08", "#92400E"),
        SharedVisualEffect("fx_mood_summer", "Summer Vlog", SharedEffectCategory.COLOR_MOOD, 0.05f, 1.06f, 1.22f, "colorbalance=rs=0.05:gs=0.04", "#FBBF24"),
        SharedVisualEffect("fx_mood_matte_dark", "Matte Dark", SharedEffectCategory.COLOR_MOOD, -0.04f, 0.96f, 0.82f, "vignette=PI/4", "#334155"),
        SharedVisualEffect("fx_mood_studio_clean", "Studio Clean", SharedEffectCategory.COLOR_MOOD, 0.02f, 1.06f, 1.08f, "unsharp=3:3:0.5", "#E2E8F0")
    )

    val transitions: List<SharedTransitionPreset> = listOf(
        // Basic & Fade (6)
        SharedTransitionPreset("tr_none", "Cut (None)", "Basic", 0L, "fade", "#64748B"),
        SharedTransitionPreset("tr_cross_dissolve", "Cross Dissolve", "Basic", 500L, "fade", "#38BDF8"),
        SharedTransitionPreset("tr_fade_black", "Dip to Black", "Basic", 600L, "fadeblack", "#94A3B8"),
        SharedTransitionPreset("tr_fade_white", "Flash White", "Light", 450L, "fadewhite", "#F8FAFC"),
        SharedTransitionPreset("tr_fade_grays", "Luma Gray Fade", "Basic", 550L, "fadegrays", "#CBD5E1"),
        SharedTransitionPreset("tr_dissolve", "Film Dissolve", "Cinema", 700L, "dissolve", "#60A5FA"),

        // Wipes (10)
        SharedTransitionPreset("tr_wipe_left", "Wipe Left", "Wipe", 500L, "wipeleft", "#C8FF00"),
        SharedTransitionPreset("tr_wipe_right", "Wipe Right", "Wipe", 500L, "wiperight", "#C8FF00"),
        SharedTransitionPreset("tr_wipe_up", "Wipe Up", "Wipe", 500L, "wipeup", "#10B981"),
        SharedTransitionPreset("tr_wipe_down", "Wipe Down", "Wipe", 500L, "wipedown", "#10B981"),
        SharedTransitionPreset("tr_wipe_tl", "Wipe Top-Left", "Wipe", 550L, "wipetl", "#34D399"),
        SharedTransitionPreset("tr_wipe_tr", "Wipe Top-Right", "Wipe", 550L, "wipetr", "#34D399"),
        SharedTransitionPreset("tr_wipe_bl", "Wipe Bot-Left", "Wipe", 550L, "wipebl", "#2DD4BF"),
        SharedTransitionPreset("tr_wipe_br", "Wipe Bot-Right", "Wipe", 550L, "wipebr", "#2DD4BF"),
        SharedTransitionPreset("tr_diag_tl", "Diagonal TL", "Wipe", 550L, "diagtl", "#818CF8"),
        SharedTransitionPreset("tr_diag_tr", "Diagonal TR", "Wipe", 550L, "diagtr", "#818CF8"),

        // Diagonals & Splits (8)
        SharedTransitionPreset("tr_diag_bl", "Diagonal BL", "Wipe", 550L, "diagbl", "#A78BFA"),
        SharedTransitionPreset("tr_diag_br", "Diagonal BR", "Wipe", 550L, "diagbr", "#A78BFA"),
        SharedTransitionPreset("tr_horz_open", "Curtain Open", "Cinema", 650L, "horzopen", "#34D399"),
        SharedTransitionPreset("tr_horz_close", "Curtain Close", "Cinema", 650L, "horzclose", "#10B981"),
        SharedTransitionPreset("tr_vert_open", "Barn Open", "Cinema", 650L, "vertopen", "#F59E0B"),
        SharedTransitionPreset("tr_vert_close", "Barn Close", "Cinema", 650L, "vertclose", "#D97706"),
        SharedTransitionPreset("tr_hl_slice", "Horiz Slice L", "Glitch", 450L, "hlslice", "#06B6D4"),
        SharedTransitionPreset("tr_hr_slice", "Horiz Slice R", "Glitch", 450L, "hrslice", "#06B6D4"),

        // Slides & Covers (10)
        SharedTransitionPreset("tr_slide_left", "Slide Left", "Slide", 450L, "slideleft", "#F59E0B"),
        SharedTransitionPreset("tr_slide_right", "Slide Right", "Slide", 450L, "slideright", "#F59E0B"),
        SharedTransitionPreset("tr_slide_up", "Slide Up", "Slide", 450L, "slideup", "#FB923C"),
        SharedTransitionPreset("tr_slide_down", "Slide Down", "Slide", 450L, "slidedown", "#FB923C"),
        SharedTransitionPreset("tr_cover_left", "Cover Left", "Slide", 500L, "coverleft", "#F97316"),
        SharedTransitionPreset("tr_cover_right", "Cover Right", "Slide", 500L, "coverright", "#F97316"),
        SharedTransitionPreset("tr_cover_up", "Cover Up", "Slide", 500L, "coverup", "#EA580C"),
        SharedTransitionPreset("tr_cover_down", "Cover Down", "Slide", 500L, "coverdown", "#EA580C"),
        SharedTransitionPreset("tr_reveal_left", "Reveal Left", "Slide", 500L, "revealleft", "#FBBF24"),
        SharedTransitionPreset("tr_reveal_right", "Reveal Right", "Slide", 500L, "revealright", "#FBBF24"),

        // Motion, Whip & Zoom (8)
        SharedTransitionPreset("tr_smooth_left", "Whip Pan Left", "Motion", 400L, "smoothleft", "#EF4444"),
        SharedTransitionPreset("tr_smooth_right", "Whip Pan Right", "Motion", 400L, "smoothright", "#EF4444"),
        SharedTransitionPreset("tr_smooth_up", "Whip Pan Up", "Motion", 400L, "smoothup", "#F43F5E"),
        SharedTransitionPreset("tr_smooth_down", "Whip Pan Down", "Motion", 400L, "smoothdown", "#F43F5E"),
        SharedTransitionPreset("tr_zoom_in", "Zoom Smash", "Motion", 450L, "zoomin", "#FACC15"),
        SharedTransitionPreset("tr_squeeze_h", "Squeeze Horiz", "Motion", 450L, "squeezeh", "#EAB308"),
        SharedTransitionPreset("tr_squeeze_v", "Squeeze Vert", "Motion", 450L, "squeezev", "#CA8A04"),
        SharedTransitionPreset("tr_hblur", "Motion Blur", "Motion", 500L, "hblur", "#38BDF8"),

        // Shapes, Glitch & Cinema Light (8)
        SharedTransitionPreset("tr_circle_open", "Iris Open", "Shape", 650L, "circleopen", "#A855F7"),
        SharedTransitionPreset("tr_circle_close", "Iris Close", "Shape", 650L, "circleclose", "#A855F7"),
        SharedTransitionPreset("tr_circle_crop", "Circle Crop", "Shape", 600L, "circlecrop", "#EC4899"),
        SharedTransitionPreset("tr_rect_crop", "Cinema Shutter", "Shape", 550L, "rectcrop", "#F43F5E"),
        SharedTransitionPreset("tr_radial", "Clock Wipe", "Shape", 650L, "radial", "#14B8A6"),
        SharedTransitionPreset("tr_pixelize", "Pixel Glitch", "Glitch", 500L, "pixelize", "#22D3EE"),
        SharedTransitionPreset("tr_vu_slice", "Vert Slice Up", "Glitch", 450L, "vuslice", "#D946EF"),
        SharedTransitionPreset("tr_hl_wind", "Wind Streak", "Light", 550L, "hlwind", "#F472B6")
    )

    val animations: List<SharedAnimationPreset> = listOf(
        // IN (8)
        SharedAnimationPreset("anim_in_fade", "Fade In", SharedAnimationSlot.IN, "#38BDF8"),
        SharedAnimationPreset("anim_in_pop", "Spring Pop", SharedAnimationSlot.IN, "#C8FF00"),
        SharedAnimationPreset("anim_in_slide_up", "Slide Up", SharedAnimationSlot.IN, "#10B981"),
        SharedAnimationPreset("anim_in_slide_left", "Slide Left", SharedAnimationSlot.IN, "#F59E0B"),
        SharedAnimationPreset("anim_in_zoom_in", "Zoom Punch", SharedAnimationSlot.IN, "#EF4444"),
        SharedAnimationPreset("anim_in_spin", "Spin Enter", SharedAnimationSlot.IN, "#A855F7"),
        SharedAnimationPreset("anim_in_drop", "Bounce Drop", SharedAnimationSlot.IN, "#EC4899"),
        SharedAnimationPreset("anim_in_swing", "Swing In", SharedAnimationSlot.IN, "#22D3EE"),

        // OUT (8)
        SharedAnimationPreset("anim_out_fade", "Fade Out", SharedAnimationSlot.OUT, "#38BDF8"),
        SharedAnimationPreset("anim_out_shrink", "Shrink Pop", SharedAnimationSlot.OUT, "#C8FF00"),
        SharedAnimationPreset("anim_out_slide_down", "Slide Down", SharedAnimationSlot.OUT, "#10B981"),
        SharedAnimationPreset("anim_out_slide_right", "Slide Right", SharedAnimationSlot.OUT, "#F59E0B"),
        SharedAnimationPreset("anim_out_zoom_out", "Zoom Away", SharedAnimationSlot.OUT, "#EF4444"),
        SharedAnimationPreset("anim_out_spin", "Spin Exit", SharedAnimationSlot.OUT, "#A855F7"),
        SharedAnimationPreset("anim_out_fly_up", "Fly Up", SharedAnimationSlot.OUT, "#EC4899"),
        SharedAnimationPreset("anim_out_flip", "Tilt Fade", SharedAnimationSlot.OUT, "#22D3EE"),

        // LOOP (8)
        SharedAnimationPreset("anim_loop_pulse", "Heartbeat Pulse", SharedAnimationSlot.LOOP, "#EF4444"),
        SharedAnimationPreset("anim_loop_float", "Gentle Float", SharedAnimationSlot.LOOP, "#38BDF8"),
        SharedAnimationPreset("anim_loop_rock", "Pendulum Rock", SharedAnimationSlot.LOOP, "#C8FF00"),
        SharedAnimationPreset("anim_loop_spin", "Orbit Spin", SharedAnimationSlot.LOOP, "#A855F7"),
        SharedAnimationPreset("anim_loop_jitter", "Energy Shake", SharedAnimationSlot.LOOP, "#F59E0B"),
        SharedAnimationPreset("anim_loop_blink", "Neon Flicker", SharedAnimationSlot.LOOP, "#22D3EE"),
        SharedAnimationPreset("anim_loop_bounce", "Bouncy Loop", SharedAnimationSlot.LOOP, "#10B981"),
        SharedAnimationPreset("anim_loop_sway", "Horizontal Sway", SharedAnimationSlot.LOOP, "#EC4899")
    )

    val multilingualTitlePresets: List<SharedLanguageTitlePreset> = listOf(
        SharedLanguageTitlePreset("en", "English", "🎬", "CINEMA STUDIO ✨", "#FFFFFF", "#0F172A", "#C8FF00"),
        SharedLanguageTitlePreset("hi", "Hindi", "🇮🇳", "नया वीडियो शुरू 🎥", "#FDE047", "#1E1B4B", "#FF5252"),
        SharedLanguageTitlePreset("te", "Telugu", "🌟", "కొత్త ఎపిసోడ్ 🔥", "#FFFFFF", "#172554", "#38BDF8"),
        SharedLanguageTitlePreset("ta", "Tamil", "🎞️", "புதிய படைப்பு ✨", "#FFFFFF", "#3B0764", "#F472B6"),
        SharedLanguageTitlePreset("ar", "Arabic", "🌙", "استوديو الإبداع ✨", "#FDE68A", "#064E3B", "#10B981"),
        SharedLanguageTitlePreset("zh", "Chinese", "🏮", "电影级剪辑 🎬", "#FEF08A", "#7F1D1D", "#F59E0B"),
        SharedLanguageTitlePreset("th", "Thai", "✨", "ตัดต่อระดับโปร 🎥", "#FFFFFF", "#1E293B", "#22D3EE"),
        SharedLanguageTitlePreset("ja", "Japanese", "🌸", "シネマ編集 🎬", "#FCE7F3", "#1F2937", "#EC4899"),
        SharedLanguageTitlePreset("ko", "Korean", "⚡", "프로 영상 편집 🔥", "#E0F2FE", "#0F172A", "#38BDF8"),
        SharedLanguageTitlePreset("es", "Spanish", "🔥", "EDICIÓN PRO 🎬", "#FFFFFF", "#7C2D12", "#FB923C"),
        SharedLanguageTitlePreset("fr", "French", "🎥", "MONTAGE CINÉMA ✨", "#FFFFFF", "#1E1B4B", "#818CF8"),
        SharedLanguageTitlePreset("de", "German", "⚡", "STUDIO SCHNITT 🎬", "#FDE047", "#18181B", "#C8FF00"),
        SharedLanguageTitlePreset("ru", "Russian", "🎞️", "КИНО МОНТАЖ ✨", "#FFFFFF", "#1E293B", "#EF4444")
    )

    val totalCreativeCount: Int
        get() = visualEffects.size + transitions.size + animations.size

    fun findEffectById(id: String?): SharedVisualEffect? =
        if (id.isNullOrBlank()) null else visualEffects.firstOrNull { it.id == id }

    fun findTransitionById(id: String?): SharedTransitionPreset? =
        if (id.isNullOrBlank()) null else transitions.firstOrNull { it.id == id }

    fun findAnimationById(id: String?): SharedAnimationPreset? =
        if (id.isNullOrBlank()) null else animations.firstOrNull { it.id == id }

    fun evaluateAnimation(animationId: String?, rawProgress: Float): SharedAnimationTransform {
        val p = rawProgress.coerceIn(0f, 1f)
        val easeOut = 1f - (1f - p) * (1f - p)
        val easeIn = p * p
        val wave = sin(p * 2.0 * PI).toFloat()
        return when (animationId) {
            // IN
            "anim_in_fade" -> SharedAnimationTransform(alpha = easeOut)
            "anim_in_pop" -> {
                val s = 0.25f + 0.75f * easeOut + sin(p * PI).toFloat() * 0.16f
                SharedAnimationTransform(alpha = (p * 2f).coerceIn(0f, 1f), scaleX = s, scaleY = s)
            }
            "anim_in_slide_up" -> SharedAnimationTransform(alpha = easeOut, translationYNorm = (1f - easeOut) * 0.9f)
            "anim_in_slide_left" -> SharedAnimationTransform(alpha = easeOut, translationXNorm = (1f - easeOut) * 0.95f)
            "anim_in_zoom_in" -> {
                val s = 1.65f - 0.65f * easeOut
                SharedAnimationTransform(alpha = easeOut, scaleX = s, scaleY = s)
            }
            "anim_in_spin" -> SharedAnimationTransform(
                alpha = easeOut,
                scaleX = 0.4f + 0.6f * easeOut,
                scaleY = 0.4f + 0.6f * easeOut,
                rotationDeg = -180f * (1f - easeOut)
            )
            "anim_in_drop" -> {
                val bounce = abs(sin(p * PI * 1.5)).toFloat() * (1f - p) * 0.35f
                SharedAnimationTransform(alpha = (p * 2.5f).coerceIn(0f, 1f), translationYNorm = -(1f - easeOut) * 0.9f - bounce)
            }
            "anim_in_swing" -> SharedAnimationTransform(alpha = easeOut, rotationDeg = (1f - easeOut) * -28f)

            // OUT
            "anim_out_fade" -> SharedAnimationTransform(alpha = 1f - easeIn)
            "anim_out_shrink" -> {
                val s = (1f - 0.8f * easeIn).coerceAtLeast(0.1f)
                SharedAnimationTransform(alpha = 1f - easeIn, scaleX = s, scaleY = s)
            }
            "anim_out_slide_down" -> SharedAnimationTransform(alpha = 1f - easeIn, translationYNorm = easeIn * 0.95f)
            "anim_out_slide_right" -> SharedAnimationTransform(alpha = 1f - easeIn, translationXNorm = easeIn * 0.95f)
            "anim_out_zoom_out" -> {
                val s = 1f + 0.7f * easeIn
                SharedAnimationTransform(alpha = 1f - easeIn, scaleX = s, scaleY = s)
            }
            "anim_out_spin" -> SharedAnimationTransform(
                alpha = 1f - easeIn,
                scaleX = (1f - 0.65f * easeIn).coerceAtLeast(0.2f),
                scaleY = (1f - 0.65f * easeIn).coerceAtLeast(0.2f),
                rotationDeg = 180f * easeIn
            )
            "anim_out_fly_up" -> SharedAnimationTransform(alpha = 1f - easeIn, translationYNorm = -easeIn * 0.95f)
            "anim_out_flip" -> SharedAnimationTransform(alpha = 1f - easeIn, rotationDeg = 32f * easeIn, scaleX = 1f - 0.3f * easeIn)

            // LOOP
            "anim_loop_pulse" -> {
                val s = 1f + 0.16f * sin(p * 2.0 * PI).toFloat()
                SharedAnimationTransform(scaleX = s, scaleY = s)
            }
            "anim_loop_float" -> SharedAnimationTransform(translationYNorm = 0.25f * wave)
            "anim_loop_rock" -> SharedAnimationTransform(rotationDeg = 16f * wave)
            "anim_loop_spin" -> SharedAnimationTransform(rotationDeg = p * 360f)
            "anim_loop_jitter" -> SharedAnimationTransform(
                translationXNorm = 0.14f * sin(p * 12.0 * PI).toFloat(),
                translationYNorm = 0.10f * cos(p * 10.0 * PI).toFloat()
            )
            "anim_loop_blink" -> SharedAnimationTransform(alpha = 0.35f + 0.65f * abs(cos(p * 3.0 * PI)).toFloat())
            "anim_loop_bounce" -> SharedAnimationTransform(translationYNorm = -0.32f * abs(sin(p * 2.0 * PI)).toFloat())
            "anim_loop_sway" -> SharedAnimationTransform(translationXNorm = 0.32f * wave)

            else -> SharedAnimationTransform()
        }
    }
}

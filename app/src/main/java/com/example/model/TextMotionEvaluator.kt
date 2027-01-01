package com.example.model

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Computed per-frame visual state for a text overlay motion preset.
 * Shared across Compose live preview, Compose preset cards, and Media3 export.
 */
data class TextMotionFrame(
    val alpha: Float = 1f,
    val offsetXFraction: Float = 0f,   // Fraction of stage width (-1..1)
    val offsetYFraction: Float = 0f,   // Fraction of stage height (-1..1)
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val letterSpacingSp: Float = 0f,
    val visibleCharCount: Int = Int.MAX_VALUE,
    val showCursor: Boolean = false
)

object TextMotionEvaluator {

    /**
     * Evaluates an entrance [TextMotionPreset] at normalized animation progress [rawProgress] in [0f..1f].
     */
    fun evaluate(
        preset: TextMotionPreset,
        fullText: String,
        rawProgress: Float
    ): TextMotionFrame {
        val t = rawProgress.coerceIn(0f, 1f)
        val totalChars = fullText.length.coerceAtLeast(1)

        return when (preset) {
            TextMotionPreset.NONE -> TextMotionFrame(visibleCharCount = totalChars)

            TextMotionPreset.TYPEWRITER -> {
                val count = (t * totalChars).roundToInt().coerceIn(if (t > 0.02f) 1 else 0, totalChars)
                val blinkPhase = ((t * 8f).toInt() % 2 == 0)
                TextMotionFrame(
                    alpha = 1f,
                    visibleCharCount = count,
                    showCursor = t < 0.99f && blinkPhase
                )
            }

            TextMotionPreset.FADE_IN -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = eased,
                    scale = 0.94f + 0.06f * eased,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SLIDE_UP -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.2f).coerceIn(0f, 1f),
                    offsetYFraction = (1f - eased) * 0.14f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SLIDE_LEFT -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.2f).coerceIn(0f, 1f),
                    offsetXFraction = (1f - eased) * 0.24f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.POP_SPRING -> {
                val springValue = if (t >= 0.999f) {
                    1f
                } else {
                    1f - exp(-6.2 * t).toFloat() * cos(11.5 * t).toFloat()
                }
                val s = (0.28f + 0.72f * springValue).coerceAtLeast(0.15f)
                TextMotionFrame(
                    alpha = (t * 4.5f).coerceIn(0f, 1f),
                    scale = s,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.TRACKING_EXPAND -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 1.6f).coerceIn(0f, 1f),
                    letterSpacingSp = (1f - eased) * 14f,
                    scale = 1.08f - 0.08f * eased,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.KINETIC_PULSE -> {
                val eased = easeOutCubic(t)
                val swing = sin(t * PI * 2.0).toFloat() * (1f - t) * 7f
                val pulseScale = 0.75f + 0.25f * eased + sin(t * PI).toFloat() * 0.10f * (1f - t)
                TextMotionFrame(
                    alpha = (t * 3.0f).coerceIn(0f, 1f),
                    scale = pulseScale,
                    rotationDegrees = swing,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.GLITCH_REVEAL -> {
                val jitter = if (t < 0.85f) {
                    sin(t * 95.0).toFloat() * (1f - t) * 0.045f
                } else 0f
                val blink = if (t < 0.65f && ((t * 18f).toInt() % 3 == 0)) 0.45f else 1f
                val count = (easeOutCubic((t * 1.15f).coerceIn(0f, 1f)) * totalChars)
                    .roundToInt().coerceIn(if (t > 0.02f) 1 else 0, totalChars)
                TextMotionFrame(
                    alpha = ((t * 2.8f).coerceIn(0f, 1f) * blink).coerceIn(0f, 1f),
                    offsetXFraction = jitter,
                    scale = 1f + (1f - t) * 0.04f,
                    visibleCharCount = count
                )
            }

            TextMotionPreset.WAVE_FLOAT -> {
                val eased = easeOutCubic(t)
                val bob = sin(t * PI * 2.5).toFloat() * (1f - eased * 0.6f) * 0.045f
                TextMotionFrame(
                    alpha = (t * 1.8f).coerceIn(0f, 1f),
                    offsetYFraction = (1f - eased) * 0.10f + bob,
                    rotationDegrees = sin(t * PI * 2.0).toFloat() * (1f - t) * 3.5f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.BOUNCE_DROP -> {
                val bounce = bounceOut(t)
                TextMotionFrame(
                    alpha = (t * 3.5f).coerceIn(0f, 1f),
                    offsetYFraction = -(1f - bounce) * 0.28f,
                    scale = 0.90f + 0.10f * bounce,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.BLUR_FOCUS -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = eased * eased * (3f - 2f * eased),
                    scale = 1.24f - 0.24f * eased,
                    letterSpacingSp = (1f - eased) * 8f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.FLIP_3D -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.4f).coerceIn(0f, 1f),
                    scale = (0.55f + 0.45f * eased).coerceAtLeast(0.2f),
                    rotationDegrees = (1f - eased) * -22f,
                    offsetYFraction = (1f - eased) * 0.08f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.CINEMATIC_ZOOM -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 1.5f).coerceIn(0f, 1f),
                    scale = 1.48f - 0.48f * eased,
                    letterSpacingSp = (1f - eased) * 10f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.STAMP_SLAM -> {
                val slam = (t * 1.35f).coerceIn(0f, 1f)
                val eased = easeOutCubic(slam)
                val rebound = if (t > 0.72f) sin((t - 0.72f) / 0.28f * PI).toFloat() * 0.08f else 0f
                TextMotionFrame(
                    alpha = (t * 6.0f).coerceIn(0f, 1f),
                    scale = (2.1f - 1.1f * eased + rebound).coerceAtLeast(0.85f),
                    rotationDegrees = (1f - eased) * -4.5f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.NEON_FLICKER -> {
                val flicker = when {
                    t < 0.14f -> 0.25f
                    t < 0.22f -> 0.95f
                    t < 0.30f -> 0.18f
                    t < 0.42f -> 0.88f
                    t < 0.50f -> 0.42f
                    else -> (0.75f + 0.25f * t).coerceIn(0f, 1f)
                }
                TextMotionFrame(
                    alpha = flicker,
                    scale = 0.96f + 0.04f * easeOutCubic(t),
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.WHIP_IN -> {
                val eased = easeOutCubic(t)
                val speed = 1f - eased
                TextMotionFrame(
                    alpha = (t * 3.8f).coerceIn(0f, 1f),
                    offsetXFraction = -speed * 0.48f,
                    rotationDegrees = -speed * 9f,
                    scale = 1f + speed * 0.12f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SPLIT_MASK -> {
                val eased = easeOutCubic(t)
                val count = (eased * totalChars).roundToInt().coerceIn(if (t > 0.04f) 1 else 0, totalChars)
                TextMotionFrame(
                    alpha = (t * 2.5f).coerceIn(0f, 1f),
                    letterSpacingSp = (1f - eased) * 18f,
                    scale = 0.88f + 0.12f * eased,
                    visibleCharCount = count
                )
            }

            TextMotionPreset.RUBBER_BAND -> {
                val stretch = sin(t * PI * 3.0).toFloat() * exp(-4.2 * t).toFloat()
                TextMotionFrame(
                    alpha = (t * 4.5f).coerceIn(0f, 1f),
                    scale = (1f + stretch * 0.42f).coerceIn(0.65f, 1.55f),
                    letterSpacingSp = (stretch * 9f).coerceAtLeast(-2f),
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.ROTATE_DROP -> {
                val bounce = bounceOut(t)
                val spin = (1f - easeOutCubic(t)) * 36f
                TextMotionFrame(
                    alpha = (t * 3.4f).coerceIn(0f, 1f),
                    offsetYFraction = -(1f - bounce) * 0.30f,
                    rotationDegrees = spin,
                    scale = 0.78f + 0.22f * bounce,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SWING_HINGE -> {
                val sway = sin(t * PI * 3.2).toFloat() * exp(-3.5 * t).toFloat() * 18f
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.8f).coerceIn(0f, 1f),
                    rotationDegrees = sway,
                    offsetYFraction = (1f - eased) * 0.08f,
                    scale = 0.90f + 0.10f * eased,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.ELASTIC_SLIDE_RIGHT -> {
                val spring = if (t >= 0.999f) 1f else 1f - exp(-5.6 * t).toFloat() * cos(10.5 * t).toFloat()
                TextMotionFrame(
                    alpha = (t * 3.0f).coerceIn(0f, 1f),
                    offsetXFraction = (1f - spring) * 0.36f,
                    rotationDegrees = (1f - spring) * 4.5f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.ZOOM_OUT_SLAM -> {
                val eased = easeOutCubic(t)
                val settle = if (t > 0.65f) sin((t - 0.65f) / 0.35f * PI).toFloat() * 0.06f else 0f
                TextMotionFrame(
                    alpha = (t * 5.0f).coerceIn(0f, 1f),
                    scale = (2.45f - 1.45f * eased - settle).coerceAtLeast(0.88f),
                    letterSpacingSp = (1f - eased) * 16f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SHUTTER_WIPE -> {
                val eased = easeOutCubic(t)
                val count = (easeOutCubic((t * 1.25f).coerceIn(0f, 1f)) * totalChars)
                    .roundToInt().coerceIn(if (t > 0.03f) 1 else 0, totalChars)
                TextMotionFrame(
                    alpha = (t * 3.2f).coerceIn(0f, 1f),
                    offsetXFraction = -(1f - eased) * 0.16f,
                    letterSpacingSp = (1f - eased) * 12f,
                    visibleCharCount = count
                )
            }

            TextMotionPreset.HEARTBEAT_POP -> {
                val beat1 = sin(((t / 0.45f).coerceIn(0f, 1f)) * PI).toFloat() * 0.22f
                val beat2 = if (t in 0.45f..0.92f) {
                    sin(((t - 0.45f) / 0.47f).coerceIn(0f, 1f) * PI).toFloat() * 0.14f
                } else 0f
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 4.0f).coerceIn(0f, 1f),
                    scale = (0.76f + 0.24f * eased + beat1 + beat2).coerceAtLeast(0.5f),
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.TILT_STOMP -> {
                val slam = easeOutCubic((t * 1.3f).coerceIn(0f, 1f))
                val wobble = sin(t * PI * 4.0).toFloat() * exp(-5.0 * t).toFloat() * 8f
                TextMotionFrame(
                    alpha = (t * 5.2f).coerceIn(0f, 1f),
                    scale = (1.85f - 0.85f * slam).coerceAtLeast(0.85f),
                    rotationDegrees = (1f - slam) * -14f + wobble,
                    offsetYFraction = (1f - slam) * -0.10f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.RIPPLE_CASCADE -> {
                val eased = easeOutCubic(t)
                val waveY = sin(t * PI * 3.0).toFloat() * (1f - eased * 0.7f) * 0.08f
                val waveRot = cos(t * PI * 2.5).toFloat() * (1f - t) * 5.5f
                val count = (eased * totalChars).roundToInt().coerceIn(if (t > 0.02f) 1 else 0, totalChars)
                TextMotionFrame(
                    alpha = (t * 2.2f).coerceIn(0f, 1f),
                    offsetYFraction = waveY + (1f - eased) * 0.08f,
                    rotationDegrees = waveRot,
                    letterSpacingSp = (1f - eased) * 6f,
                    visibleCharCount = count
                )
            }

            TextMotionPreset.FLASH_REVEAL -> {
                val flash = when {
                    t < 0.12f -> 0.15f
                    t < 0.24f -> 1.0f
                    t < 0.34f -> 0.28f
                    t < 0.46f -> 1.0f
                    else -> 1.0f
                }
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = flash,
                    scale = 1.28f - 0.28f * eased,
                    offsetXFraction = if (t < 0.35f) sin(t * 70.0).toFloat() * 0.025f else 0f,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.CURTAIN_SPREAD -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.0f).coerceIn(0f, 1f),
                    letterSpacingSp = (1f - eased) * 26f,
                    scale = 0.80f + 0.20f * eased,
                    visibleCharCount = totalChars
                )
            }

            TextMotionPreset.SPIRAL_IN -> {
                val eased = easeOutCubic(t)
                TextMotionFrame(
                    alpha = (t * 2.8f).coerceIn(0f, 1f),
                    scale = (0.25f + 0.75f * eased).coerceAtLeast(0.2f),
                    rotationDegrees = (1f - eased) * 180f,
                    visibleCharCount = totalChars
                )
            }
        }
    }

    /**
     * Evaluates an exit [TextMotionPreset] where [remainingFraction] runs from 1f (start of exit)
     * down to 0f (end of title clip).
     */
    fun evaluateExit(
        preset: TextMotionPreset,
        fullText: String,
        remainingFraction: Float
    ): TextMotionFrame {
        val p = remainingFraction.coerceIn(0f, 1f)
        val totalChars = fullText.length.coerceAtLeast(1)
        if (preset == TextMotionPreset.NONE || p >= 0.999f) {
            return TextMotionFrame(visibleCharCount = totalChars)
        }
        val outEased = 1f - easeOutCubic(p) // 0 at start of exit -> 1 at clip end
        return when (preset) {
            TextMotionPreset.NONE -> TextMotionFrame(visibleCharCount = totalChars)
            TextMotionPreset.FADE_IN -> TextMotionFrame(
                alpha = p,
                scale = 0.96f + 0.04f * p,
                visibleCharCount = totalChars
            )
            TextMotionPreset.SLIDE_UP -> TextMotionFrame(
                alpha = p,
                offsetYFraction = outEased * 0.14f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.SLIDE_LEFT -> TextMotionFrame(
                alpha = p,
                offsetXFraction = -outEased * 0.24f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.POP_SPRING -> TextMotionFrame(
                alpha = p,
                scale = (0.72f + 0.28f * p).coerceAtLeast(0.15f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.TRACKING_EXPAND -> TextMotionFrame(
                alpha = p,
                letterSpacingSp = outEased * 14f,
                scale = 1f + 0.06f * outEased,
                visibleCharCount = totalChars
            )
            TextMotionPreset.KINETIC_PULSE -> TextMotionFrame(
                alpha = p,
                scale = (0.82f + 0.18f * p).coerceAtLeast(0.15f),
                rotationDegrees = -outEased * 6f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.TYPEWRITER -> TextMotionFrame(
                alpha = (p * 3f).coerceIn(0f, 1f),
                visibleCharCount = (p * totalChars).roundToInt().coerceIn(0, totalChars),
                showCursor = p > 0.05f && ((p * 8f).toInt() % 2 == 0)
            )
            TextMotionPreset.GLITCH_REVEAL -> TextMotionFrame(
                alpha = if (((p * 14f).toInt() % 3 == 0) && p < 0.7f) p * 0.4f else p,
                offsetXFraction = sin(p * 85.0).toFloat() * outEased * 0.04f,
                visibleCharCount = (p * totalChars).roundToInt().coerceIn(0, totalChars)
            )
            TextMotionPreset.WAVE_FLOAT -> TextMotionFrame(
                alpha = p,
                offsetYFraction = -outEased * 0.10f + sin(p * PI * 2.0).toFloat() * 0.025f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.BOUNCE_DROP -> TextMotionFrame(
                alpha = p,
                offsetYFraction = outEased * 0.24f,
                scale = (0.85f + 0.15f * p).coerceAtLeast(0.2f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.BLUR_FOCUS -> TextMotionFrame(
                alpha = p * p,
                scale = 1f + outEased * 0.18f,
                letterSpacingSp = outEased * 8f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.FLIP_3D -> TextMotionFrame(
                alpha = p,
                scale = (0.65f + 0.35f * p).coerceAtLeast(0.2f),
                rotationDegrees = outEased * 22f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.CINEMATIC_ZOOM -> TextMotionFrame(
                alpha = p,
                scale = 1f + outEased * 0.35f,
                letterSpacingSp = outEased * 9f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.STAMP_SLAM -> TextMotionFrame(
                alpha = (p * 2.2f).coerceIn(0f, 1f),
                scale = (1f + outEased * 0.5f).coerceAtLeast(0.2f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.NEON_FLICKER -> TextMotionFrame(
                alpha = if ((p * 12f).toInt() % 2 == 0) p * 0.35f else p,
                visibleCharCount = totalChars
            )
            TextMotionPreset.WHIP_IN -> TextMotionFrame(
                alpha = p,
                offsetXFraction = outEased * 0.45f,
                rotationDegrees = outEased * 8f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.SPLIT_MASK -> TextMotionFrame(
                alpha = p,
                letterSpacingSp = outEased * 16f,
                visibleCharCount = (p * totalChars).roundToInt().coerceIn(0, totalChars)
            )
            TextMotionPreset.RUBBER_BAND -> TextMotionFrame(
                alpha = p,
                scale = (1f + sin(p * PI * 2.5).toFloat() * outEased * 0.28f).coerceAtLeast(0.5f),
                letterSpacingSp = outEased * 6f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.ROTATE_DROP -> TextMotionFrame(
                alpha = p,
                offsetYFraction = outEased * 0.28f,
                rotationDegrees = -outEased * 32f,
                scale = (0.78f + 0.22f * p).coerceAtLeast(0.2f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.SWING_HINGE -> TextMotionFrame(
                alpha = p,
                rotationDegrees = sin(p * PI * 2.0).toFloat() * outEased * 14f,
                offsetYFraction = outEased * 0.12f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.ELASTIC_SLIDE_RIGHT -> TextMotionFrame(
                alpha = p,
                offsetXFraction = -outEased * 0.36f,
                rotationDegrees = -outEased * 4f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.ZOOM_OUT_SLAM -> TextMotionFrame(
                alpha = (p * 2.0f).coerceIn(0f, 1f),
                scale = (1f + outEased * 0.65f).coerceAtLeast(0.2f),
                letterSpacingSp = outEased * 12f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.SHUTTER_WIPE -> TextMotionFrame(
                alpha = p,
                offsetXFraction = outEased * 0.18f,
                letterSpacingSp = outEased * 10f,
                visibleCharCount = (p * totalChars).roundToInt().coerceIn(0, totalChars)
            )
            TextMotionPreset.HEARTBEAT_POP -> TextMotionFrame(
                alpha = p,
                scale = (0.85f + 0.15f * p + sin(p * PI * 2.0).toFloat() * 0.08f).coerceAtLeast(0.4f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.TILT_STOMP -> TextMotionFrame(
                alpha = p,
                scale = (1f + outEased * 0.42f).coerceAtLeast(0.3f),
                rotationDegrees = outEased * 12f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.RIPPLE_CASCADE -> TextMotionFrame(
                alpha = p,
                offsetYFraction = -outEased * 0.10f + sin(p * PI * 2.0).toFloat() * 0.03f,
                visibleCharCount = (p * totalChars).roundToInt().coerceIn(0, totalChars)
            )
            TextMotionPreset.FLASH_REVEAL -> TextMotionFrame(
                alpha = if ((p * 10f).toInt() % 2 == 0) p * 0.25f else p,
                scale = 1f + outEased * 0.20f,
                visibleCharCount = totalChars
            )
            TextMotionPreset.CURTAIN_SPREAD -> TextMotionFrame(
                alpha = p,
                letterSpacingSp = outEased * 22f,
                scale = (0.82f + 0.18f * p).coerceAtLeast(0.3f),
                visibleCharCount = totalChars
            )
            TextMotionPreset.SPIRAL_IN -> TextMotionFrame(
                alpha = p,
                scale = (0.30f + 0.70f * p).coerceAtLeast(0.2f),
                rotationDegrees = -outEased * 180f,
                visibleCharCount = totalChars
            )
        }
    }

    /**
     * Evaluates a text overlay's combined entrance + exit animation state at [globalTimeMs].
     * Used identically by both Compose live preview and Media3 MP4 export for WYSIWYG parity.
     */
    fun evaluateAtTimelineMs(
        overlay: OverlayLayer,
        globalTimeMs: Long
    ): TextMotionFrame {
        val rawText = overlay.text.ifBlank { "Title" }
        val fullText = if (overlay.isUppercase) rawText.uppercase() else rawText
        val totalChars = fullText.length.coerceAtLeast(1)

        val entrance = if (overlay.textMotionPreset == TextMotionPreset.NONE) {
            TextMotionFrame(visibleCharCount = totalChars)
        } else {
            val duration = overlay.textMotionDurationMs
                .coerceIn(250L, overlay.durationMs.coerceAtLeast(300L))
            val localMs = (globalTimeMs - overlay.startTimeMs).coerceAtLeast(0L)
            val progress = (localMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            evaluate(
                preset = overlay.textMotionPreset,
                fullText = fullText,
                rawProgress = progress
            )
        }

        if (overlay.exitMotionPreset == TextMotionPreset.NONE) {
            return entrance
        }

        val exitDur = overlay.exitMotionDurationMs.coerceIn(150L, overlay.durationMs.coerceAtLeast(200L))
        val remaining = (overlay.endTimeMs - globalTimeMs).coerceAtLeast(0L)
        if (remaining >= exitDur) {
            return entrance
        }

        val exitFrame = evaluateExit(
            preset = overlay.exitMotionPreset,
            fullText = fullText,
            remainingFraction = (remaining.toFloat() / exitDur.toFloat()).coerceIn(0f, 1f)
        )

        return TextMotionFrame(
            alpha = (entrance.alpha * exitFrame.alpha).coerceIn(0f, 1f),
            offsetXFraction = entrance.offsetXFraction + exitFrame.offsetXFraction,
            offsetYFraction = entrance.offsetYFraction + exitFrame.offsetYFraction,
            scale = (entrance.scale * exitFrame.scale).coerceIn(0.15f, 4.0f),
            rotationDegrees = entrance.rotationDegrees + exitFrame.rotationDegrees,
            letterSpacingSp = entrance.letterSpacingSp + exitFrame.letterSpacingSp,
            visibleCharCount = minOf(entrance.visibleCharCount, exitFrame.visibleCharCount),
            showCursor = entrance.showCursor || exitFrame.showCursor
        )
    }

    fun sliceVisibleText(fullText: String, frame: TextMotionFrame): String {
        val base = fullText.ifBlank { "Title" }
        val count = frame.visibleCharCount.coerceIn(0, base.length)
        val sliced = base.substring(0, count)
        return if (frame.showCursor) "$sliced|" else sliced
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    private fun bounceOut(tRaw: Float): Float {
        val t = tRaw.coerceIn(0f, 1f)
        val n1 = 7.5625f
        val d1 = 2.75f
        return when {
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

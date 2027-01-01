package com.example.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Pure math helpers for PreviewStage overlay manipulation, dual-mode timeline scrubbing,
 * and full 14-type transition evaluation (shared between live preview and JVM tests).
 */
object OverlayGestureMath {
    const val FREE_PLACEMENT_MAX_OFFSET = 0.95f
    const val CENTER_SNAP_THRESHOLD = 0.018f

    /**
     * Converts a pan delta measured in a rotated & scaled overlay's local pointer space
     * back into unrotated, unscaled PreviewStage pixel deltas so dragging tracks the finger 1:1.
     */
    fun localPanToStageDelta(
        localDx: Float,
        localDy: Float,
        scale: Float,
        rotationDegrees: Float
    ): Pair<Float, Float> {
        val safeScale = scale.coerceAtLeast(0.05f)
        val rad = rotationDegrees * (PI / 180.0)
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val sx = localDx * safeScale
        val sy = localDy * safeScale
        val stageDx = sx * cosR - sy * sinR
        val stageDy = sx * sinR + sy * cosR
        return stageDx to stageDy
    }

    /**
     * Clamps normalized overlay offsets to allow free placement including partial off-screen framing.
     */
    fun clampFreePlacement(offset: Float): Float =
        offset.coerceIn(-FREE_PLACEMENT_MAX_OFFSET, FREE_PLACEMENT_MAX_OFFSET)
}

object TimelineScrubMath {
    fun scrollPxToMs(scrollPx: Int, pxPerMs: Float, maxDurationMs: Long): Long {
        if (pxPerMs <= 0f || maxDurationMs <= 0L) return 0L
        return (scrollPx.toFloat() / pxPerMs).roundToLong().coerceIn(0L, maxDurationMs)
    }

    fun msToScrollPx(timeMs: Long, pxPerMs: Float): Int {
        if (pxPerMs <= 0f) return 0
        return (timeMs.coerceAtLeast(0L).toFloat() * pxPerMs).roundToInt().coerceAtLeast(0)
    }

    fun applyDragDeltaMs(currentMsFloat: Float, dragPx: Float, pxPerMs: Float, maxDurationMs: Long): Float {
        if (pxPerMs <= 0f || maxDurationMs <= 0L) return 0f
        return (currentMsFloat + dragPx / pxPerMs).coerceIn(0f, maxDurationMs.toFloat())
    }
}

/**
 * Computed visual parameters for the live main clip and partner transition layer
 * across a transition seam (`progress` in `0f..1f`, cut occurs at `0.5f`).
 */
data class TransitionVisualState(
    val activeAlpha: Float = 1f,
    val partnerAlpha: Float = 0f,
    val activeTranslationXFrac: Float = 0f,
    val activeTranslationYFrac: Float = 0f,
    val partnerTranslationXFrac: Float = 0f,
    val partnerTranslationYFrac: Float = 0f,
    val activeScaleX: Float = 1f,
    val activeScaleY: Float = 1f,
    val partnerScale: Float = 1f,
    val activeRotationDegrees: Float = 0f,
    val partnerRotationDegrees: Float = 0f,
    val wipeClipStartFrac: Float = 0f,
    val wipeClipEndFrac: Float = 1f,
    val wipeClipTopFrac: Float = 0f,
    val wipeClipBottomFrac: Float = 1f,
    val dipBlackAlpha: Float = 0f,
    val dipWhiteAlpha: Float = 0f,
    val dipGoldAlpha: Float = 0f,
    val blurStreakStrength: Float = 0f,
    val whipStreakStrength: Float = 0f,
    val glitchStrength: Float = 0f,
    val glitchPhase: Float = 0f,
    val filmBurnStrength: Float = 0f,
    val lightLeakStrength: Float = 0f,
    val prismFlareStrength: Float = 0f,
    val shapeRevealProgress: Float = 1f,
    val showPartnerBehind: Boolean = false
)

object TransitionVisualEvaluator {

    private fun smoothStep(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        return c * c * (3f - 2f * c)
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    private fun seamBell(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (1f - abs(p - 0.5f) * 2f).coerceIn(0f, 1f)
    }

    fun evaluate(
        type: TransitionType,
        rawProgress: Float,
        easing: TransitionEasing = TransitionEasing.EASE_IN_OUT,
        isOpening: Boolean = false
    ): TransitionVisualState {
        val p = rawProgress.coerceIn(0f, 1f)
        if (type == TransitionType.NONE) return TransitionVisualState()

        val eased = easing.evaluate(p)
        val clampedE = eased.coerceIn(0f, 1f)
        if (isOpening) {
            val inv = (1f - clampedE).coerceIn(0f, 1f)
            return when (type.category) {
                TransitionCategory.FADE -> when (type) {
                    TransitionType.DIP_TO_WHITE,
                    TransitionType.LUMA_FADE,
                    TransitionType.FLASH_STROBE -> TransitionVisualState(dipWhiteAlpha = inv)
                    TransitionType.DIP_TO_GOLD,
                    TransitionType.CROSS_DISSOLVE_WARM -> TransitionVisualState(dipGoldAlpha = inv * 0.85f, dipBlackAlpha = inv * 0.25f)
                    else -> TransitionVisualState(dipBlackAlpha = inv)
                }
                TransitionCategory.SLIDE -> when (type) {
                    TransitionType.SLIDE_LEFT, TransitionType.PUSH_LEFT -> TransitionVisualState(activeTranslationXFrac = 1f - eased, dipBlackAlpha = inv * 0.2f)
                    TransitionType.SLIDE_RIGHT, TransitionType.PUSH_RIGHT -> TransitionVisualState(activeTranslationXFrac = -(1f - eased), dipBlackAlpha = inv * 0.2f)
                    TransitionType.SLIDE_UP, TransitionType.PUSH_UP -> TransitionVisualState(activeTranslationYFrac = 1f - eased, dipBlackAlpha = inv * 0.2f)
                    else -> TransitionVisualState(activeTranslationYFrac = -(1f - eased), dipBlackAlpha = inv * 0.2f)
                }
                TransitionCategory.ZOOM -> {
                    val s = if (type == TransitionType.ZOOM_OUT) (0.72f + 0.28f * eased) else (1.38f - 0.38f * eased)
                    val rot = when (type) {
                        TransitionType.ZOOM_ROTATE_IN -> -inv * 24f
                        TransitionType.ZOOM_ROTATE_OUT -> inv * 24f
                        else -> 0f
                    }
                    TransitionVisualState(
                        activeScaleX = s.coerceAtLeast(0.4f),
                        activeScaleY = s.coerceAtLeast(0.4f),
                        activeRotationDegrees = rot,
                        dipBlackAlpha = inv
                    )
                }
                TransitionCategory.WIPE, TransitionCategory.SHAPE -> when (type) {
                    TransitionType.WIPE_LEFT -> TransitionVisualState(wipeClipStartFrac = inv, wipeClipEndFrac = 1f, dipBlackAlpha = inv * 0.35f)
                    TransitionType.WIPE_UP -> TransitionVisualState(wipeClipTopFrac = inv, wipeClipBottomFrac = 1f, dipBlackAlpha = inv * 0.35f)
                    TransitionType.WIPE_DOWN -> TransitionVisualState(wipeClipTopFrac = 0f, wipeClipBottomFrac = clampedE, dipBlackAlpha = inv * 0.35f)
                    TransitionType.BARN_DOOR_OPEN, TransitionType.SPLIT_HORIZONTAL -> TransitionVisualState(
                        wipeClipStartFrac = 0.5f - clampedE * 0.5f,
                        wipeClipEndFrac = 0.5f + clampedE * 0.5f,
                        dipBlackAlpha = inv * 0.3f
                    )
                    TransitionType.BARN_DOOR_CLOSE, TransitionType.SPLIT_VERTICAL -> TransitionVisualState(
                        wipeClipTopFrac = 0.5f - clampedE * 0.5f,
                        wipeClipBottomFrac = 0.5f + clampedE * 0.5f,
                        dipBlackAlpha = inv * 0.3f
                    )
                    else -> TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = clampedE,
                        shapeRevealProgress = clampedE,
                        dipBlackAlpha = inv * 0.45f
                    )
                }
                TransitionCategory.SPIN_3D -> TransitionVisualState(
                    activeRotationDegrees = when (type) {
                        TransitionType.WHIRL_SPIN_CW -> -inv * 160f
                        TransitionType.WHIRL_SPIN_CCW -> inv * 160f
                        else -> 0f
                    },
                    activeScaleX = if (type == TransitionType.FLIP_HORIZONTAL) (0.08f + 0.92f * clampedE) else (0.86f + 0.14f * clampedE),
                    activeScaleY = if (type == TransitionType.FLIP_VERTICAL) (0.08f + 0.92f * clampedE) else 1f,
                    dipBlackAlpha = inv * 0.85f
                )
                TransitionCategory.GLITCH -> TransitionVisualState(
                    activeTranslationXFrac = ((((p * 16f).toInt() % 5) - 2) * 0.03f * inv),
                    glitchStrength = inv,
                    glitchPhase = p,
                    dipBlackAlpha = inv * 0.7f
                )
                else -> TransitionVisualState(
                    lightLeakStrength = if (type == TransitionType.FILM_BURN) 0f else inv * 0.75f,
                    filmBurnStrength = if (type == TransitionType.FILM_BURN) inv * 0.85f else 0f,
                    blurStreakStrength = if (type == TransitionType.DIRECTIONAL_BLUR || type == TransitionType.CROSS_BLUR) inv * 0.7f else 0f,
                    whipStreakStrength = if (type == TransitionType.WHIP_PAN || type == TransitionType.WHIP_PAN_UP) inv * 0.7f else 0f,
                    dipBlackAlpha = inv * 0.65f
                )
            }
        }

        val inIncomingHalf = p >= 0.5f
        val bell = seamBell(p)

        return when (type) {
            TransitionType.NONE -> TransitionVisualState()

            TransitionType.CROSSFADE -> {
                val blend = clampedE
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeAlpha = (1f - blend).coerceIn(0f, 1f),
                        partnerAlpha = blend,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeAlpha = blend,
                        partnerAlpha = (1f - blend).coerceIn(0f, 1f),
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.CROSS_DISSOLVE_WARM -> {
                val blend = clampedE
                val b = smoothStep(bell)
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend) else blend,
                    partnerAlpha = if (!inIncomingHalf) blend else (1f - blend),
                    lightLeakStrength = b * 0.45f,
                    glitchPhase = p,
                    showPartnerBehind = true
                )
            }

            TransitionType.DIP_TO_BLACK -> TransitionVisualState(
                dipBlackAlpha = smoothStep(bell)
            )

            TransitionType.DIP_TO_WHITE -> TransitionVisualState(
                dipWhiteAlpha = smoothStep(bell)
            )

            TransitionType.DIP_TO_GOLD -> TransitionVisualState(
                dipGoldAlpha = smoothStep(bell)
            )

            TransitionType.LUMA_FADE -> {
                val b = smoothStep(bell)
                val blend = clampedE
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend * 0.7f) else (0.3f + blend * 0.7f),
                    partnerAlpha = if (!inIncomingHalf) blend * 0.7f else (1f - blend) * 0.7f,
                    dipWhiteAlpha = b * 0.55f,
                    showPartnerBehind = true
                )
            }

            TransitionType.FLASH_STROBE -> {
                val b = smoothStep(bell)
                val strobe = if (((p * 16f).toInt() % 2) == 0) b * 0.92f else b * 0.28f
                TransitionVisualState(
                    dipWhiteAlpha = strobe,
                    activeScaleX = 1f + 0.04f * b,
                    activeScaleY = 1f + 0.04f * b
                )
            }

            // Slides & Pushes
            TransitionType.SLIDE_LEFT, TransitionType.PUSH_LEFT -> {
                val e = eased
                val pushFactor = if (type == TransitionType.PUSH_LEFT) 1f else 0.72f
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeTranslationXFrac = -e * pushFactor,
                        partnerTranslationXFrac = 1f - e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeTranslationXFrac = 1f - e,
                        partnerTranslationXFrac = -e * pushFactor,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.SLIDE_RIGHT, TransitionType.PUSH_RIGHT -> {
                val e = eased
                val pushFactor = if (type == TransitionType.PUSH_RIGHT) 1f else 0.72f
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeTranslationXFrac = e * pushFactor,
                        partnerTranslationXFrac = -(1f - e),
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeTranslationXFrac = -(1f - e),
                        partnerTranslationXFrac = e * pushFactor,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.SLIDE_UP, TransitionType.PUSH_UP -> {
                val e = eased
                val pushFactor = if (type == TransitionType.PUSH_UP) 1f else 0.72f
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeTranslationYFrac = -e * pushFactor,
                        partnerTranslationYFrac = 1f - e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeTranslationYFrac = 1f - e,
                        partnerTranslationYFrac = -e * pushFactor,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.SLIDE_DOWN, TransitionType.PUSH_DOWN -> {
                val e = eased
                val pushFactor = if (type == TransitionType.PUSH_DOWN) 1f else 0.72f
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeTranslationYFrac = e * pushFactor,
                        partnerTranslationYFrac = -(1f - e),
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeTranslationYFrac = -(1f - e),
                        partnerTranslationYFrac = e * pushFactor,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            // Zoom family
            TransitionType.ZOOM_IN, TransitionType.ZOOM_PUNCH -> {
                val boost = if (type == TransitionType.ZOOM_PUNCH) 0.65f else 0.38f
                if (!inIncomingHalf) {
                    val t = smoothStep(p * 2f)
                    TransitionVisualState(
                        activeScaleX = 1f + boost * t,
                        activeScaleY = 1f + boost * t,
                        activeAlpha = (1f - t * 0.45f).coerceIn(0f, 1f),
                        partnerAlpha = t * 0.45f,
                        partnerScale = 0.85f + 0.15f * t,
                        blurStreakStrength = if (type == TransitionType.ZOOM_PUNCH) smoothStep(bell) * 0.55f else 0f,
                        showPartnerBehind = true
                    )
                } else {
                    val t = easeOutCubic((p - 0.5f) * 2f)
                    TransitionVisualState(
                        activeScaleX = (1f + boost * 0.85f) - boost * 0.85f * t,
                        activeScaleY = (1f + boost * 0.85f) - boost * 0.85f * t,
                        activeAlpha = (0.55f + 0.45f * t).coerceIn(0f, 1f),
                        partnerAlpha = (1f - t) * 0.45f,
                        partnerScale = 1f + boost,
                        blurStreakStrength = if (type == TransitionType.ZOOM_PUNCH) smoothStep(bell) * 0.55f else 0f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.ZOOM_OUT -> {
                if (!inIncomingHalf) {
                    val t = smoothStep(p * 2f)
                    TransitionVisualState(
                        activeScaleX = 1f - 0.34f * t,
                        activeScaleY = 1f - 0.34f * t,
                        activeAlpha = (1f - t * 0.5f).coerceIn(0f, 1f),
                        partnerAlpha = t * 0.65f,
                        partnerScale = 1.32f - 0.16f * t,
                        showPartnerBehind = true
                    )
                } else {
                    val t = easeOutCubic((p - 0.5f) * 2f)
                    TransitionVisualState(
                        activeScaleX = 0.72f + 0.28f * t,
                        activeScaleY = 0.72f + 0.28f * t,
                        activeAlpha = (0.5f + 0.5f * t).coerceIn(0f, 1f),
                        partnerAlpha = (1f - t) * 0.45f,
                        partnerScale = 0.66f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.ZOOM_ROTATE_IN -> {
                val b = smoothStep(bell)
                val rot = if (!inIncomingHalf) smoothStep(p * 2f) * 28f else -(1f - easeOutCubic((p - 0.5f) * 2f)) * 28f
                TransitionVisualState(
                    activeScaleX = 1f + 0.44f * b,
                    activeScaleY = 1f + 0.44f * b,
                    activeRotationDegrees = rot,
                    activeAlpha = if (!inIncomingHalf) (1f - b * 0.45f) else (0.55f + (1f - b) * 0.45f),
                    partnerAlpha = b * 0.5f,
                    showPartnerBehind = true
                )
            }

            TransitionType.ZOOM_ROTATE_OUT -> {
                val b = smoothStep(bell)
                val rot = if (!inIncomingHalf) -smoothStep(p * 2f) * 28f else (1f - easeOutCubic((p - 0.5f) * 2f)) * 28f
                TransitionVisualState(
                    activeScaleX = (1f - 0.32f * b).coerceAtLeast(0.55f),
                    activeScaleY = (1f - 0.32f * b).coerceAtLeast(0.55f),
                    activeRotationDegrees = rot,
                    activeAlpha = if (!inIncomingHalf) (1f - b * 0.45f) else (0.55f + (1f - b) * 0.45f),
                    partnerAlpha = b * 0.5f,
                    showPartnerBehind = true
                )
            }

            // 3D & Spin pack
            TransitionType.WHIRL_SPIN_CW, TransitionType.WHIRL_SPIN_CCW -> {
                val dir = if (type == TransitionType.WHIRL_SPIN_CW) 1f else -1f
                val b = smoothStep(bell)
                val angle = if (!inIncomingHalf) {
                    smoothStep(p * 2f) * 180f * dir
                } else {
                    -(1f - easeOutCubic((p - 0.5f) * 2f)) * 180f * dir
                }
                TransitionVisualState(
                    activeRotationDegrees = angle,
                    activeScaleX = 1f + 0.18f * b,
                    activeScaleY = 1f + 0.18f * b,
                    activeAlpha = (1f - b * 0.35f).coerceIn(0.2f, 1f),
                    partnerAlpha = b * 0.45f,
                    blurStreakStrength = b * 0.45f,
                    showPartnerBehind = true
                )
            }

            TransitionType.FLIP_HORIZONTAL -> {
                val b = smoothStep(bell)
                val sx = (1f - b * 0.96f).coerceAtLeast(0.04f)
                TransitionVisualState(
                    activeScaleX = sx,
                    activeScaleY = 1f - b * 0.08f,
                    partnerAlpha = if (b > 0.7f) 0.45f else 0f,
                    showPartnerBehind = true
                )
            }

            TransitionType.FLIP_VERTICAL -> {
                val b = smoothStep(bell)
                val sy = (1f - b * 0.96f).coerceAtLeast(0.04f)
                TransitionVisualState(
                    activeScaleX = 1f - b * 0.08f,
                    activeScaleY = sy,
                    partnerAlpha = if (b > 0.7f) 0.45f else 0f,
                    showPartnerBehind = true
                )
            }

            TransitionType.CUBE_ROTATE -> {
                val e = smoothStep(p)
                val b = smoothStep(bell)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        activeTranslationXFrac = -e * 0.85f,
                        activeScaleX = (1f - e * 0.48f).coerceAtLeast(0.35f),
                        activeScaleY = 1f - b * 0.12f,
                        partnerTranslationXFrac = (1f - e) * 0.85f,
                        partnerAlpha = 1f,
                        partnerScale = 0.78f + 0.22f * e,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        activeTranslationXFrac = (1f - e) * 0.85f,
                        activeScaleX = (0.52f + e * 0.48f).coerceAtMost(1f),
                        activeScaleY = 1f - b * 0.12f,
                        partnerTranslationXFrac = -e * 0.85f,
                        partnerAlpha = (1f - e).coerceIn(0f, 1f),
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.PAGE_CURL -> {
                val e = smoothStep(p)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = (1f - e).coerceIn(0.01f, 1f),
                        activeRotationDegrees = -e * 8f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = (1f - e).coerceIn(0f, 0.99f),
                        wipeClipEndFrac = 1f,
                        activeRotationDegrees = (1f - e) * 8f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            // Wipes (Horizontal, Vertical, Barn Door, Split, Diagonal)
            TransitionType.WIPE_RIGHT -> {
                val e = clampedE
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = e,
                        wipeClipEndFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WIPE_LEFT -> {
                val e = clampedE
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = 1f - e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = 1f - e,
                        wipeClipEndFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WIPE_UP -> {
                val e = clampedE
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipTopFrac = 0f,
                        wipeClipBottomFrac = 1f - e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipTopFrac = 1f - e,
                        wipeClipBottomFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WIPE_DOWN -> {
                val e = clampedE
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipTopFrac = e,
                        wipeClipBottomFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipTopFrac = 0f,
                        wipeClipBottomFrac = e,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WIPE_DIAGONAL_TL -> {
                val e = smoothStep(p)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = e * 0.85f,
                        wipeClipEndFrac = 1f,
                        wipeClipTopFrac = e * 0.45f,
                        wipeClipBottomFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = e,
                        wipeClipTopFrac = 0f,
                        wipeClipBottomFrac = (0.35f + e * 0.65f).coerceAtMost(1f),
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WIPE_DIAGONAL_BR -> {
                val e = smoothStep(p)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = 0f,
                        wipeClipEndFrac = 1f - e * 0.85f,
                        wipeClipTopFrac = 0f,
                        wipeClipBottomFrac = 1f - e * 0.45f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = 1f - e,
                        wipeClipEndFrac = 1f,
                        wipeClipTopFrac = (1f - (0.35f + e * 0.65f)).coerceAtLeast(0f),
                        wipeClipBottomFrac = 1f,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.BARN_DOOR_OPEN, TransitionType.SPLIT_HORIZONTAL -> {
                val e = smoothStep(p)
                val half = (e * 0.5f).coerceIn(0f, 0.5f)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipStartFrac = half,
                        wipeClipEndFrac = 1f - half,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipStartFrac = 0.5f - half,
                        wipeClipEndFrac = 0.5f + half,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.BARN_DOOR_CLOSE, TransitionType.SPLIT_VERTICAL -> {
                val e = smoothStep(p)
                val half = (e * 0.5f).coerceIn(0f, 0.5f)
                if (!inIncomingHalf) {
                    TransitionVisualState(
                        wipeClipTopFrac = half,
                        wipeClipBottomFrac = 1f - half,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                } else {
                    TransitionVisualState(
                        wipeClipTopFrac = 0.5f - half,
                        wipeClipBottomFrac = 0.5f + half,
                        partnerAlpha = 1f,
                        showPartnerBehind = true
                    )
                }
            }

            // Cinema FX & Light
            TransitionType.DIRECTIONAL_BLUR, TransitionType.CROSS_BLUR -> {
                val b = smoothStep(bell)
                val blend = smoothStep(p)
                val xShift = if (type == TransitionType.CROSS_BLUR) 0f else (if (!inIncomingHalf) -0.08f else 0.08f) * b
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend * 0.55f) else (0.45f + blend * 0.55f),
                    partnerAlpha = if (!inIncomingHalf) blend * 0.55f else (1f - blend) * 0.55f,
                    activeScaleX = 1f + (if (type == TransitionType.CROSS_BLUR) 0.14f else 0.28f) * b,
                    activeScaleY = 1f + (if (type == TransitionType.CROSS_BLUR) 0.14f else -0.04f) * b,
                    activeTranslationXFrac = xShift,
                    blurStreakStrength = b,
                    showPartnerBehind = true
                )
            }

            TransitionType.WHIP_PAN -> {
                val b = smoothStep(bell)
                if (!inIncomingHalf) {
                    val t = p * 2f
                    val accel = t * t * t
                    TransitionVisualState(
                        activeTranslationXFrac = -accel * 0.95f,
                        activeScaleX = 1f + 0.35f * b,
                        partnerTranslationXFrac = 1f - accel * 0.95f,
                        partnerAlpha = 1f,
                        whipStreakStrength = b,
                        showPartnerBehind = true
                    )
                } else {
                    val t = (p - 0.5f) * 2f
                    val decel = 1f - (1f - t) * (1f - t) * (1f - t)
                    TransitionVisualState(
                        activeTranslationXFrac = (1f - decel) * 0.95f,
                        activeScaleX = 1f + 0.35f * b,
                        partnerTranslationXFrac = -decel * 0.95f,
                        partnerAlpha = (1f - decel).coerceIn(0f, 1f),
                        whipStreakStrength = b,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.WHIP_PAN_UP -> {
                val b = smoothStep(bell)
                if (!inIncomingHalf) {
                    val t = p * 2f
                    val accel = t * t * t
                    TransitionVisualState(
                        activeTranslationYFrac = -accel * 0.95f,
                        activeScaleY = 1f + 0.32f * b,
                        partnerTranslationYFrac = 1f - accel * 0.95f,
                        partnerAlpha = 1f,
                        whipStreakStrength = b,
                        showPartnerBehind = true
                    )
                } else {
                    val t = (p - 0.5f) * 2f
                    val decel = 1f - (1f - t) * (1f - t) * (1f - t)
                    TransitionVisualState(
                        activeTranslationYFrac = (1f - decel) * 0.95f,
                        activeScaleY = 1f + 0.32f * b,
                        partnerTranslationYFrac = -decel * 0.95f,
                        partnerAlpha = (1f - decel).coerceIn(0f, 1f),
                        whipStreakStrength = b,
                        showPartnerBehind = true
                    )
                }
            }

            TransitionType.FILM_BURN -> {
                val b = smoothStep(bell)
                val blend = smoothStep(p)
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend * 0.35f) else (0.65f + blend * 0.35f),
                    partnerAlpha = if (!inIncomingHalf) blend * 0.35f else (1f - blend) * 0.35f,
                    activeScaleX = 1f + 0.05f * b,
                    activeScaleY = 1f + 0.05f * b,
                    filmBurnStrength = b,
                    showPartnerBehind = true
                )
            }

            TransitionType.LIGHT_LEAK -> {
                val b = smoothStep(bell)
                val blend = smoothStep(p)
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend * 0.4f) else (0.6f + blend * 0.4f),
                    partnerAlpha = if (!inIncomingHalf) blend * 0.4f else (1f - blend) * 0.4f,
                    lightLeakStrength = b,
                    glitchPhase = p,
                    showPartnerBehind = true
                )
            }

            TransitionType.PRISM_FLARE, TransitionType.ANAMORPHIC_STREAK -> {
                val b = smoothStep(bell)
                val blend = smoothStep(p)
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - blend * 0.42f) else (0.58f + blend * 0.42f),
                    partnerAlpha = if (!inIncomingHalf) blend * 0.42f else (1f - blend) * 0.42f,
                    activeScaleX = 1f + 0.08f * b,
                    activeScaleY = 1f + 0.04f * b,
                    prismFlareStrength = b,
                    lightLeakStrength = b * 0.55f,
                    glitchPhase = p,
                    showPartnerBehind = true
                )
            }

            // Glitch & Cyber
            TransitionType.GLITCH,
            TransitionType.VHS_STATIC,
            TransitionType.RGB_SPLIT,
            TransitionType.PIXEL_MELT,
            TransitionType.CYBER_SCANLINE -> {
                val b = smoothStep(bell)
                val freq = when (type) {
                    TransitionType.VHS_STATIC -> 22f
                    TransitionType.RGB_SPLIT -> 10f
                    TransitionType.PIXEL_MELT -> 8f
                    TransitionType.CYBER_SCANLINE -> 18f
                    else -> 14f
                }
                val step = ((p * freq).toInt() % 5) - 2
                val jitterX = step * (if (type == TransitionType.RGB_SPLIT) 0.045f else 0.032f) * b
                val jitterY = if (type == TransitionType.PIXEL_MELT) b * 0.08f else 0f
                TransitionVisualState(
                    activeTranslationXFrac = jitterX,
                    activeTranslationYFrac = jitterY,
                    activeScaleX = 1f + 0.06f * b,
                    activeScaleY = 1f + 0.03f * b,
                    glitchStrength = b,
                    glitchPhase = p,
                    partnerAlpha = if (b > 0.30f) b * 0.42f else 0f,
                    showPartnerBehind = true
                )
            }

            // Shape & Iris Wipes
            TransitionType.IRIS_CIRCLE,
            TransitionType.DIAMOND_WIPE,
            TransitionType.HEART_WIPE,
            TransitionType.STARBURST_WIPE -> {
                val e = smoothStep(p)
                val b = smoothStep(bell)
                TransitionVisualState(
                    activeAlpha = if (!inIncomingHalf) (1f - e * 0.65f).coerceIn(0.15f, 1f) else (0.35f + e * 0.65f).coerceIn(0.15f, 1f),
                    partnerAlpha = if (!inIncomingHalf) e else (1f - e),
                    activeScaleX = 1f + 0.06f * b,
                    activeScaleY = 1f + 0.06f * b,
                    shapeRevealProgress = e,
                    showPartnerBehind = true
                )
            }
        }
    }
}

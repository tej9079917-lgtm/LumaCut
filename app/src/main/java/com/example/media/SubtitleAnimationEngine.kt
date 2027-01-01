package com.example.media

import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import com.example.model.KeyframeEasing
import com.example.model.SubtitleKeyframe
import com.example.model.SubtitleTransitionType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Evaluated transform and visual state of a [CaptionClip] at a specific timeline timestamp.
 */
data class SubtitleAnimFrame(
    val translateXPx: Float = 0f,
    val translateYPx: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val rotationDeg: Float = 0f,
    val rotationXDeg: Float = 0f,
    val alpha: Float = 1f,
    val blurRadiusDp: Float = 0f,
    val visibleCharFraction: Float = 1f,
    val glitchOffsetPx: Float = 0f
)

/**
 * Deterministic keyframe and entrance/exit animation evaluator for [CaptionClip].
 * Supports 16 distinct entrance & exit presets, 8 easing curves, and arbitrary user keyframes.
 */
object SubtitleAnimationEngine {

    fun applyEasing(tRaw: Float, easing: KeyframeEasing): Float {
        val t = tRaw.coerceIn(0f, 1f)
        return when (easing) {
            KeyframeEasing.LINEAR -> t
            KeyframeEasing.EASE_IN -> t * t * t
            KeyframeEasing.EASE_OUT -> 1f - (1f - t).pow(3f)
            KeyframeEasing.EASE_IN_OUT ->
                if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3f) / 2f
            KeyframeEasing.BEZIER -> {
                // Smooth cinematic cubic ease-out-back-lite
                val inv = 1f - t
                3f * inv * inv * t * 0.15f + 3f * inv * t * t * 1.0f + t * t * t
            }
            KeyframeEasing.SPRING -> {
                if (t <= 0f) 0f
                else if (t >= 1f) 1f
                else (1f - exp(-6.5f * t) * cos(12.5f * t)).coerceIn(0f, 1.22f)
            }
            KeyframeEasing.BOUNCE -> bounceOut(t)
            KeyframeEasing.HOLD -> if (t >= 1f) 1f else 0f
        }
    }

    private fun bounceOut(t: Float): Float {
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

    /**
     * Evaluates the composite animation frame combining:
     * 1) Entrance transition (0 .. entranceDurationMs)
     * 2) Exit transition (duration - exitDurationMs .. duration)
     * 3) Custom user keyframes (interpolated across normalized caption lifetime 0..1)
     */
    fun evaluate(
        caption: CaptionClip,
        playheadMs: Long,
        stageWidthPx: Float,
        stageHeightPx: Float
    ): SubtitleAnimFrame {
        val duration = caption.durationMs.coerceAtLeast(250L)
        val localMs = (playheadMs - caption.startTimeMs).coerceIn(0L, duration)
        val normTime = (localMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

        // Legacy fallback if entranceAnimation is NONE and user picked POP_IN/SLIDE_UP
        val effectiveIn = if (caption.entranceAnimation == SubtitleTransitionType.NONE) {
            when (caption.animationPreset) {
                CaptionAnimationPreset.POP_IN,
                CaptionAnimationPreset.BOX_POP -> SubtitleTransitionType.POP
                CaptionAnimationPreset.SLIDE_UP -> SubtitleTransitionType.SLIDE_UP
                CaptionAnimationPreset.SLIDE_RISE -> SubtitleTransitionType.WAVE_RISE
                CaptionAnimationPreset.TYPE_REVEAL -> SubtitleTransitionType.TYPEWRITER
                CaptionAnimationPreset.SHAKE_HYPE -> SubtitleTransitionType.GLITCH_RGB
                CaptionAnimationPreset.SOFT_FADE,
                CaptionAnimationPreset.CINEMA_SUB -> SubtitleTransitionType.FADE
                CaptionAnimationPreset.WORD_GLOW -> SubtitleTransitionType.ZOOM_IN
                CaptionAnimationPreset.KARAOKE_FILL -> SubtitleTransitionType.FADE
                else -> SubtitleTransitionType.NONE
            }
        } else {
            caption.entranceAnimation
        }

        val halfDur = (duration / 2L).coerceAtLeast(80L)
        val inDur = caption.entranceDurationMs.coerceIn(80L, 1500L).coerceAtMost(halfDur)
        val outDur = caption.exitDurationMs.coerceIn(80L, 1500L).coerceAtMost(halfDur)

        var tx = 0f
        var ty = 0f
        var sx = 1f
        var sy = 1f
        var rotZ = 0f
        var rotX = 0f
        var alpha = 1f
        var blurDp = 0f
        var charFrac = 1f
        var glitchPx = 0f

        // 1. Entrance phase: p goes 0 (hidden/start) -> 1 (settled)
        if (effectiveIn != SubtitleTransitionType.NONE && localMs < inDur) {
            val rawP = (localMs.toFloat() / inDur.toFloat()).coerceIn(0f, 1f)
            val eased = applyEasing(rawP, caption.animationEasing)
            val f = evalTransition(
                type = effectiveIn,
                progress = eased,
                rawProgress = rawP,
                isExit = false,
                stageW = stageWidthPx,
                stageH = stageHeightPx
            )
            tx += f.translateXPx
            ty += f.translateYPx
            sx *= f.scaleX
            sy *= f.scaleY
            rotZ += f.rotationDeg
            rotX += f.rotationXDeg
            alpha *= f.alpha
            blurDp = maxOf(blurDp, f.blurRadiusDp)
            charFrac = minOf(charFrac, f.visibleCharFraction)
            glitchPx += f.glitchOffsetPx
        }

        // 2. Exit phase: rawOut goes 0 (settled) -> 1 (departed)
        val timeRemaining = (duration - localMs).coerceAtLeast(0L)
        if (caption.exitAnimation != SubtitleTransitionType.NONE && timeRemaining < outDur) {
            val rawOut = (1f - timeRemaining.toFloat() / outDur.toFloat()).coerceIn(0f, 1f)
            val easedOut = applyEasing(rawOut, caption.animationEasing)
            val f = evalTransition(
                type = caption.exitAnimation,
                progress = 1f - easedOut,
                rawProgress = 1f - rawOut,
                isExit = true,
                stageW = stageWidthPx,
                stageH = stageHeightPx
            )
            tx += f.translateXPx
            ty += f.translateYPx
            sx *= f.scaleX
            sy *= f.scaleY
            rotZ += f.rotationDeg
            rotX += f.rotationXDeg
            alpha *= f.alpha
            blurDp = maxOf(blurDp, f.blurRadiusDp)
            charFrac = minOf(charFrac, f.visibleCharFraction)
            glitchPx += f.glitchOffsetPx
        }

        // 3. Custom SubtitleKeyframes interpolation
        val kf = evaluateKeyframes(caption.keyframes, normTime)
        if (kf != null) {
            tx += kf.offsetX * stageWidthPx
            ty += kf.offsetY * stageHeightPx
            sx *= kf.scale
            sy *= kf.scale
            rotZ += kf.rotationDegrees
            alpha *= kf.opacity
        }

        return SubtitleAnimFrame(
            translateXPx = tx,
            translateYPx = ty,
            scaleX = sx.coerceIn(0.05f, 4f),
            scaleY = sy.coerceIn(0.05f, 4f),
            rotationDeg = rotZ,
            rotationXDeg = rotX,
            alpha = alpha.coerceIn(0f, 1f),
            blurRadiusDp = blurDp.coerceIn(0f, 24f),
            visibleCharFraction = charFrac.coerceIn(0.05f, 1f),
            glitchOffsetPx = glitchPx
        )
    }

    /**
     * Interpolates sorted user [SubtitleKeyframe]s at normalized time [t] in 0..1.
     */
    fun evaluateKeyframes(
        keyframes: List<SubtitleKeyframe>,
        t: Float
    ): SubtitleKeyframe? {
        if (keyframes.isEmpty()) return null
        val sorted = keyframes.sortedBy { it.normalizedTime }
        val clampedT = t.coerceIn(0f, 1f)
        if (clampedT <= sorted.first().normalizedTime) return sorted.first()
        if (clampedT >= sorted.last().normalizedTime) return sorted.last()

        val upperIdx = sorted.indexOfFirst { it.normalizedTime >= clampedT }.coerceAtLeast(1)
        val a = sorted[upperIdx - 1]
        val b = sorted[upperIdx]
        val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(0.0001f)
        val segT = ((clampedT - a.normalizedTime) / span).coerceIn(0f, 1f)
        val eased = applyEasing(segT, b.easing)

        return SubtitleKeyframe(
            id = "interp",
            normalizedTime = clampedT,
            offsetX = lerp(a.offsetX, b.offsetX, eased),
            offsetY = lerp(a.offsetY, b.offsetY, eased),
            scale = lerp(a.scale, b.scale, eased),
            rotationDegrees = lerp(a.rotationDegrees, b.rotationDegrees, eased),
            opacity = lerp(a.opacity, b.opacity, eased),
            easing = b.easing
        )
    }

    /**
     * Evaluates a single [SubtitleTransitionType] where [progress] == 1 means fully visible/settled
     * and [progress] == 0 means fully hidden/starting/departed.
     */
    private fun evalTransition(
        type: SubtitleTransitionType,
        progress: Float,
        rawProgress: Float,
        isExit: Boolean,
        stageW: Float,
        stageH: Float
    ): SubtitleAnimFrame {
        val inv = (1f - progress).coerceIn(-0.35f, 1f)
        val dirSign = if (isExit) -1f else 1f
        val slideXDist = (stageW * 0.22f).coerceIn(48f, 260f)
        val slideYDist = (stageH * 0.11f).coerceIn(32f, 180f)

        return when (type) {
            SubtitleTransitionType.NONE -> SubtitleAnimFrame()
            SubtitleTransitionType.FADE -> SubtitleAnimFrame(alpha = progress.coerceIn(0f, 1f))
            SubtitleTransitionType.SLIDE_UP -> SubtitleAnimFrame(
                translateYPx = inv * slideYDist * dirSign,
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.SLIDE_DOWN -> SubtitleAnimFrame(
                translateYPx = -inv * slideYDist * dirSign,
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.SLIDE_LEFT -> SubtitleAnimFrame(
                translateXPx = inv * slideXDist * dirSign,
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.SLIDE_RIGHT -> SubtitleAnimFrame(
                translateXPx = -inv * slideXDist * dirSign,
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.POP -> {
                val overshoot = 0.55f + 0.45f * progress + 0.12f * sin(rawProgress * PI.toFloat())
                SubtitleAnimFrame(
                    scaleX = overshoot.coerceIn(0.3f, 1.35f),
                    scaleY = overshoot.coerceIn(0.3f, 1.35f),
                    alpha = (rawProgress * 1.4f).coerceIn(0f, 1f)
                )
            }
            SubtitleTransitionType.ZOOM_IN -> SubtitleAnimFrame(
                scaleX = (0.35f + 0.65f * progress).coerceIn(0.2f, 1.4f),
                scaleY = (0.35f + 0.65f * progress).coerceIn(0.2f, 1.4f),
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.ZOOM_OUT -> SubtitleAnimFrame(
                scaleX = (1.65f - 0.65f * progress).coerceIn(0.4f, 2.2f),
                scaleY = (1.65f - 0.65f * progress).coerceIn(0.4f, 2.2f),
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.BOUNCE -> {
                val b = bounceOut(rawProgress)
                val hopY = (1f - b) * slideYDist * 1.15f
                val squash = 1f + (1f - b) * 0.18f
                SubtitleAnimFrame(
                    translateYPx = if (isExit) -hopY else hopY,
                    scaleX = squash,
                    scaleY = (2f - squash).coerceIn(0.65f, 1.35f),
                    alpha = (rawProgress * 1.5f).coerceIn(0f, 1f)
                )
            }
            SubtitleTransitionType.FLIP_3D -> SubtitleAnimFrame(
                rotationXDeg = inv * 85f * dirSign,
                scaleY = (0.25f + 0.75f * progress).coerceIn(0.15f, 1.2f),
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.ROTATE_SPIN -> SubtitleAnimFrame(
                rotationDeg = inv * -140f * dirSign,
                scaleX = (0.4f + 0.6f * progress).coerceIn(0.2f, 1.3f),
                scaleY = (0.4f + 0.6f * progress).coerceIn(0.2f, 1.3f),
                alpha = rawProgress.coerceIn(0f, 1f)
            )
            SubtitleTransitionType.TYPEWRITER -> SubtitleAnimFrame(
                visibleCharFraction = rawProgress.coerceIn(0.05f, 1f),
                alpha = 1f
            )
            SubtitleTransitionType.GLITCH_RGB -> {
                val jitter = sin(rawProgress * 42f) * inv * 16f
                SubtitleAnimFrame(
                    translateXPx = jitter,
                    glitchOffsetPx = inv * 9f,
                    alpha = if (rawProgress < 0.12f) rawProgress / 0.12f else 1f
                )
            }
            SubtitleTransitionType.WAVE_RISE -> {
                val waveY = inv * slideYDist * 0.75f + sin(rawProgress * PI.toFloat() * 2f) * inv * 12f
                val waveRot = sin(rawProgress * PI.toFloat() * 2f) * inv * 5f
                SubtitleAnimFrame(
                    translateYPx = if (isExit) -waveY else waveY,
                    rotationDeg = waveRot,
                    alpha = rawProgress.coerceIn(0f, 1f)
                )
            }
            SubtitleTransitionType.BLUR_FOCUS -> SubtitleAnimFrame(
                blurRadiusDp = inv * 14f,
                scaleX = (1.12f - 0.12f * progress).coerceIn(0.8f, 1.25f),
                scaleY = (1.12f - 0.12f * progress).coerceIn(0.8f, 1.25f),
                alpha = rawProgress.coerceIn(0f, 1f)
            )
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

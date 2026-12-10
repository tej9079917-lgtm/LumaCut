package com.example.model

import kotlin.math.abs

/**
 * Pure keyframe interpolation engine shared by live Compose preview and
 * Media3 Transformer export so animated position, scale, and rotation
 * match frame-for-frame, including custom Cubic Bezier handles and Bounce.
 */
object KeyframeEvaluator {

    fun evaluate(clip: MainClip, localTimelineMs: Long): ClipTransform {
        val base = clip.baseTransform
        val clampedMs = localTimelineMs.coerceIn(0L, clip.durationMs.coerceAtLeast(1L))

        val animated: ClipTransform = if (clip.keyframes.isNotEmpty()) {
            val sorted = clip.keyframes.sortedBy { it.timeOffsetMs }
            val raw = when {
                sorted.size == 1 -> sorted.first().toTransform()
                clampedMs <= sorted.first().timeOffsetMs -> sorted.first().toTransform()
                clampedMs >= sorted.last().timeOffsetMs -> sorted.last().toTransform()
                else -> {
                    var found = sorted.last().toTransform()
                    for (i in 0 until sorted.lastIndex) {
                        val k0 = sorted[i]
                        val k1 = sorted[i + 1]
                        if (clampedMs in k0.timeOffsetMs..k1.timeOffsetMs) {
                            val span = (k1.timeOffsetMs - k0.timeOffsetMs).coerceAtLeast(1L)
                            val rawT = ((clampedMs - k0.timeOffsetMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                            val t = applyEasing(
                                t = rawT,
                                easing = k1.easing,
                                bezierX1 = k1.bezierX1,
                                bezierY1 = k1.bezierY1,
                                bezierX2 = k1.bezierX2,
                                bezierY2 = k1.bezierY2
                            )
                            found = ClipTransform(
                                offsetX = lerpFloat(k0.offsetX, k1.offsetX, t),
                                offsetY = lerpFloat(k0.offsetY, k1.offsetY, t),
                                scale = lerpFloat(k0.scale, k1.scale, t),
                                rotationDegrees = lerpFloat(k0.rotationDegrees, k1.rotationDegrees, t),
                                opacity = lerpFloat(k0.opacity, k1.opacity, t).coerceIn(0f, 1f)
                            )
                            break
                        }
                    }
                    found
                }
            }
            raw.copy(
                flipHorizontal = base.flipHorizontal,
                flipVertical = base.flipVertical,
                fullFrameFill = base.fullFrameFill,
                crop = base.crop
            )
        } else {
            base
        }

        // Apply KineMaster-style Pan & Zoom smoothly across clip duration when enabled
        val pz = clip.panZoom
        if (!pz.enabled) return animated

        val progress = (clampedMs.toFloat() / clip.durationMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
        val easedT = applyEasing(progress, KeyframeEasing.EASE_IN_OUT)
        val endScale = if (pz.linked) pz.startScale else pz.endScale
        val endX = if (pz.linked) pz.startOffsetX else pz.endOffsetX
        val endY = if (pz.linked) pz.startOffsetY else pz.endOffsetY

        val pzScale = lerpFloat(pz.startScale, endScale, easedT).coerceIn(0.35f, 4.0f)
        val pzOffsetX = lerpFloat(pz.startOffsetX, endX, easedT)
        val pzOffsetY = lerpFloat(pz.startOffsetY, endY, easedT)

        return animated.copy(
            scale = (animated.scale * pzScale).coerceIn(0.25f, 5.0f),
            offsetX = (animated.offsetX + pzOffsetX).coerceIn(-1.5f, 1.5f),
            offsetY = (animated.offsetY + pzOffsetY).coerceIn(-1.5f, 1.5f)
        )
    }

    fun applyEasing(
        t: Float,
        easing: KeyframeEasing,
        bezierX1: Float = 0.25f,
        bezierY1: Float = 0.1f,
        bezierX2: Float = 0.25f,
        bezierY2: Float = 1.0f
    ): Float {
        val x = t.coerceIn(0f, 1f)
        return when (easing) {
            KeyframeEasing.LINEAR -> x
            KeyframeEasing.EASE_IN -> x * x * x
            KeyframeEasing.EASE_OUT -> {
                val inv = 1f - x
                1f - inv * inv * inv
            }
            KeyframeEasing.EASE_IN_OUT -> {
                if (x < 0.5f) {
                    4f * x * x * x
                } else {
                    val f = -2f * x + 2f
                    1f - (f * f * f) / 2f
                }
            }
            KeyframeEasing.BEZIER -> solveCubicBezier(
                x = x,
                x1 = bezierX1.coerceIn(0f, 1f),
                y1 = bezierY1.coerceIn(-0.5f, 1.5f),
                x2 = bezierX2.coerceIn(0f, 1f),
                y2 = bezierY2.coerceIn(-0.5f, 1.5f)
            )
            KeyframeEasing.SPRING -> {
                // Smooth cinematic overshoot ease-out (back easing)
                val c1 = 1.70158f
                val c3 = c1 + 1f
                val d = x - 1f
                1f + c3 * d * d * d + c1 * d * d
            }
            KeyframeEasing.BOUNCE -> bounceOut(x)
            KeyframeEasing.HOLD -> if (x >= 0.999f) 1f else 0f
        }
    }

    /**
     * Evaluates a standard CSS/motion-graphics cubic Bezier curve `P0=(0,0), P1=(x1,y1), P2=(x2,y2), P3=(1,1)`
     * by solving `Bx(u) = x` via Newton-Raphson with bisection fallback and returning `By(u)`.
     */
    fun solveCubicBezier(x: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val target = x.coerceIn(0f, 1f)
        if (target <= 0f) return 0f
        if (target >= 1f) return 1f

        val cx = 3f * x1
        val bx = 3f * (x2 - x1) - cx
        val ax = 1f - cx - bx

        val cy = 3f * y1
        val by = 3f * (y2 - y1) - cy
        val ay = 1f - cy - by

        fun sampleX(u: Float): Float = ((ax * u + bx) * u + cx) * u
        fun sampleDX(u: Float): Float = (3f * ax * u + 2f * bx) * u + cx
        fun sampleY(u: Float): Float = ((ay * u + by) * u + cy) * u

        var u = target
        var solved = false
        for (i in 0 until 8) {
            val err = sampleX(u) - target
            if (abs(err) < 1e-5f) {
                solved = true
                break
            }
            val dx = sampleDX(u)
            if (abs(dx) < 1e-6f) break
            u = (u - err / dx).coerceIn(0f, 1f)
        }

        if (!solved) {
            var lo = 0f
            var hi = 1f
            u = target
            for (i in 0 until 16) {
                val curX = sampleX(u)
                if (abs(curX - target) < 1e-5f) break
                if (curX < target) lo = u else hi = u
                u = 0.5f * (lo + hi)
            }
        }
        return sampleY(u)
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

    fun sampleCurve(
        easing: KeyframeEasing,
        steps: Int = 40,
        bezierX1: Float = 0.25f,
        bezierY1: Float = 0.1f,
        bezierX2: Float = 0.25f,
        bezierY2: Float = 1.0f
    ): List<Pair<Float, Float>> {
        val count = steps.coerceIn(8, 120)
        return (0..count).map { i ->
            val x = i.toFloat() / count.toFloat()
            x to applyEasing(x, easing, bezierX1, bezierY1, bezierX2, bezierY2)
        }
    }

    fun evaluateKeyframes(
        keyframes: List<TransformKeyframe>,
        base: ClipTransform,
        localTimelineMs: Long,
        durationMs: Long
    ): ClipTransform {
        if (keyframes.isEmpty()) return base
        val clampedMs = localTimelineMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        val raw = when {
            sorted.size == 1 -> sorted.first().toTransform()
            clampedMs <= sorted.first().timeOffsetMs -> sorted.first().toTransform()
            clampedMs >= sorted.last().timeOffsetMs -> sorted.last().toTransform()
            else -> {
                var found = sorted.last().toTransform()
                for (i in 0 until sorted.lastIndex) {
                    val k0 = sorted[i]
                    val k1 = sorted[i + 1]
                    if (clampedMs in k0.timeOffsetMs..k1.timeOffsetMs) {
                        val span = (k1.timeOffsetMs - k0.timeOffsetMs).coerceAtLeast(1L)
                        val rawT = ((clampedMs - k0.timeOffsetMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                        val t = applyEasing(
                            t = rawT,
                            easing = k1.easing,
                            bezierX1 = k1.bezierX1,
                            bezierY1 = k1.bezierY1,
                            bezierX2 = k1.bezierX2,
                            bezierY2 = k1.bezierY2
                        )
                        found = ClipTransform(
                            offsetX = lerpFloat(k0.offsetX, k1.offsetX, t),
                            offsetY = lerpFloat(k0.offsetY, k1.offsetY, t),
                            scale = lerpFloat(k0.scale, k1.scale, t),
                            rotationDegrees = lerpFloat(k0.rotationDegrees, k1.rotationDegrees, t),
                            opacity = lerpFloat(k0.opacity, k1.opacity, t).coerceIn(0f, 1f)
                        )
                        break
                    }
                }
                found
            }
        }
        return raw.copy(
            flipHorizontal = base.flipHorizontal,
            flipVertical = base.flipVertical,
            fullFrameFill = base.fullFrameFill,
            crop = base.crop
        )
    }

    fun evaluateOverlay(layer: OverlayLayer, globalTimelineMs: Long): ClipTransform {
        val base = ClipTransform(
            offsetX = layer.offsetX,
            offsetY = layer.offsetY,
            scale = layer.scale,
            rotationDegrees = layer.rotationDegrees,
            opacity = layer.opacity,
            flipHorizontal = layer.flipHorizontal,
            flipVertical = layer.flipVertical,
            fullFrameFill = layer.fullFrameFill,
            crop = layer.crop
        )
        if (layer.keyframes.isEmpty()) return base
        val localMs = (globalTimelineMs - layer.startTimeMs).coerceIn(0L, layer.durationMs.coerceAtLeast(1L))
        return evaluateKeyframes(layer.keyframes, base, localMs, layer.durationMs)
    }

    fun findKeyframeNearList(
        keyframes: List<TransformKeyframe>,
        localTimelineMs: Long,
        toleranceMs: Long = 90L
    ): TransformKeyframe? = keyframes.minByOrNull { abs(it.timeOffsetMs - localTimelineMs) }
        ?.takeIf { abs(it.timeOffsetMs - localTimelineMs) <= toleranceMs }

    fun moveKeyframeInList(
        keyframes: List<TransformKeyframe>,
        keyframeId: String,
        newTimeOffsetMs: Long,
        durationMs: Long
    ): List<TransformKeyframe> {
        val clamped = newTimeOffsetMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        return keyframes
            .map { if (it.id == keyframeId) it.copy(timeOffsetMs = clamped) else it }
            .sortedBy { it.timeOffsetMs }
    }

    fun findKeyframeNear(
        clip: MainClip,
        localTimelineMs: Long,
        toleranceMs: Long = 90L
    ): TransformKeyframe? = findKeyframeNearList(clip.keyframes, localTimelineMs, toleranceMs)

    fun previousKeyframeTimeMs(clip: MainClip, localTimelineMs: Long, toleranceMs: Long = 40L): Long? =
        previousKeyframeTimeMsList(clip.keyframes, localTimelineMs, toleranceMs)

    fun nextKeyframeTimeMs(clip: MainClip, localTimelineMs: Long, toleranceMs: Long = 40L): Long? =
        nextKeyframeTimeMsList(clip.keyframes, localTimelineMs, toleranceMs)

    fun previousKeyframeTimeMsList(
        keyframes: List<TransformKeyframe>,
        localTimelineMs: Long,
        toleranceMs: Long = 40L
    ): Long? = keyframes
        .map { it.timeOffsetMs }
        .sorted()
        .lastOrNull { it < localTimelineMs - toleranceMs }

    fun nextKeyframeTimeMsList(
        keyframes: List<TransformKeyframe>,
        localTimelineMs: Long,
        toleranceMs: Long = 40L
    ): Long? = keyframes
        .map { it.timeOffsetMs }
        .sorted()
        .firstOrNull { it > localTimelineMs + toleranceMs }

    private fun lerpFloat(start: Float, end: Float, t: Float): Float =
        start + (end - start) * t
}

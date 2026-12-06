package com.lumacut.shared

import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/**
 * Easing curve presets for keyframe interpolation with matching cubic-bezier preview metadata.
 */
enum class SharedEasingCurve(
    val label: String,
    val shortLabel: String,
    val accentHex: String,
    val cp1x: Float,
    val cp1y: Float,
    val cp2x: Float,
    val cp2y: Float
) {
    LINEAR("Linear", "Lin", "#94A3B8", 0.33f, 0.33f, 0.67f, 0.67f),
    EASE_IN("Ease In", "In", "#38BDF8", 0.42f, 0.0f, 1.0f, 1.0f),
    EASE_OUT("Ease Out", "Out", "#10B981", 0.0f, 0.0f, 0.58f, 1.0f),
    EASE_IN_OUT("Ease In-Out", "S-Curve", "#C8FF00", 0.42f, 0.0f, 0.58f, 1.0f),
    OVERSHOOT("Spring Back", "Spring", "#F59E0B", 0.34f, 1.38f, 0.64f, 1.0f),
    BOUNCE("Bounce Out", "Bounce", "#EC4899", 0.22f, 1.0f, 0.36f, 1.0f);

    fun evaluate(rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return when (this) {
            LINEAR -> t
            EASE_IN -> t * t * t
            EASE_OUT -> 1f - (1f - t).pow(3)
            EASE_IN_OUT -> if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).pow(3) / 2f
            OVERSHOOT -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                1f + c3 * (t - 1f).pow(3) + c1 * (t - 1f).pow(2)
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

enum class SharedKeyframeProperty(
    val label: String,
    val shortLabel: String,
    val accentHex: String
) {
    SCALE("Scale", "SCL", "#38BDF8"),
    OPACITY("Opacity", "OPA", "#10B981"),
    ROTATION("Rotation", "ROT", "#A855F7"),
    POSITION_X("Pos X", "X", "#C8FF00"),
    POSITION_Y("Pos Y", "Y", "#F59E0B")
}

/**
 * A single transform keyframe anchored at [timeOffsetMs] relative to the clip's start on the timeline.
 */
data class SharedTransformKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val offsetXNorm: Float = 0.5f,
    val offsetYNorm: Float = 0.5f,
    val easing: SharedEasingCurve = SharedEasingCurve.EASE_IN_OUT
)

data class SharedEvaluatedTransform(
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f,
    val offsetXNorm: Float = 0.5f,
    val offsetYNorm: Float = 0.5f
)

object SharedKeyframeEvaluator {

    fun evaluate(clip: SharedVideoClip, localTimeMs: Long): SharedEvaluatedTransform {
        val base = SharedEvaluatedTransform(
            scale = clip.scale,
            opacity = clip.opacity,
            rotationDeg = clip.rotationDeg,
            offsetXNorm = clip.offsetXNorm,
            offsetYNorm = clip.offsetYNorm
        )
        return evaluateKeyframes(clip.keyframes, base, localTimeMs)
    }

    fun evaluateKeyframes(
        keyframes: List<SharedTransformKeyframe>,
        base: SharedEvaluatedTransform,
        localTimeMs: Long
    ): SharedEvaluatedTransform {
        if (keyframes.isEmpty()) return base
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        val tMs = localTimeMs.coerceAtLeast(0L)
        if (sorted.size == 1 || tMs <= sorted.first().timeOffsetMs) {
            val k = sorted.first()
            return SharedEvaluatedTransform(k.scale, k.opacity, k.rotationDeg, k.offsetXNorm, k.offsetYNorm)
        }
        if (tMs >= sorted.last().timeOffsetMs) {
            val k = sorted.last()
            return SharedEvaluatedTransform(k.scale, k.opacity, k.rotationDeg, k.offsetXNorm, k.offsetYNorm)
        }

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (tMs in a.timeOffsetMs..b.timeOffsetMs) {
                val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L)
                val linearT = ((tMs - a.timeOffsetMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                val eased = b.easing.evaluate(linearT)
                return SharedEvaluatedTransform(
                    scale = lerp(a.scale, b.scale, eased).coerceIn(0.05f, 3.5f),
                    opacity = lerp(a.opacity, b.opacity, eased).coerceIn(0f, 1f),
                    rotationDeg = lerp(a.rotationDeg, b.rotationDeg, eased),
                    offsetXNorm = lerp(a.offsetXNorm, b.offsetXNorm, eased).coerceIn(-0.5f, 1.5f),
                    offsetYNorm = lerp(a.offsetYNorm, b.offsetYNorm, eased).coerceIn(-0.5f, 1.5f)
                )
            }
        }
        return base
    }

    fun normalizedPropertyValue(
        transform: SharedEvaluatedTransform,
        property: SharedKeyframeProperty
    ): Float = when (property) {
        SharedKeyframeProperty.SCALE -> ((transform.scale - 0.15f) / 1.85f).coerceIn(0f, 1f)
        SharedKeyframeProperty.OPACITY -> transform.opacity.coerceIn(0f, 1f)
        SharedKeyframeProperty.ROTATION -> ((transform.rotationDeg + 180f) / 360f).coerceIn(0f, 1f)
        SharedKeyframeProperty.POSITION_X -> transform.offsetXNorm.coerceIn(0f, 1f)
        SharedKeyframeProperty.POSITION_Y -> transform.offsetYNorm.coerceIn(0f, 1f)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

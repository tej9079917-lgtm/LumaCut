package com.lumacut.shared

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

data class TimelineRulerSpec(
    val majorTickMs: Long,
    val minorTickMs: Long,
    val showFrameTicks: Boolean,
    val frameDurationMs: Double
)

/**
 * Shared horizontal timeline zoom state for both Android and Windows Desktop.
 * Supports smooth scaling from full-project overview (0.25x) down to
 * frame-accurate cutting (12.0x), Fit-to-View calculation, playhead-anchored
 * scroll math, and dynamic frame-level ruler subdivisions.
 */
data class TimelineZoomState(
    val scale: Float = 1f,
    val minScale: Float = 0.25f,
    val maxScale: Float = 12f,
    val baseDpPerSecond: Float = 64f,
    val fps: Int = 30
) {
    val clampedScale: Float get() = scale.coerceIn(minScale, maxScale)

    val dpPerSecond: Float get() = baseDpPerSecond * clampedScale

    val zoomPercent: Int get() = (clampedScale * 100f).roundToInt()

    val frameDurationMs: Double get() = 1000.0 / fps.coerceIn(12, 120)

    val modeLabel: String
        get() = when {
            clampedScale < 0.6f -> "Overview"
            clampedScale < 2.2f -> "Standard"
            clampedScale < 5.5f -> "Fine Cut"
            else -> "Frame Accurate"
        }

    fun withScale(newScale: Float): TimelineZoomState =
        copy(scale = newScale.coerceIn(minScale, maxScale))

    fun zoomIn(factor: Float = 1.35f): TimelineZoomState =
        withScale(clampedScale * factor)

    fun zoomOut(factor: Float = 1.35f): TimelineZoomState =
        withScale(clampedScale / factor)

    fun scaleBy(gestureZoomFactor: Float): TimelineZoomState {
        if (!gestureZoomFactor.isFinite() || gestureZoomFactor <= 0f) return this
        return withScale(clampedScale * gestureZoomFactor)
    }

    /**
     * Computes a zoom scale so the entire [totalDurationMs] fits comfortably inside [viewportWidthDp].
     */
    fun fitToViewport(
        totalDurationMs: Long,
        viewportWidthDp: Float,
        paddingRatio: Float = 0.90f
    ): TimelineZoomState {
        val safeDurationSec = (totalDurationMs.coerceAtLeast(1_000L) / 1000f)
        val usableDp = (viewportWidthDp * paddingRatio).coerceAtLeast(120f)
        val desiredDpPerSec = usableDp / safeDurationSec
        val targetScale = desiredDpPerSec / baseDpPerSecond
        return withScale(targetScale)
    }

    fun msToDp(timeMs: Long): Float = (timeMs.coerceAtLeast(0L) / 1000f) * dpPerSecond

    fun dpToMs(dp: Float, maxDurationMs: Long = Long.MAX_VALUE): Long =
        ((dp.coerceAtLeast(0f) / dpPerSecond) * 1000f)
            .roundToLong()
            .coerceIn(0L, maxDurationMs.coerceAtLeast(0L))

    /**
     * Returns the horizontal scroll offset (in dp) that keeps [playheadMs] anchored
     * at [anchorViewportDp] from the left edge of the timeline viewport.
     */
    fun anchoredScrollDp(playheadMs: Long, anchorViewportDp: Float): Float =
        (msToDp(playheadMs) - anchorViewportDp).coerceAtLeast(0f)

    /**
     * Dynamic ruler tick spacing that automatically reveals sub-second and
     * individual frame subdivisions as the user zooms in.
     */
    fun rulerSpec(): TimelineRulerSpec {
        val dps = dpPerSecond
        return when {
            dps < 32f -> TimelineRulerSpec(majorTickMs = 10_000L, minorTickMs = 2_000L, showFrameTicks = false, frameDurationMs = frameDurationMs)
            dps < 60f -> TimelineRulerSpec(majorTickMs = 5_000L, minorTickMs = 1_000L, showFrameTicks = false, frameDurationMs = frameDurationMs)
            dps < 140f -> TimelineRulerSpec(majorTickMs = 2_000L, minorTickMs = 500L, showFrameTicks = false, frameDurationMs = frameDurationMs)
            dps < 280f -> TimelineRulerSpec(majorTickMs = 1_000L, minorTickMs = 200L, showFrameTicks = false, frameDurationMs = frameDurationMs)
            dps < 480f -> TimelineRulerSpec(majorTickMs = 500L, minorTickMs = 100L, showFrameTicks = true, frameDurationMs = frameDurationMs)
            else -> TimelineRulerSpec(majorTickMs = 250L, minorTickMs = 50L, showFrameTicks = true, frameDurationMs = frameDurationMs)
        }
    }

    /**
     * Converts a zoom scale into a normalized [0f..1f] slider value using logarithmic mapping
     * so fine zooming at low and high scales both feel smooth and natural.
     */
    fun toNormalizedSlider(): Float {
        val logMin = kotlin.math.ln(minScale.toDouble())
        val logMax = kotlin.math.ln(maxScale.toDouble())
        val logCur = kotlin.math.ln(clampedScale.toDouble())
        return ((logCur - logMin) / (logMax - logMin)).toFloat().coerceIn(0f, 1f)
    }

    fun fromNormalizedSlider(normalized: Float): TimelineZoomState {
        val t = normalized.coerceIn(0f, 1f).toDouble()
        val logMin = kotlin.math.ln(minScale.toDouble())
        val logMax = kotlin.math.ln(maxScale.toDouble())
        val scaleVal = kotlin.math.exp(logMin + t * (logMax - logMin)).toFloat()
        return withScale(scaleVal)
    }
}

data class MagneticSnapResult(
    val timeMs: Long,
    val snapped: Boolean,
    val targetLabel: String? = null
)

/**
 * Shared Magnetic Playhead Snap engine snapping playhead scrubbing & cuts
 * onto clip boundaries, chapter markers, and audio beat timestamps.
 */
object MagneticSnapEngine {

    fun snap(
        rawMs: Long,
        enabled: Boolean,
        zoomState: TimelineZoomState,
        clipBoundariesMs: List<Long>,
        markerTimesMs: List<Long> = emptyList(),
        beatTimesMs: List<Long> = emptyList(),
        snapRadiusDp: Float = 10f
    ): MagneticSnapResult {
        if (!enabled) return MagneticSnapResult(rawMs.coerceAtLeast(0L), snapped = false)
        val thresholdMs = ((snapRadiusDp / zoomState.dpPerSecond) * 1000f)
            .roundToLong()
            .coerceIn(30L, 450L)

        var bestTime = rawMs.coerceAtLeast(0L)
        var bestDist = thresholdMs + 1L
        var bestLabel: String? = null

        fun consider(candidateMs: Long, label: String) {
            val d = abs(candidateMs - rawMs)
            if (d <= thresholdMs && d < bestDist) {
                bestDist = d
                bestTime = candidateMs.coerceAtLeast(0L)
                bestLabel = label
            }
        }

        consider(0L, "Start")
        clipBoundariesMs.forEach { consider(it, "Clip Edge") }
        markerTimesMs.forEach { consider(it, "Marker") }
        beatTimesMs.forEach { consider(it, "Beat") }

        return MagneticSnapResult(
            timeMs = bestTime,
            snapped = bestLabel != null,
            targetLabel = bestLabel
        )
    }
}

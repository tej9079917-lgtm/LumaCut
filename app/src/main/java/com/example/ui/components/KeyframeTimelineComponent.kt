package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.KeyframeEvaluator
import com.example.model.TransformKeyframe
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.TrackVideoBlue
import com.example.ui.theme.TrackFxViolet
import com.example.ui.theme.TrackOverlayEmerald
import kotlin.math.abs

enum class KeyframePropertyLane(
    val label: String,
    val shortLabel: String,
    val color: Color
) {
    POSITION("Position", "POS", CinemaAmber),
    SCALE("Scale", "SCL", TrackVideoBlue),
    OPACITY("Opacity", "OPA", TrackOverlayEmerald),
    ROTATION("Rotation", "ROT", TrackFxViolet)
}

/**
 * Interactive multi-lane Keyframe Animation Timeline component allowing users to:
 * - Scrub the playhead across the clip/layer duration
 * - Tap any lane to place or select animation markers
 * - Drag diamond keyframe markers horizontally in time for Position, Scale, Opacity & Rotation
 * - Inspect live interpolated property sparklines across each track lane
 */
@Composable
fun KeyframeAnimationTimeline(
    durationMs: Long,
    localPlayheadMs: Long,
    keyframes: List<TransformKeyframe>,
    selectedLane: KeyframePropertyLane,
    onSelectLane: (KeyframePropertyLane) -> Unit,
    onScrubLocalMs: (Long) -> Unit,
    onSelectKeyframe: (TransformKeyframe) -> Unit,
    onPlaceKeyframeAtLocalMs: (Long) -> Unit,
    onMoveKeyframe: (keyframeId: String, newLocalMs: Long) -> Unit,
    onFinishDragKeyframe: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val safeDurationMs = durationMs.coerceAtLeast(300L)
    val sortedKeyframes = remember(keyframes) { keyframes.sortedBy { it.timeOffsetMs } }
    val latestKeyframes by rememberUpdatedState(sortedKeyframes)
    val latestDurationMs by rememberUpdatedState(safeDurationMs)
    val latestOnMove by rememberUpdatedState(onMoveKeyframe)
    val latestOnScrub by rememberUpdatedState(onScrubLocalMs)
    val latestOnSelectKf by rememberUpdatedState(onSelectKeyframe)
    val latestOnPlace by rememberUpdatedState(onPlaceKeyframeAtLocalMs)
    val latestOnFinishDrag by rememberUpdatedState(onFinishDragKeyframe)

    var draggingKeyframeId by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .testTag("keyframe_animation_timeline")
    ) {
        // Header telemetry + lane legend
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Keyframe Timeline • ${sortedKeyframes.size} markers",
                style = MaterialTheme.typography.labelMedium,
                color = ChalkWhite,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Drag ◆ to retime • Double-tap to add",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Interactive multi-lane track grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Left property lane labels (tap to highlight lane)
            Column(
                modifier = Modifier
                    .width(60.dp)
                    .padding(top = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                KeyframePropertyLane.entries.forEach { lane ->
                    val active = lane == selectedLane
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) lane.color.copy(alpha = 0.18f) else Color.Transparent)
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) lane.color.copy(alpha = 0.7f) else Color.Transparent,
                                shape = RoundedCornerShape(6.dp)
                            )
                            .clickable { onSelectLane(lane) }
                            .padding(horizontal = 4.dp)
                            .testTag("kf_lane_${lane.name.lowercase()}"),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(lane.color)
                            )
                            Text(
                                text = lane.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ChalkWhite else SilverMuted,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right interactive Canvas (time ruler + 4 animation lanes + draggable diamonds)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(142.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(InspectorCharcoal)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { tapOffset ->
                                val padX = 12f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val frac = ((tapOffset.x - padX) / trackW).coerceIn(0f, 1f)
                                val tappedMs = (frac * latestDurationMs).toLong()

                                // Hit-test existing keyframe diamonds first
                                val hitKf = latestKeyframes.minByOrNull { kf ->
                                    val kfX = padX + (kf.timeOffsetMs.toFloat() / latestDurationMs) * trackW
                                    abs(kfX - tapOffset.x)
                                }?.takeIf { kf ->
                                    val kfX = padX + (kf.timeOffsetMs.toFloat() / latestDurationMs) * trackW
                                    abs(kfX - tapOffset.x) <= 26f
                                }

                                if (hitKf != null) {
                                    latestOnSelectKf(hitKf)
                                } else {
                                    latestOnScrub(tappedMs)
                                }
                            },
                            onDoubleTap = { tapOffset ->
                                val padX = 12f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val frac = ((tapOffset.x - padX) / trackW).coerceIn(0f, 1f)
                                val tappedMs = (frac * latestDurationMs).toLong()
                                latestOnPlace(tappedMs)
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                val padX = 12f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val hitKf = latestKeyframes.minByOrNull { kf ->
                                    val kfX = padX + (kf.timeOffsetMs.toFloat() / latestDurationMs) * trackW
                                    abs(kfX - startOffset.x)
                                }?.takeIf { kf ->
                                    val kfX = padX + (kf.timeOffsetMs.toFloat() / latestDurationMs) * trackW
                                    abs(kfX - startOffset.x) <= 30f && startOffset.y >= 18f
                                }
                                draggingKeyframeId = hitKf?.id
                                if (hitKf != null) {
                                    latestOnSelectKf(hitKf)
                                } else {
                                    val frac = ((startOffset.x - padX) / trackW).coerceIn(0f, 1f)
                                    latestOnScrub((frac * latestDurationMs).toLong())
                                }
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val padX = 12f
                                val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                                val frac = ((change.position.x - padX) / trackW).coerceIn(0f, 1f)
                                val targetMs = (frac * latestDurationMs).toLong()
                                val dragId = draggingKeyframeId
                                if (dragId != null) {
                                    latestOnMove(dragId, targetMs)
                                    latestOnScrub(targetMs)
                                } else {
                                    latestOnScrub(targetMs)
                                }
                            },
                            onDragEnd = {
                                if (draggingKeyframeId != null) {
                                    draggingKeyframeId = null
                                    latestOnFinishDrag()
                                }
                            },
                            onDragCancel = {
                                if (draggingKeyframeId != null) {
                                    draggingKeyframeId = null
                                    latestOnFinishDrag()
                                }
                            }
                        )
                    }
                    .testTag("kf_timeline_canvas")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val padX = 12f
                    val rulerH = 20.dp.toPx()
                    val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val lanes = KeyframePropertyLane.entries
                    val laneH = ((size.height - rulerH) / lanes.size).coerceAtLeast(18f)

                    // Ruler background & tick marks
                    drawRect(
                        color = ActiveRail.copy(alpha = 0.7f),
                        topLeft = Offset.Zero,
                        size = androidx.compose.ui.geometry.Size(size.width, rulerH)
                    )
                    val tickCount = 8
                    for (t in 0..tickCount) {
                        val tx = padX + (t.toFloat() / tickCount) * trackW
                        val isMajor = t % 2 == 0
                        drawLine(
                            color = if (isMajor) SilverMuted.copy(alpha = 0.65f) else SlateDim.copy(alpha = 0.4f),
                            start = Offset(tx, if (isMajor) 4f else 10f),
                            end = Offset(tx, rulerH),
                            strokeWidth = if (isMajor) 1.5f else 1f
                        )
                        // Subtle vertical grid guide down through lanes
                        if (isMajor) {
                            drawLine(
                                color = BorderHairline.copy(alpha = 0.35f),
                                start = Offset(tx, rulerH),
                                end = Offset(tx, size.height),
                                strokeWidth = 1f
                            )
                        }
                    }

                    // Draw each lane's background highlight, curve sparkline, and diamond markers
                    lanes.forEachIndexed { laneIdx, lane ->
                        val topY = rulerH + laneIdx * laneH
                        val centerY = topY + laneH * 0.5f
                        val isSelectedLane = lane == selectedLane

                        if (isSelectedLane) {
                            drawRect(
                                color = lane.color.copy(alpha = 0.09f),
                                topLeft = Offset(0f, topY),
                                size = androidx.compose.ui.geometry.Size(size.width, laneH)
                            )
                        }
                        // Lane baseline separator
                        drawLine(
                            color = BorderHairline.copy(alpha = 0.45f),
                            start = Offset(0f, topY + laneH),
                            end = Offset(size.width, topY + laneH),
                            strokeWidth = 1f
                        )
                        // Midline dashed guide
                        drawLine(
                            color = SlateDim.copy(alpha = 0.25f),
                            start = Offset(padX, centerY),
                            end = Offset(padX + trackW, centerY),
                            strokeWidth = 1f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                        )

                        // Interpolated sparkline connecting keyframes
                        if (sortedKeyframes.size >= 2) {
                            val sparkPath = Path()
                            val steps = 40
                            for (s in 0..steps) {
                                val frac = s.toFloat() / steps.toFloat()
                                val sampleMs = (frac * safeDurationMs).toLong()
                                val eval = KeyframeEvaluator.evaluateKeyframes(
                                    keyframes = sortedKeyframes,
                                    base = com.example.model.ClipTransform(),
                                    localTimelineMs = sampleMs,
                                    durationMs = safeDurationMs
                                )
                                val normVal = when (lane) {
                                    KeyframePropertyLane.POSITION -> ((eval.offsetX + eval.offsetY) * 0.5f + 0.5f).coerceIn(0f, 1f)
                                    KeyframePropertyLane.SCALE -> ((eval.scale - 0.25f) / 2.75f).coerceIn(0f, 1f)
                                    KeyframePropertyLane.OPACITY -> eval.opacity.coerceIn(0f, 1f)
                                    KeyframePropertyLane.ROTATION -> ((eval.rotationDegrees + 180f) / 360f).coerceIn(0f, 1f)
                                }
                                val sx = padX + frac * trackW
                                val sy = topY + laneH - (0.18f + normVal * 0.64f) * laneH
                                if (s == 0) sparkPath.moveTo(sx, sy) else sparkPath.lineTo(sx, sy)
                            }
                            drawPath(
                                path = sparkPath,
                                color = lane.color.copy(alpha = if (isSelectedLane) 0.9f else 0.5f),
                                style = Stroke(width = if (isSelectedLane) 2.6f else 1.6f, cap = StrokeCap.Round)
                            )
                        }

                        // Keyframe Diamond Markers
                        sortedKeyframes.forEach { kf ->
                            val kx = padX + (kf.timeOffsetMs.toFloat() / safeDurationMs).coerceIn(0f, 1f) * trackW
                            val isNearPlayhead = abs(kf.timeOffsetMs - localPlayheadMs) <= 90L
                            val isDragging = draggingKeyframeId == kf.id
                            val r = when {
                                isDragging -> 8.5f
                                isNearPlayhead -> 7.2f
                                else -> 5.6f
                            }
                            val diamond = Path().apply {
                                moveTo(kx, centerY - r)
                                lineTo(kx + r, centerY)
                                lineTo(kx, centerY + r)
                                lineTo(kx - r, centerY)
                                close()
                            }
                            drawPath(
                                path = diamond,
                                color = if (isNearPlayhead || isDragging) ChalkWhite else lane.color,
                                style = Fill
                            )
                            drawPath(
                                path = diamond,
                                color = if (isDragging) CinemaAmber else ObsidianBg,
                                style = Stroke(width = if (isDragging) 2.4f else 1.5f)
                            )
                        }
                    }

                    // Playhead scrubber needle + top triangle
                    val phX = padX + (localPlayheadMs.toFloat() / safeDurationMs).coerceIn(0f, 1f) * trackW
                    drawLine(
                        color = CinemaAmber,
                        start = Offset(phX, 0f),
                        end = Offset(phX, size.height),
                        strokeWidth = 2.2f
                    )
                    val head = Path().apply {
                        moveTo(phX - 7f, 0f)
                        lineTo(phX + 7f, 0f)
                        lineTo(phX, 11f)
                        close()
                    }
                    drawPath(path = head, color = CinemaAmber, style = Fill)
                }
            }
        }

        // Bottom timestamp ruler labels
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 68.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("0.0s", style = MaterialTheme.typography.labelSmall, color = SlateDim)
            Text(
                text = String.format("%.2fs", localPlayheadMs / 1000f),
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = String.format("%.1fs", safeDurationMs / 1000f),
                style = MaterialTheme.typography.labelSmall,
                color = SlateDim
            )
        }
    }
}

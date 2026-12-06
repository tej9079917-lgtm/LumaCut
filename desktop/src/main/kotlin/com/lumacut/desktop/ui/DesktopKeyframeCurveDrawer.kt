package com.lumacut.desktop.ui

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.shared.SharedEasingCurve
import com.lumacut.shared.SharedKeyframeEvaluator
import com.lumacut.shared.SharedKeyframeProperty
import com.lumacut.shared.formatSharedTimecode
import kotlin.math.abs

/**
 * Interactive visual Keyframe & Easing Curve Editor docked directly inside the Windows Timeline.
 * Renders real easing curves (Linear, Ease In, Ease Out, S-Curve, Spring Back, Bounce Out) across
 * Scale, Opacity, Rotation, Position X, and Position Y with draggable diamond markers.
 */
@Composable
fun DesktopKeyframeCurveDrawer(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    modifier: Modifier = Modifier
) {
    val activeRange = state.selectedVideoClip?.let { sel ->
        state.timeline.allVideoClipRanges().firstOrNull { it.clip.id == sel.id }
    } ?: state.timeline.videoClipAt(state.playheadMs)
        ?: state.timeline.overlayVideoClipsAt(state.playheadMs).lastOrNull()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianBg.copy(alpha = 0.88f))
            .border(1.dp, BorderHairline)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag("desktop_keyframe_curve_drawer"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (activeRange == null) {
            Text(
                text = "Select or place a video clip on the timeline to animate Scale, Opacity, Rotation & Position with Keyframes.",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
            return
        }

        val clip = activeRange.clip
        val clipDurationMs = clip.durationMs.coerceAtLeast(300L)
        val localPlayheadMs = (state.playheadMs - activeRange.startMs).coerceIn(0L, clipDurationMs)
        val sortedKfs = remember(clip.keyframes) { clip.keyframes.sortedBy { it.timeOffsetMs } }
        val selectedKf = sortedKfs.firstOrNull { it.id == state.selectedKeyframeId }
            ?: sortedKfs.minByOrNull { abs(it.timeOffsetMs - localPlayheadMs) }
        val activeProp = state.selectedKeyframeProperty
        val propColor = parseKeyframeHex(activeProp.accentHex, ElectricLime)

        // Header Row: Property Tabs + Add / Delete Keyframe + Easing Curve Chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "◆ KEYFRAMES (${sortedKfs.size})",
                style = MaterialTheme.typography.labelSmall,
                color = ElectricLime,
                fontWeight = FontWeight.Bold
            )

            SharedKeyframeProperty.entries.forEach { prop ->
                val active = prop == activeProp
                val pColor = parseKeyframeHex(prop.accentHex, ElectricLime)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (active) pColor.copy(alpha = 0.22f) else ActiveRail)
                        .border(1.dp, if (active) pColor else BorderHairline, RoundedCornerShape(5.dp))
                        .clickable { controller.selectKeyframeProperty(prop) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("desktop_kf_prop_${prop.name.lowercase()}")
                ) {
                    Text(prop.label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = if (active) ChalkWhite else SilverMuted)
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Add Keyframe at Center Playhead
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(LimeContainer)
                    .border(1.dp, ElectricLime, RoundedCornerShape(5.dp))
                    .clickable { controller.addOrUpdateKeyframeAtPlayhead(selectedKf?.easing ?: SharedEasingCurve.EASE_IN_OUT) }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("desktop_kf_add_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Keyframe", tint = ElectricLime, modifier = Modifier.size(12.dp))
                Text("Key @ ${formatSharedTimecode(localPlayheadMs)}", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = ElectricLime, fontWeight = FontWeight.Bold)
            }

            if (selectedKf != null) {
                IconButton(
                    onClick = { controller.deleteKeyframe(clip.id, selectedKf.id) },
                    modifier = Modifier.size(22.dp).testTag("desktop_kf_delete_button")
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Keyframe", tint = ErrorCrimson, modifier = Modifier.size(14.dp))
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Visual Easing Curve Preset Selector with Miniature Curve Graphs
            SharedEasingCurve.entries.forEach { curve ->
                val isCurveActive = (selectedKf?.easing ?: SharedEasingCurve.EASE_IN_OUT) == curve
                val curveAccent = parseKeyframeHex(curve.accentHex, ElectricLime)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isCurveActive) curveAccent.copy(alpha = 0.22f) else StudioSlate)
                        .border(1.dp, if (isCurveActive) curveAccent else BorderHairline, RoundedCornerShape(5.dp))
                        .clickable {
                            if (selectedKf != null) {
                                controller.setKeyframeEasing(clip.id, selectedKf.id, curve)
                            } else {
                                controller.addOrUpdateKeyframeAtPlayhead(curve)
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                        .testTag("desktop_kf_easing_${curve.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Canvas(modifier = Modifier.size(16.dp, 12.dp)) {
                        val p = Path()
                        val steps = 14
                        for (s in 0..steps) {
                            val t = s.toFloat() / steps
                            val ev = curve.evaluate(t).coerceIn(-0.15f, 1.15f)
                            val x = t * size.width
                            val y = size.height - ((ev + 0.15f) / 1.30f) * size.height
                            if (s == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        drawPath(p, color = if (isCurveActive) curveAccent else SilverMuted, style = Stroke(width = 1.6f, cap = StrokeCap.Round))
                    }
                    Text(
                        text = curve.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = if (isCurveActive) ChalkWhite else SilverMuted
                    )
                }
            }
        }

        // Interactive Curve Graph Canvas
        val latestSorted by rememberUpdatedState(sortedKfs)
        val latestDuration by rememberUpdatedState(clipDurationMs)
        val latestClipStart by rememberUpdatedState(activeRange.startMs)
        val latestClipId by rememberUpdatedState(clip.id)
        var draggingKfId by remember { mutableStateOf<String?>(null) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioSlate)
                .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                .pointerInput(clip.id, clipDurationMs) {
                    detectTapGestures { pos ->
                        val pad = 16f
                        val w = (size.width - pad * 2f).coerceAtLeast(1f)
                        val hit = latestSorted.minByOrNull { kf ->
                            val kx = pad + (kf.timeOffsetMs.toFloat() / latestDuration) * w
                            abs(kx - pos.x)
                        }?.takeIf { kf ->
                            val kx = pad + (kf.timeOffsetMs.toFloat() / latestDuration) * w
                            abs(kx - pos.x) <= 18f
                        }
                        if (hit != null) {
                            controller.selectKeyframe(hit.id)
                            controller.scrubTo(latestClipStart + hit.timeOffsetMs, allowSnap = false)
                        } else {
                            val frac = ((pos.x - pad) / w).coerceIn(0f, 1f)
                            controller.scrubTo(latestClipStart + (frac * latestDuration).toLong(), allowSnap = false)
                        }
                    }
                }
                .pointerInput(clip.id, clipDurationMs) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val pad = 16f
                            val w = (size.width - pad * 2f).coerceAtLeast(1f)
                            val hit = latestSorted.minByOrNull { kf ->
                                val kx = pad + (kf.timeOffsetMs.toFloat() / latestDuration) * w
                                abs(kx - start.x)
                            }?.takeIf { kf ->
                                val kx = pad + (kf.timeOffsetMs.toFloat() / latestDuration) * w
                                abs(kx - start.x) <= 22f
                            }
                            draggingKfId = hit?.id
                            if (hit != null) controller.selectKeyframe(hit.id)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pad = 16f
                            val w = (size.width - pad * 2f).coerceAtLeast(1f)
                            val frac = ((change.position.x - pad) / w).coerceIn(0f, 1f)
                            val targetLocal = (frac * latestDuration).toLong()
                            val dragId = draggingKfId
                            if (dragId != null) {
                                controller.moveKeyframe(latestClipId, dragId, targetLocal)
                            }
                            controller.scrubTo(latestClipStart + targetLocal, allowSnap = false)
                        },
                        onDragEnd = { draggingKfId = null },
                        onDragCancel = { draggingKfId = null }
                    )
                }
                .testTag("desktop_kf_curve_canvas")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padX = 16f
                val padY = 10f
                val graphW = (size.width - padX * 2f).coerceAtLeast(1f)
                val graphH = (size.height - padY * 2f).coerceAtLeast(1f)

                // Horizontal reference grid lines
                for (row in 0..2) {
                    val gy = padY + (row / 2f) * graphH
                    drawLine(
                        color = BorderHairline.copy(alpha = 0.65f),
                        start = Offset(padX, gy),
                        end = Offset(padX + graphW, gy),
                        strokeWidth = 1f,
                        pathEffect = if (row == 1) PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) else null
                    )
                }

                // Plotted real easing curve across entire clip duration
                val curvePath = Path()
                val fillPath = Path()
                val steps = 80
                for (s in 0..steps) {
                    val frac = s.toFloat() / steps
                    val sampleMs = (frac * clipDurationMs).toLong()
                    val eval = SharedKeyframeEvaluator.evaluate(clip, sampleMs)
                    val norm = SharedKeyframeEvaluator.normalizedPropertyValue(eval, activeProp)
                    val px = padX + frac * graphW
                    val py = padY + (1f - norm) * graphH
                    if (s == 0) {
                        curvePath.moveTo(px, py)
                        fillPath.moveTo(px, padY + graphH)
                        fillPath.lineTo(px, py)
                    } else {
                        curvePath.lineTo(px, py)
                        fillPath.lineTo(px, py)
                    }
                }
                fillPath.lineTo(padX + graphW, padY + graphH)
                fillPath.close()

                drawPath(fillPath, color = propColor.copy(alpha = 0.12f))
                drawPath(curvePath, color = propColor, style = Stroke(width = 2.4f, cap = StrokeCap.Round))

                // Diamond keyframe nodes on the curve
                sortedKfs.forEach { kf ->
                    val frac = (kf.timeOffsetMs.toFloat() / clipDurationMs).coerceIn(0f, 1f)
                    val eval = SharedKeyframeEvaluator.evaluate(clip, kf.timeOffsetMs)
                    val norm = SharedKeyframeEvaluator.normalizedPropertyValue(eval, activeProp)
                    val kx = padX + frac * graphW
                    val ky = padY + (1f - norm) * graphH
                    val isSel = kf.id == selectedKf?.id || kf.id == draggingKfId
                    val r = if (isSel) 7.5f else 5.5f
                    val diamond = Path().apply {
                        moveTo(kx, ky - r)
                        lineTo(kx + r, ky)
                        lineTo(kx, ky + r)
                        lineTo(kx - r, ky)
                        close()
                    }
                    drawPath(diamond, color = if (isSel) ElectricLime else ChalkWhite, style = Fill)
                    drawPath(diamond, color = ObsidianBg, style = Stroke(width = 1.6f))
                }

                // Live local playhead line inside curve graph
                val phX = padX + (localPlayheadMs.toFloat() / clipDurationMs).coerceIn(0f, 1f) * graphW
                drawLine(ElectricLime, Offset(phX, 0f), Offset(phX, size.height), strokeWidth = 1.8f)
            }

            // Live Evaluated Value Readout Overlay (top-right inside graph)
            val liveEval = SharedKeyframeEvaluator.evaluate(clip, localPlayheadMs)
            val readout = when (activeProp) {
                SharedKeyframeProperty.SCALE -> "Scale ${(liveEval.scale * 100).toInt()}%"
                SharedKeyframeProperty.OPACITY -> "Opacity ${(liveEval.opacity * 100).toInt()}%"
                SharedKeyframeProperty.ROTATION -> "Rot ${liveEval.rotationDeg.toInt()}°"
                SharedKeyframeProperty.POSITION_X -> "Pos X ${(liveEval.offsetXNorm * 100).toInt()}%"
                SharedKeyframeProperty.POSITION_Y -> "Pos Y ${(liveEval.offsetYNorm * 100).toInt()}%"
            }
            Text(
                text = "$readout · ${selectedKf?.easing?.label ?: "No Keyframes"}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = ElectricLime,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ObsidianBg.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

private fun parseKeyframeHex(hex: String, fallback: Color): Color = runCatching {
    val clean = hex.removePrefix("#")
    val rgb = clean.toLong(16)
    if (clean.length == 6) Color(0xFF000000L or rgb) else Color(rgb)
}.getOrDefault(fallback)

package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.DoodlePoint
import com.example.model.DoodleStroke
import com.example.model.DoodleTool
import com.example.model.FeatureHelpTopic
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.SilverMuted
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class DoodleBrushState(
    val tool: DoodleTool = DoodleTool.ARROW,
    val colorArgb: Long = 0xFFF59E0B,
    val strokeWidthDp: Float = 5f,
    val durationMs: Long = 4000L
)

/**
 * Renders active vector [DoodleStroke] callouts over the video preview stage and—when
 * [drawingEnabled] is true—captures freehand finger gestures to draw Pen, Highlighter,
 * Arrow, Circle, and Box callouts directly on the frame.
 */
@Composable
fun DoodleStageLayer(
    activeStrokes: List<DoodleStroke>,
    drawingEnabled: Boolean,
    brush: DoodleBrushState,
    playheadMs: Long,
    onCommitStroke: (DoodleStroke) -> Unit,
    modifier: Modifier = Modifier
) {
    val livePoints = remember { mutableStateListOf<DoodlePoint>() }
    val latestBrush by rememberUpdatedState(brush)
    val latestPlayhead by rememberUpdatedState(playheadMs)
    val latestCommit by rememberUpdatedState(onCommitStroke)

    val drawModifier = if (drawingEnabled) {
        modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { start ->
                        livePoints.clear()
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        livePoints.add(DoodlePoint((start.x / w).coerceIn(0f, 1f), (start.y / h).coerceIn(0f, 1f)))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val pt = DoodlePoint(
                            (change.position.x / w).coerceIn(0f, 1f),
                            (change.position.y / h).coerceIn(0f, 1f)
                        )
                        if (latestBrush.tool == DoodleTool.PEN || latestBrush.tool == DoodleTool.HIGHLIGHTER) {
                            livePoints.add(pt)
                        } else {
                            if (livePoints.size <= 1) livePoints.add(pt)
                            else livePoints[livePoints.lastIndex] = pt
                        }
                    },
                    onDragEnd = {
                        if (livePoints.size >= 2) {
                            val b = latestBrush
                            latestCommit(
                                DoodleStroke(
                                    tool = b.tool,
                                    colorArgb = b.colorArgb,
                                    strokeWidthDp = b.strokeWidthDp,
                                    points = livePoints.toList(),
                                    startTimeMs = latestPlayhead,
                                    durationMs = b.durationMs
                                )
                            )
                        }
                        livePoints.clear()
                    },
                    onDragCancel = { livePoints.clear() }
                )
            }
            .testTag("doodle_interactive_canvas")
    } else {
        modifier.fillMaxSize()
    }

    Canvas(modifier = drawModifier) {
        activeStrokes.forEach { stroke ->
            drawDoodleStroke(stroke)
        }
        if (drawingEnabled && livePoints.size >= 2) {
            drawDoodleStroke(
                DoodleStroke(
                    tool = brush.tool,
                    colorArgb = brush.colorArgb,
                    strokeWidthDp = brush.strokeWidthDp,
                    points = livePoints.toList()
                )
            )
        }
    }
}

private fun DrawScope.drawDoodleStroke(stroke: DoodleStroke) {
    if (stroke.points.size < 2) return
    val baseColor = Color(stroke.colorArgb)
    val effectiveColor = if (stroke.tool == DoodleTool.HIGHLIGHTER) {
        baseColor.copy(alpha = 0.42f)
    } else {
        baseColor
    }
    val strokePx = if (stroke.tool == DoodleTool.HIGHLIGHTER) {
        (stroke.strokeWidthDp * 2.6f).dp.toPx()
    } else {
        stroke.strokeWidthDp.dp.toPx()
    }
    val first = Offset(stroke.points.first().x * size.width, stroke.points.first().y * size.height)
    val last = Offset(stroke.points.last().x * size.width, stroke.points.last().y * size.height)

    when (stroke.tool) {
        DoodleTool.PEN, DoodleTool.HIGHLIGHTER -> {
            val path = Path()
            stroke.points.forEachIndexed { idx, pt ->
                val px = pt.x * size.width
                val py = pt.y * size.height
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = effectiveColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        DoodleTool.ARROW -> {
            drawLine(
                color = effectiveColor,
                start = first,
                end = last,
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            val angle = atan2((last.y - first.y).toDouble(), (last.x - first.x).toDouble())
            val headLen = (strokePx * 3.8f).coerceIn(18f, 64f)
            val spread = 0.48
            val p1 = Offset(
                x = (last.x - headLen * cos(angle - spread)).toFloat(),
                y = (last.y - headLen * sin(angle - spread)).toFloat()
            )
            val p2 = Offset(
                x = (last.x - headLen * cos(angle + spread)).toFloat(),
                y = (last.y - headLen * sin(angle + spread)).toFloat()
            )
            drawLine(color = effectiveColor, start = last, end = p1, strokeWidth = strokePx, cap = StrokeCap.Round)
            drawLine(color = effectiveColor, start = last, end = p2, strokeWidth = strokePx, cap = StrokeCap.Round)
        }
        DoodleTool.CIRCLE -> {
            val left = min(first.x, last.x)
            val top = min(first.y, last.y)
            val w = kotlin.math.abs(last.x - first.x).coerceAtLeast(8f)
            val h = kotlin.math.abs(last.y - first.y).coerceAtLeast(8f)
            drawOval(
                color = effectiveColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = strokePx)
            )
        }
        DoodleTool.RECTANGLE -> {
            val left = min(first.x, last.x)
            val top = min(first.y, last.y)
            val w = kotlin.math.abs(last.x - first.x).coerceAtLeast(8f)
            val h = kotlin.math.abs(last.y - first.y).coerceAtLeast(8f)
            drawRect(
                color = effectiveColor,
                topLeft = Offset(left, top),
                size = Size(w, h),
                style = Stroke(width = strokePx, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun DoodleInspectorPanel(
    brush: DoodleBrushState,
    totalStrokes: Int,
    onUpdateBrush: (DoodleBrushState) -> Unit,
    onUndoLastStroke: () -> Unit,
    onClearAllStrokes: () -> Unit,
    onClose: () -> Unit
) {
    val swatches = remember {
        listOf(0xFFF59E0BL, 0xFFEF4444L, 0xFF38BDF8L, 0xFF10B981L, 0xFFA855F7L, 0xFFFFFFFFL, 0xFF000000L)
    }

    Surface(
        color = InspectorCharcoal,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("doodle_inspector_panel")
    ) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            InspectorHeader(
                title = "Doodle & Callout Layer ($totalStrokes)",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.DOODLE_CALLOUTS,
                trailingAction = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onUndoLastStroke,
                            enabled = totalStrokes > 0,
                            modifier = Modifier.testTag("doodle_undo_stroke_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo stroke", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Undo", style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = onClearAllStrokes,
                            enabled = totalStrokes > 0,
                            modifier = Modifier.testTag("doodle_clear_all_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear doodles", tint = if (totalStrokes > 0) ErrorCrimson else SilverMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            )

            Text(
                text = "Draw directly on the video preview above with your finger.",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Tool picker
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DoodleTool.entries.forEach { tool ->
                    val picked = brush.tool == tool
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                            .clickable { onUpdateBrush(brush.copy(tool = tool)) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("doodle_tool_${tool.name.lowercase()}")
                    ) {
                        Text(tool.displayName, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Color swatches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                swatches.forEach { argb ->
                    val picked = brush.colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (picked) 2.5.dp else 1.dp, if (picked) ChalkWhite else BorderHairline, CircleShape)
                            .clickable { onUpdateBrush(brush.copy(colorArgb = argb)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Size", style = MaterialTheme.typography.labelSmall, color = SilverMuted, modifier = Modifier.width(54.dp))
                Slider(
                    value = brush.strokeWidthDp,
                    onValueChange = { onUpdateBrush(brush.copy(strokeWidthDp = it)) },
                    valueRange = 2f..14f,
                    colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail),
                    modifier = Modifier.weight(1f)
                )
                Text("${brush.strokeWidthDp.roundToInt()}dp", style = MaterialTheme.typography.labelSmall, color = CinemaAmber, modifier = Modifier.width(38.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Show", style = MaterialTheme.typography.labelSmall, color = SilverMuted, modifier = Modifier.width(54.dp))
                Slider(
                    value = (brush.durationMs / 1000f).coerceIn(1f, 15f),
                    onValueChange = { onUpdateBrush(brush.copy(durationMs = (it * 1000f).toLong())) },
                    valueRange = 1f..15f,
                    colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail),
                    modifier = Modifier.weight(1f)
                )
                Text("${(brush.durationMs / 1000f).roundToInt()}s", style = MaterialTheme.typography.labelSmall, color = CinemaAmber, modifier = Modifier.width(38.dp))
            }
        }
    }
}

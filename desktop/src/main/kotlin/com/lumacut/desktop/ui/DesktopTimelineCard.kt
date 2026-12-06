package com.lumacut.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopSelection
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedTrackKind
import com.lumacut.shared.formatFrameAccurateTimecode
import com.lumacut.shared.formatSharedTimecode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Full-Width Modular Bottom Card ("Timeline 1"):
 * - Multi-timeline tabs, dedicated toolbar with Keyframe Curve Editor toggle & multi-layer track controls
 * - Optional collapsible Visual Keyframe & Easing Curve Drawer directly above the tracks
 * - Fixed Center Cutting Playhead Cursor (tracks glide underneath the centered Electric Lime cutting blade,
 *   never snapping back to 00:00:00 when reaching the end of the timeline)
 */
@Composable
fun DesktopTimelineCard(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .testTag("desktop_timeline_card")
    ) {
        // 1. Timeline Tab Strip + Dedicated Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .background(ObsidianBg.copy(alpha = 0.55f))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Multi-Timeline Sequence Tabs
            val seqList = state.timeline.sequences.ifEmpty {
                listOf(com.lumacut.shared.SharedTimelineSequence(id = state.timeline.activeSequenceId, name = "Timeline 1"))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                seqList.forEach { seq ->
                    val isActive = seq.id == state.timeline.activeSequenceId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isActive) ActiveRail else ObsidianBg)
                            .border(1.dp, if (isActive) ElectricLime.copy(alpha = 0.6f) else BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { controller.switchSequence(seq.id) }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isActive) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(ElectricLime)
                            )
                        }
                        Text(
                            seq.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isActive) ChalkWhite else SilverMuted,
                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                        .clickable { controller.createNewSequence() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("desktop_new_sequence_button")
                ) {
                    Text("+ Cut", style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.Bold)
                }
            }

            ToolbarDivider()

            // Primary Edit Tools
            TimelineToolIcon(Icons.Default.Add, "Import Video", ElectricLime, onPickVideoFiles)
            TimelineToolIcon(Icons.AutoMirrored.Filled.Undo, "Undo (Ctrl+Z)", if (state.canUndo) ChalkWhite else SlateDim, { controller.undo() }, state.canUndo)
            TimelineToolIcon(Icons.AutoMirrored.Filled.Redo, "Redo (Ctrl+Y)", if (state.canRedo) ChalkWhite else SlateDim, { controller.redo() }, state.canRedo)
            TimelineToolIcon(Icons.Default.ContentCut, "Split at Center Cursor (S)", ElectricLime, { controller.splitAtPlayhead() })
            TimelineToolIcon(Icons.Default.ContentCopy, "Duplicate (Ctrl+D)", ChalkWhite, { controller.duplicateSelected() })
            TimelineToolIcon(
                Icons.Default.DeleteOutline,
                "Delete Selected (Del)",
                if (state.selection != DesktopSelection.None) ErrorCrimson else SlateDim,
                { controller.deleteSelected() },
                enabled = state.selection != DesktopSelection.None
            )

            ToolbarDivider()

            // Hand Tool Toggle
            TimelineToggleChip(
                label = if (state.isHandToolMode) "Hand" else "Select",
                icon = Icons.Default.PanTool,
                active = state.isHandToolMode,
                activeColor = ElectricLime,
                onClick = { controller.toggleHandToolMode() }
            )

            // Magnetic Snap Toggle
            TimelineToggleChip(
                label = "Snap",
                icon = null,
                active = state.timeline.magneticSnapEnabled,
                activeColor = ElectricLime,
                onClick = { controller.toggleMagneticSnap() },
                testTag = "desktop_magnetic_snap_toggle"
            )

            // Global Mute All Videos Toggle
            TimelineToggleChip(
                label = if (state.timeline.muteAllImportedVideos) "Videos Muted" else "Mute Videos",
                icon = if (state.timeline.muteAllImportedVideos) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                active = state.timeline.muteAllImportedVideos,
                activeColor = ErrorCrimson,
                onClick = { controller.toggleMuteAllImportedVideos() },
                testTag = "desktop_mute_all_videos_toggle"
            )

            ToolbarDivider()

            // Quick Add Text / Audio / Marker + Multi-Layer Track Controls + Keyframe Curve Drawer
            TimelineToolIcon(Icons.Default.TextFields, "Add Title at Playhead", TrackOverlayEmerald, { controller.addTextOverlay("New Title") })
            TimelineToolIcon(Icons.Default.LibraryMusic, "Import Audio to Media Bin", TrackAudioRose, onPickAudioFiles)
            TimelineToolIcon(Icons.Default.Bookmark, "Add Chapter Marker (M)", ElectricLime, {
                controller.addChapterMarker("Chapter ${state.timeline.chapterMarkers.size + 1}")
                controller.selectInspector(DesktopInspectorTab.MARKERS)
            })
            TimelineToggleChip(
                label = "+V Layer",
                icon = Icons.Default.Add,
                active = false,
                activeColor = TrackVideoBlue,
                onClick = { controller.addVideoTrackLayer() },
                testTag = "desktop_add_video_layer_button"
            )
            TimelineToggleChip(
                label = "+A Track",
                icon = Icons.Default.Add,
                active = false,
                activeColor = TrackAudioRose,
                onClick = { controller.addAudioTrackLayer() },
                testTag = "desktop_add_audio_track_button"
            )
            TimelineToggleChip(
                label = "◆ Keyframes",
                icon = null,
                active = state.showKeyframeDrawer,
                activeColor = ElectricLime,
                onClick = { controller.toggleKeyframeDrawer() },
                testTag = "desktop_keyframes_drawer_toggle"
            )
            if (state.selectedVideoClip != null) {
                TimelineToggleChip(
                    label = "+◆",
                    icon = null,
                    active = false,
                    activeColor = ElectricLime,
                    onClick = { controller.addOrUpdateKeyframeAtPlayhead() },
                    testTag = "desktop_quick_add_keyframe_button"
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            if (state.snapGuideLabel != null) {
                Text(
                    text = state.snapGuideLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLime
                )
            }

            // Zoom Controls: Fit-to-View, -, Logarithmic Slider, +, % Readout
            TimelineToolIcon(Icons.Default.FitScreen, "Fit to View (0)", ElectricLime, { controller.fitTimelineToView() }, testTag = "desktop_zoom_fit_button")
            TimelineToolIcon(Icons.Default.ZoomOut, "Zoom Out (-)", SilverMuted, { controller.zoomOut() }, testTag = "desktop_zoom_out_button")
            Slider(
                value = state.zoomState.toNormalizedSlider(),
                onValueChange = { controller.setZoomNormalizedSlider(it) },
                colors = SliderDefaults.colors(
                    thumbColor = ElectricLime,
                    activeTrackColor = ElectricLime,
                    inactiveTrackColor = ActiveRail
                ),
                modifier = Modifier.width(96.dp).testTag("desktop_zoom_slider")
            )
            TimelineToolIcon(Icons.Default.ZoomIn, "Zoom In (+)", SilverMuted, { controller.zoomIn() }, testTag = "desktop_zoom_in_button")
            Text(
                text = "${state.zoomState.zoomPercent}%",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = SilverMuted,
                modifier = Modifier.width(38.dp)
            )

            // Stereo Meter Toggle
            TimelineToggleChip(
                label = "dB",
                icon = Icons.Default.GraphicEq,
                active = state.showAudioMeter,
                activeColor = ElectricLime,
                onClick = { controller.toggleAudioMeter() },
                testTag = "desktop_toggle_audio_meter"
            )
        }

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        // Optional Visual Keyframe & Easing Curve Drawer directly above the timeline tracks
        if (state.showKeyframeDrawer) {
            DesktopKeyframeCurveDrawer(
                state = state,
                controller = controller
            )
            HorizontalDivider(color = BorderHairline, thickness = 1.dp)
        }

        // 2. Track Area + Right-Docked Stereo L/R Audio Level Meter
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            DesktopMultiTrackCanvas(
                state = state,
                controller = controller,
                modifier = Modifier.weight(1f).fillMaxHeight()
            )
            if (state.showAudioMeter) {
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(BorderHairline))
                DesktopStereoAudioMeter(state = state)
            }
        }
    }
}

@Composable
private fun DesktopMultiTrackCanvas(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val dpPerSec = state.zoomState.dpPerSecond
    val pxPerMs = with(density) { (dpPerSec.dp.toPx()) / 1000f }.coerceAtLeast(0.001f)
    val contentDurationMs = state.timeline.totalDurationMs
    val canvasDurationMs = maxOf(contentDurationMs, 20_000L)
    val contentTrackWidthDp = ((canvasDurationMs / 1000f) * dpPerSec).dp
    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val headerWidth = 112.dp

    val videoTrackCount = state.timeline.effectiveVideoTrackCount
    val audioTrackCount = state.timeline.effectiveAudioTrackCount
    val videoTrackIndicesTopDown = (videoTrackCount - 1 downTo 0).toList()
    val audioTrackIndices = (0 until audioTrackCount).toList()

    // Bidirectional scroll <-> playhead synchronization for the Fixed Center Cutting Cursor.
    // Guarantees scrolling to the end of the timeline ALWAYS parks cleanly at totalDurationMs
    // and NEVER jumps or snaps back to 00:00:00.
    var isProgrammaticScroll by remember { mutableStateOf(false) }
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestContentDurationMs by rememberUpdatedState(contentDurationMs)
    val latestIsPlaying by rememberUpdatedState(state.isPlaying)
    val latestPlayheadMs by rememberUpdatedState(state.playheadMs)

    LaunchedEffect(hScroll) {
        snapshotFlow { hScroll.value to hScroll.isScrollInProgress }
            .distinctUntilChanged()
            .collect { (scrollPx, scrolling) ->
                if (scrolling && !isProgrammaticScroll) {
                    if (latestIsPlaying) {
                        controller.pausePlayback()
                    }
                    val targetMs = (scrollPx / latestPxPerMs)
                        .roundToLong()
                        .coerceIn(0L, latestContentDurationMs.coerceAtLeast(0L))
                    if (abs(targetMs - latestPlayheadMs) >= 1L) {
                        controller.scrubTo(targetMs, allowSnap = false)
                    }
                }
            }
    }

    LaunchedEffect(state.playheadMs, pxPerMs, hScroll.maxValue) {
        if (!hScroll.isScrollInProgress) {
            val desiredPx = (state.playheadMs * pxPerMs).roundToInt().coerceIn(0, hScroll.maxValue)
            if (abs(hScroll.value - desiredPx) >= 1) {
                isProgrammaticScroll = true
                try {
                    hScroll.scrollTo(desiredPx)
                } finally {
                    isProgrammaticScroll = false
                }
            }
        }
    }

    Row(modifier = modifier.background(ObsidianBg.copy(alpha = 0.35f))) {
        // Compact Left Track Headers (Dynamic Stacked Vn..V1, T1, A1..An)
        Column(
            modifier = Modifier
                .width(headerWidth)
                .fillMaxHeight()
                .background(StudioSlate)
                .verticalScroll(vScroll)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(ObsidianBg.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    "TRACKS (${videoTrackCount}V·${audioTrackCount}A)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim,
                    fontSize = 9.sp
                )
            }
            HorizontalDivider(color = BorderHairline)
            videoTrackIndicesTopDown.forEach { vIdx ->
                val accent = videoTrackAccent(vIdx)
                DesktopTrackHeaderCell(
                    code = "V${vIdx + 1}",
                    title = if (vIdx == 0) "Main Video" else "Overlay PiP",
                    accent = accent,
                    locked = state.timeline.trackFlags.videoTrackLocked,
                    solo = state.timeline.trackFlags.videoTrackSolo,
                    muted = state.timeline.muteAllImportedVideos,
                    onToggleLock = { controller.toggleTrackLock(SharedTrackKind.VIDEO) },
                    onToggleSolo = { controller.toggleTrackSolo(SharedTrackKind.VIDEO) },
                    heightDp = 64
                )
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))
            }
            DesktopTrackHeaderCell(
                code = "T1",
                title = "Titles",
                accent = TrackOverlayEmerald,
                locked = state.timeline.trackFlags.textTrackLocked,
                solo = false,
                muted = false,
                onToggleLock = { controller.toggleTrackLock(SharedTrackKind.TEXT) },
                onToggleSolo = {},
                heightDp = 38
            )
            HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))
            audioTrackIndices.forEach { aIdx ->
                val accent = audioTrackAccent(aIdx)
                DesktopTrackHeaderCell(
                    code = "A${aIdx + 1}",
                    title = if (aIdx == 0) "Audio Main" else "Audio Layer",
                    accent = accent,
                    locked = state.timeline.trackFlags.audioTrackLocked,
                    solo = state.timeline.trackFlags.audioTrackSolo,
                    muted = false,
                    onToggleLock = { controller.toggleTrackLock(SharedTrackKind.AUDIO) },
                    onToggleSolo = { controller.toggleTrackSolo(SharedTrackKind.AUDIO) },
                    heightDp = 50
                )
                HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))
            }
        }

        Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(BorderHairline))

        // Scrollable Horizontal Track Canvas with Fixed Center Cutting Cursor
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(state.playheadMs, state.zoomState) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                                val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (deltaY != 0f) {
                                    val factor = if (deltaY < 0f) 1.16f else 1f / 1.16f
                                    val nextZoom = state.zoomState.scaleBy(factor)
                                    controller.scaleZoomBy(factor)
                                    val newPxPerMs = with(density) { nextZoom.dpPerSecond.dp.toPx() / 1000f }
                                    val targetScroll = (state.playheadMs * newPxPerMs).roundToInt().coerceAtLeast(0)
                                    coroutineScope.launch {
                                        isProgrammaticScroll = true
                                        try {
                                            hScroll.scrollTo(targetScroll)
                                        } finally {
                                            isProgrammaticScroll = false
                                        }
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
                .testTag("desktop_timeline_canvas")
        ) {
            val viewportW = maxWidth.value
            val halfViewportDp = (maxWidth / 2f).coerceAtLeast(120.dp)
            LaunchedEffect(viewportW) { controller.updateViewportWidth(viewportW) }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(hScroll)
                    .verticalScroll(vScroll)
            ) {
                // Leading and trailing half-viewport padding ensures timestamp 0ms and timestamp
                // totalDurationMs both align dead-center under the fixed middle cutting needle.
                Column(
                    modifier = Modifier
                        .padding(start = halfViewportDp, end = halfViewportDp)
                        .width(contentTrackWidthDp)
                ) {
                    // Timecode Ruler (click jumps under center cursor; drag glides tracks under center cursor)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .background(ObsidianBg.copy(alpha = 0.7f))
                            .pointerInput(pxPerMs, contentDurationMs) {
                                detectTapGestures { offset ->
                                    val tappedMs = (offset.x / pxPerMs)
                                        .roundToLong()
                                        .coerceIn(0L, contentDurationMs.coerceAtLeast(0L))
                                    controller.scrubTo(tappedMs, allowSnap = true)
                                }
                            }
                            .pointerInput(pxPerMs, contentDurationMs) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    change.consume()
                                    val nextScroll = (hScroll.value - dragAmount)
                                        .roundToInt()
                                        .coerceIn(0, hScroll.maxValue)
                                    val nextMs = (nextScroll / pxPerMs)
                                        .roundToLong()
                                        .coerceIn(0L, contentDurationMs.coerceAtLeast(0L))
                                    coroutineScope.launch {
                                        isProgrammaticScroll = true
                                        try {
                                            hScroll.scrollTo(nextScroll)
                                        } finally {
                                            isProgrammaticScroll = false
                                        }
                                    }
                                    controller.scrubTo(nextMs, allowSnap = false)
                                }
                            }
                    ) {
                        val rulerSpec = state.zoomState.rulerSpec()
                        val majorStepMs = rulerSpec.majorTickMs.coerceAtLeast(100L)
                        val minorStepMs = rulerSpec.minorTickMs.coerceAtLeast(10L)
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var tickMs = 0L
                            while (tickMs <= canvasDurationMs) {
                                val x = tickMs * pxPerMs
                                drawLine(SlateDim, Offset(x, size.height * 0.45f), Offset(x, size.height), 1f)
                                var subMs = tickMs + minorStepMs
                                while (subMs < tickMs + majorStepMs && subMs <= canvasDurationMs) {
                                    val mx = subMs * pxPerMs
                                    if (mx <= size.width) {
                                        drawLine(BorderHairline, Offset(mx, size.height * 0.72f), Offset(mx, size.height), 1f)
                                    }
                                    subMs += minorStepMs
                                }
                                tickMs += majorStepMs
                            }
                        }
                        var labelMs = 0L
                        while (labelMs <= canvasDurationMs) {
                            Text(
                                text = formatFrameAccurateTimecode(labelMs, fps = state.exportFps),
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                color = SilverMuted,
                                modifier = Modifier.offset(x = ((labelMs / 1000f) * dpPerSec).dp + 3.dp, y = 2.dp)
                            )
                            labelMs += majorStepMs
                        }

                        // Chapter Marker Diamonds
                        state.timeline.chapterMarkers.forEach { marker ->
                            Box(
                                modifier = Modifier
                                    .offset(x = ((marker.timeMs / 1000f) * dpPerSec).dp - 5.dp, y = 14.dp)
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(ElectricLime)
                                    .clickable {
                                        controller.scrubTo(marker.timeMs, allowSnap = false)
                                        controller.selectInspector(DesktopInspectorTab.MARKERS)
                                    }
                            )
                        }
                    }

                    HorizontalDivider(color = BorderHairline)

                    // Stacked Video Tracks (Vn ... V2 Overlay PiP Layers above V1 Base Track)
                    val allRanges = state.timeline.allVideoClipRanges()
                    videoTrackIndicesTopDown.forEach { vIdx ->
                        val laneAccent = videoTrackAccent(vIdx)
                        val laneClips = allRanges.filter { it.clip.trackIndex == vIdx }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .background(ObsidianBg.copy(alpha = if (vIdx == 0) 0.28f else 0.18f))
                                .pointerInput(pxPerMs, contentDurationMs) {
                                    detectTapGestures { offset ->
                                        val tappedMs = (offset.x / pxPerMs)
                                            .roundToLong()
                                            .coerceIn(0L, contentDurationMs.coerceAtLeast(0L))
                                        controller.scrubTo(tappedMs, allowSnap = true)
                                    }
                                }
                        ) {
                            if (laneClips.isEmpty() && vIdx > 0) {
                                Text(
                                    text = "Overlay Layer V${vIdx + 1} — click +V${vIdx + 1} on any Media Bin item for Video-on-Video",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateDim.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
                                )
                            }
                            laneClips.forEach { placed ->
                                val clip = placed.clip
                                val leftDp = ((placed.startMs / 1000f) * dpPerSec).dp
                                val widthDp = (((placed.endMs - placed.startMs) / 1000f) * dpPerSec).dp.coerceAtLeast(36.dp)
                                val isSelected = state.selectedVideoClip?.id == clip.id
                                val effectivelyMuted = state.timeline.muteAllImportedVideos || clip.isMuted
                                val clipDurMs = (placed.endMs - placed.startMs).coerceAtLeast(1L)

                                Box(
                                    modifier = Modifier
                                        .offset(x = leftDp, y = 5.dp)
                                        .width(widthDp)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (vIdx == 0) Color(0xFF1A2538) else Color(0xFF192830))
                                        .border(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) ElectricLime else laneAccent.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(7.dp)
                                        )
                                        .clickable { controller.selectVideoClip(clip.id) }
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .background(if (isSelected) ElectricLime else laneAccent)
                                    )

                                    Canvas(modifier = Modifier.fillMaxSize().padding(top = 4.dp)) {
                                        val frameGap = 34.dp.toPx()
                                        var fx = frameGap
                                        while (fx < size.width) {
                                            drawLine(
                                                color = Color.White.copy(alpha = 0.08f),
                                                start = Offset(fx, 0f),
                                                end = Offset(fx, size.height * 0.68f),
                                                strokeWidth = 1f
                                            )
                                            fx += frameGap
                                        }
                                        val waveTop = size.height * 0.70f
                                        val waveHeight = size.height * 0.28f
                                        drawRect(
                                            color = Color(0xFF101724),
                                            topLeft = Offset(0f, waveTop),
                                            size = androidx.compose.ui.geometry.Size(size.width, waveHeight)
                                        )
                                        if (!effectivelyMuted && clip.hasAudioStream) {
                                            val bars = (size.width / 4.dp.toPx()).toInt().coerceAtLeast(4)
                                            val step = size.width / bars
                                            val seed = clip.id.hashCode()
                                            for (i in 0 until bars) {
                                                val amp = (0.25f + 0.72f * abs(sin((i + seed) * 0.45f))) * clip.volume.coerceIn(0.15f, 1f)
                                                val bh = waveHeight * amp
                                                drawLine(
                                                    color = laneAccent.copy(alpha = 0.85f),
                                                    start = Offset(i * step + 1.5f, waveTop + waveHeight - bh),
                                                    end = Offset(i * step + 1.5f, waveTop + waveHeight),
                                                    strokeWidth = 2f
                                                )
                                            }
                                        }

                                        // Visual Keyframe Diamond Indicators directly on the clip strip
                                        if (clip.keyframes.isNotEmpty()) {
                                            val kfY = size.height * 0.55f
                                            val r = 4.5f
                                            clip.keyframes.forEach { kf ->
                                                val frac = (kf.timeOffsetMs.toFloat() / clipDurMs.toFloat()).coerceIn(0.02f, 0.98f)
                                                val kx = frac * size.width
                                                val diamond = Path().apply {
                                                    moveTo(kx, kfY - r)
                                                    lineTo(kx + r, kfY)
                                                    lineTo(kx, kfY + r)
                                                    lineTo(kx - r, kfY)
                                                    close()
                                                }
                                                drawPath(diamond, ElectricLime, style = Fill)
                                                drawPath(diamond, ObsidianBg, style = Stroke(width = 1.2f))
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 7.dp, end = 6.dp, top = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = buildString {
                                                append(clip.displayName)
                                                if (vIdx > 0) append(" (${(clip.scale * 100).toInt()}%)")
                                                if (clip.keyframes.isNotEmpty()) append(" • ◆${clip.keyframes.size}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChalkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (effectivelyMuted) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeOff,
                                                contentDescription = "Muted",
                                                tint = ErrorCrimson,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))
                    }

                    // T1 Titles Track
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(ObsidianBg.copy(alpha = 0.2f))
                    ) {
                        state.timeline.textOverlays.forEach { overlay ->
                            val leftDp = ((overlay.startTimeMs / 1000f) * dpPerSec).dp
                            val widthDp = ((overlay.durationMs / 1000f) * dpPerSec).dp.coerceAtLeast(36.dp)
                            val isSelected = state.selectedTextOverlay?.id == overlay.id
                            Box(
                                modifier = Modifier
                                    .offset(x = leftDp, y = 4.dp)
                                    .width(widthDp)
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TrackOverlayEmerald.copy(alpha = 0.25f))
                                    .border(if (isSelected) 2.dp else 1.dp, if (isSelected) ElectricLime else TrackOverlayEmerald, RoundedCornerShape(6.dp))
                                    .clickable { controller.selectTextOverlay(overlay.id) }
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = overlay.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChalkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))

                    // Dynamic Stacked Audio Tracks (A1, A2, A3…)
                    audioTrackIndices.forEach { aIdx ->
                        val laneAccent = audioTrackAccent(aIdx)
                        val laneAudios = state.timeline.clipsOnAudioTrack(aIdx)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(ObsidianBg.copy(alpha = if (aIdx == 0) 0.25f else 0.17f))
                        ) {
                            if (laneAudios.isEmpty() && aIdx > 0) {
                                Text(
                                    text = "Audio Layer A${aIdx + 1} — click +A${aIdx + 1} on any audio item in Media Bin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateDim.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 12.dp)
                                )
                            }
                            laneAudios.forEach { audio ->
                                val leftDp = ((audio.startTimeMs / 1000f) * dpPerSec).dp
                                val widthDp = ((audio.durationMs / 1000f) * dpPerSec).dp.coerceAtLeast(36.dp)
                                val isSelected = state.selectedAudioClip?.id == audio.id
                                Box(
                                    modifier = Modifier
                                        .offset(x = leftDp, y = 5.dp)
                                        .width(widthDp)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(laneAccent.copy(alpha = 0.22f))
                                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) ElectricLime else laneAccent, RoundedCornerShape(6.dp))
                                        .clickable { controller.selectAudioClip(audio.id) }
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = "${audio.displayName} (${formatSharedTimecode(audio.durationMs)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = BorderHairline.copy(alpha = 0.55f))
                    }
                }
            }

            // FIXED CENTER CUTTING CURSOR: always pinned in the exact middle of the timeline viewport.
            // Every track scrolls smoothly beneath this blade so pressing Split (S) cuts cleanly in the middle.
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .width(24.dp)
                    .fillMaxHeight()
                    .testTag("desktop_fixed_center_playhead")
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    // Subtle dark backing halo so the Electric Lime cutting blade stays razor-sharp over bright clips
                    drawLine(
                        color = Color.Black.copy(alpha = 0.65f),
                        start = Offset(cx, 16.dp.toPx()),
                        end = Offset(cx, size.height),
                        strokeWidth = 4.dp.toPx()
                    )
                    // Top cutting-blade cap
                    val cap = Path().apply {
                        moveTo(cx - 8.dp.toPx(), 0f)
                        lineTo(cx + 8.dp.toPx(), 0f)
                        lineTo(cx + 8.dp.toPx(), 11.dp.toPx())
                        lineTo(cx, 18.dp.toPx())
                        lineTo(cx - 8.dp.toPx(), 11.dp.toPx())
                        close()
                    }
                    drawPath(cap, ElectricLime, style = Fill)
                    drawPath(cap, ObsidianBg, style = Stroke(width = 1.dp.toPx()))
                    // Crisp Electric Lime center cut line spanning all tracks
                    drawLine(
                        color = ElectricLime,
                        start = Offset(cx, 16.dp.toPx()),
                        end = Offset(cx, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
    }
}

private fun videoTrackAccent(trackIndex: Int): Color = when (trackIndex % 4) {
    0 -> TrackVideoBlue
    1 -> Color(0xFF06B6D4) // Cyan for V2 PiP
    2 -> Color(0xFFA855F7) // Violet for V3
    else -> Color(0xFFF59E0B) // Amber for V4+
}

private fun audioTrackAccent(trackIndex: Int): Color = when (trackIndex % 4) {
    0 -> TrackAudioRose
    1 -> Color(0xFFF59E0B) // Amber for A2
    2 -> Color(0xFF14B8A6) // Teal for A3
    else -> Color(0xFF818CF8) // Indigo for A4+
}

@Composable
private fun DesktopTrackHeaderCell(
    code: String,
    title: String,
    accent: Color,
    locked: Boolean,
    solo: Boolean,
    muted: Boolean,
    onToggleLock: () -> Unit,
    onToggleSolo: () -> Unit,
    heightDp: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height((heightDp - 16).coerceAtLeast(14).dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(code, style = MaterialTheme.typography.labelMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
            Text(
                text = if (muted) "Muted" else title,
                style = MaterialTheme.typography.labelSmall,
                color = if (muted) ErrorCrimson else SilverMuted,
                fontSize = 9.sp
            )
        }
        IconButton(onClick = onToggleLock, modifier = Modifier.size(22.dp)) {
            Icon(
                imageVector = if (locked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = "Lock $code",
                tint = if (locked) ElectricLime else SlateDim,
                modifier = Modifier.size(13.dp)
            )
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (solo) ElectricLime else ActiveRail)
                .clickable { onToggleSolo() },
            contentAlignment = Alignment.Center
        ) {
            Text("S", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = if (solo) OnLime else SilverMuted)
        }
    }
}

@Composable
private fun TimelineToolIcon(
    icon: ImageVector,
    desc: String,
    tint: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    testTag: String? = null
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .size(28.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun TimelineToggleChip(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String? = null
) {
    val bg = if (active) activeColor.copy(alpha = 0.2f) else ActiveRail
    val border = if (active) activeColor else BorderHairline
    val fg = if (active) activeColor else SilverMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(13.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ToolbarDivider() {
    Box(modifier = Modifier.width(1.dp).height(18.dp).background(BorderHairline))
}

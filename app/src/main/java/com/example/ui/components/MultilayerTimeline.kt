package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.theme.ErrorCrimson
import com.lumacut.shared.TimelineZoomState
import com.lumacut.shared.formatFrameAccurateTimecode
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.model.AudioClip
import com.example.model.CaptionClip
import com.example.model.FilterPreset
import com.example.model.FxLayer
import com.example.model.FxType
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.OverlayBlendMode
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.TextMotionPreset
import com.example.model.TimelineDocument
import com.example.model.TransitionType
import com.example.model.formatShortDuration
import com.example.model.resolveOpeningTransition
import com.example.model.resolveSeamTransition
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackAudioBg
import com.example.ui.theme.TrackAudioRose
import com.example.ui.theme.TrackFxBg
import com.example.ui.theme.TrackFxViolet
import com.example.ui.theme.TrackOverlayBg
import com.example.ui.theme.TrackOverlayEmerald
import com.example.ui.theme.TrackTextAmber
import com.example.ui.theme.TrackTextBg
import com.example.ui.theme.TrackVideoBg
import com.example.ui.theme.TrackVideoBlue
import com.example.ui.theme.TransitionGold
import com.example.model.TimelineScrubMath
import com.example.viewmodel.SelectedItem
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

import com.example.model.FeatureHelpTopic
import com.example.model.formatTimecode

private data class PrecisionTrimHudState(
    val clipId: String,
    val isLeftEdge: Boolean,
    val clipName: String,
    val cumulativeDeltaMs: Long
)

@Composable
fun MultilayerTimeline(
    timeline: TimelineDocument,
    playheadMs: Long,
    isPlaying: Boolean,
    zoom: Float,
    zoomState: TimelineZoomState = TimelineZoomState(scale = zoom, baseDpPerSecond = 64f),
    snapGuideLabel: String? = null,
    selection: SelectedItem,
    onSeek: (Long) -> Unit,
    onScaleZoom: (Float) -> Unit = {},
    onViewportWidthMeasured: (Float) -> Unit = {},
    onToggleVideoTrackLock: () -> Unit = {},
    onToggleVideoTrackSolo: () -> Unit = {},
    onToggleOverlayTrackLock: () -> Unit = {},
    onToggleAudioTrackLock: () -> Unit = {},
    onToggleAudioTrackSolo: () -> Unit = {},
    onPauseForScrub: () -> Unit = {},
    onSelectMainClip: (String) -> Unit,
    onSelectOverlay: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onSelectTransition: (String) -> Unit,
    onSelectCaption: (String) -> Unit = {},
    onSelectFx: (String) -> Unit = {},
    onTrimMainClip: (String, Long, Long) -> Unit,
    onTrimMainClipFinished: () -> Unit = {},
    onTrimMainClipToPlayhead: (Boolean) -> Unit = {},
    onTrimOverlay: (String, Long, Long) -> Unit,
    onTrimAudio: (String, Long, Long, Long) -> Unit,
    onMoveCaption: (String, Long, Long) -> Unit = { _, _, _ -> },
    onMoveFx: (String, Long, Long) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val effectiveZoom = remember(zoom, zoomState) {
        if (abs(zoomState.clampedScale - zoom) > 0.005f) zoomState.withScale(zoom) else zoomState
    }
    val pxPerSecDp = effectiveZoom.dpPerSecond
    val density = LocalDensity.current
    val pxPerMs = with(density) { (pxPerSecDp.dp.toPx()) / 1000f }

    val playableDurationMs = timeline.totalDurationMs.coerceAtLeast(0L)
    val totalDurationMs = maxOf(playableDurationMs, 10_000L)
    val totalTrackWidthDp = ((totalDurationMs / 1000f) * pxPerSecDp).dp
    val hScrollState = rememberScrollState()
    val vScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()

    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestPlayableDurationMs by rememberUpdatedState(playableDurationMs)
    val latestOnSeek by rememberUpdatedState(onSeek)
    val latestOnScaleZoom by rememberUpdatedState(onScaleZoom)
    val latestOnPauseForScrub by rememberUpdatedState(onPauseForScrub)

    var isProgrammaticScroll by remember { mutableStateOf(false) }
    var isDraggingPlayheadCap by remember { mutableStateOf(false) }
    var activeTrimHud by remember { mutableStateOf<PrecisionTrimHudState?>(null) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSlate)
            .pointerInput(Unit) {
                // Two-finger horizontal pinch-to-zoom anchored on the playhead without blocking 1-finger scroll
                awaitEachGesture {
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            val zoomChange = event.calculateZoom()
                            if (zoomChange.isFinite() && abs(zoomChange - 1f) > 0.015f) {
                                latestOnScaleZoom(zoomChange)
                                event.changes.forEach { it.consume() }
                            }
                        } else if (pressedCount == 0) {
                            break
                        }
                    }
                }
            }
            .testTag("multilayer_timeline")
    ) {
        val measuredViewportDp = maxWidth.value
        LaunchedEffect(measuredViewportDp) {
            onViewportWidthMeasured(measuredViewportDp)
        }
        val halfViewportDp = maxWidth / 2f
        val halfViewportPx = with(density) { halfViewportDp.toPx() }
        val latestHalfViewportPx by rememberUpdatedState(halfViewportPx)

        // 1. User horizontal timeline scroll -> scrubs playheadMs & video frame in real time
        LaunchedEffect(hScrollState) {
            snapshotFlow { hScrollState.value to hScrollState.isScrollInProgress }
                .collect { (scrollPx, scrolling) ->
                    if (scrolling && !isProgrammaticScroll && !isDraggingPlayheadCap && activeTrimHud == null) {
                        if (latestIsPlaying) {
                            latestOnPauseForScrub()
                        }
                        val targetMs = TimelineScrubMath.scrollPxToMs(
                            scrollPx = scrollPx,
                            pxPerMs = latestPxPerMs,
                            maxDurationMs = latestPlayableDurationMs
                        )
                        if (targetMs != latestPlayheadMs) {
                            latestOnSeek(targetMs)
                        }
                    }
                }
        }

        // 2. External playhead changes (playback, step buttons, beat snap, keyframe jump, tap, zoom) -> scroll timeline to center
        LaunchedEffect(playheadMs, pxPerMs, isPlaying) {
            if (!hScrollState.isScrollInProgress && !isDraggingPlayheadCap && activeTrimHud == null) {
                val targetScroll = TimelineScrubMath.msToScrollPx(playheadMs, pxPerMs)
                if (abs(hScrollState.value - targetScroll) > 1) {
                    isProgrammaticScroll = true
                    try {
                        hScrollState.scrollTo(targetScroll)
                    } finally {
                        isProgrammaticScroll = false
                    }
                }
            }
        }

        // Scrollable multi-track surface (scroll locked during active trim handle drag)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScrollState, enabled = activeTrimHud == null)
                .verticalScroll(vScrollState)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val ms = ((offset.x - latestHalfViewportPx) / latestPxPerMs)
                            .roundToLong()
                            .coerceIn(0L, latestPlayableDurationMs)
                        latestOnSeek(ms)
                    }
                }
        ) {
            val allTimelineBeatsMs = remember(timeline.audioClips) {
                timeline.audioClips
                    .flatMap { it.timelineBeatPositionsMs() }
                    .distinct()
                    .sorted()
            }

            // 1. Time Ruler Row (dynamic frame-accurate ticks + amber audio beat markers + chapter markers)
            TimeRulerRow(
                totalDurationMs = totalDurationMs,
                playableDurationMs = playableDurationMs,
                playheadMs = playheadMs,
                pxPerMs = pxPerMs,
                beatPositionsMs = allTimelineBeatsMs,
                chapterMarkers = timeline.chapterMarkers,
                zoomState = effectiveZoom,
                pxPerSecDp = pxPerSecDp,
                leadingPadding = halfViewportDp,
                trailingPadding = halfViewportDp,
                onScrubStart = {
                    isDraggingPlayheadCap = true
                    latestOnPauseForScrub()
                },
                onScrubToMs = { targetMs ->
                    latestOnSeek(targetMs)
                    coroutineScope.launch {
                        isProgrammaticScroll = true
                        try {
                            hScrollState.scrollTo(TimelineScrubMath.msToScrollPx(targetMs, latestPxPerMs))
                        } finally {
                            isProgrammaticScroll = false
                        }
                    }
                },
                onScrubEnd = {
                    isDraggingPlayheadCap = false
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 2. Stacked Overlay Layers (V2, V3... highest zIndex on top)
            val overlaysDesc = remember(timeline.overlays) {
                timeline.overlays.sortedByDescending { it.zIndex }
            }
            if (overlaysDesc.isNotEmpty()) {
                for (layer in overlaysDesc) {
                    val trackCode = "V${(layer.zIndex + 1).coerceAtLeast(2)}"
                    OverlayTrackRow(
                        trackCode = trackCode,
                        layer = layer,
                        isSelected = (selection as? SelectedItem.OverlayItem)?.overlayId == layer.id,
                        pxPerSecDp = pxPerSecDp,
                        pxPerMs = pxPerMs,
                        leadingPadding = halfViewportDp,
                        trailingPadding = halfViewportDp,
                        totalWidthDp = totalTrackWidthDp,
                        onSelect = { onSelectOverlay(layer.id) },
                        onTrim = { newStart, newDur -> onTrimOverlay(layer.id, newStart, newDur) }
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                }
            } else {
                TrackHintStrip(
                    trackCode = "V2",
                    icon = Icons.Default.Layers,
                    label = "Overlay Layers (PNG, Chroma Video & Titles)",
                    accent = TrackOverlayEmerald,
                    leadingPadding = halfViewportDp
                )
                Spacer(modifier = Modifier.height(5.dp))
            }

            // 2B. Dedicated Captions Track (CC) when subtitles exist
            if (timeline.captions.isNotEmpty()) {
                CaptionsTrackRow(
                    captions = timeline.captions,
                    selectedCaptionId = (selection as? SelectedItem.CaptionItem)?.captionId,
                    pxPerSecDp = pxPerSecDp,
                    pxPerMs = pxPerMs,
                    leadingPadding = halfViewportDp,
                    trailingPadding = halfViewportDp,
                    totalWidthDp = totalTrackWidthDp,
                    onSelectCaption = onSelectCaption,
                    onMoveCaption = onMoveCaption
                )
                Spacer(modifier = Modifier.height(5.dp))
            }

            // 2C. Dedicated Visual FX Track (FX: Magnifier, Mosaic, Blur)
            if (timeline.fxLayers.isNotEmpty()) {
                FxTrackRow(
                    fxLayers = timeline.fxLayers,
                    selectedFxId = (selection as? SelectedItem.FxItem)?.fxId,
                    pxPerSecDp = pxPerSecDp,
                    pxPerMs = pxPerMs,
                    leadingPadding = halfViewportDp,
                    trailingPadding = halfViewportDp,
                    totalWidthDp = totalTrackWidthDp,
                    onSelectFx = onSelectFx,
                    onMoveFx = onMoveFx
                )
                Spacer(modifier = Modifier.height(5.dp))
            }

            // 3. Main Video / Photo Track (V1) + Precision Trim Handles + Diamond Transition Nodes + Beat Sync Guides
            MainTrackRow(
                timeline = timeline,
                selection = selection,
                beatPositionsMs = allTimelineBeatsMs,
                pxPerSecDp = pxPerSecDp,
                pxPerMs = pxPerMs,
                leadingPadding = halfViewportDp,
                trailingPadding = halfViewportDp,
                onSelectClip = onSelectMainClip,
                onSelectTransition = onSelectTransition,
                onTrimClip = onTrimMainClip,
                onTrimDragStateChanged = { hud ->
                    activeTrimHud = hud
                    if (hud != null) latestOnPauseForScrub()
                },
                onTrimFinished = {
                    activeTrimHud = null
                    onTrimMainClipFinished()
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 4. Multi-Lane Audio Tracks (A1, A2...) with Visual Waveforms, Beat Markers, SOLO/EQ & Fade Ramps
            val audioLanes = remember(timeline.audioClips) {
                timeline.audioClips.groupBy { it.laneIndex }.toSortedMap()
            }
            if (audioLanes.isNotEmpty()) {
                audioLanes.forEach { (laneIdx, clips) ->
                    AudioTrackLaneRow(
                        trackCode = "A${laneIdx + 1}",
                        clips = clips,
                        selectedAudioId = (selection as? SelectedItem.AudioItem)?.audioId,
                        pxPerSecDp = pxPerSecDp,
                        pxPerMs = pxPerMs,
                        leadingPadding = halfViewportDp,
                        trailingPadding = halfViewportDp,
                        totalWidthDp = totalTrackWidthDp,
                        onSelectAudio = onSelectAudio,
                        onTrimAudio = onTrimAudio
                    )
                    Spacer(modifier = Modifier.height(5.dp))
                }
            } else {
                TrackHintStrip(
                    trackCode = "A1",
                    icon = Icons.Default.MusicNote,
                    label = "Audio Tracks (Music, Voiceover & 3-Band EQ)",
                    accent = TrackAudioRose,
                    leadingPadding = halfViewportDp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Playhead Needle Indicator + Draggable Amber Cap Handle
        val playheadX = (halfViewportPx + playheadMs * pxPerMs - hScrollState.value)
            .roundToInt()
            .coerceIn(0, with(density) { maxWidth.toPx().roundToInt() })
        val lineHalfW = with(density) { 1.dp.toPx().roundToInt() }
        val capHitHalfW = with(density) { 22.dp.toPx().roundToInt() }

        // Non-touch-blocking vertical playhead needle
        Box(
            modifier = Modifier
                .offset { IntOffset(playheadX - lineHalfW, 0) }
                .fillMaxHeight()
                .width(2.dp)
                .background(CinemaAmber)
        )

        // Generous 44dp x 34dp draggable Playhead Cap Handle over the Time Ruler
        Box(
            modifier = Modifier
                .offset { IntOffset(playheadX - capHitHalfW, 0) }
                .width(44.dp)
                .height(34.dp)
                .testTag("playhead_cap_handle")
                .pointerInput(Unit) {
                    var dragMsFloat = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            isDraggingPlayheadCap = true
                            latestOnPauseForScrub()
                            dragMsFloat = latestPlayheadMs.toFloat()
                        },
                        onDragEnd = {
                            isDraggingPlayheadCap = false
                        },
                        onDragCancel = {
                            isDraggingPlayheadCap = false
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragMsFloat = TimelineScrubMath.applyDragDeltaMs(
                                currentMsFloat = dragMsFloat,
                                dragPx = dragAmount,
                                pxPerMs = latestPxPerMs,
                                maxDurationMs = latestPlayableDurationMs
                            )
                            val targetMs = dragMsFloat.roundToLong()
                            latestOnSeek(targetMs)
                            coroutineScope.launch {
                                isProgrammaticScroll = true
                                try {
                                    hScrollState.scrollTo(
                                        TimelineScrubMath.msToScrollPx(targetMs, latestPxPerMs)
                                    )
                                } finally {
                                    isProgrammaticScroll = false
                                }
                            }
                        }
                    )
                },
            contentAlignment = Alignment.TopCenter
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 3.dp)
                    .size(if (isDraggingPlayheadCap) 16.dp else 13.dp)
                    .rotate(45f)
                    .background(CinemaAmber, RoundedCornerShape(3.dp))
                    .border(1.2.dp, OnAmber, RoundedCornerShape(3.dp))
            )
        }

        // Floating Precision Trim HUD (visible while dragging left/right trim handles)
        val trimHud = activeTrimHud
        val hudClip = trimHud?.let { hud -> timeline.mainClips.firstOrNull { it.id == hud.clipId } }
        if (trimHud != null && hudClip != null) {
            val deltaSign = if (trimHud.cumulativeDeltaMs >= 0L) "+" else ""
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg.copy(alpha = 0.95f))
                    .border(1.2.dp, CinemaAmber, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("precision_trim_hud"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (trimHud.isLeftEdge) "TRIM IN" else "TRIM OUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber
                )
                Text(
                    text = "${formatTimecode(hudClip.trimStartMs)} – ${formatTimecode(hudClip.trimEndMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite
                )
                Text(
                    text = "Dur ${String.format("%.2fs", hudClip.durationMs / 1000f)} ($deltaSign${trimHud.cumulativeDeltaMs}ms)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TrackOverlayEmerald
                )
            }
        }

        // Compact Precision Trim Nudge Bar + ? Help when a primary V1 clip is selected
        val selectedMainClip = (selection as? SelectedItem.MainClipItem)?.let { sel ->
            timeline.mainClips.firstOrNull { it.id == sel.clipId }
        }
        if (selectedMainClip != null && activeTrimHud == null) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg.copy(alpha = 0.90f))
                    .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
                    .testTag("precision_trim_nudge_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PrecisionTrimChip("-1f Out", "trim_nudge_out_minus") {
                    onTrimMainClip(selectedMainClip.id, 0L, -33L)
                    onTrimMainClipFinished()
                }
                PrecisionTrimChip("+1f Out", "trim_nudge_out_plus") {
                    onTrimMainClip(selectedMainClip.id, 0L, 33L)
                    onTrimMainClipFinished()
                }
                PrecisionTrimChip("In→Head", "trim_in_to_playhead") {
                    onTrimMainClipToPlayhead(true)
                }
                PrecisionTrimChip("Out→Head", "trim_out_to_playhead") {
                    onTrimMainClipToPlayhead(false)
                }
                Text(
                    text = if (timeline.rippleSyncEnabled) "Sync ON" else "Sync OFF",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (timeline.rippleSyncEnabled) TrackOverlayEmerald else SilverMuted
                )
                FeatureHelpButton(
                    topic = FeatureHelpTopic.TIMELINE_TRIM,
                    compact = true
                )
            }
        } else if (activeTrimHud == null) {
            // Quick Track Lock/Solo + Zoom % + Snap badge overlay at top-left, plus ? help at top-right
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 33.dp, start = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg.copy(alpha = 0.86f))
                    .border(0.75.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TrackControlMicroChip(
                    label = "V1",
                    isLocked = timeline.videoTrackLocked,
                    isSolo = timeline.videoTrackSolo,
                    accent = TrackVideoBlue,
                    onToggleLock = onToggleVideoTrackLock,
                    onToggleSolo = onToggleVideoTrackSolo
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(text = "OV", style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(20.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (timeline.overlayTrackLocked) ErrorCrimson.copy(alpha = 0.25f) else InspectorCharcoal)
                            .clickable { onToggleOverlayTrackLock() }
                            .testTag("track_ov_lock_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (timeline.overlayTrackLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = if (timeline.overlayTrackLocked) "Unlock overlays and titles" else "Lock overlays and titles",
                            tint = if (timeline.overlayTrackLocked) ErrorCrimson else SilverMuted,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }
                TrackControlMicroChip(
                    label = "A1",
                    isLocked = timeline.audioTrackLocked,
                    isSolo = timeline.audioTrackSolo,
                    accent = TrackAudioRose,
                    onToggleLock = onToggleAudioTrackLock,
                    onToggleSolo = onToggleAudioTrackSolo
                )
                Text(
                    text = "${effectiveZoom.zoomPercent}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber
                )
                if (snapGuideLabel != null) {
                    Text(
                        text = "• $snapGuideLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrackOverlayEmerald
                    )
                }
            }
            FeatureHelpButton(
                topic = FeatureHelpTopic.TIMELINE_TRIM,
                compact = true,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 8.dp)
            )
        }
    }
}

@Composable
private fun TrackControlMicroChip(
    label: String,
    isLocked: Boolean,
    isSolo: Boolean,
    accent: Color,
    onToggleLock: () -> Unit,
    onToggleSolo: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = accent)
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isSolo) CinemaAmber else InspectorCharcoal)
                .clickable { onToggleSolo() }
                .testTag("track_${label.lowercase()}_solo_btn"),
            contentAlignment = Alignment.Center
        ) {
            Text("S", style = MaterialTheme.typography.labelSmall, color = if (isSolo) OnAmber else SilverMuted)
        }
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (isLocked) ErrorCrimson.copy(alpha = 0.25f) else InspectorCharcoal)
                .clickable { onToggleLock() }
                .testTag("track_${label.lowercase()}_lock_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = if (isLocked) "Unlock $label" else "Lock $label",
                tint = if (isLocked) ErrorCrimson else SilverMuted,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun PrecisionTrimChip(
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(InspectorCharcoal)
            .border(1.dp, CinemaAmber.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag(tag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CinemaAmber
        )
    }
}

@Composable
private fun TimeRulerRow(
    totalDurationMs: Long,
    playableDurationMs: Long,
    playheadMs: Long,
    pxPerMs: Float,
    beatPositionsMs: List<Long>,
    chapterMarkers: List<com.example.model.TimelineChapterMarker> = emptyList(),
    zoomState: TimelineZoomState = TimelineZoomState(),
    pxPerSecDp: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    onScrubStart: () -> Unit,
    onScrubToMs: (Long) -> Unit,
    onScrubEnd: () -> Unit
) {
    val latestPlayheadMs by rememberUpdatedState(playheadMs)
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestPlayableMs by rememberUpdatedState(playableDurationMs)
    val latestOnScrubStart by rememberUpdatedState(onScrubStart)
    val latestOnScrubToMs by rememberUpdatedState(onScrubToMs)
    val latestOnScrubEnd by rememberUpdatedState(onScrubEnd)

    val rulerSpec = zoomState.rulerSpec()
    val totalMsRender = totalDurationMs + 4_000L
    val totalWidthDp = ((totalMsRender / 1000f) * pxPerSecDp).dp

    Row(
        modifier = Modifier
            .height(30.dp)
            .background(InspectorCharcoal)
            .pointerInput(Unit) {
                var dragMsFloat = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        latestOnScrubStart()
                        dragMsFloat = latestPlayheadMs.toFloat()
                    },
                    onDragEnd = { latestOnScrubEnd() },
                    onDragCancel = { latestOnScrubEnd() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragMsFloat = TimelineScrubMath.applyDragDeltaMs(
                            currentMsFloat = dragMsFloat,
                            dragPx = dragAmount,
                            pxPerMs = latestPxPerMs,
                            maxDurationMs = latestPlayableMs
                        )
                        latestOnScrubToMs(dragMsFloat.roundToLong())
                    }
                )
            }
            .padding(start = leadingPadding, end = trailingPadding),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .width(totalWidthDp)
                .fillMaxHeight()
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pxPerSec = pxPerSecDp.dp.toPx()
                val pxPerMsLocal = pxPerSec / 1000f
                val majorMs = rulerSpec.majorTickMs.coerceAtLeast(100L)
                val minorMs = rulerSpec.minorTickMs.coerceAtLeast(25L)

                var t = 0L
                while (t <= totalMsRender) {
                    val x = t * pxPerMsLocal
                    val isMajor = (t % majorMs) == 0L
                    val tickH = if (isMajor) 10.dp.toPx() else 5.dp.toPx()
                    drawLine(
                        color = if (isMajor) SilverMuted else BorderHairline,
                        start = Offset(x, size.height - tickH),
                        end = Offset(x, size.height),
                        strokeWidth = if (isMajor) 1.5f else 1f
                    )
                    t += minorMs
                }

                // Frame ticks when zoomed into Frame Accurate mode
                if (rulerSpec.showFrameTicks) {
                    val framePx = (rulerSpec.frameDurationMs.toFloat() / 1000f) * pxPerSec
                    if (framePx >= 6f) {
                        var fx = 0f
                        while (fx < size.width) {
                            drawLine(
                                color = CinemaAmber.copy(alpha = 0.30f),
                                start = Offset(fx, size.height - 4.dp.toPx()),
                                end = Offset(fx, size.height),
                                strokeWidth = 1f
                            )
                            fx += framePx
                        }
                    }
                }

                // Amber beat marker dots along bottom of ruler for quick beat-sync alignment
                val dotRadius = 2.2.dp.toPx()
                for (beatMs in beatPositionsMs) {
                    val bx = beatMs * pxPerMsLocal
                    if (bx in 0f..size.width) {
                        drawCircle(
                            color = CinemaAmber.copy(alpha = 0.85f),
                            radius = dotRadius,
                            center = Offset(bx, size.height - dotRadius - 1.dp.toPx())
                        )
                    }
                }
            }
            var labelMs = 0L
            val labelStep = rulerSpec.majorTickMs.coerceAtLeast(250L)
            while (labelMs <= totalMsRender) {
                val xDp = ((labelMs / 1000f) * pxPerSecDp + 3f).dp
                Text(
                    text = if (rulerSpec.showFrameTicks) formatFrameAccurateTimecode(labelMs) else formatShortDuration(labelMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim,
                    modifier = Modifier.offset(x = xDp, y = 2.dp)
                )
                labelMs += labelStep
            }
            // Colored Chapter Marker Flag Pins along the ruler
            for (marker in chapterMarkers) {
                val xDp = ((marker.timeMs / 1000f) * pxPerSecDp).dp
                Row(
                    modifier = Modifier
                        .offset(x = xDp, y = 1.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(marker.colorArgb).copy(alpha = 0.92f))
                        .clickable { latestOnScrubToMs(marker.timeMs.coerceIn(0L, latestPlayableMs)) }
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = marker.title.take(10),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianBg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun OverlayTrackRow(
    trackCode: String,
    layer: OverlayLayer,
    isSelected: Boolean,
    pxPerSecDp: Float,
    pxPerMs: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    totalWidthDp: Dp,
    onSelect: () -> Unit,
    onTrim: (Long, Long) -> Unit
) {
    val startDp = ((layer.startTimeMs / 1000f) * pxPerSecDp).dp
    val widthDp = ((layer.durationMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(48.dp)
    val accent = if (layer.type == OverlayType.TEXT) TrackTextAmber else TrackOverlayEmerald
    val bg = if (layer.type == OverlayType.TEXT) TrackTextBg else TrackOverlayBg

    val latestLayer by rememberUpdatedState(layer)
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestOnTrim by rememberUpdatedState(onTrim)

    Box(
        modifier = Modifier
            .padding(start = leadingPadding, end = trailingPadding)
            .width(maxOf(totalWidthDp + 120.dp, startDp + widthDp + 64.dp))
            .height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .offset(x = startDp)
                .width(widthDp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(bg)
                .border(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) CinemaAmber else accent.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(7.dp)
                )
                .clickable { onSelect() }
                .pointerInput(layer.id) {
                    var accumMs = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { accumMs = 0f },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            accumMs += dragAmount / latestPxPerMs.coerceAtLeast(0.001f)
                            val deltaMs = accumMs.toLong()
                            if (deltaMs != 0L) {
                                accumMs -= deltaMs
                                val cur = latestLayer
                                latestOnTrim((cur.startTimeMs + deltaMs).coerceAtLeast(0L), cur.durationMs)
                            }
                        }
                    )
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Trim Handle
            TrimEdgeHandle(
                visible = isSelected,
                color = CinemaAmber,
                onDragPx = { dx ->
                    val deltaMs = (dx / latestPxPerMs.coerceAtLeast(0.001f)).roundToLong()
                    if (deltaMs != 0L) {
                        val cur = latestLayer
                        val newStart = (cur.startTimeMs + deltaMs).coerceIn(0L, cur.endTimeMs - 300L)
                        val newDur = (cur.endTimeMs - newStart).coerceAtLeast(300L)
                        latestOnTrim(newStart, newDur)
                    }
                }
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TrackCodePill(code = trackCode, accent = accent)
                Icon(
                    imageVector = when (layer.type) {
                        OverlayType.TEXT -> Icons.Default.TextFields
                        OverlayType.IMAGE -> Icons.Default.Image
                        OverlayType.VIDEO -> Icons.Default.Videocam
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = when (layer.type) {
                        OverlayType.TEXT -> layer.text
                        OverlayType.IMAGE -> "PNG #${layer.zIndex}"
                        OverlayType.VIDEO -> layer.displayName.ifBlank { "Video #${layer.zIndex}" }
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (layer.type == OverlayType.VIDEO && layer.chromaKey.enabled) {
                    TrackMicroTag("KEY", TrackOverlayEmerald)
                } else if (layer.type == OverlayType.TEXT && layer.textMotionPreset != TextMotionPreset.NONE) {
                    TrackMicroTag("FX", CinemaAmber)
                } else if (layer.type == OverlayType.IMAGE && layer.blendMode != OverlayBlendMode.NORMAL) {
                    TrackMicroTag(layer.blendMode.displayName.take(3).uppercase(), CinemaAmber)
                }
            }

            // Right Trim Handle
            TrimEdgeHandle(
                visible = isSelected,
                color = CinemaAmber,
                onDragPx = { dx ->
                    val deltaMs = (dx / latestPxPerMs.coerceAtLeast(0.001f)).roundToLong()
                    if (deltaMs != 0L) {
                        val cur = latestLayer
                        latestOnTrim(cur.startTimeMs, (cur.durationMs + deltaMs).coerceAtLeast(300L))
                    }
                }
            )
        }
    }
}

@Composable
private fun CaptionsTrackRow(
    captions: List<CaptionClip>,
    selectedCaptionId: String?,
    pxPerSecDp: Float,
    pxPerMs: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    totalWidthDp: Dp,
    onSelectCaption: (String) -> Unit,
    onMoveCaption: (String, Long, Long) -> Unit
) {
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestOnMove by rememberUpdatedState(onMoveCaption)
    val maxEndDp = captions.maxOfOrNull { ((it.endTimeMs / 1000f) * pxPerSecDp).dp } ?: 0.dp

    Box(
        modifier = Modifier
            .padding(start = leadingPadding, end = trailingPadding)
            .width(maxOf(totalWidthDp + 120.dp, maxEndDp + 64.dp))
            .height(32.dp)
            .testTag("captions_timeline_track")
    ) {
        for (caption in captions.sortedBy { it.startTimeMs }) {
            val isSelected = caption.id == selectedCaptionId
            val startDp = ((caption.startTimeMs / 1000f) * pxPerSecDp).dp
            val widthDp = ((caption.durationMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(48.dp)
            val latestCaption by rememberUpdatedState(caption)

            Row(
                modifier = Modifier
                    .offset(x = startDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(TrackTextBg)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) CinemaAmber else TrackTextAmber.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onSelectCaption(caption.id) }
                    .pointerInput(caption.id) {
                        var accumMs = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accumMs = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                accumMs += dragAmount / latestPxPerMs.coerceAtLeast(0.001f)
                                val deltaMs = accumMs.toLong()
                                if (deltaMs != 0L) {
                                    accumMs -= deltaMs
                                    val cur = latestCaption
                                    val nextStart = (cur.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    latestOnMove(cur.id, nextStart, nextStart + cur.durationMs)
                                }
                            }
                        )
                    }
                    .padding(horizontal = 6.dp)
                    .testTag("timeline_caption_${caption.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TrackCodePill(code = "CC", accent = TrackTextAmber)
                Icon(
                    imageVector = Icons.Default.Subtitles,
                    contentDescription = null,
                    tint = TrackTextAmber,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = caption.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FxTrackRow(
    fxLayers: List<FxLayer>,
    selectedFxId: String?,
    pxPerSecDp: Float,
    pxPerMs: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    totalWidthDp: Dp,
    onSelectFx: (String) -> Unit,
    onMoveFx: (String, Long, Long) -> Unit
) {
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestOnMove by rememberUpdatedState(onMoveFx)
    val maxEndDp = fxLayers.maxOfOrNull { ((it.endTimeMs / 1000f) * pxPerSecDp).dp } ?: 0.dp

    Box(
        modifier = Modifier
            .padding(start = leadingPadding, end = trailingPadding)
            .width(maxOf(totalWidthDp + 120.dp, maxEndDp + 64.dp))
            .height(34.dp)
            .testTag("fx_timeline_track")
    ) {
        for (fx in fxLayers.sortedBy { it.startTimeMs }) {
            val isSelected = fx.id == selectedFxId
            val startDp = ((fx.startTimeMs / 1000f) * pxPerSecDp).dp
            val widthDp = ((fx.durationMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(52.dp)
            val latestFx by rememberUpdatedState(fx)

            Row(
                modifier = Modifier
                    .offset(x = startDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(TrackFxBg)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) CinemaAmber else TrackFxViolet.copy(alpha = 0.8f),
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onSelectFx(fx.id) }
                    .pointerInput(fx.id) {
                        var accumMs = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accumMs = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                accumMs += dragAmount / latestPxPerMs.coerceAtLeast(0.001f)
                                val deltaMs = accumMs.toLong()
                                if (deltaMs != 0L) {
                                    accumMs -= deltaMs
                                    val cur = latestFx
                                    val nextStart = (cur.startTimeMs + deltaMs).coerceAtLeast(0L)
                                    latestOnMove(cur.id, nextStart, cur.durationMs)
                                }
                            }
                        )
                    }
                    .testTag("timeline_fx_${fx.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrimEdgeHandle(
                    visible = isSelected,
                    color = CinemaAmber,
                    onDragPx = { dx ->
                        val deltaMs = (dx / latestPxPerMs.coerceAtLeast(0.001f)).roundToLong()
                        if (deltaMs != 0L) {
                            val cur = latestFx
                            val newStart = (cur.startTimeMs + deltaMs).coerceIn(0L, cur.endTimeMs - 300L)
                            val newDur = (cur.endTimeMs - newStart).coerceAtLeast(300L)
                            latestOnMove(cur.id, newStart, newDur)
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TrackCodePill(code = "FX", accent = TrackFxViolet)
                    Icon(
                        imageVector = when (fx.type) {
                            FxType.MAGNIFIER -> Icons.Default.Search
                            FxType.MOSAIC -> Icons.Default.GridOn
                            FxType.BLUR -> Icons.Default.BlurOn
                            else -> Icons.Default.AutoAwesome
                        },
                        contentDescription = null,
                        tint = TrackFxViolet,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = fx.type.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (fx.fullFrame) {
                        TrackMicroTag("FULL", CinemaAmber)
                    }
                }

                TrimEdgeHandle(
                    visible = isSelected,
                    color = CinemaAmber,
                    onDragPx = { dx ->
                        val deltaMs = (dx / latestPxPerMs.coerceAtLeast(0.001f)).roundToLong()
                        if (deltaMs != 0L) {
                            val cur = latestFx
                            latestOnMove(cur.id, cur.startTimeMs, (cur.durationMs + deltaMs).coerceAtLeast(300L))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun MainTrackRow(
    timeline: TimelineDocument,
    selection: SelectedItem,
    beatPositionsMs: List<Long>,
    pxPerSecDp: Float,
    pxPerMs: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    onSelectClip: (String) -> Unit,
    onSelectTransition: (String) -> Unit,
    onTrimClip: (String, Long, Long) -> Unit,
    onTrimDragStateChanged: (PrecisionTrimHudState?) -> Unit = {},
    onTrimFinished: () -> Unit = {}
) {
    val ranges = remember(timeline) { timeline.mainClipRanges() }
    val latestPxPerMs by rememberUpdatedState(pxPerMs)
    val latestOnTrimClip by rememberUpdatedState(onTrimClip)
    val latestOnTrimDragStateChanged by rememberUpdatedState(onTrimDragStateChanged)
    val latestOnTrimFinished by rememberUpdatedState(onTrimFinished)

    Row(
        modifier = Modifier
            .padding(start = leadingPadding, end = trailingPadding)
            .height(58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (ranges.isEmpty()) {
            Box(
                modifier = Modifier
                    .width(220.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(InspectorCharcoal)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Videocam,
                        contentDescription = null,
                        tint = TrackVideoBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Main Video / Photo Track",
                        style = MaterialTheme.typography.labelMedium,
                        color = SilverMuted
                    )
                }
            }
        } else {
            ranges.forEachIndexed { idx, range ->
                val clip = range.clip
                val isSelected = (selection as? SelectedItem.MainClipItem)?.clipId == clip.id
                val clipWidthDp = ((clip.durationMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(56.dp)
                val clipBeats = remember(beatPositionsMs, range.startMs, range.endMs) {
                    beatPositionsMs.filter { it in range.startMs..range.endMs }
                }

                Box(
                    modifier = Modifier
                        .width(clipWidthDp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .background(TrackVideoBg)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) CinemaAmber else TrackVideoBlue.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectClip(clip.id) }
                        .testTag("main_clip_${idx}")
                ) {
                    // Thumbnail backdrop
                    val thumb = clip.thumbnailPath ?: if (clip.mediaType == MainMediaType.IMAGE) clip.uri else null
                    if (thumb != null) {
                        AsyncImage(
                            model = thumb,
                            contentDescription = clip.displayName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBg)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.42f))
                        )
                    }

                    // Faint amber beat-sync vertical guides so cuts align with audio beats
                    if (clipBeats.isNotEmpty() && clip.durationMs > 0L) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            for (beatMs in clipBeats) {
                                val frac = ((beatMs - range.startMs).toFloat() / clip.durationMs.toFloat()).coerceIn(0f, 1f)
                                val bx = frac * size.width
                                drawLine(
                                    color = CinemaAmber.copy(alpha = 0.35f),
                                    start = Offset(bx, 0f),
                                    end = Offset(bx, size.height),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }
                        }
                    }

                    // Keyframe Diamond Markers anchored at each keyframe's local timestamp
                    if (clip.keyframes.isNotEmpty() && clip.durationMs > 0L) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = 3.5.dp.toPx()
                            val cy = size.height - r - 3.dp.toPx()
                            for (kf in clip.keyframes) {
                                val frac = (kf.timeOffsetMs.toFloat() / clip.durationMs.toFloat()).coerceIn(0.02f, 0.98f)
                                val cx = frac * size.width
                                val diamond = Path().apply {
                                    moveTo(cx, cy - r)
                                    lineTo(cx + r, cy)
                                    lineTo(cx, cy + r)
                                    lineTo(cx - r, cy)
                                    close()
                                }
                                drawPath(diamond, color = CinemaAmber)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var leftAccumMs by remember(clip.id) { mutableStateOf(0f) }
                        var leftTotalDeltaMs by remember(clip.id) { mutableStateOf(0L) }
                        TrimEdgeHandle(
                            visible = isSelected,
                            color = CinemaAmber,
                            isLeftEdge = true,
                            testTagName = "trim_left_handle_${idx}",
                            onDragStart = {
                                leftAccumMs = 0f
                                leftTotalDeltaMs = 0L
                                latestOnTrimDragStateChanged(
                                    PrecisionTrimHudState(clip.id, true, clip.displayName, 0L)
                                )
                            },
                            onDragPx = { dx ->
                                leftAccumMs += dx / latestPxPerMs.coerceAtLeast(0.001f)
                                val deltaMs = leftAccumMs.toLong()
                                if (deltaMs != 0L) {
                                    leftAccumMs -= deltaMs
                                    leftTotalDeltaMs += deltaMs
                                    latestOnTrimClip(clip.id, deltaMs, 0L)
                                    latestOnTrimDragStateChanged(
                                        PrecisionTrimHudState(clip.id, true, clip.displayName, leftTotalDeltaMs)
                                    )
                                }
                            },
                            onDragEnd = {
                                leftAccumMs = 0f
                                latestOnTrimFinished()
                            }
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                TrackCodePill(code = "V1", accent = TrackVideoBlue)
                                Text(
                                    text = clip.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChalkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (idx == 0 && resolveOpeningTransition(clip) != null) {
                                    TrackMicroTag("IN", TrackVideoBlue)
                                } else if (idx > 0 && clip.incomingTransition.type != TransitionType.NONE) {
                                    TrackMicroTag("IN*", TrackVideoBlue)
                                }
                                if (!clip.colorAdjustments.cubeLutPath.isNullOrBlank()) {
                                    TrackMicroTag("LUT", CinemaAmber)
                                } else if (clip.filterPreset != FilterPreset.ORIGINAL || !clip.colorAdjustments.isDefault) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Color graded",
                                        tint = CinemaAmber,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = String.format("%.1fs", clip.durationMs / 1000f),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChalkWhite.copy(alpha = 0.85f)
                                )
                                if (kotlin.math.abs(clip.safeSpeed - 1f) > 0.01f) {
                                    val spdLbl = if (clip.safeSpeed % 1f == 0f) {
                                        "${clip.safeSpeed.toInt()}x"
                                    } else {
                                        String.format("%.2gx", clip.safeSpeed)
                                    }
                                    TrackMicroTag(spdLbl, CinemaAmber)
                                }
                                if (clip.mediaType == MainMediaType.VIDEO && clip.audio.isSolo) {
                                    TrackMicroTag("S", CinemaAmber)
                                }
                                if (clip.mediaType == MainMediaType.VIDEO && clip.audio.hasActiveEq) {
                                    TrackMicroTag("EQ", TrackOverlayEmerald)
                                }
                                if (clip.mediaType == MainMediaType.VIDEO && clip.audio.hasActiveAudioExtension) {
                                    TrackMicroTag("EXT", CinemaAmber)
                                }
                                if (clip.mediaType == MainMediaType.VIDEO && (clip.audio.isMuted || timeline.muteAllImportedVideos)) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeOff,
                                        contentDescription = "Muted",
                                        tint = TrackAudioRose,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        var rightAccumMs by remember(clip.id) { mutableStateOf(0f) }
                        var rightTotalDeltaMs by remember(clip.id) { mutableStateOf(0L) }
                        TrimEdgeHandle(
                            visible = isSelected,
                            color = CinemaAmber,
                            isLeftEdge = false,
                            testTagName = "trim_right_handle_${idx}",
                            onDragStart = {
                                rightAccumMs = 0f
                                rightTotalDeltaMs = 0L
                                latestOnTrimDragStateChanged(
                                    PrecisionTrimHudState(clip.id, false, clip.displayName, 0L)
                                )
                            },
                            onDragPx = { dx ->
                                rightAccumMs += dx / latestPxPerMs.coerceAtLeast(0.001f)
                                val deltaMs = rightAccumMs.toLong()
                                if (deltaMs != 0L) {
                                    rightAccumMs -= deltaMs
                                    rightTotalDeltaMs += deltaMs
                                    latestOnTrimClip(clip.id, 0L, deltaMs)
                                    latestOnTrimDragStateChanged(
                                        PrecisionTrimHudState(clip.id, false, clip.displayName, rightTotalDeltaMs)
                                    )
                                }
                            },
                            onDragEnd = {
                                rightAccumMs = 0f
                                latestOnTrimFinished()
                            }
                        )
                    }
                }

                // Tappable Diamond Transition Node between adjacent clips
                if (idx < ranges.lastIndex) {
                    val nextClip = ranges[idx + 1].clip
                    val resolved = resolveSeamTransition(clip, nextClip)
                    val hasTransition = resolved != null
                    val isIncomingOverride = resolved?.fromIncomingOverride == true
                    val isTransSelected = (selection as? SelectedItem.TransitionItem)?.afterClipId == clip.id
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clickable { onSelectTransition(clip.id) }
                            .testTag("transition_node_${idx}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (hasTransition || isTransSelected) 18.dp else 14.dp)
                                .rotate(45f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    when {
                                        isTransSelected -> CinemaAmber
                                        isIncomingOverride -> TrackVideoBlue
                                        hasTransition -> TransitionGold
                                        else -> InspectorCharcoal
                                    }
                                )
                                .border(
                                    1.2.dp,
                                    when {
                                        isTransSelected -> ChalkWhite
                                        isIncomingOverride -> ChalkWhite
                                        hasTransition -> CinemaAmber
                                        else -> SilverMuted
                                    },
                                    RoundedCornerShape(3.dp)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioTrackLaneRow(
    trackCode: String,
    clips: List<AudioClip>,
    selectedAudioId: String?,
    pxPerSecDp: Float,
    pxPerMs: Float,
    leadingPadding: Dp,
    trailingPadding: Dp,
    totalWidthDp: Dp,
    onSelectAudio: (String) -> Unit,
    onTrimAudio: (String, Long, Long, Long) -> Unit
) {
    val latestPxPerMsAudio by rememberUpdatedState(pxPerMs)
    val latestOnTrimAudio by rememberUpdatedState(onTrimAudio)
    val maxEndDp = clips.maxOfOrNull { ((it.endTimeMs / 1000f) * pxPerSecDp).dp } ?: 0.dp
    Box(
        modifier = Modifier
            .padding(start = leadingPadding, end = trailingPadding)
            .width(maxOf(totalWidthDp + 120.dp, maxEndDp + 64.dp))
            .height(58.dp)
            .testTag("audio_waveform_track")
    ) {
        for (clip in clips) {
            val isSelected = selectedAudioId == clip.id
            val startDp = ((clip.startTimeMs / 1000f) * pxPerSecDp).dp
            val widthDp = ((clip.durationMs / 1000f) * pxPerSecDp).dp.coerceAtLeast(56.dp)

            // Slice waveform peaks strictly to the active [trimStartMs..trimEndMs] window
            val visiblePeaks = remember(clip.waveformPeaks, clip.trimStartMs, clip.trimEndMs, clip.sourceDurationMs) {
                sliceWaveformPeaks(
                    peaks = clip.waveformPeaks,
                    sourceDurationMs = clip.sourceDurationMs,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs
                )
            }
            val visibleBeats = remember(clip.beatPositionsMs, clip.trimStartMs, clip.trimEndMs) {
                clip.beatPositionsMs.filter { it in clip.trimStartMs..clip.trimEndMs }
            }

            Box(
                modifier = Modifier
                    .offset(x = startDp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .background(TrackAudioBg)
                    .border(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) CinemaAmber else TrackAudioRose.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .clickable { onSelectAudio(clip.id) }
                    .pointerInput(clip.id) {
                        var accumMs = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { accumMs = 0f },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                accumMs += dragAmount / latestPxPerMsAudio.coerceAtLeast(0.001f)
                                val deltaMs = accumMs.toLong()
                                if (deltaMs != 0L) {
                                    accumMs -= deltaMs
                                    latestOnTrimAudio(clip.id, deltaMs, 0L, 0L)
                                }
                            }
                        )
                    }
                    .testTag("audio_clip_${clip.id}")
            ) {
                // High-Resolution Studio Waveform + Beat Markers + Fade Envelope Visualization
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp, vertical = 3.dp)
                ) {
                    val midY = size.height * 0.56f
                    val maxHalfBar = size.height * 0.40f
                    val clipDurFloat = clip.durationMs.coerceAtLeast(1L).toFloat()

                    // Subtle horizontal studio baseline
                    drawLine(
                        color = TrackAudioRose.copy(alpha = 0.22f),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.dp.toPx()
                    )

                    // Resample visible peaks to match available pixel width cleanly (~3.5dp per bar)
                    val targetBarPitchPx = 3.2.dp.toPx().coerceAtLeast(2.5f)
                    val barCount = (size.width / targetBarPitchPx).toInt().coerceIn(12, 240)
                    val step = size.width / barCount.toFloat()
                    val strokeW = (step * 0.58f).coerceIn(1.5f, 3.8f)
                    val volumeScale = if (clip.audio.isMuted) 0.35f else clip.audio.volume.coerceIn(0.15f, 1.5f)

                    for (i in 0 until barCount) {
                        val frac = (i + 0.5f) / barCount.toFloat()
                        val srcIndex = ((frac * (visiblePeaks.size - 1)).roundToInt())
                            .coerceIn(0, visiblePeaks.lastIndex)
                        val rawAmp = visiblePeaks[srcIndex].coerceIn(0.06f, 1f)

                        // Attenuate bar amplitude smoothly inside fade-in / fade-out zones
                        val localMs = frac * clipDurFloat
                        var envGain = 1f
                        if (clip.audio.fadeInMs > 0L && localMs < clip.audio.fadeInMs) {
                            envGain *= (localMs / clip.audio.fadeInMs.toFloat()).coerceIn(0.08f, 1f)
                        }
                        if (clip.audio.fadeOutMs > 0L && localMs > clipDurFloat - clip.audio.fadeOutMs) {
                            val remain = (clipDurFloat - localMs).coerceAtLeast(0f)
                            envGain *= (remain / clip.audio.fadeOutMs.toFloat()).coerceIn(0.08f, 1f)
                        }

                        val shaped = (rawAmp * volumeScale * envGain).coerceIn(0.06f, 1f)
                        val halfH = (shaped * maxHalfBar).coerceAtLeast(1.8.dp.toPx())
                        val x = i * step + step * 0.5f

                        val barColor = if (clip.audio.isMuted) {
                            SlateDim.copy(alpha = 0.42f)
                        } else if (rawAmp > 0.72f) {
                            lerp(TrackAudioRose, CinemaAmber, ((rawAmp - 0.72f) / 0.28f).coerceIn(0f, 1f))
                                .copy(alpha = 0.92f)
                        } else {
                            TrackAudioRose.copy(alpha = 0.55f + rawAmp * 0.35f)
                        }

                        drawLine(
                            color = barColor,
                            start = Offset(x, midY - halfH),
                            end = Offset(x, midY + halfH),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round
                        )
                    }

                    // Beat onset vertical markers & top amber dots for accurate cut/transition sync
                    if (!clip.audio.isMuted && visibleBeats.isNotEmpty()) {
                        val dotR = 2.dp.toPx()
                        for (beatSrcMs in visibleBeats) {
                            val frac = ((beatSrcMs - clip.trimStartMs).toFloat() / clipDurFloat).coerceIn(0f, 1f)
                            val bx = frac * size.width
                            drawLine(
                                color = CinemaAmber.copy(alpha = 0.52f),
                                start = Offset(bx, dotR * 2f),
                                end = Offset(bx, size.height),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(
                                color = CinemaAmber,
                                radius = dotR,
                                center = Offset(bx, dotR + 0.5.dp.toPx())
                            )
                        }
                    }

                    // Fade-In ramp overlay & envelope stroke
                    if (clip.audio.fadeInMs > 0L && clip.durationMs > 0L) {
                        val fadeW = (clip.audio.fadeInMs.toFloat() / clipDurFloat).coerceIn(0f, 0.5f) * size.width
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(fadeW, 0f)
                            lineTo(0f, size.height)
                            close()
                        }
                        drawPath(path, color = CinemaAmber.copy(alpha = 0.20f))
                        drawLine(
                            color = CinemaAmber.copy(alpha = 0.8f),
                            start = Offset(0f, size.height),
                            end = Offset(fadeW, 0f),
                            strokeWidth = 1.4.dp.toPx()
                        )
                    }
                    // Fade-Out ramp overlay & envelope stroke
                    if (clip.audio.fadeOutMs > 0L && clip.durationMs > 0L) {
                        val fadeW = (clip.audio.fadeOutMs.toFloat() / clipDurFloat).coerceIn(0f, 0.5f) * size.width
                        val path = Path().apply {
                            moveTo(size.width, 0f)
                            lineTo(size.width - fadeW, 0f)
                            lineTo(size.width, size.height)
                            close()
                        }
                        drawPath(path, color = CinemaAmber.copy(alpha = 0.20f))
                        drawLine(
                            color = CinemaAmber.copy(alpha = 0.8f),
                            start = Offset(size.width - fadeW, 0f),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.4.dp.toPx()
                        )
                    }
                }

                // Trim handles + compact top-left badge so the waveform stays unobstructed
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top
                ) {
                    TrimEdgeHandle(
                        visible = isSelected,
                        color = CinemaAmber,
                        onDragPx = { dx ->
                            val dMs = (dx / pxPerMs).toLong()
                            onTrimAudio(clip.id, dMs, dMs, 0L)
                        }
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 5.dp, top = 3.dp, end = 5.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(ObsidianBg.copy(alpha = 0.72f))
                                .padding(horizontal = 5.dp, vertical = 1.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TrackCodePill(code = trackCode, accent = TrackAudioRose)
                            Icon(
                                imageVector = if (clip.audio.isMuted) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (clip.audio.isMuted) "Audio muted" else "Audio active",
                                tint = if (clip.audio.isMuted) SilverMuted else TrackAudioRose,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = clip.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (clip.audio.isSolo) {
                                TrackMicroTag("SOLO", CinemaAmber)
                            }
                            if (clip.audio.hasActiveEq) {
                                TrackMicroTag("EQ", TrackOverlayEmerald)
                            }
                            if (visibleBeats.isNotEmpty() && !clip.audio.isMuted) {
                                Text(
                                    text = "• ${visibleBeats.size}b",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaAmber,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    TrimEdgeHandle(
                        visible = isSelected,
                        color = CinemaAmber,
                        onDragPx = { dx ->
                            onTrimAudio(clip.id, 0L, 0L, (dx / pxPerMs).toLong())
                        }
                    )
                }
            }
        }
    }
}

private fun sliceWaveformPeaks(
    peaks: List<Float>,
    sourceDurationMs: Long,
    trimStartMs: Long,
    trimEndMs: Long
): List<Float> {
    if (peaks.isEmpty()) return List(32) { 0.35f }
    if (sourceDurationMs <= 0L) return peaks
    val startFrac = (trimStartMs.toFloat() / sourceDurationMs.toFloat()).coerceIn(0f, 1f)
    val endFrac = (trimEndMs.toFloat() / sourceDurationMs.toFloat()).coerceIn(startFrac, 1f)
    val startIdx = (startFrac * peaks.size).toInt().coerceIn(0, peaks.lastIndex)
    val endIdx = (endFrac * peaks.size).roundToInt().coerceIn(startIdx + 1, peaks.size)
    return peaks.subList(startIdx, endIdx).ifEmpty { listOf(peaks[startIdx]) }
}

@Composable
private fun TrimEdgeHandle(
    visible: Boolean,
    color: Color,
    isLeftEdge: Boolean = true,
    testTagName: String? = null,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragPx: (Float) -> Unit
) {
    if (!visible) return
    val latestOnDragPx by rememberUpdatedState(onDragPx)
    val latestOnDragStart by rememberUpdatedState(onDragStart)
    val latestOnDragEnd by rememberUpdatedState(onDragEnd)
    val shape = if (isLeftEdge) {
        RoundedCornerShape(topStart = 7.dp, bottomStart = 7.dp)
    } else {
        RoundedCornerShape(topEnd = 7.dp, bottomEnd = 7.dp)
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(24.dp)
            .clip(shape)
            .background(color)
            .then(if (testTagName != null) Modifier.testTag(testTagName) else Modifier)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { latestOnDragStart() },
                    onDragEnd = { latestOnDragEnd() },
                    onDragCancel = { latestOnDragEnd() },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        latestOnDragPx(dragAmount)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(OnAmber)
            )
            Box(
                modifier = Modifier
                    .width(2.2.dp)
                    .height(18.dp)
                    .clip(CircleShape)
                    .background(OnAmber.copy(alpha = 0.72f))
            )
        }
    }
}

@Composable
private fun TrackCodePill(
    code: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(3.dp))
            .background(accent.copy(alpha = 0.22f))
            .border(0.75.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
            .padding(horizontal = 4.dp, vertical = 0.5.dp)
    ) {
        Text(
            text = code,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
private fun TrackMicroTag(
    text: String,
    accent: Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.22f))
            .border(0.8.dp, accent, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 0.5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
    }
}

@Composable
private fun TrackHintStrip(
    trackCode: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    leadingPadding: Dp
) {
    Row(
        modifier = Modifier
            .padding(start = leadingPadding)
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(InspectorCharcoal.copy(alpha = 0.6f))
            .border(1.dp, BorderHairline.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TrackCodePill(code = trackCode, accent = accent)
        Icon(icon, contentDescription = null, tint = accent.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SlateDim)
    }
}

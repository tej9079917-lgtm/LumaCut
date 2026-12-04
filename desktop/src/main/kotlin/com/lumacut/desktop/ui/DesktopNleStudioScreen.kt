package com.lumacut.desktop.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopSelection
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.AmberContainer
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.CinemaAmber
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.InspectorCharcoal
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnAmber
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.SharedTrackKind
import com.lumacut.shared.formatFrameAccurateTimecode
import com.lumacut.shared.formatSharedTimecode
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun DesktopNleStudioScreen(
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickExportDestination: () -> Unit,
    onSaveProjectDialog: () -> Unit,
    onOpenProjectDialog: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    val state by controller.uiState.collectAsState()
    var upperWorkspaceWeight by remember { mutableFloatStateOf(0.58f) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 1. Top Studio Bar
            DesktopTopBar(
                state = state,
                onCycleAspect = {
                    val all = SharedAspectRatio.entries
                    controller.setAspectRatio(all[(state.timeline.aspectRatio.ordinal + 1) % all.size])
                },
                onSaveProject = onSaveProjectDialog,
                onOpenProject = onOpenProjectDialog,
                onUndo = { controller.undo() },
                onRedo = { controller.redo() },
                onOpenHistory = { controller.selectInspector(DesktopInspectorTab.HISTORY) },
                onToggleShortcuts = { controller.toggleShortcutsCheatsheet() },
                onToggleInspector = { controller.toggleInspectorVisibility() },
                onExportClick = { controller.selectInspector(DesktopInspectorTab.EXPORT) }
            )

            HorizontalDivider(color = BorderHairline, thickness = 1.dp)

            // 2. Main 3-Zone Studio Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(upperWorkspaceWeight.coerceIn(0.36f, 0.74f))
            ) {
                DesktopLeftToolRail(
                    state = state,
                    onImportVideo = onPickVideoFiles,
                    onImportAudio = onPickAudioFiles,
                    onSelectTab = { controller.selectInspector(it) },
                    onSplit = { controller.splitAtPlayhead() },
                    onDuplicate = { controller.duplicateSelected() },
                    onDelete = { controller.deleteSelected() }
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(ObsidianBg)
                ) {
                    DesktopPreviewMonitor(
                        state = state,
                        onImportVideo = onPickVideoFiles,
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    )

                    DesktopTransportBar(
                        state = state,
                        onTogglePlay = { controller.togglePlayPause() },
                        onShuttleReverse = { controller.shuttleReverse() },
                        onShuttleForward = { controller.shuttleForward() },
                        onToggleMuteAll = { controller.toggleMuteAllImportedVideos() },
                        onToggleSnap = { controller.toggleMagneticSnap() },
                        onSplit = { controller.splitAtPlayhead() },
                        onZoomOut = { controller.zoomOut() },
                        onZoomIn = { controller.zoomIn() },
                        onZoomSlider = { controller.setZoomNormalizedSlider(it) },
                        onFitTimeline = { controller.fitTimelineToView() }
                    )
                }

                AnimatedVisibility(
                    visible = state.isInspectorVisible,
                    enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                    exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                ) {
                    DesktopDockedInspector(
                        state = state,
                        controller = controller,
                        onImportAudio = onPickAudioFiles,
                        onPickExportDestination = onPickExportDestination,
                        onRevealInExplorer = onRevealInExplorer,
                        onCopyToClipboard = onCopyToClipboard
                    )
                }
            }

            // 3. Resizable Split Divider + Status Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .background(StudioSlate)
                    .border(0.5.dp, BorderHairline)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            upperWorkspaceWeight = (upperWorkspaceWeight + dragAmount / 800f).coerceIn(0.36f, 0.74f)
                        }
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "TIMELINE  •  ${state.timeline.videoClips.size}V  •  ${state.timeline.audioClips.size}A  •  ${state.timeline.textOverlays.size}T  •  Zoom ${state.zoomState.zoomPercent}% (${state.zoomState.modeLabel})",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(SilverMuted.copy(alpha = 0.5f))
                )
                Text(
                    text = state.snapGuideLabel?.let { "Snapped: $it" }
                        ?: state.statusBanner
                        ?: "Space: Play  •  J/K/L: Shuttle  •  S: Split  •  Ctrl+Wheel: Zoom  •  ?: Shortcuts",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.statusBanner != null || state.snapGuideLabel != null) CinemaAmber else SlateDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 4. Full-Width Bottom Multilayer Timeline (V1, A1, T1)
            DesktopTimelineArea(
                state = state,
                onViewportWidthMeasured = { controller.updateViewportWidth(it) },
                onSeek = { controller.scrubTo(it) },
                onScaleZoom = { controller.scaleZoomBy(it) },
                onSelectVideo = { controller.selectVideoClip(it) },
                onSelectAudio = { controller.selectAudioClip(it) },
                onSelectText = { controller.selectTextOverlay(it) },
                onToggleTrackLock = { controller.toggleTrackLock(it) },
                onToggleTrackSolo = { controller.toggleTrackSolo(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight((1f - upperWorkspaceWeight).coerceIn(0.26f, 0.64f))
            )
        }

        if (state.showShortcutsCheatsheet) {
            ShortcutsCheatsheetModal(onDismiss = { controller.toggleShortcutsCheatsheet() })
        }
    }
}

@Composable
private fun DesktopTopBar(
    state: DesktopEditorUiState,
    onCycleAspect: () -> Unit,
    onSaveProject: () -> Unit,
    onOpenProject: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleShortcuts: () -> Unit,
    onToggleInspector: () -> Unit,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(StudioSlate)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(CinemaAmber),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Movie, contentDescription = "LumaCut", tint = OnAmber, modifier = Modifier.size(18.dp))
            }
            Column {
                Text(state.timeline.projectTitle, style = MaterialTheme.typography.titleSmall, color = ChalkWhite, maxLines = 1)
                Text("LumaCut Studio", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ActiveRail)
                .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                .clickable { onCycleAspect() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(state.timeline.aspectRatio.label, style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
        }

        IconButton(onClick = onSaveProject, modifier = Modifier.size(34.dp).testTag("desktop_save_project_btn")) {
            Icon(Icons.Default.Save, contentDescription = "Save Project (.lumacut.json)", tint = ChalkWhite, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onOpenProject, modifier = Modifier.size(34.dp).testTag("desktop_open_project_btn")) {
            Icon(Icons.Default.FolderOpen, contentDescription = "Open Project (.lumacut.json)", tint = ChalkWhite, modifier = Modifier.size(18.dp))
        }

        if (state.isImporting) {
            CircularProgressIndicator(color = CinemaAmber, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald.copy(alpha = 0.16f) else ErrorCrimson.copy(alpha = 0.16f))
                .border(1.dp, if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald else ErrorCrimson, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = state.ffmpegAvailability.sourceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald else ErrorCrimson
            )
        }

        IconButton(onClick = onUndo, enabled = state.canUndo, modifier = Modifier.size(34.dp)) {
            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = if (state.canUndo) ChalkWhite else SlateDim, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onRedo, enabled = state.canRedo, modifier = Modifier.size(34.dp)) {
            Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", tint = if (state.canRedo) ChalkWhite else SlateDim, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onOpenHistory, modifier = Modifier.size(34.dp)) {
            Icon(Icons.Default.History, contentDescription = "History", tint = if (state.history.isNotEmpty()) CinemaAmber else SilverMuted, modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onToggleShortcuts, modifier = Modifier.size(34.dp).testTag("desktop_shortcuts_btn")) {
            Icon(Icons.Default.Keyboard, contentDescription = "Keyboard Shortcuts", tint = if (state.showShortcutsCheatsheet) CinemaAmber else SilverMuted, modifier = Modifier.size(18.dp))
        }

        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(if (state.isInspectorVisible) AmberContainer else ActiveRail)
                .border(1.dp, if (state.isInspectorVisible) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                .clickable { onToggleInspector() }
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (state.isInspectorVisible) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                contentDescription = "Toggle Inspector",
                tint = if (state.isInspectorVisible) CinemaAmber else SilverMuted,
                modifier = Modifier.size(15.dp)
            )
            Text("Inspector", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
        }

        Button(
            onClick = onExportClick,
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
            modifier = Modifier.height(34.dp).testTag("desktop_export_btn")
        ) {
            Icon(Icons.Default.Publish, contentDescription = "Export MP4", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("Export MP4", style = MaterialTheme.typography.labelLarge, color = OnAmber)
        }
    }
}

@Composable
private fun DesktopLeftToolRail(
    state: DesktopEditorUiState,
    onImportVideo: () -> Unit,
    onImportAudio: () -> Unit,
    onSelectTab: (DesktopInspectorTab) -> Unit,
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(76.dp)
            .fillMaxHeight()
            .background(StudioSlate)
            .border(0.5.dp, BorderHairline)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        RailToolTile("+ Video", Icons.Default.VideoLibrary, TrackVideoBlue, false, onImportVideo)
        RailToolTile("+ Audio", Icons.Default.LibraryMusic, TrackAudioRose, false, onImportAudio)
        HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 2.dp))
        RailToolTile("Clip", Icons.Default.Tune, CinemaAmber, state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.CLIP) {
            onSelectTab(DesktopInspectorTab.CLIP)
        }
        RailToolTile("Audio", Icons.Default.GraphicEq, TrackAudioRose, state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.AUDIO) {
            onSelectTab(DesktopInspectorTab.AUDIO)
        }
        RailToolTile("Color", Icons.Default.Palette, CinemaAmber, state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.COLOR) {
            onSelectTab(DesktopInspectorTab.COLOR)
        }
        RailToolTile("Text", Icons.Default.TextFields, TrackOverlayEmerald, state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.TEXT) {
            onSelectTab(DesktopInspectorTab.TEXT)
        }
        RailToolTile("Markers", Icons.Default.Bookmark, CinemaAmber, state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.MARKERS) {
            onSelectTab(DesktopInspectorTab.MARKERS)
        }
        HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 2.dp))
        RailToolTile("Split", Icons.Default.ContentCut, CinemaAmber, false, onSplit)
        if (state.selection != DesktopSelection.None) {
            RailToolTile("Copy", Icons.Default.ContentCopy, TrackOverlayEmerald, false, onDuplicate)
            RailToolTile("Delete", Icons.Default.DeleteOutline, ErrorCrimson, false, onDelete)
        }
    }
}

@Composable
private fun RailToolTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) AmberContainer else ActiveRail)
            .border(1.dp, if (isActive) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (isActive) CinemaAmber else tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (isActive) CinemaAmber else ChalkWhite, maxLines = 1)
    }
}

@Composable
private fun DesktopPreviewMonitor(
    state: DesktopEditorUiState,
    onImportVideo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(ObsidianBg)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(state.timeline.aspectRatio.ratio, matchHeightConstraintsFirst = true)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (state.timeline.videoClips.isEmpty()) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(Icons.Default.VideoLibrary, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(40.dp))
                    Text("Import Video Clips to Start Editing", style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
                    Text(
                        "Frame-accurate zoom, color grading, text overlays, chapters, J/K/L shuttle, and FFmpeg MP4 export.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                    Button(
                        onClick = onImportVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Import Video Clips", style = MaterialTheme.typography.labelLarge, color = OnAmber)
                    }
                }
            } else if (state.previewFrame != null) {
                Image(
                    bitmap = state.previewFrame,
                    contentDescription = "Video frame preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val activeClip = state.timeline.videoClipAt(state.playheadMs)?.clip
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = SilverMuted, modifier = Modifier.size(34.dp))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(activeClip?.displayName ?: "Preview Ready", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                    Text(formatFrameAccurateTimecode(state.playheadMs, state.exportFps), style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
            }

            // Live Text Overlays rendered at playhead
            val activeTitles = state.timeline.activeTextOverlaysAt(state.playheadMs)
            activeTitles.forEach { overlay ->
                val align = when (overlay.position) {
                    SharedTextPosition.TOP -> Alignment.TopCenter
                    SharedTextPosition.CENTER -> Alignment.Center
                    SharedTextPosition.LOWER_THIRD -> Alignment.BottomCenter
                }
                Box(
                    modifier = Modifier
                        .align(align)
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.56f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = overlay.text,
                        color = parseHexColor(overlay.colorHex),
                        fontSize = (overlay.fontSizeSp * 0.45f).coerceIn(13f, 34f).sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Shuttle speed badge
            if (state.isPlaying && state.shuttleRate != 1f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(CinemaAmber)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "SHUTTLE ${if (state.shuttleRate > 0) "+" else ""}${state.shuttleRate.roundToInt()}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = OnAmber,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Live Mute-All Badge
            if (state.timeline.muteAllImportedVideos && state.timeline.videoClips.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(ErrorCrimson.copy(alpha = 0.85f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeOff, contentDescription = null, tint = ChalkWhite, modifier = Modifier.size(13.dp))
                    Text("Video Audio Muted", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                }
            }
        }
    }
}

@Composable
private fun DesktopTransportBar(
    state: DesktopEditorUiState,
    onTogglePlay: () -> Unit,
    onShuttleReverse: () -> Unit,
    onShuttleForward: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onToggleSnap: () -> Unit,
    onSplit: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomSlider: (Float) -> Unit,
    onFitTimeline: () -> Unit
) {
    val allMuted = state.timeline.muteAllImportedVideos
    val snapOn = state.timeline.magneticSnapEnabled
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(InspectorCharcoal)
            .border(0.5.dp, BorderHairline)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Frame-Accurate Timecode
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatFrameAccurateTimecode(state.playheadMs, state.exportFps),
                style = MaterialTheme.typography.titleSmall,
                color = CinemaAmber
            )
            Text(
                text = " / ${formatFrameAccurateTimecode(state.timeline.totalDurationMs, state.exportFps)}",
                style = MaterialTheme.typography.bodySmall,
                color = SilverMuted
            )
        }

        // J / K / L Shuttle + Play
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            IconButton(onClick = onShuttleReverse, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.FastRewind, contentDescription = "Shuttle Reverse (J)", tint = SilverMuted, modifier = Modifier.size(19.dp))
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(CinemaAmber)
                    .clickable { onTogglePlay() }
                    .testTag("desktop_play_pause_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = OnAmber,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onShuttleForward, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.FastForward, contentDescription = "Shuttle Forward (L)", tint = SilverMuted, modifier = Modifier.size(19.dp))
            }
        }

        // Mute All + Snap + Split + Precision Horizontal Zoom Bar
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (allMuted) ErrorCrimson.copy(alpha = 0.22f) else ActiveRail)
                    .border(1.dp, if (allMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { onToggleMuteAll() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("desktop_mute_all_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (allMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Mute All Imported Videos",
                    tint = if (allMuted) ErrorCrimson else SilverMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (allMuted) "Muted" else "Mute All",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (allMuted) ErrorCrimson else ChalkWhite
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (snapOn) AmberContainer else ActiveRail)
                    .border(1.dp, if (snapOn) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { onToggleSnap() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("desktop_snap_toggle_btn")
            ) {
                Text(
                    text = if (snapOn) "Snap ON" else "Snap",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapOn) CinemaAmber else SilverMuted
                )
            }

            IconButton(onClick = onSplit, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split (S)", tint = CinemaAmber, modifier = Modifier.size(17.dp))
            }

            // Zoom Slider + Fit to View
            IconButton(onClick = onZoomOut, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom Out", tint = SilverMuted, modifier = Modifier.size(17.dp))
            }
            Slider(
                value = state.zoomState.toNormalizedSlider(),
                onValueChange = onZoomSlider,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber),
                modifier = Modifier.width(105.dp).testTag("desktop_zoom_slider")
            )
            IconButton(onClick = onZoomIn, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom In", tint = SilverMuted, modifier = Modifier.size(17.dp))
            }
            IconButton(onClick = onFitTimeline, modifier = Modifier.size(28.dp).testTag("desktop_zoom_fit_btn")) {
                Icon(Icons.Default.FitScreen, contentDescription = "Fit Timeline to View", tint = CinemaAmber, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun DesktopTimelineArea(
    state: DesktopEditorUiState,
    onViewportWidthMeasured: (Float) -> Unit,
    onSeek: (Long) -> Unit,
    onScaleZoom: (Float) -> Unit,
    onSelectVideo: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    onSelectText: (String) -> Unit,
    onToggleTrackLock: (SharedTrackKind) -> Unit,
    onToggleTrackSolo: (SharedTrackKind) -> Unit,
    modifier: Modifier = Modifier
) {
    val zoomState = state.zoomState
    val totalMs = state.timeline.totalDurationMs.coerceAtLeast(10_000L)
    val contentWidthDp = zoomState.msToDp(totalMs).coerceAtLeast(800f) + 220f
    val hScroll = rememberScrollState()
    val density = LocalDensity.current
    val coroutineScope = rememberCoroutineScope()

    // Anchor scroll position at playhead whenever zoom scale changes
    LaunchedEffect(zoomState.clampedScale) {
        val anchorDp = (state.viewportWidthDp * 0.35f).coerceAtLeast(120f)
        val targetScrollPx = with(density) { zoomState.anchoredScrollDp(state.playheadMs, anchorDp).dp.toPx().roundToInt() }
        hScroll.scrollTo(targetScrollPx.coerceAtLeast(0))
    }

    Row(modifier = modifier.background(ObsidianBg)) {
        // Track Headers Column (with Lock & Solo buttons)
        Column(
            modifier = Modifier
                .width(134.dp)
                .fillMaxHeight()
                .background(StudioSlate)
                .border(0.5.dp, BorderHairline)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text("RULER • ${zoomState.zoomPercent}%", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            HorizontalDivider(color = BorderHairline)

            TrackHeaderRow(
                label = "V1 VIDEO",
                accent = TrackVideoBlue,
                isLocked = state.timeline.trackFlags.videoTrackLocked,
                isSolo = state.timeline.trackFlags.videoTrackSolo,
                showSolo = true,
                onToggleLock = { onToggleTrackLock(SharedTrackKind.VIDEO) },
                onToggleSolo = { onToggleTrackSolo(SharedTrackKind.VIDEO) },
                heightDp = 56
            )
            HorizontalDivider(color = BorderHairline)

            TrackHeaderRow(
                label = "A1 AUDIO",
                accent = TrackAudioRose,
                isLocked = state.timeline.trackFlags.audioTrackLocked,
                isSolo = state.timeline.trackFlags.audioTrackSolo,
                showSolo = true,
                onToggleLock = { onToggleTrackLock(SharedTrackKind.AUDIO) },
                onToggleSolo = { onToggleTrackSolo(SharedTrackKind.AUDIO) },
                heightDp = 46
            )
            HorizontalDivider(color = BorderHairline)

            TrackHeaderRow(
                label = "T1 TEXT",
                accent = TrackOverlayEmerald,
                isLocked = state.timeline.trackFlags.textTrackLocked,
                isSolo = false,
                showSolo = false,
                onToggleLock = { onToggleTrackLock(SharedTrackKind.TEXT) },
                onToggleSolo = {},
                heightDp = 42
            )
        }

        // Scrollable Tracks + Dynamic Frame-Accurate Ruler + Ctrl+MouseWheel Zoom
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(zoomState.clampedScale) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Scroll && event.keyboardModifiers.isCtrlPressed) {
                                val deltaY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                if (deltaY != 0f) {
                                    val factor = if (deltaY < 0f) 1.18f else 1f / 1.18f
                                    onScaleZoom(factor)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
        ) {
            val measuredWidthDp = maxWidth.value
            LaunchedEffect(measuredWidthDp) {
                onViewportWidthMeasured(measuredWidthDp)
            }

            val trackAreaModifier = Modifier
                .width(contentWidthDp.dp)
                .fillMaxHeight()
                .pointerInput(zoomState.dpPerSecond, state.timeline.totalDurationMs) {
                    detectTapGestures { offset ->
                        val dpX = offset.x / density.density
                        onSeek(zoomState.dpToMs(dpX, state.timeline.totalDurationMs))
                    }
                }
                .pointerInput(zoomState.dpPerSecond, state.timeline.totalDurationMs) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val dpX = change.position.x / density.density
                        onSeek(zoomState.dpToMs(dpX, state.timeline.totalDurationMs))
                    }
                }

            Box(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                Box(modifier = trackAreaModifier) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Dynamic Frame-Accurate Ruler + Chapter Markers
                        val rulerSpec = zoomState.rulerSpec()
                        Box(modifier = Modifier.fillMaxWidth().height(30.dp).background(InspectorCharcoal)) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val pxPerSec = zoomState.dpPerSecond * density.density
                                val majorMs = rulerSpec.majorTickMs.coerceAtLeast(100L)
                                val minorMs = rulerSpec.minorTickMs.coerceAtLeast(25L)

                                var t = 0L
                                while (t <= totalMs) {
                                    val x = (t / 1000f) * pxPerSec
                                    val isMajor = (t % majorMs) == 0L
                                    drawLine(
                                        color = if (isMajor) SilverMuted else BorderHairline,
                                        start = Offset(x, if (isMajor) 4f else 15f),
                                        end = Offset(x, size.height),
                                        strokeWidth = if (isMajor) 1.6f else 1f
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
                                                color = CinemaAmber.copy(alpha = 0.28f),
                                                start = Offset(fx, size.height - 6f),
                                                end = Offset(fx, size.height),
                                                strokeWidth = 1f
                                            )
                                            fx += framePx
                                        }
                                    }
                                }

                                // Chapter Marker Diamonds on Ruler
                                state.timeline.chapterMarkers.forEach { marker ->
                                    val mx = (marker.timeMs / 1000f) * pxPerSec
                                    val path = Path().apply {
                                        moveTo(mx, 3f)
                                        lineTo(mx + 6f, 11f)
                                        lineTo(mx, 19f)
                                        lineTo(mx - 6f, 11f)
                                        close()
                                    }
                                    drawPath(path, color = CinemaAmber)
                                }
                            }

                            // Major timecode labels
                            var labelMs = 0L
                            val step = rulerSpec.majorTickMs.coerceAtLeast(250L)
                            while (labelMs <= totalMs) {
                                val xDp = zoomState.msToDp(labelMs)
                                Text(
                                    text = if (rulerSpec.showFrameTicks) formatFrameAccurateTimecode(labelMs, state.exportFps) else formatSharedTimecode(labelMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted,
                                    modifier = Modifier.offset(x = (xDp + 4f).dp, y = 2.dp)
                                )
                                labelMs += step
                            }
                        }

                        HorizontalDivider(color = BorderHairline)

                        // V1 Video Lane
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(ObsidianBg)
                                .padding(vertical = 5.dp)
                        ) {
                            state.timeline.videoClipRanges().forEach { range ->
                                val leftDp = zoomState.msToDp(range.startMs)
                                val widthDp = zoomState.msToDp(range.clip.durationMs).coerceAtLeast(36f)
                                val isSelected = (state.selection as? DesktopSelection.Video)?.clipId == range.clip.id
                                val isMuted = range.clip.effectiveMuted(state.timeline.muteAllImportedVideos, state.timeline.trackFlags)
                                Box(
                                    modifier = Modifier
                                        .offset(x = leftDp.dp)
                                        .width(widthDp.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isSelected) TrackVideoBlue.copy(alpha = 0.42f) else TrackVideoBlue.copy(alpha = 0.24f))
                                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) CinemaAmber else TrackVideoBlue, RoundedCornerShape(7.dp))
                                        .clickable { onSelectVideo(range.clip.id) }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                        Text(range.clip.displayName, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(formatSharedTimecode(range.clip.durationMs), style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                                            if (range.clip.isReversed) Text("REV", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                                            if (range.clip.isFreezeFrame) Text("FREEZE", style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
                                            if (!range.clip.colorGrade.isIdentity) Text("LUT", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                                            if (isMuted) Text("MUTE", style = MaterialTheme.typography.labelSmall, color = ErrorCrimson)
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = BorderHairline)

                        // A1 Audio Lane
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .background(ObsidianBg)
                                .padding(vertical = 5.dp)
                        ) {
                            state.timeline.audioClips.forEach { clip ->
                                val leftDp = zoomState.msToDp(clip.startTimeMs)
                                val widthDp = zoomState.msToDp(clip.durationMs).coerceAtLeast(36f)
                                val isSelected = (state.selection as? DesktopSelection.Audio)?.clipId == clip.id
                                val audible = clip.effectiveAudible(state.timeline.trackFlags)
                                Box(
                                    modifier = Modifier
                                        .offset(x = leftDp.dp)
                                        .width(widthDp.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isSelected) TrackAudioRose.copy(alpha = 0.40f) else TrackAudioRose.copy(alpha = 0.22f))
                                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) CinemaAmber else TrackAudioRose, RoundedCornerShape(7.dp))
                                        .clickable { onSelectAudio(clip.id) }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(clip.displayName, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                        if (clip.fadeInMs > 0L || clip.fadeOutMs > 0L) {
                                            Text("FADE", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                                        }
                                        if (!audible) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("MUTE", style = MaterialTheme.typography.labelSmall, color = ErrorCrimson)
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = BorderHairline)

                        // T1 Text Overlay Lane
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .background(ObsidianBg)
                                .padding(vertical = 5.dp)
                        ) {
                            state.timeline.textOverlays.forEach { overlay ->
                                val leftDp = zoomState.msToDp(overlay.startTimeMs)
                                val widthDp = zoomState.msToDp(overlay.durationMs).coerceAtLeast(42f)
                                val isSelected = (state.selection as? DesktopSelection.Text)?.overlayId == overlay.id
                                Box(
                                    modifier = Modifier
                                        .offset(x = leftDp.dp)
                                        .width(widthDp.dp)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (isSelected) TrackOverlayEmerald.copy(alpha = 0.42f) else TrackOverlayEmerald.copy(alpha = 0.22f))
                                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) CinemaAmber else TrackOverlayEmerald, RoundedCornerShape(6.dp))
                                        .clickable { onSelectText(overlay.id) }
                                        .padding(horizontal = 7.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = "T  ${overlay.text}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    // Playhead Needle
                    val playheadDp = zoomState.msToDp(state.playheadMs)
                    Box(
                        modifier = Modifier
                            .offset(x = (playheadDp - 1f).dp)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(if (state.snapGuideLabel != null) TrackOverlayEmerald else CinemaAmber)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackHeaderRow(
    label: String,
    accent: Color,
    isLocked: Boolean,
    isSolo: Boolean,
    showSolo: Boolean,
    onToggleLock: () -> Unit,
    onToggleSolo: () -> Unit,
    heightDp: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            .padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showSolo) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isSolo) CinemaAmber else ActiveRail)
                        .border(1.dp, if (isSolo) CinemaAmber else BorderHairline, RoundedCornerShape(4.dp))
                        .clickable { onToggleSolo() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("S", style = MaterialTheme.typography.labelSmall, color = if (isSolo) OnAmber else SilverMuted, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isLocked) ErrorCrimson.copy(alpha = 0.25f) else ActiveRail)
                    .border(1.dp, if (isLocked) ErrorCrimson else BorderHairline, RoundedCornerShape(4.dp))
                    .clickable { onToggleLock() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = if (isLocked) "Unlock $label" else "Lock $label",
                    tint = if (isLocked) ErrorCrimson else SilverMuted,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

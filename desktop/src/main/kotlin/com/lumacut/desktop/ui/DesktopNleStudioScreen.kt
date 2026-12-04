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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Speed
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopExportState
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
import com.lumacut.shared.formatSharedTimecode
import java.io.File

@Composable
fun DesktopNleStudioScreen(
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit
) {
    val state by controller.uiState.collectAsState()
    var upperWorkspaceWeight by remember { mutableFloatStateOf(0.60f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        // 1. Clean Top Studio Bar
        DesktopTopBar(
            state = state,
            onCycleAspect = {
                val all = SharedAspectRatio.entries
                val next = all[(state.timeline.aspectRatio.ordinal + 1) % all.size]
                controller.setAspectRatio(next)
            },
            onUndo = { controller.undo() },
            onRedo = { controller.redo() },
            onOpenHistory = { controller.selectInspector(DesktopInspectorTab.HISTORY) },
            onToggleInspector = { controller.toggleInspectorVisibility() },
            onExportClick = { controller.selectInspector(DesktopInspectorTab.EXPORT) }
        )

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        // 2. Main 3-Zone Studio Row: Left Tool Rail | Center Preview & Transport | Right Docked Side Inspector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(upperWorkspaceWeight.coerceIn(0.38f, 0.75f))
        ) {
            // Left Compact Studio Tool Rail
            DesktopLeftToolRail(
                state = state,
                onImportVideo = onPickVideoFiles,
                onImportAudio = onPickAudioFiles,
                onSelectTab = { controller.selectInspector(it) },
                onSplit = { controller.splitAtPlayhead() },
                onDelete = { controller.deleteSelected() }
            )

            // Center Preview Monitor + Transport Bar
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
                    onStepBack = { controller.stepFrame(-100L) },
                    onStepForward = { controller.stepFrame(100L) },
                    onToggleMuteAll = { controller.toggleMuteAllImportedVideos() },
                    onSplit = { controller.splitAtPlayhead() },
                    onZoomChange = { controller.setTimelineZoom(it) }
                )
            }

            // Right Collapsible Docked Side Inspector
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
                    onRevealInExplorer = onRevealInExplorer
                )
            }
        }

        // 3. Draggable Split Divider
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .background(StudioSlate)
                .border(0.5.dp, BorderHairline)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        upperWorkspaceWeight = (upperWorkspaceWeight + dragAmount / 800f).coerceIn(0.38f, 0.75f)
                    }
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "MULTILAYER TIMELINE  •  ${state.timeline.videoClips.size} Video  •  ${state.timeline.audioClips.size} Audio",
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
                text = state.statusBanner ?: "Space: Play/Pause  •  S: Split  •  M: Mute All  •  Ctrl+Z: Undo",
                style = MaterialTheme.typography.labelSmall,
                color = if (state.statusBanner != null) CinemaAmber else SlateDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 4. Full-Width Bottom Multilayer Timeline
        DesktopTimelineArea(
            state = state,
            onSeek = { controller.scrubTo(it) },
            onSelectVideo = { controller.selectVideoClip(it) },
            onSelectAudio = { controller.selectAudioClip(it) },
            modifier = Modifier
                .fillMaxWidth()
                .weight((1f - upperWorkspaceWeight).coerceIn(0.25f, 0.62f))
        )
    }
}

@Composable
private fun DesktopTopBar(
    state: DesktopEditorUiState,
    onCycleAspect: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleInspector: () -> Unit,
    onExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(StudioSlate)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Brand Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                Text(
                    text = state.timeline.projectTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = ChalkWhite,
                    maxLines = 1
                )
                Text(
                    text = "LumaCut Studio for Windows",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ActiveRail)
                .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                .clickable { onCycleAspect() }
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = "Canvas ${state.timeline.aspectRatio.label}",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber
            )
        }

        if (state.isImporting) {
            CircularProgressIndicator(color = CinemaAmber, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        // FFmpeg Engine Pill
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald.copy(alpha = 0.16f) else ErrorCrimson.copy(alpha = 0.16f))
                .border(
                    1.dp,
                    if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald else ErrorCrimson,
                    RoundedCornerShape(6.dp)
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = state.ffmpegAvailability.sourceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (state.ffmpegAvailability.isAvailable) TrackOverlayEmerald else ErrorCrimson
            )
        }

        IconButton(onClick = onUndo, enabled = state.canUndo, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.Undo,
                contentDescription = "Undo",
                tint = if (state.canUndo) ChalkWhite else SlateDim,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onRedo, enabled = state.canRedo, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.AutoMirrored.Filled.Redo,
                contentDescription = "Redo",
                tint = if (state.canRedo) ChalkWhite else SlateDim,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onOpenHistory, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Default.History,
                contentDescription = "History",
                tint = if (state.history.isNotEmpty()) CinemaAmber else SilverMuted,
                modifier = Modifier.size(19.dp)
            )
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        RailToolTile("+ Video", Icons.Default.VideoLibrary, TrackVideoBlue, false, onImportVideo)
        RailToolTile("+ Audio", Icons.Default.LibraryMusic, TrackAudioRose, false, onImportAudio)
        HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 2.dp))
        RailToolTile(
            "Audio Mix",
            Icons.Default.GraphicEq,
            TrackAudioRose,
            state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.AUDIO
        ) { onSelectTab(DesktopInspectorTab.AUDIO) }
        RailToolTile(
            "Clip Edit",
            Icons.Default.Tune,
            CinemaAmber,
            state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.CLIP
        ) { onSelectTab(DesktopInspectorTab.CLIP) }
        RailToolTile(
            "History",
            Icons.Default.History,
            TrackOverlayEmerald,
            state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.HISTORY
        ) { onSelectTab(DesktopInspectorTab.HISTORY) }
        RailToolTile(
            "Export",
            Icons.Default.Publish,
            CinemaAmber,
            state.isInspectorVisible && state.activeInspector == DesktopInspectorTab.EXPORT
        ) { onSelectTab(DesktopInspectorTab.EXPORT) }
        HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 2.dp))
        RailToolTile("Split", Icons.Default.ContentCut, CinemaAmber, false, onSplit)
        if (state.selection != DesktopSelection.None) {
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
            .padding(vertical = 9.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (isActive) CinemaAmber else tint, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) CinemaAmber else ChalkWhite,
            maxLines = 1
        )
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
            .padding(16.dp),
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
                    Text("Drop or Import Video Clips to Begin", style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
                    Text(
                        "Supports MP4, MOV, MKV, WEBM videos plus MP3/WAV/AAC audio tracks.",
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
                    Text(formatSharedTimecode(state.playheadMs), style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
            }

            // Live Mute-All Badge in top-right corner of preview monitor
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
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onToggleMuteAll: () -> Unit,
    onSplit: () -> Unit,
    onZoomChange: (Float) -> Unit
) {
    val allMuted = state.timeline.muteAllImportedVideos
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .background(InspectorCharcoal)
            .border(0.5.dp, BorderHairline)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatSharedTimecode(state.playheadMs),
                style = MaterialTheme.typography.titleSmall,
                color = CinemaAmber
            )
            Text(
                text = " / ${formatSharedTimecode(state.timeline.totalDurationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = SilverMuted
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconButton(onClick = onStepBack, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.FastRewind, contentDescription = "Step Back", tint = SilverMuted, modifier = Modifier.size(19.dp))
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(CinemaAmber)
                    .clickable { onTogglePlay() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = OnAmber,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onStepForward, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.FastForward, contentDescription = "Step Forward", tint = SilverMuted, modifier = Modifier.size(19.dp))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Prominent Mute All Clips Toggle
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (allMuted) ErrorCrimson.copy(alpha = 0.22f) else ActiveRail)
                    .border(1.dp, if (allMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { onToggleMuteAll() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (allMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Mute All Imported Videos",
                    tint = if (allMuted) ErrorCrimson else SilverMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (allMuted) "All Clips Muted" else "Mute All Clips",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (allMuted) ErrorCrimson else ChalkWhite
                )
            }

            IconButton(onClick = onSplit, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split at playhead", tint = CinemaAmber, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onZoomChange(state.timelineZoom - 0.3f) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = SilverMuted, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onZoomChange(state.timelineZoom + 0.3f) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = SilverMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun DesktopDockedInspector(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onImportAudio: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit
) {
    Column(
        modifier = Modifier
            .width(320.dp)
            .fillMaxHeight()
            .background(InspectorCharcoal)
            .border(0.5.dp, BorderHairline)
    ) {
        // Inspector Tab Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSlate)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            DesktopInspectorTab.entries.forEach { tab ->
                val selected = tab == state.activeInspector
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (selected) AmberContainer else ActiveRail)
                        .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.selectInspector(tab) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CinemaAmber else SilverMuted
                    )
                }
            }
        }
        HorizontalDivider(color = BorderHairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.activeInspector) {
                DesktopInspectorTab.AUDIO -> AudioMixerDesktopPanel(state, controller, onImportAudio)
                DesktopInspectorTab.CLIP -> ClipEditDesktopPanel(state, controller)
                DesktopInspectorTab.HISTORY -> HistoryDesktopPanel(state, controller)
                DesktopInspectorTab.EXPORT -> ExportDesktopPanel(state, controller, onPickExportDestination, onRevealInExplorer)
            }
        }
    }
}

@Composable
private fun AudioMixerDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onImportAudio: () -> Unit
) {
    val allMuted = state.timeline.muteAllImportedVideos
    // Master Mute All Clips Card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (allMuted) ErrorCrimson.copy(alpha = 0.16f) else ActiveRail)
            .border(1.dp, if (allMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Mute All Clips", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
            Text(
                text = if (allMuted) {
                    "Silences all ${state.timeline.videoClips.size} video clips & future imports. ${state.timeline.audioClips.size} music track(s) stay active."
                } else {
                    "Globally mute imported video audio while keeping background music & voiceovers playing."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SilverMuted
            )
        }
        Switch(
            checked = allMuted,
            onCheckedChange = { controller.toggleMuteAllImportedVideos() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ChalkWhite,
                checkedTrackColor = ErrorCrimson,
                uncheckedThumbColor = SilverMuted,
                uncheckedTrackColor = StudioSlate
            )
        )
    }

    HorizontalDivider(color = BorderHairline)

    val selectedAudio = state.selectedAudioClip
    val selectedVideo = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip

    if (selectedAudio != null) {
        Text("Selected Music / Audio Track", style = MaterialTheme.typography.labelLarge, color = TrackAudioRose)
        Text(selectedAudio.displayName, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
        Text("Volume: ${(selectedAudio.volume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedAudio.volume,
            onValueChange = { controller.updateSelectedAudioClip(volume = it) },
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(thumbColor = TrackAudioRose, activeTrackColor = TrackAudioRose)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mute This Track", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Switch(
                checked = selectedAudio.isMuted,
                onCheckedChange = { controller.updateSelectedAudioClip(isMuted = it) }
            )
        }
    } else if (selectedVideo != null) {
        Text("Selected Video Clip Audio", style = MaterialTheme.typography.labelLarge, color = TrackVideoBlue)
        Text(selectedVideo.displayName, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
        Text("Volume: ${(selectedVideo.volume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedVideo.volume,
            onValueChange = { controller.updateSelectedVideoAudio(volume = it) },
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mute This Video Clip", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Switch(
                checked = selectedVideo.isMuted || allMuted,
                onCheckedChange = { controller.updateSelectedVideoAudio(isMuted = it) }
            )
        }
    } else {
        Text("Import a video clip or audio track to adjust per-clip volume.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
    }

    Spacer(modifier = Modifier.height(4.dp))
    OutlinedButton(
        onClick = onImportAudio,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp)
    ) {
        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = TrackAudioRose, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Background Music / Voiceover", color = ChalkWhite)
    }
}

@Composable
private fun ClipEditDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip
    if (clip == null) {
        Text("Select a video clip on the timeline to trim, adjust speed, split, or reorder.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        return
    }

    Text(clip.displayName, style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    Text(
        "${clip.width}x${clip.height}  •  Duration ${formatSharedTimecode(clip.durationMs)}",
        style = MaterialTheme.typography.bodySmall,
        color = SilverMuted
    )

    HorizontalDivider(color = BorderHairline)

    Text("Trim In: ${formatSharedTimecode(clip.trimStartMs)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    Slider(
        value = clip.trimStartMs.toFloat(),
        onValueChange = { controller.trimSelectedVideo(it.toLong(), clip.trimEndMs) },
        valueRange = 0f..(clip.trimEndMs - 200L).coerceAtLeast(100L).toFloat(),
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )

    Text("Trim Out: ${formatSharedTimecode(clip.trimEndMs)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    Slider(
        value = clip.trimEndMs.toFloat(),
        onValueChange = { controller.trimSelectedVideo(clip.trimStartMs, it.toLong()) },
        valueRange = (clip.trimStartMs + 200L).coerceAtMost(clip.sourceDurationMs).toFloat()..clip.sourceDurationMs.coerceAtLeast(250L).toFloat(),
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )

    HorizontalDivider(color = BorderHairline)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
        Text("Playback Speed: ${String.format("%.2fx", clip.safeSpeed)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
            val active = kotlin.math.abs(clip.safeSpeed - spd) < 0.05f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) AmberContainer else ActiveRail)
                    .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateSelectedVideoSpeed(spd) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("${spd}x", style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
            }
        }
    }

    HorizontalDivider(color = BorderHairline)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { controller.reorderSelectedVideo(moveLeft = true) }, modifier = Modifier.weight(1f)) {
            Text("Move Left", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = { controller.reorderSelectedVideo(moveLeft = false) }, modifier = Modifier.weight(1f)) {
            Text("Move Right", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = { controller.splitAtPlayhead() },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
            modifier = Modifier.weight(1f)
        ) {
            Text("Split Clip", color = OnAmber, style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(
            onClick = { controller.deleteSelected() },
            modifier = Modifier.weight(1f)
        ) {
            Text("Delete", color = ErrorCrimson, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun HistoryDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = { controller.undo() },
            enabled = state.canUndo,
            modifier = Modifier.weight(1f)
        ) { Text("Undo", color = if (state.canUndo) ChalkWhite else SlateDim) }
        OutlinedButton(
            onClick = { controller.redo() },
            enabled = state.canRedo,
            modifier = Modifier.weight(1f)
        ) { Text("Redo", color = if (state.canRedo) ChalkWhite else SlateDim) }
    }

    if (state.history.isEmpty()) {
        Text("No edits recorded yet. Every import, split, trim, and mute toggle is tracked here.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
    } else {
        state.history.forEachIndexed { idx, entry ->
            val isCurrent = idx == state.historyCursor
            val isFuture = idx > state.historyCursor
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCurrent) AmberContainer else ActiveRail)
                    .border(1.dp, if (isCurrent) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { controller.jumpToHistory(idx) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${idx + 1}. ${entry.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isCurrent -> CinemaAmber
                        isFuture -> SlateDim
                        else -> ChalkWhite
                    }
                )
                if (isCurrent) {
                    Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
            }
        }
    }
}

@Composable
private fun ExportDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit
) {
    Text("Export MP4 (H.264 / AAC)", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    Text(
        "Canvas ${state.timeline.aspectRatio.label}  •  Duration ${formatSharedTimecode(state.timeline.videoDurationMs)}",
        style = MaterialTheme.typography.bodySmall,
        color = SilverMuted
    )

    Text("Resolution", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(720 to "720p", 1080 to "1080p", 2160 to "4K").forEach { (h, label) ->
            val selected = state.exportResolutionHeight == h
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AmberContainer else ActiveRail)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateExportSettings(height = h) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) CinemaAmber else ChalkWhite)
            }
        }
    }

    Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(24, 30, 60).forEach { fps ->
            val selected = state.exportFps == fps
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AmberContainer else ActiveRail)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateExportSettings(fps = fps) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("${fps} fps", style = MaterialTheme.typography.labelSmall, color = if (selected) CinemaAmber else ChalkWhite)
            }
        }
    }

    HorizontalDivider(color = BorderHairline)

    when (val ex = state.exportState) {
        DesktopExportState.Idle -> {
            Button(
                onClick = onPickExportDestination,
                enabled = state.timeline.videoClips.isNotEmpty() && state.ffmpegAvailability.isAvailable,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Choose Output & Render MP4", color = OnAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
        is DesktopExportState.Exporting -> {
            Text(ex.status, style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
            LinearProgressIndicator(
                progress = { ex.progress.coerceIn(0f, 1f) },
                color = CinemaAmber,
                trackColor = ActiveRail,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
            )
            OutlinedButton(onClick = { controller.cancelExport() }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel Render", color = ErrorCrimson)
            }
        }
        is DesktopExportState.Success -> {
            Text("Export Complete!", style = MaterialTheme.typography.titleSmall, color = TrackOverlayEmerald)
            Text(ex.outputFile.absolutePath, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onRevealInExplorer(ex.outputFile) },
                    colors = ButtonDefaults.buttonColors(containerColor = TrackOverlayEmerald, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Open Folder", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onPickExportDestination, modifier = Modifier.weight(1f)) {
                    Text("Export Again", color = ChalkWhite, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        is DesktopExportState.Error -> {
            Text("Export Error", style = MaterialTheme.typography.titleSmall, color = ErrorCrimson)
            Text(ex.message, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            Button(
                onClick = onPickExportDestination,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Retry Export", color = OnAmber) }
        }
    }
}

@Composable
private fun DesktopTimelineArea(
    state: DesktopEditorUiState,
    onSeek: (Long) -> Unit,
    onSelectVideo: (String) -> Unit,
    onSelectAudio: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pxPerSec = 90f * state.timelineZoom
    val totalSec = (state.timeline.totalDurationMs.coerceAtLeast(15_000L) / 1000f) + 5f
    val contentWidthDp = (totalSec * pxPerSec).dp.coerceAtLeast(900.dp)
    val scrollState = rememberScrollState()

    Row(
        modifier = modifier
            .background(InspectorCharcoal)
    ) {
        // Track Header Column
        Column(
            modifier = Modifier
                .width(96.dp)
                .fillMaxHeight()
                .background(StudioSlate)
                .border(0.5.dp, BorderHairline)
                .padding(horizontal = 8.dp)
        ) {
            Box(modifier = Modifier.height(28.dp), contentAlignment = Alignment.CenterStart) {
                Text("TIMECODE", style = MaterialTheme.typography.labelSmall, color = SlateDim)
            }
            HorizontalDivider(color = BorderHairline)
            Box(modifier = Modifier.height(66.dp), contentAlignment = Alignment.CenterStart) {
                Column {
                    Text("V1 VIDEO", style = MaterialTheme.typography.labelMedium, color = TrackVideoBlue, fontWeight = FontWeight.Bold)
                    Text(
                        if (state.timeline.muteAllImportedVideos) "Audio Muted" else "Audio On",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.timeline.muteAllImportedVideos) ErrorCrimson else SilverMuted
                    )
                }
            }
            HorizontalDivider(color = BorderHairline)
            Box(modifier = Modifier.height(56.dp), contentAlignment = Alignment.CenterStart) {
                Column {
                    Text("A1 AUDIO", style = MaterialTheme.typography.labelMedium, color = TrackAudioRose, fontWeight = FontWeight.Bold)
                    Text("Music / VO", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
            }
        }

        // Scrollable Tracks + Playhead Needle
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scrollState)
        ) {
            Box(
                modifier = Modifier
                    .width(contentWidthDp)
                    .fillMaxHeight()
                    .pointerInput(pxPerSec, state.timeline.totalDurationMs) {
                        detectTapGestures { offset ->
                            val ms = ((offset.x / (pxPerSec * density)) * 1000f).toLong()
                            onSeek(ms)
                        }
                    }
                    .pointerInput(pxPerSec, state.timeline.totalDurationMs) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val ms = ((change.position.x / (pxPerSec * density)) * 1000f).toLong()
                            onSeek(ms)
                        }
                    }
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Time Ruler
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(StudioSlate)
                    ) {
                        val secPx = pxPerSec * density
                        var sec = 0
                        while (sec * secPx <= size.width) {
                            val x = sec * secPx
                            val major = sec % 5 == 0
                            drawLine(
                                color = if (major) SilverMuted else BorderHairline,
                                start = Offset(x, if (major) 6f else 14f),
                                end = Offset(x, size.height),
                                strokeWidth = if (major) 1.5f else 1f
                            )
                            sec++
                        }
                    }
                    HorizontalDivider(color = BorderHairline)

                    // V1 Video Clips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(66.dp)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        state.timeline.videoClips.forEach { clip ->
                            val isSelected = (state.selection as? DesktopSelection.Video)?.clipId == clip.id
                            val clipWidthDp = ((clip.durationMs / 1000f) * pxPerSec).dp.coerceAtLeast(36.dp)
                            val muted = clip.effectiveMuted(state.timeline.muteAllImportedVideos)
                            Box(
                                modifier = Modifier
                                    .width(clipWidthDp)
                                    .fillMaxHeight()
                                    .padding(end = 2.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isSelected) TrackVideoBlue.copy(alpha = 0.42f) else TrackVideoBlue.copy(alpha = 0.24f))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) CinemaAmber else TrackVideoBlue,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSelectVideo(clip.id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = clip.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ChalkWhite,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (muted) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.VolumeOff,
                                                contentDescription = "Muted",
                                                tint = ErrorCrimson,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${formatSharedTimecode(clip.durationMs)}  •  ${String.format("%.1fx", clip.safeSpeed)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = BorderHairline)

                    // A1 Independent Audio / Music Row
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(vertical = 6.dp)
                    ) {
                        state.timeline.audioClips.forEach { audio ->
                            val isSelected = (state.selection as? DesktopSelection.Audio)?.clipId == audio.id
                            val offsetDp = ((audio.startTimeMs / 1000f) * pxPerSec).dp
                            val widthDp = ((audio.durationMs / 1000f) * pxPerSec).dp.coerceAtLeast(42.dp)
                            Box(
                                modifier = Modifier
                                    .padding(start = offsetDp)
                                    .width(widthDp)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isSelected) TrackAudioRose.copy(alpha = 0.42f) else TrackAudioRose.copy(alpha = 0.24f))
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) CinemaAmber else TrackAudioRose,
                                        shape = RoundedCornerShape(7.dp)
                                    )
                                    .clickable { onSelectAudio(audio.id) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        if (audio.isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.Default.LibraryMusic,
                                        contentDescription = null,
                                        tint = if (audio.isMuted) ErrorCrimson else TrackAudioRose,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${audio.displayName} (${(audio.volume * 100).toInt()}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Playhead Needle
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val x = (state.playheadMs / 1000f) * pxPerSec * density
                    drawLine(
                        color = CinemaAmber,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = CinemaAmber,
                        radius = 5.dp.toPx(),
                        center = Offset(x, 6.dp.toPx())
                    )
                }
            }
        }
    }
}

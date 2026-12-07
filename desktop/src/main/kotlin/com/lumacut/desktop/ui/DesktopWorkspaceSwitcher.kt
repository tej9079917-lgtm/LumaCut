package com.lumacut.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopSettingsSection
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.InspectorCharcoal
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.MeterGreen
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.ProCrimson
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVfxViolet
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedFilterPreset
import com.lumacut.shared.SharedWorkspacePage
import com.lumacut.shared.formatSharedTimecode
import com.lumacut.shared.media.LocalMediaAnalysisReport
import java.io.File
import java.util.Locale

private fun workspaceIcon(page: SharedWorkspacePage): ImageVector = when (page) {
    SharedWorkspacePage.MEDIA -> Icons.Default.PermMedia
    SharedWorkspacePage.CUT -> Icons.Default.ContentCut
    SharedWorkspacePage.EDIT -> Icons.Default.ViewTimeline
    SharedWorkspacePage.FUSION -> Icons.Default.AutoAwesome
    SharedWorkspacePage.COLOR -> Icons.Default.ColorLens
    SharedWorkspacePage.FAIRLIGHT -> Icons.Default.GraphicEq
    SharedWorkspacePage.DELIVER -> Icons.Default.RocketLaunch
}

/**
 * Persistent 7-Workspace Navigation Switcher Dock (`Media | Cut | Edit | Fusion | Color | Fairlight | Deliver`).
 * Toggles [DesktopEditorUiState.activeWorkspace] purely in state without re-initializing the core engine.
 */
@Composable
fun DesktopWorkspaceSwitcherBar(
    activeWorkspace: SharedWorkspacePage,
    engineSessionId: String,
    isPlaying: Boolean,
    onSelectWorkspace: (SharedWorkspacePage) -> Unit,
    onOpenWelcomeHub: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().background(Color(0xFF111215))) {
        HorizontalDivider(color = BorderHairline, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Studio Identity & Persistent Engine Indicator
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (isPlaying) ElectricLime else MeterGreen)
                )
                Text(
                    text = "LumaCut Studio",
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "#${engineSessionId.take(4)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Center: 7 Defined Workspaces
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharedWorkspacePage.ordered.forEach { page ->
                    val selected = page == activeWorkspace
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) Color(0xFF22252D) else Color.Transparent)
                            .clickable { onSelectWorkspace(page) }
                            .testTag("desktop_workspace_tab_${page.name.lowercase(Locale.US)}")
                            .height(34.dp)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = workspaceIcon(page),
                                contentDescription = page.label,
                                tint = if (selected) ChalkWhite else SilverMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = page.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) ChalkWhite else SilverMuted,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                    .background(ProCrimson)
                            )
                        }
                    }
                }
            }

            // Right: Quick Hub & Settings Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = activeWorkspace.shortcutHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateDim,
                    fontFamily = FontFamily.Monospace
                )
                IconButton(
                    onClick = onOpenWelcomeHub,
                    modifier = Modifier.size(30.dp).testTag("dock_home_button")
                ) {
                    Icon(Icons.Default.Home, contentDescription = "Project Hub", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.size(30.dp).testTag("dock_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Preferences", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * State-managed 7-Workspace View Switcher.
 * Routes between Media, Cut, Edit, Fusion, Color, Fairlight, and Deliver using the exact same
 * persistent [DesktopEditorController] so playback, timeline, and media engine stay live.
 */
@Composable
fun DesktopWorkspaceViewSwitcher(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var upperWorkspaceWeight by remember { mutableFloatStateOf(0.57f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("desktop_workspace_view_${state.activeWorkspace.name.lowercase(Locale.US)}")
    ) {
        when (state.activeWorkspace) {
            SharedWorkspacePage.MEDIA -> MediaWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles
            )

            SharedWorkspacePage.CUT -> CutWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles
            )

            SharedWorkspacePage.EDIT -> EditWorkspaceView(
                state = state,
                controller = controller,
                upperWorkspaceWeight = upperWorkspaceWeight,
                onUpperWeightChanged = { upperWorkspaceWeight = it },
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard
            )

            SharedWorkspacePage.FUSION -> FusionWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard
            )

            SharedWorkspacePage.COLOR -> ColorWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard
            )

            SharedWorkspacePage.FAIRLIGHT -> FairlightWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard
            )

            SharedWorkspacePage.DELIVER -> DeliverWorkspaceView(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard
            )
        }
    }
}

@Composable
private fun EditWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    upperWorkspaceWeight: Float,
    onUpperWeightChanged: (Float) -> Unit,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        val panels = state.panelVisibility
        val showUpperRow = panels.library || panels.preview || panels.inspector

        if (showUpperRow) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (panels.timeline) upperWorkspaceWeight else 1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (panels.library) {
                    DesktopMediaLibraryCard(
                        state = state,
                        controller = controller,
                        onPickVideoFiles = onPickVideoFiles,
                        onPickAudioFiles = onPickAudioFiles,
                        modifier = Modifier.weight(0.26f).fillMaxHeight()
                    )
                }
                if (panels.preview) {
                    DesktopPreviewCard(
                        state = state,
                        controller = controller,
                        onPickVideoFiles = onPickVideoFiles,
                        modifier = Modifier.weight(0.47f).fillMaxHeight()
                    )
                }
                if (panels.inspector) {
                    DesktopDetailsOrInspectorCard(
                        state = state,
                        controller = controller,
                        onPickAudioFiles = onPickAudioFiles,
                        onPickLogoFile = onPickLogoFile,
                        onPickExportDestination = onPickExportDestination,
                        onRevealInExplorer = onRevealInExplorer,
                        onCopyToClipboard = onCopyToClipboard,
                        modifier = Modifier.weight(0.27f).fillMaxHeight()
                    )
                }
            }
        }

        if (showUpperRow && panels.timeline) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .pointerInput(upperWorkspaceWeight) {
                        detectVerticalDragGestures { change, dragAmount ->
                            change.consume()
                            onUpperWeightChanged((upperWorkspaceWeight + dragAmount / 840f).coerceIn(0.32f, 0.74f))
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BorderHairline)
                )
            }
        }

        if (panels.timeline) {
            DesktopTimelineCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(if (showUpperRow) (1f - upperWorkspaceWeight) else 1f)
            )
        }
    }
}

@Composable
private fun MediaWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DesktopMediaLibraryCard(
            state = state,
            controller = controller,
            onPickVideoFiles = onPickVideoFiles,
            onPickAudioFiles = onPickAudioFiles,
            modifier = Modifier.weight(0.34f).fillMaxHeight()
        )
        DesktopPreviewCard(
            state = state,
            controller = controller,
            onPickVideoFiles = onPickVideoFiles,
            modifier = Modifier.weight(0.36f).fillMaxHeight()
        )
        LocalMediaAnalysisCard(
            state = state,
            controller = controller,
            modifier = Modifier.weight(0.30f).fillMaxHeight()
        )
    }
}

@Composable
private fun CutWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit
) {
    val activeClip = state.selectedVideoClip ?: state.timeline.videoClips.firstOrNull()
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.54f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DesktopMediaLibraryCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                onPickAudioFiles = onPickAudioFiles,
                modifier = Modifier.weight(0.26f).fillMaxHeight()
            )
            DesktopPreviewCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                modifier = Modifier.weight(0.50f).fillMaxHeight()
            )
            // Fast Cut Action Deck
            Column(
                modifier = Modifier
                    .weight(0.24f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSlate)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Fast Cut Deck", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                Text(
                    "Dual-scale assembly with instant playhead blade and FFmpeg scene cuts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
                Button(
                    onClick = { controller.splitAtPlayhead() },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Split at Playhead (S)", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { controller.trimSelectedToPlayhead(trimIn = true) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) { Text("Trim In (I)", fontSize = 11.sp, color = ChalkWhite) }
                    OutlinedButton(
                        onClick = { controller.trimSelectedToPlayhead(trimIn = false) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) { Text("Trim Out (O)", fontSize = 11.sp, color = ChalkWhite) }
                }
                HorizontalDivider(color = BorderHairline)
                if (activeClip != null) {
                    val report = state.mediaAnalysisReports[activeClip.filePath]
                    val analyzing = activeClip.filePath in state.analyzingMediaPaths
                    OutlinedButton(
                        onClick = { controller.analyzeMediaAsset(activeClip.filePath, forceRefresh = report != null) },
                        enabled = !analyzing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (analyzing) "Detecting Scenes…" else "Detect Scenes (FFmpeg)",
                            fontSize = 11.sp,
                            color = ElectricLime
                        )
                    }
                    if (report != null && report.scenes.isNotEmpty()) {
                        Button(
                            onClick = { controller.applyAutoSceneSplits(activeClip.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ProCrimson, contentColor = ChalkWhite),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Auto-Split ${report.scenes.size} Scenes", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Full-Timeline Overview Bar (Dual-Timeline top strip)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(InspectorCharcoal)
                .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("OVERVIEW", style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.Bold)
            Box(modifier = Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(ObsidianBg)) {
                val totalMs = state.timeline.totalDurationMs.coerceAtLeast(1L)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    state.timeline.videoClips.forEach { clip ->
                        val left = (clip.timelineStartMs.toFloat() / totalMs) * size.width
                        val width = (clip.durationMs.toFloat() / totalMs) * size.width
                        drawRoundRect(
                            color = TrackVideoBlue.copy(alpha = 0.78f),
                            topLeft = Offset(left, 2f),
                            size = Size(width.coerceAtLeast(4f), size.height - 4f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                    val phX = (state.playheadMs.toFloat() / totalMs).coerceIn(0f, 1f) * size.width
                    drawLine(
                        color = ProCrimson,
                        start = Offset(phX, 0f),
                        end = Offset(phX, size.height),
                        strokeWidth = 2.5f
                    )
                }
            }
            Text(
                formatSharedTimecode(state.playheadMs),
                style = MaterialTheme.typography.labelSmall,
                color = ChalkWhite,
                fontFamily = FontFamily.Monospace
            )
        }

        DesktopTimelineCard(
            state = state,
            controller = controller,
            onPickVideoFiles = onPickVideoFiles,
            onPickAudioFiles = onPickAudioFiles,
            modifier = Modifier.fillMaxWidth().weight(0.46f)
        )
    }
}

@Composable
private fun FusionWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClips.firstOrNull()
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.58f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DesktopPreviewCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                modifier = Modifier.weight(0.68f).fillMaxHeight()
            )
            DesktopDetailsOrInspectorCard(
                state = state,
                controller = controller,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard,
                modifier = Modifier.weight(0.32f).fillMaxHeight()
            )
        }

        // Fusion Node Flow Pipeline Canvas
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.42f)
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSlate)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.MovieFilter, contentDescription = "Fusion Nodes", tint = TrackVfxViolet, modifier = Modifier.size(16.dp))
                    Text("Fusion Node Compositing Flow", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                    Text(
                        clip?.displayName ?: "No clip selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                OutlinedButton(
                    onClick = { controller.toggleKeyframeDrawer() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        if (state.showKeyframeDrawer) "Hide Keyframe Curves" else "Open Keyframe Curves",
                        fontSize = 11.sp,
                        color = ElectricLime
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            val nodes = listOf(
                Triple("MediaIn1", clip?.displayName?.take(14) ?: "Source", true),
                Triple("ChromaKey1", if (clip?.chromaKey?.enabled == true) "Active" else "Bypass", clip?.chromaKey?.enabled == true),
                Triple("Transform1", "${clip?.keyframes?.size ?: 0} keyframes", (clip?.keyframes?.size ?: 0) > 0),
                Triple("VisualFX1", clip?.effectId ?: "Pass-through", clip?.effectId != null),
                Triple("MergeTitles1", "${state.timeline.textOverlays.size} overlays", state.timeline.textOverlays.isNotEmpty()),
                Triple("MediaOut1", "Timeline Out", true)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    nodes.forEachIndexed { idx, (name, desc, active) ->
                        Column(
                            modifier = Modifier
                                .width(126.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) Color(0xFF232030) else InspectorCharcoal)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) TrackVfxViolet else BorderHairline,
                                    shape = RoundedCornerShape(6.dp)
                                )
                                .clickable { controller.selectInspector(DesktopInspectorTab.PRO_FX) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(name, style = MaterialTheme.typography.labelMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(desc, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricLime else SlateDim, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (idx < nodes.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(2.dp)
                                    .background(if (active) ElectricLime else BorderHairline)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClips.firstOrNull()
    val grade = clip?.colorGrade ?: SharedColorGrade()
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.62f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DesktopPreviewCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                modifier = Modifier.weight(0.65f).fillMaxHeight()
            )
            DesktopDetailsOrInspectorCard(
                state = state,
                controller = controller,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard,
                modifier = Modifier.weight(0.35f).fillMaxHeight()
            )
        }

        // Bottom Grading Console + RGB Parade Scope
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.38f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Color Presets & Grade Readout
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSlate)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Primary Grading Looks & Node Strip", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    SharedFilterPreset.entries.take(6).forEach { preset ->
                        val active = grade.preset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) LimeContainer else ActiveRail)
                                .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(6.dp))
                                .clickable {
                                    controller.updateSelectedColorGrade(grade.copy(preset = preset))
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                preset.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ElectricLime else ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    "Exposure: ${"%.2f".format(Locale.US, grade.brightness)}  •  Contrast: ${"%.2f".format(Locale.US, grade.contrast)}  •  Saturation: ${"%.2f".format(Locale.US, grade.saturation)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted,
                    fontFamily = FontFamily.Monospace
                )
            }

            // Live RGB / Luma Scope Preview
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSlate)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text("RGB Parade Scope", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                ) {
                    val bands = 36
                    val barW = size.width / bands
                    val liftOffset = grade.brightness.coerceIn(-0.4f, 0.4f)
                    val contrastScale = grade.contrast.coerceIn(0.6f, 1.6f)
                    for (i in 0 until bands) {
                        val normX = i.toFloat() / bands
                        val base = (0.35f + 0.25f * kotlin.math.sin(normX * 6.28f) + liftOffset) * contrastScale
                        val h = (base.coerceIn(0.08f, 0.92f)) * size.height
                        val col = when {
                            i < bands / 3 -> ProCrimson.copy(alpha = 0.72f)
                            i < (2 * bands) / 3 -> MeterGreen.copy(alpha = 0.72f)
                            else -> TrackVideoBlue.copy(alpha = 0.72f)
                        }
                        drawLine(
                            color = col,
                            start = Offset(i * barW + barW * 0.5f, size.height),
                            end = Offset(i * barW + barW * 0.5f, size.height - h),
                            strokeWidth = (barW * 0.6f).coerceAtLeast(2f),
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FairlightWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.52f),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LocalMediaAnalysisCard(
                state = state,
                controller = controller,
                modifier = Modifier.weight(0.36f).fillMaxHeight()
            )
            DesktopPreviewCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                modifier = Modifier.weight(0.34f).fillMaxHeight()
            )
            DesktopDetailsOrInspectorCard(
                state = state,
                controller = controller,
                onPickAudioFiles = onPickAudioFiles,
                onPickLogoFile = onPickLogoFile,
                onPickExportDestination = onPickExportDestination,
                onRevealInExplorer = onRevealInExplorer,
                onCopyToClipboard = onCopyToClipboard,
                modifier = Modifier.weight(0.30f).fillMaxHeight()
            )
        }
        DesktopTimelineCard(
            state = state,
            controller = controller,
            onPickVideoFiles = onPickVideoFiles,
            onPickAudioFiles = onPickAudioFiles,
            modifier = Modifier.fillMaxWidth().weight(0.48f)
        )
    }
}

@Composable
private fun DeliverWorkspaceView(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DesktopDetailsOrInspectorCard(
            state = state,
            controller = controller,
            onPickAudioFiles = onPickAudioFiles,
            onPickLogoFile = onPickLogoFile,
            onPickExportDestination = onPickExportDestination,
            onRevealInExplorer = onRevealInExplorer,
            onCopyToClipboard = onCopyToClipboard,
            modifier = Modifier.weight(0.42f).fillMaxHeight()
        )
        Column(
            modifier = Modifier.weight(0.58f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DesktopPreviewCard(
                state = state,
                controller = controller,
                onPickVideoFiles = onPickVideoFiles,
                modifier = Modifier.fillMaxWidth().weight(0.72f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.28f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSlate)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Deliver Summary", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
                    Text(
                        "${state.effectiveExportWidth}x${state.exportResolutionHeight} @ ${state.exportFps}fps • ${state.exportCodec.label} • ${if (state.exportTenBit) "10-bit" else "8-bit"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                    Text(
                        "Timeline Duration: ${formatSharedTimecode(state.timeline.totalDurationMs)} • ${state.timeline.videoClips.size} video clips • ${state.timeline.audioClips.size} audio clips",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateDim
                    )
                }
                Button(
                    onClick = onPickExportDestination,
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime)
                ) {
                    Text("Render & Export MP4", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Shared Local FFmpeg Media Analysis Panel rendered inside Media and Fairlight workspaces.
 * Visualizes codec metadata, detected scene cuts, audio waveform + silence segments, and automated edit actions.
 */
@Composable
private fun LocalMediaAnalysisCard(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    modifier: Modifier = Modifier
) {
    val activeClip = state.selectedVideoClip ?: state.timeline.videoClips.firstOrNull()
    val targetPath = activeClip?.filePath ?: state.timeline.mediaBin.firstOrNull()?.filePath
    val report: LocalMediaAnalysisReport? = targetPath?.let { state.mediaAnalysisReports[it] }
    val isAnalyzing = targetPath != null && targetPath in state.analyzingMediaPaths

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(12.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Local FFmpeg Analysis", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
            if (isAnalyzing) {
                CircularProgressIndicator(color = ElectricLime, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            }
        }

        if (targetPath == null) {
            Text(
                "Import a video or audio clip to run local scene detection, waveform generation, and codec metadata extraction.",
                style = MaterialTheme.typography.bodySmall,
                color = SilverMuted
            )
            return
        }

        Button(
            onClick = { controller.analyzeMediaAsset(targetPath, forceRefresh = report != null) },
            enabled = !isAnalyzing,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
            modifier = Modifier.fillMaxWidth().testTag("run_local_media_analysis_button")
        ) {
            Text(
                if (isAnalyzing) "Analyzing with FFmpeg…" else if (report == null) "Analyze Media Locally" else "Re-Run Local Analysis",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }

        if (report != null) {
            // 1. Codec Metadata
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(InspectorCharcoal)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Codec Metadata (${report.backend.label})", style = MaterialTheme.typography.labelMedium, color = ElectricLime)
                Text(report.metadata.summaryLine, style = MaterialTheme.typography.bodySmall, color = ChalkWhite)
                Text(
                    "Duration: ${formatSharedTimecode(report.metadata.durationMs)} • Streams: ${report.metadata.streams.size} • Pixel: ${report.metadata.pixelFormat.ifBlank { "n/a" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }

            // 2. Waveform & Silence Visualizer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(InspectorCharcoal)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Waveform (${report.waveform.peaks.size} buckets • Peak ${"%.1f".format(Locale.US, report.waveform.peakDb)} dBFS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TrackOverlayEmerald
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                ) {
                    val peaks = report.waveform.peaks
                    if (peaks.isNotEmpty()) {
                        val step = size.width / peaks.size
                        val midY = size.height / 2f
                        peaks.forEachIndexed { idx, p ->
                            val barH = (p.coerceIn(0.03f, 1f) * (size.height * 0.85f)) / 2f
                            val x = idx * step + step * 0.5f
                            drawLine(
                                color = TrackOverlayEmerald,
                                start = Offset(x, midY - barH),
                                end = Offset(x, midY + barH),
                                strokeWidth = (step * 0.65f).coerceAtLeast(1.5f),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }
                Text(
                    "Detected Silence Windows: ${report.waveform.silenceRanges.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }

            // 3. Scene Detection & Automated Editing Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(InspectorCharcoal)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Scene Detection (${report.scenes.size} cuts found)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TrackAudioRose
                )
                if (report.scenes.isEmpty()) {
                    Text("No hard scene cuts exceeded threshold.", style = MaterialTheme.typography.labelSmall, color = SlateDim)
                } else {
                    Text(
                        report.scenes.take(8).joinToString("  •  ") { formatSharedTimecode(it.timestampMs) },
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite,
                        fontFamily = FontFamily.Monospace
                    )
                    if (activeClip != null) {
                        Button(
                            onClick = { controller.applyAutoSceneSplits(activeClip.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = ProCrimson, contentColor = ChalkWhite),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Apply ${report.scenes.size} Auto Scene Splits", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 4. Automated Edit Suggestions
            if (report.suggestedAutoEdits.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Automated Edit Suggestions", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                    report.suggestedAutoEdits.forEach { sug ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(ActiveRail)
                                .padding(8.dp)
                        ) {
                            Text(sug.title, style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.Bold)
                            Text(sug.rationale, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        }
                    }
                }
            }
        }
    }
}

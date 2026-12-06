package com.lumacut.desktop.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import com.lumacut.shared.SharedKeyframeEvaluator
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.media.SkiaBitmapUtil
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopScreenMode
import com.lumacut.desktop.state.DesktopSelection
import com.lumacut.desktop.state.DesktopSettingsSection
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.formatFrameAccurateTimecode
import com.lumacut.shared.formatSharedTimecode
import java.io.File

/**
 * Root Windows Desktop Screen orchestrating:
 * 1. Welcome Hub (Welcome back, white + New project, Open project, Recent projects, What's new)
 * 2. Modular 4-Card Studio Workspace (Top Menu Bar + Library / Preview / Details-Inspector + Timeline 1 w/ Stereo dB Meter)
 * 3. 2-Column Settings Overlay & Keyboard Shortcuts Cheatsheet
 */
@Composable
fun DesktopNleStudioScreen(
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit = {},
    onPickExportDestination: () -> Unit,
    onSaveProjectDialog: () -> Unit,
    onOpenProjectDialog: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit
) {
    val state by controller.uiState.collectAsState()
    var upperWorkspaceWeight by remember { mutableFloatStateOf(0.57f) }

    Box(modifier = Modifier.fillMaxSize().background(ObsidianBg)) {
        if (state.activeScreen == DesktopScreenMode.WELCOME_HUB) {
            DesktopWelcomeHubScreen(
                state = state,
                onCreateNewProject = { title, ratio -> controller.createNewProject(title, ratio) },
                onOpenProjectDialog = onOpenProjectDialog,
                onOpenRecentProject = { entry -> controller.openRecentProject(entry) },
                onRemoveRecentProject = { path -> controller.removeRecentProject(path) },
                onOpenSettings = { section -> controller.openSettings(section) },
                onResetLayout = { controller.resetPanelLayout() }
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Top Desktop Menu Bar (File / Edit / View | Project Title + saved | Panels, Settings, Lime Export)
                DesktopMenuTopBar(
                    state = state,
                    controller = controller,
                    onSaveProject = onSaveProjectDialog,
                    onOpenProject = onOpenProjectDialog,
                    onExport = onPickExportDestination
                )

                // 2. Modular 4-Card Workspace Body with 8dp outer gutters
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    val panels = state.panelVisibility
                    val showUpperRow = panels.library || panels.preview || panels.inspector

                    if (showUpperRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(if (panels.timeline) upperWorkspaceWeight else 1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Card 1: Media & Assets Library
                            if (panels.library) {
                                DesktopMediaLibraryCard(
                                    state = state,
                                    controller = controller,
                                    onPickVideoFiles = onPickVideoFiles,
                                    onPickAudioFiles = onPickAudioFiles,
                                    modifier = Modifier
                                        .weight(0.26f)
                                        .fillMaxHeight()
                                )
                            }

                            // Card 2: Preview Monitor Card
                            if (panels.preview) {
                                DesktopPreviewCard(
                                    state = state,
                                    controller = controller,
                                    onPickVideoFiles = onPickVideoFiles,
                                    modifier = Modifier
                                        .weight(0.47f)
                                        .fillMaxHeight()
                                )
                            }

                            // Card 3: DETAILS / Docked Inspector Card
                            if (panels.inspector) {
                                DesktopDetailsOrInspectorCard(
                                    state = state,
                                    controller = controller,
                                    onPickAudioFiles = onPickAudioFiles,
                                    onPickLogoFile = onPickLogoFile,
                                    onPickExportDestination = onPickExportDestination,
                                    onRevealInExplorer = onRevealInExplorer,
                                    onCopyToClipboard = onCopyToClipboard,
                                    modifier = Modifier
                                        .weight(0.27f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }

                    // Interactive Split Handle between Upper 3 Cards and Lower Timeline 1 Card
                    if (showUpperRow && panels.timeline) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures { change, dragAmount ->
                                        change.consume()
                                        upperWorkspaceWeight = (upperWorkspaceWeight + dragAmount / 840f).coerceIn(0.32f, 0.74f)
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

                    // Card 4: Full-Width Timeline 1 Card (+ Docked Right Stereo dB Meter)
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
        }

        // Settings 2-Column Overlay
        if (state.showSettingsOverlay) {
            DesktopSettingsOverlay(
                state = state,
                onSelectSection = { controller.selectSettingsSection(it) },
                onUpdateSettings = { controller.updateDesktopSettings(it) },
                onToggleAudioMeter = { controller.toggleAudioMeter() },
                onResetLayout = { controller.resetPanelLayout() },
                onVerifyAndSaveAiKey = { provider, rawKey, cb -> controller.verifyAndSaveAiKey(provider, rawKey, cb) },
                onRemoveAiKey = { provider -> controller.removeAiKey(provider) },
                onSelectCaptionProvider = { provider -> controller.setActiveCaptionProvider(provider) },
                onSelectTtsProvider = { provider -> controller.setActiveTtsProvider(provider) },
                onTextInputFocusChanged = { focused -> controller.setTextInputFocused(focused) },
                onDismiss = { controller.closeSettings() }
            )
        }

        // Keyboard Shortcuts Cheatsheet Overlay (? key)
        if (state.showShortcutsCheatsheet) {
            ShortcutsCheatsheetModal(
                onDismiss = { controller.toggleShortcutsCheatsheet() }
            )
        }
    }
}

@Composable
private fun DesktopMenuTopBar(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onSaveProject: () -> Unit,
    onOpenProject: () -> Unit,
    onExport: () -> Unit
) {
    var openMenu by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(ObsidianBg)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left: Home button + File / Edit / View Dropdown Menus
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { controller.returnToWelcomeHub() },
                modifier = Modifier.size(30.dp).testTag("desktop_home_button")
            ) {
                Icon(Icons.Default.Home, contentDescription = "Welcome Hub", tint = ElectricLime, modifier = Modifier.size(17.dp))
            }

            // File Menu
            Box {
                TopMenuButton("File") { openMenu = "File" }
                DropdownMenu(
                    expanded = openMenu == "File",
                    onDismissRequest = { openMenu = null },
                    containerColor = StudioSlate
                ) {
                    MenuActionItem("New Project", "Ctrl+N") {
                        openMenu = null
                        controller.createNewProject()
                    }
                    MenuActionItem("Open Project (.lumacut.json)", "Ctrl+O") {
                        openMenu = null
                        onOpenProject()
                    }
                    MenuActionItem("Save Project", "Ctrl+S") {
                        openMenu = null
                        onSaveProject()
                    }
                    MenuActionItem("Export MP4 Video", "") {
                        openMenu = null
                        onExport()
                    }
                    HorizontalDivider(color = BorderHairline)
                    MenuActionItem("Return to Welcome Hub", "") {
                        openMenu = null
                        controller.returnToWelcomeHub()
                    }
                }
            }

            // Edit Menu
            Box {
                TopMenuButton("Edit") { openMenu = "Edit" }
                DropdownMenu(
                    expanded = openMenu == "Edit",
                    onDismissRequest = { openMenu = null },
                    containerColor = StudioSlate
                ) {
                    MenuActionItem("Undo", "Ctrl+Z") { openMenu = null; controller.undo() }
                    MenuActionItem("Redo", "Ctrl+Y") { openMenu = null; controller.redo() }
                    HorizontalDivider(color = BorderHairline)
                    MenuActionItem("Split Clip at Playhead", "S") { openMenu = null; controller.splitAtPlayhead() }
                    MenuActionItem("Duplicate Selected", "Ctrl+D") { openMenu = null; controller.duplicateSelected() }
                    MenuActionItem("Delete Selected", "Del") { openMenu = null; controller.deleteSelected() }
                    MenuActionItem(
                        if (state.timeline.muteAllImportedVideos) "Unmute All Videos" else "Mute All Videos",
                        "N"
                    ) { openMenu = null; controller.toggleMuteAllImportedVideos() }
                }
            }

            // View Menu
            Box {
                TopMenuButton("View") { openMenu = "View" }
                DropdownMenu(
                    expanded = openMenu == "View",
                    onDismissRequest = { openMenu = null },
                    containerColor = StudioSlate
                ) {
                    MenuActionItem("Zoom In Timeline", "+") { openMenu = null; controller.zoomIn() }
                    MenuActionItem("Zoom Out Timeline", "-") { openMenu = null; controller.zoomOut() }
                    MenuActionItem("Fit Timeline to View", "0") { openMenu = null; controller.fitTimelineToView() }
                    HorizontalDivider(color = BorderHairline)
                    MenuActionItem(
                        if (state.showAudioMeter) "Hide Stereo Audio Meter" else "Show Stereo Audio Meter",
                        ""
                    ) { openMenu = null; controller.toggleAudioMeter() }
                    MenuActionItem("Reset 4-Card Layout", "") { openMenu = null; controller.resetPanelLayout() }
                    MenuActionItem("Keyboard Shortcuts", "?") { openMenu = null; controller.openSettings(DesktopSettingsSection.SHORTCUTS) }
                }
            }
        }

        // Center: Project Title + "saved" / "unsaved" status pill (matching uploaded Windows top bar)
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.timeline.projectTitle,
                style = MaterialTheme.typography.titleSmall,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(ActiveRail)
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (state.isProjectDirty) "unsaved" else "saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isProjectDirty) ElectricLime else SilverMuted
                )
            }
            if (state.timeline.localOnlyMode) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ElectricLime.copy(alpha = 0.16f))
                        .border(1.dp, ElectricLime.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                        .clickable { controller.selectInspector(DesktopInspectorTab.MCP) }
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("100% Local", style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.Bold)
                }
            }
            if (state.isImporting) {
                Spacer(modifier = Modifier.width(8.dp))
                CircularProgressIndicator(color = ElectricLime, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            }
        }

        // Right: Panels Dropdown + Settings Icon + Electric Lime Export Button
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(StudioSlate)
                        .border(1.dp, BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { openMenu = "Panels" }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("desktop_panels_menu_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.DashboardCustomize, contentDescription = null, tint = SilverMuted, modifier = Modifier.size(14.dp))
                    Text("Panels", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                }
                DropdownMenu(
                    expanded = openMenu == "Panels",
                    onDismissRequest = { openMenu = null },
                    containerColor = StudioSlate
                ) {
                    val p = state.panelVisibility
                    MenuActionItem(if (p.library) "✓ Library" else "   Library", "") {
                        controller.togglePanelVisibility(library = !p.library)
                    }
                    MenuActionItem(if (p.preview) "✓ Preview" else "   Preview", "") {
                        controller.togglePanelVisibility(preview = !p.preview)
                    }
                    MenuActionItem(if (p.inspector) "✓ Inspector" else "   Inspector", "") {
                        controller.togglePanelVisibility(inspector = !p.inspector)
                    }
                    MenuActionItem(if (p.timeline) "✓ Timeline" else "   Timeline", "") {
                        controller.togglePanelVisibility(timeline = !p.timeline)
                    }
                    HorizontalDivider(color = BorderHairline)
                    MenuActionItem("Reset All Panels", "") {
                        openMenu = null
                        controller.resetPanelLayout()
                    }
                }
            }

            IconButton(
                onClick = { controller.openSettings(DesktopSettingsSection.GENERAL) },
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(StudioSlate)
                    .border(1.dp, BorderHairline, RoundedCornerShape(7.dp))
                    .testTag("desktop_topbar_settings_button")
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = ChalkWhite, modifier = Modifier.size(16.dp))
            }

            Button(
                onClick = {
                    controller.selectInspector(DesktopInspectorTab.EXPORT)
                    onExport()
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier.height(32.dp).testTag("desktop_export_button")
            ) {
                Text("Export", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DesktopPreviewCard(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ar = state.timeline.aspectRatio
    val height = state.exportResolutionHeight
    val width = (((height * ar.widthRatio.toDouble()) / ar.heightRatio.toDouble()).toInt() / 2) * 2
    val activeClip = state.timeline.videoClipAt(state.playheadMs)?.clip
    val activeTexts = state.timeline.textOverlays.filter {
        state.playheadMs >= it.startTimeMs && state.playheadMs <= it.endTimeMs
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .testTag("desktop_preview_card")
    ) {
        // Preview Header Row ("Preview | 1920 x 1080 · 30 fps | Aspect Switcher")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Preview", style = MaterialTheme.typography.titleSmall, color = ChalkWhite, fontWeight = FontWeight.SemiBold)
                val isBuildingProxy = state.proxyGeneratingPaths.isNotEmpty()
                val usingActiveProxy = state.timeline.useProxiesForPreview &&
                    (activeClip?.proxyFilePath != null || state.timeline.overlayVideoClipsAt(state.playheadMs).any { it.clip.proxyFilePath != null })
                if (isBuildingProxy || usingActiveProxy) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (usingActiveProxy) ElectricLime.copy(alpha = 0.16f) else ActiveRail)
                            .border(1.dp, if (usingActiveProxy) ElectricLime.copy(alpha = 0.55f) else BorderHairline, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = if (isBuildingProxy) "Building 720p Proxy…" else "4K → 720p Proxy",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = if (usingActiveProxy) ElectricLime else SilverMuted,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text(
                text = "$width × $height · ${state.exportFps} fps",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = SilverMuted
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(5.dp))
                    .clickable {
                        val all = SharedAspectRatio.entries
                        controller.setAspectRatio(all[(ar.ordinal + 1) % all.size])
                    }
                    .padding(horizontal = 7.dp, vertical = 2.dp)
                    .testTag("desktop_aspect_button")
            ) {
                Text(ar.label, style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.SemiBold)
            }
        }

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        // Matte Preview Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF09090B))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(ar.ratio, matchHeightConstraintsFirst = true)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black)
                    .border(1.dp, BorderHairline, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                val canvasW = maxWidth
                val canvasH = maxHeight
                val frame = state.previewFrame
                val activeBaseRange = state.timeline.videoClipAt(state.playheadMs)
                val activeOverlays = state.timeline.overlayVideoClipsAt(state.playheadMs)

                if (frame != null) {
                    val baseEval = if (activeBaseRange != null) {
                        val localMs = (state.playheadMs - activeBaseRange.startMs).coerceAtLeast(0L)
                        SharedKeyframeEvaluator.evaluate(activeBaseRange.clip, localMs)
                    } else {
                        com.lumacut.shared.SharedEvaluatedTransform()
                    }
                    Image(
                        bitmap = frame,
                        contentDescription = "Video preview frame",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = baseEval.scale.coerceIn(0.15f, 3.0f)
                                scaleY = baseEval.scale.coerceIn(0.15f, 3.0f)
                                rotationZ = baseEval.rotationDeg
                                alpha = baseEval.opacity.coerceIn(0f, 1f)
                                translationX = size.width * (baseEval.offsetXNorm - 0.5f)
                                translationY = size.height * (baseEval.offsetYNorm - 0.5f)
                            }
                    )
                } else if (state.timeline.videoClips.isEmpty()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable { onPickVideoFiles() }.padding(18.dp)
                    ) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = SlateDim, modifier = Modifier.size(36.dp))
                        Text(
                            text = if (state.timeline.mediaBin.isEmpty()) "Import media to start editing" else "Place media from your Media Bin",
                            style = MaterialTheme.typography.titleSmall,
                            color = ChalkWhite
                        )
                        Text(
                            text = if (state.timeline.mediaBin.isEmpty()) "Click Import Media in the left panel" else "Click +V1 or +V2 on any Media Bin item on the left",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                } else if (activeOverlays.isEmpty()) {
                    Text(
                        text = activeClip?.displayName ?: "End of timeline",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                }

                // Live Video-on-Video (V2, V3…) PiP / Overlay Compositing — Centered at (50%, 50%) with Keyframe Animation
                activeOverlays.forEach { placed ->
                    val ovClip = placed.clip
                    val ovFrame = state.overlayPreviewFrames[ovClip.id]
                    if (ovFrame != null) {
                        val localMs = (state.playheadMs - placed.startMs).coerceAtLeast(0L)
                        val eval = SharedKeyframeEvaluator.evaluate(ovClip, localMs)
                        val safeScale = eval.scale.coerceIn(0.15f, 2.5f)
                        val ow = canvasW * safeScale
                        val oh = canvasH * safeScale
                        // BoxWithConstraints uses Alignment.Center, so (0.5, 0.5) MUST yield (0.dp, 0.dp) = DEAD CENTER!
                        val dx = canvasW * (eval.offsetXNorm - 0.5f)
                        val dy = canvasH * (eval.offsetYNorm - 0.5f)
                        val isSelectedOv = state.selectedVideoClip?.id == ovClip.id
                        Image(
                            bitmap = ovFrame,
                            contentDescription = "Overlay layer ${ovClip.displayName}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(ow, oh)
                                .offset(x = dx, y = dy)
                                .graphicsLayer {
                                    rotationZ = eval.rotationDeg
                                    alpha = eval.opacity.coerceIn(0f, 1f)
                                }
                                .then(
                                    if (isSelectedOv) Modifier.border(1.5.dp, ElectricLime, RoundedCornerShape(4.dp))
                                    else Modifier
                                )
                                .clickable { controller.selectVideoClip(ovClip.id) }
                        )
                    }
                }

                // Live Vector Shape Overlays Preview
                state.timeline.activeShapeOverlaysAt(state.playheadMs).forEach { shape ->
                    val fillColor = parseDesktopHex(shape.fillStartHex, ElectricLime).copy(alpha = shape.opacity)
                    val strokeColor = parseDesktopHex(shape.strokeColorHex, ChalkWhite)
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(
                                when (shape.kind) {
                                    com.lumacut.shared.SharedShapeKind.CIRCLE -> CircleShape
                                    com.lumacut.shared.SharedShapeKind.PILL_BADGE -> RoundedCornerShape(999.dp)
                                    else -> RoundedCornerShape(10.dp)
                                }
                            )
                            .background(fillColor)
                            .border(2.dp, strokeColor, RoundedCornerShape(10.dp))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        if (shape.label.isNotBlank()) {
                            Text(shape.label, color = ChalkWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }

                // Live Text Overlay Preview
                activeTexts.forEach { overlay ->
                    val align = when (overlay.position) {
                        SharedTextPosition.TOP -> Alignment.TopCenter
                        SharedTextPosition.CENTER -> Alignment.Center
                        SharedTextPosition.LOWER_THIRD -> Alignment.BottomCenter
                    }
                    val color = parseDesktopHex(overlay.colorHex, ChalkWhite)
                    val plate = parseDesktopHex(overlay.plateColorHex, Color.Black)
                    Box(
                        modifier = Modifier
                            .align(align)
                            .padding(16.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(plate.copy(alpha = 0.62f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = overlay.text,
                            color = color,
                            fontSize = (overlay.fontSizeSp * 0.65f).coerceIn(12f, 30f).sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Live Brand Watermark (Custom Text for Insta/YouTube/Channel/Page + Logo)
                val wm = state.timeline.brandWatermark
                if (wm.enabled && (wm.formattedBadgeText.isNotBlank() || !wm.logoFilePath.isNullOrBlank())) {
                    val wmAlign = when (wm.position) {
                        com.lumacut.shared.SharedWatermarkPosition.TOP_LEFT -> Alignment.TopStart
                        com.lumacut.shared.SharedWatermarkPosition.TOP_RIGHT -> Alignment.TopEnd
                        com.lumacut.shared.SharedWatermarkPosition.BOTTOM_LEFT -> Alignment.BottomStart
                        com.lumacut.shared.SharedWatermarkPosition.BOTTOM_RIGHT -> Alignment.BottomEnd
                        com.lumacut.shared.SharedWatermarkPosition.CENTER,
                        com.lumacut.shared.SharedWatermarkPosition.TILED -> Alignment.Center
                    }
                    val accent = parseDesktopHex(wm.accentHex, ElectricLime)
                    val logoBitmap: ImageBitmap? = remember(wm.logoFilePath) {
                        wm.logoFilePath?.takeIf { it.isNotBlank() }?.let { path ->
                            runCatching { SkiaBitmapUtil.decodeBitmap(File(path).readBytes()) }.getOrNull()
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(wmAlign)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (wm.showPillBackground) Color.Black.copy(alpha = (wm.opacity * 0.62f).coerceIn(0.15f, 0.85f)) else Color.Transparent)
                            .border(
                                width = if (wm.showPillBackground) 1.dp else 0.dp,
                                color = if (wm.showPillBackground) accent.copy(alpha = wm.opacity * 0.8f) else Color.Transparent,
                                shape = RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (wm.showLogo && logoBitmap != null) {
                            Image(
                                bitmap = logoBitmap,
                                contentDescription = "Brand Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size((20f * wm.scale).coerceIn(14f, 40f).dp).clip(CircleShape)
                            )
                        }
                        if (wm.formattedBadgeText.isNotBlank()) {
                            Text(
                                text = wm.formattedBadgeText,
                                color = ChalkWhite.copy(alpha = wm.opacity.coerceIn(0.2f, 1f)),
                                fontSize = (12f * wm.scale).coerceIn(10f, 24f).sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Software Preview Fallback Indicator
                if (state.softwareFallbackActive && state.timeline.videoClips.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("CPU Safe Preview", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = ElectricLime)
                    }
                }
            }
        }

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        // Sleek Bottom Transport Bar (Timecode Pill | Centered |< < ▶(Lime) > >| | Full/Half Quality)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .background(StudioSlate)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left Timecode Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatFrameAccurateTimecode(state.playheadMs, fps = state.exportFps),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = ElectricLime,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = " / ${formatFrameAccurateTimecode(state.timeline.totalDurationMs, fps = state.exportFps)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SilverMuted
                )
            }

            // Center Transport Controls with Electric Lime Play Circle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { controller.scrubTo(0L, allowSnap = false) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.SkipPrevious, contentDescription = "Start", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { controller.stepFrame(-33L) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.FastRewind, contentDescription = "Step Back", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ElectricLime)
                        .clickable { controller.togglePlayPause() }
                        .testTag("desktop_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = OnLime,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = { controller.stepFrame(33L) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.FastForward, contentDescription = "Step Forward", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { controller.scrubTo(state.timeline.totalDurationMs, allowSnap = false) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.SkipNext, contentDescription = "End", tint = SilverMuted, modifier = Modifier.size(16.dp))
                }
            }

            // Right Preview Performance Mode Toggle (720p Balanced / 540p Eco / 480p Light)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                    .clickable { controller.cyclePreviewPerformanceMode() }
                    .padding(horizontal = 9.dp, vertical = 4.dp)
                    .testTag("desktop_preview_mode_toggle")
            ) {
                Text(
                    text = state.previewPerformanceMode.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLime
                )
            }
        }
    }
}

@Composable
private fun DesktopDetailsOrInspectorCard(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickAudioFiles: () -> Unit,
    onPickLogoFile: () -> Unit,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var forceInspectorMode by remember { mutableStateOf(true) }
    val showDetailsSummary = state.selection == DesktopSelection.None &&
        !forceInspectorMode &&
        state.activeInspector != DesktopInspectorTab.AI &&
        state.activeInspector != DesktopInspectorTab.BRAND &&
        state.activeInspector != DesktopInspectorTab.PRO_FX &&
        state.activeInspector != DesktopInspectorTab.MCP &&
        state.activeInspector != DesktopInspectorTab.EXPORT &&
        state.activeInspector != DesktopInspectorTab.MARKERS &&
        state.activeInspector != DesktopInspectorTab.HISTORY

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .testTag("desktop_inspector_card")
    ) {
        if (showDetailsSummary) {
            val ar = state.timeline.aspectRatio
            val h = state.exportResolutionHeight
            val w = (((h * ar.widthRatio.toDouble()) / ar.heightRatio.toDouble()).toInt() / 2) * 2
            Column(
                modifier = Modifier.fillMaxSize().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("DETAILS", style = MaterialTheme.typography.labelLarge, color = SilverMuted, letterSpacing = 1.sp)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ActiveRail)
                            .clickable { forceInspectorMode = true }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Inspector", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                    }
                }
                HorizontalDivider(color = BorderHairline)

                DetailKvRow("Project", state.timeline.projectTitle)
                DetailKvRow("Canvas", "$w × $h (${ar.label})")
                DetailKvRow("Frame Rate", "${state.exportFps} fps")
                DetailKvRow("Duration", formatSharedTimecode(state.timeline.totalDurationMs))
                DetailKvRow("Video Clips", "${state.timeline.videoClips.size}")
                DetailKvRow("Audio Tracks", "${state.timeline.audioClips.size}")
                DetailKvRow("Titles", "${state.timeline.textOverlays.size}")
                DetailKvRow("Markers", "${state.timeline.chapterMarkers.size}")
                DetailKvRow("Video Audio", if (state.timeline.muteAllImportedVideos) "All Muted" else "Active")

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = { forceInspectorMode = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ActiveRail, contentColor = ChalkWhite),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Modify Project & Inspector", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Inspector", style = MaterialTheme.typography.titleSmall, color = ChalkWhite, fontWeight = FontWeight.SemiBold)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ActiveRail)
                            .clickable {
                                forceInspectorMode = false
                                controller.clearSelection()
                                controller.selectInspector(DesktopInspectorTab.AUDIO)
                            }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text("Details", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                }
                HorizontalDivider(color = BorderHairline)
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    DesktopDockedInspector(
                        state = state,
                        controller = controller,
                        onImportAudio = onPickAudioFiles,
                        onPickLogoFile = onPickLogoFile,
                        onPickExportDestination = onPickExportDestination,
                        onRevealInExplorer = onRevealInExplorer,
                        onCopyToClipboard = onCopyToClipboard,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailKvRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = ChalkWhite,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TopMenuButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    }
}

@Composable
private fun MenuActionItem(label: String, shortcut: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Row(
                modifier = Modifier.width(220.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, style = MaterialTheme.typography.bodySmall, color = ChalkWhite)
                if (shortcut.isNotBlank()) {
                    Text(
                        text = shortcut,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = SilverMuted
                    )
                }
            }
        },
        onClick = onClick
    )
}

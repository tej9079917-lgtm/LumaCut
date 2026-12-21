package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FxType
import com.example.model.MainMediaType
import com.example.model.OverlayType
import com.example.model.formatTimecode
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackAudioRose
import com.example.ui.theme.TrackFxViolet
import com.example.ui.theme.TrackOverlayEmerald
import com.example.ui.theme.TrackVideoBlue
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.SelectedItem

enum class ToolDockCategory(val label: String) {
    MEDIA("Media"),
    EDIT("Edit"),
    AUDIO("Audio"),
    COLOR_FX("Color & FX"),
    TEXT_AI("Text & AI"),
    STUDIO("Studio")
}

/**
 * Decluttered Studio Top Bar for compact / portrait editing.
 * Keeps primary actions spacious and groups secondary tools into a labeled Studio Menu.
 */
@Composable
fun CompactStudioTopBar(
    title: String,
    aspectRatioLabel: String,
    canUndo: Boolean,
    canRedo: Boolean,
    undoLabel: String?,
    redoLabel: String?,
    historyCount: Int,
    isImporting: Boolean,
    activeQueueCount: Int,
    workspaceLayoutLabel: String,
    isMcpRunning: Boolean,
    installedAddOnCount: Int,
    onBack: () -> Unit,
    onEditTitle: () -> Unit,
    onToggleAspect: () -> Unit,
    onSwitchToLandscape: () -> Unit,
    onCycleWorkspaceLayout: () -> Unit,
    onOpenProCamera: () -> Unit,
    onOpenRenderQueue: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenAutomationConsole: () -> Unit,
    onOpenAddOnStore: () -> Unit,
    onOpenStudioHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onSavePortableProject: () -> Unit = {},
    onOpenPortableProject: () -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenHistory: () -> Unit,
    onExport: () -> Unit
) {
    var showOverflowMenu by remember { mutableStateOf(false) }

    Surface(color = ObsidianBg) {
        Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("editor_back_button")
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Close editor and return to projects",
                        tint = ChalkWhite
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onEditTitle() }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ChalkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isImporting) {
                            CircularProgressIndicator(
                                color = CinemaAmber,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ActiveRail)
                                .border(0.75.dp, BorderHairline, RoundedCornerShape(999.dp))
                                .clickable { onToggleAspect() }
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                                .testTag("aspect_ratio_pill")
                        ) {
                            Text(
                                text = aspectRatioLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ActiveRail)
                                .clickable { onExport() }
                                .padding(horizontal = 7.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "1080P ▾",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onUndo,
                    enabled = canUndo,
                    modifier = Modifier.testTag("undo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Undo,
                        contentDescription = undoLabel?.let { "Undo $it" } ?: "Undo",
                        tint = if (canUndo) ChalkWhite else SlateDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onRedo,
                    enabled = canRedo,
                    modifier = Modifier.testTag("redo_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Redo,
                        contentDescription = redoLabel?.let { "Redo $it" } ?: "Redo",
                        tint = if (canRedo) ChalkWhite else SlateDim,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier.testTag("studio_more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Studio tools and workspace menu",
                            tint = ChalkWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    StudioOverflowDropdown(
                        expanded = showOverflowMenu,
                        onDismiss = { showOverflowMenu = false },
                        isWideStudio = false,
                        workspaceLayoutLabel = workspaceLayoutLabel,
                        activeQueueCount = activeQueueCount,
                        installedAddOnCount = installedAddOnCount,
                        isMcpRunning = isMcpRunning,
                        historyCount = historyCount,
                        onOpenHistory = onOpenHistory,
                        onSwitchOrientation = onSwitchToLandscape,
                        onCycleWorkspaceLayout = onCycleWorkspaceLayout,
                        onOpenProCamera = onOpenProCamera,
                        onOpenRenderQueue = onOpenRenderQueue,
                        onOpenYouTube = onOpenYouTube,
                        onOpenAddOnStore = onOpenAddOnStore,
                        onOpenAutomationConsole = onOpenAutomationConsole,
                        onOpenStudioHelp = onOpenStudioHelp,
                        onOpenSettings = onOpenSettings,
                        onSavePortableProject = onSavePortableProject,
                        onOpenPortableProject = onOpenPortableProject
                    )
                }

                Spacer(modifier = Modifier.width(2.dp))

                Button(
                    onClick = onExport,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaAmber,
                        contentColor = OnAmber
                    ),
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 38.dp).testTag("export_button")
                ) {
                    Text("Export", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f), thickness = 0.5.dp)
        }
    }
}

/**
 * Tactile draggable split bar between Preview and Multilayer Timeline so users
 * can resize workspace proportions or flip presets with one tap.
 */
@Composable
fun WorkspaceSplitDivider(
    currentPresetLabel: String,
    onDragDeltaRatio: (Float) -> Unit,
    onCyclePreset: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .background(StudioSlate)
            .border(0.5.dp, BorderHairline)
            .pointerInput(Unit) {
                detectVerticalDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDeltaRatio(dragAmount / 900f)
                }
            }
            .padding(horizontal = 10.dp)
            .testTag("workspace_split_divider"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "DRAG TO RESIZE",
            style = MaterialTheme.typography.labelSmall,
            color = SlateDim
        )
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(SilverMuted.copy(alpha = 0.6f))
        )
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ActiveRail)
                .clickable { onCyclePreset() }
                .padding(horizontal = 7.dp, vertical = 1.dp)
                .testTag("workspace_layout_topbar_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.Default.DashboardCustomize,
                contentDescription = "Cycle workspace layout",
                tint = CinemaAmber,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = currentPresetLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ChalkWhite
            )
        }
    }
}

/**
 * Adaptive 3-Zone Wide / Landscape / Tablet NLE Studio Workspace:
 * - Top Studio Header (Clean, uncluttered + Undo/Redo/History + Overflow Menu + Export)
 * - Middle 3-Pane Row:
 *     1. Left Compact Tool Rail (Media, Layer, Audio, Mix, Filters, Split, Delete)
 *     2. Center Preview Stage + Integrated Transport & Mute-All Bar
 *     3. Right Collapsible Docked Side Inspector (Active Inspector OR Quick Studio Deck)
 * - Interactive Resizable Split Handle
 * - Full-Width Bottom Multilayer Timeline
 */
@Composable
fun AdaptiveWideNleStudio(
    state: EditorUiState,
    isTimelineExpanded: Boolean,
    activeQueueCount: Int,
    installedAddOnCount: Int,
    isMcpRunning: Boolean,
    onToggleTimelineExpanded: () -> Unit,
    onSwitchToPortrait: () -> Unit,
    onNavigateBack: () -> Unit,
    onEditTitle: () -> Unit,
    onToggleAspect: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenHistory: () -> Unit,
    onSplit: () -> Unit,
    onSplitAllTracks: () -> Unit = {},
    onDeleteSelected: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onToggleMuteAllVideos: () -> Unit,
    onToggleMagneticSnap: () -> Unit = {},
    onToggleRippleSync: () -> Unit = {},
    onToggleScopes: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onZoomNormalizedSlider: (Float) -> Unit = {},
    onFitTimelineToView: () -> Unit = {},
    onSavePortableProject: () -> Unit = {},
    onOpenPortableProject: () -> Unit = {},
    onOpenExport: () -> Unit,
    onPickMainMedia: () -> Unit,
    onPickOverlayImage: () -> Unit,
    onPickOverlayVideo: () -> Unit,
    onAddTextOverlay: () -> Unit,
    onAddFx: (FxType) -> Unit,
    onOpenCutout: () -> Unit,
    onOpenCaptions: () -> Unit,
    onPickAudio: () -> Unit,
    onToggleVoiceover: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenVisualFilterGallery: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenThumbnailDesigner: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenBrandKit: () -> Unit,
    onOpenRenderQueue: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenAddOnStore: () -> Unit,
    onOpenAutomationConsole: () -> Unit,
    onOpenStudioHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onSelectInspectorTab: (InspectorTab) -> Unit,
    onCloseInspector: () -> Unit,
    previewContent: @Composable (Modifier) -> Unit,
    dockedInspectorContent: @Composable () -> Unit,
    timelineContent: @Composable (Modifier) -> Unit
) {
    var showLayerMenu by remember { mutableStateOf(false) }
    var showStudioMenu by remember { mutableStateOf(false) }
    var isSideInspectorVisible by remember { mutableStateOf(true) }
    var upperWeight by remember { mutableFloatStateOf(0.58f) }

    val effectiveUpperWeight = if (isTimelineExpanded) 0.34f else upperWeight.coerceIn(0.36f, 0.72f)
    val effectiveTimelineWeight = (1f - effectiveUpperWeight).coerceIn(0.28f, 0.66f)
    val inspectorShown = isSideInspectorVisible || state.activeInspector != InspectorTab.NONE

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("adaptive_wide_nle_studio")
    ) {
        // 1. Clean Top Studio Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .background(StudioSlate)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(
                onClick = onNavigateBack,
                modifier = Modifier.size(44.dp).testTag("km_back_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to projects", tint = ChalkWhite)
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onEditTitle() }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = state.projectTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ActiveRail)
                        .border(0.75.dp, BorderHairline, RoundedCornerShape(6.dp))
                        .clickable { onToggleAspect() }
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = state.aspectRatio.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaAmber
                    )
                }
                if (state.isImporting) {
                    CircularProgressIndicator(
                        color = CinemaAmber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            IconButton(
                onClick = onUndo,
                enabled = state.canUndo,
                modifier = Modifier.size(40.dp).testTag("km_undo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (state.canUndo) ChalkWhite else SlateDim,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = state.canRedo,
                modifier = Modifier.size(40.dp).testTag("km_redo_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (state.canRedo) ChalkWhite else SlateDim,
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = onOpenHistory,
                modifier = Modifier.size(40.dp).testTag("km_history_btn")
            ) {
                Icon(
                    Icons.Default.History,
                    contentDescription = "Edit History",
                    tint = if (state.history.totalCount > 0) CinemaAmber else SilverMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(
                onClick = onSwitchToPortrait,
                modifier = Modifier.size(40.dp).testTag("km_switch_portrait_btn")
            ) {
                Icon(
                    Icons.Default.ScreenRotation,
                    contentDescription = "Switch to Vertical Mode",
                    tint = SilverMuted,
                    modifier = Modifier.size(19.dp)
                )
            }

            // Toggle Right Side Inspector Dock
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (inspectorShown) AmberContainer else ActiveRail)
                    .border(
                        1.dp,
                        if (inspectorShown) CinemaAmber else BorderHairline,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable {
                        if (inspectorShown) {
                            onCloseInspector()
                            isSideInspectorVisible = false
                        } else {
                            isSideInspectorVisible = true
                        }
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("toggle_side_inspector_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (inspectorShown) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                    contentDescription = if (inspectorShown) "Collapse Side Inspector" else "Open Side Inspector",
                    tint = if (inspectorShown) CinemaAmber else SilverMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Inspector",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (inspectorShown) CinemaAmber else ChalkWhite
                )
            }

            Box {
                IconButton(
                    onClick = { showStudioMenu = true },
                    modifier = Modifier.size(40.dp).testTag("wide_studio_more_menu")
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Studio Menu", tint = ChalkWhite)
                }
                StudioOverflowDropdown(
                    expanded = showStudioMenu,
                    onDismiss = { showStudioMenu = false },
                    isWideStudio = true,
                    workspaceLayoutLabel = "Wide Studio",
                    activeQueueCount = activeQueueCount,
                    installedAddOnCount = installedAddOnCount,
                    isMcpRunning = isMcpRunning,
                    onSwitchOrientation = onSwitchToPortrait,
                    onCycleWorkspaceLayout = onToggleTimelineExpanded,
                    onOpenProCamera = onOpenCamera,
                    onOpenRenderQueue = onOpenRenderQueue,
                    onOpenYouTube = onOpenYouTube,
                    onOpenAddOnStore = onOpenAddOnStore,
                    onOpenAutomationConsole = onOpenAutomationConsole,
                    onOpenStudioHelp = onOpenStudioHelp,
                    onOpenSettings = onOpenSettings,
                    onSavePortableProject = onSavePortableProject,
                    onOpenPortableProject = onOpenPortableProject
                )
            }

            Button(
                onClick = onOpenExport,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp).testTag("km_export_btn")
            ) {
                Icon(Icons.Default.Publish, contentDescription = "Export Video", modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Export", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = BorderHairline, thickness = 0.75.dp)

        // 2. Upper 3-Zone Studio Row: Left Rail | Center Preview & Transport | Right Docked Side Inspector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(effectiveUpperWeight)
        ) {
            // Left Studio Tool Rail
            Column(
                modifier = Modifier
                    .width(66.dp)
                    .fillMaxHeight()
                    .background(StudioSlate)
                    .border(0.5.dp, BorderHairline)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                WideRailAction(
                    icon = Icons.Default.VideoLibrary,
                    label = "+Media",
                    tint = TrackVideoBlue,
                    onClick = onPickMainMedia,
                    testTag = "km_wheel_media"
                )
                Box {
                    WideRailAction(
                        icon = Icons.Default.Layers,
                        label = "Layer",
                        tint = TrackOverlayEmerald,
                        onClick = { showLayerMenu = true },
                        testTag = "km_wheel_layer"
                    )
                    DropdownMenu(
                        expanded = showLayerMenu,
                        onDismissRequest = { showLayerMenu = false },
                        modifier = Modifier.background(StudioSlate)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Image Overlay", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.AddPhotoAlternate, null, tint = CinemaAmber) },
                            onClick = { showLayerMenu = false; onPickOverlayImage() }
                        )
                        DropdownMenuItem(
                            text = { Text("Video Overlay (PIP)", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.VideoLibrary, null, tint = CinemaAmber) },
                            onClick = { showLayerMenu = false; onPickOverlayVideo() }
                        )
                        DropdownMenuItem(
                            text = { Text("Text & Title", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.TextFields, null, tint = CinemaAmber) },
                            onClick = { showLayerMenu = false; onAddTextOverlay() }
                        )
                        DropdownMenuItem(
                            text = { Text("FX • Magnifier Lens", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = TrackFxViolet) },
                            onClick = { showLayerMenu = false; onAddFx(FxType.MAGNIFIER) }
                        )
                        DropdownMenuItem(
                            text = { Text("FX • Mosaic Pixelate", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.GridOn, null, tint = TrackFxViolet) },
                            onClick = { showLayerMenu = false; onAddFx(FxType.MOSAIC) }
                        )
                        DropdownMenuItem(
                            text = { Text("FX • Gaussian Blur", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.BlurOn, null, tint = TrackFxViolet) },
                            onClick = { showLayerMenu = false; onAddFx(FxType.BLUR) }
                        )
                        DropdownMenuItem(
                            text = { Text("AI Subject Cutout", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.AutoFixHigh, null, tint = CinemaAmber) },
                            onClick = { showLayerMenu = false; isSideInspectorVisible = true; onOpenCutout() }
                        )
                        DropdownMenuItem(
                            text = { Text("Auto Captions", color = ChalkWhite) },
                            leadingIcon = { Icon(Icons.Default.Subtitles, null, tint = CinemaAmber) },
                            onClick = { showLayerMenu = false; isSideInspectorVisible = true; onOpenCaptions() }
                        )
                    }
                }
                WideRailAction(
                    icon = Icons.Default.LibraryMusic,
                    label = "+Audio",
                    tint = TrackAudioRose,
                    onClick = onPickAudio,
                    testTag = "km_wheel_audio"
                )
                WideRailAction(
                    icon = Icons.Default.GraphicEq,
                    label = "Mixer",
                    tint = TrackAudioRose,
                    isActive = state.activeInspector == InspectorTab.AUDIO,
                    onClick = { isSideInspectorVisible = true; onSelectInspectorTab(InspectorTab.AUDIO) },
                    testTag = "wide_rail_mixer"
                )
                WideRailAction(
                    icon = Icons.Default.Tune,
                    label = "Color",
                    tint = CinemaAmber,
                    isActive = state.activeInspector == InspectorTab.ADJUST || state.activeInspector == InspectorTab.FILTERS,
                    onClick = { isSideInspectorVisible = true; onSelectInspectorTab(InspectorTab.ADJUST) },
                    testTag = "wide_rail_color"
                )
                WideRailAction(
                    icon = Icons.Default.Animation,
                    label = "Motion",
                    tint = TrackOverlayEmerald,
                    isActive = state.activeInspector == InspectorTab.KEYFRAMES,
                    onClick = { isSideInspectorVisible = true; onSelectInspectorTab(InspectorTab.KEYFRAMES) },
                    testTag = "wide_rail_motion"
                )
                WideRailAction(
                    icon = Icons.Default.ContentCut,
                    label = "Split",
                    tint = CinemaAmber,
                    onClick = onSplit,
                    testTag = "km_split_btn"
                )
                if (state.selection != SelectedItem.None) {
                    WideRailAction(
                        icon = Icons.Default.DeleteOutline,
                        label = "Delete",
                        tint = ErrorCrimson,
                        onClick = onDeleteSelected,
                        testTag = "km_delete_btn"
                    )
                }
            }

            // Center Preview Monitor + Clean Integrated Transport Bar
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(ObsidianBg)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    previewContent(Modifier.fillMaxSize())
                }

                // Integrated Studio Transport Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(InspectorCharcoal)
                        .border(0.5.dp, BorderHairline)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Timecode
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatTimecode(state.playheadMs),
                            style = MaterialTheme.typography.labelMedium,
                            color = CinemaAmber,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = " / ${formatTimecode(state.timeline.totalDurationMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }

                    // Playback Controls
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(onClick = onStepBack, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.FastRewind, contentDescription = "Step back", tint = SilverMuted, modifier = Modifier.size(18.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(CinemaAmber)
                                .clickable { onTogglePlayPause() }
                                .testTag("km_play_pause_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = OnAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onStepForward, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.FastForward, contentDescription = "Step forward", tint = SilverMuted, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Audio Mute All + Scopes + Zoom
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val allMuted = state.timeline.muteAllImportedVideos
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (allMuted) ErrorCrimson.copy(alpha = 0.22f) else ActiveRail)
                                .border(
                                    1.dp,
                                    if (allMuted) ErrorCrimson else BorderHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onToggleMuteAllVideos() }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("wide_mute_all_videos_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (allMuted) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (allMuted) "Unmute all imported videos" else "Mute all imported videos",
                                tint = if (allMuted) ErrorCrimson else SilverMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (allMuted) "Clips Muted" else "Mute Clips",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (allMuted) ErrorCrimson else ChalkWhite
                            )
                        }

                        val snapOn = state.timeline.magneticSnapEnabled
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (snapOn) AmberContainer else ActiveRail)
                                .border(1.dp, if (snapOn) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                .clickable { onToggleMagneticSnap() }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                .testTag("wide_magnetic_snap_toggle")
                        ) {
                            Text(
                                text = if (snapOn) "Snap" else "Free",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (snapOn) CinemaAmber else SilverMuted
                            )
                        }

                        val syncOn = state.timeline.rippleSyncEnabled
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (syncOn) TrackOverlayEmerald.copy(alpha = 0.18f) else ActiveRail)
                                .border(1.dp, if (syncOn) TrackOverlayEmerald else BorderHairline, RoundedCornerShape(8.dp))
                                .clickable { onToggleRippleSync() }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                .testTag("wide_ripple_sync_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (syncOn) Icons.Default.Link else Icons.Default.LinkOff,
                                contentDescription = if (syncOn) "Disable multi-track ripple sync" else "Enable multi-track ripple sync",
                                tint = if (syncOn) TrackOverlayEmerald else SilverMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (syncOn) "Sync" else "Unlinked",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (syncOn) TrackOverlayEmerald else SilverMuted
                            )
                        }

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(AmberContainer)
                                .border(1.dp, CinemaAmber, RoundedCornerShape(8.dp))
                                .clickable { onSplitAllTracks() }
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                .testTag("wide_split_all_btn"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCut,
                                contentDescription = "Split all unlocked tracks at playhead",
                                tint = CinemaAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "All",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaAmber
                            )
                        }

                        IconButton(onClick = onToggleScopes, modifier = Modifier.size(32.dp)) {
                            Icon(
                                Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Toggle Scopes",
                                tint = if (state.showVideoScopes) CinemaAmber else SilverMuted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                        IconButton(onClick = { onZoomChange(state.zoomState.zoomOut().clampedScale) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline", tint = SilverMuted, modifier = Modifier.size(16.dp))
                        }
                        Slider(
                            value = state.zoomState.toNormalizedSlider(),
                            onValueChange = onZoomNormalizedSlider,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber),
                            modifier = Modifier.width(84.dp).testTag("wide_timeline_zoom_slider")
                        )
                        IconButton(onClick = { onZoomChange(state.zoomState.zoomIn().clampedScale) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline", tint = SilverMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onFitTimelineToView, modifier = Modifier.size(28.dp).testTag("wide_timeline_zoom_fit_btn")) {
                            Icon(Icons.Default.FitScreen, contentDescription = "Fit timeline to view", tint = CinemaAmber, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Right Collapsible Docked Side Inspector
            AnimatedVisibility(
                visible = inspectorShown,
                enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .width(296.dp)
                        .fillMaxHeight()
                        .background(InspectorCharcoal)
                        .border(0.5.dp, BorderHairline)
                        .testTag("wide_docked_inspector")
                ) {
                    // Inspector Header Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .background(StudioSlate)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.activeInspector == InspectorTab.NONE) "STUDIO DECK"
                            else inspectorDisplayName(state.activeInspector),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = CinemaAmber
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (state.activeInspector != InspectorTab.NONE) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ActiveRail)
                                        .clickable { onCloseInspector() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("km_back_to_wheel_btn")
                                ) {
                                    Text("Deck", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                                }
                            }
                            IconButton(
                                onClick = {
                                    onCloseInspector()
                                    isSideInspectorVisible = false
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Collapse side inspector",
                                    tint = SilverMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = BorderHairline, thickness = 0.5.dp)

                    AnimatedContent(
                        targetState = state.activeInspector != InspectorTab.NONE,
                        label = "wide_inspector_host",
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { showingInspector ->
                        if (showingInspector) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                dockedInspectorContent()
                            }
                        } else {
                            WideQuickStudioDeck(
                                state = state,
                                onToggleMuteAllVideos = onToggleMuteAllVideos,
                                onSelectInspector = onSelectInspectorTab,
                                onOpenVisualFilterGallery = onOpenVisualFilterGallery,
                                onOpenSmartTools = onOpenSmartTools,
                                onOpenThumbnailDesigner = onOpenThumbnailDesigner,
                                onOpenChapters = onOpenChapters,
                                onOpenBrandKit = onOpenBrandKit,
                                onToggleVoiceover = onToggleVoiceover,
                                onOpenCamera = onOpenCamera
                            )
                        }
                    }
                }
            }
        }

        // 3. Interactive Split Handle + Timeline Expand Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
                .background(StudioSlate)
                .border(0.5.dp, BorderHairline)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        upperWeight = (upperWeight + dragAmount / 750f).coerceIn(0.36f, 0.72f)
                    }
                }
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "TIMELINE  •  ${state.timeline.mainClips.size} video  •  ${state.timeline.audioClips.size} audio",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(SilverMuted.copy(alpha = 0.5f))
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(ActiveRail)
                    .clickable { onToggleTimelineExpanded() }
                    .padding(horizontal = 7.dp, vertical = 1.dp)
                    .testTag("km_expand_timeline_btn"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (isTimelineExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    contentDescription = if (isTimelineExpanded) "Restore preview size" else "Expand timeline",
                    tint = CinemaAmber,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isTimelineExpanded) "Restore" else "Expand",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite
                )
            }
        }

        // 4. Full-Width Multilayer Timeline
        timelineContent(
            Modifier
                .fillMaxWidth()
                .weight(effectiveTimelineWeight)
        )
    }
}

@Composable
private fun WideQuickStudioDeck(
    state: EditorUiState,
    onToggleMuteAllVideos: () -> Unit,
    onSelectInspector: (InspectorTab) -> Unit,
    onOpenVisualFilterGallery: () -> Unit,
    onOpenSmartTools: () -> Unit,
    onOpenThumbnailDesigner: () -> Unit,
    onOpenChapters: () -> Unit,
    onOpenBrandKit: () -> Unit,
    onToggleVoiceover: () -> Unit,
    onOpenCamera: () -> Unit
) {
    val importedVideos = state.timeline.mainClips.count { it.mediaType == MainMediaType.VIDEO } +
        state.timeline.overlays.count { it.type == OverlayType.VIDEO }
    val allMuted = state.timeline.muteAllImportedVideos

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Master Video Audio Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(if (allMuted) ErrorCrimson.copy(alpha = 0.16f) else ActiveRail)
                .border(1.dp, if (allMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(10.dp))
                .clickable { onToggleMuteAllVideos() }
                .padding(10.dp)
                .testTag("deck_mute_all_card"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (allMuted) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Mute all imported video clips",
                    tint = if (allMuted) ErrorCrimson else CinemaAmber,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = if (allMuted) "All Video Clips Muted" else "Mute All Video Clips",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ChalkWhite
                    )
                    Text(
                        text = "$importedVideos video • ${state.timeline.audioClips.size} music kept active",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }
            Text(
                text = if (allMuted) "ON" else "OFF",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (allMuted) ErrorCrimson else SilverMuted
            )
        }

        Text(
            text = "INSPECTORS",
            style = MaterialTheme.typography.labelSmall,
            color = SilverMuted,
            modifier = Modifier.padding(top = 2.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Audio Mix", Icons.Default.GraphicEq, TrackAudioRose, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.AUDIO)
            }
            DeckTile("Filter Lab", Icons.Default.PhotoLibrary, TrackOverlayEmerald, Modifier.weight(1f)) {
                onOpenVisualFilterGallery()
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Color", Icons.Default.Tune, CinemaAmber, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.ADJUST)
            }
            DeckTile("Speed", Icons.Default.Speed, TrackAudioRose, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.SPEED)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Crop/Zoom", Icons.Default.Transform, CinemaAmber, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.TRANSFORM_CROP)
            }
            DeckTile("Keyframes", Icons.Default.Animation, TrackOverlayEmerald, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.KEYFRAMES)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Captions", Icons.Default.Subtitles, CinemaAmber, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.CAPTIONS)
            }
            DeckTile("FX Studio", Icons.Default.BlurOn, TrackFxViolet, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.VISUAL_FX)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Mask", Icons.Default.Crop, TrackVideoBlue, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.MASK)
            }
            DeckTile("Doodle", Icons.Default.Brush, TrackAudioRose, Modifier.weight(1f)) {
                onSelectInspector(InspectorTab.DOODLE)
            }
        }

        Text(
            text = "CREATOR TOOLS",
            style = MaterialTheme.typography.labelSmall,
            color = SilverMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Smart AI", Icons.Default.AutoAwesome, CinemaAmber, Modifier.weight(1f), onOpenSmartTools)
            DeckTile(
                if (state.isRecordingVoiceover) "Stop Rec" else "Voiceover",
                Icons.Default.Mic,
                if (state.isRecordingVoiceover) ErrorCrimson else TrackAudioRose,
                Modifier.weight(1f),
                onToggleVoiceover
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Cover Art", Icons.Default.Wallpaper, CinemaAmber, Modifier.weight(1f), onOpenThumbnailDesigner)
            DeckTile("Chapters", Icons.Default.Bookmark, TrackVideoBlue, Modifier.weight(1f), onOpenChapters)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            DeckTile("Brand Kit", Icons.Default.Verified, TrackOverlayEmerald, Modifier.weight(1f), onOpenBrandKit)
            DeckTile("Pro Cam", Icons.Default.VideoCameraBack, CinemaAmber, Modifier.weight(1f), onOpenCamera)
        }
    }
}

@Composable
private fun DeckTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(ActiveRail)
            .border(0.75.dp, BorderHairline, RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WideRailAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    isActive: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isActive) AmberContainer else Color.Transparent)
            .border(
                width = if (isActive) 1.dp else 0.dp,
                color = if (isActive) CinemaAmber else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (isActive) CinemaAmber else tint, modifier = Modifier.size(19.dp))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) CinemaAmber else ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun StudioOverflowDropdown(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isWideStudio: Boolean,
    workspaceLayoutLabel: String,
    activeQueueCount: Int,
    installedAddOnCount: Int,
    isMcpRunning: Boolean,
    historyCount: Int = 0,
    onOpenHistory: (() -> Unit)? = null,
    onSwitchOrientation: () -> Unit,
    onCycleWorkspaceLayout: () -> Unit,
    onOpenProCamera: () -> Unit,
    onOpenRenderQueue: () -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenAddOnStore: () -> Unit,
    onOpenAutomationConsole: () -> Unit,
    onOpenStudioHelp: () -> Unit,
    onOpenSettings: () -> Unit,
    onSavePortableProject: () -> Unit = {},
    onOpenPortableProject: () -> Unit = {}
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.background(StudioSlate)
    ) {
        if (onOpenHistory != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (historyCount > 0) "Edit History ($historyCount)" else "Edit History",
                        color = ChalkWhite
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.History,
                        null,
                        tint = if (historyCount > 0) CinemaAmber else SilverMuted
                    )
                },
                onClick = { onDismiss(); onOpenHistory() },
                modifier = Modifier.testTag("history_button")
            )
            HorizontalDivider(color = BorderHairline)
        }
        DropdownMenuItem(
            text = { Text("Save Project (.lumacut.json)", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.Save, null, tint = CinemaAmber) },
            onClick = { onDismiss(); onSavePortableProject() },
            modifier = Modifier.testTag("save_portable_project_menu_item")
        )
        DropdownMenuItem(
            text = { Text("Open Project (.lumacut.json)", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.FolderOpen, null, tint = TrackOverlayEmerald) },
            onClick = { onDismiss(); onOpenPortableProject() },
            modifier = Modifier.testTag("open_portable_project_menu_item")
        )
        HorizontalDivider(color = BorderHairline)
        DropdownMenuItem(
            text = {
                Text(
                    if (isWideStudio) "Switch to Vertical Mode" else "Switch to Wide Studio Mode",
                    color = ChalkWhite
                )
            },
            leadingIcon = { Icon(Icons.Default.ScreenRotation, null, tint = CinemaAmber) },
            onClick = { onDismiss(); onSwitchOrientation() },
            modifier = Modifier.testTag("btn_toggle_orientation")
        )
        DropdownMenuItem(
            text = { Text("Workspace Preset ($workspaceLayoutLabel)", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.DashboardCustomize, null, tint = SilverMuted) },
            onClick = { onDismiss(); onCycleWorkspaceLayout() }
        )
        HorizontalDivider(color = BorderHairline)
        DropdownMenuItem(
            text = { Text("Pro Cinema Camera", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.VideoCameraBack, null, tint = CinemaAmber) },
            onClick = { onDismiss(); onOpenProCamera() },
            modifier = Modifier.testTag("pro_camera_topbar_button")
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (activeQueueCount > 0) "Render Queue ($activeQueueCount active)" else "Render Queue",
                    color = ChalkWhite
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.QueuePlayNext,
                    null,
                    tint = if (activeQueueCount > 0) TrackOverlayEmerald else SilverMuted
                )
            },
            onClick = { onDismiss(); onOpenRenderQueue() },
            modifier = Modifier.testTag("render_queue_topbar_button")
        )
        DropdownMenuItem(
            text = { Text("YouTube Studio", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.PlayCircle, null, tint = ErrorCrimson) },
            onClick = { onDismiss(); onOpenYouTube() },
            modifier = Modifier.testTag("youtube_studio_topbar_button")
        )
        DropdownMenuItem(
            text = { Text("Add-On Packs ($installedAddOnCount)", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.Extension, null, tint = CinemaAmber) },
            onClick = { onDismiss(); onOpenAddOnStore() },
            modifier = Modifier.testTag("addons_topbar_button")
        )
        DropdownMenuItem(
            text = {
                Text(
                    if (isMcpRunning) "MCP Console (Live)" else "MCP Automation Console",
                    color = ChalkWhite
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Terminal,
                    null,
                    tint = if (isMcpRunning) TrackOverlayEmerald else SilverMuted
                )
            },
            onClick = { onDismiss(); onOpenAutomationConsole() },
            modifier = Modifier.testTag("mcp_console_topbar_button")
        )
        HorizontalDivider(color = BorderHairline)
        DropdownMenuItem(
            text = { Text("Feature Guide & Help", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, null, tint = TrackOverlayEmerald) },
            onClick = { onDismiss(); onOpenStudioHelp() },
            modifier = Modifier.testTag("studio_help_topbar_button")
        )
        DropdownMenuItem(
            text = { Text("Studio Settings", color = ChalkWhite) },
            leadingIcon = { Icon(Icons.Default.Settings, null, tint = SilverMuted) },
            onClick = { onDismiss(); onOpenSettings() },
            modifier = Modifier.testTag("editor_settings_topbar_button")
        )
    }
}

private fun inspectorDisplayName(tab: InspectorTab): String = when (tab) {
    InspectorTab.NONE -> "STUDIO DECK"
    InspectorTab.FILTERS -> "FILTERS"
    InspectorTab.ADJUST -> "COLOR ADJUST"
    InspectorTab.TRANSITION -> "TRANSITIONS"
    InspectorTab.KEYFRAMES -> "KEYFRAME MOTION"
    InspectorTab.SPEED -> "SPEED & RAMP"
    InspectorTab.AUDIO -> "AUDIO MIXER"
    InspectorTab.MASK -> "MASK & TRANSFORM"
    InspectorTab.VISUAL_FX -> "VISUAL FX"
    InspectorTab.TRANSFORM_CROP -> "CROP & ZOOM"
    InspectorTab.CUTOUT -> "AI CUTOUT"
    InspectorTab.CAPTIONS -> "CAPTIONS"
    InspectorTab.TEMPLATES -> "TEMPLATES"
    InspectorTab.AI_STUDIO -> "AI STUDIO"
    InspectorTab.TEXT_STYLE -> "TEXT STYLE"
    InspectorTab.VIDEO_OVERLAY -> "VIDEO OVERLAY"
    InspectorTab.IMAGE_OVERLAY -> "IMAGE OVERLAY"
    InspectorTab.FONTS -> "FONT LIBRARY"
    InspectorTab.CANVAS -> "CANVAS ASPECT"
    InspectorTab.DOODLE -> "DOODLE LAYER"
}

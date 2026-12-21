package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.ExportPresetStore
import com.example.model.FxType
import com.example.model.formatTimecode
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AiGradientCyan
import com.example.ui.theme.AiGradientPink
import com.example.ui.theme.AiGradientViolet
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralRed
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCoral
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.SlateDim
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackOverlayEmerald
import com.example.viewmodel.EditorUiState
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.SelectedItem
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class RadialWheelMode {
    MAIN,
    LAYER,
    AI
}

private data class RadialWheelSector(
    val label: String,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

/**
 * KineMaster-inspired Horizontal Landscape Studio Layout modeled on the uploaded screenshots:
 * - Slim Left Utility Rail (Back, Undo/Redo, Camera Capture, Settings, Split, Delete, Expand, Jump Start, Portrait)
 * - Center Live Preview Stage + Coral-Red Playhead Pill & White Total Duration Pill + Quick Actions
 * - Right Signature 3-Mode Spring-Animated Tactile Radial Wheel:
 *     • Drag anywhere on the ring to spin continuously with tactile detent haptics and spring snap-back
 *     • MAIN (Dark Ring): Media, Layer, Audio, REC + vibrant Gradient AI Center
 *     • LAYER (Crisp White Ring): Media, Effect, Sticker/PIP, Text, Handwriting/Doodle
 *     • AI (Vibrant Gradient Ring): Auto Captions, Text to Speech, Smart Tools, AI Cutout
 *   plus Top-Right Circular Export Button and Bottom-Right Play/Pause Button, morphing seamlessly
 *   into a Docked Inspector whenever an item/tool inspector is active.
 * - Full-Width Bottom Multilayer Timeline
 */
@Composable
fun KineMasterLandscapeWorkspace(
    state: EditorUiState,
    isTimelineExpanded: Boolean,
    onToggleTimelineExpanded: () -> Unit,
    onSwitchToPortrait: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit = {},
    onJumpToStart: () -> Unit = {},
    onToggleMuteAllVideos: () -> Unit = {},
    onToggleRippleSync: () -> Unit = {},
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSplit: () -> Unit,
    onSplitAllTracks: () -> Unit = {},
    onDeleteSelected: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenExport: () -> Unit,
    onPickMainMedia: () -> Unit,
    onPickOverlayImage: () -> Unit,
    onPickOverlayVideo: () -> Unit,
    onAddTextOverlay: () -> Unit,
    onAddFx: (FxType) -> Unit,
    onOpenDoodle: () -> Unit = {},
    onOpenCutout: () -> Unit,
    onOpenCaptions: () -> Unit,
    onOpenLocalTts: () -> Unit = {},
    onOpenSmartTools: () -> Unit = {},
    onPickAudio: () -> Unit,
    onToggleVoiceover: () -> Unit,
    onOpenCamera: () -> Unit,
    onSelectInspectorTab: (InspectorTab) -> Unit,
    onReturnToWheel: () -> Unit,
    previewContent: @Composable (Modifier) -> Unit,
    dockedInspectorContent: @Composable () -> Unit,
    timelineContent: @Composable (Modifier) -> Unit
) {
    var wheelMode by remember { mutableStateOf(RadialWheelMode.MAIN) }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var showWheelOnboarding by remember {
        mutableStateOf(!ExportPresetStore.hasSeenRadialWheelOnboarding(context))
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("kinemaster_landscape_workspace")
    ) {
        // Upper Workspace Row: Left Utility Rail | Preview Stage | Right Circular Wheel / Docked Inspector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(if (isTimelineExpanded) 0.34f else 0.58f)
        ) {
            // 1. Slim Left Utility Rail
            Column(
                modifier = Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .background(StudioSlate)
                    .border(0.5.dp, BorderHairline)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                LeftRailIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    desc = "Back to projects",
                    tint = ChalkWhite,
                    onClick = onNavigateBack,
                    testTag = "km_back_btn"
                )
                LeftRailIconButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    desc = "Undo",
                    enabled = state.canUndo,
                    tint = if (state.canUndo) ChalkWhite else SlateDim,
                    onClick = onUndo,
                    testTag = "km_undo_btn"
                )
                LeftRailIconButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    desc = "Redo",
                    enabled = state.canRedo,
                    tint = if (state.canRedo) ChalkWhite else SlateDim,
                    onClick = onRedo,
                    testTag = "km_redo_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.CameraAlt,
                    desc = "Pro Camera Capture",
                    tint = ChalkWhite,
                    onClick = onOpenCamera,
                    testTag = "km_camera_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.Settings,
                    desc = "Property Settings",
                    tint = SilverMuted,
                    onClick = onOpenSettings,
                    testTag = "km_settings_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.ContentCut,
                    desc = "Split at playhead",
                    tint = CoralBright,
                    onClick = onSplit,
                    testTag = "km_split_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.Layers,
                    desc = "Split all unlocked tracks at playhead",
                    tint = CinemaAmber,
                    onClick = onSplitAllTracks,
                    testTag = "km_split_all_btn"
                )
                LeftRailIconButton(
                    icon = if (state.timeline.rippleSyncEnabled) Icons.Default.Link else Icons.Default.LinkOff,
                    desc = if (state.timeline.rippleSyncEnabled) "Multi-track ripple sync ON" else "Multi-track ripple sync OFF",
                    tint = if (state.timeline.rippleSyncEnabled) TrackOverlayEmerald else SilverMuted,
                    onClick = onToggleRippleSync,
                    testTag = "km_ripple_sync_btn"
                )
                if (state.selection != SelectedItem.None) {
                    LeftRailIconButton(
                        icon = Icons.Default.DeleteOutline,
                        desc = "Delete selected",
                        tint = ErrorCrimson,
                        onClick = onDeleteSelected,
                        testTag = "km_delete_btn"
                    )
                }
                Spacer(modifier = Modifier.weight(1f, fill = false))
                LeftRailIconButton(
                    icon = if (isTimelineExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                    desc = if (isTimelineExpanded) "Restore preview size" else "Expand timeline",
                    tint = if (isTimelineExpanded) CoralBright else SilverMuted,
                    onClick = onToggleTimelineExpanded,
                    testTag = "km_expand_timeline_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.SkipPrevious,
                    desc = "Jump to start",
                    tint = SilverMuted,
                    onClick = onJumpToStart,
                    testTag = "km_jump_start_btn"
                )
                LeftRailIconButton(
                    icon = Icons.Default.ScreenRotation,
                    desc = "Switch to Portrait Mode",
                    tint = CoralBright,
                    onClick = onSwitchToPortrait,
                    testTag = "km_switch_portrait_btn"
                )
            }

            // 2. Center Live Preview Stage + KineMaster Coral Playhead Pill Bar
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
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    previewContent(Modifier.fillMaxSize())
                }

                // Compact Status Strip: Coral-Red Playhead Pill + White Total Pill + Mute + Quick Tools
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .background(StudioSlate)
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(CoralRed)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatTimecode(state.playheadMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = OnCoral,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(ChalkWhite)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = formatTimecode(state.timeline.totalDurationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (state.timeline.muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.24f) else ActiveRail)
                                .border(
                                    1.dp,
                                    if (state.timeline.muteAllImportedVideos) ErrorCrimson else BorderHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onToggleMuteAllVideos() }
                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                .testTag("mute_all_videos_toggle"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (state.timeline.muteAllImportedVideos) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Toggle mute all videos",
                                tint = if (state.timeline.muteAllImportedVideos) ErrorCrimson else SilverMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (state.timeline.muteAllImportedVideos) "Muted" else "Mute",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.timeline.muteAllImportedVideos) ErrorCrimson else ChalkWhite
                            )
                        }

                        QuickLandscapePill("Crop", Icons.Default.Crop) {
                            onSelectInspectorTab(InspectorTab.TRANSFORM_CROP)
                        }
                        QuickLandscapePill("Audio", Icons.Default.GraphicEq) {
                            onSelectInspectorTab(InspectorTab.AUDIO)
                        }
                        QuickLandscapePill("Captions", Icons.Default.Subtitles) {
                            onOpenCaptions()
                        }
                    }
                }
            }

            // 3. Right Panel: KineMaster 3-Mode Spring Radial Wheel OR Docked Tool Inspector
            Column(
                modifier = Modifier
                    .width(256.dp)
                    .fillMaxHeight()
                    .background(InspectorCharcoal)
                    .border(0.5.dp, BorderHairline)
            ) {
                AnimatedContent(
                    targetState = state.activeInspector != InspectorTab.NONE,
                    label = "km_right_pane",
                    modifier = Modifier.fillMaxSize()
                ) { showingInspector ->
                    if (showingInspector) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .background(StudioSlate)
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(ActiveRail)
                                        .clickable { onReturnToWheel() }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("km_back_to_wheel_btn")
                                ) {
                                    Text("◎ Wheel", style = MaterialTheme.typography.labelSmall, color = CoralBright, fontWeight = FontWeight.SemiBold)
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(CoralRed)
                                        .clickable { onOpenExport() }
                                        .testTag("km_export_btn"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Publish, contentDescription = "Export MP4", tint = OnCoral, modifier = Modifier.size(16.dp))
                                }
                            }
                            HorizontalDivider(color = BorderHairline, thickness = 0.5.dp)
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                dockedInspectorContent()
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(10.dp)
                        ) {
                            // Top-Left Radial Wheel Gesture Guide Help Button
                            IconButton(
                                onClick = { showWheelOnboarding = true },
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .size(48.dp)
                                    .testTag("km_wheel_help_btn")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(ActiveRail)
                                        .border(1.dp, BorderHairline, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                        contentDescription = "Radial wheel gesture guide",
                                        tint = CoralBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            // Top-Right Circular Export Button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(ActiveRail)
                                    .border(1.dp, BorderHairline, CircleShape)
                                    .clickable { onOpenExport() }
                                    .testTag("km_export_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Publish,
                                    contentDescription = "Export Video",
                                    tint = ChalkWhite,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            // Center 3-Mode Spring Circular Tool Wheel (MAIN -> White LAYER -> Gradient AI)
                            AnimatedContent(
                                targetState = wheelMode,
                                transitionSpec = {
                                    (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(
                                            initialScale = 0.84f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ))
                                        .togetherWith(
                                            fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                                scaleOut(targetScale = 0.88f)
                                        )
                                },
                                label = "km_wheel_mode",
                                modifier = Modifier.align(Alignment.Center)
                            ) { mode ->
                                when (mode) {
                                    RadialWheelMode.MAIN -> MainKineMasterWheel(
                                        isRecordingVoiceover = state.isRecordingVoiceover,
                                        onMediaClick = onPickMainMedia,
                                        onLayerClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            wheelMode = RadialWheelMode.LAYER
                                        },
                                        onAudioClick = onPickAudio,
                                        onRecClick = onToggleVoiceover,
                                        onAiCenterClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            wheelMode = RadialWheelMode.AI
                                        }
                                    )
                                    RadialWheelMode.LAYER -> WhiteLayerWheel(
                                        onMediaOverlay = onPickOverlayImage,
                                        onEffect = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onAddFx(FxType.BLUR)
                                        },
                                        onStickerPip = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onPickOverlayVideo()
                                        },
                                        onText = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onAddTextOverlay()
                                        },
                                        onHandwriting = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onOpenDoodle()
                                        },
                                        onClose = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            wheelMode = RadialWheelMode.MAIN
                                        }
                                    )
                                    RadialWheelMode.AI -> GradientAiWheel(
                                        onAutoCaptions = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onOpenCaptions()
                                        },
                                        onTextToSpeech = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onOpenLocalTts()
                                        },
                                        onSmartTools = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onOpenSmartTools()
                                        },
                                        onCutout = {
                                            wheelMode = RadialWheelMode.MAIN
                                            onOpenCutout()
                                        },
                                        onClose = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            wheelMode = RadialWheelMode.MAIN
                                        }
                                    )
                                }
                            }

                            // Bottom-Right Circular Play/Pause Button
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isPlaying) CoralRed else ActiveRail)
                                    .border(1.dp, if (state.isPlaying) CoralBright else BorderHairline, CircleShape)
                                    .clickable { onTogglePlayPause() }
                                    .testTag("km_play_pause_btn"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (state.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                    tint = ChalkWhite,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        // Bottom Wide Multilayer Timeline
        timelineContent(
            Modifier
                .fillMaxWidth()
                .weight(if (isTimelineExpanded) 0.66f else 0.42f)
        )
    }

        if (showWheelOnboarding) {
            RadialWheelOnboardingOverlay(
                onDismiss = {
                    ExportPresetStore.markRadialWheelOnboardingSeen(context)
                    showWheelOnboarding = false
                }
            )
        }
    }
}

/**
 * Tactile drag-to-spin radial wheel with bouncy spring detent snapping and haptic ticks.
 * - Drag anywhere along the outer ring to spin smoothly around the center hub.
 * - Crosses sector detents with crisp [HapticFeedbackType.TextHandleMove] feedback.
 * - Releases with a [Spring.DampingRatioMediumBouncy] snap to the nearest sector at 12 o'clock.
 * - Icons and labels orbit on a circular path while staying strictly upright for legibility.
 * - Tapping any sector smoothly springs it into focus and fires its action immediately.
 */
@Composable
private fun SpringRotatableRadialWheel(
    sectors: List<RadialWheelSector>,
    wheelSize: Dp,
    ringOrbitRadius: Dp,
    testTag: String,
    focusArcColor: Color,
    focusPillBg: Color,
    drawWheelBackground: DrawScope.(rotationDeg: Float, sectorStepDeg: Float) -> Unit,
    centerContent: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val sectorCount = sectors.size.coerceAtLeast(1)
    val sectorStepDeg = 360f / sectorCount
    val rotationAnim = remember(sectorCount) { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastDetentIndex by remember(sectorCount) { mutableIntStateOf(0) }

    val wheelScale by animateFloatAsState(
        targetValue = if (isDragging) 1.035f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "radial_wheel_drag_scale"
    )

    val currentRotation = rotationAnim.value
    val normalizedAngle = ((-currentRotation) % 360f + 360f) % 360f
    val focusedIndex = (round(normalizedAngle / sectorStepDeg).toInt() % sectorCount + sectorCount) % sectorCount

    val orbitRadiusPx = with(density) { ringOrbitRadius.toPx() }
    val hubGuardRadiusPx = with(density) { 28.dp.toPx() }

    Box(
        modifier = Modifier
            .size(wheelSize)
            .graphicsLayer {
                scaleX = wheelScale
                scaleY = wheelScale
            }
            .pointerInput(sectorCount) {
                detectDragGestures(
                    onDragStart = { startOffset ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        if (hypot(startOffset.x - cx, startOffset.y - cy) >= hubGuardRadiusPx) {
                            isDragging = true
                            scope.launch { rotationAnim.stop() }
                        }
                    },
                    onDragEnd = {
                        if (isDragging) {
                            isDragging = false
                            val snappedSteps = round(rotationAnim.value / sectorStepDeg)
                            val targetAngle = snappedSteps * sectorStepDeg
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch {
                                rotationAnim.animateTo(
                                    targetValue = targetAngle,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        if (isDragging) {
                            isDragging = false
                            val snappedSteps = round(rotationAnim.value / sectorStepDeg)
                            val targetAngle = snappedSteps * sectorStepDeg
                            scope.launch {
                                rotationAnim.animateTo(
                                    targetValue = targetAngle,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (!isDragging) return@detectDragGestures
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val curr = change.position
                        val prev = curr - dragAmount
                        val distFromCenter = hypot(curr.x - cx, curr.y - cy)
                        if (distFromCenter < hubGuardRadiusPx * 0.65f) return@detectDragGestures

                        val prevAngle = atan2((prev.y - cy).toDouble(), (prev.x - cx).toDouble())
                        val currAngle = atan2((curr.y - cy).toDouble(), (curr.x - cx).toDouble())
                        var deltaDeg = Math.toDegrees(currAngle - prevAngle).toFloat()
                        if (deltaDeg > 180f) deltaDeg -= 360f
                        if (deltaDeg < -180f) deltaDeg += 360f

                        change.consume()
                        val nextAngle = rotationAnim.value + deltaDeg
                        val nextNorm = ((-nextAngle) % 360f + 360f) % 360f
                        val nextIdx = (round(nextNorm / sectorStepDeg).toInt() % sectorCount + sectorCount) % sectorCount
                        if (nextIdx != lastDetentIndex) {
                            lastDetentIndex = nextIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        scope.launch {
                            rotationAnim.snapTo(nextAngle)
                        }
                    }
                )
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        // Rotating background ring + top 12-o'clock Coral focus arc indicator
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension * 0.47f
            drawWheelBackground(currentRotation, sectorStepDeg)

            // Active 12 o'clock focus arc highlight
            val arcSweep = (sectorStepDeg * 0.56f).coerceIn(32f, 56f)
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            drawArc(
                color = focusArcColor,
                startAngle = -90f - arcSweep / 2f,
                sweepAngle = arcSweep,
                useCenter = false,
                topLeft = arcTopLeft,
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            // Small tactile notch pip at 12 o'clock
            drawCircle(
                color = focusArcColor,
                radius = 3.dp.toPx(),
                center = Offset(center.x, center.y - radius)
            )
        }

        // Orbiting upright sector buttons with spring focus scale
        sectors.forEachIndexed { index, sector ->
            val angleDeg = index * sectorStepDeg + currentRotation
            val angleRad = angleDeg * (PI / 180.0)
            val offsetX = (orbitRadiusPx * sin(angleRad)).roundToInt()
            val offsetY = (-orbitRadiusPx * cos(angleRad)).roundToInt()
            val isFocused = index == focusedIndex

            val itemScale by animateFloatAsState(
                targetValue = if (isFocused) 1.13f else 0.94f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                ),
                label = "sector_focus_scale_$index"
            )

            WheelQuadrantButton(
                icon = sector.icon,
                label = sector.label,
                tint = sector.tint,
                isFocused = isFocused,
                focusPillBg = focusPillBg,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    // Shortest angular path to rotate tapped sector smoothly to 12 o'clock
                    val desiredMod = ((-index * sectorStepDeg) % 360f + 360f) % 360f
                    val currentMod = (rotationAnim.value % 360f + 360f) % 360f
                    var shortestDelta = desiredMod - currentMod
                    if (shortestDelta > 180f) shortestDelta -= 360f
                    if (shortestDelta < -180f) shortestDelta += 360f
                    lastDetentIndex = index
                    scope.launch {
                        rotationAnim.animateTo(
                            targetValue = rotationAnim.value + shortestDelta,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                    sector.onClick()
                },
                modifier = Modifier
                    .offset { IntOffset(offsetX, offsetY) }
                    .graphicsLayer {
                        scaleX = itemScale
                        scaleY = itemScale
                    }
                    .testTag(sector.testTag)
            )
        }

        // Center Hub
        centerContent()
    }
}

@Composable
private fun MainKineMasterWheel(
    isRecordingVoiceover: Boolean,
    onMediaClick: () -> Unit,
    onLayerClick: () -> Unit,
    onAudioClick: () -> Unit,
    onRecClick: () -> Unit,
    onAiCenterClick: () -> Unit
) {
    val sectors = remember(isRecordingVoiceover, onMediaClick, onLayerClick, onAudioClick, onRecClick) {
        listOf(
            RadialWheelSector(
                label = "Media",
                icon = Icons.Default.VideoLibrary,
                tint = ChalkWhite,
                testTag = "km_wheel_media",
                onClick = onMediaClick
            ),
            RadialWheelSector(
                label = "Audio",
                icon = Icons.Default.LibraryMusic,
                tint = ChalkWhite,
                testTag = "km_wheel_audio",
                onClick = onAudioClick
            ),
            RadialWheelSector(
                label = if (isRecordingVoiceover) "Stop" else "REC",
                icon = Icons.Default.Mic,
                tint = if (isRecordingVoiceover) CoralRed else ChalkWhite,
                testTag = "km_wheel_rec",
                onClick = onRecClick
            ),
            RadialWheelSector(
                label = "Layer",
                icon = Icons.Default.Layers,
                tint = ChalkWhite,
                testTag = "km_wheel_layer",
                onClick = onLayerClick
            )
        )
    }

    SpringRotatableRadialWheel(
        sectors = sectors,
        wheelSize = 196.dp,
        ringOrbitRadius = 63.dp,
        testTag = "kinemaster_radial_wheel",
        focusArcColor = CoralBright,
        focusPillBg = CoralRed.copy(alpha = 0.22f),
        drawWheelBackground = { rotationDeg, sectorStepDeg ->
            val radius = size.minDimension * 0.47f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF282932), Color(0xFF17181E)),
                    center = center,
                    radius = radius
                ),
                radius = radius
            )
            drawCircle(
                color = Color(0xFF3E404E),
                radius = radius,
                style = Stroke(width = 1.5.dp.toPx())
            )
            // Rotating sector divider spokes (offset by half a sector so each sector sits neatly inside its wedge)
            val dividerCount = 4
            for (i in 0 until dividerCount) {
                val deg = i * sectorStepDeg + sectorStepDeg / 2f + rotationDeg
                val rad = deg * (PI / 180.0)
                val innerR = radius * 0.34f
                val sx = center.x + (innerR * sin(rad)).toFloat()
                val sy = center.y - (innerR * cos(rad)).toFloat()
                val ex = center.x + (radius * sin(rad)).toFloat()
                val ey = center.y - (radius * cos(rad)).toFloat()
                drawLine(
                    color = Color(0xFF333645),
                    start = Offset(sx, sy),
                    end = Offset(ex, ey),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    ) {
        // Center Vibrant Gradient "AI" Hub
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(AiGradientPink, AiGradientViolet, AiGradientCyan)
                    )
                )
                .border(3.dp, ObsidianBg, CircleShape)
                .clickable { onAiCenterClick() }
                .testTag("km_wheel_ai"),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI Tools Wheel",
                    tint = ChalkWhite,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "AI",
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun WhiteLayerWheel(
    onMediaOverlay: () -> Unit,
    onEffect: () -> Unit,
    onStickerPip: () -> Unit,
    onText: () -> Unit,
    onHandwriting: () -> Unit,
    onClose: () -> Unit
) {
    val sectors = remember(onMediaOverlay, onEffect, onStickerPip, onText, onHandwriting) {
        listOf(
            RadialWheelSector("Media", Icons.Default.AddPhotoAlternate, ObsidianBg, "km_layer_media", onMediaOverlay),
            RadialWheelSector("Effect", Icons.Default.BlurOn, ObsidianBg, "km_layer_effect", onEffect),
            RadialWheelSector("PIP", Icons.Default.VideoLibrary, ObsidianBg, "km_layer_pip", onStickerPip),
            RadialWheelSector("Text", Icons.Default.TextFields, ObsidianBg, "km_layer_text", onText),
            RadialWheelSector("Draw", Icons.Default.Brush, ObsidianBg, "km_layer_draw", onHandwriting)
        )
    }

    SpringRotatableRadialWheel(
        sectors = sectors,
        wheelSize = 200.dp,
        ringOrbitRadius = 65.dp,
        testTag = "kinemaster_layer_wheel",
        focusArcColor = CoralRed,
        focusPillBg = CoralRed.copy(alpha = 0.14f),
        drawWheelBackground = { rotationDeg, sectorStepDeg ->
            val radius = size.minDimension * 0.47f
            drawCircle(color = Color(0xFFF5F6FA), radius = radius)
            drawCircle(color = Color(0xFFD5D8E2), radius = radius, style = Stroke(width = 1.5.dp.toPx()))
            for (i in 0 until 5) {
                val deg = i * sectorStepDeg + sectorStepDeg / 2f + rotationDeg
                val rad = deg * (PI / 180.0)
                val innerR = radius * 0.34f
                drawLine(
                    color = Color(0xFFDCE0EC),
                    start = Offset(center.x + (innerR * sin(rad)).toFloat(), center.y - (innerR * cos(rad)).toFloat()),
                    end = Offset(center.x + (radius * sin(rad)).toFloat(), center.y - (radius * cos(rad)).toFloat()),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(ObsidianBg)
                .clickable { onClose() }
                .testTag("km_layer_wheel_close"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close Layer Wheel", tint = ChalkWhite, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun GradientAiWheel(
    onAutoCaptions: () -> Unit,
    onTextToSpeech: () -> Unit,
    onSmartTools: () -> Unit,
    onCutout: () -> Unit,
    onClose: () -> Unit
) {
    val sectors = remember(onAutoCaptions, onTextToSpeech, onSmartTools, onCutout) {
        listOf(
            RadialWheelSector("Captions", Icons.Default.Subtitles, ChalkWhite, "km_ai_captions", onAutoCaptions),
            RadialWheelSector("Cutout", Icons.Default.AutoFixHigh, ChalkWhite, "km_ai_cutout", onCutout),
            RadialWheelSector("Smart", Icons.Default.AutoAwesome, ChalkWhite, "km_ai_smart", onSmartTools),
            RadialWheelSector("TTS", Icons.Default.RecordVoiceOver, ChalkWhite, "km_ai_tts", onTextToSpeech)
        )
    }

    SpringRotatableRadialWheel(
        sectors = sectors,
        wheelSize = 200.dp,
        ringOrbitRadius = 64.dp,
        testTag = "kinemaster_ai_wheel",
        focusArcColor = ChalkWhite,
        focusPillBg = ObsidianBg.copy(alpha = 0.28f),
        drawWheelBackground = { rotationDeg, sectorStepDeg ->
            val radius = size.minDimension * 0.47f
            drawCircle(
                brush = Brush.sweepGradient(
                    listOf(AiGradientPink, AiGradientViolet, AiGradientCyan, AiGradientPink)
                ),
                radius = radius
            )
            for (i in 0 until 4) {
                val deg = i * sectorStepDeg + sectorStepDeg / 2f + rotationDeg
                val rad = deg * (PI / 180.0)
                val innerR = radius * 0.34f
                drawLine(
                    color = ChalkWhite.copy(alpha = 0.22f),
                    start = Offset(center.x + (innerR * sin(rad)).toFloat(), center.y - (innerR * cos(rad)).toFloat()),
                    end = Offset(center.x + (radius * sin(rad)).toFloat(), center.y - (radius * cos(rad)).toFloat()),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(ObsidianBg)
                .border(2.dp, ChalkWhite.copy(alpha = 0.7f), CircleShape)
                .clickable { onClose() }
                .testTag("km_ai_wheel_close"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Close, contentDescription = "Close AI Wheel", tint = ChalkWhite, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun WheelQuadrantButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    isFocused: Boolean,
    focusPillBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(if (isFocused) focusPillBg else Color.Transparent)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
private fun LeftRailIconButton(
    icon: ImageVector,
    desc: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
    testTag: String
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(40.dp).testTag(testTag)
    ) {
        Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun QuickLandscapePill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ActiveRail)
            .clickable { onClick() }
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = label, tint = CoralBright, modifier = Modifier.size(13.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    }
}

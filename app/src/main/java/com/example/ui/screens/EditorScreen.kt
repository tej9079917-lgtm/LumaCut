package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.core.content.FileProvider
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoCameraBack
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.lumacut.shared.TimelineZoomState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.CaptionOutputMode
import com.example.model.AiCutoutSettings
import com.example.model.AudioSettings
import com.example.model.ClipTransform
import com.example.model.ColorAdjustments
import com.example.model.FilterPreset
import com.example.model.MainMediaType
import com.example.model.MaskSettings
import com.example.model.OverlayType
import com.example.model.TransitionSpec
import com.example.model.formatTimecode
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.rememberCoroutineScope
import com.example.automation.LocalMcpJsonRpcServer
import com.example.data.AddOnCategory
import com.example.data.AddOnPackManager
import com.example.data.BrandKitManager
import com.example.data.RenderJobStatus
import com.example.media.RenderQueueManager
import com.example.security.AiCaptionProvider
import com.example.security.FirebaseAuthManager
import com.example.security.SecureCredentialStore
import com.example.ui.components.AddOnStoreSheet
import com.example.ui.components.AiCaptionSetupBottomSheet
import com.example.ui.components.AiCreativeStudioInspector
import com.example.ui.components.AudioMixerInspector
import com.example.ui.components.AutomationConsoleBottomSheet
import com.example.ui.components.BrandKitSheet
import com.example.ui.components.CanvasAspectInspector
import com.example.ui.components.CaptionStudioInspector
import com.example.ui.components.ChapterMarkersSheet
import com.example.ui.components.LocalTtsStudioBottomSheet
import com.example.ui.components.ClipSeamInfo
import com.example.ui.components.ColorAdjustInspector
import com.example.ui.components.CutoutInspector
import com.example.ui.components.DoodleBrushState
import com.example.ui.components.DoodleInspectorPanel
import com.example.ui.components.EditHistoryBottomSheet
import com.example.ui.components.EditorRadialMenuOverlay
import com.example.ui.components.ExportBottomSheet
import com.example.ui.components.FilterInspector
import com.example.ui.components.FontLibraryInspector
import com.example.ui.components.ImageOverlayInspector
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Image
import com.example.data.EditorPropertyPreferences
import com.example.ui.components.AdaptiveWideNleStudio
import com.example.ui.components.CompactStudioTopBar
import com.example.ui.components.KineMasterLandscapeWorkspace
import com.example.ui.components.KeyframeInspector
import com.example.ui.components.LowerThirdTemplatesInspector
import com.example.ui.components.MaskAndTransformInspector
import com.example.ui.components.MultilayerTimeline
import com.example.ui.components.PreviewStage
import com.example.ui.components.ToolDockCategory
import com.example.ui.components.WorkspaceSplitDivider
import com.example.ui.components.ProCameraModal
import com.example.ui.components.RadialMenuTriggerButton
import com.example.ui.components.RadialToolAction
import com.example.ui.components.RenderQueueBottomSheet
import com.example.ui.components.SmartToolsStudioSheet
import com.example.ui.components.SpeedInspector
import com.example.ui.components.StudioHelpDirectoryModal
import com.example.ui.components.TextStyleInspector
import com.example.ui.components.ThumbnailDesignerSheet
import com.example.ui.components.TransformCropZoomInspector
import com.example.ui.components.TransitionInspector
import com.example.ui.components.TransitionPickerModal
import com.example.ui.components.VideoOverlayChromaInspector
import com.example.ui.components.VisualFilterGalleryModal
import com.example.ui.components.VisualFxInspector
import com.example.ui.components.YouTubeStudioBottomSheet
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
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.InspectorTab
import com.example.viewmodel.SelectedItem
import kotlinx.coroutines.launch

private enum class WorkspaceLayoutMode(val label: String) {
    BALANCED("Balanced"),
    MONITOR_FOCUS("Monitor Focus"),
    TIMELINE_FOCUS("Timeline Focus"),
    TIMELINE_TOP("Timeline Top");

    fun next(): WorkspaceLayoutMode {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }
}

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val fonts by viewModel.availableFonts.collectAsStateWithLifecycle()
    val renderQueueManager = remember(context) { RenderQueueManager.getInstance(context) }
    val renderJobs by renderQueueManager.jobs.collectAsStateWithLifecycle()
    val credentialStore = remember(context) { SecureCredentialStore.getInstance(context) }
    val aiCredState by credentialStore.aiState.collectAsStateWithLifecycle()
    val authManager = remember(context) { FirebaseAuthManager.getInstance(context) }
    val authState by authManager.authState.collectAsStateWithLifecycle()
    val mcpServer = remember { LocalMcpJsonRpcServer.getSharedInstance() }
    val mcpStatus by mcpServer.status.collectAsStateWithLifecycle()
    val activeQueueCount = renderJobs.count {
        it.status == RenderJobStatus.RENDERING || it.status == RenderJobStatus.QUEUED
    }
    val addOnPackManager = remember(context) { AddOnPackManager.getInstance(context) }
    val addOnPacks by addOnPackManager.packs.collectAsStateWithLifecycle()
    val installedPackIds by addOnPackManager.installedPackIds.collectAsStateWithLifecycle()
    val addOnStatusMessage by addOnPackManager.statusMessage.collectAsStateWithLifecycle()
    var workspaceLayout by remember { mutableStateOf(WorkspaceLayoutMode.BALANCED) }
    var customMonitorRatio by remember { mutableFloatStateOf(0.48f) }
    var aiSetupSheetTab by remember { mutableStateOf<Int?>(null) }
    var showRenderQueueSheet by remember { mutableStateOf(false) }
    var showLocalTtsSheet by remember { mutableStateOf(false) }
    var showAutomationConsole by remember { mutableStateOf(false) }
    var showTransitionPickerModal by remember { mutableStateOf(false) }
    var addOnStoreCategory by remember { mutableStateOf<AddOnCategory?>(null) }
    var showRadialMenu by remember { mutableStateOf(false) }
    var showStudioHelpDirectory by remember { mutableStateOf(false) }
    var showVisualFilterGallery by remember { mutableStateOf(false) }
    var showSmartToolsSheet by remember { mutableStateOf(false) }
    var showThumbnailDesigner by remember { mutableStateOf(false) }
    var showChapterMarkersSheet by remember { mutableStateOf(false) }
    var showBrandKitSheet by remember { mutableStateOf(false) }
    var brandKitInitialTab by remember { mutableStateOf(0) }
    var doodleBrush by remember { mutableStateOf(DoodleBrushState()) }
    val brandKitConfig by BrandKitManager.brandKit.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { BrandKitManager.load(context) }
    var youtubeSheetTab by remember { mutableStateOf<Int?>(null) }
    var youtubeUploadUri by remember { mutableStateOf<String?>(null) }
    var youtubeUploadTitle by remember { mutableStateOf("") }
    val snackbarHostState = remember { SnackbarHostState() }
    var showRenameDialog by remember { mutableStateOf(false) }

    val hasRadialSelection = state.selection !is SelectedItem.None && state.selection !is SelectedItem.TransitionItem
    val radialClipTitle = when (state.selection) {
        is SelectedItem.MainClipItem -> state.selectedMainClip?.displayName ?: "Video Clip"
        is SelectedItem.OverlayItem -> state.selectedOverlay?.displayName?.ifBlank { "Overlay Layer" } ?: "Overlay Layer"
        is SelectedItem.AudioItem -> state.selectedAudioClip?.displayName ?: "Audio Track"
        is SelectedItem.CaptionItem -> state.selectedCaption?.text?.take(22) ?: "Caption"
        is SelectedItem.FxItem -> state.selectedFxLayer?.type?.displayName ?: "Visual FX"
        else -> ""
    }
    val radialClipSubtitle = when (state.selection) {
        is SelectedItem.MainClipItem -> state.selectedMainClip?.let {
            "V1 • ${formatTimecode(it.durationMs)} • ${String.format("%.2gx", it.safeSpeed)}"
        } ?: "Primary Video Track"
        is SelectedItem.OverlayItem -> state.selectedOverlay?.let {
            "V2 Overlay • Z${it.zIndex} • ${formatTimecode(it.durationMs)}"
        } ?: "Overlay Track"
        is SelectedItem.AudioItem -> state.selectedAudioClip?.let {
            "Audio • ${formatTimecode(it.durationMs)}"
        } ?: "Audio Track"
        is SelectedItem.CaptionItem -> "Subtitle Caption Track"
        is SelectedItem.FxItem -> "Visual Effect Region"
        else -> ""
    }

    LaunchedEffect(hasRadialSelection) {
        if (!hasRadialSelection && showRadialMenu) {
            showRadialMenu = false
        }
    }

    val requiresGoogleSignInForCloud =
        aiCredState.effectiveProviderFor(com.example.ai.AiFeatureSlot.CAPTIONS) == AiCaptionProvider.FIREBASE_BUILTIN &&
            !authState.isSignedIn

    DisposableEffect(viewModel) {
        mcpServer.attachBridge(viewModel.automationBridge)
        onDispose {
            mcpServer.detachBridge(viewModel.automationBridge)
        }
    }

    // Play-Policy Compliant Zero-Permission Pickers
    val pickMainVideos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMainVideos(uris)
    }

    val pickMainPhotos = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importMainPhotos(uris)
    }

    val pickOverlayPhoto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importImageOverlay(it) }
    }

    val pickOverlayVideo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importVideoOverlay(it) }
    }

    val pickAudioFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importAudioTrack(it) }
    }

    val pickFontFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importCustomFont(it) }
    }

    val pickCubeLutFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importCubeLut(it) }
    }

    val pickSrtFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importSrtFromUri(it) }
    }

    val createSrtFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-subrip")
    ) { uri ->
        uri?.let { viewModel.exportSrtToUri(it) }
    }

    val pickCutoutBackgroundPhoto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importCustomCutoutBackground(it) }
    }

    val pickProjectBundleZip = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importProjectBundle(it) }
    }

    val createPortableProjectJson = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportPortableProjectJsonToUri(it) }
    }

    val openPortableProjectJson = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importPortableProjectJsonFromUri(it) }
    }

    val onSavePortableProjectAction: () -> Unit = {
        val safeName = state.projectTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "LumaCut_Project" }
        createPortableProjectJson.launch("$safeName.lumacut.json")
    }
    val onOpenPortableProjectAction: () -> Unit = {
        openPortableProjectJson.launch(arrayOf("application/json", "text/plain", "*/*"))
    }

    val requestVoiceoverMicPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startVoiceoverRecording()
        }
    }

    var pendingOfflineMicLanguage by remember { mutableStateOf("Auto") }
    var pendingOfflineMicMode by remember { mutableStateOf(CaptionOutputMode.ORIGINAL_SCRIPT) }

    val requestOfflineMicPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.startOfflineMicDictation(pendingOfflineMicLanguage, pendingOfflineMicMode)
        }
    }

    val onToggleVoiceover: () -> Unit = {
        if (state.isRecordingVoiceover) {
            viewModel.stopVoiceoverRecording()
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.startVoiceoverRecording()
            } else {
                requestVoiceoverMicPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val onToggleOfflineMic: (String, CaptionOutputMode) -> Unit = { languageHint, outputMode ->
        if (state.isLiveMicDictating) {
            viewModel.stopOfflineMicDictation()
        } else {
            pendingOfflineMicLanguage = languageHint
            pendingOfflineMicMode = outputMode
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                viewModel.startOfflineMicDictation(languageHint, outputMode)
            } else {
                requestOfflineMicPermission.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val propertySettings by EditorPropertyPreferences.settings.collectAsStateWithLifecycle()
    var manualOrientationOverride by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(context) {
        EditorPropertyPreferences.load(context)
    }

    LaunchedEffect(propertySettings.autoRotateEnabled, manualOrientationOverride) {
        val activity = context.findHostActivity() ?: return@LaunchedEffect
        activity.requestedOrientation = when (manualOrientationOverride) {
            true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            false -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            null -> if (propertySettings.autoRotateEnabled) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
        }
    }

    val onToggleOrientation: (Boolean) -> Unit = { toLandscape ->
        manualOrientationOverride = toLandscape
    }

    DisposableEffect(Unit) {
        onDispose {
            context.findHostActivity()?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    LaunchedEffect(Unit) {
        viewModel.feedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val onDeleteAllCaptionsWithUndo: () -> Unit = {
        val removed = viewModel.deleteAllCaptions()
        if (removed > 0) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Deleted $removed captions",
                    actionLabel = "UNDO",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undo()
                }
            }
        }
    }

    val onApplyCaptionSizeToAllWithUndo: (Float) -> Unit = { sizeSp ->
        val updated = viewModel.applyCaptionSizeToAll(sizeSp)
        if (updated > 0) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Applied ${sizeSp.toInt()}sp to $updated captions",
                    actionLabel = "UNDO",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undo()
                }
            }
        }
    }

    val onApplyCaptionAnimationToAllWithUndo: (com.example.model.CaptionClip) -> Unit = { source ->
        val updated = viewModel.applyCaptionAnimationToAll(source)
        if (updated > 0) {
            scope.launch {
                val res = snackbarHostState.showSnackbar(
                    message = "Applied ${source.entranceAnimation.displayName}/${source.exitAnimation.displayName} to $updated captions",
                    actionLabel = "UNDO",
                    duration = SnackbarDuration.Long
                )
                if (res == SnackbarResult.ActionPerformed) {
                    viewModel.undo()
                }
            }
        }
    }

    BackHandler {
        when {
            showRadialMenu -> showRadialMenu = false
            showTransitionPickerModal -> showTransitionPickerModal = false
            showVisualFilterGallery -> showVisualFilterGallery = false
            showSmartToolsSheet -> showSmartToolsSheet = false
            showThumbnailDesigner -> showThumbnailDesigner = false
            showChapterMarkersSheet -> showChapterMarkersSheet = false
            showBrandKitSheet -> showBrandKitSheet = false
            addOnStoreCategory != null -> addOnStoreCategory = null
            showStudioHelpDirectory -> showStudioHelpDirectory = false
            state.showProCamera -> viewModel.closeProCamera()
            state.isSamplingChromaColor -> viewModel.cancelChromaColorSampling()
            state.activeInspector != InspectorTab.NONE -> viewModel.closeInspector()
            else -> {
                viewModel.pausePlayback()
                viewModel.saveNow()
                onNavigateBack()
            }
        }
    }

    val onImportFontAction: () -> Unit = {
        pickFontFile.launch(
            arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
        )
    }
    val onImportCubeLutAction: () -> Unit = {
        pickCubeLutFile.launch(arrayOf("text/plain", "application/octet-stream", "*/*"))
    }
    val onImportSrtAction: () -> Unit = {
        pickSrtFile.launch(arrayOf("application/x-subrip", "text/plain", "*/*"))
    }
    val onExportSrtAction: () -> Unit = {
        val safeName = state.projectTitle.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "lumacut" }
        createSrtFile.launch("${safeName}_captions.srt")
    }
    val onPickCutoutBgAction: () -> Unit = {
        pickCutoutBackgroundPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
        ) {
            val isLandscape = maxWidth > maxHeight

            if (isLandscape) {
                KineMasterLandscapeWorkspace(
                    state = state,
                    isTimelineExpanded = state.isTimelineExpanded,
                    onToggleTimelineExpanded = { viewModel.toggleTimelineExpanded() },
                    onSwitchToPortrait = { onToggleOrientation(false) },
                    onNavigateBack = {
                        viewModel.pausePlayback()
                        viewModel.saveNow()
                        onNavigateBack()
                    },
                    onOpenSettings = onOpenSettings,
                    onJumpToStart = { viewModel.scrubTo(0L) },
                    onToggleMuteAllVideos = { viewModel.toggleMuteAllImportedVideos() },
                    onToggleRippleSync = { viewModel.toggleRippleSync() },
                    onUndo = { viewModel.undo() },
                    onRedo = { viewModel.redo() },
                    onSplit = { viewModel.splitSelectedAtPlayhead() },
                    onSplitAllTracks = { viewModel.splitAllTracksAtPlayhead() },
                    onDeleteSelected = { viewModel.deleteSelected() },
                    onTogglePlayPause = { viewModel.togglePlayPause() },
                    onOpenExport = { viewModel.openExportSheet() },
                    onPickMainMedia = {
                        pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    },
                    onPickOverlayImage = {
                        pickOverlayPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onPickOverlayVideo = {
                        pickOverlayVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    },
                    onAddTextOverlay = { viewModel.addTextOverlay() },
                    onAddFx = { type -> viewModel.addFxLayer(type, fullFrame = false) },
                    onOpenDoodle = { viewModel.openInspector(InspectorTab.DOODLE) },
                    onOpenCutout = { viewModel.openInspector(InspectorTab.CUTOUT) },
                    onOpenCaptions = { viewModel.openInspector(InspectorTab.CAPTIONS) },
                    onOpenLocalTts = { showLocalTtsSheet = true },
                    onOpenSmartTools = { showSmartToolsSheet = true },
                    onPickAudio = { pickAudioFile.launch(arrayOf("audio/*")) },
                    onToggleVoiceover = onToggleVoiceover,
                    onOpenCamera = { viewModel.openProCamera() },
                    onSelectInspectorTab = { tab -> viewModel.openInspector(tab) },
                    onReturnToWheel = { viewModel.closeInspector() },
                    previewContent = { mod ->
                        PreviewStage(
                            aspectRatio = state.aspectRatio,
                            timeline = state.timeline,
                            playheadMs = state.playheadMs,
                            isPlaying = state.isPlaying,
                            seekNonce = state.seekNonce,
                            selection = state.selection,
                            availableFonts = fonts,
                            snapGuideX = state.snapGuideX,
                            snapGuideY = state.snapGuideY,
                            textMotionReplayNonce = state.textMotionReplayNonce,
                            showScopes = state.showVideoScopes,
                            scopeMode = state.scopeMode,
                            onToggleScopeMode = { viewModel.setScopeMode(it) },
                            isSamplingChromaColor = state.isSamplingChromaColor,
                            showCropGuide = state.activeInspector == InspectorTab.TRANSFORM_CROP,
                            isDoodleMode = state.activeInspector == InspectorTab.DOODLE,
                            doodleBrush = doodleBrush,
                            compareBeforeAfter = state.compareBeforeAfter,
                            useProxiesForPreview = state.useProxiesForPreview,
                            isGeneratingProxy = state.proxyGeneratingIds.isNotEmpty(),
                            onToggleProxyPreview = { viewModel.toggleProxyPreview() },
                            onCommitDoodleStroke = { viewModel.addDoodleStroke(it) },
                            onSampledChromaColor = { viewModel.applySampledChromaColor(it) },
                            onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                            onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                            onSelectFx = { viewModel.selectFxLayer(it) },
                            onUpdateFxRegion = { id, cx, cy, w, h -> viewModel.updateFxRegionLive(id, cx, cy, w, h) },
                            onClearSelection = { viewModel.selectItem(SelectedItem.None) },
                            onBeginOverlayGesture = { viewModel.beginOverlayGesture() },
                            onTransformOverlay = { id, dx, dy, s, r -> viewModel.transformOverlayLive(id, dx, dy, s, r) },
                            onEndOverlayGesture = { viewModel.endOverlayGesture() },
                            onDeleteOverlay = {
                                viewModel.selectItem(SelectedItem.OverlayItem(it))
                                viewModel.deleteSelected()
                            },
                            onQuickImportVideo = {
                                pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                            onQuickImportPhoto = {
                                pickMainPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            previewFilterPreset = state.previewFilterPreset,
                            previewFxType = state.previewFxType,
                            previewTransitionType = state.previewTransitionType,
                            previewTitleSpec = state.previewTitleSpec,
                            onVideoClockSample = { cid, pos, buf ->
                                viewModel.reportVideoPlaybackClock(cid, pos, buf)
                            },
                            modifier = mod
                        )
                    },
                    dockedInspectorContent = {
                        ActiveInspectorHost(
                            state = state,
                            fonts = fonts,
                            viewModel = viewModel,
                            compactDocked = true,
                            doodleBrush = doodleBrush,
                            onUpdateDoodleBrush = { doodleBrush = it },
                            onOpenVisualFilterGallery = { showVisualFilterGallery = true },
                            onImportFont = onImportFontAction,
                            onImportCubeLut = onImportCubeLutAction,
                            onImportSrt = onImportSrtAction,
                            onExportSrt = onExportSrtAction,
                            onPickCutoutBackground = onPickCutoutBgAction,
                            onToggleVoiceover = onToggleVoiceover,
                            onToggleOfflineMic = onToggleOfflineMic,
                            onDeleteAllCaptions = onDeleteAllCaptionsWithUndo,
                            onApplyCaptionSizeToAll = onApplyCaptionSizeToAllWithUndo,
                            onApplyCaptionAnimationToAll = onApplyCaptionAnimationToAllWithUndo,
                            activeAiProviderBadge = aiCredState.activeBadgeFor(com.example.ai.AiFeatureSlot.CAPTIONS),
                            activeAssistantBadge = aiCredState.activeBadgeFor(com.example.ai.AiFeatureSlot.ASSISTANT),
                            requiresGoogleSignInForCloud = requiresGoogleSignInForCloud,
                            onGoogleSignIn = {
                                val act = context.findHostActivity()
                                if (act != null) authManager.signInWithGoogle(act, scope)
                                else aiSetupSheetTab = 0
                            },
                            onOpenLocalTtsStudio = { showLocalTtsSheet = true },
                            onOpenAiLoginSetup = { aiSetupSheetTab = 0 },
                            onOpenOfflineModelsSetup = { aiSetupSheetTab = 1 },
                            installedPackIds = installedPackIds,
                            onOpenAddOnStore = { addOnStoreCategory = it },
                            onOpenTransitionPickerModal = { showTransitionPickerModal = true }
                        )
                    },
                    timelineContent = { mod ->
                        MultilayerTimeline(
                            timeline = state.timeline,
                            playheadMs = state.playheadMs,
                            isPlaying = state.isPlaying,
                            zoom = state.timelineZoom,
                            zoomState = state.zoomState,
                            snapGuideLabel = state.snapGuideLabel,
                            selection = state.selection,
                            onSeek = { viewModel.scrubTo(it) },
                            onScaleZoom = { viewModel.scaleTimelineZoomBy(it) },
                            onViewportWidthMeasured = { viewModel.updateTimelineViewportWidth(it) },
                            onToggleVideoTrackLock = { viewModel.toggleVideoTrackLock() },
                            onToggleVideoTrackSolo = { viewModel.toggleVideoTrackSolo() },
                            onToggleOverlayTrackLock = { viewModel.toggleOverlayTrackLock() },
                            onToggleAudioTrackLock = { viewModel.toggleAudioTrackLock() },
                            onToggleAudioTrackSolo = { viewModel.toggleAudioTrackSolo() },
                            onPauseForScrub = { viewModel.pausePlayback() },
                            onSelectMainClip = { viewModel.selectItem(SelectedItem.MainClipItem(it)) },
                            onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                            onSelectAudio = { viewModel.selectItem(SelectedItem.AudioItem(it)) },
                            onSelectTransition = { clipId ->
                                viewModel.selectItem(SelectedItem.TransitionItem(clipId), InspectorTab.NONE)
                                showTransitionPickerModal = true
                            },
                            onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                            onSelectFx = { viewModel.selectFxLayer(it) },
                            onTrimMainClip = { id, ds, de -> viewModel.trimMainClip(id, ds, de) },
                            onTrimMainClipFinished = { viewModel.breakHistoryCoalescing() },
                            onTrimMainClipToPlayhead = { trimStart -> viewModel.trimMainClipToPlayhead(trimStart) },
                            onTrimOverlay = { id, s, d -> viewModel.trimOverlayTiming(id, s, d) },
                            onTrimAudio = { id, dt, ts, te -> viewModel.trimAudioClip(id, dt, ts, te) },
                            onMoveCaption = { id, s, e -> viewModel.moveOrTrimCaption(id, s, e) },
                            onMoveFx = { id, s, d -> viewModel.moveOrTrimFxLayer(id, s, d) },
                            modifier = mod
                        )
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg)
                ) {
                    // 1. Decluttered Studio Top Bar with Studio Overflow Menu
                    CompactStudioTopBar(
                        title = state.projectTitle,
                        aspectRatioLabel = state.aspectRatio.label,
                        canUndo = state.canUndo,
                        canRedo = state.canRedo,
                        undoLabel = state.history.undoLabel,
                        redoLabel = state.history.redoLabel,
                        historyCount = state.history.totalCount,
                        isImporting = state.isImporting,
                        activeQueueCount = activeQueueCount,
                        workspaceLayoutLabel = workspaceLayout.label,
                        isMcpRunning = mcpStatus.isRunning,
                        installedAddOnCount = installedPackIds.size,
                        onBack = {
                            viewModel.pausePlayback()
                            viewModel.saveNow()
                            onNavigateBack()
                        },
                        onEditTitle = { showRenameDialog = true },
                        onToggleAspect = { viewModel.openInspector(InspectorTab.CANVAS) },
                        onSwitchToLandscape = { onToggleOrientation(true) },
                        onCycleWorkspaceLayout = {
                            workspaceLayout = workspaceLayout.next()
                            customMonitorRatio = when (workspaceLayout) {
                                WorkspaceLayoutMode.BALANCED -> 0.48f
                                WorkspaceLayoutMode.MONITOR_FOCUS -> 0.62f
                                WorkspaceLayoutMode.TIMELINE_FOCUS -> 0.34f
                                WorkspaceLayoutMode.TIMELINE_TOP -> 0.46f
                            }
                        },
                        onOpenProCamera = { viewModel.openProCamera() },
                        onOpenRenderQueue = { showRenderQueueSheet = true },
                        onOpenYouTube = {
                            youtubeUploadUri = null
                            youtubeUploadTitle = state.projectTitle
                            youtubeSheetTab = 0
                        },
                        onOpenAutomationConsole = { showAutomationConsole = true },
                        onOpenAddOnStore = { addOnStoreCategory = AddOnCategory.ALL },
                        onOpenStudioHelp = { showStudioHelpDirectory = true },
                        onOpenSettings = onOpenSettings,
                        onSavePortableProject = onSavePortableProjectAction,
                        onOpenPortableProject = onOpenPortableProjectAction,
                        onUndo = { viewModel.undo() },
                        onRedo = { viewModel.redo() },
                        onOpenHistory = { viewModel.openHistorySheet() },
                        onExport = { viewModel.openExportSheet() }
                    )

                    // Compact LumaCut Pro Workspace Mode Switcher (Edit | Color | VFX | Audio | Deliver)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioSlate)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val activeMode = when {
                            state.showExportSheet -> "Deliver"
                            state.activeInspector == InspectorTab.ADJUST || state.activeInspector == InspectorTab.FILTERS -> "Color"
                            state.activeInspector == InspectorTab.VISUAL_FX || state.activeInspector == InspectorTab.MASK -> "VFX"
                            state.activeInspector == InspectorTab.AUDIO -> "Audio"
                            else -> "Edit"
                        }
                        listOf(
                            "Edit" to { viewModel.openInspector(InspectorTab.NONE) },
                            "Color" to { viewModel.openInspector(InspectorTab.ADJUST) },
                            "VFX" to { viewModel.openInspector(InspectorTab.VISUAL_FX) },
                            "Audio" to { viewModel.openInspector(InspectorTab.AUDIO) },
                            "Deliver" to { viewModel.openExportSheet() }
                        ).forEach { (label, onSelect) ->
                            val isSelected = activeMode == label
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) InspectorCharcoal else Color.Transparent)
                                    .clickable(onClick = onSelect)
                                    .padding(vertical = 5.dp)
                                    .testTag("workspace_pill_${label.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSelected) ChalkWhite else SilverMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Box(
                                    modifier = Modifier
                                        .width(24.dp)
                                        .height(2.dp)
                                        .background(if (isSelected) CinemaAmber else Color.Transparent)
                                )
                            }
                        }
                    }

                    // 2. Resizable Adaptive Vertical Workspace
                    val clampedRatio = customMonitorRatio.coerceIn(0.28f, 0.68f)
                    val monitorWeight = if (state.activeInspector == InspectorTab.NONE) {
                        clampedRatio
                    } else {
                        (clampedRatio * 0.72f).coerceIn(0.24f, 0.46f)
                    }
                    val timelineWeight = if (state.activeInspector == InspectorTab.NONE) {
                        (1f - clampedRatio).coerceIn(0.32f, 0.72f)
                    } else {
                        ((1f - clampedRatio) * 0.72f).coerceIn(0.26f, 0.48f)
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (workspaceLayout == WorkspaceLayoutMode.TIMELINE_TOP) {
                            MultilayerTimeline(
                                timeline = state.timeline,
                                playheadMs = state.playheadMs,
                                isPlaying = state.isPlaying,
                                zoom = state.timelineZoom,
                                zoomState = state.zoomState,
                                snapGuideLabel = state.snapGuideLabel,
                                selection = state.selection,
                                onSeek = { viewModel.scrubTo(it) },
                                onScaleZoom = { viewModel.scaleTimelineZoomBy(it) },
                                onViewportWidthMeasured = { viewModel.updateTimelineViewportWidth(it) },
                                onToggleVideoTrackLock = { viewModel.toggleVideoTrackLock() },
                                onToggleVideoTrackSolo = { viewModel.toggleVideoTrackSolo() },
                                onToggleOverlayTrackLock = { viewModel.toggleOverlayTrackLock() },
                                onToggleAudioTrackLock = { viewModel.toggleAudioTrackLock() },
                                onToggleAudioTrackSolo = { viewModel.toggleAudioTrackSolo() },
                                onPauseForScrub = { viewModel.pausePlayback() },
                                onSelectMainClip = { viewModel.selectItem(SelectedItem.MainClipItem(it)) },
                                onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                                onSelectAudio = { viewModel.selectItem(SelectedItem.AudioItem(it)) },
                                onSelectTransition = { clipId ->
                                    viewModel.selectItem(SelectedItem.TransitionItem(clipId), InspectorTab.NONE)
                                    showTransitionPickerModal = true
                                },
                                onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                                onSelectFx = { viewModel.selectFxLayer(it) },
                                onTrimMainClip = { id, ds, de -> viewModel.trimMainClip(id, ds, de) },
                                onTrimMainClipFinished = { viewModel.breakHistoryCoalescing() },
                                onTrimMainClipToPlayhead = { trimStart -> viewModel.trimMainClipToPlayhead(trimStart) },
                                onTrimOverlay = { id, s, d -> viewModel.trimOverlayTiming(id, s, d) },
                                onTrimAudio = { id, dt, ts, te -> viewModel.trimAudioClip(id, dt, ts, te) },
                                onMoveCaption = { id, s, e -> viewModel.moveOrTrimCaption(id, s, e) },
                                onMoveFx = { id, s, d -> viewModel.moveOrTrimFxLayer(id, s, d) },
                                modifier = Modifier.weight(timelineWeight)
                            )
                        } else {
                            Box(modifier = Modifier.weight(monitorWeight).fillMaxWidth()) {
                                PreviewStage(
                                    aspectRatio = state.aspectRatio,
                                    timeline = state.timeline,
                                    playheadMs = state.playheadMs,
                                    isPlaying = state.isPlaying,
                                    seekNonce = state.seekNonce,
                                    selection = state.selection,
                                    availableFonts = fonts,
                                    snapGuideX = state.snapGuideX,
                                    snapGuideY = state.snapGuideY,
                                    textMotionReplayNonce = state.textMotionReplayNonce,
                                    showScopes = state.showVideoScopes,
                                    scopeMode = state.scopeMode,
                                    onToggleScopeMode = { viewModel.setScopeMode(it) },
                                    isSamplingChromaColor = state.isSamplingChromaColor,
                                    showCropGuide = state.activeInspector == InspectorTab.TRANSFORM_CROP,
                                    isDoodleMode = state.activeInspector == InspectorTab.DOODLE,
                                    doodleBrush = doodleBrush,
                                    compareBeforeAfter = state.compareBeforeAfter,
                                    useProxiesForPreview = state.useProxiesForPreview,
                                    isGeneratingProxy = state.proxyGeneratingIds.isNotEmpty(),
                                    onToggleProxyPreview = { viewModel.toggleProxyPreview() },
                                    onCommitDoodleStroke = { viewModel.addDoodleStroke(it) },
                                    onSampledChromaColor = { viewModel.applySampledChromaColor(it) },
                                    onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                                    onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                                    onSelectFx = { viewModel.selectFxLayer(it) },
                                    onUpdateFxRegion = { id, cx, cy, w, h -> viewModel.updateFxRegionLive(id, cx, cy, w, h) },
                                    onClearSelection = { viewModel.selectItem(SelectedItem.None) },
                                    onBeginOverlayGesture = { viewModel.beginOverlayGesture() },
                                    onTransformOverlay = { id, dx, dy, s, r -> viewModel.transformOverlayLive(id, dx, dy, s, r) },
                                    onEndOverlayGesture = { viewModel.endOverlayGesture() },
                                    onDeleteOverlay = {
                                        viewModel.selectItem(SelectedItem.OverlayItem(it))
                                        viewModel.deleteSelected()
                                    },
                                    onQuickImportVideo = {
                                        pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    onQuickImportPhoto = {
                                        pickMainPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    previewFilterPreset = state.previewFilterPreset,
                                    previewFxType = state.previewFxType,
                                    previewTransitionType = state.previewTransitionType,
                                    previewTitleSpec = state.previewTitleSpec,
                                    onVideoClockSample = { cid, pos, buf ->
                                        viewModel.reportVideoPlaybackClock(cid, pos, buf)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (state.timeline.mainClips.isNotEmpty()) {
                                    Surface(
                                        color = if (state.compareBeforeAfter) CinemaAmber else StudioSlate.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 8.dp, end = 8.dp)
                                            .clickable { viewModel.toggleCompareBeforeAfter() }
                                            .testTag("toggle_before_after_compare")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Compare,
                                                contentDescription = "Toggle Before and After Split Comparison",
                                                tint = if (state.compareBeforeAfter) OnAmber else ChalkWhite,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (state.compareBeforeAfter) "Split ON" else "Compare",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (state.compareBeforeAfter) OnAmber else ChalkWhite
                                            )
                                        }
                                    }
                                }
                                // Floating "Full / Rotate" pill bottom-right (matching portrait editor screenshot)
                                Surface(
                                    color = StudioSlate.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(start = 10.dp, bottom = 10.dp)
                                        .border(1.dp, BorderHairline, RoundedCornerShape(999.dp))
                                        .clickable { onToggleOrientation(true) }
                                        .testTag("portrait_rotate_landscape_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ScreenRotation,
                                            contentDescription = "Switch to Landscape Wheel Mode",
                                            tint = ChalkWhite,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Full",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ChalkWhite
                                        )
                                    }
                                }
                                if (hasRadialSelection) {
                                    RadialMenuTriggerButton(
                                        selectedClipName = radialClipTitle,
                                        isOpen = showRadialMenu,
                                        onClick = { showRadialMenu = !showRadialMenu },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 10.dp, bottom = 10.dp)
                                    )
                                }
                            }
                        }

                        WorkspaceSplitDivider(
                            currentPresetLabel = workspaceLayout.label,
                            onDragDeltaRatio = { delta ->
                                val signedDelta = if (workspaceLayout == WorkspaceLayoutMode.TIMELINE_TOP) -delta else delta
                                customMonitorRatio = (customMonitorRatio + signedDelta).coerceIn(0.28f, 0.68f)
                            },
                            onCyclePreset = {
                                workspaceLayout = workspaceLayout.next()
                                customMonitorRatio = when (workspaceLayout) {
                                    WorkspaceLayoutMode.BALANCED -> 0.48f
                                    WorkspaceLayoutMode.MONITOR_FOCUS -> 0.62f
                                    WorkspaceLayoutMode.TIMELINE_FOCUS -> 0.34f
                                    WorkspaceLayoutMode.TIMELINE_TOP -> 0.46f
                                }
                            }
                        )

                        TransportControlBar(
                            playheadMs = state.playheadMs,
                            totalDurationMs = state.timeline.totalDurationMs,
                            isPlaying = state.isPlaying,
                            zoomState = state.zoomState,
                            magneticSnapEnabled = state.timeline.magneticSnapEnabled,
                            rippleSyncEnabled = state.timeline.rippleSyncEnabled,
                            showScopes = state.showVideoScopes,
                            hasAudioBeats = state.timeline.audioClips.any { it.timelineBeatPositionsMs().isNotEmpty() },
                            muteAllImportedVideos = state.timeline.muteAllImportedVideos,
                            onTogglePlay = { viewModel.togglePlayPause() },
                            onStepBack = { viewModel.stepFrame(-100L) },
                            onStepForward = { viewModel.stepFrame(100L) },
                            onSnapPrevBeat = { viewModel.snapPlayheadToBeat(next = false) },
                            onSnapNextBeat = { viewModel.snapPlayheadToBeat(next = true) },
                            onToggleScopes = { viewModel.toggleVideoScopes() },
                            onToggleMuteAllVideos = { viewModel.toggleMuteAllImportedVideos() },
                            onToggleMagneticSnap = { viewModel.toggleMagneticSnap() },
                            onToggleRippleSync = { viewModel.toggleRippleSync() },
                            onQuickSplit = { viewModel.splitSelectedAtPlayhead() },
                            onSplitAllTracks = { viewModel.splitAllTracksAtPlayhead() },
                            onZoomOut = { viewModel.zoomTimelineOut() },
                            onZoomIn = { viewModel.zoomTimelineIn() },
                            onZoomNormalizedSlider = { viewModel.setTimelineZoomNormalized(it) },
                            onFitTimeline = { viewModel.fitTimelineToView() }
                        )

                        if (workspaceLayout == WorkspaceLayoutMode.TIMELINE_TOP) {
                            Box(modifier = Modifier.weight(monitorWeight).fillMaxWidth()) {
                                PreviewStage(
                                    aspectRatio = state.aspectRatio,
                                    timeline = state.timeline,
                                    playheadMs = state.playheadMs,
                                    isPlaying = state.isPlaying,
                                    seekNonce = state.seekNonce,
                                    selection = state.selection,
                                    availableFonts = fonts,
                                    snapGuideX = state.snapGuideX,
                                    snapGuideY = state.snapGuideY,
                                    textMotionReplayNonce = state.textMotionReplayNonce,
                                    showScopes = state.showVideoScopes,
                                    scopeMode = state.scopeMode,
                                    onToggleScopeMode = { viewModel.setScopeMode(it) },
                                    isSamplingChromaColor = state.isSamplingChromaColor,
                                    showCropGuide = state.activeInspector == InspectorTab.TRANSFORM_CROP,
                                    isDoodleMode = state.activeInspector == InspectorTab.DOODLE,
                                    doodleBrush = doodleBrush,
                                    compareBeforeAfter = state.compareBeforeAfter,
                                    useProxiesForPreview = state.useProxiesForPreview,
                                    isGeneratingProxy = state.proxyGeneratingIds.isNotEmpty(),
                                    onToggleProxyPreview = { viewModel.toggleProxyPreview() },
                                    onCommitDoodleStroke = { viewModel.addDoodleStroke(it) },
                                    onSampledChromaColor = { viewModel.applySampledChromaColor(it) },
                                    onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                                    onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                                    onSelectFx = { viewModel.selectFxLayer(it) },
                                    onUpdateFxRegion = { id, cx, cy, w, h -> viewModel.updateFxRegionLive(id, cx, cy, w, h) },
                                    onClearSelection = { viewModel.selectItem(SelectedItem.None) },
                                    onBeginOverlayGesture = { viewModel.beginOverlayGesture() },
                                    onTransformOverlay = { id, dx, dy, s, r -> viewModel.transformOverlayLive(id, dx, dy, s, r) },
                                    onEndOverlayGesture = { viewModel.endOverlayGesture() },
                                    onDeleteOverlay = {
                                        viewModel.selectItem(SelectedItem.OverlayItem(it))
                                        viewModel.deleteSelected()
                                    },
                                    onQuickImportVideo = {
                                        pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    },
                                    onQuickImportPhoto = {
                                        pickMainPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                    previewFilterPreset = state.previewFilterPreset,
                                    previewFxType = state.previewFxType,
                                    previewTransitionType = state.previewTransitionType,
                                    previewTitleSpec = state.previewTitleSpec,
                                    onVideoClockSample = { cid, pos, buf ->
                                        viewModel.reportVideoPlaybackClock(cid, pos, buf)
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (hasRadialSelection) {
                                    RadialMenuTriggerButton(
                                        selectedClipName = radialClipTitle,
                                        isOpen = showRadialMenu,
                                        onClick = { showRadialMenu = !showRadialMenu },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 10.dp, bottom = 10.dp)
                                    )
                                }
                            }
                        } else {
                            // Inline CapCut-style Track Quick Strip: Mute / Turn on + Cover + Add Subtitle + Add Clip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianBg)
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (state.timeline.muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.2f) else StudioSlate)
                                        .border(
                                            1.dp,
                                            if (state.timeline.muteAllImportedVideos) ErrorCrimson else BorderHairline,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable { viewModel.toggleMuteAllImportedVideos() }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                        .testTag("inline_track_mute_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (state.timeline.muteAllImportedVideos) Icons.AutoMirrored.Filled.VolumeOff
                                        else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Mute or unmute video clips",
                                        tint = if (state.timeline.muteAllImportedVideos) ErrorCrimson else ChalkWhite,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = if (state.timeline.muteAllImportedVideos) "Turn on" else "Mute",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.timeline.muteAllImportedVideos) ErrorCrimson else ChalkWhite
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StudioSlate)
                                        .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { showThumbnailDesigner = true }
                                        .padding(horizontal = 9.dp, vertical = 5.dp)
                                        .testTag("inline_track_cover_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Image,
                                        contentDescription = "Edit Cover Thumbnail",
                                        tint = ChalkWhite,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Cover",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChalkWhite
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(StudioSlate)
                                        .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { viewModel.openInspector(InspectorTab.CAPTIONS) }
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Subtitles,
                                        contentDescription = "Add Subtitle",
                                        tint = SilverMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "+ Subtitle",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SilverMuted
                                    )
                                }

                                if (state.timeline.captions.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ErrorCrimson.copy(alpha = 0.16f))
                                            .border(1.dp, ErrorCrimson.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                            .clickable { onDeleteAllCaptionsWithUndo() }
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                            .testTag("timeline_clear_all_captions_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete all captions",
                                            tint = ErrorCrimson,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Clear (${state.timeline.captions.size})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ErrorCrimson
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(ChalkWhite)
                                        .clickable {
                                            pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                        }
                                        .testTag("inline_timeline_add_clip_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add video or photo clip",
                                        tint = ObsidianBg,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            MultilayerTimeline(
                                timeline = state.timeline,
                                playheadMs = state.playheadMs,
                                isPlaying = state.isPlaying,
                                zoom = state.timelineZoom,
                                zoomState = state.zoomState,
                                snapGuideLabel = state.snapGuideLabel,
                                selection = state.selection,
                                onSeek = { viewModel.scrubTo(it) },
                                onScaleZoom = { viewModel.scaleTimelineZoomBy(it) },
                                onViewportWidthMeasured = { viewModel.updateTimelineViewportWidth(it) },
                                onToggleVideoTrackLock = { viewModel.toggleVideoTrackLock() },
                                onToggleVideoTrackSolo = { viewModel.toggleVideoTrackSolo() },
                                onToggleOverlayTrackLock = { viewModel.toggleOverlayTrackLock() },
                                onToggleAudioTrackLock = { viewModel.toggleAudioTrackLock() },
                                onToggleAudioTrackSolo = { viewModel.toggleAudioTrackSolo() },
                                onPauseForScrub = { viewModel.pausePlayback() },
                                onSelectMainClip = { viewModel.selectItem(SelectedItem.MainClipItem(it)) },
                                onSelectOverlay = { viewModel.selectItem(SelectedItem.OverlayItem(it)) },
                                onSelectAudio = { viewModel.selectItem(SelectedItem.AudioItem(it)) },
                                onSelectTransition = { clipId ->
                                    viewModel.selectItem(SelectedItem.TransitionItem(clipId), InspectorTab.NONE)
                                    showTransitionPickerModal = true
                                },
                                onSelectCaption = { viewModel.selectItem(SelectedItem.CaptionItem(it), InspectorTab.CAPTIONS) },
                                onSelectFx = { viewModel.selectFxLayer(it) },
                                onTrimMainClip = { id, ds, de -> viewModel.trimMainClip(id, ds, de) },
                                onTrimMainClipFinished = { viewModel.breakHistoryCoalescing() },
                                onTrimMainClipToPlayhead = { trimStart -> viewModel.trimMainClipToPlayhead(trimStart) },
                                onTrimOverlay = { id, s, d -> viewModel.trimOverlayTiming(id, s, d) },
                                onTrimAudio = { id, dt, ts, te -> viewModel.trimAudioClip(id, dt, ts, te) },
                                onMoveCaption = { id, s, e -> viewModel.moveOrTrimCaption(id, s, e) },
                                onMoveFx = { id, s, d -> viewModel.moveOrTrimFxLayer(id, s, d) },
                                modifier = Modifier.weight(timelineWeight)
                            )
                        }

                        AnimatedVisibility(
                            visible = state.activeInspector != InspectorTab.NONE,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column {
                                HorizontalDivider(color = BorderHairline)
                                ActiveInspectorHost(
                                    state = state,
                                    fonts = fonts,
                                    viewModel = viewModel,
                                    compactDocked = false,
                                    doodleBrush = doodleBrush,
                                    onUpdateDoodleBrush = { doodleBrush = it },
                                    onOpenVisualFilterGallery = { showVisualFilterGallery = true },
                                    onImportFont = onImportFontAction,
                                    onImportCubeLut = onImportCubeLutAction,
                                    onImportSrt = onImportSrtAction,
                                    onExportSrt = onExportSrtAction,
                                    onPickCutoutBackground = onPickCutoutBgAction,
                                    onToggleVoiceover = onToggleVoiceover,
                                    onToggleOfflineMic = onToggleOfflineMic,
                                    onDeleteAllCaptions = onDeleteAllCaptionsWithUndo,
                                    onApplyCaptionSizeToAll = onApplyCaptionSizeToAllWithUndo,
                                    onApplyCaptionAnimationToAll = onApplyCaptionAnimationToAllWithUndo,
                                    activeAiProviderBadge = aiCredState.activeBadgeFor(com.example.ai.AiFeatureSlot.CAPTIONS),
                                    activeAssistantBadge = aiCredState.activeBadgeFor(com.example.ai.AiFeatureSlot.ASSISTANT),
                                    requiresGoogleSignInForCloud = requiresGoogleSignInForCloud,
                                    onGoogleSignIn = {
                                        val act = context.findHostActivity()
                                        if (act != null) authManager.signInWithGoogle(act, scope)
                                        else aiSetupSheetTab = 0
                                    },
                                    onOpenLocalTtsStudio = { showLocalTtsSheet = true },
                                    onOpenAiLoginSetup = { aiSetupSheetTab = 0 },
                                    onOpenOfflineModelsSetup = { aiSetupSheetTab = 1 },
                                    installedPackIds = installedPackIds,
                                    onOpenAddOnStore = { addOnStoreCategory = it },
                                    onOpenTransitionPickerModal = { showTransitionPickerModal = true }
                                )
                            }
                        }
                    }

                    // 3. Contextual Studio Bottom Tool Rail
                    HorizontalDivider(color = BorderHairline)
                    ContextualToolRail(
                        state = state,
                        onOpenProCamera = { viewModel.openProCamera() },
                        onImportVideo = {
                            pickMainVideos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onImportPhoto = {
                            pickMainPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportOverlayPhoto = {
                            pickOverlayPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onImportOverlayVideo = {
                            pickOverlayVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onAddText = { viewModel.addTextOverlay() },
                        onImportAudio = { pickAudioFile.launch(arrayOf("audio/*")) },
                        onOpenInspector = { viewModel.openInspector(it) },
                        onOpenTransitions = { showTransitionPickerModal = true },
                        onOpenVisualFilterGallery = { showVisualFilterGallery = true },
                        onOpenSmartTools = { showSmartToolsSheet = true },
                        onOpenThumbnailDesigner = { showThumbnailDesigner = true },
                        onOpenChapters = { showChapterMarkersSheet = true },
                        onOpenBrandKit = {
                            brandKitInitialTab = 0
                            showBrandKitSheet = true
                        },
                        onOpenLogoStudio = {
                            brandKitInitialTab = 1
                            showBrandKitSheet = true
                        },
                        onInsertFreezeFrame = { viewModel.insertFreezeFrameAtPlayhead() },
                        onToggleReverseMainClip = { id -> viewModel.toggleReverseClip(id) },
                        onSplit = { viewModel.splitSelectedAtPlayhead() },
                        onDuplicate = { viewModel.duplicateSelected() },
                        onDelete = { viewModel.deleteSelected() },
                        onReorderMainClip = { id, left -> viewModel.reorderMainClip(id, left) },
                        onReorderOverlay = { id, up -> viewModel.reorderOverlayZ(id, up) },
                        onOpenLocalTts = { showLocalTtsSheet = true },
                        onOpenAutomationConsole = { showAutomationConsole = true },
                        onOpenAddOnStore = { addOnStoreCategory = AddOnCategory.ALL },
                        onOpenStudioHelp = { showStudioHelpDirectory = true },
                        onClearSelection = { viewModel.selectItem(SelectedItem.None, InspectorTab.NONE) }
                    )
                }
            }

            // Full-Screen Quick Radial Menu Overlay for Selected Clip
            EditorRadialMenuOverlay(
                visible = showRadialMenu && hasRadialSelection,
                selectedClipTitle = radialClipTitle,
                selectedClipSubtitle = radialClipSubtitle,
                canSplit = state.selection is SelectedItem.MainClipItem ||
                    state.selection is SelectedItem.OverlayItem ||
                    state.selection is SelectedItem.AudioItem,
                canDelete = hasRadialSelection,
                canTransition = state.timeline.mainClips.size >= 2,
                onAction = { action ->
                    showRadialMenu = false
                    when (action) {
                        RadialToolAction.SPLIT -> viewModel.splitSelectedAtPlayhead()
                        RadialToolAction.DUPLICATE -> viewModel.duplicateSelected()
                        RadialToolAction.DELETE -> viewModel.deleteSelected()
                        RadialToolAction.TRANSITION -> showTransitionPickerModal = true
                        RadialToolAction.TRIM -> viewModel.closeInspector()
                        RadialToolAction.AUDIO -> viewModel.openInspector(InspectorTab.AUDIO)
                        RadialToolAction.FILTERS -> viewModel.openInspector(InspectorTab.FILTERS)
                        RadialToolAction.SPEED -> viewModel.openInspector(InspectorTab.SPEED)
                    }
                },
                onDismiss = { showRadialMenu = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (state.showHistorySheet) {
        EditHistoryBottomSheet(
            history = state.history,
            onUndo = { viewModel.undo() },
            onRedo = { viewModel.redo() },
            onJumpToIndex = { idx -> viewModel.jumpToHistoryIndex(idx) },
            onClearHistory = { viewModel.clearHistory() },
            onSaveCheckpoint = { name, note -> viewModel.saveCheckpoint(name, note) },
            onRestoreCheckpoint = { id -> viewModel.restoreCheckpoint(id) },
            onDeleteCheckpoint = { id -> viewModel.deleteCheckpoint(id) },
            onDismiss = { viewModel.closeHistorySheet() }
        )
    }

    if (state.showExportSheet) {
        ExportBottomSheet(
            projectTitle = state.projectTitle,
            aspectRatio = state.aspectRatio,
            timeline = state.timeline,
            config = state.exportConfig,
            exportState = state.exportState,
            onUpdateConfig = { viewModel.updateExportConfig(it) },
            onApplyPreset = { targetRatio, targetConfig ->
                viewModel.updateAspectRatio(targetRatio)
                viewModel.updateExportConfig(targetConfig)
            },
            onStartExport = { viewModel.startMp4Export() },
            onQueueBackgroundExport = { viewModel.queueCurrentProjectForBackgroundExport() },
            onExportProjectBundle = {
                viewModel.exportProjectBundle { bundleFile ->
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            bundleFile
                        )
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "application/zip"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "${state.projectTitle} — LumaCut Project Backup")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Project Backup (.lumacut.zip)"))
                    }
                }
            },
            onImportProjectBundle = {
                pickProjectBundleZip.launch(arrayOf("application/zip", "application/octet-stream", "*/*"))
            },
            onUploadToYouTube = { uri, title ->
                viewModel.closeExportSheet()
                youtubeUploadUri = uri
                youtubeUploadTitle = title
                youtubeSheetTab = 1
            },
            onCancelExport = { viewModel.cancelMp4Export() },
            onDismiss = { viewModel.closeExportSheet() }
        )
    }

    if (showRenderQueueSheet) {
        RenderQueueBottomSheet(
            jobs = renderJobs,
            onCancelJob = { renderQueueManager.cancelJob(it) },
            onRetryJob = { renderQueueManager.retryJob(it) },
            onRemoveJob = { renderQueueManager.removeJob(it) },
            onClearFinished = { renderQueueManager.clearFinished() },
            onUploadToYouTube = { uri, title ->
                showRenderQueueSheet = false
                youtubeUploadUri = uri
                youtubeUploadTitle = title
                youtubeSheetTab = 1
            },
            onDismiss = { showRenderQueueSheet = false }
        )
    }

    aiSetupSheetTab?.let { tabIdx ->
        AiCaptionSetupBottomSheet(
            initialTab = tabIdx,
            onSelectLanguageAndTranscribeOffline = { lang ->
                viewModel.runOfflineVideoAutoCaptions(lang)
            },
            onDismiss = { aiSetupSheetTab = null }
        )
    }

    youtubeSheetTab?.let { tabIdx ->
        YouTubeStudioBottomSheet(
            initialTab = tabIdx,
            exportVideoUri = youtubeUploadUri,
            defaultExportTitle = youtubeUploadTitle.ifBlank { state.projectTitle },
            onImportedAsset = { asset -> viewModel.importYouTubeAssetToTimeline(asset) },
            onDismiss = { youtubeSheetTab = null }
        )
    }

    if (showLocalTtsSheet) {
        val captionsScript = remember(state.timeline.captions) {
            state.timeline.captions.sortedBy { it.startTimeMs }.joinToString(". ") { it.text.trim() }
        }
        LocalTtsStudioBottomSheet(
            initialScript = captionsScript,
            captionsScript = captionsScript,
            isSynthesizing = state.localTtsSynthesizing,
            errorMessage = state.localTtsError,
            hasTimelineClipForVoiceClone = state.timeline.mainClips.isNotEmpty() || state.timeline.audioClips.isNotEmpty(),
            onSynthesizeToTimeline = { script, lang, profile, pitch, speed ->
                viewModel.synthesizeLocalTtsToTimeline(
                    script = script,
                    languageDisplayName = lang,
                    profile = profile,
                    pitch = pitch,
                    speed = speed,
                    onComplete = { showLocalTtsSheet = false }
                )
            },
            onSynthesizeOnlineVoiceClone = { provider, voiceId, voiceLabel, script, lang, stability, similarity, speed ->
                viewModel.synthesizeOnlineVoiceCloneToTimeline(
                    provider = provider,
                    voiceId = voiceId,
                    voiceLabel = voiceLabel,
                    script = script,
                    languageDisplayName = lang,
                    stability = stability,
                    similarity = similarity,
                    speed = speed,
                    onComplete = { showLocalTtsSheet = false }
                )
            },
            onCloneVoiceFromTimelineClip = { provider, voiceName, onResult ->
                viewModel.cloneVoiceFromActiveTimelineClip(provider, voiceName, onResult)
            },
            onDismiss = { showLocalTtsSheet = false }
        )
    }

    if (showAutomationConsole) {
        AutomationConsoleBottomSheet(
            server = mcpServer,
            onDismiss = { showAutomationConsole = false }
        )
    }

    if (state.showProCamera) {
        ProCameraModal(
            createOutputFile = { viewModel.createProCameraOutputFile() },
            onCapturedVideo = { file, lut -> viewModel.importProCameraCapture(file, lut) },
            onDismiss = { viewModel.closeProCamera() }
        )
    }

    if (showTransitionPickerModal) {
        val selectedSeamId = (state.selection as? SelectedItem.TransitionItem)?.afterClipId
            ?: (state.selection as? SelectedItem.MainClipItem)?.clipId
            ?: state.timeline.mainClips.firstOrNull()?.id
        TransitionPickerModal(
            clips = state.timeline.mainClips,
            selectedClipId = selectedSeamId,
            installedPackIds = installedPackIds,
            onSelectSeamClip = { afterId ->
                viewModel.selectItem(SelectedItem.TransitionItem(afterId), InspectorTab.NONE)
            },
            onApplyTransition = { clipId, spec ->
                viewModel.updateTransition(clipId, spec.type, spec.durationMs, spec.easing)
                showTransitionPickerModal = false
            },
            onApplyToAllCuts = { spec ->
                viewModel.applyTransitionToAllCuts(spec.type, spec.durationMs, spec.easing)
                showTransitionPickerModal = false
            },
            onPreviewOnTimeline = { clipId ->
                showTransitionPickerModal = false
                viewModel.previewTransitionSeam(clipId)
            },
            onOpenAddOnStore = { category ->
                showTransitionPickerModal = false
                addOnStoreCategory = category
            },
            onPreviewTransition = { viewModel.setPreviewTransition(it) },
            onDismiss = {
                viewModel.setPreviewTransition(null)
                showTransitionPickerModal = false
            }
        )
    }

    addOnStoreCategory?.let { initialCat ->
        AddOnStoreSheet(
            packs = addOnPacks,
            initialCategory = initialCat,
            statusMessage = addOnStatusMessage,
            onDownloadPack = { packId -> addOnPackManager.downloadPack(packId) },
            onInstallAllInCategory = { category -> addOnPackManager.installAllInCategory(category) },
            onUninstallPack = { packId -> addOnPackManager.uninstallPack(packId) },
            onDismiss = { addOnStoreCategory = null }
        )
    }

    if (showStudioHelpDirectory) {
        StudioHelpDirectoryModal(
            onDismiss = { showStudioHelpDirectory = false }
        )
    }

    if (showVisualFilterGallery) {
        val activeRange = state.timeline.mainClipAt(state.playheadMs)
        val targetClip = state.selectedMainClip ?: activeRange?.clip ?: state.timeline.mainClips.firstOrNull()
        val localMs = if (activeRange != null && activeRange.clip.id == targetClip?.id) {
            (state.playheadMs - activeRange.startMs).coerceAtLeast(0L)
        } else {
            (targetClip?.durationMs ?: 0L) / 2L
        }
        VisualFilterGalleryModal(
            clip = targetClip,
            localTimelineMs = localMs,
            currentPreset = targetClip?.filterPreset ?: FilterPreset.ORIGINAL,
            currentIntensity = targetClip?.filterIntensity ?: 1f,
            installedPackIds = installedPackIds,
            onApplyFilter = { preset, intensity ->
                viewModel.updateSelectedFilter(preset, intensity)
                showVisualFilterGallery = false
            },
            onApplyToAllClips = { preset, intensity ->
                viewModel.updateSelectedFilter(preset, intensity)
                viewModel.applyFilterToAllClips()
                showVisualFilterGallery = false
            },
            onOpenAddOnStore = { category ->
                showVisualFilterGallery = false
                addOnStoreCategory = category
            },
            onPreviewFilter = { viewModel.setPreviewFilter(it) },
            onDismiss = {
                viewModel.setPreviewFilter(null)
                showVisualFilterGallery = false
            }
        )
    }

    if (showSmartToolsSheet) {
        SmartToolsStudioSheet(
            timeline = state.timeline,
            selectedMainClip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip,
            selectedOverlay = state.selectedOverlay,
            isProcessing = state.smartToolProcessing,
            statusMessage = state.smartToolStatus,
            onRunSilenceRemover = { clipId, db, minMs -> viewModel.runAutoSilenceRemover(clipId, db, minMs) },
            onRunBeatSync = { beatsPerCut -> viewModel.runAutoBeatSync(beatsPerCut) },
            onRunAutoReframe916 = { clipId, zoom -> viewModel.runAutoReframe916(clipId, zoom) },
            onRunMotionTrackOverlay = { ovId, ax, ay -> viewModel.runMotionTrackOverlay(ovId, ax, ay) },
            onToggleReverseClip = { clipId -> viewModel.toggleReverseClip(clipId) },
            onCreateCompoundClip = { viewModel.createCompoundClipGroup() },
            onUngroupCompoundClips = { viewModel.ungroupCompoundClips() },
            onUpdateSplitScreen = { layout, border -> viewModel.updateSplitScreenLayout(layout, border) },
            onRunColorMatch = { refId, tgtId -> viewModel.runColorMatch(refId, tgtId) },
            onDismiss = {
                viewModel.clearSmartToolStatus()
                showSmartToolsSheet = false
            }
        )
    }

    if (showThumbnailDesigner) {
        val activeRange = state.timeline.mainClipAt(state.playheadMs)
        val targetClip = state.selectedMainClip ?: activeRange?.clip ?: state.timeline.mainClips.firstOrNull()
        val localMs = if (activeRange != null && activeRange.clip.id == targetClip?.id) {
            (state.playheadMs - activeRange.startMs).coerceAtLeast(0L)
        } else {
            (targetClip?.durationMs ?: 0L) / 2L
        }
        ThumbnailDesignerSheet(
            clip = targetClip,
            localTimelineMs = localMs,
            projectTitle = state.projectTitle,
            onExportedMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { showThumbnailDesigner = false }
        )
    }

    if (showChapterMarkersSheet) {
        ChapterMarkersSheet(
            markers = state.timeline.chapterMarkers,
            playheadMs = state.playheadMs,
            onAddMarker = { title, timeMs, color -> viewModel.addChapterMarker(title, timeMs, color) },
            onDeleteMarker = { id -> viewModel.deleteChapterMarker(id) },
            onJumpToTimeMs = { timeMs ->
                viewModel.seekTo(timeMs)
                showChapterMarkersSheet = false
            },
            onDismiss = { showChapterMarkersSheet = false }
        )
    }

    if (showBrandKitSheet) {
        BrandKitSheet(
            initialConfig = brandKitConfig,
            availableFonts = fonts,
            initialTab = brandKitInitialTab,
            onSaveBrandKit = { updated -> BrandKitManager.save(context, updated) },
            onInsertStandaloneLogo = { cfg ->
                BrandKitManager.save(context, cfg)
                viewModel.insertStandaloneLogoOverlay(cfg)
                showBrandKitSheet = false
            },
            onInsertWatermark = { cfg ->
                BrandKitManager.save(context, cfg)
                viewModel.insertBrandKitWatermark(cfg)
                showBrandKitSheet = false
            },
            onInsertIntroCard = { cfg ->
                BrandKitManager.save(context, cfg)
                viewModel.insertBrandKitCard(cfg, isIntro = true)
                showBrandKitSheet = false
            },
            onInsertOutroCard = { cfg ->
                BrandKitManager.save(context, cfg)
                viewModel.insertBrandKitCard(cfg, isIntro = false)
                showBrandKitSheet = false
            },
            onDismiss = { showBrandKitSheet = false }
        )
    }

    if (showRenameDialog) {
        var draft by remember(state.projectTitle) { mutableStateOf(state.projectTitle) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = InspectorCharcoal,
            title = { Text("Project Title", color = ChalkWhite) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateProjectTitle(draft)
                        showRenameDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Cancel", color = SilverMuted)
                }
            }
        )
    }
}


@Composable
private fun TransportControlBar(
    playheadMs: Long,
    totalDurationMs: Long,
    isPlaying: Boolean,
    zoomState: TimelineZoomState,
    magneticSnapEnabled: Boolean,
    rippleSyncEnabled: Boolean,
    showScopes: Boolean,
    hasAudioBeats: Boolean,
    muteAllImportedVideos: Boolean,
    onTogglePlay: () -> Unit,
    onStepBack: () -> Unit,
    onStepForward: () -> Unit,
    onSnapPrevBeat: () -> Unit,
    onSnapNextBeat: () -> Unit,
    onToggleScopes: () -> Unit,
    onToggleMuteAllVideos: () -> Unit,
    onToggleMagneticSnap: () -> Unit,
    onToggleRippleSync: () -> Unit,
    onQuickSplit: () -> Unit,
    onSplitAllTracks: () -> Unit,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomNormalizedSlider: (Float) -> Unit,
    onFitTimeline: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(InspectorCharcoal)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Timecode readout
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = formatTimecode(playheadMs),
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber
            )
            Text(
                text = " / ${formatTimecode(totalDurationMs)}",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }

        // Playback controls
        IconButton(onClick = onStepBack, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.FastRewind, contentDescription = "Step back", tint = SilverMuted, modifier = Modifier.size(18.dp))
        }
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(CinemaAmber)
                .clickable { onTogglePlay() }
                .testTag("play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = OnAmber,
                modifier = Modifier.size(22.dp)
            )
        }
        IconButton(onClick = onStepForward, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.FastForward, contentDescription = "Step forward", tint = SilverMuted, modifier = Modifier.size(18.dp))
        }

        // Beat-Sync Navigation, Mute All Videos, Quick Split & Zoom (scrollable so buttons never clip on phones)
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasAudioBeats) {
                IconButton(
                    onClick = onSnapPrevBeat,
                    modifier = Modifier.size(32.dp).testTag("snap_prev_beat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Snap to previous audio beat",
                        tint = TrackAudioRose,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSnapNextBeat,
                    modifier = Modifier.size(32.dp).testTag("snap_next_beat_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Snap to next audio beat",
                        tint = TrackAudioRose,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.22f) else ActiveRail)
                    .border(
                        1.dp,
                        if (muteAllImportedVideos) ErrorCrimson else BorderHairline,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onToggleMuteAllVideos() }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("mute_all_videos_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (muteAllImportedVideos) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (muteAllImportedVideos) "Unmute all imported videos" else "Mute all imported videos",
                    tint = if (muteAllImportedVideos) ErrorCrimson else SilverMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (muteAllImportedVideos) "Muted" else "Mute",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (muteAllImportedVideos) ErrorCrimson else SilverMuted,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (magneticSnapEnabled) AmberContainer else ActiveRail)
                    .border(
                        1.dp,
                        if (magneticSnapEnabled) CinemaAmber else BorderHairline,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onToggleMagneticSnap() }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .testTag("magnetic_snap_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (magneticSnapEnabled) "Snap" else "Free",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (magneticSnapEnabled) CinemaAmber else SilverMuted,
                    maxLines = 1
                )
            }
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (rippleSyncEnabled) TrackOverlayEmerald.copy(alpha = 0.18f) else ActiveRail)
                    .border(
                        1.dp,
                        if (rippleSyncEnabled) TrackOverlayEmerald else BorderHairline,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { onToggleRippleSync() }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .testTag("ripple_sync_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (rippleSyncEnabled) Icons.Default.Link else Icons.Default.LinkOff,
                    contentDescription = if (rippleSyncEnabled) "Disable multi-track ripple sync" else "Enable multi-track ripple sync",
                    tint = if (rippleSyncEnabled) TrackOverlayEmerald else SilverMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (rippleSyncEnabled) "Sync" else "Unlinked",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (rippleSyncEnabled) TrackOverlayEmerald else SilverMuted,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.width(2.dp))
            IconButton(
                onClick = onToggleScopes,
                modifier = Modifier.size(32.dp).testTag("toggle_scopes_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ShowChart,
                    contentDescription = "Toggle Video Scopes",
                    tint = if (showScopes) CinemaAmber else SilverMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = onQuickSplit,
                modifier = Modifier.size(34.dp).testTag("transport_split_button")
            ) {
                Icon(Icons.Default.ContentCut, contentDescription = "Split at playhead", tint = CinemaAmber, modifier = Modifier.size(18.dp))
            }
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AmberContainer)
                    .border(1.dp, CinemaAmber, RoundedCornerShape(8.dp))
                    .clickable { onSplitAllTracks() }
                    .padding(horizontal = 7.dp, vertical = 6.dp)
                    .testTag("transport_split_all_button"),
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
                    color = CinemaAmber,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.size(28.dp).testTag("timeline_zoom_out_button")
            ) {
                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline", tint = SilverMuted, modifier = Modifier.size(16.dp))
            }
            Slider(
                value = zoomState.toNormalizedSlider(),
                onValueChange = onZoomNormalizedSlider,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber),
                modifier = Modifier.width(76.dp).testTag("timeline_zoom_slider")
            )
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.size(28.dp).testTag("timeline_zoom_in_button")
            ) {
                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline", tint = SilverMuted, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = onFitTimeline,
                modifier = Modifier.size(28.dp).testTag("timeline_zoom_fit_button")
            ) {
                Icon(Icons.Default.FitScreen, contentDescription = "Fit timeline to view", tint = CinemaAmber, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ActiveInspectorHost(
    state: EditorUiState,
    fonts: List<com.example.model.StudioFont>,
    viewModel: EditorViewModel,
    compactDocked: Boolean = false,
    doodleBrush: DoodleBrushState = DoodleBrushState(),
    onUpdateDoodleBrush: (DoodleBrushState) -> Unit = {},
    onOpenVisualFilterGallery: () -> Unit = {},
    onImportFont: () -> Unit,
    onImportCubeLut: () -> Unit,
    onImportSrt: () -> Unit,
    onExportSrt: () -> Unit,
    onPickCutoutBackground: () -> Unit,
    onToggleVoiceover: () -> Unit,
    onToggleOfflineMic: (String, CaptionOutputMode) -> Unit,
    onDeleteAllCaptions: () -> Unit = {},
    onApplyCaptionSizeToAll: (Float) -> Unit = {},
    onApplyCaptionAnimationToAll: (com.example.model.CaptionClip) -> Unit = {},
    activeAiProviderBadge: String,
    activeAssistantBadge: String = "Built-in Gemini",
    requiresGoogleSignInForCloud: Boolean = false,
    onGoogleSignIn: () -> Unit = {},
    onOpenLocalTtsStudio: () -> Unit = {},
    onOpenAiLoginSetup: () -> Unit,
    onOpenOfflineModelsSetup: () -> Unit,
    installedPackIds: Set<String> = emptySet(),
    onOpenAddOnStore: (AddOnCategory) -> Unit = {},
    onOpenTransitionPickerModal: () -> Unit = {}
) {
    when (state.activeInspector) {
        InspectorTab.FILTERS -> {
            val activeRange = state.timeline.mainClipAt(state.playheadMs)
            val clip = state.selectedMainClip ?: activeRange?.clip
            val localMs = if (activeRange != null && activeRange.clip.id == clip?.id) {
                (state.playheadMs - activeRange.startMs).coerceAtLeast(0L)
            } else {
                (clip?.durationMs ?: 0L) / 2L
            }
            FilterInspector(
                currentPreset = clip?.filterPreset ?: FilterPreset.ORIGINAL,
                intensity = clip?.filterIntensity ?: 1f,
                liveClip = clip,
                localTimelineMs = localMs,
                installedPackIds = installedPackIds,
                onOpenVisualGallery = onOpenVisualFilterGallery,
                onOpenAddOnStore = onOpenAddOnStore,
                onSelectFilter = { p, i -> viewModel.updateSelectedFilter(p, i) },
                onApplyAll = { viewModel.applyFilterToAllClips() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.ADJUST -> {
            val clip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip
            ColorAdjustInspector(
                clipName = clip?.displayName,
                adjustments = clip?.colorAdjustments ?: ColorAdjustments(),
                showScopes = state.showVideoScopes,
                onToggleScopes = { viewModel.toggleVideoScopes() },
                onImportCubeLut = onImportCubeLut,
                onClearCubeLut = { viewModel.clearSelectedCubeLut() },
                onChange = { viewModel.updateSelectedColorAdjustments(it) },
                onReset = { viewModel.resetSelectedColorAdjustments() },
                onApplyAll = { viewModel.applyColorAdjustmentsToAllClips() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.TRANSITION -> {
            val mainClips = state.timeline.mainClips
            val seams = remember(mainClips) {
                if (mainClips.size < 2) emptyList()
                else (0 until mainClips.lastIndex).map { idx ->
                    ClipSeamInfo(idx, mainClips[idx], mainClips[idx + 1])
                }
            }
            val transClip = state.selectedTransitionClip ?: seams.firstOrNull()?.fromClip
            val firstClip = mainClips.firstOrNull()
            TransitionInspector(
                seams = seams,
                selectedAfterClipId = transClip?.id,
                spec = transClip?.transitionToNext ?: TransitionSpec(),
                onSelectSeam = { afterId ->
                    viewModel.selectItem(SelectedItem.TransitionItem(afterId), InspectorTab.TRANSITION)
                },
                onUpdate = { type, dur ->
                    transClip?.let {
                        viewModel.updateTransition(it.id, type, dur, it.transitionToNext.easing)
                    }
                },
                onPreviewSeam = {
                    transClip?.let { viewModel.previewTransitionSeam(it.id) }
                },
                onApplyAll = {
                    transClip?.let {
                        viewModel.applyTransitionToAllCuts(
                            it.transitionToNext.type,
                            it.transitionToNext.durationMs,
                            it.transitionToNext.easing
                        )
                    }
                },
                onOpenFullModal = onOpenTransitionPickerModal,
                previewTransitionType = state.previewTransitionType,
                onPreviewTransition = { viewModel.setPreviewTransition(it) },
                onUpdateEasing = { nextEasing ->
                    transClip?.let {
                        viewModel.updateTransition(
                            it.id,
                            it.transitionToNext.type,
                            it.transitionToNext.durationMs,
                            nextEasing
                        )
                    }
                },
                onClearAll = { viewModel.clearAllTransitions() },
                openingSpec = firstClip?.incomingTransition ?: TransitionSpec(),
                onUpdateOpening = { nextOpening ->
                    firstClip?.let {
                        viewModel.updateIncomingTransition(
                            it.id,
                            nextOpening.type,
                            nextOpening.durationMs,
                            nextOpening.easing
                        )
                    }
                },
                onClose = {
                    viewModel.setPreviewTransition(null)
                    viewModel.closeInspector()
                }
            )
        }
        InspectorTab.KEYFRAMES -> {
            val selectedOverlay = state.selectedOverlay
            val targetId = (state.selection as? SelectedItem.MainClipItem)?.clipId
                ?: state.timeline.mainClipAt(state.playheadMs)?.clip?.id
            val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId }
            KeyframeInspector(
                clip = range?.clip,
                clipStartMs = range?.startMs ?: 0L,
                playheadMs = state.playheadMs,
                selectedOverlay = selectedOverlay,
                onUpdateTransformAtPlayhead = { transform ->
                    if (selectedOverlay != null) {
                        viewModel.updateOverlayTransformAtPlayhead(transform)
                    } else {
                        viewModel.updateClipTransformAtPlayhead(transform)
                    }
                },
                onAddOrRemoveKeyframeAtPlayhead = { viewModel.toggleSelectedLayerKeyframeAtPlayhead() },
                onPlaceKeyframeAtLocalMs = { localMs -> viewModel.placeKeyframeAtLocalMs(localMs) },
                onMoveKeyframe = { id, newLocalMs -> viewModel.moveKeyframeToLocalMs(id, newLocalMs) },
                onFinishMoveKeyframe = { viewModel.breakHistoryCoalescing() },
                onUpdateActiveEasing = { viewModel.updateActiveKeyframeEasing(it) },
                onUpdateActiveBezierHandles = { x1, y1, x2, y2 ->
                    viewModel.updateActiveKeyframeBezierHandles(x1, y1, x2, y2)
                },
                onJumpToKeyframe = { viewModel.seekTo(it) },
                onJumpPrevKeyframe = { viewModel.jumpToRelativeKeyframe(next = false) },
                onJumpNextKeyframe = { viewModel.jumpToRelativeKeyframe(next = true) },
                onApplyPreset = { viewModel.applyMotionPreset(it) },
                onResetAllMotion = { viewModel.resetClipMotion() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.SPEED -> {
            val clip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip
            SpeedInspector(
                clip = clip,
                onUpdateSpeed = { spd, pitch, keep -> viewModel.updateSelectedClipSpeed(spd, pitch, keep) },
                onInsertFreezeFrame = { viewModel.insertFreezeFrameAtPlayhead() },
                onApplySpeedRamp = { viewModel.applySpeedRampPreset(it) },
                onReset = { viewModel.resetSelectedClipSpeed() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.AUDIO -> {
            val audioClip = state.selectedAudioClip
            val activeMainRange = state.timeline.mainClipAt(state.playheadMs)
            val mainClip = state.selectedMainClip ?: activeMainRange?.clip
            val label = audioClip?.displayName ?: mainClip?.displayName ?: "Track"
            val settings = audioClip?.audio ?: mainClip?.audio ?: AudioSettings()
            val clipDurMs = audioClip?.durationMs ?: mainClip?.durationMs ?: 5000L
            val clipLocalMs = when {
                audioClip != null -> (state.playheadMs - audioClip.startTimeMs).coerceIn(0L, clipDurMs)
                activeMainRange != null && activeMainRange.clip.id == mainClip?.id ->
                    (state.playheadMs - activeMainRange.startMs).coerceIn(0L, clipDurMs)
                else -> 0L
            }
            val importedVideoCount = state.timeline.mainClips.count { it.mediaType == MainMediaType.VIDEO } +
                state.timeline.overlays.count { it.type == OverlayType.VIDEO }
            val musicTrackCount = state.timeline.audioClips.size
            AudioMixerInspector(
                trackLabel = label,
                settings = settings,
                clipLocalMs = clipLocalMs,
                clipDurationMs = clipDurMs,
                canExtractAudio = audioClip == null && mainClip?.mediaType == MainMediaType.VIDEO,
                isRecordingVoiceover = state.isRecordingVoiceover,
                voiceoverLevel = state.voiceoverLevel,
                voiceoverElapsedMs = state.voiceoverElapsedMs,
                installedPackIds = installedPackIds,
                isAudioTrack = audioClip != null,
                muteAllImportedVideos = state.timeline.muteAllImportedVideos,
                importedVideoCount = importedVideoCount,
                musicTrackCount = musicTrackCount,
                onToggleMuteAllVideos = { viewModel.toggleMuteAllImportedVideos() },
                onOpenAddOnStore = onOpenAddOnStore,
                onToggleVoiceoverRecording = onToggleVoiceover,
                onExtractAudio = { viewModel.extractAudioFromSelectedClip() },
                onPreviewSfx = { viewModel.previewCinemaSfx(it) },
                onInsertSfx = { viewModel.insertCinemaSfxAtPlayhead(it) },
                onChange = { viewModel.updateSelectedAudioSettings(it) },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.MASK -> {
            val overlay = state.selectedOverlay
            val mainClip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip
            val mask = overlay?.mask ?: mainClip?.mask ?: MaskSettings()
            val label = overlay?.displayName?.ifBlank { "Overlay" } ?: mainClip?.displayName ?: "Clip"
            MaskAndTransformInspector(
                targetLabel = label,
                mask = mask,
                showClipTransformActions = overlay == null && mainClip != null,
                clipTransform = mainClip?.baseTransform,
                onUpdateMask = { viewModel.updateSelectedMask(it) },
                onToggleMaskKeyframe = { viewModel.toggleSelectedMaskKeyframe() },
                onFlipHorizontal = { viewModel.toggleClipFlip(horizontal = true) },
                onFlipVertical = { viewModel.toggleClipFlip(horizontal = false) },
                onRotate90 = { viewModel.rotateClip90() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.VISUAL_FX -> {
            VisualFxInspector(
                fxLayers = state.timeline.fxLayers,
                selectedFx = state.selectedFxLayer ?: state.timeline.fxLayers.firstOrNull(),
                onAddFx = { type, fullFrame -> viewModel.addFxLayer(type, fullFrame) },
                onSelectFx = { id -> viewModel.selectFxLayer(id) },
                onUpdateFx = { transform -> viewModel.updateSelectedFxLayer(transform) },
                onDeleteSelectedFx = { viewModel.deleteSelected() },
                previewFxType = state.previewFxType,
                onPreviewFx = { viewModel.setPreviewFx(it) },
                onClose = {
                    viewModel.setPreviewFx(null)
                    viewModel.closeInspector()
                },
                compactDocked = compactDocked
            )
        }
        InspectorTab.TRANSFORM_CROP -> {
            val overlay = state.selectedOverlay
            val mainClip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip
            val targetLabel = overlay?.displayName?.ifBlank { "Overlay" } ?: mainClip?.displayName ?: "Clip"
            val currentTransform = if (overlay != null) {
                ClipTransform(
                    offsetX = overlay.offsetX,
                    offsetY = overlay.offsetY,
                    scale = overlay.scale,
                    rotationDegrees = overlay.rotationDegrees,
                    opacity = overlay.opacity,
                    flipHorizontal = overlay.flipHorizontal,
                    flipVertical = overlay.flipVertical,
                    fullFrameFill = overlay.fullFrameFill,
                    crop = overlay.crop
                )
            } else {
                mainClip?.baseTransform ?: ClipTransform()
            }
            TransformCropZoomInspector(
                targetLabel = targetLabel,
                stageAspectRatio = state.aspectRatio.ratio,
                transform = currentTransform,
                panZoom = if (overlay == null) mainClip?.panZoom else null,
                onUpdateTransform = { viewModel.updateSelectedGeometry(it) },
                onUpdatePanZoom = if (overlay == null) { spec -> viewModel.updateSelectedClipPanZoom(spec) } else null,
                onResetAll = { viewModel.resetSelectedGeometry() },
                onClose = { viewModel.closeInspector() },
                compactDocked = compactDocked
            )
        }
        InspectorTab.CUTOUT -> {
            val overlay = state.selectedOverlay
            val mainClip = state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip
            val targetLabel = overlay?.displayName?.ifBlank { "Overlay" } ?: mainClip?.displayName ?: "Clip"
            val currentCutout = overlay?.aiCutout ?: mainClip?.aiCutout ?: AiCutoutSettings()
            CutoutInspector(
                targetLabel = targetLabel,
                settings = currentCutout,
                onUpdate = { viewModel.updateSelectedCutout(it) },
                onPickCustomBackground = onPickCutoutBackground,
                onClose = { viewModel.closeInspector() },
                compactDocked = compactDocked
            )
        }
        InspectorTab.CAPTIONS -> {
            CaptionStudioInspector(
                captions = state.timeline.captions,
                selectedCaption = state.selectedCaption ?: state.timeline.captions.firstOrNull(),
                safeZone = state.timeline.safeZoneOverlay,
                availableFonts = fonts,
                activeAiProviderBadge = activeAiProviderBadge,
                requiresGoogleSignInForCloud = requiresGoogleSignInForCloud,
                autoCaptionLoading = state.autoCaptionLoading,
                autoCaptionStatus = state.autoCaptionStatus,
                autoCaptionError = state.autoCaptionError,
                isLiveMicDictating = state.isLiveMicDictating,
                liveMicPartialText = state.liveMicPartialText,
                onRunGeminiAutoCaptions = { srcLang, mode, targetLang ->
                    viewModel.runGeminiAutoCaptions(srcLang, mode, targetLang)
                },
                onRunOfflineVideoAutoCaptions = { srcLang, mode, targetLang ->
                    viewModel.runOfflineVideoAutoCaptions(srcLang, mode, targetLang)
                },
                onToggleOfflineMicDictation = onToggleOfflineMic,
                onTransformExistingCaptions = { mode, targetLang ->
                    viewModel.transformExistingCaptions(mode, targetLang)
                },
                onPopulateDualLanguageCaptions = { targetLang, usePhonetic ->
                    viewModel.populateDualLanguageCaptions(targetLang, usePhonetic)
                },
                onOpenAiLoginSetup = onOpenAiLoginSetup,
                onOpenOfflineModelsSetup = onOpenOfflineModelsSetup,
                onOpenLocalTtsStudio = onOpenLocalTtsStudio,
                onGoogleSignIn = onGoogleSignIn,
                onAddCaption = { viewModel.addCaptionAtPlayhead() },
                onSelectCaption = { id ->
                    viewModel.selectItem(SelectedItem.CaptionItem(id), InspectorTab.CAPTIONS)
                    state.timeline.captions.firstOrNull { it.id == id }?.let { viewModel.seekTo(it.startTimeMs) }
                },
                onUpdateCaption = { viewModel.updateSelectedCaption(it) },
                onApplyCaptionSizeToAll = onApplyCaptionSizeToAll,
                onApplyCaptionAnimationToAll = onApplyCaptionAnimationToAll,
                playheadMs = state.playheadMs,
                onDeleteSelectedCaption = { viewModel.deleteSelected() },
                onDeleteAllCaptions = onDeleteAllCaptions,
                onImportSrt = onImportSrt,
                onExportSrt = onExportSrt,
                onUpdateSafeZone = { viewModel.updateSafeZoneOverlay(it) },
                onClose = { viewModel.closeInspector() },
                compactDocked = compactDocked
            )
        }
        InspectorTab.TEMPLATES -> {
            LowerThirdTemplatesInspector(
                availableFonts = fonts,
                onInsertTemplate = { viewModel.insertLowerThirdTemplate(it) },
                timelineTitles = state.timeline.overlays,
                selectedOverlayId = (state.selection as? SelectedItem.OverlayItem)?.overlayId,
                previewTitleSpec = state.previewTitleSpec,
                onPreviewTitle = { viewModel.setPreviewTitle(it) },
                onAddBlankTitle = { viewModel.addTextOverlay() },
                onEditTitle = { id -> viewModel.selectAndJumpToOverlay(id, openTextEditor = true) },
                onDuplicateTitle = { id -> viewModel.duplicateOverlayById(id) },
                onDeleteTitle = { id -> viewModel.deleteOverlayById(id) },
                onInsertOutroTemplate = { viewModel.insertOutroTemplate(it) },
                onClose = {
                    viewModel.setPreviewTitle(null)
                    viewModel.closeInspector()
                }
            )
        }
        InspectorTab.AI_STUDIO -> {
            AiCreativeStudioInspector(
                aiIdeasLoading = state.aiIdeasLoading,
                aiIdeasResult = state.aiIdeasResult,
                aiIdeasError = state.aiIdeasError,
                aiColoristLoading = state.aiColoristLoading,
                aiColoristNote = state.aiColoristNote,
                aiColoristError = state.aiColoristError,
                aiCaptionsLoading = state.aiCaptionsLoading,
                aiCaptionsError = state.aiCaptionsError,
                activeAssistantBadge = activeAssistantBadge,
                onOpenAiSetup = onOpenAiLoginSetup,
                onGenerateIdeas = { viewModel.generateAiHooksAndIdeas(it) },
                onInsertHookOverlay = { viewModel.insertAiHookAsOverlay(it) },
                onGenerateColorGrade = { viewModel.generateAiColorGrade(it) },
                onGenerateCaptionsFromScript = { viewModel.generateAiCaptionsFromScript(it) },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.TEXT_STYLE -> {
            val overlay = state.selectedOverlay
            if (overlay != null && overlay.type == OverlayType.TEXT) {
                TextStyleInspector(
                    overlay = overlay,
                    availableFonts = fonts,
                    installedPackIds = installedPackIds,
                    onApplyStylePreset = { preset -> viewModel.applyTextStylePreset(preset) },
                    onOpenAddOnStore = onOpenAddOnStore,
                    onUpdate = { viewModel.updateSelectedTextOverlay(it) },
                    onReplayTextMotion = { viewModel.replaySelectedTextMotion() },
                    onImportFont = onImportFont,
                    onMoveLayerZ = { up -> viewModel.reorderOverlayZ(overlay.id, up) },
                    onResetTransform = { viewModel.resetOverlayTransform(overlay.id) },
                    onDuplicateTitle = { viewModel.duplicateOverlayById(overlay.id) },
                    onSplitTitle = { viewModel.splitOverlayByIdAtPlayhead(overlay.id) },
                    onResetStyle = { viewModel.resetSelectedTextStyle() },
                    onDeleteTitle = { viewModel.deleteOverlayById(overlay.id) },
                    onClose = { viewModel.closeInspector() }
                )
            }
        }
        InspectorTab.IMAGE_OVERLAY -> {
            val overlay = state.selectedOverlay
            if (overlay != null && overlay.type == OverlayType.IMAGE) {
                ImageOverlayInspector(
                    overlay = overlay,
                    onUpdate = { op, cr, bm -> viewModel.updateSelectedImageOverlay(op, cr, bm) },
                    onMoveLayerZ = { up -> viewModel.reorderOverlayZ(overlay.id, up) },
                    onResetTransform = { viewModel.resetOverlayTransform(overlay.id) },
                    onClose = { viewModel.closeInspector() }
                )
            }
        }
        InspectorTab.VIDEO_OVERLAY -> {
            val overlay = state.selectedOverlay
            if (overlay != null && overlay.type == OverlayType.VIDEO) {
                VideoOverlayChromaInspector(
                    overlay = overlay,
                    isSamplingColor = state.isSamplingChromaColor,
                    onToggleColorPicker = { viewModel.toggleChromaColorSampling() },
                    onUpdateOverlay = { viewModel.updateSelectedVideoOverlay(it) },
                    onMoveLayerZ = { up -> viewModel.reorderOverlayZ(overlay.id, up) },
                    onResetTransform = { viewModel.resetOverlayTransform(overlay.id) },
                    onClose = { viewModel.closeInspector() }
                )
            }
        }
        InspectorTab.CANVAS -> {
            CanvasAspectInspector(
                current = state.aspectRatio,
                backdrop = state.timeline.canvasBackdrop,
                safeZone = state.timeline.safeZoneOverlay,
                onSelect = { viewModel.updateAspectRatio(it) },
                onUpdateBackdrop = { viewModel.updateCanvasBackdrop(it) },
                onUpdateSafeZone = { viewModel.updateSafeZoneOverlay(it) },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.FONTS -> {
            FontLibraryInspector(
                fonts = fonts,
                onImportFont = onImportFont,
                onDeleteFont = { viewModel.deleteCustomFont(it) },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.DOODLE -> {
            DoodleInspectorPanel(
                brush = doodleBrush,
                totalStrokes = state.timeline.doodleStrokes.size,
                onUpdateBrush = onUpdateDoodleBrush,
                onUndoLastStroke = { viewModel.undoLastDoodleStroke() },
                onClearAllStrokes = { viewModel.clearAllDoodleStrokes() },
                onClose = { viewModel.closeInspector() }
            )
        }
        InspectorTab.NONE -> Unit
    }
}

@Composable
private fun ContextualToolRail(
    state: EditorUiState,
    onOpenProCamera: () -> Unit,
    onImportVideo: () -> Unit,
    onImportPhoto: () -> Unit,
    onImportOverlayPhoto: () -> Unit,
    onImportOverlayVideo: () -> Unit,
    onAddText: () -> Unit,
    onImportAudio: () -> Unit,
    onOpenInspector: (InspectorTab) -> Unit,
    onOpenTransitions: () -> Unit,
    onOpenVisualFilterGallery: () -> Unit = {},
    onOpenSmartTools: () -> Unit = {},
    onOpenThumbnailDesigner: () -> Unit = {},
    onOpenChapters: () -> Unit = {},
    onOpenBrandKit: () -> Unit = {},
    onOpenLogoStudio: () -> Unit = {},
    onInsertFreezeFrame: () -> Unit,
    onToggleReverseMainClip: (String) -> Unit = {},
    onSplit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onReorderMainClip: (String, Boolean) -> Unit,
    onReorderOverlay: (String, Boolean) -> Unit,
    onOpenLocalTts: () -> Unit = {},
    onOpenAutomationConsole: () -> Unit = {},
    onOpenAddOnStore: () -> Unit = {},
    onOpenStudioHelp: () -> Unit = {},
    onClearSelection: () -> Unit
) {
    var activeCategory by remember { mutableStateOf(ToolDockCategory.MEDIA) }
    val isIdle = state.selection is SelectedItem.None || state.selection is SelectedItem.TransitionItem

    Surface(color = StudioSlate) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            if (isIdle) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(InspectorCharcoal)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolDockCategory.entries.forEach { category ->
                        val selected = category == activeCategory
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AmberContainer else ActiveRail)
                                .border(
                                    1.dp,
                                    if (selected) CinemaAmber else BorderHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { activeCategory = category }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("dock_category_${category.name.lowercase()}")
                        ) {
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CinemaAmber else SilverMuted
                            )
                        }
                    }
                }
                HorizontalDivider(color = BorderHairline, thickness = 0.5.dp)
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (val sel = state.selection) {
                    is SelectedItem.None, is SelectedItem.TransitionItem -> {
                        when (activeCategory) {
                            ToolDockCategory.MEDIA -> {
                                ToolRailButton(
                                    icon = Icons.Default.VideoLibrary,
                                    label = "+Video",
                                    tint = TrackVideoBlue,
                                    onClick = onImportVideo,
                                    testTag = "tool_import_video"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AddPhotoAlternate,
                                    label = "+Photo",
                                    tint = TrackVideoBlue,
                                    onClick = onImportPhoto,
                                    testTag = "tool_import_photo"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AutoFixHigh,
                                    label = "Vid Layer",
                                    tint = TrackOverlayEmerald,
                                    onClick = onImportOverlayVideo,
                                    testTag = "tool_add_video_overlay"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Layers,
                                    label = "PNG Layer",
                                    tint = TrackOverlayEmerald,
                                    onClick = onImportOverlayPhoto,
                                    testTag = "tool_add_image_overlay"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.VideoCameraBack,
                                    label = "Pro Cam",
                                    tint = CinemaAmber,
                                    onClick = onOpenProCamera,
                                    testTag = "tool_pro_camera"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AspectRatio,
                                    label = "Canvas",
                                    isActive = state.activeInspector == InspectorTab.CANVAS,
                                    onClick = { onOpenInspector(InspectorTab.CANVAS) },
                                    testTag = "tool_canvas"
                                )
                            }

                            ToolDockCategory.EDIT -> {
                                ToolRailButton(
                                    icon = Icons.Default.Transform,
                                    label = "Transform",
                                    tint = CinemaAmber,
                                    isActive = state.activeInspector == InspectorTab.TRANSFORM_CROP,
                                    onClick = { onOpenInspector(InspectorTab.TRANSFORM_CROP) },
                                    testTag = "tool_transform_crop"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Speed,
                                    label = "Speed",
                                    tint = TrackAudioRose,
                                    isActive = state.activeInspector == InspectorTab.SPEED,
                                    onClick = { onOpenInspector(InspectorTab.SPEED) },
                                    testTag = "tool_speed"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Animation,
                                    label = "Motion",
                                    tint = TrackOverlayEmerald,
                                    isActive = state.activeInspector == InspectorTab.KEYFRAMES,
                                    onClick = { onOpenInspector(InspectorTab.KEYFRAMES) },
                                    testTag = "tool_keyframes"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Compare,
                                    label = "Transitions",
                                    tint = CinemaAmber,
                                    isActive = state.activeInspector == InspectorTab.TRANSITION,
                                    onClick = onOpenTransitions,
                                    testTag = "tool_transitions"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Crop,
                                    label = "Mask",
                                    tint = TrackVideoBlue,
                                    isActive = state.activeInspector == InspectorTab.MASK,
                                    onClick = { onOpenInspector(InspectorTab.MASK) },
                                    testTag = "tool_mask"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AcUnit,
                                    label = "Freeze",
                                    tint = CinemaAmber,
                                    onClick = onInsertFreezeFrame,
                                    testTag = "tool_freeze_frame"
                                )
                            }

                            ToolDockCategory.AUDIO -> {
                                ToolRailButton(
                                    icon = Icons.Default.LibraryMusic,
                                    label = "+Audio",
                                    tint = TrackAudioRose,
                                    onClick = onImportAudio,
                                    testTag = "tool_import_audio"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.GraphicEq,
                                    label = "Voice/Mix",
                                    tint = TrackAudioRose,
                                    isActive = state.activeInspector == InspectorTab.AUDIO,
                                    onClick = { onOpenInspector(InspectorTab.AUDIO) },
                                    testTag = "tool_audio_mixer"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.RecordVoiceOver,
                                    label = "AI Voice",
                                    tint = TrackOverlayEmerald,
                                    onClick = onOpenLocalTts,
                                    testTag = "tool_local_tts_voice"
                                )
                            }

                            ToolDockCategory.COLOR_FX -> {
                                ToolRailButton(
                                    icon = Icons.Default.PhotoLibrary,
                                    label = "Filter Lab",
                                    tint = TrackOverlayEmerald,
                                    onClick = onOpenVisualFilterGallery,
                                    testTag = "tool_visual_filter_gallery"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AutoAwesome,
                                    label = "Filters",
                                    isActive = state.activeInspector == InspectorTab.FILTERS,
                                    onClick = { onOpenInspector(InspectorTab.FILTERS) },
                                    testTag = "tool_filters"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Tune,
                                    label = "Color",
                                    isActive = state.activeInspector == InspectorTab.ADJUST,
                                    onClick = { onOpenInspector(InspectorTab.ADJUST) },
                                    testTag = "tool_adjust"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.BlurOn,
                                    label = "FX Studio",
                                    tint = TrackFxViolet,
                                    isActive = state.activeInspector == InspectorTab.VISUAL_FX,
                                    onClick = { onOpenInspector(InspectorTab.VISUAL_FX) },
                                    testTag = "tool_visual_fx"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AutoFixHigh,
                                    label = "Cutout",
                                    tint = TrackOverlayEmerald,
                                    isActive = state.activeInspector == InspectorTab.CUTOUT,
                                    onClick = { onOpenInspector(InspectorTab.CUTOUT) },
                                    testTag = "tool_cutout"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Brush,
                                    label = "Doodle",
                                    tint = TrackAudioRose,
                                    isActive = state.activeInspector == InspectorTab.DOODLE,
                                    onClick = { onOpenInspector(InspectorTab.DOODLE) },
                                    testTag = "tool_doodle"
                                )
                            }

                            ToolDockCategory.TEXT_AI -> {
                                ToolRailButton(
                                    icon = Icons.Default.TextFields,
                                    label = "Text",
                                    tint = CinemaAmber,
                                    onClick = onAddText,
                                    testTag = "tool_add_text"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Subtitles,
                                    label = "Auto CC",
                                    tint = CinemaAmber,
                                    isActive = state.activeInspector == InspectorTab.CAPTIONS,
                                    onClick = { onOpenInspector(InspectorTab.CAPTIONS) },
                                    testTag = "tool_captions"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Style,
                                    label = "Templates",
                                    tint = TrackOverlayEmerald,
                                    isActive = state.activeInspector == InspectorTab.TEMPLATES,
                                    onClick = { onOpenInspector(InspectorTab.TEMPLATES) },
                                    testTag = "tool_templates"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.FontDownload,
                                    label = "Fonts",
                                    isActive = state.activeInspector == InspectorTab.FONTS,
                                    onClick = { onOpenInspector(InspectorTab.FONTS) },
                                    testTag = "tool_fonts"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AutoAwesome,
                                    label = "Smart AI",
                                    tint = CinemaAmber,
                                    onClick = onOpenSmartTools,
                                    testTag = "tool_smart_edit_studio"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.AutoAwesome,
                                    label = "AI Studio",
                                    tint = CinemaAmber,
                                    isActive = state.activeInspector == InspectorTab.AI_STUDIO,
                                    onClick = { onOpenInspector(InspectorTab.AI_STUDIO) },
                                    testTag = "tool_ai_studio"
                                )
                            }

                            ToolDockCategory.STUDIO -> {
                                ToolRailButton(
                                    icon = Icons.Default.Wallpaper,
                                    label = "Cover",
                                    tint = CinemaAmber,
                                    onClick = onOpenThumbnailDesigner,
                                    testTag = "tool_thumbnail_designer"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Bookmark,
                                    label = "Chapters",
                                    tint = TrackVideoBlue,
                                    onClick = onOpenChapters,
                                    testTag = "tool_chapter_markers"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Verified,
                                    label = "Outro/Kit",
                                    tint = TrackOverlayEmerald,
                                    onClick = onOpenBrandKit,
                                    testTag = "tool_brand_kit"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Image,
                                    label = "Logo",
                                    tint = CinemaAmber,
                                    onClick = onOpenLogoStudio,
                                    testTag = "tool_logo_studio"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Extension,
                                    label = "Add-Ons",
                                    tint = CinemaAmber,
                                    onClick = onOpenAddOnStore,
                                    testTag = "tool_addons_store"
                                )
                                ToolRailButton(
                                    icon = Icons.Default.Terminal,
                                    label = "MCP/RPC",
                                    tint = CinemaAmber,
                                    onClick = onOpenAutomationConsole,
                                    testTag = "tool_automation_mcp"
                                )
                                ToolRailButton(
                                    icon = Icons.AutoMirrored.Filled.HelpOutline,
                                    label = "Guide ?",
                                    tint = TrackOverlayEmerald,
                                    onClick = onOpenStudioHelp,
                                    testTag = "tool_studio_guide"
                                )
                            }
                        }
                    }

                is SelectedItem.MainClipItem -> {
                    var showProClipTools by remember(sel.clipId) { mutableStateOf(false) }
                    val isClipReversed = state.timeline.mainClips.firstOrNull { it.id == sel.clipId }?.isReversed == true
                    // Core high-frequency clip tools (Short-form & Long-form essentials)
                    ToolRailButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Done", onClick = onClearSelection)
                    ToolRailButton(icon = Icons.Default.ContentCut, label = "Split", tint = CinemaAmber, onClick = onSplit, testTag = "clip_split_button")
                    ToolRailButton(icon = Icons.Default.Speed, label = "Speed", tint = TrackAudioRose, isActive = state.activeInspector == InspectorTab.SPEED, onClick = { onOpenInspector(InspectorTab.SPEED) }, testTag = "clip_speed_button")
                    ToolRailButton(icon = Icons.Default.BlurOn, label = "FX", tint = TrackFxViolet, isActive = state.activeInspector == InspectorTab.VISUAL_FX, onClick = { onOpenInspector(InspectorTab.VISUAL_FX) }, testTag = "clip_fx_button")
                    ToolRailButton(icon = Icons.Default.Compare, label = "Transition", tint = CinemaAmber, isActive = state.activeInspector == InspectorTab.TRANSITION, onClick = onOpenTransitions, testTag = "clip_transition_button")
                    ToolRailButton(icon = Icons.Default.Tune, label = "Color", isActive = state.activeInspector == InspectorTab.ADJUST, onClick = { onOpenInspector(InspectorTab.ADJUST) }, testTag = "clip_color_button")
                    ToolRailButton(icon = Icons.Default.GraphicEq, label = "Audio", tint = TrackAudioRose, isActive = state.activeInspector == InspectorTab.AUDIO, onClick = { onOpenInspector(InspectorTab.AUDIO) }, testTag = "clip_audio_button")
                    ToolRailButton(icon = Icons.Default.Transform, label = "Crop", tint = CinemaAmber, isActive = state.activeInspector == InspectorTab.TRANSFORM_CROP, onClick = { onOpenInspector(InspectorTab.TRANSFORM_CROP) }, testTag = "clip_transform_crop_button")
                    ToolRailButton(
                        icon = if (showProClipTools) Icons.Default.Close else Icons.Default.MoreHoriz,
                        label = if (showProClipTools) "Less" else "More",
                        tint = CinemaAmber,
                        isActive = showProClipTools,
                        onClick = { showProClipTools = !showProClipTools },
                        testTag = "clip_more_tools_button"
                    )
                    if (showProClipTools) {
                        ToolRailButton(icon = Icons.Default.AutoFixHigh, label = "Cutout", tint = TrackOverlayEmerald, isActive = state.activeInspector == InspectorTab.CUTOUT, onClick = { onOpenInspector(InspectorTab.CUTOUT) }, testTag = "clip_cutout_button")
                        ToolRailButton(icon = Icons.Default.Subtitles, label = "Auto CC", tint = CinemaAmber, isActive = state.activeInspector == InspectorTab.CAPTIONS, onClick = { onOpenInspector(InspectorTab.CAPTIONS) }, testTag = "clip_captions_button")
                        ToolRailButton(icon = Icons.Default.Crop, label = "Mask", tint = TrackVideoBlue, isActive = state.activeInspector == InspectorTab.MASK, onClick = { onOpenInspector(InspectorTab.MASK) }, testTag = "clip_mask_button")
                        ToolRailButton(icon = Icons.Default.Animation, label = "Motion", tint = TrackOverlayEmerald, isActive = state.activeInspector == InspectorTab.KEYFRAMES, onClick = { onOpenInspector(InspectorTab.KEYFRAMES) }, testTag = "clip_keyframes_button")
                        ToolRailButton(icon = Icons.Default.PhotoLibrary, label = "Filter Lab", tint = TrackOverlayEmerald, onClick = onOpenVisualFilterGallery, testTag = "clip_filter_gallery_button")
                        ToolRailButton(icon = Icons.Default.AutoAwesome, label = "Filters", isActive = state.activeInspector == InspectorTab.FILTERS, onClick = { onOpenInspector(InspectorTab.FILTERS) })
                        ToolRailButton(icon = Icons.Default.AutoAwesome, label = "Smart AI", tint = CinemaAmber, onClick = onOpenSmartTools, testTag = "clip_smart_tools_button")
                        ToolRailButton(icon = Icons.Default.AcUnit, label = "Freeze", tint = CinemaAmber, onClick = onInsertFreezeFrame, testTag = "clip_freeze_button")
                        ToolRailButton(
                            icon = Icons.Default.Replay,
                            label = if (isClipReversed) "Reversed" else "Reverse",
                            tint = CinemaAmber,
                            isActive = isClipReversed,
                            onClick = { onToggleReverseMainClip(sel.clipId) },
                            testTag = "clip_reverse_button"
                        )
                        ToolRailButton(icon = Icons.Default.ChevronLeft, label = "Move ◀", onClick = { onReorderMainClip(sel.clipId, true) })
                        ToolRailButton(icon = Icons.Default.ChevronRight, label = "Move ▶", onClick = { onReorderMainClip(sel.clipId, false) })
                        ToolRailButton(icon = Icons.Default.ContentCopy, label = "Copy", onClick = onDuplicate)
                    }
                    ToolRailButton(icon = Icons.Default.DeleteOutline, label = "Delete", tint = ErrorCrimson, onClick = onDelete, testTag = "clip_delete_button")
                }

                is SelectedItem.OverlayItem -> {
                    val overlayType = state.selectedOverlay?.type ?: OverlayType.IMAGE
                    val styleTab = when (overlayType) {
                        OverlayType.TEXT -> InspectorTab.TEXT_STYLE
                        OverlayType.VIDEO -> InspectorTab.VIDEO_OVERLAY
                        OverlayType.IMAGE -> InspectorTab.IMAGE_OVERLAY
                    }
                    ToolRailButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Done", onClick = onClearSelection)
                    ToolRailButton(icon = Icons.Default.ContentCut, label = "Split", tint = CinemaAmber, onClick = onSplit, testTag = "overlay_split_button")
                    ToolRailButton(icon = Icons.Default.Animation, label = "Keyframes", tint = TrackOverlayEmerald, isActive = state.activeInspector == InspectorTab.KEYFRAMES, onClick = { onOpenInspector(InspectorTab.KEYFRAMES) }, testTag = "overlay_keyframes_button")
                    ToolRailButton(icon = Icons.Default.Transform, label = "Transform", tint = CinemaAmber, isActive = state.activeInspector == InspectorTab.TRANSFORM_CROP, onClick = { onOpenInspector(InspectorTab.TRANSFORM_CROP) }, testTag = "overlay_transform_button")
                    ToolRailButton(
                        icon = when (overlayType) {
                            OverlayType.TEXT -> Icons.Default.TextFields
                            OverlayType.VIDEO -> Icons.Default.AutoFixHigh
                            OverlayType.IMAGE -> Icons.Default.Layers
                        },
                        label = when (overlayType) {
                            OverlayType.TEXT -> "Text/FX"
                            OverlayType.VIDEO -> "Chroma"
                            OverlayType.IMAGE -> "Layer"
                        },
                        tint = if (overlayType == OverlayType.VIDEO) TrackOverlayEmerald else ChalkWhite,
                        isActive = state.activeInspector == styleTab,
                        onClick = { onOpenInspector(styleTab) },
                        testTag = when (overlayType) {
                            OverlayType.TEXT -> "overlay_text_style_button"
                            OverlayType.VIDEO -> "overlay_chroma_key_button"
                            OverlayType.IMAGE -> "overlay_image_style_button"
                        }
                    )
                    ToolRailButton(icon = Icons.Default.AutoFixHigh, label = "Cutout", tint = TrackOverlayEmerald, isActive = state.activeInspector == InspectorTab.CUTOUT, onClick = { onOpenInspector(InspectorTab.CUTOUT) }, testTag = "overlay_cutout_button")
                    ToolRailButton(icon = Icons.Default.Crop, label = "Mask", tint = TrackVideoBlue, isActive = state.activeInspector == InspectorTab.MASK, onClick = { onOpenInspector(InspectorTab.MASK) }, testTag = "overlay_mask_button")
                    ToolRailButton(icon = Icons.Default.ChevronLeft, label = "Back Z", onClick = { onReorderOverlay(sel.overlayId, false) })
                    ToolRailButton(icon = Icons.Default.ChevronRight, label = "Front Z", onClick = { onReorderOverlay(sel.overlayId, true) })
                    ToolRailButton(icon = Icons.Default.ContentCopy, label = "Copy", onClick = onDuplicate)
                    ToolRailButton(icon = Icons.Default.DeleteOutline, label = "Delete", tint = ErrorCrimson, onClick = onDelete)
                }

                is SelectedItem.AudioItem -> {
                    ToolRailButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Done", onClick = onClearSelection)
                    ToolRailButton(icon = Icons.Default.ContentCut, label = "Split", tint = CinemaAmber, onClick = onSplit, testTag = "audio_split_button")
                    ToolRailButton(
                        icon = Icons.Default.GraphicEq,
                        label = "Voice/Mix",
                        tint = TrackAudioRose,
                        isActive = state.activeInspector == InspectorTab.AUDIO,
                        onClick = { onOpenInspector(InspectorTab.AUDIO) }
                    )
                    ToolRailButton(
                        icon = Icons.Default.Subtitles,
                        label = "Auto CC",
                        tint = CinemaAmber,
                        isActive = state.activeInspector == InspectorTab.CAPTIONS,
                        onClick = { onOpenInspector(InspectorTab.CAPTIONS) }
                    )
                    ToolRailButton(icon = Icons.Default.ContentCopy, label = "Copy", onClick = onDuplicate)
                    ToolRailButton(icon = Icons.Default.DeleteOutline, label = "Delete", tint = ErrorCrimson, onClick = onDelete)
                }

                is SelectedItem.CaptionItem -> {
                    ToolRailButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Done", onClick = onClearSelection)
                    ToolRailButton(
                        icon = Icons.Default.Subtitles,
                        label = "Edit CC",
                        tint = CinemaAmber,
                        isActive = state.activeInspector == InspectorTab.CAPTIONS,
                        onClick = { onOpenInspector(InspectorTab.CAPTIONS) },
                        testTag = "caption_edit_button"
                    )
                    ToolRailButton(
                        icon = Icons.Default.AutoAwesome,
                        label = "AI Studio",
                        tint = CinemaAmber,
                        isActive = state.activeInspector == InspectorTab.AI_STUDIO,
                        onClick = { onOpenInspector(InspectorTab.AI_STUDIO) }
                    )
                    ToolRailButton(icon = Icons.Default.DeleteOutline, label = "Delete", tint = ErrorCrimson, onClick = onDelete, testTag = "caption_delete_button")
                }

                is SelectedItem.FxItem -> {
                    ToolRailButton(icon = Icons.AutoMirrored.Filled.ArrowBack, label = "Done", onClick = onClearSelection)
                    ToolRailButton(
                        icon = Icons.Default.BlurOn,
                        label = "Edit FX",
                        tint = TrackFxViolet,
                        isActive = state.activeInspector == InspectorTab.VISUAL_FX,
                        onClick = { onOpenInspector(InspectorTab.VISUAL_FX) },
                        testTag = "fx_edit_button"
                    )
                    ToolRailButton(icon = Icons.Default.ContentCopy, label = "Copy", onClick = onDuplicate, testTag = "fx_duplicate_button")
                    ToolRailButton(icon = Icons.Default.DeleteOutline, label = "Delete", tint = ErrorCrimson, onClick = onDelete, testTag = "fx_delete_button")
                }
            }
            }
        }
    }
}

@Composable
private fun ToolRailButton(
    icon: ImageVector,
    label: String,
    tint: Color = ChalkWhite,
    isActive: Boolean = false,
    onClick: () -> Unit,
    testTag: String? = null
) {
    Column(
        modifier = Modifier
            .width(58.dp)
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isActive) AmberContainer else ActiveRail)
            .border(
                width = 1.dp,
                color = if (isActive) CinemaAmber else BorderHairline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isActive) CinemaAmber else tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) CinemaAmber else ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

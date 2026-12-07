package com.lumacut.desktop.state

import androidx.compose.ui.graphics.ImageBitmap
import com.lumacut.desktop.ai.DesktopAiServices
import com.lumacut.desktop.input.DesktopShortcutAction
import com.lumacut.desktop.media.DesktopMediaEngine
import com.lumacut.desktop.media.DesktopThumbnailGenerator
import com.lumacut.desktop.media.FfmpegAvailability
import com.lumacut.desktop.media.PreviewPerformanceMode
import com.lumacut.shared.MagneticSnapEngine
import com.lumacut.shared.SharedAiProvider
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedCaptionOutputMode
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedCommandStack
import com.lumacut.shared.SharedExportConfig
import com.lumacut.shared.SharedExportPreset
import com.lumacut.shared.SharedExportPresets
import com.lumacut.shared.SharedHistoryEntry
import com.lumacut.shared.SharedEasingCurve
import com.lumacut.shared.SharedKeyframeEvaluator
import com.lumacut.shared.SharedKeyframeProperty
import com.lumacut.shared.SharedMediaAsset
import com.lumacut.shared.SharedMediaKind
import com.lumacut.shared.SharedProjectJsonCodec
import com.lumacut.shared.SharedTextOverlay
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.SharedTimelineOps
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedTrackKind
import com.lumacut.shared.SharedTransformKeyframe
import com.lumacut.shared.SharedVideoClip
import com.lumacut.shared.SharedWorkspacePage
import com.lumacut.shared.TimelineZoomState
import com.lumacut.shared.media.JvmProcessFfmpegExecutor
import com.lumacut.shared.media.LocalMediaAnalysisEngine
import com.lumacut.shared.media.LocalMediaAnalysisReport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToLong

enum class DesktopScreenMode {
    WELCOME_HUB,
    STUDIO_WORKSPACE
}

enum class DesktopSettingsSection(val label: String) {
    GENERAL("General"),
    AI_KEYS("AI & API Keys"),
    APPEARANCE("Appearance"),
    SHORTCUTS("Shortcuts"),
    AUTOMATION("Automation"),
    VERSION("Version"),
    ABOUT("About")
}

enum class DesktopLibraryTab(val label: String) {
    MEDIA("Media"),
    AUDIO("Audio"),
    TEXT("Text"),
    TRANSITIONS("Transitions"),
    EFFECTS("Effects"),
    FILTERS("Filters"),
    ADJUST("Adjust")
}

enum class DesktopMediaSubFilter(val label: String) {
    ALL("All media"),
    VIDEO("Video"),
    AUDIO("Audio"),
    TEXT("Titles")
}

// Preview performance modes live in com.lumacut.desktop.media.PreviewPerformanceMode

data class DesktopPanelVisibility(
    val library: Boolean = true,
    val preview: Boolean = true,
    val inspector: Boolean = true,
    val timeline: Boolean = true
)

enum class DesktopInspectorTab(val label: String) {
    CLIP("Clip"),
    BRAND("Brand & Outro"),
    PRO_FX("FX & 25 SFX"),
    AUDIO("Audio Pro"),
    AI("Local AI"),
    COLOR("Color"),
    TEXT("Titles & Shapes"),
    MCP("MCP / RPC"),
    MARKERS("Markers"),
    HISTORY("History"),
    EXPORT("Export")
}

sealed interface DesktopSelection {
    data object None : DesktopSelection
    data class Video(val clipId: String) : DesktopSelection
    data class Audio(val clipId: String) : DesktopSelection
    data class Text(val overlayId: String) : DesktopSelection
}

sealed interface DesktopExportState {
    data object Idle : DesktopExportState
    data class Exporting(val progress: Float, val status: String) : DesktopExportState
    data class Success(val outputFile: File) : DesktopExportState
    data class Error(val message: String) : DesktopExportState
}

data class DesktopEditorUiState(
    val activeScreen: DesktopScreenMode = DesktopScreenMode.WELCOME_HUB,
    val activeWorkspace: SharedWorkspacePage = SharedWorkspacePage.EDIT,
    val engineSessionId: String = "",
    val mediaAnalysisReports: Map<String, LocalMediaAnalysisReport> = emptyMap(),
    val analyzingMediaPaths: Set<String> = emptySet(),
    val showSettingsOverlay: Boolean = false,
    val activeSettingsSection: DesktopSettingsSection = DesktopSettingsSection.GENERAL,
    val desktopSettings: DesktopAppSettings = DesktopAppSettings(),
    val recentProjects: List<RecentProjectEntry> = emptyList(),
    val recentThumbnails: Map<String, ImageBitmap> = emptyMap(),
    val loadingThumbnails: Set<String> = emptySet(),
    val aiCredentials: DesktopAiCredentialsState = DesktopAiCredentialsState(),
    val isGeneratingCaptions: Boolean = false,
    val isGeneratingTts: Boolean = false,
    val aiStatusMessage: String? = null,
    val aiErrorMessage: String? = null,
    val currentProjectFile: File? = null,
    val isProjectDirty: Boolean = false,
    val panelVisibility: DesktopPanelVisibility = DesktopPanelVisibility(),
    val activeLibraryTab: DesktopLibraryTab = DesktopLibraryTab.MEDIA,
    val mediaSubFilter: DesktopMediaSubFilter = DesktopMediaSubFilter.ALL,
    val previewPerformanceMode: PreviewPerformanceMode = PreviewPerformanceMode.BALANCED_720P,
    val isHandToolMode: Boolean = false,
    val showAudioMeter: Boolean = true,
    val timeline: SharedTimelineState = SharedTimelineState(),
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val shuttleRate: Float = 1f,
    val zoomState: TimelineZoomState = TimelineZoomState(baseDpPerSecond = 84f),
    val viewportWidthDp: Float = 960f,
    val selection: DesktopSelection = DesktopSelection.None,
    val activeInspector: DesktopInspectorTab = DesktopInspectorTab.BRAND,
    val isInspectorVisible: Boolean = true,
    val showShortcutsCheatsheet: Boolean = false,
    val isTextInputFocused: Boolean = false,
    val previewFrame: ImageBitmap? = null,
    val overlayPreviewFrames: Map<String, ImageBitmap> = emptyMap(),
    val mediaBinThumbnails: Map<String, ImageBitmap> = emptyMap(),
    val isImporting: Boolean = false,
    val isRecordingMic: Boolean = false,
    val isGeneratingProxy: Boolean = false,
    val proxyGeneratingPaths: Set<String> = emptySet(),
    val showKeyframeDrawer: Boolean = false,
    val selectedKeyframeProperty: SharedKeyframeProperty = SharedKeyframeProperty.SCALE,
    val selectedKeyframeId: String? = null,
    val softwareFallbackActive: Boolean = false,
    val mcpServerRunning: Boolean = false,
    val mcpServerPort: Int = 47890,
    val lastMcpResponse: String = "",
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null,
    val history: List<SharedHistoryEntry> = emptyList(),
    val historyCursor: Int = -1,
    val exportFps: Int = 30,
    val exportResolutionHeight: Int = 1080,
    val exportWidthOverride: Int? = null,
    val exportCrf: Int = 20,
    val exportCodec: com.lumacut.shared.SharedExportCodec = com.lumacut.shared.SharedExportCodec.H264,
    val exportTenBit: Boolean = false,
    val exportPreferHw: Boolean = false,
    val customExportPresets: List<SharedExportPreset> = emptyList(),
    val activeExportPresetId: String? = null,
    val exportState: DesktopExportState = DesktopExportState.Idle,
    val ffmpegAvailability: FfmpegAvailability,
    val snapGuideLabel: String? = null,
    val statusBanner: String? = null
) {
    val allExportPresets: List<SharedExportPreset>
        get() = SharedExportPresets.builtIn + customExportPresets

    val effectiveExportWidth: Int
        get() = exportWidthOverride ?: run {
            val ar = timeline.aspectRatio
            ((((exportResolutionHeight * ar.widthRatio.toDouble()) / ar.heightRatio.toDouble()).toInt()) / 2) * 2
        }.coerceAtLeast(360)

    val selectedVideoClip: SharedVideoClip?
        get() = (selection as? DesktopSelection.Video)?.let { sel ->
            timeline.videoClips.firstOrNull { it.id == sel.clipId }
        }

    val selectedAudioClip: SharedAudioClip?
        get() = (selection as? DesktopSelection.Audio)?.let { sel ->
            timeline.audioClips.firstOrNull { it.id == sel.clipId }
        }

    val selectedTextOverlay: SharedTextOverlay?
        get() = (selection as? DesktopSelection.Text)?.let { sel ->
            timeline.textOverlays.firstOrNull { it.id == sel.overlayId }
        }
}

class DesktopEditorController(
    private val mediaEngine: DesktopMediaEngine = DesktopMediaEngine(),
    val analysisEngine: LocalMediaAnalysisEngine = LocalMediaAnalysisEngine(
        executor = JvmProcessFfmpegExecutor(
            ffmpegExecutable = mediaEngine.availability.ffmpegPath,
            ffprobeExecutable = mediaEngine.availability.ffprobePath,
            isAvailable = mediaEngine.availability.isAvailable
        )
    )
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val commandStack = SharedCommandStack()
    private val thumbnailGenerator = DesktopThumbnailGenerator(mediaEngine)
    val coreEngineSessionId: String = java.util.UUID.randomUUID().toString()

    private val initialSettings = DesktopWorkspaceStore.loadSettings()
    private val initialRecents = DesktopWorkspaceStore.loadRecentProjects()
    private val initialAiCreds = DesktopWorkspaceStore.loadAiCredentialsState()
    private val initialCustomPresets = DesktopWorkspaceStore.loadCustomExportPresets()

    private val _uiState = MutableStateFlow(
        DesktopEditorUiState(
            engineSessionId = coreEngineSessionId,
            ffmpegAvailability = mediaEngine.availability,
            desktopSettings = initialSettings,
            recentProjects = initialRecents,
            aiCredentials = initialAiCreds,
            customExportPresets = initialCustomPresets,
            exportFps = initialSettings.defaultExportFps,
            exportResolutionHeight = initialSettings.defaultExportHeight,
            timeline = SharedTimelineState(magneticSnapEnabled = initialSettings.magneticTimeline)
        )
    )
    val uiState: StateFlow<DesktopEditorUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var audioPreviewJob: Job? = null
    private var frameJob: Job? = null
    private var overlayFrameJob: Job? = null
    private var exportJob: Job? = null
    private var thumbnailJob: Job? = null

    init {
        refreshRecentThumbnails()
    }

    fun createNewProject(title: String = "Untitled LumaCut Project", ratio: SharedAspectRatio = SharedAspectRatio.RATIO_16_9) {
        pausePlayback()
        val settings = _uiState.value.desktopSettings
        val fresh = SharedTimelineState(
            projectTitle = title,
            aspectRatio = ratio,
            magneticSnapEnabled = settings.magneticTimeline
        )
        commandStack.reset(fresh)
        syncFromStack(fresh)
        _uiState.update {
            it.copy(
                activeScreen = DesktopScreenMode.STUDIO_WORKSPACE,
                currentProjectFile = null,
                isProjectDirty = false,
                playheadMs = 0L,
                selection = DesktopSelection.None,
                previewFrame = null,
                statusBanner = "Started new project '$title'"
            )
        }
    }

    fun returnToWelcomeHub() {
        pausePlayback()
        val recents = DesktopWorkspaceStore.loadRecentProjects()
        _uiState.update {
            it.copy(
                activeScreen = DesktopScreenMode.WELCOME_HUB,
                showSettingsOverlay = false,
                recentProjects = recents
            )
        }
        refreshRecentThumbnails()
    }

    fun refreshRecentThumbnails() {
        val recents = _uiState.value.recentProjects
        if (recents.isEmpty()) return
        thumbnailJob?.cancel()
        thumbnailJob = scope.launch {
            val missingPaths = recents
                .filter { _uiState.value.recentThumbnails[it.filePath] == null }
                .map { it.filePath }
                .toSet()
            if (missingPaths.isNotEmpty()) {
                _uiState.update { it.copy(loadingThumbnails = it.loadingThumbnails + missingPaths) }
            }
            var updatedList = _uiState.value.recentProjects
            var listChanged = false
            for (entry in recents) {
                val result = thumbnailGenerator.loadOrGenerateForRecent(entry)
                if (result != null) {
                    val (thumbFile, bitmap) = result
                    _uiState.update { cur ->
                        cur.copy(
                            recentThumbnails = cur.recentThumbnails + (entry.filePath to bitmap),
                            loadingThumbnails = cur.loadingThumbnails - entry.filePath
                        )
                    }
                    if (entry.thumbnailPath != thumbFile.absolutePath) {
                        updatedList = updatedList.map {
                            if (it.filePath == entry.filePath) it.copy(thumbnailPath = thumbFile.absolutePath) else it
                        }
                        listChanged = true
                    }
                } else {
                    _uiState.update { cur ->
                        cur.copy(loadingThumbnails = cur.loadingThumbnails - entry.filePath)
                    }
                }
            }
            if (listChanged) {
                DesktopWorkspaceStore.saveRecentProjects(updatedList)
                _uiState.update { it.copy(recentProjects = updatedList) }
            }
        }
    }

    fun verifyAndSaveAiKey(
        provider: SharedAiProvider,
        rawKey: String,
        onComplete: (Result<String>) -> Unit = {}
    ) {
        scope.launch {
            val check = DesktopAiServices.verifyApiKey(provider, rawKey)
            check.onSuccess { msg ->
                val updated = DesktopWorkspaceStore.saveAiApiKey(provider, rawKey)
                _uiState.update {
                    it.copy(
                        aiCredentials = updated,
                        aiStatusMessage = msg,
                        aiErrorMessage = null,
                        statusBanner = msg
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(aiErrorMessage = err.localizedMessage ?: "Verification failed")
                }
            }
            onComplete(check)
        }
    }

    fun removeAiKey(provider: SharedAiProvider) {
        val updated = DesktopWorkspaceStore.saveAiApiKey(provider, "")
        _uiState.update {
            it.copy(
                aiCredentials = updated,
                aiStatusMessage = "Removed ${provider.shortBadge} API key",
                aiErrorMessage = null
            )
        }
    }

    fun setActiveCaptionProvider(provider: SharedAiProvider) {
        val updated = DesktopWorkspaceStore.setActiveCaptionProvider(provider)
        _uiState.update { it.copy(aiCredentials = updated) }
    }

    fun setActiveTtsProvider(provider: SharedAiProvider) {
        val updated = DesktopWorkspaceStore.setActiveTtsProvider(provider)
        _uiState.update { it.copy(aiCredentials = updated) }
    }

    fun generateAiAutoCaptions(
        sourceLanguage: String,
        outputMode: SharedCaptionOutputMode
    ) {
        val state = _uiState.value
        if (state.isGeneratingCaptions) return
        val provider = state.aiCredentials.activeCaptionProvider
        val apiKey = DesktopWorkspaceStore.getAiApiKey(provider)
        if (apiKey.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    aiErrorMessage = "Add your ${provider.shortBadge} API key in Settings → AI & API Keys first.",
                    aiStatusMessage = null
                )
            }
            return
        }
        val placedRange = state.selectedVideoClip?.let { sel ->
            state.timeline.videoClipRanges().firstOrNull { it.clip.id == sel.id }
        } ?: state.timeline.videoClipAt(state.playheadMs)
            ?: state.timeline.videoClipRanges().firstOrNull()

        if (placedRange == null) {
            _uiState.update {
                it.copy(aiErrorMessage = "Import a video clip onto V1 before generating Auto-Captions.")
            }
            return
        }

        _uiState.update {
            it.copy(
                isGeneratingCaptions = true,
                aiErrorMessage = null,
                aiStatusMessage = "Generating ${outputMode.shortLabel} captions via ${provider.shortBadge}…"
            )
        }

        scope.launch {
            val res = DesktopAiServices.generateAutoCaptions(
                mediaEngine = mediaEngine,
                clip = placedRange.clip,
                clipTimelineStartMs = placedRange.startMs,
                provider = provider,
                apiKey = apiKey,
                sourceLanguage = sourceLanguage,
                outputMode = outputMode
            )
            res.fold(
                onSuccess = { segments ->
                    commit("AI Auto-Captions (${outputMode.shortLabel})") { timeline ->
                        var next = timeline
                        segments.forEach { seg ->
                            next = SharedTimelineOps.addTextOverlay(
                                state = next,
                                text = seg.text,
                                startTimeMs = seg.startMs,
                                durationMs = (seg.endMs - seg.startMs).coerceAtLeast(450L),
                                fontSizeSp = 38,
                                colorHex = "#FFFFFF",
                                position = SharedTextPosition.LOWER_THIRD
                            )
                        }
                        next
                    }
                    _uiState.update {
                        it.copy(
                            isGeneratingCaptions = false,
                            aiStatusMessage = "Added ${segments.size} ${outputMode.shortLabel} captions to T1",
                            aiErrorMessage = null,
                            statusBanner = "Generated ${segments.size} captions (${outputMode.shortLabel})"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingCaptions = false,
                            aiStatusMessage = null,
                            aiErrorMessage = err.localizedMessage ?: "Auto-Captions failed"
                        )
                    }
                }
            )
        }
    }

    fun generateAiTtsVoiceover(
        text: String,
        voiceId: String,
        speed: Float = 1.0f
    ) {
        val state = _uiState.value
        if (state.isGeneratingTts) return
        val provider = state.aiCredentials.activeTtsProvider
        val apiKey = DesktopWorkspaceStore.getAiApiKey(provider)
        if (apiKey.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    aiErrorMessage = "Add your ${provider.shortBadge} API key in Settings → AI & API Keys first.",
                    aiStatusMessage = null
                )
            }
            return
        }
        val cleanText = text.trim()
        if (cleanText.isEmpty()) {
            _uiState.update { it.copy(aiErrorMessage = "Type narration text to synthesize speech.") }
            return
        }

        _uiState.update {
            it.copy(
                isGeneratingTts = true,
                aiErrorMessage = null,
                aiStatusMessage = "Synthesizing voiceover via ${provider.shortBadge}…"
            )
        }

        scope.launch {
            val res = DesktopAiServices.synthesizeSpeech(
                provider = provider,
                apiKey = apiKey,
                text = cleanText,
                voiceId = voiceId,
                speed = speed
            )
            res.fold(
                onSuccess = { outFile ->
                    val probe = mediaEngine.probeMedia(outFile)
                    val atMs = _uiState.value.playheadMs
                    val label = "${provider.shortBadge} TTS: ${cleanText.take(24)}"
                    val durMs = probe.durationMs.coerceAtLeast(800L)
                    val newAudioClip = SharedAudioClip(
                        filePath = outFile.absolutePath,
                        displayName = label,
                        startTimeMs = atMs,
                        sourceDurationMs = durMs,
                        trimStartMs = 0L,
                        trimEndMs = durMs
                    )
                    commit("AI TTS Voiceover") { timeline ->
                        SharedTimelineOps.importAudioClips(timeline, listOf(newAudioClip))
                    }
                    _uiState.update {
                        it.copy(
                            isGeneratingTts = false,
                            aiStatusMessage = "Added ${provider.shortBadge} voiceover to A1",
                            aiErrorMessage = null,
                            statusBanner = "Generated AI voiceover on A1"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isGeneratingTts = false,
                            aiStatusMessage = null,
                            aiErrorMessage = err.localizedMessage ?: "Text-to-Speech failed"
                        )
                    }
                }
            )
        }
    }

    fun openRecentProject(entry: RecentProjectEntry) {
        val file = File(entry.filePath)
        if (!file.exists()) {
            removeRecentProject(entry.filePath)
            _uiState.update { it.copy(statusBanner = "Project file not found on disk: ${file.name}") }
            return
        }
        loadProjectJson(file)
    }

    fun removeRecentProject(filePath: String) {
        val updated = _uiState.value.recentProjects.filterNot { it.filePath == filePath }
        DesktopWorkspaceStore.saveRecentProjects(updated)
        _uiState.update { it.copy(recentProjects = updated) }
    }

    fun openSettings(section: DesktopSettingsSection = DesktopSettingsSection.GENERAL) {
        _uiState.update { it.copy(showSettingsOverlay = true, activeSettingsSection = section) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettingsOverlay = false) }
    }

    fun selectSettingsSection(section: DesktopSettingsSection) {
        _uiState.update { it.copy(activeSettingsSection = section) }
    }

    fun updateDesktopSettings(transform: (DesktopAppSettings) -> DesktopAppSettings) {
        val updated = transform(_uiState.value.desktopSettings)
        DesktopWorkspaceStore.saveSettings(updated)
        _uiState.update { state ->
            state.copy(
                desktopSettings = updated,
                exportFps = updated.defaultExportFps,
                exportResolutionHeight = updated.defaultExportHeight,
                timeline = state.timeline.copy(magneticSnapEnabled = updated.magneticTimeline),
                statusBanner = "Settings updated"
            )
        }
    }

    fun togglePanelVisibility(
        library: Boolean? = null,
        preview: Boolean? = null,
        inspector: Boolean? = null,
        timeline: Boolean? = null
    ) {
        _uiState.update { state ->
            val cur = state.panelVisibility
            val next = cur.copy(
                library = library ?: cur.library,
                preview = preview ?: cur.preview,
                inspector = inspector ?: cur.inspector,
                timeline = timeline ?: cur.timeline
            )
            state.copy(panelVisibility = next, isInspectorVisible = next.inspector)
        }
    }

    fun resetPanelLayout() {
        _uiState.update {
            it.copy(
                panelVisibility = DesktopPanelVisibility(),
                isInspectorVisible = true,
                showAudioMeter = true,
                statusBanner = "Workspace layout reset"
            )
        }
    }

    fun selectLibraryTab(tab: DesktopLibraryTab) {
        _uiState.update { it.copy(activeLibraryTab = tab) }
    }

    fun selectMediaSubFilter(filter: DesktopMediaSubFilter) {
        _uiState.update { it.copy(mediaSubFilter = filter) }
    }

    fun setPreviewPerformanceMode(mode: PreviewPerformanceMode) {
        mediaEngine.clearFrameCache()
        _uiState.update {
            it.copy(
                previewPerformanceMode = mode,
                statusBanner = "Preview mode: ${mode.label} (${mode.targetFps} fps)"
            )
        }
        if (!_uiState.value.isPlaying) {
            refreshPreviewFrame()
        }
    }

    fun cyclePreviewPerformanceMode() {
        setPreviewPerformanceMode(_uiState.value.previewPerformanceMode.next())
    }

    fun toggleHandToolMode() {
        _uiState.update { it.copy(isHandToolMode = !it.isHandToolMode) }
    }

    fun toggleAudioMeter() {
        _uiState.update { it.copy(showAudioMeter = !it.showAudioMeter) }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selection = DesktopSelection.None) }
    }

    fun setTextInputFocused(focused: Boolean) {
        _uiState.update { it.copy(isTextInputFocused = focused) }
    }

    fun toggleShortcutsCheatsheet() {
        _uiState.update { it.copy(showShortcutsCheatsheet = !it.showShortcutsCheatsheet) }
    }

    fun updateViewportWidth(widthDp: Float) {
        if (widthDp > 120f) {
            _uiState.update { it.copy(viewportWidthDp = widthDp) }
        }
    }

    fun zoomIn() {
        _uiState.update { it.copy(zoomState = it.zoomState.zoomIn()) }
    }

    fun zoomOut() {
        _uiState.update { it.copy(zoomState = it.zoomState.zoomOut()) }
    }

    fun scaleZoomBy(factor: Float) {
        _uiState.update { it.copy(zoomState = it.zoomState.scaleBy(factor)) }
    }

    fun setZoomNormalizedSlider(normalized: Float) {
        _uiState.update { it.copy(zoomState = it.zoomState.fromNormalizedSlider(normalized)) }
    }

    fun fitTimelineToView() {
        _uiState.update { state ->
            val fitted = state.zoomState.fitToViewport(
                totalDurationMs = state.timeline.totalDurationMs.coerceAtLeast(5_000L),
                viewportWidthDp = state.viewportWidthDp
            )
            state.copy(zoomState = fitted, statusBanner = "Timeline fitted (${fitted.zoomPercent}%)")
        }
    }

    fun handleShortcut(
        action: DesktopShortcutAction,
        onSaveProjectDialog: () -> Unit,
        onOpenProjectDialog: () -> Unit
    ) {
        when (action) {
            DesktopShortcutAction.TOGGLE_PLAY_PAUSE -> togglePlayPause()
            DesktopShortcutAction.SHUTTLE_REVERSE -> shuttleReverse()
            DesktopShortcutAction.SHUTTLE_PAUSE -> pausePlayback()
            DesktopShortcutAction.SHUTTLE_FORWARD -> shuttleForward()
            DesktopShortcutAction.STEP_FRAME_BACK -> stepFrame(-33L)
            DesktopShortcutAction.STEP_FRAME_FORWARD -> stepFrame(33L)
            DesktopShortcutAction.JUMP_BACK_1S -> stepFrame(-1_000L)
            DesktopShortcutAction.JUMP_FORWARD_1S -> stepFrame(1_000L)
            DesktopShortcutAction.JUMP_START -> scrubTo(0L, allowSnap = false)
            DesktopShortcutAction.JUMP_END -> scrubTo(_uiState.value.timeline.totalDurationMs, allowSnap = false)
            DesktopShortcutAction.SPLIT_AT_PLAYHEAD -> splitAtPlayhead()
            DesktopShortcutAction.TRIM_IN_TO_PLAYHEAD -> trimSelectedToPlayhead(trimIn = true)
            DesktopShortcutAction.TRIM_OUT_TO_PLAYHEAD -> trimSelectedToPlayhead(trimIn = false)
            DesktopShortcutAction.DUPLICATE_SELECTED -> duplicateSelected()
            DesktopShortcutAction.DELETE_SELECTED -> deleteSelected()
            DesktopShortcutAction.TOGGLE_REVERSE_CLIP -> toggleReverseSelected()
            DesktopShortcutAction.INSERT_FREEZE_FRAME -> insertFreezeFrameAtPlayhead()
            DesktopShortcutAction.TOGGLE_MUTE_ALL -> toggleMuteAllImportedVideos()
            DesktopShortcutAction.TOGGLE_MAGNETIC_SNAP -> toggleMagneticSnap()
            DesktopShortcutAction.ADD_MARKER -> addChapterMarker("Chapter ${_uiState.value.timeline.chapterMarkers.size + 1}")
            DesktopShortcutAction.JUMP_PREV_MARKER -> jumpToRelativeMarker(next = false)
            DesktopShortcutAction.JUMP_NEXT_MARKER -> jumpToRelativeMarker(next = true)
            DesktopShortcutAction.ZOOM_IN -> zoomIn()
            DesktopShortcutAction.ZOOM_OUT -> zoomOut()
            DesktopShortcutAction.ZOOM_FIT -> fitTimelineToView()
            DesktopShortcutAction.UNDO -> undo()
            DesktopShortcutAction.REDO -> redo()
            DesktopShortcutAction.SAVE_PROJECT -> onSaveProjectDialog()
            DesktopShortcutAction.OPEN_PROJECT -> onOpenProjectDialog()
            DesktopShortcutAction.TOGGLE_CHEATSHEET -> toggleShortcutsCheatsheet()
            DesktopShortcutAction.SWITCH_WORKSPACE_MEDIA -> switchWorkspace(SharedWorkspacePage.MEDIA)
            DesktopShortcutAction.SWITCH_WORKSPACE_CUT -> switchWorkspace(SharedWorkspacePage.CUT)
            DesktopShortcutAction.SWITCH_WORKSPACE_EDIT -> switchWorkspace(SharedWorkspacePage.EDIT)
            DesktopShortcutAction.SWITCH_WORKSPACE_FUSION -> switchWorkspace(SharedWorkspacePage.FUSION)
            DesktopShortcutAction.SWITCH_WORKSPACE_COLOR -> switchWorkspace(SharedWorkspacePage.COLOR)
            DesktopShortcutAction.SWITCH_WORKSPACE_FAIRLIGHT -> switchWorkspace(SharedWorkspacePage.FAIRLIGHT)
            DesktopShortcutAction.SWITCH_WORKSPACE_DELIVER -> switchWorkspace(SharedWorkspacePage.DELIVER)
        }
    }

    /**
     * Switches between the 7 studio workspaces (Media, Cut, Edit, Fusion, Color, Fairlight, Deliver)
     * purely via state updates — never stopping playback, never dropping the preview frame or timeline,
     * and never re-initializing [mediaEngine] or [analysisEngine].
     */
    fun switchWorkspace(page: SharedWorkspacePage) {
        _uiState.update { current ->
            val contextualInspector = when (page) {
                SharedWorkspacePage.MEDIA -> current.activeInspector
                SharedWorkspacePage.CUT -> DesktopInspectorTab.CLIP
                SharedWorkspacePage.EDIT -> current.activeInspector
                SharedWorkspacePage.FUSION -> DesktopInspectorTab.PRO_FX
                SharedWorkspacePage.COLOR -> DesktopInspectorTab.COLOR
                SharedWorkspacePage.FAIRLIGHT -> DesktopInspectorTab.AUDIO
                SharedWorkspacePage.DELIVER -> DesktopInspectorTab.EXPORT
            }
            val contextualLibrary = when (page) {
                SharedWorkspacePage.MEDIA -> DesktopLibraryTab.MEDIA
                SharedWorkspacePage.FUSION -> DesktopLibraryTab.EFFECTS
                SharedWorkspacePage.COLOR -> DesktopLibraryTab.FILTERS
                SharedWorkspacePage.FAIRLIGHT -> DesktopLibraryTab.AUDIO
                else -> current.activeLibraryTab
            }
            current.copy(
                activeScreen = DesktopScreenMode.STUDIO_WORKSPACE,
                activeWorkspace = page,
                activeInspector = contextualInspector,
                activeLibraryTab = contextualLibrary,
                statusBanner = "Workspace: ${page.label} (${page.shortcutHint})"
            )
        }
    }

    /**
     * Runs the shared local FFmpeg analysis engine (codec metadata, scene detection,
     * waveform generation, and silence intervals) for [filePath] without blocking UI rendering.
     */
    fun analyzeMediaAsset(filePath: String, forceRefresh: Boolean = false) {
        if (filePath.isBlank()) return
        if (!forceRefresh && _uiState.value.mediaAnalysisReports.containsKey(filePath)) return
        if (filePath in _uiState.value.analyzingMediaPaths) return

        _uiState.update {
            it.copy(
                analyzingMediaPaths = it.analyzingMediaPaths + filePath,
                statusBanner = "Analyzing media locally with FFmpeg…"
            )
        }

        scope.launch {
            val report = runCatching {
                analysisEngine.analyzeMedia(
                    mediaPath = filePath,
                    forceRefresh = forceRefresh
                )
            }.getOrNull()

            _uiState.update { cur ->
                val updatedReports = if (report != null) {
                    cur.mediaAnalysisReports + (filePath to report)
                } else {
                    cur.mediaAnalysisReports
                }
                val summary = report?.let {
                    "Analysis complete: ${it.metadata.summaryLine} • ${it.scenes.size} scenes • ${it.waveform.silenceRanges.size} silences"
                } ?: "Local media analysis failed — check FFmpeg installation"
                cur.copy(
                    mediaAnalysisReports = updatedReports,
                    analyzingMediaPaths = cur.analyzingMediaPaths - filePath,
                    statusBanner = summary
                )
            }
        }
    }

    /**
     * Applies detected scene-cut timestamps from [mediaAnalysisReports] as undoable
     * blade splits on the selected video clip.
     */
    fun applyAutoSceneSplits(clipId: String) {
        val current = _uiState.value
        val clip = current.timeline.videoClips.firstOrNull { it.id == clipId } ?: return
        val report = current.mediaAnalysisReports[clip.filePath] ?: return
        val cutPointsMs = report.scenes
            .map { it.timestampMs }
            .filter { ts -> ts > clip.trimStartMs + 350L && ts < clip.trimEndMs - 350L }
            .sorted()
        if (cutPointsMs.isEmpty()) {
            _uiState.update { it.copy(statusBanner = "No interior scene cuts found inside trimmed clip bounds") }
            return
        }

        commit("Auto-Split ${cutPointsMs.size} Scenes") { tl ->
            val idx = tl.videoClips.indexOfFirst { it.id == clipId }
            if (idx < 0) return@commit tl
            val target = tl.videoClips[idx]
            val boundaries = listOf(target.trimStartMs) + cutPointsMs + listOf(target.trimEndMs)
            val pieces = mutableListOf<SharedVideoClip>()
            var runningStart = target.timelineStartMs
            for (i in 0 until boundaries.lastIndex) {
                val segIn = boundaries[i]
                val segOut = boundaries[i + 1]
                if (segOut - segIn < 200L) continue
                val piece = target.copy(
                    id = if (i == 0) target.id else java.util.UUID.randomUUID().toString(),
                    displayName = "${target.displayName} [${i + 1}]",
                    trimStartMs = segIn,
                    trimEndMs = segOut,
                    timelineStartMs = runningStart
                )
                pieces += piece
                runningStart += piece.durationMs
            }
            if (pieces.size <= 1) return@commit tl
            val updated = tl.videoClips.toMutableList()
            updated.removeAt(idx)
            updated.addAll(idx, pieces)
            tl.copy(videoClips = updated)
        }
        _uiState.update { it.copy(statusBanner = "Applied ${cutPointsMs.size} automated scene splits") }
    }

    fun updateProjectTitle(title: String) {
        val cleaned = title.trim().ifBlank { "Untitled LumaCut Project" }
        commit("Rename Project") { it.copy(projectTitle = cleaned) }
    }

    fun setAspectRatio(ratio: SharedAspectRatio) {
        commit("Aspect ${ratio.label}") { it.copy(aspectRatio = ratio) }
    }

    fun selectInspector(tab: DesktopInspectorTab) {
        _uiState.update { it.copy(activeInspector = tab, isInspectorVisible = true) }
    }

    fun toggleInspectorVisibility() {
        _uiState.update { it.copy(isInspectorVisible = !it.isInspectorVisible) }
    }

    fun selectVideoClip(clipId: String) {
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Video(clipId),
                activeInspector = if (it.activeInspector == DesktopInspectorTab.EXPORT) DesktopInspectorTab.CLIP else it.activeInspector
            )
        }
    }

    fun selectAudioClip(clipId: String) {
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Audio(clipId),
                activeInspector = DesktopInspectorTab.AUDIO,
                isInspectorVisible = true
            )
        }
    }

    fun selectTextOverlay(overlayId: String) {
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Text(overlayId),
                activeInspector = DesktopInspectorTab.TEXT,
                isInspectorVisible = true
            )
        }
    }

    /**
     * Imports video or image files into the project's Media Bin ONLY (never auto-drops onto timeline).
     * Users then explicitly place any bin item onto V1, V2, V3… with one click.
     */
    fun importVideoFiles(files: List<File>) {
        if (files.isEmpty()) return
        scope.launch {
            _uiState.update { it.copy(isImporting = true, statusBanner = "Importing ${files.size} media item(s) to Media Bin...") }
            val imageExts = setOf("png", "jpg", "jpeg", "webp")
            val validFiles = files.filter { it.exists() && it.isFile }
            val assets = validFiles.map { file ->
                val ext = file.extension.lowercase()
                val isImage = ext in imageExts
                val probe = mediaEngine.probeMedia(file)
                SharedMediaAsset(
                    filePath = file.absolutePath,
                    displayName = file.nameWithoutExtension,
                    kind = if (isImage) SharedMediaKind.IMAGE else SharedMediaKind.VIDEO,
                    durationMs = probe.durationMs,
                    width = probe.width,
                    height = probe.height,
                    hasAudioStream = !isImage && probe.hasAudioStream
                )
            }
            if (assets.isNotEmpty()) {
                commit("Import ${assets.size} Media to Bin") { SharedTimelineOps.addMediaBinAssets(it, assets) }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        activeLibraryTab = DesktopLibraryTab.MEDIA,
                        statusBanner = "Added ${assets.size} item(s) to Media Bin — click +V1 / +V2 to add to timeline"
                    )
                }
                generateThumbnailsForBinAssets(assets)
                autoGenerateProxiesForHighResAssets(assets)
            } else {
                _uiState.update { it.copy(isImporting = false, statusBanner = null) }
            }
        }
    }

    /**
     * Automatically builds lightweight 720p H.264 proxies in the background whenever 4K / high-res
     * videos (>= 2560x1440) are imported so playback and scrubbing stay smooth without laptop lag.
     */
    private fun autoGenerateProxiesForHighResAssets(assets: List<SharedMediaAsset>) {
        val highRes = assets.filter { it.isHighRes4K && it.proxyFilePath.isNullOrBlank() }
        if (highRes.isEmpty()) return
        scope.launch {
            for (asset in highRes) {
                val srcFile = File(asset.filePath)
                if (!srcFile.exists()) continue
                _uiState.update { cur ->
                    cur.copy(
                        isGeneratingProxy = true,
                        proxyGeneratingPaths = cur.proxyGeneratingPaths + asset.filePath,
                        statusBanner = "Auto-generating 720p proxy for 4K '${asset.displayName}'..."
                    )
                }
                val proxyFile = mediaEngine.generateProxy720p(srcFile)
                if (proxyFile != null) {
                    val updated = SharedTimelineOps.assignProxyForSourcePath(
                        state = commandStack.currentState,
                        sourceFilePath = asset.filePath,
                        proxyFilePath = proxyFile.absolutePath
                    )
                    commandStack.reset(updated)
                    _uiState.update { cur ->
                        cur.copy(
                            timeline = updated,
                            proxyGeneratingPaths = cur.proxyGeneratingPaths - asset.filePath,
                            isGeneratingProxy = (cur.proxyGeneratingPaths - asset.filePath).isNotEmpty(),
                            statusBanner = "720p proxy ready for '${asset.displayName}' (4K preserved for export)"
                        )
                    }
                    refreshPreviewFrame()
                } else {
                    _uiState.update { cur ->
                        val nextPaths = cur.proxyGeneratingPaths - asset.filePath
                        cur.copy(
                            proxyGeneratingPaths = nextPaths,
                            isGeneratingProxy = nextPaths.isNotEmpty()
                        )
                    }
                }
            }
        }
    }

    /**
     * Imports audio files into the project's Media Bin ONLY (never auto-drops onto timeline).
     * Users then explicitly place any audio item onto A1, A2, A3… at the playhead.
     */
    fun importAudioFiles(files: List<File>) {
        if (files.isEmpty()) return
        scope.launch {
            _uiState.update { it.copy(isImporting = true, statusBanner = "Importing ${files.size} audio file(s) to Media Bin...") }
            val assets = files.filter { it.exists() && it.isFile }.map { file ->
                val probe = mediaEngine.probeMedia(file)
                SharedMediaAsset(
                    filePath = file.absolutePath,
                    displayName = file.nameWithoutExtension,
                    kind = SharedMediaKind.AUDIO,
                    durationMs = probe.durationMs,
                    width = 0,
                    height = 0,
                    hasAudioStream = true
                )
            }
            if (assets.isNotEmpty()) {
                commit("Import ${assets.size} Audio to Bin") { SharedTimelineOps.addMediaBinAssets(it, assets) }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        activeLibraryTab = DesktopLibraryTab.MEDIA,
                        statusBanner = "Added ${assets.size} audio file(s) to Media Bin — click +A1 / +A2 to add to timeline"
                    )
                }
            } else {
                _uiState.update { it.copy(isImporting = false, statusBanner = null) }
            }
        }
    }

    private fun generateThumbnailsForBinAssets(assets: List<SharedMediaAsset>) {
        val visualAssets = assets.filter { it.kind == SharedMediaKind.VIDEO || it.kind == SharedMediaKind.IMAGE }
        if (visualAssets.isEmpty()) return
        scope.launch {
            for (asset in visualAssets) {
                if (_uiState.value.mediaBinThumbnails.containsKey(asset.id)) continue
                val result = thumbnailGenerator.generateAndCacheThumbnail(
                    videoFile = File(asset.filePath),
                    trimStartMs = 0L,
                    sourceDurationMs = asset.durationMs
                )
                if (result != null) {
                    _uiState.update { cur ->
                        cur.copy(mediaBinThumbnails = cur.mediaBinThumbnails + (asset.id to result.second))
                    }
                }
            }
        }
    }

    fun removeMediaBinAsset(assetId: String) {
        commit("Remove Bin Asset") { SharedTimelineOps.removeMediaBinAsset(it, assetId) }
        _uiState.update { it.copy(mediaBinThumbnails = it.mediaBinThumbnails - assetId) }
    }

    fun addMediaAssetToVideoTrack(assetId: String, trackIndex: Int) {
        val state = _uiState.value
        if (state.timeline.trackFlags.videoTrackLocked) {
            _uiState.update { it.copy(statusBanner = "Unlock Video track to place clips") }
            return
        }
        val asset = state.timeline.mediaBin.firstOrNull { it.id == assetId } ?: return
        if (asset.kind == SharedMediaKind.AUDIO) return

        val safeTrack = trackIndex.coerceIn(0, 7)
        val isOverlay = safeTrack > 0
        val defaultScale = if (isOverlay && state.timeline.baseVideoClips().isNotEmpty()) 0.52f else 1.0f
        val clip = SharedVideoClip(
            filePath = asset.filePath,
            displayName = asset.displayName,
            sourceDurationMs = asset.durationMs.coerceAtLeast(500L),
            trimStartMs = 0L,
            trimEndMs = asset.durationMs.coerceAtLeast(500L),
            hasAudioStream = asset.hasAudioStream,
            width = asset.width.coerceAtLeast(320),
            height = asset.height.coerceAtLeast(180),
            isFreezeFrame = asset.kind == SharedMediaKind.IMAGE,
            proxyFilePath = asset.proxyFilePath,
            trackIndex = safeTrack,
            timelineStartMs = if (isOverlay) state.playheadMs else 0L,
            scale = defaultScale,
            offsetXNorm = 0.5f,
            offsetYNorm = 0.5f,
            opacity = 1f
        )
        commit("Add '${asset.displayName}' to V${safeTrack + 1}") {
            SharedTimelineOps.importVideoClips(it, listOf(clip))
        }
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Video(clip.id),
                activeInspector = DesktopInspectorTab.CLIP,
                statusBanner = if (isOverlay) {
                    "Placed '${asset.displayName}' centered on layer V${safeTrack + 1}"
                } else {
                    "Appended '${asset.displayName}' to main track V1"
                }
            )
        }
        refreshPreviewFrame()
    }

    fun addMediaAssetToAudioTrack(assetId: String, trackIndex: Int) {
        val state = _uiState.value
        if (state.timeline.trackFlags.audioTrackLocked) {
            _uiState.update { it.copy(statusBanner = "Unlock Audio track to place clips") }
            return
        }
        val asset = state.timeline.mediaBin.firstOrNull { it.id == assetId } ?: return
        val safeTrack = trackIndex.coerceIn(0, 7)
        val clip = SharedAudioClip(
            filePath = asset.filePath,
            displayName = asset.displayName,
            startTimeMs = state.playheadMs,
            sourceDurationMs = asset.durationMs.coerceAtLeast(500L),
            trimStartMs = 0L,
            trimEndMs = asset.durationMs.coerceAtLeast(500L),
            trackIndex = safeTrack
        )
        commit("Add '${asset.displayName}' to A${safeTrack + 1}") {
            SharedTimelineOps.importAudioClips(it, listOf(clip))
        }
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Audio(clip.id),
                activeInspector = DesktopInspectorTab.AUDIO,
                isInspectorVisible = true,
                statusBanner = "Placed '${asset.displayName}' on audio track A${safeTrack + 1}"
            )
        }
        restartAudioPreviewIfPlaying()
    }

    fun addVideoTrackLayer() {
        commit("Add Video Layer") { SharedTimelineOps.addVideoTrackLayer(it) }
        val count = _uiState.value.timeline.effectiveVideoTrackCount
        _uiState.update { it.copy(statusBanner = "Added Video Layer V$count") }
    }

    fun addAudioTrackLayer() {
        commit("Add Audio Track") { SharedTimelineOps.addAudioTrackLayer(it) }
        val count = _uiState.value.timeline.effectiveAudioTrackCount
        _uiState.update { it.copy(statusBanner = "Added Audio Track A$count") }
    }

    fun updateSelectedVideoLayerTransform(
        trackIndex: Int? = null,
        timelineStartMs: Long? = null,
        scale: Float? = null,
        offsetXNorm: Float? = null,
        offsetYNorm: Float? = null,
        opacity: Float? = null,
        rotationDeg: Float? = null
    ) {
        val snap = _uiState.value
        val target = snap.selectedVideoClip
            ?: snap.timeline.videoClipAt(snap.playheadMs)?.clip
            ?: snap.timeline.overlayVideoClipsAt(snap.playheadMs).lastOrNull()?.clip
            ?: return
        commit("Update Video Layer Transform") {
            val nextState = SharedTimelineOps.updateVideoLayerTransform(
                state = it,
                clipId = target.id,
                trackIndex = trackIndex,
                timelineStartMs = timelineStartMs,
                scale = scale,
                offsetXNorm = offsetXNorm,
                offsetYNorm = offsetYNorm,
                opacity = opacity,
                rotationDeg = rotationDeg
            )
            // If clip already has keyframes, auto-update keyframe at playhead so animation reflects the edit immediately
            val updatedClip = nextState.videoClips.firstOrNull { c -> c.id == target.id }
            if (updatedClip != null && updatedClip.keyframes.isNotEmpty()) {
                val range = nextState.allVideoClipRanges().firstOrNull { r -> r.clip.id == target.id }
                val localMs = if (range != null) (snap.playheadMs - range.startMs).coerceIn(0L, updatedClip.durationMs) else 0L
                val eval = SharedKeyframeEvaluator.evaluate(updatedClip, localMs)
                val existingAtTime = updatedClip.keyframes.firstOrNull { k -> kotlin.math.abs(k.timeOffsetMs - localMs) <= 60L }
                val kf = SharedTransformKeyframe(
                    id = existingAtTime?.id ?: java.util.UUID.randomUUID().toString(),
                    timeOffsetMs = localMs,
                    scale = scale ?: eval.scale,
                    opacity = opacity ?: eval.opacity,
                    rotationDeg = rotationDeg ?: eval.rotationDeg,
                    offsetXNorm = offsetXNorm ?: eval.offsetXNorm,
                    offsetYNorm = offsetYNorm ?: eval.offsetYNorm,
                    easing = existingAtTime?.easing ?: SharedEasingCurve.EASE_IN_OUT
                )
                SharedTimelineOps.upsertVideoKeyframe(nextState, target.id, kf)
            } else {
                nextState
            }
        }
        refreshPreviewFrame()
    }

    fun toggleKeyframeDrawer() {
        _uiState.update { it.copy(showKeyframeDrawer = !it.showKeyframeDrawer) }
    }

    fun selectKeyframeProperty(property: SharedKeyframeProperty) {
        _uiState.update { it.copy(selectedKeyframeProperty = property) }
    }

    fun selectKeyframe(keyframeId: String?) {
        _uiState.update { it.copy(selectedKeyframeId = keyframeId) }
    }

    fun addOrUpdateKeyframeAtPlayhead(easing: SharedEasingCurve = SharedEasingCurve.EASE_IN_OUT) {
        val snap = _uiState.value
        val targetRange = snap.selectedVideoClip?.let { sel ->
            snap.timeline.allVideoClipRanges().firstOrNull { it.clip.id == sel.id }
        } ?: snap.timeline.videoClipAt(snap.playheadMs)
            ?: snap.timeline.overlayVideoClipsAt(snap.playheadMs).lastOrNull()
            ?: return
        val clip = targetRange.clip
        val localMs = (snap.playheadMs - targetRange.startMs).coerceIn(0L, clip.durationMs)
        val eval = SharedKeyframeEvaluator.evaluate(clip, localMs)
        val kf = SharedTransformKeyframe(
            timeOffsetMs = localMs,
            scale = eval.scale,
            opacity = eval.opacity,
            rotationDeg = eval.rotationDeg,
            offsetXNorm = eval.offsetXNorm,
            offsetYNorm = eval.offsetYNorm,
            easing = easing
        )
        commit("Add Keyframe at ${com.lumacut.shared.formatSharedTimecode(localMs)}") {
            SharedTimelineOps.upsertVideoKeyframe(it, clip.id, kf)
        }
        val persisted = _uiState.value.timeline.videoClips.firstOrNull { it.id == clip.id }
            ?.keyframes?.minByOrNull { kotlin.math.abs(it.timeOffsetMs - localMs) }
        _uiState.update {
            it.copy(
                selection = DesktopSelection.Video(clip.id),
                selectedKeyframeId = persisted?.id ?: kf.id,
                showKeyframeDrawer = true,
                statusBanner = "Keyframe added at ${com.lumacut.shared.formatSharedTimecode(localMs)} (${easing.label})"
            )
        }
    }

    fun deleteKeyframe(clipId: String, keyframeId: String) {
        commit("Delete Keyframe") { SharedTimelineOps.deleteVideoKeyframe(it, clipId, keyframeId) }
        _uiState.update {
            it.copy(
                selectedKeyframeId = if (it.selectedKeyframeId == keyframeId) null else it.selectedKeyframeId,
                statusBanner = "Deleted keyframe"
            )
        }
    }

    fun moveKeyframe(clipId: String, keyframeId: String, newLocalMs: Long) {
        commit("Move Keyframe") { SharedTimelineOps.moveVideoKeyframe(it, clipId, keyframeId, newLocalMs) }
    }

    fun setKeyframeEasing(clipId: String, keyframeId: String, easing: SharedEasingCurve) {
        commit("Keyframe Curve: ${easing.label}") {
            SharedTimelineOps.updateVideoKeyframeEasing(it, clipId, keyframeId, easing)
        }
        _uiState.update { it.copy(statusBanner = "Easing curve set to ${easing.label}") }
    }

    fun moveSelectedAudioToTrack(trackIndex: Int) {
        val target = _uiState.value.selectedAudioClip ?: return
        commit("Move Audio to A${trackIndex + 1}") {
            SharedTimelineOps.updateAudioClipTrack(it, target.id, trackIndex)
        }
    }

    fun toggleMuteAllImportedVideos() {
        val wasPlaying = _uiState.value.isPlaying
        commit("Toggle Mute All Clips") { SharedTimelineOps.toggleMuteAllImportedVideos(it) }
        val muted = _uiState.value.timeline.muteAllImportedVideos
        _uiState.update {
            it.copy(
                statusBanner = if (muted) "All imported video clips muted (music kept active)" else "Imported video clips unmuted"
            )
        }
        if (wasPlaying) restartAudioPreviewIfPlaying()
    }

    fun toggleMagneticSnap() {
        commit("Toggle Magnetic Snap") { SharedTimelineOps.toggleMagneticSnap(it) }
        val enabled = _uiState.value.timeline.magneticSnapEnabled
        _uiState.update {
            it.copy(statusBanner = if (enabled) "Magnetic Snap ON" else "Magnetic Snap OFF")
        }
    }

    fun toggleTrackLock(track: SharedTrackKind) {
        commit("Lock ${track.name}") { SharedTimelineOps.toggleTrackLock(it, track) }
    }

    fun toggleTrackSolo(track: SharedTrackKind) {
        val wasPlaying = _uiState.value.isPlaying
        commit("Solo ${track.name}") { SharedTimelineOps.toggleTrackSolo(it, track) }
        if (wasPlaying) restartAudioPreviewIfPlaying()
    }

    fun updateSelectedVideoAudio(
        volume: Float? = null,
        isMuted: Boolean? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Adjust Clip Audio") {
            SharedTimelineOps.updateVideoAudio(it, target.id, volume, isMuted, fadeInMs, fadeOutMs)
        }
        restartAudioPreviewIfPlaying()
    }

    fun updateSelectedAudioClip(
        startTimeMs: Long? = null,
        volume: Float? = null,
        isMuted: Boolean? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ) {
        val target = _uiState.value.selectedAudioClip ?: return
        commit("Adjust Audio Track") {
            SharedTimelineOps.updateAudioClip(it, target.id, startTimeMs, volume, isMuted, fadeInMs, fadeOutMs)
        }
        restartAudioPreviewIfPlaying()
    }

    fun updateSelectedVideoSpeed(speed: Float) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Speed ${String.format("%.2fx", speed)}") {
            SharedTimelineOps.updateVideoSpeed(it, target.id, speed)
        }
    }

    fun toggleReverseSelected() {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Toggle Reverse") { SharedTimelineOps.toggleVideoReverse(it, target.id) }
        val nowRev = _uiState.value.timeline.videoClips.firstOrNull { it.id == target.id }?.isReversed == true
        _uiState.update { it.copy(statusBanner = if (nowRev) "Reversed '${target.displayName}'" else "Restored forward playback") }
    }

    fun insertFreezeFrameAtPlayhead() {
        val snap = _uiState.value
        val range = snap.timeline.videoClipAt(snap.playheadMs) ?: return
        if (snap.timeline.trackFlags.videoTrackLocked) {
            _uiState.update { it.copy(statusBanner = "Unlock V1 Video track to insert freeze frame") }
            return
        }
        val localMs = (snap.playheadMs - range.startMs).coerceAtLeast(0L)
        val sourceMs = (range.clip.trimStartMs + (localMs * range.clip.safeSpeed).toLong())
            .coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)

        scope.launch {
            _uiState.update { it.copy(statusBanner = "Capturing freeze frame...") }
            val png = mediaEngine.captureFreezeFramePng(range.clip, sourceMs)
            if (png != null) {
                commit("Insert Freeze Frame") {
                    SharedTimelineOps.insertFreezeFrame(it, snap.playheadMs, png.absolutePath, 2_000L)
                }
                _uiState.update { it.copy(statusBanner = "Inserted 2.0s Freeze Frame") }
                refreshPreviewFrame()
            } else {
                _uiState.update { it.copy(statusBanner = "Freeze frame requires FFmpeg") }
            }
        }
    }

    fun updateSelectedColorGrade(grade: SharedColorGrade) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Color Grade (${grade.preset.label})") {
            SharedTimelineOps.updateVideoColorGrade(it, target.id, grade)
        }
        refreshPreviewFrame()
    }

    fun applySelectedColorToAll() {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Apply Color to All Clips") {
            SharedTimelineOps.applyColorGradeToAll(it, target.colorGrade)
        }
        _uiState.update { it.copy(statusBanner = "Applied '${target.colorGrade.preset.label}' to all clips") }
        refreshPreviewFrame()
    }

    fun addTextOverlay(
        text: String,
        position: SharedTextPosition = SharedTextPosition.LOWER_THIRD,
        colorHex: String = "#FFFFFF",
        fontSizeSp: Int = 44
    ) {
        val playhead = _uiState.value.playheadMs
        commit("Add Text Overlay") {
            SharedTimelineOps.addTextOverlay(it, text, playhead, 3_000L, fontSizeSp, colorHex, position)
        }
        val added = _uiState.value.timeline.textOverlays.lastOrNull()
        if (added != null) {
            _uiState.update {
                it.copy(
                    selection = DesktopSelection.Text(added.id),
                    activeInspector = DesktopInspectorTab.TEXT,
                    isInspectorVisible = true,
                    statusBanner = "Added title '${added.text}'"
                )
            }
        }
    }

    fun updateSelectedTextOverlay(transform: (SharedTextOverlay) -> SharedTextOverlay) {
        val sel = _uiState.value.selectedTextOverlay ?: return
        commit("Edit Text Overlay") { SharedTimelineOps.updateTextOverlay(it, sel.id, transform) }
    }

    fun addChapterMarker(title: String) {
        val at = _uiState.value.playheadMs
        commit("Add Chapter Marker") { SharedTimelineOps.addChapterMarker(it, title, at) }
        _uiState.update { it.copy(statusBanner = "Dropped marker '$title'") }
    }

    fun deleteChapterMarker(id: String) {
        commit("Delete Chapter Marker") { SharedTimelineOps.deleteChapterMarker(it, id) }
    }

    fun jumpToRelativeMarker(next: Boolean) {
        val markers = _uiState.value.timeline.chapterMarkers.sortedBy { it.timeMs }
        if (markers.isEmpty()) return
        val now = _uiState.value.playheadMs
        val target = if (next) {
            markers.firstOrNull { it.timeMs > now + 50L } ?: markers.first()
        } else {
            markers.lastOrNull { it.timeMs < now - 50L } ?: markers.last()
        }
        scrubTo(target.timeMs, allowSnap = false)
        _uiState.update { it.copy(statusBanner = "Jumped to '${target.title}'") }
    }

    fun trimSelectedVideo(trimStartMs: Long, trimEndMs: Long) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Trim Clip") { SharedTimelineOps.trimVideoClip(it, target.id, trimStartMs, trimEndMs) }
        refreshPreviewFrame()
    }

    fun trimSelectedToPlayhead(trimIn: Boolean) {
        val preferred = (_uiState.value.selection as? DesktopSelection.Video)?.clipId
        commit(if (trimIn) "Trim In to Playhead" else "Trim Out to Playhead") {
            SharedTimelineOps.trimVideoToPlayhead(it, preferred, _uiState.value.playheadMs, trimIn)
        }
        refreshPreviewFrame()
    }

    fun splitAtPlayhead() {
        val preferred = (_uiState.value.selection as? DesktopSelection.Video)?.clipId
        val beforeCount = _uiState.value.timeline.videoClips.size
        commit("Split Clip") { SharedTimelineOps.splitVideoAtPlayhead(it, _uiState.value.playheadMs, preferred) }
        if (_uiState.value.timeline.videoClips.size == beforeCount) {
            _uiState.update {
                it.copy(
                    statusBanner = if (it.timeline.trackFlags.videoTrackLocked) "V1 Video track is locked"
                    else "Move playhead inside a clip to split"
                )
            }
        }
    }

    fun duplicateSelected() {
        when (val sel = _uiState.value.selection) {
            is DesktopSelection.Video -> {
                commit("Duplicate Video Clip") { SharedTimelineOps.duplicateVideoClip(it, sel.clipId) }
                _uiState.update { it.copy(statusBanner = "Duplicated video clip") }
            }
            is DesktopSelection.Audio -> {
                commit("Duplicate Audio Track") { SharedTimelineOps.duplicateAudioClip(it, sel.clipId) }
                _uiState.update { it.copy(statusBanner = "Duplicated audio clip") }
            }
            else -> Unit
        }
    }

    fun reorderSelectedVideo(moveLeft: Boolean) {
        val target = _uiState.value.selectedVideoClip ?: return
        commit(if (moveLeft) "Move Clip Left" else "Move Clip Right") {
            SharedTimelineOps.reorderVideoClip(it, target.id, moveLeft)
        }
        refreshPreviewFrame()
    }

    fun deleteSelected() {
        when (val sel = _uiState.value.selection) {
            is DesktopSelection.Video -> {
                commit("Ripple Delete Video") { SharedTimelineOps.deleteVideoClip(it, sel.clipId) }
                _uiState.update { it.copy(selection = DesktopSelection.None) }
                refreshPreviewFrame()
            }
            is DesktopSelection.Audio -> {
                commit("Delete Audio Track") { SharedTimelineOps.deleteAudioClip(it, sel.clipId) }
                _uiState.update { it.copy(selection = DesktopSelection.None) }
            }
            is DesktopSelection.Text -> {
                commit("Delete Text Overlay") { SharedTimelineOps.deleteTextOverlay(it, sel.overlayId) }
                _uiState.update { it.copy(selection = DesktopSelection.None) }
            }
            DesktopSelection.None -> Unit
        }
        restartAudioPreviewIfPlaying()
    }

    fun saveProjectJson(file: File) {
        val snap = _uiState.value
        runCatching {
            val json = SharedProjectJsonCodec.encode(snap.timeline)
            file.parentFile?.mkdirs()
            file.writeText(json)
        }.fold(
            onSuccess = {
                val firstVideoPath = snap.timeline.videoClips.firstOrNull()?.filePath.orEmpty()
                val existingThumb = snap.recentProjects.firstOrNull { it.filePath == file.absolutePath }?.thumbnailPath.orEmpty()
                val entry = RecentProjectEntry(
                    filePath = file.absolutePath,
                    title = snap.timeline.projectTitle,
                    durationMs = snap.timeline.totalDurationMs,
                    resolutionLabel = "${snap.exportResolutionHeight}p · ${snap.timeline.aspectRatio.label}",
                    fps = snap.exportFps,
                    updatedAtMs = System.currentTimeMillis(),
                    firstVideoPath = firstVideoPath,
                    thumbnailPath = existingThumb
                )
                val updatedRecents = (listOf(entry) + snap.recentProjects.filterNot { it.filePath == entry.filePath }).take(12)
                DesktopWorkspaceStore.saveRecentProjects(updatedRecents)
                _uiState.update {
                    it.copy(
                        currentProjectFile = file,
                        isProjectDirty = false,
                        recentProjects = updatedRecents,
                        statusBanner = "Saved project to ${file.name}"
                    )
                }
                // Refresh project thumbnail asynchronously so Welcome Hub displays the latest opening frame
                scope.launch {
                    val generated = thumbnailGenerator.generateForTimeline(snap.timeline)
                    if (generated != null) {
                        val (thumbFile, bitmap) = generated
                        val patched = _uiState.value.recentProjects.map {
                            if (it.filePath == file.absolutePath) it.copy(thumbnailPath = thumbFile.absolutePath) else it
                        }
                        DesktopWorkspaceStore.saveRecentProjects(patched)
                        _uiState.update { cur ->
                            cur.copy(
                                recentProjects = patched,
                                recentThumbnails = cur.recentThumbnails + (file.absolutePath to bitmap)
                            )
                        }
                    }
                }
            },
            onFailure = { err -> _uiState.update { it.copy(statusBanner = "Save failed: ${err.message}") } }
        )
    }

    fun loadProjectJson(file: File) {
        pausePlayback()
        runCatching {
            val text = file.readText()
            SharedProjectJsonCodec.decode(text).getOrThrow()
        }.fold(
            onSuccess = { loaded ->
                commandStack.reset(loaded)
                syncFromStack(loaded)
                val snap = _uiState.value
                val firstVideoPath = loaded.videoClips.firstOrNull()?.filePath.orEmpty()
                val existingThumb = snap.recentProjects.firstOrNull { it.filePath == file.absolutePath }?.thumbnailPath.orEmpty()
                val entry = RecentProjectEntry(
                    filePath = file.absolutePath,
                    title = loaded.projectTitle,
                    durationMs = loaded.totalDurationMs,
                    resolutionLabel = "${snap.exportResolutionHeight}p · ${loaded.aspectRatio.label}",
                    fps = snap.exportFps,
                    updatedAtMs = System.currentTimeMillis(),
                    firstVideoPath = firstVideoPath,
                    thumbnailPath = existingThumb
                )
                val updatedRecents = (listOf(entry) + snap.recentProjects.filterNot { it.filePath == entry.filePath }).take(12)
                DesktopWorkspaceStore.saveRecentProjects(updatedRecents)
                _uiState.update {
                    it.copy(
                        activeScreen = DesktopScreenMode.STUDIO_WORKSPACE,
                        currentProjectFile = file,
                        isProjectDirty = false,
                        recentProjects = updatedRecents,
                        playheadMs = 0L,
                        selection = DesktopSelection.None,
                        statusBanner = "Loaded project '${loaded.projectTitle}'"
                    )
                }
                refreshPreviewFrame()
                generateThumbnailsForBinAssets(loaded.mediaBin)
                scope.launch {
                    val generated = thumbnailGenerator.generateForTimeline(loaded)
                    if (generated != null) {
                        val (thumbFile, bitmap) = generated
                        val patched = _uiState.value.recentProjects.map {
                            if (it.filePath == file.absolutePath) it.copy(thumbnailPath = thumbFile.absolutePath) else it
                        }
                        DesktopWorkspaceStore.saveRecentProjects(patched)
                        _uiState.update { cur ->
                            cur.copy(
                                recentProjects = patched,
                                recentThumbnails = cur.recentThumbnails + (file.absolutePath to bitmap)
                            )
                        }
                    }
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(statusBanner = "Open failed: ${err.message}") }
            }
        )
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pausePlayback() else startPlayback(rate = 1f)
    }

    fun shuttleForward() {
        val cur = _uiState.value
        val nextRate = when {
            !cur.isPlaying || cur.shuttleRate <= 0f -> 1f
            cur.shuttleRate < 2f -> 2f
            else -> 4f
        }
        startPlayback(rate = nextRate)
    }

    fun shuttleReverse() {
        val cur = _uiState.value
        val nextRate = when {
            !cur.isPlaying || cur.shuttleRate >= 0f -> -1f
            cur.shuttleRate > -2f -> -2f
            else -> -4f
        }
        startPlayback(rate = nextRate)
    }

    private fun startPlayback(rate: Float) {
        val total = _uiState.value.timeline.totalDurationMs
        if (total <= 0L) return
        val startPos = when {
            rate > 0f && _uiState.value.playheadMs >= total - 50L -> 0L
            rate < 0f && _uiState.value.playheadMs <= 50L -> total
            else -> _uiState.value.playheadMs
        }
        playbackJob?.cancel()
        overlayFrameJob?.cancel()
        mediaEngine.stopPlaybackStream()
        _uiState.update { it.copy(isPlaying = true, shuttleRate = rate, playheadMs = startPos) }

        if (rate == 1f) {
            restartAudioPreviewIfPlaying()
        } else {
            mediaEngine.stopAudioPreview()
        }

        playbackJob = scope.launch {
            if (rate == 1f) {
                streamForwardPlayback(startPos)
            } else {
                shuttleStepPlayback()
            }
        }
    }

    /**
     * Streams continuous real-time frames using ONE persistent FFmpeg pipe per active clip
     * (supports V1 base clips AND V2+ overlay-only clips seamlessly, using 720p proxies when ready).
     */
    private suspend fun streamForwardPlayback(initialPlayheadMs: Long) {
        var cursorMs = initialPlayheadMs
        var lastOverlayRefreshWall = 0L

        while (coroutineContext.isActive && _uiState.value.isPlaying) {
            val snap = _uiState.value
            val maxDur = snap.timeline.totalDurationMs
            if (cursorMs >= maxDur) {
                _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false, shuttleRate = 1f) }
                mediaEngine.stopAudioPreview()
                refreshPreviewFrame()
                break
            }

            val baseRange = snap.timeline.videoClipAt(cursorMs)
            val activeOverlays = snap.timeline.overlayVideoClipsAt(cursorMs)
            val primaryOverlay = if (baseRange == null) activeOverlays.lastOrNull() else null
            val activeStreamRange = baseRange ?: primaryOverlay

            if (activeStreamRange == null) {
                // Gap / audio-only segment
                val stepMs = 40L
                delay(stepMs)
                cursorMs = (cursorMs + stepMs).coerceAtMost(maxDur)
                _uiState.update { it.copy(playheadMs = cursorMs, previewFrame = null, overlayPreviewFrames = emptyMap()) }
                continue
            }

            val clip = activeStreamRange.clip
            val isOverlayPrimary = baseRange == null
            val localOffsetMs = (cursorMs - activeStreamRange.startMs).coerceAtLeast(0L)
            val startSourceMs = (clip.trimStartMs + (localOffsetMs * clip.safeSpeed).toLong())
                .coerceIn(clip.trimStartMs, clip.trimEndMs)
            val clipToDecode = resolvePlayableClip(clip, snap.timeline.useProxiesForPreview)

            var lastDeliveredMs = cursorMs
            var deliveredAnyFrame = false
            mediaEngine.streamClipPlaybackFrames(
                clip = clipToDecode,
                startSourceMs = startSourceMs,
                endSourceMs = clip.trimEndMs,
                mode = snap.previewPerformanceMode
            ) { bitmap, elapsedTimelineMs ->
                deliveredAnyFrame = true
                val nextPlayhead = (cursorMs + elapsedTimelineMs).coerceIn(activeStreamRange.startMs, activeStreamRange.endMs)
                lastDeliveredMs = nextPlayhead
                _uiState.update { cur ->
                    if (!cur.isPlaying) cur
                    else if (isOverlayPrimary) {
                        cur.copy(
                            playheadMs = nextPlayhead,
                            previewFrame = null,
                            overlayPreviewFrames = cur.overlayPreviewFrames + (clip.id to bitmap),
                            softwareFallbackActive = false
                        )
                    } else {
                        cur.copy(
                            playheadMs = nextPlayhead,
                            previewFrame = bitmap,
                            softwareFallbackActive = false
                        )
                    }
                }
                if (!isOverlayPrimary) {
                    val nowWall = System.currentTimeMillis()
                    if (nowWall - lastOverlayRefreshWall >= 200L) {
                        lastOverlayRefreshWall = nowWall
                        refreshActiveOverlayFrames(nextPlayhead)
                    }
                }
            }

            if (!coroutineContext.isActive || !_uiState.value.isPlaying) break
            if (!deliveredAnyFrame) {
                // Fallback wall-clock advance if decoder returned early so timeline never stalls or snaps back to 0
                val step = 100L
                delay(step)
                cursorMs = (cursorMs + step).coerceAtMost(maxDur)
                _uiState.update { it.copy(playheadMs = cursorMs) }
                refreshPreviewFrame()
                continue
            }
            // Advance seamlessly to next clip boundary without jumping back to 0
            cursorMs = maxOf(lastDeliveredMs + 20L, activeStreamRange.endMs)
            if (cursorMs >= maxDur) {
                _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false, shuttleRate = 1f) }
                mediaEngine.stopAudioPreview()
                refreshPreviewFrame()
                break
            }
        }
    }

    private fun resolvePlayableClip(clip: SharedVideoClip, useProxies: Boolean): SharedVideoClip {
        if (!useProxies) return clip
        val proxy = clip.proxyFilePath?.takeIf { it.isNotBlank() && File(it).exists() } ?: return clip
        return clip.copy(filePath = proxy)
    }

    private suspend fun shuttleStepPlayback() {
        var lastTick = System.currentTimeMillis()
        var lastFrameDecode = 0L
        while (coroutineContext.isActive && _uiState.value.isPlaying) {
            delay(40L)
            val now = System.currentTimeMillis()
            val deltaMs = ((now - lastTick).coerceIn(0L, 120L) * _uiState.value.shuttleRate).roundToLong()
            lastTick = now
            val maxDur = _uiState.value.timeline.totalDurationMs
            val next = _uiState.value.playheadMs + deltaMs
            if (next >= maxDur && deltaMs > 0L) {
                _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false, shuttleRate = 1f) }
                refreshPreviewFrame()
                break
            } else if (next <= 0L && deltaMs < 0L) {
                _uiState.update { it.copy(playheadMs = 0L, isPlaying = false, shuttleRate = 1f) }
                refreshPreviewFrame()
                break
            } else {
                _uiState.update { it.copy(playheadMs = next.coerceIn(0L, maxDur)) }
                if (now - lastFrameDecode >= 200L) {
                    lastFrameDecode = now
                    refreshPreviewFrame()
                }
            }
        }
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        overlayFrameJob?.cancel()
        audioPreviewJob?.cancel()
        mediaEngine.stopPlaybackStream()
        mediaEngine.stopAudioPreview()
        _uiState.update { it.copy(isPlaying = false, shuttleRate = 1f) }
    }

    private fun restartAudioPreviewIfPlaying() {
        audioPreviewJob?.cancel()
        mediaEngine.stopAudioPreview()
        val snap = _uiState.value
        if (!snap.isPlaying || snap.shuttleRate != 1f) return
        audioPreviewJob = scope.launch {
            mediaEngine.startAudioPreview(snap.timeline, snap.playheadMs)
        }
    }

    fun scrubTo(rawMs: Long, allowSnap: Boolean = true) {
        pausePlayback()
        val snapState = _uiState.value
        val maxDur = snapState.timeline.totalDurationMs
        val clamped = rawMs.coerceIn(0L, maxDur)
        val snapResult = if (allowSnap) {
            MagneticSnapEngine.snap(
                rawMs = clamped,
                enabled = snapState.timeline.magneticSnapEnabled,
                zoomState = snapState.zoomState,
                clipBoundariesMs = snapState.timeline.allSnapBoundariesMs(),
                markerTimesMs = snapState.timeline.chapterMarkers.map { it.timeMs }
            )
        } else {
            com.lumacut.shared.MagneticSnapResult(clamped, snapped = false)
        }
        _uiState.update {
            it.copy(
                playheadMs = snapResult.timeMs.coerceIn(0L, maxDur),
                snapGuideLabel = if (snapResult.snapped) snapResult.targetLabel else null
            )
        }
        refreshPreviewFrame()
    }

    fun stepFrame(deltaMs: Long) {
        scrubTo(_uiState.value.playheadMs + deltaMs, allowSnap = false)
    }

    fun undo() {
        if (!commandStack.canUndo) return
        pausePlayback()
        syncFromStack(commandStack.undo())
        refreshPreviewFrame()
    }

    fun redo() {
        if (!commandStack.canRedo) return
        pausePlayback()
        syncFromStack(commandStack.redo())
        refreshPreviewFrame()
    }

    fun jumpToHistory(index: Int) {
        pausePlayback()
        syncFromStack(commandStack.jumpTo(index))
        refreshPreviewFrame()
    }

    private val mcpServer by lazy {
        com.lumacut.desktop.automation.DesktopMcpRpcServer { method, params ->
            executeMcpToolCommand(method, params)
        }
    }

    fun updateExportSettings(
        height: Int? = null,
        fps: Int? = null,
        crf: Int? = null,
        codec: com.lumacut.shared.SharedExportCodec? = null,
        tenBit: Boolean? = null,
        preferHw: Boolean? = null
    ) {
        _uiState.update {
            it.copy(
                exportResolutionHeight = height ?: it.exportResolutionHeight,
                exportWidthOverride = if (height != null) null else it.exportWidthOverride,
                exportFps = fps ?: it.exportFps,
                exportCrf = crf ?: it.exportCrf,
                exportCodec = codec ?: it.exportCodec,
                exportTenBit = tenBit ?: it.exportTenBit,
                exportPreferHw = preferHw ?: it.exportPreferHw,
                activeExportPresetId = null
            )
        }
    }

    fun applyExportPreset(preset: SharedExportPreset) {
        if (_uiState.value.timeline.aspectRatio != preset.aspectRatio) {
            commit("Preset Aspect ${preset.aspectRatio.label}") {
                it.copy(aspectRatio = preset.aspectRatio)
            }
        }
        _uiState.update {
            it.copy(
                exportResolutionHeight = preset.height,
                exportWidthOverride = preset.width,
                exportFps = preset.fps,
                exportCrf = preset.crf,
                exportCodec = preset.codec,
                exportTenBit = preset.tenBitColor,
                activeExportPresetId = preset.id,
                statusBanner = "Applied export preset '${preset.name}' (${preset.dimensionsLabel} · ${preset.fps}fps)"
            )
        }
    }

    fun saveCurrentAsExportPreset(name: String) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val snap = _uiState.value
        val preset = SharedExportPreset(
            name = cleanName,
            aspectRatio = snap.timeline.aspectRatio,
            width = snap.effectiveExportWidth,
            height = snap.exportResolutionHeight,
            fps = snap.exportFps,
            codec = snap.exportCodec,
            crf = snap.exportCrf,
            bitrateMbps = when {
                snap.exportResolutionHeight >= 2160 -> 35
                snap.exportFps >= 60 -> 18
                else -> 12
            },
            tenBitColor = snap.exportTenBit,
            isBuiltIn = false
        )
        val updated = snap.customExportPresets + preset
        DesktopWorkspaceStore.saveCustomExportPresets(updated)
        _uiState.update {
            it.copy(
                customExportPresets = updated,
                activeExportPresetId = preset.id,
                statusBanner = "Saved custom preset '${preset.name}'"
            )
        }
    }

    fun deleteCustomExportPreset(presetId: String) {
        val updated = _uiState.value.customExportPresets.filterNot { it.id == presetId }
        DesktopWorkspaceStore.saveCustomExportPresets(updated)
        _uiState.update {
            it.copy(
                customExportPresets = updated,
                activeExportPresetId = if (it.activeExportPresetId == presetId) null else it.activeExportPresetId,
                statusBanner = "Deleted custom export preset"
            )
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 100% Local Mode, Brand Watermarks, Logo Placement & Branded Outros
    // ─────────────────────────────────────────────────────────────────────────

    fun toggleLocalOnlyMode(enabled: Boolean) {
        commit(if (enabled) "Enable 100% Local Offline Mode" else "Allow Optional Cloud Keys") { st ->
            st.copy(localOnlyMode = enabled)
        }
        _uiState.update {
            it.copy(statusBanner = if (enabled) "100% Local Offline Mode active — zero uploads" else "Cloud API keys unlocked in AI settings")
        }
    }

    fun updateBrandWatermark(transform: (com.lumacut.shared.SharedBrandWatermark) -> com.lumacut.shared.SharedBrandWatermark) {
        commit("Update Brand Watermark") { st ->
            st.copy(brandWatermark = transform(st.brandWatermark))
        }
    }

    fun updateBrandOutro(transform: (com.lumacut.shared.SharedBrandOutroConfig) -> com.lumacut.shared.SharedBrandOutroConfig) {
        commit("Update Branded Outro") { st ->
            st.copy(brandOutro = transform(st.brandOutro))
        }
    }

    fun setBrandLogoFile(file: File) {
        commit("Set Brand Logo ${file.name}") { st ->
            st.copy(
                brandWatermark = st.brandWatermark.copy(logoFilePath = file.absolutePath, showLogo = true, enabled = true),
                brandOutro = st.brandOutro.copy(logoFilePath = file.absolutePath)
            )
        }
        _uiState.update { it.copy(statusBanner = "Logo set: ${file.name}") }
    }

    fun clearBrandLogo() {
        commit("Clear Brand Logo") { st ->
            st.copy(
                brandWatermark = st.brandWatermark.copy(logoFilePath = null),
                brandOutro = st.brandOutro.copy(logoFilePath = null)
            )
        }
    }

    fun insertBrandedOutroAtEnd() {
        val outroCfg = _uiState.value.timeline.brandOutro
        val ar = _uiState.value.timeline.aspectRatio
        val rendered = com.lumacut.desktop.media.DesktopLocalAudioTools.renderBrandedOutroPng(
            config = outroCfg,
            width = ar.defaultWidth,
            height = ar.defaultHeight
        )
        rendered.fold(
            onSuccess = { pngFile ->
                val clip = SharedVideoClip(
                    filePath = pngFile.absolutePath,
                    displayName = "Outro · ${outroCfg.channelName.ifBlank { "Brand" }}",
                    sourceDurationMs = outroCfg.durationMs.coerceIn(2_000L, 12_000L),
                    trimStartMs = 0L,
                    trimEndMs = outroCfg.durationMs.coerceIn(2_000L, 12_000L),
                    hasAudioStream = false,
                    width = ar.defaultWidth,
                    height = ar.defaultHeight,
                    isFreezeFrame = true,
                    inAnimationId = "anim_in_fade",
                    outAnimationId = "anim_out_fade"
                )
                commit("Insert Branded Outro (${outroCfg.template.label})") { st ->
                    st.copy(videoClips = st.videoClips + clip)
                }
                val newEnd = (_uiState.value.timeline.videoDurationMs - clip.durationMs / 2L).coerceAtLeast(0L)
                scrubTo(newEnd, allowSnap = false)
                _uiState.update { it.copy(statusBanner = "Appended ${outroCfg.template.label} outro (${outroCfg.durationMs / 1000L}s)") }
            },
            onFailure = { err ->
                _uiState.update { it.copy(statusBanner = "Outro render failed: ${err.message}") }
            }
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 100+ Effects, Transitions, Live In/Out/Loop Animations, 25 SFX & Shapes
    // ─────────────────────────────────────────────────────────────────────────

    private fun resolveTargetVideoClipId(): String? =
        _uiState.value.selectedVideoClip?.id ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip?.id

    fun applyVisualEffectToSelected(effectId: String?) {
        val clipId = resolveTargetVideoClipId() ?: return
        val fx = com.lumacut.shared.SharedCreativeCatalog.findEffectById(effectId)
        commit(if (fx != null) "Apply Effect: ${fx.name}" else "Clear Clip Effect") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id == clipId) {
                        c.copy(
                            effectId = effectId,
                            colorGrade = if (fx != null) {
                                c.colorGrade.copy(
                                    brightness = fx.brightness,
                                    contrast = fx.contrast,
                                    saturation = fx.saturation
                                )
                            } else {
                                SharedColorGrade()
                            }
                        )
                    } else c
                }
            )
        }
        refreshPreviewFrame()
        _uiState.update { it.copy(statusBanner = fx?.let { e -> "Applied ${e.name}" } ?: "Cleared visual effect") }
    }

    fun applyTransitionToSelected(transitionId: String, durationMs: Long = 600L) {
        val clipId = resolveTargetVideoClipId() ?: return
        val preset = com.lumacut.shared.SharedCreativeCatalog.findTransitionById(transitionId)
        commit("Set Transition: ${preset?.name ?: transitionId}") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id == clipId) c.copy(transitionInId = transitionId, transitionDurationMs = durationMs) else c
                }
            )
        }
        _uiState.update { it.copy(statusBanner = "Transition set: ${preset?.name ?: "None"}") }
    }

    fun applyAnimationToSelected(slot: com.lumacut.shared.SharedAnimationSlot, animationId: String) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Set ${slot.label} Animation") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id != clipId) c else when (slot) {
                        com.lumacut.shared.SharedAnimationSlot.IN -> c.copy(inAnimationId = animationId)
                        com.lumacut.shared.SharedAnimationSlot.OUT -> c.copy(outAnimationId = animationId)
                        com.lumacut.shared.SharedAnimationSlot.LOOP -> c.copy(loopAnimationId = animationId)
                    }
                }
            )
        }
        _uiState.update { it.copy(statusBanner = "Applied ${slot.label} animation") }
    }

    fun auditionOfflineSfx(preset: com.lumacut.shared.SharedSfxSynthesizer.SfxPreset) {
        scope.launch(Dispatchers.IO) {
            com.lumacut.desktop.media.DesktopLocalAudioTools.auditionSfx(preset)
        }
    }

    fun insertOfflineSfxAtPlayhead(preset: com.lumacut.shared.SharedSfxSynthesizer.SfxPreset) {
        scope.launch(Dispatchers.IO) {
            val wavFile = com.lumacut.desktop.media.DesktopLocalAudioTools.materializeSfxFile(preset)
            val startMs = _uiState.value.playheadMs
            val audioClip = SharedAudioClip(
                filePath = wavFile.absolutePath,
                displayName = "SFX · ${preset.displayName}",
                startTimeMs = startMs,
                sourceDurationMs = preset.durationMs,
                trimStartMs = 0L,
                trimEndMs = preset.durationMs,
                volume = 0.92f
            )
            commit("Insert SFX: ${preset.displayName}") { st ->
                st.copy(audioClips = st.audioClips + audioClip)
            }
            _uiState.update { it.copy(statusBanner = "Inserted offline SFX '${preset.displayName}'") }
        }
    }

    fun addShapeOverlayAtPlayhead(
        kind: com.lumacut.shared.SharedShapeKind,
        label: String = "",
        fillStartHex: String = "#FF3B30",
        fillEndHex: String = "#FF9500"
    ) {
        val shape = com.lumacut.shared.SharedShapeOverlay(
            kind = kind,
            label = label,
            startTimeMs = _uiState.value.playheadMs,
            durationMs = 3_500L,
            fillStartHex = fillStartHex,
            fillEndHex = fillEndHex
        )
        commit("Add ${kind.label} Shape") { st ->
            st.copy(shapeOverlays = st.shapeOverlays + shape)
        }
        _uiState.update { it.copy(statusBanner = "Added ${kind.label} shape at playhead") }
    }

    fun removeShapeOverlay(shapeId: String) {
        commit("Remove Shape") { st ->
            st.copy(shapeOverlays = st.shapeOverlays.filterNot { it.id == shapeId })
        }
    }

    fun addMultilingualTitlePreset(preset: com.lumacut.shared.SharedLanguageTitlePreset) {
        val overlay = SharedTextOverlay(
            text = preset.sampleText,
            startTimeMs = _uiState.value.playheadMs,
            durationMs = 3_500L,
            fontSizeSp = 44,
            colorHex = preset.colorHex,
            position = SharedTextPosition.LOWER_THIRD,
            plateColorHex = preset.plateColorHex,
            strokeColorHex = preset.strokeHex
        )
        commit("Add ${preset.languageName} Title") { st ->
            st.copy(textOverlays = st.textOverlays + overlay)
        }
        _uiState.update { it.copy(statusBanner = "Added ${preset.languageName} styled title") }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Voice Isolation, Cleanup, Voice FX, Live Mic Voiceover & Local Offline AI
    // ─────────────────────────────────────────────────────────────────────────

    fun updateSelectedVoiceIsolation(
        transform: (com.lumacut.shared.SharedVoiceIsolationConfig) -> com.lumacut.shared.SharedVoiceIsolationConfig
    ) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Update Voice Processing") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id == clipId) c.copy(voiceIsolation = transform(c.voiceIsolation)) else c
                }
            )
        }
    }

    fun toggleMicVoiceoverRecording() {
        if (com.lumacut.desktop.media.DesktopLocalAudioTools.isRecordingVoiceover()) {
            val result = com.lumacut.desktop.media.DesktopLocalAudioTools.stopVoiceoverRecording()
            _uiState.update { it.copy(isRecordingMic = false) }
            result.fold(
                onSuccess = { (file, durationMs) ->
                    val voClip = SharedAudioClip(
                        filePath = file.absolutePath,
                        displayName = "Voiceover (${durationMs / 1000L}s)",
                        startTimeMs = _uiState.value.playheadMs,
                        sourceDurationMs = durationMs,
                        trimStartMs = 0L,
                        trimEndMs = durationMs,
                        volume = 1.0f,
                        voiceIsolation = com.lumacut.shared.SharedVoiceIsolationConfig(oneSwitchCleanup = true)
                    )
                    commit("Record Voiceover") { st -> st.copy(audioClips = st.audioClips + voClip) }
                    _uiState.update { it.copy(statusBanner = "Voiceover recorded & added to A1") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "Mic stop error: ${err.message}") }
                }
            )
        } else {
            val res = com.lumacut.desktop.media.DesktopLocalAudioTools.startVoiceoverRecording()
            res.fold(
                onSuccess = {
                    _uiState.update { it.copy(isRecordingMic = true, statusBanner = "Recording local mic voiceover...") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isRecordingMic = false, statusBanner = err.message ?: "Mic unavailable") }
                }
            )
        }
    }

    fun generateLocalOfflineTts(
        text: String,
        rateShift: Int = 0,
        pitchFactor: Float = 1f,
        referenceVoicePath: String? = null
    ) {
        scope.launch {
            _uiState.update { it.copy(isGeneratingTts = true, aiErrorMessage = null, aiStatusMessage = "Synthesizing 100% local voice...") }
            val result = com.lumacut.desktop.media.DesktopLocalAudioTools.synthesizeLocalTts(
                text = text,
                rateShift = rateShift,
                pitchFactor = pitchFactor,
                referenceVoicePath = referenceVoicePath,
                ffmpegExecutable = mediaEngine.availability.ffmpegPath
            )
            result.fold(
                onSuccess = { (file, durMs) ->
                    val clip = SharedAudioClip(
                        filePath = file.absolutePath,
                        displayName = if (!referenceVoicePath.isNullOrBlank()) "Local Cloned Voice" else "Local Offline Voice",
                        startTimeMs = _uiState.value.playheadMs,
                        sourceDurationMs = durMs,
                        trimStartMs = 0L,
                        trimEndMs = durMs,
                        volume = 1f
                    )
                    commit("Add Local Offline TTS") { st -> st.copy(audioClips = st.audioClips + clip) }
                    _uiState.update {
                        it.copy(
                            isGeneratingTts = false,
                            aiStatusMessage = "100% Local TTS added at ${com.lumacut.shared.formatSharedTimecode(clip.startTimeMs)}"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGeneratingTts = false, aiErrorMessage = err.message ?: "Local TTS failed") }
                }
            )
        }
    }

    fun generateLocalOfflineAutoCaptions(languageLabel: String = "English") {
        val clip = _uiState.value.selectedVideoClip ?: _uiState.value.timeline.videoClips.firstOrNull()
        if (clip == null) {
            _uiState.update { it.copy(aiErrorMessage = "Import a video clip first for local auto-captions.") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isGeneratingCaptions = true, aiErrorMessage = null, aiStatusMessage = "Analyzing audio 100% locally...") }
            val segments = com.lumacut.desktop.media.DesktopLocalAudioTools.generateLocalOfflineCaptionSegments(
                ffmpegExecutable = mediaEngine.availability.ffmpegPath,
                videoPath = clip.filePath,
                clipDurationMs = clip.durationMs,
                languageLabel = languageLabel
            )
            val overlays = segments.map { (start, end, text) ->
                SharedTextOverlay(
                    text = text,
                    startTimeMs = start,
                    durationMs = (end - start).coerceAtLeast(600L),
                    fontSizeSp = 36,
                    colorHex = "#FFFFFF",
                    position = SharedTextPosition.LOWER_THIRD
                )
            }
            commit("Local Offline Auto-Captions ($languageLabel)") { st ->
                st.copy(textOverlays = st.textOverlays + overlays)
            }
            _uiState.update {
                it.copy(
                    isGeneratingCaptions = false,
                    aiStatusMessage = "Generated ${overlays.size} 100% local $languageLabel captions"
                )
            }
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Chroma Key, Multi-Mask Stack, Enhance 2K, Stabilize, Speed Curves & Proxies
    // ─────────────────────────────────────────────────────────────────────────

    fun updateSelectedChromaKey(
        transform: (com.lumacut.shared.SharedChromaKeyConfig) -> com.lumacut.shared.SharedChromaKeyConfig
    ) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Update Chroma Key / Cutout") { st ->
            st.copy(videoClips = st.videoClips.map { if (it.id == clipId) it.copy(chromaKey = transform(it.chromaKey)) else it })
        }
    }

    fun addMaskLayerToSelected(kind: com.lumacut.shared.SharedMaskKind) {
        val clipId = resolveTargetVideoClipId() ?: return
        val layer = com.lumacut.shared.SharedMaskLayer(kind = kind)
        commit("Add ${kind.label} Mask") { st ->
            st.copy(videoClips = st.videoClips.map { if (it.id == clipId) it.copy(masks = it.masks + layer) else it })
        }
    }

    fun toggleMaskInvertOnSelected(maskId: String) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Invert Mask Layer") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id != clipId) c else c.copy(
                        masks = c.masks.map { m -> if (m.id == maskId) m.copy(inverted = !m.inverted) else m }
                    )
                }
            )
        }
    }

    fun removeMaskLayerFromSelected(maskId: String) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Remove Mask Layer") { st ->
            st.copy(videoClips = st.videoClips.map { if (it.id == clipId) it.copy(masks = it.masks.filterNot { m -> m.id == maskId }) else it })
        }
    }

    fun updateSelectedEnhance(
        transform: (com.lumacut.shared.SharedVideoEnhanceConfig) -> com.lumacut.shared.SharedVideoEnhanceConfig
    ) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Update Enhance / Stabilize") { st ->
            st.copy(videoClips = st.videoClips.map { if (it.id == clipId) it.copy(enhance = transform(it.enhance)) else it })
        }
    }

    fun applySpeedCurveToSelected(curve: com.lumacut.shared.SharedSpeedCurvePreset) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit("Speed Curve: ${curve.label}") { st ->
            st.copy(
                videoClips = st.videoClips.map {
                    if (it.id == clipId) it.copy(speedCurve = curve, speed = curve.effectiveMultiplier) else it
                }
            )
        }
    }

    fun toggleSelectedFlip(horizontal: Boolean) {
        val clipId = resolveTargetVideoClipId() ?: return
        commit(if (horizontal) "Flip Horizontal" else "Flip Vertical") { st ->
            st.copy(
                videoClips = st.videoClips.map { c ->
                    if (c.id != clipId) c else if (horizontal) c.copy(flipHorizontal = !c.flipHorizontal) else c.copy(flipVertical = !c.flipVertical)
                }
            )
        }
    }

    fun generateProxyForSelectedClip() {
        val clip = _uiState.value.selectedVideoClip ?: _uiState.value.timeline.videoClips.firstOrNull() ?: return
        val ffmpeg = mediaEngine.availability.ffmpegPath
        if (ffmpeg.isNullOrBlank()) {
            _uiState.update { it.copy(statusBanner = "Install FFmpeg to build 720p proxies") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isGeneratingProxy = true, statusBanner = "Building 720p proxy for ${clip.displayName}...") }
            val result = com.lumacut.desktop.media.DesktopLocalAudioTools.generateLocalProxy(ffmpeg, clip.filePath)
            result.fold(
                onSuccess = { proxyFile ->
                    commit("Attach 720p Proxy") { st ->
                        st.copy(
                            useProxiesForPreview = true,
                            videoClips = st.videoClips.map { if (it.id == clip.id) it.copy(proxyFilePath = proxyFile.absolutePath) else it }
                        )
                    }
                    _uiState.update { it.copy(isGeneratingProxy = false, statusBanner = "720p proxy ready — 4K scrubbing accelerated") }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isGeneratingProxy = false, statusBanner = "Proxy error: ${err.message}") }
                }
            )
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Multi-Timeline Sequences (Several Cuts in One Project)
    // ─────────────────────────────────────────────────────────────────────────

    fun createNewSequence(name: String? = null) {
        val st = _uiState.value.timeline
        val existing = ensureSequencesInitialized(st)
        val seqName = name?.takeIf { it.isNotBlank() } ?: "Timeline ${existing.size + 1}"
        val savedCurrent = existing.map { seq ->
            if (seq.id == st.activeSequenceId) {
                seq.copy(
                    videoClips = st.videoClips,
                    audioClips = st.audioClips,
                    textOverlays = st.textOverlays,
                    shapeOverlays = st.shapeOverlays,
                    chapterMarkers = st.chapterMarkers
                )
            } else seq
        }
        val created = com.lumacut.shared.SharedTimelineSequence(name = seqName)
        commit("Create Sequence '$seqName'") { cur ->
            cur.copy(
                sequences = savedCurrent + created,
                activeSequenceId = created.id,
                videoClips = emptyList(),
                audioClips = emptyList(),
                textOverlays = emptyList(),
                shapeOverlays = emptyList(),
                chapterMarkers = emptyList()
            )
        }
        _uiState.update { it.copy(playheadMs = 0L, selection = DesktopSelection.None, previewFrame = null, statusBanner = "Switched to $seqName") }
    }

    fun switchSequence(sequenceId: String) {
        val st = _uiState.value.timeline
        if (sequenceId == st.activeSequenceId) return
        val existing = ensureSequencesInitialized(st)
        val saved = existing.map { seq ->
            if (seq.id == st.activeSequenceId) {
                seq.copy(
                    videoClips = st.videoClips,
                    audioClips = st.audioClips,
                    textOverlays = st.textOverlays,
                    shapeOverlays = st.shapeOverlays,
                    chapterMarkers = st.chapterMarkers
                )
            } else seq
        }
        val target = saved.firstOrNull { it.id == sequenceId } ?: return
        pausePlayback()
        commit("Switch to ${target.name}") { cur ->
            cur.copy(
                sequences = saved,
                activeSequenceId = target.id,
                videoClips = target.videoClips,
                audioClips = target.audioClips,
                textOverlays = target.textOverlays,
                shapeOverlays = target.shapeOverlays,
                chapterMarkers = target.chapterMarkers
            )
        }
        _uiState.update { it.copy(playheadMs = 0L, selection = DesktopSelection.None, statusBanner = "Active sequence: ${target.name}") }
        refreshPreviewFrame()
    }

    private fun ensureSequencesInitialized(st: SharedTimelineState): List<com.lumacut.shared.SharedTimelineSequence> {
        if (st.sequences.isNotEmpty()) return st.sequences
        return listOf(
            com.lumacut.shared.SharedTimelineSequence(
                id = st.activeSequenceId,
                name = "Timeline 1",
                videoClips = st.videoClips,
                audioClips = st.audioClips,
                textOverlays = st.textOverlays,
                shapeOverlays = st.shapeOverlays,
                chapterMarkers = st.chapterMarkers
            )
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Embedded Local MCP & JSON-RPC 2.0 Automation Server
    // ─────────────────────────────────────────────────────────────────────────

    fun toggleMcpServer() {
        if (mcpServer.isRunning) {
            mcpServer.stop()
            _uiState.update { it.copy(mcpServerRunning = false, statusBanner = "Stopped local MCP/JSON-RPC server") }
        } else {
            mcpServer.start().fold(
                onSuccess = { port ->
                    _uiState.update {
                        it.copy(
                            mcpServerRunning = true,
                            mcpServerPort = port,
                            statusBanner = "MCP/JSON-RPC listening on http://127.0.0.1:$port/mcp"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(statusBanner = "MCP start failed: ${err.message}") }
                }
            )
        }
    }

    fun getMcpOneLineConfig(): String = mcpServer.claudeDesktopOneLineConfig()

    fun runLocalJsonRpcScript(rawJson: String) {
        val resp = mcpServer.executeJsonRpc(rawJson)
        _uiState.update { it.copy(lastMcpResponse = resp) }
    }

    private fun executeMcpToolCommand(method: String, params: Map<String, String>): Result<String> = runCatching {
        when (method) {
            "timeline.status", "get_timeline" -> {
                val st = _uiState.value.timeline
                "Project '${st.projectTitle}': ${st.videoClips.size} video clips, ${st.audioClips.size} audio clips, ${st.textOverlays.size} titles, watermark=${st.brandWatermark.enabled} (${st.brandWatermark.formattedBadgeText}), localOnly=${st.localOnlyMode}"
            }
            "timeline.split", "split_at_playhead" -> {
                splitAtPlayhead()
                "Split executed at ${_uiState.value.playheadMs}ms"
            }
            "timeline.addText", "add_text" -> {
                val txt = params["text"] ?: "LumaCut Title"
                addTextOverlay(txt, SharedTextPosition.LOWER_THIRD)
                "Inserted text '$txt'"
            }
            "timeline.addShape", "add_shape" -> {
                val kind = params["kind"]?.let { k ->
                    com.lumacut.shared.SharedShapeKind.entries.firstOrNull { it.name.equals(k, ignoreCase = true) }
                } ?: com.lumacut.shared.SharedShapeKind.PILL_BADGE
                addShapeOverlayAtPlayhead(kind, params["label"] ?: "PRO")
                "Added shape ${kind.label}"
            }
            "brand.setWatermark", "set_watermark" -> {
                val txt = params["text"] ?: "@LumaCutStudio"
                val plat = params["platform"]?.let { p ->
                    com.lumacut.shared.SharedWatermarkPlatform.entries.firstOrNull { it.name.equals(p, ignoreCase = true) }
                } ?: com.lumacut.shared.SharedWatermarkPlatform.YOUTUBE
                updateBrandWatermark { it.copy(enabled = true, platform = plat, customText = txt) }
                "Watermark enabled: ${plat.label} '$txt'"
            }
            "brand.insertOutro", "insert_branded_outro" -> {
                val ch = params["channelName"]
                val ed = params["editorName"]
                if (!ch.isNullOrBlank() || !ed.isNullOrBlank()) {
                    updateBrandOutro { it.copy(channelName = ch ?: it.channelName, editorName = ed ?: it.editorName) }
                }
                insertBrandedOutroAtEnd()
                "Branded outro appended to timeline"
            }
            "sfx.insert", "insert_sfx" -> {
                val preset = params["presetId"]?.let { com.lumacut.shared.SharedSfxSynthesizer.SfxPreset.byId(it) }
                    ?: com.lumacut.shared.SharedSfxSynthesizer.SfxPreset.CINEMA_WHOOSH
                insertOfflineSfxAtPlayhead(preset)
                "Inserted SFX '${preset.displayName}'"
            }
            "effect.apply", "apply_effect" -> {
                val id = params["effectId"] ?: com.lumacut.shared.SharedCreativeCatalog.visualEffects.first().id
                applyVisualEffectToSelected(id)
                "Applied effect $id"
            }
            "sequence.create", "create_sequence" -> {
                createNewSequence(params["name"])
                "Created new sequence"
            }
            else -> error("Unknown MCP/JSON-RPC method '$method'")
        }
    }

    fun startExport(outputFile: File) {
        pausePlayback()
        val snap = _uiState.value
        val height = snap.exportResolutionHeight
        val width = snap.effectiveExportWidth

        val config = SharedExportConfig(
            outputPath = outputFile.absolutePath,
            width = width.coerceAtLeast(360),
            height = height.coerceAtLeast(360),
            fps = snap.exportFps,
            crf = snap.exportCrf,
            codec = snap.exportCodec,
            tenBitColor = snap.exportTenBit,
            preferHardwareEncoder = snap.exportPreferHw
        )

        exportJob?.cancel()
        exportJob = scope.launch {
            _uiState.update {
                it.copy(
                    activeInspector = DesktopInspectorTab.EXPORT,
                    isInspectorVisible = true,
                    exportState = DesktopExportState.Exporting(0f, "Starting ${snap.exportCodec.label} render...")
                )
            }
            val result = mediaEngine.exportMp4(snap.timeline, config) { progress, msg ->
                _uiState.update { it.copy(exportState = DesktopExportState.Exporting(progress, msg)) }
            }
            result.fold(
                onSuccess = { file ->
                    _uiState.update {
                        it.copy(
                            exportState = DesktopExportState.Success(file),
                            statusBanner = "Exported ${file.name}"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(exportState = DesktopExportState.Error(err.message ?: "Export failed"))
                    }
                }
            )
        }
    }

    fun cancelExport() {
        mediaEngine.cancelExport()
        exportJob?.cancel()
        _uiState.update { it.copy(exportState = DesktopExportState.Idle, statusBanner = "Export cancelled") }
    }

    private fun refreshActiveOverlayFrames(playheadMs: Long) {
        val snap = _uiState.value
        val overlays = snap.timeline.overlayVideoClipsAt(playheadMs)
        if (overlays.isEmpty()) {
            if (snap.overlayPreviewFrames.isNotEmpty()) {
                _uiState.update { it.copy(overlayPreviewFrames = emptyMap()) }
            }
            return
        }
        if (overlayFrameJob?.isActive == true) return
        val mode = snap.previewPerformanceMode
        overlayFrameJob = scope.launch {
            val decoded = mutableMapOf<String, ImageBitmap>()
            for (placed in overlays) {
                val clip = resolvePlayableClip(placed.clip, snap.timeline.useProxiesForPreview)
                val localMs = (playheadMs - placed.startMs).coerceAtLeast(0L)
                val sourceMs = (clip.trimStartMs + (localMs * clip.safeSpeed).toLong())
                    .coerceIn(clip.trimStartMs, clip.trimEndMs)
                val bmp = runCatching {
                    mediaEngine.extractFrame(
                        clip = clip,
                        sourceTimeMs = sourceMs,
                        mode = mode,
                        maxHeightOverride = (mode.maxHeight / 2).coerceAtLeast(240)
                    )
                }.getOrNull()
                if (bmp != null) decoded[placed.clip.id] = bmp
            }
            _uiState.update { it.copy(overlayPreviewFrames = decoded) }
        }
    }

    private fun refreshPreviewFrame() {
        val snap = _uiState.value
        val range = snap.timeline.videoClipAt(snap.playheadMs)
        val overlays = snap.timeline.overlayVideoClipsAt(snap.playheadMs)
        val mode = snap.previewPerformanceMode

        if (range == null && overlays.isEmpty()) {
            _uiState.update { it.copy(previewFrame = null, overlayPreviewFrames = emptyMap()) }
            return
        }

        frameJob?.cancel()
        frameJob = scope.launch {
            val baseBitmap = if (range != null) {
                val localMs = (snap.playheadMs - range.startMs).coerceAtLeast(0L)
                val rawSourceOffset = (localMs * range.clip.safeSpeed).toLong()
                val sourceMs = if (range.clip.isReversed) {
                    (range.clip.trimEndMs - rawSourceOffset).coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)
                } else {
                    (range.clip.trimStartMs + rawSourceOffset).coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)
                }
                val clipToDecode = resolvePlayableClip(range.clip, snap.timeline.useProxiesForPreview)
                runCatching { mediaEngine.extractFrame(clipToDecode, sourceMs, mode) }.getOrNull()
            } else {
                null
            }

            val overlayMap = mutableMapOf<String, ImageBitmap>()
            val ovHeight = if (range == null) mode.maxHeight else (mode.maxHeight / 2).coerceAtLeast(320)
            for (placed in overlays) {
                val clip = resolvePlayableClip(placed.clip, snap.timeline.useProxiesForPreview)
                val localMs = (snap.playheadMs - placed.startMs).coerceAtLeast(0L)
                val sourceMs = (clip.trimStartMs + (localMs * clip.safeSpeed).toLong())
                    .coerceIn(clip.trimStartMs, clip.trimEndMs)
                val bmp = runCatching {
                    mediaEngine.extractFrame(
                        clip = clip,
                        sourceTimeMs = sourceMs,
                        mode = mode,
                        maxHeightOverride = ovHeight
                    )
                }.getOrNull()
                if (bmp != null) overlayMap[placed.clip.id] = bmp
            }

            _uiState.update {
                it.copy(
                    previewFrame = baseBitmap,
                    overlayPreviewFrames = overlayMap,
                    softwareFallbackActive = (range != null && baseBitmap == null)
                )
            }
        }
    }

    private fun commit(label: String, transform: (SharedTimelineState) -> SharedTimelineState) {
        val updated = commandStack.execute(label, transform)
        syncFromStack(updated)
    }

    private fun syncFromStack(state: SharedTimelineState) {
        _uiState.update { current ->
            val clampedPlayhead = current.playheadMs.coerceIn(0L, state.totalDurationMs)
            current.copy(
                timeline = state,
                isProjectDirty = commandStack.canUndo,
                playheadMs = clampedPlayhead,
                canUndo = commandStack.canUndo,
                canRedo = commandStack.canRedo,
                undoLabel = commandStack.undoLabel,
                redoLabel = commandStack.redoLabel,
                history = commandStack.history,
                historyCursor = commandStack.currentIndex
            )
        }
    }

    fun dispose() {
        pausePlayback()
        runCatching { mcpServer.stop() }
        mediaEngine.release()
        scope.cancel()
    }
}

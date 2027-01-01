package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.example.model.MultiTrackSyncEngine
import com.example.ai.AiCreativeIdeasResult
import com.example.ai.CaptionOutputMode
import com.example.ai.GeminiColoristService
import com.example.ai.MultiProviderTranscriptionEngine
import com.example.automation.EditorAutomationBridge
import com.example.data.BrandKitConfig
import com.example.data.BrandKitManager
import com.example.data.GlobalMutePreferences
import com.example.data.ProjectBundleManager
import com.example.data.StudioRepository
import com.example.data.TextStyleAddOnPreset
import com.example.history.AddAudioClipCommand
import com.example.history.AddCaptionsCommand
import com.example.history.AddFxLayerCommand
import com.example.history.AddMainClipsCommand
import com.example.history.AddOverlayCommand
import com.example.history.AspectRatioCommand
import com.example.history.AudioSettingsCommand
import com.example.history.BatchTransitionChangeCommand
import com.example.history.CanvasBackdropCommand
import com.example.history.TimelineSnapshotCommand
import com.example.history.ClipKeyframesCommand
import com.example.history.ClipSpeedCommand
import com.example.history.ClipSpeedSnapshot
import com.example.history.ColorGradeCommand
import com.example.history.CommandCategory
import com.example.history.DeleteAudioClipCommand
import com.example.history.ApplyCaptionSizeToAllCommand
import com.example.history.ClearAllCaptionsCommand
import com.example.history.DeleteCaptionCommand
import com.example.history.DeleteFxLayerCommand
import com.example.history.DeleteMainClipCommand
import com.example.history.DeleteOverlayCommand
import com.example.history.DuplicateMainClipCommand
import com.example.history.EditCommand
import com.example.history.EditorDocumentState
import com.example.history.ExtractAudioCommand
import com.example.history.FilterChangeCommand
import com.example.history.GlobalCommandManager
import com.example.history.HistorySnapshotUi
import com.example.history.MainClipCutoutCommand
import com.example.history.MainClipMaskCommand
import com.example.history.MainClipPanZoomCommand
import com.example.history.OverlayPropertyCommand
import com.example.history.OverlayTransformSnapshot
import com.example.history.ProjectTitleCommand
import com.example.history.ReorderMainClipCommand
import com.example.history.ReorderOverlayZCommand
import com.example.history.ReplaceCaptionsCommand
import com.example.history.ReplaceMainClipsCommand
import com.example.history.SafeZoneOverlayCommand
import com.example.history.SplitAudioClipCommand
import com.example.history.SplitMainClipCommand
import com.example.history.SplitOverlayCommand
import com.example.history.ToggleMuteAllVideosCommand
import com.example.history.TransformOverlayCommand
import com.example.history.IncomingTransitionChangeCommand
import com.example.history.TransitionChangeCommand
import com.example.history.TrimAudioClipCommand
import com.example.history.TrimMainClipCommand
import com.example.history.TrimOverlayTimingCommand
import com.example.history.UpdateCaptionCommand
import com.example.history.UpdateFxLayerCommand
import com.example.media.AudioClipExtractor
import com.example.media.AudioWaveformExtractor
import com.example.media.CinemaSfxPreset
import com.example.media.FontResolver
import com.example.media.LocalTtsVoiceEngine
import com.example.media.LocalVoiceCloneProfile
import com.example.media.Media3ExportEngine
import com.example.media.OfflineLanguageCatalog
import com.example.media.OfflineSpeechCaptionEngine
import com.example.media.OfflineSpeechModelManager
import com.example.media.OnlineVoiceCloneTtsEngine
import com.example.media.PhoneticTransliterator
import com.example.media.ProxyMediaGenerator
import com.example.media.RenderQueueManager
import com.example.media.SharedProjectBridge
import com.example.media.SpeedRampPreset
import com.example.media.SrtCodec
import com.example.media.StudioCreativeTools
import com.example.media.VoiceoverRecorder
import com.lumacut.shared.MagneticSnapEngine
import com.lumacut.shared.TimelineZoomState
import com.example.media.YouTubeImportedAsset
import com.example.security.ClonedVoiceProfile
import com.example.security.OnlineVoiceCloneProvider
import com.example.security.SecureCredentialStore
import com.example.model.AiCutoutSettings
import com.example.model.AspectRatio
import com.example.model.AudioClip
import com.example.model.AudioSettings
import com.example.model.CanvasBackdrop
import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import com.example.model.ClipTransform
import com.example.model.ColorAdjustments
import com.example.model.CompoundClipGroup
import com.example.model.CropRect
import com.example.model.CutoutBackgroundMode
import com.example.model.DoodleStroke
import com.example.model.ExportConfig
import com.example.model.ExportOutputFormat
import com.example.model.ExportResolution
import com.example.model.ExportState
import com.example.model.ExportVideoCodec
import com.example.model.FilterPreset
import com.example.model.FxLayer
import com.example.model.FxShape
import com.example.model.MotionTrackData
import com.example.model.SplitScreenLayout
import com.example.model.TimelineChapterMarker
import com.example.model.formatTimecode
import com.example.model.FxType
import com.example.model.KeyframeEasing
import com.example.model.KeyframeEvaluator
import com.example.model.LowerThirdTemplate
import com.example.model.OutroTemplatePreset
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.MaskKeyframe
import com.example.model.MaskSettings
import com.example.model.OverlayBlendMode
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.PanZoomSpec
import com.example.model.TransitionEasing
import com.example.model.SafeZoneOverlay
import com.example.model.StudioFont
import com.example.model.TitlePreviewSpec
import com.example.model.TextMotionPreset
import com.example.model.TimelineDocument
import com.example.model.TransformKeyframe
import com.example.model.TransitionSpec
import com.example.model.TransitionType
import com.example.model.formatTimecode
import com.example.ui.components.MotionPreset
import com.example.ui.components.VideoScopeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.abs

sealed interface SelectedItem {
    data object None : SelectedItem
    data class MainClipItem(val clipId: String) : SelectedItem
    data class OverlayItem(val overlayId: String) : SelectedItem
    data class AudioItem(val audioId: String) : SelectedItem
    data class TransitionItem(val afterClipId: String) : SelectedItem
    data class CaptionItem(val captionId: String) : SelectedItem
    data class FxItem(val fxId: String) : SelectedItem
}

enum class InspectorTab {
    NONE,
    FILTERS,
    ADJUST,
    AUDIO,
    TRANSITION,
    KEYFRAMES,
    SPEED,
    MASK,
    VISUAL_FX,
    TRANSFORM_CROP,
    CUTOUT,
    CAPTIONS,
    TEMPLATES,
    AI_STUDIO,
    TEXT_STYLE,
    IMAGE_OVERLAY,
    VIDEO_OVERLAY,
    CANVAS,
    FONTS,
    DOODLE
}

data class EditorUiState(
    val isLoading: Boolean = true,
    val projectId: String = "",
    val projectTitle: String = "Untitled Edit",
    val aspectRatio: AspectRatio = AspectRatio.PORTRAIT_9_16,
    val timeline: TimelineDocument = TimelineDocument(),
    val playheadMs: Long = 0L,
    val seekNonce: Long = 0L,
    val isPlaying: Boolean = false,
    val timelineZoom: Float = 1f,
    val zoomState: TimelineZoomState = TimelineZoomState(baseDpPerSecond = 64f),
    val timelineViewportWidthDp: Float = 360f,
    val snapGuideLabel: String? = null,
    val isTimelineExpanded: Boolean = false,
    val selection: SelectedItem = SelectedItem.None,
    val activeInspector: InspectorTab = InspectorTab.NONE,
    val history: HistorySnapshotUi = HistorySnapshotUi(),
    val showHistorySheet: Boolean = false,
    val isImporting: Boolean = false,
    val snapGuideX: Boolean = false,
    val snapGuideY: Boolean = false,
    val textMotionReplayNonce: Int = 0,
    val showProCamera: Boolean = false,
    val showVideoScopes: Boolean = false,
    val scopeMode: VideoScopeMode = VideoScopeMode.WAVEFORM,
    val isSamplingChromaColor: Boolean = false,
    val isRecordingVoiceover: Boolean = false,
    val voiceoverLevel: Float = 0f,
    val voiceoverElapsedMs: Long = 0L,
    val showExportSheet: Boolean = false,
    val exportConfig: ExportConfig = ExportConfig(),
    val exportState: ExportState = ExportState.Idle,
    val aiIdeasLoading: Boolean = false,
    val aiIdeasResult: AiCreativeIdeasResult? = null,
    val aiIdeasError: String? = null,
    val aiColoristLoading: Boolean = false,
    val aiColoristNote: String? = null,
    val aiColoristError: String? = null,
    val aiCaptionsLoading: Boolean = false,
    val aiCaptionsError: String? = null,
    val autoCaptionLoading: Boolean = false,
    val autoCaptionStatus: String? = null,
    val autoCaptionError: String? = null,
    val isLiveMicDictating: Boolean = false,
    val liveMicPartialText: String = "",
    val localTtsSynthesizing: Boolean = false,
    val localTtsError: String? = null,
    val compareBeforeAfter: Boolean = false,
    val smartToolProcessing: Boolean = false,
    val smartToolStatus: String? = null,
    val useProxiesForPreview: Boolean = true,
    val proxyGeneratingIds: Set<String> = emptySet(),
    val previewFilterPreset: FilterPreset? = null,
    val previewFxType: FxType? = null,
    val previewTransitionType: TransitionType? = null,
    val previewTitleSpec: TitlePreviewSpec? = null
) {
    val canUndo: Boolean get() = history.canUndo
    val canRedo: Boolean get() = history.canRedo

    val selectedMainClip: MainClip?
        get() = (selection as? SelectedItem.MainClipItem)?.let { sel ->
            timeline.mainClips.firstOrNull { it.id == sel.clipId }
        }

    val selectedOverlay: OverlayLayer?
        get() = (selection as? SelectedItem.OverlayItem)?.let { sel ->
            timeline.overlays.firstOrNull { it.id == sel.overlayId }
        }

    val selectedAudioClip: AudioClip?
        get() = (selection as? SelectedItem.AudioItem)?.let { sel ->
            timeline.audioClips.firstOrNull { it.id == sel.audioId }
        }

    val selectedTransitionClip: MainClip?
        get() = (selection as? SelectedItem.TransitionItem)?.let { sel ->
            timeline.mainClips.firstOrNull { it.id == sel.afterClipId }
        }

    val selectedCaption: CaptionClip?
        get() = (selection as? SelectedItem.CaptionItem)?.let { sel ->
            timeline.captions.firstOrNull { it.id == sel.captionId }
        }

    val selectedFxLayer: FxLayer?
        get() = (selection as? SelectedItem.FxItem)?.let { sel ->
            timeline.fxLayers.firstOrNull { it.id == sel.fxId }
        }

    fun toDocumentState(): EditorDocumentState = EditorDocumentState(
        projectTitle = projectTitle,
        aspectRatio = aspectRatio,
        timeline = timeline
    )
}

@OptIn(UnstableApi::class)
class EditorViewModel(
    appContext: Context,
    private val projectId: String,
    private val repository: StudioRepository
) : ViewModel() {

    private val appContext: Context = appContext.applicationContext
    private val exportEngine = Media3ExportEngine(this.appContext)
    private val proxyGenerator = ProxyMediaGenerator(this.appContext)
    private val voiceoverRecorder = VoiceoverRecorder(this.appContext)
    private val offlineSpeechEngine = OfflineSpeechCaptionEngine(this.appContext)
    private val commandManager = GlobalCommandManager.getInstance(this.appContext)
    private val historyManager: GlobalCommandManager get() = commandManager

    private val _uiState = MutableStateFlow(EditorUiState(projectId = projectId))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    val availableFonts: StateFlow<List<StudioFont>> = repository.allFonts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val feedback: SharedFlow<String> = _feedback.asSharedFlow()

    private var activeGestureOverlayId: String? = null
    private var activeGestureBeforeTransform: OverlayTransformSnapshot? = null
    private var playbackJob: Job? = null
    private var autosaveJob: Job? = null
    private var voiceoverMeterJob: Job? = null
    @Volatile private var videoPlayerBuffering: Boolean = false
    @Volatile private var videoBufferingStartWallMs: Long = 0L
    @Volatile private var lastVideoClockSyncWallMs: Long = 0L

    init {
        loadProject()
    }

    private fun loadProject() {
        viewModelScope.launch {
            val defaultMuteVideos = GlobalMutePreferences.load(appContext)
            val loaded = repository.loadProject(projectId)
            if (loaded != null) {
                val hydratedHistory = commandManager.attachProject(loaded.summary.id)
                val effectiveTimeline = if (
                    loaded.timeline.mainClips.isEmpty() &&
                    loaded.timeline.overlays.isEmpty() &&
                    !loaded.timeline.muteAllImportedVideos &&
                    defaultMuteVideos
                ) {
                    loaded.timeline.copy(muteAllImportedVideos = true)
                } else {
                    loaded.timeline
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        projectId = loaded.summary.id,
                        projectTitle = loaded.summary.title,
                        aspectRatio = loaded.summary.aspectRatio,
                        timeline = effectiveTimeline,
                        history = hydratedHistory
                    )
                }
                if (effectiveTimeline != loaded.timeline) {
                    scheduleAutosave()
                }
            } else {
                val created = repository.createProject("New Cinema Edit", AspectRatio.PORTRAIT_9_16)
                val hydratedHistory = commandManager.attachProject(created.id)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        projectId = created.id,
                        projectTitle = created.title,
                        aspectRatio = created.aspectRatio,
                        timeline = TimelineDocument(muteAllImportedVideos = defaultMuteVideos),
                        history = hydratedHistory
                    )
                }
                if (defaultMuteVideos) {
                    scheduleAutosave()
                }
            }
        }
    }

    // --- Global Command Manager & History / Checkpoint Controls ---

    private fun dispatchCommand(
        command: EditCommand,
        newSelection: SelectedItem? = null,
        newInspector: InspectorTab? = null
    ): Boolean {
        val current = _uiState.value
        val result = commandManager.execute(command, current.toDocumentState()) ?: return false
        val clampedPlayhead = current.playheadMs.coerceIn(0L, result.newState.timeline.totalDurationMs.coerceAtLeast(0L))
        _uiState.update {
            it.copy(
                projectTitle = result.newState.projectTitle,
                aspectRatio = result.newState.aspectRatio,
                timeline = result.newState.timeline,
                playheadMs = clampedPlayhead,
                selection = newSelection ?: it.selection,
                activeInspector = newInspector ?: it.activeInspector,
                history = result.summary
            )
        }
        scheduleAutosave()
        return true
    }

    private fun executeGroupedCommands(
        label: String,
        category: CommandCategory,
        commands: List<EditCommand>,
        newSelection: SelectedItem? = null,
        newInspector: InspectorTab? = null
    ): Boolean {
        val current = _uiState.value
        val result = commandManager.executeGroupedTransaction(
            label = label,
            category = category,
            commands = commands,
            currentState = current.toDocumentState()
        ) ?: return false
        val clampedPlayhead = current.playheadMs.coerceIn(0L, result.newState.timeline.totalDurationMs.coerceAtLeast(0L))
        _uiState.update {
            it.copy(
                projectTitle = result.newState.projectTitle,
                aspectRatio = result.newState.aspectRatio,
                timeline = result.newState.timeline,
                playheadMs = clampedPlayhead,
                selection = newSelection ?: it.selection,
                activeInspector = newInspector ?: it.activeInspector,
                history = result.summary
            )
        }
        scheduleAutosave()
        return true
    }

    fun undo() {
        pausePlayback()
        val current = _uiState.value
        val result = commandManager.undo(current.toDocumentState()) ?: return
        applyHistoryJumpState(result.newState, result.summary)
        _feedback.tryEmit("Undid: ${result.commandLabel}")
    }

    fun redo() {
        pausePlayback()
        val current = _uiState.value
        val result = commandManager.redo(current.toDocumentState()) ?: return
        applyHistoryJumpState(result.newState, result.summary)
        _feedback.tryEmit("Redid: ${result.commandLabel}")
    }

    fun jumpToHistoryIndex(targetAppliedCount: Int) {
        pausePlayback()
        val current = _uiState.value
        val result = commandManager.jumpTo(targetAppliedCount, current.toDocumentState()) ?: return
        applyHistoryJumpState(result.newState, result.summary)
        _feedback.tryEmit("Restored: ${result.commandLabel}")
    }

    fun clearHistory() {
        val summary = commandManager.clearHistory()
        _uiState.update { it.copy(history = summary) }
        _feedback.tryEmit("Action history cleared • Checkpoints preserved")
    }

    fun saveCheckpoint(name: String, note: String = "") {
        val current = _uiState.value
        val (cp, summary) = commandManager.saveCheckpoint(
            name = name,
            note = note,
            currentState = current.toDocumentState()
        )
        _uiState.update { it.copy(history = summary) }
        _feedback.tryEmit("Saved checkpoint: ${cp.name}")
    }

    fun restoreCheckpoint(checkpointId: String) {
        pausePlayback()
        val current = _uiState.value
        val result = commandManager.restoreCheckpoint(checkpointId, current.toDocumentState()) ?: return
        applyHistoryJumpState(result.newState, result.summary)
        _feedback.tryEmit("Restored ${result.commandLabel.removePrefix("Restore: ")}")
    }

    fun deleteCheckpoint(checkpointId: String) {
        val summary = commandManager.deleteCheckpoint(checkpointId)
        _uiState.update { it.copy(history = summary) }
        _feedback.tryEmit("Checkpoint deleted")
    }

    fun toggleMuteAllImportedVideos() {
        val currentTimeline = _uiState.value.timeline
        val targetMuted = !currentTimeline.muteAllImportedVideos
        commandManager.breakCoalescing()
        val applied = dispatchCommand(
            ToggleMuteAllVideosCommand.from(currentTimeline, targetMuted = targetMuted)
        )
        if (applied) {
            if (targetMuted) {
                _feedback.tryEmit("Muted all imported videos • Music & voiceovers stay active")
            } else {
                _feedback.tryEmit("Restored audio on imported videos")
            }
        }
    }

    fun breakHistoryCoalescing() {
        commandManager.breakCoalescing()
    }

    fun openHistorySheet() {
        pausePlayback()
        _uiState.update { it.copy(showHistorySheet = true) }
    }

    fun closeHistorySheet() {
        _uiState.update { it.copy(showHistorySheet = false) }
    }

    private fun applyHistoryJumpState(
        docState: EditorDocumentState,
        summary: HistorySnapshotUi
    ) {
        _uiState.update { state ->
            val validatedSelection = validateSelection(state.selection, docState.timeline)
            val validatedInspector = if (validatedSelection is SelectedItem.None &&
                state.activeInspector in listOf(
                    InspectorTab.TEXT_STYLE,
                    InspectorTab.IMAGE_OVERLAY,
                    InspectorTab.VIDEO_OVERLAY,
                    InspectorTab.TRANSITION
                )
            ) {
                InspectorTab.NONE
            } else {
                state.activeInspector
            }
            state.copy(
                projectTitle = docState.projectTitle,
                aspectRatio = docState.aspectRatio,
                timeline = docState.timeline,
                playheadMs = state.playheadMs.coerceIn(0L, docState.timeline.totalDurationMs.coerceAtLeast(0L)),
                selection = validatedSelection,
                activeInspector = validatedInspector,
                history = summary
            )
        }
        scheduleAutosave()
    }

    private fun validateSelection(selection: SelectedItem, timeline: TimelineDocument): SelectedItem =
        when (selection) {
            is SelectedItem.MainClipItem ->
                if (timeline.mainClips.any { it.id == selection.clipId }) selection else SelectedItem.None
            is SelectedItem.OverlayItem ->
                if (timeline.overlays.any { it.id == selection.overlayId }) selection else SelectedItem.None
            is SelectedItem.AudioItem ->
                if (timeline.audioClips.any { it.id == selection.audioId }) selection else SelectedItem.None
            is SelectedItem.TransitionItem ->
                if (timeline.mainClips.any { it.id == selection.afterClipId }) selection else SelectedItem.None
            is SelectedItem.CaptionItem ->
                if (timeline.captions.any { it.id == selection.captionId }) selection else SelectedItem.None
            is SelectedItem.FxItem ->
                if (timeline.fxLayers.any { it.id == selection.fxId }) selection else SelectedItem.None
            SelectedItem.None -> SelectedItem.None
        }

    // --- Playback Clock ---

    fun togglePlayPause() {
        val state = _uiState.value
        val total = state.timeline.totalDurationMs
        if (total <= 0L) {
            _feedback.tryEmit("Import a video, photo, or audio clip to preview")
            return
        }
        if (state.isPlaying) {
            pausePlayback()
        } else {
            val wrapped = state.playheadMs >= total - 50L
            val startFrom = if (wrapped) 0L else state.playheadMs
            _uiState.update {
                it.copy(
                    isPlaying = true,
                    playheadMs = startFrom,
                    seekNonce = if (wrapped) it.seekNonce + 1L else it.seekNonce
                )
            }
            startPlaybackTicker()
        }
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        playbackJob = null
        videoPlayerBuffering = false
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun reportVideoPlaybackClock(clipId: String?, sourcePosMs: Long, isBuffering: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (isBuffering) {
            if (!videoPlayerBuffering) {
                videoBufferingStartWallMs = now
            }
            videoPlayerBuffering = true
            return
        }
        videoPlayerBuffering = false

        val state = _uiState.value
        if (!state.isPlaying || clipId == null) return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == clipId } ?: return
        val clip = range.clip
        if (clip.mediaType != MainMediaType.VIDEO) return

        val sourceOffset = (sourcePosMs - clip.trimStartMs).coerceAtLeast(0L)
        val localTimelineMs = (sourceOffset / clip.safeSpeed).toLong()
        val candidateMs = (range.startMs + localTimelineMs).coerceIn(range.startMs, range.endMs)
        val total = state.timeline.totalDurationMs
        if (total <= 0L) return

        // Lock playhead smoothly to ExoPlayer's real hardware clock within a bounded window
        // so minor decode jitter never runs the UI clock ahead into a seek storm,
        // while stale pre-seek frames can never yank the playhead backward to 00:00.
        if (candidateMs >= state.playheadMs - 280L && candidateMs <= state.playheadMs + 1_500L) {
            lastVideoClockSyncWallMs = now
            if (candidateMs >= total) {
                _uiState.update { it.copy(isPlaying = false, playheadMs = total) }
            } else if (kotlin.math.abs(candidateMs - state.playheadMs) >= 12L) {
                _uiState.update { it.copy(playheadMs = candidateMs) }
            }
        }
    }

    private fun startPlaybackTicker() {
        playbackJob?.cancel()
        videoPlayerBuffering = false
        lastVideoClockSyncWallMs = 0L
        playbackJob = viewModelScope.launch {
            var lastWallMs = android.os.SystemClock.elapsedRealtime()
            while (isActive && _uiState.value.isPlaying) {
                // 33ms UI playhead cadence cuts full-screen Compose recomposition overhead in half
                // while ExoPlayer renders decoded video frames natively at full hardware 60fps.
                delay(33L)
                val now = android.os.SystemClock.elapsedRealtime()
                val delta = (now - lastWallMs).coerceIn(1L, 80L)
                lastWallMs = now
                val state = _uiState.value
                val total = state.timeline.totalDurationMs
                if (total <= 0L) {
                    _uiState.update { it.copy(isPlaying = false, playheadMs = 0L) }
                    break
                }
                val activeClip = state.timeline.mainClipAt(state.playheadMs)?.clip
                val isActiveVideo = activeClip?.mediaType == MainMediaType.VIDEO
                // Hold wall-clock advance while ExoPlayer is actively buffering a cut/clip
                // (with a 2.5s safety cap) so playhead never sprints ahead into a drift-seek freeze loop.
                if (isActiveVideo && videoPlayerBuffering && (now - videoBufferingStartWallMs) < 2_500L) {
                    continue
                }
                // Defer to ExoPlayer's real hardware clock while active (still advance smoothly right at clip end boundary).
                val range = state.timeline.mainClipAt(state.playheadMs)
                val nearClipEnd = range != null && (range.endMs - state.playheadMs) <= 110L
                if (isActiveVideo && !nearClipEnd && (now - lastVideoClockSyncWallMs) < 160L) {
                    continue
                }
                val nextMs = state.playheadMs + delta
                if (nextMs >= total) {
                    _uiState.update { it.copy(isPlaying = false, playheadMs = total) }
                    break
                } else {
                    _uiState.update { it.copy(playheadMs = nextMs) }
                }
            }
        }
    }

    // --- Live Preview State (Effects, Transitions, Titles) ---

    fun setPreviewFilter(preset: FilterPreset?) {
        _uiState.update { it.copy(previewFilterPreset = preset) }
    }

    fun setPreviewFx(fxType: FxType?) {
        _uiState.update { it.copy(previewFxType = fxType) }
    }

    fun setPreviewTransition(type: TransitionType?) {
        _uiState.update { it.copy(previewTransitionType = type) }
    }

    fun setPreviewTitle(spec: TitlePreviewSpec?) {
        _uiState.update { it.copy(previewTitleSpec = spec) }
    }

    fun clearAllLivePreviews() {
        _uiState.update {
            it.copy(
                previewFilterPreset = null,
                previewFxType = null,
                previewTransitionType = null,
                previewTitleSpec = null
            )
        }
    }

    // --- Direct Title / Overlay Management Helpers ---

    fun selectAndJumpToOverlay(overlayId: String, openTextEditor: Boolean = true) {
        val overlay = _uiState.value.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val targetTime = (overlay.startTimeMs + (overlay.durationMs / 4L).coerceAtMost(400L))
            .coerceIn(0L, _uiState.value.timeline.totalDurationMs.coerceAtLeast(overlay.endTimeMs))
        val targetTab = if (openTextEditor && overlay.type == OverlayType.TEXT) {
            InspectorTab.TEXT_STYLE
        } else {
            _uiState.value.activeInspector
        }
        _uiState.update {
            it.copy(
                selection = SelectedItem.OverlayItem(overlayId),
                activeInspector = targetTab,
                playheadMs = targetTime,
                seekNonce = it.seekNonce + 1L
            )
        }
    }

    fun duplicateOverlayById(overlayId: String) {
        val layer = _uiState.value.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val nextZ = (_uiState.value.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val dup = layer.copy(
            id = UUID.randomUUID().toString(),
            zIndex = nextZ,
            offsetX = (layer.offsetX + 0.04f).coerceIn(-0.45f, 0.45f),
            offsetY = (layer.offsetY + 0.04f).coerceIn(-0.45f, 0.45f)
        )
        dispatchCommand(
            command = AddOverlayCommand(dup, "Duplicate Title"),
            newSelection = SelectedItem.OverlayItem(dup.id),
            newInspector = if (dup.type == OverlayType.TEXT) InspectorTab.TEXT_STYLE else _uiState.value.activeInspector
        )
        _feedback.tryEmit("Duplicated title")
    }

    fun deleteOverlayById(overlayId: String) {
        pausePlayback()
        val overlays = _uiState.value.timeline.overlays
        val idx = overlays.indexOfFirst { it.id == overlayId }
        if (idx < 0) return
        val removed = overlays[idx]
        val wasSelected = (_uiState.value.selection as? SelectedItem.OverlayItem)?.overlayId == overlayId
        dispatchCommand(
            command = DeleteOverlayCommand(idx, removed, "Delete Title"),
            newSelection = if (wasSelected) SelectedItem.None else _uiState.value.selection,
            newInspector = if (wasSelected) InspectorTab.NONE else _uiState.value.activeInspector
        )
        _feedback.tryEmit("Deleted title (Undo available)")
    }

    fun splitOverlayByIdAtPlayhead(overlayId: String) {
        pausePlayback()
        val state = _uiState.value
        val overlay = state.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val playhead = state.playheadMs
        val minPiece = 250L
        val splitPoint = if (playhead > overlay.startTimeMs + minPiece && playhead < overlay.endTimeMs - minPiece) {
            playhead
        } else if (overlay.durationMs >= minPiece * 2L) {
            overlay.startTimeMs + overlay.durationMs / 2L
        } else {
            _feedback.tryEmit("Title is too short to split")
            return
        }
        val offsetInto = splitPoint - overlay.startTimeMs
        val left = overlay.copy(durationMs = offsetInto)
        val right = overlay.copy(
            id = UUID.randomUUID().toString(),
            startTimeMs = splitPoint,
            durationMs = overlay.endTimeMs - splitPoint
        )
        dispatchCommand(
            command = SplitOverlayCommand(overlay, left, right),
            newSelection = SelectedItem.OverlayItem(right.id),
            newInspector = if (overlay.type == OverlayType.TEXT) InspectorTab.TEXT_STYLE else state.activeInspector
        )
        _feedback.tryEmit("Split title into two clips")
    }

    fun resetSelectedTextStyle() {
        updateSelectedTextOverlay { cur ->
            cur.copy(
                fontId = "bundled_bebas_neue",
                fontSizeSp = 36f,
                textColorArgb = 0xFFFFFFFF,
                strokeColorArgb = 0xFF000000,
                hasStroke = true,
                strokeWidthPx = 6f,
                hasDropShadow = false,
                backgroundColorArgb = 0xAA0B0C0E,
                hasBackground = false,
                isBold = false,
                isItalic = false,
                isUppercase = false,
                textAlignment = 1,
                letterSpacingSp = 0f,
                scale = 1f,
                rotationDegrees = 0f,
                opacity = 1f,
                offsetX = 0f,
                offsetY = 0f,
                textMotionPreset = TextMotionPreset.NONE,
                exitMotionPreset = TextMotionPreset.NONE
            )
        }
        _feedback.tryEmit("Reset title style")
    }

    fun seekTo(ms: Long) {
        val total = _uiState.value.timeline.totalDurationMs.coerceAtLeast(0L)
        val clamped = ms.coerceIn(0L, total)
        _uiState.update {
            it.copy(
                playheadMs = clamped,
                seekNonce = it.seekNonce + 1L
            )
        }
    }

    fun scrubTo(ms: Long, allowSnap: Boolean = true) {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        }
        val state = _uiState.value
        val total = state.timeline.totalDurationMs.coerceAtLeast(0L)
        val clamped = ms.coerceIn(0L, total)
        val snapResult = if (allowSnap && state.timeline.magneticSnapEnabled) {
            val beats = state.timeline.audioClips
                .flatMap { it.timelineBeatPositionsMs() }
                .distinct()
            MagneticSnapEngine.snap(
                rawMs = clamped,
                enabled = true,
                zoomState = state.zoomState,
                clipBoundariesMs = state.timeline.allSnapBoundariesMs(),
                markerTimesMs = state.timeline.chapterMarkers.map { it.timeMs },
                beatTimesMs = beats
            )
        } else {
            com.lumacut.shared.MagneticSnapResult(clamped, snapped = false)
        }
        _uiState.update {
            it.copy(
                playheadMs = snapResult.timeMs.coerceIn(0L, total),
                seekNonce = it.seekNonce + 1L,
                snapGuideLabel = if (snapResult.snapped) snapResult.targetLabel else null
            )
        }
    }

    fun stepFrame(deltaMs: Long) {
        pausePlayback()
        seekTo(_uiState.value.playheadMs + deltaMs)
    }

    fun snapPlayheadToBeat(next: Boolean) {
        pausePlayback()
        val state = _uiState.value
        val beats = state.timeline.audioClips
            .flatMap { it.timelineBeatPositionsMs() }
            .distinct()
            .sorted()
        if (beats.isEmpty()) {
            _feedback.tryEmit("Import an audio track to snap to beats")
            return
        }
        val toleranceMs = 40L
        val target = if (next) {
            beats.firstOrNull { it > state.playheadMs + toleranceMs }
        } else {
            beats.lastOrNull { it < state.playheadMs - toleranceMs }
        }
        if (target != null) {
            seekTo(target)
            _feedback.tryEmit("Snapped to beat ${formatTimecode(target)}")
        } else {
            _feedback.tryEmit(if (next) "At last detected beat" else "At first detected beat")
        }
    }

    fun setTimelineZoom(zoom: Float) {
        _uiState.update {
            val updated = it.zoomState.withScale(zoom)
            it.copy(timelineZoom = updated.clampedScale, zoomState = updated)
        }
    }

    fun zoomTimelineIn() {
        _uiState.update {
            val updated = it.zoomState.zoomIn()
            it.copy(timelineZoom = updated.clampedScale, zoomState = updated)
        }
    }

    fun zoomTimelineOut() {
        _uiState.update {
            val updated = it.zoomState.zoomOut()
            it.copy(timelineZoom = updated.clampedScale, zoomState = updated)
        }
    }

    fun scaleTimelineZoomBy(factor: Float) {
        _uiState.update {
            val updated = it.zoomState.scaleBy(factor)
            it.copy(timelineZoom = updated.clampedScale, zoomState = updated)
        }
    }

    fun setTimelineZoomNormalized(normalized: Float) {
        _uiState.update {
            val updated = it.zoomState.fromNormalizedSlider(normalized)
            it.copy(timelineZoom = updated.clampedScale, zoomState = updated)
        }
    }

    fun updateTimelineViewportWidth(widthDp: Float) {
        if (widthDp > 100f) {
            _uiState.update { it.copy(timelineViewportWidthDp = widthDp) }
        }
    }

    fun fitTimelineToView() {
        _uiState.update { state ->
            val fitted = state.zoomState.fitToViewport(
                totalDurationMs = state.timeline.totalDurationMs.coerceAtLeast(5_000L),
                viewportWidthDp = state.timelineViewportWidthDp
            )
            state.copy(timelineZoom = fitted.clampedScale, zoomState = fitted)
        }
        val pct = _uiState.value.zoomState.zoomPercent
        _feedback.tryEmit("Timeline fitted ($pct%)")
    }

    fun toggleMagneticSnap() {
        val state = _uiState.value
        val next = !state.timeline.magneticSnapEnabled
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(magneticSnapEnabled = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Magnetic Snap ON" else "Magnetic Snap OFF"
            )
        )
        _feedback.tryEmit(if (next) "Magnetic Snap ON" else "Magnetic Snap OFF")
    }

    fun toggleRippleSync() {
        val state = _uiState.value
        val next = !state.timeline.rippleSyncEnabled
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(rippleSyncEnabled = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Track Sync Lock ON" else "Track Sync Lock OFF"
            )
        )
        _feedback.tryEmit(
            if (next) "Sync Lock ON — overlays, titles & audio follow cuts"
            else "Sync Lock OFF — independent track editing"
        )
    }

    fun toggleOverlayTrackLock() {
        val state = _uiState.value
        val next = !state.timeline.overlayTrackLocked
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(overlayTrackLocked = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Lock Titles & Overlays Track" else "Unlock Titles & Overlays Track"
            )
        )
        _feedback.tryEmit(if (next) "Titles & Overlays track locked" else "Titles & Overlays track unlocked")
    }

    fun toggleVideoTrackLock() {
        val state = _uiState.value
        val next = !state.timeline.videoTrackLocked
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(videoTrackLocked = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Lock V1 Video Track" else "Unlock V1 Video Track"
            )
        )
        _feedback.tryEmit(if (next) "V1 Video track locked" else "V1 Video track unlocked")
    }

    fun toggleAudioTrackLock() {
        val state = _uiState.value
        val next = !state.timeline.audioTrackLocked
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(audioTrackLocked = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Lock A1 Audio Track" else "Unlock A1 Audio Track"
            )
        )
        _feedback.tryEmit(if (next) "A1 Audio track locked" else "A1 Audio track unlocked")
    }

    fun toggleVideoTrackSolo() {
        val state = _uiState.value
        val next = !state.timeline.videoTrackSolo
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(videoTrackSolo = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Solo V1 Video Track" else "Unsolo V1 Video Track"
            )
        )
        _feedback.tryEmit(if (next) "V1 Video track soloed" else "V1 Video solo cleared")
    }

    fun toggleAudioTrackSolo() {
        val state = _uiState.value
        val next = !state.timeline.audioTrackSolo
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = beforeDoc.timeline.copy(audioTrackSolo = next))
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (next) "Solo A1 Audio Track" else "Unsolo A1 Audio Track"
            )
        )
        _feedback.tryEmit(if (next) "A1 Audio track soloed" else "A1 Audio solo cleared")
    }

    fun exportPortableProjectJsonToUri(uri: Uri) {
        val state = _uiState.value
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = SharedProjectBridge.exportToJson(
                    projectTitle = state.projectTitle,
                    aspectRatio = state.aspectRatio,
                    timeline = state.timeline
                )
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream")
            }.fold(
                onSuccess = { _feedback.tryEmit("Saved portable .lumacut.json project") },
                onFailure = { err -> _feedback.tryEmit("Project save failed: ${err.message}") }
            )
        }
    }

    fun importPortableProjectJsonFromUri(uri: Uri) {
        pausePlayback()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val raw = appContext.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Unable to read project file")
                SharedProjectBridge.importFromJson(raw).getOrThrow()
            }.fold(
                onSuccess = { imported ->
                    val beforeDoc = _uiState.value.toDocumentState()
                    val afterDoc = EditorDocumentState(
                        projectTitle = imported.projectTitle,
                        aspectRatio = imported.aspectRatio,
                        timeline = imported.timeline
                    )
                    withContext(Dispatchers.Main) {
                        historyManager.breakCoalescing()
                        dispatchCommand(
                            TimelineSnapshotCommand(
                                beforeDocument = beforeDoc,
                                afterDocument = afterDoc,
                                label = "Open ${imported.projectTitle}"
                            ),
                            newSelection = SelectedItem.None,
                            newInspector = InspectorTab.NONE
                        )
                        seekTo(0L)
                        _feedback.tryEmit("Opened '${imported.projectTitle}'")
                    }
                },
                onFailure = { err ->
                    _feedback.tryEmit("Open project failed: ${err.message}")
                }
            )
        }
    }

    fun toggleTimelineExpanded() {
        _uiState.update { it.copy(isTimelineExpanded = !it.isTimelineExpanded) }
    }

    // --- Selection & Inspector ---

    fun selectItem(selection: SelectedItem, openInspector: InspectorTab? = null) {
        historyManager.breakCoalescing()
        _uiState.update { current ->
            val resolvedInspector = openInspector ?: when (selection) {
                is SelectedItem.TransitionItem -> InspectorTab.TRANSITION
                is SelectedItem.CaptionItem -> InspectorTab.CAPTIONS
                is SelectedItem.FxItem -> InspectorTab.VISUAL_FX
                is SelectedItem.AudioItem -> if (current.activeInspector == InspectorTab.AUDIO) InspectorTab.AUDIO else InspectorTab.NONE
                is SelectedItem.OverlayItem -> {
                    val overlay = current.timeline.overlays.firstOrNull { it.id == selection.overlayId }
                    if (current.activeInspector != InspectorTab.NONE) {
                        when (overlay?.type) {
                            OverlayType.TEXT -> InspectorTab.TEXT_STYLE
                            OverlayType.VIDEO -> InspectorTab.VIDEO_OVERLAY
                            else -> InspectorTab.IMAGE_OVERLAY
                        }
                    } else InspectorTab.NONE
                }
                else -> if (current.activeInspector == InspectorTab.TRANSITION) InspectorTab.NONE else current.activeInspector
            }
            current.copy(selection = selection, activeInspector = resolvedInspector)
        }
    }

    fun openInspector(tab: InspectorTab) {
        historyManager.breakCoalescing()
        _uiState.update { current ->
            var sel = current.selection
            if (sel is SelectedItem.None && tab in listOf(
                    InspectorTab.FILTERS,
                    InspectorTab.ADJUST,
                    InspectorTab.AUDIO,
                    InspectorTab.KEYFRAMES,
                    InspectorTab.SPEED,
                    InspectorTab.MASK,
                    InspectorTab.TRANSFORM_CROP,
                    InspectorTab.CUTOUT
                )
            ) {
                val underPlayhead = current.timeline.mainClipAt(current.playheadMs)
                if (underPlayhead != null) {
                    sel = SelectedItem.MainClipItem(underPlayhead.clip.id)
                }
            }
            current.copy(
                selection = sel,
                activeInspector = if (current.activeInspector == tab) InspectorTab.NONE else tab
            )
        }
    }

    fun closeInspector() {
        historyManager.breakCoalescing()
        _uiState.update { it.copy(activeInspector = InspectorTab.NONE, isSamplingChromaColor = false) }
    }

    // --- Pro Camera, Video Scopes, .cube 3D LUT, Chroma Eyedropper & Fairlight Voiceover ---

    fun openProCamera() {
        pausePlayback()
        if (_uiState.value.isRecordingVoiceover) stopVoiceoverRecording()
        _uiState.update { it.copy(showProCamera = true, isSamplingChromaColor = false) }
    }

    fun closeProCamera() {
        _uiState.update { it.copy(showProCamera = false) }
    }

    fun createProCameraOutputFile(): File = repository.mediaStorage.createProCameraOutputFile()

    fun importProCameraCapture(file: File, liveLut: FilterPreset) {
        _uiState.update { it.copy(showProCamera = false, isImporting = true) }
        viewModelScope.launch {
            val result = repository.mediaStorage.importVideoFromUri(Uri.fromFile(file))
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val autoMute = _uiState.value.timeline.muteAllImportedVideos
                val clip = MainClip(
                    uri = meta.uriString,
                    displayName = meta.displayName,
                    mediaType = MainMediaType.VIDEO,
                    sourceDurationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = meta.durationMs,
                    thumbnailPath = meta.thumbnailPath,
                    filterPreset = liveLut,
                    filterIntensity = if (liveLut == FilterPreset.ORIGINAL) 1f else 0.9f,
                    audio = AudioSettings(isMuted = autoMute)
                )
                dispatchCommand(
                    command = AddMainClipsCommand(listOf(clip), "Pro Camera Capture"),
                    newSelection = SelectedItem.MainClipItem(clip.id)
                )
                val lutNote = if (liveLut != FilterPreset.ORIGINAL) " with ${liveLut.displayName} LUT" else ""
                val muteNote = if (autoMute) " (muted)" else ""
                _feedback.tryEmit("Captured clip added to V1$lutNote$muteNote")
            }.onFailure {
                _feedback.tryEmit("Could not import camera recording")
            }
        }
    }

    fun toggleVideoScopes() {
        _uiState.update { it.copy(showVideoScopes = !it.showVideoScopes) }
    }

    fun setScopeMode(mode: VideoScopeMode) {
        _uiState.update { it.copy(scopeMode = mode) }
    }

    fun importCubeLut(uri: Uri) {
        val targetId = resolveTargetMainClipId()
        if (targetId == null) {
            _feedback.tryEmit("Select or add a video clip before importing a .cube LUT")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importCubeLutFromUri(uri)
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { (lutPath, lutName) ->
                val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return@onSuccess
                val updated = clip.colorAdjustments.copy(
                    cubeLutPath = lutPath,
                    cubeLutName = lutName,
                    cubeLutIntensity = 1.0f
                )
                historyManager.breakCoalescing()
                dispatchCommand(
                    ColorGradeCommand(
                        beforeByClipId = mapOf(targetId to clip.colorAdjustments),
                        afterByClipId = mapOf(targetId to updated),
                        label = "Load 3D LUT: $lutName",
                        mergeKey = null
                    )
                )
                _feedback.tryEmit("Loaded 3D LUT: $lutName")
            }.onFailure { err ->
                _feedback.tryEmit(err.message ?: "Invalid .cube 3D LUT file")
            }
        }
    }

    fun clearSelectedCubeLut() {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        if (clip.colorAdjustments.cubeLutPath == null) return
        val updated = clip.colorAdjustments.copy(
            cubeLutPath = null,
            cubeLutName = null,
            cubeLutIntensity = 1.0f
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            ColorGradeCommand(
                beforeByClipId = mapOf(targetId to clip.colorAdjustments),
                afterByClipId = mapOf(targetId to updated),
                label = "Remove 3D LUT",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Removed 3D LUT")
    }

    fun toggleChromaColorSampling() {
        pausePlayback()
        _uiState.update { it.copy(isSamplingChromaColor = !it.isSamplingChromaColor) }
    }

    fun cancelChromaColorSampling() {
        _uiState.update { it.copy(isSamplingChromaColor = false) }
    }

    fun applySampledChromaColor(argb: Long) {
        _uiState.update { it.copy(isSamplingChromaColor = false) }
        val selId = (_uiState.value.selection as? SelectedItem.OverlayItem)?.overlayId
            ?: _uiState.value.timeline.overlays.firstOrNull { it.type == OverlayType.VIDEO }?.id
            ?: return
        val before = _uiState.value.timeline.overlays.firstOrNull { it.id == selId } ?: return
        val after = before.copy(
            chromaKey = before.chromaKey.copy(
                enabled = true,
                customColorArgb = argb
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = selId,
                before = before,
                after = after,
                label = "Pick Chroma Key Color"
            )
        )
        val hex = String.format("#%06X", argb and 0xFFFFFFL)
        _feedback.tryEmit("Sampled chroma key color $hex")
    }

    fun toggleVoiceoverRecording() {
        if (_uiState.value.isRecordingVoiceover) {
            stopVoiceoverRecording()
        } else {
            startVoiceoverRecording()
        }
    }

    fun startVoiceoverRecording() {
        if (_uiState.value.isRecordingVoiceover) return
        pausePlayback()
        val outFile = repository.mediaStorage.createVoiceoverOutputFile()
        val startResult = voiceoverRecorder.start(outFile)
        if (startResult.isFailure) {
            _feedback.tryEmit("Microphone unavailable for voiceover recording")
            return
        }
        val startedAt = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                isRecordingVoiceover = true,
                voiceoverLevel = 0.05f,
                voiceoverElapsedMs = 0L
            )
        }
        voiceoverMeterJob?.cancel()
        voiceoverMeterJob = viewModelScope.launch {
            while (isActive && _uiState.value.isRecordingVoiceover) {
                delay(60L)
                val level = voiceoverRecorder.pollNormalizedLevel()
                val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                _uiState.update {
                    it.copy(
                        voiceoverLevel = level,
                        voiceoverElapsedMs = elapsed
                    )
                }
            }
        }
    }

    fun stopVoiceoverRecording() {
        if (!_uiState.value.isRecordingVoiceover) return
        voiceoverMeterJob?.cancel()
        voiceoverMeterJob = null
        val recordedFile = voiceoverRecorder.stopAndFinalize()
        _uiState.update {
            it.copy(
                isRecordingVoiceover = false,
                voiceoverLevel = 0f,
                voiceoverElapsedMs = 0L
            )
        }
        if (recordedFile == null) {
            _feedback.tryEmit("Voiceover recording was too short")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importAudioFromUri(Uri.fromFile(recordedFile))
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val state = _uiState.value
                val targetLane = findOpenAudioLane(state.timeline.audioClips, state.playheadMs)
                val audioClip = AudioClip(
                    laneIndex = targetLane,
                    displayName = "Voiceover ${state.timeline.audioClips.size + 1}",
                    uri = meta.uriString,
                    startTimeMs = state.playheadMs,
                    sourceDurationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = meta.durationMs.coerceAtLeast(500L),
                    waveformPeaks = meta.waveformPeaks,
                    beatPositionsMs = meta.beatPositionsMs
                )
                dispatchCommand(
                    command = AddAudioClipCommand(audioClip, "Record Voiceover"),
                    newSelection = SelectedItem.AudioItem(audioClip.id),
                    newInspector = InspectorTab.AUDIO
                )
                _feedback.tryEmit("Voiceover added to track A${targetLane + 1}")
            }.onFailure {
                _feedback.tryEmit("Failed to save voiceover clip")
            }
        }
    }

    fun openTransitionsPicker() {
        historyManager.breakCoalescing()
        val state = _uiState.value
        if (state.activeInspector == InspectorTab.TRANSITION) {
            closeInspector()
            return
        }
        val clips = state.timeline.mainClips
        if (clips.size < 2) {
            _uiState.update { it.copy(activeInspector = InspectorTab.TRANSITION) }
            return
        }
        val seamClips = clips.dropLast(1)
        val targetAfterId = when (val sel = state.selection) {
            is SelectedItem.TransitionItem ->
                seamClips.firstOrNull { it.id == sel.afterClipId }?.id
            is SelectedItem.MainClipItem ->
                seamClips.firstOrNull { it.id == sel.clipId }?.id
            else -> null
        } ?: run {
            val ranges = state.timeline.mainClipRanges().dropLast(1)
            ranges.minByOrNull { abs(it.endMs - state.playheadMs) }?.clip?.id ?: seamClips.first().id
        }
        _uiState.update {
            it.copy(
                selection = SelectedItem.TransitionItem(targetAfterId),
                activeInspector = InspectorTab.TRANSITION
            )
        }
    }

    // --- Imports (Videos, Photos, Overlays, Audio, Custom Fonts) ---

    fun importMainVideos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val rawImported = mutableListOf<MainClip>()
            for (uri in uris) {
                repository.mediaStorage.importVideoFromUri(uri).onSuccess { meta ->
                    rawImported.add(
                        MainClip(
                            uri = meta.uriString,
                            displayName = meta.displayName,
                            mediaType = MainMediaType.VIDEO,
                            sourceDurationMs = meta.durationMs,
                            trimStartMs = 0L,
                            trimEndMs = meta.durationMs,
                            thumbnailPath = meta.thumbnailPath,
                            sourceWidth = meta.width,
                            sourceHeight = meta.height
                        )
                    )
                }
            }
            _uiState.update { it.copy(isImporting = false) }
            if (rawImported.isNotEmpty()) {
                // Re-read live global mute state AFTER media copy completes so mid-import toggles are honored
                val autoMute = _uiState.value.timeline.muteAllImportedVideos
                val imported = if (autoMute) {
                    rawImported.map { it.copy(audio = it.audio.copy(isMuted = true)) }
                } else {
                    rawImported
                }
                val label = if (imported.size == 1) "Import Video" else "Import ${imported.size} Videos"
                dispatchCommand(
                    command = AddMainClipsCommand(imported, label),
                    newSelection = SelectedItem.MainClipItem(imported.last().id)
                )
                val highResClips = imported.filter { it.isHighRes4K }
                if (highResClips.isNotEmpty()) {
                    highResClips.forEach { scheduleAutoProxyForMainClip(it) }
                    _feedback.tryEmit("Imported 4K footage • Generating smooth 720p editing proxy in background")
                } else {
                    val muteNote = if (autoMute) " (auto-muted)" else ""
                    _feedback.tryEmit("Added ${imported.size} video clip${if (imported.size > 1) "s" else ""}$muteNote")
                }
            } else {
                _feedback.tryEmit("Could not import selected video")
            }
        }
    }

    fun toggleProxyPreview() {
        val next = !_uiState.value.useProxiesForPreview
        _uiState.update { it.copy(useProxiesForPreview = next) }
        _feedback.tryEmit(
            if (next) "720p Proxy preview active (Exports stay full 4K)"
            else "Switched preview to original source resolution"
        )
    }

    private fun scheduleAutoProxyForMainClip(clip: MainClip) {
        if (!clip.isHighRes4K || !clip.proxyUri.isNullOrBlank()) return
        if (clip.id in _uiState.value.proxyGeneratingIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(proxyGeneratingIds = it.proxyGeneratingIds + clip.id) }
            val result = proxyGenerator.generateOrReuse720pProxy(clip.uri)
            _uiState.update { state ->
                val cleared = state.proxyGeneratingIds - clip.id
                val proxyUri = result.getOrNull()
                if (proxyUri != null) {
                    val updatedClips = state.timeline.mainClips.map { c ->
                        if (c.uri == clip.uri) c.copy(proxyUri = proxyUri) else c
                    }
                    state.copy(
                        proxyGeneratingIds = cleared,
                        timeline = state.timeline.copy(mainClips = updatedClips)
                    )
                } else {
                    state.copy(proxyGeneratingIds = cleared)
                }
            }
            if (result.isSuccess) {
                scheduleAutosave()
                _feedback.tryEmit("720p Proxy ready for ${clip.displayName} • 4K export preserved")
            }
        }
    }

    private fun scheduleAutoProxyForOverlay(layer: OverlayLayer) {
        val srcUri = layer.videoUri ?: return
        if (!layer.isHighRes4K || !layer.proxyVideoUri.isNullOrBlank()) return
        if (layer.id in _uiState.value.proxyGeneratingIds) return
        viewModelScope.launch {
            _uiState.update { it.copy(proxyGeneratingIds = it.proxyGeneratingIds + layer.id) }
            val result = proxyGenerator.generateOrReuse720pProxy(srcUri)
            _uiState.update { state ->
                val cleared = state.proxyGeneratingIds - layer.id
                val proxyUri = result.getOrNull()
                if (proxyUri != null) {
                    val updatedOverlays = state.timeline.overlays.map { ov ->
                        if (ov.videoUri == srcUri) ov.copy(proxyVideoUri = proxyUri) else ov
                    }
                    state.copy(
                        proxyGeneratingIds = cleared,
                        timeline = state.timeline.copy(overlays = updatedOverlays)
                    )
                } else {
                    state.copy(proxyGeneratingIds = cleared)
                }
            }
            if (result.isSuccess) {
                scheduleAutosave()
                _feedback.tryEmit("720p Overlay proxy ready for ${layer.displayName}")
            }
        }
    }

    fun importMainPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val imported = mutableListOf<MainClip>()
            for (uri in uris) {
                repository.mediaStorage.importImageFromUri(uri).onSuccess { meta ->
                    imported.add(
                        MainClip(
                            uri = meta.uriString,
                            displayName = meta.displayName,
                            mediaType = MainMediaType.IMAGE,
                            sourceDurationMs = 15_000L,
                            trimStartMs = 0L,
                            trimEndMs = 4_000L,
                            thumbnailPath = meta.thumbnailPath
                        )
                    )
                }
            }
            _uiState.update { it.copy(isImporting = false) }
            if (imported.isNotEmpty()) {
                val label = if (imported.size == 1) "Import Photo" else "Import ${imported.size} Photos"
                dispatchCommand(
                    command = AddMainClipsCommand(imported, label),
                    newSelection = SelectedItem.MainClipItem(imported.last().id)
                )
                _feedback.tryEmit("Added ${imported.size} photo clip${if (imported.size > 1) "s" else ""}")
            } else {
                _feedback.tryEmit("Could not import selected photo")
            }
        }
    }

    fun importImageOverlay(uri: Uri) {
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importImageFromUri(uri)
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val state = _uiState.value
                val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
                val layer = OverlayLayer(
                    type = OverlayType.IMAGE,
                    zIndex = nextZ,
                    startTimeMs = state.playheadMs,
                    durationMs = 4000L,
                    imageUri = meta.uriString,
                    scale = 0.85f
                )
                dispatchCommand(
                    command = AddOverlayCommand(layer, "Add Image Overlay"),
                    newSelection = SelectedItem.OverlayItem(layer.id),
                    newInspector = InspectorTab.IMAGE_OVERLAY
                )
                _feedback.tryEmit("Added image overlay layer")
            }.onFailure {
                _feedback.tryEmit("Could not import overlay photo")
            }
        }
    }

    fun importVideoOverlay(uri: Uri) {
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importVideoFromUri(uri)
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val state = _uiState.value
                val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
                val clipDur = meta.durationMs.coerceIn(500L, 120_000L)
                val layer = OverlayLayer(
                    type = OverlayType.VIDEO,
                    zIndex = nextZ,
                    startTimeMs = state.playheadMs,
                    durationMs = clipDur,
                    videoUri = meta.uriString,
                    displayName = meta.displayName,
                    sourceDurationMs = meta.durationMs,
                    trimStartMs = 0L,
                    scale = 1.0f,
                    isVideoMuted = state.timeline.muteAllImportedVideos,
                    sourceWidth = meta.width,
                    sourceHeight = meta.height
                )
                dispatchCommand(
                    command = AddOverlayCommand(layer, "Add Video Overlay"),
                    newSelection = SelectedItem.OverlayItem(layer.id),
                    newInspector = InspectorTab.VIDEO_OVERLAY
                )
                if (layer.isHighRes4K) {
                    scheduleAutoProxyForOverlay(layer)
                    _feedback.tryEmit("Added 4K video overlay • Building 720p proxy for smooth playback")
                } else {
                    val muteNote = if (state.timeline.muteAllImportedVideos) " (auto-muted)" else ""
                    _feedback.tryEmit("Added video overlay$muteNote • Toggle Chroma Key to remove background")
                }
            }.onFailure {
                _feedback.tryEmit("Could not import overlay video")
            }
        }
    }

    fun addTextOverlay() {
        pausePlayback()
        val state = _uiState.value
        val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val defaultFontId = availableFonts.value.firstOrNull()?.id ?: "bundled_bebas_neue"
        val layer = OverlayLayer(
            type = OverlayType.TEXT,
            zIndex = nextZ,
            startTimeMs = state.playheadMs,
            durationMs = 4000L,
            text = "CINEMA TITLE",
            fontId = defaultFontId,
            fontSizeSp = 34f,
            textColorArgb = 0xFFF4F5F7,
            hasStroke = true,
            hasBackground = false
        )
        dispatchCommand(
            command = AddOverlayCommand(layer, "Add Text Layer"),
            newSelection = SelectedItem.OverlayItem(layer.id),
            newInspector = InspectorTab.TEXT_STYLE
        )
    }

    fun importAudioTrack(uri: Uri) {
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importAudioFromUri(uri)
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val state = _uiState.value
                val targetLane = findOpenAudioLane(state.timeline.audioClips, state.playheadMs)
                val maxClipDur = if (state.timeline.mainTrackDurationMs > 0L) {
                    minOf(meta.durationMs, (state.timeline.mainTrackDurationMs - state.playheadMs).coerceAtLeast(3000L))
                } else meta.durationMs
                val audioClip = AudioClip(
                    laneIndex = targetLane,
                    displayName = meta.displayName,
                    uri = meta.uriString,
                    startTimeMs = state.playheadMs,
                    sourceDurationMs = meta.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = maxClipDur.coerceAtLeast(500L),
                    waveformPeaks = meta.waveformPeaks,
                    beatPositionsMs = meta.beatPositionsMs
                )
                dispatchCommand(
                    command = AddAudioClipCommand(audioClip, "Import Audio: ${meta.displayName}"),
                    newSelection = SelectedItem.AudioItem(audioClip.id),
                    newInspector = InspectorTab.AUDIO
                )
                val beatSuffix = if (meta.beatPositionsMs.isNotEmpty()) {
                    " • ${meta.beatPositionsMs.size} beats"
                } else ""
                _feedback.tryEmit("Added audio: ${meta.displayName}$beatSuffix")
            }.onFailure {
                _feedback.tryEmit("Could not import audio track")
            }
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importCustomFont(uri)
            result.onSuccess { font ->
                _feedback.tryEmit("Imported font: ${font.displayName}")
                val selOverlay = _uiState.value.selectedOverlay
                if (selOverlay != null && selOverlay.type == OverlayType.TEXT) {
                    updateSelectedTextOverlay { it.copy(fontId = font.id) }
                }
            }.onFailure { err ->
                _feedback.tryEmit(err.message ?: "Failed to import font file")
            }
        }
    }

    fun deleteCustomFont(font: StudioFont) {
        viewModelScope.launch {
            repository.deleteCustomFont(font)
            FontResolver.clearEntry(font.id)
            _feedback.tryEmit("Deleted font: ${font.displayName}")
        }
    }

    // --- Core Multilayer Cutting, Trimming, Reordering, Duplicate, Delete ---

    fun splitSelectedAtPlayhead() {
        pausePlayback()
        val state = _uiState.value
        val playhead = state.playheadMs
        val minPiece = 250L

        when (val sel = state.selection) {
            is SelectedItem.MainClipItem -> {
                if (state.timeline.videoTrackLocked) {
                    _feedback.tryEmit("Unlock V1 Video track to split")
                    return
                }
                val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == sel.clipId }
                if (range == null || playhead <= range.startMs + minPiece || playhead >= range.endMs - minPiece) {
                    _feedback.tryEmit("Move playhead inside the clip to split")
                    return
                }
                splitMainClipRange(range.index, playhead - range.startMs)
            }
            is SelectedItem.OverlayItem -> {
                if (state.timeline.overlayTrackLocked) {
                    _feedback.tryEmit("Unlock Titles & Overlays track to split")
                    return
                }
                val overlay = state.timeline.overlays.firstOrNull { it.id == sel.overlayId }
                if (overlay == null || playhead <= overlay.startTimeMs + minPiece || playhead >= overlay.endTimeMs - minPiece) {
                    _feedback.tryEmit("Move playhead inside the overlay to split")
                    return
                }
                val offsetIntoOverlay = playhead - overlay.startTimeMs
                val left = overlay.copy(durationMs = offsetIntoOverlay)
                val right = overlay.copy(
                    id = UUID.randomUUID().toString(),
                    startTimeMs = playhead,
                    durationMs = overlay.endTimeMs - playhead,
                    trimStartMs = if (overlay.type == OverlayType.VIDEO) {
                        (overlay.trimStartMs + offsetIntoOverlay).coerceAtMost(overlay.sourceDurationMs)
                    } else overlay.trimStartMs
                )
                dispatchCommand(
                    command = SplitOverlayCommand(overlay, left, right),
                    newSelection = SelectedItem.OverlayItem(right.id)
                )
                _feedback.tryEmit("Split overlay layer")
            }
            is SelectedItem.AudioItem -> {
                if (state.timeline.audioTrackLocked) {
                    _feedback.tryEmit("Unlock A1 Audio track to split")
                    return
                }
                val clip = state.timeline.audioClips.firstOrNull { it.id == sel.audioId }
                if (clip == null || playhead <= clip.startTimeMs + minPiece || playhead >= clip.endTimeMs - minPiece) {
                    _feedback.tryEmit("Move playhead inside the audio clip to split")
                    return
                }
                val cutSource = clip.trimStartMs + (playhead - clip.startTimeMs)
                val left = clip.copy(trimEndMs = cutSource)
                val right = clip.copy(
                    id = UUID.randomUUID().toString(),
                    startTimeMs = playhead,
                    trimStartMs = cutSource
                )
                dispatchCommand(
                    command = SplitAudioClipCommand(clip, left, right),
                    newSelection = SelectedItem.AudioItem(right.id)
                )
                _feedback.tryEmit("Split audio track")
            }
            else -> {
                if (state.timeline.videoTrackLocked) {
                    _feedback.tryEmit("Unlock V1 Video track to split")
                    return
                }
                val range = state.timeline.mainClipAt(playhead)
                if (range == null || playhead <= range.startMs + minPiece || playhead >= range.endMs - minPiece) {
                    _feedback.tryEmit("Position playhead inside a clip to cut")
                    return
                }
                splitMainClipRange(range.index, playhead - range.startMs)
            }
        }
    }

    /**
     * One-tap Razor All Tracks: splits every unlocked V1 clip, title/overlay, audio clip,
     * caption, and FX layer crossing the playhead in a single undoable step.
     */
    fun splitAllTracksAtPlayhead() {
        pausePlayback()
        val state = _uiState.value
        val playhead = state.playheadMs
        val result = MultiTrackSyncEngine.splitAllUnlockedAtPlayhead(
            timeline = state.timeline,
            playheadMs = playhead
        )
        if (result.cutCount == 0) {
            _feedback.tryEmit("Move playhead inside unlocked clips to cut all tracks")
            return
        }
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(timeline = result.timeline)
        dispatchCommand(
            command = TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Split All Tracks (${result.cutCount} cuts)",
                category = CommandCategory.CUT
            ),
            newSelection = result.rightMainClipId?.let { SelectedItem.MainClipItem(it) } ?: state.selection
        )
        _feedback.tryEmit("Cut ${result.cutCount} unlocked track${if (result.cutCount == 1) "" else "s"} at playhead")
    }

    private fun splitMainClipRange(index: Int, offsetIntoClipMs: Long) {
        val clip = _uiState.value.timeline.mainClips.getOrNull(index) ?: return
        val cutSourceMs = (clip.trimStartMs + (offsetIntoClipMs * clip.safeSpeed).toLong())
            .coerceIn(clip.trimStartMs + 100L, (clip.trimEndMs - 100L).coerceAtLeast(clip.trimStartMs + 100L))
        val leftKfs = clip.keyframes.filter { it.timeOffsetMs <= offsetIntoClipMs }
        val rightKfs = clip.keyframes
            .filter { it.timeOffsetMs > offsetIntoClipMs }
            .map { it.copy(id = UUID.randomUUID().toString(), timeOffsetMs = it.timeOffsetMs - offsetIntoClipMs) }
        val left = clip.copy(
            trimEndMs = cutSourceMs,
            transitionToNext = TransitionSpec(TransitionType.NONE, 600L),
            keyframes = leftKfs
        )
        val right = clip.copy(
            id = UUID.randomUUID().toString(),
            trimStartMs = cutSourceMs,
            incomingTransition = TransitionSpec(),
            transitionToNext = clip.transitionToNext,
            keyframes = rightKfs
        )
        dispatchCommand(
            command = SplitMainClipCommand(
                clipIndex = index,
                originalClip = clip,
                leftClip = left,
                rightClip = right,
                label = "Split ${clip.displayName}"
            ),
            newSelection = SelectedItem.MainClipItem(right.id)
        )
        _feedback.tryEmit("Clip cut at playhead")
    }

    fun trimMainClip(clipId: String, deltaStartMs: Long, deltaEndMs: Long) {
        val state = _uiState.value
        if (state.timeline.videoTrackLocked) {
            _feedback.tryEmit("Unlock V1 Video track to trim")
            return
        }
        val clips = state.timeline.mainClips
        val idx = clips.indexOfFirst { it.id == clipId }
        if (idx < 0) return
        val clip = clips[idx]
        val maxEnd = if (clip.mediaType == MainMediaType.IMAGE) 30_000L else clip.sourceDurationMs
        val newStart = (clip.trimStartMs + deltaStartMs)
            .coerceIn(0L, (clip.trimEndMs - 300L).coerceAtLeast(0L))
        val newEnd = (clip.trimEndMs + deltaEndMs)
            .coerceIn((newStart + 300L).coerceAtMost(maxEnd), maxEnd)
        val updatedClip = clip.copy(trimStartMs = newStart, trimEndMs = newEnd)
        val deltaTimelineMs = updatedClip.durationMs - clip.durationMs

        if (state.timeline.rippleSyncEnabled && deltaTimelineMs != 0L) {
            val clipStartOnTimeline = clips.take(idx).sumOf { it.durationMs }
            val oldClipEndOnTimeline = clipStartOnTimeline + clip.durationMs
            val pivotMs = if (deltaStartMs != 0L && deltaEndMs == 0L) {
                if (deltaTimelineMs < 0L) clipStartOnTimeline + (-deltaTimelineMs) else clipStartOnTimeline
            } else {
                oldClipEndOnTimeline
            }
            val beforeDoc = state.toDocumentState()
            val updatedMain = clips.toMutableList().apply { set(idx, updatedClip) }
            val syncedTimeline = MultiTrackSyncEngine.applyV1RippleDelta(
                timeline = state.timeline.copy(mainClips = updatedMain),
                pivotMs = pivotMs,
                deltaMs = deltaTimelineMs
            )
            dispatchCommand(
                TimelineSnapshotCommand(
                    beforeDocument = beforeDoc,
                    afterDocument = beforeDoc.copy(timeline = syncedTimeline),
                    label = "Sync Trim ${clip.displayName}",
                    category = CommandCategory.TRIM,
                    mergeKey = "trim_main_$clipId"
                )
            )
        } else {
            dispatchCommand(
                TrimMainClipCommand(
                    clipId = clipId,
                    beforeTrimStartMs = clip.trimStartMs,
                    beforeTrimEndMs = clip.trimEndMs,
                    afterTrimStartMs = newStart,
                    afterTrimEndMs = newEnd,
                    label = "Trim ${clip.displayName}"
                )
            )
        }
    }

    fun trimMainClipToPlayhead(trimStart: Boolean) {
        val state = _uiState.value
        val sel = state.selection as? SelectedItem.MainClipItem ?: return
        val clips = state.timeline.mainClips
        val idx = clips.indexOfFirst { it.id == sel.clipId }
        if (idx < 0) return
        val clip = clips[idx]
        val clipStartOnTimeline = clips.take(idx).sumOf { it.durationMs }
        val clipEndOnTimeline = clipStartOnTimeline + clip.durationMs
        val playhead = state.playheadMs
        if (playhead <= clipStartOnTimeline + 150L || playhead >= clipEndOnTimeline - 150L) {
            _feedback.tryEmit("Move playhead inside ${clip.displayName} to trim")
            return
        }
        val speed = clip.safeSpeed
        historyManager.breakCoalescing()
        if (trimStart) {
            val deltaTimelineMs = playhead - clipStartOnTimeline
            val deltaSourceMs = (deltaTimelineMs * speed).toLong()
            trimMainClip(clip.id, deltaStartMs = deltaSourceMs, deltaEndMs = 0L)
            _feedback.tryEmit(
                if (state.timeline.rippleSyncEnabled) "Ripple-trimmed In to playhead (synced)"
                else "Trimmed In-point to playhead"
            )
        } else {
            val deltaTimelineMs = clipEndOnTimeline - playhead
            val deltaSourceMs = (deltaTimelineMs * speed).toLong()
            trimMainClip(clip.id, deltaStartMs = 0L, deltaEndMs = -deltaSourceMs)
            _feedback.tryEmit(
                if (state.timeline.rippleSyncEnabled) "Ripple-trimmed Out to playhead (synced)"
                else "Trimmed Out-point to playhead"
            )
        }
        historyManager.breakCoalescing()
    }

    fun trimOverlayTiming(overlayId: String, newStartMs: Long, newDurationMs: Long) {
        if (_uiState.value.timeline.overlayTrackLocked) {
            _feedback.tryEmit("Unlock Titles & Overlays track to move or trim")
            return
        }
        val layer = _uiState.value.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val clampedStart = newStartMs.coerceAtLeast(0L)
        val clampedDur = newDurationMs.coerceIn(300L, 120_000L)
        val isPureMove = clampedDur == layer.durationMs && clampedStart != layer.startTimeMs
        dispatchCommand(
            TrimOverlayTimingCommand(
                overlayId = overlayId,
                beforeStartMs = layer.startTimeMs,
                beforeDurationMs = layer.durationMs,
                afterStartMs = clampedStart,
                afterDurationMs = clampedDur,
                label = if (isPureMove) "Move Overlay on Timeline" else "Trim Overlay Timing",
                category = if (isPureMove) CommandCategory.MOVE else CommandCategory.TRIM
            )
        )
    }

    fun trimAudioClip(audioId: String, deltaTimelineStartMs: Long, deltaTrimStartMs: Long, deltaTrimEndMs: Long) {
        if (_uiState.value.timeline.audioTrackLocked) {
            _feedback.tryEmit("Unlock A1 Audio track to trim")
            return
        }
        val clip = _uiState.value.timeline.audioClips.firstOrNull { it.id == audioId } ?: return
        val shiftedStart = (clip.startTimeMs + deltaTimelineStartMs).coerceAtLeast(0L)
        val newTrimStart = (clip.trimStartMs + deltaTrimStartMs)
            .coerceIn(0L, (clip.trimEndMs - 300L).coerceAtLeast(0L))
        val newTrimEnd = (clip.trimEndMs + deltaTrimEndMs)
            .coerceIn((newTrimStart + 300L).coerceAtMost(clip.sourceDurationMs), clip.sourceDurationMs)
        val isPureMove = deltaTrimStartMs == 0L && deltaTrimEndMs == 0L
        dispatchCommand(
            TrimAudioClipCommand(
                audioId = audioId,
                beforeStartTimeMs = clip.startTimeMs,
                beforeTrimStartMs = clip.trimStartMs,
                beforeTrimEndMs = clip.trimEndMs,
                afterStartTimeMs = shiftedStart,
                afterTrimStartMs = newTrimStart,
                afterTrimEndMs = newTrimEnd,
                label = if (isPureMove) "Move Audio Track" else "Trim Audio Track",
                category = if (isPureMove) CommandCategory.MOVE else CommandCategory.TRIM
            )
        )
    }

    fun duplicateSelected() {
        val state = _uiState.value
        when (val sel = state.selection) {
            is SelectedItem.MainClipItem -> {
                val clips = state.timeline.mainClips
                val idx = clips.indexOfFirst { it.id == sel.clipId }
                if (idx < 0) return
                val dup = clips[idx].copy(id = UUID.randomUUID().toString())
                if (state.timeline.rippleSyncEnabled) {
                    val pivotMs = clips.take(idx + 1).sumOf { it.durationMs }
                    val beforeDoc = state.toDocumentState()
                    val nextMain = clips.toMutableList().apply { add(idx + 1, dup) }
                    val synced = MultiTrackSyncEngine.applyV1RippleDelta(
                        timeline = state.timeline.copy(mainClips = nextMain),
                        pivotMs = pivotMs,
                        deltaMs = dup.durationMs
                    )
                    dispatchCommand(
                        command = TimelineSnapshotCommand(
                            beforeDocument = beforeDoc,
                            afterDocument = beforeDoc.copy(timeline = synced),
                            label = "Duplicate ${dup.displayName} (Synced)",
                            category = CommandCategory.MEDIA
                        ),
                        newSelection = SelectedItem.MainClipItem(dup.id)
                    )
                    _feedback.tryEmit("Duplicated clip & synced downstream tracks")
                } else {
                    dispatchCommand(
                        command = DuplicateMainClipCommand(idx + 1, dup, "Duplicate ${dup.displayName}"),
                        newSelection = SelectedItem.MainClipItem(dup.id)
                    )
                    _feedback.tryEmit("Duplicated clip")
                }
            }
            is SelectedItem.OverlayItem -> {
                val layer = state.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
                val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
                val dup = layer.copy(
                    id = UUID.randomUUID().toString(),
                    zIndex = nextZ,
                    offsetX = (layer.offsetX + 0.04f).coerceIn(-0.45f, 0.45f),
                    offsetY = (layer.offsetY + 0.04f).coerceIn(-0.45f, 0.45f)
                )
                dispatchCommand(
                    command = AddOverlayCommand(dup, "Duplicate Overlay"),
                    newSelection = SelectedItem.OverlayItem(dup.id)
                )
                _feedback.tryEmit("Duplicated overlay")
            }
            is SelectedItem.AudioItem -> {
                val clip = state.timeline.audioClips.firstOrNull { it.id == sel.audioId } ?: return
                val dup = clip.copy(
                    id = UUID.randomUUID().toString(),
                    startTimeMs = clip.endTimeMs
                )
                dispatchCommand(
                    command = AddAudioClipCommand(dup, "Duplicate Audio"),
                    newSelection = SelectedItem.AudioItem(dup.id)
                )
                _feedback.tryEmit("Duplicated audio clip")
            }
            is SelectedItem.FxItem -> {
                val fx = state.timeline.fxLayers.firstOrNull { it.id == sel.fxId } ?: return
                val dup = fx.copy(
                    id = UUID.randomUUID().toString(),
                    centerX = (fx.centerX + 0.06f).coerceIn(0.15f, 0.85f),
                    centerY = (fx.centerY + 0.06f).coerceIn(0.15f, 0.85f)
                )
                dispatchCommand(
                    command = AddFxLayerCommand(dup, "Duplicate ${fx.type.displayName} FX"),
                    newSelection = SelectedItem.FxItem(dup.id),
                    newInspector = InspectorTab.VISUAL_FX
                )
                _feedback.tryEmit("Duplicated ${fx.type.displayName} FX")
            }
            else -> Unit
        }
    }

    fun deleteSelected() {
        pausePlayback()
        val state = _uiState.value
        val timeline = state.timeline
        when (val sel = state.selection) {
            is SelectedItem.MainClipItem -> {
                if (timeline.videoTrackLocked) {
                    _feedback.tryEmit("Unlock V1 Video track to delete")
                    return
                }
                val clips = timeline.mainClips
                val idx = clips.indexOfFirst { it.id == sel.clipId }
                if (idx < 0) return
                if (timeline.rippleSyncEnabled) {
                    val beforeDoc = state.toDocumentState()
                    val synced = MultiTrackSyncEngine.deleteMainClipSynced(timeline, idx)
                    dispatchCommand(
                        command = TimelineSnapshotCommand(
                            beforeDocument = beforeDoc,
                            afterDocument = beforeDoc.copy(timeline = synced),
                            label = "Ripple Delete ${clips[idx].displayName}",
                            category = CommandCategory.CUT
                        ),
                        newSelection = SelectedItem.None,
                        newInspector = InspectorTab.NONE
                    )
                    _feedback.tryEmit("Ripple-deleted clip & kept tracks in sync")
                } else {
                    dispatchCommand(
                        command = DeleteMainClipCommand(idx, clips[idx], "Delete ${clips[idx].displayName}"),
                        newSelection = SelectedItem.None,
                        newInspector = InspectorTab.NONE
                    )
                    _feedback.tryEmit("Removed clip")
                }
            }
            is SelectedItem.OverlayItem -> {
                if (timeline.overlayTrackLocked) {
                    _feedback.tryEmit("Unlock Titles & Overlays track to delete")
                    return
                }
                val overlays = timeline.overlays
                val idx = overlays.indexOfFirst { it.id == sel.overlayId }
                if (idx < 0) return
                dispatchCommand(
                    command = DeleteOverlayCommand(idx, overlays[idx], "Delete Overlay"),
                    newSelection = SelectedItem.None,
                    newInspector = InspectorTab.NONE
                )
                _feedback.tryEmit("Removed overlay")
            }
            is SelectedItem.AudioItem -> {
                if (timeline.audioTrackLocked) {
                    _feedback.tryEmit("Unlock A1 Audio track to delete")
                    return
                }
                val audios = timeline.audioClips
                val idx = audios.indexOfFirst { it.id == sel.audioId }
                if (idx < 0) return
                dispatchCommand(
                    command = DeleteAudioClipCommand(idx, audios[idx], "Delete ${audios[idx].displayName}"),
                    newSelection = SelectedItem.None,
                    newInspector = InspectorTab.NONE
                )
                _feedback.tryEmit("Removed audio track")
            }
            is SelectedItem.CaptionItem -> {
                val caption = _uiState.value.timeline.captions.firstOrNull { it.id == sel.captionId } ?: return
                dispatchCommand(
                    command = DeleteCaptionCommand(caption),
                    newSelection = SelectedItem.None,
                    newInspector = InspectorTab.CAPTIONS
                )
                _feedback.tryEmit("Removed caption")
            }
            is SelectedItem.FxItem -> {
                val fx = _uiState.value.timeline.fxLayers.firstOrNull { it.id == sel.fxId } ?: return
                dispatchCommand(
                    command = DeleteFxLayerCommand(fx),
                    newSelection = SelectedItem.None,
                    newInspector = InspectorTab.VISUAL_FX
                )
                _feedback.tryEmit("Removed ${fx.type.displayName} FX")
            }
            else -> Unit
        }
    }

    fun reorderMainClip(clipId: String, moveLeft: Boolean) {
        val clips = _uiState.value.timeline.mainClips
        val idx = clips.indexOfFirst { it.id == clipId }
        val target = if (moveLeft) idx - 1 else idx + 1
        if (idx < 0 || target !in clips.indices) return
        dispatchCommand(
            ReorderMainClipCommand(
                fromIndex = idx,
                toIndex = target,
                label = if (moveLeft) "Move Clip Left" else "Move Clip Right"
            )
        )
    }

    fun reorderOverlayZ(overlayId: String, bringForward: Boolean) {
        val sorted = _uiState.value.timeline.overlays.sortedBy { it.zIndex }.toMutableList()
        val idx = sorted.indexOfFirst { it.id == overlayId }
        val target = if (bringForward) idx + 1 else idx - 1
        if (idx < 0 || target !in sorted.indices) return
        val beforeMap = sorted.associate { it.id to it.zIndex }
        val item = sorted.removeAt(idx)
        sorted.add(target, item)
        val afterMap = sorted.mapIndexed { i, layer -> layer.id to (i + 1) }.toMap()
        dispatchCommand(
            ReorderOverlayZCommand(
                beforeZMap = beforeMap,
                afterZMap = afterMap,
                label = if (bringForward) "Bring Overlay Forward" else "Send Overlay Backward"
            )
        )
    }

    // --- Interactive Touch Transform for Overlays (Drag, Pinch-Scale, Rotate) ---

    fun beginOverlayGesture(overlayId: String? = null) {
        val id = overlayId ?: (_uiState.value.selection as? SelectedItem.OverlayItem)?.overlayId ?: return
        if (activeGestureOverlayId == null) {
            val layer = _uiState.value.timeline.overlays.firstOrNull { it.id == id } ?: return
            activeGestureOverlayId = id
            activeGestureBeforeTransform = OverlayTransformSnapshot(
                offsetX = layer.offsetX,
                offsetY = layer.offsetY,
                scale = layer.scale,
                rotationDegrees = layer.rotationDegrees
            )
        }
    }

    fun transformOverlayLive(
        overlayId: String,
        deltaNormalizedX: Float,
        deltaNormalizedY: Float,
        scaleFactor: Float,
        deltaRotationDeg: Float
    ) {
        if (activeGestureOverlayId == null) {
            beginOverlayGesture(overlayId)
        }
        val beforeLayer = _uiState.value.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val beforeSnap = OverlayTransformSnapshot(
            beforeLayer.offsetX, beforeLayer.offsetY, beforeLayer.scale, beforeLayer.rotationDegrees
        )

        var snapX = false
        var snapY = false
        // Free placement allowing partial off-screen framing up to ±95% of stage dimensions
        var nextX = (beforeLayer.offsetX + deltaNormalizedX).coerceIn(-0.95f, 0.95f)
        var nextY = (beforeLayer.offsetY + deltaNormalizedY).coerceIn(-0.95f, 0.95f)
        if (abs(nextX) < 0.018f && abs(deltaNormalizedX) > 0.0002f) {
            nextX = 0f
            snapX = true
        }
        if (abs(nextY) < 0.018f && abs(deltaNormalizedY) > 0.0002f) {
            nextY = 0f
            snapY = true
        }
        val nextScale = (beforeLayer.scale * scaleFactor).coerceIn(0.25f, 4.0f)
        var nextRot = (beforeLayer.rotationDegrees + deltaRotationDeg) % 360f
        if (nextRot > 180f) nextRot -= 360f
        if (nextRot < -180f) nextRot += 360f
        if (abs(nextRot) < 2.5f && abs(deltaRotationDeg) > 0.01f) {
            nextRot = 0f
        }

        val afterSnap = OverlayTransformSnapshot(nextX, nextY, nextScale, nextRot)
        val cmd = TransformOverlayCommand(
            overlayId = overlayId,
            before = beforeSnap,
            after = afterSnap,
            label = "Transform Overlay"
        )
        // Coalescable TransformOverlayCommand ensures smooth multi-touch gestures produce ONE undo step
        val result = historyManager.execute(cmd, _uiState.value.toDocumentState())
        if (result != null) {
            _uiState.update { state ->
                state.copy(
                    timeline = result.newState.timeline,
                    snapGuideX = snapX,
                    snapGuideY = snapY,
                    history = result.summary
                )
            }
            scheduleAutosave()
        }
    }

    fun endOverlayGesture() {
        activeGestureOverlayId = null
        activeGestureBeforeTransform = null
        historyManager.breakCoalescing()
        _uiState.update { it.copy(snapGuideX = false, snapGuideY = false) }
    }

    fun resetOverlayTransform(overlayId: String) {
        val layer = _uiState.value.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        historyManager.breakCoalescing()
        dispatchCommand(
            TransformOverlayCommand(
                overlayId = overlayId,
                before = OverlayTransformSnapshot(layer.offsetX, layer.offsetY, layer.scale, layer.rotationDegrees),
                after = OverlayTransformSnapshot(0f, 0f, 1f, 0f),
                label = "Reset Overlay Transform"
            )
        )
        historyManager.breakCoalescing()
    }

    // --- Filters, Color Grading, Transitions, Audio Mixer, Text/Image Style ---

    fun updateSelectedFilter(preset: FilterPreset, intensity: Float) {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        val clampedIntensity = intensity.coerceIn(0f, 1f)
        dispatchCommand(
            FilterChangeCommand(
                beforeByClipId = mapOf(targetId to (clip.filterPreset to clip.filterIntensity)),
                afterByClipId = mapOf(targetId to (preset to clampedIntensity)),
                label = "Filter: ${preset.displayName}",
                mergeKey = "filter:$targetId"
            )
        )
    }

    fun applyFilterToAllClips() {
        val source = _uiState.value.selectedMainClip
            ?: _uiState.value.timeline.mainClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        val clips = _uiState.value.timeline.mainClips
        if (clips.isEmpty()) return
        historyManager.breakCoalescing()
        dispatchCommand(
            FilterChangeCommand(
                beforeByClipId = clips.associate { it.id to (it.filterPreset to it.filterIntensity) },
                afterByClipId = clips.associate { it.id to (source.filterPreset to source.filterIntensity) },
                label = "Apply ${source.filterPreset.displayName} to All",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Applied ${source.filterPreset.displayName} to all clips")
    }

    fun updateSelectedColorAdjustments(adjustments: ColorAdjustments) {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        dispatchCommand(
            ColorGradeCommand(
                beforeByClipId = mapOf(targetId to clip.colorAdjustments),
                afterByClipId = mapOf(targetId to adjustments),
                label = "Adjust Color Grade",
                mergeKey = "color_grade:$targetId"
            )
        )
    }

    fun resetSelectedColorAdjustments() {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        historyManager.breakCoalescing()
        dispatchCommand(
            ColorGradeCommand(
                beforeByClipId = mapOf(targetId to clip.colorAdjustments),
                afterByClipId = mapOf(targetId to ColorAdjustments()),
                label = "Reset Color Grade",
                mergeKey = null
            )
        )
    }

    fun applyColorAdjustmentsToAllClips() {
        val source = _uiState.value.selectedMainClip
            ?: _uiState.value.timeline.mainClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        val clips = _uiState.value.timeline.mainClips
        if (clips.isEmpty()) return
        historyManager.breakCoalescing()
        dispatchCommand(
            ColorGradeCommand(
                beforeByClipId = clips.associate { it.id to it.colorAdjustments },
                afterByClipId = clips.associate { it.id to source.colorAdjustments },
                label = "Apply Color Grade to All",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Applied color grade to all clips")
    }

    fun updateTransition(
        afterClipId: String,
        type: TransitionType,
        durationMs: Long,
        easing: TransitionEasing? = null
    ) {
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == afterClipId } ?: return
        val resolvedEasing = easing ?: clip.transitionToNext.easing
        val nextSpec = TransitionSpec(
            type = type,
            durationMs = durationMs.coerceIn(200L, 2000L),
            easing = resolvedEasing
        )
        dispatchCommand(
            TransitionChangeCommand(
                afterClipId = afterClipId,
                beforeSpec = clip.transitionToNext,
                afterSpec = nextSpec,
                label = "Transition: ${type.displayName}"
            )
        )
    }

    fun updateIncomingTransition(
        clipId: String,
        type: TransitionType,
        durationMs: Long,
        easing: TransitionEasing? = null
    ) {
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        val resolvedEasing = easing ?: clip.incomingTransition.easing
        val nextSpec = TransitionSpec(
            type = type,
            durationMs = durationMs.coerceIn(200L, 2000L),
            easing = resolvedEasing
        )
        dispatchCommand(
            IncomingTransitionChangeCommand(
                clipId = clipId,
                beforeSpec = clip.incomingTransition,
                afterSpec = nextSpec,
                label = "Opening/Incoming: ${type.displayName}"
            )
        )
    }

    fun applyTransitionToAllCuts(
        type: TransitionType,
        durationMs: Long,
        easing: TransitionEasing = TransitionEasing.EASE_IN_OUT
    ) {
        val seamClips = _uiState.value.timeline.mainClips.dropLast(1)
        if (seamClips.isEmpty()) return
        val nextSpec = TransitionSpec(
            type = type,
            durationMs = durationMs.coerceIn(200L, 2000L),
            easing = easing
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            BatchTransitionChangeCommand(
                beforeByClipId = seamClips.associate { it.id to it.transitionToNext },
                afterByClipId = seamClips.associate { it.id to nextSpec },
                label = "Apply ${type.displayName} to All Cuts"
            )
        )
        _feedback.tryEmit("Applied ${type.displayName} (${easing.displayName}) to all ${seamClips.size} cuts")
    }

    fun clearAllTransitions() {
        val clips = _uiState.value.timeline.mainClips
        if (clips.isEmpty()) return
        val hasAny = clips.any {
            it.transitionToNext.type != TransitionType.NONE || it.incomingTransition.type != TransitionType.NONE
        }
        if (!hasAny) return
        historyManager.breakCoalescing()
        val noneSpec = TransitionSpec()
        dispatchCommand(
            BatchTransitionChangeCommand(
                beforeByClipId = clips.associate { it.id to it.transitionToNext },
                afterByClipId = clips.associate { it.id to noneSpec },
                label = "Clear All Transitions",
                beforeIncomingByClipId = clips.associate { it.id to it.incomingTransition },
                afterIncomingByClipId = clips.associate { it.id to noneSpec }
            )
        )
        _feedback.tryEmit("Cleared all timeline transitions")
    }

    fun previewTransitionSeam(afterClipId: String) {
        val state = _uiState.value
        val ranges = state.timeline.mainClipRanges()
        val idx = ranges.indexOfFirst { it.clip.id == afterClipId }
        if (idx < 0) return
        val range = ranges[idx]
        val startMs = if (idx < ranges.lastIndex) {
            val resolved = com.example.model.resolveSeamTransition(range.clip, ranges[idx + 1].clip)
            val halfDur = ((resolved?.clampedDurationMs ?: range.clip.transitionToNext.durationMs) / 2L).coerceAtLeast(250L)
            (range.endMs - halfDur - 350L).coerceAtLeast(0L)
        } else {
            val opening = com.example.model.resolveOpeningTransition(ranges.first().clip)
            if (opening != null) 0L else (range.startMs).coerceAtLeast(0L)
        }
        _uiState.update {
            it.copy(
                playheadMs = startMs,
                seekNonce = it.seekNonce + 1L,
                isPlaying = true
            )
        }
        startPlaybackTicker()
    }

    // --- Keyframe Motion Animation (Position, Scale, Rotation) ---

    fun updateClipTransformAtPlayhead(transform: ClipTransform) {
        val state = _uiState.value
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val clamped = ClipTransform(
            offsetX = transform.offsetX.coerceIn(-1f, 1f),
            offsetY = transform.offsetY.coerceIn(-1f, 1f),
            scale = transform.scale.coerceIn(0.25f, 3.0f),
            rotationDegrees = transform.rotationDegrees.coerceIn(-180f, 180f),
            opacity = transform.opacity.coerceIn(0f, 1f)
        )

        if (clip.keyframes.isEmpty()) {
            dispatchCommand(
                ClipKeyframesCommand(
                    clipId = clip.id,
                    beforeBaseTransform = clip.baseTransform,
                    beforeKeyframes = clip.keyframes,
                    afterBaseTransform = clamped,
                    afterKeyframes = clip.keyframes,
                    label = "Transform ${clip.displayName}",
                    mergeKey = "keyframes_base:${clip.id}"
                )
            )
        } else {
            val near = KeyframeEvaluator.findKeyframeNear(clip, localMs, toleranceMs = 90L)
            val updatedKfs = if (near != null) {
                clip.keyframes.map {
                    if (it.id == near.id) {
                        it.copy(
                            offsetX = clamped.offsetX,
                            offsetY = clamped.offsetY,
                            scale = clamped.scale,
                            rotationDegrees = clamped.rotationDegrees,
                            opacity = clamped.opacity
                        )
                    } else it
                }
            } else {
                (clip.keyframes + TransformKeyframe(
                    timeOffsetMs = localMs,
                    offsetX = clamped.offsetX,
                    offsetY = clamped.offsetY,
                    scale = clamped.scale,
                    rotationDegrees = clamped.rotationDegrees,
                    opacity = clamped.opacity
                )).sortedBy { it.timeOffsetMs }
            }
            dispatchCommand(
                ClipKeyframesCommand(
                    clipId = clip.id,
                    beforeBaseTransform = clip.baseTransform,
                    beforeKeyframes = clip.keyframes,
                    afterBaseTransform = clip.baseTransform,
                    afterKeyframes = updatedKfs,
                    label = "Animate Keyframe",
                    mergeKey = "keyframes_at:${clip.id}:${near?.id ?: localMs}"
                )
            )
        }
    }

    fun toggleKeyframeAtPlayhead() {
        pausePlayback()
        val state = _uiState.value
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val existing = KeyframeEvaluator.findKeyframeNear(clip, localMs, toleranceMs = 90L)
        historyManager.breakCoalescing()

        if (existing != null) {
            val remaining = clip.keyframes.filterNot { it.id == existing.id }
            dispatchCommand(
                ClipKeyframesCommand(
                    clipId = clip.id,
                    beforeBaseTransform = clip.baseTransform,
                    beforeKeyframes = clip.keyframes,
                    afterBaseTransform = clip.baseTransform,
                    afterKeyframes = remaining,
                    label = "Remove Keyframe",
                    mergeKey = null
                )
            )
            _feedback.tryEmit("Removed keyframe")
        } else {
            val eval = KeyframeEvaluator.evaluate(clip, localMs)
            val added = TransformKeyframe(
                timeOffsetMs = localMs,
                offsetX = eval.offsetX,
                offsetY = eval.offsetY,
                scale = eval.scale,
                rotationDegrees = eval.rotationDegrees,
                opacity = eval.opacity
            )
            val nextKfs = (clip.keyframes + added).sortedBy { it.timeOffsetMs }
            dispatchCommand(
                ClipKeyframesCommand(
                    clipId = clip.id,
                    beforeBaseTransform = clip.baseTransform,
                    beforeKeyframes = clip.keyframes,
                    afterBaseTransform = clip.baseTransform,
                    afterKeyframes = nextKfs,
                    label = "Add Keyframe (${String.format("%.2fs", localMs / 1000f)})",
                    mergeKey = null
                )
            )
            _feedback.tryEmit("Added keyframe at ${String.format("%.2fs", localMs / 1000f)}")
        }
    }

    fun placeKeyframeAtLocalMs(localMs: Long) {
        pausePlayback()
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null) {
            val clamped = localMs.coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
            val existing = KeyframeEvaluator.findKeyframeNearList(selOverlay.keyframes, clamped, toleranceMs = 90L)
            if (existing != null) {
                seekTo(selOverlay.startTimeMs + existing.timeOffsetMs)
                return
            }
            val eval = KeyframeEvaluator.evaluateOverlay(selOverlay, selOverlay.startTimeMs + clamped)
            val added = TransformKeyframe(
                timeOffsetMs = clamped,
                offsetX = eval.offsetX,
                offsetY = eval.offsetY,
                scale = eval.scale,
                rotationDegrees = eval.rotationDegrees,
                opacity = eval.opacity
            )
            val updated = selOverlay.copy(keyframes = (selOverlay.keyframes + added).sortedBy { it.timeOffsetMs })
            historyManager.breakCoalescing()
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = updated,
                    label = "Add Layer Keyframe (${String.format("%.2fs", clamped / 1000f)})",
                    mergeKey = null
                )
            )
            seekTo(selOverlay.startTimeMs + clamped)
            _feedback.tryEmit("Placed layer keyframe at ${String.format("%.2fs", clamped / 1000f)}")
            return
        }

        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        val clamped = localMs.coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        val existing = KeyframeEvaluator.findKeyframeNear(clip, clamped, toleranceMs = 90L)
        if (existing != null) {
            seekTo(range.startMs + existing.timeOffsetMs)
            return
        }
        val eval = KeyframeEvaluator.evaluate(clip, clamped)
        val added = TransformKeyframe(
            timeOffsetMs = clamped,
            offsetX = eval.offsetX,
            offsetY = eval.offsetY,
            scale = eval.scale,
            rotationDegrees = eval.rotationDegrees,
            opacity = eval.opacity
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = clip.baseTransform,
                afterKeyframes = (clip.keyframes + added).sortedBy { it.timeOffsetMs },
                label = "Add Keyframe (${String.format("%.2fs", clamped / 1000f)})",
                mergeKey = null
            )
        )
        seekTo(range.startMs + clamped)
        _feedback.tryEmit("Placed keyframe at ${String.format("%.2fs", clamped / 1000f)}")
    }

    fun moveKeyframeToLocalMs(keyframeId: String, newLocalMs: Long) {
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null) {
            val moved = KeyframeEvaluator.moveKeyframeInList(
                keyframes = selOverlay.keyframes,
                keyframeId = keyframeId,
                newTimeOffsetMs = newLocalMs,
                durationMs = selOverlay.durationMs
            )
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(keyframes = moved),
                    label = "Retime Layer Keyframe",
                    mergeKey = "move_overlay_kf:${selOverlay.id}:$keyframeId"
                )
            )
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val clip = state.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        val moved = KeyframeEvaluator.moveKeyframeInList(
            keyframes = clip.keyframes,
            keyframeId = keyframeId,
            newTimeOffsetMs = newLocalMs,
            durationMs = clip.durationMs
        )
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = clip.baseTransform,
                afterKeyframes = moved,
                label = "Retime Keyframe",
                mergeKey = "move_clip_kf:${clip.id}:$keyframeId"
            )
        )
    }

    fun updateOverlayTransformAtPlayhead(transform: ClipTransform) {
        val state = _uiState.value
        val selOverlay = state.selectedOverlay ?: return
        val localMs = (state.playheadMs - selOverlay.startTimeMs).coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
        val clamped = transform.copy(
            offsetX = transform.offsetX.coerceIn(-1f, 1f),
            offsetY = transform.offsetY.coerceIn(-1f, 1f),
            scale = transform.scale.coerceIn(0.25f, 3.0f),
            rotationDegrees = transform.rotationDegrees.coerceIn(-180f, 180f),
            opacity = transform.opacity.coerceIn(0f, 1f)
        )
        if (selOverlay.keyframes.isEmpty()) {
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(
                        offsetX = clamped.offsetX,
                        offsetY = clamped.offsetY,
                        scale = clamped.scale,
                        rotationDegrees = clamped.rotationDegrees,
                        opacity = clamped.opacity
                    ),
                    label = "Transform Layer",
                    mergeKey = "overlay_base_kf:${selOverlay.id}"
                )
            )
        } else {
            val near = KeyframeEvaluator.findKeyframeNearList(selOverlay.keyframes, localMs, toleranceMs = 90L)
            val updatedKfs = if (near != null) {
                selOverlay.keyframes.map {
                    if (it.id == near.id) {
                        it.copy(
                            offsetX = clamped.offsetX,
                            offsetY = clamped.offsetY,
                            scale = clamped.scale,
                            rotationDegrees = clamped.rotationDegrees,
                            opacity = clamped.opacity
                        )
                    } else it
                }
            } else {
                (selOverlay.keyframes + TransformKeyframe(
                    timeOffsetMs = localMs,
                    offsetX = clamped.offsetX,
                    offsetY = clamped.offsetY,
                    scale = clamped.scale,
                    rotationDegrees = clamped.rotationDegrees,
                    opacity = clamped.opacity
                )).sortedBy { it.timeOffsetMs }
            }
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(keyframes = updatedKfs),
                    label = "Animate Layer Keyframe",
                    mergeKey = "overlay_kf_at:${selOverlay.id}:${near?.id ?: localMs}"
                )
            )
        }
    }

    fun toggleSelectedLayerKeyframeAtPlayhead() {
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null) {
            pausePlayback()
            val localMs = (state.playheadMs - selOverlay.startTimeMs).coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
            val existing = KeyframeEvaluator.findKeyframeNearList(selOverlay.keyframes, localMs, toleranceMs = 90L)
            historyManager.breakCoalescing()
            if (existing != null) {
                dispatchCommand(
                    OverlayPropertyCommand(
                        overlayId = selOverlay.id,
                        before = selOverlay,
                        after = selOverlay.copy(keyframes = selOverlay.keyframes.filterNot { it.id == existing.id }),
                        label = "Remove Layer Keyframe",
                        mergeKey = null
                    )
                )
                _feedback.tryEmit("Removed layer keyframe")
            } else {
                placeKeyframeAtLocalMs(localMs)
            }
        } else {
            toggleKeyframeAtPlayhead()
        }
    }

    fun updateActiveKeyframeEasing(easing: KeyframeEasing) {
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null && selOverlay.keyframes.isNotEmpty()) {
            val localMs = (state.playheadMs - selOverlay.startTimeMs).coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
            val targetKf = KeyframeEvaluator.findKeyframeNearList(selOverlay.keyframes, localMs, toleranceMs = 90L)
                ?: selOverlay.keyframes.sortedBy { it.timeOffsetMs }.lastOrNull { it.timeOffsetMs <= localMs }
                ?: selOverlay.keyframes.first()
            val updated = selOverlay.keyframes.map { if (it.id == targetKf.id) it.copy(easing = easing) else it }
            historyManager.breakCoalescing()
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(keyframes = updated),
                    label = "Layer Easing: ${easing.displayName}",
                    mergeKey = null
                )
            )
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        if (clip.keyframes.isEmpty()) return
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val targetKf = KeyframeEvaluator.findKeyframeNear(clip, localMs, toleranceMs = 90L)
            ?: clip.keyframes.sortedBy { it.timeOffsetMs }.lastOrNull { it.timeOffsetMs <= localMs }
            ?: clip.keyframes.first()
        val updated = clip.keyframes.map { if (it.id == targetKf.id) it.copy(easing = easing) else it }
        historyManager.breakCoalescing()
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = clip.baseTransform,
                afterKeyframes = updated,
                label = "Easing: ${easing.displayName}",
                mergeKey = null
            )
        )
    }

    fun updateActiveKeyframeBezierHandles(x1: Float, y1: Float, x2: Float, y2: Float) {
        val cx1 = x1.coerceIn(0f, 1f)
        val cy1 = y1.coerceIn(-0.5f, 1.5f)
        val cx2 = x2.coerceIn(0f, 1f)
        val cy2 = y2.coerceIn(-0.5f, 1.5f)
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null && selOverlay.keyframes.isNotEmpty()) {
            val localMs = (state.playheadMs - selOverlay.startTimeMs).coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
            val targetKf = KeyframeEvaluator.findKeyframeNearList(selOverlay.keyframes, localMs, toleranceMs = 90L)
                ?: selOverlay.keyframes.sortedBy { it.timeOffsetMs }.lastOrNull { it.timeOffsetMs <= localMs }
                ?: selOverlay.keyframes.first()
            val updated = selOverlay.keyframes.map {
                if (it.id == targetKf.id) {
                    it.copy(
                        easing = KeyframeEasing.BEZIER,
                        bezierX1 = cx1,
                        bezierY1 = cy1,
                        bezierX2 = cx2,
                        bezierY2 = cy2
                    )
                } else it
            }
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(keyframes = updated),
                    label = "Bezier Curve",
                    mergeKey = "overlay_bezier_${selOverlay.id}_${targetKf.id}"
                )
            )
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        if (clip.keyframes.isEmpty()) return
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val targetKf = KeyframeEvaluator.findKeyframeNear(clip, localMs, toleranceMs = 90L)
            ?: clip.keyframes.sortedBy { it.timeOffsetMs }.lastOrNull { it.timeOffsetMs <= localMs }
            ?: clip.keyframes.first()
        val updated = clip.keyframes.map {
            if (it.id == targetKf.id) {
                it.copy(
                    easing = KeyframeEasing.BEZIER,
                    bezierX1 = cx1,
                    bezierY1 = cy1,
                    bezierX2 = cx2,
                    bezierY2 = cy2
                )
            } else it
        }
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = clip.baseTransform,
                afterKeyframes = updated,
                label = "Bezier Curve",
                mergeKey = "clip_bezier_${clip.id}_${targetKf.id}"
            )
        )
    }

    fun jumpToRelativeKeyframe(next: Boolean) {
        pausePlayback()
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null) {
            val localMs = (state.playheadMs - selOverlay.startTimeMs).coerceIn(0L, selOverlay.durationMs.coerceAtLeast(1L))
            val targetLocal = if (next) {
                KeyframeEvaluator.nextKeyframeTimeMsList(selOverlay.keyframes, localMs)
            } else {
                KeyframeEvaluator.previousKeyframeTimeMsList(selOverlay.keyframes, localMs)
            }
            if (targetLocal != null) seekTo(selOverlay.startTimeMs + targetLocal)
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, range.clip.durationMs)
        val targetLocal = if (next) {
            KeyframeEvaluator.nextKeyframeTimeMs(range.clip, localMs)
        } else {
            KeyframeEvaluator.previousKeyframeTimeMs(range.clip, localMs)
        }
        if (targetLocal != null) {
            seekTo(range.startMs + targetLocal)
        }
    }

    fun applyMotionPreset(preset: MotionPreset) {
        pausePlayback()
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        val endMs = (selOverlay?.durationMs ?: state.timeline.mainClipRanges().firstOrNull { it.clip.id == resolveTargetMainClipId() }?.clip?.durationMs ?: 3000L).coerceAtLeast(300L)
        val kfs = when (preset) {
            MotionPreset.KEN_BURNS_IN -> listOf(
                TransformKeyframe(timeOffsetMs = 0L, scale = 1.0f, easing = KeyframeEasing.EASE_IN_OUT),
                TransformKeyframe(timeOffsetMs = endMs, scale = 1.28f, easing = KeyframeEasing.EASE_IN_OUT)
            )
            MotionPreset.PAN_LEFT_RIGHT -> listOf(
                TransformKeyframe(timeOffsetMs = 0L, offsetX = -0.14f, scale = 1.24f, easing = KeyframeEasing.EASE_IN_OUT),
                TransformKeyframe(timeOffsetMs = endMs, offsetX = 0.14f, scale = 1.24f, easing = KeyframeEasing.EASE_IN_OUT)
            )
            MotionPreset.SPIN_POP -> listOf(
                TransformKeyframe(timeOffsetMs = 0L, scale = 0.72f, rotationDegrees = -18f, easing = KeyframeEasing.EASE_OUT),
                TransformKeyframe(timeOffsetMs = (endMs * 0.45f).toLong().coerceAtLeast(200L), scale = 1.08f, rotationDegrees = 0f, easing = KeyframeEasing.EASE_OUT),
                TransformKeyframe(timeOffsetMs = endMs, scale = 1.0f, rotationDegrees = 0f, easing = KeyframeEasing.EASE_IN_OUT)
            )
            MotionPreset.FADE_REVEAL -> listOf(
                TransformKeyframe(timeOffsetMs = 0L, scale = 0.94f, opacity = 0f, easing = KeyframeEasing.EASE_OUT),
                TransformKeyframe(timeOffsetMs = (endMs * 0.25f).toLong().coerceAtLeast(180L), scale = 1.0f, opacity = 1f, easing = KeyframeEasing.EASE_IN_OUT),
                TransformKeyframe(timeOffsetMs = (endMs * 0.80f).toLong().coerceAtLeast(240L), scale = 1.0f, opacity = 1f, easing = KeyframeEasing.EASE_IN),
                TransformKeyframe(timeOffsetMs = endMs, scale = 0.96f, opacity = 0f, easing = KeyframeEasing.EASE_IN)
            )
        }
        historyManager.breakCoalescing()
        if (selOverlay != null) {
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(keyframes = kfs),
                    label = "Layer Motion: ${preset.label}",
                    mergeKey = null
                )
            )
            seekTo(selOverlay.startTimeMs)
            _feedback.tryEmit("Applied ${preset.label} to layer")
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val range = state.timeline.mainClipRanges().firstOrNull { it.clip.id == targetId } ?: return
        val clip = range.clip
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = ClipTransform(),
                afterKeyframes = kfs,
                label = "Motion: ${preset.label}",
                mergeKey = null
            )
        )
        seekTo(range.startMs)
        _feedback.tryEmit("Applied ${preset.label} keyframes")
    }

    fun resetClipMotion() {
        val state = _uiState.value
        val selOverlay = state.selectedOverlay
        if (selOverlay != null) {
            historyManager.breakCoalescing()
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = selOverlay.id,
                    before = selOverlay,
                    after = selOverlay.copy(offsetX = 0f, offsetY = 0f, scale = 1f, rotationDegrees = 0f, opacity = 1f, keyframes = emptyList()),
                    label = "Reset Layer Motion",
                    mergeKey = null
                )
            )
            _feedback.tryEmit("Reset layer keyframes")
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val clip = state.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        historyManager.breakCoalescing()
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = ClipTransform(),
                afterKeyframes = emptyList(),
                label = "Reset Motion",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Reset clip motion & keyframes")
    }

    // --- Clip Speed & Audio Pitch Shifting (0.25x .. 4.0x) ---

    fun updateSelectedClipSpeed(speed: Float, pitchSemitones: Float, preservePitch: Boolean) {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        if (clip.mediaType != MainMediaType.VIDEO) {
            _feedback.tryEmit("Speed adjustment applies to video clips")
            return
        }
        val clampedSpeed = speed.coerceIn(0.25f, 4.0f)
        val clampedPitch = pitchSemitones.coerceIn(-12f, 12f)
        val before = ClipSpeedSnapshot(clip.safeSpeed, clip.pitchShiftSemitones, clip.preservePitch)
        val after = ClipSpeedSnapshot(clampedSpeed, clampedPitch, preservePitch)
        if (before == after) return
        val label = if (abs(clampedSpeed - clip.safeSpeed) > 0.01f) {
            String.format("Speed %.2gx", clampedSpeed)
        } else {
            "Audio Pitch Shift"
        }
        dispatchCommand(
            ClipSpeedCommand(
                clipId = clip.id,
                before = before,
                after = after,
                label = label,
                mergeKey = "speed:${clip.id}"
            )
        )
    }

    fun resetSelectedClipSpeed() {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        val before = ClipSpeedSnapshot(clip.safeSpeed, clip.pitchShiftSemitones, clip.preservePitch)
        val after = ClipSpeedSnapshot(1.0f, 0f, true)
        if (before == after) return
        historyManager.breakCoalescing()
        dispatchCommand(
            ClipSpeedCommand(
                clipId = clip.id,
                before = before,
                after = after,
                label = "Reset Speed & Pitch",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Reset speed to 1.0x & natural pitch")
    }

    fun updateSelectedAudioSettings(settings: AudioSettings) {
        val state = _uiState.value
        when (val sel = state.selection) {
            is SelectedItem.AudioItem -> {
                val clip = state.timeline.audioClips.firstOrNull { it.id == sel.audioId } ?: return
                if (settings.isMuted != clip.audio.isMuted || settings.isSolo != clip.audio.isSolo) {
                    commandManager.breakCoalescing()
                }
                dispatchCommand(
                    AudioSettingsCommand(
                        targetId = clip.id,
                        isAudioTrack = true,
                        before = clip.audio,
                        after = settings,
                        label = if (settings.isMuted != clip.audio.isMuted) {
                            if (settings.isMuted) "Mute Audio Track" else "Unmute Audio Track"
                        } else "Audio Mixer: ${clip.displayName}"
                    )
                )
            }
            is SelectedItem.MainClipItem -> {
                val clip = state.timeline.mainClips.firstOrNull { it.id == sel.clipId } ?: return
                val releaseGlobalMute = state.timeline.muteAllImportedVideos && !settings.isMuted && settings.volume > 0.005f
                if (settings.isMuted != clip.audio.isMuted || settings.isSolo != clip.audio.isSolo || releaseGlobalMute) {
                    commandManager.breakCoalescing()
                }
                dispatchCommand(
                    AudioSettingsCommand(
                        targetId = clip.id,
                        isAudioTrack = false,
                        before = clip.audio,
                        after = settings,
                        previousGlobalVideoMute = if (releaseGlobalMute) true else null,
                        nextGlobalVideoMute = if (releaseGlobalMute) false else null,
                        label = if (settings.isMuted != clip.audio.isMuted || releaseGlobalMute) {
                            if (settings.isMuted) "Mute Video Clip" else "Unmute Video Clip"
                        } else "Clip Audio: ${clip.displayName}"
                    )
                )
                if (releaseGlobalMute) {
                    _feedback.tryEmit("Unmuted ${clip.displayName} • Other videos remain muted")
                }
            }
            else -> {
                val clip = state.timeline.mainClipAt(state.playheadMs)?.clip ?: return
                val releaseGlobalMute = state.timeline.muteAllImportedVideos && !settings.isMuted && settings.volume > 0.005f
                if (settings.isMuted != clip.audio.isMuted || settings.isSolo != clip.audio.isSolo || releaseGlobalMute) {
                    commandManager.breakCoalescing()
                }
                dispatchCommand(
                    AudioSettingsCommand(
                        targetId = clip.id,
                        isAudioTrack = false,
                        before = clip.audio,
                        after = settings,
                        previousGlobalVideoMute = if (releaseGlobalMute) true else null,
                        nextGlobalVideoMute = if (releaseGlobalMute) false else null,
                        label = if (settings.isMuted != clip.audio.isMuted || releaseGlobalMute) {
                            if (settings.isMuted) "Mute Video Clip" else "Unmute Video Clip"
                        } else "Clip Audio: ${clip.displayName}"
                    )
                )
                if (releaseGlobalMute) {
                    _feedback.tryEmit("Unmuted ${clip.displayName} • Other videos remain muted")
                }
            }
        }
    }

    fun updateSelectedTextOverlay(transform: (OverlayLayer) -> OverlayLayer) {
        val sel = _uiState.value.selection as? SelectedItem.OverlayItem ?: return
        val before = _uiState.value.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
        val after = transform(before)
        if (after == before) return
        val label = when {
            after.text != before.text -> "Edit Text"
            after.fontId != before.fontId -> "Change Font"
            after.textColorArgb != before.textColorArgb -> "Change Text Color"
            after.textMotionPreset != before.textMotionPreset -> "Text Motion: ${after.textMotionPreset.displayName}"
            after.textMotionDurationMs != before.textMotionDurationMs -> "Text Motion Speed"
            else -> "Edit Text Style"
        }
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = sel.overlayId,
                before = before,
                after = after,
                label = label
            )
        )
    }

    fun replaySelectedTextMotion() {
        pausePlayback()
        _uiState.update { it.copy(textMotionReplayNonce = it.textMotionReplayNonce + 1) }
    }

    fun applyTextStylePreset(preset: TextStyleAddOnPreset) {
        val sel = _uiState.value.selection as? SelectedItem.OverlayItem ?: return
        val before = _uiState.value.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
        val after = before.copy(
            fontId = preset.fontId,
            fontSizeSp = preset.fontSizeSp,
            textColorArgb = preset.textColorArgb,
            strokeColorArgb = preset.strokeColorArgb,
            hasStroke = preset.hasStroke,
            hasDropShadow = preset.hasDropShadow,
            hasBackground = preset.hasBackground,
            backgroundColorArgb = preset.backgroundColorArgb,
            textMotionPreset = preset.motionPreset,
            textMotionDurationMs = if (preset.motionPreset != TextMotionPreset.NONE) {
                preset.motionPreset.defaultDurationMs
            } else {
                before.textMotionDurationMs
            }
        )
        if (after == before) return
        historyManager.breakCoalescing()
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = sel.overlayId,
                before = before,
                after = after,
                label = "Text Style: ${preset.displayName}"
            )
        )
        historyManager.breakCoalescing()
        if (preset.motionPreset != TextMotionPreset.NONE) {
            replaySelectedTextMotion()
        }
        _feedback.tryEmit("Applied style: ${preset.displayName}")
    }

    fun updateSelectedImageOverlay(
        opacity: Float,
        cornerRadiusDp: Float,
        blendMode: OverlayBlendMode = OverlayBlendMode.NORMAL
    ) {
        val sel = _uiState.value.selection as? SelectedItem.OverlayItem ?: return
        val before = _uiState.value.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
        val after = before.copy(
            opacity = opacity.coerceIn(0.05f, 1f),
            cornerRadiusDp = cornerRadiusDp.coerceIn(0f, 48f),
            blendMode = blendMode
        )
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = sel.overlayId,
                before = before,
                after = after,
                label = if (blendMode != before.blendMode) "Blend Mode: ${blendMode.displayName}" else "Edit Image Overlay Style"
            )
        )
    }

    fun updateSelectedVideoOverlay(transform: (OverlayLayer) -> OverlayLayer) {
        val sel = _uiState.value.selection as? SelectedItem.OverlayItem ?: return
        val before = _uiState.value.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
        val after = transform(before)
        if (after == before) return
        val label = when {
            after.chromaKey.enabled != before.chromaKey.enabled ->
                if (after.chromaKey.enabled) "Enable Chroma Key" else "Disable Chroma Key"
            after.chromaKey.keyColor != before.chromaKey.keyColor ->
                "Chroma Key: ${after.chromaKey.keyColor.displayName}"
            after.chromaKey != before.chromaKey -> "Adjust Chroma Key"
            else -> "Edit Video Overlay"
        }
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = sel.overlayId,
                before = before,
                after = after,
                label = label
            )
        )
    }

    // --- Project Settings (Aspect Ratio & Title) ---

    fun updateAspectRatio(aspectRatio: AspectRatio) {
        val before = _uiState.value.aspectRatio
        if (before == aspectRatio) return
        if (dispatchCommand(AspectRatioCommand(before, aspectRatio))) {
            _feedback.tryEmit("Canvas set to ${aspectRatio.label}")
        }
    }

    fun updateCanvasBackdrop(backdrop: CanvasBackdrop) {
        val before = _uiState.value.timeline.canvasBackdrop
        if (before == backdrop) return
        dispatchCommand(CanvasBackdropCommand(before, backdrop))
    }

    fun updateSafeZoneOverlay(safeZone: SafeZoneOverlay) {
        val before = _uiState.value.timeline.safeZoneOverlay
        if (before == safeZone) return
        if (dispatchCommand(SafeZoneOverlayCommand(before, safeZone))) {
            _feedback.tryEmit("Safe Zone: ${safeZone.label}")
        }
    }

    // --- Masking, Flip & 90° Rotate ---

    fun updateSelectedMask(mask: MaskSettings) {
        val sel = _uiState.value.selection
        if (sel is SelectedItem.OverlayItem) {
            val before = _uiState.value.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
            if (before.mask == mask) return
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = sel.overlayId,
                    before = before,
                    after = before.copy(mask = mask),
                    label = "Mask: ${mask.shape.displayName}"
                )
            )
            return
        }
        val clipId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        if (clip.mask == mask) return
        dispatchCommand(
            MainClipMaskCommand(
                clipId = clipId,
                before = clip.mask,
                after = mask,
                label = "Mask: ${mask.shape.displayName}"
            )
        )
    }

    fun toggleSelectedMaskKeyframe() {
        val clipId = resolveTargetMainClipId() ?: return
        val range = _uiState.value.timeline.mainClipRanges().firstOrNull { it.clip.id == clipId } ?: return
        val clip = range.clip
        val localMs = (_uiState.value.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val currentMask = clip.mask
        val existingIdx = currentMask.keyframes.indexOfFirst { abs(it.timeOffsetMs - localMs) <= 120L }
        val updatedKeys = if (existingIdx >= 0) {
            currentMask.keyframes.toMutableList().apply { removeAt(existingIdx) }
        } else {
            (currentMask.keyframes + MaskKeyframe(
                timeOffsetMs = localMs,
                centerX = currentMask.centerX,
                centerY = currentMask.centerY,
                width = currentMask.width,
                height = currentMask.height,
                rotationDegrees = currentMask.rotationDegrees
            )).sortedBy { it.timeOffsetMs }
        }
        updateSelectedMask(currentMask.copy(keyframes = updatedKeys))
        _feedback.tryEmit(if (existingIdx >= 0) "Removed mask keyframe" else "Added mask keyframe")
    }

    fun toggleClipFlip(horizontal: Boolean) {
        val clipId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        val before = clip.baseTransform
        val after = if (horizontal) {
            before.copy(flipHorizontal = !before.flipHorizontal)
        } else {
            before.copy(flipVertical = !before.flipVertical)
        }
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clipId,
                beforeBaseTransform = before,
                afterBaseTransform = after,
                beforeKeyframes = clip.keyframes,
                afterKeyframes = clip.keyframes,
                label = if (horizontal) "Flip Horizontal" else "Flip Vertical",
                mergeKey = null
            )
        )
        _feedback.tryEmit(if (horizontal) "Flipped horizontally" else "Flipped vertically")
    }

    fun rotateClip90() {
        val clipId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        val before = clip.baseTransform
        val rawRot = (before.rotationDegrees + 90f) % 360f
        val normalized = if (rawRot > 180f) rawRot - 360f else rawRot
        val after = before.copy(rotationDegrees = normalized)
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clipId,
                beforeBaseTransform = before,
                afterBaseTransform = after,
                beforeKeyframes = clip.keyframes,
                afterKeyframes = clip.keyframes,
                label = "Rotate 90°",
                mergeKey = null
            )
        )
        _feedback.tryEmit("Rotated clip 90°")
    }

    // --- Freeze Frame & Speed Ramping ---

    fun insertFreezeFrameAtPlayhead() {
        pausePlayback()
        val state = _uiState.value
        val range = state.timeline.mainClipAt(state.playheadMs) ?: run {
            _feedback.tryEmit("Move playhead over a video clip first")
            return
        }
        val clip = range.clip
        if (clip.mediaType != MainMediaType.VIDEO) {
            _feedback.tryEmit("Freeze frame works on video clips")
            return
        }
        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
        val sourceTimeMs = (clip.trimStartMs + (localMs * clip.safeSpeed).toLong())
            .coerceIn(clip.trimStartMs, clip.trimEndMs)

        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                val bmp = StudioCreativeTools.extractFrameBitmap(appContext, clip.uri, sourceTimeMs)
                if (bmp == null) {
                    _feedback.tryEmit("Could not decode frame at current timecode")
                    return@launch
                }
                val file = StudioCreativeTools.saveFreezeFramePng(appContext, bmp)
                bmp.recycle()

                val freezeClip = MainClip(
                    uri = Uri.fromFile(file).toString(),
                    displayName = "${clip.displayName} (Freeze)",
                    mediaType = MainMediaType.IMAGE,
                    sourceDurationMs = 2000L,
                    trimStartMs = 0L,
                    trimEndMs = 2000L,
                    filterPreset = clip.filterPreset,
                    filterIntensity = clip.filterIntensity,
                    colorAdjustments = clip.colorAdjustments,
                    thumbnailPath = file.absolutePath,
                    baseTransform = clip.baseTransform,
                    mask = clip.mask
                )

                val beforeClips = _uiState.value.timeline.mainClips
                val idx = beforeClips.indexOfFirst { it.id == clip.id }
                if (idx < 0) return@launch

                val newClips = beforeClips.toMutableList()
                val canSplitBothSides = (sourceTimeMs - clip.trimStartMs >= 300L) && (clip.trimEndMs - sourceTimeMs >= 300L)
                if (canSplitBothSides) {
                    val left = clip.copy(
                        trimEndMs = sourceTimeMs,
                        transitionToNext = TransitionSpec()
                    )
                    val right = clip.copy(
                        id = UUID.randomUUID().toString(),
                        trimStartMs = sourceTimeMs,
                        keyframes = emptyList()
                    )
                    newClips[idx] = left
                    newClips.add(idx + 1, freezeClip)
                    newClips.add(idx + 2, right)
                } else {
                    newClips.add(idx + 1, freezeClip)
                }

                dispatchCommand(
                    command = ReplaceMainClipsCommand(
                        beforeClips = beforeClips,
                        afterClips = newClips,
                        label = "Insert Freeze Frame",
                        category = CommandCategory.CUT
                    ),
                    newSelection = SelectedItem.MainClipItem(freezeClip.id)
                )
                _feedback.tryEmit("Inserted 2.0s Freeze Frame")
            } catch (e: Exception) {
                _feedback.tryEmit(e.localizedMessage ?: "Freeze frame failed")
            } finally {
                _uiState.update { it.copy(isImporting = false) }
            }
        }
    }

    fun applySpeedRampPreset(preset: SpeedRampPreset) {
        pausePlayback()
        val clipId = resolveTargetMainClipId() ?: return
        val beforeClips = _uiState.value.timeline.mainClips
        val idx = beforeClips.indexOfFirst { it.id == clipId }
        if (idx < 0) return
        val target = beforeClips[idx]
        if (target.mediaType != MainMediaType.VIDEO) {
            _feedback.tryEmit("Speed ramps apply to video clips")
            return
        }
        val segments = preset.splitClip(target)
        val afterClips = beforeClips.toMutableList().apply {
            removeAt(idx)
            addAll(idx, segments)
        }
        dispatchCommand(
            command = ReplaceMainClipsCommand(
                beforeClips = beforeClips,
                afterClips = afterClips,
                label = "Speed Ramp: ${preset.displayName}",
                category = CommandCategory.SPEED
            ),
            newSelection = SelectedItem.MainClipItem(segments.first().id)
        )
        _feedback.tryEmit("Applied ${preset.displayName} (${segments.size} segments)")
    }

    // --- Audio Pro: Extract Audio & Offline Cinema SFX ---

    fun extractAudioFromSelectedClip() {
        pausePlayback()
        val clipId = resolveTargetMainClipId() ?: run {
            _feedback.tryEmit("Select a video clip first")
            return
        }
        val range = _uiState.value.timeline.mainClipRanges().firstOrNull { it.clip.id == clipId } ?: return
        val clip = range.clip
        if (clip.mediaType != MainMediaType.VIDEO) {
            _feedback.tryEmit("Only video clips have embedded audio")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                val uri = Uri.parse(clip.uri)
                val analysis = withContext(Dispatchers.IO) {
                    AudioWaveformExtractor.extract(appContext, uri, clip.sourceDurationMs)
                }
                val lane = findOpenAudioLane(_uiState.value.timeline.audioClips, range.startMs)
                val extracted = AudioClip(
                    laneIndex = lane,
                    displayName = "${clip.displayName} (Audio)",
                    uri = clip.uri,
                    startTimeMs = range.startMs,
                    sourceDurationMs = clip.sourceDurationMs,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    audio = clip.audio.copy(isMuted = false),
                    waveformPeaks = analysis.peaks,
                    beatPositionsMs = analysis.beatPositionsMs
                )
                dispatchCommand(
                    command = ExtractAudioCommand(
                        sourceClipId = clip.id,
                        beforeClipAudio = clip.audio,
                        extractedAudioClip = extracted
                    ),
                    newSelection = SelectedItem.AudioItem(extracted.id),
                    newInspector = InspectorTab.AUDIO
                )
                _feedback.tryEmit("Extracted audio to Track ${lane + 1}")
            } catch (e: Exception) {
                _feedback.tryEmit(e.localizedMessage ?: "Audio extraction failed")
            } finally {
                _uiState.update { it.copy(isImporting = false) }
            }
        }
    }

    fun previewCinemaSfx(preset: CinemaSfxPreset) {
        viewModelScope.launch {
            runCatching {
                val file = StudioCreativeTools.ensureCinemaSfxFile(appContext, preset)
                StudioCreativeTools.auditionWavFile(file)
            }
        }
    }

    fun insertCinemaSfxAtPlayhead(preset: CinemaSfxPreset) {
        pausePlayback()
        viewModelScope.launch {
            try {
                val file = StudioCreativeTools.ensureCinemaSfxFile(appContext, preset)
                val uri = Uri.fromFile(file)
                val analysis = withContext(Dispatchers.IO) {
                    AudioWaveformExtractor.extract(appContext, uri, preset.durationMs)
                }
                val startMs = _uiState.value.playheadMs.coerceAtLeast(0L)
                val lane = findOpenAudioLane(_uiState.value.timeline.audioClips, startMs)
                val sfxClip = AudioClip(
                    laneIndex = lane,
                    displayName = "SFX • ${preset.displayName}",
                    uri = uri.toString(),
                    startTimeMs = startMs,
                    sourceDurationMs = preset.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = preset.durationMs,
                    audio = AudioSettings(volume = 1.0f),
                    waveformPeaks = analysis.peaks,
                    beatPositionsMs = analysis.beatPositionsMs
                )
                dispatchCommand(
                    command = AddAudioClipCommand(sfxClip, "Add SFX: ${preset.displayName}"),
                    newSelection = SelectedItem.AudioItem(sfxClip.id)
                )
                StudioCreativeTools.auditionWavFile(file)
                _feedback.tryEmit("Added ${preset.displayName} at ${formatTimecode(startMs)}")
            } catch (e: Exception) {
                _feedback.tryEmit(e.localizedMessage ?: "Could not insert SFX")
            }
        }
    }

    // --- Karaoke Captions & SRT Studio ---

    fun addCaptionAtPlayhead(text: String = "Tap to edit caption") {
        pausePlayback()
        val start = _uiState.value.playheadMs.coerceAtLeast(0L)
        val caption = CaptionClip(
            text = text,
            startTimeMs = start,
            endTimeMs = start + 2400L,
            animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT
        )
        dispatchCommand(
            command = AddCaptionsCommand(listOf(caption), "Add Caption"),
            newSelection = SelectedItem.CaptionItem(caption.id),
            newInspector = InspectorTab.CAPTIONS
        )
        _feedback.tryEmit("Added caption at ${formatTimecode(start)}")
    }

    fun updateSelectedCaption(transform: (CaptionClip) -> CaptionClip) {
        val sel = _uiState.value.selection as? SelectedItem.CaptionItem ?: return
        val before = _uiState.value.timeline.captions.firstOrNull { it.id == sel.captionId } ?: return
        val after = transform(before)
        if (after == before) return
        dispatchCommand(UpdateCaptionCommand(before.id, before, after))
    }

    fun moveOrTrimCaption(captionId: String, newStartMs: Long, newEndMs: Long) {
        val before = _uiState.value.timeline.captions.firstOrNull { it.id == captionId } ?: return
        val clampedStart = newStartMs.coerceAtLeast(0L)
        val clampedEnd = newEndMs.coerceAtLeast(clampedStart + 350L)
        val after = before.copy(startTimeMs = clampedStart, endTimeMs = clampedEnd)
        if (after == before) return
        dispatchCommand(UpdateCaptionCommand(before.id, before, after, label = "Retiming Caption"))
    }

    fun importSrtFromUri(uri: Uri) {
        pausePlayback()
        viewModelScope.launch {
            try {
                val raw = withContext(Dispatchers.IO) {
                    appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                } ?: run {
                    _feedback.tryEmit("Could not read selected .srt file")
                    return@launch
                }
                val parsed = SrtCodec.parseSrt(raw)
                if (parsed.isEmpty()) {
                    _feedback.tryEmit("No valid subtitle cues found in .srt file")
                    return@launch
                }
                dispatchCommand(
                    command = AddCaptionsCommand(parsed, "Import SRT (${parsed.size} cues)"),
                    newSelection = SelectedItem.CaptionItem(parsed.first().id),
                    newInspector = InspectorTab.CAPTIONS
                )
                _feedback.tryEmit("Imported ${parsed.size} captions from SRT")
            } catch (e: Exception) {
                _feedback.tryEmit(e.localizedMessage ?: "SRT import failed")
            }
        }
    }

    fun exportSrtToUri(uri: Uri) {
        val captions = _uiState.value.timeline.captions
        if (captions.isEmpty()) {
            _feedback.tryEmit("Add captions before exporting .srt")
            return
        }
        viewModelScope.launch {
            try {
                val srtText = SrtCodec.formatSrt(captions)
                withContext(Dispatchers.IO) {
                    appContext.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(srtText) }
                        ?: error("Could not open output file")
                }
                _feedback.tryEmit("Exported ${captions.size} captions to .srt")
            } catch (e: Exception) {
                _feedback.tryEmit(e.localizedMessage ?: "SRT export failed")
            }
        }
    }

    // --- Animated Lower Third Templates ---

    fun insertLowerThirdTemplate(template: LowerThirdTemplate) {
        pausePlayback()
        val state = _uiState.value
        val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val overlay = template.toOverlayLayer(startTimeMs = state.playheadMs.coerceAtLeast(0L), zIndex = nextZ)
        dispatchCommand(
            command = AddOverlayCommand(overlay, "Add ${template.displayName}"),
            newSelection = SelectedItem.OverlayItem(overlay.id),
            newInspector = InspectorTab.TEXT_STYLE
        )
        _feedback.tryEmit("Inserted ${template.displayName}")
    }

    fun insertOutroTemplate(template: OutroTemplatePreset) {
        pausePlayback()
        val state = _uiState.value
        val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val endAnchor = (state.timeline.totalDurationMs - template.durationMs).coerceAtLeast(0L)
        val startMs = if (state.playheadMs >= state.timeline.totalDurationMs - 500L) endAnchor else state.playheadMs.coerceAtLeast(0L)
        val overlay = template.toOverlayLayer(startTimeMs = startMs, zIndex = nextZ)
        dispatchCommand(
            command = AddOverlayCommand(overlay, "Add ${template.displayName} Outro"),
            newSelection = SelectedItem.OverlayItem(overlay.id),
            newInspector = InspectorTab.TEXT_STYLE
        )
        _feedback.tryEmit("Inserted ${template.displayName} outro")
    }

    // --- Gemini AI Creative Studio (Firebase AI Logic + App Check) ---

    private suspend fun captureCurrentPlayheadFrame(): android.graphics.Bitmap? {
        val state = _uiState.value
        val range = state.timeline.mainClipAt(state.playheadMs) ?: return null
        val clip = range.clip
        return if (clip.mediaType == MainMediaType.VIDEO) {
            val localMs = (state.playheadMs - range.startMs).coerceIn(0L, clip.durationMs)
            val srcMs = (clip.trimStartMs + (localMs * clip.safeSpeed).toLong()).coerceIn(clip.trimStartMs, clip.trimEndMs)
            StudioCreativeTools.extractFrameBitmap(appContext, clip.uri, srcMs)
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val uri = Uri.parse(clip.uri)
                    val input = if (uri.scheme == "file" && uri.path != null) {
                        File(uri.path!!).inputStream()
                    } else {
                        appContext.contentResolver.openInputStream(uri)
                    }
                    input?.use { android.graphics.BitmapFactory.decodeStream(it) }
                }.getOrNull()
            }
        }
    }

    fun generateAiHooksAndIdeas(topic: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aiIdeasLoading = true, aiIdeasError = null) }
            val frame = captureCurrentPlayheadFrame()
            val tl = _uiState.value.timeline
            val result = GeminiColoristService.generateHooksAndEditIdeas(
                context = appContext,
                frameBitmap = frame,
                topic = topic,
                clipCount = tl.mainClips.size,
                durationMs = tl.totalDurationMs
            )
            frame?.recycle()
            result.onSuccess { ideas ->
                _uiState.update {
                    it.copy(aiIdeasLoading = false, aiIdeasResult = ideas, aiIdeasError = null)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiIdeasLoading = false,
                        aiIdeasError = err.localizedMessage ?: "Gemini request failed. Check connection and try again."
                    )
                }
            }
        }
    }

    fun insertAiHookAsOverlay(hookText: String) {
        val clean = hookText.trim()
        if (clean.isEmpty()) return
        pausePlayback()
        val state = _uiState.value
        val nextZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val overlay = OverlayLayer(
            type = OverlayType.TEXT,
            zIndex = nextZ,
            startTimeMs = state.playheadMs.coerceAtLeast(0L),
            durationMs = 3000L,
            offsetX = 0f,
            offsetY = -0.18f,
            scale = 1f,
            displayName = "AI Hook",
            text = clean,
            fontId = "bundled_anton",
            fontSizeSp = 34f,
            textColorArgb = 0xFFFFFFFF,
            strokeColorArgb = 0xFF000000,
            hasStroke = true,
            hasDropShadow = true,
            hasBackground = true,
            backgroundColorArgb = 0xCC0A0C10,
            textMotionPreset = TextMotionPreset.POP_SPRING,
            textMotionDurationMs = 750L
        )
        dispatchCommand(
            command = AddOverlayCommand(overlay, "Add AI Hook"),
            newSelection = SelectedItem.OverlayItem(overlay.id),
            newInspector = InspectorTab.TEXT_STYLE
        )
        _feedback.tryEmit("Added AI hook to timeline")
    }

    fun generateAiColorGrade(prompt: String) {
        val clipId = resolveTargetMainClipId() ?: run {
            _uiState.update { it.copy(aiColoristError = "Add or select a video/photo clip first.") }
            return
        }
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(aiColoristLoading = true, aiColoristError = null, aiColoristNote = null) }
            val frame = captureCurrentPlayheadFrame()
            val result = GeminiColoristService.generateColorGrade(
                context = appContext,
                frameBitmap = frame,
                prompt = prompt,
                currentAdjustments = clip.colorAdjustments
            )
            frame?.recycle()
            result.onSuccess { grade ->
                updateSelectedColorAdjustments(grade.adjustments)
                _uiState.update {
                    it.copy(
                        aiColoristLoading = false,
                        aiColoristNote = grade.coloristNote,
                        aiColoristError = null
                    )
                }
                _feedback.tryEmit("Applied Gemini AI color grade")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiColoristLoading = false,
                        aiColoristError = err.localizedMessage ?: "AI Colorist failed. Please retry."
                    )
                }
            }
        }
    }

    fun generateAiCaptionsFromScript(script: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(aiCaptionsLoading = true, aiCaptionsError = null) }
            val state = _uiState.value
            val startAt = state.playheadMs.coerceAtLeast(0L)
            val targetDur = (state.timeline.totalDurationMs - startAt).coerceAtLeast(4000L)
            val result = GeminiColoristService.generateTimedCaptionsFromScript(
                context = appContext,
                script = script,
                startAtMs = startAt,
                targetDurationMs = targetDur
            )
            result.onSuccess { blocks ->
                dispatchCommand(
                    command = AddCaptionsCommand(blocks, "AI Captions (${blocks.size})"),
                    newSelection = SelectedItem.CaptionItem(blocks.first().id),
                    newInspector = InspectorTab.CAPTIONS
                )
                _uiState.update { it.copy(aiCaptionsLoading = false, aiCaptionsError = null) }
                _feedback.tryEmit("Generated ${blocks.size} karaoke captions")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        aiCaptionsLoading = false,
                        aiCaptionsError = err.localizedMessage ?: "AI caption generation failed."
                    )
                }
            }
        }
    }

    fun updateProjectTitle(title: String) {
        val before = _uiState.value.projectTitle
        val clean = title.trim().ifBlank { "Untitled Edit" }
        if (before == clean) return
        dispatchCommand(ProjectTitleCommand(before, clean))
    }

    // --- MP4 Export ---

    fun openExportSheet() {
        pausePlayback()
        _uiState.update { it.copy(showExportSheet = true) }
    }

    fun closeExportSheet() {
        val state = _uiState.value.exportState
        if (state is ExportState.Exporting) return
        _uiState.update { it.copy(showExportSheet = false, exportState = ExportState.Idle) }
    }

    fun updateExportConfig(config: ExportConfig) {
        _uiState.update { it.copy(exportConfig = config) }
    }

    fun startMp4Export() {
        pausePlayback()
        val state = _uiState.value
        when (state.exportConfig.outputFormat) {
            ExportOutputFormat.MP4_VIDEO -> {
                exportEngine.startExport(
                    scope = viewModelScope,
                    projectTitle = state.projectTitle,
                    aspectRatio = state.aspectRatio,
                    timeline = state.timeline,
                    availableFonts = availableFonts.value,
                    config = state.exportConfig
                ) { newExportState ->
                    _uiState.update { it.copy(exportState = newExportState) }
                }
            }
            ExportOutputFormat.ANIMATED_GIF -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(exportState = ExportState.Exporting(5, "Preparing GIF frames…")) }
                    runCatching {
                        com.example.media.FrameThumbnailExtractor.exportTimelineToGif(
                            context = appContext,
                            timeline = state.timeline,
                            projectTitle = state.projectTitle
                        ) { pct, stage ->
                            _uiState.update { it.copy(exportState = ExportState.Exporting(pct, stage)) }
                        }
                    }.onSuccess { res ->
                        _uiState.update {
                            it.copy(exportState = ExportState.Success(res.contentUri, res.displayName, res.sizeMb, res.savedToGallery))
                        }
                    }.onFailure { err ->
                        _uiState.update { it.copy(exportState = ExportState.Error(err.message ?: "GIF export failed")) }
                    }
                }
            }
            ExportOutputFormat.AUDIO_WAV -> {
                viewModelScope.launch {
                    _uiState.update { it.copy(exportState = ExportState.Exporting(10, "Extracting timeline audio…")) }
                    runCatching {
                        com.example.media.FrameThumbnailExtractor.exportTimelineAudioToWav(
                            context = appContext,
                            timeline = state.timeline,
                            projectTitle = state.projectTitle
                        ) { pct, stage ->
                            _uiState.update { it.copy(exportState = ExportState.Exporting(pct, stage)) }
                        }
                    }.onSuccess { res ->
                        _uiState.update {
                            it.copy(exportState = ExportState.Success(res.contentUri, res.displayName, res.sizeMb, res.savedToGallery))
                        }
                    }.onFailure { err ->
                        _uiState.update { it.copy(exportState = ExportState.Error(err.message ?: "WAV export failed")) }
                    }
                }
            }
            ExportOutputFormat.FRAME_PNG -> {
                viewModelScope.launch {
                    val range = state.timeline.mainClipAt(state.playheadMs)
                    if (range == null) {
                        _uiState.update { it.copy(exportState = ExportState.Error("Add a video or photo clip first.")) }
                        return@launch
                    }
                    _uiState.update { it.copy(exportState = ExportState.Exporting(35, "Rendering PNG frame snapshot…")) }
                    runCatching {
                        val localMs = (state.playheadMs - range.startMs).coerceIn(0L, range.clip.durationMs)
                        com.example.media.FrameThumbnailExtractor.exportFrameSnapshotPng(
                            context = appContext,
                            clip = range.clip,
                            localTimelineMs = localMs,
                            projectTitle = state.projectTitle
                        )
                    }.onSuccess { res ->
                        _uiState.update {
                            it.copy(exportState = ExportState.Success(res.contentUri, res.displayName, res.sizeMb, res.savedToGallery))
                        }
                    }.onFailure { err ->
                        _uiState.update { it.copy(exportState = ExportState.Error(err.message ?: "PNG snapshot failed")) }
                    }
                }
            }
        }
    }

    fun cancelMp4Export() {
        exportEngine.cancelExport()
        _uiState.update { it.copy(exportState = ExportState.Idle) }
        _feedback.tryEmit("Export cancelled")
    }

    fun queueCurrentProjectForBackgroundExport() {
        pausePlayback()
        val state = _uiState.value
        if (state.projectId.isBlank()) return
        if (state.timeline.mainClips.isEmpty()) {
            _feedback.tryEmit("Add a video or photo clip before queueing export")
            return
        }
        viewModelScope.launch {
            repository.saveProjectState(
                id = state.projectId,
                title = state.projectTitle,
                aspectRatio = state.aspectRatio,
                timeline = state.timeline
            )
            RenderQueueManager.getInstance(appContext).enqueueProject(
                projectId = state.projectId,
                projectTitle = state.projectTitle,
                aspectRatio = state.aspectRatio,
                config = state.exportConfig
            )
            _uiState.update { it.copy(showExportSheet = false, exportState = ExportState.Idle) }
            _feedback.tryEmit("Queued '${state.projectTitle}' in Background Render Queue")
        }
    }

    fun importYouTubeAssetToTimeline(asset: YouTubeImportedAsset) {
        pausePlayback()
        val autoMute = _uiState.value.timeline.muteAllImportedVideos
        val addedClips = mutableListOf<MainClip>()
        val downloaded = asset.downloadedVideoMeta
        if (downloaded != null) {
            addedClips.add(
                MainClip(
                    mediaType = MainMediaType.VIDEO,
                    displayName = asset.title.take(40),
                    uri = downloaded.uriString,
                    sourceDurationMs = downloaded.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = downloaded.durationMs,
                    thumbnailPath = downloaded.thumbnailPath,
                    audio = AudioSettings(isMuted = autoMute)
                )
            )
        } else if (!asset.thumbnailLocalUri.isNullOrBlank()) {
            val coverDur = asset.importedCaptions.maxOfOrNull { it.endTimeMs }?.coerceIn(5_000L, 60_000L) ?: 6_000L
            addedClips.add(
                MainClip(
                    mediaType = MainMediaType.IMAGE,
                    displayName = asset.title.take(40),
                    uri = asset.thumbnailLocalUri,
                    sourceDurationMs = coverDur,
                    trimStartMs = 0L,
                    trimEndMs = coverDur,
                    thumbnailPath = null
                )
            )
        }

        val groupedCommands = mutableListOf<EditCommand>()
        if (addedClips.isNotEmpty()) {
            groupedCommands.add(AddMainClipsCommand(addedClips, "Import YouTube: ${asset.title.take(24)}"))
        }
        if (asset.importedCaptions.isNotEmpty()) {
            groupedCommands.add(AddCaptionsCommand(asset.importedCaptions, "YouTube Captions (${asset.importedCaptions.size})"))
        }
        if (groupedCommands.isNotEmpty()) {
            val selection = when {
                asset.importedCaptions.isNotEmpty() -> SelectedItem.CaptionItem(asset.importedCaptions.first().id)
                addedClips.isNotEmpty() -> SelectedItem.MainClipItem(addedClips.last().id)
                else -> null
            }
            val inspector = if (asset.importedCaptions.isNotEmpty()) InspectorTab.CAPTIONS else null
            executeGroupedCommands(
                label = if (groupedCommands.size > 1) "Import YouTube + Captions" else groupedCommands.first().label,
                category = CommandCategory.MEDIA,
                commands = groupedCommands,
                newSelection = selection,
                newInspector = inspector
            )
        }
        val summary = buildString {
            append("Imported '${asset.title.take(28)}'")
            if (downloaded != null && autoMute) {
                append(" (muted)")
            }
            if (asset.importedCaptions.isNotEmpty()) {
                append(" + ${asset.importedCaptions.size} captions")
            }
        }
        _feedback.tryEmit(summary)
    }

    fun saveNow() {
        val state = _uiState.value
        if (state.projectId.isBlank()) return
        viewModelScope.launch {
            repository.saveProjectState(
                id = state.projectId,
                title = state.projectTitle,
                aspectRatio = state.aspectRatio,
                timeline = state.timeline
            )
        }
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(350L)
            val state = _uiState.value
            if (state.projectId.isNotBlank()) {
                repository.saveProjectState(
                    id = state.projectId,
                    title = state.projectTitle,
                    aspectRatio = state.aspectRatio,
                    timeline = state.timeline
                )
            }
        }
    }

    private fun resolveTargetMainClipId(): String? {
        val state = _uiState.value
        return (state.selection as? SelectedItem.MainClipItem)?.clipId
            ?: state.timeline.mainClipAt(state.playheadMs)?.clip?.id
    }

    private fun findOpenAudioLane(existing: List<AudioClip>, startMs: Long): Int {
        for (lane in 0..3) {
            val conflict = existing.any { it.laneIndex == lane && startMs in it.startTimeMs..it.endTimeMs }
            if (!conflict) return lane
        }
        return (existing.maxOfOrNull { it.laneIndex } ?: 0) + 1
    }

    // --- KineMaster Pro v3.0: Visual FX Layers (Magnifier, Mosaic, Blur), Transform/Crop/PanZoom, AI Cutout & Dual-Engine Auto Captions ---

    fun addFxLayer(type: FxType, fullFrame: Boolean = false) {
        pausePlayback()
        val state = _uiState.value
        val activeRange = state.timeline.mainClipAt(state.playheadMs)
        val startMs = if (fullFrame && activeRange != null) activeRange.startMs else state.playheadMs.coerceAtLeast(0L)
        val durMs = if (fullFrame && activeRange != null) {
            activeRange.clip.durationMs.coerceAtLeast(500L)
        } else {
            minOf(4000L, (state.timeline.totalDurationMs - startMs).coerceAtLeast(3000L))
        }
        val fx = FxLayer(
            type = type,
            startTimeMs = startMs,
            durationMs = durMs,
            fullFrame = fullFrame,
            shape = if (type == FxType.MAGNIFIER) FxShape.CIRCLE else FxShape.ROUNDED_RECT,
            centerX = 0.5f,
            centerY = 0.5f,
            width = if (type == FxType.MAGNIFIER) 0.34f else 0.38f,
            height = if (type == FxType.MAGNIFIER) 0.34f else 0.28f,
            intensity = when (type) {
                FxType.MAGNIFIER -> 0.55f
                FxType.MOSAIC -> 0.50f
                FxType.BLUR -> 0.55f
                FxType.GLOW_BLOOM -> 0.62f
                FxType.CHROMATIC_ABERRATION -> 0.45f
                FxType.GLITCH_VHS -> 0.60f
                FxType.LIGHT_LEAK -> 0.58f
                FxType.VIGNETTE_FOCUS -> 0.65f
                FxType.LENS_DISTORTION -> 0.45f
                FxType.CAMERA_SHAKE -> 0.48f
                FxType.KALEIDOSCOPE -> 0.50f
                FxType.DUOTONE_HALFTONE -> 0.60f
                FxType.FILM_BURN -> 0.62f
                FxType.HALATION -> 0.55f
                FxType.CRT_SCANLINES -> 0.52f
                FxType.NIGHT_VISION -> 0.65f
                FxType.THERMAL -> 0.68f
                FxType.RADIAL_BLUR -> 0.50f
                FxType.PRISM_SPLIT -> 0.55f
                FxType.SHARPEN_CRISP -> 0.50f
                FxType.SEPIA_NOIR_FX -> 0.60f
                FxType.BLUEPRINT -> 0.65f
                FxType.NEGATIVE -> 1.00f
                FxType.STARLIGHT -> 0.62f
            },
            magnification = 2.0f,
            feather = 0.14f,
            opacity = 1.0f,
            showBorderRing = type == FxType.MAGNIFIER
        )
        dispatchCommand(
            command = AddFxLayerCommand(fx),
            newSelection = SelectedItem.FxItem(fx.id),
            newInspector = InspectorTab.VISUAL_FX
        )
        val modeTxt = if (fullFrame) "Full Clip" else "Movable Region"
        _feedback.tryEmit("Added ${type.displayName} FX ($modeTxt)")
    }

    fun selectFxLayer(fxId: String) {
        selectItem(SelectedItem.FxItem(fxId), InspectorTab.VISUAL_FX)
    }

    fun updateSelectedFxLayer(transform: (FxLayer) -> FxLayer) {
        val state = _uiState.value
        val targetId = (state.selection as? SelectedItem.FxItem)?.fxId
            ?: state.timeline.fxLayers.firstOrNull()?.id
            ?: return
        val before = state.timeline.fxLayers.firstOrNull { it.id == targetId } ?: return
        val after = transform(before)
        if (after == before) return
        dispatchCommand(UpdateFxLayerCommand(targetId, before, after))
    }

    fun moveOrTrimFxLayer(fxId: String, newStartMs: Long, newDurationMs: Long) {
        val before = _uiState.value.timeline.fxLayers.firstOrNull { it.id == fxId } ?: return
        val after = before.copy(
            startTimeMs = newStartMs.coerceAtLeast(0L),
            durationMs = newDurationMs.coerceIn(300L, 180_000L)
        )
        if (after == before) return
        dispatchCommand(UpdateFxLayerCommand(fxId, before, after, label = "Retiming ${before.type.displayName} FX"))
    }

    fun updateFxRegionLive(
        fxId: String,
        centerX: Float,
        centerY: Float,
        width: Float? = null,
        height: Float? = null
    ) {
        val before = _uiState.value.timeline.fxLayers.firstOrNull { it.id == fxId } ?: return
        val after = before.copy(
            centerX = centerX.coerceIn(0.05f, 0.95f),
            centerY = centerY.coerceIn(0.05f, 0.95f),
            width = (width ?: before.width).coerceIn(0.10f, 1.0f),
            height = (height ?: before.height).coerceIn(0.10f, 1.0f)
        )
        if (after == before) return
        dispatchCommand(UpdateFxLayerCommand(fxId, before, after, label = "Position ${before.type.displayName} FX"))
    }

    fun updateSelectedGeometry(transform: ClipTransform) {
        val state = _uiState.value
        val clamped = ClipTransform(
            offsetX = transform.offsetX.coerceIn(-1f, 1f),
            offsetY = transform.offsetY.coerceIn(-1f, 1f),
            scale = transform.scale.coerceIn(0.25f, 4.0f),
            rotationDegrees = transform.rotationDegrees.coerceIn(-180f, 180f),
            opacity = transform.opacity.coerceIn(0f, 1f),
            flipHorizontal = transform.flipHorizontal,
            flipVertical = transform.flipVertical,
            fullFrameFill = transform.fullFrameFill,
            crop = transform.crop.sanitized()
        )
        val sel = state.selection
        if (sel is SelectedItem.OverlayItem) {
            val before = state.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
            val after = before.copy(
                offsetX = clamped.offsetX,
                offsetY = clamped.offsetY,
                scale = clamped.scale,
                rotationDegrees = clamped.rotationDegrees,
                opacity = clamped.opacity,
                flipHorizontal = clamped.flipHorizontal,
                flipVertical = clamped.flipVertical,
                fullFrameFill = clamped.fullFrameFill,
                crop = clamped.crop
            )
            if (after == before) return
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = sel.overlayId,
                    before = before,
                    after = after,
                    label = "Transform Overlay"
                )
            )
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val clip = state.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        if (clip.baseTransform == clamped) return
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = clamped,
                afterKeyframes = clip.keyframes,
                label = "Transform & Crop ${clip.displayName}",
                mergeKey = "geometry:${clip.id}"
            )
        )
    }

    fun resetSelectedGeometry() {
        val state = _uiState.value
        historyManager.breakCoalescing()
        val sel = state.selection
        if (sel is SelectedItem.OverlayItem) {
            val before = state.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
            val after = before.copy(
                offsetX = 0f,
                offsetY = 0f,
                scale = 1f,
                rotationDegrees = 0f,
                opacity = 1f,
                flipHorizontal = false,
                flipVertical = false,
                fullFrameFill = false,
                crop = CropRect()
            )
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = sel.overlayId,
                    before = before,
                    after = after,
                    label = "Reset Overlay Transform"
                )
            )
            _feedback.tryEmit("Reset overlay geometry")
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val clip = state.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        dispatchCommand(
            ClipKeyframesCommand(
                clipId = clip.id,
                beforeBaseTransform = clip.baseTransform,
                beforeKeyframes = clip.keyframes,
                afterBaseTransform = ClipTransform(),
                afterKeyframes = clip.keyframes,
                label = "Reset Clip Transform",
                mergeKey = null
            )
        )
        if (clip.panZoom.enabled) {
            dispatchCommand(
                MainClipPanZoomCommand(
                    clipId = clip.id,
                    before = clip.panZoom,
                    after = PanZoomSpec(),
                    label = "Reset Pan & Zoom"
                )
            )
        }
        _feedback.tryEmit("Reset transform, crop & zoom")
    }

    fun updateSelectedClipPanZoom(spec: PanZoomSpec) {
        val targetId = resolveTargetMainClipId() ?: return
        val clip = _uiState.value.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        if (clip.panZoom == spec) return
        dispatchCommand(
            MainClipPanZoomCommand(
                clipId = clip.id,
                before = clip.panZoom,
                after = spec,
                label = if (spec.enabled) "Pan & Zoom" else "Disable Pan & Zoom"
            )
        )
    }

    fun updateSelectedCutout(settings: AiCutoutSettings) {
        val state = _uiState.value
        val sel = state.selection
        if (sel is SelectedItem.OverlayItem) {
            val before = state.timeline.overlays.firstOrNull { it.id == sel.overlayId } ?: return
            if (before.aiCutout == settings) return
            dispatchCommand(
                OverlayPropertyCommand(
                    overlayId = sel.overlayId,
                    before = before,
                    after = before.copy(aiCutout = settings),
                    label = if (settings.enabled) "AI Cutout Overlay" else "Disable Cutout"
                )
            )
            return
        }
        val targetId = resolveTargetMainClipId() ?: return
        val clip = state.timeline.mainClips.firstOrNull { it.id == targetId } ?: return
        if (clip.aiCutout == settings) return
        dispatchCommand(
            MainClipCutoutCommand(
                clipId = targetId,
                before = clip.aiCutout,
                after = settings,
                label = if (settings.enabled) "AI Subject Cutout" else "Disable AI Cutout"
            )
        )
    }

    fun importCustomCutoutBackground(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            val result = repository.mediaStorage.importImageFromUri(uri)
            _uiState.update { it.copy(isImporting = false) }
            result.onSuccess { meta ->
                val state = _uiState.value
                val currentCutout = state.selectedOverlay?.aiCutout
                    ?: (state.selectedMainClip ?: state.timeline.mainClipAt(state.playheadMs)?.clip)?.aiCutout
                    ?: AiCutoutSettings()
                updateSelectedCutout(
                    currentCutout.copy(
                        enabled = true,
                        backgroundMode = CutoutBackgroundMode.CUSTOM_IMAGE,
                        customBackgroundUri = meta.uriString
                    )
                )
                _feedback.tryEmit("Applied custom cutout background")
            }.onFailure {
                _feedback.tryEmit("Could not load background photo")
            }
        }
    }

    private data class CaptionAudioTarget(
        val uri: String,
        val trimStartMs: Long,
        val trimEndMs: Long,
        val timelineStartMs: Long,
        val label: String
    )

    private fun resolveCaptionAudioTarget(): CaptionAudioTarget? {
        val state = _uiState.value
        return when (val sel = state.selection) {
            is SelectedItem.AudioItem -> state.timeline.audioClips.firstOrNull { it.id == sel.audioId }?.let {
                CaptionAudioTarget(it.uri, it.trimStartMs, it.trimEndMs, it.startTimeMs, it.displayName)
            }
            is SelectedItem.MainClipItem -> state.timeline.mainClipRanges()
                .firstOrNull { it.clip.id == sel.clipId && it.clip.mediaType == MainMediaType.VIDEO }
                ?.let { CaptionAudioTarget(it.clip.uri, it.clip.trimStartMs, it.clip.trimEndMs, it.startMs, it.clip.displayName) }
            else -> null
        } ?: state.timeline.mainClipAt(state.playheadMs)
            ?.takeIf { it.clip.mediaType == MainMediaType.VIDEO }
            ?.let { CaptionAudioTarget(it.clip.uri, it.clip.trimStartMs, it.clip.trimEndMs, it.startMs, it.clip.displayName) }
            ?: state.timeline.audioClips.firstOrNull()?.let {
                CaptionAudioTarget(it.uri, it.trimStartMs, it.trimEndMs, it.startTimeMs, it.displayName)
            }
            ?: state.timeline.mainClipRanges().firstOrNull { it.clip.mediaType == MainMediaType.VIDEO }?.let {
                CaptionAudioTarget(it.clip.uri, it.clip.trimStartMs, it.clip.trimEndMs, it.startMs, it.clip.displayName)
            }
    }

    fun runGeminiAutoCaptions(
        languageHint: String,
        outputMode: CaptionOutputMode = CaptionOutputMode.ORIGINAL_SCRIPT,
        targetOutputLanguage: String = "English"
    ) {
        pausePlayback()
        val target = resolveCaptionAudioTarget()
        if (target == null) {
            _uiState.update {
                it.copy(autoCaptionError = "Add a video or audio clip first to transcribe speech.")
            }
            return
        }

        val activeProvider = SecureCredentialStore.getInstance(appContext).aiState.value
            .effectiveProviderFor(com.example.ai.AiFeatureSlot.CAPTIONS)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    autoCaptionLoading = true,
                    autoCaptionStatus = "Extracting audio from ${target.label}…",
                    autoCaptionError = null
                )
            }
            try {
                val slices = AudioClipExtractor.extractChunkedForTranscription(
                    context = appContext,
                    uriString = target.uri,
                    trimStartMs = target.trimStartMs,
                    trimEndMs = target.trimEndMs,
                    onChunkExtracting = { idx, total ->
                        val chunkLabel = if (total > 1) " (chunk $idx/$total)" else ""
                        _uiState.update {
                            it.copy(autoCaptionStatus = "Extracting audio from ${target.label}$chunkLabel…")
                        }
                    }
                ).getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            autoCaptionLoading = false,
                            autoCaptionStatus = null,
                            autoCaptionError = err.localizedMessage ?: "No audio track found in clip."
                        )
                    }
                    return@launch
                }

                val modeBadge = when (outputMode) {
                    CaptionOutputMode.ORIGINAL_SCRIPT -> languageHint
                    CaptionOutputMode.TRANSLATE -> "$languageHint → $targetOutputLanguage"
                    CaptionOutputMode.PHONETIC_ENGLISH -> "$languageHint → English Phonetic"
                }

                val combinedCaptions = mutableListOf<CaptionClip>()
                var lastChunkError: Throwable? = null

                for (slice in slices) {
                    val progressTag = if (slice.totalChunks > 1) {
                        "chunk ${slice.index + 1}/${slice.totalChunks} "
                    } else ""
                    _uiState.update {
                        it.copy(
                            autoCaptionStatus = "Transcribing ${progressTag}with ${activeProvider.shortBadge} ($modeBadge)…"
                        )
                    }

                    val chunkResult = MultiProviderTranscriptionEngine.transcribe(
                        context = appContext,
                        payload = slice.payload,
                        clipStartOnTimelineMs = target.timelineStartMs + slice.chunkOffsetMs,
                        languageHint = languageHint,
                        outputMode = outputMode,
                        targetOutputLanguage = targetOutputLanguage
                    )
                    chunkResult.onSuccess { chunkCaptions ->
                        combinedCaptions += chunkCaptions
                    }.onFailure { err ->
                        lastChunkError = err
                        // Abort early on authentication / API-key / App Check errors instead of failing every chunk
                        val msg = err.localizedMessage.orEmpty()
                        val isFatalConfig = msg.contains("401") ||
                            msg.contains("403") ||
                            msg.contains("API key", ignoreCase = true) ||
                            msg.contains("App Check", ignoreCase = true)
                        if (isFatalConfig) {
                            _uiState.update {
                                it.copy(
                                    autoCaptionLoading = false,
                                    autoCaptionStatus = null,
                                    autoCaptionError = msg
                                )
                            }
                            return@launch
                        }
                    }
                }

                if (combinedCaptions.isNotEmpty()) {
                    val orderedCaptions = combinedCaptions.sortedBy { it.startTimeMs }
                    dispatchCommand(
                        command = AddCaptionsCommand(orderedCaptions, "AI Captions ($modeBadge)"),
                        newSelection = SelectedItem.CaptionItem(orderedCaptions.first().id),
                        newInspector = InspectorTab.CAPTIONS
                    )
                    _uiState.update {
                        it.copy(
                            autoCaptionLoading = false,
                            autoCaptionStatus = "Added ${orderedCaptions.size} synced captions ($modeBadge)",
                            autoCaptionError = null
                        )
                    }
                    _feedback.tryEmit("Transcribed ${orderedCaptions.size} timed captions ($modeBadge)")
                } else {
                    _uiState.update {
                        it.copy(
                            autoCaptionLoading = false,
                            autoCaptionStatus = null,
                            autoCaptionError = lastChunkError?.localizedMessage
                                ?: "Transcription failed. Try AI Login or Offline Models."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        autoCaptionLoading = false,
                        autoCaptionStatus = null,
                        autoCaptionError = e.localizedMessage ?: "Auto caption transcription failed."
                    )
                }
            }
        }
    }

    /**
     * Deletes all captions on the active timeline in one atomic undoable command.
     * Returns the number of captions removed so the UI can present an instant Undo snackbar.
     */
    fun deleteAllCaptions(): Int {
        val existing = _uiState.value.timeline.captions
        if (existing.isEmpty()) return 0
        val nextSelection = if (_uiState.value.selection is SelectedItem.CaptionItem) {
            SelectedItem.None
        } else {
            _uiState.value.selection
        }
        dispatchCommand(
            command = ClearAllCaptionsCommand(existing, "Delete All Captions (${existing.size})"),
            newSelection = nextSelection
        )
        _uiState.update {
            it.copy(
                autoCaptionStatus = "Deleted ${existing.size} captions (tap Undo to restore)",
                autoCaptionError = null
            )
        }
        return existing.size
    }

    /**
     * Applies a uniform font size (clamped to 6..120sp) to all captions on the timeline
     * in a single atomic undoable command. Returns the number of captions updated.
     */
    fun applyCaptionSizeToAll(fontSizeSp: Float): Int {
        val existing = _uiState.value.timeline.captions
        if (existing.isEmpty()) return 0
        val clamped = fontSizeSp.coerceIn(
            com.example.model.CAPTION_FONT_SIZE_MIN_SP,
            com.example.model.CAPTION_FONT_SIZE_MAX_SP
        )
        val previousSizes = existing.associate { it.id to it.fontSizeSp }
        dispatchCommand(
            command = ApplyCaptionSizeToAllCommand(
                newFontSizeSp = clamped,
                previousSizesById = previousSizes,
                label = "Resize All Captions (${clamped.toInt()}sp)"
            )
        )
        _uiState.update {
            it.copy(
                autoCaptionStatus = "Applied ${clamped.toInt()}sp to ${existing.size} captions (tap Undo to revert)",
                autoCaptionError = null
            )
        }
        return existing.size
    }

    /**
     * Applies the selected caption's In/Out transitions, durations, easing, and custom keyframes
     * to every caption on the timeline in a single atomic undoable command.
     */
    fun applyCaptionAnimationToAll(source: CaptionClip): Int {
        val existing = _uiState.value.timeline.captions
        if (existing.isEmpty()) return 0
        val target = com.example.history.CaptionAnimationSnapshot(
            entranceAnimation = source.entranceAnimation,
            exitAnimation = source.exitAnimation,
            entranceDurationMs = source.entranceDurationMs,
            exitDurationMs = source.exitDurationMs,
            animationEasing = source.animationEasing,
            keyframes = source.keyframes
        )
        val previousMap = existing.associate { cap ->
            cap.id to com.example.history.CaptionAnimationSnapshot(
                entranceAnimation = cap.entranceAnimation,
                exitAnimation = cap.exitAnimation,
                entranceDurationMs = cap.entranceDurationMs,
                exitDurationMs = cap.exitDurationMs,
                animationEasing = cap.animationEasing,
                keyframes = cap.keyframes
            )
        }
        dispatchCommand(
            command = com.example.history.ApplyCaptionAnimationToAllCommand(
                target = target,
                previousById = previousMap,
                label = "Apply ${source.entranceAnimation.displayName}/${source.exitAnimation.displayName} to All"
            )
        )
        _uiState.update {
            it.copy(
                autoCaptionStatus = "Applied ${source.entranceAnimation.displayName} → ${source.exitAnimation.displayName} to ${existing.size} captions",
                autoCaptionError = null
            )
        }
        return existing.size
    }

    fun runOfflineVideoAutoCaptions(
        languageHint: String,
        outputMode: CaptionOutputMode = CaptionOutputMode.ORIGINAL_SCRIPT,
        targetOutputLanguage: String = "English"
    ) {
        pausePlayback()
        val target = resolveCaptionAudioTarget()
        if (target == null) {
            _uiState.update {
                it.copy(autoCaptionError = "Add a video or audio clip first to transcribe offline.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    autoCaptionLoading = true,
                    autoCaptionStatus = "Preparing offline speech model ($languageHint)…",
                    autoCaptionError = null
                )
            }
            try {
                val manager = OfflineSpeechModelManager.getInstance(appContext)
                val result = manager.transcribeClipOffline(
                    uriString = target.uri,
                    trimStartMs = target.trimStartMs,
                    trimEndMs = target.trimEndMs,
                    timelineOffsetMs = target.timelineStartMs,
                    languageHint = languageHint,
                    onStatus = { status ->
                        _uiState.update { it.copy(autoCaptionStatus = status) }
                    }
                )
                result.onSuccess { rawCaptions ->
                    val finalCaptions: List<CaptionClip> = when (outputMode) {
                        CaptionOutputMode.ORIGINAL_SCRIPT -> rawCaptions
                        CaptionOutputMode.PHONETIC_ENGLISH -> {
                            _uiState.update { it.copy(autoCaptionStatus = "Converting to Phonetic English…") }
                            rawCaptions.map { cap ->
                                cap.copy(text = PhoneticTransliterator.toPhoneticEnglish(cap.text))
                            }
                        }
                        CaptionOutputMode.TRANSLATE -> {
                            _uiState.update { it.copy(autoCaptionStatus = "Translating captions → $targetOutputLanguage…") }
                            MultiProviderTranscriptionEngine.transformExistingCaptions(
                                context = appContext,
                                captions = rawCaptions,
                                outputMode = CaptionOutputMode.TRANSLATE,
                                targetOutputLanguage = targetOutputLanguage
                            ).getOrElse { translateErr ->
                                _uiState.update {
                                    it.copy(
                                        autoCaptionError = "Recognized offline speech, but translation to $targetOutputLanguage needed AI Login (${translateErr.localizedMessage}). Keeping original captions."
                                    )
                                }
                                rawCaptions
                            }
                        }
                    }
                    val suffix = when (outputMode) {
                        CaptionOutputMode.ORIGINAL_SCRIPT -> languageHint
                        CaptionOutputMode.PHONETIC_ENGLISH -> "$languageHint → English Phonetic"
                        CaptionOutputMode.TRANSLATE -> "$languageHint → $targetOutputLanguage"
                    }
                    dispatchCommand(
                        command = AddCaptionsCommand(finalCaptions, "Offline Captions ($suffix)"),
                        newSelection = SelectedItem.CaptionItem(finalCaptions.first().id),
                        newInspector = InspectorTab.CAPTIONS
                    )
                    _uiState.update {
                        it.copy(
                            autoCaptionLoading = false,
                            autoCaptionStatus = "Added ${finalCaptions.size} captions ($suffix)"
                        )
                    }
                    _feedback.tryEmit("Transcribed ${finalCaptions.size} captions ($suffix)")
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(
                            autoCaptionLoading = false,
                            autoCaptionStatus = null,
                            autoCaptionError = err.localizedMessage ?: "Offline transcription failed."
                        )
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        autoCaptionLoading = false,
                        autoCaptionStatus = null,
                        autoCaptionError = e.localizedMessage ?: "Offline transcription failed."
                    )
                }
            }
        }
    }

    fun transformExistingCaptions(
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String
    ) {
        val currentCaptions = _uiState.value.timeline.captions
        if (currentCaptions.isEmpty()) {
            _uiState.update { it.copy(autoCaptionError = "Generate or add captions first.") }
            return
        }
        viewModelScope.launch {
            val label = if (outputMode == CaptionOutputMode.TRANSLATE) {
                "Translating ${currentCaptions.size} captions → $targetOutputLanguage…"
            } else {
                "Converting ${currentCaptions.size} captions → English Phonetic…"
            }
            _uiState.update {
                it.copy(autoCaptionLoading = true, autoCaptionStatus = label, autoCaptionError = null)
            }
            val result = MultiProviderTranscriptionEngine.transformExistingCaptions(
                context = appContext,
                captions = currentCaptions,
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )
            result.onSuccess { converted ->
                val cmdLabel = if (outputMode == CaptionOutputMode.TRANSLATE) {
                    "Translate Captions ($targetOutputLanguage)"
                } else {
                    "Phonetic English Captions"
                }
                dispatchCommand(
                    command = ReplaceCaptionsCommand(currentCaptions, converted, cmdLabel),
                    newSelection = converted.firstOrNull()?.let { SelectedItem.CaptionItem(it.id) },
                    newInspector = InspectorTab.CAPTIONS
                )
                _uiState.update {
                    it.copy(
                        autoCaptionLoading = false,
                        autoCaptionStatus = "Updated ${converted.size} captions ($cmdLabel)",
                        autoCaptionError = null
                    )
                }
                _feedback.tryEmit("Updated ${converted.size} captions!")
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        autoCaptionLoading = false,
                        autoCaptionStatus = null,
                        autoCaptionError = err.localizedMessage ?: "Failed to convert captions."
                    )
                }
            }
        }
    }

    fun startOfflineMicDictation(
        languageHint: String = "Auto",
        outputMode: CaptionOutputMode = CaptionOutputMode.ORIGINAL_SCRIPT
    ) {
        if (_uiState.value.isLiveMicDictating) return
        if (_uiState.value.isRecordingVoiceover) stopVoiceoverRecording()
        val langTag = OfflineLanguageCatalog.bcp47ForName(languageHint)
        val phonetic = outputMode == CaptionOutputMode.PHONETIC_ENGLISH
        _uiState.update {
            it.copy(
                autoCaptionError = null,
                autoCaptionStatus = if (phonetic) {
                    "Listening ($languageHint → English Phonetic)…"
                } else {
                    "Listening ($languageHint) via device mic…"
                }
            )
        }
        offlineSpeechEngine.start(
            languageTag = langTag,
            currentPlayheadMs = { _uiState.value.playheadMs },
            onPartialText = { partial ->
                val display = if (phonetic) PhoneticTransliterator.toPhoneticEnglish(partial) else partial
                _uiState.update { it.copy(liveMicPartialText = display) }
            },
            onFinalPhrase = { phrase, startMs, endMs ->
                val rawClean = phrase.trim()
                val clean = if (phonetic) PhoneticTransliterator.toPhoneticEnglish(rawClean) else rawClean
                if (clean.isNotEmpty()) {
                    val caption = CaptionClip(
                        text = clean,
                        startTimeMs = startMs.coerceAtLeast(0L),
                        endTimeMs = endMs.coerceAtLeast(startMs + 800L),
                        animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT
                    )
                    dispatchCommand(
                        command = AddCaptionsCommand(listOf(caption), "Mic Caption"),
                        newSelection = SelectedItem.CaptionItem(caption.id),
                        newInspector = InspectorTab.CAPTIONS
                    )
                    _uiState.update { it.copy(liveMicPartialText = "") }
                }
            },
            onError = { errMsg ->
                _uiState.update {
                    it.copy(
                        isLiveMicDictating = false,
                        liveMicPartialText = "",
                        autoCaptionStatus = null,
                        autoCaptionError = errMsg
                    )
                }
            },
            onListeningChanged = { active ->
                _uiState.update {
                    it.copy(
                        isLiveMicDictating = active,
                        autoCaptionStatus = if (active) "Listening offline… speak now" else null
                    )
                }
            }
        )
    }

    fun stopOfflineMicDictation() {
        offlineSpeechEngine.stop()
        _uiState.update {
            it.copy(
                isLiveMicDictating = false,
                liveMicPartialText = "",
                autoCaptionStatus = null
            )
        }
    }

    fun synthesizeLocalTtsToTimeline(
        script: String,
        languageDisplayName: String,
        profile: LocalVoiceCloneProfile,
        pitch: Float,
        speed: Float,
        onComplete: () -> Unit = {}
    ) {
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(localTtsSynthesizing = true, localTtsError = null) }
            val result = LocalTtsVoiceEngine.synthesizeToTimelineWav(
                context = appContext,
                text = script,
                languageDisplayName = languageDisplayName,
                profile = profile,
                pitch = pitch,
                speed = speed
            )
            result.onSuccess { synth ->
                val state = _uiState.value
                val targetLane = findOpenAudioLane(state.timeline.audioClips, state.playheadMs)
                val clip = AudioClip(
                    laneIndex = targetLane,
                    displayName = synth.displayName,
                    uri = synth.uriString,
                    startTimeMs = state.playheadMs,
                    sourceDurationMs = synth.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = synth.durationMs,
                    waveformPeaks = synth.waveformPeaks
                )
                dispatchCommand(
                    command = AddAudioClipCommand(clip, "Local AI Voice (${profile.displayName})"),
                    newSelection = SelectedItem.AudioItem(clip.id),
                    newInspector = InspectorTab.AUDIO
                )
                _uiState.update { it.copy(localTtsSynthesizing = false, localTtsError = null) }
                _feedback.tryEmit("Added offline voice track (${String.format("%.1fs", synth.durationMs / 1000f)})")
                onComplete()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        localTtsSynthesizing = false,
                        localTtsError = err.localizedMessage ?: "Failed to synthesize offline voice."
                    )
                }
            }
        }
    }

    fun cloneVoiceFromActiveTimelineClip(
        provider: OnlineVoiceCloneProvider,
        voiceName: String,
        onResult: (Result<ClonedVoiceProfile>) -> Unit
    ) {
        val target = resolveCaptionAudioTarget()
        if (target == null) {
            onResult(Result.failure(IllegalStateException("Select a video or audio clip on the timeline first.")))
            return
        }
        viewModelScope.launch {
            val extracted = AudioClipExtractor.extractForTranscription(
                context = appContext,
                uriString = target.uri,
                trimStartMs = target.trimStartMs,
                trimEndMs = minOf(target.trimEndMs, target.trimStartMs + 25_000L)
            )
            extracted.onSuccess { payload ->
                val res = OnlineVoiceCloneTtsEngine.cloneVoiceFromAudioBytes(
                    context = appContext,
                    provider = provider,
                    voiceName = voiceName,
                    audioBytes = payload.bytes,
                    fileName = "timeline_sample.${payload.fileExtension}",
                    mimeType = payload.mimeType
                )
                onResult(res)
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun synthesizeOnlineVoiceCloneToTimeline(
        provider: OnlineVoiceCloneProvider,
        voiceId: String,
        voiceLabel: String,
        script: String,
        languageDisplayName: String,
        stability: Float,
        similarity: Float,
        speed: Float,
        onComplete: () -> Unit = {}
    ) {
        pausePlayback()
        viewModelScope.launch {
            _uiState.update { it.copy(localTtsSynthesizing = true, localTtsError = null) }
            val result = OnlineVoiceCloneTtsEngine.synthesizeSpeechToTimeline(
                context = appContext,
                provider = provider,
                voiceId = voiceId,
                voiceLabel = voiceLabel,
                text = script,
                languageDisplayName = languageDisplayName,
                stability = stability,
                similarityBoost = similarity,
                speed = speed
            )
            result.onSuccess { synth ->
                val state = _uiState.value
                val targetLane = findOpenAudioLane(state.timeline.audioClips, state.playheadMs)
                val clip = AudioClip(
                    laneIndex = targetLane,
                    displayName = synth.displayName,
                    uri = synth.uriString,
                    startTimeMs = state.playheadMs,
                    sourceDurationMs = synth.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = synth.durationMs,
                    waveformPeaks = synth.waveformPeaks
                )
                dispatchCommand(
                    command = AddAudioClipCommand(clip, "Cloned Voice (${provider.shortBadge})"),
                    newSelection = SelectedItem.AudioItem(clip.id),
                    newInspector = InspectorTab.AUDIO
                )
                _uiState.update { it.copy(localTtsSynthesizing = false, localTtsError = null) }
                _feedback.tryEmit("Added ${provider.shortBadge} voice (${String.format("%.1fs", synth.durationMs / 1000f)})")
                onComplete()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        localTtsSynthesizing = false,
                        localTtsError = err.localizedMessage ?: "Online AI voice synthesis failed."
                    )
                }
            }
        }
    }

    val automationBridge: EditorAutomationBridge = object : EditorAutomationBridge {
        override fun getTimelineSummaryJson(): org.json.JSONObject {
            val st = _uiState.value
            return org.json.JSONObject()
                .put("projectId", st.projectId)
                .put("projectTitle", st.projectTitle)
                .put("aspectRatio", st.aspectRatio.label)
                .put("playheadMs", st.playheadMs)
                .put("totalDurationMs", st.timeline.totalDurationMs)
                .put("mainClips", st.timeline.mainClips.size)
                .put("overlays", st.timeline.overlays.size)
                .put("audioClips", st.timeline.audioClips.size)
                .put("captions", st.timeline.captions.size)
                .put("fxLayers", st.timeline.fxLayers.size)
                .put("exportResolution", st.exportConfig.resolution.label)
                .put("exportFps", st.exportConfig.fps)
                .put("exportCodec", st.exportConfig.codec.label)
                .put("tenBitColor", st.exportConfig.tenBitColor)
        }

        override fun addTextOverlay(text: String, durationMs: Long): org.json.JSONObject {
            val st = _uiState.value
            val nextZ = (st.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
            val layer = OverlayLayer(
                type = OverlayType.TEXT,
                zIndex = nextZ,
                startTimeMs = st.playheadMs,
                durationMs = durationMs,
                text = text,
                displayName = text.take(24)
            )
            viewModelScope.launch {
                dispatchCommand(
                    command = AddOverlayCommand(layer, "MCP Add Title"),
                    newSelection = SelectedItem.OverlayItem(layer.id),
                    newInspector = InspectorTab.TEXT_STYLE
                )
            }
            return org.json.JSONObject()
                .put("status", "ok")
                .put("overlayId", layer.id)
                .put("text", text)
                .put("startTimeMs", layer.startTimeMs)
        }

        override fun addCaption(text: String, durationMs: Long): org.json.JSONObject {
            val st = _uiState.value
            val cue = CaptionClip(
                text = text,
                startTimeMs = st.playheadMs,
                endTimeMs = st.playheadMs + durationMs,
                animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT
            )
            viewModelScope.launch {
                dispatchCommand(
                    command = AddCaptionsCommand(listOf(cue), "MCP Add Caption"),
                    newSelection = SelectedItem.CaptionItem(cue.id),
                    newInspector = InspectorTab.CAPTIONS
                )
            }
            return org.json.JSONObject()
                .put("status", "ok")
                .put("captionId", cue.id)
                .put("startTimeMs", cue.startTimeMs)
                .put("endTimeMs", cue.endTimeMs)
        }

        override fun splitAtPlayhead(): org.json.JSONObject {
            val atMs = _uiState.value.playheadMs
            viewModelScope.launch { splitSelectedAtPlayhead() }
            return org.json.JSONObject().put("status", "ok").put("splitAtMs", atMs)
        }

        override fun applyFilterPreset(presetName: String): org.json.JSONObject {
            val preset = FilterPreset.entries.firstOrNull {
                it.name.equals(presetName, ignoreCase = true) ||
                    it.displayName.equals(presetName, ignoreCase = true)
            } ?: FilterPreset.TEAL_ORANGE
            viewModelScope.launch { updateSelectedFilter(preset, 1f) }
            return org.json.JSONObject().put("status", "ok").put("appliedFilter", preset.name)
        }

        override fun setExportSettings(
            resolution: String?,
            fps: Int?,
            codec: String?,
            tenBit: Boolean?
        ): org.json.JSONObject {
            val current = _uiState.value.exportConfig
            val nextRes = when (resolution?.uppercase()) {
                "720P", "HD_720P" -> ExportResolution.HD_720P
                "1080P", "FHD_1080P" -> ExportResolution.FHD_1080P
                "4K", "UHD_4K" -> ExportResolution.UHD_4K
                else -> current.resolution
            }
            val nextFps = fps?.takeIf { it in listOf(24, 30, 60) } ?: current.fps
            val nextCodec = if (codec != null) ExportVideoCodec.fromNameOrDefault(codec) else current.codec
            val nextTenBit = tenBit ?: current.tenBitColor
            val updated = current.copy(
                resolution = nextRes,
                fps = nextFps,
                codec = nextCodec,
                tenBitColor = nextTenBit
            )
            viewModelScope.launch { updateExportConfig(updated) }
            return org.json.JSONObject()
                .put("status", "ok")
                .put("resolution", updated.resolution.label)
                .put("fps", updated.fps)
                .put("codec", updated.codec.label)
                .put("tenBitColor", updated.tenBitColor)
        }

        override fun queueBackgroundRender(): org.json.JSONObject {
            viewModelScope.launch { queueCurrentProjectForBackgroundExport() }
            return org.json.JSONObject()
                .put("status", "queued")
                .put("projectId", _uiState.value.projectId)
        }
    }

    // --- Smart Editing, Before/After Compare, Doodle, Chapters, Dual Captions, Brand Kit & Project Bundles ---

    fun toggleCompareBeforeAfter() {
        _uiState.update { it.copy(compareBeforeAfter = !it.compareBeforeAfter) }
    }

    fun clearSmartToolStatus() {
        _uiState.update { it.copy(smartToolStatus = null) }
    }

    fun runAutoSilenceRemover(clipId: String, thresholdDb: Float, minSilenceMs: Long) {
        pausePlayback()
        val state = _uiState.value
        val clipIndex = state.timeline.mainClips.indexOfFirst { it.id == clipId }
        if (clipIndex < 0) return
        val clip = state.timeline.mainClips[clipIndex]
        viewModelScope.launch {
            _uiState.update { it.copy(smartToolProcessing = true, smartToolStatus = "Scanning audio peaks for silent pauses…") }
            val peaks = com.example.media.SmartEditingEngine.analyzeClipAudioPeaks(appContext, clip)
            val silences = com.example.media.SmartEditingEngine.detectSilenceRanges(
                peaks = peaks,
                clipDurationMs = clip.durationMs,
                silenceThresholdDb = thresholdDb,
                minSilenceMs = minSilenceMs
            )
            if (silences.isEmpty()) {
                _uiState.update {
                    it.copy(
                        smartToolProcessing = false,
                        smartToolStatus = "No silent pauses below ${thresholdDb.toInt()} dB found. Try raising the threshold."
                    )
                }
                return@launch
            }
            val splitClips = com.example.media.SmartEditingEngine.planJumpCutClips(clip, silences)
            val nextMain = state.timeline.mainClips.toMutableList().apply {
                removeAt(clipIndex)
                addAll(clipIndex, splitClips)
            }
            historyManager.breakCoalescing()
            dispatchCommand(
                ReplaceMainClipsCommand(
                    beforeClips = state.timeline.mainClips,
                    afterClips = nextMain,
                    label = "Auto Silence Remove (${silences.size} cuts)"
                ),
                newSelection = SelectedItem.MainClipItem(splitClips.first().id)
            )
            val msg = "Jump-Cut AI removed ${silences.size} silent pause(s) → ${splitClips.size} tight segments"
            _uiState.update { it.copy(smartToolProcessing = false, smartToolStatus = msg) }
            _feedback.tryEmit(msg)
        }
    }

    fun runAutoBeatSync(beatsPerCut: Int) {
        pausePlayback()
        val state = _uiState.value
        val beats = state.timeline.audioClips.flatMap { it.timelineBeatPositionsMs() }.distinct().sorted()
        val effectiveBeats = if (beats.size >= 2) {
            beats
        } else {
            // Fallback steady 120 BPM musical grid (every 500ms) when audio track has not been beat-analyzed yet
            (0L..state.timeline.totalDurationMs.coerceAtLeast(10_000L) step 500L).toList()
        }
        val synced = com.example.media.SmartEditingEngine.planBeatSyncClips(
            clips = state.timeline.mainClips,
            beatPositionsMs = effectiveBeats,
            beatsPerCut = beatsPerCut
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            ReplaceMainClipsCommand(
                beforeClips = state.timeline.mainClips,
                afterClips = synced,
                label = "Auto-Beat Sync (${synced.size} clips)"
            )
        )
        val msg = "Synced ${synced.size} clip cuts to music beats (every $beatsPerCut beat)"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun runAutoReframe916(clipId: String, zoomScale: Float) {
        pausePlayback()
        val state = _uiState.value
        val clip = state.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        val reframedKfs = com.example.media.SmartEditingEngine.generateAutoReframeKeyframes(
            clip = clip,
            reframeScale = zoomScale
        )
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            aspectRatio = AspectRatio.PORTRAIT_9_16,
            timeline = beforeDoc.timeline.copy(
                mainClips = beforeDoc.timeline.mainClips.map {
                    if (it.id == clipId) it.copy(keyframes = reframedKfs) else it
                }
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Auto-Reframe 9:16",
                category = CommandCategory.MOTION
            )
        )
        val msg = "Auto-Reframed to 9:16 Reels/Shorts with ${reframedKfs.size} subject-tracking keyframes"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun runMotionTrackOverlay(overlayId: String, anchorX: Float, anchorY: Float) {
        pausePlayback()
        val state = _uiState.value
        val layer = state.timeline.overlays.firstOrNull { it.id == overlayId } ?: return
        val tracked = com.example.media.SmartEditingEngine.generateMotionTrackKeyframes(
            startTimeMs = layer.startTimeMs,
            durationMs = layer.durationMs,
            anchorX = anchorX,
            anchorY = anchorY
        )
        val updated = layer.copy(
            motionTrack = MotionTrackData(
                enabled = true,
                targetAnchorX = anchorX,
                targetAnchorY = anchorY,
                keyframes = tracked
            ),
            keyframes = tracked.map { pt ->
                TransformKeyframe(
                    timeOffsetMs = (pt.timeMs - layer.startTimeMs).coerceIn(0L, layer.durationMs),
                    offsetX = pt.normX,
                    offsetY = pt.normY,
                    scale = layer.scale,
                    rotationDegrees = layer.rotationDegrees,
                    opacity = layer.opacity,
                    easing = KeyframeEasing.LINEAR
                )
            }
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            OverlayPropertyCommand(
                overlayId = overlayId,
                before = layer,
                after = updated,
                label = "Motion Track Layer",
                mergeKey = null
            )
        )
        val msg = "Pinned layer to tracked subject (${tracked.size} tracking points)"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun toggleReverseClip(clipId: String) {
        val state = _uiState.value
        val clip = state.timeline.mainClips.firstOrNull { it.id == clipId } ?: return
        val nextRev = !clip.isReversed
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                mainClips = beforeDoc.timeline.mainClips.map {
                    if (it.id == clipId) it.copy(isReversed = nextRev) else it
                }
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = if (nextRev) "Reverse Clip" else "Restore Forward Clip"
            )
        )
        val msg = if (nextRev) "Reversed '${clip.displayName}'" else "Restored forward playback on '${clip.displayName}'"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun createCompoundClipGroup() {
        val state = _uiState.value
        if (state.timeline.mainClips.size < 2) return
        val groupId = java.util.UUID.randomUUID().toString()
        val groupName = "Compound #${state.timeline.compoundGroups.size + 1}"
        val ids = state.timeline.mainClips.map { it.id }
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                mainClips = beforeDoc.timeline.mainClips.map { it.copy(compoundGroupId = groupId) },
                compoundGroups = beforeDoc.timeline.compoundGroups + CompoundClipGroup(groupId, groupName, ids)
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Group $groupName"
            )
        )
        val msg = "Grouped ${ids.size} clips into $groupName"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun ungroupCompoundClips() {
        val state = _uiState.value
        if (state.timeline.compoundGroups.isEmpty()) return
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                mainClips = beforeDoc.timeline.mainClips.map { it.copy(compoundGroupId = null) },
                compoundGroups = emptyList()
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Ungroup Compound Clips"
            )
        )
        val msg = "Ungrouped compound clips"
        _uiState.update { it.copy(smartToolStatus = msg) }
        _feedback.tryEmit(msg)
    }

    fun updateSplitScreenLayout(layout: SplitScreenLayout, borderDp: Float) {
        val state = _uiState.value
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                splitScreenLayout = layout,
                splitScreenBorderDp = borderDp.coerceIn(0f, 12f)
            )
        )
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Layout: ${layout.displayName}",
                mergeKey = "split_screen_layout"
            )
        )
    }

    fun runColorMatch(referenceClipId: String, targetClipId: String) {
        val state = _uiState.value
        val refClip = state.timeline.mainClips.firstOrNull { it.id == referenceClipId } ?: return
        val tgtClip = state.timeline.mainClips.firstOrNull { it.id == targetClipId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(smartToolProcessing = true, smartToolStatus = "Sampling reference frame histogram…") }
            val refBmp = com.example.media.FrameThumbnailExtractor.extractClipFrameBitmap(appContext, refClip, refClip.durationMs / 2L, 256)
            val tgtBmp = com.example.media.FrameThumbnailExtractor.extractClipFrameBitmap(appContext, tgtClip, tgtClip.durationMs / 2L, 256)
            if (refBmp == null || tgtBmp == null) {
                _uiState.update { it.copy(smartToolProcessing = false, smartToolStatus = "Could not decode frames for color match.") }
                return@launch
            }
            val refStats = com.example.media.FrameThumbnailExtractor.computeBitmapColorStats(refBmp)
            val tgtStats = com.example.media.FrameThumbnailExtractor.computeBitmapColorStats(tgtBmp)
            val matched = com.example.media.SmartEditingEngine.computeColorMatchAdjustments(refStats, tgtStats)
            historyManager.breakCoalescing()
            dispatchCommand(
                ColorGradeCommand(
                    beforeByClipId = mapOf(tgtClip.id to tgtClip.colorAdjustments),
                    afterByClipId = mapOf(tgtClip.id to matched),
                    label = "Color Match to ${refClip.displayName.take(14)}"
                )
            )
            val msg = "Matched '${tgtClip.displayName}' color grade to '${refClip.displayName}'"
            _uiState.update { it.copy(smartToolProcessing = false, smartToolStatus = msg) }
            _feedback.tryEmit(msg)
        }
    }

    fun addDoodleStroke(stroke: DoodleStroke) {
        val state = _uiState.value
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(doodleStrokes = beforeDoc.timeline.doodleStrokes + stroke)
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Draw ${stroke.tool.displayName}",
                category = CommandCategory.FX
            )
        )
    }

    fun undoLastDoodleStroke() {
        val state = _uiState.value
        if (state.timeline.doodleStrokes.isEmpty()) return
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(doodleStrokes = beforeDoc.timeline.doodleStrokes.dropLast(1))
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Undo Doodle Stroke",
                category = CommandCategory.FX
            )
        )
    }

    fun clearAllDoodleStrokes() {
        val state = _uiState.value
        if (state.timeline.doodleStrokes.isEmpty()) return
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(doodleStrokes = emptyList())
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Clear Doodles",
                category = CommandCategory.FX
            )
        )
    }

    fun addChapterMarker(title: String, timeMs: Long, colorArgb: Long) {
        val state = _uiState.value
        val marker = TimelineChapterMarker(timeMs = timeMs.coerceAtLeast(0L), title = title.trim().ifBlank { "Chapter" }, colorArgb = colorArgb)
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                chapterMarkers = (beforeDoc.timeline.chapterMarkers + marker).sortedBy { it.timeMs }
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Add Chapter: ${marker.title}"
            )
        )
        _feedback.tryEmit("Added chapter '${marker.title}' at ${formatTimecode(marker.timeMs)}")
    }

    fun deleteChapterMarker(markerId: String) {
        val state = _uiState.value
        val beforeDoc = state.toDocumentState()
        val afterDoc = beforeDoc.copy(
            timeline = beforeDoc.timeline.copy(
                chapterMarkers = beforeDoc.timeline.chapterMarkers.filterNot { it.id == markerId }
            )
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            TimelineSnapshotCommand(
                beforeDocument = beforeDoc,
                afterDocument = afterDoc,
                label = "Delete Chapter Marker"
            )
        )
    }

    fun populateDualLanguageCaptions(targetLang: String, usePhonetic: Boolean) {
        val state = _uiState.value
        val caps = state.timeline.captions
        if (caps.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(autoCaptionLoading = true, autoCaptionStatus = "Generating Dual-Language subtitle lines…") }
            val updated = if (usePhonetic) {
                caps.map { cap ->
                    val phonetic = PhoneticTransliterator.toPhoneticEnglish(cap.text)
                    cap.copy(
                        secondaryText = phonetic.ifBlank { cap.text },
                        showDualLanguage = true
                    )
                }
            } else {
                val translated = MultiProviderTranscriptionEngine.transformExistingCaptions(
                    context = appContext,
                    captions = caps,
                    outputMode = CaptionOutputMode.TRANSLATE,
                    targetOutputLanguage = targetLang
                ).getOrNull()
                if (translated != null && translated.size == caps.size) {
                    caps.mapIndexed { idx, cap ->
                        cap.copy(secondaryText = translated[idx].text, showDualLanguage = true)
                    }
                } else {
                    caps.map { cap ->
                        cap.copy(
                            secondaryText = PhoneticTransliterator.toPhoneticEnglish(cap.text).ifBlank { cap.text },
                            showDualLanguage = true
                        )
                    }
                }
            }
            historyManager.breakCoalescing()
            dispatchCommand(
                ReplaceCaptionsCommand(
                    beforeCaptions = caps,
                    afterCaptions = updated,
                    label = if (usePhonetic) "Dual Captions (Phonetic)" else "Dual Captions ($targetLang)"
                )
            )
            _uiState.update { it.copy(autoCaptionLoading = false, autoCaptionStatus = "Dual-Language subtitles ready (${updated.size} cues)") }
            _feedback.tryEmit("Updated ${updated.size} captions with Dual-Language second line")
        }
    }

    fun insertBrandKitWatermark(config: BrandKitConfig) {
        val state = _uiState.value
        val dur = state.timeline.totalDurationMs.coerceAtLeast(5000L)
        val baseZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val hasLogo = config.includeLogoInWatermark && !config.logoUri.isNullOrBlank()
        val badgeText = config.formattedWatermarkBadge

        historyManager.breakCoalescing()
        var lastLayerId: String? = null

        if (badgeText.isNotBlank()) {
            val textLayer = OverlayLayer(
                type = OverlayType.TEXT,
                displayName = "${config.watermarkPlatform.label} Watermark",
                text = badgeText,
                fontId = config.defaultFontId,
                fontSizeSp = (18f * config.watermarkScale).coerceIn(12f, 34f),
                textColorArgb = config.primaryColorArgb,
                hasStroke = true,
                hasBackground = config.showWatermarkPill,
                backgroundColorArgb = 0xAA0A0C10,
                startTimeMs = 0L,
                durationMs = dur,
                offsetX = config.watermarkCorner.offsetX,
                offsetY = config.watermarkCorner.offsetY,
                opacity = config.watermarkOpacity,
                zIndex = baseZ
            )
            dispatchCommand(
                AddOverlayCommand(textLayer, "Brand Watermark Text"),
                newSelection = SelectedItem.OverlayItem(textLayer.id)
            )
            lastLayerId = textLayer.id
        }

        if (hasLogo) {
            val logoOffsetY = if (badgeText.isNotBlank()) {
                (config.watermarkCorner.offsetY + if (config.watermarkCorner.offsetY >= 0f) -0.10f else 0.10f)
                    .coerceIn(-0.42f, 0.42f)
            } else {
                config.watermarkCorner.offsetY
            }
            val logoLayer = OverlayLayer(
                type = OverlayType.IMAGE,
                displayName = "${config.channelName} Logo",
                imageUri = config.logoUri,
                startTimeMs = 0L,
                durationMs = dur,
                offsetX = config.watermarkCorner.offsetX,
                offsetY = logoOffsetY,
                scale = (0.34f * config.watermarkScale).coerceIn(0.18f, 0.72f),
                opacity = config.watermarkOpacity,
                zIndex = baseZ + 1
            )
            dispatchCommand(
                AddOverlayCommand(logoLayer, "Brand Logo Placement"),
                newSelection = SelectedItem.OverlayItem(logoLayer.id)
            )
            lastLayerId = logoLayer.id
        }

        if (lastLayerId != null) {
            _feedback.tryEmit("Added ${config.watermarkPlatform.label} watermark${if (hasLogo) " + logo" else ""}")
        }
    }

    /**
     * Inserts a standalone Channel Logo overlay onto the timeline spanning the full sequence
     * (or 6s minimum) with the user's chosen corner, scale, opacity, and frame shape.
     */
    fun insertStandaloneLogoOverlay(config: BrandKitConfig) {
        val uri = config.logoUri
        if (uri.isNullOrBlank()) {
            _feedback.tryEmit("Upload a channel logo image first")
            return
        }
        val state = _uiState.value
        val dur = state.timeline.totalDurationMs.coerceAtLeast(6000L)
        val baseZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1
        val normalizedScale = (config.logoOverlayScale * 2.2f).coerceIn(0.12f, 1.4f)
        val clampedOpacity = config.watermarkOpacity.coerceIn(0.10f, 1f)
        val entranceKeyframes = BrandKitManager.buildLogoEntranceKeyframes(
            targetScale = normalizedScale,
            targetOpacity = clampedOpacity,
            offsetX = config.watermarkCorner.offsetX,
            offsetY = config.watermarkCorner.offsetY,
            preset = config.logoEntrancePreset,
            startScaleMultiplier = config.logoEntranceStartScale,
            startRotationDeg = config.logoEntranceStartRotationDeg,
            durationMs = config.logoEntranceDurationMs,
            easing = config.logoEntranceEasing
        )
        val logoLayer = OverlayLayer(
            type = OverlayType.IMAGE,
            displayName = "${config.channelName} Logo",
            imageUri = uri,
            startTimeMs = 0L,
            durationMs = dur,
            offsetX = config.watermarkCorner.offsetX,
            offsetY = config.watermarkCorner.offsetY,
            scale = normalizedScale,
            opacity = clampedOpacity,
            cornerRadiusDp = config.logoShape.cornerDp,
            hasDropShadow = config.logoGlowEnabled,
            keyframes = entranceKeyframes,
            zIndex = baseZ
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            AddOverlayCommand(logoLayer, "Add Channel Logo Overlay"),
            newSelection = SelectedItem.OverlayItem(logoLayer.id)
        )
        _feedback.tryEmit("Added standalone ${config.channelName} logo (${config.watermarkCorner.label} · ${config.logoEntrancePreset.label})")
    }

    fun insertBrandKitCard(config: BrandKitConfig, isIntro: Boolean) {
        val state = _uiState.value
        val cardDur = if (isIntro) 3500L else config.outroDurationMs.coerceIn(2000L, 10_000L)
        val totalDur = state.timeline.totalDurationMs.coerceAtLeast(cardDur)
        val start = if (isIntro) 0L else (totalDur - cardDur).coerceAtLeast(0L)
        val baseZ = (state.timeline.overlays.maxOfOrNull { it.zIndex } ?: 0) + 1

        val iconPrefix = if (!isIntro && config.outroIcon.symbol.isNotEmpty()) "${config.outroIcon.symbol}  " else ""
        val rawComposed = if (isIntro) {
            "${config.introHeadline}\n${config.channelName}"
        } else {
            buildString {
                append("$iconPrefix${config.channelName}")
                if (config.editorName.isNotBlank()) append("\n${config.editorName}")
                append("\n${config.outroHeadline.ifBlank { config.outroTemplate.defaultCta }}")
                val socials = listOfNotNull(
                    config.youtubeHandle.takeIf { it.isNotBlank() }?.let { "YT: $it" },
                    config.instagramHandle.takeIf { it.isNotBlank() }?.let { "IG: $it" }
                )
                if (socials.isNotEmpty()) append("\n${socials.joinToString("  •  ")}")
            }
        }
        val composedText = if (!isIntro && config.outroUppercase) rawComposed.uppercase() else rawComposed

        val motionPreset = if (isIntro) {
            TextMotionPreset.POP_SPRING
        } else {
            when (config.outroMotion) {
                com.example.data.OutroMotionPreset.SLIDE_UP_GLIDE -> TextMotionPreset.SLIDE_UP
                com.example.data.OutroMotionPreset.ELASTIC_POP,
                com.example.data.OutroMotionPreset.CINEMA_ZOOM -> TextMotionPreset.POP_SPRING
                com.example.data.OutroMotionPreset.WHIP_PAN -> TextMotionPreset.SLIDE_LEFT
                com.example.data.OutroMotionPreset.NEON_PULSE,
                com.example.data.OutroMotionPreset.GLITCH_ENTER -> TextMotionPreset.KINETIC_PULSE
                com.example.data.OutroMotionPreset.SPLIT_CURTAIN -> TextMotionPreset.TRACKING_EXPAND
                else -> if (config.outroTextEffect == com.example.data.OutroTextEffect.TYPEWRITER) {
                    TextMotionPreset.TYPEWRITER
                } else {
                    TextMotionPreset.FADE_IN
                }
            }
        }

        val card = OverlayLayer(
            type = OverlayType.TEXT,
            displayName = if (isIntro) "Brand Intro" else "Outro · ${config.outroTemplate.label}",
            text = composedText,
            fontId = config.defaultFontId,
            fontSizeSp = if (isIntro) 34f else 26f,
            textColorArgb = if (isIntro) config.primaryColorArgb else config.outroTextColorArgb,
            strokeColorArgb = config.primaryColorArgb,
            hasStroke = config.outroTextEffect == com.example.data.OutroTextEffect.OUTLINE_BOLD ||
                config.outroTextEffect == com.example.data.OutroTextEffect.NEON_GLOW,
            hasDropShadow = config.outroTextEffect == com.example.data.OutroTextEffect.CINEMA_SHADOW ||
                config.outroTextEffect == com.example.data.OutroTextEffect.NEON_GLOW,
            hasBackground = true,
            backgroundColorArgb = config.outroBgColorArgb,
            textMotionPreset = motionPreset,
            startTimeMs = start,
            durationMs = cardDur,
            offsetX = 0f,
            offsetY = if (!isIntro && !config.logoUri.isNullOrBlank()) 0.14f else 0f,
            zIndex = baseZ
        )
        historyManager.breakCoalescing()
        dispatchCommand(
            AddOverlayCommand(card, if (isIntro) "Insert Brand Intro" else "Insert Branded Outro"),
            newSelection = SelectedItem.OverlayItem(card.id)
        )

        if (!isIntro && !config.logoUri.isNullOrBlank()) {
            val outroLogoScale = (config.logoOverlayScale * 1.85f).coerceIn(0.24f, 0.72f)
            val outroLogoKeyframes = BrandKitManager.buildLogoEntranceKeyframes(
                targetScale = outroLogoScale,
                targetOpacity = 1f,
                offsetX = 0f,
                offsetY = -0.22f,
                preset = config.outroLogoEntrancePreset,
                startScaleMultiplier = config.outroLogoEntranceStartScale,
                startRotationDeg = config.outroLogoEntranceStartRotationDeg,
                durationMs = config.outroLogoEntranceDurationMs,
                easing = config.outroLogoEntranceEasing
            )
            val outroLogo = OverlayLayer(
                type = OverlayType.IMAGE,
                displayName = "${config.channelName} Outro Logo",
                imageUri = config.logoUri,
                startTimeMs = start,
                durationMs = cardDur,
                offsetX = 0f,
                offsetY = -0.22f,
                scale = outroLogoScale,
                opacity = 1f,
                cornerRadiusDp = config.logoShape.cornerDp,
                hasDropShadow = config.logoGlowEnabled,
                keyframes = outroLogoKeyframes,
                zIndex = baseZ + 1
            )
            dispatchCommand(
                AddOverlayCommand(outroLogo, "Branded Outro Logo"),
                newSelection = SelectedItem.OverlayItem(outroLogo.id)
            )
        }

        seekTo(start)
        _feedback.tryEmit(
            if (isIntro) "Inserted Brand Intro card at 00:00"
            else "Inserted ${config.outroTemplate.label} outro (${config.outroMotion.label} · ${cardDur / 1000L}s)"
        )
    }

    fun exportProjectBundle(onBundleReady: (java.io.File) -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            runCatching {
                ProjectBundleManager.exportProjectBundleZip(
                    context = appContext,
                    projectTitle = state.projectTitle,
                    aspectRatio = state.aspectRatio,
                    timeline = state.timeline
                )
            }.onSuccess { res ->
                _feedback.tryEmit("Backup ready: ${res.bundleFile.name} (${res.sizeKb} KB, ${res.includedMediaCount} assets)")
                onBundleReady(res.bundleFile)
            }.onFailure { err ->
                _feedback.tryEmit("Backup failed: ${err.message}")
            }
        }
    }

    fun importProjectBundle(bundleUri: Uri) {
        val state = _uiState.value
        viewModelScope.launch {
            runCatching {
                ProjectBundleManager.importProjectBundleZip(appContext, bundleUri)
            }.onSuccess { manifest ->
                val beforeDoc = state.toDocumentState()
                val afterDoc = EditorDocumentState(
                    projectTitle = manifest.projectTitle,
                    aspectRatio = AspectRatio.fromNameOrDefault(manifest.aspectRatioName),
                    timeline = manifest.timeline
                )
                historyManager.breakCoalescing()
                dispatchCommand(
                    TimelineSnapshotCommand(
                        beforeDocument = beforeDoc,
                        afterDocument = afterDoc,
                        label = "Import Bundle: ${manifest.projectTitle}"
                    )
                )
                _feedback.tryEmit("Restored project bundle '${manifest.projectTitle}'")
            }.onFailure { err ->
                _feedback.tryEmit("Import bundle error: ${err.message}")
            }
        }
    }

    override fun onCleared() {
        pausePlayback()
        voiceoverMeterJob?.cancel()
        voiceoverRecorder.stopAndDiscard()
        offlineSpeechEngine.release()
        StudioCreativeTools.stopAudition()
        exportEngine.cancelExport()
        super.onCleared()
    }

    companion object {
        fun factory(
            context: Context,
            projectId: String,
            repository: StudioRepository
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return EditorViewModel(context, projectId, repository) as T
            }
        }
    }
}

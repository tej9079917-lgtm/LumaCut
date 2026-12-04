package com.lumacut.desktop.state

import androidx.compose.ui.graphics.ImageBitmap
import com.lumacut.desktop.input.DesktopShortcutAction
import com.lumacut.desktop.media.DesktopMediaEngine
import com.lumacut.desktop.media.FfmpegAvailability
import com.lumacut.shared.MagneticSnapEngine
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedCommandStack
import com.lumacut.shared.SharedExportConfig
import com.lumacut.shared.SharedHistoryEntry
import com.lumacut.shared.SharedProjectJsonCodec
import com.lumacut.shared.SharedTextOverlay
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.SharedTimelineOps
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedTrackKind
import com.lumacut.shared.SharedVideoClip
import com.lumacut.shared.TimelineZoomState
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
import kotlin.math.roundToLong

enum class DesktopInspectorTab(val label: String) {
    CLIP("Clip"),
    AUDIO("Audio"),
    COLOR("Color"),
    TEXT("Text"),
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
    val timeline: SharedTimelineState = SharedTimelineState(),
    val playheadMs: Long = 0L,
    val isPlaying: Boolean = false,
    val shuttleRate: Float = 1f,
    val zoomState: TimelineZoomState = TimelineZoomState(baseDpPerSecond = 84f),
    val viewportWidthDp: Float = 960f,
    val selection: DesktopSelection = DesktopSelection.None,
    val activeInspector: DesktopInspectorTab = DesktopInspectorTab.AUDIO,
    val isInspectorVisible: Boolean = true,
    val showShortcutsCheatsheet: Boolean = false,
    val isTextInputFocused: Boolean = false,
    val previewFrame: ImageBitmap? = null,
    val isImporting: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val redoLabel: String? = null,
    val history: List<SharedHistoryEntry> = emptyList(),
    val historyCursor: Int = -1,
    val exportFps: Int = 30,
    val exportResolutionHeight: Int = 1080,
    val exportCrf: Int = 20,
    val exportState: DesktopExportState = DesktopExportState.Idle,
    val ffmpegAvailability: FfmpegAvailability,
    val snapGuideLabel: String? = null,
    val statusBanner: String? = null
) {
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
    private val mediaEngine: DesktopMediaEngine = DesktopMediaEngine()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val commandStack = SharedCommandStack()

    private val _uiState = MutableStateFlow(
        DesktopEditorUiState(ffmpegAvailability = mediaEngine.availability)
    )
    val uiState: StateFlow<DesktopEditorUiState> = _uiState.asStateFlow()

    private var playbackJob: Job? = null
    private var audioPreviewJob: Job? = null
    private var frameJob: Job? = null
    private var exportJob: Job? = null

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
        }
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

    fun importVideoFiles(files: List<File>) {
        if (files.isEmpty()) return
        if (_uiState.value.timeline.trackFlags.videoTrackLocked) {
            _uiState.update { it.copy(statusBanner = "Unlock V1 Video track to import clips") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isImporting = true, statusBanner = "Importing ${files.size} video clip(s)...") }
            val clips = files.filter { it.exists() && it.isFile }.map { file ->
                val probe = mediaEngine.probeMedia(file)
                SharedVideoClip(
                    filePath = file.absolutePath,
                    displayName = file.nameWithoutExtension,
                    sourceDurationMs = probe.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = probe.durationMs,
                    hasAudioStream = probe.hasAudioStream,
                    width = probe.width,
                    height = probe.height
                )
            }
            if (clips.isNotEmpty()) {
                commit("Import ${clips.size} Video(s)") { SharedTimelineOps.importVideoClips(it, clips) }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        selection = DesktopSelection.Video(clips.first().id),
                        statusBanner = if (it.timeline.muteAllImportedVideos) {
                            "Imported ${clips.size} clip(s) (auto-muted by Mute All Clips)"
                        } else {
                            "Imported ${clips.size} video clip(s)"
                        }
                    )
                }
                refreshPreviewFrame()
            } else {
                _uiState.update { it.copy(isImporting = false, statusBanner = null) }
            }
        }
    }

    fun importAudioFiles(files: List<File>) {
        if (files.isEmpty()) return
        if (_uiState.value.timeline.trackFlags.audioTrackLocked) {
            _uiState.update { it.copy(statusBanner = "Unlock A1 Audio track to import music") }
            return
        }
        scope.launch {
            _uiState.update { it.copy(isImporting = true, statusBanner = "Importing audio track...") }
            val startMs = _uiState.value.playheadMs
            val clips = files.filter { it.exists() && it.isFile }.map { file ->
                val probe = mediaEngine.probeMedia(file)
                SharedAudioClip(
                    filePath = file.absolutePath,
                    displayName = file.nameWithoutExtension,
                    startTimeMs = startMs,
                    sourceDurationMs = probe.durationMs,
                    trimStartMs = 0L,
                    trimEndMs = probe.durationMs
                )
            }
            if (clips.isNotEmpty()) {
                commit("Import Audio") { SharedTimelineOps.importAudioClips(it, clips) }
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        selection = DesktopSelection.Audio(clips.first().id),
                        activeInspector = DesktopInspectorTab.AUDIO,
                        isInspectorVisible = true,
                        statusBanner = "Added ${clips.size} music/audio track(s)"
                    )
                }
            } else {
                _uiState.update { it.copy(isImporting = false, statusBanner = null) }
            }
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
        runCatching {
            val json = SharedProjectJsonCodec.encode(_uiState.value.timeline)
            file.parentFile?.mkdirs()
            file.writeText(json)
        }.fold(
            onSuccess = { _uiState.update { it.copy(statusBanner = "Saved project to ${file.name}") } },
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
                _uiState.update {
                    it.copy(
                        playheadMs = 0L,
                        selection = DesktopSelection.None,
                        statusBanner = "Loaded project '${loaded.projectTitle}'"
                    )
                }
                refreshPreviewFrame()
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
        _uiState.update { it.copy(isPlaying = true, shuttleRate = rate, playheadMs = startPos) }

        if (rate == 1f) {
            restartAudioPreviewIfPlaying()
        } else {
            mediaEngine.stopAudioPreview()
        }

        playbackJob?.cancel()
        playbackJob = scope.launch {
            var lastTick = System.currentTimeMillis()
            var lastFrameDecode = 0L
            while (isActive && _uiState.value.isPlaying) {
                delay(33L)
                val now = System.currentTimeMillis()
                val deltaMs = ((now - lastTick).coerceIn(0L, 120L) * _uiState.value.shuttleRate).roundToLong()
                lastTick = now
                val maxDur = _uiState.value.timeline.totalDurationMs
                val next = _uiState.value.playheadMs + deltaMs
                if (next >= maxDur && deltaMs > 0L) {
                    _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false, shuttleRate = 1f) }
                    mediaEngine.stopAudioPreview()
                    refreshPreviewFrame()
                    break
                } else if (next <= 0L && deltaMs < 0L) {
                    _uiState.update { it.copy(playheadMs = 0L, isPlaying = false, shuttleRate = 1f) }
                    mediaEngine.stopAudioPreview()
                    refreshPreviewFrame()
                    break
                } else {
                    _uiState.update { it.copy(playheadMs = next.coerceIn(0L, maxDur)) }
                    if (now - lastFrameDecode >= 100L) {
                        lastFrameDecode = now
                        refreshPreviewFrame()
                    }
                }
            }
        }
    }

    fun pausePlayback() {
        playbackJob?.cancel()
        audioPreviewJob?.cancel()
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

    fun updateExportSettings(height: Int? = null, fps: Int? = null, crf: Int? = null) {
        _uiState.update {
            it.copy(
                exportResolutionHeight = height ?: it.exportResolutionHeight,
                exportFps = fps ?: it.exportFps,
                exportCrf = crf ?: it.exportCrf
            )
        }
    }

    fun startExport(outputFile: File) {
        pausePlayback()
        val snap = _uiState.value
        val ar = snap.timeline.aspectRatio
        val height = snap.exportResolutionHeight
        val width = (((height * ar.widthRatio.toDouble()) / ar.heightRatio.toDouble()).toInt() / 2) * 2

        val config = SharedExportConfig(
            outputPath = outputFile.absolutePath,
            width = width.coerceAtLeast(360),
            height = height.coerceAtLeast(360),
            fps = snap.exportFps,
            crf = snap.exportCrf
        )

        exportJob?.cancel()
        exportJob = scope.launch {
            _uiState.update {
                it.copy(
                    activeInspector = DesktopInspectorTab.EXPORT,
                    isInspectorVisible = true,
                    exportState = DesktopExportState.Exporting(0f, "Starting FFmpeg render...")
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

    private fun refreshPreviewFrame() {
        val snap = _uiState.value
        val range = snap.timeline.videoClipAt(snap.playheadMs)
        if (range == null) {
            _uiState.update { it.copy(previewFrame = null) }
            return
        }
        val localMs = (snap.playheadMs - range.startMs).coerceAtLeast(0L)
        val rawSourceOffset = (localMs * range.clip.safeSpeed).toLong()
        val sourceMs = if (range.clip.isReversed) {
            (range.clip.trimEndMs - rawSourceOffset).coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)
        } else {
            (range.clip.trimStartMs + rawSourceOffset).coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)
        }

        frameJob?.cancel()
        frameJob = scope.launch {
            val bitmap = mediaEngine.extractFrame(range.clip, sourceMs)
            if (bitmap != null) {
                _uiState.update { it.copy(previewFrame = bitmap) }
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
        mediaEngine.release()
        scope.cancel()
    }
}

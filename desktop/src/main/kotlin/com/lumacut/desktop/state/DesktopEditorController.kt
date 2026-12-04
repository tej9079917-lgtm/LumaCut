package com.lumacut.desktop.state

import androidx.compose.ui.graphics.ImageBitmap
import com.lumacut.desktop.media.DesktopMediaEngine
import com.lumacut.desktop.media.FfmpegAvailability
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedCommandStack
import com.lumacut.shared.SharedExportConfig
import com.lumacut.shared.SharedHistoryEntry
import com.lumacut.shared.SharedTimelineOps
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedVideoClip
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

enum class DesktopInspectorTab(val label: String) {
    CLIP("Clip"),
    AUDIO("Audio Mix"),
    HISTORY("History"),
    EXPORT("Export")
}

sealed interface DesktopSelection {
    data object None : DesktopSelection
    data class Video(val clipId: String) : DesktopSelection
    data class Audio(val clipId: String) : DesktopSelection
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
    val timelineZoom: Float = 1f,
    val selection: DesktopSelection = DesktopSelection.None,
    val activeInspector: DesktopInspectorTab = DesktopInspectorTab.AUDIO,
    val isInspectorVisible: Boolean = true,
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

    fun clearSelection() {
        _uiState.update { it.copy(selection = DesktopSelection.None) }
    }

    fun importVideoFiles(files: List<File>) {
        if (files.isEmpty()) return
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
                val firstId = clips.first().id
                _uiState.update {
                    it.copy(
                        isImporting = false,
                        selection = DesktopSelection.Video(firstId),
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
                statusBanner = if (muted) {
                    "All imported video clips muted (music & voiceover kept active)"
                } else {
                    "Imported video clips unmuted"
                }
            )
        }
        if (wasPlaying) {
            restartAudioPreviewIfPlaying()
        }
    }

    fun updateSelectedVideoAudio(volume: Float? = null, isMuted: Boolean? = null) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Adjust Clip Audio") {
            SharedTimelineOps.updateVideoAudio(it, target.id, volume = volume, isMuted = isMuted)
        }
        restartAudioPreviewIfPlaying()
    }

    fun updateSelectedAudioClip(startTimeMs: Long? = null, volume: Float? = null, isMuted: Boolean? = null) {
        val target = _uiState.value.selectedAudioClip ?: return
        commit("Adjust Audio Track") {
            SharedTimelineOps.updateAudioClip(it, target.id, startTimeMs = startTimeMs, volume = volume, isMuted = isMuted)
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

    fun trimSelectedVideo(trimStartMs: Long, trimEndMs: Long) {
        val target = _uiState.value.selectedVideoClip
            ?: _uiState.value.timeline.videoClipAt(_uiState.value.playheadMs)?.clip
            ?: return
        commit("Trim Clip") {
            SharedTimelineOps.trimVideoClip(it, target.id, trimStartMs, trimEndMs)
        }
        refreshPreviewFrame()
    }

    fun splitAtPlayhead() {
        val preferred = (_uiState.value.selection as? DesktopSelection.Video)?.clipId
        val beforeCount = _uiState.value.timeline.videoClips.size
        commit("Split Clip") {
            SharedTimelineOps.splitVideoAtPlayhead(it, _uiState.value.playheadMs, preferred)
        }
        if (_uiState.value.timeline.videoClips.size == beforeCount) {
            _uiState.update { it.copy(statusBanner = "Move playhead inside a clip to split") }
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
                commit("Delete Video Clip") { SharedTimelineOps.deleteVideoClip(it, sel.clipId) }
                _uiState.update { it.copy(selection = DesktopSelection.None) }
                refreshPreviewFrame()
            }
            is DesktopSelection.Audio -> {
                commit("Delete Audio Track") { SharedTimelineOps.deleteAudioClip(it, sel.clipId) }
                _uiState.update { it.copy(selection = DesktopSelection.None) }
            }
            DesktopSelection.None -> Unit
        }
        restartAudioPreviewIfPlaying()
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        val total = _uiState.value.timeline.totalDurationMs
        if (total <= 0L) return
        val startPos = if (_uiState.value.playheadMs >= total - 50L) 0L else _uiState.value.playheadMs
        _uiState.update { it.copy(isPlaying = true, playheadMs = startPos) }

        restartAudioPreviewIfPlaying()

        playbackJob?.cancel()
        playbackJob = scope.launch {
            var lastTick = System.currentTimeMillis()
            var lastFrameDecode = 0L
            while (isActive && _uiState.value.isPlaying) {
                delay(33L)
                val now = System.currentTimeMillis()
                val delta = (now - lastTick).coerceIn(0L, 120L)
                lastTick = now
                val maxDur = _uiState.value.timeline.totalDurationMs
                val next = _uiState.value.playheadMs + delta
                if (next >= maxDur) {
                    _uiState.update { it.copy(playheadMs = maxDur, isPlaying = false) }
                    mediaEngine.stopAudioPreview()
                    refreshPreviewFrame()
                    break
                } else {
                    _uiState.update { it.copy(playheadMs = next) }
                    if (now - lastFrameDecode >= 110L) {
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
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun restartAudioPreviewIfPlaying() {
        audioPreviewJob?.cancel()
        mediaEngine.stopAudioPreview()
        val snap = _uiState.value
        if (!snap.isPlaying) return
        audioPreviewJob = scope.launch {
            mediaEngine.startAudioPreview(snap.timeline, snap.playheadMs)
        }
    }

    fun scrubTo(ms: Long) {
        pausePlayback()
        val maxDur = _uiState.value.timeline.totalDurationMs
        _uiState.update { it.copy(playheadMs = ms.coerceIn(0L, maxDur)) }
        refreshPreviewFrame()
    }

    fun stepFrame(deltaMs: Long) {
        scrubTo(_uiState.value.playheadMs + deltaMs)
    }

    fun setTimelineZoom(zoom: Float) {
        _uiState.update { it.copy(timelineZoom = zoom.coerceIn(0.4f, 4.0f)) }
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
                _uiState.update {
                    it.copy(exportState = DesktopExportState.Exporting(progress, msg))
                }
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

    fun clearStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun refreshPreviewFrame() {
        val snap = _uiState.value
        val range = snap.timeline.videoClipAt(snap.playheadMs)
        if (range == null) {
            _uiState.update { it.copy(previewFrame = null) }
            return
        }
        val localMs = (snap.playheadMs - range.startMs).coerceAtLeast(0L)
        val sourceMs = (range.clip.trimStartMs + (localMs * range.clip.safeSpeed).toLong())
            .coerceIn(range.clip.trimStartMs, range.clip.trimEndMs)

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

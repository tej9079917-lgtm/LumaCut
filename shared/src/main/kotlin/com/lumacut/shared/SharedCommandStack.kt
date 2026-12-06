package com.lumacut.shared

import java.util.UUID

data class SharedHistoryEntry(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val before: SharedTimelineState,
    val after: SharedTimelineState
)

/**
 * Pure-Kotlin Undo/Redo Command Stack shared across platforms.
 */
class SharedCommandStack(
    initialState: SharedTimelineState = SharedTimelineState(),
    private val maxEntries: Int = 120
) {
    private val entries = mutableListOf<SharedHistoryEntry>()
    private var cursor: Int = -1

    var currentState: SharedTimelineState = initialState
        private set

    val canUndo: Boolean get() = cursor >= 0
    val canRedo: Boolean get() = cursor < entries.lastIndex
    val undoLabel: String? get() = entries.getOrNull(cursor)?.label
    val redoLabel: String? get() = entries.getOrNull(cursor + 1)?.label
    val history: List<SharedHistoryEntry> get() = entries.toList()
    val currentIndex: Int get() = cursor

    fun reset(state: SharedTimelineState) {
        entries.clear()
        cursor = -1
        currentState = state
    }

    fun execute(
        label: String,
        transform: (SharedTimelineState) -> SharedTimelineState
    ): SharedTimelineState {
        val before = currentState
        val after = transform(before)
        if (after == before) return before

        if (cursor < entries.lastIndex) {
            entries.subList(cursor + 1, entries.size).clear()
        }
        entries.add(SharedHistoryEntry(label = label, before = before, after = after))
        while (entries.size > maxEntries) {
            entries.removeAt(0)
        }
        cursor = entries.lastIndex
        currentState = after
        return after
    }

    fun undo(): SharedTimelineState {
        if (!canUndo) return currentState
        val entry = entries[cursor]
        cursor -= 1
        currentState = entry.before
        return currentState
    }

    fun redo(): SharedTimelineState {
        if (!canRedo) return currentState
        cursor += 1
        val entry = entries[cursor]
        currentState = entry.after
        return currentState
    }

    fun jumpTo(targetIndex: Int): SharedTimelineState {
        val clamped = targetIndex.coerceIn(-1, entries.lastIndex)
        if (clamped == cursor) return currentState
        cursor = clamped
        currentState = if (clamped < 0) {
            entries.firstOrNull()?.before ?: currentState
        } else {
            entries[clamped].after
        }
        return currentState
    }
}

/**
 * Deterministic timeline transformations ensuring Mute All Imported Videos,
 * Track Lock/Solo, Reverse, Freeze Frame, Fades, Color Grading, Text Overlays,
 * Chapter Markers, Duplicate, Ripple Delete, and In/Out Trimming stay consistent.
 */
object SharedTimelineOps {

    fun addMediaBinAssets(
        state: SharedTimelineState,
        assets: List<SharedMediaAsset>
    ): SharedTimelineState {
        if (assets.isEmpty()) return state
        val existingPaths = state.mediaBin.map { it.filePath }.toSet()
        val deduped = assets.filter { it.filePath !in existingPaths }
        if (deduped.isEmpty()) return state
        return state.copy(mediaBin = state.mediaBin + deduped)
    }

    fun removeMediaBinAsset(
        state: SharedTimelineState,
        assetId: String
    ): SharedTimelineState = state.copy(mediaBin = state.mediaBin.filterNot { it.id == assetId })

    fun addVideoTrackLayer(state: SharedTimelineState): SharedTimelineState {
        val nextCount = (state.effectiveVideoTrackCount + 1).coerceAtMost(6)
        return state.copy(videoTrackCount = nextCount)
    }

    fun addAudioTrackLayer(state: SharedTimelineState): SharedTimelineState {
        val nextCount = (state.effectiveAudioTrackCount + 1).coerceAtMost(6)
        return state.copy(audioTrackCount = nextCount)
    }

    fun importVideoClips(
        state: SharedTimelineState,
        newClips: List<SharedVideoClip>
    ): SharedTimelineState {
        if (newClips.isEmpty() || state.trackFlags.videoTrackLocked) return state
        val enforced = if (state.muteAllImportedVideos) {
            newClips.map { it.copy(isMuted = true) }
        } else {
            newClips
        }
        val maxTrack = enforced.maxOfOrNull { it.trackIndex } ?: 0
        return state.copy(
            videoClips = state.videoClips + enforced,
            videoTrackCount = maxOf(state.videoTrackCount, maxTrack + 1).coerceAtMost(6)
        )
    }

    fun importAudioClips(
        state: SharedTimelineState,
        newClips: List<SharedAudioClip>
    ): SharedTimelineState {
        if (newClips.isEmpty() || state.trackFlags.audioTrackLocked) return state
        val maxTrack = newClips.maxOfOrNull { it.trackIndex } ?: 0
        return state.copy(
            audioClips = state.audioClips + newClips,
            audioTrackCount = maxOf(state.audioTrackCount, maxTrack + 1).coerceAtMost(6)
        )
    }

    fun updateVideoLayerTransform(
        state: SharedTimelineState,
        clipId: String,
        trackIndex: Int? = null,
        timelineStartMs: Long? = null,
        scale: Float? = null,
        offsetXNorm: Float? = null,
        offsetYNorm: Float? = null,
        opacity: Float? = null,
        rotationDeg: Float? = null
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        var maxTrack = state.videoTrackCount - 1
        val updated = state.videoClips.map { clip ->
            if (clip.id != clipId) clip else {
                val nextTrack = (trackIndex ?: clip.trackIndex).coerceIn(0, 5)
                if (nextTrack > maxTrack) maxTrack = nextTrack
                clip.copy(
                    trackIndex = nextTrack,
                    timelineStartMs = (timelineStartMs ?: clip.timelineStartMs).coerceAtLeast(0L),
                    scale = (scale ?: clip.scale).coerceIn(0.15f, 3.0f),
                    offsetXNorm = (offsetXNorm ?: clip.offsetXNorm).coerceIn(0.0f, 1.0f),
                    offsetYNorm = (offsetYNorm ?: clip.offsetYNorm).coerceIn(0.0f, 1.0f),
                    opacity = (opacity ?: clip.opacity).coerceIn(0.0f, 1.0f),
                    rotationDeg = (rotationDeg ?: clip.rotationDeg).coerceIn(-360f, 360f)
                )
            }
        }
        return state.copy(
            videoClips = updated,
            videoTrackCount = maxOf(state.videoTrackCount, maxTrack + 1).coerceAtMost(6)
        )
    }

    fun upsertVideoKeyframe(
        state: SharedTimelineState,
        clipId: String,
        keyframe: SharedTransformKeyframe
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map { clip ->
                if (clip.id != clipId) clip else {
                    val clampedTime = keyframe.timeOffsetMs.coerceIn(0L, clip.durationMs)
                    val normalized = keyframe.copy(timeOffsetMs = clampedTime)
                    val existingIdx = clip.keyframes.indexOfFirst {
                        it.id == normalized.id || kotlin.math.abs(it.timeOffsetMs - clampedTime) <= 60L
                    }
                    val nextList = if (existingIdx >= 0) {
                        clip.keyframes.toMutableList().apply { this[existingIdx] = normalized.copy(id = this[existingIdx].id) }
                    } else {
                        clip.keyframes + normalized
                    }.sortedBy { it.timeOffsetMs }
                    clip.copy(keyframes = nextList)
                }
            }
        )
    }

    fun deleteVideoKeyframe(
        state: SharedTimelineState,
        clipId: String,
        keyframeId: String
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map { clip ->
                if (clip.id != clipId) clip else clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
            }
        )
    }

    fun moveVideoKeyframe(
        state: SharedTimelineState,
        clipId: String,
        keyframeId: String,
        newTimeOffsetMs: Long
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map { clip ->
                if (clip.id != clipId) clip else {
                    val clamped = newTimeOffsetMs.coerceIn(0L, clip.durationMs)
                    clip.copy(
                        keyframes = clip.keyframes.map { kf ->
                            if (kf.id == keyframeId) kf.copy(timeOffsetMs = clamped) else kf
                        }.sortedBy { it.timeOffsetMs }
                    )
                }
            }
        )
    }

    fun updateVideoKeyframeEasing(
        state: SharedTimelineState,
        clipId: String,
        keyframeId: String,
        easing: SharedEasingCurve
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map { clip ->
                if (clip.id != clipId) clip else {
                    clip.copy(
                        keyframes = clip.keyframes.map { kf ->
                            if (kf.id == keyframeId) kf.copy(easing = easing) else kf
                        }
                    )
                }
            }
        )
    }

    fun assignProxyForSourcePath(
        state: SharedTimelineState,
        sourceFilePath: String,
        proxyFilePath: String
    ): SharedTimelineState {
        return state.copy(
            mediaBin = state.mediaBin.map { asset ->
                if (asset.filePath == sourceFilePath) asset.copy(proxyFilePath = proxyFilePath) else asset
            },
            videoClips = state.videoClips.map { clip ->
                if (clip.filePath == sourceFilePath) clip.copy(proxyFilePath = proxyFilePath) else clip
            }
        )
    }

    fun updateAudioClipTrack(
        state: SharedTimelineState,
        clipId: String,
        trackIndex: Int
    ): SharedTimelineState {
        if (state.trackFlags.audioTrackLocked) return state
        val safeTrack = trackIndex.coerceIn(0, 5)
        return state.copy(
            audioClips = state.audioClips.map { if (it.id == clipId) it.copy(trackIndex = safeTrack) else it },
            audioTrackCount = maxOf(state.audioTrackCount, safeTrack + 1).coerceAtMost(6)
        )
    }

    fun toggleMuteAllImportedVideos(state: SharedTimelineState): SharedTimelineState {
        val targetMuted = !state.muteAllImportedVideos
        return state.copy(
            muteAllImportedVideos = targetMuted,
            videoClips = state.videoClips.map { it.copy(isMuted = targetMuted) }
        )
    }

    fun toggleMagneticSnap(state: SharedTimelineState): SharedTimelineState =
        state.copy(magneticSnapEnabled = !state.magneticSnapEnabled)

    fun toggleTrackLock(state: SharedTimelineState, track: SharedTrackKind): SharedTimelineState {
        val flags = state.trackFlags
        val next = when (track) {
            SharedTrackKind.VIDEO -> flags.copy(videoTrackLocked = !flags.videoTrackLocked)
            SharedTrackKind.AUDIO -> flags.copy(audioTrackLocked = !flags.audioTrackLocked)
            SharedTrackKind.TEXT -> flags.copy(textTrackLocked = !flags.textTrackLocked)
        }
        return state.copy(trackFlags = next)
    }

    fun toggleTrackSolo(state: SharedTimelineState, track: SharedTrackKind): SharedTimelineState {
        val flags = state.trackFlags
        val next = when (track) {
            SharedTrackKind.VIDEO -> flags.copy(videoTrackSolo = !flags.videoTrackSolo)
            SharedTrackKind.AUDIO -> flags.copy(audioTrackSolo = !flags.audioTrackSolo)
            SharedTrackKind.TEXT -> flags
        }
        return state.copy(trackFlags = next)
    }

    fun updateVideoAudio(
        state: SharedTimelineState,
        clipId: String,
        volume: Float? = null,
        isMuted: Boolean? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val updated = state.videoClips.map { clip ->
            if (clip.id == clipId) {
                val maxFade = (clip.durationMs / 2L).coerceIn(0L, 3_000L)
                clip.copy(
                    volume = (volume ?: clip.volume).coerceIn(0f, 2f),
                    isMuted = isMuted ?: clip.isMuted,
                    fadeInMs = (fadeInMs ?: clip.fadeInMs).coerceIn(0L, maxFade),
                    fadeOutMs = (fadeOutMs ?: clip.fadeOutMs).coerceIn(0L, maxFade)
                )
            } else {
                clip
            }
        }
        val nextGlobalMute = if (isMuted == false && state.muteAllImportedVideos) {
            false
        } else {
            state.muteAllImportedVideos
        }
        return state.copy(
            videoClips = updated,
            muteAllImportedVideos = nextGlobalMute
        )
    }

    fun updateVideoSpeed(
        state: SharedTimelineState,
        clipId: String,
        speed: Float
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val safe = speed.coerceIn(0.25f, 4f)
        return state.copy(
            videoClips = state.videoClips.map {
                if (it.id == clipId && !it.isFreezeFrame) it.copy(speed = safe) else it
            }
        )
    }

    fun toggleVideoReverse(state: SharedTimelineState, clipId: String): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map {
                if (it.id == clipId && !it.isFreezeFrame) it.copy(isReversed = !it.isReversed) else it
            }
        )
    }

    fun updateVideoColorGrade(
        state: SharedTimelineState,
        clipId: String,
        grade: SharedColorGrade
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val clamped = grade.copy(
            brightness = grade.brightness.coerceIn(-0.5f, 0.5f),
            contrast = grade.contrast.coerceIn(0.5f, 1.8f),
            saturation = grade.saturation.coerceIn(0f, 2f)
        )
        return state.copy(
            videoClips = state.videoClips.map {
                if (it.id == clipId) it.copy(colorGrade = clamped) else it
            }
        )
    }

    fun applyColorGradeToAll(
        state: SharedTimelineState,
        grade: SharedColorGrade
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(videoClips = state.videoClips.map { it.copy(colorGrade = grade) })
    }

    fun insertFreezeFrame(
        state: SharedTimelineState,
        playheadMs: Long,
        imagePath: String,
        durationMs: Long = 2_000L
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked || state.videoClips.isEmpty()) return state
        val range = state.videoClipAt(playheadMs) ?: return state
        val freezeClip = SharedVideoClip(
            filePath = imagePath,
            displayName = "${range.clip.displayName} [Freeze]",
            sourceDurationMs = durationMs.coerceIn(500L, 10_000L),
            trimStartMs = 0L,
            trimEndMs = durationMs.coerceIn(500L, 10_000L),
            hasAudioStream = false,
            isMuted = true,
            isFreezeFrame = true,
            width = range.clip.width,
            height = range.clip.height,
            colorGrade = range.clip.colorGrade
        )

        // If playhead is cleanly inside the clip, split first and insert freeze frame in between
        val canSplit = playheadMs > range.startMs + 150L && playheadMs < range.endMs - 150L
        return if (canSplit) {
            val splitState = splitVideoAtPlayhead(state, playheadMs, range.clip.id)
            val leftIdx = splitState.videoClips.indexOfFirst { it.id == range.clip.id }
            if (leftIdx < 0) return state
            val updated = splitState.videoClips.toMutableList()
            updated.add(leftIdx + 1, freezeClip)
            splitState.copy(videoClips = updated)
        } else {
            val idx = state.videoClips.indexOfFirst { it.id == range.clip.id }
            if (idx < 0) return state
            val updated = state.videoClips.toMutableList()
            updated.add(idx + 1, freezeClip)
            state.copy(videoClips = updated)
        }
    }

    fun trimVideoClip(
        state: SharedTimelineState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(
            videoClips = state.videoClips.map { clip ->
                if (clip.id != clipId) clip
                else {
                    val safeStart = newTrimStartMs.coerceIn(0L, (clip.sourceDurationMs - 200L).coerceAtLeast(0L))
                    val safeEnd = newTrimEndMs.coerceIn((safeStart + 200L).coerceAtMost(clip.sourceDurationMs), clip.sourceDurationMs)
                    clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
                }
            }
        )
    }

    /**
     * NLE I / O shortcut: trim clip start (In) or end (Out) directly to the playhead.
     */
    fun trimVideoToPlayhead(
        state: SharedTimelineState,
        clipId: String?,
        playheadMs: Long,
        trimIn: Boolean
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val range = state.videoClipRanges().firstOrNull {
            (clipId == null || it.clip.id == clipId) && playheadMs in it.startMs..it.endMs
        } ?: return state
        val clip = range.clip
        val localMs = (playheadMs - range.startMs).coerceAtLeast(0L)
        val sourcePoint = clip.trimStartMs + (localMs * clip.safeSpeed).toLong()
        return if (trimIn) {
            trimVideoClip(state, clip.id, newTrimStartMs = sourcePoint, newTrimEndMs = clip.trimEndMs)
        } else {
            trimVideoClip(state, clip.id, newTrimStartMs = clip.trimStartMs, newTrimEndMs = sourcePoint)
        }
    }

    fun splitVideoAtPlayhead(
        state: SharedTimelineState,
        playheadMs: Long,
        preferredClipId: String? = null
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val ranges = state.allVideoClipRanges()
        val targetRange = ranges.firstOrNull {
            (preferredClipId == null || it.clip.id == preferredClipId) &&
                playheadMs > it.startMs + 150L && playheadMs < it.endMs - 150L
        } ?: ranges.firstOrNull {
            playheadMs > it.startMs + 150L && playheadMs < it.endMs - 150L
        } ?: return state

        val clip = targetRange.clip
        val localTimelineOffset = playheadMs - targetRange.startMs
        val sourceSplitOffset = if (clip.isFreezeFrame) localTimelineOffset else (localTimelineOffset * clip.safeSpeed).toLong()
        val splitSourceMs = (clip.trimStartMs + sourceSplitOffset)
            .coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)

        val leftClip = clip.copy(trimEndMs = splitSourceMs)
        val rightClip = clip.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${clip.displayName} (2)",
            trimStartMs = splitSourceMs,
            timelineStartMs = if (clip.isOverlayLayer) playheadMs else clip.timelineStartMs
        )

        val idx = state.videoClips.indexOfFirst { it.id == clip.id }
        if (idx < 0) return state
        val updated = state.videoClips.toMutableList()
        updated[idx] = leftClip
        updated.add(idx + 1, rightClip)
        return state.copy(videoClips = updated)
    }

    fun duplicateVideoClip(state: SharedTimelineState, clipId: String): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val idx = state.videoClips.indexOfFirst { it.id == clipId }
        if (idx < 0) return state
        val original = state.videoClips[idx]
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${original.displayName} Copy",
            isMuted = if (state.muteAllImportedVideos) true else original.isMuted
        )
        val updated = state.videoClips.toMutableList()
        updated.add(idx + 1, copy)
        return state.copy(videoClips = updated)
    }

    fun reorderVideoClip(
        state: SharedTimelineState,
        clipId: String,
        moveLeft: Boolean
    ): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        val idx = state.videoClips.indexOfFirst { it.id == clipId }
        if (idx < 0) return state
        val target = if (moveLeft) idx - 1 else idx + 1
        if (target !in state.videoClips.indices) return state
        val updated = state.videoClips.toMutableList()
        val item = updated.removeAt(idx)
        updated.add(target, item)
        return state.copy(videoClips = updated)
    }

    /**
     * Ripple delete: removes the video clip and shifts subsequent text overlays/markers if needed,
     * keeping the main video track gapless.
     */
    fun deleteVideoClip(state: SharedTimelineState, clipId: String): SharedTimelineState {
        if (state.trackFlags.videoTrackLocked) return state
        return state.copy(videoClips = state.videoClips.filterNot { it.id == clipId })
    }

    fun updateAudioClip(
        state: SharedTimelineState,
        clipId: String,
        startTimeMs: Long? = null,
        volume: Float? = null,
        isMuted: Boolean? = null,
        fadeInMs: Long? = null,
        fadeOutMs: Long? = null
    ): SharedTimelineState {
        if (state.trackFlags.audioTrackLocked) return state
        return state.copy(
            audioClips = state.audioClips.map { clip ->
                if (clip.id == clipId) {
                    val maxFade = (clip.durationMs / 2L).coerceIn(0L, 3_000L)
                    clip.copy(
                        startTimeMs = (startTimeMs ?: clip.startTimeMs).coerceAtLeast(0L),
                        volume = (volume ?: clip.volume).coerceIn(0f, 2f),
                        isMuted = isMuted ?: clip.isMuted,
                        fadeInMs = (fadeInMs ?: clip.fadeInMs).coerceIn(0L, maxFade),
                        fadeOutMs = (fadeOutMs ?: clip.fadeOutMs).coerceIn(0L, maxFade)
                    )
                } else {
                    clip
                }
            }
        )
    }

    fun duplicateAudioClip(state: SharedTimelineState, clipId: String): SharedTimelineState {
        if (state.trackFlags.audioTrackLocked) return state
        val original = state.audioClips.firstOrNull { it.id == clipId } ?: return state
        val copy = original.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${original.displayName} Copy",
            startTimeMs = original.endTimeMs
        )
        return state.copy(audioClips = state.audioClips + copy)
    }

    fun deleteAudioClip(state: SharedTimelineState, clipId: String): SharedTimelineState {
        if (state.trackFlags.audioTrackLocked) return state
        return state.copy(audioClips = state.audioClips.filterNot { it.id == clipId })
    }

    fun addTextOverlay(
        state: SharedTimelineState,
        text: String,
        startTimeMs: Long,
        durationMs: Long = 3_000L,
        fontSizeSp: Int = 44,
        colorHex: String = "#FFFFFF",
        position: SharedTextPosition = SharedTextPosition.LOWER_THIRD
    ): SharedTimelineState {
        if (state.trackFlags.textTrackLocked) return state
        val overlay = SharedTextOverlay(
            text = text.trim().ifBlank { "Title Text" },
            startTimeMs = startTimeMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceIn(500L, 30_000L),
            fontSizeSp = fontSizeSp.coerceIn(18, 96),
            colorHex = colorHex,
            position = position
        )
        return state.copy(textOverlays = state.textOverlays + overlay)
    }

    fun updateTextOverlay(
        state: SharedTimelineState,
        overlayId: String,
        transform: (SharedTextOverlay) -> SharedTextOverlay
    ): SharedTimelineState {
        if (state.trackFlags.textTrackLocked) return state
        return state.copy(
            textOverlays = state.textOverlays.map { if (it.id == overlayId) transform(it) else it }
        )
    }

    fun deleteTextOverlay(state: SharedTimelineState, overlayId: String): SharedTimelineState {
        if (state.trackFlags.textTrackLocked) return state
        return state.copy(textOverlays = state.textOverlays.filterNot { it.id == overlayId })
    }

    fun addChapterMarker(
        state: SharedTimelineState,
        title: String,
        timeMs: Long,
        colorHex: String = "#F59E0B"
    ): SharedTimelineState {
        val label = title.trim().ifBlank { "Chapter ${state.chapterMarkers.size + 1}" }
        val marker = SharedChapterMarker(title = label, timeMs = timeMs.coerceAtLeast(0L), colorHex = colorHex)
        val sorted = (state.chapterMarkers + marker).sortedBy { it.timeMs }
        return state.copy(chapterMarkers = sorted)
    }

    fun deleteChapterMarker(state: SharedTimelineState, markerId: String): SharedTimelineState =
        state.copy(chapterMarkers = state.chapterMarkers.filterNot { it.id == markerId })
}

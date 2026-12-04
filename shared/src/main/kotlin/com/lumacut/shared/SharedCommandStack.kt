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
 * Deterministic timeline transformations ensuring Mute All Imported Videos
 * persists across existing and newly imported video clips while preserving
 * independent music and voiceover audio tracks.
 */
object SharedTimelineOps {

    fun importVideoClips(
        state: SharedTimelineState,
        newClips: List<SharedVideoClip>
    ): SharedTimelineState {
        if (newClips.isEmpty()) return state
        val enforced = if (state.muteAllImportedVideos) {
            newClips.map { it.copy(isMuted = true) }
        } else {
            newClips
        }
        return state.copy(videoClips = state.videoClips + enforced)
    }

    fun importAudioClips(
        state: SharedTimelineState,
        newClips: List<SharedAudioClip>
    ): SharedTimelineState {
        if (newClips.isEmpty()) return state
        // Music and voiceover clips are independent of Mute All Imported Videos
        return state.copy(audioClips = state.audioClips + newClips)
    }

    fun toggleMuteAllImportedVideos(state: SharedTimelineState): SharedTimelineState {
        val targetMuted = !state.muteAllImportedVideos
        return state.copy(
            muteAllImportedVideos = targetMuted,
            videoClips = state.videoClips.map { it.copy(isMuted = targetMuted) }
        )
    }

    fun updateVideoAudio(
        state: SharedTimelineState,
        clipId: String,
        volume: Float? = null,
        isMuted: Boolean? = null
    ): SharedTimelineState {
        val updated = state.videoClips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(
                    volume = (volume ?: clip.volume).coerceIn(0f, 2f),
                    isMuted = isMuted ?: clip.isMuted
                )
            } else {
                clip
            }
        }
        // If the user explicitly unmutes a clip while global mute was on, lift the global mute flag
        // so the per-clip unmute override takes effect immediately.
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
        val safe = speed.coerceIn(0.25f, 4f)
        return state.copy(
            videoClips = state.videoClips.map {
                if (it.id == clipId) it.copy(speed = safe) else it
            }
        )
    }

    fun trimVideoClip(
        state: SharedTimelineState,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): SharedTimelineState {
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

    fun splitVideoAtPlayhead(
        state: SharedTimelineState,
        playheadMs: Long,
        preferredClipId: String? = null
    ): SharedTimelineState {
        val ranges = state.videoClipRanges()
        val targetRange = ranges.firstOrNull {
            (preferredClipId == null || it.clip.id == preferredClipId) &&
                playheadMs > it.startMs + 150L && playheadMs < it.endMs - 150L
        } ?: ranges.firstOrNull {
            playheadMs > it.startMs + 150L && playheadMs < it.endMs - 150L
        } ?: return state

        val clip = targetRange.clip
        val localTimelineOffset = playheadMs - targetRange.startMs
        val sourceSplitOffset = (localTimelineOffset * clip.safeSpeed).toLong()
        val splitSourceMs = (clip.trimStartMs + sourceSplitOffset)
            .coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)

        val leftClip = clip.copy(trimEndMs = splitSourceMs)
        val rightClip = clip.copy(
            id = UUID.randomUUID().toString(),
            displayName = "${clip.displayName} (2)",
            trimStartMs = splitSourceMs
        )

        val idx = state.videoClips.indexOfFirst { it.id == clip.id }
        if (idx < 0) return state
        val updated = state.videoClips.toMutableList()
        updated[idx] = leftClip
        updated.add(idx + 1, rightClip)
        return state.copy(videoClips = updated)
    }

    fun reorderVideoClip(
        state: SharedTimelineState,
        clipId: String,
        moveLeft: Boolean
    ): SharedTimelineState {
        val idx = state.videoClips.indexOfFirst { it.id == clipId }
        if (idx < 0) return state
        val target = if (moveLeft) idx - 1 else idx + 1
        if (target !in state.videoClips.indices) return state
        val updated = state.videoClips.toMutableList()
        val item = updated.removeAt(idx)
        updated.add(target, item)
        return state.copy(videoClips = updated)
    }

    fun deleteVideoClip(state: SharedTimelineState, clipId: String): SharedTimelineState =
        state.copy(videoClips = state.videoClips.filterNot { it.id == clipId })

    fun updateAudioClip(
        state: SharedTimelineState,
        clipId: String,
        startTimeMs: Long? = null,
        volume: Float? = null,
        isMuted: Boolean? = null
    ): SharedTimelineState {
        return state.copy(
            audioClips = state.audioClips.map { clip ->
                if (clip.id == clipId) {
                    clip.copy(
                        startTimeMs = (startTimeMs ?: clip.startTimeMs).coerceAtLeast(0L),
                        volume = (volume ?: clip.volume).coerceIn(0f, 2f),
                        isMuted = isMuted ?: clip.isMuted
                    )
                } else {
                    clip
                }
            }
        )
    }

    fun deleteAudioClip(state: SharedTimelineState, clipId: String): SharedTimelineState =
        state.copy(audioClips = state.audioClips.filterNot { it.id == clipId })
}

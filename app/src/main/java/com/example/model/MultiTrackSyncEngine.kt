package com.example.model

import java.util.UUID

/**
 * Pure, deterministic multi-track ripple sync & all-track razor engine for [TimelineDocument].
 * Keeps titles, overlays, audio clips, captions, FX layers, and chapter markers frame-locked
 * to the V1 main video spine whenever clips are deleted, trimmed, duplicated, or split across tracks.
 */
object MultiTrackSyncEngine {

    data class SplitAllResult(
        val timeline: TimelineDocument,
        val cutCount: Int,
        val rightMainClipId: String? = null
    )

    /**
     * Deletes [timeline.mainClips] at [clipIndex]. When [TimelineDocument.rippleSyncEnabled] is true,
     * removes unlocked secondary items wholly inside the deleted range, trims spanning items, and
     * shifts all unlocked downstream items left so overlays, titles, audio, captions, and FX stay synced.
     * Locked tracks ([TimelineDocument.overlayTrackLocked], [TimelineDocument.audioTrackLocked]) are never moved.
     */
    fun deleteMainClipSynced(timeline: TimelineDocument, clipIndex: Int): TimelineDocument {
        val clips = timeline.mainClips
        if (clipIndex !in clips.indices) return timeline
        val ranges = timeline.mainClipRanges()
        val targetRange = ranges[clipIndex]
        val cutStart = targetRange.startMs
        val cutEnd = targetRange.endMs
        val removedDur = (cutEnd - cutStart).coerceAtLeast(0L)

        val nextMainClips = clips.toMutableList().apply { removeAt(clipIndex) }
        if (!timeline.rippleSyncEnabled || removedDur <= 0L) {
            return timeline.copy(mainClips = nextMainClips)
        }

        val nextOverlays = if (timeline.overlayTrackLocked) {
            timeline.overlays
        } else {
            timeline.overlays.mapNotNull { ov ->
                rippleRemoveRange(ov.startTimeMs, ov.endTimeMs, cutStart, cutEnd)?.let { (ns, ne) ->
                    val trimmedFromStart = (ns - ov.startTimeMs).coerceAtLeast(0L)
                    ov.copy(
                        startTimeMs = ns,
                        durationMs = (ne - ns).coerceAtLeast(150L),
                        trimStartMs = if (ov.type == OverlayType.VIDEO && ov.startTimeMs < cutEnd && ov.startTimeMs >= cutStart) {
                            (ov.trimStartMs + (cutEnd - ov.startTimeMs)).coerceAtMost(ov.sourceDurationMs)
                        } else if (ov.type == OverlayType.VIDEO && trimmedFromStart > 0L && ov.startTimeMs < cutStart) {
                            ov.trimStartMs
                        } else {
                            ov.trimStartMs
                        }
                    )
                }
            }
        }

        val nextAudio = if (timeline.audioTrackLocked) {
            timeline.audioClips
        } else {
            timeline.audioClips.mapNotNull { ac ->
                rippleRemoveRange(ac.startTimeMs, ac.endTimeMs, cutStart, cutEnd)?.let { (ns, ne) ->
                    val newDur = (ne - ns).coerceAtLeast(150L)
                    val trimShift = if (ac.startTimeMs >= cutStart && ac.startTimeMs < cutEnd) {
                        (cutEnd - ac.startTimeMs).coerceAtLeast(0L)
                    } else 0L
                    val newTrimStart = (ac.trimStartMs + trimShift).coerceAtMost(ac.sourceDurationMs)
                    val newTrimEnd = (newTrimStart + newDur).coerceAtMost(ac.sourceDurationMs)
                    if (newTrimEnd - newTrimStart < 150L) null
                    else ac.copy(
                        startTimeMs = ns,
                        trimStartMs = newTrimStart,
                        trimEndMs = newTrimEnd
                    )
                }
            }
        }

        val nextCaptions = timeline.captions.mapNotNull { cap ->
            rippleRemoveRange(cap.startTimeMs, cap.endTimeMs, cutStart, cutEnd)?.let { (ns, ne) ->
                cap.copy(
                    startTimeMs = ns,
                    endTimeMs = ne.coerceAtLeast(ns + 150L)
                )
            }
        }

        val nextFx = timeline.fxLayers.mapNotNull { fx ->
            rippleRemoveRange(fx.startTimeMs, fx.endTimeMs, cutStart, cutEnd)?.let { (ns, ne) ->
                fx.copy(
                    startTimeMs = ns,
                    durationMs = (ne - ns).coerceAtLeast(150L)
                )
            }
        }

        val nextMarkers = timeline.chapterMarkers.mapNotNull { m ->
            when {
                m.timeMs in cutStart until cutEnd -> null
                m.timeMs >= cutEnd -> m.copy(timeMs = (m.timeMs - removedDur).coerceAtLeast(0L))
                else -> m
            }
        }

        return timeline.copy(
            mainClips = nextMainClips,
            overlays = nextOverlays,
            audioClips = nextAudio,
            captions = nextCaptions,
            fxLayers = nextFx,
            chapterMarkers = nextMarkers
        )
    }

    /**
     * Applies a V1 timeline duration change [deltaMs] anchored at [pivotMs] (positive when extending/inserting,
     * negative when shortening/trimming). Shifts all unlocked items at or after [pivotMs] by [deltaMs]
     * so overlays, titles, audio, captions, FX, and chapter markers stay synchronized with downstream video.
     */
    fun applyV1RippleDelta(
        timeline: TimelineDocument,
        pivotMs: Long,
        deltaMs: Long
    ): TimelineDocument {
        if (!timeline.rippleSyncEnabled || deltaMs == 0L) return timeline
        val threshold = (pivotMs - 10L).coerceAtLeast(0L)

        val nextOverlays = if (timeline.overlayTrackLocked) {
            timeline.overlays
        } else {
            timeline.overlays.map { ov ->
                if (ov.startTimeMs >= threshold) {
                    ov.copy(startTimeMs = (ov.startTimeMs + deltaMs).coerceAtLeast(0L))
                } else ov
            }
        }

        val nextAudio = if (timeline.audioTrackLocked) {
            timeline.audioClips
        } else {
            timeline.audioClips.map { ac ->
                if (ac.startTimeMs >= threshold) {
                    ac.copy(startTimeMs = (ac.startTimeMs + deltaMs).coerceAtLeast(0L))
                } else ac
            }
        }

        val nextCaptions = timeline.captions.map { cap ->
            if (cap.startTimeMs >= threshold) {
                val dur = (cap.endTimeMs - cap.startTimeMs).coerceAtLeast(150L)
                val ns = (cap.startTimeMs + deltaMs).coerceAtLeast(0L)
                cap.copy(startTimeMs = ns, endTimeMs = ns + dur)
            } else cap
        }

        val nextFx = timeline.fxLayers.map { fx ->
            if (fx.startTimeMs >= threshold) {
                fx.copy(startTimeMs = (fx.startTimeMs + deltaMs).coerceAtLeast(0L))
            } else fx
        }

        val nextMarkers = timeline.chapterMarkers.map { m ->
            if (m.timeMs >= threshold) {
                m.copy(timeMs = (m.timeMs + deltaMs).coerceAtLeast(0L))
            } else m
        }

        return timeline.copy(
            overlays = nextOverlays,
            audioClips = nextAudio,
            captions = nextCaptions,
            fxLayers = nextFx,
            chapterMarkers = nextMarkers
        )
    }

    /**
     * One-tap Razor All Tracks: splits every unlocked item crossing [playheadMs] across
     * V1 main clips, Overlays/Titles, Audio clips, Captions, and FX layers in one atomic pass.
     */
    fun splitAllUnlockedAtPlayhead(
        timeline: TimelineDocument,
        playheadMs: Long,
        minPieceMs: Long = 250L
    ): SplitAllResult {
        var cuts = 0
        var createdMainId: String? = null

        // 1. Main V1 Clip
        val nextMainClips = timeline.mainClips.toMutableList()
        if (!timeline.videoTrackLocked) {
            val range = timeline.mainClipAt(playheadMs)
            if (range != null && playheadMs > range.startMs + minPieceMs && playheadMs < range.endMs - minPieceMs) {
                val clip = range.clip
                val offsetMs = playheadMs - range.startMs
                val cutSourceMs = (clip.trimStartMs + (offsetMs * clip.safeSpeed).toLong())
                    .coerceIn(clip.trimStartMs + 100L, (clip.trimEndMs - 100L).coerceAtLeast(clip.trimStartMs + 100L))
                val leftKfs = clip.keyframes.filter { it.timeOffsetMs <= offsetMs }
                val rightKfs = clip.keyframes
                    .filter { it.timeOffsetMs > offsetMs }
                    .map { it.copy(id = UUID.randomUUID().toString(), timeOffsetMs = it.timeOffsetMs - offsetMs) }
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
                nextMainClips[range.index] = left
                nextMainClips.add(range.index + 1, right)
                createdMainId = right.id
                cuts++
            }
        }

        // 2. Overlays & Titles
        val nextOverlays = if (timeline.overlayTrackLocked) {
            timeline.overlays
        } else {
            buildList {
                for (ov in timeline.overlays) {
                    if (playheadMs > ov.startTimeMs + minPieceMs && playheadMs < ov.endTimeMs - minPieceMs) {
                        val offset = playheadMs - ov.startTimeMs
                        add(ov.copy(durationMs = offset))
                        add(
                            ov.copy(
                                id = UUID.randomUUID().toString(),
                                startTimeMs = playheadMs,
                                durationMs = ov.endTimeMs - playheadMs,
                                trimStartMs = if (ov.type == OverlayType.VIDEO) {
                                    (ov.trimStartMs + offset).coerceAtMost(ov.sourceDurationMs)
                                } else ov.trimStartMs
                            )
                        )
                        cuts++
                    } else {
                        add(ov)
                    }
                }
            }
        }

        // 3. Audio Clips
        val nextAudio = if (timeline.audioTrackLocked) {
            timeline.audioClips
        } else {
            buildList {
                for (ac in timeline.audioClips) {
                    if (playheadMs > ac.startTimeMs + minPieceMs && playheadMs < ac.endTimeMs - minPieceMs) {
                        val cutSrc = ac.trimStartMs + (playheadMs - ac.startTimeMs)
                        add(ac.copy(trimEndMs = cutSrc))
                        add(
                            ac.copy(
                                id = UUID.randomUUID().toString(),
                                startTimeMs = playheadMs,
                                trimStartMs = cutSrc
                            )
                        )
                        cuts++
                    } else {
                        add(ac)
                    }
                }
            }
        }

        // 4. Captions
        val nextCaptions = buildList {
            for (cap in timeline.captions) {
                if (playheadMs > cap.startTimeMs + minPieceMs && playheadMs < cap.endTimeMs - minPieceMs) {
                    add(cap.copy(endTimeMs = playheadMs))
                    add(
                        cap.copy(
                            id = UUID.randomUUID().toString(),
                            startTimeMs = playheadMs,
                            endTimeMs = cap.endTimeMs
                        )
                    )
                    cuts++
                } else {
                    add(cap)
                }
            }
        }

        // 5. FX Layers
        val nextFx = buildList {
            for (fx in timeline.fxLayers) {
                if (playheadMs > fx.startTimeMs + minPieceMs && playheadMs < fx.endTimeMs - minPieceMs) {
                    val leftDur = playheadMs - fx.startTimeMs
                    val rightDur = fx.endTimeMs - playheadMs
                    add(fx.copy(durationMs = leftDur))
                    add(
                        fx.copy(
                            id = UUID.randomUUID().toString(),
                            startTimeMs = playheadMs,
                            durationMs = rightDur
                        )
                    )
                    cuts++
                } else {
                    add(fx)
                }
            }
        }

        return SplitAllResult(
            timeline = timeline.copy(
                mainClips = nextMainClips,
                overlays = nextOverlays,
                audioClips = nextAudio,
                captions = nextCaptions,
                fxLayers = nextFx
            ),
            cutCount = cuts,
            rightMainClipId = createdMainId
        )
    }

    /**
     * Computes the surviving `[newStart, newEnd]` of an item `[start, end)` after the interval
     * `[cutStart, cutEnd)` is ripple-removed from the timeline. Returns `null` if the item is
     * completely inside the deleted interval or shrinks below 150ms.
     */
    private fun rippleRemoveRange(
        start: Long,
        end: Long,
        cutStart: Long,
        cutEnd: Long
    ): Pair<Long, Long>? {
        val removedDur = (cutEnd - cutStart).coerceAtLeast(0L)
        if (removedDur <= 0L) return start to end
        return when {
            // Entirely before cut
            end <= cutStart -> start to end
            // Entirely at or after cut -> shift left
            start >= cutEnd -> (start - removedDur).coerceAtLeast(0L) to (end - removedDur).coerceAtLeast(0L)
            // Wholly contained inside cut -> remove
            start >= cutStart && end <= cutEnd -> null
            // Spans completely across cut -> shrink by removedDur
            start < cutStart && end > cutEnd -> {
                val newEnd = end - removedDur
                if (newEnd - start < 150L) null else start to newEnd
            }
            // Starts before cut and ends inside cut -> trim tail to cutStart
            start < cutStart && end <= cutEnd -> {
                if (cutStart - start < 150L) null else start to cutStart
            }
            // Starts inside cut and ends after cut -> starts at cutStart with remaining duration
            else -> {
                val remaining = end - cutEnd
                if (remaining < 150L) null else cutStart to (cutStart + remaining)
            }
        }
    }
}

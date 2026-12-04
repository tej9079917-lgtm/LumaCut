package com.lumacut.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedCoreTest {

    @Test
    fun muteAllImportedVideos_persistsToNewImports_andPreservesMusicTracks() {
        val stack = SharedCommandStack()
        val clip1 = SharedVideoClip(id = "v1", filePath = "a.mp4", displayName = "Clip 1", sourceDurationMs = 5_000L)
        val music = SharedAudioClip(id = "m1", filePath = "bgm.mp3", displayName = "BGM", sourceDurationMs = 15_000L)

        stack.execute("Import Clip 1") { SharedTimelineOps.importVideoClips(it, listOf(clip1)) }
        stack.execute("Import Music") { SharedTimelineOps.importAudioClips(it, listOf(music)) }
        stack.execute("Mute All Clips") { SharedTimelineOps.toggleMuteAllImportedVideos(it) }

        assertTrue(stack.currentState.muteAllImportedVideos)
        assertTrue(stack.currentState.videoClips.single().isMuted)
        assertFalse(stack.currentState.audioClips.single().isMuted)

        val clip2 = SharedVideoClip(id = "v2", filePath = "b.mp4", displayName = "Clip 2", sourceDurationMs = 4_000L)
        stack.execute("Import Clip 2") { SharedTimelineOps.importVideoClips(it, listOf(clip2)) }

        assertEquals(2, stack.currentState.videoClips.size)
        assertTrue(stack.currentState.videoClips.all { it.isMuted })
        assertTrue(stack.currentState.audioClips.single().isAudible)

        stack.undo()
        assertEquals(1, stack.currentState.videoClips.size)
        stack.undo()
        assertFalse(stack.currentState.muteAllImportedVideos)
        stack.redo()
        assertTrue(stack.currentState.muteAllImportedVideos)
    }

    @Test
    fun timelineZoomState_supportsFrameAccurateScaleFitAndPlayheadAnchor() {
        val initial = TimelineZoomState()
        assertEquals(100, initial.zoomPercent)
        assertFalse(initial.rulerSpec().showFrameTicks)

        val frameMode = initial.withScale(9.0f)
        assertEquals("Frame Accurate", frameMode.modeLabel)
        assertTrue(frameMode.rulerSpec().showFrameTicks)

        val fitted = initial.fitToViewport(totalDurationMs = 20_000L, viewportWidthDp = 1000f)
        assertTrue(fitted.clampedScale in initial.minScale..initial.maxScale)
        assertTrue(fitted.msToDp(20_000L) <= 1000f)

        val slider = frameMode.toNormalizedSlider()
        val roundTrip = initial.fromNormalizedSlider(slider)
        assertEquals(frameMode.clampedScale, roundTrip.clampedScale, 0.05f)

        val scrollDp = frameMode.anchoredScrollDp(playheadMs = 2_000L, anchorViewportDp = 300f)
        assertEquals(frameMode.msToDp(2_000L) - 300f, scrollDp, 0.5f)
    }

    @Test
    fun magneticSnapEngine_snapsToClipEdgesAndMarkersWhenEnabled() {
        val zoom = TimelineZoomState(scale = 2f)
        val snapHit = MagneticSnapEngine.snap(
            rawMs = 4_960L,
            enabled = true,
            zoomState = zoom,
            clipBoundariesMs = listOf(0L, 5_000L, 9_500L),
            markerTimesMs = listOf(2_200L)
        )
        assertTrue(snapHit.snapped)
        assertEquals(5_000L, snapHit.timeMs)
        assertEquals("Clip Edge", snapHit.targetLabel)

        val snapOff = MagneticSnapEngine.snap(
            rawMs = 4_960L,
            enabled = false,
            zoomState = zoom,
            clipBoundariesMs = listOf(0L, 5_000L)
        )
        assertFalse(snapOff.snapped)
        assertEquals(4_960L, snapOff.timeMs)
    }

    @Test
    fun tenCreatorFeatures_reverseFreezeFadesColorTextMarkersLockSoloDuplicateJson() {
        var state = SharedTimelineState(projectTitle = "Creator Demo")
        val clip = SharedVideoClip(id = "v1", filePath = "C:\\vid\\intro.mp4", displayName = "Intro", sourceDurationMs = 8_000L)
        val music = SharedAudioClip(id = "a1", filePath = "C:\\aud\\beat.mp3", displayName = "Beat", sourceDurationMs = 12_000L)

        state = SharedTimelineOps.importVideoClips(state, listOf(clip))
        state = SharedTimelineOps.importAudioClips(state, listOf(music))
        // 1. Reverse
        state = SharedTimelineOps.toggleVideoReverse(state, "v1")
        assertTrue(state.videoClips.first().isReversed)
        // 2. Freeze frame at 3s
        state = SharedTimelineOps.insertFreezeFrame(state, playheadMs = 3_000L, imagePath = "C:\\tmp\\freeze.png", durationMs = 2_000L)
        assertEquals(3, state.videoClips.size)
        assertTrue(state.videoClips[1].isFreezeFrame)
        // 3. Audio Fade In/Out
        state = SharedTimelineOps.updateAudioClip(state, "a1", fadeInMs = 800L, fadeOutMs = 1_200L)
        assertEquals(800L, state.audioClips.single().fadeInMs)
        // 4. Color Grading / Preset
        val grade = SharedColorGrade(preset = SharedFilterPreset.CINEMA_TEAL, brightness = 0.05f, contrast = 1.15f, saturation = 1.2f)
        state = SharedTimelineOps.updateVideoColorGrade(state, "v1", grade)
        assertEquals(SharedFilterPreset.CINEMA_TEAL, state.videoClips.first().colorGrade.preset)
        // 5. Text Overlay
        state = SharedTimelineOps.addTextOverlay(state, text = "Hello: LumaCut", startTimeMs = 1_000L, durationMs = 2_500L)
        assertEquals(1, state.textOverlays.size)
        // 6. Chapter Markers + YouTube export
        state = SharedTimelineOps.addChapterMarker(state, title = "Intro", timeMs = 0L)
        state = SharedTimelineOps.addChapterMarker(state, title = "Freeze Highlight", timeMs = 3_000L)
        assertEquals("00:00 Intro\n00:03 Freeze Highlight", state.exportYouTubeChaptersText())
        // 7. Duplicate
        state = SharedTimelineOps.duplicateVideoClip(state, "v1")
        assertEquals(4, state.videoClips.size)
        // 8. Track Solo & Lock
        state = SharedTimelineOps.toggleTrackSolo(state, SharedTrackKind.AUDIO)
        assertTrue(state.videoClips.first().effectiveMuted(state.muteAllImportedVideos, state.trackFlags))
        assertTrue(state.audioClips.single().effectiveAudible(state.trackFlags))

        state = SharedTimelineOps.toggleTrackLock(state, SharedTrackKind.VIDEO)
        val countBeforeLockedDelete = state.videoClips.size
        state = SharedTimelineOps.deleteVideoClip(state, "v1")
        assertEquals("Locked video track must block deletion", countBeforeLockedDelete, state.videoClips.size)

        // 9. Cross-platform .lumacut.json Save/Load Round-Trip
        val json = SharedProjectJsonCodec.encode(state)
        val decoded = SharedProjectJsonCodec.decode(json).getOrThrow()
        assertEquals(state.projectTitle, decoded.projectTitle)
        assertEquals(state.videoClips.size, decoded.videoClips.size)
        assertEquals(state.textOverlays.single().text, decoded.textOverlays.single().text)
        assertEquals(state.chapterMarkers.size, decoded.chapterMarkers.size)
        assertEquals(state.trackFlags, decoded.trackFlags)
        assertEquals(SharedFilterPreset.CINEMA_TEAL, decoded.videoClips.first().colorGrade.preset)

        // 10. FFmpeg Export includes reverse, loop freeze frame, color eq, drawtext, and afade
        val cmd = FfmpegCommandBuilder.buildExportCommand("ffmpeg.exe", decoded, SharedExportConfig("out.mp4"))
        val filterGraph = cmd[cmd.indexOf("-filter_complex") + 1]
        assertTrue(cmd.contains("-loop"))
        assertTrue(filterGraph.contains("reverse"))
        assertTrue(filterGraph.contains("eq=brightness="))
        assertTrue(filterGraph.contains("drawtext="))
        assertTrue(filterGraph.contains("afade=t=in"))
    }
}

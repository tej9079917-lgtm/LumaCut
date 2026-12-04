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

        // New video imported while Mute All is active must automatically be muted
        val clip2 = SharedVideoClip(id = "v2", filePath = "b.mp4", displayName = "Clip 2", sourceDurationMs = 4_000L)
        stack.execute("Import Clip 2") { SharedTimelineOps.importVideoClips(it, listOf(clip2)) }

        assertEquals(2, stack.currentState.videoClips.size)
        assertTrue(stack.currentState.videoClips.all { it.isMuted })
        assertTrue(stack.currentState.audioClips.single().isAudible)

        // Undo/Redo restores exact states
        stack.undo()
        assertEquals(1, stack.currentState.videoClips.size)
        stack.undo()
        assertFalse(stack.currentState.muteAllImportedVideos)
        assertFalse(stack.currentState.videoClips.single().isMuted)
        stack.redo()
        assertTrue(stack.currentState.muteAllImportedVideos)
        assertTrue(stack.currentState.videoClips.single().isMuted)
    }

    @Test
    fun splitVideoAtPlayhead_splitsCleanlyAndPreservesAudioFlags() {
        val clip = SharedVideoClip(
            id = "v1",
            filePath = "sample.mp4",
            displayName = "Intro",
            sourceDurationMs = 10_000L,
            isMuted = true,
            volume = 0.7f
        )
        val initial = SharedTimelineState(videoClips = listOf(clip), muteAllImportedVideos = true)
        val split = SharedTimelineOps.splitVideoAtPlayhead(initial, playheadMs = 4_000L)

        assertEquals(2, split.videoClips.size)
        assertEquals(4_000L, split.videoClips[0].durationMs)
        assertEquals(6_000L, split.videoClips[1].durationMs)
        assertTrue(split.videoClips.all { it.isMuted })
    }

    @Test
    fun ffmpegBuilder_mutesAllVideosWhileKeepingBackgroundMusicAudible() {
        val timeline = SharedTimelineState(
            videoClips = listOf(
                SharedVideoClip(id = "v1", filePath = "C:\\clips\\one.mp4", displayName = "One", sourceDurationMs = 4_000L, isMuted = true),
                SharedVideoClip(id = "v2", filePath = "C:\\clips\\two.mp4", displayName = "Two", sourceDurationMs = 3_000L, isMuted = true)
            ),
            audioClips = listOf(
                SharedAudioClip(id = "a1", filePath = "C:\\audio\\song.mp3", displayName = "Song", startTimeMs = 500L, sourceDurationMs = 10_000L, volume = 0.8f)
            ),
            muteAllImportedVideos = true
        )
        val cmd = FfmpegCommandBuilder.buildExportCommand(
            ffmpegExecutable = "ffmpeg.exe",
            timeline = timeline,
            config = SharedExportConfig(outputPath = "C:\\out\\export.mp4")
        )

        val filterIdx = cmd.indexOf("-filter_complex")
        assertTrue(filterIdx >= 0)
        val filterGraph = cmd[filterIdx + 1]
        assertTrue("Muted video clips should inject silent anullsrc", filterGraph.contains("anullsrc"))
        assertTrue("Music track should be delayed and mixed via amix", filterGraph.contains("adelay=500|500"))
        assertTrue(filterGraph.contains("amix=inputs=2"))
        assertTrue(cmd.contains("[aout]"))
        assertFalse(cmd.contains("-an"))
    }

    @Test
    fun ffmpegBuilder_exportsSilentVideoCleanlyWhenAllTracksMuted() {
        val timeline = SharedTimelineState(
            videoClips = listOf(
                SharedVideoClip(id = "v1", filePath = "a.mp4", displayName = "One", sourceDurationMs = 3_000L, isMuted = true)
            ),
            muteAllImportedVideos = true
        )
        val cmd = FfmpegCommandBuilder.buildExportCommand(
            ffmpegExecutable = "ffmpeg",
            timeline = timeline,
            config = SharedExportConfig(outputPath = "out.mp4")
        )

        assertTrue(cmd.contains("-an"))
        val filterGraph = cmd[cmd.indexOf("-filter_complex") + 1]
        assertTrue(filterGraph.contains("concat=n=1:v=1:a=0[vout]"))
    }
}

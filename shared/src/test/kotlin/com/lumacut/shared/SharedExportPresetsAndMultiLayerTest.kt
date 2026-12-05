package com.lumacut.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedExportPresetsAndMultiLayerTest {

    @Test
    fun builtInPresets_includeInstagramReelAndYouTube4K_andCustomRoundTrip() {
        val builtIn = SharedExportPresets.builtIn
        val igReel = builtIn.firstOrNull { it.name.contains("Instagram Reel", ignoreCase = true) }
        val yt4k = builtIn.firstOrNull { it.name.contains("YouTube Landscape 4K", ignoreCase = true) }

        assertNotNull(igReel)
        assertEquals(1080, igReel!!.width)
        assertEquals(1920, igReel.height)
        assertEquals(SharedAspectRatio.RATIO_9_16, igReel.aspectRatio)

        assertNotNull(yt4k)
        assertEquals(3840, yt4k!!.width)
        assertEquals(2160, yt4k.height)
        assertEquals(SharedAspectRatio.RATIO_16_9, yt4k.aspectRatio)

        val custom = listOf(
            SharedExportPreset(
                id = "custom_1",
                name = "My Podcast 4K",
                width = 3840,
                height = 2160,
                aspectRatio = SharedAspectRatio.RATIO_16_9,
                fps = 24,
                codec = SharedExportCodec.HEVC,
                tenBitColor = true,
                bitrateMbps = 32,
                crf = 18,
                isBuiltIn = false
            ),
            igReel
        )

        val encoded = SharedExportPresets.encodeCustomPresets(custom)
        val decoded = SharedExportPresets.decodeCustomPresets(encoded)
        assertEquals(1, decoded.size)
        assertEquals("My Podcast 4K", decoded[0].name)
        assertEquals(3840, decoded[0].width)
        assertEquals(2160, decoded[0].height)
        assertEquals(24, decoded[0].fps)
        assertEquals(SharedExportCodec.HEVC, decoded[0].codec)
        assertTrue(decoded[0].tenBitColor)
        assertFalse(decoded[0].isBuiltIn)
    }

    @Test
    fun mediaBinImport_doesNotAutoAddToTimeline_andSupportsMultiLayerVAndATracks() {
        var state = SharedTimelineState(projectTitle = "MultiLayer Test")
        val assetV1 = SharedMediaAsset(
            id = "asset_v1",
            filePath = "/tmp/base.mp4",
            displayName = "Base Clip",
            kind = SharedMediaKind.VIDEO,
            durationMs = 8_000L,
            width = 1920,
            height = 1080
        )
        val assetV2 = SharedMediaAsset(
            id = "asset_v2",
            filePath = "/tmp/overlay.mp4",
            displayName = "B-Roll Overlay",
            kind = SharedMediaKind.VIDEO,
            durationMs = 4_000L,
            width = 1280,
            height = 720
        )
        val assetA1 = SharedMediaAsset(
            id = "asset_a1",
            filePath = "/tmp/music.mp3",
            displayName = "Music Bed",
            kind = SharedMediaKind.AUDIO,
            durationMs = 12_000L
        )

        state = SharedTimelineOps.addMediaBinAssets(state, listOf(assetV1, assetV2, assetA1))
        assertEquals(3, state.mediaBin.size)
        // Must NOT auto-drop onto timeline
        assertTrue(state.videoClips.isEmpty())
        assertTrue(state.audioClips.isEmpty())

        // Manually place onto V1, V2 (PiP), A1, A2
        val baseClip = SharedVideoClip(
            id = "clip_v1",
            filePath = assetV1.filePath,
            displayName = assetV1.displayName,
            sourceDurationMs = assetV1.durationMs,
            trackIndex = 0
        )
        val overlayClip = SharedVideoClip(
            id = "clip_v2",
            filePath = assetV2.filePath,
            displayName = assetV2.displayName,
            sourceDurationMs = assetV2.durationMs,
            trackIndex = 1,
            timelineStartMs = 1_500L,
            scale = 0.4f,
            offsetXNorm = 0.78f,
            offsetYNorm = 0.25f,
            opacity = 0.9f
        )
        val audioA1 = SharedAudioClip(
            id = "clip_a1",
            filePath = assetA1.filePath,
            displayName = assetA1.displayName,
            sourceDurationMs = assetA1.durationMs,
            trackIndex = 0
        )
        val audioA2 = SharedAudioClip(
            id = "clip_a2",
            filePath = "/tmp/sfx.wav",
            displayName = "SFX Hit",
            startTimeMs = 2_000L,
            sourceDurationMs = 2_000L,
            trackIndex = 1
        )

        state = SharedTimelineOps.importVideoClips(state, listOf(baseClip, overlayClip))
        state = SharedTimelineOps.importAudioClips(state, listOf(audioA1, audioA2))

        assertEquals(2, state.effectiveVideoTrackCount)
        assertEquals(2, state.effectiveAudioTrackCount)
        assertEquals(1, state.baseVideoClips().size)
        assertEquals(1, state.overlayVideoClips().size)

        // JSON v4 round-trip preserves mediaBin, video tracks, PiP transform, and audio tracks
        val json = SharedProjectJsonCodec.encode(state)
        val restored = SharedProjectJsonCodec.decode(json).getOrThrow()

        assertEquals(3, restored.mediaBin.size)
        assertEquals(2, restored.videoClips.size)
        assertEquals(2, restored.audioClips.size)
        val restoredOverlay = restored.videoClips.first { it.id == "clip_v2" }
        assertEquals(1, restoredOverlay.trackIndex)
        assertEquals(1_500L, restoredOverlay.timelineStartMs)
        assertEquals(0.4f, restoredOverlay.scale, 0.001f)
        assertEquals(0.78f, restoredOverlay.offsetXNorm, 0.001f)
        assertEquals(0.25f, restoredOverlay.offsetYNorm, 0.001f)
        assertEquals(0.9f, restoredOverlay.opacity, 0.001f)
        assertEquals(1, restored.audioClips.first { it.id == "clip_a2" }.trackIndex)
    }

    @Test
    fun ffmpegCommandBuilder_compositesOverlayLayers_mixesMultiTrackAudio_andCapsThreads() {
        val state = SharedTimelineState(
            projectTitle = "Export MultiLayer",
            videoClips = listOf(
                SharedVideoClip(
                    id = "v1",
                    filePath = "/tmp/base.mp4",
                    displayName = "Base",
                    sourceDurationMs = 5_000L,
                    trackIndex = 0
                ),
                SharedVideoClip(
                    id = "v2",
                    filePath = "/tmp/pip.mp4",
                    displayName = "PiP",
                    sourceDurationMs = 3_000L,
                    trackIndex = 1,
                    timelineStartMs = 1_000L,
                    scale = 0.45f,
                    offsetXNorm = 0.75f,
                    offsetYNorm = 0.25f
                )
            ),
            audioClips = listOf(
                SharedAudioClip(
                    id = "a1",
                    filePath = "/tmp/bgm.mp3",
                    displayName = "BGM",
                    sourceDurationMs = 5_000L,
                    trackIndex = 0
                ),
                SharedAudioClip(
                    id = "a2",
                    filePath = "/tmp/vo.wav",
                    displayName = "Voice",
                    startTimeMs = 500L,
                    sourceDurationMs = 3_000L,
                    trackIndex = 1
                )
            )
        )

        val args = FfmpegCommandBuilder.buildExportCommand(
            ffmpegExecutable = "ffmpeg",
            timeline = state,
            config = SharedExportConfig(outputPath = "/tmp/out.mp4", width = 1920, height = 1080, fps = 30)
        )

        val filterIdx = args.indexOf("-filter_complex")
        assertTrue("Expected -filter_complex in export command", filterIdx >= 0)
        val filterGraph = args[filterIdx + 1]
        assertTrue("Expected overlay= in filter graph: $filterGraph", filterGraph.contains("overlay="))
        assertTrue("Expected amix=inputs= in filter graph: $filterGraph", filterGraph.contains("amix=inputs="))
        assertTrue("Expected -threads cap in export args", args.contains("-threads"))
    }
}

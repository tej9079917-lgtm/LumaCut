package com.example

import com.example.data.ProjectBundleManager
import com.example.data.ProjectBundleManifest
import com.example.media.AudioExtensionDspMath
import com.example.media.FrameColorStats
import com.example.media.FrameThumbnailExtractor
import com.example.media.SmartEditingEngine
import com.example.model.AspectRatio
import com.example.model.AudioVolumeKeyframe
import com.example.model.CaptionClip
import com.example.model.DoodlePoint
import com.example.model.DoodleStroke
import com.example.model.DoodleTool
import com.example.model.KeyframeEasing
import com.example.model.KeyframeEvaluator
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.SplitScreenLayout
import com.example.model.StemIsolationMode
import com.example.model.TimelineChapterMarker
import com.example.model.TimelineDocument
import com.example.model.TransformKeyframe
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioV7FeaturesTest {

    @Test
    fun overlayKeyframes_interpolatePositionScaleRotationAndOpacity_andReposition() {
        val k1 = TransformKeyframe(
            id = "kf_1",
            timeOffsetMs = 0L,
            offsetX = -0.2f,
            offsetY = 0.0f,
            scale = 1.0f,
            rotationDegrees = 0f,
            opacity = 0.2f,
            easing = KeyframeEasing.LINEAR
        )
        val k2 = TransformKeyframe(
            id = "kf_2",
            timeOffsetMs = 2000L,
            offsetX = 0.2f,
            offsetY = 0.4f,
            scale = 2.0f,
            rotationDegrees = 90f,
            opacity = 1.0f,
            easing = KeyframeEasing.LINEAR
        )
        val overlay = OverlayLayer(
            id = "ov_1",
            type = OverlayType.TEXT,
            text = "Animated Title",
            startTimeMs = 1000L,
            durationMs = 2000L,
            keyframes = listOf(k1, k2)
        )

        val mid = KeyframeEvaluator.evaluateOverlay(overlay, globalTimelineMs = 2000L)
        assertEquals(0.0f, mid.offsetX, 0.01f)
        assertEquals(0.2f, mid.offsetY, 0.01f)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(45f, mid.rotationDegrees, 0.5f)
        assertEquals(0.6f, mid.opacity, 0.01f)

        val moved = KeyframeEvaluator.moveKeyframeInList(overlay.keyframes, "kf_2", 1500L, 2000L)
        assertEquals(1500L, moved.first { it.id == "kf_2" }.timeOffsetMs)
    }

    @Test
    fun smartEditingEngine_autoSilenceRemover_detectsAndJumpCutsSilences() {
        // 40 bins over 4000ms (100ms/bin): loud 0..1000ms, silent 1000..2200ms, loud 2200..4000ms
        val peaks = List(40) { idx ->
            if (idx in 10..21) 0.002f else 0.5f
        }
        val silences = SmartEditingEngine.detectSilenceRanges(
            peaks = peaks,
            clipDurationMs = 4000L,
            silenceThresholdDb = -32f,
            minSilenceMs = 450L
        )
        assertEquals(1, silences.size)
        assertTrue(silences[0].durationMs >= 1000L)

        val clip = MainClip(
            id = "clip_1",
            uri = "file:///sample.mp4",
            displayName = "Vlog Take 1",
            mediaType = MainMediaType.VIDEO,
            sourceDurationMs = 4000L,
            trimStartMs = 0L,
            trimEndMs = 4000L
        )
        val jumpCut = SmartEditingEngine.planJumpCutClips(clip, silences)
        assertEquals(2, jumpCut.size)
        assertTrue(jumpCut.sumOf { it.durationMs } < clip.durationMs)
    }

    @Test
    fun smartEditingEngine_beatSync_autoReframe_motionTrack_colorMatch_andChapters() {
        val c1 = MainClip(id = "c1", uri = "u1", displayName = "Shot 1", mediaType = MainMediaType.VIDEO, sourceDurationMs = 4000L, trimEndMs = 4000L)
        val c2 = MainClip(id = "c2", uri = "u2", displayName = "Shot 2", mediaType = MainMediaType.VIDEO, sourceDurationMs = 4000L, trimEndMs = 4000L)
        val synced = SmartEditingEngine.planBeatSyncClips(
            clips = listOf(c1, c2),
            beatPositionsMs = listOf(0L, 500L, 1000L, 1500L, 2000L, 2500L, 3000L),
            beatsPerCut = 2
        )
        assertEquals(2, synced.size)
        assertEquals(1000L, synced[0].durationMs)

        val reframeKfs = SmartEditingEngine.generateAutoReframeKeyframes(c1, reframeScale = 1.7f)
        assertTrue(reframeKfs.size >= 3)
        assertTrue(reframeKfs.all { it.scale >= 1.69f })

        val trackPts = SmartEditingEngine.generateMotionTrackKeyframes(0L, 2000L, 0.4f, 0.5f)
        assertTrue(trackPts.size >= 4)

        val matched = SmartEditingEngine.computeColorMatchAdjustments(
            reference = FrameColorStats(avgLuma = 0.65f, lumaStdDev = 0.22f, avgR = 0.72f, avgG = 0.62f, avgB = 0.50f, avgSaturation = 0.45f),
            target = FrameColorStats(avgLuma = 0.35f, lumaStdDev = 0.14f, avgR = 0.32f, avgG = 0.36f, avgB = 0.44f, avgSaturation = 0.25f)
        )
        assertTrue("Expected brighter lift", matched.brightness > 0f)
        assertTrue("Expected warmer temperature", matched.temperature > 0f)

        val chaptersText = SmartEditingEngine.formatYouTubeChapters(
            listOf(
                TimelineChapterMarker(timeMs = 84_000L, title = "Live Demo"),
                TimelineChapterMarker(timeMs = 0L, title = "Intro")
            )
        )
        assertEquals("00:00 Intro\n01:24 Live Demo", chaptersText)
    }

    @Test
    fun audioDspMath_volumeEnvelope_lufsNormalization_andStemSeparation() {
        val kfs = listOf(
            AudioVolumeKeyframe(timeOffsetMs = 0L, volume = 0.0f),
            AudioVolumeKeyframe(timeOffsetMs = 1000L, volume = 1.0f),
            AudioVolumeKeyframe(timeOffsetMs = 2000L, volume = 0.5f)
        )
        assertEquals(0.5f, AudioExtensionDspMath.evaluateVolumeEnvelope(kfs, 500L, 1f), 0.01f)
        assertEquals(0.75f, AudioExtensionDspMath.evaluateVolumeEnvelope(kfs, 1500L, 1f), 0.01f)

        val quietGain = AudioExtensionDspMath.computeLufsMakeupGain(measuredRms = 0.03f, targetLufs = -14f)
        assertTrue("Quiet audio should receive positive gain boost", quietGain > 1.5f)

        val (vL, vR) = AudioExtensionDspMath.applyStemSeparation(0.6f, 0.6f, StemIsolationMode.VOCALS_ONLY, 0.1f)
        assertEquals(vL, vR, 0.001f)
        assertTrue(vL in -1f..1f)

        val (iL, iR) = AudioExtensionDspMath.applyStemSeparation(0.6f, 0.6f, StemIsolationMode.INSTRUMENTAL_ONLY, 0.0f)
        // Pure mono center signal is suppressed in instrumental side channel
        assertEquals(0f, iL, 0.01f)
        assertEquals(0f, iR, 0.01f)
    }

    @Test
    fun extraExportEncoders_gif89aAndWavProduceValidHeaders() {
        val frame1 = IntArray(8 * 8) { 0xFFFFAA00.toInt() }
        val frame2 = IntArray(8 * 8) { 0xFF00AAFF.toInt() }
        val gifBytes = FrameThumbnailExtractor.encodeGif89a(listOf(frame1, frame2), width = 8, height = 8, delayCs = 10)
        assertTrue(gifBytes.size > 40)
        assertEquals("GIF89a", String(gifBytes.copyOfRange(0, 6), Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), gifBytes.last())

        val pcm = ByteArray(1600) { (it % 127).toByte() }
        val wavBytes = FrameThumbnailExtractor.wrapPcm16AsWav(pcm, sampleRate = 44100, channels = 2)
        assertEquals(44 + pcm.size, wavBytes.size)
        assertEquals("RIFF", String(wavBytes.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wavBytes.copyOfRange(8, 12), Charsets.US_ASCII))
    }

    @Test
    fun projectBundleManifest_serializesAndDeserializesAllV7TimelineFields() {
        val doc = TimelineDocument(
            mainClips = listOf(
                MainClip(
                    id = "m1",
                    uri = "media/clip_0.mp4",
                    displayName = "Intro",
                    mediaType = MainMediaType.VIDEO,
                    sourceDurationMs = 4000L,
                    trimEndMs = 4000L,
                    isReversed = true,
                    compoundGroupId = "grp_1"
                )
            ),
            captions = listOf(
                CaptionClip(
                    id = "cap1",
                    startTimeMs = 0L,
                    endTimeMs = 2000L,
                    text = "నమస్కారం",
                    secondaryText = "Namaskaram",
                    showDualLanguage = true
                )
            ),
            splitScreenLayout = SplitScreenLayout.SPLIT_2_HORIZONTAL,
            splitScreenBorderDp = 4f,
            chapterMarkers = listOf(TimelineChapterMarker(id = "ch1", timeMs = 0L, title = "Start")),
            doodleStrokes = listOf(
                DoodleStroke(
                    id = "d1",
                    tool = DoodleTool.ARROW,
                    points = listOf(DoodlePoint(0.2f, 0.2f), DoodlePoint(0.7f, 0.5f))
                )
            )
        )
        val manifest = ProjectBundleManifest(
            projectTitle = "Creator Vlog 4K",
            aspectRatioName = AspectRatio.PORTRAIT_9_16.name,
            timeline = doc
        )
        val json = ProjectBundleManager.serializeManifest(manifest)
        val restored = ProjectBundleManager.deserializeManifest(json)
        assertNotNull(restored)
        assertEquals("Creator Vlog 4K", restored!!.projectTitle)
        assertEquals(true, restored.timeline.mainClips.first().isReversed)
        assertEquals("Namaskaram", restored.timeline.captions.first().secondaryText)
        assertEquals(true, restored.timeline.captions.first().showDualLanguage)
        assertEquals(SplitScreenLayout.SPLIT_2_HORIZONTAL, restored.timeline.splitScreenLayout)
        assertEquals(1, restored.timeline.chapterMarkers.size)
        assertEquals(DoodleTool.ARROW, restored.timeline.doodleStrokes.first().tool)
    }
}

package com.lumacut.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedKeyframesAndCatalogTest {

    @Test
    fun `creative catalog exposes 50 transitions and at least 50 visual effects`() {
        assertEquals(50, SharedCreativeCatalog.transitions.size)
        assertTrue(
            "Expected >= 50 visual effects, got ${SharedCreativeCatalog.visualEffects.size}",
            SharedCreativeCatalog.visualEffects.size >= 50
        )
        assertEquals(
            SharedCreativeCatalog.transitions.size,
            SharedCreativeCatalog.transitions.map { it.id }.distinct().size
        )
        assertEquals(
            SharedCreativeCatalog.visualEffects.size,
            SharedCreativeCatalog.visualEffects.map { it.id }.distinct().size
        )
    }

    @Test
    fun `all easing curves start at 0 and end at 1 with distinct shapes`() {
        for (curve in SharedEasingCurve.entries) {
            assertEquals("Start for ${curve.name}", 0f, curve.evaluate(0f), 0.001f)
            assertEquals("End for ${curve.name}", 1f, curve.evaluate(1f), 0.001f)
        }
        assertTrue(SharedEasingCurve.EASE_IN.evaluate(0.5f) < 0.35f)
        assertTrue(SharedEasingCurve.EASE_OUT.evaluate(0.5f) > 0.65f)
        assertEquals(0.5f, SharedEasingCurve.LINEAR.evaluate(0.5f), 0.001f)
        assertTrue(SharedEasingCurve.OVERSHOOT.evaluate(0.75f) > 1.0f)
    }

    @Test
    fun `keyframe evaluator interpolates scale opacity rotation and position`() {
        val clip = SharedVideoClip(
            id = "clip_anim",
            filePath = "/videos/4k_demo.mp4",
            displayName = "4K Demo",
            sourceDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            width = 3840,
            height = 2160,
            keyframes = listOf(
                SharedTransformKeyframe(
                    id = "kf_1",
                    timeOffsetMs = 0L,
                    scale = 1.0f,
                    opacity = 0.0f,
                    rotationDeg = 0f,
                    offsetXNorm = 0.2f,
                    offsetYNorm = 0.3f,
                    easing = SharedEasingCurve.LINEAR
                ),
                SharedTransformKeyframe(
                    id = "kf_2",
                    timeOffsetMs = 2_000L,
                    scale = 2.0f,
                    opacity = 1.0f,
                    rotationDeg = 90f,
                    offsetXNorm = 0.8f,
                    offsetYNorm = 0.7f,
                    easing = SharedEasingCurve.LINEAR
                )
            )
        )

        assertTrue(clip.isHighRes4K)
        val mid = SharedKeyframeEvaluator.evaluate(clip, localTimeMs = 1_000L)
        assertEquals(1.5f, mid.scale, 0.01f)
        assertEquals(0.5f, mid.opacity, 0.01f)
        assertEquals(45f, mid.rotationDeg, 0.5f)
        assertEquals(0.5f, mid.offsetXNorm, 0.01f)
        assertEquals(0.5f, mid.offsetYNorm, 0.01f)
    }

    @Test
    fun `json codec v5 round trips keyframes rotation and proxy paths`() {
        val clip = SharedVideoClip(
            id = "clip_4k",
            filePath = "/media/raw_4k.mp4",
            proxyFilePath = "/proxies/raw_4k_720p.mp4",
            displayName = "RAW 4K",
            sourceDurationMs = 8_000L,
            trimStartMs = 0L,
            trimEndMs = 8_000L,
            width = 3840,
            height = 2160,
            rotationDeg = 18.5f,
            keyframes = listOf(
                SharedTransformKeyframe(
                    id = "k1",
                    timeOffsetMs = 500L,
                    scale = 1.25f,
                    opacity = 0.8f,
                    rotationDeg = -15f,
                    offsetXNorm = 0.5f,
                    offsetYNorm = 0.5f,
                    easing = SharedEasingCurve.OVERSHOOT
                )
            )
        )
        val timeline = SharedTimelineState(videoClips = listOf(clip))
        val encoded = SharedProjectJsonCodec.encode(timeline)
        val decoded = SharedProjectJsonCodec.decode(encoded).getOrThrow()

        val restored = decoded.videoClips.single()
        assertEquals("/proxies/raw_4k_720p.mp4", restored.proxyFilePath)
        assertEquals(18.5f, restored.rotationDeg, 0.01f)
        assertEquals(1, restored.keyframes.size)
        assertEquals(SharedEasingCurve.OVERSHOOT, restored.keyframes.first().easing)
        assertEquals(1.25f, restored.keyframes.first().scale, 0.01f)
    }

    @Test
    fun `ffmpeg export centers overlays at 0_5 and preserves original 4k source path`() {
        val base = SharedVideoClip(
            id = "v1",
            filePath = "/source/main_4k.mp4",
            proxyFilePath = "/proxies/main_720p.mp4",
            displayName = "Main",
            sourceDurationMs = 5_000L,
            trimStartMs = 0L,
            trimEndMs = 5_000L,
            trackIndex = 0
        )
        val overlay = SharedVideoClip(
            id = "v2",
            filePath = "/source/overlay_4k.mp4",
            proxyFilePath = "/proxies/overlay_720p.mp4",
            displayName = "Overlay",
            sourceDurationMs = 5_000L,
            trimStartMs = 0L,
            trimEndMs = 5_000L,
            trackIndex = 1,
            offsetXNorm = 0.5f,
            offsetYNorm = 0.5f,
            scale = 0.6f,
            rotationDeg = 12f
        )
        val cmd = FfmpegCommandBuilder.buildExportCommand(
            ffmpegExecutable = "ffmpeg",
            timeline = SharedTimelineState(videoClips = listOf(base, overlay)),
            config = SharedExportConfig(outputPath = "/out/final.mp4")
        )
        val joined = cmd.joinToString(" ")
        assertTrue("Export must use original 4K main source", joined.contains("/source/main_4k.mp4"))
        assertTrue("Export must use original 4K overlay source", joined.contains("/source/overlay_4k.mp4"))
        assertTrue("Export must NOT use 720p proxy", !joined.contains("/proxies/"))
        assertTrue("Overlay must be centered using W*0.5000-w/2", joined.contains("W*0.5000-w/2"))
        assertTrue("Overlay rotation filter must be emitted", joined.contains("rotate="))
    }
}

package com.lumacut.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SharedProCreativeEngineTest {

    @Test
    fun creativeCatalogProvidesOver100EffectsTransitionsAndAnimationsPlus13Languages() {
        assertTrue("Expected at least 60 visual effects", SharedCreativeCatalog.visualEffects.size >= 60)
        assertTrue("Expected at least 24 transitions", SharedCreativeCatalog.transitions.size >= 24)
        assertTrue("Expected at least 24 animations", SharedCreativeCatalog.animations.size >= 24)
        assertTrue("Expected 100+ total creative items", SharedCreativeCatalog.totalCreativeCount >= 100)
        assertEquals(13, SharedCreativeCatalog.multilingualTitlePresets.size)

        // Verify live animation card evaluator produces finite bounded values across all slots
        SharedCreativeCatalog.animations.forEach { anim ->
            val mid = SharedCreativeCatalog.evaluateAnimation(anim.id, 0.5f)
            assertTrue("Alpha must be in 0..1 for ${anim.id}", mid.alpha in 0f..1f)
            assertTrue("ScaleX must be positive for ${anim.id}", mid.scaleX > 0f)
            assertTrue("ScaleY must be positive for ${anim.id}", mid.scaleY > 0f)
        }
    }

    @Test
    fun offlineSfxSynthesizerGeneratesValidWavBytesForAll25Presets() {
        assertEquals(25, SharedSfxSynthesizer.allPresets.size)
        SharedSfxSynthesizer.allPresets.forEach { preset ->
            val wav = SharedSfxSynthesizer.synthesizeWavBytes(preset)
            assertTrue("WAV too small for ${preset.id}", wav.size > 1000)
            assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
            assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
            assertEquals("fmt ", String(wav.copyOfRange(12, 16), Charsets.US_ASCII))
            assertEquals("data", String(wav.copyOfRange(36, 40), Charsets.US_ASCII))
        }
    }

    @Test
    fun ffmpegCommandBuilderEmitsWatermarkLogoCodec10BitAndProFilters() {
        val tempLogo = File.createTempFile("lumacut_logo_test", ".png").apply {
            writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
            deleteOnExit()
        }
        val clip = SharedVideoClip(
            filePath = "/tmp/sample.mp4",
            displayName = "Scene 1",
            sourceDurationMs = 8_000L,
            effectId = "fx_cine_teal_orange",
            flipHorizontal = true,
            enhance = SharedVideoEnhanceConfig(enhance2KEnabled = true, stabilizeEnabled = true),
            chromaKey = SharedChromaKeyConfig(enabled = true, keyColorHex = "#00FF00", similarity = 0.25f),
            voiceIsolation = SharedVoiceIsolationConfig(
                enabled = true,
                voiceLevel = 1.4f,
                backgroundLevel = 0.2f,
                oneSwitchCleanup = true,
                voiceEffect = SharedVoiceEffectPreset.TELEPHONE
            )
        )
        val timeline = SharedTimelineState(
            projectTitle = "Creator Pro",
            videoClips = listOf(clip),
            brandWatermark = SharedBrandWatermark(
                enabled = true,
                platform = SharedWatermarkPlatform.INSTAGRAM,
                customText = "my.creator.page",
                logoFilePath = tempLogo.absolutePath,
                showLogo = true,
                position = SharedWatermarkPosition.BOTTOM_RIGHT
            )
        )
        val cfg = SharedExportConfig(
            outputPath = "/tmp/out_4k.mp4",
            width = 3840,
            height = 2160,
            fps = 60,
            codec = SharedExportCodec.HEVC,
            tenBitColor = true,
            preferHardwareEncoder = false
        )

        val cmd = FfmpegCommandBuilder.buildExportCommand("ffmpeg", timeline, cfg)
        val joined = cmd.joinToString(" ")

        assertTrue("Expected libx265 codec", joined.contains("-c:v libx265"))
        assertTrue("Expected 10-bit pixel format", joined.contains("yuv420p10le"))
        assertTrue("Expected hflip", joined.contains("hflip"))
        assertTrue("Expected deshake stabilize", joined.contains("deshake"))
        assertTrue("Expected chromakey", joined.contains("chromakey=0x00FF00"))
        assertTrue("Expected enhance 2K hqdn3d/unsharp", joined.contains("hqdn3d") && joined.contains("unsharp"))
        assertTrue("Expected voice cleanup afftdn + loudnorm", joined.contains("afftdn") && joined.contains("loudnorm"))
        assertTrue("Expected formatted IG watermark drawtext", joined.contains("IG  @my.creator.page"))
        assertTrue("Expected logo overlay filter", joined.contains("[wmlogo]overlay="))
    }

    @Test
    fun projectJsonCodecV3RoundTripsBrandWatermarkOutroShapesAndClipProFields() {
        val original = SharedTimelineState(
            projectTitle = "Local Pro Edit",
            aspectRatio = SharedAspectRatio.RATIO_9_16,
            localOnlyMode = true,
            useProxiesForPreview = true,
            brandWatermark = SharedBrandWatermark(
                enabled = true,
                platform = SharedWatermarkPlatform.YOUTUBE,
                customText = "@LumaCutChannel",
                position = SharedWatermarkPosition.TOP_RIGHT,
                opacity = 0.72f,
                scale = 1.25f
            ),
            brandOutro = SharedBrandOutroConfig(
                template = SharedOutroTemplate.NEON_GAMING,
                channelName = "LumaCut HQ",
                editorName = "Edited by Alex",
                instagramHandle = "@lumacut.ig",
                youtubeHandle = "@LumaCutHQ",
                durationMs = 5_000L
            ),
            videoClips = listOf(
                SharedVideoClip(
                    filePath = "/videos/a.mp4",
                    displayName = "Intro Shot",
                    sourceDurationMs = 6_000L,
                    effectId = "fx_glow_cyberpunk",
                    transitionInId = "tr_wipe_left",
                    inAnimationId = "anim_in_pop",
                    speedCurve = SharedSpeedCurvePreset.HERO_TIME,
                    flipHorizontal = true,
                    enhance = SharedVideoEnhanceConfig(enhance2KEnabled = true, stabilizeEnabled = true),
                    voiceIsolation = SharedVoiceIsolationConfig(enabled = true, oneSwitchCleanup = true, voiceEffect = SharedVoiceEffectPreset.CHIPMUNK)
                )
            ),
            shapeOverlays = listOf(
                SharedShapeOverlay(kind = SharedShapeKind.STAR, label = "PRO", startTimeMs = 1_000L, durationMs = 2_500L)
            )
        )

        val encoded = SharedProjectJsonCodec.encode(original)
        val decoded = SharedProjectJsonCodec.decode(encoded).getOrThrow()

        assertEquals(original.projectTitle, decoded.projectTitle)
        assertEquals(original.aspectRatio, decoded.aspectRatio)
        assertTrue(decoded.brandWatermark.enabled)
        assertEquals(SharedWatermarkPlatform.YOUTUBE, decoded.brandWatermark.platform)
        assertEquals("@LumaCutChannel", decoded.brandWatermark.customText)
        assertEquals(SharedWatermarkPosition.TOP_RIGHT, decoded.brandWatermark.position)
        assertEquals(SharedOutroTemplate.NEON_GAMING, decoded.brandOutro.template)
        assertEquals("Edited by Alex", decoded.brandOutro.editorName)
        assertEquals(1, decoded.shapeOverlays.size)
        assertEquals(SharedShapeKind.STAR, decoded.shapeOverlays.first().kind)
        val c = decoded.videoClips.first()
        assertEquals("fx_glow_cyberpunk", c.effectId)
        assertEquals("tr_wipe_left", c.transitionInId)
        assertEquals("anim_in_pop", c.inAnimationId)
        assertEquals(SharedSpeedCurvePreset.HERO_TIME, c.speedCurve)
        assertTrue(c.flipHorizontal)
        assertFalse(c.flipVertical)
        assertTrue(c.enhance.enhance2KEnabled)
        assertEquals(SharedVoiceEffectPreset.CHIPMUNK, c.voiceIsolation.voiceEffect)
    }
}

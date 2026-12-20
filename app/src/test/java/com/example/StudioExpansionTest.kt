package com.example

import com.example.data.BrandKitConfig
import com.example.data.BrandKitManager
import com.example.data.LogoEntrancePreset
import com.example.data.LogoFrameShape
import com.example.data.OutroBgStyle
import com.example.data.OutroExitTransition
import com.example.data.OutroIconKind
import com.example.data.OutroMotionPreset
import com.example.data.OutroTextEffect
import com.example.history.ApplyCaptionAnimationToAllCommand
import com.example.history.CaptionAnimationSnapshot
import com.example.history.EditorDocumentState
import com.example.media.SubtitleAnimationEngine
import com.example.model.AudioSettings
import com.example.model.CaptionClip
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
import com.example.model.FilterPreset
import com.example.model.FxType
import com.example.model.HslBandAdjustment
import com.example.model.KeyframeEasing
import com.example.model.OverlayBlendMode
import com.example.model.SubtitleKeyframe
import com.example.model.SubtitleTransitionType
import com.example.model.TimelineDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM unit tests verifying the Pro Studio Expansion:
 * 1) 16 Subtitle Entrance & Exit Transitions + Keyframe Interpolation
 * 2) One-Tap Apply-Animation-to-All Command with Undo Round-Trip
 * 3) Pro Color Matrix Engine (Vibrance, Clarity, Dehaze, Split Toning, 8-Band HSL)
 * 4) Expanded Fairlight AudioSettings, 12 Fusion FxTypes, 7 BlendModes, and BrandKit Outro/Logo Config
 */
class StudioExpansionTest {

    @Test
    fun all16SubtitleTransitionsEvaluateDeterministicallyForEntranceAndExit() {
        val types = SubtitleTransitionType.entries
        assertEquals("Expected 16 subtitle transition presets", 16, types.size)

        for (type in types) {
            val caption = CaptionClip(
                id = "cap_${type.name}",
                text = "Hello Pro Studio",
                startTimeMs = 1_000L,
                endTimeMs = 4_000L,
                entranceAnimation = type,
                exitAnimation = type,
                entranceDurationMs = 500L,
                exitDurationMs = 500L,
                animationEasing = KeyframeEasing.EASE_OUT
            )

            val startFrame = SubtitleAnimationEngine.evaluate(caption, 1_000L, 1080f, 1920f)
            val midFrame = SubtitleAnimationEngine.evaluate(caption, 2_500L, 1080f, 1920f)
            val endFrame = SubtitleAnimationEngine.evaluate(caption, 4_000L, 1080f, 1920f)

            // Hold / middle of cue must settle to readable full opacity and unit scale
            assertEquals("Mid alpha for ${type.name}", 1f, midFrame.alpha, 0.01f)
            assertEquals("Mid scaleX for ${type.name}", 1f, midFrame.scaleX, 0.01f)
            assertEquals("Mid scaleY for ${type.name}", 1f, midFrame.scaleY, 0.01f)
            assertFalse("NaN translateX at start for ${type.name}", startFrame.translateXPx.isNaN())
            assertFalse("NaN translateY at end for ${type.name}", endFrame.translateYPx.isNaN())
            assertTrue("Alpha stays in 0..1 at start for ${type.name}", startFrame.alpha in 0f..1f)
            assertTrue("Alpha stays in 0..1 at end for ${type.name}", endFrame.alpha in 0f..1f)
        }
    }

    @Test
    fun customSubtitleKeyframesInterpolateSmoothlyAcrossLifetime() {
        val kfStart = SubtitleKeyframe(
            id = "kf1",
            normalizedTime = 0.0f,
            offsetX = -0.20f,
            offsetY = 0.10f,
            scale = 0.80f,
            rotationDegrees = -10f,
            opacity = 0.50f,
            easing = KeyframeEasing.LINEAR
        )
        val kfEnd = SubtitleKeyframe(
            id = "kf2",
            normalizedTime = 1.0f,
            offsetX = 0.20f,
            offsetY = -0.10f,
            scale = 1.40f,
            rotationDegrees = 10f,
            opacity = 1.00f,
            easing = KeyframeEasing.LINEAR
        )
        val caption = CaptionClip(
            id = "cap_kf",
            text = "Keyframe Motion",
            startTimeMs = 0L,
            endTimeMs = 2_000L,
            entranceAnimation = SubtitleTransitionType.NONE,
            exitAnimation = SubtitleTransitionType.NONE,
            keyframes = listOf(kfStart, kfEnd)
        )

        val mid = SubtitleAnimationEngine.evaluate(caption, 1_000L, 1000f, 1000f)
        assertEquals(0f, mid.translateXPx, 1.5f)
        assertEquals(0f, mid.translateYPx, 1.5f)
        assertEquals(1.10f, mid.scaleX, 0.02f)
        assertEquals(0f, mid.rotationDeg, 0.5f)
        assertEquals(0.75f, mid.alpha, 0.02f)
    }

    @Test
    fun applyCaptionAnimationToAllCommandExecutesAndUndoesCleanly() {
        val c1 = CaptionClip(
            id = "c1",
            text = "First",
            startTimeMs = 0L,
            endTimeMs = 1_500L,
            entranceAnimation = SubtitleTransitionType.FADE,
            exitAnimation = SubtitleTransitionType.NONE
        )
        val c2 = CaptionClip(
            id = "c2",
            text = "Second",
            startTimeMs = 1_500L,
            endTimeMs = 3_000L,
            entranceAnimation = SubtitleTransitionType.POP,
            exitAnimation = SubtitleTransitionType.ZOOM_OUT
        )
        val initial = EditorDocumentState(timeline = TimelineDocument(captions = listOf(c1, c2)))

        val target = CaptionAnimationSnapshot(
            entranceAnimation = SubtitleTransitionType.GLITCH_RGB,
            exitAnimation = SubtitleTransitionType.SLIDE_DOWN,
            entranceDurationMs = 450L,
            exitDurationMs = 350L,
            animationEasing = KeyframeEasing.SPRING,
            keyframes = emptyList()
        )
        val previous = mapOf(
            c1.id to CaptionAnimationSnapshot(
                c1.entranceAnimation, c1.exitAnimation, c1.entranceDurationMs,
                c1.exitDurationMs, c1.animationEasing, c1.keyframes
            ),
            c2.id to CaptionAnimationSnapshot(
                c2.entranceAnimation, c2.exitAnimation, c2.entranceDurationMs,
                c2.exitDurationMs, c2.animationEasing, c2.keyframes
            )
        )
        val cmd = ApplyCaptionAnimationToAllCommand(target = target, previousById = previous)

        val applied = cmd.execute(initial)
        assertTrue(applied.timeline.captions.all { it.entranceAnimation == SubtitleTransitionType.GLITCH_RGB })
        assertTrue(applied.timeline.captions.all { it.exitAnimation == SubtitleTransitionType.SLIDE_DOWN })
        assertTrue(applied.timeline.captions.all { it.entranceDurationMs == 450L })

        val undone = cmd.undo(applied)
        assertEquals(SubtitleTransitionType.FADE, undone.timeline.captions[0].entranceAnimation)
        assertEquals(SubtitleTransitionType.POP, undone.timeline.captions[1].entranceAnimation)
        assertEquals(SubtitleTransitionType.ZOOM_OUT, undone.timeline.captions[1].exitAnimation)
    }

    @Test
    fun colorMatrixEngineRespondsToProOpticsSplitToningAnd8BandHsl() {
        val neutral = ColorMatrixEngine.buildCombinedMatrix(
            preset = FilterPreset.ORIGINAL,
            intensity = 1f,
            adjustments = ColorAdjustments()
        )
        val proGrade = ColorMatrixEngine.buildCombinedMatrix(
            preset = FilterPreset.ORIGINAL,
            intensity = 1f,
            adjustments = ColorAdjustments(
                vibrance = 0.45f,
                clarity = 0.35f,
                dehaze = 0.25f,
                splitShadowHue = 205f,
                splitShadowAmount = 0.50f,
                splitHighlightHue = 38f,
                splitHighlightAmount = 0.40f,
                hslBands = List(8) { idx ->
                    if (idx == 0) HslBandAdjustment(hueShift = 10f, saturation = 0.4f, luminance = 0.1f)
                    else HslBandAdjustment()
                }
            )
        )

        assertEquals(20, proGrade.size)
        assertTrue("All matrix elements must be finite", proGrade.all { it.isFinite() })
        assertNotEquals("Pro color grade should differ from neutral", neutral[0], proGrade[0])
    }

    @Test
    fun expandedFairlightFusionAndOutroModelsHaveFullParity() {
        val audio = AudioSettings(
            eq60HzDb = 3.5f,
            eq14kHzDb = 2.0f,
            highPassHz = 85f,
            lowPassHz = 16_000f,
            deEsserAmount = 0.4f,
            limiterEnabled = true,
            echoDelayMs = 180f,
            stereoPan = -0.25f
        )
        assertTrue(audio.hasActive7BandEq)
        assertTrue(audio.hasActiveEq)

        assertEquals(12, FxType.entries.size)
        assertEquals(7, OverlayBlendMode.entries.size)

        val brand = BrandKitConfig(
            outroMotion = OutroMotionPreset.SPIN_DROP,
            outroExitTransition = OutroExitTransition.BLUR_OUT,
            outroTextEffect = OutroTextEffect.BOUNCE_CASCADE,
            outroBgStyle = OutroBgStyle.CYBER_GRID,
            outroIcon = OutroIconKind.CROWN,
            logoShape = LogoFrameShape.CIRCLE,
            logoUri = "content://example/logo.png",
            logoOverlayScale = 0.28f
        )
        assertEquals("content://example/logo.png", brand.logoUri)
        assertEquals(LogoFrameShape.CIRCLE, brand.logoShape)
        assertEquals(OutroIconKind.CROWN, brand.outroIcon)
    }

    @Test
    fun logoEntrancePresetsAndKeyframeBuilderWorkCorrectly() {
        assertEquals(6, LogoEntrancePreset.entries.size)

        // Identity NONE preset yields empty keyframes
        val staticKfs = BrandKitManager.buildLogoEntranceKeyframes(
            targetScale = 0.5f,
            targetOpacity = 0.9f,
            offsetX = 0.32f,
            offsetY = -0.36f,
            preset = LogoEntrancePreset.NONE,
            startScaleMultiplier = 1.0f,
            startRotationDeg = 0f,
            durationMs = 400L,
            easing = KeyframeEasing.EASE_OUT
        )
        assertTrue("Static NONE entrance should produce no keyframes", staticKfs.isEmpty())

        // SPIRAL_POP starts scaled down & rotated -360 deg, settles at target scale & 0 deg
        val spiralKfs = BrandKitManager.buildLogoEntranceKeyframes(
            targetScale = 0.60f,
            targetOpacity = 1.0f,
            offsetX = 0f,
            offsetY = -0.22f,
            preset = LogoEntrancePreset.SPIRAL_POP,
            startScaleMultiplier = LogoEntrancePreset.SPIRAL_POP.startScale,
            startRotationDeg = LogoEntrancePreset.SPIRAL_POP.startRotationDeg,
            durationMs = LogoEntrancePreset.SPIRAL_POP.durationMs,
            easing = LogoEntrancePreset.SPIRAL_POP.easing
        )
        assertEquals(2, spiralKfs.size)
        assertEquals(0L, spiralKfs[0].timeOffsetMs)
        assertEquals(0.12f, spiralKfs[0].scale, 0.01f)
        assertEquals(-360f, spiralKfs[0].rotationDegrees, 0.01f)
        assertEquals(0f, spiralKfs[0].opacity, 0.01f)
        assertEquals(720L, spiralKfs[1].timeOffsetMs)
        assertEquals(0.60f, spiralKfs[1].scale, 0.01f)
        assertEquals(0f, spiralKfs[1].rotationDegrees, 0.01f)
        assertEquals(1.0f, spiralKfs[1].opacity, 0.01f)
        assertEquals(KeyframeEasing.SPRING, spiralKfs[1].easing)

        // Extreme custom values clamp cleanly to safe bounds
        val clamped = BrandKitManager.buildLogoEntranceKeyframes(
            targetScale = 1.0f,
            targetOpacity = 0.8f,
            offsetX = -0.32f,
            offsetY = 0.36f,
            preset = LogoEntrancePreset.NONE,
            startScaleMultiplier = 99f,
            startRotationDeg = 999f,
            durationMs = 99_999L,
            easing = KeyframeEasing.BOUNCE
        )
        assertEquals(2, clamped.size)
        assertEquals(2.50f, clamped[0].scale, 0.01f)
        assertEquals(360f, clamped[0].rotationDegrees, 0.01f)
        assertEquals(2_000L, clamped[1].timeOffsetMs)
    }
}

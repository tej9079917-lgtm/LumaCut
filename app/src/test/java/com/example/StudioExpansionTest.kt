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
import com.example.history.DeleteOverlayCommand
import com.example.history.EditorDocumentState
import com.example.history.SplitOverlayCommand
import com.example.media.SubtitleAnimationEngine
import com.example.model.AudioSettings
import com.example.model.CaptionClip
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
import com.example.model.FilterPreset
import com.example.model.FxLayer
import com.example.model.FxType
import com.example.model.HslBandAdjustment
import com.example.model.KeyframeEasing
import com.example.model.OverlayBlendMode
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.PlaybackSyncAction
import com.example.model.PlaybackSyncPlanner
import com.example.model.SubtitleKeyframe
import com.example.model.SubtitleTransitionType
import com.example.model.TextMotionEvaluator
import com.example.model.TextMotionPreset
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

    @Test
    fun playbackSyncPlannerPreventsFreezeAndStartResetAcrossCuts() {
        // 1. Different URI always loads media at the target cut offset (never 0)
        assertEquals(
            PlaybackSyncAction.LOAD_MEDIA,
            PlaybackSyncPlanner.decideClipTransition(
                loadedUri = "content://video/a.mp4",
                targetUri = "content://video/b.mp4",
                loadedClipId = "clip_1",
                targetClipId = "clip_2",
                isPlaying = true,
                currentPlayerPosMs = 5_000L,
                targetSourcePosMs = 8_250L
            )
        )

        // 2. Continuous split cut on the SAME URI while playing: decoder is already at 5060ms for 5000ms cut -> KEEP_PLAYING
        assertEquals(
            PlaybackSyncAction.KEEP_PLAYING,
            PlaybackSyncPlanner.decideClipTransition(
                loadedUri = "content://video/a.mp4",
                targetUri = "content://video/a.mp4",
                loadedClipId = "clip_1a",
                targetClipId = "clip_1b",
                isPlaying = true,
                currentPlayerPosMs = 5_060L,
                targetSourcePosMs = 5_000L
            )
        )

        // 3. Same URI but after deleting a middle segment (non-contiguous jump > 280ms) -> SEEK_EXACT
        assertEquals(
            PlaybackSyncAction.SEEK_EXACT,
            PlaybackSyncPlanner.decideClipTransition(
                loadedUri = "content://video/a.mp4",
                targetUri = "content://video/a.mp4",
                loadedClipId = "clip_1a",
                targetClipId = "clip_1c",
                isPlaying = true,
                currentPlayerPosMs = 5_000L,
                targetSourcePosMs = 12_500L
            )
        )

        // 4. Same URI while paused -> SEEK_EXACT for frame-accurate scrub preview
        assertEquals(
            PlaybackSyncAction.SEEK_EXACT,
            PlaybackSyncPlanner.decideClipTransition(
                loadedUri = "content://video/a.mp4",
                targetUri = "content://video/a.mp4",
                loadedClipId = "clip_1a",
                targetClipId = "clip_1b",
                isPlaying = false,
                currentPlayerPosMs = 5_020L,
                targetSourcePosMs = 5_000L
            )
        )

        // 5. Drift guard NEVER seeks during buffering or inside 2000ms cooldown
        assertFalse(
            PlaybackSyncPlanner.shouldDriftCorrect(
                isPlaying = true,
                isBuffering = true,
                isPlayerReadyAndPlaying = true,
                currentPlayerPosMs = 3_000L,
                targetSourcePosMs = 5_000L,
                clipSpeed = 1f,
                elapsedSinceLastSeekMs = 5_000L
            )
        )
        assertFalse(
            PlaybackSyncPlanner.shouldDriftCorrect(
                isPlaying = true,
                isBuffering = false,
                isPlayerReadyAndPlaying = true,
                currentPlayerPosMs = 3_000L,
                targetSourcePosMs = 5_000L,
                clipSpeed = 1f,
                elapsedSinceLastSeekMs = 1_200L
            )
        )
        // Small jitter (< 1200ms) must NOT trigger decoder-flushing seeks
        assertFalse(
            PlaybackSyncPlanner.shouldDriftCorrect(
                isPlaying = true,
                isBuffering = false,
                isPlayerReadyAndPlaying = true,
                currentPlayerPosMs = 3_000L,
                targetSourcePosMs = 3_900L,
                clipSpeed = 1f,
                elapsedSinceLastSeekMs = 2_500L
            )
        )
        assertTrue(
            PlaybackSyncPlanner.shouldDriftCorrect(
                isPlaying = true,
                isBuffering = false,
                isPlayerReadyAndPlaying = true,
                currentPlayerPosMs = 3_000L,
                targetSourcePosMs = 4_500L,
                clipSpeed = 1f,
                elapsedSinceLastSeekMs = 2_500L
            )
        )
    }

    @Test
    fun proTitleOverlaySplitAndDeleteUndoCleanly() {
        val title = OverlayLayer(
            id = "title_1",
            type = OverlayType.TEXT,
            text = "BREAKING HEADLINE",
            subtitle = "Live Studio Report",
            isBold = true,
            isItalic = false,
            isUppercase = true,
            textAlignment = 1,
            letterSpacingSp = 1.5f,
            strokeWidthPx = 4f,
            textMotionPreset = TextMotionPreset.SLIDE_UP,
            exitMotionPreset = TextMotionPreset.FADE_IN,
            exitMotionDurationMs = 400L,
            startTimeMs = 1_000L,
            durationMs = 4_000L
        )
        val doc = EditorDocumentState(timeline = TimelineDocument(overlays = listOf(title)))

        // Split title at 3_000ms -> two segments preserving pro styling
        val left = title.copy(durationMs = 2_000L)
        val right = title.copy(id = "title_1_right", startTimeMs = 3_000L, durationMs = 2_000L)
        val splitCmd = SplitOverlayCommand(
            originalOverlay = title,
            leftOverlay = left,
            rightOverlay = right
        )
        val afterSplit = splitCmd.execute(doc)
        assertEquals(2, afterSplit.timeline.overlays.size)
        assertEquals(2_000L, afterSplit.timeline.overlays[0].durationMs)
        assertEquals(3_000L, afterSplit.timeline.overlays[1].startTimeMs)
        assertEquals("Live Studio Report", afterSplit.timeline.overlays[1].subtitle)
        assertEquals(TextMotionPreset.FADE_IN, afterSplit.timeline.overlays[1].exitMotionPreset)

        // Delete the second half and verify undo restores it cleanly
        val removed = afterSplit.timeline.overlays[1]
        val delCmd = DeleteOverlayCommand(removedIndex = 1, removedOverlay = removed)
        val afterDelete = delCmd.execute(afterSplit)
        assertEquals(1, afterDelete.timeline.overlays.size)
        val afterUndoDelete = delCmd.undo(afterDelete)
        assertEquals(2, afterUndoDelete.timeline.overlays.size)
        assertEquals(removed.id, afterUndoDelete.timeline.overlays[1].id)
    }

    @Test
    fun visualFxExportCoversAll12TypesAndInvertMask() {
        val codes = FxType.entries.map { com.example.media.VisualFxMath.fxTypeCode(it) }
        assertEquals(12, codes.size)
        assertEquals(12, codes.toSet().size)
        assertTrue(codes.all { it >= 1f })

        val rgb = com.example.media.VisualFxMath.unpackAccentRgb(0xFFF59E0B)
        assertTrue(rgb[0] > 0.9f)
        assertTrue(rgb[1] in 0.55f..0.68f)
        assertTrue(rgb[2] < 0.1f)

        val spot = FxLayer(
            type = FxType.GLOW_BLOOM,
            fullFrame = false,
            centerX = 0.5f,
            centerY = 0.5f,
            width = 0.30f,
            height = 0.30f,
            feather = 0.02f,
            opacity = 1f,
            invertMask = false
        )
        val inverted = spot.copy(invertMask = true)
        assertTrue(com.example.media.VisualFxMath.evaluateRegionWeight(spot, 0.5f, 0.5f) > 0.95f)
        assertTrue(com.example.media.VisualFxMath.evaluateRegionWeight(spot, 0.05f, 0.05f) < 0.05f)
        assertTrue(com.example.media.VisualFxMath.evaluateRegionWeight(inverted, 0.5f, 0.5f) < 0.05f)
        assertTrue(com.example.media.VisualFxMath.evaluateRegionWeight(inverted, 0.05f, 0.05f) > 0.95f)
    }

    @Test
    fun textMotionEvaluatorUnifiesEntranceAndExitForWysiwygExport() {
        val overlay = OverlayLayer(
            type = OverlayType.TEXT,
            text = "Hello World",
            isUppercase = true,
            startTimeMs = 1_000L,
            durationMs = 4_000L,
            textMotionPreset = TextMotionPreset.SLIDE_UP,
            textMotionDurationMs = 800L,
            exitMotionPreset = TextMotionPreset.POP_SPRING,
            exitMotionDurationMs = 600L
        )
        // Start of clip -> entrance offsetY positive, low alpha
        val startFrame = TextMotionEvaluator.evaluateAtTimelineMs(overlay, 1_050L)
        assertTrue(startFrame.offsetYFraction > 0.05f)
        assertTrue(startFrame.alpha < 0.5f)

        // Middle of clip -> fully settled
        val midFrame = TextMotionEvaluator.evaluateAtTimelineMs(overlay, 3_000L)
        assertEquals(1f, midFrame.alpha, 0.001f)
        assertEquals(1f, midFrame.scale, 0.001f)
        assertEquals(0f, midFrame.offsetYFraction, 0.001f)

        // Near end of clip -> exit scale shrinks and alpha fades out
        val exitFrame = TextMotionEvaluator.evaluateAtTimelineMs(overlay, 4_850L)
        assertTrue(exitFrame.alpha < 0.4f)
        assertTrue(exitFrame.scale < 0.85f)

        // Exit-only overlay (entrance NONE, exit SLIDE_LEFT) still animates out!
        val exitOnly = overlay.copy(
            textMotionPreset = TextMotionPreset.NONE,
            exitMotionPreset = TextMotionPreset.SLIDE_LEFT
        )
        val exitOnlyFrame = TextMotionEvaluator.evaluateAtTimelineMs(exitOnly, 4_850L)
        assertTrue(exitOnlyFrame.alpha < 0.4f)
        assertTrue(exitOnlyFrame.offsetXFraction < -0.05f)
    }
}

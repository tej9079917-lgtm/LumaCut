package com.example

import com.example.media.VisualFxMath
import com.example.media.VoiceDspMath
import com.example.model.CanvasGradientPreset
import com.example.model.CaptionAnimationPreset
import com.example.model.ColorMatrixEngine
import com.example.model.FilterPreset
import com.example.model.FxType
import com.example.model.LowerThirdTemplate
import com.example.model.OutroTemplatePreset
import com.example.model.TextMotionEvaluator
import com.example.model.TextMotionPreset
import com.example.model.TitleTemplateCategory
import com.example.model.VoiceEffectPreset
import com.lumacut.shared.SharedExportPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetCatalogExpansionTest {

    @Test
    fun expandedTitleAndOutroCatalogsAreCompleteAndUnique() {
        assertEquals(40, LowerThirdTemplate.entries.size)
        assertEquals(40, LowerThirdTemplate.entries.map { it.displayName }.toSet().size)
        assertEquals(8, LowerThirdTemplate.entries.count { it.category == TitleTemplateCategory.KINETIC })
        assertEquals(8, LowerThirdTemplate.entries.count { it.category == TitleTemplateCategory.MOTION_GFX })
        val nonAllCats = TitleTemplateCategory.entries.filter { it != TitleTemplateCategory.ALL }
        for (cat in nonAllCats) {
            assertTrue("Category $cat should have at least 2 titles", LowerThirdTemplate.entries.count { it.category == cat } >= 2)
        }
        LowerThirdTemplate.entries.forEach { tpl ->
            val ov = tpl.toOverlayLayer(startTimeMs = 1000L, zIndex = 1)
            assertTrue(ov.durationMs > 0L)
            assertTrue(ov.text.isNotBlank())
        }

        assertEquals(14, OutroTemplatePreset.entries.size)
        assertEquals(14, OutroTemplatePreset.entries.map { it.displayName }.toSet().size)
        OutroTemplatePreset.entries.forEach { outro ->
            val ov = outro.toOverlayLayer(startTimeMs = 2000L, zIndex = 2)
            assertTrue(ov.durationMs > 0L)
            assertTrue(ov.text.isNotBlank())
        }
    }

    @Test
    fun expandedMotionCaptionsAndBackdropsEvaluateCleanly() {
        assertEquals(30, TextMotionPreset.entries.size)
        val newKineticPresets = listOf(
            TextMotionPreset.RUBBER_BAND,
            TextMotionPreset.ROTATE_DROP,
            TextMotionPreset.SWING_HINGE,
            TextMotionPreset.ELASTIC_SLIDE_RIGHT,
            TextMotionPreset.ZOOM_OUT_SLAM,
            TextMotionPreset.SHUTTER_WIPE,
            TextMotionPreset.HEARTBEAT_POP,
            TextMotionPreset.TILT_STOMP,
            TextMotionPreset.RIPPLE_CASCADE,
            TextMotionPreset.FLASH_REVEAL,
            TextMotionPreset.CURTAIN_SPREAD,
            TextMotionPreset.SPIRAL_IN
        )
        TextMotionPreset.entries.forEach { preset ->
            val mid = TextMotionEvaluator.evaluate(preset, "LUMACUT", 0.5f)
            val end = TextMotionEvaluator.evaluate(preset, "LUMACUT", 1.0f)
            val exit = TextMotionEvaluator.evaluateExit(preset, "LUMACUT", 0.5f)
            assertTrue("alpha finite for $preset", mid.alpha.isFinite() && end.alpha.isFinite() && exit.alpha.isFinite())
            assertTrue("scale positive for $preset", mid.scale > 0f && end.scale > 0f)
            assertTrue("rotation finite for $preset", mid.rotationDegrees.isFinite() && exit.rotationDegrees.isFinite())
            assertTrue("letterSpacing finite for $preset", mid.letterSpacingSp.isFinite() && exit.letterSpacingSp.isFinite())
        }
        val staticFrame = TextMotionEvaluator.evaluate(TextMotionPreset.NONE, "LUMACUT", 0.25f)
        newKineticPresets.forEach { preset ->
            val f25 = TextMotionEvaluator.evaluate(preset, "LUMACUT", 0.25f)
            val f50 = TextMotionEvaluator.evaluate(preset, "LUMACUT", 0.50f)
            assertTrue(
                "Preset $preset should visibly animate away from static frame",
                f25 != staticFrame || f50 != TextMotionEvaluator.evaluate(TextMotionPreset.NONE, "LUMACUT", 0.50f)
            )
        }

        assertEquals(12, CaptionAnimationPreset.entries.size)
        assertEquals(12, CaptionAnimationPreset.entries.map { it.displayName }.toSet().size)

        assertEquals(16, CanvasGradientPreset.entries.size)
        assertEquals(16, CanvasGradientPreset.entries.map { it.displayName }.toSet().size)
    }

    @Test
    fun expandedFiltersEffectsVoiceAndExportsHaveRealParameters() {
        assertEquals(42, FilterPreset.entries.size)
        FilterPreset.entries.forEach { preset ->
            val mat = ColorMatrixEngine.presetMatrix(preset)
            assertEquals("4x5 matrix expected for $preset", 20, mat.size)
            assertTrue("All matrix entries finite for $preset", mat.all { it.isFinite() })
        }

        assertEquals(24, FxType.entries.size)
        val codes = FxType.entries.map { VisualFxMath.fxTypeCode(it) }.toSet()
        assertEquals("Every FxType must have a unique shader branch code", 24, codes.size)

        assertEquals(16, VoiceEffectPreset.entries.size)
        VoiceEffectPreset.entries.forEach { preset ->
            val sample = VoiceDspMath.applyVoicePresetSample(
                preset = preset,
                sample = 0.4f,
                sampleIndex = 240L,
                sampleRate = 48000,
                delaySample = 0.1f,
                hpState = 0.05f,
                lpState = 0.2f
            )
            assertTrue("Sample finite & bounded for $preset", sample.isFinite() && sample in -1.01f..1.01f)
        }

        assertEquals(16, SharedExportPresets.builtIn.size)
        assertEquals(16, SharedExportPresets.builtIn.map { it.id }.toSet().size)
    }
}

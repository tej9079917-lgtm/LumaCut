package com.example

import com.example.data.AddOnCategory
import com.example.data.AddOnPackCatalog
import com.example.history.AudioSettingsCommand
import com.example.history.EditHistoryManager
import com.example.history.EditorDocumentState
import com.example.history.TrimMainClipCommand
import com.example.media.AudioExtensionDspMath
import com.example.media.OfflineLanguageCatalog
import com.example.model.AudioExtensionPreset
import com.example.model.AudioSettings
import com.example.model.ColorMatrixEngine
import com.example.model.FeatureHelpTopic
import com.example.model.FilterPreset
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.TimelineDocument
import com.example.model.TransitionType
import com.example.model.TransitionVisualEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioV6ProFeaturesTest {

    @Test
    fun all54Transitions_evaluateCleanlyAcrossProgressRange() {
        assertTrue(
            "Expected at least 50 transition types, found ${TransitionType.entries.size}",
            TransitionType.entries.size >= 50
        )
        val checkpoints = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (type in TransitionType.entries) {
            for (p in checkpoints) {
                val state = TransitionVisualEvaluator.evaluate(type, p)
                assertFalse("NaN activeAlpha for $type@$p", state.activeAlpha.isNaN())
                assertFalse("NaN partnerAlpha for $type@$p", state.partnerAlpha.isNaN())
                assertFalse("NaN activeScaleX for $type@$p", state.activeScaleX.isNaN())
                assertFalse("NaN activeScaleY for $type@$p", state.activeScaleY.isNaN())
                assertFalse("NaN partnerScale for $type@$p", state.partnerScale.isNaN())
                assertFalse("NaN activeRotationDegrees for $type@$p", state.activeRotationDegrees.isNaN())
                assertTrue("activeAlpha out of range for $type@$p", state.activeAlpha in 0f..1f)
                assertTrue("partnerAlpha out of range for $type@$p", state.partnerAlpha in 0f..1f)
                assertTrue("wipeClipStartFrac out of range for $type@$p", state.wipeClipStartFrac in 0f..1f)
                assertTrue("wipeClipEndFrac out of range for $type@$p", state.wipeClipEndFrac in 0f..1f)
            }
        }
    }

    @Test
    fun offlineLanguageCatalog_containsAtLeast45UniqueLanguagesIncludingIndianAndGlobal() {
        val langs = OfflineLanguageCatalog.languages
        assertTrue("Expected >= 45 languages, got ${langs.size}", langs.size >= 45)
        val uniqueTags = langs.map { it.bcp47 }.toSet()
        assertEquals("All BCP-47 tags must be unique", langs.size, uniqueTags.size)

        val names = langs.map { it.displayName }.toSet()
        listOf("Telugu", "English", "Hindi", "Tamil", "Spanish", "French", "Japanese", "Korean", "Arabic", "German")
            .forEach { expected ->
                assertTrue("Missing expected language $expected", expected in names)
            }
    }

    @Test
    fun all24FilterPresets_produceValidColorMatrices() {
        assertTrue("Expected >= 20 filter presets", FilterPreset.entries.size >= 20)
        for (preset in FilterPreset.entries) {
            val matrix = ColorMatrixEngine.presetMatrix(preset)
            assertEquals("Expected 20-element color matrix for $preset", 20, matrix.size)
            matrix.forEach { value ->
                assertFalse("NaN in matrix for $preset", value.isNaN())
                assertFalse("Infinite value in matrix for $preset", value.isInfinite())
            }
        }
    }

    @Test
    fun audioExtensionDspMath_handlesAllPresetsAndControlsWithinUnitBounds() {
        assertTrue("Expected >= 15 audio extension presets", AudioExtensionPreset.entries.size >= 15)
        val testSamples = listOf(-0.95f, -0.4f, 0f, 0.35f, 0.9f)
        for (preset in AudioExtensionPreset.entries) {
            for (s in testSamples) {
                val out = AudioExtensionDspMath.applyExtensionPresetSample(
                    preset = preset,
                    sample = s,
                    intensity = 0.8f,
                    lowState = s * 0.4f,
                    highPassState = s * 0.6f,
                    delaySample = s * 0.3f
                )
                assertFalse("NaN output for $preset", out.isNaN())
                assertTrue("Out of bounds [$out] for $preset", out in -1f..1f)
            }
        }

        val comp = AudioExtensionDspMath.applyCompressor(0.8f, 0.75f)
        assertTrue(comp in -1f..1f)
        val bass = AudioExtensionDspMath.applyBassBoost(0.5f, 0.4f, 9f)
        assertTrue(bass in -1f..1f)
        val (l, r) = AudioExtensionDspMath.applyStereoWidth(0.6f, -0.4f, 1.6f)
        assertTrue(l in -1f..1f && r in -1f..1f)

        assertFalse(AudioSettings().hasActiveAudioExtension)
        assertTrue(AudioSettings(audioExtension = AudioExtensionPreset.VOCAL_COMPRESSOR).hasActiveAudioExtension)
        assertTrue(AudioSettings(bassBoostDb = 6f).hasActiveAudioExtension)
        assertTrue(AudioSettings(reverbMix = 0.35f).hasActiveAudioExtension)
        assertTrue(AudioSettings(stereoWidth = 1.4f).hasActiveAudioExtension)
    }

    @Test
    fun addOnPackCatalogAndFeatureHelpCatalog_areConsistentAndComplete() {
        assertEquals(12, AddOnPackCatalog.packs.size)
        val packIds = AddOnPackCatalog.packs.map { it.id }.toSet()
        assertEquals(12, packIds.size)

        // Every category has downloadable packs
        listOf(
            AddOnCategory.TEXT_STYLES,
            AddOnCategory.TRANSITIONS,
            AddOnCategory.FILTERS,
            AddOnCategory.AUDIO_EXTENSIONS
        ).forEach { cat ->
            assertTrue(
                "Category $cat must have at least 1 pack",
                AddOnPackCatalog.packs.any { it.category == cat }
            )
        }

        // All requiredPackId references resolve to real packs in AddOnPackCatalog
        TransitionType.entries.mapNotNull { it.requiredPackId }.forEach { reqId ->
            assertTrue("Transition requiredPackId $reqId missing in catalog", reqId in packIds)
        }
        FilterPreset.entries.mapNotNull { it.requiredPackId }.forEach { reqId ->
            assertTrue("Filter requiredPackId $reqId missing in catalog", reqId in packIds)
        }
        AudioExtensionPreset.entries.mapNotNull { it.requiredPackId }.forEach { reqId ->
            assertTrue("AudioExtension requiredPackId $reqId missing in catalog", reqId in packIds)
        }
        AddOnPackCatalog.allTextStyles.mapNotNull { it.packId }.forEach { reqId ->
            assertTrue("TextStyle packId $reqId missing in catalog", reqId in packIds)
        }

        // Feature help catalog covers all features with complete guidance
        assertTrue("Expected >= 20 help topics", FeatureHelpTopic.entries.size >= 20)
        for (topic in FeatureHelpTopic.entries) {
            assertTrue("Blank title for $topic", topic.title.isNotBlank())
            assertTrue("Blank purpose for $topic", topic.purpose.isNotBlank())
            assertTrue("Empty steps for $topic", topic.howToSteps.isNotEmpty())
            assertTrue("Blank proTip for $topic", topic.proTip.isNotBlank())
        }
    }

    @Test
    fun precisionTrimAndAudioExtensionHistory_coalescesAndBreaksCleanly() {
        val manager = EditHistoryManager(coalesceWindowMs = 1000L)
        val clip = MainClip(
            id = "v1",
            uri = "file:///tmp/v1.mp4",
            displayName = "Scene 1",
            mediaType = MainMediaType.VIDEO,
            sourceDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L
        )
        var state = EditorDocumentState(timeline = TimelineDocument(mainClips = listOf(clip)))

        // Drag trim across 3 rapid ticks -> coalesces into 1 step
        state = manager.execute(
            TrimMainClipCommand("v1", 0L, 10_000L, 200L, 10_000L, timestampMs = 100L),
            state
        )!!.newState
        state = manager.execute(
            TrimMainClipCommand("v1", 200L, 10_000L, 500L, 10_000L, timestampMs = 200L),
            state
        )!!.newState
        val r3 = manager.execute(
            TrimMainClipCommand("v1", 500L, 10_000L, 1_000L, 10_000L, timestampMs = 300L),
            state
        )!!
        state = r3.newState
        assertEquals(1, r3.summary.appliedCount)

        // Release handle calls breakCoalescing(), then second drag creates a separate undo step
        manager.breakCoalescing()
        val r4 = manager.execute(
            TrimMainClipCommand("v1", 1_000L, 10_000L, 1_000L, 8_000L, timestampMs = 400L),
            state
        )!!
        state = r4.newState
        assertEquals(2, r4.summary.appliedCount)
        assertEquals(7_000L, state.timeline.mainClips.first().durationMs)

        // Apply Audio Extension as another undoable edit
        val beforeAudio = state.timeline.mainClips.first().audio
        val afterAudio = beforeAudio.copy(
            audioExtension = AudioExtensionPreset.DIALOGUE_PRO,
            bassBoostDb = 4f
        )
        val r5 = manager.execute(
            AudioSettingsCommand(
                targetId = "v1",
                isAudioTrack = false,
                before = beforeAudio,
                after = afterAudio,
                label = "Audio Extension: Dialogue Pro"
            ),
            state
        )!!
        state = r5.newState
        assertEquals(3, r5.summary.appliedCount)
        assertEquals(AudioExtensionPreset.DIALOGUE_PRO, state.timeline.mainClips.first().audio.audioExtension)

        // Undo audio extension
        val undo1 = manager.undo(state)
        assertNotNull(undo1)
        state = undo1!!.newState
        assertEquals(AudioExtensionPreset.NONE, state.timeline.mainClips.first().audio.audioExtension)

        // Undo second trim (restores 1000..10000)
        state = manager.undo(state)!!.newState
        assertEquals(1_000L, state.timeline.mainClips.first().trimStartMs)
        assertEquals(10_000L, state.timeline.mainClips.first().trimEndMs)

        // Undo first trim (restores 0..10000)
        state = manager.undo(state)!!.newState
        assertEquals(0L, state.timeline.mainClips.first().trimStartMs)
        assertEquals(10_000L, state.timeline.mainClips.first().trimEndMs)

        // Redo restores step by step
        state = manager.redo(state)!!.newState
        assertEquals(1_000L, state.timeline.mainClips.first().trimStartMs)
    }
}

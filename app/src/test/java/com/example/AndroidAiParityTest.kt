package com.example

import com.example.ai.AiFeatureSlot
import com.example.ai.AiModelCatalog
import com.example.ai.AiProviderClient
import com.example.data.CleanResetManager
import com.example.model.KeyframeEasing
import com.example.model.KeyframeEvaluator
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.TransformKeyframe
import com.example.security.AiCaptionProvider
import com.example.security.AiCredentialState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidAiParityTest {

    @Test
    fun `auto migrates deprecated models to active 2026 defaults while preserving custom IDs`() {
        val gemOld = AiModelCatalog.migrateModelId(AiCaptionProvider.GEMINI_API_KEY, "models/gemini-2.5-flash")
        assertEquals("gemini-3.5-flash-lite", gemOld.resolvedModel)
        assertNotNull(gemOld.note)

        val gemPro = AiModelCatalog.migrateModelId(AiCaptionProvider.GEMINI_API_KEY, "gemini-2.5-pro")
        assertEquals("gemini-3.5-pro", gemPro.resolvedModel)

        val gemCustom = AiModelCatalog.migrateModelId(AiCaptionProvider.GEMINI_API_KEY, "models/gemini-3.5-flash")
        assertEquals("gemini-3.5-flash", gemCustom.resolvedModel)
        assertNull(gemCustom.note)

        val oaiChat = AiModelCatalog.migrateModelId(AiCaptionProvider.OPENAI_WHISPER, "gpt-4o-mini", isAudioSlot = false)
        assertEquals("gpt-5-mini", oaiChat.resolvedModel)

        val oaiStt = AiModelCatalog.migrateModelId(AiCaptionProvider.OPENAI_WHISPER, "whisper-1", isAudioSlot = true)
        assertEquals("gpt-transcribe", oaiStt.resolvedModel)

        val claudeOld = AiModelCatalog.migrateModelId(AiCaptionProvider.CLAUDE_API_KEY, "claude-3-5-sonnet-latest")
        assertEquals("claude-sonnet-5-5", claudeOld.resolvedModel)
    }

    @Test
    fun `extracts Gemini replacement model from HTTP 404 deprecation error`() {
        val err = "HTTP 404: This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.5-flash-lite for the latest features."
        assertEquals(
            "gemini-3.5-flash-lite",
            AiModelCatalog.extractGeminiReplacementModel(err, "gemini-2.5-flash")
        )
        assertNull(
            AiModelCatalog.extractGeminiReplacementModel("HTTP 404: not found", "gemini-3.5-flash-lite")
        )
    }

    @Test
    fun `per-feature routing honors overrides and protects audio captions from text-only providers`() {
        val state = AiCredentialState(
            activeProvider = AiCaptionProvider.CLAUDE_API_KEY,
            captionsProvider = null,
            assistantProvider = AiCaptionProvider.CLAUDE_API_KEY,
            translationProvider = AiCaptionProvider.DEEPSEEK_API_KEY,
            hasGeminiKey = true,
            hasClaudeKey = true,
            hasDeepSeekKey = true
        )
        // Captions cannot use Claude (text-only), so it auto-routes to connected audio-capable Personal Gemini
        assertEquals(AiCaptionProvider.GEMINI_API_KEY, state.effectiveProviderFor(AiFeatureSlot.CAPTIONS))
        assertEquals(AiCaptionProvider.CLAUDE_API_KEY, state.effectiveProviderFor(AiFeatureSlot.ASSISTANT))
        assertEquals(AiCaptionProvider.DEEPSEEK_API_KEY, state.effectiveProviderFor(AiFeatureSlot.TRANSLATION))
        assertTrue(state.activeBadgeFor(AiFeatureSlot.ASSISTANT).contains("claude-sonnet-5-5"))
        assertTrue(state.activeBadgeFor(AiFeatureSlot.TRANSLATION).contains("deepseek-chat"))
    }

    @Test
    fun `extracts clean JSON object from markdown fenced provider responses`() {
        val raw = "Here is your response:\n```json\n{\"hooks\":[\"Stop scrolling!\"]}\n```"
        assertEquals("{\"hooks\":[\"Stop scrolling!\"]}", AiProviderClient.extractJsonObject(raw))
        assertTrue(AiModelCatalog.presetsFor(AiCaptionProvider.GEMINI_API_KEY).contains("gemini-3.5-flash-lite"))
        assertTrue(AiModelCatalog.presetsFor(AiCaptionProvider.CLAUDE_API_KEY).contains("claude-sonnet-5-5"))
        assertTrue(AiModelCatalog.presetsFor(AiCaptionProvider.DEEPSEEK_API_KEY).contains("deepseek-reasoner"))
        assertTrue(AiModelCatalog.presetsFor(AiCaptionProvider.OPENAI_WHISPER, isAudioSlot = true).contains("gpt-transcribe"))
    }

    @Test
    fun `cubic bezier and bounce keyframe interpolation evaluate accurately`() {
        // Endpoints must always be 0 and 1
        assertEquals(0f, KeyframeEvaluator.solveCubicBezier(0f, 0.25f, 0.1f, 0.25f, 1.0f), 1e-4f)
        assertEquals(1f, KeyframeEvaluator.solveCubicBezier(1f, 0.25f, 0.1f, 0.25f, 1.0f), 1e-4f)

        // Ease-back overshoot handle (y1 = 1.45) produces > 1.0 overshoot mid-curve
        val overshoot = KeyframeEvaluator.applyEasing(
            t = 0.65f,
            easing = KeyframeEasing.BEZIER,
            bezierX1 = 0.34f,
            bezierY1 = 1.45f,
            bezierX2 = 0.64f,
            bezierY2 = 1.0f
        )
        assertTrue("Expected Bezier ease-back overshoot > 1.0, got $overshoot", overshoot > 1.0f)

        // Clip evaluation honors custom Bezier handles stored on keyframe
        val clip = MainClip(
            uri = "file:///tmp/test.mp4",
            displayName = "Test",
            mediaType = MainMediaType.VIDEO,
            sourceDurationMs = 4000L,
            keyframes = listOf(
                TransformKeyframe(timeOffsetMs = 0L, scale = 1.0f, easing = KeyframeEasing.LINEAR),
                TransformKeyframe(
                    timeOffsetMs = 2000L,
                    scale = 2.0f,
                    easing = KeyframeEasing.BEZIER,
                    bezierX1 = 0.16f,
                    bezierY1 = 1.0f,
                    bezierX2 = 0.30f,
                    bezierY2 = 1.0f
                )
            )
        )
        val mid = KeyframeEvaluator.evaluate(clip, 500L)
        assertTrue("Expected snappy fast-out scale > 1.5 at 25% time, got ${mid.scale}", mid.scale > 1.5f)

        // Bounce endpoints
        assertEquals(0f, KeyframeEvaluator.applyEasing(0f, KeyframeEasing.BOUNCE), 1e-4f)
        assertEquals(1f, KeyframeEvaluator.applyEasing(1f, KeyframeEasing.BOUNCE), 1e-4f)
    }

    @Test
    fun `formats storage byte sizes cleanly for Clean Reset card`() {
        assertEquals("512 B", CleanResetManager.formatBytes(512L))
        assertEquals("2.0 KB", CleanResetManager.formatBytes(2048L))
        assertEquals("1.5 MB", CleanResetManager.formatBytes((1.5 * 1024 * 1024).toLong()))
    }
}

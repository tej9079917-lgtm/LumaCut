package com.lumacut.shared

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SharedAiModelsTest {

    @Test
    fun buildAudioCaptionPrompt_coversAllThreeMultilingualModes() {
        val nativePrompt = SharedAiPromptAndCodec.buildAudioCaptionPrompt(
            sourceLanguageHint = "Telugu",
            outputMode = SharedCaptionOutputMode.NATIVE_SCRIPT,
            durationMs = 15_000L
        )
        assertTrue(nativePrompt.contains("Telugu"))
        assertTrue(nativePrompt.contains("NATIVE script"))

        val romanizedPrompt = SharedAiPromptAndCodec.buildAudioCaptionPrompt(
            sourceLanguageHint = "Hindi",
            outputMode = SharedCaptionOutputMode.ROMANIZED_ENGLISH,
            durationMs = 12_000L
        )
        assertTrue(romanizedPrompt.contains("Hindi"))
        assertTrue(romanizedPrompt.contains("ENGLISH / LATIN LETTERS"))
        assertTrue(romanizedPrompt.contains("Do NOT translate"))

        val translatePrompt = SharedAiPromptAndCodec.buildAudioCaptionPrompt(
            sourceLanguageHint = "Auto-Detect",
            outputMode = SharedCaptionOutputMode.TRANSLATE_ENGLISH,
            durationMs = 10_000L
        )
        assertTrue(translatePrompt.contains("Automatically detect"))
        assertTrue(translatePrompt.contains("TRANSLATE"))
        assertTrue(translatePrompt.contains("ENGLISH captions"))
    }

    @Test
    fun parseCaptionSegmentsJson_handlesMarkdownFencesAndClampsTimestamps() {
        val raw = """
            ```json
            {
              "segments": [
                {"startMs": 0, "endMs": 1800, "text": "Nenu video edit chestunnanu"},
                {"startMs": 1900, "endMs": 5500, "text": "Idi chala smooth ga undi"}
              ]
            }
            ```
        """.trimIndent()

        val parsed = SharedAiPromptAndCodec.parseCaptionSegmentsJson(raw, maxDurationMs = 4000L)
        assertEquals(2, parsed.size)
        assertEquals("Nenu video edit chestunnanu", parsed[0].text)
        assertEquals(0L, parsed[0].startMs)
        assertEquals(1800L, parsed[0].endMs)
        assertEquals("Idi chala smooth ga undi", parsed[1].text)
        assertEquals(4000L, parsed[1].endMs)
    }

    @Test
    fun parseStringArrayJson_extractsRomanizedLinesCleanly() {
        val raw = """```json
        ["Main aaj video edit kar raha hoon", "Yeh bahut fast chal raha hai"]
        ```"""
        val lines = SharedAiPromptAndCodec.parseStringArrayJson(raw)
        assertEquals(2, lines.size)
        assertEquals("Main aaj video edit kar raha hoon", lines[0])
        assertEquals("Yeh bahut fast chal raha hai", lines[1])
    }

    @Test
    fun wrapPcm16AsWav_producesValidRiffWaveHeader() {
        val pcm = ByteArray(4800) { (it % 127).toByte() }
        val wav = SharedAiPromptAndCodec.wrapPcm16AsWav(pcm, sampleRate = 24_000, channels = 1)

        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("fmt ", String(wav, 12, 4))
        assertEquals("data", String(wav, 36, 4))

        val sampleRateRead = ByteBuffer.wrap(wav, 24, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val dataSizeRead = ByteBuffer.wrap(wav, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int
        assertEquals(24_000, sampleRateRead)
        assertEquals(pcm.size, dataSizeRead)
    }

    @Test
    fun languagesCatalog_includesIndicAndGlobalLanguages() {
        assertEquals("hi", SharedAiLanguages.isoForDisplayName("Hindi"))
        assertEquals("te", SharedAiLanguages.isoForDisplayName("Telugu"))
        assertEquals("ta", SharedAiLanguages.isoForDisplayName("Tamil"))
        assertEquals("en", SharedAiLanguages.isoForDisplayName("English"))
        assertEquals(null, SharedAiLanguages.isoForDisplayName("Auto-Detect"))
        assertNotNull(SharedAiLanguages.all.firstOrNull { it.displayName == "Telugu" })
    }
}

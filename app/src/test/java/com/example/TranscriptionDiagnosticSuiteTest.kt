package com.example

import com.example.ai.CaptionSegmentNormalizer
import com.example.ai.RawCaptionSegment
import com.example.ai.TranscriptionPayloadParsers
import com.example.ai.diagnostics.DiagnosticStatus
import com.example.ai.diagnostics.ExpectedScript
import com.example.ai.diagnostics.LiveTranscriptionProbeRunner
import com.example.ai.diagnostics.TranscriptionAccuracyEvaluator
import com.example.ai.diagnostics.TranscriptionDiagnosticSuite
import com.example.ai.diagnostics.TranscriptionSyncEvaluator
import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-JVM diagnostic test suite validating Gemini & Whisper subtitle transcription accuracy
 * (WER, CER, English & Indic script Unicode integrity) and timeline synchronization invariants.
 */
class TranscriptionDiagnosticSuiteTest {

    @Test
    fun `computes exact WER and CER for English transcripts ignoring punctuation and case`() {
        val ref = "Welcome to LumaCut studio today we edit smoothly"
        val exactHyp = "Welcome to LumaCut Studio, today we edit smoothly!"
        assertEquals(0.0, TranscriptionAccuracyEvaluator.computeWer(ref, exactHyp), 1e-6)
        assertEquals(0.0, TranscriptionAccuracyEvaluator.computeCer(ref, exactHyp), 1e-6)

        // 1 substitution out of 8 words -> WER = 0.125
        val oneSubHyp = "Welcome to LumaCut editor today we edit smoothly"
        assertEquals(0.125, TranscriptionAccuracyEvaluator.computeWer(ref, oneSubHyp), 1e-6)
        assertTrue(TranscriptionAccuracyEvaluator.computeCer(ref, oneSubHyp) in 0.05..0.25)
    }

    @Test
    fun `preserves Indic Unicode combining marks across Telugu Hindi Tamil Kannada and Malayalam`() {
        val samples = listOf(
            ExpectedScript.TELUGU to "నమస్కారం ఈరోజు మనం కొత్త సినిమా ఎడిట్ చేద్దాం",
            ExpectedScript.DEVANAGARI to "नमस्ते दोस्तों आज हम वीडियो एडिटिंग सीखेंगे",
            ExpectedScript.TAMIL to "வணக்கம் இன்று நாம் புதிய வீடியோ திருத்தம் செய்வோம்",
            ExpectedScript.KANNADA to "ನಮಸ್ಕಾರ ಇಂದು ನಾವು ಹೊಸ ವಿಡಿಯೋ ಎಡಿಟ್ ಮಾಡೋಣ",
            ExpectedScript.MALAYALAM to "നമസ്കാരം ഇന്ന് നമ്മൾ പുതിയ വീഡിയോ എഡിറ്റ് ചെയ്യാം"
        )

        samples.forEach { (script, text) ->
            val metrics = TranscriptionAccuracyEvaluator.evaluateAccuracy(
                reference = text,
                hypothesis = text,
                expectedScript = script
            )
            assertEquals("Expected 0% WER for ${script.displayName}", 0.0, metrics.wordErrorRate, 1e-6)
            assertEquals("Expected 0% CER for ${script.displayName}", 0.0, metrics.characterErrorRate, 1e-6)
            assertTrue("Expected script integrity pass for ${script.displayName}", metrics.scriptIntegrityPassed)
            assertFalse("Unexpected replacement glyphs for ${script.displayName}", metrics.hasReplacementGlyphs)
            assertTrue("Expected non-zero tokenized words for ${script.displayName}", metrics.referenceWordCount >= 4)
        }
    }

    @Test
    fun `flags ASCII fallback or corrupted tofu glyphs when Indic script is expected`() {
        val teluguRef = "నమస్కారం తెలుగు సినిమా"

        val asciiFallback = TranscriptionAccuracyEvaluator.evaluateAccuracy(
            reference = teluguRef,
            hypothesis = "Namaskaram Telugu cinema",
            expectedScript = ExpectedScript.TELUGU
        )
        assertFalse("ASCII fallback must fail Telugu script integrity check", asciiFallback.scriptIntegrityPassed)
        assertTrue(asciiFallback.scriptRatio < 0.1)

        val corruptedGlyphs = TranscriptionAccuracyEvaluator.evaluateAccuracy(
            reference = teluguRef,
            hypothesis = "నమస్కారం \uFFFD\uFFFD సినిమా",
            expectedScript = ExpectedScript.TELUGU
        )
        assertTrue(corruptedGlyphs.hasReplacementGlyphs)
        assertFalse("Replacement glyph U+FFFD must fail integrity check", corruptedGlyphs.scriptIntegrityPassed)
    }

    @Test
    fun `validates mixed Indic and English code-switching accurately`() {
        val ref = "வணக்கம் friends இன்று நாம் LumaCut timeline sync பார்ப்போம்"
        val metrics = TranscriptionAccuracyEvaluator.evaluateAccuracy(
            reference = ref,
            hypothesis = ref,
            expectedScript = ExpectedScript.MIXED_INDIC_LATIN
        )
        assertEquals(0.0, metrics.wordErrorRate, 1e-6)
        assertTrue(metrics.scriptIntegrityPassed)
    }

    @Test
    fun `parses Gemini structured JSON markdown fences and millisecond timestamps accurately`() {
        val fencedPayload = """
            Sure, here is your transcription:
            ```json
            {
              "detectedLanguage": "Telugu",
              "segments": [
                {"startMs": 100, "endMs": 2200, "text": "నమస్కారం తెలుగు"},
                {"start_ms": 2300, "end_ms": 4500, "text": "సినిమా ఎడిట్ చేద్దాం"}
              ]
            }
            ```
        """.trimIndent()

        val parsed = TranscriptionPayloadParsers.parseGeminiSegmentsJson(fencedPayload)
        assertTrue(parsed.hadMarkdownFences)
        assertEquals("Telugu", parsed.detectedLanguage)
        assertEquals(2, parsed.segments.size)
        assertEquals(100L, parsed.segments[0].startMs)
        assertEquals(2200L, parsed.segments[0].endMs)
        assertEquals("నమస్కారం తెలుగు", parsed.segments[0].text)
        assertEquals(2300L, parsed.segments[1].startMs)
        assertEquals(4500L, parsed.segments[1].endMs)
    }

    @Test
    fun `parses Whisper verbose_json floating seconds unicode escapes and flat json fallback`() {
        val verbosePayload = """
            {
              "language": "telugu",
              "duration": 4.5,
              "segments": [
                {"start": 0.25, "end": 2.15, "text": "\u0C24\u0C46\u0C32\u0C41\u0C17\u0C41"},
                {"start": 2.30, "end": 4.40, "text": "\u0C38\u0C2C\u0C4D\u0C1F\u0C48\u0C1F\u0C3F\u0C32\u0C4D"}
              ]
            }
        """.trimIndent()
        val parsedVerbose = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(verbosePayload, clipDurationMs = 4_500L)
        assertTrue(parsedVerbose.usedVerboseSegments)
        assertEquals(4_500L, parsedVerbose.reportedDurationMs)
        assertEquals(2, parsedVerbose.segments.size)
        assertEquals(250L, parsedVerbose.segments[0].startMs)
        assertEquals(2150L, parsedVerbose.segments[0].endMs)
        assertEquals("తెలుగు", parsedVerbose.segments[0].text)

        val flatPayload = """{"text": "One two three four five six seven eight nine ten eleven twelve"}"""
        val parsedFlat = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(flatPayload, clipDurationMs = 6_000L)
        assertFalse(parsedFlat.usedVerboseSegments)
        assertEquals(2, parsedFlat.segments.size)
        assertEquals(0L, parsedFlat.segments[0].startMs)
        assertEquals(3000L, parsedFlat.segments[0].endMs)
        assertEquals(3000L, parsedFlat.segments[1].startMs)
        assertEquals(6000L, parsedFlat.segments[1].endMs)
    }

    @Test
    fun `sync evaluator detects overlapping out-of-order and drifted cues while passing normalized output`() {
        val brokenClips = listOf(
            CaptionClip(text = "Second", startTimeMs = 2_000L, endTimeMs = 4_000L, animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT),
            CaptionClip(text = "First overlapping", startTimeMs = 1_500L, endTimeMs = 2_600L, animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT)
        )
        val brokenSync = TranscriptionSyncEvaluator.evaluateSync(
            captions = brokenClips,
            expectedAnchors = listOf(RawCaptionSegment(0L, 1_500L, "First overlapping")),
            timelineOffsetMs = 0L,
            clipDurationMs = 5_000L,
            maxAllowedDriftMs = 200L
        )
        assertFalse("Broken overlapping/unsorted captions must fail sync validation", brokenSync.passed)
        assertTrue(brokenSync.overlapCount > 0)
        assertTrue(brokenSync.outOfOrderCount > 0)
        assertTrue(brokenSync.maxDriftMs > 200L)

        // Running through CaptionSegmentNormalizer fixes ordering, overlaps, and bounds cleanly
        val repaired = CaptionSegmentNormalizer.normalize(
            rawSegments = listOf(
                RawCaptionSegment(2_200L, 4_500L, "Second cue"),
                RawCaptionSegment(100L, 2_500L, "First cue overlaps slightly")
            ),
            timelineOffsetMs = 8_000L,
            clipDurationMs = 5_000L
        )
        val repairedSync = TranscriptionSyncEvaluator.evaluateSync(
            captions = repaired,
            expectedAnchors = listOf(
                RawCaptionSegment(100L, 2_180L, "First cue overlaps slightly"),
                RawCaptionSegment(2_200L, 4_500L, "Second cue")
            ),
            timelineOffsetMs = 8_000L,
            clipDurationMs = 5_000L,
            maxAllowedDriftMs = 200L
        )
        assertTrue("Repaired cues must pass all sync invariants: ${repairedSync.syncDiagnosticNote}", repairedSync.passed)
        assertEquals(0, repairedSync.overlapCount)
        assertEquals(0, repairedSync.outOfOrderCount)
        assertEquals(0L, repairedSync.srtRoundTripDriftMs)
    }

    @Test
    fun `estimates WAV probe duration accurately from RIFF PCM header`() {
        // Construct minimal 44-byte RIFF/WAVE header: 16kHz, 16-bit mono => byteRate = 32,000 B/s
        // 3.5 seconds of PCM = 112,000 bytes
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + 112_000)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM fmt chunk size
        header.putShort(1) // PCM format
        header.putShort(1) // mono
        header.putInt(16_000) // sample rate
        header.putInt(32_000) // byte rate
        header.putShort(2) // block align
        header.putShort(16) // bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(112_000)

        assertEquals(3_500L, LiveTranscriptionProbeRunner.estimateWavDurationMs(header.array()))
    }

    @Test
    fun `full offline Gemini and Whisper diagnostic benchmark suite passes all English Indic and sync checks`() {
        val report = TranscriptionDiagnosticSuite.runOfflineBenchmarks()

        assertEquals(10, report.cases.size)
        assertEquals(
            "Expected all offline diagnostic checks to PASS:\n${report.formatPlainTextReport()}",
            DiagnosticStatus.PASS,
            report.overallStatus
        )
        assertEquals(0, report.failCount)
        assertEquals(0, report.warnCount)
        assertTrue("Gemini scorecard should have >= 4 cases", report.geminiSummary.totalCases >= 4)
        assertTrue("Whisper scorecard should have >= 4 cases", report.whisperSummary.totalCases >= 4)
        assertEquals(0, report.geminiSummary.failedCases)
        assertEquals(0, report.whisperSummary.failedCases)
        assertTrue("Gemini avg WER should be <= 5%", report.geminiSummary.averageWer <= 0.05)
        assertTrue("Whisper avg WER should be <= 5%", report.whisperSummary.averageWer <= 0.05)

        val plainReport = report.formatPlainTextReport()
        assertTrue(plainReport.contains("Gemini Summary:"))
        assertTrue(plainReport.contains("Whisper Summary:"))
        assertTrue(plainReport.contains("Telugu"))
        assertTrue(plainReport.contains("Hindi"))
    }
}

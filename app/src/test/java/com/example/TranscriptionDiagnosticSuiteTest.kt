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
import com.example.history.ApplyCaptionSizeToAllCommand
import com.example.history.ClearAllCaptionsCommand
import com.example.history.EditorDocumentState
import com.example.model.CAPTION_FONT_SIZE_DEFAULT_SP
import com.example.model.CAPTION_FONT_SIZE_MAX_SP
import com.example.model.CAPTION_FONT_SIZE_MIN_SP
import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import com.example.model.TimelineDocument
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

    @Test
    fun `parses Gemini top-level JSON arrays and salvages truncated partial responses`() {
        val topLevelArray = """
            [
              {"startMs": 150, "endMs": 1900, "text": "First spoken line"},
              {"startMs": 2050, "endMs": 4100, "text": "Second spoken line"}
            ]
        """.trimIndent()
        val parsedArray = TranscriptionPayloadParsers.parseGeminiSegmentsJson(topLevelArray)
        assertEquals(2, parsedArray.segments.size)
        assertEquals(150L, parsedArray.segments[0].startMs)
        assertEquals("First spoken line", parsedArray.segments[0].text)
        assertEquals(4100L, parsedArray.segments[1].endMs)

        // Simulate a long clip response cut off mid-JSON due to output token budget
        val truncatedJson = """
            {"detectedLanguage":"English","segments":[
              {"startMs": 0, "endMs": 2400, "text": "Opening line from chunk one"},
              {"startMs": 2500, "endMs": 5100, "text": "Second intact line"},
              {"startMs": 5200, "endMs": 7800, "text": "Cut off mid-sent
        """.trimIndent()
        val salvaged = TranscriptionPayloadParsers.parseGeminiSegmentsJson(truncatedJson)
        assertEquals(2, salvaged.segments.size)
        assertEquals("Opening line from chunk one", salvaged.segments[0].text)
        assertEquals("Second intact line", salvaged.segments[1].text)
        assertEquals(5100L, salvaged.segments[1].endMs)
    }

    @Test
    fun `stitches multi-chunk transcription offsets cleanly across a 3-minute timeline`() {
        val timelineClipStartMs = 4_000L
        val chunk1OffsetMs = 0L
        val chunk2OffsetMs = 75_000L

        val chunk1 = CaptionSegmentNormalizer.normalize(
            rawSegments = listOf(
                RawCaptionSegment(500L, 3_000L, "Chunk one opener"),
                RawCaptionSegment(70_000L, 74_500L, "Chunk one closer")
            ),
            timelineOffsetMs = timelineClipStartMs + chunk1OffsetMs,
            clipDurationMs = 75_000L
        )
        val chunk2 = CaptionSegmentNormalizer.normalize(
            rawSegments = listOf(
                RawCaptionSegment(400L, 3_200L, "Chunk two opener"),
                RawCaptionSegment(60_000L, 64_000L, "Chunk two closer")
            ),
            timelineOffsetMs = timelineClipStartMs + chunk2OffsetMs,
            clipDurationMs = 75_000L
        )

        val stitched = (chunk1 + chunk2).sortedBy { it.startTimeMs }
        assertEquals(4, stitched.size)
        assertEquals(4_500L, stitched[0].startTimeMs)
        assertEquals(78_500L, stitched[1].endTimeMs)
        assertEquals(79_400L, stitched[2].startTimeMs)
        assertEquals(143_000L, stitched[3].endTimeMs)

        val sync = TranscriptionSyncEvaluator.evaluateSync(
            captions = stitched,
            expectedAnchors = listOf(
                RawCaptionSegment(500L, 3_000L, "Chunk one opener"),
                RawCaptionSegment(70_000L, 74_500L, "Chunk one closer"),
                RawCaptionSegment(75_400L, 78_200L, "Chunk two opener"),
                RawCaptionSegment(135_000L, 139_000L, "Chunk two closer")
            ),
            timelineOffsetMs = timelineClipStartMs,
            clipDurationMs = 150_000L,
            maxAllowedDriftMs = 150L
        )
        assertTrue("Stitched multi-chunk captions must pass sync checks: ${sync.syncDiagnosticNote}", sync.passed)
        assertEquals(0, sync.overlapCount)
        assertEquals(0, sync.outOfOrderCount)
    }

    @Test
    fun `ClearAllCaptionsCommand deletes all captions atomically and restores exact state on Undo`() {
        val originalCaptions = listOf(
            CaptionClip(id = "cap_1", text = "First subtitle", startTimeMs = 0L, endTimeMs = 2_000L),
            CaptionClip(id = "cap_2", text = "Second subtitle", startTimeMs = 2_200L, endTimeMs = 4_500L),
            CaptionClip(id = "cap_3", text = "Third subtitle", startTimeMs = 4_700L, endTimeMs = 7_000L)
        )
        val initial = EditorDocumentState(timeline = TimelineDocument(captions = originalCaptions))
        val command = ClearAllCaptionsCommand(originalCaptions)

        val afterClear = command.execute(initial)
        assertTrue("All captions should be deleted in one click", afterClear.timeline.captions.isEmpty())

        val afterUndo = command.undo(afterClear)
        assertEquals(3, afterUndo.timeline.captions.size)
        assertEquals(originalCaptions, afterUndo.timeline.captions)
    }

    @Test
    fun `CaptionClip uses Compact Cinema Small default and ApplyCaptionSizeToAllCommand supports 6 to 120 with Undo`() {
        assertEquals(6f, CAPTION_FONT_SIZE_MIN_SP, 0.001f)
        assertEquals(120f, CAPTION_FONT_SIZE_MAX_SP, 0.001f)
        assertEquals(14f, CAPTION_FONT_SIZE_DEFAULT_SP, 0.001f)

        val defaultCap = CaptionClip(id = "c1", text = "Cinema small", startTimeMs = 0L, endTimeMs = 2_000L)
        assertEquals(14f, defaultCap.fontSizeSp, 0.001f)

        val captions = listOf(
            defaultCap,
            CaptionClip(id = "c2", text = "Medium cue", startTimeMs = 2_100L, endTimeMs = 4_000L, fontSizeSp = 28f),
            CaptionClip(id = "c3", text = "Large cue", startTimeMs = 4_100L, endTimeMs = 6_000L, fontSizeSp = 64f)
        )
        val initial = EditorDocumentState(timeline = TimelineDocument(captions = captions))
        val prevMap = captions.associate { it.id to it.fontSizeSp }

        // Test tiny size (8sp) across all cues + atomic Undo
        val shrinkCmd = ApplyCaptionSizeToAllCommand(newFontSizeSp = 8f, previousSizesById = prevMap)
        val afterShrink = shrinkCmd.execute(initial)
        assertTrue(afterShrink.timeline.captions.all { it.fontSizeSp == 8f })

        val afterUndo = shrinkCmd.undo(afterShrink)
        assertEquals(listOf(14f, 28f, 64f), afterUndo.timeline.captions.map { it.fontSizeSp })

        // Test clamping at lower (2 -> 6) and upper (180 -> 120) extremes
        val clampMin = ApplyCaptionSizeToAllCommand(newFontSizeSp = 2f, previousSizesById = prevMap).execute(initial)
        assertTrue(clampMin.timeline.captions.all { it.fontSizeSp == 6f })

        val clampMax = ApplyCaptionSizeToAllCommand(newFontSizeSp = 180f, previousSizesById = prevMap).execute(initial)
        assertTrue(clampMax.timeline.captions.all { it.fontSizeSp == 120f })
    }
}

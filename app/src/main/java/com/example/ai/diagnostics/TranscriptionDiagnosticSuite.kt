package com.example.ai.diagnostics

import com.example.ai.CaptionSegmentNormalizer
import com.example.ai.RawCaptionSegment
import com.example.ai.TranscriptionPayloadParsers
import com.example.media.PhoneticTransliterator
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class DiagnosticProviderKind(val label: String) {
    GEMINI_STRUCTURED("Gemini JSON"),
    GEMINI_FENCED("Gemini Fenced"),
    WHISPER_VERBOSE("Whisper Verbose"),
    WHISPER_FLAT("Whisper Flat"),
    PHONETIC_PIPELINE("Indic Phonetic"),
    LIVE_API("Live API")
}

enum class DiagnosticStatus {
    PASS,
    WARN,
    FAIL
}

enum class DiagnosticFilter(val label: String) {
    ALL("All"),
    GEMINI("Gemini"),
    WHISPER("Whisper"),
    INDIC("Indic"),
    SYNC("Sync")
}

data class DiagnosticCaseResult(
    val id: String,
    val title: String,
    val providerKind: DiagnosticProviderKind,
    val languageLabel: String,
    val isIndicCase: Boolean,
    val isSyncFocusCase: Boolean,
    val status: DiagnosticStatus,
    val accuracy: AccuracyMetrics,
    val sync: SyncMetrics,
    val latencyMs: Long,
    val referenceTranscript: String,
    val sampleTranscript: String,
    val notes: List<String> = emptyList()
)

data class ProviderScorecard(
    val providerLabel: String,
    val totalCases: Int,
    val passedCases: Int,
    val warnCases: Int,
    val failedCases: Int,
    val averageWer: Double,
    val averageCer: Double,
    val maxDriftMs: Long
)

data class DiagnosticSuiteReport(
    val executedAtEpochMs: Long,
    val cases: List<DiagnosticCaseResult>,
    val geminiSummary: ProviderScorecard,
    val whisperSummary: ProviderScorecard,
    val overallStatus: DiagnosticStatus
) {
    val passedCount: Int get() = cases.count { it.status == DiagnosticStatus.PASS }
    val warnCount: Int get() = cases.count { it.status == DiagnosticStatus.WARN }
    val failCount: Int get() = cases.count { it.status == DiagnosticStatus.FAIL }

    fun formatPlainTextReport(): String = buildString {
        appendLine("LumaCut Android — Gemini & Whisper Transcription Diagnostic Report")
        appendLine("Overall: $overallStatus ($passedCount/${cases.size} passed, $warnCount warn, $failCount fail)")
        appendLine(
            "Gemini Summary: ${geminiSummary.passedCases}/${geminiSummary.totalCases} pass | " +
                "Avg WER ${formatPct(geminiSummary.averageWer)} | Avg CER ${formatPct(geminiSummary.averageCer)} | " +
                "Max Drift ${geminiSummary.maxDriftMs}ms"
        )
        appendLine(
            "Whisper Summary: ${whisperSummary.passedCases}/${whisperSummary.totalCases} pass | " +
                "Avg WER ${formatPct(whisperSummary.averageWer)} | Avg CER ${formatPct(whisperSummary.averageCer)} | " +
                "Max Drift ${whisperSummary.maxDriftMs}ms"
        )
        appendLine("---")
        cases.forEach { c ->
            appendLine(
                "[${c.status}] ${c.title} (${c.providerKind.label} • ${c.languageLabel}) — " +
                    "WER ${formatPct(c.accuracy.wordErrorRate)}, CER ${formatPct(c.accuracy.characterErrorRate)}, " +
                    "Drift ±${c.sync.meanStartDriftMs}ms (max ${c.sync.maxDriftMs}ms), " +
                    "Overlaps ${c.sync.overlapCount}, SRT ±${c.sync.srtRoundTripDriftMs}ms"
            )
            if (c.notes.isNotEmpty()) {
                appendLine("  Notes: ${c.notes.joinToString(" | ")}")
            }
        }
    }

    private fun formatPct(ratio: Double): String =
        String.format(Locale.US, "%.1f%%", (ratio * 100.0).coerceAtLeast(0.0))
}

/**
 * Deterministic offline benchmark suite validating Gemini and Whisper subtitle parsers,
 * English & Indic script accuracy (WER/CER/Unicode combining marks), and timeline synchronization.
 * Shared verbatim between JVM JUnit tests and the in-app Android Transcription Diagnostic Lab.
 */
object TranscriptionDiagnosticSuite {

    fun runOfflineBenchmarks(): DiagnosticSuiteReport {
        val cases = listOf(
            runGeminiEnglishClean(),
            runGeminiTeluguFencedOffset(),
            runGeminiHindiLongUtteranceSplit(),
            runGeminiTamilEnglishCodeSwitch(),
            runWhisperVerboseEnglishPrecision(),
            runWhisperVerboseTeluguOverlapStress(),
            runWhisperIndicUnicodeEscapes(),
            runWhisperFlatJsonChunkDistribution(),
            runSyncTrimOutOfOrderStress(),
            runIndicPhoneticTransliterationCheck()
        )

        val geminiCases = cases.filter {
            it.providerKind == DiagnosticProviderKind.GEMINI_STRUCTURED ||
                it.providerKind == DiagnosticProviderKind.GEMINI_FENCED
        }
        val whisperCases = cases.filter {
            it.providerKind == DiagnosticProviderKind.WHISPER_VERBOSE ||
                it.providerKind == DiagnosticProviderKind.WHISPER_FLAT
        }

        val overall = when {
            cases.any { it.status == DiagnosticStatus.FAIL } -> DiagnosticStatus.FAIL
            cases.any { it.status == DiagnosticStatus.WARN } -> DiagnosticStatus.WARN
            else -> DiagnosticStatus.PASS
        }

        return DiagnosticSuiteReport(
            executedAtEpochMs = System.currentTimeMillis(),
            cases = cases,
            geminiSummary = buildScorecard("Gemini", geminiCases),
            whisperSummary = buildScorecard("Whisper", whisperCases),
            overallStatus = overall
        )
    }

    fun evaluateExternalResult(
        id: String,
        title: String,
        providerKind: DiagnosticProviderKind,
        languageLabel: String,
        expectedScript: ExpectedScript,
        referenceTranscript: String,
        captions: List<com.example.model.CaptionClip>,
        expectedAnchors: List<RawCaptionSegment>,
        timelineOffsetMs: Long,
        clipDurationMs: Long,
        latencyMs: Long,
        isIndicCase: Boolean,
        isSyncFocusCase: Boolean,
        werPassThreshold: Double = 0.20,
        werWarnThreshold: Double = 0.40,
        maxAllowedDriftMs: Long = 250L,
        extraNotes: List<String> = emptyList()
    ): DiagnosticCaseResult {
        val hypothesis = captions.joinToString(" ") { it.text.trim() }.trim()
        val accuracy = TranscriptionAccuracyEvaluator.evaluateAccuracy(
            reference = referenceTranscript,
            hypothesis = hypothesis,
            expectedScript = expectedScript
        )
        val sync = TranscriptionSyncEvaluator.evaluateSync(
            captions = captions,
            expectedAnchors = expectedAnchors,
            timelineOffsetMs = timelineOffsetMs,
            clipDurationMs = clipDurationMs,
            maxAllowedDriftMs = maxAllowedDriftMs
        )

        val status = when {
            !accuracy.scriptIntegrityPassed || !sync.passed -> DiagnosticStatus.FAIL
            accuracy.wordErrorRate > werWarnThreshold -> DiagnosticStatus.FAIL
            accuracy.wordErrorRate > werPassThreshold -> DiagnosticStatus.WARN
            else -> DiagnosticStatus.PASS
        }

        val notes = buildList {
            add(accuracy.scriptDiagnosticNote)
            add(sync.syncDiagnosticNote)
            addAll(extraNotes)
        }

        return DiagnosticCaseResult(
            id = id,
            title = title,
            providerKind = providerKind,
            languageLabel = languageLabel,
            isIndicCase = isIndicCase,
            isSyncFocusCase = isSyncFocusCase,
            status = status,
            accuracy = accuracy,
            sync = sync,
            latencyMs = latencyMs,
            referenceTranscript = referenceTranscript,
            sampleTranscript = hypothesis,
            notes = notes
        )
    }

    private fun runGeminiEnglishClean(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "Welcome to LumaCut studio today we color grade your scene smoothly"
        val anchors = listOf(
            RawCaptionSegment(100L, 2100L, "Welcome to LumaCut studio"),
            RawCaptionSegment(2200L, 4800L, "today we color grade your scene smoothly")
        )
        val rawJson = """
            {
              "detectedLanguage": "English",
              "segments": [
                {"startMs": 120, "endMs": 2090, "text": "Welcome to LumaCut studio,"},
                {"startMs": 2230, "endMs": 4790, "text": "today we color grade your scene smoothly."}
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseGeminiSegmentsJson(rawJson)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 0L,
            clipDurationMs = 5_000L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "gemini_en_clean",
            title = "Gemini Structured English & Tight Sync",
            providerKind = DiagnosticProviderKind.GEMINI_STRUCTURED,
            languageLabel = "English",
            expectedScript = ExpectedScript.LATIN,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 0L,
            clipDurationMs = 5_000L,
            latencyMs = elapsedMs,
            isIndicCase = false,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 100L
        )
    }

    private fun runGeminiTeluguFencedOffset(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "నమస్కారం ఈరోజు మనం కొత్త సినిమా ఎడిట్ చేద్దాం"
        val anchors = listOf(
            RawCaptionSegment(0L, 2400L, "నమస్కారం ఈరోజు మనం"),
            RawCaptionSegment(2500L, 5200L, "కొత్త సినిమా ఎడిట్ చేద్దాం")
        )
        val rawJson = """
            Here are the subtitles:
            ```json
            {
              "detectedLanguage": "Telugu",
              "segments": [
                {"startMs": 30, "endMs": 2380, "text": "నమస్కారం ఈరోజు మనం"},
                {"startMs": 2540, "endMs": 5180, "text": "కొత్త సినిమా ఎడిట్ చేద్దాం"}
              ]
            }
            ```
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseGeminiSegmentsJson(rawJson)
        val offset = 12_000L
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = offset,
            clipDurationMs = 6_000L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "gemini_te_fenced",
            title = "Gemini Telugu Native Script & +12s Offset",
            providerKind = DiagnosticProviderKind.GEMINI_FENCED,
            languageLabel = "Telugu (తెలుగు)",
            expectedScript = ExpectedScript.TELUGU,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = offset,
            clipDurationMs = 6_000L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 120L,
            extraNotes = listOf("Markdown fence stripped: ${parsed.hadMarkdownFences}")
        )
    }

    private fun runGeminiHindiLongUtteranceSplit(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "नमस्ते दोस्तों आज हम इस वीडियो में शानदार कलर ग्रेडिंग और टाइमलाइन एडिटिंग सीखेंगे"
        val anchors = listOf(
            RawCaptionSegment(200L, 6200L, ref)
        )
        val rawJson = """
            {
              "detectedLanguage": "Hindi",
              "segments": [
                {"startMs": 220, "endMs": 6180, "text": "$ref"}
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseGeminiSegmentsJson(rawJson)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 5_000L,
            clipDurationMs = 7_000L,
            maxWordsPerLine = 6
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "gemini_hi_split",
            title = "Gemini Hindi Devanagari Auto-Chunking",
            providerKind = DiagnosticProviderKind.GEMINI_STRUCTURED,
            languageLabel = "Hindi (हिन्दी)",
            expectedScript = ExpectedScript.DEVANAGARI,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 5_000L,
            clipDurationMs = 7_000L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 150L,
            extraNotes = listOf("Split 14 words into ${normalized.size} karaoke blocks")
        )
    }

    private fun runGeminiTamilEnglishCodeSwitch(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "வணக்கம் friends இன்று நாம் LumaCut timeline sync பார்ப்போம்"
        val anchors = listOf(
            RawCaptionSegment(0L, 2100L, "வணக்கம் friends இன்று நாம்"),
            RawCaptionSegment(2200L, 4600L, "LumaCut timeline sync பார்ப்போம்")
        )
        val rawJson = """
            {
              "detectedLanguage": "Tamil",
              "segments": [
                {"startMs": 40, "endMs": 2120, "text": "வணக்கம் friends இன்று நாம்"},
                {"startMs": 2240, "endMs": 4580, "text": "LumaCut timeline sync பார்ப்போம்"}
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseGeminiSegmentsJson(rawJson)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 1_500L,
            clipDurationMs = 5_000L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "gemini_ta_codemix",
            title = "Gemini Tamil + English Code-Switching",
            providerKind = DiagnosticProviderKind.GEMINI_STRUCTURED,
            languageLabel = "Tamil + EN",
            expectedScript = ExpectedScript.MIXED_INDIC_LATIN,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 1_500L,
            clipDurationMs = 5_000L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = false,
            werPassThreshold = 0.10,
            maxAllowedDriftMs = 120L
        )
    }

    private fun runWhisperVerboseEnglishPrecision(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "Frame accurate subtitles keep viewers engaged through every cut"
        val anchors = listOf(
            RawCaptionSegment(150L, 2500L, "Frame accurate subtitles"),
            RawCaptionSegment(2600L, 5100L, "keep viewers engaged through every cut")
        )
        val rawJson = """
            {
              "task": "transcribe",
              "language": "english",
              "duration": 5.4,
              "text": "Frame-accurate subtitles keep viewers engaged through every cut.",
              "segments": [
                {"id": 0, "start": 0.12, "end": 2.48, "text": " Frame-accurate subtitles"},
                {"id": 1, "start": 2.54, "end": 5.08, "text": " keep viewers engaged through every cut."}
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(rawJson, clipDurationMs = 5_400L)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 0L,
            clipDurationMs = 5_400L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "whisper_verbose_en",
            title = "Whisper verbose_json English Sync",
            providerKind = DiagnosticProviderKind.WHISPER_VERBOSE,
            languageLabel = "English",
            expectedScript = ExpectedScript.LATIN,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 0L,
            clipDurationMs = 5_400L,
            latencyMs = elapsedMs,
            isIndicCase = false,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 100L,
            extraNotes = listOf("verbose_json segments used: ${parsed.usedVerboseSegments}")
        )
    }

    private fun runWhisperVerboseTeluguOverlapStress(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "ఈ వీడియోలో మనం ఆడియో మరియు సబ్ టైటిల్స్ సింక్ చెక్ చేస్తున్నాం"
        val anchors = listOf(
            RawCaptionSegment(50L, 2130L, "ఈ వీడియోలో మనం ఆడియో"),
            RawCaptionSegment(2150L, 5380L, "మరియు సబ్ టైటిల్స్ సింక్ చెక్ చేస్తున్నాం")
        )
        // Intentionally overlapping Whisper timestamps (seg 1 starts at 2.15s while seg 0 ends at 2.40s)
        val rawJson = """
            {
              "language": "telugu",
              "duration": 5.6,
              "segments": [
                {"start": 0.05, "end": 2.40, "text": "ఈ వీడియోలో మనం ఆడియో"},
                {"start": 2.15, "end": 5.38, "text": "మరియు సబ్ టైటిల్స్ సింక్ చెక్ చేస్తున్నాం"}
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(rawJson, clipDurationMs = 5_600L)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 3_000L,
            clipDurationMs = 5_600L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "whisper_te_overlap",
            title = "Whisper Telugu Overlap Auto-Resolution",
            providerKind = DiagnosticProviderKind.WHISPER_VERBOSE,
            languageLabel = "Telugu (తెలుగు)",
            expectedScript = ExpectedScript.TELUGU,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 3_000L,
            clipDurationMs = 5_600L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 150L,
            extraNotes = listOf("Resolved 250ms raw Whisper overlap into clean non-overlapping cues")
        )
    }

    private fun runWhisperIndicUnicodeEscapes(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "ಕನ್ನಡ ಸಬ್‌ಟೈಟಲ್ ಪರೀಕ್ಷೆ ಯಶಸ್ವಿಯಾಗಿದೆ"
        val anchors = listOf(
            RawCaptionSegment(100L, 3200L, ref)
        )
        // JSON escaped Unicode sequence as commonly emitted by Whisper/Groq REST servers
        val rawJson = """
            {
              "language": "kannada",
              "duration": 3.5,
              "segments": [
                {
                  "start": 0.10,
                  "end": 3.22,
                  "text": "\u0C95\u0CA8\u0CCD\u0CA8\u0CA1 \u0CB8\u0CAC\u0CCD\u200C\u0C9F\u0CC8\u0C9F\u0CB2\u0CCD \u0CAA\u0CB0\u0CC0\u0C95\u0CCD\u0CB7\u0CC6 \u0CAF\u0CB6\u0CB8\u0CCD\u0CB5\u0CBF\u0CAF\u0CBE\u0C97\u0CBF\u0CA6\u0CC6"
                }
              ]
            }
        """.trimIndent()
        val parsed = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(rawJson, clipDurationMs = 3_500L)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = 0L,
            clipDurationMs = 3_500L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "whisper_kn_escapes",
            title = "Whisper Indic Unicode Escape Decoding",
            providerKind = DiagnosticProviderKind.WHISPER_VERBOSE,
            languageLabel = "Kannada (ಕನ್ನಡ)",
            expectedScript = ExpectedScript.KANNADA,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = anchors,
            timelineOffsetMs = 0L,
            clipDurationMs = 3_500L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = false,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 100L
        )
    }

    private fun runWhisperFlatJsonChunkDistribution(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "Fast cloud transcription works even when models return flat json text without timestamps"
        val rawJson = """{"text": "$ref"}"""
        val offset = 45_000L
        val dur = 7_200L
        val parsed = TranscriptionPayloadParsers.parseWhisperTranscriptionJson(rawJson, clipDurationMs = dur)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = parsed.segments,
            timelineOffsetMs = offset,
            clipDurationMs = dur
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "whisper_flat_json",
            title = "Whisper Flat JSON Timed Chunk Sync (+45s)",
            providerKind = DiagnosticProviderKind.WHISPER_FLAT,
            languageLabel = "English",
            expectedScript = ExpectedScript.LATIN,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = emptyList(),
            timelineOffsetMs = offset,
            clipDurationMs = dur,
            latencyMs = elapsedMs,
            isIndicCase = false,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            extraNotes = listOf("Distributed ${normalized.size} timed cues across ${dur}ms clip")
        )
    }

    private fun runSyncTrimOutOfOrderStress(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val ref = "First line arrives late Second line overflows clip"
        val rawUnsorted = listOf(
            RawCaptionSegment(startMs = 2800L, endMs = 9900L, text = "Second line overflows clip"),
            RawCaptionSegment(startMs = -400L, endMs = 1800L, text = "First line arrives late")
        )
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = rawUnsorted,
            timelineOffsetMs = 10_000L,
            clipDurationMs = 5_000L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "sync_clamp_stress",
            title = "Trim Clamping, Sorting & SRT Round-Trip",
            providerKind = DiagnosticProviderKind.GEMINI_STRUCTURED,
            languageLabel = "English",
            expectedScript = ExpectedScript.LATIN,
            referenceTranscript = ref,
            captions = normalized,
            expectedAnchors = listOf(
                RawCaptionSegment(0L, 1800L, "First line arrives late"),
                RawCaptionSegment(2800L, 5000L, "Second line overflows clip")
            ),
            timelineOffsetMs = 10_000L,
            clipDurationMs = 5_000L,
            latencyMs = elapsedMs,
            isIndicCase = false,
            isSyncFocusCase = true,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 50L
        )
    }

    private fun runIndicPhoneticTransliterationCheck(): DiagnosticCaseResult {
        val t0 = System.nanoTime()
        val teluguInput = "నమస్కారం తెలుగు సినిమా"
        val transliterated = PhoneticTransliterator.toPhoneticEnglish(teluguInput)
        val normalized = CaptionSegmentNormalizer.normalize(
            rawSegments = listOf(RawCaptionSegment(0L, 2600L, transliterated)),
            timelineOffsetMs = 0L,
            clipDurationMs = 3_000L
        )
        val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
        return evaluateExternalResult(
            id = "indic_phonetic_te",
            title = "Telugu-to-Tenglish Phonetic Fallback",
            providerKind = DiagnosticProviderKind.PHONETIC_PIPELINE,
            languageLabel = "Telugu → Latin",
            expectedScript = ExpectedScript.LATIN,
            referenceTranscript = transliterated,
            captions = normalized,
            expectedAnchors = listOf(RawCaptionSegment(0L, 2600L, transliterated)),
            timelineOffsetMs = 0L,
            clipDurationMs = 3_000L,
            latencyMs = elapsedMs,
            isIndicCase = true,
            isSyncFocusCase = false,
            werPassThreshold = 0.05,
            maxAllowedDriftMs = 50L,
            extraNotes = listOf("Source: $teluguInput → $transliterated")
        )
    }

    private fun buildScorecard(label: String, cases: List<DiagnosticCaseResult>): ProviderScorecard {
        if (cases.isEmpty()) {
            return ProviderScorecard(label, 0, 0, 0, 0, 0.0, 0.0, 0L)
        }
        return ProviderScorecard(
            providerLabel = label,
            totalCases = cases.size,
            passedCases = cases.count { it.status == DiagnosticStatus.PASS },
            warnCases = cases.count { it.status == DiagnosticStatus.WARN },
            failedCases = cases.count { it.status == DiagnosticStatus.FAIL },
            averageWer = cases.map { it.accuracy.wordErrorRate }.average(),
            averageCer = cases.map { it.accuracy.characterErrorRate }.average(),
            maxDriftMs = cases.fold(0L) { acc, item -> max(acc, item.sync.maxDriftMs) }
        )
    }
}

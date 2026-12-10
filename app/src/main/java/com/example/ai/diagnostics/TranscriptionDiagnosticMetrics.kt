package com.example.ai.diagnostics

import com.example.ai.RawCaptionSegment
import com.example.media.SrtCodec
import com.example.model.CaptionClip
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class ExpectedScript(val displayName: String, val isoTag: String) {
    LATIN("English / Latin", "en"),
    TELUGU("Telugu (తెలుగు)", "te"),
    DEVANAGARI("Hindi / Devanagari (हिन्दी)", "hi"),
    TAMIL("Tamil (தமிழ்)", "ta"),
    KANNADA("Kannada (ಕನ್ನಡ)", "kn"),
    MALAYALAM("Malayalam (മലയാളം)", "ml"),
    MIXED_INDIC_LATIN("Mixed Indic + English", "mul")
}

data class AccuracyMetrics(
    val wordErrorRate: Double,
    val characterErrorRate: Double,
    val referenceWordCount: Int,
    val hypothesisWordCount: Int,
    val expectedScript: ExpectedScript,
    val scriptRatio: Double,
    val hasReplacementGlyphs: Boolean,
    val scriptIntegrityPassed: Boolean,
    val scriptDiagnosticNote: String
)

data class SyncMetrics(
    val segmentCount: Int,
    val meanStartDriftMs: Long,
    val maxDriftMs: Long,
    val overlapCount: Int,
    val outOfOrderCount: Int,
    val outOfBoundsCount: Int,
    val minDurationViolations: Int,
    val srtRoundTripDriftMs: Long,
    val timelineCoverageRatio: Double,
    val passed: Boolean,
    val syncDiagnosticNote: String
)

/**
 * Unicode-aware accuracy evaluator supporting Latin and Indic scripts (Telugu, Hindi/Devanagari,
 * Tamil, Kannada, Malayalam) without stripping Indic combining marks (matras/virama).
 */
object TranscriptionAccuracyEvaluator {

    // Preserves Unicode letters (\p{L}), combining marks (\p{M}), digits (\p{N}), and whitespace.
    // Strips punctuation and symbol noise so Indic vowel signs and conjuncts remain intact.
    private val NON_TEXT_REGEX = Regex("[^\\p{L}\\p{M}\\p{N}\\s]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun normalizeForComparison(raw: String): String {
        if (raw.isBlank()) return ""
        val nfc = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return nfc
            .replace('\u200B', ' ') // zero-width space
            .replace('\uFEFF', ' ') // BOM
            .replace(NON_TEXT_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
            .lowercase(Locale.ROOT)
    }

    fun tokenizeWords(raw: String): List<String> {
        val norm = normalizeForComparison(raw)
        if (norm.isEmpty()) return emptyList()
        return norm.split(" ").filter { it.isNotBlank() }
    }

    /**
     * Computes Word Error Rate (WER) = Levenshtein(refWords, hypWords) / refWords.size.
     * Returns 0.0 for exact match; values can exceed 1.0 when hypothesis has severe insertions.
     */
    fun computeWer(reference: String, hypothesis: String): Double {
        val refWords = tokenizeWords(reference)
        val hypWords = tokenizeWords(hypothesis)
        if (refWords.isEmpty()) return if (hypWords.isEmpty()) 0.0 else 1.0
        val dist = levenshteinDistance(refWords, hypWords)
        return dist.toDouble() / refWords.size.toDouble()
    }

    /**
     * Computes Character Error Rate (CER) over Unicode NFC code points (ignoring spaces)
     * so Indic combining marks, matras, and character substitutions are measured faithfully.
     */
    fun computeCer(reference: String, hypothesis: String): Double {
        val refCodePoints = normalizeForComparison(reference).replace(" ", "").toCodePointList()
        val hypCodePoints = normalizeForComparison(hypothesis).replace(" ", "").toCodePointList()
        if (refCodePoints.isEmpty()) return if (hypCodePoints.isEmpty()) 0.0 else 1.0
        val dist = levenshteinDistance(refCodePoints, hypCodePoints)
        return dist.toDouble() / refCodePoints.size.toDouble()
    }

    fun evaluateAccuracy(
        reference: String,
        hypothesis: String,
        expectedScript: ExpectedScript
    ): AccuracyMetrics {
        val refWords = tokenizeWords(reference)
        val hypWords = tokenizeWords(hypothesis)
        val wer = computeWer(reference, hypothesis)
        val cer = computeCer(reference, hypothesis)

        val nfcHyp = Normalizer.normalize(hypothesis, Normalizer.Form.NFC)
        val hasReplacement = nfcHyp.contains('\uFFFD') || nfcHyp.contains('\u25A1')

        val codePoints = nfcHyp.toCodePointList()
        var letterOrMarkCount = 0
        var matchingScriptCount = 0
        var indicCount = 0
        var latinCount = 0

        for (cp in codePoints) {
            val type = Character.getType(cp)
            val isLetterOrMark = type == Character.UPPERCASE_LETTER.toInt() ||
                type == Character.LOWERCASE_LETTER.toInt() ||
                type == Character.OTHER_LETTER.toInt() ||
                type == Character.TITLECASE_LETTER.toInt() ||
                type == Character.MODIFIER_LETTER.toInt() ||
                type == Character.NON_SPACING_MARK.toInt() ||
                type == Character.COMBINING_SPACING_MARK.toInt()
            if (!isLetterOrMark) continue
            letterOrMarkCount++
            if (isIndicCodePoint(cp)) indicCount++
            if (isLatinCodePoint(cp)) latinCount++
            if (matchesExpectedScript(cp, expectedScript)) {
                matchingScriptCount++
            }
        }

        val ratio = if (letterOrMarkCount == 0) 0.0 else matchingScriptCount.toDouble() / letterOrMarkCount.toDouble()
        val scriptPassed = when {
            nfcHyp.isBlank() -> false
            hasReplacement -> false
            expectedScript == ExpectedScript.MIXED_INDIC_LATIN -> indicCount > 0 && latinCount > 0 && ratio >= 0.85
            expectedScript == ExpectedScript.LATIN -> ratio >= 0.85
            else -> ratio >= 0.65 // Allow occasional brand names or numbers in Indic subtitles
        }

        val note = when {
            nfcHyp.isBlank() -> "Empty transcript output"
            hasReplacement -> "Detected corrupted/replacement glyph (U+FFFD or tofu box)"
            expectedScript == ExpectedScript.MIXED_INDIC_LATIN && (indicCount == 0 || latinCount == 0) ->
                "Expected mixed Indic + English text, found indic=$indicCount latin=$latinCount"
            !scriptPassed ->
                "Script mismatch for ${expectedScript.displayName} (${(ratio * 100).toInt()}% matching codepoints)"
            else ->
                "${expectedScript.displayName} intact (${(ratio * 100).toInt()}% script match, 0 replacement glyphs)"
        }

        return AccuracyMetrics(
            wordErrorRate = wer,
            characterErrorRate = cer,
            referenceWordCount = refWords.size,
            hypothesisWordCount = hypWords.size,
            expectedScript = expectedScript,
            scriptRatio = ratio,
            hasReplacementGlyphs = hasReplacement,
            scriptIntegrityPassed = scriptPassed,
            scriptDiagnosticNote = note
        )
    }

    private fun matchesExpectedScript(cp: Int, expected: ExpectedScript): Boolean = when (expected) {
        ExpectedScript.LATIN -> isLatinCodePoint(cp)
        ExpectedScript.TELUGU -> cp in 0x0C00..0x0C7F
        ExpectedScript.DEVANAGARI -> cp in 0x0900..0x097F
        ExpectedScript.TAMIL -> cp in 0x0B80..0x0BFF
        ExpectedScript.KANNADA -> cp in 0x0C80..0x0CFF
        ExpectedScript.MALAYALAM -> cp in 0x0D00..0x0D7F
        ExpectedScript.MIXED_INDIC_LATIN -> isIndicCodePoint(cp) || isLatinCodePoint(cp)
    }

    private fun isIndicCodePoint(cp: Int): Boolean {
        return (cp in 0x0900..0x097F) || // Devanagari (Hindi/Marathi)
            (cp in 0x0980..0x09FF) || // Bengali
            (cp in 0x0A00..0x0A7F) || // Gurmukhi
            (cp in 0x0A80..0x0AFF) || // Gujarati
            (cp in 0x0B80..0x0BFF) || // Tamil
            (cp in 0x0C00..0x0C7F) || // Telugu
            (cp in 0x0C80..0x0CFF) || // Kannada
            (cp in 0x0D00..0x0D7F)    // Malayalam
    }

    private fun isLatinCodePoint(cp: Int): Boolean {
        return (cp in 0x0041..0x007A) || (cp in 0x00C0..0x024F)
    }

    private fun String.toCodePointList(): List<Int> {
        val list = ArrayList<Int>(length)
        var i = 0
        while (i < length) {
            val cp = codePointAt(i)
            list.add(cp)
            i += Character.charCount(cp)
        }
        return list
    }

    private fun <T> levenshteinDistance(a: List<T>, b: List<T>): Int {
        if (a.isEmpty()) return b.size
        if (b.isEmpty()) return a.size
        var prev = IntArray(b.size + 1) { it }
        var curr = IntArray(b.size + 1)
        for (i in 1..a.size) {
            curr[0] = i
            for (j in 1..b.size) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            val swap = prev
            prev = curr
            curr = swap
        }
        return prev[b.size]
    }
}

/**
 * Validates timeline synchronization invariants: monotonic ordering, zero overlaps,
 * clip offset/duration clamping, minimum legibility duration, reference anchor drift,
 * and SubRip (.srt) export/import round-trip timing fidelity.
 */
object TranscriptionSyncEvaluator {

    fun evaluateSync(
        captions: List<CaptionClip>,
        expectedAnchors: List<RawCaptionSegment>,
        timelineOffsetMs: Long,
        clipDurationMs: Long,
        maxAllowedDriftMs: Long = 250L,
        minSegmentDurationMs: Long = 300L
    ): SyncMetrics {
        if (captions.isEmpty()) {
            return SyncMetrics(
                segmentCount = 0,
                meanStartDriftMs = 0L,
                maxDriftMs = 0L,
                overlapCount = 0,
                outOfOrderCount = 0,
                outOfBoundsCount = 0,
                minDurationViolations = 0,
                srtRoundTripDriftMs = 0L,
                timelineCoverageRatio = 0.0,
                passed = false,
                syncDiagnosticNote = "No caption clips produced"
            )
        }

        val safeOffset = timelineOffsetMs.coerceAtLeast(0L)
        val safeDuration = clipDurationMs.coerceAtLeast(1_000L)
        val maxAllowedEnd = safeOffset + safeDuration + 500L // allow normalizer 450ms floor at clip tail

        var overlaps = 0
        var outOfOrder = 0
        var outOfBounds = 0
        var minDurViolations = 0
        var totalCaptionDur = 0L

        for (i in captions.indices) {
            val cur = captions[i]
            val dur = cur.endTimeMs - cur.startTimeMs
            totalCaptionDur += dur.coerceAtLeast(0L)
            if (dur < minSegmentDurationMs) minDurViolations++
            if (cur.startTimeMs < safeOffset || cur.endTimeMs > maxAllowedEnd || cur.endTimeMs <= cur.startTimeMs) {
                outOfBounds++
            }
            if (i > 0) {
                val prev = captions[i - 1]
                if (cur.startTimeMs < prev.startTimeMs) outOfOrder++
                if (cur.startTimeMs < prev.endTimeMs) overlaps++
            }
        }

        // Measure timestamp drift against reference anchors when anchors are supplied
        var totalDrift = 0L
        var maxDrift = 0L
        var measuredCount = 0
        if (expectedAnchors.isNotEmpty()) {
            for (anchor in expectedAnchors) {
                val targetStart = safeOffset + anchor.startMs
                val nearest = captions.minByOrNull { abs(it.startTimeMs - targetStart) } ?: continue
                val startDrift = abs(nearest.startTimeMs - targetStart)
                totalDrift += startDrift
                maxDrift = max(maxDrift, startDrift)
                measuredCount++
            }
        }
        val meanDrift = if (measuredCount > 0) (totalDrift.toDouble() / measuredCount).roundToLong() else 0L

        // Validate SubRip (.srt) round-trip timestamp preservation
        val srtSerialized = SrtCodec.formatSrt(captions)
        val srtReparsed = SrtCodec.parseSrt(srtSerialized)
        var srtDrift = 0L
        if (srtReparsed.size != captions.size) {
            srtDrift = 9_999L
        } else {
            val sortedOrig = captions.sortedBy { it.startTimeMs }
            for (i in sortedOrig.indices) {
                val sDelta = abs(sortedOrig[i].startTimeMs - srtReparsed[i].startTimeMs)
                val eDelta = abs(sortedOrig[i].endTimeMs - srtReparsed[i].endTimeMs)
                srtDrift = max(srtDrift, max(sDelta, eDelta))
            }
        }

        val coverage = (totalCaptionDur.toDouble() / safeDuration.toDouble()).coerceIn(0.0, 1.5)
        val passed = overlaps == 0 &&
            outOfOrder == 0 &&
            outOfBounds == 0 &&
            minDurViolations == 0 &&
            srtDrift <= 5L &&
            (expectedAnchors.isEmpty() || maxDrift <= maxAllowedDriftMs)

        val issues = mutableListOf<String>()
        if (overlaps > 0) issues += "$overlaps overlap(s)"
        if (outOfOrder > 0) issues += "$outOfOrder out-of-order cue(s)"
        if (outOfBounds > 0) issues += "$outOfBounds out-of-bounds cue(s)"
        if (minDurViolations > 0) issues += "$minDurViolations short cue(s)"
        if (srtDrift > 5L) issues += "SRT drift ${srtDrift}ms"
        if (expectedAnchors.isNotEmpty() && maxDrift > maxAllowedDriftMs) {
            issues += "max drift ${maxDrift}ms > ${maxAllowedDriftMs}ms"
        }

        val note = if (issues.isEmpty()) {
            val anchorPart = if (expectedAnchors.isNotEmpty()) "mean ±${meanDrift}ms (max ${maxDrift}ms)" else "${captions.size} cues monotonic"
            "Sync locked: $anchorPart, 0 overlaps, SRT drift ${srtDrift}ms"
        } else {
            "Sync issues: ${issues.joinToString(", ")}"
        }

        return SyncMetrics(
            segmentCount = captions.size,
            meanStartDriftMs = meanDrift,
            maxDriftMs = maxDrift,
            overlapCount = overlaps,
            outOfOrderCount = outOfOrder,
            outOfBoundsCount = outOfBounds,
            minDurationViolations = minDurViolations,
            srtRoundTripDriftMs = srtDrift,
            timelineCoverageRatio = coverage,
            passed = passed,
            syncDiagnosticNote = note
        )
    }
}

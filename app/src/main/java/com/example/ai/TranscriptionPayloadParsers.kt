package com.example.ai

import com.squareup.moshi.JsonReader
import okio.Buffer

data class GeminiParsedPayload(
    val detectedLanguage: String?,
    val segments: List<RawCaptionSegment>,
    val hadMarkdownFences: Boolean
)

data class WhisperParsedPayload(
    val detectedLanguage: String?,
    val reportedDurationMs: Long?,
    val fullText: String,
    val segments: List<RawCaptionSegment>,
    val usedVerboseSegments: Boolean
)

/**
 * Pure-Kotlin / Moshi JsonReader parsers shared by production transcription engines
 * (Gemini Firebase AI Logic, Personal Gemini REST, OpenAI Whisper, Groq Whisper)
 * and the offline + live diagnostic benchmark suite.
 *
 * Uses Moshi JsonReader rather than Android's stubbed org.json so the exact same
 * parser executes cleanly on both Android devices and pure-JVM JUnit test runs.
 */
object TranscriptionPayloadParsers {

    /**
     * Parses a Gemini structured transcription JSON payload:
     * - Object schema: `{"detectedLanguage":"Telugu","segments":[{"startMs":0,"endMs":1800,"text":"..."}]}`
     * - Top-level array schema: `[{"startMs":0,"endMs":1800,"text":"..."}]`
     * Also tolerates markdown fences, `start_ms`/`end_ms` or seconds `start`/`end` keys,
     * and salvages complete segments if a long response is truncated before closing brackets.
     */
    fun parseGeminiSegmentsJson(rawPayload: String): GeminiParsedPayload {
        val trimmed = rawPayload.trim()
        val hadFences = trimmed.contains("```")
        val stripped = CaptionSegmentNormalizer.stripJsonMarkdownFences(trimmed)
        val cleanJson = extractJsonContainer(stripped)
        if (cleanJson.isBlank()) {
            return GeminiParsedPayload(
                detectedLanguage = null,
                segments = emptyList(),
                hadMarkdownFences = hadFences
            )
        }

        var detectedLanguage: String? = null
        val segments = mutableListOf<RawCaptionSegment>()

        val parsedCleanly = runCatching {
            val reader = JsonReader.of(Buffer().writeUtf8(cleanJson))
            reader.isLenient = true
            when (reader.peek()) {
                JsonReader.Token.BEGIN_OBJECT -> {
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "detectedLanguage", "language" -> {
                                detectedLanguage = reader.nextStringOrNull()?.trim()?.ifEmpty { null }
                            }
                            "segments", "cues", "captions", "subtitles" -> {
                                if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        parseGeminiSegmentObject(reader)?.let { segments += it }
                                    }
                                    reader.endArray()
                                } else {
                                    reader.skipValue()
                                }
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                }
                JsonReader.Token.BEGIN_ARRAY -> {
                    reader.beginArray()
                    while (reader.hasNext()) {
                        parseGeminiSegmentObject(reader)?.let { segments += it }
                    }
                    reader.endArray()
                }
                else -> Unit
            }
        }

        if (parsedCleanly.isFailure && segments.isEmpty()) {
            segments += salvageSegmentsFromTruncatedJson(cleanJson)
        }

        return GeminiParsedPayload(
            detectedLanguage = detectedLanguage,
            segments = segments,
            hadMarkdownFences = hadFences
        )
    }

    private fun extractJsonContainer(raw: String): String {
        val trimmed = raw.trim()
        val firstObj = trimmed.indexOf('{')
        val firstArr = trimmed.indexOf('[')
        val start = when {
            firstObj >= 0 && firstArr >= 0 -> minOf(firstObj, firstArr)
            firstObj >= 0 -> firstObj
            firstArr >= 0 -> firstArr
            else -> return ""
        }
        val isArray = trimmed[start] == '['
        val end = if (isArray) trimmed.lastIndexOf(']') else trimmed.lastIndexOf('}')
        return if (end > start) trimmed.substring(start, end + 1) else trimmed.substring(start)
    }

    /**
     * Recovers complete segment objects from a truncated Gemini JSON stream (e.g., if maxOutputTokens
     * stopped mid-object) by reading individual balanced `{ ... }` objects via Moshi JsonReader.
     */
    private fun salvageSegmentsFromTruncatedJson(raw: String): List<RawCaptionSegment> {
        val recovered = mutableListOf<RawCaptionSegment>()
        var i = 0
        val len = raw.length
        while (i < len) {
            val open = raw.indexOf('{', i)
            if (open < 0) break
            var depth = 0
            var inString = false
            var escape = false
            var close = -1
            for (j in open until len) {
                val ch = raw[j]
                if (inString) {
                    if (escape) {
                        escape = false
                    } else if (ch == '\\') {
                        escape = true
                    } else if (ch == '"') {
                        inString = false
                    }
                } else {
                    when (ch) {
                        '"' -> inString = true
                        '{' -> depth++
                        '}' -> {
                            depth--
                            if (depth == 0) {
                                close = j
                                break
                            }
                        }
                    }
                }
            }
            if (close <= open) break
            val slice = raw.substring(open, close + 1)
            if (slice.contains("\"text\"")) {
                runCatching {
                    val r = JsonReader.of(Buffer().writeUtf8(slice))
                    r.isLenient = true
                    parseGeminiSegmentObject(r)
                }.getOrNull()?.let { recovered += it }
            }
            i = close + 1
        }
        return recovered
    }

    /**
     * Parses an OpenAI / Groq Whisper transcription JSON payload.
     * Supports both `verbose_json` (`segments: [{start, end, text}]` in floating seconds)
     * and flat `json` (`{"text": "..."}`) with deterministic word-chunked fallback timing.
     */
    fun parseWhisperTranscriptionJson(
        rawPayload: String,
        clipDurationMs: Long
    ): WhisperParsedPayload {
        val cleanJson = AiProviderClient.extractJsonObject(rawPayload.trim())
        if (cleanJson.isBlank()) {
            return WhisperParsedPayload(
                detectedLanguage = null,
                reportedDurationMs = null,
                fullText = "",
                segments = emptyList(),
                usedVerboseSegments = false
            )
        }

        var detectedLanguage: String? = null
        var reportedDurationMs: Long? = null
        var fullText = ""
        val parsedSegments = mutableListOf<RawCaptionSegment>()

        val reader = JsonReader.of(Buffer().writeUtf8(cleanJson))
        reader.isLenient = true
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
            return WhisperParsedPayload(null, null, "", emptyList(), false)
        }
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "language" -> {
                    detectedLanguage = reader.nextStringOrNull()?.trim()?.ifEmpty { null }
                }
                "duration" -> {
                    val durSec = reader.nextDoubleOrNull()
                    if (durSec != null && durSec >= 0.0) {
                        reportedDurationMs = (durSec * 1000.0).toLong()
                    }
                }
                "text" -> {
                    fullText = reader.nextStringOrNull()?.trim().orEmpty()
                }
                "segments" -> {
                    if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                        reader.beginArray()
                        while (reader.hasNext()) {
                            parseWhisperSegmentObject(reader)?.let { parsedSegments += it }
                        }
                        reader.endArray()
                    } else {
                        reader.skipValue()
                    }
                }
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        if (parsedSegments.isNotEmpty()) {
            val synthesizedFull = fullText.ifBlank { parsedSegments.joinToString(" ") { it.text } }
            return WhisperParsedPayload(
                detectedLanguage = detectedLanguage,
                reportedDurationMs = reportedDurationMs,
                fullText = synthesizedFull,
                segments = parsedSegments,
                usedVerboseSegments = true
            )
        }

        // Flat JSON fallback (e.g. gpt-transcribe / gpt-4o-mini-transcribe response_format="json")
        val fallbackSegments = mutableListOf<RawCaptionSegment>()
        if (fullText.isNotEmpty()) {
            val words = fullText.split(Regex("\\s+")).filter { it.isNotBlank() }
            val chunkSize = 6
            val chunks = words.chunked(chunkSize).map { it.joinToString(" ") }
            val safeDuration = (reportedDurationMs ?: clipDurationMs).coerceAtLeast(1500L)
            val durPerChunk = (safeDuration / chunks.size.coerceAtLeast(1)).coerceAtLeast(900L)
            chunks.forEachIndexed { idx, line ->
                val s = idx * durPerChunk
                val e = ((idx + 1) * durPerChunk).coerceAtMost(safeDuration.coerceAtLeast(s + 800L))
                fallbackSegments += RawCaptionSegment(s, e, line)
            }
        }

        return WhisperParsedPayload(
            detectedLanguage = detectedLanguage,
            reportedDurationMs = reportedDurationMs,
            fullText = fullText,
            segments = fallbackSegments,
            usedVerboseSegments = false
        )
    }

    private fun parseGeminiSegmentObject(reader: JsonReader): RawCaptionSegment? {
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var startMs: Long? = null
        var endMs: Long? = null
        var text = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "startMs", "start_ms" -> startMs = reader.nextDoubleOrNull()?.toLong()
                "endMs", "end_ms" -> endMs = reader.nextDoubleOrNull()?.toLong()
                "start" -> if (startMs == null) startMs = reader.nextDoubleOrNull()?.let { (it * 1000.0).toLong() } else reader.skipValue()
                "end" -> if (endMs == null) endMs = reader.nextDoubleOrNull()?.let { (it * 1000.0).toLong() } else reader.skipValue()
                "text" -> text = reader.nextStringOrNull()?.trim().orEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (text.isEmpty()) return null
        return RawCaptionSegment(
            startMs = startMs ?: 0L,
            endMs = endMs ?: ((startMs ?: 0L) + 1200L),
            text = text
        )
    }

    private fun parseWhisperSegmentObject(reader: JsonReader): RawCaptionSegment? {
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }
        var startSec = 0.0
        var endSec = 0.0
        var text = ""
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "start" -> startSec = reader.nextDoubleOrNull() ?: 0.0
                "end" -> endSec = reader.nextDoubleOrNull() ?: 0.0
                "text" -> text = reader.nextStringOrNull()?.trim().orEmpty()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        if (text.isEmpty()) return null
        return RawCaptionSegment(
            startMs = (startSec * 1000.0).toLong(),
            endMs = (endSec * 1000.0).toLong(),
            text = text
        )
    }

    private fun JsonReader.nextStringOrNull(): String? {
        return when (peek()) {
            JsonReader.Token.NULL -> {
                nextNull<Unit>()
                null
            }
            JsonReader.Token.STRING, JsonReader.Token.NUMBER, JsonReader.Token.BOOLEAN -> {
                if (peek() == JsonReader.Token.BOOLEAN) nextBoolean().toString() else nextString()
            }
            else -> {
                skipValue()
                null
            }
        }
    }

    private fun JsonReader.nextDoubleOrNull(): Double? {
        return when (peek()) {
            JsonReader.Token.NULL -> {
                nextNull<Unit>()
                null
            }
            JsonReader.Token.NUMBER -> nextDouble()
            JsonReader.Token.STRING -> nextString().trim().toDoubleOrNull()
            else -> {
                skipValue()
                null
            }
        }
    }
}

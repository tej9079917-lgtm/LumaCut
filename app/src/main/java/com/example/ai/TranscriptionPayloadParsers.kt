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
     * `{"detectedLanguage":"Telugu","segments":[{"startMs":0,"endMs":1800,"text":"..."}]}`
     * Also tolerates markdown fences and legacy `start_ms`/`end_ms` or seconds `start`/`end` keys.
     */
    fun parseGeminiSegmentsJson(rawPayload: String): GeminiParsedPayload {
        val trimmed = rawPayload.trim()
        val hadFences = trimmed.contains("```")
        val cleanJson = AiProviderClient.extractJsonObject(trimmed)
        if (cleanJson.isBlank()) {
            return GeminiParsedPayload(
                detectedLanguage = null,
                segments = emptyList(),
                hadMarkdownFences = hadFences
            )
        }

        var detectedLanguage: String? = null
        val segments = mutableListOf<RawCaptionSegment>()

        val reader = JsonReader.of(Buffer().writeUtf8(cleanJson))
        reader.isLenient = true
        if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
            return GeminiParsedPayload(null, emptyList(), hadFences)
        }
        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "detectedLanguage", "language" -> {
                    detectedLanguage = reader.nextStringOrNull()?.trim()?.ifEmpty { null }
                }
                "segments" -> {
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

        return GeminiParsedPayload(
            detectedLanguage = detectedLanguage,
            segments = segments,
            hadMarkdownFences = hadFences
        )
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

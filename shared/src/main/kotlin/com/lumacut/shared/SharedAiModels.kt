package com.lumacut.shared

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Shared 3-mode output selection for multilingual AI Auto-Captions across Android & Windows Desktop:
 * 1. NATIVE_SCRIPT — keeps the spoken audio language in its native writing system (e.g., Telugu తెలుగు, Hindi देवनागरी).
 * 2. ROMANIZED_ENGLISH — writes the exact spoken words in English/Latin letters matching the audio language's pronunciation
 *    (e.g., Telugu "నేను వీడియో ఎడిట్ చేస్తున్నాను" -> "Nenu video edit chestunnanu", Hindi -> "Main video edit kar raha hoon").
 * 3. TRANSLATE_ENGLISH — translates the spoken meaning into natural English subtitles (or another target language).
 */
enum class SharedCaptionOutputMode(
    val shortLabel: String,
    val description: String
) {
    NATIVE_SCRIPT(
        shortLabel = "Native Language",
        description = "Transcribe in the spoken audio's native script (e.g. हिंदी, తెలుగు, தமிழ், English)."
    ),
    ROMANIZED_ENGLISH(
        shortLabel = "English Pronunciation",
        description = "English letters matching exact spoken audio pronunciation (e.g. Hinglish / Tenglish)."
    ),
    TRANSLATE_ENGLISH(
        shortLabel = "Translate to English",
        description = "Translate spoken audio from any language into natural English captions."
    )
}

data class SharedAiLanguageOption(
    val displayName: String,
    val nativeLabel: String,
    val isoCode: String? // null = Auto-Detect
)

object SharedAiLanguages {
    val all: List<SharedAiLanguageOption> = listOf(
        SharedAiLanguageOption("Auto-Detect", "Auto", null),
        SharedAiLanguageOption("Hindi", "हिन्दी", "hi"),
        SharedAiLanguageOption("Telugu", "తెలుగు", "te"),
        SharedAiLanguageOption("Tamil", "தமிழ்", "ta"),
        SharedAiLanguageOption("Kannada", "ಕನ್ನಡ", "kn"),
        SharedAiLanguageOption("Malayalam", "മലയാളം", "ml"),
        SharedAiLanguageOption("Bengali", "বাংলা", "bn"),
        SharedAiLanguageOption("Marathi", "मराठी", "mr"),
        SharedAiLanguageOption("Gujarati", "ગુજરાતી", "gu"),
        SharedAiLanguageOption("Punjabi", "ਪੰਜਾਬੀ", "pa"),
        SharedAiLanguageOption("Urdu", "اردو", "ur"),
        SharedAiLanguageOption("English", "English", "en"),
        SharedAiLanguageOption("Spanish", "Español", "es"),
        SharedAiLanguageOption("French", "Français", "fr"),
        SharedAiLanguageOption("German", "Deutsch", "de"),
        SharedAiLanguageOption("Japanese", "日本語", "ja"),
        SharedAiLanguageOption("Korean", "한국어", "ko"),
        SharedAiLanguageOption("Arabic", "العربية", "ar"),
        SharedAiLanguageOption("Portuguese", "Português", "pt"),
        SharedAiLanguageOption("Mandarin", "中文", "zh")
    )

    fun isoForDisplayName(name: String): String? =
        all.firstOrNull { it.displayName.equals(name, ignoreCase = true) }?.isoCode
}

data class SharedCaptionSegment(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

enum class SharedAiProvider(
    val displayName: String,
    val shortBadge: String,
    val keyHint: String,
    val signupUrl: String,
    val supportsCaptions: Boolean,
    val supportsTts: Boolean
) {
    GEMINI(
        displayName = "Google Gemini",
        shortBadge = "Gemini",
        keyHint = "AIzaSy...",
        signupUrl = "https://aistudio.google.com/apikey",
        supportsCaptions = true,
        supportsTts = true
    ),
    OPENAI(
        displayName = "OpenAI",
        shortBadge = "OpenAI",
        keyHint = "sk-...",
        signupUrl = "https://platform.openai.com/api-keys",
        supportsCaptions = true,
        supportsTts = true
    ),
    ELEVENLABS(
        displayName = "ElevenLabs",
        shortBadge = "ElevenLabs",
        keyHint = "sk_...",
        signupUrl = "https://elevenlabs.io/app/settings/api-keys",
        supportsCaptions = false,
        supportsTts = true
    )
}

object SharedAiPromptAndCodec {

    fun buildAudioCaptionPrompt(
        sourceLanguageHint: String,
        outputMode: SharedCaptionOutputMode,
        durationMs: Long,
        maxWordsPerLine: Int = 6
    ): String {
        val langLine = if (sourceLanguageHint.isBlank() || sourceLanguageHint.startsWith("Auto", ignoreCase = true)) {
            "Automatically detect the spoken language(s) in the audio."
        } else {
            "The primary spoken language in this audio is $sourceLanguageHint."
        }

        val modeInstruction = when (outputMode) {
            SharedCaptionOutputMode.NATIVE_SCRIPT ->
                "Write every caption strictly in the spoken language's NATIVE script (for example Hindi in देवनागरी, Telugu in తెలుగు, Tamil in தமிழ், English in English). Do NOT translate."
            SharedCaptionOutputMode.ROMANIZED_ENGLISH ->
                "Write every caption in ENGLISH / LATIN LETTERS representing the EXACT SPOKEN PRONUNCIATION of the audio language (phonetic transliteration, such as Tenglish/Hinglish/Tanglish/Romaji). Example: if Telugu audio says 'నేను వీడియో ఎడిట్ చేస్తున్నాను', output 'Nenu video edit chestunnanu'; if Hindi audio says 'मैं वीडियो एडिट कर रहा हूँ', output 'Main video edit kar raha hoon'. Do NOT translate the meaning to English—preserve the original spoken words spelled naturally in English letters."
            SharedCaptionOutputMode.TRANSLATE_ENGLISH ->
                "Listen to the spoken audio in any language and TRANSLATE its meaning into clear, natural, idiomatic ENGLISH captions."
        }

        return """
            You are a precise multilingual subtitle engine for a video editor.
            $langLine
            Total audio clip duration is ${durationMs.coerceAtLeast(500L)} milliseconds.
            $modeInstruction
            Split speech into concise subtitle chunks of up to $maxWordsPerLine words each with accurate millisecond timestamps within [0, $durationMs].
            Return ONLY a valid JSON array with no markdown or extra commentary, using this exact schema:
            [{"startMs": 0, "endMs": 2100, "text": "Caption text here"}]
        """.trimIndent()
    }

    fun buildTextTransformPrompt(
        outputMode: SharedCaptionOutputMode,
        sourceLanguageHint: String
    ): String = when (outputMode) {
        SharedCaptionOutputMode.NATIVE_SCRIPT ->
            "Keep each subtitle in its native spoken script ($sourceLanguageHint). Return ONLY a JSON array of strings matching the exact input length."
        SharedCaptionOutputMode.ROMANIZED_ENGLISH ->
            "Convert each subtitle line into natural Romanized English letters matching its exact spoken pronunciation (e.g., Hinglish/Tenglish/Tanglish/Romaji). Do NOT translate the meaning to English. Return ONLY a JSON array of strings matching the exact input length."
        SharedCaptionOutputMode.TRANSLATE_ENGLISH ->
            "Translate each subtitle line into natural, concise English captions. Return ONLY a JSON array of strings matching the exact input length."
    }

    /**
     * Parses a JSON array of caption objects:
     * `[{"startMs":0,"endMs":1800,"text":"Hello"}]`
     * Tolerates surrounding markdown code fences and gracefully clamps timestamps.
     */
    fun parseCaptionSegmentsJson(
        rawResponse: String,
        clipOffsetMs: Long = 0L,
        maxDurationMs: Long = 600_000L
    ): List<SharedCaptionSegment> {
        val cleaned = stripMarkdownFences(rawResponse)
        val startBracket = cleaned.indexOf('[')
        val endBracket = cleaned.lastIndexOf(']')
        if (startBracket < 0 || endBracket <= startBracket) return emptyList()
        val arrayText = cleaned.substring(startBracket + 1, endBracket)

        val objects = splitTopLevelJsonObjects(arrayText)
        val result = mutableListOf<SharedCaptionSegment>()
        for (obj in objects) {
            val text = extractJsonStringField(obj, "text")?.trim().orEmpty()
            if (text.isBlank()) continue
            val rawStart = extractJsonLongField(obj, "startMs")
                ?: ((extractJsonDoubleField(obj, "start") ?: 0.0) * 1000.0).toLong()
            val rawEnd = extractJsonLongField(obj, "endMs")
                ?: ((extractJsonDoubleField(obj, "end") ?: ((rawStart + 2000L) / 1000.0)) * 1000.0).toLong()
            val clampedStart = rawStart.coerceIn(0L, maxDurationMs)
            val clampedEnd = rawEnd.coerceIn(clampedStart + 350L, maxDurationMs.coerceAtLeast(clampedStart + 350L))
            result.add(
                SharedCaptionSegment(
                    startMs = clipOffsetMs + clampedStart,
                    endMs = clipOffsetMs + clampedEnd,
                    text = text
                )
            )
        }
        return result.sortedBy { it.startMs }
    }

    /**
     * Parses a JSON array of strings: `["Line 1", "Line 2"]`
     */
    fun parseStringArrayJson(rawResponse: String): List<String> {
        val cleaned = stripMarkdownFences(rawResponse)
        val startBracket = cleaned.indexOf('[')
        val endBracket = cleaned.lastIndexOf(']')
        if (startBracket < 0 || endBracket <= startBracket) return emptyList()
        val body = cleaned.substring(startBracket + 1, endBracket)
        val out = mutableListOf<String>()
        var i = 0
        while (i < body.length) {
            while (i < body.length && body[i] != '"') i++
            if (i >= body.length) break
            val (decoded, nextIdx) = readJsonStringLiteral(body, i)
            out.add(decoded)
            i = nextIdx
        }
        return out
    }

    /**
     * Wraps raw 16-bit little-endian PCM bytes (e.g. from Gemini TTS `audio/L16;rate=24000`)
     * into a standard RIFF WAVE file playable by ExoPlayer, FFmpeg, and Windows audio APIs.
     */
    fun wrapPcm16AsWav(pcmData: ByteArray, sampleRate: Int = 24_000, channels: Int = 1): ByteArray {
        val sr = sampleRate.coerceAtLeast(8_000)
        val ch = channels.coerceIn(1, 2)
        val byteRate = sr * ch * 2
        val blockAlign = ch * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(ch.toShort())
            putInt(sr)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        val bos = ByteArrayOutputStream(header.size + pcmData.size)
        bos.write(header)
        bos.write(pcmData)
        return bos.toByteArray()
    }

    fun escapeJsonString(value: String): String = buildString(value.length + 16) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
        append('"')
    }

    private fun stripMarkdownFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutStart = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutStart.removeSuffix("```").trim()
    }

    private fun splitTopLevelJsonObjects(text: String): List<String> {
        val objects = mutableListOf<String>()
        var depth = 0
        var inString = false
        var escaped = false
        var startIdx = -1
        for (i in text.indices) {
            val c = text[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
                continue
            }
            when (c) {
                '"' -> inString = true
                '{' -> {
                    if (depth == 0) startIdx = i
                    depth++
                }
                '}' -> {
                    depth--
                    if (depth == 0 && startIdx >= 0) {
                        objects.add(text.substring(startIdx, i + 1))
                        startIdx = -1
                    }
                }
            }
        }
        return objects
    }

    private fun extractJsonStringField(obj: String, key: String): String? {
        val keyToken = "\"$key\""
        var searchFrom = 0
        while (searchFrom < obj.length) {
            val keyPos = obj.indexOf(keyToken, searchFrom)
            if (keyPos < 0) return null
            var i = keyPos + keyToken.length
            while (i < obj.length && obj[i].isWhitespace()) i++
            if (i < obj.length && obj[i] == ':') {
                i++
                while (i < obj.length && obj[i].isWhitespace()) i++
                if (i < obj.length && obj[i] == '"') {
                    return readJsonStringLiteral(obj, i).first
                }
            }
            searchFrom = keyPos + keyToken.length
        }
        return null
    }

    private fun extractJsonLongField(obj: String, key: String): Long? =
        extractJsonDoubleField(obj, key)?.toLong()

    private fun extractJsonDoubleField(obj: String, key: String): Double? {
        val keyToken = "\"$key\""
        val keyPos = obj.indexOf(keyToken)
        if (keyPos < 0) return null
        var i = keyPos + keyToken.length
        while (i < obj.length && obj[i].isWhitespace()) i++
        if (i >= obj.length || obj[i] != ':') return null
        i++
        while (i < obj.length && obj[i].isWhitespace()) i++
        val start = i
        while (i < obj.length && (obj[i].isDigit() || obj[i] == '.' || obj[i] == '-')) i++
        return obj.substring(start, i).toDoubleOrNull()
    }

    private fun readJsonStringLiteral(src: String, openQuoteIdx: Int): Pair<String, Int> {
        val sb = StringBuilder()
        var i = openQuoteIdx + 1
        while (i < src.length) {
            val c = src[i]
            if (c == '\\' && i + 1 < src.length) {
                val next = src[i + 1]
                when (next) {
                    '"' -> { sb.append('"'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '/' -> { sb.append('/'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'u' -> {
                        if (i + 5 < src.length) {
                            val code = src.substring(i + 2, i + 6).toIntOrNull(16)
                            if (code != null) sb.append(code.toChar())
                            i += 6
                        } else {
                            i += 2
                        }
                    }
                    else -> { sb.append(next); i += 2 }
                }
            } else if (c == '"') {
                return sb.toString() to (i + 1)
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString() to src.length
    }
}

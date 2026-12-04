package com.lumacut.desktop.ai

import com.lumacut.desktop.media.DesktopMediaEngine
import com.lumacut.shared.SharedAiLanguages
import com.lumacut.shared.SharedAiPromptAndCodec
import com.lumacut.shared.SharedAiProvider
import com.lumacut.shared.SharedCaptionOutputMode
import com.lumacut.shared.SharedCaptionSegment
import com.lumacut.shared.SharedVideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.util.Base64
import java.util.Locale
import java.util.UUID

data class DesktopTtsVoiceOption(
    val id: String,
    val label: String,
    val provider: SharedAiProvider
)

/**
 * Windows Desktop AI engine powered by user-entered API keys (Gemini, OpenAI, ElevenLabs)
 * using Java 17's built-in HttpClient + FFmpeg audio extraction.
 *
 * Supports:
 * 1. Live API key verification for Gemini, OpenAI, and ElevenLabs.
 * 2. Multilingual Auto-Captions in 3 modes:
 *    - Native Audio Language script
 *    - Romanized English (exact audio pronunciation in English letters, e.g. Hinglish / Tenglish)
 *    - Translated to English
 * 3. Neural Text-to-Speech (ElevenLabs Multilingual v2, OpenAI tts-1-hd, Gemini 2.5 Flash TTS).
 */
object DesktopAiServices {

    private const val GEMINI_CAPTION_MODEL = "gemini-2.5-flash"
    private const val GEMINI_TTS_MODEL = "gemini-2.5-flash-preview-tts"
    private const val OPENAI_WHISPER_MODEL = "whisper-1"
    private const val OPENAI_CHAT_MODEL = "gpt-4o-mini"

    private val httpClient: HttpClient by lazy {
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(25))
            .build()
    }

    val voicesByProvider: Map<SharedAiProvider, List<DesktopTtsVoiceOption>> = mapOf(
        SharedAiProvider.ELEVENLABS to listOf(
            DesktopTtsVoiceOption("21m00Tcm4TlvDq8ikWAM", "Rachel (Calm Studio)", SharedAiProvider.ELEVENLABS),
            DesktopTtsVoiceOption("pNInz6obpgDQGcFmaJgB", "Adam (Deep Narrator)", SharedAiProvider.ELEVENLABS),
            DesktopTtsVoiceOption("EXAVITQu4vr4xnSDxMaL", "Bella (Warm Creator)", SharedAiProvider.ELEVENLABS)
        ),
        SharedAiProvider.OPENAI to listOf(
            DesktopTtsVoiceOption("nova", "Nova (Warm Female)", SharedAiProvider.OPENAI),
            DesktopTtsVoiceOption("alloy", "Alloy (Balanced)", SharedAiProvider.OPENAI),
            DesktopTtsVoiceOption("onyx", "Onyx (Deep Male)", SharedAiProvider.OPENAI),
            DesktopTtsVoiceOption("echo", "Echo (Podcast)", SharedAiProvider.OPENAI),
            DesktopTtsVoiceOption("shimmer", "Shimmer (Energetic)", SharedAiProvider.OPENAI)
        ),
        SharedAiProvider.GEMINI to listOf(
            DesktopTtsVoiceOption("Kore", "Kore (Crisp Studio)", SharedAiProvider.GEMINI),
            DesktopTtsVoiceOption("Puck", "Puck (Upbeat Creator)", SharedAiProvider.GEMINI),
            DesktopTtsVoiceOption("Charon", "Charon (Warm Deep)", SharedAiProvider.GEMINI),
            DesktopTtsVoiceOption("Aoede", "Aoede (Natural Story)", SharedAiProvider.GEMINI)
        )
    )

    suspend fun verifyApiKey(provider: SharedAiProvider, rawKey: String): Result<String> = withContext(Dispatchers.IO) {
        val key = rawKey.trim()
        if (key.length < 10) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid ${provider.shortBadge} API key first."))
        }
        runCatching {
            val request = when (provider) {
                SharedAiProvider.GEMINI -> HttpRequest.newBuilder()
                    .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_CAPTION_MODEL"))
                    .header("x-goog-api-key", key)
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build()

                SharedAiProvider.OPENAI -> HttpRequest.newBuilder()
                    .uri(URI.create("https://api.openai.com/v1/models"))
                    .header("Authorization", "Bearer $key")
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build()

                SharedAiProvider.ELEVENLABS -> HttpRequest.newBuilder()
                    .uri(URI.create("https://api.elevenlabs.io/v1/voices"))
                    .header("xi-api-key", key)
                    .timeout(Duration.ofSeconds(20))
                    .GET()
                    .build()
            }
            val resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
            if (resp.statusCode() in 200..299) {
                "Verified & connected to ${provider.displayName}"
            } else {
                val hint = when (resp.statusCode()) {
                    400, 401, 403 -> "Invalid or unauthorized ${provider.shortBadge} API key (HTTP ${resp.statusCode()})."
                    429 -> "Key accepted, currently rate-limited (HTTP 429)."
                    else -> "${provider.shortBadge} returned HTTP ${resp.statusCode()}."
                }
                throw IllegalStateException(hint)
            }
        }
    }

    /**
     * Extracts audio from [clip] using FFmpeg and transcribes / transliterates / translates it
     * using the chosen provider (`GEMINI` or `OPENAI`).
     */
    suspend fun generateAutoCaptions(
        mediaEngine: DesktopMediaEngine,
        clip: SharedVideoClip,
        clipTimelineStartMs: Long,
        provider: SharedAiProvider,
        apiKey: String,
        sourceLanguage: String,
        outputMode: SharedCaptionOutputMode
    ): Result<List<SharedCaptionSegment>> = withContext(Dispatchers.IO) {
        if (!mediaEngine.availability.isAvailable) {
            return@withContext Result.failure(IllegalStateException("FFmpeg is required to extract clip audio for Auto-Captions."))
        }
        val audioBytes = extractClipAudioMp3(mediaEngine, clip)
            ?: return@withContext Result.failure(IllegalStateException("Could not extract audio from '${clip.displayName}'. Check that the clip contains an audio stream."))

        when (provider) {
            SharedAiProvider.GEMINI -> transcribeWithGemini(
                apiKey = apiKey,
                audioBytes = audioBytes,
                clipTimelineStartMs = clipTimelineStartMs,
                clipDurationMs = clip.durationMs,
                sourceLanguage = sourceLanguage,
                outputMode = outputMode
            )
            SharedAiProvider.OPENAI -> transcribeWithOpenAi(
                apiKey = apiKey,
                audioBytes = audioBytes,
                clipTimelineStartMs = clipTimelineStartMs,
                clipDurationMs = clip.durationMs,
                sourceLanguage = sourceLanguage,
                outputMode = outputMode
            )
            SharedAiProvider.ELEVENLABS -> Result.failure(
                IllegalArgumentException("Select Gemini or OpenAI as your Auto-Captions provider.")
            )
        }
    }

    /**
     * Synthesizes multilingual Text-to-Speech using ElevenLabs, OpenAI, or Gemini TTS
     * and writes the resulting audio file into ~/.lumacut/tts_audio/.
     */
    suspend fun synthesizeSpeech(
        provider: SharedAiProvider,
        apiKey: String,
        text: String,
        voiceId: String,
        speed: Float = 1.0f,
        outputDir: File = defaultTtsDir()
    ): Result<File> = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter narration text first."))
        }
        outputDir.mkdirs()

        runCatching {
            when (provider) {
                SharedAiProvider.ELEVENLABS -> {
                    val safeVoice = voiceId.ifBlank { "21m00Tcm4TlvDq8ikWAM" }
                    val body = """
                        {
                          "text": ${SharedAiPromptAndCodec.escapeJsonString(clean)},
                          "model_id": "eleven_multilingual_v2",
                          "voice_settings": {
                            "stability": 0.5,
                            "similarity_boost": 0.78,
                            "speed": ${String.format(Locale.US, "%.2f", speed.coerceIn(0.7f, 1.2f))}
                          }
                        }
                    """.trimIndent()
                    val req = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.elevenlabs.io/v1/text-to-speech/$safeVoice"))
                        .header("xi-api-key", apiKey)
                        .header("Content-Type", "application/json")
                        .header("Accept", "audio/mpeg")
                        .timeout(Duration.ofSeconds(60))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build()
                    val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray())
                    if (resp.statusCode() !in 200..299 || resp.body().size < 256) {
                        throw IllegalStateException("ElevenLabs TTS failed (HTTP ${resp.statusCode()}).")
                    }
                    val out = File(outputDir, "tts_elevenlabs_${System.currentTimeMillis()}.mp3")
                    out.writeBytes(resp.body())
                    out
                }

                SharedAiProvider.OPENAI -> {
                    val safeVoice = voiceId.ifBlank { "nova" }
                    val body = """
                        {
                          "model": "tts-1-hd",
                          "voice": ${SharedAiPromptAndCodec.escapeJsonString(safeVoice)},
                          "input": ${SharedAiPromptAndCodec.escapeJsonString(clean)},
                          "speed": ${String.format(Locale.US, "%.2f", speed.coerceIn(0.5f, 2.0f))},
                          "response_format": "mp3"
                        }
                    """.trimIndent()
                    val req = HttpRequest.newBuilder()
                        .uri(URI.create("https://api.openai.com/v1/audio/speech"))
                        .header("Authorization", "Bearer $apiKey")
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(60))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build()
                    val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray())
                    if (resp.statusCode() !in 200..299 || resp.body().size < 256) {
                        throw IllegalStateException("OpenAI TTS failed (HTTP ${resp.statusCode()}).")
                    }
                    val out = File(outputDir, "tts_openai_${System.currentTimeMillis()}.mp3")
                    out.writeBytes(resp.body())
                    out
                }

                SharedAiProvider.GEMINI -> {
                    val safeVoice = voiceId.ifBlank { "Kore" }
                    val body = """
                        {
                          "contents": [{"parts": [{"text": ${SharedAiPromptAndCodec.escapeJsonString(clean)}}]}],
                          "generationConfig": {
                            "responseModalities": ["AUDIO"],
                            "speechConfig": {
                              "voiceConfig": {
                                "prebuiltVoiceConfig": {
                                  "voiceName": ${SharedAiPromptAndCodec.escapeJsonString(safeVoice)}
                                }
                              }
                            }
                          }
                        }
                    """.trimIndent()
                    val req = HttpRequest.newBuilder()
                        .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_TTS_MODEL:generateContent"))
                        .header("x-goog-api-key", apiKey)
                        .header("Content-Type", "application/json")
                        .timeout(Duration.ofSeconds(60))
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build()
                    val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
                    if (resp.statusCode() !in 200..299) {
                        throw IllegalStateException("Gemini TTS failed (HTTP ${resp.statusCode()}).")
                    }
                    val b64Audio = extractFirstJsonStringValue(resp.body(), "data")
                        ?: throw IllegalStateException("Gemini TTS did not return audio data.")
                    val rawPcm = Base64.getDecoder().decode(b64Audio)
                    val mimeType = extractFirstJsonStringValue(resp.body(), "mimeType").orEmpty()
                    val wavBytes = if (mimeType.contains("wav", ignoreCase = true) || mimeType.contains("mpeg", ignoreCase = true)) {
                        rawPcm
                    } else {
                        val rate = Regex("rate=(\\d+)").find(mimeType)?.groupValues?.get(1)?.toIntOrNull() ?: 24_000
                        SharedAiPromptAndCodec.wrapPcm16AsWav(rawPcm, sampleRate = rate, channels = 1)
                    }
                    val out = File(outputDir, "tts_gemini_${System.currentTimeMillis()}.wav")
                    out.writeBytes(wavBytes)
                    out
                }
            }
        }
    }

    private fun transcribeWithGemini(
        apiKey: String,
        audioBytes: ByteArray,
        clipTimelineStartMs: Long,
        clipDurationMs: Long,
        sourceLanguage: String,
        outputMode: SharedCaptionOutputMode
    ): Result<List<SharedCaptionSegment>> = runCatching {
        val prompt = SharedAiPromptAndCodec.buildAudioCaptionPrompt(
            sourceLanguageHint = sourceLanguage,
            outputMode = outputMode,
            durationMs = clipDurationMs
        )
        val b64Audio = Base64.getEncoder().encodeToString(audioBytes)
        val body = """
            {
              "contents": [{
                "parts": [
                  {"text": ${SharedAiPromptAndCodec.escapeJsonString(prompt)}},
                  {"inline_data": {"mime_type": "audio/mpeg", "data": "$b64Audio"}}
                ]
              }],
              "generationConfig": {"temperature": 0.15}
            }
        """.trimIndent()

        val req = HttpRequest.newBuilder()
            .uri(URI.create("https://generativelanguage.googleapis.com/v1beta/models/$GEMINI_CAPTION_MODEL:generateContent"))
            .header("x-goog-api-key", apiKey)
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(90))
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        if (resp.statusCode() !in 200..299) {
            throw IllegalStateException("Gemini Auto-Captions failed (HTTP ${resp.statusCode()}).")
        }
        val modelText = extractFirstJsonStringValue(resp.body(), "text")
            ?: throw IllegalStateException("Gemini returned an empty response.")
        val segments = SharedAiPromptAndCodec.parseCaptionSegmentsJson(
            rawResponse = modelText,
            clipOffsetMs = clipTimelineStartMs,
            maxDurationMs = clipDurationMs.coerceAtLeast(1_000L)
        )
        if (segments.isEmpty()) {
            throw IllegalStateException("No speech segments detected in this clip.")
        }
        segments
    }

    private fun transcribeWithOpenAi(
        apiKey: String,
        audioBytes: ByteArray,
        clipTimelineStartMs: Long,
        clipDurationMs: Long,
        sourceLanguage: String,
        outputMode: SharedCaptionOutputMode
    ): Result<List<SharedCaptionSegment>> = runCatching {
        val useDirectEnglishTranslate = outputMode == SharedCaptionOutputMode.TRANSLATE_ENGLISH
        val url = if (useDirectEnglishTranslate) {
            "https://api.openai.com/v1/audio/translations"
        } else {
            "https://api.openai.com/v1/audio/transcriptions"
        }

        val boundary = "LumaCutBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val multipart = ByteArrayOutputStream()
        fun addTextField(name: String, value: String) {
            multipart.write("--$boundary\r\n".toByteArray(StandardCharsets.UTF_8))
            multipart.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
            multipart.write("$value\r\n".toByteArray(StandardCharsets.UTF_8))
        }
        addTextField("model", OPENAI_WHISPER_MODEL)
        addTextField("response_format", "verbose_json")
        if (!useDirectEnglishTranslate) {
            SharedAiLanguages.isoForDisplayName(sourceLanguage)?.let { iso ->
                addTextField("language", iso)
            }
        }
        multipart.write("--$boundary\r\n".toByteArray(StandardCharsets.UTF_8))
        multipart.write("Content-Disposition: form-data; name=\"file\"; filename=\"clip_audio.mp3\"\r\n".toByteArray(StandardCharsets.UTF_8))
        multipart.write("Content-Type: audio/mpeg\r\n\r\n".toByteArray(StandardCharsets.UTF_8))
        multipart.write(audioBytes)
        multipart.write("\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8))

        val req = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "multipart/form-data; boundary=$boundary")
            .timeout(Duration.ofSeconds(90))
            .POST(HttpRequest.BodyPublishers.ofByteArray(multipart.toByteArray()))
            .build()
        val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        if (resp.statusCode() !in 200..299) {
            throw IllegalStateException("OpenAI Whisper failed (HTTP ${resp.statusCode()}).")
        }

        val segmentsFieldIdx = resp.body().indexOf("\"segments\"")
        val baseSegments = if (segmentsFieldIdx >= 0) {
            SharedAiPromptAndCodec.parseCaptionSegmentsJson(
                rawResponse = resp.body().substring(segmentsFieldIdx),
                clipOffsetMs = clipTimelineStartMs,
                maxDurationMs = clipDurationMs.coerceAtLeast(1_000L)
            )
        } else {
            val fullText = extractFirstJsonStringValue(resp.body(), "text")?.trim().orEmpty()
            if (fullText.isBlank()) emptyList()
            else listOf(SharedCaptionSegment(clipTimelineStartMs, clipTimelineStartMs + clipDurationMs.coerceAtLeast(1500L), fullText))
        }

        if (baseSegments.isEmpty()) {
            throw IllegalStateException("No speech segments detected by OpenAI Whisper.")
        }

        if (outputMode == SharedCaptionOutputMode.ROMANIZED_ENGLISH) {
            romanizeSegmentsWithOpenAi(apiKey, baseSegments, sourceLanguage)
        } else {
            baseSegments
        }
    }

    private fun romanizeSegmentsWithOpenAi(
        apiKey: String,
        segments: List<SharedCaptionSegment>,
        sourceLanguage: String
    ): List<SharedCaptionSegment> {
        val sysPrompt = SharedAiPromptAndCodec.buildTextTransformPrompt(
            outputMode = SharedCaptionOutputMode.ROMANIZED_ENGLISH,
            sourceLanguageHint = sourceLanguage
        )
        val inputArray = segments.joinToString(prefix = "[", postfix = "]") {
            SharedAiPromptAndCodec.escapeJsonString(it.text)
        }
        val body = """
            {
              "model": "$OPENAI_CHAT_MODEL",
              "temperature": 0.1,
              "messages": [
                {"role": "system", "content": ${SharedAiPromptAndCodec.escapeJsonString(sysPrompt)}},
                {"role": "user", "content": ${SharedAiPromptAndCodec.escapeJsonString(inputArray)}}
              ]
            }
        """.trimIndent()
        val req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/chat/completions"))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .timeout(Duration.ofSeconds(45))
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull()
        if (resp == null || resp.statusCode() !in 200..299) return segments
        val content = extractFirstJsonStringValue(resp.body(), "content") ?: return segments
        val converted = SharedAiPromptAndCodec.parseStringArrayJson(content)
        if (converted.size != segments.size) return segments
        return segments.mapIndexed { idx, seg -> seg.copy(text = converted[idx].ifBlank { seg.text }) }
    }

    private fun extractClipAudioMp3(mediaEngine: DesktopMediaEngine, clip: SharedVideoClip): ByteArray? = runCatching {
        val tmpFile = File.createTempFile("lumacut_cap_audio_", ".mp3")
        try {
            val startSec = String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0)
            val durSec = String.format(Locale.US, "%.3f", clip.trimmedSourceDurationMs.coerceAtMost(180_000L) / 1000.0)
            val cmd = listOf(
                mediaEngine.availability.ffmpegPath,
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-ss", startSec,
                "-t", durSec,
                "-i", clip.filePath,
                "-vn",
                "-ac", "1",
                "-ar", "16000",
                "-b:a", "48k",
                tmpFile.absolutePath
            )
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            proc.inputStream.bufferedReader().readText()
            if (proc.waitFor() == 0 && tmpFile.exists() && tmpFile.length() > 128L) {
                tmpFile.readBytes()
            } else {
                null
            }
        } finally {
            tmpFile.delete()
        }
    }.getOrNull()

    internal fun extractFirstJsonStringValue(json: String, fieldName: String): String? {
        val token = "\"$fieldName\""
        var from = 0
        while (from < json.length) {
            val idx = json.indexOf(token, from)
            if (idx < 0) return null
            var i = idx + token.length
            while (i < json.length && json[i].isWhitespace()) i++
            if (i < json.length && json[i] == ':') {
                i++
                while (i < json.length && json[i].isWhitespace()) i++
                if (i < json.length && json[i] == '"') {
                    val sb = StringBuilder()
                    i++
                    while (i < json.length) {
                        val c = json[i]
                        if (c == '\\' && i + 1 < json.length) {
                            when (val n = json[i + 1]) {
                                '"' -> { sb.append('"'); i += 2 }
                                '\\' -> { sb.append('\\'); i += 2 }
                                '/' -> { sb.append('/'); i += 2 }
                                'n' -> { sb.append('\n'); i += 2 }
                                'r' -> { sb.append('\r'); i += 2 }
                                't' -> { sb.append('\t'); i += 2 }
                                'u' -> {
                                    if (i + 5 < json.length) {
                                        json.substring(i + 2, i + 6).toIntOrNull(16)?.let { sb.append(it.toChar()) }
                                        i += 6
                                    } else i += 2
                                }
                                else -> { sb.append(n); i += 2 }
                            }
                        } else if (c == '"') {
                            return sb.toString()
                        } else {
                            sb.append(c)
                            i++
                        }
                    }
                }
            }
            from = idx + token.length
        }
        return null
    }

    private fun defaultTtsDir(): File {
        val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
        return File(File(home, ".lumacut"), "tts_audio").apply { mkdirs() }
    }
}

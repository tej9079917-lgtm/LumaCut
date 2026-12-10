package com.example.ai

import android.content.Context
import android.util.Base64
import com.example.media.ExtractedAudioPayload
import com.example.media.OfflineLanguageCatalog
import com.example.media.PhoneticTransliterator
import com.example.model.CaptionClip
import com.example.security.AiCaptionProvider
import com.example.security.SecureCredentialStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Multi-provider cloud speech-to-text & multilingual caption engine matching LumaCut Windows parity:
 * 1. LumaCut Built-in Gemini (Firebase AI Logic `gemini-4-hydrogen` -> `gemini-3.5-flash-lite` failover)
 * 2. Personal Gemini Account (user-selected model, default `gemini-3.5-flash-lite`, with HTTP 404 auto-upgrade)
 * 3. OpenAI (`gpt-transcribe` / `gpt-4o-mini-transcribe` / `whisper-1` + `gpt-5-mini` translation)
 * 4. Groq (`whisper-large-v3-turbo` + `llama-3.3-70b-versatile` translation)
 * 5. Anthropic Claude (`claude-sonnet-5-5` for translation & phonetic post-processing)
 * 6. DeepSeek (`deepseek-chat` for translation & phonetic post-processing)
 */
object MultiProviderTranscriptionEngine {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(95, TimeUnit.SECONDS)
            .writeTimeout(95, TimeUnit.SECONDS)
            .build()
    }

    suspend fun transcribe(
        context: Context,
        payload: ExtractedAudioPayload,
        clipStartOnTimelineMs: Long,
        languageHint: String,
        outputMode: CaptionOutputMode = CaptionOutputMode.ORIGINAL_SCRIPT,
        targetOutputLanguage: String = "English"
    ): Result<List<CaptionClip>> {
        val store = SecureCredentialStore.getInstance(context)
        val state = store.aiState.value
        val provider = state.effectiveProviderFor(AiFeatureSlot.CAPTIONS)

        val baseResult = when (provider) {
            AiCaptionProvider.FIREBASE_BUILTIN -> GeminiColoristService.transcribeAudioTrack(
                context = context,
                audioBytes = payload.bytes,
                mimeType = payload.mimeType,
                clipStartOnTimelineMs = clipStartOnTimelineMs,
                clipDurationMs = payload.durationMs,
                languageHint = languageHint,
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )

            AiCaptionProvider.GEMINI_API_KEY -> {
                val key = store.getAiApiKey(AiCaptionProvider.GEMINI_API_KEY)
                    ?: return Result.failure(IllegalStateException("Personal Gemini API key not found. Sign in via AI Setup."))
                val modelId = state.modelIdFor(AiCaptionProvider.GEMINI_API_KEY, isAudioSlot = false)
                transcribeWithPersonalGemini(
                    store = store,
                    apiKey = key,
                    modelId = modelId,
                    payload = payload,
                    clipStartOnTimelineMs = clipStartOnTimelineMs,
                    languageHint = languageHint,
                    outputMode = outputMode,
                    targetOutputLanguage = targetOutputLanguage
                )
            }

            AiCaptionProvider.GROQ_WHISPER -> {
                val key = store.getAiApiKey(AiCaptionProvider.GROQ_WHISPER)
                    ?: return Result.failure(IllegalStateException("Groq API key not found. Sign in via AI Setup."))
                val sttModel = state.modelIdFor(AiCaptionProvider.GROQ_WHISPER, isAudioSlot = true)
                transcribeWithWhisperCompatible(
                    endpointUrl = "https://api.groq.com/openai/v1/audio/transcriptions",
                    apiKey = key,
                    modelName = sttModel,
                    providerLabel = "Groq",
                    payload = payload,
                    clipStartOnTimelineMs = clipStartOnTimelineMs,
                    languageHint = languageHint,
                    outputMode = outputMode,
                    targetOutputLanguage = targetOutputLanguage
                )
            }

            AiCaptionProvider.OPENAI_WHISPER -> {
                val key = store.getAiApiKey(AiCaptionProvider.OPENAI_WHISPER)
                    ?: return Result.failure(IllegalStateException("OpenAI API key not found. Sign in via AI Setup."))
                val sttModel = state.modelIdFor(AiCaptionProvider.OPENAI_WHISPER, isAudioSlot = true)
                transcribeWithWhisperCompatible(
                    endpointUrl = "https://api.openai.com/v1/audio/transcriptions",
                    apiKey = key,
                    modelName = sttModel,
                    providerLabel = "OpenAI",
                    payload = payload,
                    clipStartOnTimelineMs = clipStartOnTimelineMs,
                    languageHint = languageHint,
                    outputMode = outputMode,
                    targetOutputLanguage = targetOutputLanguage
                )
            }

            // Should already be mapped to an audio-capable provider by effectiveProviderFor(CAPTIONS),
            // but guard gracefully just in case.
            AiCaptionProvider.CLAUDE_API_KEY,
            AiCaptionProvider.DEEPSEEK_API_KEY -> GeminiColoristService.transcribeAudioTrack(
                context = context,
                audioBytes = payload.bytes,
                mimeType = payload.mimeType,
                clipStartOnTimelineMs = clipStartOnTimelineMs,
                clipDurationMs = payload.durationMs,
                languageHint = languageHint,
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )
        }

        // For Whisper-based engines (Groq/OpenAI), post-process when user requested Phonetic English
        // or Translation to a non-English target language (or English with gpt-transcribe which lacks /translations).
        val rawCaptions = baseResult.getOrElse { return Result.failure(it) }
        val needsPostTransform = (provider == AiCaptionProvider.GROQ_WHISPER || provider == AiCaptionProvider.OPENAI_WHISPER) &&
            (outputMode == CaptionOutputMode.PHONETIC_ENGLISH || outputMode == CaptionOutputMode.TRANSLATE)

        if (!needsPostTransform) {
            return Result.success(rawCaptions)
        }

        val transformed = transformExistingCaptions(
            context = context,
            captions = rawCaptions,
            outputMode = outputMode,
            targetOutputLanguage = targetOutputLanguage
        )
        return transformed.recover {
            if (outputMode == CaptionOutputMode.PHONETIC_ENGLISH) {
                rawCaptions.map { cap ->
                    cap.copy(text = PhoneticTransliterator.toPhoneticEnglish(cap.text))
                }
            } else {
                rawCaptions
            }
        }
    }

    /**
     * Converts existing captions on the timeline into English Phonetic (Tenglish/Hinglish/etc.)
     * or translates them into [targetOutputLanguage] using the user's routed Translation provider.
     */
    suspend fun transformExistingCaptions(
        context: Context,
        captions: List<CaptionClip>,
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String = "English"
    ): Result<List<CaptionClip>> {
        if (captions.isEmpty()) {
            return Result.failure(IllegalArgumentException("No captions on timeline to convert."))
        }
        if (outputMode == CaptionOutputMode.ORIGINAL_SCRIPT) {
            return Result.success(captions)
        }

        val store = SecureCredentialStore.getInstance(context)
        val state = store.aiState.value
        val provider = state.effectiveProviderFor(AiFeatureSlot.TRANSLATION)

        if (provider == AiCaptionProvider.FIREBASE_BUILTIN) {
            val builtInResult = GeminiColoristService.transformCaptions(
                context = context,
                captions = captions,
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )
            if (builtInResult.isSuccess) return builtInResult
            if (outputMode == CaptionOutputMode.PHONETIC_ENGLISH) {
                return Result.success(
                    captions.map { it.copy(text = PhoneticTransliterator.toPhoneticEnglish(it.text)) }
                )
            }
            return builtInResult
        }

        val key = store.getAiApiKey(provider)
            ?: return if (outputMode == CaptionOutputMode.PHONETIC_ENGLISH) {
                Result.success(captions.map { it.copy(text = PhoneticTransliterator.toPhoneticEnglish(it.text)) })
            } else {
                Result.failure(IllegalStateException("Missing ${provider.shortBadge} API key for caption translation."))
            }

        val modelId = state.modelIdFor(provider, isAudioSlot = false)
        val indexed = captions.mapIndexed { idx, cap -> "$idx: ${cap.text}" }.joinToString("\n")
        val prompt = GeminiColoristService.buildTransformCaptionsPrompt(
            indexedLines = indexed,
            count = captions.size,
            outputMode = outputMode,
            targetOutputLanguage = targetOutputLanguage
        )

        val rawJsonRes = AiProviderClient.generateJsonWithByokProvider(
            provider = provider,
            apiKey = key,
            modelId = modelId,
            prompt = prompt,
            onAutoMigratedModel = { migrated ->
                store.setModelId(provider, migrated, isAudioSlot = false)
            }
        )

        return rawJsonRes.fold(
            onSuccess = { jsonText ->
                parseTransformedCaptionsJson(jsonText, captions)
            },
            onFailure = { err ->
                if (outputMode == CaptionOutputMode.PHONETIC_ENGLISH) {
                    Result.success(
                        captions.map { it.copy(text = PhoneticTransliterator.toPhoneticEnglish(it.text)) }
                    )
                } else {
                    Result.failure(err)
                }
            }
        )
    }

    suspend fun verifyCredentials(
        provider: AiCaptionProvider,
        rawApiKey: String
    ): Result<String> = AiProviderClient.verifyCredentials(provider, rawApiKey)

    suspend fun fetchModels(
        provider: AiCaptionProvider,
        rawApiKey: String,
        isAudioSlot: Boolean = false
    ): Result<List<String>> = AiProviderClient.fetchAvailableModels(provider, rawApiKey, isAudioSlot)

    private suspend fun transcribeWithPersonalGemini(
        store: SecureCredentialStore,
        apiKey: String,
        modelId: String,
        payload: ExtractedAudioPayload,
        clipStartOnTimelineMs: Long,
        languageHint: String,
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String
    ): Result<List<CaptionClip>> = withContext(Dispatchers.IO) {
        val cleanModel = AiModelCatalog.sanitizeModelId(modelId).ifBlank { AiModelCatalog.DEFAULT_GEMINI_MODEL }
        val attempt = executePersonalGeminiAudioCall(
            apiKey = apiKey,
            modelId = cleanModel,
            payload = payload,
            clipStartOnTimelineMs = clipStartOnTimelineMs,
            languageHint = languageHint,
            outputMode = outputMode,
            targetOutputLanguage = targetOutputLanguage
        )
        if (attempt.isSuccess) return@withContext attempt

        val errMsg = attempt.exceptionOrNull()?.message.orEmpty()
        val replacement = if (errMsg.contains("HTTP 404", ignoreCase = true) ||
            errMsg.contains("not found", ignoreCase = true) ||
            errMsg.contains("no longer available", ignoreCase = true)
        ) {
            AiModelCatalog.extractGeminiReplacementModel(errMsg, cleanModel)
        } else null

        if (replacement != null) {
            store.setModelId(AiCaptionProvider.GEMINI_API_KEY, replacement, isAudioSlot = false)
            executePersonalGeminiAudioCall(
                apiKey = apiKey,
                modelId = replacement,
                payload = payload,
                clipStartOnTimelineMs = clipStartOnTimelineMs,
                languageHint = languageHint,
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )
        } else {
            attempt
        }
    }

    private fun executePersonalGeminiAudioCall(
        apiKey: String,
        modelId: String,
        payload: ExtractedAudioPayload,
        clipStartOnTimelineMs: Long,
        languageHint: String,
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String
    ): Result<List<CaptionClip>> {
        return try {
            val langInstruction = if (languageHint.equals("Auto", ignoreCase = true)) {
                "Auto-detect the spoken language (Telugu, Hindi, Tamil, Kannada, Malayalam, English, Spanish, Japanese, Arabic, etc.)."
            } else {
                "The primary spoken language is $languageHint."
            }
            val outputInstruction = GeminiColoristService.buildCaptionOutputPromptInstruction(
                outputMode = outputMode,
                targetOutputLanguage = targetOutputLanguage
            )
            val audioBase64 = Base64.encodeToString(payload.bytes, Base64.NO_WRAP)
            val requestJson = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().apply {
                            put("role", "user")
                            put(
                                "parts",
                                JSONArray()
                                    .put(
                                        JSONObject().put(
                                            "inline_data",
                                            JSONObject()
                                                .put("mime_type", payload.mimeType)
                                                .put("data", audioBase64)
                                        )
                                    )
                                    .put(
                                        JSONObject().put(
                                            "text",
                                            """
                                            Transcribe ALL speech in this audio clip into synced subtitle segments.
                                            $langInstruction
                                            $outputInstruction
                                            Audio duration is approximately ${payload.durationMs} ms.
                                            Return ONLY valid JSON:
                                            {"segments":[{"startMs":0,"endMs":1800,"text":"..."}]}
                                            Keep each segment concise (2 to 8 words). If no speech exists, return {"segments":[]}.
                                            """.trimIndent()
                                        )
                                    )
                            )
                        }
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.1)
                        .put("responseMimeType", "application/json")
                )
            }

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .post(requestJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = AiProviderClient.extractApiError(bodyStr)
                    return Result.failure(
                        IllegalStateException("Personal Gemini ($modelId) HTTP ${resp.code}: ${detail.ifBlank { "check key or quota" }}")
                    )
                }
                val root = JSONObject(bodyStr)
                val textPayload = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.optJSONObject(0)
                    ?.optString("text", "")
                    .orEmpty()
                    .trim()
                if (textPayload.isEmpty()) {
                    return Result.failure(IllegalStateException("Personal Gemini ($modelId) returned an empty response."))
                }
                val cleanJson = AiProviderClient.extractJsonObject(textPayload)
                val parsed = JSONObject(cleanJson)
                val arr = parsed.optJSONArray("segments")
                val segments = mutableListOf<RawCaptionSegment>()
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val line = obj.optString("text", "").trim()
                        if (line.isEmpty()) continue
                        segments += RawCaptionSegment(
                            startMs = obj.optLong("startMs", 0L),
                            endMs = obj.optLong("endMs", 0L),
                            text = line
                        )
                    }
                }
                if (segments.isEmpty()) {
                    return Result.failure(IllegalStateException("No speech detected in audio clip."))
                }
                val clips = CaptionSegmentNormalizer.normalize(
                    rawSegments = segments,
                    timelineOffsetMs = clipStartOnTimelineMs,
                    clipDurationMs = payload.durationMs
                )
                Result.success(clips)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Personal Gemini transcription failed: ${e.localizedMessage ?: "network error"}"))
        }
    }

    private suspend fun transcribeWithWhisperCompatible(
        endpointUrl: String,
        apiKey: String,
        modelName: String,
        providerLabel: String,
        payload: ExtractedAudioPayload,
        clipStartOnTimelineMs: Long,
        languageHint: String,
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String
    ): Result<List<CaptionClip>> = withContext(Dispatchers.IO) {
        try {
            val cleanModel = modelName.trim().ifBlank { AiModelCatalog.DEFAULT_OPENAI_STT_MODEL }
            val supportsVerboseJson = cleanModel.startsWith("whisper", ignoreCase = true)
            val responseFormat = if (supportsVerboseJson) "verbose_json" else "json"

            val multipartBuilder = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "file",
                    "clip.${payload.fileExtension}",
                    payload.bytes.toRequestBody(payload.mimeType.toMediaType())
                )
                .addFormDataPart("model", cleanModel)
                .addFormDataPart("response_format", responseFormat)

            val isoCode = OfflineLanguageCatalog.languages
                .firstOrNull { it.displayName.equals(languageHint, ignoreCase = true) }
                ?.iso6391
            if (!isoCode.isNullOrBlank()) {
                multipartBuilder.addFormDataPart("language", isoCode)
            }

            // Whisper-1/Groq supports direct /audio/translations when translating to English
            val isDirectEnglishTranslation = supportsVerboseJson &&
                outputMode == CaptionOutputMode.TRANSLATE &&
                targetOutputLanguage.equals("English", ignoreCase = true)
            val resolvedUrl = if (isDirectEnglishTranslation) {
                endpointUrl.replace("/audio/transcriptions", "/audio/translations")
            } else {
                endpointUrl
            }

            val req = Request.Builder()
                .url(resolvedUrl)
                .addHeader("Authorization", "Bearer $apiKey")
                .post(multipartBuilder.build())
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = AiProviderClient.extractApiError(bodyStr)
                    return@withContext Result.failure(
                        IllegalStateException("$providerLabel ($cleanModel) HTTP ${resp.code}: ${detail.ifBlank { "check key & model" }}")
                    )
                }
                val root = JSONObject(bodyStr)
                val segArr = root.optJSONArray("segments")
                val rawSegments = mutableListOf<RawCaptionSegment>()
                if (segArr != null && segArr.length() > 0) {
                    for (i in 0 until segArr.length()) {
                        val obj = segArr.optJSONObject(i) ?: continue
                        val txt = obj.optString("text", "").trim()
                        if (txt.isEmpty()) continue
                        val startMs = (obj.optDouble("start", 0.0) * 1000.0).toLong()
                        val endMs = (obj.optDouble("end", 0.0) * 1000.0).toLong()
                        rawSegments += RawCaptionSegment(startMs, endMs, txt)
                    }
                } else {
                    val fullText = root.optString("text", "").trim()
                    if (fullText.isNotEmpty()) {
                        // Split long transcript into clean timed chunks when model returns flat json
                        val words = fullText.split(Regex("\\s+")).filter { it.isNotBlank() }
                        val chunkSize = 6
                        val chunks = words.chunked(chunkSize).map { it.joinToString(" ") }
                        val durPerChunk = (payload.durationMs.coerceAtLeast(1500L) / chunks.size.coerceAtLeast(1)).coerceAtLeast(900L)
                        chunks.forEachIndexed { idx, line ->
                            val s = idx * durPerChunk
                            val e = ((idx + 1) * durPerChunk).coerceAtMost(payload.durationMs.coerceAtLeast(s + 800L))
                            rawSegments += RawCaptionSegment(s, e, line)
                        }
                    }
                }

                if (rawSegments.isEmpty()) {
                    return@withContext Result.failure(IllegalStateException("$providerLabel detected no speech in this clip."))
                }
                val clips = CaptionSegmentNormalizer.normalize(
                    rawSegments = rawSegments,
                    timelineOffsetMs = clipStartOnTimelineMs,
                    clipDurationMs = payload.durationMs
                )
                Result.success(clips)
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("$providerLabel transcription failed: ${e.localizedMessage ?: "network error"}"))
        }
    }

    private fun parseTransformedCaptionsJson(
        rawJson: String,
        original: List<CaptionClip>
    ): Result<List<CaptionClip>> = runCatching {
        val parsed = JSONObject(AiProviderClient.extractJsonObject(rawJson))
        val arr = parsed.optJSONArray("lines")
        val byIndex = mutableMapOf<Int, String>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val idx = obj.optInt("index", -1)
                val txt = obj.optString("text", "").trim()
                if (idx in original.indices && txt.isNotEmpty()) {
                    byIndex[idx] = txt
                }
            }
        }
        if (byIndex.isEmpty()) {
            throw IllegalStateException("AI did not return converted caption lines.")
        }
        original.mapIndexed { idx, cap -> cap.copy(text = byIndex[idx] ?: cap.text) }
    }
}

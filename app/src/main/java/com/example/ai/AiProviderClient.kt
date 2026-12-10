package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import com.example.security.AiCaptionProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Unified BYOK REST client for Personal Gemini, OpenAI, Anthropic Claude, DeepSeek, and Groq.
 * Supports live model discovery (`Fetch Models`), key verification, multimodal image+JSON
 * generation, and automatic Gemini HTTP 404 self-healing retry.
 */
object AiProviderClient {

    private const val ANTHROPIC_VERSION = "2023-06-01"

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Queries the provider's official models endpoint and returns active model IDs suitable
     * for either chat/creative JSON (`isAudioSlot = false`) or audio transcription (`isAudioSlot = true`).
     */
    suspend fun fetchAvailableModels(
        provider: AiCaptionProvider,
        rawApiKey: String,
        isAudioSlot: Boolean = false
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        if (provider == AiCaptionProvider.FIREBASE_BUILTIN) {
            return@withContext Result.success(AiModelCatalog.presetsFor(provider, isAudioSlot))
        }
        val key = rawApiKey.trim()
        if (key.length < 8) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid ${provider.shortBadge} API key first."))
        }

        try {
            val request = when (provider) {
                AiCaptionProvider.GEMINI_API_KEY -> Request.Builder()
                    .url("https://generativelanguage.googleapis.com/v1beta/models?pageSize=200")
                    .addHeader("x-goog-api-key", key)
                    .get()
                    .build()

                AiCaptionProvider.OPENAI_WHISPER -> Request.Builder()
                    .url("https://api.openai.com/v1/models")
                    .addHeader("Authorization", "Bearer $key")
                    .get()
                    .build()

                AiCaptionProvider.CLAUDE_API_KEY -> Request.Builder()
                    .url("https://api.anthropic.com/v1/models?limit=100")
                    .addHeader("x-api-key", key)
                    .addHeader("anthropic-version", ANTHROPIC_VERSION)
                    .get()
                    .build()

                AiCaptionProvider.DEEPSEEK_API_KEY -> Request.Builder()
                    .url("https://api.deepseek.com/models")
                    .addHeader("Authorization", "Bearer $key")
                    .get()
                    .build()

                AiCaptionProvider.GROQ_WHISPER -> Request.Builder()
                    .url("https://api.groq.com/openai/v1/models")
                    .addHeader("Authorization", "Bearer $key")
                    .get()
                    .build()

                AiCaptionProvider.FIREBASE_BUILTIN -> return@withContext Result.success(
                    AiModelCatalog.presetsFor(provider, isAudioSlot)
                )
            }

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = extractApiError(bodyStr)
                    val msg = when (resp.code) {
                        401, 403 -> "Invalid or unauthorized ${provider.shortBadge} API key (HTTP ${resp.code})."
                        429 -> "${provider.shortBadge} key is valid, but currently rate-limited (HTTP 429)."
                        else -> "${provider.shortBadge} returned HTTP ${resp.code}${if (detail.isNotBlank()) ": $detail" else ""}"
                    }
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val parsed = parseModelsList(provider, bodyStr, isAudioSlot)
                val finalModels = if (parsed.isNotEmpty()) {
                    parsed
                } else {
                    AiModelCatalog.presetsFor(provider, isAudioSlot)
                }
                Result.success(finalModels)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Network error contacting ${provider.shortBadge}: ${e.localizedMessage ?: "check internet"}")
            )
        }
    }

    /**
     * Verifies a user-supplied API key against the provider's live models endpoint without
     * relying on any single hardcoded model ID.
     */
    suspend fun verifyCredentials(
        provider: AiCaptionProvider,
        rawApiKey: String
    ): Result<String> {
        if (provider == AiCaptionProvider.FIREBASE_BUILTIN) {
            return Result.success("LumaCut Built-in Gemini is ready.")
        }
        val fetched = fetchAvailableModels(provider, rawApiKey, isAudioSlot = false)
        return fetched.map { models ->
            "Verified ${provider.shortBadge} (${models.size} models available)"
        }
    }

    /**
     * Runs a structured JSON text (or optional image+text) request against the selected BYOK provider.
     * For Personal Gemini, automatically retries once on HTTP 404 deprecation with the suggested
     * replacement model and invokes [onAutoMigratedModel] so the preference updates seamlessly.
     */
    suspend fun generateJsonWithByokProvider(
        provider: AiCaptionProvider,
        apiKey: String,
        modelId: String,
        prompt: String,
        imageBitmap: Bitmap? = null,
        onAutoMigratedModel: ((String) -> Unit)? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Missing ${provider.shortBadge} API key."))
        }
        val cleanModel = AiModelCatalog.sanitizeModelId(modelId)
            .ifBlank { AiModelCatalog.defaultModelFor(provider, isAudioSlot = false) }

        return@withContext when (provider) {
            AiCaptionProvider.GEMINI_API_KEY -> {
                val first = callGeminiJson(cleanKey, cleanModel, prompt, imageBitmap)
                if (first.isSuccess) {
                    first
                } else {
                    val errMsg = first.exceptionOrNull()?.message.orEmpty()
                    val replacement = if (errMsg.contains("HTTP 404", ignoreCase = true) ||
                        errMsg.contains("not found", ignoreCase = true) ||
                        errMsg.contains("no longer available", ignoreCase = true)
                    ) {
                        AiModelCatalog.extractGeminiReplacementModel(errMsg, cleanModel)
                    } else null

                    if (replacement != null) {
                        onAutoMigratedModel?.invoke(replacement)
                        callGeminiJson(cleanKey, replacement, prompt, imageBitmap)
                    } else {
                        first
                    }
                }
            }

            AiCaptionProvider.OPENAI_WHISPER -> callOpenAiCompatibleJson(
                endpoint = "https://api.openai.com/v1/chat/completions",
                providerLabel = "OpenAI",
                apiKey = cleanKey,
                modelId = cleanModel,
                prompt = prompt,
                imageBitmap = imageBitmap,
                supportsVision = true
            )

            AiCaptionProvider.DEEPSEEK_API_KEY -> callOpenAiCompatibleJson(
                endpoint = "https://api.deepseek.com/v1/chat/completions",
                providerLabel = "DeepSeek",
                apiKey = cleanKey,
                modelId = cleanModel,
                prompt = prompt,
                imageBitmap = null,
                supportsVision = false
            )

            AiCaptionProvider.GROQ_WHISPER -> callOpenAiCompatibleJson(
                endpoint = "https://api.groq.com/openai/v1/chat/completions",
                providerLabel = "Groq",
                apiKey = cleanKey,
                modelId = cleanModel,
                prompt = prompt,
                imageBitmap = null,
                supportsVision = false
            )

            AiCaptionProvider.CLAUDE_API_KEY -> callClaudeJson(
                apiKey = cleanKey,
                modelId = cleanModel,
                prompt = prompt,
                imageBitmap = imageBitmap
            )

            AiCaptionProvider.FIREBASE_BUILTIN -> Result.failure(
                IllegalStateException("Built-in Firebase Gemini must be routed via GeminiColoristService.")
            )
        }
    }

    private fun callGeminiJson(
        apiKey: String,
        modelId: String,
        prompt: String,
        imageBitmap: Bitmap?
    ): Result<String> {
        return try {
            val parts = JSONArray()
            if (imageBitmap != null) {
                val jpegB64 = bitmapToJpegBase64(imageBitmap)
                if (jpegB64 != null) {
                    parts.put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", jpegB64)
                        )
                    )
                }
            }
            parts.put(JSONObject().put("text", prompt))

            val payload = JSONObject()
                .put(
                    "contents",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", parts)
                    )
                )
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.35)
                        .put("responseMimeType", "application/json")
                )

            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
                .addHeader("x-goog-api-key", apiKey)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = extractApiError(bodyStr)
                    return Result.failure(
                        IllegalStateException("Gemini ($modelId) HTTP ${resp.code}: ${detail.ifBlank { "request failed" }}")
                    )
                }
                val root = JSONObject(bodyStr)
                val outText = root.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")
                    ?.let { arr ->
                        buildString {
                            for (i in 0 until arr.length()) {
                                val t = arr.optJSONObject(i)?.optString("text", "").orEmpty()
                                if (t.isNotEmpty()) append(t)
                            }
                        }
                    }
                    .orEmpty()
                    .trim()
                if (outText.isEmpty()) {
                    Result.failure(IllegalStateException("Gemini ($modelId) returned an empty response."))
                } else {
                    Result.success(extractJsonObject(outText))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Gemini request failed: ${e.localizedMessage ?: "network error"}"))
        }
    }

    private fun callOpenAiCompatibleJson(
        endpoint: String,
        providerLabel: String,
        apiKey: String,
        modelId: String,
        prompt: String,
        imageBitmap: Bitmap?,
        supportsVision: Boolean
    ): Result<String> {
        return try {
            val userMessage = JSONObject().put("role", "user")
            val jpegB64 = if (supportsVision && imageBitmap != null) bitmapToJpegBase64(imageBitmap) else null
            if (jpegB64 != null) {
                userMessage.put(
                    "content",
                    JSONArray()
                        .put(JSONObject().put("type", "text").put("text", prompt))
                        .put(
                            JSONObject()
                                .put("type", "image_url")
                                .put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$jpegB64"))
                        )
                )
            } else {
                userMessage.put("content", prompt)
            }

            val payload = JSONObject()
                .put("model", modelId)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("role", "system")
                                .put("content", "You are LumaCut Studio's expert video editor AI. Return strictly valid JSON matching the requested schema with no markdown code fences.")
                        )
                        .put(userMessage)
                )

            // Reasoning models (e.g. deepseek-reasoner / o-series) can reject temperature/response_format
            val lowerModel = modelId.lowercase()
            if (!lowerModel.contains("reasoner") && !lowerModel.startsWith("o1") && !lowerModel.startsWith("o3")) {
                payload.put("response_format", JSONObject().put("type", "json_object"))
                if (!lowerModel.startsWith("gpt-5")) {
                    payload.put("temperature", 0.35)
                }
            }

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $apiKey")
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = extractApiError(bodyStr)
                    return Result.failure(
                        IllegalStateException("$providerLabel ($modelId) HTTP ${resp.code}: ${detail.ifBlank { "request failed" }}")
                    )
                }
                val root = JSONObject(bodyStr)
                val content = root.optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content", "")
                    .orEmpty()
                    .trim()
                if (content.isEmpty()) {
                    Result.failure(IllegalStateException("$providerLabel ($modelId) returned an empty response."))
                } else {
                    Result.success(extractJsonObject(content))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("$providerLabel request failed: ${e.localizedMessage ?: "network error"}"))
        }
    }

    private fun callClaudeJson(
        apiKey: String,
        modelId: String,
        prompt: String,
        imageBitmap: Bitmap?
    ): Result<String> {
        return try {
            val contentBlocks = JSONArray()
            if (imageBitmap != null) {
                val jpegB64 = bitmapToJpegBase64(imageBitmap)
                if (jpegB64 != null) {
                    contentBlocks.put(
                        JSONObject()
                            .put("type", "image")
                            .put(
                                "source",
                                JSONObject()
                                    .put("type", "base64")
                                    .put("media_type", "image/jpeg")
                                    .put("data", jpegB64)
                            )
                    )
                }
            }
            contentBlocks.put(JSONObject().put("type", "text").put("text", prompt))

            val payload = JSONObject()
                .put("model", modelId)
                .put("max_tokens", 4096)
                .put(
                    "system",
                    "You are LumaCut Studio's expert video editor AI. Return strictly a single valid JSON object matching the requested fields, with no markdown fences or extra prose."
                )
                .put(
                    "messages",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("content", contentBlocks)
                    )
                )

            val request = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .addHeader("x-api-key", apiKey)
                .addHeader("anthropic-version", ANTHROPIC_VERSION)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { resp ->
                val bodyStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val detail = extractApiError(bodyStr)
                    return Result.failure(
                        IllegalStateException("Claude ($modelId) HTTP ${resp.code}: ${detail.ifBlank { "request failed" }}")
                    )
                }
                val root = JSONObject(bodyStr)
                val arr = root.optJSONArray("content")
                val text = buildString {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val block = arr.optJSONObject(i) ?: continue
                            if (block.optString("type") == "text") {
                                append(block.optString("text", ""))
                            }
                        }
                    }
                }.trim()
                if (text.isEmpty()) {
                    Result.failure(IllegalStateException("Claude ($modelId) returned an empty response."))
                } else {
                    Result.success(extractJsonObject(text))
                }
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Claude request failed: ${e.localizedMessage ?: "network error"}"))
        }
    }

    internal fun parseModelsList(
        provider: AiCaptionProvider,
        bodyStr: String,
        isAudioSlot: Boolean
    ): List<String> {
        val root = runCatching { JSONObject(bodyStr) }.getOrNull() ?: return emptyList()
        return when (provider) {
            AiCaptionProvider.GEMINI_API_KEY -> {
                val models = root.optJSONArray("models") ?: return emptyList()
                val out = linkedSetOf<String>()
                for (i in 0 until models.length()) {
                    val obj = models.optJSONObject(i) ?: continue
                    val methods = obj.optJSONArray("supportedGenerationMethods")
                    var supportsGen = false
                    if (methods != null) {
                        for (m in 0 until methods.length()) {
                            if (methods.optString(m) == "generateContent") {
                                supportsGen = true
                                break
                            }
                        }
                    }
                    if (!supportsGen) continue
                    val id = AiModelCatalog.sanitizeModelId(obj.optString("name", ""))
                    val lower = id.lowercase()
                    if (id.isNotBlank() &&
                        lower.startsWith("gemini-") &&
                        !lower.contains("embedding") &&
                        !lower.contains("aqa") &&
                        !lower.contains("imagen") &&
                        !lower.contains("veo")
                    ) {
                        out.add(id)
                    }
                }
                out.sortedDescending().take(40)
            }

            AiCaptionProvider.OPENAI_WHISPER -> {
                val data = root.optJSONArray("data") ?: return emptyList()
                val out = linkedSetOf<String>()
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id", "").orEmpty().trim()
                    val lower = id.lowercase()
                    if (id.isBlank()) continue
                    if (isAudioSlot) {
                        if (lower.contains("transcribe") || lower.contains("whisper")) out.add(id)
                    } else {
                        if ((lower.startsWith("gpt-") || lower.startsWith("o3") || lower.startsWith("o4") || lower.startsWith("chatgpt-")) &&
                            !lower.contains("realtime") &&
                            !lower.contains("audio") &&
                            !lower.contains("tts") &&
                            !lower.contains("transcribe") &&
                            !lower.contains("embedding") &&
                            !lower.contains("image")
                        ) {
                            out.add(id)
                        }
                    }
                }
                out.sortedDescending().take(40)
            }

            AiCaptionProvider.CLAUDE_API_KEY -> {
                val data = root.optJSONArray("data") ?: return emptyList()
                val out = linkedSetOf<String>()
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id", "").orEmpty().trim()
                    if (id.startsWith("claude-", ignoreCase = true)) out.add(id)
                }
                out.toList().take(30)
            }

            AiCaptionProvider.DEEPSEEK_API_KEY -> {
                val data = root.optJSONArray("data") ?: return emptyList()
                val out = linkedSetOf<String>()
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id", "").orEmpty().trim()
                    if (id.isNotBlank()) out.add(id)
                }
                out.toList().take(20)
            }

            AiCaptionProvider.GROQ_WHISPER -> {
                val data = root.optJSONArray("data") ?: return emptyList()
                val out = linkedSetOf<String>()
                for (i in 0 until data.length()) {
                    val id = data.optJSONObject(i)?.optString("id", "").orEmpty().trim()
                    val lower = id.lowercase()
                    if (id.isBlank()) continue
                    if (isAudioSlot) {
                        if (lower.contains("whisper")) out.add(id)
                    } else {
                        if (!lower.contains("whisper") && !lower.contains("guard") && !lower.contains("tts")) {
                            out.add(id)
                        }
                    }
                }
                out.sorted().take(30)
            }

            AiCaptionProvider.FIREBASE_BUILTIN -> AiModelCatalog.presetsFor(provider, isAudioSlot)
        }
    }

    internal fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```JSON")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            trimmed
        }
    }

    internal fun extractApiError(bodyStr: String): String = runCatching {
        val obj = JSONObject(bodyStr)
        obj.optJSONObject("error")?.optString("message")
            ?.takeIf { it.isNotBlank() }
            ?: obj.optString("message").takeIf { it.isNotBlank() }
            ?: bodyStr.take(180)
    }.getOrDefault(bodyStr.take(180)).trim()

    private fun bitmapToJpegBase64(bitmap: Bitmap): String? = runCatching {
        val maxDim = 640
        val ratio = minOf(maxDim.toFloat() / bitmap.width.coerceAtLeast(1), maxDim.toFloat() / bitmap.height.coerceAtLeast(1), 1f)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).toInt().coerceAtLeast(1),
                (bitmap.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
        if (scaled !== bitmap) scaled.recycle()
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
}

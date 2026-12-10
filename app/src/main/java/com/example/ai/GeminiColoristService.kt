package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.model.CaptionAnimationPreset
import com.example.model.CaptionClip
import com.example.model.ColorAdjustments
import com.example.model.ColorWheelOffset
import com.example.security.AiCaptionProvider
import com.example.security.SecureCredentialStore
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class AiColorGradeResult(
    val adjustments: ColorAdjustments,
    val coloristNote: String
)

data class AiCreativeIdeasResult(
    val hooks: List<String>,
    val titles: List<String>,
    val hashtags: List<String>,
    val editTips: List<String>
)

/**
 * Unified AI Studio service powering LumaCut's creative intelligence:
 * - AI Colorist (multimodal frame + prompt -> color wheels & primaries)
 * - AI Smart Script Captions (script -> timed karaoke CaptionClip blocks)
 * - AI Audio Auto Captions (multimodal audio track -> synced subtitle segments)
 * - AI Hooks, Viral Titles & Smart Edit Ideas
 *
 * Honors per-feature user routing (Assistant / Translation / Captions) across Personal Gemini,
 * OpenAI, Anthropic Claude, DeepSeek, Groq, and Built-in Firebase AI Logic.
 *
 * When Built-in Firebase AI Logic is selected, uses resilient streaming with split-timeout failover:
 * primary `gemini-4-hydrogen` (`ThinkingLevel.LOW`, 25s) -> fallback `gemini-3.5-flash-lite`
 * (`ThinkingLevel.MINIMAL`, 35s) with explicit `maxOutputTokens` budgets.
 */
object GeminiColoristService {

    private const val TAG = "GeminiColoristService"
    private const val PRIMARY_TIMEOUT_MS = 25_000L
    private const val FALLBACK_TIMEOUT_MS = 35_000L

    private val colorGradeSchema = Schema.obj(
        properties = mapOf(
            "brightness" to Schema.float(description = "Exposure / brightness offset from -0.35 to 0.35"),
            "contrast" to Schema.float(description = "Contrast multiplier from 0.65 to 1.65 (1.0 neutral)"),
            "saturation" to Schema.float(description = "Saturation multiplier from 0.0 to 1.85 (1.0 neutral)"),
            "temperature" to Schema.float(description = "Color temperature from -0.85 (cool blue) to 0.85 (warm amber)"),
            "tint" to Schema.float(description = "Green-Magenta tint from -0.6 to 0.6"),
            "highlights" to Schema.float(description = "Highlights recovery/boost from -0.8 to 0.8"),
            "shadows" to Schema.float(description = "Shadows lift/crush from -0.8 to 0.8"),
            "liftX" to Schema.float(description = "Shadow color wheel X from -0.75 (cyan/teal) to 0.75 (amber/red)"),
            "liftY" to Schema.float(description = "Shadow color wheel Y from -0.75 (green) to 0.75 (magenta)"),
            "liftLuma" to Schema.float(description = "Shadow master lift from -0.25 to 0.25"),
            "gammaX" to Schema.float(description = "Midtone color wheel X from -0.75 to 0.75"),
            "gammaY" to Schema.float(description = "Midtone color wheel Y from -0.75 to 0.75"),
            "gammaLuma" to Schema.float(description = "Midtone master gamma from -0.25 to 0.25"),
            "gainX" to Schema.float(description = "Highlight color wheel X from -0.75 to 0.75"),
            "gainY" to Schema.float(description = "Highlight color wheel Y from -0.75 to 0.75"),
            "gainLuma" to Schema.float(description = "Highlight master gain from -0.25 to 0.25"),
            "filmGrain" to Schema.float(description = "Analog film grain amount from 0.0 to 0.65"),
            "halation" to Schema.float(description = "Warm highlight film halation from 0.0 to 0.65"),
            "coloristNote" to Schema.string(description = "One concise sentence explaining the cinematic look created")
        )
    )

    private val timedCaptionsSchema = Schema.obj(
        properties = mapOf(
            "blocks" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "text" to Schema.string(description = "Short punchy subtitle block (2 to 6 words)"),
                        "durationMs" to Schema.integer(description = "Duration in milliseconds (900 to 3800)"),
                        "emphasisWord" to Schema.string(description = "Key word to emphasize visually")
                    )
                )
            )
        )
    )

    private val creativeIdeasSchema = Schema.obj(
        properties = mapOf(
            "hooks" to Schema.array(Schema.string(description = "3 punchy 2-second opening text hooks")),
            "titles" to Schema.array(Schema.string(description = "3 viral short-form video titles")),
            "hashtags" to Schema.array(Schema.string(description = "6 relevant hashtags with # prefix")),
            "editTips" to Schema.array(Schema.string(description = "3 actionable editing pacing or sound tips"))
        )
    )

    private val audioTranscriptionSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguage" to Schema.string(description = "Detected spoken language name"),
            "segments" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Segment start time in milliseconds relative to audio start"),
                        "endMs" to Schema.integer(description = "Segment end time in milliseconds relative to audio start"),
                        "text" to Schema.string(description = "Spoken subtitle line (2 to 8 words, natural punctuation)")
                    )
                )
            )
        )
    )

    private val captionTransformSchema = Schema.obj(
        properties = mapOf(
            "lines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "index" to Schema.integer(description = "Zero-based index of the input caption line"),
                        "text" to Schema.string(description = "Converted caption text")
                    )
                )
            )
        )
    )

    private fun buildFirebaseModel(
        app: FirebaseApp,
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        temperature: Float,
        maxTokens: Int
    ): GenerativeModel {
        return Firebase.ai(app = app).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                this.temperature = temperature
                this.maxOutputTokens = maxTokens
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )
    }

    /**
     * Executes a Firebase AI Logic request via `generateContentStream()` with split-timeout
     * automatic failover (`gemini-4-hydrogen` LOW -> `gemini-3.5-flash-lite` MINIMAL).
     */
    private suspend fun executeFirebaseStreamingWithFailover(
        context: Context,
        schema: Schema,
        temperature: Float,
        maxTokens: Int,
        input: Content
    ): String {
        val app = ensureFirebaseReady(context)
            ?: throw IllegalStateException(
                "Built-in Firebase Gemini is unavailable on this build. Connect a Personal Gemini, OpenAI, Claude, or DeepSeek key in AI Setup."
            )

        suspend fun runStream(modelName: String, level: ThinkingLevel, timeoutMs: Long): String {
            val model = buildFirebaseModel(app, modelName, level, schema, temperature, maxTokens)
            return withTimeout(timeoutMs) {
                val sb = StringBuilder()
                model.generateContentStream(input).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString().trim()
            }
        }

        val primaryResult = try {
            runStream(AiModelCatalog.FIREBASE_PRIMARY_MODEL, ThinkingLevel.LOW, PRIMARY_TIMEOUT_MS)
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            Log.w(TAG, "Primary ${AiModelCatalog.FIREBASE_PRIMARY_MODEL} timed out; failing over to ${AiModelCatalog.FIREBASE_FALLBACK_MODEL}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Primary ${AiModelCatalog.FIREBASE_PRIMARY_MODEL} failed (${e.localizedMessage}); failing over to ${AiModelCatalog.FIREBASE_FALLBACK_MODEL}")
            null
        }

        if (!primaryResult.isNullOrBlank()) {
            return primaryResult
        }

        val fallbackResult = runStream(
            AiModelCatalog.FIREBASE_FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            FALLBACK_TIMEOUT_MS
        )
        if (fallbackResult.isBlank()) {
            throw IllegalStateException("Built-in Gemini returned an empty response.")
        }
        return fallbackResult
    }

    private fun friendlyAiError(err: Throwable, fallbackMessage: String): IllegalStateException {
        val msg = err.localizedMessage.orEmpty()
        val friendly = when {
            err is TimeoutCancellationException -> "AI request timed out. Check your connection or switch models in AI Setup."
            msg.contains("App Check", ignoreCase = true) || msg.contains("403") ->
                "Built-in Gemini requires app attestation (HTTP 403). Connect your own Personal Gemini, OpenAI, Claude, or DeepSeek key in Settings → AI Keys."
            msg.contains("401") -> "API key rejected (HTTP 401). Verify your key in Settings → AI Keys."
            msg.contains("429") -> "Provider rate limit reached (HTTP 429). Wait a moment or switch provider."
            msg.isNotBlank() -> msg
            else -> fallbackMessage
        }
        return IllegalStateException(friendly, err)
    }

    suspend fun generateColorGrade(
        context: Context,
        frameBitmap: Bitmap?,
        prompt: String,
        currentAdjustments: ColorAdjustments
    ): Result<AiColorGradeResult> {
        val cleanPrompt = prompt.trim().ifEmpty { "Balanced cinematic film look with rich contrast" }
        val store = SecureCredentialStore.getInstance(context)
        val state = store.aiState.value
        val provider = state.effectiveProviderFor(AiFeatureSlot.ASSISTANT)
        val instruction = """
            You are a senior Hollywood DaVinci Resolve colorist.
            Analyze the user's video frame (if attached) and desired look: "$cleanPrompt".
            Current adjustments: exposure=${currentAdjustments.brightness}, contrast=${currentAdjustments.contrast}, saturation=${currentAdjustments.saturation}, temp=${currentAdjustments.temperature}.
            Return ONLY valid JSON with these exact numeric fields and string field:
            brightness (-0.35..0.35), contrast (0.65..1.65), saturation (0.0..1.85), temperature (-0.85..0.85),
            tint (-0.6..0.6), highlights (-0.8..0.8), shadows (-0.8..0.8),
            liftX (-0.75..0.75), liftY (-0.75..0.75), liftLuma (-0.25..0.25),
            gammaX (-0.75..0.75), gammaY (-0.75..0.75), gammaLuma (-0.25..0.25),
            gainX (-0.75..0.75), gainY (-0.75..0.75), gainLuma (-0.25..0.25),
            filmGrain (0.0..0.65), halation (0.0..0.65), coloristNote (concise 1-sentence string).
        """.trimIndent()

        return try {
            val rawJson = if (provider != AiCaptionProvider.FIREBASE_BUILTIN) {
                val key = store.getAiApiKey(provider)
                val modelId = state.modelIdFor(provider, isAudioSlot = false)
                if (!key.isNullOrBlank()) {
                    AiProviderClient.generateJsonWithByokProvider(
                        provider = provider,
                        apiKey = key,
                        modelId = modelId,
                        prompt = instruction,
                        imageBitmap = frameBitmap,
                        onAutoMigratedModel = { migrated ->
                            store.setModelId(provider, migrated, isAudioSlot = false)
                        }
                    ).getOrThrow()
                } else {
                    executeFirebaseStreamingWithFailover(
                        context = context,
                        schema = colorGradeSchema,
                        temperature = 0.45f,
                        maxTokens = 4096,
                        input = content {
                            if (frameBitmap != null) image(frameBitmap)
                            text(instruction)
                        }
                    )
                }
            } else {
                executeFirebaseStreamingWithFailover(
                    context = context,
                    schema = colorGradeSchema,
                    temperature = 0.45f,
                    maxTokens = 4096,
                    input = content {
                        if (frameBitmap != null) image(frameBitmap)
                        text(instruction)
                    }
                )
            }

            val json = JSONObject(AiProviderClient.extractJsonObject(rawJson))
            val graded = currentAdjustments.copy(
                brightness = json.optDouble("brightness", currentAdjustments.brightness.toDouble()).toFloat().coerceIn(-0.45f, 0.45f),
                contrast = json.optDouble("contrast", currentAdjustments.contrast.toDouble()).toFloat().coerceIn(0.55f, 1.75f),
                saturation = json.optDouble("saturation", currentAdjustments.saturation.toDouble()).toFloat().coerceIn(0f, 1.9f),
                temperature = json.optDouble("temperature", currentAdjustments.temperature.toDouble()).toFloat().coerceIn(-0.9f, 0.9f),
                tint = json.optDouble("tint", currentAdjustments.tint.toDouble()).toFloat().coerceIn(-0.7f, 0.7f),
                highlights = json.optDouble("highlights", currentAdjustments.highlights.toDouble()).toFloat().coerceIn(-0.9f, 0.9f),
                shadows = json.optDouble("shadows", currentAdjustments.shadows.toDouble()).toFloat().coerceIn(-0.9f, 0.9f),
                lift = ColorWheelOffset(
                    x = json.optDouble("liftX", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    y = json.optDouble("liftY", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    luma = json.optDouble("liftLuma", 0.0).toFloat().coerceIn(-0.3f, 0.3f)
                ),
                gamma = ColorWheelOffset(
                    x = json.optDouble("gammaX", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    y = json.optDouble("gammaY", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    luma = json.optDouble("gammaLuma", 0.0).toFloat().coerceIn(-0.3f, 0.3f)
                ),
                gain = ColorWheelOffset(
                    x = json.optDouble("gainX", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    y = json.optDouble("gainY", 0.0).toFloat().coerceIn(-0.85f, 0.85f),
                    luma = json.optDouble("gainLuma", 0.0).toFloat().coerceIn(-0.3f, 0.3f)
                ),
                filmGrain = json.optDouble("filmGrain", currentAdjustments.filmGrain.toDouble()).toFloat().coerceIn(0f, 0.75f),
                halation = json.optDouble("halation", currentAdjustments.halation.toDouble()).toFloat().coerceIn(0f, 0.75f)
            )
            val note = json.optString("coloristNote", "Applied custom cinematic color grade (${provider.shortBadge}).")
                .ifBlank { "Applied custom cinematic color grade (${provider.shortBadge})." }
            Result.success(AiColorGradeResult(adjustments = graded, coloristNote = note))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "AI Colorist failed (${provider.shortBadge})", e)
            Result.failure(friendlyAiError(e, "AI Colorist request failed."))
        }
    }

    suspend fun generateTimedCaptionsFromScript(
        context: Context,
        script: String,
        startAtMs: Long,
        targetDurationMs: Long
    ): Result<List<CaptionClip>> {
        val cleanScript = script.trim()
        if (cleanScript.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter a voiceover script or topic first."))
        }

        val store = SecureCredentialStore.getInstance(context)
        val state = store.aiState.value
        val provider = state.effectiveProviderFor(AiFeatureSlot.TRANSLATION)
        val instruction = """
            Split the following video voiceover script into crisp, rhythmic short-form subtitle blocks (2 to 6 words per block)
            timed for natural speech pacing (~2.6 words/second). Total target duration is roughly ${targetDurationMs.coerceAtLeast(3000L)} ms.
            Return ONLY valid JSON: {"blocks":[{"text":"...","durationMs":1600,"emphasisWord":"..."}]}.
            Script:
            $cleanScript
        """.trimIndent()

        return try {
            val rawJson = if (provider != AiCaptionProvider.FIREBASE_BUILTIN) {
                val key = store.getAiApiKey(provider)
                val modelId = state.modelIdFor(provider, isAudioSlot = false)
                if (!key.isNullOrBlank()) {
                    AiProviderClient.generateJsonWithByokProvider(
                        provider = provider,
                        apiKey = key,
                        modelId = modelId,
                        prompt = instruction,
                        onAutoMigratedModel = { migrated ->
                            store.setModelId(provider, migrated, isAudioSlot = false)
                        }
                    ).getOrThrow()
                } else {
                    executeFirebaseStreamingWithFailover(
                        context = context,
                        schema = timedCaptionsSchema,
                        temperature = 0.25f,
                        maxTokens = 8192,
                        input = content { text(instruction) }
                    )
                }
            } else {
                executeFirebaseStreamingWithFailover(
                    context = context,
                    schema = timedCaptionsSchema,
                    temperature = 0.25f,
                    maxTokens = 8192,
                    input = content { text(instruction) }
                )
            }

            val json = JSONObject(AiProviderClient.extractJsonObject(rawJson))
            val arr = json.optJSONArray("blocks")
            val blocks = mutableListOf<CaptionClip>()
            var cursorMs = startAtMs.coerceAtLeast(0L)
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val line = obj.optString("text", "").trim()
                    if (line.isEmpty()) continue
                    val dur = obj.optLong("durationMs", 1600L).coerceIn(750L, 4500L)
                    blocks += CaptionClip(
                        startTimeMs = cursorMs,
                        endTimeMs = cursorMs + dur,
                        text = line,
                        animationPreset = CaptionAnimationPreset.ACTIVE_WORD_HIGHLIGHT,
                        fontId = "bundled_montserrat"
                    )
                    cursorMs += dur
                }
            }
            if (blocks.isEmpty()) {
                return Result.failure(IllegalStateException("AI could not build timed captions from that script."))
            }
            Result.success(blocks)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "AI Script Captions failed (${provider.shortBadge})", e)
            Result.failure(friendlyAiError(e, "AI Script Captions request failed."))
        }
    }

    suspend fun generateHooksAndEditIdeas(
        context: Context,
        frameBitmap: Bitmap?,
        topic: String,
        clipCount: Int,
        durationMs: Long
    ): Result<AiCreativeIdeasResult> {
        val cleanTopic = topic.trim().ifEmpty { "Short-form cinematic creator video" }
        val store = SecureCredentialStore.getInstance(context)
        val state = store.aiState.value
        val provider = state.effectiveProviderFor(AiFeatureSlot.ASSISTANT)
        val instruction = """
            You are a viral short-form video director and editor (Reels / TikTok / YouTube Shorts).
            Project info: $clipCount clips, total duration ${(durationMs / 1000.0)} seconds.
            Topic/Brief: "$cleanTopic".
            Inspect the attached video frame (if provided) and return ONLY valid JSON:
            {
              "hooks": ["3 punchy 2-second opening text hooks (max 8 words each)"],
              "titles": ["3 high-CTR titles"],
              "hashtags": ["#tag1", "#tag2", "#tag3", "#tag4", "#tag5", "#tag6"],
              "editTips": ["3 actionable pacing/color/audio edit tips tailored to this timeline"]
            }
        """.trimIndent()

        return try {
            val rawJson = if (provider != AiCaptionProvider.FIREBASE_BUILTIN) {
                val key = store.getAiApiKey(provider)
                val modelId = state.modelIdFor(provider, isAudioSlot = false)
                if (!key.isNullOrBlank()) {
                    AiProviderClient.generateJsonWithByokProvider(
                        provider = provider,
                        apiKey = key,
                        modelId = modelId,
                        prompt = instruction,
                        imageBitmap = frameBitmap,
                        onAutoMigratedModel = { migrated ->
                            store.setModelId(provider, migrated, isAudioSlot = false)
                        }
                    ).getOrThrow()
                } else {
                    executeFirebaseStreamingWithFailover(
                        context = context,
                        schema = creativeIdeasSchema,
                        temperature = 0.7f,
                        maxTokens = 4096,
                        input = content {
                            if (frameBitmap != null) image(frameBitmap)
                            text(instruction)
                        }
                    )
                }
            } else {
                executeFirebaseStreamingWithFailover(
                    context = context,
                    schema = creativeIdeasSchema,
                    temperature = 0.7f,
                    maxTokens = 4096,
                    input = content {
                        if (frameBitmap != null) image(frameBitmap)
                        text(instruction)
                    }
                )
            }

            val json = JSONObject(AiProviderClient.extractJsonObject(rawJson))
            fun readList(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length())
                    .mapNotNull { idx -> arr.optString(idx, "").trim().takeIf { it.isNotEmpty() } }
            }
            Result.success(
                AiCreativeIdeasResult(
                    hooks = readList("hooks"),
                    titles = readList("titles"),
                    hashtags = readList("hashtags"),
                    editTips = readList("editTips")
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "AI Creative Ideas failed (${provider.shortBadge})", e)
            Result.failure(friendlyAiError(e, "AI Creative Ideas request failed."))
        }
    }

    /**
     * Transcribes an extracted audio clip (M4A/MP4/MP3/WAV) into synced [CaptionClip] blocks
     * using Built-in Firebase AI Logic multimodal audio understanding with resilient failover.
     */
    suspend fun transcribeAudioTrack(
        context: Context,
        audioBytes: ByteArray,
        mimeType: String,
        clipStartOnTimelineMs: Long,
        clipDurationMs: Long,
        languageHint: String = "Auto",
        outputMode: CaptionOutputMode = CaptionOutputMode.ORIGINAL_SCRIPT,
        targetOutputLanguage: String = "English"
    ): Result<List<CaptionClip>> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("No audio data extracted from clip."))
        }
        val langInstruction = if (languageHint.equals("Auto", ignoreCase = true)) {
            "Automatically detect the spoken language (supports English, Telugu, Hindi, Tamil, Kannada, Malayalam, Bengali, Marathi, Spanish, Japanese, Korean, Arabic, French, German, and 90+ languages)."
        } else {
            "The primary spoken language is $languageHint."
        }
        val outputInstruction = buildCaptionOutputPromptInstruction(
            outputMode = outputMode,
            targetOutputLanguage = targetOutputLanguage
        )

        return try {
            val rawJson = executeFirebaseStreamingWithFailover(
                context = context,
                schema = audioTranscriptionSchema,
                temperature = 0.1f,
                maxTokens = 8192,
                input = content {
                    inlineData(audioBytes, mimeType)
                    text(
                        """
                        Transcribe ALL speech in this audio clip accurately into tight, readable short-form video subtitle segments.
                        $langInstruction
                        $outputInstruction
                        Rules:
                        - Audio total duration is approximately ${clipDurationMs.coerceAtLeast(1000L)} ms.
                        - Provide accurate startMs and endMs timestamps in milliseconds (0 to $clipDurationMs) matching when words are actually spoken.
                        - Keep each segment concise (2 to 8 words, ~1.0s to 3.8s long) for karaoke-style highlighting.
                        - Do NOT invent speech during pure music or silence; if no speech exists, return an empty segments array.
                        """.trimIndent()
                    )
                }
            )

            val json = JSONObject(AiProviderClient.extractJsonObject(rawJson))
            val arr = json.optJSONArray("segments")
            val rawSegments = mutableListOf<RawCaptionSegment>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val text = obj.optString("text", "").trim()
                    if (text.isEmpty()) continue
                    rawSegments += RawCaptionSegment(
                        startMs = obj.optLong("startMs", 0L),
                        endMs = obj.optLong("endMs", 0L),
                        text = text
                    )
                }
            }
            if (rawSegments.isEmpty()) {
                return Result.failure(
                    IllegalStateException("No clear speech detected in this clip. Try a clip with dialogue or use Live Mic Dictation.")
                )
            }

            val normalized = CaptionSegmentNormalizer.normalize(
                rawSegments = rawSegments,
                timelineOffsetMs = clipStartOnTimelineMs,
                clipDurationMs = clipDurationMs
            )
            if (normalized.isEmpty()) {
                return Result.failure(IllegalStateException("Could not align speech segments to timeline."))
            }
            Result.success(normalized)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Built-in Firebase Gemini audio transcription failed", e)
            Result.failure(friendlyAiError(e, "Built-in Gemini audio transcription failed."))
        }
    }

    /**
     * Transforms existing timeline captions via Built-in Firebase AI Logic streaming failover.
     */
    suspend fun transformCaptions(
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

        val indexedInput = captions.mapIndexed { idx, cap -> "$idx: ${cap.text}" }.joinToString("\n")
        val prompt = buildTransformCaptionsPrompt(
            indexedLines = indexedInput,
            count = captions.size,
            outputMode = outputMode,
            targetOutputLanguage = targetOutputLanguage
        )

        return try {
            val rawJson = executeFirebaseStreamingWithFailover(
                context = context,
                schema = captionTransformSchema,
                temperature = 0.1f,
                maxTokens = 8192,
                input = content { text(prompt) }
            )

            val json = JSONObject(AiProviderClient.extractJsonObject(rawJson))
            val arr = json.optJSONArray("lines")
            val byIndex = mutableMapOf<Int, String>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val idx = obj.optInt("index", -1)
                    val txt = obj.optString("text", "").trim()
                    if (idx in captions.indices && txt.isNotEmpty()) {
                        byIndex[idx] = txt
                    }
                }
            }
            if (byIndex.isEmpty()) {
                return Result.failure(IllegalStateException("Built-in Gemini could not convert captions."))
            }
            val updated = captions.mapIndexed { idx, cap ->
                cap.copy(text = byIndex[idx] ?: cap.text)
            }
            Result.success(updated)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Built-in Gemini caption transformation failed", e)
            Result.failure(friendlyAiError(e, "Caption conversion failed."))
        }
    }

    internal fun buildCaptionOutputPromptInstruction(
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String,
        sourceLangDesc: String = ""
    ): String = when (outputMode) {
        CaptionOutputMode.ORIGINAL_SCRIPT ->
            "Output mode: NATIVE SCRIPT${if (sourceLangDesc.isNotBlank()) " ($sourceLangDesc)" else ""}. Write captions in the exact native writing system of the spoken language (e.g., Telugu in తెలుగు script, Hindi in देवनागरी script, Tamil in தமிழ் script, English in English, Japanese in 日本語, Arabic in العربية)."
        CaptionOutputMode.TRANSLATE ->
            "Output mode: TRANSLATE${if (sourceLangDesc.isNotBlank()) " ($sourceLangDesc)" else ""}. Translate the meaning of every spoken segment accurately and naturally into $targetOutputLanguage. Do NOT output the original source script — output fluent $targetOutputLanguage subtitles only."
        CaptionOutputMode.PHONETIC_ENGLISH ->
            "Output mode: ENGLISH PHONETIC / ROMANIZED PRONUNCIATION${if (sourceLangDesc.isNotBlank()) " ($sourceLangDesc)" else ""} (Hinglish / Tenglish / Tanglish / Romaji). Keep the ORIGINAL spoken language words and phrasing, DO NOT translate the meaning to English, and write every word phonetically using Latin/English letters so anyone can read how it sounds (for example, Telugu 'మీరు ఎలా ఉన్నారు' -> 'Meeru ela unnaru', Hindi 'आप कैसे हैं' -> 'Aap kaise hain', Tamil 'நீங்கள் எப்படி இருக்கிறீர்கள்' -> 'Neengal eppadi irukkireergal')."
    }

    internal fun buildTransformCaptionsPrompt(
        indexedLines: String,
        count: Int,
        outputMode: CaptionOutputMode,
        targetOutputLanguage: String
    ): String {
        val task = when (outputMode) {
            CaptionOutputMode.ORIGINAL_SCRIPT -> "Preserve the text as-is."
            CaptionOutputMode.TRANSLATE ->
                "Translate every subtitle line naturally and accurately into $targetOutputLanguage. Keep subtitle lines concise for on-screen video display."
            CaptionOutputMode.PHONETIC_ENGLISH ->
                "Transliterate every subtitle line into natural English/Latin phonetic spelling (e.g. Hinglish, Tenglish, Tanglish, Romaji, Pinyin). Keep the exact spoken words and pronunciation — DO NOT translate the meaning into English. Example: Telugu 'నమస్కారం మీరు ఎలా ఉన్నారు' -> 'Namaskaram meeru ela unnaru'."
        }
        return """
            Convert all $count indexed video subtitle lines below.
            Task: $task
            Preserve the exact 0-based index for every line and return ONLY valid JSON:
            {"lines":[{"index":0,"text":"..."}]}

            Lines:
            $indexedLines
        """.trimIndent()
    }
}

package com.example.ai

import com.example.security.AiCaptionProvider

/**
 * Independent AI routing slots matching LumaCut Studio Windows desktop parity.
 */
enum class AiFeatureSlot(val displayName: String, val subtitle: String) {
    CAPTIONS("Auto-Captions", "Audio speech-to-text & timing"),
    ASSISTANT("AI Studio & Colorist", "Color grading, hooks & edit ideas"),
    TRANSLATION("Translation & Scripts", "Caption translation, phonetic & scripts")
}

/**
 * Result of migrating a single saved model ID against active 2026 presets.
 */
data class ModelMigrationResult(
    val resolvedModel: String,
    val note: String? = null
)

/**
 * Centralized 2026 AI model catalog matching the Windows desktop edition of LumaCut Studio.
 * Provides active presets, startup auto-migration for deprecated models, and HTTP 404
 * replacement-model extraction.
 */
object AiModelCatalog {

    // Built-in Firebase AI Logic resilient failover pair
    const val FIREBASE_PRIMARY_MODEL = "gemini-4-hydrogen"
    const val FIREBASE_FALLBACK_MODEL = "gemini-3.5-flash-lite"

    // Active Personal / BYOK 2026 defaults (Windows parity)
    const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
    const val DEFAULT_GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
    const val DEFAULT_OPENAI_CHAT_MODEL = "gpt-5-mini"
    const val DEFAULT_OPENAI_STT_MODEL = "gpt-transcribe"
    const val DEFAULT_CLAUDE_MODEL = "claude-sonnet-5-5"
    const val DEFAULT_DEEPSEEK_MODEL = "deepseek-chat"
    const val DEFAULT_GROQ_STT_MODEL = "whisper-large-v3-turbo"
    const val DEFAULT_GROQ_CHAT_MODEL = "llama-3.3-70b-versatile"

    val GEMINI_MODEL_PRESETS = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.5-flash",
        "gemini-3.5-pro",
        "gemini-3-flash"
    )

    val OPENAI_CHAT_MODEL_PRESETS = listOf(
        "gpt-5-mini",
        "gpt-5",
        "gpt-4.1-mini",
        "gpt-4.1"
    )

    val OPENAI_STT_MODEL_PRESETS = listOf(
        "gpt-transcribe",
        "gpt-4o-mini-transcribe",
        "gpt-4o-transcribe",
        "whisper-1"
    )

    val CLAUDE_MODEL_PRESETS = listOf(
        "claude-sonnet-5-5",
        "claude-haiku-5-5",
        "claude-opus-5-5",
        "claude-sonnet-4-5"
    )

    val DEEPSEEK_MODEL_PRESETS = listOf(
        "deepseek-chat",
        "deepseek-reasoner"
    )

    val GROQ_STT_MODEL_PRESETS = listOf(
        "whisper-large-v3-turbo",
        "whisper-large-v3"
    )

    val GROQ_CHAT_MODEL_PRESETS = listOf(
        "llama-3.3-70b-versatile",
        "llama-3.1-8b-instant"
    )

    fun presetsFor(provider: AiCaptionProvider, isAudioSlot: Boolean = false): List<String> = when (provider) {
        AiCaptionProvider.FIREBASE_BUILTIN -> listOf(FIREBASE_PRIMARY_MODEL, FIREBASE_FALLBACK_MODEL)
        AiCaptionProvider.GEMINI_API_KEY -> GEMINI_MODEL_PRESETS
        AiCaptionProvider.OPENAI_WHISPER -> if (isAudioSlot) OPENAI_STT_MODEL_PRESETS else OPENAI_CHAT_MODEL_PRESETS
        AiCaptionProvider.CLAUDE_API_KEY -> CLAUDE_MODEL_PRESETS
        AiCaptionProvider.DEEPSEEK_API_KEY -> DEEPSEEK_MODEL_PRESETS
        AiCaptionProvider.GROQ_WHISPER -> if (isAudioSlot) GROQ_STT_MODEL_PRESETS else GROQ_CHAT_MODEL_PRESETS
    }

    fun defaultModelFor(provider: AiCaptionProvider, isAudioSlot: Boolean = false): String = when (provider) {
        AiCaptionProvider.FIREBASE_BUILTIN -> FIREBASE_PRIMARY_MODEL
        AiCaptionProvider.GEMINI_API_KEY -> DEFAULT_GEMINI_MODEL
        AiCaptionProvider.OPENAI_WHISPER -> if (isAudioSlot) DEFAULT_OPENAI_STT_MODEL else DEFAULT_OPENAI_CHAT_MODEL
        AiCaptionProvider.CLAUDE_API_KEY -> DEFAULT_CLAUDE_MODEL
        AiCaptionProvider.DEEPSEEK_API_KEY -> DEFAULT_DEEPSEEK_MODEL
        AiCaptionProvider.GROQ_WHISPER -> if (isAudioSlot) DEFAULT_GROQ_STT_MODEL else DEFAULT_GROQ_CHAT_MODEL
    }

    fun sanitizeModelId(raw: String): String =
        raw.trim().removePrefix("models/").trim()

    /**
     * Automatically migrates retired/deprecated saved model IDs (e.g. `gemini-2.5-flash`,
     * `gpt-4o-mini`, `whisper-1`, `claude-3-5-sonnet-latest`) to their active 2026 equivalents
     * while leaving custom or current model IDs untouched.
     */
    fun migrateModelId(
        provider: AiCaptionProvider,
        rawModel: String?,
        isAudioSlot: Boolean = false
    ): ModelMigrationResult {
        val clean = sanitizeModelId(rawModel.orEmpty())
        val lower = clean.lowercase()

        return when (provider) {
            AiCaptionProvider.FIREBASE_BUILTIN -> ModelMigrationResult(FIREBASE_PRIMARY_MODEL)

            AiCaptionProvider.GEMINI_API_KEY -> {
                when {
                    lower.isEmpty() -> ModelMigrationResult(DEFAULT_GEMINI_MODEL)
                    lower == "gemini-2.5-flash" ||
                        lower == "gemini-2.5-flash-lite" ||
                        lower == "gemini-2.0-flash" ||
                        lower == "gemini-2.0-flash-exp" ||
                        lower.startsWith("gemini-1.5-") ||
                        lower.startsWith("gemini-1.0-") -> {
                        ModelMigrationResult(
                            resolvedModel = DEFAULT_GEMINI_MODEL,
                            note = "Gemini $clean → $DEFAULT_GEMINI_MODEL"
                        )
                    }
                    lower == "gemini-2.5-pro" -> {
                        ModelMigrationResult(
                            resolvedModel = "gemini-3.5-pro",
                            note = "Gemini gemini-2.5-pro → gemini-3.5-pro"
                        )
                    }
                    else -> ModelMigrationResult(clean)
                }
            }

            AiCaptionProvider.OPENAI_WHISPER -> {
                if (isAudioSlot) {
                    when {
                        lower.isEmpty() -> ModelMigrationResult(DEFAULT_OPENAI_STT_MODEL)
                        lower == "whisper-1" -> ModelMigrationResult(
                            resolvedModel = DEFAULT_OPENAI_STT_MODEL,
                            note = "OpenAI STT whisper-1 → $DEFAULT_OPENAI_STT_MODEL"
                        )
                        else -> ModelMigrationResult(clean)
                    }
                } else {
                    when {
                        lower.isEmpty() -> ModelMigrationResult(DEFAULT_OPENAI_CHAT_MODEL)
                        lower == "gpt-4o-mini" -> ModelMigrationResult(
                            resolvedModel = DEFAULT_OPENAI_CHAT_MODEL,
                            note = "OpenAI gpt-4o-mini → $DEFAULT_OPENAI_CHAT_MODEL"
                        )
                        lower == "gpt-4o" -> ModelMigrationResult(
                            resolvedModel = "gpt-5",
                            note = "OpenAI gpt-4o → gpt-5"
                        )
                        else -> ModelMigrationResult(clean)
                    }
                }
            }

            AiCaptionProvider.CLAUDE_API_KEY -> {
                when {
                    lower.isEmpty() -> ModelMigrationResult(DEFAULT_CLAUDE_MODEL)
                    lower == "claude-3-5-sonnet-latest" ||
                        lower == "claude-3-7-sonnet-latest" ||
                        lower.startsWith("claude-3-5-sonnet-") -> {
                        ModelMigrationResult(
                            resolvedModel = DEFAULT_CLAUDE_MODEL,
                            note = "Claude $clean → $DEFAULT_CLAUDE_MODEL"
                        )
                    }
                    lower == "claude-3-5-haiku-latest" ||
                        lower.startsWith("claude-3-5-haiku-") -> {
                        ModelMigrationResult(
                            resolvedModel = "claude-haiku-5-5",
                            note = "Claude $clean → claude-haiku-5-5"
                        )
                    }
                    else -> ModelMigrationResult(clean)
                }
            }

            AiCaptionProvider.DEEPSEEK_API_KEY -> {
                if (lower.isEmpty()) ModelMigrationResult(DEFAULT_DEEPSEEK_MODEL)
                else ModelMigrationResult(clean)
            }

            AiCaptionProvider.GROQ_WHISPER -> {
                val def = if (isAudioSlot) DEFAULT_GROQ_STT_MODEL else DEFAULT_GROQ_CHAT_MODEL
                if (lower.isEmpty()) ModelMigrationResult(def) else ModelMigrationResult(clean)
            }
        }
    }

    /**
     * Parses a Gemini HTTP 404/deprecation message for a suggested replacement model
     * (e.g. "Please update your code to use models/gemini-3.5-flash-lite"), or falls
     * back to [DEFAULT_GEMINI_MODEL] if the current model differs.
     */
    fun extractGeminiReplacementModel(errorText: String, currentModel: String): String? {
        val currentNorm = sanitizeModelId(currentModel).lowercase()
        val regex = Regex("""use\s+(?:models/)?([a-zA-Z0-9._-]+)""", RegexOption.IGNORE_CASE)
        val suggested = regex.find(errorText)?.groupValues?.getOrNull(1)
            ?.let(::sanitizeModelId)
            ?.takeIf { it.isNotBlank() && it.lowercase() != currentNorm }
        if (suggested != null) return suggested
        return if (currentNorm != DEFAULT_GEMINI_MODEL) DEFAULT_GEMINI_MODEL else null
    }
}

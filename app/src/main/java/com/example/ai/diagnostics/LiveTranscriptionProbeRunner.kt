package com.example.ai.diagnostics

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.CaptionOutputMode
import com.example.ai.MultiProviderTranscriptionEngine
import com.example.media.ExtractedAudioPayload
import com.example.security.AiCaptionProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

enum class ProbeLanguage(
    val displayName: String,
    val languageHint: String,
    val localeTag: String,
    val expectedScript: ExpectedScript,
    val referenceTranscript: String
) {
    ENGLISH(
        displayName = "English",
        languageHint = "English",
        localeTag = "en-US",
        expectedScript = ExpectedScript.LATIN,
        referenceTranscript = "Welcome to LumaCut studio. Today we verify subtitle accuracy and smooth timeline sync."
    ),
    TELUGU(
        displayName = "Telugu (తెలుగు)",
        languageHint = "Telugu",
        localeTag = "te-IN",
        expectedScript = ExpectedScript.TELUGU,
        referenceTranscript = "నమస్కారం ఈరోజు మనం కొత్త సినిమా ఎడిట్ చేద్దాం"
    ),
    HINDI(
        displayName = "Hindi (हिन्दी)",
        languageHint = "Hindi",
        localeTag = "hi-IN",
        expectedScript = ExpectedScript.DEVANAGARI,
        referenceTranscript = "नमस्ते दोस्तों आज हम वीडियो सबटाइटल सिंक की जांच कर रहे हैं"
    )
}

data class LiveProbeBatchResult(
    val probeLanguage: ProbeLanguage,
    val synthesizedAudioDurationMs: Long,
    val results: List<DiagnosticCaseResult>,
    val synthesisError: String? = null
)

/**
 * Synthesizes a real spoken reference WAV clip on-device via Android TextToSpeech
 * and runs selected live Gemini / Whisper providers through [MultiProviderTranscriptionEngine]
 * to grade real-world WER, CER, script integrity, latency, and sync invariants.
 */
object LiveTranscriptionProbeRunner {

    private const val TAG = "LiveTranscriptionProbe"
    private const val TTS_SYNTHESIS_TIMEOUT_MS = 14_000L

    val supportedLiveProviders: List<AiCaptionProvider> = listOf(
        AiCaptionProvider.FIREBASE_BUILTIN,
        AiCaptionProvider.GEMINI_API_KEY,
        AiCaptionProvider.OPENAI_WHISPER,
        AiCaptionProvider.GROQ_WHISPER
    )

    suspend fun runLiveProbe(
        context: Context,
        providers: List<AiCaptionProvider>,
        language: ProbeLanguage,
        onProgress: (String) -> Unit = {}
    ): LiveProbeBatchResult = withContext(Dispatchers.IO) {
        val targetProviders = providers.filter { it.supportsAudioTranscription }.distinct()
        if (targetProviders.isEmpty()) {
            return@withContext LiveProbeBatchResult(
                probeLanguage = language,
                synthesizedAudioDurationMs = 0L,
                results = emptyList(),
                synthesisError = "Select at least one audio-capable provider (Built-in Gemini, Personal Gemini, OpenAI, or Groq)."
            )
        }

        onProgress("Synthesizing ${language.displayName} reference speech clip on-device…")
        val audioResult = synthesizeReferenceWav(context, language)
        val payload = audioResult.getOrElse { err ->
            if (err is CancellationException) throw err
            Log.e(TAG, "Reference TTS WAV synthesis failed for ${language.displayName}", err)
            return@withContext LiveProbeBatchResult(
                probeLanguage = language,
                synthesizedAudioDurationMs = 0L,
                results = emptyList(),
                synthesisError = err.localizedMessage
                    ?: "Unable to synthesize ${language.displayName} speech on this device."
            )
        }

        val caseResults = mutableListOf<DiagnosticCaseResult>()
        val probeOffsetMs = 2_000L

        for (provider in targetProviders) {
            onProgress("Probing ${provider.displayName} (${language.displayName})…")
            val t0 = System.nanoTime()
            val transcriptionResult = try {
                MultiProviderTranscriptionEngine.transcribeWithProvider(
                    context = context,
                    provider = provider,
                    payload = payload,
                    clipStartOnTimelineMs = probeOffsetMs,
                    languageHint = language.languageHint,
                    outputMode = CaptionOutputMode.ORIGINAL_SCRIPT,
                    targetOutputLanguage = "English"
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.e(TAG, "Live probe failed for ${provider.shortBadge}", e)
                Result.failure(e)
            }
            val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)

            val caseResult = transcriptionResult.fold(
                onSuccess = { clips ->
                    TranscriptionDiagnosticSuite.evaluateExternalResult(
                        id = "live_${provider.name.lowercase()}_${language.name.lowercase()}",
                        title = "Live ${provider.displayName} (${language.displayName})",
                        providerKind = DiagnosticProviderKind.LIVE_API,
                        languageLabel = language.displayName,
                        expectedScript = language.expectedScript,
                        referenceTranscript = language.referenceTranscript,
                        captions = clips,
                        expectedAnchors = emptyList(),
                        timelineOffsetMs = probeOffsetMs,
                        clipDurationMs = payload.durationMs,
                        latencyMs = elapsedMs,
                        isIndicCase = language != ProbeLanguage.ENGLISH,
                        isSyncFocusCase = true,
                        werPassThreshold = 0.25,
                        werWarnThreshold = 0.50,
                        extraNotes = listOf(
                            "Live ${provider.shortBadge} returned ${clips.size} cue(s) in ${elapsedMs}ms for ${payload.durationMs}ms WAV probe"
                        )
                    )
                },
                onFailure = { err ->
                    val msg = err.localizedMessage?.ifBlank { null } ?: "Live provider call failed."
                    DiagnosticCaseResult(
                        id = "live_${provider.name.lowercase()}_${language.name.lowercase()}",
                        title = "Live ${provider.displayName} (${language.displayName})",
                        providerKind = DiagnosticProviderKind.LIVE_API,
                        languageLabel = language.displayName,
                        isIndicCase = language != ProbeLanguage.ENGLISH,
                        isSyncFocusCase = true,
                        status = DiagnosticStatus.FAIL,
                        accuracy = AccuracyMetrics(
                            wordErrorRate = 1.0,
                            characterErrorRate = 1.0,
                            referenceWordCount = TranscriptionAccuracyEvaluator.tokenizeWords(language.referenceTranscript).size,
                            hypothesisWordCount = 0,
                            expectedScript = language.expectedScript,
                            scriptRatio = 0.0,
                            hasReplacementGlyphs = false,
                            scriptIntegrityPassed = false,
                            scriptDiagnosticNote = "Provider error: $msg"
                        ),
                        sync = SyncMetrics(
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
                            syncDiagnosticNote = "No captions returned due to provider error"
                        ),
                        latencyMs = elapsedMs,
                        referenceTranscript = language.referenceTranscript,
                        sampleTranscript = "",
                        notes = listOf(msg)
                    )
                }
            )
            caseResults += caseResult
        }

        LiveProbeBatchResult(
            probeLanguage = language,
            synthesizedAudioDurationMs = payload.durationMs,
            results = caseResults
        )
    }

    private suspend fun synthesizeReferenceWav(
        context: Context,
        language: ProbeLanguage
    ): Result<ExtractedAudioPayload> {
        val tempWav = File(context.cacheDir, "lumacut_diag_probe_${UUID.randomUUID()}.wav")
        var ttsInstance: TextToSpeech? = null
        return try {
            val wavBytes = withTimeout(TTS_SYNTHESIS_TIMEOUT_MS) {
                suspendCancellableCoroutine<Result<ByteArray>> { cont ->
                    val utteranceId = "diag_${UUID.randomUUID()}"
                    var engine: TextToSpeech? = null
                    engine = TextToSpeech(context.applicationContext) { initStatus ->
                        if (initStatus != TextToSpeech.SUCCESS) {
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException("Android Text-to-Speech engine failed to initialize on this device.")
                                    )
                                )
                            }
                            return@TextToSpeech
                        }
                        val activeTts = engine ?: return@TextToSpeech
                        val locale = Locale.forLanguageTag(language.localeTag)
                        val langAvailability = activeTts.setLanguage(locale)
                        if (langAvailability == TextToSpeech.LANG_MISSING_DATA ||
                            langAvailability == TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException(
                                            "On-device TTS voice for ${language.displayName} is not installed. Switch to English or install the Google Speech voice in Android Settings."
                                        )
                                    )
                                )
                            }
                            return@TextToSpeech
                        }

                        activeTts.setSpeechRate(0.95f)
                        activeTts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(id: String?) = Unit

                            override fun onDone(id: String?) {
                                if (id != utteranceId || !cont.isActive) return
                                if (!tempWav.exists() || tempWav.length() <= 44L) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException("TTS produced an empty WAV file.")
                                        )
                                    )
                                } else {
                                    cont.resume(Result.success(tempWav.readBytes()))
                                }
                            }

                            @Deprecated("Deprecated in Android API")
                            override fun onError(id: String?) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException("Android TTS failed to synthesize ${language.displayName} audio.")
                                        )
                                    )
                                }
                            }

                            override fun onError(id: String?, errorCode: Int) {
                                if (id == utteranceId && cont.isActive) {
                                    cont.resume(
                                        Result.failure(
                                            IllegalStateException("Android TTS synthesis error (code $errorCode) for ${language.displayName}.")
                                        )
                                    )
                                }
                            }
                        })

                        val params = Bundle()
                        val synthRes = activeTts.synthesizeToFile(
                            language.referenceTranscript,
                            params,
                            tempWav,
                            utteranceId
                        )
                        if (synthRes != TextToSpeech.SUCCESS && cont.isActive) {
                            cont.resume(
                                Result.failure(
                                    IllegalStateException("TTS could not queue ${language.displayName} audio synthesis.")
                                )
                            )
                        }
                    }
                    ttsInstance = engine
                    cont.invokeOnCancellation {
                        runCatching { engine.stop() }
                        runCatching { engine.shutdown() }
                    }
                }
            }

            wavBytes.map { bytes ->
                val durMs = estimateWavDurationMs(bytes)
                ExtractedAudioPayload(
                    bytes = bytes,
                    mimeType = "audio/wav",
                    durationMs = durMs,
                    fileExtension = "wav"
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Reference audio synthesis timed out or failed: ${e.localizedMessage ?: "unknown error"}"
                )
            )
        } finally {
            runCatching { ttsInstance?.stop() }
            runCatching { ttsInstance?.shutdown() }
            runCatching { if (tempWav.exists()) tempWav.delete() }
        }
    }

    internal fun estimateWavDurationMs(wavBytes: ByteArray): Long {
        if (wavBytes.size < 44) return 4_000L
        val buf = ByteBuffer.wrap(wavBytes).order(ByteOrder.LITTLE_ENDIAN)
        // Standard RIFF/WAVE header: byteRate at offset 28, data size typically at 40 (or scan chunks)
        val byteRate = buf.getInt(28)
        if (byteRate <= 0) return 4_000L
        var offset = 12
        while (offset + 8 <= wavBytes.size) {
            val chunkId = String(wavBytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            if (chunkId == "data" && chunkSize > 0) {
                return ((chunkSize.toLong() * 1000L) / byteRate.toLong()).coerceIn(1_200L, 60_000L)
            }
            if (chunkSize < 0) break
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        val fallbackData = (wavBytes.size - 44).coerceAtLeast(1)
        return ((fallbackData.toLong() * 1000L) / byteRate.toLong()).coerceIn(1_200L, 60_000L)
    }
}

package com.lumacut.shared.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Shared local media analysis engine powered by [FfmpegKitCommandExecutor]
 * (bridged to Android FFmpeg-kit or Desktop CLI FFmpeg/FFprobe).
 *
 * Performs:
 * 1. Codec & container metadata extraction (`ffprobe`)
 * 2. Visual scene-cut detection (`select='gt(scene,...)',showinfo`)
 * 3. Audio waveform peak/RMS extraction (`s16le` mono PCM) + silence interval detection
 * 4. Automated editing suggestion synthesis (auto-split, silence trim, 4K proxy, loudness)
 *
 * Results are cached in a bounded LRU map keyed by file path, mtime, and byte size so
 * workspace switches and inspector redraws never re-run expensive analysis passes.
 */
class LocalMediaAnalysisEngine(
    private val executor: FfmpegKitCommandExecutor,
    private val tempDirectory: File = File(System.getProperty("java.io.tmpdir"), "lumacut_analysis")
) {
    private val cacheLock = Any()
    private val reportCache = object : LinkedHashMap<String, LocalMediaAnalysisReport>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LocalMediaAnalysisReport>?): Boolean {
            return size > MAX_CACHED_REPORTS
        }
    }

    val backend: FfmpegExecutionBackend get() = executor.backend
    val isAvailable: Boolean get() = executor.isAvailable

    fun getCachedReport(mediaPath: String): LocalMediaAnalysisReport? {
        val key = buildCacheKey(mediaPath)
        return synchronized(cacheLock) { reportCache[key] }
    }

    fun invalidateCache(mediaPath: String? = null) {
        synchronized(cacheLock) {
            if (mediaPath == null) {
                reportCache.clear()
            } else {
                val prefix = File(mediaPath).absolutePath
                reportCache.keys.removeIf { it.startsWith(prefix) }
            }
        }
    }

    /**
     * Runs a complete local analysis pass (metadata + scene cuts + silence ranges + waveform)
     * and generates actionable [AutomatedEditSuggestion] entries for the NLE automation layer.
     */
    suspend fun analyzeMedia(
        mediaPath: String,
        sceneThreshold: Float = 0.32f,
        minSceneGapMs: Long = 750L,
        waveformBuckets: Int = 160,
        silenceNoiseDb: Float = -35f,
        minSilenceSec: Float = 0.55f,
        forceRefresh: Boolean = false
    ): LocalMediaAnalysisReport = withContext(Dispatchers.IO) {
        val cacheKey = buildCacheKey(mediaPath)
        if (!forceRefresh) {
            synchronized(cacheLock) { reportCache[cacheKey] }?.let { return@withContext it }
        }

        val warnings = mutableListOf<String>()
        val metadata = extractCodecMetadata(mediaPath, warnings)
        val scenes = if (metadata.hasVideo || !metadata.hasAudio) {
            detectScenes(mediaPath, sceneThreshold, minSceneGapMs, warnings)
        } else {
            emptyList()
        }
        val silences = if (metadata.hasAudio || !metadata.hasVideo) {
            detectSilences(mediaPath, silenceNoiseDb, minSilenceSec, warnings)
        } else {
            emptyList()
        }
        val waveform = if (metadata.hasAudio || !metadata.hasVideo) {
            generateWaveform(
                mediaPath = mediaPath,
                targetBuckets = waveformBuckets,
                silenceRanges = silences,
                warnings = warnings
            )
        } else {
            WaveformSummary()
        }

        val suggestions = buildAutomatedSuggestions(metadata, scenes, waveform)
        val report = LocalMediaAnalysisReport(
            mediaPath = mediaPath,
            metadata = metadata,
            scenes = scenes,
            waveform = waveform,
            suggestedAutoEdits = suggestions,
            analyzedAtEpochMs = System.currentTimeMillis(),
            backend = executor.backend,
            warnings = warnings
        )

        synchronized(cacheLock) {
            reportCache[cacheKey] = report
        }
        report
    }

    suspend fun extractCodecMetadata(
        mediaPath: String,
        warnings: MutableList<String>? = null
    ): CodecMetadata = withContext(Dispatchers.IO) {
        if (!executor.isAvailable) {
            warnings?.add("FFprobe backend unavailable (${executor.backend.label})")
            return@withContext CodecMetadata(
                filePath = mediaPath,
                fileSizeBytes = runCatching { File(mediaPath).length() }.getOrDefault(0L)
            )
        }
        val args = FfmpegKitMediaCommands.buildCodecProbeArgs(mediaPath)
        val session = executor.executeFfprobe(args)
        if (!session.isSuccess || session.stdout.isBlank()) {
            warnings?.add("Codec probe returned code ${session.returnCode}")
            return@withContext CodecMetadata(
                filePath = mediaPath,
                fileSizeBytes = runCatching { File(mediaPath).length() }.getOrDefault(0L)
            )
        }
        FfmpegKitMediaCommands.parseFfprobeJson(session.stdout, mediaPath)
    }

    suspend fun detectScenes(
        mediaPath: String,
        sceneThreshold: Float = 0.32f,
        minGapMs: Long = 750L,
        warnings: MutableList<String>? = null
    ): List<DetectedSceneCut> = withContext(Dispatchers.IO) {
        if (!executor.isAvailable) {
            warnings?.add("Scene detection skipped: FFmpeg backend unavailable")
            return@withContext emptyList()
        }
        val args = FfmpegKitMediaCommands.buildSceneDetectionArgs(mediaPath, sceneThreshold)
        val session = executor.executeFfmpeg(args)
        if (!session.isSuccess) {
            warnings?.add("Scene detection exited with code ${session.returnCode}")
        }
        FfmpegKitMediaCommands.parseSceneDetectionLogs(session.combinedLogs, minGapMs = minGapMs)
    }

    suspend fun detectSilences(
        mediaPath: String,
        noiseFloorDb: Float = -35f,
        minSilenceSec: Float = 0.55f,
        warnings: MutableList<String>? = null
    ): List<SilenceSegment> = withContext(Dispatchers.IO) {
        if (!executor.isAvailable) return@withContext emptyList()
        val args = FfmpegKitMediaCommands.buildSilenceDetectionArgs(mediaPath, noiseFloorDb, minSilenceSec)
        val session = executor.executeFfmpeg(args)
        if (!session.isSuccess) {
            warnings?.add("Silence detection exited with code ${session.returnCode}")
        }
        FfmpegKitMediaCommands.parseSilenceDetectionLogs(session.combinedLogs)
    }

    suspend fun generateWaveform(
        mediaPath: String,
        targetBuckets: Int = 160,
        sampleRateHz: Int = 8000,
        silenceRanges: List<SilenceSegment> = emptyList(),
        warnings: MutableList<String>? = null
    ): WaveformSummary = withContext(Dispatchers.IO) {
        if (!executor.isAvailable) {
            warnings?.add("Waveform generation skipped: FFmpeg backend unavailable")
            return@withContext WaveformSummary(sampleRateHz = sampleRateHz, silenceRanges = silenceRanges)
        }
        tempDirectory.mkdirs()
        val tempPcm = File(tempDirectory, "wf_${UUID.randomUUID().toString().take(12)}.pcm")
        try {
            val args = FfmpegKitMediaCommands.buildWaveformPcmFileArgs(
                mediaPath = mediaPath,
                outputPcmPath = tempPcm.absolutePath,
                sampleRateHz = sampleRateHz
            )
            val session = executor.executeFfmpeg(args)
            if (!session.isSuccess || !tempPcm.exists() || tempPcm.length() == 0L) {
                warnings?.add("Waveform PCM extraction failed (code ${session.returnCode})")
                return@withContext WaveformSummary(sampleRateHz = sampleRateHz, silenceRanges = silenceRanges)
            }
            val pcmBytes = tempPcm.readBytes()
            FfmpegKitMediaCommands.computeWaveformFromPcm16Le(
                pcmBytes = pcmBytes,
                sampleRateHz = sampleRateHz,
                targetBuckets = targetBuckets,
                silenceRanges = silenceRanges
            )
        } finally {
            runCatching { if (tempPcm.exists()) tempPcm.delete() }
        }
    }

    fun buildAutomatedSuggestions(
        metadata: CodecMetadata,
        scenes: List<DetectedSceneCut>,
        waveform: WaveformSummary
    ): List<AutomatedEditSuggestion> {
        val suggestions = mutableListOf<AutomatedEditSuggestion>()

        if (metadata.is4KOrHigher) {
            suggestions += AutomatedEditSuggestion(
                id = "auto_proxy_${metadata.width}x${metadata.height}",
                kind = AutomatedEditKind.GENERATE_PROXY,
                startMs = 0L,
                endMs = metadata.durationMs,
                confidence = 0.96f,
                title = "Generate 720p Editing Proxy",
                rationale = "Source is ${metadata.resolutionLabel} (${metadata.videoCodec.uppercase()}); proxy unlocks smooth scrubbing."
            )
        }

        if (scenes.isNotEmpty()) {
            suggestions += AutomatedEditSuggestion(
                id = "auto_scenes_${scenes.size}",
                kind = AutomatedEditKind.AUTO_SPLIT_SCENE,
                startMs = scenes.first().timestampMs,
                endMs = scenes.last().timestampMs,
                confidence = scenes.map { it.confidenceScore }.average().toFloat().coerceIn(0.4f, 0.99f),
                title = "Split at ${scenes.size} Detected Scene Cuts",
                rationale = "FFmpeg visual scene detector found ${scenes.size} shot boundaries ready for instant blade splits."
            )
        }

        if (waveform.silenceRanges.isNotEmpty()) {
            val totalSilenceMs = waveform.silenceRanges.sumOf { it.durationMs }
            suggestions += AutomatedEditSuggestion(
                id = "auto_silence_${waveform.silenceRanges.size}",
                kind = AutomatedEditKind.TRIM_SILENCE,
                startMs = waveform.silenceRanges.first().startMs,
                endMs = waveform.silenceRanges.last().endMs,
                confidence = 0.88f,
                title = "Remove ${waveform.silenceRanges.size} Silent Pauses (${totalSilenceMs / 1000.0}s)",
                rationale = "Jump-cut dead air automatically while preserving natural speech pacing."
            )
        }

        if (metadata.hasAudio && waveform.peaks.isNotEmpty() && waveform.peakDb < -12f) {
            suggestions += AutomatedEditSuggestion(
                id = "auto_loudnorm",
                kind = AutomatedEditKind.NORMALIZE_LOUDNESS,
                startMs = 0L,
                endMs = metadata.durationMs,
                confidence = 0.85f,
                title = "Normalize Quiet Audio (Peak ${"%.1f".format(java.util.Locale.US, waveform.peakDb)} dBFS)",
                rationale = "Track peaks below -12 dBFS; loudness normalization raises dialogue to broadcast target."
            )
        }

        return suggestions
    }

    private fun buildCacheKey(mediaPath: String): String {
        val file = File(mediaPath)
        val abs = file.absolutePath
        val mod = runCatching { file.lastModified() }.getOrDefault(0L)
        val len = runCatching { file.length() }.getOrDefault(0L)
        return "$abs|$mod|$len"
    }

    companion object {
        private const val MAX_CACHED_REPORTS = 24
    }
}

/**
 * Desktop JVM implementation of [FfmpegKitCommandExecutor] delegating to local
 * bundled or PATH `ffmpeg` and `ffprobe` binaries with bounded timeouts and safe
 * parallel stdout/stderr draining to prevent OS pipe deadlocks.
 */
class JvmProcessFfmpegExecutor(
    private val ffmpegExecutable: String = "ffmpeg",
    private val ffprobeExecutable: String = "ffprobe",
    override val isAvailable: Boolean = true,
    private val timeoutSeconds: Long = 120L
) : FfmpegKitCommandExecutor {

    override val backend: FfmpegExecutionBackend = FfmpegExecutionBackend.DESKTOP_CLI_PROCESS

    override suspend fun executeFfmpeg(arguments: List<String>): FfmpegSessionResult =
        runProcess(ffmpegExecutable, arguments)

    override suspend fun executeFfprobe(arguments: List<String>): FfmpegSessionResult =
        runProcess(ffprobeExecutable, arguments)

    private suspend fun runProcess(executable: String, arguments: List<String>): FfmpegSessionResult =
        withContext(Dispatchers.IO) {
            val started = System.currentTimeMillis()
            val fullCmd = listOf(executable) + arguments
            val cmdLine = FfmpegKitMediaCommands.formatFfmpegKitCommand(fullCmd)
            if (!isAvailable) {
                return@withContext FfmpegSessionResult(
                    isSuccess = false,
                    returnCode = -1,
                    stderr = "FFmpeg binary unavailable",
                    commandLine = cmdLine,
                    backend = backend
                )
            }

            runCatching {
                val proc = ProcessBuilder(fullCmd).start()
                val outBytes = ByteArrayOutputStream()
                val errBytes = ByteArrayOutputStream()

                val outReader = Thread({
                    runCatching { proc.inputStream.copyTo(outBytes) }
                }, "LumaCut-ProcStdout")
                val errReader = Thread({
                    runCatching { proc.errorStream.copyTo(errBytes) }
                }, "LumaCut-ProcStderr")
                outReader.isDaemon = true
                errReader.isDaemon = true
                outReader.start()
                errReader.start()

                val finished = proc.waitFor(timeoutSeconds, TimeUnit.SECONDS)
                if (!finished) {
                    proc.destroyForcibly()
                    return@runCatching FfmpegSessionResult(
                        isSuccess = false,
                        returnCode = -2,
                        stdout = outBytes.toString(Charsets.UTF_8),
                        stderr = "Process timed out after ${timeoutSeconds}s",
                        durationMs = System.currentTimeMillis() - started,
                        commandLine = cmdLine,
                        backend = backend
                    )
                }

                outReader.join(2000L)
                errReader.join(2000L)
                val code = proc.exitValue()
                FfmpegSessionResult(
                    isSuccess = code == 0,
                    returnCode = code,
                    stdout = outBytes.toString(Charsets.UTF_8),
                    stderr = errBytes.toString(Charsets.UTF_8),
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }.getOrElse { err ->
                FfmpegSessionResult(
                    isSuccess = false,
                    returnCode = -1,
                    stderr = err.message ?: "Failed to spawn $executable",
                    durationMs = System.currentTimeMillis() - started,
                    commandLine = cmdLine,
                    backend = backend
                )
            }
        }
}

package com.lumacut.shared.media

/**
 * Identifies the concrete runtime backend executing FFmpeg / FFprobe commands.
 */
enum class FfmpegExecutionBackend(val label: String) {
    FFMPEG_KIT("FFmpeg-kit Native"),
    DESKTOP_CLI_PROCESS("Desktop FFmpeg CLI"),
    ANDROID_MEDIA_EXTRACTOR_FALLBACK("Android MediaExtractor Fallback")
}

/**
 * Result returned by an FFmpeg or FFprobe command execution session.
 */
data class FfmpegSessionResult(
    val isSuccess: Boolean,
    val returnCode: Int,
    val stdout: String = "",
    val stderr: String = "",
    val durationMs: Long = 0L,
    val commandLine: String = "",
    val backend: FfmpegExecutionBackend = FfmpegExecutionBackend.DESKTOP_CLI_PROCESS
) {
    val combinedLogs: String
        get() = buildString {
            if (stdout.isNotBlank()) append(stdout)
            if (stdout.isNotBlank() && stderr.isNotBlank()) append('\n')
            if (stderr.isNotBlank()) append(stderr)
        }
}

/**
 * Platform-agnostic command executor bridged to:
 * - Android: `FFmpegKit` / `FFprobeKit` (`com.arthenica.ffmpegkit`)
 * - Desktop JVM: bundled or PATH `ffmpeg` / `ffprobe` processes
 * - Unit Tests: deterministic fake executors
 */
interface FfmpegKitCommandExecutor {
    val backend: FfmpegExecutionBackend
    val isAvailable: Boolean
    suspend fun executeFfmpeg(arguments: List<String>): FfmpegSessionResult
    suspend fun executeFfprobe(arguments: List<String>): FfmpegSessionResult
}

data class MediaStreamInfo(
    val index: Int,
    val codecType: String,
    val codecName: String,
    val profile: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val pixelFormat: String = "",
    val colorSpace: String = "",
    val sampleRateHz: Int = 0,
    val channels: Int = 0,
    val channelLayout: String = "",
    val bitrateBps: Long = 0L,
    val durationMs: Long = 0L
)

/**
 * Complete container, video, and audio codec metadata extracted via FFprobe.
 */
data class CodecMetadata(
    val filePath: String,
    val containerFormat: String = "unknown",
    val durationMs: Long = 0L,
    val bitrateBps: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val videoCodec: String = "",
    val videoProfile: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val pixelFormat: String = "",
    val colorSpace: String = "",
    val audioCodec: String = "",
    val sampleRateHz: Int = 0,
    val audioChannels: Int = 0,
    val channelLayout: String = "",
    val hasVideo: Boolean = false,
    val hasAudio: Boolean = false,
    val streams: List<MediaStreamInfo> = emptyList()
) {
    val is4KOrHigher: Boolean
        get() = width >= 3840 || height >= 2160

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Audio / Unknown"

    val summaryLine: String
        get() = buildList {
            if (hasVideo) {
                add("${videoCodec.uppercase().ifBlank { "VIDEO" }} $resolutionLabel")
                if (frameRate > 0f) add("${"%.2f".format(java.util.Locale.US, frameRate)} fps")
            }
            if (hasAudio) {
                val chLabel = when (audioChannels) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    0 -> ""
                    else -> "${audioChannels}ch"
                }
                val srLabel = if (sampleRateHz > 0) "${sampleRateHz / 1000}kHz" else ""
                add(listOf(audioCodec.uppercase(), chLabel, srLabel).filter { it.isNotBlank() }.joinToString(" "))
            }
            if (containerFormat.isNotBlank() && containerFormat != "unknown") {
                add(containerFormat.uppercase())
            }
        }.joinToString(" • ").ifBlank { "Unprobed media" }
}

enum class SceneCutReason(val label: String) {
    VISUAL_CUT("Visual Cut"),
    FADE_BOUNDARY("Fade Boundary"),
    SILENCE_BOUNDARY("Silence Boundary")
}

data class DetectedSceneCut(
    val timestampMs: Long,
    val confidenceScore: Float,
    val frameIndex: Int = 0,
    val reason: SceneCutReason = SceneCutReason.VISUAL_CUT
)

data class SilenceSegment(
    val startMs: Long,
    val endMs: Long
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

/**
 * Downsampled audio waveform peaks, RMS envelope, and silence spans generated locally via FFmpeg.
 */
data class WaveformSummary(
    val sampleRateHz: Int = 8000,
    val bucketDurationMs: Long = 0L,
    val peaks: List<Float> = emptyList(),
    val rmsLevels: List<Float> = emptyList(),
    val peakDb: Float = -96f,
    val silenceRanges: List<SilenceSegment> = emptyList()
)

enum class AutomatedEditKind(val label: String) {
    AUTO_SPLIT_SCENE("Auto-Split Scenes"),
    TRIM_SILENCE("Trim Dead-Air Silence"),
    GENERATE_PROXY("Generate 720p Proxy"),
    NORMALIZE_LOUDNESS("Normalize Audio Level")
}

data class AutomatedEditSuggestion(
    val id: String,
    val kind: AutomatedEditKind,
    val startMs: Long,
    val endMs: Long,
    val confidence: Float,
    val title: String,
    val rationale: String
)

/**
 * Unified local media analysis report serving as the foundation for LumaCut's
 * automated editing features (Smart Scene Split, Jump-Cut Silence Removal, Auto-Proxy, Loudness).
 */
data class LocalMediaAnalysisReport(
    val mediaPath: String,
    val metadata: CodecMetadata,
    val scenes: List<DetectedSceneCut> = emptyList(),
    val waveform: WaveformSummary = WaveformSummary(),
    val suggestedAutoEdits: List<AutomatedEditSuggestion> = emptyList(),
    val analyzedAtEpochMs: Long = System.currentTimeMillis(),
    val backend: FfmpegExecutionBackend = FfmpegExecutionBackend.DESKTOP_CLI_PROCESS,
    val warnings: List<String> = emptyList()
)

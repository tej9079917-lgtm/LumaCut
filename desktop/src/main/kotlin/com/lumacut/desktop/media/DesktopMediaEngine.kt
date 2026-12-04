package com.lumacut.desktop.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.lumacut.shared.FfmpegCommandBuilder
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedExportConfig
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedVideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.coroutines.coroutineContext

data class MediaProbeResult(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val hasAudioStream: Boolean
)

data class FfmpegAvailability(
    val isAvailable: Boolean,
    val ffmpegPath: String,
    val ffprobePath: String,
    val sourceLabel: String
)

/**
 * Windows / JVM Media Engine powered by bundled or system FFmpeg & FFprobe.
 * Handles probing, live color-graded frame extraction, freeze-frame PNG capture,
 * synchronized audio preview (honoring Mute All Clips + Track Solo + Fades), and MP4 export.
 */
class DesktopMediaEngine {

    private val frameCache = ConcurrentHashMap<String, ImageBitmap>()
    @Volatile
    private var activeExportProcess: Process? = null
    @Volatile
    private var activeAudioProcess: Process? = null
    @Volatile
    private var activeAudioLine: SourceDataLine? = null

    val availability: FfmpegAvailability by lazy { resolveFfmpeg() }

    private fun resolveFfmpeg(): FfmpegAvailability {
        val isWindows = System.getProperty("os.name", "").lowercase(Locale.US).contains("win")
        val ffmpegBin = if (isWindows) "ffmpeg.exe" else "ffmpeg"
        val ffprobeBin = if (isWindows) "ffprobe.exe" else "ffprobe"

        val candidateDirs = buildList {
            System.getProperty("compose.application.resources.dir")?.let { add(File(it)) }
            add(File("desktop/resources/windows"))
            add(File("resources"))
            add(File("app/resources"))
            add(File("."))
        }

        for (dir in candidateDirs) {
            val ff = File(dir, ffmpegBin)
            val fp = File(dir, ffprobeBin)
            if (ff.exists() && ff.isFile) {
                return FfmpegAvailability(
                    isAvailable = true,
                    ffmpegPath = ff.absolutePath,
                    ffprobePath = if (fp.exists()) fp.absolutePath else ffprobeBin,
                    sourceLabel = "Bundled FFmpeg"
                )
            }
        }

        val onPath = runCatching {
            val proc = ProcessBuilder(ffmpegBin, "-version").redirectErrorStream(true).start()
            proc.waitFor() == 0
        }.getOrDefault(false)

        return if (onPath) {
            FfmpegAvailability(true, ffmpegBin, ffprobeBin, "System FFmpeg")
        } else {
            FfmpegAvailability(false, ffmpegBin, ffprobeBin, "FFmpeg Not Found")
        }
    }

    suspend fun probeMedia(file: File): MediaProbeResult = withContext(Dispatchers.IO) {
        if (!availability.isAvailable) {
            return@withContext MediaProbeResult(durationMs = 8_000L, width = 1920, height = 1080, hasAudioStream = true)
        }
        val result = runCatching {
            val cmd = listOf(
                availability.ffprobePath,
                "-v", "error",
                "-show_entries", "format=duration:stream=codec_type,width,height",
                "-of", "default=noprint_wrappers=1",
                file.absolutePath
            )
            val proc = ProcessBuilder(cmd).redirectErrorStream(true).start()
            val output = proc.inputStream.bufferedReader().readText()
            proc.waitFor()

            var durationMs = 5_000L
            var width = 1920
            var height = 1080
            var hasAudio = false

            output.lineSequence().forEach { line ->
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("duration=") -> {
                        val secs = trimmed.removePrefix("duration=").toDoubleOrNull()
                        if (secs != null && secs > 0.05) {
                            durationMs = (secs * 1000.0).toLong().coerceAtLeast(250L)
                        }
                    }
                    trimmed.startsWith("width=") -> {
                        trimmed.removePrefix("width=").toIntOrNull()?.takeIf { it > 0 }?.let { width = it }
                    }
                    trimmed.startsWith("height=") -> {
                        trimmed.removePrefix("height=").toIntOrNull()?.takeIf { it > 0 }?.let { height = it }
                    }
                    trimmed == "codec_type=audio" -> hasAudio = true
                }
            }
            MediaProbeResult(durationMs = durationMs, width = width, height = height, hasAudioStream = hasAudio)
        }
        result.getOrDefault(MediaProbeResult(durationMs = 5_000L, width = 1920, height = 1080, hasAudioStream = true))
    }

    suspend fun extractFrame(
        clip: SharedVideoClip,
        sourceTimeMs: Long
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (clip.isFreezeFrame && clip.colorGrade.isIdentity) {
            val file = File(clip.filePath)
            if (file.exists()) {
                return@withContext runCatching {
                    Image.makeFromEncoded(file.readBytes()).toComposeImageBitmap()
                }.getOrNull()
            }
        }
        if (!availability.isAvailable) return@withContext null

        val bucketMs = if (clip.isFreezeFrame) 0L else (sourceTimeMs.coerceIn(0L, clip.sourceDurationMs) / 100L) * 100L
        val colorChain = FfmpegCommandBuilder.buildColorFilterChain(clip.colorGrade)
        val key = "${clip.filePath}@$bucketMs#$colorChain"
        frameCache[key]?.let { return@withContext it }

        val secStr = String.format(Locale.US, "%.3f", bucketMs / 1000.0)
        val vf = if (colorChain.isNotEmpty()) "scale=960:-2,$colorChain" else "scale=960:-2"

        val bitmap = runCatching {
            val cmd = buildList {
                add(availability.ffmpegPath)
                add("-hide_banner")
                add("-loglevel")
                add("error")
                if (!clip.isFreezeFrame) {
                    add("-ss")
                    add(secStr)
                }
                add("-i")
                add(clip.filePath)
                add("-frames:v")
                add("1")
                add("-vf")
                add(vf)
                add("-f")
                add("image2pipe")
                add("-vcodec")
                add("png")
                add("-")
            }
            val proc = ProcessBuilder(cmd).start()
            val bytes = proc.inputStream.readBytes()
            proc.waitFor()
            if (bytes.isEmpty()) null else Image.makeFromEncoded(bytes).toComposeImageBitmap()
        }.getOrNull()

        if (bitmap != null) {
            if (frameCache.size > 90) frameCache.clear()
            frameCache[key] = bitmap
        }
        bitmap
    }

    /**
     * Captures a full-resolution PNG snapshot of [clip] at [sourceTimeMs] for Freeze Frame insertion.
     */
    suspend fun captureFreezeFramePng(
        clip: SharedVideoClip,
        sourceTimeMs: Long
    ): File? = withContext(Dispatchers.IO) {
        if (!availability.isAvailable) return@withContext null
        val freezeDir = File(System.getProperty("java.io.tmpdir"), "lumacut_freeze_frames").apply { mkdirs() }
        val outFile = File(freezeDir, "freeze_${UUID.randomUUID()}.png")
        val secStr = String.format(Locale.US, "%.3f", sourceTimeMs.coerceIn(0L, clip.sourceDurationMs) / 1000.0)
        val ok = runCatching {
            val cmd = listOf(
                availability.ffmpegPath,
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-ss", secStr,
                "-i", clip.filePath,
                "-frames:v", "1",
                outFile.absolutePath
            )
            val proc = ProcessBuilder(cmd).start()
            proc.waitFor() == 0 && outFile.exists() && outFile.length() > 0L
        }.getOrDefault(false)
        if (ok) outFile else null
    }

    suspend fun startAudioPreview(
        timeline: SharedTimelineState,
        startPlayheadMs: Long
    ) = withContext(Dispatchers.IO) {
        stopAudioPreview()
        if (!availability.isAvailable) return@withContext
        val hasAudibleVideo = timeline.videoClips.any {
            !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        val audibleAudio = timeline.audioClips.filter { it.effectiveAudible(timeline.trackFlags) }
        if (!hasAudibleVideo && audibleAudio.isEmpty()) return@withContext

        val args = buildAudioPreviewCommand(timeline, startPlayheadMs, audibleAudio) ?: return@withContext
        runCatching {
            val proc = ProcessBuilder(args).start()
            activeAudioProcess = proc

            val format = AudioFormat(48000f, 16, 2, true, false)
            val line = AudioSystem.getSourceDataLine(format)
            line.open(format, 16384)
            line.start()
            activeAudioLine = line

            val buffer = ByteArray(4096)
            val stream = proc.inputStream
            while (coroutineContext.isActive && activeAudioProcess === proc) {
                val read = stream.read(buffer)
                if (read <= 0) break
                line.write(buffer, 0, read)
            }
            line.drain()
            line.stop()
            line.close()
        }
    }

    fun stopAudioPreview() {
        activeAudioProcess?.let { proc -> runCatching { proc.destroyForcibly() } }
        activeAudioProcess = null
        activeAudioLine?.let { line ->
            runCatching {
                line.stop()
                line.flush()
                line.close()
            }
        }
        activeAudioLine = null
    }

    private fun buildAudioPreviewCommand(
        timeline: SharedTimelineState,
        startPlayheadMs: Long,
        audibleAudio: List<SharedAudioClip>
    ): List<String>? {
        val args = mutableListOf(
            availability.ffmpegPath,
            "-hide_banner",
            "-loglevel", "error"
        )

        val filterChains = mutableListOf<String>()
        val mixInputs = mutableListOf<String>()
        var inputIdx = 0

        val hasAudibleVideo = timeline.videoClips.any {
            !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        if (hasAudibleVideo && timeline.videoClips.isNotEmpty()) {
            val videoAudioLabels = mutableListOf<String>()
            timeline.videoClips.forEachIndexed { idx, clip ->
                val label = "[va$idx]"
                if (clip.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)) {
                    val durSec = String.format(Locale.US, "%.3f", clip.durationMs / 1000.0)
                    filterChains += "anullsrc=channel_layout=stereo:sample_rate=48000,atrim=duration=$durSec,asetpts=PTS-STARTPTS$label"
                } else {
                    args += listOf("-i", clip.filePath)
                    val myIdx = inputIdx++
                    val startSec = String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0)
                    val endSec = String.format(Locale.US, "%.3f", clip.trimEndMs / 1000.0)
                    val vol = String.format(Locale.US, "%.3f", clip.volume.coerceIn(0f, 2f))
                    val atempo = FfmpegCommandBuilder.buildAtempoChain(clip.safeSpeed)
                    val fades = FfmpegCommandBuilder.buildAudioFadeChain(clip.durationMs, clip.fadeInMs, clip.fadeOutMs)
                    filterChains += buildString {
                        append("[$myIdx:a]atrim=start=$startSec:end=$endSec,asetpts=PTS-STARTPTS,")
                        if (clip.isReversed) append("areverse,")
                        if (atempo.isNotEmpty()) append(atempo).append(",")
                        append("volume=$vol,")
                        if (fades.isNotEmpty()) append(fades).append(",")
                        append("aformat=sample_rates=48000:channel_layouts=stereo$label")
                    }
                }
                videoAudioLabels += label
            }
            filterChains += "${videoAudioLabels.joinToString("")}concat=n=${videoAudioLabels.size}:v=0:a=1[vbus]"
            mixInputs += "[vbus]"
        }

        audibleAudio.forEachIndexed { idx, audio ->
            args += listOf("-i", audio.filePath)
            val myIdx = inputIdx++
            val label = "[m$idx]"
            val startSec = String.format(Locale.US, "%.3f", audio.trimStartMs / 1000.0)
            val endSec = String.format(Locale.US, "%.3f", audio.trimEndMs / 1000.0)
            val vol = String.format(Locale.US, "%.3f", audio.volume.coerceIn(0f, 2f))
            val delay = audio.startTimeMs.coerceAtLeast(0L)
            val fades = FfmpegCommandBuilder.buildAudioFadeChain(audio.durationMs, audio.fadeInMs, audio.fadeOutMs)
            filterChains += buildString {
                append("[$myIdx:a]atrim=start=$startSec:end=$endSec,asetpts=PTS-STARTPTS,")
                append("volume=$vol,")
                if (fades.isNotEmpty()) append(fades).append(",")
                append("aformat=sample_rates=48000:channel_layouts=stereo")
                if (delay > 0L) append(",adelay=${delay}|${delay}")
                append(label)
            }
            mixInputs += label
        }

        if (mixInputs.isEmpty()) return null

        val seekSec = String.format(Locale.US, "%.3f", startPlayheadMs.coerceAtLeast(0L) / 1000.0)
        val finalLabel = if (mixInputs.size == 1) {
            filterChains += "${mixInputs[0]}atrim=start=$seekSec,asetpts=PTS-STARTPTS[outa]"
            "[outa]"
        } else {
            filterChains += "${mixInputs.joinToString("")}amix=inputs=${mixInputs.size}:duration=longest:dropout_transition=0:normalize=0,atrim=start=$seekSec,asetpts=PTS-STARTPTS[outa]"
            "[outa]"
        }

        args += listOf(
            "-filter_complex", filterChains.joinToString(";"),
            "-map", finalLabel,
            "-f", "s16le",
            "-acodec", "pcm_s16le",
            "-ar", "48000",
            "-ac", "2",
            "pipe:1"
        )
        return args
    }

    suspend fun exportMp4(
        timeline: SharedTimelineState,
        config: SharedExportConfig,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!availability.isAvailable) {
            return@withContext Result.failure(
                IllegalStateException("FFmpeg was not found. Install FFmpeg or use the Windows release bundle.")
            )
        }
        if (timeline.videoClips.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Import at least one video clip before exporting."))
        }

        val outFile = File(config.outputPath)
        outFile.parentFile?.mkdirs()

        val cmd = FfmpegCommandBuilder.buildExportCommand(
            ffmpegExecutable = availability.ffmpegPath,
            timeline = timeline,
            config = config
        )

        val totalUs = (timeline.videoDurationMs.coerceAtLeast(100L)) * 1000L
        val errorTail = StringBuilder()

        val result = runCatching {
            val proc = ProcessBuilder(cmd).start()
            activeExportProcess = proc

            val stderrThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(proc.errorStream)).useLines { lines ->
                        lines.forEach { line ->
                            if (errorTail.length < 1500) errorTail.appendLine(line)
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            BufferedReader(InputStreamReader(proc.inputStream)).useLines { lines ->
                lines.forEach { line ->
                    if (line.startsWith("out_time_us=")) {
                        val us = line.removePrefix("out_time_us=").trim().toLongOrNull() ?: 0L
                        val pct = (us.toFloat() / totalUs.toFloat()).coerceIn(0f, 0.99f)
                        onProgress(pct, "Rendering ${(pct * 100).toInt()}%...")
                    } else if (line == "progress=end") {
                        onProgress(1f, "Finalizing MP4...")
                    }
                }
            }

            val exitCode = proc.waitFor()
            stderrThread.join(1000L)
            activeExportProcess = null

            if (exitCode != 0) {
                throw IllegalStateException(
                    "FFmpeg export failed (exit $exitCode): ${errorTail.toString().trim().ifBlank { "Unknown error" }}"
                )
            }
            if (!outFile.exists() || outFile.length() == 0L) {
                throw IllegalStateException("Export finished but output file was not written.")
            }
            outFile
        }

        activeExportProcess = null
        result
    }

    fun cancelExport() {
        activeExportProcess?.let { proc -> runCatching { proc.destroyForcibly() } }
        activeExportProcess = null
    }

    fun release() {
        cancelExport()
        stopAudioPreview()
        frameCache.clear()
    }
}

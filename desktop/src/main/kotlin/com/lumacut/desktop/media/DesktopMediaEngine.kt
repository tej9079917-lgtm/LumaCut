package com.lumacut.desktop.media

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.lumacut.shared.FfmpegCommandBuilder
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedExportConfig
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedVideoClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.util.Collections
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import kotlin.coroutines.coroutineContext

enum class PreviewPerformanceMode(
    val maxHeight: Int,
    val targetFps: Int,
    val jpegQuality: Int,
    val label: String
) {
    BALANCED_720P(720, 24, 5, "720p Balanced"),
    ECO_540P(540, 20, 6, "540p Eco"),
    ULTRA_LIGHT_480P(480, 15, 7, "480p Light");

    fun next(): PreviewPerformanceMode = when (this) {
        BALANCED_720P -> ECO_540P
        ECO_540P -> ULTRA_LIGHT_480P
        ULTRA_LIGHT_480P -> BALANCED_720P
    }
}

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
 * Safely decodes an encoded PNG/JPEG/WebP byte buffer into a Compose [ImageBitmap]
 * while immediately disposing the native off-heap Skia [Image] handle via `.use {}`.
 */
object SkiaBitmapUtil {
    fun decodeBitmap(bytes: ByteArray): ImageBitmap? {
        if (bytes.isEmpty()) return null
        return runCatching {
            Image.makeFromEncoded(bytes).use { skiaImage ->
                skiaImage.toComposeImageBitmap()
            }
        }.getOrNull()
    }
}

/**
 * Streaming MJPEG frame boundary splitter for FFmpeg `image2pipe -vcodec mjpeg`.
 * Detects JPEG Start-Of-Image (0xFF 0xD8) and End-Of-Image (0xFF 0xD9) markers across
 * arbitrary chunk sizes without allocating unbounded buffers.
 */
class JpegStreamFrameSplitter(
    private val maxFrameBytes: Int = 4 * 1024 * 1024,
    private val onFrame: (ByteArray) -> Unit
) {
    private val buffer = ByteArrayOutputStream(64 * 1024)
    private var inFrame = false
    private var prevByte = -1

    fun feed(chunk: ByteArray, length: Int) {
        val safeLen = length.coerceAtMost(chunk.size)
        for (i in 0 until safeLen) {
            val b = chunk[i].toInt() and 0xFF
            if (!inFrame) {
                if (prevByte == 0xFF && b == 0xD8) {
                    buffer.reset()
                    buffer.write(0xFF)
                    buffer.write(0xD8)
                    inFrame = true
                }
            } else {
                buffer.write(b)
                if (buffer.size() > maxFrameBytes) {
                    // Guard against corrupt streams exhausting heap
                    buffer.reset()
                    inFrame = false
                } else if (prevByte == 0xFF && b == 0xD9) {
                    onFrame(buffer.toByteArray())
                    buffer.reset()
                    inFrame = false
                }
            }
            prevByte = b
        }
    }
}

/**
 * Laptop-safe Windows / JVM Media Engine powered by bundled or system FFmpeg & FFprobe.
 *
 * Key stability & performance guarantees:
 * - Single persistent streaming FFmpeg MJPEG pipe during playback (NEVER spawns per-frame processes).
 * - Single-flight serialized scrubber with immediate kill of superseded scrub processes.
 * - Strict `-threads 2` CPU cap & `Redirect.DISCARD` on stderr to prevent pipe deadlocks and thermal throttling.
 * - Mandatory `.use {}` on all native Skia Image decodes + bounded 20-frame LRU cache.
 * - Global child-process registry + JVM shutdown hook guaranteeing zero orphaned `ffmpeg.exe` processes.
 */
class DesktopMediaEngine {

    private val cacheLock = Any()
    private val frameCache = object : LinkedHashMap<String, ImageBitmap>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean {
            return size > MAX_FRAME_CACHE_ENTRIES
        }
    }

    private val scrubMutex = Mutex()
    private val activeProcesses: MutableSet<Process> = Collections.synchronizedSet(mutableSetOf())

    @Volatile
    private var activePlaybackProcess: Process? = null
    @Volatile
    private var activeScrubProcess: Process? = null
    @Volatile
    private var activeExportProcess: Process? = null
    @Volatile
    private var activeAudioProcess: Process? = null
    @Volatile
    private var activeAudioLine: SourceDataLine? = null

    private val shutdownHook = Thread({ killAllProcesses() }, "LumaCut-FFmpegShutdownHook")

    init {
        runCatching { Runtime.getRuntime().addShutdownHook(shutdownHook) }
    }

    val availability: FfmpegAvailability by lazy { resolveFfmpeg() }

    private fun registerProcess(proc: Process) {
        activeProcesses.add(proc)
    }

    private fun unregisterAndKill(proc: Process?) {
        if (proc == null) return
        activeProcesses.remove(proc)
        runCatching {
            if (proc.isAlive) {
                proc.destroyForcibly()
            }
        }
    }

    fun killAllProcesses() {
        val snapshot = synchronized(activeProcesses) { activeProcesses.toList() }
        activeProcesses.clear()
        snapshot.forEach { proc ->
            runCatching {
                if (proc.isAlive) proc.destroyForcibly()
            }
        }
    }

    fun activeProcessCount(): Int = synchronized(activeProcesses) {
        activeProcesses.removeAll { !it.isAlive }
        activeProcesses.size
    }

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
            val proc = ProcessBuilder(ffmpegBin, "-version")
                .redirectErrorStream(true)
                .start()
            proc.inputStream.bufferedReader().readText()
            proc.waitFor(4, TimeUnit.SECONDS) && proc.exitValue() == 0
        }.getOrDefault(false)

        return if (onPath) {
            FfmpegAvailability(true, ffmpegBin, ffprobeBin, "System FFmpeg")
        } else {
            FfmpegAvailability(false, ffmpegBin, ffprobeBin, "FFmpeg Not Found")
        }
    }

    suspend fun probeMedia(file: File): MediaProbeResult = withContext(Dispatchers.IO) {
        val lower = file.name.lowercase(Locale.US)
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")) {
            val dims = runCatching {
                Image.makeFromEncoded(file.readBytes()).use { img -> img.width to img.height }
            }.getOrDefault(1920 to 1080)
            return@withContext MediaProbeResult(
                durationMs = 5_000L,
                width = dims.first.coerceAtLeast(16),
                height = dims.second.coerceAtLeast(16),
                hasAudioStream = false
            )
        }
        if (!availability.isAvailable) {
            return@withContext MediaProbeResult(durationMs = 8_000L, width = 1920, height = 1080, hasAudioStream = true)
        }
        var proc: Process? = null
        val result = runCatching {
            val cmd = listOf(
                availability.ffprobePath,
                "-v", "error",
                "-show_entries", "format=duration:stream=codec_type,width,height",
                "-of", "default=noprint_wrappers=1",
                file.absolutePath
            )
            val process = ProcessBuilder(cmd).redirectErrorStream(true).start()
            proc = process
            registerProcess(process)
            val output = process.inputStream.bufferedReader().readText()
            process.waitFor(8, TimeUnit.SECONDS)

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
        unregisterAndKill(proc)
        result.getOrDefault(MediaProbeResult(durationMs = 5_000L, width = 1920, height = 1080, hasAudioStream = true))
    }

    /**
     * Streams continuous MJPEG preview frames from a SINGLE persistent FFmpeg process for [clip]
     * from [startSourceMs] to [endSourceMs], paced cleanly to [mode.targetFps].
     * Automatically destroys the FFmpeg child process in `finally` on completion or cancellation.
     */
    suspend fun streamClipPlaybackFrames(
        clip: SharedVideoClip,
        startSourceMs: Long,
        endSourceMs: Long,
        mode: PreviewPerformanceMode,
        onFrame: (bitmap: ImageBitmap, elapsedTimelineMs: Long) -> Unit
    ) = withContext(Dispatchers.IO) {
        val safeStart = startSourceMs.coerceIn(0L, clip.sourceDurationMs)
        val safeEnd = endSourceMs.coerceIn(safeStart + 40L, clip.sourceDurationMs.coerceAtLeast(safeStart + 40L))
        val sourceSpanMs = (safeEnd - safeStart).coerceAtLeast(40L)
        val timelineSpanMs = (sourceSpanMs / clip.safeSpeed).toLong().coerceAtLeast(40L)
        val frameIntervalMs = (1000L / mode.targetFps.coerceIn(10, 30)).coerceAtLeast(33L)

        // Still images / freeze frames need zero FFmpeg processes during playback
        if (clip.isFreezeFrame) {
            val stillBmp = extractFrame(clip, 0L, mode)
            val startWall = System.currentTimeMillis()
            while (coroutineContext.isActive) {
                val elapsed = System.currentTimeMillis() - startWall
                if (stillBmp != null) {
                    onFrame(stillBmp, elapsed.coerceAtMost(timelineSpanMs))
                }
                if (elapsed >= timelineSpanMs) break
                delay(frameIntervalMs)
            }
            return@withContext
        }

        if (!availability.isAvailable) {
            val startWall = System.currentTimeMillis()
            while (coroutineContext.isActive) {
                val elapsed = System.currentTimeMillis() - startWall
                if (elapsed >= timelineSpanMs) break
                delay(frameIntervalMs)
            }
            return@withContext
        }

        stopPlaybackStream()
        val vfChain = buildPreviewFilterChain(
            clip = clip,
            maxHeight = mode.maxHeight,
            targetFps = mode.targetFps,
            includeSpeed = true
        )
        val seekSec = String.format(Locale.US, "%.3f", safeStart / 1000.0)
        val durSec = String.format(Locale.US, "%.3f", (sourceSpanMs / 1000.0).coerceAtLeast(0.05))

        val cmd = listOf(
            availability.ffmpegPath,
            "-hide_banner",
            "-loglevel", "error",
            "-threads", "2",
            "-ss", seekSec,
            "-i", clip.filePath,
            "-t", durSec,
            "-an",
            "-vf", vfChain,
            "-f", "image2pipe",
            "-strict", "-1",
            "-vcodec", "mjpeg",
            "-q:v", mode.jpegQuality.toString(),
            "-"
        )

        var proc: Process? = null
        try {
            val started = ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            proc = started
            activePlaybackProcess = started
            registerProcess(started)

            val stream = started.inputStream
            val readBuf = ByteArray(16384)
            var firstFrameWallMs = -1L
            var frameIndex = 0L

            val pendingFrames = ArrayDeque<ByteArray>(2)
            val splitter = JpegStreamFrameSplitter { jpegBytes ->
                // Drop stale queued frame if decoding fell behind to prevent backlog
                if (pendingFrames.size >= 2) pendingFrames.removeFirst()
                pendingFrames.addLast(jpegBytes)
            }

            while (coroutineContext.isActive && activePlaybackProcess === started) {
                val read = stream.read(readBuf)
                if (read <= 0) break
                splitter.feed(readBuf, read)

                while (pendingFrames.isNotEmpty() && coroutineContext.isActive) {
                    val jpeg = pendingFrames.removeFirst()
                    val bmp = SkiaBitmapUtil.decodeBitmap(jpeg)
                    if (bmp != null) {
                        val now = System.currentTimeMillis()
                        if (firstFrameWallMs < 0L) {
                            firstFrameWallMs = now
                        }
                        val targetElapsed = frameIndex * frameIntervalMs
                        frameIndex++
                        val nowElapsed = now - firstFrameWallMs
                        val waitMs = targetElapsed - nowElapsed
                        if (waitMs > 4L) {
                            delay(waitMs.coerceAtMost(100L))
                        }
                        val actualElapsed = (System.currentTimeMillis() - firstFrameWallMs).coerceAtMost(timelineSpanMs)
                        onFrame(bmp, actualElapsed)
                    }
                }
            }
        } catch (_: Throwable) {
            // Stream cancelled or source ended cleanly
        } finally {
            if (activePlaybackProcess === proc) {
                activePlaybackProcess = null
            }
            unregisterAndKill(proc)
        }
    }

    fun stopPlaybackStream() {
        val proc = activePlaybackProcess
        activePlaybackProcess = null
        unregisterAndKill(proc)
    }

    /**
     * Single-flight serialized frame scrubber for paused/seek previews and V2+ overlay thumbnails.
     * Immediately kills any superseded scrub process before launching a new one, uses fast MJPEG
     * with `-threads 2`, discards stderr, and caches decoded bitmaps in a bounded 20-entry LRU.
     */
    suspend fun extractFrame(
        clip: SharedVideoClip,
        sourceTimeMs: Long,
        mode: PreviewPerformanceMode = PreviewPerformanceMode.BALANCED_720P,
        maxHeightOverride: Int? = null
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val maxH = (maxHeightOverride ?: mode.maxHeight).coerceIn(180, 1080)
        val bucketMs = if (clip.isFreezeFrame) 0L else (sourceTimeMs.coerceIn(0L, clip.sourceDurationMs) / 100L) * 100L
        val colorChain = FfmpegCommandBuilder.buildColorFilterChain(clip.colorGrade)
        val flipTag = "${if (clip.flipHorizontal) "H" else ""}${if (clip.flipVertical) "V" else ""}"
        val key = "${clip.filePath}@$bucketMs#$maxH#$colorChain#$flipTag"

        synchronized(cacheLock) { frameCache[key] }?.let { return@withContext it }

        if (clip.isFreezeFrame && colorChain.isEmpty() && flipTag.isEmpty()) {
            val file = File(clip.filePath)
            if (file.exists()) {
                val bmp = runCatching { SkiaBitmapUtil.decodeBitmap(file.readBytes()) }.getOrNull()
                if (bmp != null) {
                    synchronized(cacheLock) { frameCache[key] = bmp }
                    return@withContext bmp
                }
            }
        }
        if (!availability.isAvailable) return@withContext null

        // Pre-empt any previous still-running scrub process so laptop never piles FFmpeg instances
        activeScrubProcess?.let { unregisterAndKill(it) }

        scrubMutex.withLock {
            if (!coroutineContext.isActive) return@withLock null
            synchronized(cacheLock) { frameCache[key] }?.let { return@withLock it }

            val secStr = String.format(Locale.US, "%.3f", bucketMs / 1000.0)
            val vf = buildPreviewFilterChain(
                clip = clip,
                maxHeight = maxH,
                targetFps = null,
                includeSpeed = false
            )

            var proc: Process? = null
            val bitmap = try {
                val cmd = buildList {
                    add(availability.ffmpegPath)
                    add("-hide_banner")
                    add("-loglevel")
                    add("error")
                    add("-threads")
                    add("2")
                    if (!clip.isFreezeFrame) {
                        add("-ss")
                        add(secStr)
                    }
                    add("-i")
                    add(clip.filePath)
                    add("-an")
                    add("-frames:v")
                    add("1")
                    add("-vf")
                    add(vf)
                    add("-f")
                    add("image2pipe")
                    add("-strict")
                    add("-1")
                    add("-vcodec")
                    add("mjpeg")
                    add("-q:v")
                    add(mode.jpegQuality.toString())
                    add("-")
                }
                val started = ProcessBuilder(cmd)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start()
                proc = started
                activeScrubProcess = started
                registerProcess(started)

                val bytes = started.inputStream.readBytes()
                started.waitFor(4, TimeUnit.SECONDS)
                SkiaBitmapUtil.decodeBitmap(bytes)
            } catch (_: Throwable) {
                null
            } finally {
                if (activeScrubProcess === proc) activeScrubProcess = null
                unregisterAndKill(proc)
            }

            if (bitmap != null) {
                synchronized(cacheLock) { frameCache[key] = bitmap }
            }
            bitmap
        }
    }

    private fun buildPreviewFilterChain(
        clip: SharedVideoClip,
        maxHeight: Int,
        targetFps: Int?,
        includeSpeed: Boolean
    ): String {
        val parts = mutableListOf("scale=-2:$maxHeight:force_original_aspect_ratio=decrease")
        if (includeSpeed && kotlin.math.abs(clip.safeSpeed - 1.0f) > 0.02f) {
            val inv = String.format(Locale.US, "%.4f", 1.0f / clip.safeSpeed)
            parts += "setpts=$inv*PTS"
        }
        if (targetFps != null) {
            parts += "fps=$targetFps"
        }
        if (clip.flipHorizontal) parts += "hflip"
        if (clip.flipVertical) parts += "vflip"
        val colorChain = FfmpegCommandBuilder.buildColorFilterChain(clip.colorGrade)
        if (colorChain.isNotEmpty()) parts += colorChain
        // Guarantee MJPEG-compatible 8-bit full-range YUV so 10-bit/HDR 4K clips never fail decoding
        parts += "format=yuvj420p"
        return parts.joinToString(",")
    }

    /**
     * Generates a lightweight, intra-friendly 720p H.264 editing proxy for 4K/high-res source videos
     * so playback and scrubbing stay smooth on laptops without freezing. Final export always uses original 4K.
     */
    suspend fun generateProxy720p(sourceFile: File): File? = withContext(Dispatchers.IO) {
        if (!availability.isAvailable || !sourceFile.exists() || !sourceFile.isFile) return@withContext null
        val proxyDir = File(System.getProperty("user.home"), ".lumacut/proxies").apply { mkdirs() }
        val key = "${sourceFile.absolutePath}|${sourceFile.length()}|${sourceFile.lastModified()}".hashCode().toUInt().toString(16)
        val outFile = File(proxyDir, "proxy_${key}_720p.mp4")
        if (outFile.exists() && outFile.length() > 16_384L) return@withContext outFile

        val tmpFile = File(proxyDir, "proxy_${key}_720p.tmp.mp4")
        var proc: Process? = null
        val ok = try {
            val cmd = listOf(
                availability.ffmpegPath,
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-threads", "2",
                "-i", sourceFile.absolutePath,
                "-vf", "scale=-2:720:force_original_aspect_ratio=decrease,format=yuv420p",
                "-c:v", "libx264",
                "-preset", "ultrafast",
                "-crf", "26",
                "-g", "15",
                "-movflags", "+faststart",
                "-c:a", "aac",
                "-b:a", "128k",
                tmpFile.absolutePath
            )
            val started = ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            proc = started
            registerProcess(started)
            val finished = started.waitFor(120, TimeUnit.SECONDS)
            finished && started.exitValue() == 0 && tmpFile.exists() && tmpFile.length() > 16_384L
        } catch (_: Throwable) {
            false
        } finally {
            unregisterAndKill(proc)
        }

        if (ok) {
            if (outFile.exists()) outFile.delete()
            if (tmpFile.renameTo(outFile)) outFile else tmpFile
        } else {
            runCatching { tmpFile.delete() }
            null
        }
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
        var proc: Process? = null
        val ok = try {
            val cmd = listOf(
                availability.ffmpegPath,
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-threads", "2",
                "-ss", secStr,
                "-i", clip.filePath,
                "-frames:v", "1",
                outFile.absolutePath
            )
            proc = ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            registerProcess(proc)
            proc.waitFor(8, TimeUnit.SECONDS) && proc.exitValue() == 0 && outFile.exists() && outFile.length() > 0L
        } catch (_: Throwable) {
            false
        } finally {
            unregisterAndKill(proc)
        }
        if (ok) outFile else null
    }

    suspend fun startAudioPreview(
        timeline: SharedTimelineState,
        startPlayheadMs: Long
    ) = withContext(Dispatchers.IO) {
        stopAudioPreview()
        if (!availability.isAvailable) return@withContext
        val hasAudibleVideo = timeline.videoClips.any {
            !it.isFreezeFrame && !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        val audibleAudio = timeline.audioClips.filter { it.effectiveAudible(timeline.trackFlags) }
        if (!hasAudibleVideo && audibleAudio.isEmpty()) return@withContext

        val args = buildAudioPreviewCommand(timeline, startPlayheadMs, audibleAudio) ?: return@withContext
        var proc: Process? = null
        var line: SourceDataLine? = null
        try {
            val started = ProcessBuilder(args)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            proc = started
            activeAudioProcess = started
            registerProcess(started)

            val format = AudioFormat(48000f, 16, 2, true, false)
            val dataLine = AudioSystem.getSourceDataLine(format)
            dataLine.open(format, 16384)
            dataLine.start()
            line = dataLine
            activeAudioLine = dataLine

            val buffer = ByteArray(4096)
            val stream = started.inputStream
            while (coroutineContext.isActive && activeAudioProcess === started) {
                val read = stream.read(buffer)
                if (read <= 0) break
                dataLine.write(buffer, 0, read)
            }
            dataLine.drain()
        } catch (_: Throwable) {
            // Audio preview stopped or hardware audio device unavailable
        } finally {
            if (activeAudioProcess === proc) activeAudioProcess = null
            unregisterAndKill(proc)
            line?.let {
                runCatching {
                    it.stop()
                    it.flush()
                    it.close()
                }
            }
            if (activeAudioLine === line) activeAudioLine = null
        }
    }

    fun stopAudioPreview() {
        val proc = activeAudioProcess
        activeAudioProcess = null
        unregisterAndKill(proc)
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
            "-loglevel", "error",
            "-threads", "2"
        )

        val filterChains = mutableListOf<String>()
        val mixInputs = mutableListOf<String>()
        var inputIdx = 0

        val baseClips = timeline.baseVideoClips()
        val hasAudibleBaseVideo = baseClips.any {
            !it.isFreezeFrame && !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        if (hasAudibleBaseVideo && baseClips.isNotEmpty()) {
            val videoAudioLabels = mutableListOf<String>()
            baseClips.forEachIndexed { idx, clip ->
                val label = "[va$idx]"
                if (clip.isFreezeFrame || clip.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)) {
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

        // Audible V2+ overlay video clips
        timeline.overlayVideoClips()
            .filter { !it.isFreezeFrame && !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags) }
            .forEachIndexed { idx, clip ->
                args += listOf("-i", clip.filePath)
                val myIdx = inputIdx++
                val label = "[ov_a$idx]"
                val startSec = String.format(Locale.US, "%.3f", clip.trimStartMs / 1000.0)
                val endSec = String.format(Locale.US, "%.3f", clip.trimEndMs / 1000.0)
                val vol = String.format(Locale.US, "%.3f", clip.volume.coerceIn(0f, 2f))
                val delayMs = clip.timelineStartMs.coerceAtLeast(0L)
                val atempo = FfmpegCommandBuilder.buildAtempoChain(clip.safeSpeed)
                filterChains += buildString {
                    append("[$myIdx:a]atrim=start=$startSec:end=$endSec,asetpts=PTS-STARTPTS,")
                    if (atempo.isNotEmpty()) append(atempo).append(",")
                    append("volume=$vol,aformat=sample_rates=48000:channel_layouts=stereo")
                    if (delayMs > 0L) append(",adelay=${delayMs}|${delayMs}")
                    append(label)
                }
                mixInputs += label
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
            return@withContext Result.failure(IllegalStateException("Add at least one video clip to the timeline before exporting."))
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

        var proc: Process? = null
        val result = runCatching {
            val started = ProcessBuilder(cmd).start()
            proc = started
            activeExportProcess = started
            registerProcess(started)

            val stderrThread = Thread {
                runCatching {
                    BufferedReader(InputStreamReader(started.errorStream)).useLines { lines ->
                        lines.forEach { line ->
                            if (errorTail.length < 1500) errorTail.appendLine(line)
                        }
                    }
                }
            }.apply { isDaemon = true; start() }

            BufferedReader(InputStreamReader(started.inputStream)).useLines { lines ->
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

            val exitCode = started.waitFor()
            stderrThread.join(1000L)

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

        if (activeExportProcess === proc) activeExportProcess = null
        unregisterAndKill(proc)
        result
    }

    fun cancelExport() {
        val proc = activeExportProcess
        activeExportProcess = null
        unregisterAndKill(proc)
    }

    fun clearFrameCache() {
        synchronized(cacheLock) { frameCache.clear() }
    }

    fun release() {
        stopPlaybackStream()
        cancelExport()
        stopAudioPreview()
        activeScrubProcess?.let { unregisterAndKill(it) }
        activeScrubProcess = null
        killAllProcesses()
        clearFrameCache()
        runCatching { Runtime.getRuntime().removeShutdownHook(shutdownHook) }
    }

    companion object {
        private const val MAX_FRAME_CACHE_ENTRIES = 20
    }
}

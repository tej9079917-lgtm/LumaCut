package com.lumacut.desktop.media

import androidx.compose.ui.graphics.ImageBitmap
import com.lumacut.desktop.state.RecentProjectEntry
import com.lumacut.shared.SharedProjectJsonCodec
import com.lumacut.shared.SharedTimelineState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Dynamic first-frame video thumbnail generator & persistent disk cache for Windows Welcome Hub.
 *
 * Uses the bundled/system FFmpeg binary (since Android Media3 Transformer/ExoPlayer is Android-only)
 * to extract the opening frame of a project's first video clip on Dispatchers.IO, persist it as a
 * compact 480px JPEG under ~/.lumacut/thumbnails/, and keep decoded ImageBitmaps in a bounded cache
 * so Welcome Hub cards render smoothly with zero main-thread stalls.
 */
class DesktopThumbnailGenerator(
    private val mediaEngine: DesktopMediaEngine,
    private val cacheDir: File = defaultCacheDir()
) {
    private val memoryCache = ConcurrentHashMap<String, ImageBitmap>()

    /**
     * Resolves or generates a thumbnail for a [RecentProjectEntry], inspecting its cached path first
     * and falling back to parsing the `.lumacut.json` project file to locate its first video clip.
     */
    suspend fun loadOrGenerateForRecent(entry: RecentProjectEntry): Pair<File, ImageBitmap>? =
        withContext(Dispatchers.IO) {
            // 1. Fast path: already-cached JPEG on disk
            if (entry.thumbnailPath.isNotBlank()) {
                val cached = File(entry.thumbnailPath)
                if (cached.exists() && cached.length() > 128L) {
                    decodeCachedBitmap(cached)?.let { return@withContext cached to it }
                }
            }

            // 2. Locate source video file + trim start
            val resolvedSource = resolveFirstVideoFromEntry(entry) ?: return@withContext null
            generateAndCacheThumbnail(
                videoFile = resolvedSource.first,
                trimStartMs = resolvedSource.second,
                sourceDurationMs = resolvedSource.third
            )
        }

    /**
     * Captures and caches the first-frame thumbnail directly from an active [SharedTimelineState]
     * (called when saving a project so the Welcome Hub updates immediately).
     */
    suspend fun generateForTimeline(timeline: SharedTimelineState): Pair<File, ImageBitmap>? =
        withContext(Dispatchers.IO) {
            val firstClip = timeline.videoClips.firstOrNull() ?: return@withContext null
            val videoFile = File(firstClip.filePath)
            if (!videoFile.exists() || !videoFile.isFile) return@withContext null
            generateAndCacheThumbnail(
                videoFile = videoFile,
                trimStartMs = firstClip.trimStartMs,
                sourceDurationMs = firstClip.sourceDurationMs
            )
        }

    suspend fun generateAndCacheThumbnail(
        videoFile: File,
        trimStartMs: Long = 0L,
        sourceDurationMs: Long = 0L
    ): Pair<File, ImageBitmap>? = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || !videoFile.isFile) return@withContext null
        cacheDir.mkdirs()

        val hash = computeThumbnailHash(videoFile.absolutePath, videoFile.lastModified(), trimStartMs)
        val outFile = File(cacheDir, "thumb_$hash.jpg")

        if (outFile.exists() && outFile.length() > 128L) {
            decodeCachedBitmap(outFile)?.let { return@withContext outFile to it }
        }

        // If the first clip is already a freeze-frame PNG/JPG image, decode/copy directly
        val lowerName = videoFile.name.lowercase(Locale.US)
        if (lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg")) {
            val bmp = decodeCachedBitmap(videoFile)
            if (bmp != null) {
                runCatching { videoFile.copyTo(outFile, overwrite = true) }
                return@withContext outFile to bmp
            }
        }

        if (!mediaEngine.availability.isAvailable) return@withContext null

        // Offset slightly past 0ms when clip is long enough to avoid completely black fade-in frame 0
        val seekMs = if (sourceDurationMs > 600L) {
            (trimStartMs + 150L).coerceAtMost(sourceDurationMs - 100L)
        } else {
            trimStartMs.coerceAtLeast(0L)
        }

        val extracted = runFfmpegFrameCapture(videoFile, seekMs, outFile) ||
            (seekMs > 0L && runFfmpegFrameCapture(videoFile, 0L, outFile))

        if (!extracted) return@withContext null
        val bitmap = decodeCachedBitmap(outFile) ?: return@withContext null
        outFile to bitmap
    }

    private fun runFfmpegFrameCapture(videoFile: File, seekMs: Long, outFile: File): Boolean {
        var proc: Process? = null
        return try {
            val secStr = String.format(Locale.US, "%.3f", seekMs / 1000.0)
            val cmd = listOf(
                mediaEngine.availability.ffmpegPath,
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-threads", "2",
                "-ss", secStr,
                "-i", videoFile.absolutePath,
                "-frames:v", "1",
                "-vf", "scale=480:-2:flags=lanczos",
                "-q:v", "4",
                outFile.absolutePath
            )
            proc = ProcessBuilder(cmd)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start()
            proc.waitFor(6, java.util.concurrent.TimeUnit.SECONDS) &&
                proc.exitValue() == 0 &&
                outFile.exists() &&
                outFile.length() > 128L
        } catch (_: Throwable) {
            false
        } finally {
            runCatching { if (proc?.isAlive == true) proc.destroyForcibly() }
        }
    }

    private fun resolveFirstVideoFromEntry(entry: RecentProjectEntry): Triple<File, Long, Long>? {
        if (entry.firstVideoPath.isNotBlank()) {
            val direct = File(entry.firstVideoPath)
            if (direct.exists() && direct.isFile) {
                return Triple(direct, 0L, entry.durationMs)
            }
        }
        val projectFile = File(entry.filePath)
        if (!projectFile.exists() || !projectFile.isFile) return null
        val timeline = SharedProjectJsonCodec.decode(projectFile.readText()).getOrNull() ?: return null
        val firstClip = timeline.videoClips.firstOrNull() ?: return null
        val clipFile = File(firstClip.filePath)
        if (!clipFile.exists() || !clipFile.isFile) return null
        return Triple(clipFile, firstClip.trimStartMs, firstClip.sourceDurationMs)
    }

    private fun decodeCachedBitmap(file: File): ImageBitmap? {
        val key = "${file.absolutePath}@${file.lastModified()}"
        memoryCache[key]?.let { return it }
        val decoded = runCatching {
            SkiaBitmapUtil.decodeBitmap(file.readBytes())
        }.getOrNull()
        if (decoded != null) {
            if (memoryCache.size > 32) memoryCache.clear()
            memoryCache[key] = decoded
        }
        return decoded
    }

    companion object {
        fun defaultCacheDir(): File {
            val home = System.getProperty("user.home").orEmpty().ifBlank { "." }
            return File(File(home, ".lumacut"), "thumbnails")
        }

        fun computeThumbnailHash(videoPath: String, lastModifiedMs: Long, trimStartMs: Long): String {
            val md = MessageDigest.getInstance("SHA-256")
            val digest = md.digest("$videoPath|$lastModifiedMs|$trimStartMs".toByteArray(Charsets.UTF_8))
            return digest.take(10).joinToString("") { "%02x".format(it) }
        }
    }
}

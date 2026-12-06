package com.example.media

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume

/**
 * Automatic mobile 4K -> 720p H.264 editing proxy generator powered by Media3 Transformer.
 *
 * When high-resolution 4K / 2.7K / 1440p footage is imported on a mobile device, this generator
 * silently produces a lightweight 720p editing proxy in app-private storage so ExoPlayer playback,
 * scrubbing, and multi-layer previews stay smooth at 60fps. Full-resolution exports always read
 * directly from the original 4K source URI.
 */
@OptIn(UnstableApi::class)
class ProxyMediaGenerator(private val context: Context) {

    private val mainHandler = Handler(Looper.getMainLooper())

    private val proxiesDir: File
        get() = File(context.filesDir, "proxies").apply { mkdirs() }

    companion object {
        const val PROXY_TARGET_HEIGHT = 720
        const val PROXY_TARGET_BITRATE_BPS = 4_500_000

        fun isHighRes4K(width: Int, height: Int): Boolean {
            val longSide = maxOf(width, height)
            val shortSide = minOf(width, height)
            return longSide >= 2560 || shortSide >= 1440
        }
    }

    /**
     * Generates (or reuses a cached) 720p H.264 editing proxy for [sourceUriString].
     * Returns a `file://` URI string pointing to the lightweight proxy MP4.
     */
    suspend fun generateOrReuse720pProxy(sourceUriString: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val hash = sha256Short(sourceUriString)
            val finalFile = File(proxiesDir, "proxy_${hash}_720p.mp4")
            if (finalFile.exists() && finalFile.length() > 32_768L) {
                return@runCatching Uri.fromFile(finalFile).toString()
            }

            val tempFile = File(proxiesDir, "proxy_${hash}_720p.tmp.mp4")
            if (tempFile.exists()) tempFile.delete()

            val completed = transcodeTo720p(sourceUriString, tempFile)
            if (!completed || !tempFile.exists() || tempFile.length() <= 16_384L) {
                tempFile.delete()
                error("Could not generate 720p editing proxy for high-resolution clip.")
            }
            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }
            Uri.fromFile(finalFile).toString()
        }
    }

    private suspend fun transcodeTo720p(sourceUriString: String, outputFile: File): Boolean =
        suspendCancellableCoroutine { cont ->
            var activeTransformer: Transformer? = null
            cont.invokeOnCancellation {
                mainHandler.post {
                    runCatching { activeTransformer?.cancel() }
                    activeTransformer = null
                    runCatching { outputFile.delete() }
                }
            }

            mainHandler.post {
                try {
                    val mediaItem = MediaItem.fromUri(Uri.parse(sourceUriString))
                    val effects = Effects(
                        emptyList(),
                        listOf(Presentation.createForHeight(PROXY_TARGET_HEIGHT))
                    )
                    val editedItem = EditedMediaItem.Builder(mediaItem)
                        .setEffects(effects)
                        .build()

                    val encoderSettings = VideoEncoderSettings.Builder()
                        .setBitrate(PROXY_TARGET_BITRATE_BPS)
                        .build()
                    val encoderFactory = DefaultEncoderFactory.Builder(context)
                        .setRequestedVideoEncoderSettings(encoderSettings)
                        .setEnableFallback(true)
                        .build()

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .setEncoderFactory(encoderFactory)
                        .addListener(object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                activeTransformer = null
                                if (cont.isActive) cont.resume(true)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                activeTransformer = null
                                runCatching { outputFile.delete() }
                                if (cont.isActive) cont.resume(false)
                            }
                        })
                        .build()

                    activeTransformer = transformer
                    transformer.start(editedItem, outputFile.absolutePath)
                } catch (_: Throwable) {
                    activeTransformer = null
                    runCatching { outputFile.delete() }
                    if (cont.isActive) cont.resume(false)
                }
            }
        }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}

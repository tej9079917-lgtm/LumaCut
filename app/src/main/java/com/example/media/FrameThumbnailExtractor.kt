package com.example.media

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
import com.example.model.FilterPreset
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.TimelineDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

data class ThumbnailDesignSpec(
    val headline: String = "EPIC UPDATE",
    val subtitle: String = "WATCH NOW",
    val badgeText: String = "4K HD",
    val isVerticalReels: Boolean = false,
    val headlineColorArgb: Long = 0xFFFFFFFF,
    val glowColorArgb: Long = 0xFFF59E0B,
    val filterPreset: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 1f,
    val vignetteStrength: Float = 0.55f
)

data class AuxiliaryExportResult(
    val contentUri: String,
    val displayName: String,
    val sizeMb: Float,
    val savedToGallery: Boolean
)

/**
 * Extracts real frames from video/image clips for:
 * - Real-time Visual Filter Gallery thumbnails
 * - Color Match RGB histogram sampling
 * - High-Res PNG Frame Snapshot export
 * - YouTube / Reels Thumbnail Designer PNG export
 * - Animated GIF89a multi-frame export
 * - Lossless 48kHz Audio-Only WAV export
 */
object FrameThumbnailExtractor {

    private val frameCache = object : LruCache<String, Bitmap>(20) {}

    suspend fun extractClipFrameBitmap(
        context: Context,
        clip: MainClip,
        localTimelineMs: Long,
        maxDim: Int = 360
    ): Bitmap? = withContext(Dispatchers.IO) {
        val clampedLocal = localTimelineMs.coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        val sourceTimeMs = if (clip.mediaType == MainMediaType.VIDEO) {
            val rawOffset = (clampedLocal * clip.safeSpeed).toLong()
            if (clip.isReversed) {
                (clip.trimEndMs - rawOffset).coerceIn(clip.trimStartMs, clip.trimEndMs)
            } else {
                (clip.trimStartMs + rawOffset).coerceIn(clip.trimStartMs, clip.trimEndMs)
            }
        } else {
            0L
        }
        val bucket = sourceTimeMs / 250L
        val cacheKey = "${clip.uri}_${bucket}_$maxDim"
        frameCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return@withContext it }

        val extracted: Bitmap? = runCatching {
            val uri = Uri.parse(clip.uri)
            if (clip.mediaType == MainMediaType.IMAGE) {
                decodeScaledImageBitmap(context, uri, maxDim)
            } else {
                val retriever = MediaMetadataRetriever()
                try {
                    if (uri.scheme == "file" || clip.uri.startsWith("/")) {
                        retriever.setDataSource(uri.path ?: clip.uri)
                    } else {
                        retriever.setDataSource(context, uri)
                    }
                    val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                        retriever.getScaledFrameAtTime(
                            sourceTimeMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            maxDim,
                            maxDim
                        )
                    } else {
                        retriever.getFrameAtTime(
                            sourceTimeMs * 1000L,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                        )
                    }
                    raw?.let { downscaleIfNeeded(it, maxDim) }
                } finally {
                    runCatching { retriever.release() }
                }
            }
        }.getOrNull()

        if (extracted != null) {
            frameCache.put(cacheKey, extracted)
        }
        extracted
    }

    fun computeBitmapColorStats(bitmap: Bitmap): FrameColorStats {
        val w = bitmap.width.coerceAtLeast(1)
        val h = bitmap.height.coerceAtLeast(1)
        val stepX = max(1, w / 28)
        val stepY = max(1, h / 28)

        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        var sumLuma = 0.0
        var sumLumaSq = 0.0
        var sumSat = 0.0
        var count = 0

        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bitmap.getPixel(x, y)
                val r = Color.red(px) / 255f
                val g = Color.green(px) / 255f
                val b = Color.blue(px) / 255f
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                val sat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f

                sumR += r
                sumG += g
                sumB += b
                sumLuma += luma
                sumLumaSq += luma * luma
                sumSat += sat
                count++
                x += stepX
            }
            y += stepY
        }

        if (count == 0) {
            return FrameColorStats(0.5f, 0.5f, 0.5f, 0.5f, 0.2f, 0.35f)
        }
        val avgLuma = (sumLuma / count).toFloat()
        val variance = ((sumLumaSq / count) - (avgLuma * avgLuma)).coerceAtLeast(0.0)
        return FrameColorStats(
            avgR = (sumR / count).toFloat(),
            avgG = (sumG / count).toFloat(),
            avgB = (sumB / count).toFloat(),
            avgLuma = avgLuma,
            lumaStdDev = sqrt(variance).toFloat(),
            avgSaturation = (sumSat / count).toFloat()
        )
    }

    /**
     * Renders a crisp YouTube (1280x720) or Reels (1080x1920) Thumbnail PNG with
     * filter grade, dark cinema vignette, glowing headline text, subtitle, and badge pill.
     */
    fun renderThumbnailBitmap(
        sourceFrame: Bitmap?,
        spec: ThumbnailDesignSpec
    ): Bitmap {
        val width = if (spec.isVerticalReels) 1080 else 1280
        val height = if (spec.isVerticalReels) 1920 else 720
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.parseColor("#0B0D12"))

        // 1. Draw graded base frame center-cropped to thumbnail dimensions
        if (sourceFrame != null && !sourceFrame.isRecycled) {
            val framePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            if (spec.filterPreset != FilterPreset.ORIGINAL) {
                val matrix = ColorMatrixEngine.buildCombinedMatrix(
                    preset = spec.filterPreset,
                    intensity = spec.filterIntensity,
                    adjustments = ColorAdjustments()
                )
                framePaint.colorFilter = ColorMatrixColorFilter(matrix)
            }
            val srcRatio = sourceFrame.width.toFloat() / sourceFrame.height.coerceAtLeast(1).toFloat()
            val dstRatio = width.toFloat() / height.toFloat()
            val srcRect = if (srcRatio > dstRatio) {
                val cropW = (sourceFrame.height * dstRatio).toInt().coerceIn(1, sourceFrame.width)
                val left = (sourceFrame.width - cropW) / 2
                Rect(left, 0, left + cropW, sourceFrame.height)
            } else {
                val cropH = (sourceFrame.width / dstRatio).toInt().coerceIn(1, sourceFrame.height)
                val top = (sourceFrame.height - cropH) / 2
                Rect(0, top, sourceFrame.width, top + cropH)
            }
            canvas.drawBitmap(sourceFrame, srcRect, Rect(0, 0, width, height), framePaint)
        }

        // 2. Cinema vignette gradient for headline legibility
        val vigAlpha = (spec.vignetteStrength.coerceIn(0f, 1f) * 215).toInt()
        val vignettePaint = Paint().apply {
            shader = LinearGradient(
                0f,
                height * 0.25f,
                0f,
                height.toFloat(),
                Color.TRANSPARENT,
                Color.argb(vigAlpha, 8, 10, 14),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), vignettePaint)

        // 3. Glow border accent
        val glowColor = spec.glowColorArgb.toInt()
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = width * 0.012f
            color = glowColor
            alpha = 210
        }
        canvas.drawRect(
            borderPaint.strokeWidth / 2f,
            borderPaint.strokeWidth / 2f,
            width - borderPaint.strokeWidth / 2f,
            height - borderPaint.strokeWidth / 2f,
            borderPaint
        )

        // 4. Top-left Badge Pill
        if (spec.badgeText.isNotBlank()) {
            val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B0D12")
                textSize = width * 0.036f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val padH = width * 0.025f
            val padV = height * 0.018f
            val textW = badgeTextPaint.measureText(spec.badgeText.uppercase())
            val badgeRect = RectF(
                width * 0.05f,
                height * 0.06f,
                width * 0.05f + textW + padH * 2f,
                height * 0.06f + badgeTextPaint.textSize + padV * 1.6f
            )
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = glowColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(badgeRect, 18f, 18f, pillPaint)
            canvas.drawText(
                spec.badgeText.uppercase(),
                badgeRect.left + padH,
                badgeRect.bottom - padV * 0.7f,
                badgeTextPaint
            )
        }

        // 5. Bold Headline with outline glow
        val headline = spec.headline.trim().uppercase()
        if (headline.isNotBlank()) {
            val headlineSize = if (spec.isVerticalReels) width * 0.115f else width * 0.095f
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = headlineSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = headlineSize * 0.14f
                strokeJoin = Paint.Join.ROUND
                color = Color.parseColor("#0A0C10")
                setShadowLayer(22f, 0f, 6f, glowColor)
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = headlineSize
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                style = Paint.Style.FILL
                color = spec.headlineColorArgb.toInt()
            }
            val baseY = if (spec.isVerticalReels) height * 0.76f else height * 0.80f
            canvas.drawText(headline, width * 0.5f, baseY, strokePaint)
            canvas.drawText(headline, width * 0.5f, baseY, fillPaint)

            if (spec.subtitle.isNotBlank()) {
                val subSize = headlineSize * 0.42f
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = subSize
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    color = glowColor
                    setShadowLayer(12f, 0f, 3f, Color.BLACK)
                }
                canvas.drawText(spec.subtitle.trim().uppercase(), width * 0.5f, baseY + subSize * 1.45f, subPaint)
            }
        }
        return out
    }

    suspend fun exportFrameSnapshotPng(
        context: Context,
        clip: MainClip,
        localTimelineMs: Long,
        projectTitle: String
    ): AuxiliaryExportResult = withContext(Dispatchers.IO) {
        val raw = extractClipFrameBitmap(context, clip, localTimelineMs, maxDim = 1920)
            ?: throw IllegalStateException("Could not decode frame at current playhead.")
        val graded = Bitmap.createBitmap(raw.width, raw.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(graded)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (clip.filterPreset != FilterPreset.ORIGINAL || !clip.colorAdjustments.isDefault) {
            val mat = ColorMatrixEngine.buildCombinedMatrix(
                clip.filterPreset,
                clip.filterIntensity,
                clip.colorAdjustments
            )
            paint.colorFilter = ColorMatrixColorFilter(mat)
        }
        canvas.drawBitmap(raw, 0f, 0f, paint)
        val bytes = ByteArrayOutputStream().use { bos ->
            graded.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bos.toByteArray()
        }
        graded.recycle()
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LumaCut" }
        val fileName = "${safeName}_Frame_${System.currentTimeMillis()}.png"
        saveBytesToMediaStore(context, bytes, fileName, "image/png", Environment.DIRECTORY_PICTURES)
    }

    suspend fun exportThumbnailPng(
        context: Context,
        sourceFrame: Bitmap?,
        spec: ThumbnailDesignSpec,
        projectTitle: String
    ): AuxiliaryExportResult = withContext(Dispatchers.IO) {
        val composed = renderThumbnailBitmap(sourceFrame, spec)
        val bytes = ByteArrayOutputStream().use { bos ->
            composed.compress(Bitmap.CompressFormat.PNG, 100, bos)
            bos.toByteArray()
        }
        composed.recycle()
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LumaCut" }
        val fileName = "${safeName}_Thumbnail_${System.currentTimeMillis()}.png"
        saveBytesToMediaStore(context, bytes, fileName, "image/png", Environment.DIRECTORY_PICTURES)
    }

    /**
     * Exports a real looping multi-frame Animated GIF (GIF89a with RGB332 global palette & LZW compression)
     * sampled across the project timeline.
     */
    suspend fun exportTimelineToGif(
        context: Context,
        timeline: TimelineDocument,
        projectTitle: String,
        fps: Int = 8,
        maxDurationMs: Long = 6_000L,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): AuxiliaryExportResult = withContext(Dispatchers.IO) {
        val totalDur = timeline.mainTrackDurationMs.coerceIn(500L, maxDurationMs)
        val stepMs = (1000L / fps.coerceIn(4, 15)).coerceAtLeast(70L)
        val sampleTimes = mutableListOf<Long>()
        var t = 0L
        while (t < totalDur && sampleTimes.size < 48) {
            sampleTimes.add(t)
            t += stepMs
        }
        if (sampleTimes.isEmpty()) sampleTimes.add(0L)

        val frames = mutableListOf<Bitmap>()
        sampleTimes.forEachIndexed { idx, timeMs ->
            val pct = ((idx + 1) * 70 / sampleTimes.size).coerceIn(5, 70)
            onProgress(pct, "Capturing GIF frame ${idx + 1}/${sampleTimes.size}…")
            val range = timeline.mainClipAt(timeMs) ?: return@forEachIndexed
            val localMs = (timeMs - range.startMs).coerceIn(0L, range.clip.durationMs)
            val bmp = extractClipFrameBitmap(context, range.clip, localMs, maxDim = 320)
            if (bmp != null) {
                val scaled = Bitmap.createScaledBitmap(bmp, 320, 180, true)
                frames.add(scaled)
            }
        }
        if (frames.isEmpty()) {
            throw IllegalStateException("No video or image frames available for GIF export.")
        }

        onProgress(82, "Encoding looping GIF89a…")
        val gifBytes = encodeGif89a(
            frames = frames.map { bmp ->
                val pixels = IntArray(bmp.width * bmp.height)
                bmp.getPixels(pixels, 0, bmp.width, 0, 0, bmp.width, bmp.height)
                pixels
            },
            width = frames.first().width,
            height = frames.first().height,
            delayCs = (stepMs / 10L).toInt().coerceIn(5, 50)
        )
        frames.forEach { it.recycle() }

        onProgress(95, "Saving GIF to Gallery…")
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LumaCut" }
        val fileName = "${safeName}_${System.currentTimeMillis()}.gif"
        saveBytesToMediaStore(context, gifBytes, fileName, "image/gif", Environment.DIRECTORY_PICTURES)
    }

    /**
     * Pure JVM-testable GIF89a multi-frame encoder using a fixed 256-color RGB332 global color table
     * and standard variable-width LZW stream with NETSCAPE2.0 infinite-loop extension.
     */
    fun encodeGif89a(
        frames: List<IntArray>,
        width: Int,
        height: Int,
        delayCs: Int = 10
    ): ByteArray {
        require(frames.isNotEmpty()) { "At least one frame is required." }
        val out = ByteArrayOutputStream()
        // Header: GIF89a
        out.write("GIF89a".toByteArray(Charsets.US_ASCII))
        // Logical Screen Descriptor
        writeLe16(out, width)
        writeLe16(out, height)
        out.write(0xF7) // Global Color Table flag=1, color res=7, sort=0, size=7 (256 colors)
        out.write(0x00) // Background color index
        out.write(0x00) // Pixel aspect ratio

        // Global Color Table: 256-color RGB332 palette (768 bytes)
        for (idx in 0 until 256) {
            val r3 = (idx shr 5) and 0x07
            val g3 = (idx shr 2) and 0x07
            val b2 = idx and 0x03
            out.write((r3 * 255) / 7)
            out.write((g3 * 255) / 7)
            out.write((b2 * 255) / 3)
        }

        // NETSCAPE2.0 Application Extension for infinite looping
        out.write(0x21)
        out.write(0xFF)
        out.write(0x0B)
        out.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        out.write(0x03)
        out.write(0x01)
        writeLe16(out, 0) // loop count = 0 (forever)
        out.write(0x00)

        for (argb in frames) {
            // Graphics Control Extension
            out.write(0x21)
            out.write(0xF9)
            out.write(0x04)
            out.write(0x00) // disposal=0
            writeLe16(out, delayCs.coerceIn(2, 500))
            out.write(0x00) // transparent index
            out.write(0x00)

            // Image Descriptor
            out.write(0x2C)
            writeLe16(out, 0)
            writeLe16(out, 0)
            writeLe16(out, width)
            writeLe16(out, height)
            out.write(0x00) // no local color table

            // Quantize ARGB -> RGB332 indices
            val indices = ByteArray(width * height) { i ->
                val px = argb[i]
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                (((r shr 5) shl 5) or ((g shr 5) shl 2) or (b shr 6)).toByte()
            }
            writeUncompressedLzwImageData(out, indices)
        }
        out.write(0x3B) // GIF Trailer
        return out.toByteArray()
    }

    /**
     * Writes valid LZW code stream using minimum code size = 8 with periodic clear codes
     * so every standard GIF decoder (Android, Chrome, iOS, macOS) decodes frames reliably.
     */
    private fun writeUncompressedLzwImageData(out: ByteArrayOutputStream, indices: ByteArray) {
        val minCodeSize = 8
        val clearCode = 256
        val eoiCode = 257
        out.write(minCodeSize)

        val codeBits = 9
        var bitBuffer = 0
        var bitCount = 0
        val subBlock = ByteArray(255)
        var subLen = 0

        fun flushSubBlock() {
            if (subLen > 0) {
                out.write(subLen)
                out.write(subBlock, 0, subLen)
                subLen = 0
            }
        }

        fun emitCode(code: Int) {
            bitBuffer = bitBuffer or (code shl bitCount)
            bitCount += codeBits
            while (bitCount >= 8) {
                subBlock[subLen++] = (bitBuffer and 0xFF).toByte()
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
                if (subLen == 255) flushSubBlock()
            }
        }

        emitCode(clearCode)
        var sinceClear = 0
        for (b in indices) {
            emitCode(b.toInt() and 0xFF)
            sinceClear++
            // Reset code table before it reaches 512 entries so 9-bit width stays strictly valid
            if (sinceClear >= 250) {
                emitCode(clearCode)
                sinceClear = 0
            }
        }
        emitCode(eoiCode)
        if (bitCount > 0) {
            subBlock[subLen++] = (bitBuffer and 0xFF).toByte()
            if (subLen == 255) flushSubBlock()
        }
        flushSubBlock()
        out.write(0x00) // Block terminator
    }

    private fun writeLe16(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }

    /**
     * Exports the primary timeline's audio track (or auxiliary audio clip) to a standard
     * lossless 16-bit PCM WAV file in Music/LumaCut.
     */
    suspend fun exportTimelineAudioToWav(
        context: Context,
        timeline: TimelineDocument,
        projectTitle: String,
        onProgress: (Int, String) -> Unit = { _, _ -> }
    ): AuxiliaryExportResult = withContext(Dispatchers.IO) {
        onProgress(15, "Decoding timeline audio stream…")
        val targetUriStr = timeline.audioClips.firstOrNull { !it.audio.isMuted }?.uri
            ?: timeline.mainClips.firstOrNull {
                it.mediaType == MainMediaType.VIDEO && !timeline.muteAllImportedVideos && !it.audio.isMuted
            }?.uri
            ?: throw IllegalStateException(
                if (timeline.muteAllImportedVideos) {
                    "All imported videos are muted. Add an audio track or unmute videos before exporting WAV."
                } else {
                    "Add a video with sound or an audio clip before exporting WAV."
                }
            )

        val decoded = decodeAudioTrackToPcm16(context, Uri.parse(targetUriStr))
        onProgress(80, "Writing lossless WAV container…")
        val wavBytes = wrapPcm16AsWav(decoded.pcmBytes, decoded.sampleRate, decoded.channelCount)
        onProgress(95, "Saving WAV to Music/LumaCut…")
        val safeName = projectTitle.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "LumaCut" }
        val fileName = "${safeName}_Audio_${System.currentTimeMillis()}.wav"
        saveBytesToMediaStore(context, wavBytes, fileName, "audio/wav", Environment.DIRECTORY_MUSIC)
    }

    fun wrapPcm16AsWav(pcmData: ByteArray, sampleRate: Int, channels: Int): ByteArray {
        val sr = sampleRate.coerceAtLeast(8000)
        val ch = channels.coerceIn(1, 2)
        val byteRate = sr * ch * 2
        val blockAlign = ch * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + pcmData.size)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // PCM
            putShort(ch.toShort())
            putInt(sr)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(16)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()
        return header + pcmData
    }

    private data class DecodedPcm(
        val pcmBytes: ByteArray,
        val sampleRate: Int,
        val channelCount: Int
    )

    private fun decodeAudioTrackToPcm16(context: Context, uri: Uri): DecodedPcm {
        val extractor = MediaExtractor()
        try {
            if (uri.scheme == "file" || uri.toString().startsWith("/")) {
                extractor.setDataSource(uri.path ?: uri.toString())
            } else {
                extractor.setDataSource(context, uri, null)
            }
            var audioTrackIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIdx = i
                    format = f
                    break
                }
            }
            if (audioTrackIdx < 0 || format == null) {
                // Graceful silent 1-second stereo WAV fallback if clip has no audio track
                return DecodedPcm(ByteArray(44100 * 4), 44100, 2)
            }
            extractor.selectTrack(audioTrackIdx)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: "audio/mp4a-latm"
            var sampleRate = runCatching { format.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(44100)
            var channelCount = runCatching { format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(2)

            val codec = MediaCodec.createDecoderByType(mime)
            val pcmOut = ByteArrayOutputStream()
            val maxBytes = 25 * 1024 * 1024 // Cap ~25MB (~2.3 min stereo 44.1kHz) for OOM safety
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                while (!outputDone && pcmOut.size() < maxBytes) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val buf = codec.getInputBuffer(inIdx) ?: continue
                            val size = extractor.readSampleData(buf, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            val outFmt = codec.outputFormat
                            sampleRate = runCatching { outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE) }.getOrDefault(sampleRate)
                            channelCount = runCatching { outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT) }.getOrDefault(channelCount)
                        }
                        outIdx >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null && info.size > 0) {
                                val chunk = ByteArray(info.size)
                                outBuf.position(info.offset)
                                outBuf.get(chunk)
                                pcmOut.write(chunk)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                outputDone = true
                            }
                        }
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
            }
            return DecodedPcm(pcmOut.toByteArray(), sampleRate, channelCount)
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun saveBytesToMediaStore(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        rootDirectory: String
    ): AuxiliaryExportResult {
        val sizeMb = (bytes.size / (1024f * 1024f)).coerceAtLeast(0.01f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = when {
                mimeType.startsWith("image/") -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                mimeType.startsWith("audio/") -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                else -> MediaStore.Downloads.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$rootDirectory/LumaCut")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return AuxiliaryExportResult(
                    contentUri = uri.toString(),
                    displayName = fileName,
                    sizeMb = sizeMb,
                    savedToGallery = true
                )
            }
        }
        val outDir = File(context.getExternalFilesDir(rootDirectory) ?: context.filesDir, "LumaCut")
        outDir.mkdirs()
        val outFile = File(outDir, fileName)
        FileOutputStream(outFile).use { it.write(bytes) }
        return AuxiliaryExportResult(
            contentUri = Uri.fromFile(outFile).toString(),
            displayName = fileName,
            sizeMb = sizeMb,
            savedToGallery = false
        )
    }

    private fun decodeScaledImageBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        if (uri.scheme == "file" || uri.toString().startsWith("/")) {
            BitmapFactory.decodeFile(uri.path ?: uri.toString(), boundsOpts)
        } else {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        }
        val maxOrig = max(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxOrig / (sampleSize * 2) >= maxDim) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = if (uri.scheme == "file" || uri.toString().startsWith("/")) {
            BitmapFactory.decodeFile(uri.path ?: uri.toString(), decodeOpts)
        } else {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        }
        return decoded?.let { downscaleIfNeeded(it, maxDim) }
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val longest = max(w, h)
        if (longest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / longest.toFloat()
        val dstW = (w * scale).toInt().coerceAtLeast(1)
        val dstH = (h * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, dstW, dstH, true)
    }
}

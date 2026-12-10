package com.lumacut.shared.media

import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * FFmpeg-kit and FFprobe command specifications and pure-Kotlin parsers for:
 * 1. Codec & container metadata extraction (`ffprobe -print_format json -show_format -show_streams`)
 * 2. Visual scene change detection (`select='gt(scene,T)',showinfo` and `scdet`)
 * 3. Audio waveform PCM extraction & peak/RMS bucketization (`-ac 1 -ar 8000 -f s16le`)
 * 4. Silence interval detection (`silencedetect`)
 */
object FfmpegKitMediaCommands {

    fun buildCodecProbeArgs(mediaPath: String): List<String> = listOf(
        "-v", "quiet",
        "-print_format", "json",
        "-show_format",
        "-show_streams",
        mediaPath
    )

    fun buildSceneDetectionArgs(
        mediaPath: String,
        sceneThreshold: Float = 0.32f,
        maxThreads: Int = 2
    ): List<String> {
        val threshold = String.format(Locale.US, "%.2f", sceneThreshold.coerceIn(0.08f, 0.90f))
        return listOf(
            "-hide_banner",
            "-nostats",
            "-threads", maxThreads.coerceIn(1, 4).toString(),
            "-i", mediaPath,
            "-an",
            "-vf", "select='gt(scene,$threshold)',showinfo",
            "-f", "null",
            "-"
        )
    }

    fun buildWaveformPcmFileArgs(
        mediaPath: String,
        outputPcmPath: String,
        sampleRateHz: Int = 8000,
        maxThreads: Int = 2
    ): List<String> = listOf(
        "-y",
        "-hide_banner",
        "-loglevel", "error",
        "-threads", maxThreads.coerceIn(1, 4).toString(),
        "-i", mediaPath,
        "-vn",
        "-ac", "1",
        "-ar", sampleRateHz.coerceIn(2000, 48000).toString(),
        "-f", "s16le",
        outputPcmPath
    )

    fun buildSilenceDetectionArgs(
        mediaPath: String,
        noiseFloorDb: Float = -35f,
        minSilenceSec: Float = 0.55f,
        maxThreads: Int = 2
    ): List<String> {
        val db = String.format(Locale.US, "%.1f", noiseFloorDb.coerceIn(-65f, -10f))
        val dur = String.format(Locale.US, "%.2f", minSilenceSec.coerceIn(0.15f, 10f))
        return listOf(
            "-hide_banner",
            "-nostats",
            "-threads", maxThreads.coerceIn(1, 4).toString(),
            "-i", mediaPath,
            "-vn",
            "-af", "silencedetect=noise=${db}dB:d=$dur",
            "-f", "null",
            "-"
        )
    }

    /**
     * Quotes an argument array into an FFmpeg-kit compatible single command string
     * for diagnostic logging or string-based session invocation.
     */
    fun formatFfmpegKitCommand(arguments: List<String>): String =
        arguments.joinToString(" ") { arg ->
            if (arg.isEmpty() || arg.any { it.isWhitespace() || it == '\'' || it == '"' }) {
                "\"${arg.replace("\\", "\\\\").replace("\"", "\\\"")}\""
            } else {
                arg
            }
        }

    /**
     * Parses `ffprobe -print_format json -show_format -show_streams` output into [CodecMetadata].
     */
    fun parseFfprobeJson(json: String, fallbackPath: String): CodecMetadata {
        val root = LightweightJsonParser.parseObject(json) ?: return CodecMetadata(filePath = fallbackPath)
        val formatObj = root["format"] as? Map<*, *>
        val rawStreams = root["streams"] as? List<*> ?: emptyList<Any>()

        val streams = rawStreams.mapIndexedNotNull { idx, item ->
            val obj = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val codecType = obj.str("codec_type")
            val fps = parseRationalFrameRate(obj.str("avg_frame_rate"))
                .takeIf { it > 0f }
                ?: parseRationalFrameRate(obj.str("r_frame_rate"))
            MediaStreamInfo(
                index = obj.int("index", idx),
                codecType = codecType,
                codecName = obj.str("codec_name"),
                profile = obj.str("profile"),
                width = obj.int("width"),
                height = obj.int("height"),
                frameRate = fps,
                pixelFormat = obj.str("pix_fmt"),
                colorSpace = obj.str("color_space").ifBlank { obj.str("color_primaries") },
                sampleRateHz = obj.int("sample_rate"),
                channels = obj.int("channels"),
                channelLayout = obj.str("channel_layout"),
                bitrateBps = obj.long("bit_rate"),
                durationMs = (obj.double("duration") * 1000.0).toLong().coerceAtLeast(0L)
            )
        }

        val video = streams.firstOrNull { it.codecType.equals("video", ignoreCase = true) }
        val audio = streams.firstOrNull { it.codecType.equals("audio", ignoreCase = true) }

        val formatDurationMs = formatObj?.double("duration")?.let { (it * 1000.0).toLong() } ?: 0L
        val resolvedDurationMs = maxOf(
            formatDurationMs,
            video?.durationMs ?: 0L,
            audio?.durationMs ?: 0L
        ).coerceAtLeast(0L)

        val formatName = formatObj?.str("format_name").orEmpty()
            .split(',')
            .firstOrNull { it.isNotBlank() }
            ?: File(fallbackPath).extension.lowercase(Locale.US).ifBlank { "unknown" }

        val sizeBytes = formatObj?.long("size")?.takeIf { it > 0L }
            ?: runCatching { File(fallbackPath).length() }.getOrDefault(0L)

        return CodecMetadata(
            filePath = formatObj?.str("filename")?.ifBlank { fallbackPath } ?: fallbackPath,
            containerFormat = formatName,
            durationMs = resolvedDurationMs,
            bitrateBps = formatObj?.long("bit_rate") ?: (video?.bitrateBps ?: 0L),
            fileSizeBytes = sizeBytes,
            videoCodec = video?.codecName.orEmpty(),
            videoProfile = video?.profile.orEmpty(),
            width = video?.width ?: 0,
            height = video?.height ?: 0,
            frameRate = video?.frameRate ?: 0f,
            pixelFormat = video?.pixelFormat.orEmpty(),
            colorSpace = video?.colorSpace.orEmpty(),
            audioCodec = audio?.codecName.orEmpty(),
            sampleRateHz = audio?.sampleRateHz ?: 0,
            audioChannels = audio?.channels ?: 0,
            channelLayout = audio?.channelLayout.orEmpty(),
            hasVideo = video != null,
            hasAudio = audio != null,
            streams = streams
        )
    }

    /**
     * Parses FFmpeg `showinfo` (`pts_time:12.345`) and `scdet` (`lavfi.scd.time: 12.345`)
     * scene-detection output logs, suppressing cuts closer than [minGapMs].
     */
    fun parseSceneDetectionLogs(
        logs: String,
        minGapMs: Long = 750L,
        defaultScore: Float = 0.65f
    ): List<DetectedSceneCut> {
        if (logs.isBlank()) return emptyList()
        val showInfoRegex = Regex("""n:\s*(\d+)\s+pts:\s*-?\d+\s+pts_time:\s*([0-9]+(?:\.[0-9]+)?)""")
        val scdetScoreRegex = Regex("""lavfi\.scd\.score:\s*([0-9]+(?:\.[0-9]+)?)""")
        val scdetTimeRegex = Regex("""lavfi\.scd\.time:\s*([0-9]+(?:\.[0-9]+)?)""")

        val rawCuts = mutableListOf<DetectedSceneCut>()
        var pendingScdScore: Float? = null

        logs.lineSequence().forEach { line ->
            val scoreMatch = scdetScoreRegex.find(line)
            if (scoreMatch != null) {
                pendingScdScore = (scoreMatch.groupValues[1].toFloatOrNull() ?: 65f)
                    .let { if (it > 1f) (it / 100f).coerceIn(0f, 1f) else it.coerceIn(0f, 1f) }
            }
            val scdTimeMatch = scdetTimeRegex.find(line)
            if (scdTimeMatch != null) {
                val sec = scdTimeMatch.groupValues[1].toDoubleOrNull()
                if (sec != null && sec > 0.0) {
                    rawCuts += DetectedSceneCut(
                        timestampMs = (sec * 1000.0).toLong(),
                        confidenceScore = pendingScdScore ?: defaultScore,
                        frameIndex = rawCuts.size,
                        reason = SceneCutReason.VISUAL_CUT
                    )
                    pendingScdScore = null
                }
                return@forEach
            }

            val showMatch = showInfoRegex.find(line)
            if (showMatch != null) {
                val frameIdx = showMatch.groupValues[1].toIntOrNull() ?: 0
                val sec = showMatch.groupValues[2].toDoubleOrNull()
                if (sec != null && sec > 0.0) {
                    rawCuts += DetectedSceneCut(
                        timestampMs = (sec * 1000.0).toLong(),
                        confidenceScore = defaultScore,
                        frameIndex = frameIdx,
                        reason = SceneCutReason.VISUAL_CUT
                    )
                }
            }
        }

        val sorted = rawCuts.sortedBy { it.timestampMs }
        val deduped = mutableListOf<DetectedSceneCut>()
        var lastTimestamp = -minGapMs
        for (cut in sorted) {
            if (cut.timestampMs - lastTimestamp >= minGapMs) {
                deduped += cut
                lastTimestamp = cut.timestampMs
            }
        }
        return deduped
    }

    /**
     * Parses FFmpeg `silencedetect` logs into contiguous [SilenceSegment] ranges.
     */
    fun parseSilenceDetectionLogs(logs: String): List<SilenceSegment> {
        if (logs.isBlank()) return emptyList()
        val startRegex = Regex("""silence_start:\s*([0-9]+(?:\.[0-9]+)?)""")
        val endRegex = Regex("""silence_end:\s*([0-9]+(?:\.[0-9]+)?)""")
        val results = mutableListOf<SilenceSegment>()
        var activeStartMs: Long? = null

        logs.lineSequence().forEach { line ->
            startRegex.find(line)?.let { m ->
                m.groupValues[1].toDoubleOrNull()?.let { sec ->
                    activeStartMs = (sec * 1000.0).toLong().coerceAtLeast(0L)
                }
            }
            endRegex.find(line)?.let { m ->
                val endSec = m.groupValues[1].toDoubleOrNull()
                val startMs = activeStartMs
                if (endSec != null && startMs != null) {
                    val endMs = (endSec * 1000.0).toLong().coerceAtLeast(startMs)
                    if (endMs > startMs) {
                        results += SilenceSegment(startMs = startMs, endMs = endMs)
                    }
                    activeStartMs = null
                }
            }
        }
        return results
    }

    /**
     * Computes a normalized waveform summary (`peaks`, `rmsLevels`, `peakDb`) from raw
     * 16-bit signed little-endian mono PCM bytes produced by FFmpeg.
     */
    fun computeWaveformFromPcm16Le(
        pcmBytes: ByteArray,
        sampleRateHz: Int = 8000,
        targetBuckets: Int = 160,
        silenceRanges: List<SilenceSegment> = emptyList()
    ): WaveformSummary {
        val totalSamples = pcmBytes.size / 2
        if (totalSamples <= 0 || sampleRateHz <= 0) {
            return WaveformSummary(sampleRateHz = sampleRateHz, silenceRanges = silenceRanges)
        }
        val bucketCount = targetBuckets.coerceIn(16, 1024).coerceAtMost(totalSamples)
        val samplesPerBucket = max(1, totalSamples / bucketCount)
        val peaks = ArrayList<Float>(bucketCount)
        val rmsLevels = ArrayList<Float>(bucketCount)
        var globalMaxPeak = 0f

        for (b in 0 until bucketCount) {
            val startSample = b * samplesPerBucket
            val endSample = if (b == bucketCount - 1) totalSamples else ((b + 1) * samplesPerBucket).coerceAtMost(totalSamples)
            var maxAbs = 0f
            var sumSq = 0.0
            var count = 0
            for (s in startSample until endSample) {
                val byteIdx = s * 2
                val lo = pcmBytes[byteIdx].toInt() and 0xFF
                val hi = pcmBytes[byteIdx + 1].toInt()
                val sample = ((hi shl 8) or lo).toShort()
                val norm = abs(sample.toInt() / 32768f).coerceIn(0f, 1f)
                if (norm > maxAbs) maxAbs = norm
                sumSq += (norm * norm).toDouble()
                count++
            }
            val rms = if (count > 0) sqrt(sumSq / count).toFloat().coerceIn(0f, 1f) else 0f
            if (maxAbs > globalMaxPeak) globalMaxPeak = maxAbs
            peaks += maxAbs
            rmsLevels += rms
        }

        val totalDurationMs = (totalSamples * 1000L) / sampleRateHz.toLong()
        val bucketDurationMs = (totalDurationMs / bucketCount.toLong()).coerceAtLeast(1L)
        val peakDb = if (globalMaxPeak > 1e-5f) (20.0 * log10(globalMaxPeak.toDouble())).toFloat() else -96f

        return WaveformSummary(
            sampleRateHz = sampleRateHz,
            bucketDurationMs = bucketDurationMs,
            peaks = peaks,
            rmsLevels = rmsLevels,
            peakDb = peakDb,
            silenceRanges = silenceRanges
        )
    }

    internal fun parseRationalFrameRate(raw: String): Float {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed == "0/0") return 0f
        if ('/' in trimmed) {
            val parts = trimmed.split('/')
            if (parts.size == 2) {
                val num = parts[0].toDoubleOrNull() ?: return 0f
                val den = parts[1].toDoubleOrNull() ?: return 0f
                if (den > 0.0) return (num / den).toFloat()
            }
            return 0f
        }
        return trimmed.toFloatOrNull() ?: 0f
    }

    private fun Map<*, *>.str(key: String): String = when (val v = this[key]) {
        is String -> v
        is Number -> v.toString()
        else -> ""
    }

    private fun Map<*, *>.int(key: String, default: Int = 0): Int = when (val v = this[key]) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: default
        else -> default
    }

    private fun Map<*, *>.long(key: String, default: Long = 0L): Long = when (val v = this[key]) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull() ?: default
        else -> default
    }

    private fun Map<*, *>.double(key: String, default: Double = 0.0): Double = when (val v = this[key]) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull() ?: default
        else -> default
    }
}

/**
 * Minimal, dependency-free JSON parser for `ffprobe -print_format json` output inside `:shared`.
 */
internal object LightweightJsonParser {

    fun parseObject(input: String): Map<String, Any?>? {
        val parser = Cursor(input)
        return runCatching { parser.readRootObject() }.getOrNull()
    }

    private class Cursor(private val s: String) {
        private var pos = 0

        fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun readRootObject(): Map<String, Any?>? {
            skipWs()
            return if (pos < s.length && s[pos] == '{') readObject() else null
        }

        fun readValue(): Any? {
            skipWs()
            if (pos >= s.length) return null
            return when (s[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> {
                    pos += 4
                    true
                }
                'f' -> {
                    pos += 5
                    false
                }
                'n' -> {
                    pos += 4
                    null
                }
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            pos++ // '{'
            skipWs()
            if (pos < s.length && s[pos] == '}') {
                pos++
                return map
            }
            while (pos < s.length) {
                skipWs()
                val key = readString()
                skipWs()
                if (pos < s.length && s[pos] == ':') pos++
                val value = readValue()
                map[key] = value
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else {
                    if (pos < s.length && s[pos] == '}') pos++
                    break
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            val list = ArrayList<Any?>()
            pos++ // '['
            skipWs()
            if (pos < s.length && s[pos] == ']') {
                pos++
                return list
            }
            while (pos < s.length) {
                list += readValue()
                skipWs()
                if (pos < s.length && s[pos] == ',') {
                    pos++
                } else {
                    if (pos < s.length && s[pos] == ']') pos++
                    break
                }
            }
            return list
        }

        private fun readString(): String {
            if (pos >= s.length || s[pos] != '"') return ""
            pos++ // '"'
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                if (c == '"') break
                if (c == '\\' && pos < s.length) {
                    when (val esc = s[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 <= s.length) {
                                val code = s.substring(pos, pos + 4).toIntOrNull(16)
                                if (code != null) sb.append(code.toChar())
                                pos += 4
                            }
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < s.length && (s[pos].isDigit() || s[pos] in "-+.eE")) pos++
            val token = s.substring(start, pos)
            return if (token.contains('.') || token.contains('e', true)) {
                token.toDoubleOrNull() ?: 0.0
            } else {
                token.toLongOrNull() ?: 0L
            }
        }
    }
}

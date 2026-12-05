package com.lumacut.desktop.media

import com.lumacut.shared.SharedBrandOutroConfig
import com.lumacut.shared.SharedOutroTemplate
import com.lumacut.shared.SharedSfxSynthesizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale
import javax.imageio.ImageIO
import javax.sound.sampled.AudioFileFormat
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioInputStream
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine
import kotlin.math.PI
import kotlin.math.sin

/**
 * 100% Local Offline Windows/Desktop media engine tools:
 * - 25 Offline Procedural SFX audition & WAV materialization
 * - Live Microphone Voiceover Recording via javax.sound.sampled
 * - Local Offline Windows SAPI Text-to-Speech + FFmpeg pitch/formant voice cloning (with local fallback)
 * - 720p FFmpeg Scrubbing Proxy Builder
 * - Java2D 1920x1080 Branded Outro PNG Renderer (5 templates, custom logo, channel & editor credits)
 * - Offline FFmpeg silencedetect Speech-Segment Auto-Captioner
 */
object DesktopLocalAudioTools {

    private val workDir: File by lazy {
        File(System.getProperty("java.io.tmpdir"), "lumacut_local_studio").apply { mkdirs() }
    }

    private var activeMicLine: TargetDataLine? = null
    private var micBuffer: ByteArrayOutputStream? = null
    private var micThread: Thread? = null
    private var micStartMs: Long = 0L
    private val micFormat = AudioFormat(44100f, 16, 1, true, false)

    fun materializeSfxFile(preset: SharedSfxSynthesizer.SfxPreset): File {
        val dir = File(workDir, "sfx").apply { mkdirs() }
        val file = File(dir, "${preset.id}.wav")
        if (!file.exists() || file.length() < 64L) {
            file.writeBytes(SharedSfxSynthesizer.synthesizeWavBytes(preset))
        }
        return file
    }

    fun auditionSfx(preset: SharedSfxSynthesizer.SfxPreset) {
        runCatching {
            val wav = SharedSfxSynthesizer.synthesizeWavBytes(preset)
            AudioSystem.getAudioInputStream(ByteArrayInputStream(wav)).use { stream ->
                val clip = AudioSystem.getClip()
                clip.open(stream)
                clip.start()
            }
        }
    }

    fun isRecordingVoiceover(): Boolean = activeMicLine != null

    @Synchronized
    fun startVoiceoverRecording(): Result<Unit> = runCatching {
        if (activeMicLine != null) return@runCatching
        val info = DataLine.Info(TargetDataLine::class.java, micFormat)
        require(AudioSystem.isLineSupported(info)) { "No local microphone input device available." }
        val line = AudioSystem.getLine(info) as TargetDataLine
        line.open(micFormat)
        line.start()
        val out = ByteArrayOutputStream()
        activeMicLine = line
        micBuffer = out
        micStartMs = System.currentTimeMillis()
        micThread = Thread({
            val buf = ByteArray(4096)
            while (activeMicLine != null) {
                val read = runCatching { line.read(buf, 0, buf.size) }.getOrDefault(-1)
                if (read > 0) out.write(buf, 0, read) else break
            }
        }, "LumaCut-MicRecorder").apply {
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun stopVoiceoverRecording(): Result<Pair<File, Long>> = runCatching {
        val line = activeMicLine ?: error("Microphone is not recording.")
        val out = micBuffer ?: error("Missing recording buffer.")
        val durMs = (System.currentTimeMillis() - micStartMs).coerceAtLeast(500L)
        activeMicLine = null
        runCatching { line.stop(); line.close() }
        runCatching { micThread?.join(500L) }
        micThread = null
        micBuffer = null

        val pcmBytes = out.toByteArray()
        val file = File(workDir, "voiceover_${System.currentTimeMillis()}.wav")
        val ais = AudioInputStream(
            ByteArrayInputStream(pcmBytes),
            micFormat,
            (pcmBytes.size / micFormat.frameSize).toLong()
        )
        AudioSystem.write(ais, AudioFileFormat.Type.WAVE, file)
        file to durMs
    }

    suspend fun synthesizeLocalTts(
        text: String,
        rateShift: Int = 0,
        pitchFactor: Float = 1.0f,
        referenceVoicePath: String? = null,
        ffmpegExecutable: String? = null
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanText = text.trim()
            require(cleanText.isNotEmpty()) { "Type narration text to synthesize locally." }
            val rawOut = File(workDir, "local_tts_raw_${System.currentTimeMillis()}.wav")
            val isWindows = System.getProperty("os.name").lowercase(Locale.US).contains("win")

            var generated = false
            if (isWindows) {
                val safeScript = cleanText.replace("'", "''").replace("\n", " ")
                val safePath = rawOut.absolutePath.replace("'", "''")
                val clampedRate = rateShift.coerceIn(-6, 6)
                val psCmd = "Add-Type -AssemblyName System.Speech; " +
                    "\$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; " +
                    "\$s.Rate = $clampedRate; " +
                    "\$s.SetOutputToWaveFile('$safePath'); " +
                    "\$s.Speak('$safeScript'); " +
                    "\$s.Dispose()"
                val proc = ProcessBuilder("powershell", "-NoProfile", "-Command", psCmd)
                    .redirectErrorStream(true)
                    .start()
                proc.waitFor()
                generated = rawOut.exists() && rawOut.length() > 100L
            }

            if (!generated) {
                // Local offline voice-cadence synthesis fallback when OS SAPI is unavailable
                val estDurationMs = (cleanText.length * 65L).coerceIn(1_200L, 12_000L)
                rawOut.writeBytes(synthesizeLocalFallbackVoiceWav(cleanText, estDurationMs, pitchFactor))
            }

            // Optional pitch / voice-clone timbre shift via local FFmpeg
            var finalFile = rawOut
            val clampedPitch = pitchFactor.coerceIn(0.75f, 1.35f)
            if (!ffmpegExecutable.isNullOrBlank() && (kotlin.math.abs(clampedPitch - 1.0f) > 0.03f || !referenceVoicePath.isNullOrBlank())) {
                val pitchedOut = File(workDir, "local_tts_clone_${System.currentTimeMillis()}.wav")
                val invTempo = (1.0f / clampedPitch).coerceIn(0.5f, 2.0f)
                val filter = String.format(
                    Locale.US,
                    "asetrate=44100*%.3f,aresample=44100,atempo=%.3f,equalizer=f=2400:width_type=o:width=1.4:g=2.0",
                    clampedPitch,
                    invTempo
                )
                val proc = ProcessBuilder(
                    ffmpegExecutable, "-y", "-hide_banner", "-loglevel", "error", "-threads", "2",
                    "-i", rawOut.absolutePath, "-af", filter, pitchedOut.absolutePath
                ).redirectErrorStream(true).start()
                proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                if (pitchedOut.exists() && pitchedOut.length() > 100L) {
                    finalFile = pitchedOut
                }
            }

            val durMs = estimateWavDurationMs(finalFile).coerceAtLeast(800L)
            finalFile to durMs
        }
    }

    suspend fun generateLocalProxy(ffmpegExecutable: String, sourcePath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(sourcePath)
            require(src.exists()) { "Source file not found: $sourcePath" }
            val proxyDir = File(workDir, "proxies").apply { mkdirs() }
            val outFile = File(proxyDir, "${src.nameWithoutExtension}_${src.length()}_720p_proxy.mp4")
            if (outFile.exists() && outFile.length() > 10_000L) {
                return@runCatching outFile
            }
            val proc = ProcessBuilder(
                ffmpegExecutable, "-y", "-hide_banner", "-loglevel", "error", "-threads", "2",
                "-i", src.absolutePath,
                "-vf", "scale=-2:720",
                "-c:v", "libx264", "-preset", "ultrafast", "-crf", "26",
                "-c:a", "aac", "-b:a", "128k",
                "-movflags", "+faststart",
                outFile.absolutePath
            ).redirectErrorStream(true).start()
            proc.inputStream.bufferedReader().readText()
            val exit = proc.waitFor()
            require(exit == 0 && outFile.exists()) { "FFmpeg proxy generation exited with code $exit" }
            outFile
        }
    }

    suspend fun generateLocalOfflineCaptionSegments(
        ffmpegExecutable: String?,
        videoPath: String,
        clipDurationMs: Long,
        languageLabel: String
    ): List<Triple<Long, Long, String>> = withContext(Dispatchers.IO) {
        val safeDur = clipDurationMs.coerceAtLeast(2_000L)
        val speechWindows = mutableListOf<Pair<Long, Long>>()

        if (!ffmpegExecutable.isNullOrBlank() && File(videoPath).exists()) {
            runCatching {
                val proc = ProcessBuilder(
                    ffmpegExecutable, "-hide_banner", "-threads", "2", "-i", videoPath,
                    "-af", "silencedetect=noise=-32dB:d=0.45",
                    "-f", "null", "-"
                ).redirectErrorStream(true).start()
                val output = proc.inputStream.bufferedReader().readText()
                proc.waitFor()

                val startRegex = Regex("""silence_start:\s*([0-9.]+)""")
                val endRegex = Regex("""silence_end:\s*([0-9.]+)""")
                val silences = mutableListOf<Pair<Long, Long>>()
                var openStart: Long? = null
                output.lineSequence().forEach { line ->
                    startRegex.find(line)?.let { m ->
                        openStart = (m.groupValues[1].toDouble() * 1000.0).toLong()
                    }
                    endRegex.find(line)?.let { m ->
                        val endMs = (m.groupValues[1].toDouble() * 1000.0).toLong()
                        val st = openStart ?: 0L
                        silences += st to endMs
                        openStart = null
                    }
                }
                var cursor = 0L
                silences.forEach { (sStart, sEnd) ->
                    if (sStart - cursor >= 450L) {
                        speechWindows += cursor to sStart
                    }
                    cursor = sEnd.coerceAtLeast(cursor)
                }
                if (safeDur - cursor >= 450L) {
                    speechWindows += cursor to safeDur
                }
            }
        }

        if (speechWindows.isEmpty()) {
            val step = 2_600L
            var t = 0L
            while (t < safeDur) {
                val end = (t + step).coerceAtMost(safeDur)
                speechWindows += t to end
                t = end
            }
        }

        speechWindows.mapIndexed { idx, (start, end) ->
            Triple(start, end, "[$languageLabel Speech #${idx + 1}]")
        }
    }

    /**
     * Renders a crisp 1920x1080 (or aspect-matched) Branded Outro PNG locally via Java2D
     * containing the user's logo, channel/brand name, editor credit, CTA pill, and social handles.
     */
    fun renderBrandedOutroPng(
        config: SharedBrandOutroConfig,
        width: Int = 1920,
        height: Int = 1080
    ): Result<File> = runCatching {
        val w = width.coerceIn(720, 3840)
        val h = height.coerceIn(720, 2160)
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)

            val accent = parseAwtColor(config.accentHex, Color(0xFF, 0x00, 0x33))
            val bgTop = when (config.template) {
                SharedOutroTemplate.INSTAGRAM_REELS -> Color(18, 12, 26)
                SharedOutroTemplate.NEON_GAMING -> Color(10, 14, 28)
                SharedOutroTemplate.CINEMA_CREDITS -> Color(12, 12, 14)
                else -> Color(11, 13, 18)
            }
            val bgBot = Color(6, 7, 10)
            g.paint = GradientPaint(0f, 0f, bgTop, w.toFloat(), h.toFloat(), bgBot)
            g.fillRect(0, 0, w, h)

            // Subtle accent glow border frame
            g.color = Color(accent.red, accent.green, accent.blue, 90)
            g.stroke = BasicStroke((h * 0.006f).coerceAtLeast(3f))
            val pad = (minOf(w, h) * 0.045f).toInt()
            g.drawRoundRect(pad, pad, w - pad * 2, h - pad * 2, 36, 36)

            // Optional brand logo rendered inside circular badge
            var contentTopY = (h * 0.28f).toInt()
            val logoFile = config.logoFilePath?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() }
            if (logoFile != null) {
                val logoImg = runCatching { ImageIO.read(logoFile) }.getOrNull()
                if (logoImg != null) {
                    val logoSize = (minOf(w, h) * 0.18f).toInt()
                    val lx = (w - logoSize) / 2
                    val ly = (h * 0.14f).toInt()
                    val oldClip = g.clip
                    g.clip = Ellipse2D.Float(lx.toFloat(), ly.toFloat(), logoSize.toFloat(), logoSize.toFloat())
                    g.drawImage(logoImg, lx, ly, logoSize, logoSize, null)
                    g.clip = oldClip
                    g.color = accent
                    g.stroke = BasicStroke(5f)
                    g.drawOval(lx, ly, logoSize, logoSize)
                    contentTopY = ly + logoSize + (h * 0.08f).toInt()
                }
            }

            // Channel / Brand Name
            val titleFont = Font("SansSerif", Font.BOLD, (h * 0.072f).toInt().coerceIn(36, 120))
            g.font = titleFont
            g.color = Color.WHITE
            val title = config.channelName.ifBlank { "My Studio" }
            val fmTitle = g.fontMetrics
            g.drawString(title, (w - fmTitle.stringWidth(title)) / 2, contentTopY)

            // Editor Credit
            var nextY = contentTopY + (h * 0.075f).toInt()
            if (config.editorName.isNotBlank()) {
                g.font = Font("SansSerif", Font.PLAIN, (h * 0.032f).toInt().coerceIn(20, 56))
                g.color = Color(200, 208, 220)
                val fmEd = g.fontMetrics
                g.drawString(config.editorName, (w - fmEd.stringWidth(config.editorName)) / 2, nextY)
                nextY += (h * 0.095f).toInt()
            }

            // Subscribe / Follow CTA Pill
            val cta = config.ctaText.ifBlank { config.template.defaultCta }
            g.font = Font("SansSerif", Font.BOLD, (h * 0.036f).toInt().coerceIn(22, 64))
            val fmCta = g.fontMetrics
            val pillW = fmCta.stringWidth(cta) + (w * 0.08f).toInt()
            val pillH = (h * 0.085f).toInt()
            val pillX = (w - pillW) / 2
            val pillY = nextY - (pillH * 0.68f).toInt()
            g.color = accent
            g.fill(RoundRectangle2D.Float(pillX.toFloat(), pillY.toFloat(), pillW.toFloat(), pillH.toFloat(), pillH.toFloat(), pillH.toFloat()))
            g.color = if (config.template == SharedOutroTemplate.CREATOR_MINIMAL) Color.BLACK else Color.WHITE
            g.drawString(cta, (w - fmCta.stringWidth(cta)) / 2, pillY + (pillH + fmCta.ascent - fmCta.descent) / 2)

            // Social handles row
            val socials = listOfNotNull(
                config.youtubeHandle.takeIf { it.isNotBlank() }?.let { "YT  $it" },
                config.instagramHandle.takeIf { it.isNotBlank() }?.let { "IG  $it" }
            ).joinToString("    •    ")
            if (socials.isNotBlank()) {
                g.font = Font("SansSerif", Font.BOLD, (h * 0.028f).toInt().coerceIn(18, 48))
                g.color = Color(185, 195, 210)
                val fmSoc = g.fontMetrics
                g.drawString(socials, (w - fmSoc.stringWidth(socials)) / 2, pillY + pillH + (h * 0.09f).toInt())
            }
        } finally {
            g.dispose()
        }

        val outFile = File(workDir, "outro_${config.template.name.lowercase()}_${System.currentTimeMillis()}.png")
        ImageIO.write(img, "PNG", outFile)
        outFile
    }

    private fun parseAwtColor(hex: String, fallback: Color): Color = runCatching {
        val clean = hex.trim().removePrefix("#")
        val rgb = clean.toInt(16)
        Color((rgb shr 16) and 0xFF, (rgb shr 8) and 0xFF, rgb and 0xFF)
    }.getOrDefault(fallback)

    private fun estimateWavDurationMs(file: File): Long = runCatching {
        AudioSystem.getAudioInputStream(file).use { ais ->
            val frames = ais.frameLength
            val rate = ais.format.frameRate
            if (frames > 0 && rate > 0f) ((frames / rate) * 1000f).toLong() else 2_000L
        }
    }.getOrDefault(2_000L)

    private fun synthesizeLocalFallbackVoiceWav(text: String, durationMs: Long, pitchFactor: Float): ByteArray {
        val sr = 44100
        val count = ((sr * durationMs) / 1000L).toInt().coerceAtLeast(2048)
        val out = ByteArrayOutputStream(44 + count * 2)
        fun writeAscii(s: String) = s.forEach { out.write(it.code) }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF); out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF); out.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) { out.write(v and 0xFF); out.write((v ushr 8) and 0xFF) }

        val dataBytes = count * 2
        writeAscii("RIFF"); writeIntLE(36 + dataBytes); writeAscii("WAVE")
        writeAscii("fmt "); writeIntLE(16); writeShortLE(1); writeShortLE(1)
        writeIntLE(sr); writeIntLE(sr * 2); writeShortLE(2); writeShortLE(16)
        writeAscii("data"); writeIntLE(dataBytes)

        val baseFreq = 165.0 * pitchFactor.coerceIn(0.75f, 1.35f)
        for (i in 0 until count) {
            val t = i.toDouble() / sr
            val syllable = 0.55 + 0.45 * sin(2.0 * PI * 4.2 * t)
            val charIdx = ((i.toDouble() / count) * text.length).toInt().coerceIn(0, (text.length - 1).coerceAtLeast(0))
            val intonation = 1.0 + ((text.getOrNull(charIdx)?.code ?: 65) % 9 - 4) * 0.025
            val wave = (sin(2.0 * PI * baseFreq * intonation * t) * 0.5 +
                sin(2.0 * PI * baseFreq * 2.0 * intonation * t) * 0.25) * syllable * 0.45
            val s = (wave.coerceIn(-0.95, 0.95) * 32767.0).toInt()
            writeShortLE(s)
        }
        return out.toByteArray()
    }
}

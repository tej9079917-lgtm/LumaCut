package com.lumacut.shared

import java.util.Locale

/**
 * Generates real FFmpeg command-line arguments for exporting a [SharedTimelineState]
 * to a standards-compliant H.264/AAC MP4 file on Windows / Desktop JVM.
 *
 * Supports all 10 Creator Pro features:
 * - Trim, Speed, Scale/Pad, Clip Reverse (reverse / areverse)
 * - Freeze Frame PNG still clips (-loop 1 -t dur)
 * - Audio Fade In / Fade Out (afade) on video & music tracks
 * - Color Grading & Filter Presets (eq + colorbalance)
 * - Timed Text & Title Overlays (drawtext with enable='between(t,...)')
 * - Mute All Imported Videos & Track Solo / Track Mute rules
 */
object FfmpegCommandBuilder {

    fun buildExportCommand(
        ffmpegExecutable: String,
        timeline: SharedTimelineState,
        config: SharedExportConfig
    ): List<String> {
        require(timeline.videoClips.isNotEmpty()) { "Cannot export an empty timeline." }

        val args = mutableListOf(
            ffmpegExecutable,
            "-y",
            "-hide_banner",
            "-loglevel", "error",
            "-progress", "pipe:1",
            "-nostats"
        )

        // 1. Add all video / freeze-frame clip inputs
        timeline.videoClips.forEach { clip ->
            if (clip.isFreezeFrame) {
                args += listOf("-loop", "1", "-t", formatSec(clip.durationMs), "-i", clip.filePath)
            } else {
                args += listOf("-i", clip.filePath)
            }
        }

        // 2. Add audible music/voiceover inputs honoring Track Solo
        val audibleAudioClips = timeline.audioClips.filter { it.effectiveAudible(timeline.trackFlags) }
        val audioInputStartIndex = timeline.videoClips.size
        audibleAudioClips.forEach { audio ->
            args += listOf("-i", audio.filePath)
        }

        val hasAudibleVideoAudio = timeline.videoClips.any {
            !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        val hasFinalAudio = hasAudibleVideoAudio || audibleAudioClips.isNotEmpty()

        val filterChains = mutableListOf<String>()
        val concatVideoLabels = mutableListOf<String>()
        val concatAudioLabels = mutableListOf<String>()

        // 3. Per-video-clip filters
        timeline.videoClips.forEachIndexed { idx, clip ->
            val trimStartSec = formatSec(clip.trimStartMs)
            val trimEndSec = formatSec(clip.trimEndMs)
            val speed = clip.safeSpeed
            val ptsFactor = formatFloat(1f / speed)

            val vLabel = "[v$idx]"
            filterChains += buildString {
                append("[$idx:v]")
                if (clip.isFreezeFrame) {
                    append("trim=duration=${formatSec(clip.durationMs)},setpts=PTS-STARTPTS,")
                } else {
                    append("trim=start=$trimStartSec:end=$trimEndSec,")
                    append("setpts=(PTS-STARTPTS)*$ptsFactor,")
                    if (clip.isReversed) {
                        append("reverse,")
                    }
                }
                append("fps=${config.fps},")
                append("scale=${config.width}:${config.height}:force_original_aspect_ratio=decrease,")
                append("pad=${config.width}:${config.height}:(ow-iw)/2:(oh-ih)/2:black,")
                val colorChain = buildColorFilterChain(clip.colorGrade)
                if (colorChain.isNotEmpty()) {
                    append(colorChain).append(",")
                }
                append("setsar=1,format=yuv420p")
                append(vLabel)
            }
            concatVideoLabels += vLabel

            if (hasFinalAudio) {
                val aLabel = "[va$idx]"
                val clipMuted = clip.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
                if (clipMuted) {
                    val durSec = formatSec(clip.durationMs)
                    filterChains += "anullsrc=channel_layout=stereo:sample_rate=48000,atrim=duration=$durSec,asetpts=PTS-STARTPTS$aLabel"
                } else {
                    val atempoChain = buildAtempoChain(speed)
                    val vol = formatFloat(clip.volume.coerceIn(0f, 2f))
                    val fadeChain = buildAudioFadeChain(clip.durationMs, clip.fadeInMs, clip.fadeOutMs)
                    filterChains += buildString {
                        append("[$idx:a]")
                        append("atrim=start=$trimStartSec:end=$trimEndSec,")
                        append("asetpts=PTS-STARTPTS,")
                        if (clip.isReversed) {
                            append("areverse,")
                        }
                        if (atempoChain.isNotEmpty()) {
                            append(atempoChain).append(",")
                        }
                        append("volume=$vol,")
                        if (fadeChain.isNotEmpty()) {
                            append(fadeChain).append(",")
                        }
                        append("aformat=sample_rates=48000:channel_layouts=stereo")
                        append(aLabel)
                    }
                }
                concatAudioLabels += aLabel
            }
        }

        // 4. Concatenate V1 video clips
        val nClips = timeline.videoClips.size
        val baseVideoLabel = if (timeline.textOverlays.isNotEmpty()) "[vbase]" else "[vout]"
        if (hasFinalAudio) {
            val interleaved = buildString {
                for (i in 0 until nClips) {
                    append(concatVideoLabels[i]).append(concatAudioLabels[i])
                }
            }
            filterChains += "${interleaved}concat=n=$nClips:v=1:a=1${baseVideoLabel}[vbus]"
        } else {
            filterChains += "${concatVideoLabels.joinToString("")}concat=n=$nClips:v=1:a=0${baseVideoLabel}"
        }

        // 5. Burn timed Text & Title Overlays onto video bus
        if (timeline.textOverlays.isNotEmpty()) {
            val drawTextChain = timeline.textOverlays.joinToString(",") { overlay ->
                val escaped = escapeDrawText(overlay.text)
                val startSec = formatSec(overlay.startTimeMs)
                val endSec = formatSec(overlay.endTimeMs)
                val yExpr = when (overlay.position) {
                    SharedTextPosition.TOP -> "h*0.10"
                    SharedTextPosition.CENTER -> "(h-text_h)/2"
                    SharedTextPosition.LOWER_THIRD -> "h*0.80"
                }
                val color = sanitizeHexColor(overlay.colorHex)
                val scaledFont = ((overlay.fontSizeSp * config.height) / 720).coerceIn(22, 160)
                "drawtext=text='$escaped':fontsize=$scaledFont:fontcolor=$color:x=(w-text_w)/2:y=$yExpr:box=1:boxcolor=black@0.48:boxborderw=12:enable='between(t,$startSec,$endSec)'"
            }
            filterChains += "${baseVideoLabel}${drawTextChain}[vout]"
        }

        // 6. Mix independent background music / voiceover tracks with video audio bus
        var finalAudioLabel = "[vbus]"
        if (hasFinalAudio && audibleAudioClips.isNotEmpty()) {
            val mixInputs = mutableListOf("[vbus]")
            audibleAudioClips.forEachIndexed { i, audio ->
                val inputIdx = audioInputStartIndex + i
                val label = "[m$i]"
                val startSec = formatSec(audio.trimStartMs)
                val endSec = formatSec(audio.trimEndMs)
                val delayMs = audio.startTimeMs.coerceAtLeast(0L)
                val vol = formatFloat(audio.volume.coerceIn(0f, 2f))
                val fadeChain = buildAudioFadeChain(audio.durationMs, audio.fadeInMs, audio.fadeOutMs)
                filterChains += buildString {
                    append("[$inputIdx:a]")
                    append("atrim=start=$startSec:end=$endSec,")
                    append("asetpts=PTS-STARTPTS,")
                    append("volume=$vol,")
                    if (fadeChain.isNotEmpty()) {
                        append(fadeChain).append(",")
                    }
                    append("aformat=sample_rates=48000:channel_layouts=stereo")
                    if (delayMs > 0L) {
                        append(",adelay=${delayMs}|${delayMs}")
                    }
                    append(label)
                }
                mixInputs += label
            }
            filterChains += "${mixInputs.joinToString("")}amix=inputs=${mixInputs.size}:duration=first:dropout_transition=0:normalize=0[aout]"
            finalAudioLabel = "[aout]"
        }

        args += listOf(
            "-filter_complex", filterChains.joinToString(";"),
            "-map", "[vout]"
        )

        if (hasFinalAudio) {
            args += listOf(
                "-map", finalAudioLabel,
                "-c:a", "aac",
                "-b:a", "${config.audioBitrateKbps}k",
                "-ar", "48000"
            )
        } else {
            args += "-an"
        }

        args += listOf(
            "-c:v", "libx264",
            "-preset", "veryfast",
            "-crf", config.crf.coerceIn(14, 32).toString(),
            "-pix_fmt", "yuv420p",
            "-movflags", "+faststart",
            config.outputPath
        )

        return args
    }

    fun buildColorFilterChain(grade: SharedColorGrade): String {
        if (grade.isIdentity) return ""
        val parts = mutableListOf<String>()
        val b = formatFloat(grade.brightness.coerceIn(-0.5f, 0.5f))
        val c = formatFloat(grade.contrast.coerceIn(0.5f, 1.8f))
        val s = formatFloat(grade.saturation.coerceIn(0f, 2f))
        parts += "eq=brightness=$b:contrast=$c:saturation=$s"
        if (grade.preset.ffmpegExtraFilter.isNotBlank()) {
            parts += grade.preset.ffmpegExtraFilter
        }
        return parts.joinToString(",")
    }

    fun buildAudioFadeChain(durationMs: Long, fadeInMs: Long, fadeOutMs: Long): String {
        val parts = mutableListOf<String>()
        val safeIn = fadeInMs.coerceIn(0L, durationMs / 2L)
        val safeOut = fadeOutMs.coerceIn(0L, durationMs / 2L)
        if (safeIn >= 50L) {
            parts += "afade=t=in:st=0:d=${formatSec(safeIn)}"
        }
        if (safeOut >= 50L) {
            val outStart = (durationMs - safeOut).coerceAtLeast(0L)
            parts += "afade=t=out:st=${formatSec(outStart)}:d=${formatSec(safeOut)}"
        }
        return parts.joinToString(",")
    }

    fun buildAtempoChain(speed: Float): String {
        val safe = speed.coerceIn(0.25f, 4f)
        if (kotlin.math.abs(safe - 1f) < 0.005f) return ""
        val stages = mutableListOf<Float>()
        var remaining = safe
        while (remaining > 2.0f) {
            stages += 2.0f
            remaining /= 2.0f
        }
        while (remaining < 0.5f) {
            stages += 0.5f
            remaining /= 0.5f
        }
        stages += remaining
        return stages.joinToString(",") { "atempo=${formatFloat(it)}" }
    }

    private fun escapeDrawText(raw: String): String =
        raw.replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
            .replace("%", "\\%")
            .replace("\n", " ")

    private fun sanitizeHexColor(hex: String): String {
        val cleaned = hex.trim().removePrefix("#")
        return if (cleaned.matches(Regex("^[0-9A-Fa-f]{6}$"))) "0x$cleaned" else "0xFFFFFF"
    }

    private fun formatSec(ms: Long): String =
        String.format(Locale.US, "%.3f", ms.coerceAtLeast(0L) / 1000.0)

    private fun formatFloat(v: Float): String =
        String.format(Locale.US, "%.4f", v)
}

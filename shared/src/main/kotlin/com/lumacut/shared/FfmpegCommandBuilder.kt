package com.lumacut.shared

import java.util.Locale

/**
 * Generates real FFmpeg command-line arguments for exporting a [SharedTimelineState]
 * to a standards-compliant H.264/AAC MP4 file on Windows / Desktop JVM.
 *
 * Guarantees:
 * - Accurate trim, speed, scale, and aspect-ratio letterbox padding for each V1 video clip
 * - Full support for Mute All Imported Videos and per-clip audio mute/volume overrides
 * - Mixed muted and unmuted video clips concatenate cleanly without FFmpeg stream errors
 * - Independent A1 music/voiceover tracks remain audible even when all video clips are muted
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

        // 1. Add all video clip inputs
        timeline.videoClips.forEach { clip ->
            args += listOf("-i", clip.filePath)
        }

        // 2. Add audible music/voiceover inputs
        val audibleAudioClips = timeline.audioClips.filter { it.isAudible }
        val audioInputStartIndex = timeline.videoClips.size
        audibleAudioClips.forEach { audio ->
            args += listOf("-i", audio.filePath)
        }

        val hasAudibleVideoAudio = timeline.videoClips.any { !it.effectiveMuted(timeline.muteAllImportedVideos) }
        val hasFinalAudio = hasAudibleVideoAudio || audibleAudioClips.isNotEmpty()

        val filterChains = mutableListOf<String>()
        val concatVideoLabels = mutableListOf<String>()
        val concatAudioLabels = mutableListOf<String>()

        // 3. Per-video-clip trim, scale/pad, speed, and audio (or silent fill) filters
        timeline.videoClips.forEachIndexed { idx, clip ->
            val trimStartSec = formatSec(clip.trimStartMs)
            val trimEndSec = formatSec(clip.trimEndMs)
            val speed = clip.safeSpeed
            val ptsFactor = formatFloat(1f / speed)

            val vLabel = "[v$idx]"
            filterChains += buildString {
                append("[$idx:v]")
                append("trim=start=$trimStartSec:end=$trimEndSec,")
                append("setpts=(PTS-STARTPTS)*$ptsFactor,")
                append("fps=${config.fps},")
                append("scale=${config.width}:${config.height}:force_original_aspect_ratio=decrease,")
                append("pad=${config.width}:${config.height}:(ow-iw)/2:(oh-ih)/2:black,")
                append("setsar=1,format=yuv420p")
                append(vLabel)
            }
            concatVideoLabels += vLabel

            if (hasFinalAudio) {
                val aLabel = "[va$idx]"
                val clipMuted = clip.effectiveMuted(timeline.muteAllImportedVideos)
                if (clipMuted) {
                    val durSec = formatSec(clip.durationMs)
                    filterChains += "anullsrc=channel_layout=stereo:sample_rate=48000,atrim=duration=$durSec,asetpts=PTS-STARTPTS$aLabel"
                } else {
                    val atempoChain = buildAtempoChain(speed)
                    val vol = formatFloat(clip.volume.coerceIn(0f, 2f))
                    filterChains += buildString {
                        append("[$idx:a]")
                        append("atrim=start=$trimStartSec:end=$trimEndSec,")
                        append("asetpts=PTS-STARTPTS,")
                        if (atempoChain.isNotEmpty()) {
                            append(atempoChain).append(",")
                        }
                        append("volume=$vol,")
                        append("aformat=sample_rates=48000:channel_layouts=stereo")
                        append(aLabel)
                    }
                }
                concatAudioLabels += aLabel
            }
        }

        // 4. Concatenate V1 video clips
        val nClips = timeline.videoClips.size
        if (hasFinalAudio) {
            val interleaved = buildString {
                for (i in 0 until nClips) {
                    append(concatVideoLabels[i]).append(concatAudioLabels[i])
                }
            }
            filterChains += "${interleaved}concat=n=$nClips:v=1:a=1[vout][vbus]"
        } else {
            filterChains += "${concatVideoLabels.joinToString("")}concat=n=$nClips:v=1:a=0[vout]"
        }

        // 5. Mix independent background music / voiceover tracks with the video audio bus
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
                filterChains += buildString {
                    append("[$inputIdx:a]")
                    append("atrim=start=$startSec:end=$endSec,")
                    append("asetpts=PTS-STARTPTS,")
                    append("volume=$vol,")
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

    /**
     * FFmpeg's atempo filter accepts values in [0.5, 2.0]. Chain multiple stages for 0.25x..4.0x.
     */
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

    private fun formatSec(ms: Long): String =
        String.format(Locale.US, "%.3f", ms.coerceAtLeast(0L) / 1000.0)

    private fun formatFloat(v: Float): String =
        String.format(Locale.US, "%.4f", v)
}

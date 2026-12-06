package com.lumacut.shared

import java.io.File
import java.util.Locale

/**
 * Generates real FFmpeg command-line arguments for exporting a [SharedTimelineState]
 * to a standards-compliant H.264, HEVC (H.265), or AV1 (up to 4K 60fps 10-bit) MP4 file.
 *
 * Supports:
 * - Trim, Speed, Scale/Pad, Clip Reverse, Flips (hflip / vflip), Freeze Frames
 * - Enhance 2K (hqdn3d + unsharp), Stabilize (deshake), Chroma Key (chromakey)
 * - 100+ Visual Effects & Color Grading (eq + colorbalance + filter chains)
 * - Voice Isolation (voice vs background band-shaping), One-Switch Cleanup (afftdn + loudnorm), Voice FX
 * - Timed Text Overlays, Custom Brand Watermark Badge (corners / center / tiled), and PNG Logo Overlay
 */
object FfmpegCommandBuilder {

    fun buildExportCommand(
        ffmpegExecutable: String,
        timeline: SharedTimelineState,
        config: SharedExportConfig
    ): List<String> {
        val baseClips = timeline.baseVideoClips()
        val overlayClips = timeline.overlayVideoClips()
        require(baseClips.isNotEmpty() || overlayClips.isNotEmpty()) { "Cannot export an empty timeline." }

        // If user only placed clips on V2+ with empty V1, promote the earliest overlay clip or generate black base
        val effectiveBaseClips = baseClips.ifEmpty { listOf(overlayClips.first()) }
        val effectiveOverlayClips = if (baseClips.isEmpty()) overlayClips.drop(1) else overlayClips

        val safeThreads = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)

        val args = mutableListOf(
            ffmpegExecutable,
            "-y",
            "-hide_banner",
            "-loglevel", "error",
            "-threads", safeThreads.toString(),
            "-progress", "pipe:1",
            "-nostats"
        )

        // 1. Add V1 base video / freeze-frame clip inputs
        effectiveBaseClips.forEach { clip ->
            if (clip.isFreezeFrame) {
                args += listOf("-loop", "1", "-t", formatSec(clip.durationMs), "-i", clip.filePath)
            } else {
                args += listOf("-i", clip.filePath)
            }
        }

        // 1b. Add V2+ video-on-video overlay inputs
        val overlayInputStartIndex = effectiveBaseClips.size
        effectiveOverlayClips.forEach { clip ->
            if (clip.isFreezeFrame) {
                args += listOf("-loop", "1", "-t", formatSec(clip.durationMs), "-i", clip.filePath)
            } else {
                args += listOf("-i", clip.filePath)
            }
        }

        // 2. Add audible music/voiceover inputs across A1..An honoring Track Solo
        val audibleAudioClips = timeline.audioClips.filter { it.effectiveAudible(timeline.trackFlags) }
        val audioInputStartIndex = overlayInputStartIndex + effectiveOverlayClips.size
        audibleAudioClips.forEach { audio ->
            args += listOf("-i", audio.filePath)
        }

        // 3. Optional Brand Watermark Logo PNG/JPG input
        val wm = timeline.brandWatermark
        val logoPath = wm.logoFilePath?.takeIf { wm.enabled && wm.showLogo && it.isNotBlank() && File(it).exists() }
        val logoInputIndex = if (logoPath != null) audioInputStartIndex + audibleAudioClips.size else -1
        if (logoPath != null) {
            args += listOf("-i", logoPath)
        }

        val hasAudibleBaseVideoAudio = effectiveBaseClips.any {
            !it.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        val audibleOverlayAudioClips = effectiveOverlayClips.withIndex().filter { (_, clip) ->
            !clip.effectiveMuted(timeline.muteAllImportedVideos, timeline.trackFlags)
        }
        val hasFinalAudio = hasAudibleBaseVideoAudio || audibleOverlayAudioClips.isNotEmpty() || audibleAudioClips.isNotEmpty()
        val use10Bit = config.tenBitColor && config.codec.supports10Bit
        val targetPixFmt = if (use10Bit) "yuv420p10le" else "yuv420p"

        val filterChains = mutableListOf<String>()
        val concatVideoLabels = mutableListOf<String>()
        val concatAudioLabels = mutableListOf<String>()

        // 4. Per-V1-clip filter chains
        effectiveBaseClips.forEachIndexed { idx, clip ->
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
                    if (clip.isReversed) append("reverse,")
                }
                append("fps=${config.fps},")
                if (clip.flipHorizontal) append("hflip,")
                if (clip.flipVertical) append("vflip,")
                if (clip.enhance.stabilizeEnabled) append("deshake,")
                if (clip.chromaKey.enabled) {
                    val keyHex = sanitizeHexColor(clip.chromaKey.keyColorHex)
                    val sim = formatFloat(clip.chromaKey.similarity.coerceIn(0.05f, 0.7f))
                    val bld = formatFloat(clip.chromaKey.blend.coerceIn(0.01f, 0.5f))
                    append("chromakey=$keyHex:$sim:$bld,")
                }
                append("scale=${config.width}:${config.height}:force_original_aspect_ratio=decrease,")
                append("pad=${config.width}:${config.height}:(ow-iw)/2:(oh-ih)/2:black,")
                val colorChain = buildColorFilterChain(clip.colorGrade)
                if (colorChain.isNotEmpty()) append(colorChain).append(",")
                val fxFilter = SharedCreativeCatalog.findEffectById(clip.effectId)?.ffmpegFilter.orEmpty()
                if (fxFilter.isNotBlank()) append(fxFilter).append(",")
                if (clip.enhance.enhance2KEnabled) {
                    append("hqdn3d=3:2:4:3,unsharp=5:5:0.85:5:5:0.0,")
                }
                append("setsar=1,format=$targetPixFmt")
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
                    val voiceChain = buildVoiceProcessingChain(clip.voiceIsolation)
                    filterChains += buildString {
                        append("[$idx:a]")
                        append("atrim=start=$trimStartSec:end=$trimEndSec,")
                        append("asetpts=PTS-STARTPTS,")
                        if (clip.isReversed) append("areverse,")
                        if (atempoChain.isNotEmpty()) append(atempoChain).append(",")
                        if (voiceChain.isNotEmpty()) append(voiceChain).append(",")
                        append("volume=$vol,")
                        if (fadeChain.isNotEmpty()) append(fadeChain).append(",")
                        append("aformat=sample_rates=48000:channel_layouts=stereo")
                        append(aLabel)
                    }
                }
                concatAudioLabels += aLabel
            }
        }

        // 5. Concatenate V1 video clips
        val nClips = effectiveBaseClips.size
        val hasOverlays = effectiveOverlayClips.isNotEmpty()
        val hasTextOverlays = timeline.textOverlays.isNotEmpty()
        val hasWatermarkText = wm.enabled && wm.formattedBadgeText.isNotBlank()
        val hasPostVideoOps = hasOverlays || hasTextOverlays || hasWatermarkText || logoInputIndex >= 0

        var currentVideoLabel = if (hasPostVideoOps) "[vbase]" else "[vout]"
        if (hasFinalAudio) {
            val interleaved = buildString {
                for (i in 0 until nClips) {
                    append(concatVideoLabels[i]).append(concatAudioLabels[i])
                }
            }
            filterChains += "${interleaved}concat=n=$nClips:v=1:a=1${currentVideoLabel}[vbus]"
        } else {
            filterChains += "${concatVideoLabels.joinToString("")}concat=n=$nClips:v=1:a=0${currentVideoLabel}"
        }

        // 5b. Composite V2+ video-on-video layers (PiP / B-roll / Green Screen Overlays)
        effectiveOverlayClips.forEachIndexed { oIdx, clip ->
            val inputIdx = overlayInputStartIndex + oIdx
            val ovLabel = "[ov$oIdx]"
            val trimStartSec = formatSec(clip.trimStartMs)
            val trimEndSec = formatSec(clip.trimEndMs)
            val speed = clip.safeSpeed
            val ptsFactor = formatFloat(1f / speed)
            val startSec = formatSec(clip.timelineStartMs)
            val endSec = formatSec(clip.timelineStartMs + clip.durationMs)
            val startTransform = SharedKeyframeEvaluator.evaluate(clip, 0L)
            val endTransform = SharedKeyframeEvaluator.evaluate(clip, clip.durationMs)
            val effectiveScale = if (clip.keyframes.size >= 2) {
                ((startTransform.scale + endTransform.scale) * 0.5f).coerceIn(0.15f, 2.0f)
            } else {
                startTransform.scale.coerceIn(0.15f, 2.0f)
            }
            val targetW = (((config.width * effectiveScale).toInt() / 2) * 2).coerceAtLeast(64)
            val alpha = formatFloat(startTransform.opacity.coerceIn(0.05f, 1.0f))

            filterChains += buildString {
                append("[$inputIdx:v]")
                if (clip.isFreezeFrame) {
                    append("trim=duration=${formatSec(clip.durationMs)},setpts=PTS-STARTPTS+$startSec/TB,")
                } else {
                    append("trim=start=$trimStartSec:end=$trimEndSec,")
                    append("setpts=(PTS-STARTPTS)*$ptsFactor+$startSec/TB,")
                    if (clip.isReversed) append("reverse,")
                }
                append("fps=${config.fps},")
                if (clip.flipHorizontal) append("hflip,")
                if (clip.flipVertical) append("vflip,")
                append("scale=$targetW:-2,")
                val colorChain = buildColorFilterChain(clip.colorGrade)
                if (colorChain.isNotEmpty()) append(colorChain).append(",")
                append("format=rgba,")
                if (kotlin.math.abs(startTransform.rotationDeg) > 0.5f || kotlin.math.abs(endTransform.rotationDeg) > 0.5f) {
                    val durSecExpr = formatFloat((clip.durationMs / 1000f).coerceAtLeast(0.1f))
                    val r0 = formatFloat((startTransform.rotationDeg * kotlin.math.PI / 180.0).toFloat())
                    val rDelta = formatFloat(((endTransform.rotationDeg - startTransform.rotationDeg) * kotlin.math.PI / 180.0).toFloat())
                    val angleExpr = if (clip.keyframes.size >= 2) {
                        "$r0+$rDelta*clip((t-$startSec)/$durSecExpr,0,1)"
                    } else {
                        r0
                    }
                    append("rotate='$angleExpr':c=none:ow=rotw($r0):oh=roth($r0),")
                }
                if (clip.chromaKey.enabled) {
                    val keyHex = sanitizeHexColor(clip.chromaKey.keyColorHex)
                    val sim = formatFloat(clip.chromaKey.similarity.coerceIn(0.05f, 0.7f))
                    val bld = formatFloat(clip.chromaKey.blend.coerceIn(0.01f, 0.5f))
                    append("chromakey=$keyHex:$sim:$bld,")
                }
                if (startTransform.opacity < 0.995f) {
                    append("colorchannelmixer=aa=$alpha,")
                }
                append("setsar=1")
                append(ovLabel)
            }

            val isLastPostOp = oIdx == effectiveOverlayClips.lastIndex && !hasTextOverlays && !hasWatermarkText && logoInputIndex < 0
            val nextLabel = if (isLastPostOp) "[vout]" else "[vcomp$oIdx]"
            val durSecExpr = formatFloat((clip.durationMs / 1000f).coerceAtLeast(0.1f))
            val cxExpr = if (clip.keyframes.size >= 2 && kotlin.math.abs(endTransform.offsetXNorm - startTransform.offsetXNorm) > 0.005f) {
                val x0 = formatFloat(startTransform.offsetXNorm.coerceIn(0.0f, 1.0f))
                val dx = formatFloat(endTransform.offsetXNorm - startTransform.offsetXNorm)
                "W*($x0+$dx*clip((t-$startSec)/$durSecExpr,0,1))-w/2"
            } else {
                "W*${formatFloat(startTransform.offsetXNorm.coerceIn(0.0f, 1.0f))}-w/2"
            }
            val cyExpr = if (clip.keyframes.size >= 2 && kotlin.math.abs(endTransform.offsetYNorm - startTransform.offsetYNorm) > 0.005f) {
                val y0 = formatFloat(startTransform.offsetYNorm.coerceIn(0.0f, 1.0f))
                val dy = formatFloat(endTransform.offsetYNorm - startTransform.offsetYNorm)
                "H*($y0+$dy*clip((t-$startSec)/$durSecExpr,0,1))-h/2"
            } else {
                "H*${formatFloat(startTransform.offsetYNorm.coerceIn(0.0f, 1.0f))}-h/2"
            }
            filterChains += "${currentVideoLabel}${ovLabel}overlay=x='$cxExpr':y='$cyExpr':enable='between(t,$startSec,$endSec)':eof_action=pass,format=$targetPixFmt$nextLabel"
            currentVideoLabel = nextLabel
        }

        // 6. Burn timed Text Overlays + Brand Watermark Text
        val drawTextFilters = mutableListOf<String>()
        timeline.textOverlays.forEach { overlay ->
            val escaped = escapeDrawText(overlay.text)
            val startSec = formatSec(overlay.startTimeMs)
            val endSec = formatSec(overlay.endTimeMs)
            val yExpr = when (overlay.position) {
                SharedTextPosition.TOP -> "h*0.10"
                SharedTextPosition.CENTER -> "(h-text_h)/2"
                SharedTextPosition.LOWER_THIRD -> "h*0.80"
            }
            val color = sanitizeHexColor(overlay.colorHex)
            val plateColor = sanitizeHexColor(overlay.plateColorHex)
            val scaledFont = ((overlay.fontSizeSp * config.height) / 720).coerceIn(22, 160)
            drawTextFilters += "drawtext=text='$escaped':fontsize=$scaledFont:fontcolor=$color:x=(w-text_w)/2:y=$yExpr:box=1:boxcolor=$plateColor@0.52:boxborderw=12:enable='between(t,$startSec,$endSec)'"
        }

        if (hasWatermarkText) {
            val escapedWm = escapeDrawText(wm.formattedBadgeText)
            val wmSize = ((28 * wm.scale * config.height) / 1080f).toInt().coerceIn(18, 96)
            val wmAlpha = formatFloat(wm.opacity.coerceIn(0.2f, 1.0f))
            val boxFlag = if (wm.showPillBackground) ":box=1:boxcolor=black@0.50:boxborderw=10" else ""
            if (wm.position == SharedWatermarkPosition.TILED) {
                listOf("w*0.15" to "h*0.20", "w*0.58" to "h*0.48", "w*0.22" to "h*0.76").forEach { (wx, wy) ->
                    drawTextFilters += "drawtext=text='$escapedWm':fontsize=$wmSize:fontcolor=white@$wmAlpha:x=$wx:y=$wy$boxFlag"
                }
            } else {
                val (wx, wy) = when (wm.position) {
                    SharedWatermarkPosition.TOP_LEFT -> "w*0.04" to "h*0.05"
                    SharedWatermarkPosition.TOP_RIGHT -> "w-text_w-w*0.04" to "h*0.05"
                    SharedWatermarkPosition.BOTTOM_LEFT -> "w*0.04" to "h-text_h-h*0.06"
                    SharedWatermarkPosition.BOTTOM_RIGHT -> "w-text_w-w*0.04" to "h-text_h-h*0.06"
                    SharedWatermarkPosition.CENTER, SharedWatermarkPosition.TILED -> "(w-text_w)/2" to "(h-text_h)/2"
                }
                drawTextFilters += "drawtext=text='$escapedWm':fontsize=$wmSize:fontcolor=white@$wmAlpha:x=$wx:y=$wy$boxFlag"
            }
        }

        if (drawTextFilters.isNotEmpty()) {
            val nextLabel = if (logoInputIndex >= 0) "[vtxt]" else "[vout]"
            filterChains += "${currentVideoLabel}${drawTextFilters.joinToString(",")}$nextLabel"
            currentVideoLabel = nextLabel
        }

        // 7. Composite Brand Watermark Logo PNG/JPG
        if (logoInputIndex >= 0) {
            val logoPx = ((config.height * 0.09f) * wm.scale).toInt().coerceIn(48, 280)
            val logoAlpha = formatFloat(wm.opacity.coerceIn(0.2f, 1.0f))
            filterChains += "[$logoInputIndex:v]scale=$logoPx:-1,format=rgba,colorchannelmixer=aa=$logoAlpha[wmlogo]"
            val (ox, oy) = when (wm.position) {
                SharedWatermarkPosition.TOP_LEFT -> "W*0.04" to "H*0.12"
                SharedWatermarkPosition.TOP_RIGHT -> "W-w-W*0.04" to "H*0.12"
                SharedWatermarkPosition.BOTTOM_LEFT -> "W*0.04" to "H-h-H*0.13"
                SharedWatermarkPosition.BOTTOM_RIGHT -> "W-w-W*0.04" to "H-h-H*0.13"
                SharedWatermarkPosition.CENTER, SharedWatermarkPosition.TILED -> "(W-w)/2" to "(H-h)/2-H*0.08"
            }
            filterChains += "${currentVideoLabel}[wmlogo]overlay=x=$ox:y=$oy:format=auto,format=$targetPixFmt[vout]"
        }

        // 8. Mix independent multi-track audio (A1..An) + V2+ video audio with V1 audio bus
        var finalAudioLabel = "[vbus]"
        if (hasFinalAudio && (audibleAudioClips.isNotEmpty() || audibleOverlayAudioClips.isNotEmpty())) {
            val mixInputs = mutableListOf("[vbus]")
            audibleOverlayAudioClips.forEachIndexed { j, (oIdx, clip) ->
                val inputIdx = overlayInputStartIndex + oIdx
                val label = "[ova$j]"
                val startSec = formatSec(clip.trimStartMs)
                val endSec = formatSec(clip.trimEndMs)
                val delayMs = clip.timelineStartMs.coerceAtLeast(0L)
                val vol = formatFloat(clip.volume.coerceIn(0f, 2f))
                val atempo = buildAtempoChain(clip.safeSpeed)
                val fadeChain = buildAudioFadeChain(clip.durationMs, clip.fadeInMs, clip.fadeOutMs)
                filterChains += buildString {
                    append("[$inputIdx:a]")
                    append("atrim=start=$startSec:end=$endSec,")
                    append("asetpts=PTS-STARTPTS,")
                    if (clip.isReversed) append("areverse,")
                    if (atempo.isNotEmpty()) append(atempo).append(",")
                    append("volume=$vol,")
                    if (fadeChain.isNotEmpty()) append(fadeChain).append(",")
                    append("aformat=sample_rates=48000:channel_layouts=stereo")
                    if (delayMs > 0L) append(",adelay=${delayMs}|${delayMs}")
                    append(label)
                }
                mixInputs += label
            }
            audibleAudioClips.forEachIndexed { i, audio ->
                val inputIdx = audioInputStartIndex + i
                val label = "[m$i]"
                val startSec = formatSec(audio.trimStartMs)
                val endSec = formatSec(audio.trimEndMs)
                val delayMs = audio.startTimeMs.coerceAtLeast(0L)
                val vol = formatFloat(audio.volume.coerceIn(0f, 2f))
                val fadeChain = buildAudioFadeChain(audio.durationMs, audio.fadeInMs, audio.fadeOutMs)
                val voiceChain = buildVoiceProcessingChain(audio.voiceIsolation)
                filterChains += buildString {
                    append("[$inputIdx:a]")
                    append("atrim=start=$startSec:end=$endSec,")
                    append("asetpts=PTS-STARTPTS,")
                    if (voiceChain.isNotEmpty()) append(voiceChain).append(",")
                    append("volume=$vol,")
                    if (fadeChain.isNotEmpty()) append(fadeChain).append(",")
                    append("aformat=sample_rates=48000:channel_layouts=stereo")
                    if (delayMs > 0L) append(",adelay=${delayMs}|${delayMs}")
                    append(label)
                }
                mixInputs += label
            }
            filterChains += "${mixInputs.joinToString("")}amix=inputs=${mixInputs.size}:duration=longest:dropout_transition=0:normalize=0[aout]"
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

        val vCodec = if (config.preferHardwareEncoder) config.codec.ffmpegHwEncoder else config.codec.ffmpegSwEncoder
        args += listOf("-c:v", vCodec)
        if (!config.preferHardwareEncoder) {
            when (config.codec) {
                SharedExportCodec.H264, SharedExportCodec.HEVC -> {
                    args += listOf("-preset", "veryfast", "-crf", config.crf.coerceIn(14, 32).toString())
                }
                SharedExportCodec.AV1 -> {
                    args += listOf("-preset", "8", "-crf", config.crf.coerceIn(18, 38).toString())
                }
            }
        }
        args += listOf(
            "-pix_fmt", targetPixFmt,
            "-movflags", "+faststart",
            config.outputPath
        )

        return args
    }

    fun buildVoiceProcessingChain(voice: SharedVoiceIsolationConfig): String {
        val parts = mutableListOf<String>()
        if (voice.oneSwitchCleanup) {
            parts += "highpass=f=85,afftdn=nf=-24,equalizer=f=3000:width_type=o:width=1.5:g=2.5,loudnorm=I=-16:TP=-1.5:LRA=11"
        }
        if (voice.enabled) {
            val voiceGain = ((voice.voiceLevel - 1f) * 8f).coerceIn(-12f, 10f)
            val bgCut = ((voice.backgroundLevel - 1f) * 10f).coerceIn(-18f, 6f)
            parts += "equalizer=f=1800:width_type=o:width=2.0:g=${formatFloat(voiceGain)}"
            parts += "equalizer=f=120:width_type=o:width=1.5:g=${formatFloat(bgCut)}"
            parts += "equalizer=f=9000:width_type=o:width=1.5:g=${formatFloat(bgCut)}"
        }
        if (voice.voiceEffect.ffmpegFilter.isNotBlank()) {
            parts += voice.voiceEffect.ffmpegFilter
        }
        return parts.joinToString(",")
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

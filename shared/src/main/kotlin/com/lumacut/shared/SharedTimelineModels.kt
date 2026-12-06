package com.lumacut.shared

import java.util.UUID

enum class SharedAspectRatio(
    val label: String,
    val widthRatio: Int,
    val heightRatio: Int,
    val defaultWidth: Int,
    val defaultHeight: Int
) {
    RATIO_16_9("16:9", 16, 9, 1920, 1080),
    RATIO_9_16("9:16", 9, 16, 1080, 1920),
    RATIO_1_1("1:1", 1, 1, 1080, 1080),
    RATIO_4_5("4:5", 4, 5, 1080, 1350);

    val ratio: Float get() = widthRatio.toFloat() / heightRatio.toFloat()
}

enum class SharedFilterPreset(
    val label: String,
    val defaultBrightness: Float = 0f,
    val defaultContrast: Float = 1f,
    val defaultSaturation: Float = 1f,
    val ffmpegExtraFilter: String = ""
) {
    ORIGINAL("Original", 0f, 1f, 1f, ""),
    CINEMA_TEAL("Cinema Teal", -0.02f, 1.14f, 1.12f, "colorbalance=rs=-0.06:gs=0.02:bs=0.08:rh=0.08:gh=0.02:bh=-0.05"),
    NOIR_BW("Noir B&W", -0.03f, 1.28f, 0f, ""),
    WARM_SUNSET("Warm Sunset", 0.03f, 1.08f, 1.22f, "colorbalance=rs=0.08:gs=0.02:bs=-0.07:rh=0.10:gh=0.03:bh=-0.08"),
    COOL_CYBER("Cool Cyber", 0f, 1.16f, 1.18f, "colorbalance=rs=-0.08:gs=0.02:bs=0.12:rm=-0.04:bm=0.10"),
    VIVID_POP("Vivid Pop", 0.02f, 1.15f, 1.38f, ""),
    VINTAGE_FILM("Vintage Film", 0.02f, 0.94f, 0.80f, "colorbalance=rs=0.06:gs=0.03:bs=-0.05")
}

data class SharedColorGrade(
    val preset: SharedFilterPreset = SharedFilterPreset.ORIGINAL,
    val brightness: Float = 0f,      // -0.5 .. 0.5
    val contrast: Float = 1f,        // 0.5 .. 1.8
    val saturation: Float = 1f       // 0.0 .. 2.0
) {
    val isIdentity: Boolean
        get() = preset == SharedFilterPreset.ORIGINAL &&
            kotlin.math.abs(brightness) < 0.005f &&
            kotlin.math.abs(contrast - 1f) < 0.01f &&
            kotlin.math.abs(saturation - 1f) < 0.01f
}

enum class SharedTextPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    LOWER_THIRD("Lower Third")
}

data class SharedTextOverlay(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3_000L,
    val fontSizeSp: Int = 42,
    val colorHex: String = "#FFFFFF",
    val position: SharedTextPosition = SharedTextPosition.LOWER_THIRD,
    val plateColorHex: String = "#000000",
    val strokeColorHex: String = "#000000",
    val inAnimationId: String? = null,
    val outAnimationId: String? = null,
    val loopAnimationId: String? = null,
    val keyframes: List<SharedTransformKeyframe> = emptyList()
) {
    val endTimeMs: Long get() = startTimeMs.coerceAtLeast(0L) + durationMs.coerceAtLeast(250L)
}

enum class SharedShapeKind(val label: String) {
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    STAR("Star"),
    ARROW("Arrow"),
    PILL_BADGE("Pill Badge"),
    CALLOUT("Callout")
}

data class SharedShapeOverlay(
    val id: String = UUID.randomUUID().toString(),
    val kind: SharedShapeKind = SharedShapeKind.PILL_BADGE,
    val label: String = "",
    val startTimeMs: Long = 0L,
    val durationMs: Long = 3_500L,
    val fillStartHex: String = "#FF3B30",
    val fillEndHex: String = "#FF9500",
    val strokeColorHex: String = "#FFFFFF",
    val opacity: Float = 0.92f,
    val centerXNorm: Float = 0.5f,
    val centerYNorm: Float = 0.5f,
    val scale: Float = 1.0f
) {
    val endTimeMs: Long get() = startTimeMs.coerceAtLeast(0L) + durationMs.coerceAtLeast(250L)
}

enum class SharedWatermarkPlatform(
    val label: String,
    val badgePrefix: String,
    val placeholderText: String,
    val defaultAccentHex: String
) {
    YOUTUBE("YouTube", "YT", "@MyChannel", "#FF0033"),
    INSTAGRAM("Instagram", "IG", "@my.insta", "#E1306C"),
    CHANNEL("Channel", "CH", "My Channel", "#38BDF8"),
    PAGE("Page", "PG", "My Page", "#A855F7"),
    CUSTOM("Custom", "WM", "Custom Watermark", "#C8FF00")
}

enum class SharedWatermarkPosition(val label: String) {
    TOP_LEFT("Top Left"),
    TOP_RIGHT("Top Right"),
    BOTTOM_LEFT("Bottom Left"),
    BOTTOM_RIGHT("Bottom Right"),
    CENTER("Center"),
    TILED("Tiled")
}

data class SharedBrandWatermark(
    val enabled: Boolean = false,
    val platform: SharedWatermarkPlatform = SharedWatermarkPlatform.YOUTUBE,
    val customText: String = "",
    val logoFilePath: String? = null,
    val showLogo: Boolean = true,
    val position: SharedWatermarkPosition = SharedWatermarkPosition.BOTTOM_RIGHT,
    val opacity: Float = 0.80f,
    val scale: Float = 1.0f,
    val accentHex: String = "#FF0033",
    val showPillBackground: Boolean = true
) {
    val formattedBadgeText: String
        get() {
            val clean = customText.trim()
            if (clean.isEmpty()) return ""
            return when (platform) {
                SharedWatermarkPlatform.INSTAGRAM -> if (clean.startsWith("@")) "IG  $clean" else "IG  @$clean"
                SharedWatermarkPlatform.YOUTUBE -> "YT  $clean"
                SharedWatermarkPlatform.CHANNEL -> clean
                SharedWatermarkPlatform.PAGE -> clean
                SharedWatermarkPlatform.CUSTOM -> clean
            }
        }
}

enum class SharedOutroTemplate(
    val label: String,
    val subtitle: String,
    val defaultCta: String,
    val defaultAccentHex: String
) {
    YOUTUBE_SUBSCRIBE("YouTube Subscribe", "Logo + Channel + Bell CTA + End Cards", "SUBSCRIBE & HIT THE BELL", "#FF0033"),
    INSTAGRAM_REELS("Instagram Reels", "Creator Handle + Follow CTA + Vertical Glow", "FOLLOW FOR MORE REELS", "#E1306C"),
    CINEMA_CREDITS("Cinema Credits", "Director & Editor Credit Roll + Studio Mark", "THANKS FOR WATCHING", "#F59E0B"),
    CREATOR_MINIMAL("Creator Minimal", "Clean Studio Logo + Social Handles", "LIKE • COMMENT • SHARE", "#C8FF00"),
    NEON_GAMING("Neon Gaming", "High-Energy RGB Frame + Subscribe Callout", "DROP A SUB & GG!", "#38BDF8")
}

data class SharedBrandOutroConfig(
    val template: SharedOutroTemplate = SharedOutroTemplate.YOUTUBE_SUBSCRIBE,
    val channelName: String = "My Studio",
    val editorName: String = "Edited by Creator",
    val instagramHandle: String = "@mystudio.reels",
    val youtubeHandle: String = "@MyStudio",
    val ctaText: String = "SUBSCRIBE & WATCH NEXT",
    val logoFilePath: String? = null,
    val accentHex: String = "#FF0033",
    val durationMs: Long = 4_000L
)

enum class SharedExportCodec(
    val label: String,
    val ffmpegSwEncoder: String,
    val ffmpegHwEncoder: String,
    val supports10Bit: Boolean
) {
    H264("H.264 / AVC", "libx264", "h264_nvenc", false),
    HEVC("H.265 / HEVC", "libx265", "hevc_nvenc", true),
    AV1("AV1 (10-bit)", "libsvtav1", "av1_nvenc", true)
}

data class SharedChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorHex: String = "#00FF00",
    val similarity: Float = 0.24f,
    val blend: Float = 0.08f,
    val autoPersonCutout: Boolean = false
)

enum class SharedMaskKind(val label: String) {
    RECTANGLE("Rectangle"),
    ELLIPSE("Circle/Oval"),
    LINEAR_SPLIT("Split"),
    HEART("Heart"),
    STAR("Star")
}

data class SharedMaskLayer(
    val id: String = UUID.randomUUID().toString(),
    val kind: SharedMaskKind = SharedMaskKind.ELLIPSE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val widthNorm: Float = 0.6f,
    val heightNorm: Float = 0.6f,
    val feather: Float = 0.10f,
    val inverted: Boolean = false
)

data class SharedVideoEnhanceConfig(
    val enhance2KEnabled: Boolean = false,
    val denoiseStrength: Float = 0.35f,
    val sharpenStrength: Float = 0.45f,
    val stabilizeEnabled: Boolean = false
)

enum class SharedVoiceEffectPreset(
    val label: String,
    val ffmpegFilter: String
) {
    NONE("Natural", ""),
    CHIPMUNK("Chipmunk", "asetrate=48000*1.45,aresample=48000,atempo=0.69"),
    ROBOT("Robot", "afftfilt=real='hypot(re,im)*sin(0)':imag='hypot(re,im)*cos(0)':win_size=512:overlap=0.75"),
    TELEPHONE("Telephone", "highpass=f=300,lowpass=f=3200,acompressor"),
    DEEP_BASS("Deep Bass", "asetrate=48000*0.76,aresample=48000,atempo=1.31"),
    ECHO_HALL("Echo Hall", "aecho=0.8:0.88:60:0.4"),
    RADIO("Vintage Radio", "highpass=f=450,lowpass=f=2600,acrusher=bits=8:mode=log:aa=1"),
    STUDIO("Studio Warm", "equalizer=f=120:width_type=o:width=1.5:g=3,equalizer=f=3200:width_type=o:width=1.5:g=2.5,acompressor")
}

data class SharedVoiceIsolationConfig(
    val enabled: Boolean = false,
    val voiceLevel: Float = 1.25f,
    val backgroundLevel: Float = 0.25f,
    val oneSwitchCleanup: Boolean = false,
    val voiceEffect: SharedVoiceEffectPreset = SharedVoiceEffectPreset.NONE
)

enum class SharedSpeedCurvePreset(
    val label: String,
    val effectiveMultiplier: Float,
    val controlPoints: List<Float>
) {
    CONSTANT("Constant", 1.0f, listOf(1f, 1f, 1f, 1f, 1f)),
    MONTAGE("Montage", 1.35f, listOf(2.4f, 0.7f, 0.7f, 1.8f, 2.2f)),
    HERO_TIME("Hero Time", 0.85f, listOf(2.0f, 1.4f, 0.4f, 1.5f, 2.2f)),
    BULLET("Bullet", 1.15f, listOf(2.5f, 2.2f, 0.5f, 0.5f, 1.6f)),
    JUMP_CUT("Jump Cut", 1.50f, listOf(1.0f, 2.6f, 0.6f, 2.6f, 1.0f)),
    FLASH_IN("Flash In", 1.25f, listOf(2.8f, 1.8f, 1.1f, 1.0f, 1.0f)),
    FLASH_OUT("Flash Out", 1.25f, listOf(1.0f, 1.0f, 1.1f, 1.8f, 2.8f))
}

data class SharedChapterMarker(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val timeMs: Long,
    val colorHex: String = "#F59E0B"
)

enum class SharedTrackKind {
    VIDEO,
    AUDIO,
    TEXT
}

data class SharedTrackFlags(
    val videoTrackLocked: Boolean = false,
    val audioTrackLocked: Boolean = false,
    val textTrackLocked: Boolean = false,
    val videoTrackSolo: Boolean = false,
    val audioTrackSolo: Boolean = false
) {
    val anySoloActive: Boolean get() = videoTrackSolo || audioTrackSolo
}

enum class SharedMediaKind(val label: String) {
    VIDEO("Video"),
    IMAGE("Image"),
    AUDIO("Audio")
}

data class SharedMediaAsset(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val displayName: String,
    val kind: SharedMediaKind = SharedMediaKind.VIDEO,
    val durationMs: Long = 5_000L,
    val width: Int = 1920,
    val height: Int = 1080,
    val hasAudioStream: Boolean = true,
    val importedAtMs: Long = System.currentTimeMillis(),
    val proxyFilePath: String? = null
) {
    val isHighRes4K: Boolean get() = kind == SharedMediaKind.VIDEO && (width >= 2560 || height >= 1440)
}

data class SharedVideoClip(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val displayName: String,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val speed: Float = 1f,
    val hasAudioStream: Boolean = true,
    val width: Int = 1920,
    val height: Int = 1080,
    val isReversed: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val colorGrade: SharedColorGrade = SharedColorGrade(),
    val effectId: String? = null,
    val transitionInId: String? = null,
    val transitionDurationMs: Long = 500L,
    val inAnimationId: String? = null,
    val outAnimationId: String? = null,
    val loopAnimationId: String? = null,
    val speedCurve: SharedSpeedCurvePreset = SharedSpeedCurvePreset.CONSTANT,
    val chromaKey: SharedChromaKeyConfig = SharedChromaKeyConfig(),
    val masks: List<SharedMaskLayer> = emptyList(),
    val enhance: SharedVideoEnhanceConfig = SharedVideoEnhanceConfig(),
    val voiceIsolation: SharedVoiceIsolationConfig = SharedVoiceIsolationConfig(),
    val proxyFilePath: String? = null,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val rotationDeg: Float = 0f,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val trackIndex: Int = 0,
    val timelineStartMs: Long = 0L,
    val offsetXNorm: Float = 0.5f,
    val offsetYNorm: Float = 0.5f,
    val keyframes: List<SharedTransformKeyframe> = emptyList()
) {
    val isOverlayLayer: Boolean get() = trackIndex > 0
    val isHighRes4K: Boolean get() = !isFreezeFrame && (width >= 2560 || height >= 1440)

    val safeSpeed: Float get() = speed.coerceIn(0.25f, 4f)

    val trimmedSourceDurationMs: Long
        get() = (trimEndMs.coerceAtMost(sourceDurationMs) - trimStartMs.coerceAtLeast(0L))
            .coerceAtLeast(100L)

    val durationMs: Long
        get() = if (isFreezeFrame) {
            trimmedSourceDurationMs
        } else {
            (trimmedSourceDurationMs / safeSpeed).toLong().coerceAtLeast(100L)
        }

    fun effectiveMuted(
        globalMuteAll: Boolean,
        trackFlags: SharedTrackFlags = SharedTrackFlags()
    ): Boolean {
        val silencedBySolo = trackFlags.anySoloActive && !trackFlags.videoTrackSolo
        return globalMuteAll || isMuted || isFreezeFrame || !hasAudioStream || volume <= 0.001f || silencedBySolo
    }
}

data class SharedAudioClip(
    val id: String = UUID.randomUUID().toString(),
    val filePath: String,
    val displayName: String,
    val startTimeMs: Long = 0L,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val voiceIsolation: SharedVoiceIsolationConfig = SharedVoiceIsolationConfig(),
    val trackIndex: Int = 0
) {
    val durationMs: Long
        get() = (trimEndMs.coerceAtMost(sourceDurationMs) - trimStartMs.coerceAtLeast(0L))
            .coerceAtLeast(100L)

    val endTimeMs: Long
        get() = startTimeMs.coerceAtLeast(0L) + durationMs

    val isAudible: Boolean
        get() = !isMuted && volume > 0.001f

    fun effectiveAudible(trackFlags: SharedTrackFlags = SharedTrackFlags()): Boolean {
        val silencedBySolo = trackFlags.anySoloActive && !trackFlags.audioTrackSolo
        return isAudible && !silencedBySolo
    }
}

data class SharedClipRange(
    val clip: SharedVideoClip,
    val startMs: Long,
    val endMs: Long
)

data class SharedTimelineSequence(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Timeline 1",
    val videoClips: List<SharedVideoClip> = emptyList(),
    val audioClips: List<SharedAudioClip> = emptyList(),
    val textOverlays: List<SharedTextOverlay> = emptyList(),
    val shapeOverlays: List<SharedShapeOverlay> = emptyList(),
    val chapterMarkers: List<SharedChapterMarker> = emptyList()
)

data class SharedTimelineState(
    val projectTitle: String = "Untitled LumaCut Project",
    val aspectRatio: SharedAspectRatio = SharedAspectRatio.RATIO_16_9,
    val mediaBin: List<SharedMediaAsset> = emptyList(),
    val videoClips: List<SharedVideoClip> = emptyList(),
    val audioClips: List<SharedAudioClip> = emptyList(),
    val textOverlays: List<SharedTextOverlay> = emptyList(),
    val shapeOverlays: List<SharedShapeOverlay> = emptyList(),
    val chapterMarkers: List<SharedChapterMarker> = emptyList(),
    val trackFlags: SharedTrackFlags = SharedTrackFlags(),
    val videoTrackCount: Int = 2,
    val audioTrackCount: Int = 2,
    val magneticSnapEnabled: Boolean = true,
    val muteAllImportedVideos: Boolean = false,
    val brandWatermark: SharedBrandWatermark = SharedBrandWatermark(),
    val brandOutro: SharedBrandOutroConfig = SharedBrandOutroConfig(),
    val sequences: List<SharedTimelineSequence> = emptyList(),
    val activeSequenceId: String = "seq_main_1",
    val localOnlyMode: Boolean = true,
    val useProxiesForPreview: Boolean = true
) {
    val effectiveVideoTrackCount: Int
        get() = maxOf(
            videoTrackCount.coerceIn(1, 6),
            (videoClips.maxOfOrNull { it.trackIndex } ?: 0) + 1
        ).coerceAtMost(6)

    val effectiveAudioTrackCount: Int
        get() = maxOf(
            audioTrackCount.coerceIn(1, 6),
            (audioClips.maxOfOrNull { it.trackIndex } ?: 0) + 1
        ).coerceAtMost(6)

    fun baseVideoClips(): List<SharedVideoClip> =
        videoClips.filter { it.trackIndex <= 0 }

    fun overlayVideoClips(): List<SharedVideoClip> =
        videoClips.filter { it.trackIndex > 0 }.sortedWith(compareBy({ it.trackIndex }, { it.timelineStartMs }))

    fun clipsOnVideoTrack(trackIndex: Int): List<SharedClipRange> {
        return if (trackIndex <= 0) {
            baseVideoClipRanges()
        } else {
            videoClips
                .filter { it.trackIndex == trackIndex }
                .sortedBy { it.timelineStartMs }
                .map { clip ->
                    val start = clip.timelineStartMs.coerceAtLeast(0L)
                    SharedClipRange(clip, start, start + clip.durationMs)
                }
        }
    }

    fun clipsOnAudioTrack(trackIndex: Int): List<SharedAudioClip> =
        audioClips.filter { it.trackIndex.coerceAtLeast(0) == trackIndex }.sortedBy { it.startTimeMs }

    fun baseVideoClipRanges(): List<SharedClipRange> {
        var cursor = 0L
        return baseVideoClips().map { clip ->
            val start = cursor
            val end = start + clip.durationMs
            cursor = end
            SharedClipRange(clip, start, end)
        }
    }

    fun overlayVideoClipRanges(): List<SharedClipRange> =
        overlayVideoClips().map { clip ->
            val start = clip.timelineStartMs.coerceAtLeast(0L)
            SharedClipRange(clip, start, start + clip.durationMs)
        }

    fun allVideoClipRanges(): List<SharedClipRange> =
        baseVideoClipRanges() + overlayVideoClipRanges()

    /**
     * Contiguous primary V1 video clip ranges (preserved for backward compatibility).
     */
    fun videoClipRanges(): List<SharedClipRange> = baseVideoClipRanges()

    fun videoClipAt(timelineMs: Long): SharedClipRange? {
        val ranges = baseVideoClipRanges()
        if (ranges.isEmpty()) return null
        val clamped = timelineMs.coerceIn(0L, totalDurationMs)
        return ranges.firstOrNull { clamped in it.startMs until it.endMs } ?: ranges.last()
    }

    /**
     * Returns all active V2+ video-on-video overlay clips at [timelineMs], ordered bottom-to-top.
     */
    fun overlayVideoClipsAt(timelineMs: Long): List<SharedClipRange> =
        overlayVideoClipRanges().filter { timelineMs in it.startMs until it.endMs }

    fun activeTextOverlaysAt(timelineMs: Long): List<SharedTextOverlay> =
        textOverlays.filter { timelineMs in it.startTimeMs..it.endTimeMs }

    fun activeShapeOverlaysAt(timelineMs: Long): List<SharedShapeOverlay> =
        shapeOverlays.filter { timelineMs in it.startTimeMs..it.endTimeMs }

    fun allSnapBoundariesMs(): List<Long> = buildList {
        allVideoClipRanges().forEach {
            add(it.startMs)
            add(it.endMs)
        }
        audioClips.forEach {
            add(it.startTimeMs)
            add(it.endTimeMs)
        }
        textOverlays.forEach {
            add(it.startTimeMs)
            add(it.endTimeMs)
        }
        shapeOverlays.forEach {
            add(it.startTimeMs)
            add(it.endTimeMs)
        }
    }.distinct().sorted()

    fun exportYouTubeChaptersText(): String {
        val sorted = chapterMarkers.sortedBy { it.timeMs }
        if (sorted.isEmpty()) return ""
        return sorted.joinToString("\n") { marker ->
            val totalSec = marker.timeMs.coerceAtLeast(0L) / 1000L
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            "%02d:%02d %s".format(mins, secs, marker.title.ifBlank { "Chapter" })
        }
    }

    val videoDurationMs: Long
        get() = maxOf(
            baseVideoClips().sumOf { it.durationMs },
            overlayVideoClipRanges().maxOfOrNull { it.endMs } ?: 0L
        )

    val totalDurationMs: Long
        get() = maxOf(
            videoDurationMs,
            audioClips.maxOfOrNull { it.endTimeMs } ?: 0L,
            textOverlays.maxOfOrNull { it.endTimeMs } ?: 0L,
            shapeOverlays.maxOfOrNull { it.endTimeMs } ?: 0L
        )
}

data class SharedExportConfig(
    val outputPath: String,
    val width: Int = 1920,
    val height: Int = 1080,
    val fps: Int = 30,
    val crf: Int = 20,
    val audioBitrateKbps: Int = 192,
    val codec: SharedExportCodec = SharedExportCodec.H264,
    val tenBitColor: Boolean = false,
    val preferHardwareEncoder: Boolean = false
)

fun formatSharedTimecode(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val tenths = (safe % 1000L) / 100L
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}

fun formatFrameAccurateTimecode(ms: Long, fps: Int = 30): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    val frame = (((safe % 1000L) * fps.coerceIn(12, 120)) / 1000L).toInt()
    return "%02d:%02d:%02d".format(minutes, seconds, frame)
}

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
    val position: SharedTextPosition = SharedTextPosition.LOWER_THIRD
) {
    val endTimeMs: Long get() = startTimeMs.coerceAtLeast(0L) + durationMs.coerceAtLeast(250L)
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
    val colorGrade: SharedColorGrade = SharedColorGrade()
) {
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
    val fadeOutMs: Long = 0L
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

data class SharedTimelineState(
    val projectTitle: String = "Untitled LumaCut Project",
    val aspectRatio: SharedAspectRatio = SharedAspectRatio.RATIO_16_9,
    val videoClips: List<SharedVideoClip> = emptyList(),
    val audioClips: List<SharedAudioClip> = emptyList(),
    val textOverlays: List<SharedTextOverlay> = emptyList(),
    val chapterMarkers: List<SharedChapterMarker> = emptyList(),
    val trackFlags: SharedTrackFlags = SharedTrackFlags(),
    val magneticSnapEnabled: Boolean = true,
    val muteAllImportedVideos: Boolean = false
) {
    fun videoClipRanges(): List<SharedClipRange> {
        var cursor = 0L
        return videoClips.map { clip ->
            val start = cursor
            val end = start + clip.durationMs
            cursor = end
            SharedClipRange(clip, start, end)
        }
    }

    fun videoClipAt(timelineMs: Long): SharedClipRange? {
        val ranges = videoClipRanges()
        if (ranges.isEmpty()) return null
        val clamped = timelineMs.coerceIn(0L, totalDurationMs)
        return ranges.firstOrNull { clamped in it.startMs until it.endMs } ?: ranges.last()
    }

    fun activeTextOverlaysAt(timelineMs: Long): List<SharedTextOverlay> =
        textOverlays.filter { timelineMs in it.startTimeMs..it.endTimeMs }

    fun allSnapBoundariesMs(): List<Long> = buildList {
        videoClipRanges().forEach {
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
        get() = videoClips.sumOf { it.durationMs }

    val totalDurationMs: Long
        get() = maxOf(
            videoDurationMs,
            audioClips.maxOfOrNull { it.endTimeMs } ?: 0L,
            textOverlays.maxOfOrNull { it.endTimeMs } ?: 0L
        )
}

data class SharedExportConfig(
    val outputPath: String,
    val width: Int = 1920,
    val height: Int = 1080,
    val fps: Int = 30,
    val crf: Int = 20,
    val audioBitrateKbps: Int = 192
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

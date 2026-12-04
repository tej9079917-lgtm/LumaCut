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
    val height: Int = 1080
) {
    val safeSpeed: Float get() = speed.coerceIn(0.25f, 4f)

    val trimmedSourceDurationMs: Long
        get() = (trimEndMs.coerceAtMost(sourceDurationMs) - trimStartMs.coerceAtLeast(0L))
            .coerceAtLeast(100L)

    val durationMs: Long
        get() = (trimmedSourceDurationMs / safeSpeed).toLong().coerceAtLeast(100L)

    fun effectiveMuted(globalMuteAll: Boolean): Boolean =
        globalMuteAll || isMuted || !hasAudioStream || volume <= 0.001f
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
    val isMuted: Boolean = false
) {
    val durationMs: Long
        get() = (trimEndMs.coerceAtMost(sourceDurationMs) - trimStartMs.coerceAtLeast(0L))
            .coerceAtLeast(100L)

    val endTimeMs: Long
        get() = startTimeMs.coerceAtLeast(0L) + durationMs

    val isAudible: Boolean
        get() = !isMuted && volume > 0.001f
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

    val videoDurationMs: Long
        get() = videoClips.sumOf { it.durationMs }

    val totalDurationMs: Long
        get() = maxOf(
            videoDurationMs,
            audioClips.maxOfOrNull { it.endTimeMs } ?: 0L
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

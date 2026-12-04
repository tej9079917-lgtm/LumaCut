package com.example.media

import com.example.model.AspectRatio
import com.example.model.AudioClip
import com.example.model.AudioSettings
import com.example.model.ColorAdjustments
import com.example.model.FilterPreset
import com.example.model.MainClip
import com.example.model.MainMediaType
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.TimelineChapterMarker
import com.example.model.TimelineDocument
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedAudioClip
import com.lumacut.shared.SharedChapterMarker
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedFilterPreset
import com.lumacut.shared.SharedProjectJsonCodec
import com.lumacut.shared.SharedTextOverlay
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.SharedTimelineState
import com.lumacut.shared.SharedTrackFlags
import com.lumacut.shared.SharedVideoClip

/**
 * Bidirectional bridge between Android's rich [TimelineDocument] and the cross-platform
 * [SharedTimelineState] encoded by [SharedProjectJsonCodec] (`.lumacut.json`), allowing
 * creators to save and exchange projects seamlessly between Android and Windows Desktop.
 */
object SharedProjectBridge {

    fun exportToJson(
        projectTitle: String,
        aspectRatio: AspectRatio,
        timeline: TimelineDocument
    ): String {
        val shared = SharedTimelineState(
            projectTitle = projectTitle,
            aspectRatio = when (aspectRatio) {
                AspectRatio.LANDSCAPE_16_9 -> SharedAspectRatio.RATIO_16_9
                AspectRatio.PORTRAIT_9_16 -> SharedAspectRatio.RATIO_9_16
                AspectRatio.SQUARE_1_1 -> SharedAspectRatio.RATIO_1_1
            },
            videoClips = timeline.mainClips.map { clip ->
                SharedVideoClip(
                    id = clip.id,
                    filePath = clip.uri,
                    displayName = clip.displayName,
                    sourceDurationMs = clip.sourceDurationMs,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    volume = clip.audio.volume,
                    isMuted = clip.audio.isMuted,
                    speed = clip.playbackSpeed,
                    hasAudioStream = clip.mediaType == MainMediaType.VIDEO,
                    isReversed = clip.isReversed,
                    isFreezeFrame = clip.mediaType == MainMediaType.IMAGE,
                    fadeInMs = clip.audio.fadeInMs,
                    fadeOutMs = clip.audio.fadeOutMs,
                    colorGrade = SharedColorGrade(
                        preset = mapToSharedPreset(clip.filterPreset),
                        brightness = clip.colorAdjustments.brightness,
                        contrast = clip.colorAdjustments.contrast,
                        saturation = clip.colorAdjustments.saturation
                    )
                )
            },
            audioClips = timeline.audioClips.map { clip ->
                SharedAudioClip(
                    id = clip.id,
                    filePath = clip.uri,
                    displayName = clip.displayName,
                    startTimeMs = clip.startTimeMs,
                    sourceDurationMs = clip.sourceDurationMs,
                    trimStartMs = clip.trimStartMs,
                    trimEndMs = clip.trimEndMs,
                    volume = clip.audio.volume,
                    isMuted = clip.audio.isMuted,
                    fadeInMs = clip.audio.fadeInMs,
                    fadeOutMs = clip.audio.fadeOutMs
                )
            },
            textOverlays = timeline.overlays
                .filter { it.type == OverlayType.TEXT }
                .map { layer ->
                    SharedTextOverlay(
                        id = layer.id,
                        text = layer.text,
                        startTimeMs = layer.startTimeMs,
                        durationMs = layer.durationMs,
                        fontSizeSp = layer.fontSizeSp.toInt().coerceIn(14, 96),
                        colorHex = "#%06X".format(layer.textColorArgb and 0xFFFFFFL),
                        position = when {
                            layer.offsetY < -0.15f -> SharedTextPosition.TOP
                            layer.offsetY > 0.15f -> SharedTextPosition.LOWER_THIRD
                            else -> SharedTextPosition.CENTER
                        }
                    )
                },
            chapterMarkers = timeline.chapterMarkers.map { m ->
                SharedChapterMarker(
                    id = m.id,
                    title = m.title,
                    timeMs = m.timeMs,
                    colorHex = "#%06X".format(m.colorArgb and 0xFFFFFFL)
                )
            },
            trackFlags = SharedTrackFlags(
                videoTrackLocked = timeline.videoTrackLocked,
                audioTrackLocked = timeline.audioTrackLocked,
                videoTrackSolo = timeline.videoTrackSolo,
                audioTrackSolo = timeline.audioTrackSolo
            ),
            magneticSnapEnabled = timeline.magneticSnapEnabled,
            muteAllImportedVideos = timeline.muteAllImportedVideos
        )
        return SharedProjectJsonCodec.encode(shared)
    }

    data class ImportedSharedProject(
        val projectTitle: String,
        val aspectRatio: AspectRatio,
        val timeline: TimelineDocument
    )

    fun importFromJson(rawJson: String): Result<ImportedSharedProject> {
        return SharedProjectJsonCodec.decode(rawJson).map { shared ->
            val aspectRatio = when (shared.aspectRatio) {
                SharedAspectRatio.RATIO_16_9 -> AspectRatio.LANDSCAPE_16_9
                SharedAspectRatio.RATIO_1_1 -> AspectRatio.SQUARE_1_1
                SharedAspectRatio.RATIO_9_16,
                SharedAspectRatio.RATIO_4_5 -> AspectRatio.PORTRAIT_9_16
            }
            val mainClips = shared.videoClips.map { clip ->
                MainClip(
                    id = clip.id,
                    uri = clip.filePath,
                    displayName = clip.displayName,
                    mediaType = if (clip.isFreezeFrame) MainMediaType.IMAGE else MainMediaType.VIDEO,
                    sourceDurationMs = clip.sourceDurationMs.coerceAtLeast(300L),
                    trimStartMs = clip.trimStartMs.coerceAtLeast(0L),
                    trimEndMs = clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L),
                    audio = AudioSettings(
                        volume = clip.volume.coerceIn(0f, 2f),
                        isMuted = clip.isMuted || shared.muteAllImportedVideos,
                        fadeInMs = clip.fadeInMs.coerceIn(0L, 5000L),
                        fadeOutMs = clip.fadeOutMs.coerceIn(0L, 5000L)
                    ),
                    filterPreset = mapFromSharedPreset(clip.colorGrade.preset),
                    colorAdjustments = ColorAdjustments(
                        brightness = clip.colorGrade.brightness.coerceIn(-0.5f, 0.5f),
                        contrast = clip.colorGrade.contrast.coerceIn(0.5f, 1.8f),
                        saturation = clip.colorGrade.saturation.coerceIn(0f, 2f)
                    ),
                    playbackSpeed = clip.speed.coerceIn(0.25f, 4f),
                    isReversed = clip.isReversed
                )
            }
            val audioClips = shared.audioClips.map { clip ->
                AudioClip(
                    id = clip.id,
                    displayName = clip.displayName,
                    uri = clip.filePath,
                    startTimeMs = clip.startTimeMs.coerceAtLeast(0L),
                    sourceDurationMs = clip.sourceDurationMs.coerceAtLeast(300L),
                    trimStartMs = clip.trimStartMs.coerceAtLeast(0L),
                    trimEndMs = clip.trimEndMs.coerceAtLeast(clip.trimStartMs + 250L),
                    audio = AudioSettings(
                        volume = clip.volume.coerceIn(0f, 2f),
                        isMuted = clip.isMuted,
                        fadeInMs = clip.fadeInMs.coerceIn(0L, 5000L),
                        fadeOutMs = clip.fadeOutMs.coerceIn(0L, 5000L)
                    )
                )
            }
            val textOverlays = shared.textOverlays.mapIndexed { idx, t ->
                OverlayLayer(
                    id = t.id,
                    type = OverlayType.TEXT,
                    zIndex = idx + 1,
                    startTimeMs = t.startTimeMs.coerceAtLeast(0L),
                    durationMs = t.durationMs.coerceAtLeast(300L),
                    offsetY = when (t.position) {
                        SharedTextPosition.TOP -> -0.30f
                        SharedTextPosition.CENTER -> 0f
                        SharedTextPosition.LOWER_THIRD -> 0.30f
                    },
                    text = t.text,
                    fontSizeSp = t.fontSizeSp.toFloat().coerceIn(14f, 96f),
                    textColorArgb = parseColorHexToArgb(t.colorHex, 0xFFFFFFFF)
                )
            }
            val markers = shared.chapterMarkers.map { m ->
                TimelineChapterMarker(
                    id = m.id,
                    timeMs = m.timeMs.coerceAtLeast(0L),
                    title = m.title,
                    colorArgb = parseColorHexToArgb(m.colorHex, 0xFFF59E0B)
                )
            }
            ImportedSharedProject(
                projectTitle = shared.projectTitle,
                aspectRatio = aspectRatio,
                timeline = TimelineDocument(
                    mainClips = mainClips,
                    overlays = textOverlays,
                    audioClips = audioClips,
                    chapterMarkers = markers,
                    muteAllImportedVideos = shared.muteAllImportedVideos,
                    videoTrackLocked = shared.trackFlags.videoTrackLocked,
                    audioTrackLocked = shared.trackFlags.audioTrackLocked,
                    videoTrackSolo = shared.trackFlags.videoTrackSolo,
                    audioTrackSolo = shared.trackFlags.audioTrackSolo,
                    magneticSnapEnabled = shared.magneticSnapEnabled
                )
            )
        }
    }

    private fun mapToSharedPreset(preset: FilterPreset): SharedFilterPreset = when (preset) {
        FilterPreset.ORIGINAL -> SharedFilterPreset.ORIGINAL
        FilterPreset.TEAL_ORANGE, FilterPreset.ELECTRIC_TEAL -> SharedFilterPreset.CINEMA_TEAL
        FilterPreset.NOIR, FilterPreset.SEPIA_NOIR, FilterPreset.BLEACH_BYPASS -> SharedFilterPreset.NOIR_BW
        FilterPreset.GOLDEN_HOUR, FilterPreset.BOLLYWOOD_GOLD, FilterPreset.DESERT_CINEMA -> SharedFilterPreset.WARM_SUNSET
        FilterPreset.MIDNIGHT_COOL, FilterPreset.CYBERPUNK_NEON, FilterPreset.TOKYO_NIGHT -> SharedFilterPreset.COOL_CYBER
        FilterPreset.CRISP_VIVID, FilterPreset.FUJI_VELVIA -> SharedFilterPreset.VIVID_POP
        else -> SharedFilterPreset.VINTAGE_FILM
    }

    private fun mapFromSharedPreset(preset: SharedFilterPreset): FilterPreset = when (preset) {
        SharedFilterPreset.ORIGINAL -> FilterPreset.ORIGINAL
        SharedFilterPreset.CINEMA_TEAL -> FilterPreset.TEAL_ORANGE
        SharedFilterPreset.NOIR_BW -> FilterPreset.NOIR
        SharedFilterPreset.WARM_SUNSET -> FilterPreset.GOLDEN_HOUR
        SharedFilterPreset.COOL_CYBER -> FilterPreset.MIDNIGHT_COOL
        SharedFilterPreset.VIVID_POP -> FilterPreset.CRISP_VIVID
        SharedFilterPreset.VINTAGE_FILM -> FilterPreset.VINTAGE_WARM
    }

    private fun parseColorHexToArgb(hex: String, fallback: Long): Long {
        val clean = hex.removePrefix("#").trim()
        val parsed = clean.toLongOrNull(16) ?: return fallback
        return when (clean.length) {
            6 -> 0xFF000000L or parsed
            8 -> parsed
            else -> fallback
        }
    }
}

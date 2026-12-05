package com.lumacut.shared

import java.util.UUID

/**
 * Reusable export preset configuration shared between Android and Windows Desktop.
 * Supports built-in social/pro presets (e.g. Instagram Reel 1080x1920, YouTube Landscape 3840x2160)
 * as well as user-created custom presets persisted locally.
 */
data class SharedExportPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val width: Int,
    val height: Int,
    val aspectRatio: SharedAspectRatio,
    val fps: Int = 30,
    val codec: SharedExportCodec = SharedExportCodec.H264,
    val tenBitColor: Boolean = false,
    val bitrateMbps: Int = 16,
    val crf: Int = 20,
    val isBuiltIn: Boolean = false
) {
    val dimensionsLabel: String get() = "${width}×${height}"
    val summaryLabel: String get() = "${width}×${height} · ${fps}fps · ${codec.name}"
}

object SharedExportPresets {

    val builtIn: List<SharedExportPreset> = listOf(
        SharedExportPreset(
            id = "preset_instagram_reel",
            name = "Instagram Reel",
            width = 1080,
            height = 1920,
            aspectRatio = SharedAspectRatio.RATIO_9_16,
            fps = 30,
            codec = SharedExportCodec.H264,
            tenBitColor = false,
            bitrateMbps = 14,
            crf = 19,
            isBuiltIn = true
        ),
        SharedExportPreset(
            id = "preset_youtube_4k",
            name = "YouTube Landscape 4K",
            width = 3840,
            height = 2160,
            aspectRatio = SharedAspectRatio.RATIO_16_9,
            fps = 60,
            codec = SharedExportCodec.HEVC,
            tenBitColor = false,
            bitrateMbps = 45,
            crf = 18,
            isBuiltIn = true
        ),
        SharedExportPreset(
            id = "preset_youtube_1080p",
            name = "YouTube Full HD",
            width = 1920,
            height = 1080,
            aspectRatio = SharedAspectRatio.RATIO_16_9,
            fps = 30,
            codec = SharedExportCodec.H264,
            tenBitColor = false,
            bitrateMbps = 16,
            crf = 20,
            isBuiltIn = true
        ),
        SharedExportPreset(
            id = "preset_tiktok_shorts_60",
            name = "TikTok / Shorts 60fps",
            width = 1080,
            height = 1920,
            aspectRatio = SharedAspectRatio.RATIO_9_16,
            fps = 60,
            codec = SharedExportCodec.H264,
            tenBitColor = false,
            bitrateMbps = 18,
            crf = 19,
            isBuiltIn = true
        ),
        SharedExportPreset(
            id = "preset_instagram_square",
            name = "Instagram Square",
            width = 1080,
            height = 1080,
            aspectRatio = SharedAspectRatio.RATIO_1_1,
            fps = 30,
            codec = SharedExportCodec.H264,
            tenBitColor = false,
            bitrateMbps = 12,
            crf = 20,
            isBuiltIn = true
        ),
        SharedExportPreset(
            id = "preset_cinema_24",
            name = "Cinema 24fps HDR",
            width = 1920,
            height = 1080,
            aspectRatio = SharedAspectRatio.RATIO_16_9,
            fps = 24,
            codec = SharedExportCodec.HEVC,
            tenBitColor = true,
            bitrateMbps = 24,
            crf = 17,
            isBuiltIn = true
        )
    )

    /**
     * Serializes a list of custom presets to a compact line-delimited TSV format
     * (zero external JSON dependencies, safe on both Android JVM and Windows Desktop).
     */
    fun encodeCustomPresets(presets: List<SharedExportPreset>): String {
        return presets
            .filterNot { it.isBuiltIn }
            .joinToString("\n") { p ->
                listOf(
                    sanitizeField(p.id),
                    sanitizeField(p.name),
                    p.width.toString(),
                    p.height.toString(),
                    p.aspectRatio.name,
                    p.fps.toString(),
                    p.codec.name,
                    p.tenBitColor.toString(),
                    p.bitrateMbps.toString(),
                    p.crf.toString()
                ).joinToString("\t")
            }
    }

    fun decodeCustomPresets(raw: String): List<SharedExportPreset> {
        if (raw.isBlank()) return emptyList()
        return raw.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split('\t')
                if (parts.size < 10) return@mapNotNull null
                val ar = SharedAspectRatio.entries.firstOrNull { it.name == parts[4] } ?: SharedAspectRatio.RATIO_16_9
                val codec = SharedExportCodec.entries.firstOrNull { it.name == parts[6] } ?: SharedExportCodec.H264
                SharedExportPreset(
                    id = parts[0].ifBlank { UUID.randomUUID().toString() },
                    name = parts[1].ifBlank { "Custom Preset" },
                    width = (parts[2].toIntOrNull() ?: 1920).coerceIn(360, 3840),
                    height = (parts[3].toIntOrNull() ?: 1080).coerceIn(360, 2160),
                    aspectRatio = ar,
                    fps = (parts[5].toIntOrNull() ?: 30).coerceIn(15, 120),
                    codec = codec,
                    tenBitColor = parts[7].toBooleanStrictOrNull() ?: false,
                    bitrateMbps = (parts[8].toIntOrNull() ?: 16).coerceIn(4, 80),
                    crf = (parts[9].toIntOrNull() ?: 20).coerceIn(14, 34),
                    isBuiltIn = false
                )
            }
            .toList()
    }

    private fun sanitizeField(value: String): String =
        value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ').trim()
}

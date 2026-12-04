package com.lumacut.shared

import java.util.Locale

/**
 * Zero-dependency pure-Kotlin JSON serializer/deserializer for portable
 * `.lumacut.json` project files shared between Android and Windows Desktop.
 */
object SharedProjectJsonCodec {

    private const val SCHEMA_VERSION = 2

    fun encode(state: SharedTimelineState): String = buildString {
        appendLine("{")
        appendLine("  \"schemaVersion\": $SCHEMA_VERSION,")
        appendLine("  \"projectTitle\": ${q(state.projectTitle)},")
        appendLine("  \"aspectRatio\": ${q(state.aspectRatio.name)},")
        appendLine("  \"muteAllImportedVideos\": ${state.muteAllImportedVideos},")
        appendLine("  \"magneticSnapEnabled\": ${state.magneticSnapEnabled},")
        appendLine("  \"trackFlags\": {")
        appendLine("    \"videoTrackLocked\": ${state.trackFlags.videoTrackLocked},")
        appendLine("    \"audioTrackLocked\": ${state.trackFlags.audioTrackLocked},")
        appendLine("    \"textTrackLocked\": ${state.trackFlags.textTrackLocked},")
        appendLine("    \"videoTrackSolo\": ${state.trackFlags.videoTrackSolo},")
        appendLine("    \"audioTrackSolo\": ${state.trackFlags.audioTrackSolo}")
        appendLine("  },")

        // Video clips
        appendLine("  \"videoClips\": [")
        state.videoClips.forEachIndexed { idx, c ->
            appendLine("    {")
            appendLine("      \"id\": ${q(c.id)},")
            appendLine("      \"filePath\": ${q(c.filePath)},")
            appendLine("      \"displayName\": ${q(c.displayName)},")
            appendLine("      \"sourceDurationMs\": ${c.sourceDurationMs},")
            appendLine("      \"trimStartMs\": ${c.trimStartMs},")
            appendLine("      \"trimEndMs\": ${c.trimEndMs},")
            appendLine("      \"volume\": ${f(c.volume)},")
            appendLine("      \"isMuted\": ${c.isMuted},")
            appendLine("      \"speed\": ${f(c.speed)},")
            appendLine("      \"hasAudioStream\": ${c.hasAudioStream},")
            appendLine("      \"width\": ${c.width},")
            appendLine("      \"height\": ${c.height},")
            appendLine("      \"isReversed\": ${c.isReversed},")
            appendLine("      \"isFreezeFrame\": ${c.isFreezeFrame},")
            appendLine("      \"fadeInMs\": ${c.fadeInMs},")
            appendLine("      \"fadeOutMs\": ${c.fadeOutMs},")
            appendLine("      \"filterPreset\": ${q(c.colorGrade.preset.name)},")
            appendLine("      \"brightness\": ${f(c.colorGrade.brightness)},")
            appendLine("      \"contrast\": ${f(c.colorGrade.contrast)},")
            appendLine("      \"saturation\": ${f(c.colorGrade.saturation)}")
            append("    }")
            if (idx < state.videoClips.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ],")

        // Audio clips
        appendLine("  \"audioClips\": [")
        state.audioClips.forEachIndexed { idx, a ->
            appendLine("    {")
            appendLine("      \"id\": ${q(a.id)},")
            appendLine("      \"filePath\": ${q(a.filePath)},")
            appendLine("      \"displayName\": ${q(a.displayName)},")
            appendLine("      \"startTimeMs\": ${a.startTimeMs},")
            appendLine("      \"sourceDurationMs\": ${a.sourceDurationMs},")
            appendLine("      \"trimStartMs\": ${a.trimStartMs},")
            appendLine("      \"trimEndMs\": ${a.trimEndMs},")
            appendLine("      \"volume\": ${f(a.volume)},")
            appendLine("      \"isMuted\": ${a.isMuted},")
            appendLine("      \"fadeInMs\": ${a.fadeInMs},")
            appendLine("      \"fadeOutMs\": ${a.fadeOutMs}")
            append("    }")
            if (idx < state.audioClips.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ],")

        // Text overlays
        appendLine("  \"textOverlays\": [")
        state.textOverlays.forEachIndexed { idx, t ->
            appendLine("    {")
            appendLine("      \"id\": ${q(t.id)},")
            appendLine("      \"text\": ${q(t.text)},")
            appendLine("      \"startTimeMs\": ${t.startTimeMs},")
            appendLine("      \"durationMs\": ${t.durationMs},")
            appendLine("      \"fontSizeSp\": ${t.fontSizeSp},")
            appendLine("      \"colorHex\": ${q(t.colorHex)},")
            appendLine("      \"position\": ${q(t.position.name)}")
            append("    }")
            if (idx < state.textOverlays.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ],")

        // Chapter markers
        appendLine("  \"chapterMarkers\": [")
        state.chapterMarkers.forEachIndexed { idx, m ->
            appendLine("    {")
            appendLine("      \"id\": ${q(m.id)},")
            appendLine("      \"title\": ${q(m.title)},")
            appendLine("      \"timeMs\": ${m.timeMs},")
            appendLine("      \"colorHex\": ${q(m.colorHex)}")
            append("    }")
            if (idx < state.chapterMarkers.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ]")
        append("}")
    }

    fun decode(json: String): Result<SharedTimelineState> = runCatching {
        val root = MiniJsonParser(json).parseObject()
        val aspect = root.str("aspectRatio")
            ?.let { name -> SharedAspectRatio.entries.firstOrNull { it.name == name } }
            ?: SharedAspectRatio.RATIO_16_9

        val flagsObj = root.obj("trackFlags")
        val trackFlags = SharedTrackFlags(
            videoTrackLocked = flagsObj?.bool("videoTrackLocked") ?: false,
            audioTrackLocked = flagsObj?.bool("audioTrackLocked") ?: false,
            textTrackLocked = flagsObj?.bool("textTrackLocked") ?: false,
            videoTrackSolo = flagsObj?.bool("videoTrackSolo") ?: false,
            audioTrackSolo = flagsObj?.bool("audioTrackSolo") ?: false
        )

        val videoClips = root.arr("videoClips").map { item ->
            val preset = item.str("filterPreset")
                ?.let { name -> SharedFilterPreset.entries.firstOrNull { it.name == name } }
                ?: SharedFilterPreset.ORIGINAL
            SharedVideoClip(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                filePath = item.str("filePath") ?: "",
                displayName = item.str("displayName") ?: "Clip",
                sourceDurationMs = item.long("sourceDurationMs") ?: 5_000L,
                trimStartMs = item.long("trimStartMs") ?: 0L,
                trimEndMs = item.long("trimEndMs") ?: (item.long("sourceDurationMs") ?: 5_000L),
                volume = item.float("volume") ?: 1f,
                isMuted = item.bool("isMuted") ?: false,
                speed = item.float("speed") ?: 1f,
                hasAudioStream = item.bool("hasAudioStream") ?: true,
                width = item.int("width") ?: 1920,
                height = item.int("height") ?: 1080,
                isReversed = item.bool("isReversed") ?: false,
                isFreezeFrame = item.bool("isFreezeFrame") ?: false,
                fadeInMs = item.long("fadeInMs") ?: 0L,
                fadeOutMs = item.long("fadeOutMs") ?: 0L,
                colorGrade = SharedColorGrade(
                    preset = preset,
                    brightness = item.float("brightness") ?: 0f,
                    contrast = item.float("contrast") ?: 1f,
                    saturation = item.float("saturation") ?: 1f
                )
            )
        }

        val audioClips = root.arr("audioClips").map { item ->
            SharedAudioClip(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                filePath = item.str("filePath") ?: "",
                displayName = item.str("displayName") ?: "Audio",
                startTimeMs = item.long("startTimeMs") ?: 0L,
                sourceDurationMs = item.long("sourceDurationMs") ?: 5_000L,
                trimStartMs = item.long("trimStartMs") ?: 0L,
                trimEndMs = item.long("trimEndMs") ?: (item.long("sourceDurationMs") ?: 5_000L),
                volume = item.float("volume") ?: 1f,
                isMuted = item.bool("isMuted") ?: false,
                fadeInMs = item.long("fadeInMs") ?: 0L,
                fadeOutMs = item.long("fadeOutMs") ?: 0L
            )
        }

        val textOverlays = root.arr("textOverlays").map { item ->
            val pos = item.str("position")
                ?.let { name -> SharedTextPosition.entries.firstOrNull { it.name == name } }
                ?: SharedTextPosition.LOWER_THIRD
            SharedTextOverlay(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                text = item.str("text") ?: "Title",
                startTimeMs = item.long("startTimeMs") ?: 0L,
                durationMs = item.long("durationMs") ?: 3_000L,
                fontSizeSp = item.int("fontSizeSp") ?: 42,
                colorHex = item.str("colorHex") ?: "#FFFFFF",
                position = pos
            )
        }

        val markers = root.arr("chapterMarkers").map { item ->
            SharedChapterMarker(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                title = item.str("title") ?: "Chapter",
                timeMs = item.long("timeMs") ?: 0L,
                colorHex = item.str("colorHex") ?: "#F59E0B"
            )
        }.sortedBy { it.timeMs }

        SharedTimelineState(
            projectTitle = root.str("projectTitle") ?: "Imported Project",
            aspectRatio = aspect,
            videoClips = videoClips,
            audioClips = audioClips,
            textOverlays = textOverlays,
            chapterMarkers = markers,
            trackFlags = trackFlags,
            magneticSnapEnabled = root.bool("magneticSnapEnabled") ?: true,
            muteAllImportedVideos = root.bool("muteAllImportedVideos") ?: false
        )
    }

    private fun q(s: String): String = buildString {
        append('"')
        for (ch in s) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun f(v: Float): String = String.format(Locale.US, "%.4f", v)

    private class JsonObj(val map: Map<String, Any?>) {
        fun str(key: String): String? = map[key] as? String
        fun bool(key: String): Boolean? = map[key] as? Boolean
        fun long(key: String): Long? = (map[key] as? Number)?.toLong()
        fun int(key: String): Int? = (map[key] as? Number)?.toInt()
        fun float(key: String): Float? = (map[key] as? Number)?.toFloat()
        @Suppress("UNCHECKED_CAST")
        fun obj(key: String): JsonObj? = (map[key] as? Map<String, Any?>)?.let { JsonObj(it) }
        @Suppress("UNCHECKED_CAST")
        fun arr(key: String): List<JsonObj> =
            (map[key] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.let { m -> JsonObj(m) } }.orEmpty()
    }

    private class MiniJsonParser(private val src: String) {
        private var pos = 0

        fun parseObject(): JsonObj {
            skipWs()
            return JsonObj(readObject())
        }

        private fun readValue(): Any? {
            skipWs()
            if (pos >= src.length) error("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            expect("{")
            val result = LinkedHashMap<String, Any?>()
            skipWs()
            if (peek('}')) {
                pos++
                return result
            }
            while (true) {
                skipWs()
                val key = readString()
                skipWs()
                expect(":")
                val value = readValue()
                result[key] = value
                skipWs()
                if (peek(',')) {
                    pos++
                } else {
                    expect("}")
                    break
                }
            }
            return result
        }

        private fun readArray(): List<Any?> {
            expect("[")
            val result = ArrayList<Any?>()
            skipWs()
            if (peek(']')) {
                pos++
                return result
            }
            while (true) {
                result += readValue()
                skipWs()
                if (peek(',')) {
                    pos++
                } else {
                    expect("]")
                    break
                }
            }
            return result
        }

        private fun readString(): String {
            expect("\"")
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            error("Unterminated JSON string")
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < src.length && src[pos] in "0123456789-+eE.") {
                pos++
            }
            val token = src.substring(start, pos)
            return if (token.contains('.') || token.contains('e') || token.contains('E')) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(c: Char): Boolean = pos < src.length && src[pos] == c

        private fun expect(token: String) {
            if (!src.startsWith(token, pos)) {
                error("Expected '$token' at index $pos")
            }
            pos += token.length
        }
    }
}

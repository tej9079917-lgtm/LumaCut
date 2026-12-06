package com.lumacut.shared

import java.util.Locale

/**
 * Zero-dependency pure-Kotlin JSON serializer/deserializer (schema v3, backward-compatible with v2)
 * for portable `.lumacut.json` project files shared between Android and Windows Desktop.
 */
object SharedProjectJsonCodec {

    private const val SCHEMA_VERSION = 5

    fun encode(state: SharedTimelineState): String = buildString {
        appendLine("{")
        appendLine("  \"schemaVersion\": $SCHEMA_VERSION,")
        appendLine("  \"projectTitle\": ${q(state.projectTitle)},")
        appendLine("  \"aspectRatio\": ${q(state.aspectRatio.name)},")
        appendLine("  \"videoTrackCount\": ${state.effectiveVideoTrackCount},")
        appendLine("  \"audioTrackCount\": ${state.effectiveAudioTrackCount},")
        appendLine("  \"muteAllImportedVideos\": ${state.muteAllImportedVideos},")
        appendLine("  \"magneticSnapEnabled\": ${state.magneticSnapEnabled},")
        appendLine("  \"localOnlyMode\": ${state.localOnlyMode},")
        appendLine("  \"useProxiesForPreview\": ${state.useProxiesForPreview},")
        appendLine("  \"activeSequenceId\": ${q(state.activeSequenceId)},")
        appendLine("  \"trackFlags\": {")
        appendLine("    \"videoTrackLocked\": ${state.trackFlags.videoTrackLocked},")
        appendLine("    \"audioTrackLocked\": ${state.trackFlags.audioTrackLocked},")
        appendLine("    \"textTrackLocked\": ${state.trackFlags.textTrackLocked},")
        appendLine("    \"videoTrackSolo\": ${state.trackFlags.videoTrackSolo},")
        appendLine("    \"audioTrackSolo\": ${state.trackFlags.audioTrackSolo}")
        appendLine("  },")

        // Brand Watermark
        val wm = state.brandWatermark
        appendLine("  \"brandWatermark\": {")
        appendLine("    \"enabled\": ${wm.enabled},")
        appendLine("    \"platform\": ${q(wm.platform.name)},")
        appendLine("    \"customText\": ${q(wm.customText)},")
        appendLine("    \"logoFilePath\": ${q(wm.logoFilePath.orEmpty())},")
        appendLine("    \"showLogo\": ${wm.showLogo},")
        appendLine("    \"position\": ${q(wm.position.name)},")
        appendLine("    \"opacity\": ${f(wm.opacity)},")
        appendLine("    \"scale\": ${f(wm.scale)},")
        appendLine("    \"accentHex\": ${q(wm.accentHex)},")
        appendLine("    \"showPillBackground\": ${wm.showPillBackground}")
        appendLine("  },")

        // Brand Outro
        val outro = state.brandOutro
        appendLine("  \"brandOutro\": {")
        appendLine("    \"template\": ${q(outro.template.name)},")
        appendLine("    \"channelName\": ${q(outro.channelName)},")
        appendLine("    \"editorName\": ${q(outro.editorName)},")
        appendLine("    \"instagramHandle\": ${q(outro.instagramHandle)},")
        appendLine("    \"youtubeHandle\": ${q(outro.youtubeHandle)},")
        appendLine("    \"ctaText\": ${q(outro.ctaText)},")
        appendLine("    \"logoFilePath\": ${q(outro.logoFilePath.orEmpty())},")
        appendLine("    \"accentHex\": ${q(outro.accentHex)},")
        appendLine("    \"durationMs\": ${outro.durationMs}")
        appendLine("  },")

        // Media Bin
        appendLine("  \"mediaBin\": [")
        state.mediaBin.forEachIndexed { idx, asset ->
            appendLine("    {")
            appendLine("      \"id\": ${q(asset.id)},")
            appendLine("      \"filePath\": ${q(asset.filePath)},")
            appendLine("      \"displayName\": ${q(asset.displayName)},")
            appendLine("      \"kind\": ${q(asset.kind.name)},")
            appendLine("      \"durationMs\": ${asset.durationMs},")
            appendLine("      \"width\": ${asset.width},")
            appendLine("      \"height\": ${asset.height},")
            appendLine("      \"hasAudioStream\": ${asset.hasAudioStream},")
            appendLine("      \"importedAtMs\": ${asset.importedAtMs},")
            appendLine("      \"proxyFilePath\": ${q(asset.proxyFilePath.orEmpty())}")
            append("    }")
            if (idx < state.mediaBin.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ],")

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
            appendLine("      \"saturation\": ${f(c.colorGrade.saturation)},")
            appendLine("      \"effectId\": ${q(c.effectId.orEmpty())},")
            appendLine("      \"transitionInId\": ${q(c.transitionInId.orEmpty())},")
            appendLine("      \"transitionDurationMs\": ${c.transitionDurationMs},")
            appendLine("      \"inAnimationId\": ${q(c.inAnimationId.orEmpty())},")
            appendLine("      \"outAnimationId\": ${q(c.outAnimationId.orEmpty())},")
            appendLine("      \"loopAnimationId\": ${q(c.loopAnimationId.orEmpty())},")
            appendLine("      \"speedCurve\": ${q(c.speedCurve.name)},")
            appendLine("      \"flipHorizontal\": ${c.flipHorizontal},")
            appendLine("      \"flipVertical\": ${c.flipVertical},")
            appendLine("      \"enhance2K\": ${c.enhance.enhance2KEnabled},")
            appendLine("      \"stabilize\": ${c.enhance.stabilizeEnabled},")
            appendLine("      \"chromaEnabled\": ${c.chromaKey.enabled},")
            appendLine("      \"chromaHex\": ${q(c.chromaKey.keyColorHex)},")
            appendLine("      \"chromaSimilarity\": ${f(c.chromaKey.similarity)},")
            appendLine("      \"voiceIsolationEnabled\": ${c.voiceIsolation.enabled},")
            appendLine("      \"voiceLevel\": ${f(c.voiceIsolation.voiceLevel)},")
            appendLine("      \"bgLevel\": ${f(c.voiceIsolation.backgroundLevel)},")
            appendLine("      \"oneSwitchCleanup\": ${c.voiceIsolation.oneSwitchCleanup},")
            appendLine("      \"voiceEffect\": ${q(c.voiceIsolation.voiceEffect.name)},")
            appendLine("      \"trackIndex\": ${c.trackIndex},")
            appendLine("      \"timelineStartMs\": ${c.timelineStartMs},")
            appendLine("      \"scale\": ${f(c.scale)},")
            appendLine("      \"opacity\": ${f(c.opacity)},")
            appendLine("      \"rotationDeg\": ${f(c.rotationDeg)},")
            appendLine("      \"offsetXNorm\": ${f(c.offsetXNorm)},")
            appendLine("      \"offsetYNorm\": ${f(c.offsetYNorm)},")
            appendLine("      \"proxyFilePath\": ${q(c.proxyFilePath.orEmpty())},")
            append("      \"keyframes\": [")
            c.keyframes.forEachIndexed { kIdx, kf ->
                if (kIdx > 0) append(", ")
                append("{\"id\":${q(kf.id)},\"t\":${kf.timeOffsetMs},\"s\":${f(kf.scale)},\"o\":${f(kf.opacity)},\"r\":${f(kf.rotationDeg)},\"x\":${f(kf.offsetXNorm)},\"y\":${f(kf.offsetYNorm)},\"e\":${q(kf.easing.name)}}")
            }
            appendLine("]")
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
            appendLine("      \"fadeOutMs\": ${a.fadeOutMs},")
            appendLine("      \"trackIndex\": ${a.trackIndex}")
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
            appendLine("      \"plateColorHex\": ${q(t.plateColorHex)},")
            appendLine("      \"strokeColorHex\": ${q(t.strokeColorHex)},")
            appendLine("      \"position\": ${q(t.position.name)}")
            append("    }")
            if (idx < state.textOverlays.lastIndex) append(",")
            appendLine()
        }
        appendLine("  ],")

        // Shape overlays
        appendLine("  \"shapeOverlays\": [")
        state.shapeOverlays.forEachIndexed { idx, s ->
            appendLine("    {")
            appendLine("      \"id\": ${q(s.id)},")
            appendLine("      \"kind\": ${q(s.kind.name)},")
            appendLine("      \"label\": ${q(s.label)},")
            appendLine("      \"startTimeMs\": ${s.startTimeMs},")
            appendLine("      \"durationMs\": ${s.durationMs},")
            appendLine("      \"fillStartHex\": ${q(s.fillStartHex)},")
            appendLine("      \"fillEndHex\": ${q(s.fillEndHex)},")
            appendLine("      \"strokeColorHex\": ${q(s.strokeColorHex)},")
            appendLine("      \"opacity\": ${f(s.opacity)}")
            append("    }")
            if (idx < state.shapeOverlays.lastIndex) append(",")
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

        val wmObj = root.obj("brandWatermark")
        val brandWatermark = if (wmObj != null) {
            SharedBrandWatermark(
                enabled = wmObj.bool("enabled") ?: false,
                platform = wmObj.str("platform")?.let { p -> SharedWatermarkPlatform.entries.firstOrNull { it.name == p } }
                    ?: SharedWatermarkPlatform.YOUTUBE,
                customText = wmObj.str("customText").orEmpty(),
                logoFilePath = wmObj.str("logoFilePath")?.takeIf { it.isNotBlank() },
                showLogo = wmObj.bool("showLogo") ?: true,
                position = wmObj.str("position")?.let { pos -> SharedWatermarkPosition.entries.firstOrNull { it.name == pos } }
                    ?: SharedWatermarkPosition.BOTTOM_RIGHT,
                opacity = wmObj.float("opacity") ?: 0.80f,
                scale = wmObj.float("scale") ?: 1.0f,
                accentHex = wmObj.str("accentHex") ?: "#FF0033",
                showPillBackground = wmObj.bool("showPillBackground") ?: true
            )
        } else SharedBrandWatermark()

        val outroObj = root.obj("brandOutro")
        val brandOutro = if (outroObj != null) {
            SharedBrandOutroConfig(
                template = outroObj.str("template")?.let { t -> SharedOutroTemplate.entries.firstOrNull { it.name == t } }
                    ?: SharedOutroTemplate.YOUTUBE_SUBSCRIBE,
                channelName = outroObj.str("channelName") ?: "My Studio",
                editorName = outroObj.str("editorName") ?: "Edited by Creator",
                instagramHandle = outroObj.str("instagramHandle") ?: "@mystudio.reels",
                youtubeHandle = outroObj.str("youtubeHandle") ?: "@MyStudio",
                ctaText = outroObj.str("ctaText") ?: "SUBSCRIBE & WATCH NEXT",
                logoFilePath = outroObj.str("logoFilePath")?.takeIf { it.isNotBlank() },
                accentHex = outroObj.str("accentHex") ?: "#FF0033",
                durationMs = outroObj.long("durationMs") ?: 4_000L
            )
        } else SharedBrandOutroConfig()

        val mediaBin = root.arr("mediaBin").map { item ->
            val kind = item.str("kind")
                ?.let { name -> SharedMediaKind.entries.firstOrNull { it.name == name } }
                ?: SharedMediaKind.VIDEO
            SharedMediaAsset(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                filePath = item.str("filePath") ?: "",
                displayName = item.str("displayName") ?: "Media",
                kind = kind,
                durationMs = item.long("durationMs") ?: 5_000L,
                width = item.int("width") ?: 1920,
                height = item.int("height") ?: 1080,
                hasAudioStream = item.bool("hasAudioStream") ?: true,
                importedAtMs = item.long("importedAtMs") ?: System.currentTimeMillis(),
                proxyFilePath = item.str("proxyFilePath")?.takeIf { it.isNotBlank() }
            )
        }

        val videoClips = root.arr("videoClips").map { item ->
            val preset = item.str("filterPreset")
                ?.let { name -> SharedFilterPreset.entries.firstOrNull { it.name == name } }
                ?: SharedFilterPreset.ORIGINAL
            val curve = item.str("speedCurve")
                ?.let { name -> SharedSpeedCurvePreset.entries.firstOrNull { it.name == name } }
                ?: SharedSpeedCurvePreset.CONSTANT
            val voiceFx = item.str("voiceEffect")
                ?.let { name -> SharedVoiceEffectPreset.entries.firstOrNull { it.name == name } }
                ?: SharedVoiceEffectPreset.NONE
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
                ),
                effectId = item.str("effectId")?.takeIf { it.isNotBlank() },
                transitionInId = item.str("transitionInId")?.takeIf { it.isNotBlank() },
                transitionDurationMs = item.long("transitionDurationMs") ?: 500L,
                inAnimationId = item.str("inAnimationId")?.takeIf { it.isNotBlank() },
                outAnimationId = item.str("outAnimationId")?.takeIf { it.isNotBlank() },
                loopAnimationId = item.str("loopAnimationId")?.takeIf { it.isNotBlank() },
                speedCurve = curve,
                flipHorizontal = item.bool("flipHorizontal") ?: false,
                flipVertical = item.bool("flipVertical") ?: false,
                enhance = SharedVideoEnhanceConfig(
                    enhance2KEnabled = item.bool("enhance2K") ?: false,
                    stabilizeEnabled = item.bool("stabilize") ?: false
                ),
                chromaKey = SharedChromaKeyConfig(
                    enabled = item.bool("chromaEnabled") ?: false,
                    keyColorHex = item.str("chromaHex") ?: "#00FF00",
                    similarity = item.float("chromaSimilarity") ?: 0.24f
                ),
                voiceIsolation = SharedVoiceIsolationConfig(
                    enabled = item.bool("voiceIsolationEnabled") ?: false,
                    voiceLevel = item.float("voiceLevel") ?: 1.25f,
                    backgroundLevel = item.float("bgLevel") ?: 0.25f,
                    oneSwitchCleanup = item.bool("oneSwitchCleanup") ?: false,
                    voiceEffect = voiceFx
                ),
                scale = item.float("scale") ?: 1f,
                opacity = item.float("opacity") ?: 1f,
                rotationDeg = item.float("rotationDeg") ?: 0f,
                trackIndex = item.int("trackIndex") ?: 0,
                timelineStartMs = item.long("timelineStartMs") ?: 0L,
                offsetXNorm = item.float("offsetXNorm") ?: 0.5f,
                offsetYNorm = item.float("offsetYNorm") ?: 0.5f,
                proxyFilePath = item.str("proxyFilePath")?.takeIf { it.isNotBlank() },
                keyframes = item.arr("keyframes").map { k ->
                    val easing = k.str("e")
                        ?.let { name -> SharedEasingCurve.entries.firstOrNull { it.name == name } }
                        ?: SharedEasingCurve.EASE_IN_OUT
                    SharedTransformKeyframe(
                        id = k.str("id") ?: java.util.UUID.randomUUID().toString(),
                        timeOffsetMs = k.long("t") ?: 0L,
                        scale = k.float("s") ?: 1f,
                        opacity = k.float("o") ?: 1f,
                        rotationDeg = k.float("r") ?: 0f,
                        offsetXNorm = k.float("x") ?: 0.5f,
                        offsetYNorm = k.float("y") ?: 0.5f,
                        easing = easing
                    )
                }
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
                fadeOutMs = item.long("fadeOutMs") ?: 0L,
                trackIndex = item.int("trackIndex") ?: 0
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
                position = pos,
                plateColorHex = item.str("plateColorHex") ?: "#000000",
                strokeColorHex = item.str("strokeColorHex") ?: "#000000"
            )
        }

        val shapeOverlays = root.arr("shapeOverlays").map { item ->
            val kind = item.str("kind")
                ?.let { name -> SharedShapeKind.entries.firstOrNull { it.name == name } }
                ?: SharedShapeKind.PILL_BADGE
            SharedShapeOverlay(
                id = item.str("id") ?: java.util.UUID.randomUUID().toString(),
                kind = kind,
                label = item.str("label").orEmpty(),
                startTimeMs = item.long("startTimeMs") ?: 0L,
                durationMs = item.long("durationMs") ?: 3_500L,
                fillStartHex = item.str("fillStartHex") ?: "#FF3B30",
                fillEndHex = item.str("fillEndHex") ?: "#FF9500",
                strokeColorHex = item.str("strokeColorHex") ?: "#FFFFFF",
                opacity = item.float("opacity") ?: 0.92f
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
            mediaBin = mediaBin,
            videoClips = videoClips,
            audioClips = audioClips,
            textOverlays = textOverlays,
            shapeOverlays = shapeOverlays,
            chapterMarkers = markers,
            trackFlags = trackFlags,
            videoTrackCount = (root.int("videoTrackCount") ?: 2).coerceIn(1, 6),
            audioTrackCount = (root.int("audioTrackCount") ?: 2).coerceIn(1, 6),
            magneticSnapEnabled = root.bool("magneticSnapEnabled") ?: true,
            muteAllImportedVideos = root.bool("muteAllImportedVideos") ?: false,
            brandWatermark = brandWatermark,
            brandOutro = brandOutro,
            activeSequenceId = root.str("activeSequenceId") ?: "seq_main_1",
            localOnlyMode = root.bool("localOnlyMode") ?: true,
            useProxiesForPreview = root.bool("useProxiesForPreview") ?: true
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

package com.example.data

import android.content.Context
import com.example.model.AudioExtensionPreset
import com.example.model.FilterPreset
import com.example.model.TextMotionPreset
import com.example.model.TransitionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AddOnCategory(val label: String) {
    ALL("All Packs"),
    TEXT_STYLES("Text Styles"),
    TRANSITIONS("Transitions"),
    FILTERS("Filters & LUTs"),
    AUDIO_EXTENSIONS("Audio Extensions")
}

/**
 * Reusable downloadable Text Style template applied in 1 tap to any Text OverlayLayer.
 */
data class TextStyleAddOnPreset(
    val id: String,
    val displayName: String,
    val packId: String?,
    val fontId: String,
    val fontSizeSp: Float,
    val textColorArgb: Long,
    val strokeColorArgb: Long,
    val hasStroke: Boolean,
    val hasDropShadow: Boolean,
    val hasBackground: Boolean,
    val backgroundColorArgb: Long,
    val motionPreset: TextMotionPreset,
    val badge: String
)

data class AddOnPackSpec(
    val id: String,
    val title: String,
    val category: AddOnCategory,
    val description: String,
    val sizeLabel: String,
    val itemCount: Int,
    val previewTags: List<String>,
    val accentHex: Long
)

enum class AddOnInstallStatus {
    AVAILABLE,
    DOWNLOADING,
    INSTALLED
}

data class AddOnPackUiState(
    val spec: AddOnPackSpec,
    val status: AddOnInstallStatus = AddOnInstallStatus.AVAILABLE,
    val progressPercent: Int = 0
)

/**
 * Pure-JVM catalog of downloadable Add-On packs (Text Styles, Transitions, Filters/LUTs,
 * and Audio Extensions). Strictly data-driven creative presets — zero executable code loading.
 */
object AddOnPackCatalog {

    const val PACK_TEXT_NEON = "pack_text_neon_kinetic"
    const val PACK_TEXT_EDITORIAL = "pack_text_editorial"
    const val PACK_TEXT_RETRO_POP = "pack_text_retro_pop"

    const val PACK_TRANS_CINEMA_LIGHT = "pack_trans_cinema_light"
    const val PACK_TRANS_3D_SPIN = "pack_trans_3d_spin"
    const val PACK_TRANS_GLITCH_SHAPE = "pack_trans_glitch_shape"

    const val PACK_FILTER_FILM_STOCK = "pack_filter_film_stock"
    const val PACK_FILTER_NEON_CYBER = "pack_filter_neon_cyber"
    const val PACK_FILTER_TRAVEL_CREATOR = "pack_filter_travel_creator"

    const val PACK_AUDIO_MASTERING = "pack_audio_mastering"
    const val PACK_AUDIO_SPATIAL = "pack_audio_spatial"
    const val PACK_AUDIO_PODCAST = "pack_audio_podcast_pro"

    val packs: List<AddOnPackSpec> = listOf(
        // Text Style Packs
        AddOnPackSpec(
            id = PACK_TEXT_NEON,
            title = "Neon & Kinetic Titles",
            category = AddOnCategory.TEXT_STYLES,
            description = "High-energy glowing headlines, kinetic pulse hooks, and electric outline cards for Reels, Shorts & music videos.",
            sizeLabel = "1.2 MB",
            itemCount = 6,
            previewTags = listOf("Cyber Neon", "Amber Cinema", "Electric Cyan", "Vapor Glow", "Chrome Bold", "Reels Hook"),
            accentHex = 0xFF38BDF8
        ),
        AddOnPackSpec(
            id = PACK_TEXT_EDITORIAL,
            title = "Editorial & Documentary",
            category = AddOnCategory.TEXT_STYLES,
            description = "Clean magazine typography, minimal lower thirds, cinema end credits, and broadcast news title bars.",
            sizeLabel = "0.9 MB",
            itemCount = 5,
            previewTags = listOf("Magazine Serif", "Minimal Lower", "News Ticker", "Film Credits", "Caption Bar"),
            accentHex = 0xFFF59E0B
        ),
        AddOnPackSpec(
            id = PACK_TEXT_RETRO_POP,
            title = "Retro VHS & Comic Pop",
            category = AddOnCategory.TEXT_STYLES,
            description = "Punchy comic outlines, analog VHS timestamp badges, sunlit creator stickers, and bold yellow subtitles.",
            sizeLabel = "1.1 MB",
            itemCount = 5,
            previewTags = listOf("Arcade Pop", "VHS Cam", "Sunburst", "Yellow Punch", "Midnight Box"),
            accentHex = 0xFFFB7185
        ),

        // Transition Packs
        AddOnPackSpec(
            id = PACK_TRANS_CINEMA_LIGHT,
            title = "Cinema Light & Anamorphic",
            category = AddOnCategory.TRANSITIONS,
            description = "Prism flare sweeps, anamorphic lens streaks, flash strobes, luma fades, and vertical whip pans.",
            sizeLabel = "2.4 MB",
            itemCount = 6,
            previewTags = listOf("Prism Flare", "Anamorphic", "Flash Strobe", "Luma Fade", "Cross Blur", "Whip Up"),
            accentHex = 0xFFF97316
        ),
        AddOnPackSpec(
            id = PACK_TRANS_3D_SPIN,
            title = "3D Motion & Spin Pack",
            category = AddOnCategory.TRANSITIONS,
            description = "Dynamic 3D cube rotations, page curl reveals, clockwise/CCW whirl spins, and horizontal/vertical card flips.",
            sizeLabel = "2.1 MB",
            itemCount = 6,
            previewTags = listOf("3D Cube", "Page Curl", "Spin CW", "Spin CCW", "Flip H", "Flip V"),
            accentHex = 0xFF8B5CF6
        ),
        AddOnPackSpec(
            id = PACK_TRANS_GLITCH_SHAPE,
            title = "Glitch Cyber & Shape Wipes",
            category = AddOnCategory.TRANSITIONS,
            description = "VHS static bursts, chromatic RGB splits, pixel melts, cyber scanlines, plus diamond, heart, and starburst iris wipes.",
            sizeLabel = "2.6 MB",
            itemCount = 7,
            previewTags = listOf("VHS Static", "RGB Split", "Pixel Melt", "Scanline", "Diamond", "Heart", "Starburst"),
            accentHex = 0xFFEC4899
        ),

        // Filter / LUT Packs
        AddOnPackSpec(
            id = PACK_FILTER_FILM_STOCK,
            title = "35mm Film Stock LUTs",
            category = AddOnCategory.FILTERS,
            description = "Authentic motion-picture color profiles inspired by Kodak Vision3, Fuji Velvia, Analog 16mm, Bleach Bypass, and Sepia Noir.",
            sizeLabel = "1.8 MB",
            itemCount = 5,
            previewTags = listOf("Vision3", "Velvia", "Analog 16mm", "Bleach Bypass", "Sepia Noir"),
            accentHex = 0xFFD97706
        ),
        AddOnPackSpec(
            id = PACK_FILTER_NEON_CYBER,
            title = "Neon & Nightlife LUTs",
            category = AddOnCategory.FILTERS,
            description = "Bold urban night grades featuring Cyberpunk Neon, Tokyo Night, Vaporwave, Electric Teal, and Hyper Magenta.",
            sizeLabel = "1.6 MB",
            itemCount = 5,
            previewTags = listOf("Cyberpunk", "Tokyo Night", "Vaporwave", "Electric Teal", "Magenta"),
            accentHex = 0xFF06B6D4
        ),
        AddOnPackSpec(
            id = PACK_FILTER_TRAVEL_CREATOR,
            title = "Creator & Travel Looks",
            category = AddOnCategory.FILTERS,
            description = "Warm destination and lifestyle grades including Nordic Matte, Bollywood Gold, Desert Cinema, Emerald Forest, and Pastel Dream.",
            sizeLabel = "1.5 MB",
            itemCount = 5,
            previewTags = listOf("Nordic Matte", "Bollywood Gold", "Desert", "Emerald", "Pastel Dream"),
            accentHex = 0xFF10B981
        ),

        // Audio Extension Packs
        AddOnPackSpec(
            id = PACK_AUDIO_MASTERING,
            title = "Studio Mastering Extensions",
            category = AddOnCategory.AUDIO_EXTENSIONS,
            description = "Real-time PCM audio plugins for Vocal Compression, De-Esser sibilance smoothing, Bass Exciter, Stereo Widener, and Broadcast Limiter.",
            sizeLabel = "1.9 MB",
            itemCount = 5,
            previewTags = listOf("Vocal Comp", "De-Esser", "Bass Exciter", "Stereo Wide", "Limiter"),
            accentHex = 0xFF34D399
        ),
        AddOnPackSpec(
            id = PACK_AUDIO_SPATIAL,
            title = "Spatial & Lo-Fi Audio FX",
            category = AddOnCategory.AUDIO_EXTENSIONS,
            description = "Atmospheric space and texture plugins: Cathedral Reverb, Studio Room, Slapback Delay, Lo-Fi Vinyl Warmth, and Telephone Bandpass.",
            sizeLabel = "2.2 MB",
            itemCount = 5,
            previewTags = listOf("Cathedral", "Studio Room", "Slapback", "Lo-Fi Vinyl", "Telephone"),
            accentHex = 0xFFA855F7
        ),
        AddOnPackSpec(
            id = PACK_AUDIO_PODCAST,
            title = "Podcast & Cinema Dialogue Pro",
            category = AddOnCategory.AUDIO_EXTENSIONS,
            description = "Broadcast-ready vocal chains: Crisp Dialogue Enhancer, Warm Podcast Radio, De-Plosive Filter, and Cinema Sub-Bass.",
            sizeLabel = "1.4 MB",
            itemCount = 4,
            previewTags = listOf("Dialogue Pro", "Podcast Warm", "De-Plosive", "Sub-Bass"),
            accentHex = 0xFFF43F5E
        )
    )

    val builtInTextStyles: List<TextStyleAddOnPreset> = listOf(
        TextStyleAddOnPreset(
            id = "style_classic_white",
            displayName = "Cinema White",
            packId = null,
            fontId = "bundled_bebas_neue",
            fontSizeSp = 38f,
            textColorArgb = 0xFFFFFFFF,
            strokeColorArgb = 0xFF000000,
            hasStroke = true,
            hasDropShadow = true,
            hasBackground = false,
            backgroundColorArgb = 0xAA0B0C0E,
            motionPreset = TextMotionPreset.FADE_IN,
            badge = "Built-in"
        ),
        TextStyleAddOnPreset(
            id = "style_amber_pill",
            displayName = "Amber Badge",
            packId = null,
            fontId = "bundled_montserrat",
            fontSizeSp = 30f,
            textColorArgb = 0xFF0B0C0E,
            strokeColorArgb = 0xFF000000,
            hasStroke = false,
            hasDropShadow = false,
            hasBackground = true,
            backgroundColorArgb = 0xFFF59E0B,
            motionPreset = TextMotionPreset.POP_SPRING,
            badge = "Built-in"
        ),
        TextStyleAddOnPreset(
            id = "style_subtitle_box",
            displayName = "Clean Subtitle",
            packId = null,
            fontId = "bundled_montserrat",
            fontSizeSp = 26f,
            textColorArgb = 0xFFF4F5F7,
            strokeColorArgb = 0xFF000000,
            hasStroke = true,
            hasDropShadow = false,
            hasBackground = true,
            backgroundColorArgb = 0xCC0A0C10,
            motionPreset = TextMotionPreset.SLIDE_UP,
            badge = "Built-in"
        )
    )

    val addOnTextStyles: List<TextStyleAddOnPreset> = listOf(
        // Neon & Kinetic pack
        TextStyleAddOnPreset("style_cyber_neon", "Cyber Neon", PACK_TEXT_NEON, "bundled_bebas_neue", 42f, 0xFF38BDF8, 0xFF0F172A, true, true, true, 0xAA0C1929, TextMotionPreset.KINETIC_PULSE, "Neon"),
        TextStyleAddOnPreset("style_amber_cinema", "Amber Cinema", PACK_TEXT_NEON, "bundled_bebas_neue", 44f, 0xFFF59E0B, 0xFF1C1004, true, true, false, 0xAA0B0C0E, TextMotionPreset.TRACKING_EXPAND, "Neon"),
        TextStyleAddOnPreset("style_electric_cyan", "Electric Cyan", PACK_TEXT_NEON, "bundled_montserrat", 36f, 0xFF22D3EE, 0xFF082F49, true, true, false, 0xAA0B0C0E, TextMotionPreset.POP_SPRING, "Neon"),
        TextStyleAddOnPreset("style_vapor_glow", "Vapor Glow", PACK_TEXT_NEON, "bundled_montserrat", 36f, 0xFFE879F9, 0xFF3B0764, true, true, true, 0xAA1E1030, TextMotionPreset.KINETIC_PULSE, "Neon"),
        TextStyleAddOnPreset("style_chrome_bold", "Chrome Bold", PACK_TEXT_NEON, "bundled_bebas_neue", 46f, 0xFFE2E8F0, 0xFF1E293B, true, true, false, 0xAA0B0C0E, TextMotionPreset.SLIDE_LEFT, "Neon"),
        TextStyleAddOnPreset("style_reels_hook", "Reels Hook", PACK_TEXT_NEON, "bundled_montserrat", 34f, 0xFFFDE047, 0xFF000000, true, true, true, 0xDD111827, TextMotionPreset.POP_SPRING, "Neon"),

        // Editorial & Documentary pack
        TextStyleAddOnPreset("style_serif_mag", "Magazine Serif", PACK_TEXT_EDITORIAL, "bundled_playfair", 40f, 0xFFF8FAFC, 0xFF0F172A, false, true, false, 0xAA0B0C0E, TextMotionPreset.FADE_IN, "Editorial"),
        TextStyleAddOnPreset("style_minimal_lower", "Minimal Lower", PACK_TEXT_EDITORIAL, "bundled_montserrat", 26f, 0xFFFFFFFF, 0xFF000000, false, false, true, 0xCC111318, TextMotionPreset.SLIDE_LEFT, "Editorial"),
        TextStyleAddOnPreset("style_news_ticker", "News Ticker", PACK_TEXT_EDITORIAL, "bundled_montserrat", 24f, 0xFFFFFFFF, 0xFF000000, false, false, true, 0xE6B91C1C, TextMotionPreset.SLIDE_LEFT, "Editorial"),
        TextStyleAddOnPreset("style_film_credits", "Film Credits", PACK_TEXT_EDITORIAL, "bundled_playfair", 32f, 0xFFE5E7EB, 0xFF000000, false, true, false, 0xAA0B0C0E, TextMotionPreset.TRACKING_EXPAND, "Editorial"),
        TextStyleAddOnPreset("style_caption_bar", "Caption Bar", PACK_TEXT_EDITORIAL, "bundled_montserrat", 25f, 0xFFF3F4F6, 0xFF000000, false, false, true, 0xD9090D16, TextMotionPreset.SLIDE_UP, "Editorial"),

        // Retro VHS & Comic Pop pack
        TextStyleAddOnPreset("style_arcade_pop", "Arcade Pop", PACK_TEXT_RETRO_POP, "bundled_bebas_neue", 42f, 0xFFFB7185, 0xFF1F0910, true, true, true, 0xCC1C1917, TextMotionPreset.POP_SPRING, "Retro"),
        TextStyleAddOnPreset("style_vhs_cam", "VHS Timestamp", PACK_TEXT_RETRO_POP, "bundled_montserrat", 24f, 0xFF4ADE80, 0xFF052E16, true, false, true, 0xB3000000, TextMotionPreset.TYPEWRITER, "Retro"),
        TextStyleAddOnPreset("style_sunburst", "Sunburst Tag", PACK_TEXT_RETRO_POP, "bundled_bebas_neue", 38f, 0xFFFFFBEB, 0xFF9A3412, true, true, true, 0xE6EA580C, TextMotionPreset.POP_SPRING, "Retro"),
        TextStyleAddOnPreset("style_yellow_punch", "Yellow Punch", PACK_TEXT_RETRO_POP, "bundled_bebas_neue", 44f, 0xFFFACC15, 0xFF000000, true, true, false, 0xAA0B0C0E, TextMotionPreset.KINETIC_PULSE, "Retro"),
        TextStyleAddOnPreset("style_midnight_box", "Midnight Box", PACK_TEXT_RETRO_POP, "bundled_montserrat", 30f, 0xFF93C5FD, 0xFF020617, true, true, true, 0xE60F172A, TextMotionPreset.SLIDE_UP, "Retro")
    )

    val allTextStyles: List<TextStyleAddOnPreset> = builtInTextStyles + addOnTextStyles

    fun packForId(packId: String?): AddOnPackSpec? =
        if (packId == null) null else packs.firstOrNull { it.id == packId }
}

/**
 * Persistent Add-On Pack Manager storing installed creative packs in app-private SharedPreferences
 * and streaming download/install progress cleanly via StateFlow.
 */
class AddOnPackManager private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _installedPackIds = MutableStateFlow(loadInstalledIds())
    val installedPackIds: StateFlow<Set<String>> = _installedPackIds.asStateFlow()

    private val _packs = MutableStateFlow(buildInitialPackStates(_installedPackIds.value))
    val packs: StateFlow<List<AddOnPackUiState>> = _packs.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private fun loadInstalledIds(): Set<String> =
        prefs.getStringSet(KEY_INSTALLED_PACKS, emptySet())?.toSet() ?: emptySet()

    private fun persistInstalledIds(ids: Set<String>) {
        prefs.edit().putStringSet(KEY_INSTALLED_PACKS, ids).apply()
    }

    private fun buildInitialPackStates(installed: Set<String>): List<AddOnPackUiState> =
        AddOnPackCatalog.packs.map { spec ->
            AddOnPackUiState(
                spec = spec,
                status = if (spec.id in installed) AddOnInstallStatus.INSTALLED else AddOnInstallStatus.AVAILABLE,
                progressPercent = if (spec.id in installed) 100 else 0
            )
        }

    fun isPackInstalled(packId: String?): Boolean =
        packId == null || packId in _installedPackIds.value

    fun isTransitionUnlocked(type: TransitionType): Boolean =
        isPackInstalled(type.requiredPackId)

    fun isFilterUnlocked(preset: FilterPreset): Boolean =
        isPackInstalled(preset.requiredPackId)

    fun isAudioExtensionUnlocked(preset: AudioExtensionPreset): Boolean =
        isPackInstalled(preset.requiredPackId)

    fun unlockedTextStyles(): List<TextStyleAddOnPreset> =
        AddOnPackCatalog.allTextStyles.filter { isPackInstalled(it.packId) }

    fun downloadPack(packId: String) {
        val current = _packs.value.firstOrNull { it.spec.id == packId } ?: return
        if (current.status == AddOnInstallStatus.DOWNLOADING || current.status == AddOnInstallStatus.INSTALLED) return

        updatePack(packId, AddOnInstallStatus.DOWNLOADING, 12)
        _statusMessage.value = "Downloading ${current.spec.title}..."

        scope.launch {
            val steps = listOf(28, 52, 76, 94, 100)
            for (pct in steps) {
                delay(110L)
                updatePack(packId, AddOnInstallStatus.DOWNLOADING, pct)
            }
            val updatedIds = _installedPackIds.value + packId
            _installedPackIds.value = updatedIds
            persistInstalledIds(updatedIds)
            updatePack(packId, AddOnInstallStatus.INSTALLED, 100)
            _statusMessage.value = "Installed ${current.spec.title} (${current.spec.itemCount} items unlocked)"
        }
    }

    fun installAllInCategory(category: AddOnCategory) {
        val targets = _packs.value.filter {
            (category == AddOnCategory.ALL || it.spec.category == category) &&
                it.status == AddOnInstallStatus.AVAILABLE
        }
        targets.forEach { downloadPack(it.spec.id) }
    }

    fun uninstallPack(packId: String) {
        val current = _packs.value.firstOrNull { it.spec.id == packId } ?: return
        val updatedIds = _installedPackIds.value - packId
        _installedPackIds.value = updatedIds
        persistInstalledIds(updatedIds)
        updatePack(packId, AddOnInstallStatus.AVAILABLE, 0)
        _statusMessage.value = "Removed ${current.spec.title}"
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private fun updatePack(packId: String, status: AddOnInstallStatus, progress: Int) {
        _packs.update { list ->
            list.map { item ->
                if (item.spec.id == packId) {
                    item.copy(status = status, progressPercent = progress)
                } else {
                    item
                }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "lumacut_addon_packs"
        private const val KEY_INSTALLED_PACKS = "installed_pack_ids"

        @Volatile
        private var instance: AddOnPackManager? = null

        fun getInstance(context: Context): AddOnPackManager =
            instance ?: synchronized(this) {
                instance ?: AddOnPackManager(context.applicationContext).also { instance = it }
            }
    }
}

package com.lumacut.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.state.DesktopLibraryTab
import com.lumacut.desktop.state.DesktopMediaSubFilter
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedCreativeCatalog
import com.lumacut.shared.SharedEffectCategory
import com.lumacut.shared.SharedFilterPreset
import com.lumacut.shared.SharedMediaAsset
import com.lumacut.shared.SharedMediaKind
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.formatSharedTimecode

/**
 * Upper-Left Modular Card: Project Media Bin & Creative Assets Library.
 * Imported videos, images, and audio files stay organized in the Media Bin first,
 * and users explicitly place any bin item onto V1, V2, V3… or A1, A2, A3… with one click.
 */
@Composable
fun DesktopMediaLibraryCard(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickVideoFiles: () -> Unit,
    onPickAudioFiles: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .testTag("desktop_library_card")
    ) {
        // Card Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Media Bin",
                style = MaterialTheme.typography.titleSmall,
                color = ChalkWhite,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${state.timeline.mediaBin.size} Bin · ${state.timeline.videoClips.size}V · ${state.timeline.audioClips.size}A",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }

        // Top Horizontal Category Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DesktopLibraryTab.entries.forEach { tab ->
                val active = state.activeLibraryTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) LimeContainer else Color.Transparent)
                        .border(
                            1.dp,
                            if (active) ElectricLime.copy(alpha = 0.6f) else Color.Transparent,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { controller.selectLibraryTab(tab) }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) ElectricLime else SilverMuted,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                    )
                }
            }
        }

        HorizontalDivider(color = BorderHairline, thickness = 1.dp)

        when (state.activeLibraryTab) {
            DesktopLibraryTab.MEDIA, DesktopLibraryTab.AUDIO -> {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Compact Sub-Filter Sidebar
                    Column(
                        modifier = Modifier
                            .width(78.dp)
                            .fillMaxHeight()
                            .background(ObsidianBg.copy(alpha = 0.45f))
                            .padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DesktopMediaSubFilter.entries.forEach { filter ->
                            val selected = state.mediaSubFilter == filter
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) ActiveRail else Color.Transparent)
                                    .clickable { controller.selectMediaSubFilter(filter) }
                                    .padding(horizontal = 7.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) ChalkWhite else SilverMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(BorderHairline))

                    // Media Bin Grid + Dashed Import Tiles
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashedImportBox(
                                label = "Import Media",
                                onClick = onPickVideoFiles,
                                modifier = Modifier.weight(1f).testTag("desktop_import_video_button")
                            )
                            DashedImportBox(
                                label = "Import Audio",
                                onClick = onPickAudioFiles,
                                modifier = Modifier.weight(1f).testTag("desktop_import_audio_button")
                            )
                        }

                        val showVisual = state.activeLibraryTab == DesktopLibraryTab.MEDIA &&
                            (state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.VIDEO)
                        val showAudio = state.activeLibraryTab == DesktopLibraryTab.AUDIO ||
                            state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.AUDIO
                        val showTitles = state.activeLibraryTab == DesktopLibraryTab.MEDIA &&
                            (state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.TEXT)

                        val visualBin = state.timeline.mediaBin.filter {
                            it.kind == SharedMediaKind.VIDEO || it.kind == SharedMediaKind.IMAGE
                        }
                        val audioBin = state.timeline.mediaBin.filter { it.kind == SharedMediaKind.AUDIO }
                        val vTrackCount = state.timeline.effectiveVideoTrackCount
                        val aTrackCount = state.timeline.effectiveAudioTrackCount

                        if (showVisual && visualBin.isNotEmpty()) {
                            Text(
                                text = "Video & Image Bin (${visualBin.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                            visualBin.forEach { asset ->
                                MediaBinAssetCard(
                                    asset = asset,
                                    thumbnail = state.mediaBinThumbnails[asset.id],
                                    isProxyGenerating = asset.filePath in state.proxyGeneratingPaths,
                                    trackCount = vTrackCount,
                                    trackPrefix = "V",
                                    accent = TrackVideoBlue,
                                    onAddToTrack = { trackIdx ->
                                        controller.addMediaAssetToVideoTrack(asset.id, trackIdx)
                                    },
                                    onRemoveFromBin = { controller.removeMediaBinAsset(asset.id) }
                                )
                            }
                        }

                        if (showAudio && audioBin.isNotEmpty()) {
                            Text(
                                text = "Audio Bin (${audioBin.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                            audioBin.forEach { asset ->
                                MediaBinAssetCard(
                                    asset = asset,
                                    thumbnail = null,
                                    isProxyGenerating = false,
                                    trackCount = aTrackCount,
                                    trackPrefix = "A",
                                    accent = TrackAudioRose,
                                    onAddToTrack = { trackIdx ->
                                        controller.addMediaAssetToAudioTrack(asset.id, trackIdx)
                                    },
                                    onRemoveFromBin = { controller.removeMediaBinAsset(asset.id) }
                                )
                            }
                        }

                        if (showTitles && state.timeline.textOverlays.isNotEmpty()) {
                            Text("Timeline Titles (${state.timeline.textOverlays.size})", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            state.timeline.textOverlays.forEach { overlay ->
                                val selected = state.selectedTextOverlay?.id == overlay.id
                                LibraryAssetRow(
                                    title = overlay.text,
                                    durationLabel = formatSharedTimecode(overlay.durationMs),
                                    badge = overlay.position.label,
                                    accent = TrackOverlayEmerald,
                                    isSelected = selected,
                                    onClick = { controller.selectTextOverlay(overlay.id) }
                                )
                            }
                        }

                        if (state.timeline.mediaBin.isEmpty() && state.timeline.textOverlays.isEmpty()) {
                            Text(
                                text = "Import MP4/MOV videos, PNG/JPG images, or MP3/WAV audio into your Media Bin. Nothing drops onto the timeline until you click +V1 / +V2 / +A1.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SlateDim,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            DesktopLibraryTab.TEXT -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Quick Title Templates", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    val templates = listOf(
                        Triple("Bold Center Title", "CINEMA TITLE", SharedTextPosition.CENTER),
                        Triple("Lower Third", "Speaker Name • Host", SharedTextPosition.LOWER_THIRD),
                        Triple("Top Chapter Banner", "CHAPTER 01", SharedTextPosition.TOP),
                        Triple("Subscribe Callout", "LIKE & SUBSCRIBE", SharedTextPosition.LOWER_THIRD)
                    )
                    templates.forEach { (label, text, pos) ->
                        LibraryPresetTile(
                            title = label,
                            subtitle = "${pos.label} · Click to add at playhead",
                            accent = TrackOverlayEmerald,
                            onClick = { controller.addTextOverlay(text = text, position = pos) }
                        )
                    }
                }
            }

            DesktopLibraryTab.FILTERS, DesktopLibraryTab.ADJUST -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeClip = state.selectedVideoClip
                    Text(
                        text = if (activeClip != null) "Apply Color Look to '${activeClip.displayName}'"
                        else "Select a video clip on the timeline to apply looks",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                    val looks = listOf(
                        "Warm Sunset" to SharedColorGrade(
                            preset = SharedFilterPreset.WARM_SUNSET,
                            brightness = SharedFilterPreset.WARM_SUNSET.defaultBrightness,
                            contrast = SharedFilterPreset.WARM_SUNSET.defaultContrast,
                            saturation = SharedFilterPreset.WARM_SUNSET.defaultSaturation
                        ),
                        "Cinema Teal" to SharedColorGrade(
                            preset = SharedFilterPreset.CINEMA_TEAL,
                            brightness = SharedFilterPreset.CINEMA_TEAL.defaultBrightness,
                            contrast = SharedFilterPreset.CINEMA_TEAL.defaultContrast,
                            saturation = SharedFilterPreset.CINEMA_TEAL.defaultSaturation
                        ),
                        "Noir B&W" to SharedColorGrade(
                            preset = SharedFilterPreset.NOIR_BW,
                            brightness = SharedFilterPreset.NOIR_BW.defaultBrightness,
                            contrast = SharedFilterPreset.NOIR_BW.defaultContrast,
                            saturation = SharedFilterPreset.NOIR_BW.defaultSaturation
                        ),
                        "Vivid Pop" to SharedColorGrade(
                            preset = SharedFilterPreset.VIVID_POP,
                            brightness = SharedFilterPreset.VIVID_POP.defaultBrightness,
                            contrast = SharedFilterPreset.VIVID_POP.defaultContrast,
                            saturation = SharedFilterPreset.VIVID_POP.defaultSaturation
                        ),
                        "Vintage Film" to SharedColorGrade(
                            preset = SharedFilterPreset.VINTAGE_FILM,
                            brightness = SharedFilterPreset.VINTAGE_FILM.defaultBrightness,
                            contrast = SharedFilterPreset.VINTAGE_FILM.defaultContrast,
                            saturation = SharedFilterPreset.VINTAGE_FILM.defaultSaturation
                        ),
                        "Reset Neutral" to SharedColorGrade()
                    )
                    looks.forEach { (name, grade) ->
                        LibraryPresetTile(
                            title = name,
                            subtitle = "Contrast ${(grade.contrast * 100).toInt()}% · Sat ${(grade.saturation * 100).toInt()}%",
                            accent = ElectricLime,
                            onClick = {
                                if (state.selectedVideoClip == null && state.timeline.videoClips.isNotEmpty()) {
                                    controller.selectVideoClip(state.timeline.videoClips.first().id)
                                }
                                controller.updateSelectedColorGrade(grade)
                                controller.selectInspector(DesktopInspectorTab.COLOR)
                            }
                        )
                    }
                }
            }

            DesktopLibraryTab.TRANSITIONS -> {
                var selectedCategory by remember { mutableStateOf("All") }
                val categories = remember {
                    listOf("All") + SharedCreativeCatalog.transitions.map { it.category }.distinct()
                }
                val filteredTransitions = remember(selectedCategory) {
                    if (selectedCategory == "All") SharedCreativeCatalog.transitions
                    else SharedCreativeCatalog.transitions.filter { it.category == selectedCategory }
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "50 Transitions (${filteredTransitions.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricLime,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        categories.forEach { cat ->
                            val active = cat == selectedCategory
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) LimeContainer else ActiveRail)
                                    .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(5.dp))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(cat, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = if (active) ElectricLime else SilverMuted)
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredTransitions.forEach { tr ->
                            val isApplied = state.selectedVideoClip?.transitionInId == tr.id
                            LibraryPresetTile(
                                title = if (isApplied) "✓ ${tr.name}" else tr.name,
                                subtitle = "${tr.category} · ${tr.defaultDurationMs}ms · xfade:${tr.xfadeName}",
                                accent = parseLibraryAccent(tr.accentHex, ElectricLime),
                                onClick = {
                                    ensureVideoSelected(state, controller)
                                    controller.applyTransitionToSelected(tr.id, tr.defaultDurationMs.coerceAtLeast(300L))
                                }
                            )
                        }
                    }
                }
            }

            DesktopLibraryTab.EFFECTS -> {
                var selectedFxCat by remember { mutableStateOf<SharedEffectCategory?>(null) }
                val filteredEffects = remember(selectedFxCat) {
                    if (selectedFxCat == null) SharedCreativeCatalog.visualEffects
                    else SharedCreativeCatalog.visualEffects.filter { it.category == selectedFxCat }
                }
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${SharedCreativeCatalog.visualEffects.size} Visual Effects (${filteredEffects.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricLime,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (selectedFxCat == null) LimeContainer else ActiveRail)
                                .border(1.dp, if (selectedFxCat == null) ElectricLime else BorderHairline, RoundedCornerShape(5.dp))
                                .clickable { selectedFxCat = null }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text("All", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = if (selectedFxCat == null) ElectricLime else SilverMuted)
                        }
                        SharedEffectCategory.entries.forEach { cat ->
                            val active = cat == selectedFxCat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (active) LimeContainer else ActiveRail)
                                    .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(5.dp))
                                    .clickable { selectedFxCat = cat }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(cat.label, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = if (active) ElectricLime else SilverMuted)
                            }
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LibraryPresetTile(
                            title = "Clear Effect (Original)",
                            subtitle = "Reset visual effect & neutral grade on selected clip",
                            accent = SilverMuted,
                            onClick = {
                                ensureVideoSelected(state, controller)
                                controller.applyVisualEffectToSelected(null)
                            }
                        )
                        filteredEffects.forEach { fx ->
                            val isApplied = state.selectedVideoClip?.effectId == fx.id
                            LibraryPresetTile(
                                title = if (isApplied) "✓ ${fx.name}" else fx.name,
                                subtitle = "${fx.category.label} · C:${(fx.contrast * 100).toInt()}% S:${(fx.saturation * 100).toInt()}%",
                                accent = parseLibraryAccent(fx.previewAccentHex, TrackVideoBlue),
                                onClick = {
                                    ensureVideoSelected(state, controller)
                                    controller.applyVisualEffectToSelected(fx.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun parseLibraryAccent(hex: String, fallback: Color): Color = runCatching {
    val clean = hex.removePrefix("#")
    val rgb = clean.toLong(16)
    if (clean.length == 6) Color(0xFF000000L or rgb) else Color(rgb)
}.getOrDefault(fallback)

@Composable
private fun MediaBinAssetCard(
    asset: SharedMediaAsset,
    thumbnail: ImageBitmap?,
    isProxyGenerating: Boolean,
    trackCount: Int,
    trackPrefix: String,
    accent: Color,
    onAddToTrack: (Int) -> Unit,
    onRemoveFromBin: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ActiveRail.copy(alpha = 0.72f))
            .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
            .padding(7.dp)
            .testTag("desktop_bin_asset_${asset.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Thumbnail / Icon Preview
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(32.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianBg)
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(5.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail,
                        contentDescription = asset.displayName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val icon = when (asset.kind) {
                        SharedMediaKind.VIDEO -> Icons.Default.Movie
                        SharedMediaKind.IMAGE -> Icons.Default.Image
                        SharedMediaKind.AUDIO -> Icons.Default.AudioFile
                    }
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = asset.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append(formatSharedTimecode(asset.durationMs))
                    if (asset.width > 0 && asset.height > 0) append(" · ${asset.width}×${asset.height}")
                    else append(" · ${asset.kind.name}")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted,
                    fontSize = 10.sp,
                    maxLines = 1
                )
                if (asset.isHighRes4K) {
                    val proxyReady = !asset.proxyFilePath.isNullOrBlank()
                    Text(
                        text = when {
                            isProxyGenerating -> "Building 720p proxy…"
                            proxyReady -> "720p Proxy Ready (4K Export)"
                            else -> "4K Source"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (proxyReady) ElectricLime else SilverMuted,
                        fontSize = 9.sp,
                        fontWeight = if (proxyReady) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onRemoveFromBin() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Remove from bin", tint = SlateDim, modifier = Modifier.size(13.dp))
            }
        }

        // Explicit target track placement pills (+V1, +V2, +V3... or +A1, +A2, +A3...)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val visibleTracks = trackCount.coerceIn(2, 6)
            for (idx in 0 until visibleTracks) {
                val isPrimary = idx == 0
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (isPrimary) accent.copy(alpha = 0.24f) else ObsidianBg)
                        .border(
                            1.dp,
                            if (isPrimary) accent else BorderHairline,
                            RoundedCornerShape(5.dp)
                        )
                        .clickable { onAddToTrack(idx) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("desktop_bin_add_${trackPrefix}${idx + 1}_${asset.id}")
                ) {
                    Text(
                        text = "+$trackPrefix${idx + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPrimary) ChalkWhite else ElectricLime
                    )
                }
            }
        }
    }
}

private fun ensureVideoSelected(state: DesktopEditorUiState, controller: DesktopEditorController) {
    if (state.selectedVideoClip == null && state.timeline.videoClips.isNotEmpty()) {
        controller.selectVideoClip(state.timeline.videoClips.first().id)
    }
}

@Composable
private fun DashedImportBox(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ActiveRail.copy(alpha = 0.45f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = SlateDim,
                cornerRadius = CornerRadius(10.dp.toPx()),
                style = Stroke(
                    width = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                )
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = label, tint = ElectricLime, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1)
        }
    }
}

@Composable
private fun LibraryAssetRow(
    title: String,
    durationLabel: String,
    badge: String,
    accent: Color,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) LimeContainer else ActiveRail.copy(alpha = 0.7f))
            .border(1.dp, if (isSelected) ElectricLime else BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$durationLabel · $badge",
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) ElectricLime else SilverMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LibraryPresetTile(
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ActiveRail.copy(alpha = 0.75f))
            .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accent)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Default.Add, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
    }
}

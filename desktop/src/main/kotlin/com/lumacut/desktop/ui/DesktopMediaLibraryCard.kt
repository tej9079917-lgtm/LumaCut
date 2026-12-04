package com.lumacut.desktop.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedFilterPreset
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.formatSharedTimecode

/**
 * Upper-Left Modular Card: Media & Assets Library
 * Matches the uploaded Windows NLE left panel with horizontal category tabs,
 * sub-category rail, dashed Import box, imported asset thumbnails with duration badges,
 * and one-click Text / Filter / Speed / Adjust presets.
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
        // Card Header + Top Horizontal Category Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Library",
                style = MaterialTheme.typography.titleSmall,
                color = ChalkWhite,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${state.timeline.videoClips.size}V · ${state.timeline.audioClips.size}A · ${state.timeline.textOverlays.size}T",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }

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

        // Tab Body
        when (state.activeLibraryTab) {
            DesktopLibraryTab.MEDIA, DesktopLibraryTab.AUDIO -> {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Compact Sub-Filter Sidebar (matching "All media / Video / Audio / Titles" rail)
                    Column(
                        modifier = Modifier
                            .width(80.dp)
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

                    // Asset Grid + Dashed Import Tile
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Dashed Import Tile (matching screenshot)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DashedImportBox(
                                label = "Import Video",
                                onClick = onPickVideoFiles,
                                modifier = Modifier.weight(1f).testTag("desktop_import_video_button")
                            )
                            DashedImportBox(
                                label = "Import Audio",
                                onClick = onPickAudioFiles,
                                modifier = Modifier.weight(1f).testTag("desktop_import_audio_button")
                            )
                        }

                        val showVideo = state.activeLibraryTab == DesktopLibraryTab.MEDIA &&
                            (state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.VIDEO)
                        val showAudio = state.activeLibraryTab == DesktopLibraryTab.AUDIO ||
                            state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.AUDIO
                        val showTitles = state.activeLibraryTab == DesktopLibraryTab.MEDIA &&
                            (state.mediaSubFilter == DesktopMediaSubFilter.ALL || state.mediaSubFilter == DesktopMediaSubFilter.TEXT)

                        if (showVideo && state.timeline.videoClips.isNotEmpty()) {
                            Text("Video Clips", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            state.timeline.videoClips.forEach { clip ->
                                val selected = state.selectedVideoClip?.id == clip.id
                                LibraryAssetRow(
                                    title = clip.displayName,
                                    durationLabel = formatSharedTimecode(clip.durationMs),
                                    badge = if (clip.isMuted || state.timeline.muteAllImportedVideos) "Muted" else "${clip.safeSpeed}x",
                                    accent = TrackVideoBlue,
                                    isSelected = selected,
                                    onClick = { controller.selectVideoClip(clip.id) }
                                )
                            }
                        }

                        if (showAudio && state.timeline.audioClips.isNotEmpty()) {
                            Text("Audio Tracks", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            state.timeline.audioClips.forEach { audio ->
                                val selected = state.selectedAudioClip?.id == audio.id
                                LibraryAssetRow(
                                    title = audio.displayName,
                                    durationLabel = formatSharedTimecode(audio.durationMs),
                                    badge = "${(audio.volume * 100).toInt()}%",
                                    accent = TrackAudioRose,
                                    isSelected = selected,
                                    onClick = { controller.selectAudioClip(audio.id) }
                                )
                            }
                        }

                        if (showTitles && state.timeline.textOverlays.isNotEmpty()) {
                            Text("Titles & Captions", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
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

                        if (state.timeline.videoClips.isEmpty() && state.timeline.audioClips.isEmpty() && state.timeline.textOverlays.isEmpty()) {
                            Text(
                                text = "Import MP4/MOV video or MP3/WAV audio to populate your project media bin.",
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
                            onClick = {
                                controller.addTextOverlay(text = text, position = pos)
                            }
                        )
                    }
                }
            }

            DesktopLibraryTab.FILTERS, DesktopLibraryTab.ADJUST -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (state.selectedVideoClip != null) "Apply Color Look to '${state.selectedVideoClip!!.displayName}'"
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

            DesktopLibraryTab.TRANSITIONS, DesktopLibraryTab.EFFECTS -> {
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Clip Motion & Effects", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    LibraryPresetTile(
                        title = "Slow Motion (0.5x)",
                        subtitle = "Cinematic half-speed playback on selected clip",
                        accent = TrackVideoBlue,
                        onClick = {
                            ensureVideoSelected(state, controller)
                            controller.updateSelectedVideoSpeed(0.5f)
                        }
                    )
                    LibraryPresetTile(
                        title = "Fast Montage (2.0x)",
                        subtitle = "Double-speed timelapse feel on selected clip",
                        accent = ElectricLime,
                        onClick = {
                            ensureVideoSelected(state, controller)
                            controller.updateSelectedVideoSpeed(2.0f)
                        }
                    )
                    LibraryPresetTile(
                        title = "Reverse Clip",
                        subtitle = "Toggle reverse playback direction (R)",
                        accent = TrackAudioRose,
                        onClick = {
                            ensureVideoSelected(state, controller)
                            controller.toggleReverseSelected()
                        }
                    )
                    LibraryPresetTile(
                        title = "Freeze Frame (2.5s)",
                        subtitle = "Insert still hold frame at playhead (F)",
                        accent = TrackOverlayEmerald,
                        onClick = { controller.insertFreezeFrameAtPlayhead() }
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
            .height(62.dp)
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

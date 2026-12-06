package com.lumacut.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.lumacut.desktop.input.DesktopKeyEventHandler
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopExportState
import com.lumacut.desktop.state.DesktopInspectorTab
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.AmberContainer
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.CinemaAmber
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.InspectorCharcoal
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnAmber
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import com.lumacut.desktop.ai.DesktopAiServices
import com.lumacut.desktop.state.DesktopSettingsSection
import com.lumacut.shared.SharedAiLanguages
import com.lumacut.shared.SharedAiProvider
import com.lumacut.shared.SharedCaptionOutputMode
import com.lumacut.shared.SharedColorGrade
import com.lumacut.shared.SharedFilterPreset
import com.lumacut.shared.SharedTextPosition
import com.lumacut.shared.formatSharedTimecode
import java.io.File
import kotlin.math.abs

@Composable
fun DesktopDockedInspector(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onImportAudio: () -> Unit,
    onPickLogoFile: () -> Unit = {},
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit,
    onCopyToClipboard: (String, String) -> Unit,
    modifier: Modifier = Modifier.width(340.dp)
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(InspectorCharcoal)
    ) {
        // Scrollable Pro Inspector Tab Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSlate)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            DesktopInspectorTab.entries.forEach { tab ->
                val selected = tab == state.activeInspector
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (selected) AmberContainer else ActiveRail)
                        .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.selectInspector(tab) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CinemaAmber else SilverMuted
                    )
                }
            }
        }
        HorizontalDivider(color = BorderHairline)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.activeInspector) {
                DesktopInspectorTab.CLIP -> ClipEditDesktopPanel(state, controller)
                DesktopInspectorTab.BRAND -> BrandAndOutroDesktopPanel(state, controller, onPickLogoFile)
                DesktopInspectorTab.PRO_FX -> DesktopProCreativeFxPanel(state, controller)
                DesktopInspectorTab.AUDIO -> AudioMixerDesktopPanel(state, controller, onImportAudio)
                DesktopInspectorTab.AI -> AiStudioDesktopPanel(state, controller)
                DesktopInspectorTab.COLOR -> ColorGradeDesktopPanel(state, controller)
                DesktopInspectorTab.TEXT -> TextOverlayDesktopPanel(state, controller)
                DesktopInspectorTab.MCP -> DesktopMcpAutomationPanel(state, controller, onCopyToClipboard)
                DesktopInspectorTab.MARKERS -> ChapterMarkersDesktopPanel(state, controller, onCopyToClipboard)
                DesktopInspectorTab.HISTORY -> HistoryDesktopPanel(state, controller)
                DesktopInspectorTab.EXPORT -> ExportDesktopPanel(state, controller, onPickExportDestination, onRevealInExplorer)
            }
        }
    }
}

@Composable
private fun ClipEditDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip
    if (clip == null) {
        Text(
            "Select a video clip on the timeline to trim, reverse, freeze frame, adjust speed, duplicate, or reorder.",
            style = MaterialTheme.typography.bodySmall,
            color = SilverMuted
        )
        return
    }

    Text(clip.displayName, style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    Text(
        buildString {
            append("${clip.width}x${clip.height}  •  ${formatSharedTimecode(clip.durationMs)}")
            if (clip.isReversed) append("  •  REVERSED")
            if (clip.isFreezeFrame) append("  •  FREEZE")
        },
        style = MaterialTheme.typography.bodySmall,
        color = CinemaAmber
    )

    // Quick Creator Actions: Reverse + Freeze Frame + Duplicate
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        val revActive = clip.isReversed
        OutlinedButton(
            onClick = { controller.toggleReverseSelected() },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                Icons.Default.Replay,
                contentDescription = "Reverse Clip",
                tint = if (revActive) CinemaAmber else ChalkWhite,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                if (revActive) "Reversed" else "Reverse",
                color = if (revActive) CinemaAmber else ChalkWhite,
                style = MaterialTheme.typography.labelSmall
            )
        }
        OutlinedButton(
            onClick = { controller.insertFreezeFrameAtPlayhead() },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = "Freeze Frame", tint = TrackVideoBlue, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Freeze", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(
            onClick = { controller.duplicateSelected() },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Clip", tint = TrackOverlayEmerald, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Copy", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
    }

    HorizontalDivider(color = BorderHairline)

    Text("Trim In: ${formatSharedTimecode(clip.trimStartMs)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    Slider(
        value = clip.trimStartMs.toFloat(),
        onValueChange = { controller.trimSelectedVideo(it.toLong(), clip.trimEndMs) },
        valueRange = 0f..(clip.trimEndMs - 200L).coerceAtLeast(100L).toFloat(),
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )

    Text("Trim Out: ${formatSharedTimecode(clip.trimEndMs)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    Slider(
        value = clip.trimEndMs.toFloat(),
        onValueChange = { controller.trimSelectedVideo(clip.trimStartMs, it.toLong()) },
        valueRange = (clip.trimStartMs + 200L).coerceAtMost(clip.sourceDurationMs).toFloat()..clip.sourceDurationMs.coerceAtLeast(250L).toFloat(),
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )

    HorizontalDivider(color = BorderHairline)

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.Speed, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
        Text("Playback Speed: ${String.format("%.2fx", clip.safeSpeed)}", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
            val active = abs(clip.safeSpeed - spd) < 0.05f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) AmberContainer else ActiveRail)
                    .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateSelectedVideoSpeed(spd) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("${spd}x", style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
            }
        }
    }

    HorizontalDivider(color = BorderHairline)

    // Multi-Layer Video Track Assignment & PiP Transform Controls (V1 / V2 / V3…)
    Text("Video Track Layer (Video-on-Video)", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        val vCount = state.timeline.effectiveVideoTrackCount.coerceIn(2, 6)
        for (vIdx in 0 until vCount) {
            val active = clip.trackIndex == vIdx
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (active) AmberContainer else ActiveRail)
                    .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(6.dp))
                    .clickable {
                        val startForLayer = if (vIdx > 0 && clip.trackIndex == 0) state.playheadMs else null
                        val defaultScale = if (vIdx > 0 && clip.trackIndex == 0 && clip.scale >= 0.99f) 0.52f else null
                        controller.updateSelectedVideoLayerTransform(
                            trackIndex = vIdx,
                            timelineStartMs = startForLayer,
                            scale = defaultScale
                        )
                    }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("V${vIdx + 1}", style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
            }
        }
    }

    if (clip.isOverlayLayer) {
        val maxStart = maxOf(state.timeline.totalDurationMs, 30_000L).toFloat()
        Text("Overlay Start: ${formatSharedTimecode(clip.timelineStartMs)}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
        Slider(
            value = clip.timelineStartMs.toFloat().coerceIn(0f, maxStart),
            onValueChange = { controller.updateSelectedVideoLayerTransform(timelineStartMs = it.toLong()) },
            valueRange = 0f..maxStart,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )
    }

    // Transform & Keyframe Animation Controls (V1 Base Video AND V2+ Overlay Layers — Centered at 50%/50%)
    val clipRange = state.timeline.allVideoClipRanges().firstOrNull { it.clip.id == clip.id }
    val localMs = if (clipRange != null) (state.playheadMs - clipRange.startMs).coerceIn(0L, clip.durationMs) else 0L
    val liveTransform = com.lumacut.shared.SharedKeyframeEvaluator.evaluate(clip, localMs)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Transform & Keyframes (${clip.keyframes.size} ◆)", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(AmberContainer)
                .border(1.dp, CinemaAmber, RoundedCornerShape(6.dp))
                .clickable { controller.addOrUpdateKeyframeAtPlayhead() }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("desktop_inspector_add_keyframe")
        ) {
            Text("+ ◆ Keyframe", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
        }
    }

    Text("Scale: ${(liveTransform.scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = liveTransform.scale.coerceIn(0.15f, 2.5f),
        onValueChange = { controller.updateSelectedVideoLayerTransform(scale = it) },
        valueRange = 0.15f..2.5f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Rotation: ${liveTransform.rotationDeg.toInt()}°", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = liveTransform.rotationDeg.coerceIn(-180f, 180f),
        onValueChange = { controller.updateSelectedVideoLayerTransform(rotationDeg = it) },
        valueRange = -180f..180f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Horizontal Pos: ${(liveTransform.offsetXNorm * 100).toInt()}% (50% = Center)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = liveTransform.offsetXNorm.coerceIn(0f, 1f),
        onValueChange = { controller.updateSelectedVideoLayerTransform(offsetXNorm = it) },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Vertical Pos: ${(liveTransform.offsetYNorm * 100).toInt()}% (50% = Center)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = liveTransform.offsetYNorm.coerceIn(0f, 1f),
        onValueChange = { controller.updateSelectedVideoLayerTransform(offsetYNorm = it) },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Opacity: ${(liveTransform.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = liveTransform.opacity.coerceIn(0f, 1f),
        onValueChange = { controller.updateSelectedVideoLayerTransform(opacity = it) },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(
            Triple("Full", 1f, 0.5f to 0.5f),
            Triple("Top-R", 0.36f, 0.78f to 0.24f),
            Triple("Bot-R", 0.36f, 0.78f to 0.76f),
            Triple("Center", 0.55f, 0.5f to 0.5f)
        ).forEach { (label, sc, pos) ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                    .clickable {
                        controller.updateSelectedVideoLayerTransform(
                            scale = sc,
                            offsetXNorm = pos.first,
                            offsetYNorm = pos.second,
                            rotationDeg = 0f
                        )
                    }
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
            }
        }
    }

    HorizontalDivider(color = BorderHairline)

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { controller.reorderSelectedVideo(moveLeft = true) }, modifier = Modifier.weight(1f)) {
            Text("Move Left", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
        OutlinedButton(onClick = { controller.reorderSelectedVideo(moveLeft = false) }, modifier = Modifier.weight(1f)) {
            Text("Move Right", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = { controller.splitAtPlayhead() },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
            modifier = Modifier.weight(1f)
        ) {
            Text("Split (S)", color = OnAmber, style = MaterialTheme.typography.labelMedium)
        }
        OutlinedButton(onClick = { controller.deleteSelected() }, modifier = Modifier.weight(1f)) {
            Text("Ripple Del", color = ErrorCrimson, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun AudioMixerDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onImportAudio: () -> Unit
) {
    val allMuted = state.timeline.muteAllImportedVideos
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (allMuted) ErrorCrimson.copy(alpha = 0.16f) else ActiveRail)
            .border(1.dp, if (allMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text("Mute All Clips", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
            Text(
                text = if (allMuted) {
                    "Silences all ${state.timeline.videoClips.size} video clips & future imports. ${state.timeline.audioClips.size} music track(s) stay active."
                } else {
                    "Globally mute imported video audio while keeping background music & voiceovers active."
                },
                style = MaterialTheme.typography.bodySmall,
                color = SilverMuted
            )
        }
        Switch(
            checked = allMuted,
            onCheckedChange = { controller.toggleMuteAllImportedVideos() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = ChalkWhite,
                checkedTrackColor = ErrorCrimson,
                uncheckedThumbColor = SilverMuted,
                uncheckedTrackColor = StudioSlate
            )
        )
    }

    HorizontalDivider(color = BorderHairline)

    val selectedAudio = state.selectedAudioClip
    val selectedVideo = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip

    if (selectedAudio != null) {
        Text("Selected Music / Audio Track (A${selectedAudio.trackIndex + 1})", style = MaterialTheme.typography.labelLarge, color = TrackAudioRose)
        Text(selectedAudio.displayName, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
        Text("Audio Track Lane", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            val aCount = state.timeline.effectiveAudioTrackCount.coerceIn(2, 6)
            for (aIdx in 0 until aCount) {
                val active = selectedAudio.trackIndex == aIdx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) TrackAudioRose.copy(alpha = 0.25f) else ActiveRail)
                        .border(1.dp, if (active) TrackAudioRose else BorderHairline, RoundedCornerShape(6.dp))
                        .clickable { controller.moveSelectedAudioToTrack(aIdx) }
                        .padding(vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("A${aIdx + 1}", style = MaterialTheme.typography.labelSmall, color = if (active) TrackAudioRose else ChalkWhite)
                }
            }
        }
        Text("Volume: ${(selectedAudio.volume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedAudio.volume,
            onValueChange = { controller.updateSelectedAudioClip(volume = it) },
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(thumbColor = TrackAudioRose, activeTrackColor = TrackAudioRose)
        )
        Text("Fade In: ${String.format("%.1fs", selectedAudio.fadeInMs / 1000f)}", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedAudio.fadeInMs.toFloat(),
            onValueChange = { controller.updateSelectedAudioClip(fadeInMs = it.toLong()) },
            valueRange = 0f..5000f,
            colors = SliderDefaults.colors(thumbColor = TrackAudioRose, activeTrackColor = TrackAudioRose)
        )
        Text("Fade Out: ${String.format("%.1fs", selectedAudio.fadeOutMs / 1000f)}", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedAudio.fadeOutMs.toFloat(),
            onValueChange = { controller.updateSelectedAudioClip(fadeOutMs = it.toLong()) },
            valueRange = 0f..5000f,
            colors = SliderDefaults.colors(thumbColor = TrackAudioRose, activeTrackColor = TrackAudioRose)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mute This Track", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Switch(
                checked = selectedAudio.isMuted,
                onCheckedChange = { controller.updateSelectedAudioClip(isMuted = it) }
            )
        }
    } else if (selectedVideo != null) {
        Text("Selected Video Clip Audio", style = MaterialTheme.typography.labelLarge, color = TrackVideoBlue)
        Text(selectedVideo.displayName, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
        Text("Volume: ${(selectedVideo.volume * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedVideo.volume,
            onValueChange = { controller.updateSelectedVideoAudio(volume = it) },
            valueRange = 0f..2f,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )
        Text("Audio Fade In: ${String.format("%.1fs", selectedVideo.fadeInMs / 1000f)}", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedVideo.fadeInMs.toFloat(),
            onValueChange = { controller.updateSelectedVideoAudio(fadeInMs = it.toLong()) },
            valueRange = 0f..4000f,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )
        Text("Audio Fade Out: ${String.format("%.1fs", selectedVideo.fadeOutMs / 1000f)}", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        Slider(
            value = selectedVideo.fadeOutMs.toFloat(),
            onValueChange = { controller.updateSelectedVideoAudio(fadeOutMs = it.toLong()) },
            valueRange = 0f..4000f,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Mute This Video Clip", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Switch(
                checked = selectedVideo.isMuted || allMuted,
                onCheckedChange = { controller.updateSelectedVideoAudio(isMuted = it) }
            )
        }
    } else {
        Text("Import a video clip or audio track to adjust per-clip volume and fades.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
    }

    Spacer(modifier = Modifier.height(4.dp))
    OutlinedButton(
        onClick = onImportAudio,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp)
    ) {
        Icon(Icons.Default.LibraryMusic, contentDescription = null, tint = TrackAudioRose, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Add Background Music / Voiceover", color = ChalkWhite)
    }

    HorizontalDivider(color = BorderHairline)
    DesktopVoiceProControls(state, controller)
}

@Composable
private fun AiStudioDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    val creds = state.aiCredentials
    var selectedLang by remember { mutableStateOf("Auto-Detect") }
    var captionMode by remember { mutableStateOf(SharedCaptionOutputMode.ROMANIZED_ENGLISH) }
    var ttsScript by remember { mutableStateOf("") }
    var ttsSpeed by remember { mutableStateOf(1.0f) }

    val ttsProvider = creds.activeTtsProvider
    val voices = remember(ttsProvider) { DesktopAiServices.voicesByProvider[ttsProvider].orEmpty() }
    var selectedVoiceId by remember(ttsProvider) { mutableStateOf(voices.firstOrNull()?.id.orEmpty()) }

    // Header + Quick Open AI Keys button
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(17.dp))
            Text("AI Captions & TTS", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ActiveRail)
                .border(1.dp, CinemaAmber.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                .clickable { controller.openSettings(DesktopSettingsSection.AI_KEYS) }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("desktop_inspector_open_ai_keys")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.Key, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(12.dp))
                Text("API Keys", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
            }
        }
    }

    if (!state.aiStatusMessage.isNullOrBlank()) {
        Text(state.aiStatusMessage, style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
    }
    if (!state.aiErrorMessage.isNullOrBlank()) {
        Text(state.aiErrorMessage, style = MaterialTheme.typography.labelSmall, color = ErrorCrimson)
    }

    // 0. 100% Local Offline Auto-Captions Card (Zero Cloud Uploads)
    Button(
        onClick = { controller.generateLocalOfflineAutoCaptions(selectedLang) },
        enabled = !state.isGeneratingCaptions && state.timeline.videoClips.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = TrackOverlayEmerald, contentColor = ObsidianBg),
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().height(36.dp).testTag("desktop_local_offline_captions_button")
    ) {
        Icon(Icons.Default.Subtitles, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("100% Local Offline Auto-Captions", style = MaterialTheme.typography.labelMedium, color = ObsidianBg)
    }

    // 1. Multilingual Auto-Captions Section
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Subtitles, contentDescription = null, tint = TrackOverlayEmerald, modifier = Modifier.size(16.dp))
            Text("Multilingual Auto-Captions", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
        }

        // Caption Engine Toggle (Gemini / OpenAI)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(SharedAiProvider.GEMINI, SharedAiProvider.OPENAI).forEach { p ->
                val picked = creds.activeCaptionProvider == p
                val hasKey = creds.hasKeyFor(p)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (picked) AmberContainer else ActiveRail)
                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.setActiveCaptionProvider(p) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hasKey) "${p.shortBadge} ✓" else p.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (picked) CinemaAmber else ChalkWhite
                    )
                }
            }
        }

        Text("Spoken Audio Language", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            SharedAiLanguages.all.forEach { lang ->
                val picked = selectedLang == lang.displayName
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (picked) AmberContainer else ActiveRail)
                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(6.dp))
                        .clickable { selectedLang = lang.displayName }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (lang.isoCode == null) "Auto" else "${lang.displayName} (${lang.nativeLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (picked) CinemaAmber else ChalkWhite
                    )
                }
            }
        }

        Text("Caption Output Style", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            SharedCaptionOutputMode.entries.forEach { mode ->
                val picked = captionMode == mode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (picked) TrackOverlayEmerald.copy(alpha = 0.16f) else ActiveRail)
                        .border(1.dp, if (picked) TrackOverlayEmerald else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { captionMode = mode }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("desktop_caption_mode_${mode.name.lowercase()}")
                ) {
                    Text(mode.shortLabel, style = MaterialTheme.typography.labelMedium, color = if (picked) TrackOverlayEmerald else ChalkWhite)
                    Text(mode.description, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
            }
        }

        Button(
            enabled = !state.isGeneratingCaptions && state.timeline.videoClips.isNotEmpty(),
            onClick = { controller.generateAiAutoCaptions(selectedLang, captionMode) },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
            modifier = Modifier.fillMaxWidth().height(38.dp).testTag("desktop_generate_captions_btn")
        ) {
            if (state.isGeneratingCaptions) {
                CircularProgressIndicator(color = OnAmber, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Transcribing…", style = MaterialTheme.typography.labelMedium)
            } else {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate Captions to T1", style = MaterialTheme.typography.labelMedium)
            }
        }
    }

    // 2. Neural AI Text-to-Speech Section
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = TrackAudioRose, modifier = Modifier.size(16.dp))
            Text("AI Text-to-Speech (Any Language)", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
            SharedAiProvider.entries.forEach { p ->
                val picked = ttsProvider == p
                val hasKey = creds.hasKeyFor(p)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (picked) AmberContainer else ActiveRail)
                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.setActiveTtsProvider(p) }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hasKey) "${p.shortBadge} ✓" else p.shortBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (picked) CinemaAmber else ChalkWhite
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            voices.forEach { voice ->
                val picked = selectedVoiceId == voice.id
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (picked) TrackAudioRose.copy(alpha = 0.2f) else ActiveRail)
                        .border(1.dp, if (picked) TrackAudioRose else BorderHairline, RoundedCornerShape(6.dp))
                        .clickable { selectedVoiceId = voice.id }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(voice.label, style = MaterialTheme.typography.labelSmall, color = if (picked) TrackAudioRose else ChalkWhite)
                }
            }
        }

        OutlinedTextField(
            value = ttsScript,
            onValueChange = { ttsScript = it },
            label = { Text("Narration script (Hindi, Telugu, English…)", color = SilverMuted) },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ChalkWhite,
                unfocusedTextColor = ChalkWhite,
                focusedBorderColor = CinemaAmber,
                unfocusedBorderColor = BorderHairline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
                .testTag("desktop_tts_script_input")
        )

        Text("Voice Speed: ${String.format("%.2fx", ttsSpeed)}", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Slider(
            value = ttsSpeed,
            onValueChange = { ttsSpeed = it },
            valueRange = 0.75f..1.4f,
            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
        )

        Button(
            enabled = !state.isGeneratingTts && ttsScript.isNotBlank(),
            onClick = { controller.generateAiTtsVoiceover(ttsScript, selectedVoiceId, ttsSpeed) },
            colors = ButtonDefaults.buttonColors(containerColor = TrackAudioRose, contentColor = ChalkWhite),
            modifier = Modifier.fillMaxWidth().height(38.dp).testTag("desktop_generate_tts_btn")
        ) {
            if (state.isGeneratingTts) {
                CircularProgressIndicator(color = ChalkWhite, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Synthesizing…", style = MaterialTheme.typography.labelMedium)
            } else {
                Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate Voiceover to A1", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ColorGradeDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip
    if (clip == null) {
        Text("Select a video clip to apply cinematic color presets and brightness/contrast/saturation.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        return
    }
    val grade = clip.colorGrade
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.Palette, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(18.dp))
        Text("Color Grade • ${clip.displayName}", style = MaterialTheme.typography.titleSmall, color = ChalkWhite, maxLines = 1)
    }

    Text("Filter Presets", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    val presets = SharedFilterPreset.entries
    presets.chunked(2).forEach { rowPresets ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            rowPresets.forEach { preset ->
                val active = grade.preset == preset
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) AmberContainer else ActiveRail)
                        .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                        .clickable {
                            controller.updateSelectedColorGrade(
                                SharedColorGrade(
                                    preset = preset,
                                    brightness = preset.defaultBrightness,
                                    contrast = preset.defaultContrast,
                                    saturation = preset.defaultSaturation
                                )
                            )
                        }
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(preset.label, style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
                }
            }
            if (rowPresets.size == 1) Spacer(modifier = Modifier.weight(1f))
        }
    }

    HorizontalDivider(color = BorderHairline)

    Text("Brightness: ${String.format("%+.2f", grade.brightness)}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = grade.brightness,
        onValueChange = { controller.updateSelectedColorGrade(grade.copy(brightness = it)) },
        valueRange = -0.45f..0.45f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Contrast: ${String.format("%.2f", grade.contrast)}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = grade.contrast,
        onValueChange = { controller.updateSelectedColorGrade(grade.copy(contrast = it)) },
        valueRange = 0.5f..1.8f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )
    Text("Saturation: ${String.format("%.2f", grade.saturation)}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    Slider(
        value = grade.saturation,
        onValueChange = { controller.updateSelectedColorGrade(grade.copy(saturation = it)) },
        valueRange = 0f..2f,
        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber)
    )

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { controller.updateSelectedColorGrade(SharedColorGrade()) },
            modifier = Modifier.weight(1f)
        ) {
            Text("Reset", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
        }
        Button(
            onClick = { controller.applySelectedColorToAll() },
            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
            modifier = Modifier.weight(1f)
        ) {
            Text("Apply All", color = OnAmber, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TextOverlayDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    var draftText by remember { mutableStateOf("Lower Third Title") }
    var draftPos by remember { mutableStateOf(SharedTextPosition.LOWER_THIRD) }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.TextFields, contentDescription = null, tint = TrackOverlayEmerald, modifier = Modifier.size(18.dp))
        Text("Text & Title Overlays (T1)", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    }

    OutlinedTextField(
        value = draftText,
        onValueChange = { draftText = it },
        label = { Text("New Title Text", color = SilverMuted) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ChalkWhite,
            unfocusedTextColor = ChalkWhite,
            focusedBorderColor = CinemaAmber,
            unfocusedBorderColor = BorderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
    )

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        SharedTextPosition.entries.forEach { pos ->
            val active = draftPos == pos
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (active) AmberContainer else ActiveRail)
                    .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { draftPos = pos }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(pos.label, style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
            }
        }
    }

    Button(
        onClick = {
            controller.addTextOverlay(
                text = draftText.ifBlank { "Title" },
                position = draftPos
            )
        },
        colors = ButtonDefaults.buttonColors(containerColor = TrackOverlayEmerald, contentColor = ObsidianBg),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Add Title at ${formatSharedTimecode(state.playheadMs)}", color = ObsidianBg, style = MaterialTheme.typography.labelLarge)
    }

    val selected = state.selectedTextOverlay
    if (selected != null) {
        HorizontalDivider(color = BorderHairline)
        Text("Editing Selected Title", style = MaterialTheme.typography.labelLarge, color = TrackOverlayEmerald)

        OutlinedTextField(
            value = selected.text,
            onValueChange = { newText -> controller.updateSelectedTextOverlay { it.copy(text = newText) } },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ChalkWhite,
                unfocusedTextColor = ChalkWhite,
                focusedBorderColor = TrackOverlayEmerald,
                unfocusedBorderColor = BorderHairline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            SharedTextPosition.entries.forEach { pos ->
                val active = selected.position == pos
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) AmberContainer else ActiveRail)
                        .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.updateSelectedTextOverlay { it.copy(position = pos) } }
                        .padding(vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(pos.label, style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
                }
            }
        }

        Text("Color", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("#FFFFFF", "#F59E0B", "#34D399", "#38BDF8", "#FB7185", "#111827").forEach { hex ->
                val swatchColor = parseHexColor(hex)
                val isSelected = selected.colorHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(if (isSelected) 2.5.dp else 1.dp, if (isSelected) CinemaAmber else BorderHairline, CircleShape)
                        .clickable { controller.updateSelectedTextOverlay { it.copy(colorHex = hex) } }
                )
            }
        }

        Text("Font Size: ${selected.fontSizeSp}sp", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Slider(
            value = selected.fontSizeSp.toFloat(),
            onValueChange = { sz -> controller.updateSelectedTextOverlay { it.copy(fontSizeSp = sz.toInt()) } },
            valueRange = 20f..84f,
            colors = SliderDefaults.colors(thumbColor = TrackOverlayEmerald, activeTrackColor = TrackOverlayEmerald)
        )

        Text("Duration: ${formatSharedTimecode(selected.durationMs)}", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Slider(
            value = selected.durationMs.toFloat(),
            onValueChange = { dur -> controller.updateSelectedTextOverlay { it.copy(durationMs = dur.toLong()) } },
            valueRange = 500f..15000f,
            colors = SliderDefaults.colors(thumbColor = TrackOverlayEmerald, activeTrackColor = TrackOverlayEmerald)
        )

        OutlinedButton(onClick = { controller.deleteSelected() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Remove Title", color = ErrorCrimson)
        }
    }

    HorizontalDivider(color = BorderHairline)
    DesktopShapesAndMultilingualSection(state, controller)
}

@Composable
private fun ChapterMarkersDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onCopyToClipboard: (String, String) -> Unit
) {
    var markerTitle by remember { mutableStateOf("") }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(18.dp))
        Text("Chapter Markers (G / [ / ])", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    }

    OutlinedTextField(
        value = markerTitle,
        onValueChange = { markerTitle = it },
        label = { Text("Chapter Name", color = SilverMuted) },
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = ChalkWhite,
            unfocusedTextColor = ChalkWhite,
            focusedBorderColor = CinemaAmber,
            unfocusedBorderColor = BorderHairline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
    )

    Button(
        onClick = {
            val label = markerTitle.trim().ifBlank { "Chapter ${state.timeline.chapterMarkers.size + 1}" }
            controller.addChapterMarker(label)
            markerTitle = ""
        },
        colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text("Drop Marker at ${formatSharedTimecode(state.playheadMs)}", color = OnAmber, style = MaterialTheme.typography.labelLarge)
    }

    val sorted = state.timeline.chapterMarkers.sortedBy { it.timeMs }
    if (sorted.isEmpty()) {
        Text(
            "Press G anywhere on the timeline to drop chapter markers and generate YouTube timestamps.",
            style = MaterialTheme.typography.bodySmall,
            color = SilverMuted
        )
    } else {
        sorted.forEach { marker ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { controller.scrubTo(marker.timeMs, allowSnap = false) }
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(marker.title, style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                    Text(formatSharedTimecode(marker.timeMs), style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
                IconButton(onClick = { controller.deleteChapterMarker(marker.id) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Marker", tint = ErrorCrimson, modifier = Modifier.size(16.dp))
                }
            }
        }

        HorizontalDivider(color = BorderHairline)
        val youtubeText = state.timeline.exportYouTubeChaptersText()
        Text("YouTube Chapters Preview", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            Text(youtubeText, style = MaterialTheme.typography.bodySmall, color = ChalkWhite)
        }
        OutlinedButton(
            onClick = { onCopyToClipboard(youtubeText, "Copied YouTube chapters to clipboard") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Copy YouTube Chapters", color = ChalkWhite)
        }
    }
}

@Composable
private fun HistoryDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { controller.undo() }, enabled = state.canUndo, modifier = Modifier.weight(1f)) {
            Text("Undo", color = if (state.canUndo) ChalkWhite else SlateDim)
        }
        OutlinedButton(onClick = { controller.redo() }, enabled = state.canRedo, modifier = Modifier.weight(1f)) {
            Text("Redo", color = if (state.canRedo) ChalkWhite else SlateDim)
        }
    }

    if (state.history.isEmpty()) {
        Text("Every edit is recorded here for instant Undo/Redo or time-travel jumps.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
    } else {
        state.history.forEachIndexed { idx, entry ->
            val isCurrent = idx == state.historyCursor
            val isFuture = idx > state.historyCursor
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isCurrent) AmberContainer else ActiveRail)
                    .border(1.dp, if (isCurrent) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { controller.jumpToHistory(idx) }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${idx + 1}. ${entry.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isCurrent -> CinemaAmber
                        isFuture -> SlateDim
                        else -> ChalkWhite
                    }
                )
                if (isCurrent) {
                    Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
            }
        }
    }
}

@Composable
private fun ExportDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickExportDestination: () -> Unit,
    onRevealInExplorer: (File) -> Unit
) {
    var showSavePresetRow by remember { mutableStateOf(false) }
    var customPresetName by remember { mutableStateOf("") }

    Text("Export Video (${state.exportCodec.label})", style = MaterialTheme.typography.titleSmall, color = ChalkWhite)
    Text(
        "${state.effectiveExportWidth}×${state.exportResolutionHeight} · ${state.exportFps}fps · ${state.timeline.aspectRatio.label} · ${formatSharedTimecode(state.timeline.videoDurationMs)}",
        style = MaterialTheme.typography.bodySmall,
        color = SilverMuted
    )

    // Saveable Export Presets (Instagram Reel, YouTube 4K, TikTok/Shorts + Custom Saved)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Export Presets", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ActiveRail)
                .border(1.dp, CinemaAmber.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                .clickable { showSavePresetRow = !showSavePresetRow }
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag("desktop_save_export_preset_toggle")
        ) {
            Text(
                text = if (showSavePresetRow) "Cancel" else "+ Save Preset",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber
            )
        }
    }

    if (showSavePresetRow) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = customPresetName,
                onValueChange = { customPresetName = it },
                placeholder = { Text("e.g. Client 4K Master", color = SlateDim, style = MaterialTheme.typography.labelSmall) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite,
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline
                ),
                modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
                    .testTag("desktop_custom_preset_name_input")
            )
            Button(
                onClick = {
                    if (customPresetName.isNotBlank()) {
                        controller.saveCurrentAsExportPreset(customPresetName)
                        customPresetName = ""
                        showSavePresetRow = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                modifier = Modifier.testTag("desktop_save_export_preset_confirm")
            ) {
                Text("Save", style = MaterialTheme.typography.labelSmall, color = OnAmber)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        state.allExportPresets.forEach { preset ->
            val selected = state.activeExportPresetId == preset.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) AmberContainer else ObsidianBg)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { controller.applyExportPreset(preset) }
                    .padding(horizontal = 9.dp, vertical = 7.dp)
                    .testTag("desktop_export_preset_${preset.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) CinemaAmber else ChalkWhite
                    )
                    Text(
                        text = "${preset.summaryLabel} · ${preset.aspectRatio.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                if (!preset.isBuiltIn) {
                    IconButton(
                        onClick = { controller.deleteCustomExportPreset(preset.id) },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Preset", tint = ErrorCrimson, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }

    HorizontalDivider(color = BorderHairline)

    Text("Video Codec (H.264 / HEVC / AV1)", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        com.lumacut.shared.SharedExportCodec.entries.forEach { codec ->
            val selected = state.exportCodec == codec
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AmberContainer else ActiveRail)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateExportSettings(codec = codec) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(codec.name, style = MaterialTheme.typography.labelSmall, color = if (selected) CinemaAmber else ChalkWhite)
            }
        }
    }

    Text("Resolution (up to 4K Ultra HD)", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(720 to "720p", 1080 to "1080p", 1440 to "2K", 2160 to "4K").forEach { (h, label) ->
            val selected = state.exportResolutionHeight == h
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AmberContainer else ActiveRail)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateExportSettings(height = h) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) CinemaAmber else ChalkWhite)
            }
        }
    }

    Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(24, 30, 60).forEach { fps ->
            val selected = state.exportFps == fps
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (selected) AmberContainer else ActiveRail)
                    .border(1.dp, if (selected) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                    .clickable { controller.updateExportSettings(fps = fps) }
                    .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("$fps fps", style = MaterialTheme.typography.labelSmall, color = if (selected) CinemaAmber else ChalkWhite)
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("10-bit Color (HEVC / AV1)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
        Switch(
            checked = state.exportTenBit && state.exportCodec.supports10Bit,
            enabled = state.exportCodec.supports10Bit,
            onCheckedChange = { controller.updateExportSettings(tenBit = it) }
        )
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Hardware GPU Encoder (NVENC)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
        Switch(
            checked = state.exportPreferHw,
            onCheckedChange = { controller.updateExportSettings(preferHw = it) }
        )
    }

    HorizontalDivider(color = BorderHairline)

    when (val ex = state.exportState) {
        DesktopExportState.Idle -> {
            Button(
                onClick = onPickExportDestination,
                enabled = state.timeline.videoClips.isNotEmpty() && state.ffmpegAvailability.isAvailable,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                shape = RoundedCornerShape(9.dp),
                modifier = Modifier.fillMaxWidth().height(42.dp)
            ) {
                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Choose Output & Render MP4", color = OnAmber, style = MaterialTheme.typography.labelLarge)
            }
        }
        is DesktopExportState.Exporting -> {
            Text(ex.status, style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
            LinearProgressIndicator(
                progress = { ex.progress.coerceIn(0f, 1f) },
                color = CinemaAmber,
                trackColor = ActiveRail,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
            )
            OutlinedButton(onClick = { controller.cancelExport() }, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel Export", color = ErrorCrimson)
            }
        }
        is DesktopExportState.Success -> {
            Text("Export Complete!", style = MaterialTheme.typography.titleSmall, color = TrackOverlayEmerald)
            Text(ex.outputFile.absolutePath, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onRevealInExplorer(ex.outputFile) },
                    colors = ButtonDefaults.buttonColors(containerColor = TrackOverlayEmerald, contentColor = ObsidianBg),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Show Folder", color = ObsidianBg, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(onClick = onPickExportDestination, modifier = Modifier.weight(1f)) {
                    Text("Export Again", color = ChalkWhite, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        is DesktopExportState.Error -> {
            Text("Export Failed", style = MaterialTheme.typography.titleSmall, color = ErrorCrimson)
            Text(ex.message, style = MaterialTheme.typography.bodySmall, color = SilverMuted)
            Button(
                onClick = onPickExportDestination,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Retry Export", color = OnAmber)
            }
        }
    }
}

@Composable
fun ShortcutsCheatsheetModal(onDismiss: () -> Unit) {
    val grouped = remember { DesktopKeyEventHandler.cheatsheet.groupBy { it.category } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable { onDismiss() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(14.dp))
                .background(InspectorCharcoal)
                .border(1.dp, CinemaAmber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                .clickable(enabled = false) {}
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Keyboard, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(22.dp))
                    Text("LumaCut NLE Keyboard Shortcuts", style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = "Close Shortcuts", tint = SilverMuted)
                }
            }
            HorizontalDivider(color = BorderHairline)

            Column(
                modifier = Modifier
                    .height(420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                grouped.forEach { (category, specs) ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(category.uppercase(), style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                        specs.forEach { spec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(StudioSlate)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(spec.label, style = MaterialTheme.typography.bodySmall, color = ChalkWhite)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(ActiveRail)
                                        .border(1.dp, BorderHairline, RoundedCornerShape(5.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(spec.keys, style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

fun parseHexColor(hex: String, fallback: Color = Color.White): Color {
    val clean = hex.removePrefix("#").trim()
    val parsed = clean.toLongOrNull(16) ?: return fallback
    return when (clean.length) {
        6 -> Color((0xFF000000L or parsed).toInt())
        8 -> Color(parsed.toInt())
        else -> fallback
    }
}

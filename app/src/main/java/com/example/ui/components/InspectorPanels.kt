package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AddOnCategory
import com.example.data.AddOnPackCatalog
import com.example.data.TextStyleAddOnPreset
import com.example.media.CinemaSfxPreset
import com.example.media.FontResolver
import com.example.model.AspectRatio
import com.example.model.AudioExtensionPreset
import com.example.model.AudioSettings
import com.example.model.AudioVolumeKeyframe
import com.example.model.CanvasBackdrop
import com.example.model.CanvasBackdropMode
import com.example.model.CanvasGradientPreset
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
import com.example.model.FeatureHelpTopic
import com.example.model.FilterPreset
import com.example.model.MainClip
import com.example.model.OverlayBlendMode
import com.example.model.OverlayLayer
import com.example.model.SafeZoneOverlay
import com.example.model.StemIsolationMode
import com.example.model.StudioFont
import com.example.model.TextMotionPreset
import com.example.model.VoiceEffectPreset
import com.example.model.formatTimecode
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.TrackOverlayEmerald
import com.example.ui.theme.TrackVideoBlue
import kotlin.math.roundToInt

@Composable
fun InspectorHeader(
    title: String,
    onClose: () -> Unit,
    helpTopic: FeatureHelpTopic? = null,
    trailingAction: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (helpTopic != null) {
            FeatureHelpButton(topic = helpTopic)
            Spacer(modifier = Modifier.width(4.dp))
        }
        trailingAction?.invoke()
        IconButton(
            onClick = onClose,
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close inspector",
                tint = SilverMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun FilterInspector(
    currentPreset: FilterPreset,
    intensity: Float,
    liveClip: MainClip? = null,
    localTimelineMs: Long = 0L,
    installedPackIds: Set<String> = emptySet(),
    onOpenVisualGallery: () -> Unit = {},
    onOpenAddOnStore: (AddOnCategory) -> Unit = {},
    onSelectFilter: (FilterPreset, Float) -> Unit,
    onApplyAll: () -> Unit,
    onClose: () -> Unit
) {
    val liveFrame = rememberLiveClipFrameBitmap(clip = liveClip, localTimelineMs = localTimelineMs, maxDim = 220)

    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            InspectorHeader(
                title = "Cinema Filters",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.FILTERS,
                trailingAction = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onOpenVisualGallery,
                            modifier = Modifier.testTag("filter_open_visual_gallery_button")
                        ) {
                            Text("Gallery", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                        }
                        TextButton(
                            onClick = { onOpenAddOnStore(AddOnCategory.FILTERS) },
                            modifier = Modifier.testTag("filter_open_addons_button")
                        ) {
                            Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Packs", style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(onClick = onApplyAll) {
                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("All", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterPreset.entries.forEach { preset ->
                    val selected = preset == currentPreset
                    val isLocked = preset.requiredPackId != null && preset.requiredPackId !in installedPackIds
                    val thumbFilter = remember(preset) {
                        ColorMatrixEngine.toComposeColorFilter(preset, 1f, ColorAdjustments())
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(68.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (isLocked) {
                                    onOpenAddOnStore(AddOnCategory.FILTERS)
                                } else {
                                    onSelectFilter(preset, intensity)
                                }
                            }
                            .padding(vertical = 2.dp)
                            .testTag("filter_${preset.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 64.dp, height = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(preset.swatchHex).copy(alpha = if (isLocked) 0.45f else 1f),
                                            ObsidianBg
                                        )
                                    )
                                )
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (liveFrame != null) {
                                Image(
                                    bitmap = liveFrame,
                                    contentDescription = preset.displayName,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = thumbFilter,
                                    alpha = if (isLocked) 0.45f else 1f,
                                    modifier = Modifier.fillMaxWidth().height(52.dp)
                                )
                            }
                            when {
                                isLocked -> {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Download add-on pack",
                                        tint = ChalkWhite.copy(alpha = 0.9f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                selected -> {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(ObsidianBg.copy(alpha = 0.72f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = CinemaAmber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) CinemaAmber else SilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (currentPreset != FilterPreset.ORIGINAL) {
                StudioSliderRow(
                    label = "Intensity",
                    valueText = "${(intensity * 100).roundToInt()}%",
                    value = intensity,
                    range = 0f..1f,
                    onValueChange = { onSelectFilter(currentPreset, it) }
                )
            }
        }
    }
}

@Composable
fun AudioMixerInspector(
    trackLabel: String,
    settings: AudioSettings,
    clipLocalMs: Long = 0L,
    clipDurationMs: Long = 5000L,
    canExtractAudio: Boolean = false,
    isRecordingVoiceover: Boolean = false,
    voiceoverLevel: Float = 0f,
    voiceoverElapsedMs: Long = 0L,
    installedPackIds: Set<String> = emptySet(),
    isAudioTrack: Boolean = false,
    muteAllImportedVideos: Boolean = false,
    importedVideoCount: Int = 0,
    musicTrackCount: Int = 0,
    onToggleMuteAllVideos: () -> Unit = {},
    onOpenAddOnStore: (AddOnCategory) -> Unit = {},
    onToggleVoiceoverRecording: () -> Unit = {},
    onExtractAudio: () -> Unit = {},
    onPreviewSfx: (CinemaSfxPreset) -> Unit = {},
    onInsertSfx: (CinemaSfxPreset) -> Unit = {},
    onChange: (AudioSettings) -> Unit,
    onClose: () -> Unit
) {
    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 10.dp)
        ) {
            val effectiveClipMuted = settings.isMuted || (!isAudioTrack && muteAllImportedVideos)
            InspectorHeader(
                title = "Fairlight • $trackLabel",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.AUDIO_MIXER,
                trailingAction = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (settings.isSolo) AmberContainer else ActiveRail)
                                .border(1.dp, if (settings.isSolo) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                                .clickable { onChange(settings.copy(isSolo = !settings.isSolo)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("audio_solo_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "S",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (settings.isSolo) CinemaAmber else ChalkWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (effectiveClipMuted) ErrorCrimson.copy(alpha = 0.25f) else ActiveRail)
                                .border(1.dp, if (effectiveClipMuted) ErrorCrimson else BorderHairline, RoundedCornerShape(7.dp))
                                .clickable {
                                    val nextMuted = !effectiveClipMuted
                                    val nextVol = if (!nextMuted && settings.volume <= 0.005f) 1.0f else settings.volume
                                    onChange(settings.copy(isMuted = nextMuted, volume = nextVol))
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("audio_mute_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(
                                    imageVector = if (effectiveClipMuted) Icons.AutoMirrored.Filled.VolumeOff
                                    else Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = if (effectiveClipMuted) "Unmute clip" else "Mute clip",
                                    tint = if (effectiveClipMuted) ErrorCrimson else ChalkWhite,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "M",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (effectiveClipMuted) ErrorCrimson else ChalkWhite
                                )
                            }
                        }
                    }
                }
            )

            // Master 'Mute All Clips' Toggle Card (globally mutes imported video audio while preserving background music)
            val masterBgColor by animateColorAsState(
                targetValue = if (muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.16f) else ObsidianBg,
                label = "mute_all_clips_bg"
            )
            val masterBorderColor by animateColorAsState(
                targetValue = if (muteAllImportedVideos) ErrorCrimson else BorderHairline,
                label = "mute_all_clips_border"
            )
            val videoStatusText = when {
                importedVideoCount == 0 && muteAllImportedVideos -> "Future Videos • Auto-Muted"
                importedVideoCount == 0 -> "No Video Clips"
                importedVideoCount == 1 && muteAllImportedVideos -> "1 Video Clip • Muted"
                importedVideoCount == 1 -> "1 Video Clip • Active"
                muteAllImportedVideos -> "$importedVideoCount Video Clips • Muted"
                else -> "$importedVideoCount Video Clips • Active"
            }
            val musicStatusText = when (musicTrackCount) {
                0 -> "Music • Preserved"
                1 -> "1 Music Track • Active"
                else -> "$musicTrackCount Music Tracks • Active"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(masterBgColor)
                    .border(1.dp, masterBorderColor, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("mute_all_clips_master_card"),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleMuteAllVideos() }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.24f) else ActiveRail
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (muteAllImportedVideos) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute_all_clips_master),
                                tint = if (muteAllImportedVideos) ErrorCrimson else CinemaAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.audio_mixer_mute_all_clips_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (muteAllImportedVideos) ErrorCrimson else ChalkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(
                                            if (muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.28f) else AmberContainer
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.audio_mixer_master_badge),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (muteAllImportedVideos) ErrorCrimson else CinemaAmber
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.audio_mixer_mute_all_clips_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    FeatureHelpButton(topic = FeatureHelpTopic.MUTE_ALL_VIDEOS)
                    Switch(
                        checked = muteAllImportedVideos,
                        onCheckedChange = { onToggleMuteAllVideos() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ChalkWhite,
                            checkedTrackColor = ErrorCrimson,
                            uncheckedThumbColor = SilverMuted,
                            uncheckedTrackColor = ActiveRail
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mute_all_clips_master_toggle")
                    )
                }

                // Live Audio Bus Routing Indicators (Video Clips vs. Background Music)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (muteAllImportedVideos) ErrorCrimson.copy(alpha = 0.18f) else TrackVideoBlue.copy(alpha = 0.16f)
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Videocam,
                            contentDescription = null,
                            tint = if (muteAllImportedVideos) ErrorCrimson else TrackVideoBlue,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = videoStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (muteAllImportedVideos) ErrorCrimson else TrackVideoBlue
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(TrackOverlayEmerald.copy(alpha = 0.15f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MusicNote,
                            contentDescription = null,
                            tint = TrackOverlayEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = musicStatusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = TrackOverlayEmerald
                        )
                    }
                }
            }

            // Direct Voiceover Recording Strip onto Audio Track
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isRecordingVoiceover) ErrorCrimson.copy(alpha = 0.16f) else ObsidianBg)
                    .border(
                        1.dp,
                        if (isRecordingVoiceover) ErrorCrimson else BorderHairline,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onToggleVoiceoverRecording,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = if (isRecordingVoiceover) ErrorCrimson else CinemaAmber,
                        contentColor = if (isRecordingVoiceover) ChalkWhite else OnAmber
                    ),
                    modifier = Modifier.height(34.dp).testTag("voiceover_record_button")
                ) {
                    Icon(
                        imageVector = if (isRecordingVoiceover) Icons.Default.Stop else Icons.Default.Mic,
                        contentDescription = if (isRecordingVoiceover) "Stop voiceover" else "Record voiceover",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isRecordingVoiceover) "Stop VO" else "Voiceover",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRecordingVoiceover) "REC ${formatTimecode(voiceoverElapsedMs)}" else "Record live mic onto track",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isRecordingVoiceover) ErrorCrimson else SilverMuted
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(ActiveRail)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = if (isRecordingVoiceover) voiceoverLevel.coerceIn(0.05f, 1f) else 0f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(if (voiceoverLevel > 0.8f) ErrorCrimson else CinemaAmber)
                        )
                    }
                }

                if (canExtractAudio) {
                    FilledTonalButton(
                        onClick = onExtractAudio,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ActiveRail,
                            contentColor = ChalkWhite
                        ),
                        modifier = Modifier.height(34.dp).testTag("btn_extract_audio")
                    ) {
                        Icon(Icons.Default.AudioFile, contentDescription = "Extract audio", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Extract", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            StudioSliderRow(
                label = "Volume",
                valueText = "${(settings.volume * 100).roundToInt()}%",
                value = settings.volume,
                range = 0f..2.0f,
                onValueChange = { onChange(settings.copy(volume = it, isMuted = it <= 0.005f)) },
                testTag = "slider_audio_volume"
            )
            StudioSliderRow(
                label = "Fade In",
                valueText = String.format("%.1fs", settings.fadeInMs / 1000f),
                value = settings.fadeInMs.toFloat(),
                range = 0f..5000f,
                onValueChange = { onChange(settings.copy(fadeInMs = it.toLong())) },
                testTag = "slider_fade_in"
            )
            StudioSliderRow(
                label = "Fade Out",
                valueText = String.format("%.1fs", settings.fadeOutMs / 1000f),
                value = settings.fadeOutMs.toFloat(),
                range = 0f..5000f,
                onValueChange = { onChange(settings.copy(fadeOutMs = it.toLong())) },
                testTag = "slider_fade_out"
            )

            // Fairlight 3-Band EQ (Low 120Hz, Mid 1kHz, High 6kHz)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "7-Band Fairlight Parametric EQ",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber
                )
                if (settings.hasActiveEq) {
                    Text(
                        text = "Flat EQ",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ActiveRail)
                            .clickable {
                                onChange(
                                    settings.copy(
                                        eqLowDb = 0f, eqMidDb = 0f, eqHighDb = 0f,
                                        eq60HzDb = 0f, eq160HzDb = 0f, eq400HzDb = 0f,
                                        eq1kHzDb = 0f, eq2k8HzDb = 0f, eq6kHzDb = 0f, eq14kHzDb = 0f
                                    )
                                )
                            }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("audio_eq_reset_button")
                    )
                }
            }
            // 7 Instant Fairlight EQ Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val eqPresets = listOf(
                    "Flat" to floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
                    "Broadcast" to floatArrayOf(-3f, 2f, -2f, 1f, 4f, 3f, 2f),
                    "Podcast Warm" to floatArrayOf(2f, 4f, 1f, 0f, 3f, 1f, 2f),
                    "Cinema Bass" to floatArrayOf(7f, 4f, 0f, -1f, 1f, 2f, 3f),
                    "Crisp Voice" to floatArrayOf(-5f, -2f, 0f, 2f, 5f, 4f, 2f),
                    "Phone Lo-Fi" to floatArrayOf(-12f, -9f, 2f, 6f, 4f, -8f, -12f),
                    "Music Duck" to floatArrayOf(1f, 0f, -3f, -5f, -4f, 0f, 1f)
                )
                eqPresets.forEach { (label, g) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(ActiveRail)
                            .border(1.dp, BorderHairline, RoundedCornerShape(7.dp))
                            .clickable {
                                onChange(
                                    settings.copy(
                                        eq60HzDb = g[0], eq160HzDb = g[1], eq400HzDb = g[2],
                                        eq1kHzDb = g[3], eq2k8HzDb = g[4], eq6kHzDb = g[5], eq14kHzDb = g[6],
                                        eqLowDb = ((g[0] + g[1]) * 0.5f),
                                        eqMidDb = g[3],
                                        eqHighDb = ((g[5] + g[6]) * 0.5f)
                                    )
                                )
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("eq_preset_${label.lowercase().replace(' ', '_')}")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    }
                }
            }
            StudioSliderRow("60 Hz", String.format("%+.0fdB", settings.eq60HzDb), settings.eq60HzDb, -12f..12f, {
                val v = it.roundToInt().toFloat()
                onChange(settings.copy(eq60HzDb = v, eqLowDb = ((v + settings.eq160HzDb) * 0.5f)))
            }, "slider_eq_60hz")
            StudioSliderRow("160 Hz", String.format("%+.0fdB", settings.eq160HzDb), settings.eq160HzDb, -12f..12f, {
                val v = it.roundToInt().toFloat()
                onChange(settings.copy(eq160HzDb = v, eqLowDb = ((settings.eq60HzDb + v) * 0.5f)))
            }, "slider_eq_160hz")
            StudioSliderRow("400 Hz", String.format("%+.0fdB", settings.eq400HzDb), settings.eq400HzDb, -12f..12f, {
                onChange(settings.copy(eq400HzDb = it.roundToInt().toFloat()))
            }, "slider_eq_400hz")
            StudioSliderRow("1 kHz", String.format("%+.0fdB", settings.eq1kHzDb), settings.eq1kHzDb, -12f..12f, {
                val v = it.roundToInt().toFloat()
                onChange(settings.copy(eq1kHzDb = v, eqMidDb = v))
            }, "slider_eq_mid")
            StudioSliderRow("2.8 kHz", String.format("%+.0fdB", settings.eq2k8HzDb), settings.eq2k8HzDb, -12f..12f, {
                onChange(settings.copy(eq2k8HzDb = it.roundToInt().toFloat()))
            }, "slider_eq_2k8hz")
            StudioSliderRow("6 kHz", String.format("%+.0fdB", settings.eq6kHzDb), settings.eq6kHzDb, -12f..12f, {
                val v = it.roundToInt().toFloat()
                onChange(settings.copy(eq6kHzDb = v, eqHighDb = ((v + settings.eq14kHzDb) * 0.5f)))
            }, "slider_eq_high")
            StudioSliderRow("14 kHz", String.format("%+.0fdB", settings.eq14kHzDb), settings.eq14kHzDb, -12f..12f, {
                val v = it.roundToInt().toFloat()
                onChange(settings.copy(eq14kHzDb = v, eqHighDb = ((settings.eq6kHzDb + v) * 0.5f)))
            }, "slider_eq_14khz")

            Spacer(modifier = Modifier.height(6.dp))

            // Audio Pro DSP: Auto-Ducking, Voice Isolation & Noise Gate
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Duck Under Voice", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Text("Lowers music automatically when voice speaks", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                    Switch(
                        checked = settings.autoDuckMusic,
                        onCheckedChange = { onChange(settings.copy(autoDuckMusic = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAmber,
                            checkedTrackColor = CinemaAmber,
                            uncheckedThumbColor = SilverMuted,
                            uncheckedTrackColor = ActiveRail
                        ),
                        modifier = Modifier.testTag("switch_auto_duck")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Voice Isolation DSP", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Text("85Hz rumble filter + vocal clarity boost", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                    Switch(
                        checked = settings.voiceIsolation,
                        onCheckedChange = { onChange(settings.copy(voiceIsolation = it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAmber,
                            checkedTrackColor = CinemaAmber,
                            uncheckedThumbColor = SilverMuted,
                            uncheckedTrackColor = ActiveRail
                        ),
                        modifier = Modifier.testTag("switch_voice_isolation")
                    )
                }
            }

            StudioSliderRow(
                label = "Denoise",
                valueText = if (settings.denoiseStrength <= 0.02f) "Off" else "${(settings.denoiseStrength * 100).roundToInt()}%",
                value = settings.denoiseStrength,
                range = 0f..1f,
                onValueChange = { onChange(settings.copy(denoiseStrength = it)) },
                testTag = "slider_audio_denoise"
            )
            StudioSliderRow(
                label = "Noise Gate",
                valueText = if (settings.noiseGateDb <= -58f) "Off" else "${settings.noiseGateDb.roundToInt()}dB",
                value = settings.noiseGateDb,
                range = -60f..-12f,
                onValueChange = { onChange(settings.copy(noiseGateDb = it.roundToInt().toFloat())) },
                testTag = "slider_noise_gate"
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Voice Effects (Voice Changer DSP Presets)
            Text(
                text = "Voice Effects (${settings.voiceEffect.displayName})",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                VoiceEffectPreset.entries.forEach { effect ->
                    val picked = settings.voiceEffect == effect
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (picked) AmberContainer else ObsidianBg)
                            .border(
                                width = if (picked) 1.5.dp else 1.dp,
                                color = if (picked) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { onChange(settings.copy(voiceEffect = effect)) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("voice_fx_${effect.name.lowercase()}")
                    ) {
                        Text(
                            text = effect.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) CinemaAmber else ChalkWhite
                        )
                        Text(
                            text = effect.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Audio Extensions & Mastering DSP Plugins
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Audio Extensions (${settings.audioExtension.displayName})",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                FeatureHelpButton(
                    topic = FeatureHelpTopic.AUDIO_EXTENSIONS,
                    compact = true
                )
                if (settings.hasActiveAudioExtension) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(ActiveRail)
                            .clickable {
                                onChange(
                                    settings.copy(
                                        audioExtension = AudioExtensionPreset.NONE,
                                        extensionIntensity = 0.65f,
                                        reverbMix = 0f,
                                        bassBoostDb = 0f,
                                        compressorAmount = 0f,
                                        stereoWidth = 1f
                                    )
                                )
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("audio_ext_reset_button")
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AmberContainer)
                        .border(1.dp, CinemaAmber, RoundedCornerShape(6.dp))
                        .clickable { onOpenAddOnStore(AddOnCategory.AUDIO_EXTENSIONS) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                        .testTag("audio_ext_get_packs_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Extension,
                        contentDescription = null,
                        tint = CinemaAmber,
                        modifier = Modifier.size(12.dp)
                    )
                    Text("Get Packs", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                AudioExtensionPreset.entries.forEach { ext ->
                    val picked = settings.audioExtension == ext
                    val isLocked = ext.requiredPackId != null && ext.requiredPackId !in installedPackIds
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (picked) AmberContainer else ObsidianBg)
                            .border(
                                width = if (picked) 1.5.dp else 1.dp,
                                color = if (picked) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable {
                                if (isLocked) {
                                    onOpenAddOnStore(AddOnCategory.AUDIO_EXTENSIONS)
                                } else {
                                    onChange(settings.copy(audioExtension = ext))
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("audio_ext_${ext.name.lowercase()}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Requires add-on pack",
                                    tint = SilverMuted,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                            Text(
                                text = ext.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    picked -> CinemaAmber
                                    isLocked -> SilverMuted
                                    else -> ChalkWhite
                                }
                            )
                        }
                        Text(
                            text = if (isLocked) "Add-On • ${ext.subtitle}" else ext.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                }
            }
            if (settings.audioExtension != AudioExtensionPreset.NONE) {
                StudioSliderRow(
                    label = "Ext. Mix",
                    valueText = "${(settings.extensionIntensity * 100).roundToInt()}%",
                    value = settings.extensionIntensity,
                    range = 0f..1f,
                    onValueChange = { onChange(settings.copy(extensionIntensity = it)) },
                    testTag = "slider_audio_ext_intensity"
                )
            }
            StudioSliderRow(
                label = "Bass Boost",
                valueText = if (settings.bassBoostDb <= 0.1f) "Off" else "+${settings.bassBoostDb.roundToInt()}dB",
                value = settings.bassBoostDb,
                range = 0f..12f,
                onValueChange = { onChange(settings.copy(bassBoostDb = it)) },
                testTag = "slider_audio_bass_boost"
            )
            StudioSliderRow(
                label = "Compressor",
                valueText = if (settings.compressorAmount <= 0.02f) "Off" else "${(settings.compressorAmount * 100).roundToInt()}%",
                value = settings.compressorAmount,
                range = 0f..1f,
                onValueChange = { onChange(settings.copy(compressorAmount = it)) },
                testTag = "slider_audio_compressor"
            )
            StudioSliderRow(
                label = "Reverb",
                valueText = if (settings.reverbMix <= 0.02f) "Off" else "${(settings.reverbMix * 100).roundToInt()}%",
                value = settings.reverbMix,
                range = 0f..1f,
                onValueChange = { onChange(settings.copy(reverbMix = it)) },
                testTag = "slider_audio_reverb"
            )
            StudioSliderRow(
                label = "Stereo Width",
                valueText = "${(settings.stereoWidth * 100).roundToInt()}%",
                value = settings.stereoWidth,
                range = 0f..2f,
                onValueChange = { onChange(settings.copy(stereoWidth = it)) },
                testTag = "slider_audio_stereo_width"
            )
            StudioSliderRow(
                label = "Stereo Pan",
                valueText = when {
                    settings.stereoPan < -0.05f -> "L${(-settings.stereoPan * 100).roundToInt()}"
                    settings.stereoPan > 0.05f -> "R${(settings.stereoPan * 100).roundToInt()}"
                    else -> "Center"
                },
                value = settings.stereoPan,
                range = -1f..1f,
                onValueChange = { onChange(settings.copy(stereoPan = it)) },
                testTag = "slider_audio_pan"
            )
            StudioSliderRow(
                label = "HPF Cut",
                valueText = if (settings.highPassHz <= 24f) "Off" else "${settings.highPassHz.roundToInt()}Hz",
                value = settings.highPassHz,
                range = 20f..250f,
                onValueChange = { onChange(settings.copy(highPassHz = it.roundToInt().toFloat())) },
                testTag = "slider_audio_hpf"
            )
            StudioSliderRow(
                label = "LPF Silk",
                valueText = if (settings.lowPassHz >= 19_500f) "Off" else "${(settings.lowPassHz / 1000f).roundToInt()}kHz",
                value = settings.lowPassHz,
                range = 2000f..20000f,
                onValueChange = { onChange(settings.copy(lowPassHz = it.roundToInt().toFloat())) },
                testTag = "slider_audio_lpf"
            )
            StudioSliderRow(
                label = "De-Esser",
                valueText = if (settings.deEsserAmount <= 0.02f) "Off" else "${(settings.deEsserAmount * 100).roundToInt()}%",
                value = settings.deEsserAmount,
                range = 0f..1f,
                onValueChange = { onChange(settings.copy(deEsserAmount = it)) },
                testTag = "slider_audio_deesser"
            )
            StudioSliderRow(
                label = "Comp Atk",
                valueText = "${settings.compAttackMs.roundToInt()}ms",
                value = settings.compAttackMs,
                range = 1f..100f,
                onValueChange = { onChange(settings.copy(compAttackMs = it.roundToInt().toFloat())) },
                testTag = "slider_audio_comp_attack"
            )
            StudioSliderRow(
                label = "Comp Rel",
                valueText = "${settings.compReleaseMs.roundToInt()}ms",
                value = settings.compReleaseMs,
                range = 30f..600f,
                onValueChange = { onChange(settings.copy(compReleaseMs = it.roundToInt().toFloat())) },
                testTag = "slider_audio_comp_release"
            )
            StudioSliderRow(
                label = "Makeup",
                valueText = "+${settings.compMakeupDb.roundToInt()}dB",
                value = settings.compMakeupDb,
                range = 0f..12f,
                onValueChange = { onChange(settings.copy(compMakeupDb = it.roundToInt().toFloat())) },
                testTag = "slider_audio_comp_makeup"
            )
            StudioSliderRow(
                label = "Echo Delay",
                valueText = if (settings.echoDelayMs < 15f) "Off" else "${settings.echoDelayMs.roundToInt()}ms",
                value = settings.echoDelayMs,
                range = 0f..600f,
                onValueChange = { onChange(settings.copy(echoDelayMs = it.roundToInt().toFloat())) },
                testTag = "slider_audio_echo_delay"
            )
            StudioSliderRow(
                label = "Duck Depth",
                valueText = "${settings.autoDuckDepthDb.roundToInt()}dB",
                value = settings.autoDuckDepthDb,
                range = -24f..-3f,
                onValueChange = { onChange(settings.copy(autoDuckDepthDb = it.roundToInt().toFloat())) },
                testTag = "slider_audio_duck_depth"
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Brickwall Limiter + Loudness Targets (-14 / -16 / -23 / -9 LUFS) + Vocal/Music Stem Separation + Volume Keyframe Curve
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Brickwall Limiter (${String.format("%.1f", settings.limiterCeilingDb)} dB)", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Text("Prevents clipping peaks during mastering", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                    Switch(
                        checked = settings.limiterEnabled,
                        onCheckedChange = { onChange(settings.copy(limiterEnabled = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = OnAmber, checkedTrackColor = CinemaAmber),
                        modifier = Modifier.testTag("audio_limiter_switch")
                    )
                }

                // Multi-Platform LUFS Broadcast Normalization
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Normalize Loudness (${settings.targetLufs.roundToInt()} LUFS)", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Text("Select platform loudness standard below", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    }
                    Switch(
                        checked = settings.normalizeLoudnessLufs,
                        onCheckedChange = { onChange(settings.copy(normalizeLoudnessLufs = it)) },
                        colors = SwitchDefaults.colors(checkedThumbColor = OnAmber, checkedTrackColor = CinemaAmber),
                        modifier = Modifier.testTag("audio_lufs_normalize_switch")
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(-14f to "-14 YT", -16f to "-16 Pod", -23f to "-23 TV", -9f to "-9 Club").forEach { (lufs, label) ->
                        val picked = kotlin.math.abs(settings.targetLufs - lufs) < 0.5f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (picked) AmberContainer else ActiveRail)
                                .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(7.dp))
                                .clickable { onChange(settings.copy(targetLufs = lufs, normalizeLoudnessLufs = true)) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                        }
                    }
                }

                // Vocal / Instrumental Stem Separation
                Text("Stem Separation (On-Device DSP)", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    StemIsolationMode.entries.forEach { mode ->
                        val picked = settings.stemMode == mode
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (picked) AmberContainer else ActiveRail)
                                .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                .clickable { onChange(settings.copy(stemMode = mode)) }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                                .testTag("audio_stem_${mode.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(mode.displayName, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Audio Volume Keyframes Curve
                val safeDur = clipDurationMs.coerceAtLeast(500L)
                val clampedLocal = clipLocalMs.coerceIn(0L, safeDur)
                val sortedVolKfs = remember(settings.volumeKeyframes) {
                    settings.volumeKeyframes.sortedBy { it.timeOffsetMs }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Volume Keyframes (${sortedVolKfs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaAmber
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "+ Point (${String.format("%.1fs", clampedLocal / 1000f)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnAmber,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(CinemaAmber)
                                .clickable {
                                    val filtered = settings.volumeKeyframes.filterNot {
                                        kotlin.math.abs(it.timeOffsetMs - clampedLocal) <= 120L
                                    }
                                    val updated = (filtered + AudioVolumeKeyframe(
                                        timeOffsetMs = clampedLocal,
                                        volume = settings.volume
                                    )).sortedBy { it.timeOffsetMs }
                                    onChange(settings.copy(volumeKeyframes = updated))
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                .testTag("audio_add_volume_kf_button")
                        )
                        if (sortedVolKfs.isNotEmpty()) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ActiveRail)
                                    .clickable { onChange(settings.copy(volumeKeyframes = emptyList())) }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("audio_clear_volume_kf_button")
                            )
                        }
                    }
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(InspectorCharcoal)
                        .testTag("audio_volume_curve_canvas")
                ) {
                    val padX = 8f
                    val trackW = (size.width - padX * 2f).coerceAtLeast(1f)
                    val path = Path()
                    val steps = 28
                    for (i in 0..steps) {
                        val f = i.toFloat() / steps
                        val tMs = (f * safeDur).toLong()
                        val v = com.example.media.AudioExtensionDspMath.evaluateVolumeEnvelope(
                            sortedVolKfs,
                            tMs,
                            settings.volume
                        )
                        val px = padX + f * trackW
                        val py = size.height - ((v / 2f).coerceIn(0.05f, 0.95f) * size.height)
                        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    drawPath(path, color = CinemaAmber, style = Stroke(width = 2.5f, cap = StrokeCap.Round))
                    sortedVolKfs.forEach { kf ->
                        val kx = padX + (kf.timeOffsetMs.toFloat() / safeDur).coerceIn(0f, 1f) * trackW
                        val ky = size.height - ((kf.volume / 2f).coerceIn(0.05f, 0.95f) * size.height)
                        drawCircle(color = ChalkWhite, radius = 5f, center = Offset(kx, ky))
                        drawCircle(color = CinemaAmber, radius = 3f, center = Offset(kx, ky))
                    }
                    val phX = padX + (clampedLocal.toFloat() / safeDur).coerceIn(0f, 1f) * trackW
                    drawLine(color = CinemaAmber.copy(alpha = 0.6f), start = Offset(phX, 0f), end = Offset(phX, size.height), strokeWidth = 1.5f)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 25 Offline Cinema & Creator SFX Library (Tap play to audition, tap + to drop at playhead)
            var selectedSfxCat by remember { mutableStateOf("All") }
            val sfxCategories = remember { listOf("All", "Transition", "Impact", "UI & Pop", "Cinema", "Comedy") }
            val filteredSfx = remember(selectedSfxCat) {
                if (selectedSfxCat == "All") CinemaSfxPreset.entries
                else CinemaSfxPreset.entries.filter { it.category == selectedSfxCat }
            }
            Text(
                text = "25 Built-in Offline SFX (100% Local)",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                sfxCategories.forEach { cat ->
                    val picked = selectedSfxCat == cat
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { selectedSfxCat = cat }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (cat == "All") "All (${CinemaSfxPreset.entries.size})" else cat,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (picked) CinemaAmber else SilverMuted
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filteredSfx.forEach { sfx ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderHairline, RoundedCornerShape(9.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("sfx_card_${sfx.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(ActiveRail)
                                .clickable { onPreviewSfx(sfx) }
                                .testTag("sfx_preview_${sfx.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Audition ${sfx.displayName}",
                                tint = CinemaAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column {
                            Text(sfx.displayName, style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                            Text("${sfx.category} · ${sfx.durationMs}ms", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(AmberContainer)
                                .border(1.dp, CinemaAmber, RoundedCornerShape(6.dp))
                                .clickable { onInsertSfx(sfx) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("sfx_insert_${sfx.name.lowercase()}")
                        ) {
                            Text("+ Add", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TextStyleInspector(
    overlay: OverlayLayer,
    availableFonts: List<StudioFont>,
    installedPackIds: Set<String> = emptySet(),
    onApplyStylePreset: (TextStyleAddOnPreset) -> Unit = {},
    onOpenAddOnStore: (AddOnCategory) -> Unit = {},
    onUpdate: ((OverlayLayer) -> OverlayLayer) -> Unit,
    onReplayTextMotion: () -> Unit,
    onImportFont: () -> Unit,
    onMoveLayerZ: (Boolean) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit,
    onDuplicateTitle: () -> Unit = {},
    onSplitTitle: () -> Unit = {},
    onResetStyle: () -> Unit = {},
    onDeleteTitle: () -> Unit = {}
) {
    val colorSwatches = remember {
        listOf(
            0xFFF4F5F7L, 0xFFF59E0BL, 0xFFFDE047L, 0xFF38BDF8L,
            0xFF34D399L, 0xFFFB7185L, 0xFFC084FCL, 0xFF0B0C0EL
        )
    }
    var activeSubTab by remember(overlay.id) { mutableStateOf(0) } // 0 = Style, 1 = Motion

    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) {
            InspectorHeader(
                title = "Pro Title Editor • Z${overlay.zIndex}",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.TEXT_TITLES,
                trailingAction = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onMoveLayerZ(false) }, modifier = Modifier.testTag("title_z_down")) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward", tint = SilverMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { onMoveLayerZ(true) }, modifier = Modifier.testTag("title_z_up")) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward", tint = SilverMuted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDeleteTitle, modifier = Modifier.testTag("btn_delete_selected_title")) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete title", tint = ErrorCrimson, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )

            // Pro Title Quick Actions Row (Duplicate / Split / Reset / Delete)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = onDuplicateTitle,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = ActiveRail, contentColor = ChalkWhite),
                    modifier = Modifier.testTag("title_action_duplicate")
                ) {
                    Text("Duplicate", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onSplitTitle,
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = ActiveRail, contentColor = ChalkWhite),
                    modifier = Modifier.testTag("title_action_split")
                ) {
                    Text("Split", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = {
                        onResetTransform()
                        onResetStyle()
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = ActiveRail, contentColor = SilverMuted),
                    modifier = Modifier.testTag("title_action_reset")
                ) {
                    Text("Reset Style", style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(
                    onClick = onDeleteTitle,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ErrorCrimson.copy(alpha = 0.22f),
                        contentColor = ErrorCrimson
                    ),
                    modifier = Modifier.testTag("title_action_delete")
                ) {
                    Text("Delete Title", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Style vs Motion Preset Sub-Tab Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    Triple(0, "Style & Font", Icons.Default.TextFields),
                    Triple(
                        1,
                        if (overlay.textMotionPreset == TextMotionPreset.NONE) "Motion Presets"
                        else "Motion • ${overlay.textMotionPreset.displayName}",
                        Icons.Default.Animation
                    )
                ).forEach { (tabIdx, label, icon) ->
                    val selected = activeSubTab == tabIdx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) AmberContainer else ActiveRail)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { activeSubTab = tabIdx }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag(if (tabIdx == 0) "text_subtab_style" else "text_subtab_motion"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) CinemaAmber else SilverMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) CinemaAmber else ChalkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (activeSubTab == 1) {
                TextMotionPresetLibrary(
                    selectedPreset = overlay.textMotionPreset,
                    durationMs = overlay.textMotionDurationMs,
                    onSelectPreset = { preset ->
                        val nextDur = if (preset != TextMotionPreset.NONE && overlay.textMotionPreset != preset) {
                            preset.defaultDurationMs
                        } else {
                            overlay.textMotionDurationMs
                        }
                        onUpdate {
                            it.copy(
                                textMotionPreset = preset,
                                textMotionDurationMs = nextDur
                            )
                        }
                        if (preset != TextMotionPreset.NONE) {
                            onReplayTextMotion()
                        }
                    },
                    onChangeDurationMs = { dur ->
                        onUpdate { it.copy(textMotionDurationMs = dur.coerceIn(300L, 2500L)) }
                    },
                    onReplayPreview = onReplayTextMotion
                )

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Exit Animation (Out Transition)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CinemaAmber,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        TextMotionPreset.NONE to "None",
                        TextMotionPreset.FADE_IN to "Fade Out",
                        TextMotionPreset.SLIDE_UP to "Slide Out",
                        TextMotionPreset.POP_SPRING to "Zoom Out"
                    ).forEach { (preset, label) ->
                        FilterChip(
                            selected = overlay.exitMotionPreset == preset,
                            onClick = { onUpdate { it.copy(exitMotionPreset = preset) } },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier.testTag("title_exit_${preset.name.lowercase()}")
                        )
                    }
                }
                if (overlay.exitMotionPreset != TextMotionPreset.NONE) {
                    StudioSliderRow(
                        label = "Exit Dur",
                        valueText = "${overlay.exitMotionDurationMs}ms",
                        value = overlay.exitMotionDurationMs.toFloat(),
                        range = 200f..1500f,
                        onValueChange = { ms -> onUpdate { it.copy(exitMotionDurationMs = ms.toLong()) } }
                    )
                }
            } else {
                OutlinedTextField(
                    value = overlay.text,
                    onValueChange = { txt -> onUpdate { it.copy(text = txt) } },
                    label = { Text("Headline Title") },
                    placeholder = { Text("Enter title text…") },
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("text_overlay_input")
                )

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = overlay.subtitle,
                    onValueChange = { sub -> onUpdate { it.copy(subtitle = sub) } },
                    label = { Text("Subtitle (Optional)") },
                    placeholder = { Text("Add a second line / lower-third caption…") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .testTag("text_overlay_subtitle_input")
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Typography Format & Alignment Controls (Bold, Italic, UPPERCASE, Left/Center/Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = overlay.isBold,
                        onClick = { onUpdate { it.copy(isBold = !it.isBold) } },
                        label = { Text("Bold", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.testTag("title_fmt_bold")
                    )
                    FilterChip(
                        selected = overlay.isItalic,
                        onClick = { onUpdate { it.copy(isItalic = !it.isItalic) } },
                        label = { Text("Italic") },
                        modifier = Modifier.testTag("title_fmt_italic")
                    )
                    FilterChip(
                        selected = overlay.isUppercase,
                        onClick = { onUpdate { it.copy(isUppercase = !it.isUppercase) } },
                        label = { Text("UPPER") },
                        modifier = Modifier.testTag("title_fmt_upper")
                    )
                    listOf(0 to "Left", 1 to "Center", 2 to "Right").forEach { (alignVal, alignLbl) ->
                        FilterChip(
                            selected = overlay.textAlignment == alignVal,
                            onClick = { onUpdate { it.copy(textAlignment = alignVal) } },
                            label = { Text(alignLbl) },
                            modifier = Modifier.testTag("title_align_$alignVal")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // 9-Point Position Snap Bar
                Text(
                    text = "Quick Position Snap",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        Triple("Top L", -0.26f, -0.32f),
                        Triple("Top C", 0f, -0.32f),
                        Triple("Top R", 0.26f, -0.32f),
                        Triple("Mid L", -0.26f, 0f),
                        Triple("Center", 0f, 0f),
                        Triple("Mid R", 0.26f, 0f),
                        Triple("Bot L", -0.26f, 0.30f),
                        Triple("Lower 3rd", 0f, 0.30f),
                        Triple("Bot R", 0.26f, 0.30f)
                    ).forEachIndexed { idx, (lbl, ax, ay) ->
                        val near = kotlin.math.abs(overlay.offsetX - ax) < 0.05f && kotlin.math.abs(overlay.offsetY - ay) < 0.05f
                        FilterChip(
                            selected = near,
                            onClick = { onUpdate { it.copy(offsetX = ax, offsetY = ay) } },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("title_pos_snap_$idx")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 13-Language Multilingual Styled Title Presets (Arabic, Chinese, Hindi, Telugu, Thai + Emoji)
                Text(
                    text = "Multilingual Title Presets (13 Languages + Emoji)",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    com.lumacut.shared.SharedCreativeCatalog.multilingualTitlePresets.forEach { preset ->
                        val textArgb = preset.colorHex.removePrefix("#").toLongOrNull(16)?.or(0xFF000000L) ?: 0xFFFFFFFFL
                        val plateArgb = preset.plateColorHex.removePrefix("#").toLongOrNull(16)?.or(0xDD000000L) ?: 0xDD0F172AL
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(plateArgb).copy(alpha = 0.72f))
                                .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdate {
                                        it.copy(
                                            text = preset.sampleText,
                                            textColorArgb = textArgb,
                                            hasBackground = true,
                                            backgroundColorArgb = plateArgb,
                                            hasStroke = true
                                        )
                                    }
                                }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("multilingual_title_${preset.languageCode}")
                        ) {
                            Text(
                                text = "${preset.emojiBadge} ${preset.languageName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(textArgb),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = preset.sampleText,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // One-Tap Text Style Presets + Add-On Packs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(AmberContainer)
                            .border(1.dp, CinemaAmber, RoundedCornerShape(8.dp))
                            .clickable { onOpenAddOnStore(AddOnCategory.TEXT_STYLES) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("text_styles_addons_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Extension,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text("More Styles", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                    }
                    AddOnPackCatalog.allTextStyles.forEach { preset ->
                        val isLocked = preset.packId != null && preset.packId !in installedPackIds
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (preset.hasBackground) Color(preset.backgroundColorArgb) else ObsidianBg
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isLocked) BorderHairline else Color(preset.textColorArgb).copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    if (isLocked) {
                                        onOpenAddOnStore(AddOnCategory.TEXT_STYLES)
                                    } else {
                                        onApplyStylePreset(preset)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("text_style_preset_${preset.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isLocked) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Locked add-on text style",
                                    tint = SilverMuted,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                            Text(
                                text = preset.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLocked) SilverMuted else Color(preset.textColorArgb)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Font Picker Strip + Custom Font Import Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = onImportFont,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CinemaAmber,
                            contentColor = OnAmber
                        ),
                        modifier = Modifier.height(34.dp).testTag("inspector_import_font_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Import .TTF", style = MaterialTheme.typography.labelMedium)
                    }

                    availableFonts.forEach { font ->
                        val selected = font.id == overlay.fontId
                        val family = remember(font.id, availableFonts) {
                            FontResolver.resolveComposeFont(font.id, availableFonts)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) AmberContainer else ActiveRail)
                                .border(
                                    1.dp,
                                    if (selected) CinemaAmber else BorderHairline,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onUpdate { it.copy(fontId = font.id) } }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = font.displayName,
                                fontFamily = family,
                                color = if (selected) CinemaAmber else ChalkWhite,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Color Swatches + Style Pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colorSwatches.forEach { argb ->
                        val isPicked = overlay.textColorArgb == argb
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(argb))
                                .border(
                                    width = if (isPicked) 2.5.dp else 1.dp,
                                    color = if (isPicked) CinemaAmber else BorderHairline,
                                    shape = CircleShape
                                )
                                .clickable { onUpdate { it.copy(textColorArgb = argb) } }
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    FilterChip(
                        selected = overlay.hasStroke,
                        onClick = { onUpdate { it.copy(hasStroke = !it.hasStroke) } },
                        label = { Text("Stroke", style = MaterialTheme.typography.labelMedium) }
                    )
                    FilterChip(
                        selected = overlay.hasDropShadow,
                        onClick = { onUpdate { it.copy(hasDropShadow = !it.hasDropShadow) } },
                        label = { Text("Shadow", style = MaterialTheme.typography.labelMedium) }
                    )
                    FilterChip(
                        selected = overlay.hasBackground,
                        onClick = { onUpdate { it.copy(hasBackground = !it.hasBackground) } },
                        label = { Text("Backdrop", style = MaterialTheme.typography.labelMedium) }
                    )
                }

                StudioSliderRow(
                    label = "Font Size",
                    valueText = "${overlay.fontSizeSp.roundToInt()}sp",
                    value = overlay.fontSizeSp,
                    range = 14f..72f,
                    onValueChange = { size -> onUpdate { it.copy(fontSizeSp = size) } }
                )
                StudioSliderRow(
                    label = "Scale",
                    valueText = String.format("%.2fx", overlay.scale),
                    value = overlay.scale.coerceIn(0.4f, 2.5f),
                    range = 0.4f..2.5f,
                    onValueChange = { sc -> onUpdate { it.copy(scale = sc) } }
                )
                StudioSliderRow(
                    label = "Rotation",
                    valueText = "${overlay.rotationDegrees.roundToInt()}°",
                    value = overlay.rotationDegrees.coerceIn(-180f, 180f),
                    range = -180f..180f,
                    onValueChange = { deg -> onUpdate { it.copy(rotationDegrees = deg) } }
                )
                StudioSliderRow(
                    label = "Spacing",
                    valueText = "${overlay.letterSpacingSp.roundToInt()}sp",
                    value = overlay.letterSpacingSp.coerceIn(-2f, 12f),
                    range = -2f..12f,
                    onValueChange = { sp -> onUpdate { it.copy(letterSpacingSp = sp) } }
                )
                if (overlay.hasStroke) {
                    StudioSliderRow(
                        label = "Stroke W",
                        valueText = "${overlay.strokeWidthPx.roundToInt()}px",
                        value = overlay.strokeWidthPx.coerceIn(1f, 16f),
                        range = 1f..16f,
                        onValueChange = { sw -> onUpdate { it.copy(strokeWidthPx = sw) } }
                    )
                }
                if (overlay.hasBackground) {
                    StudioSliderRow(
                        label = "Plate R",
                        valueText = "${overlay.cornerRadiusDp.roundToInt()}dp",
                        value = overlay.cornerRadiusDp.coerceIn(0f, 24f),
                        range = 0f..24f,
                        onValueChange = { cr -> onUpdate { it.copy(cornerRadiusDp = cr) } }
                    )
                }
                StudioSliderRow(
                    label = "Opacity",
                    valueText = "${(overlay.opacity * 100).roundToInt()}%",
                    value = overlay.opacity,
                    range = 0.1f..1f,
                    onValueChange = { op -> onUpdate { it.copy(opacity = op) } }
                )
            }
        }
    }
}

@Composable
fun ImageOverlayInspector(
    overlay: OverlayLayer,
    onUpdate: (Float, Float, OverlayBlendMode) -> Unit,
    onMoveLayerZ: (Boolean) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit
) {
    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(bottom = 10.dp)) {
            InspectorHeader(
                title = "PNG / Image Layer • Z${overlay.zIndex}",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.MASK_TRANSFORM,
                trailingAction = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onMoveLayerZ(false) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Send backward", tint = SilverMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onMoveLayerZ(true) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Bring forward", tint = SilverMuted, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onResetTransform, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset transform", tint = SilverMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            )
            // Blend Mode Selector Chips (Normal, Screen, Multiply, Overlay)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Blend", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                OverlayBlendMode.entries.forEach { mode ->
                    val picked = overlay.blendMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(
                                width = if (picked) 1.5.dp else 1.dp,
                                color = if (picked) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onUpdate(overlay.opacity, overlay.cornerRadiusDp, mode) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("blend_mode_${mode.name.lowercase()}")
                    ) {
                        Text(
                            text = mode.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) CinemaAmber else ChalkWhite
                        )
                    }
                }
            }
            StudioSliderRow(
                label = "Opacity",
                valueText = "${(overlay.opacity * 100).roundToInt()}%",
                value = overlay.opacity,
                range = 0.05f..1f,
                onValueChange = { onUpdate(it, overlay.cornerRadiusDp, overlay.blendMode) }
            )
            StudioSliderRow(
                label = "Corners",
                valueText = "${overlay.cornerRadiusDp.roundToInt()}dp",
                value = overlay.cornerRadiusDp,
                range = 0f..48f,
                onValueChange = { onUpdate(overlay.opacity, it, overlay.blendMode) }
            )
        }
    }
}

@Composable
fun CanvasAspectInspector(
    current: AspectRatio,
    backdrop: CanvasBackdrop = CanvasBackdrop(),
    safeZone: SafeZoneOverlay = SafeZoneOverlay.NONE,
    onSelect: (AspectRatio) -> Unit,
    onUpdateBackdrop: (CanvasBackdrop) -> Unit = {},
    onUpdateSafeZone: (SafeZoneOverlay) -> Unit = {},
    onClose: () -> Unit
) {
    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 14.dp)
        ) {
            InspectorHeader(
                title = "Canvas, Backdrop & Safe Zones",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.CANVAS_ASPECT
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AspectRatio.entries.forEach { ratio ->
                    val selected = ratio == current
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) AmberContainer else ActiveRail)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelect(ratio) }
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .testTag("aspect_${ratio.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = ratio.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (selected) CinemaAmber else ChalkWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ratio.subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Canvas Backdrop Mode (Obsidian, Blur Fill, Studio Gradient)
            Text(
                text = "Canvas Backdrop",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CanvasBackdropMode.entries.forEach { mode ->
                    val picked = backdrop.mode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(
                                width = if (picked) 1.5.dp else 1.dp,
                                color = if (picked) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onUpdateBackdrop(backdrop.copy(mode = mode)) }
                            .padding(vertical = 7.dp)
                            .testTag("backdrop_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) CinemaAmber else ChalkWhite
                        )
                    }
                }
            }

            if (backdrop.mode == CanvasBackdropMode.GRADIENT) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CanvasGradientPreset.entries.forEach { preset ->
                        val picked = backdrop.gradientPreset == preset
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onUpdateBackdrop(backdrop.copy(gradientPreset = preset)) }
                                .testTag("backdrop_grad_${preset.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(preset.startArgb), Color(preset.endArgb))
                                        )
                                    )
                                    .border(
                                        width = if (picked) 2.dp else 1.dp,
                                        color = if (picked) CinemaAmber else BorderHairline,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = preset.displayName.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (picked) CinemaAmber else SilverMuted
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Social Safe Zone Overlay Selector
            Text(
                text = "Social Safe Zone Guides",
                style = MaterialTheme.typography.labelSmall,
                color = CinemaAmber,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SafeZoneOverlay.entries.forEach { zone ->
                    val picked = zone == safeZone
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(
                                width = if (picked) 1.5.dp else 1.dp,
                                color = if (picked) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onUpdateSafeZone(zone) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("canvas_safe_zone_${zone.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = zone.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) CinemaAmber else ChalkWhite,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FontLibraryInspector(
    fonts: List<StudioFont>,
    onImportFont: () -> Unit,
    onDeleteFont: (StudioFont) -> Unit,
    onClose: () -> Unit
) {
    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(bottom = 12.dp)) {
            InspectorHeader(
                title = "Studio Fonts (${fonts.size})",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.TEXT_TITLES,
                trailingAction = {
                    FilledTonalButton(
                        onClick = onImportFont,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = CinemaAmber,
                            contentColor = OnAmber
                        ),
                        modifier = Modifier.height(32.dp).testTag("font_library_import_button")
                    ) {
                        Icon(Icons.Default.FontDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Import .TTF / .OTF", style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                fonts.forEach { font ->
                    val family = remember(font.id, fonts) {
                        FontResolver.resolveComposeFont(font.id, fonts)
                    }
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ActiveRail)
                            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Aa",
                                fontFamily = family,
                                style = MaterialTheme.typography.headlineSmall,
                                color = CinemaAmber,
                                modifier = Modifier.weight(1f)
                            )
                            if (font.isCustom) {
                                IconButton(
                                    onClick = { onDeleteFont(font) },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete custom font",
                                        tint = ErrorCrimson,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = font.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (font.isCustom) "Imported" else "Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SilverMuted,
            modifier = Modifier.width(86.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = CinemaAmber,
                activeTrackColor = CinemaAmber,
                inactiveTrackColor = ActiveRail
            ),
            modifier = Modifier
                .weight(1f)
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkWhite,
            modifier = Modifier.width(46.dp)
        )
    }
}

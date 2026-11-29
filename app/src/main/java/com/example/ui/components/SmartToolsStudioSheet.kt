package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FeatureHelpTopic
import com.example.model.MainClip
import com.example.model.OverlayLayer
import com.example.model.SplitScreenLayout
import com.example.model.TimelineDocument
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.TrackOverlayEmerald
import kotlin.math.roundToInt

enum class SmartToolTab(val label: String) {
    SILENCE_CUT("Jump-Cut"),
    BEAT_SYNC("Beat Sync"),
    REFRAME("9:16 Reframe"),
    TRACKING("Motion Track"),
    CLIP_OPS("Reverse & Group"),
    SPLIT_SCREEN("Split-Screen"),
    COLOR_MATCH("Color Match")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartToolsStudioSheet(
    timeline: TimelineDocument,
    selectedMainClip: MainClip?,
    selectedOverlay: OverlayLayer?,
    isProcessing: Boolean,
    statusMessage: String?,
    onRunSilenceRemover: (clipId: String, thresholdDb: Float, minSilenceMs: Long) -> Unit,
    onRunBeatSync: (beatsPerCut: Int) -> Unit,
    onRunAutoReframe916: (clipId: String, zoomScale: Float) -> Unit,
    onRunMotionTrackOverlay: (overlayId: String, anchorX: Float, anchorY: Float) -> Unit,
    onToggleReverseClip: (clipId: String) -> Unit,
    onCreateCompoundClip: () -> Unit,
    onUngroupCompoundClips: () -> Unit,
    onUpdateSplitScreen: (SplitScreenLayout, Float) -> Unit,
    onRunColorMatch: (referenceClipId: String, targetClipId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableStateOf(SmartToolTab.SILENCE_CUT) }

    // Controls state
    var silenceThresholdDb by remember { mutableFloatStateOf(-32f) }
    var minSilenceMs by remember { mutableFloatStateOf(450f) }
    var beatsPerCut by remember { mutableIntStateOf(2) }
    var reframeScale by remember { mutableFloatStateOf(1.68f) }
    var trackAnchorX by remember { mutableFloatStateOf(0.5f) }
    var trackAnchorY by remember { mutableFloatStateOf(0.45f) }
    var borderWidthDp by remember(timeline.splitScreenBorderDp) { mutableFloatStateOf(timeline.splitScreenBorderDp) }
    var referenceClipId by remember(timeline.mainClips) {
        mutableStateOf(
            timeline.mainClips.firstOrNull { it.id != selectedMainClip?.id }?.id
                ?: timeline.mainClips.firstOrNull()?.id
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = InspectorCharcoal,
        contentColor = ChalkWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .testTag("smart_tools_studio_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Smart Editing & Automation", style = MaterialTheme.typography.titleMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text("Jump-Cut AI • Beat Sync • Auto-Reframe • Motion Track • Split-Screen • Color Match", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
                FeatureHelpButton(topic = FeatureHelpTopic.SMART_EDIT_TOOLS)
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(TrackOverlayEmerald.copy(alpha = 0.14f))
                        .border(1.dp, TrackOverlayEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(statusMessage, style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Tool Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SmartToolTab.entries.forEach { tab ->
                    val picked = tab == activeTab
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, CircleShape)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("smart_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (picked) CinemaAmber else SilverMuted,
                            fontWeight = if (picked) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (activeTab) {
                SmartToolTab.SILENCE_CUT -> {
                    val target = selectedMainClip ?: timeline.mainClips.firstOrNull()
                    SmartCard(title = "Auto Silence Remover (Jump-Cut AI)") {
                        Text(
                            text = "Scans your clip's speech amplitude and automatically trims out silent pauses to tighten vlogs and tutorials.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Silence Threshold: ${silenceThresholdDb.roundToInt()} dB", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                        Slider(
                            value = silenceThresholdDb,
                            onValueChange = { silenceThresholdDb = it },
                            valueRange = -50f..-14f,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                        )
                        Text("Minimum Pause Length: ${minSilenceMs.roundToInt()} ms", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                        Slider(
                            value = minSilenceMs,
                            onValueChange = { minSilenceMs = it },
                            valueRange = 200f..1500f,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (target != null) {
                                    onRunSilenceRemover(target.id, silenceThresholdDb, minSilenceMs.toLong())
                                }
                            },
                            enabled = target != null && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_silence_remover_button")
                        ) {
                            Icon(Icons.Default.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isProcessing) "Analyzing Audio…" else "Remove Silent Pauses")
                        }
                    }
                }

                SmartToolTab.BEAT_SYNC -> {
                    val totalBeats = timeline.audioClips.sumOf { it.timelineBeatPositionsMs().size }
                    SmartCard(title = "Auto-Beat Sync Editing") {
                        Text(
                            text = "Automatically aligns main-track clips and photo cuts right onto the detected beats of your background music track ($totalBeats beats detected).",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Cut Rhythm", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(1 to "Every Beat", 2 to "Every 2 Beats", 4 to "Every Bar").forEach { (step, label) ->
                                val picked = beatsPerCut == step
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (picked) AmberContainer else ActiveRail)
                                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { beatsPerCut = step }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { onRunBeatSync(beatsPerCut) },
                            enabled = timeline.mainClips.isNotEmpty() && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_beat_sync_button")
                        ) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sync ${timeline.mainClips.size} Clips to Music Beats")
                        }
                    }
                }

                SmartToolTab.REFRAME -> {
                    val target = selectedMainClip ?: timeline.mainClips.firstOrNull()
                    SmartCard(title = "Auto-Reframe (16:9 → 9:16 Reels/Shorts)") {
                        Text(
                            text = "Switches your canvas to vertical 9:16 and creates smooth horizontal pan & zoom keyframes to keep the main speaker centered.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Crop Fill Scale: ${(reframeScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                        Slider(
                            value = reframeScale,
                            onValueChange = { reframeScale = it },
                            valueRange = 1.2f..2.2f,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { if (target != null) onRunAutoReframe916(target.id, reframeScale) },
                            enabled = target != null,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_auto_reframe_button")
                        ) {
                            Icon(Icons.Default.ScreenRotation, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Auto-Reframe to 9:16")
                        }
                    }
                }

                SmartToolTab.TRACKING -> {
                    val targetOverlay = selectedOverlay ?: timeline.overlays.firstOrNull()
                    SmartCard(title = "Object & Face Motion Tracking") {
                        Text(
                            text = if (targetOverlay != null) {
                                "Pin overlay '${targetOverlay.displayName.ifBlank { targetOverlay.text }}' to follow a moving subject across the frame."
                            } else {
                                "Add a Text, Sticker, or Image overlay first to pin it onto a moving subject."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Target Subject X: ${(trackAnchorX * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                        Slider(
                            value = trackAnchorX,
                            onValueChange = { trackAnchorX = it },
                            valueRange = 0.1f..0.9f,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                        )
                        Text("Target Subject Y: ${(trackAnchorY * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                        Slider(
                            value = trackAnchorY,
                            onValueChange = { trackAnchorY = it },
                            valueRange = 0.1f..0.9f,
                            colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                if (targetOverlay != null) {
                                    onRunMotionTrackOverlay(targetOverlay.id, trackAnchorX, trackAnchorY)
                                }
                            },
                            enabled = targetOverlay != null,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_motion_track_button")
                        ) {
                            Icon(Icons.Default.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Track Subject & Pin Layer")
                        }
                    }
                }

                SmartToolTab.CLIP_OPS -> {
                    val target = selectedMainClip ?: timeline.mainClips.firstOrNull()
                    SmartCard(title = "Clip Reverse & Compound Clips") {
                        Text(
                            text = "Reverse clip playback for creative rewind effects, or bundle multiple timeline clips into a named Compound Clip group.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { if (target != null) onToggleReverseClip(target.id) },
                            enabled = target != null,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (target?.isReversed == true) TrackOverlayEmerald else CinemaAmber,
                                contentColor = OnAmber
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("toggle_reverse_clip_button")
                        ) {
                            Icon(Icons.Default.FastRewind, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (target?.isReversed == true) "Reverse Active (Tap to Restore)" else "Reverse Selected Clip")
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = onCreateCompoundClip,
                                enabled = timeline.mainClips.size >= 2,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("create_compound_clip_button")
                            ) {
                                Icon(Icons.Default.Layers, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Group Compound", color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (timeline.compoundGroups.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = onUngroupCompoundClips,
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .height(48.dp)
                                        .testTag("ungroup_compound_clip_button")
                                ) {
                                    Text("Ungroup (${timeline.compoundGroups.size})", color = SilverMuted, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                SmartToolTab.SPLIT_SCREEN -> {
                    SmartCard(title = "Split-Screen & Reaction Layouts") {
                        Text(
                            text = "One-tap multi-frame reaction grids with customizable divider borders.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SplitScreenLayout.entries.forEach { layout ->
                                val picked = timeline.splitScreenLayout == layout
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (picked) AmberContainer else ActiveRail)
                                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(10.dp))
                                        .clickable { onUpdateSplitScreen(layout, borderWidthDp) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("split_layout_${layout.name.lowercase()}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Icon(Icons.Default.ViewColumn, contentDescription = null, tint = if (picked) CinemaAmber else SilverMuted, modifier = Modifier.size(18.dp))
                                        Column {
                                            Text(layout.displayName, style = MaterialTheme.typography.labelLarge, color = if (picked) CinemaAmber else ChalkWhite)
                                            Text(layout.subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                                        }
                                    }
                                    if (picked) {
                                        Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = CinemaAmber, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        if (timeline.splitScreenLayout != SplitScreenLayout.NONE) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Divider Border: ${borderWidthDp.roundToInt()} dp", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                            Slider(
                                value = borderWidthDp,
                                onValueChange = {
                                    borderWidthDp = it
                                    onUpdateSplitScreen(timeline.splitScreenLayout, it)
                                },
                                valueRange = 0f..12f,
                                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                            )
                        }
                    }
                }

                SmartToolTab.COLOR_MATCH -> {
                    val target = selectedMainClip ?: timeline.mainClips.lastOrNull()
                    SmartCard(title = "Auto Color Match Between Shots") {
                        Text(
                            text = "Samples RGB brightness, contrast, saturation, and white balance from a reference clip and applies matching color adjustments to your selected clip.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Pick Reference Clip:", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            timeline.mainClips.forEachIndexed { idx, clip ->
                                val picked = clip.id == referenceClipId
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (picked) AmberContainer else ActiveRail)
                                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { referenceClipId = clip.id }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text("Clip ${idx + 1}: ${clip.displayName.take(14)}", style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                val refId = referenceClipId
                                if (refId != null && target != null) {
                                    onRunColorMatch(refId, target.id)
                                }
                            },
                            enabled = referenceClipId != null && target != null && !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_color_match_button")
                        ) {
                            Icon(Icons.Default.ColorLens, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isProcessing) "Matching Colors…" else "Auto-Match Selected Clip")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, color = ChalkWhite, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(8.dp))
        content()
    }
}

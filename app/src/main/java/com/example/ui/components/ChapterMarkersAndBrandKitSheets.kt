package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BrandKitConfig
import com.example.data.WatermarkCorner
import com.example.media.SmartEditingEngine
import com.example.model.FeatureHelpTopic
import com.example.model.TimelineChapterMarker
import com.example.model.formatShortDuration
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
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChapterMarkersSheet(
    markers: List<TimelineChapterMarker>,
    playheadMs: Long,
    onAddMarker: (title: String, timeMs: Long, colorArgb: Long) -> Unit,
    onDeleteMarker: (String) -> Unit,
    onJumpToTimeMs: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleInput by remember { mutableStateOf("") }
    var pickedColor by remember { mutableLongStateOf(0xFFF59E0BL) }
    var copiedNotice by remember { mutableStateOf(false) }

    val colorChoices = remember {
        listOf(0xFFF59E0BL, 0xFF38BDF8L, 0xFF10B981L, 0xFFEF4444L, 0xFFA855F7L)
    }
    val sorted = remember(markers) { markers.sortedBy { it.timeMs } }
    val ytFormatted = remember(sorted) { SmartEditingEngine.formatYouTubeChapters(sorted) }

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
                .testTag("chapter_markers_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Timeline Chapter Markers", style = MaterialTheme.typography.titleMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text("Organize scenes & copy instant YouTube description timestamps", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
                FeatureHelpButton(topic = FeatureHelpTopic.CHAPTER_MARKERS)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Add chapter at playhead
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    placeholder = { Text("e.g. Intro, Demo, Review…") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chapter_title_input")
                )
                Button(
                    onClick = {
                        val label = titleInput.trim().ifBlank {
                            if (sorted.isEmpty() && playheadMs < 1000L) "Intro" else "Chapter ${sorted.size + 1}"
                        }
                        onAddMarker(label, playheadMs, pickedColor)
                        titleInput = ""
                        copiedNotice = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("chapter_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(formatShortDuration(playheadMs))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Pin Color:", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                colorChoices.forEach { argb ->
                    val active = pickedColor == argb
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (active) 2.dp else 1.dp, if (active) ChalkWhite else BorderHairline, CircleShape)
                            .clickable { pickedColor = argb }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (sorted.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        text = "No chapter markers yet. Scrub to 00:00 and tap + to drop your first 'Intro' chapter flag.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sorted.forEach { marker ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg)
                                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                                .clickable {
                                    onJumpToTimeMs(marker.timeMs)
                                    onDismiss()
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = Color(marker.colorArgb), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatShortDuration(marker.timeMs),
                                style = MaterialTheme.typography.labelMedium,
                                color = CinemaAmber,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(48.dp)
                            )
                            Text(
                                text = marker.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ChalkWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteMarker(marker.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete marker", tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ActiveRail)
                        .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(ytFormatted, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("YouTube Chapters", ytFormatted))
                        copiedNotice = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("copy_youtube_chapters_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (copiedNotice) "Copied to Clipboard!" else "Copy YouTube Chapters")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandKitSheet(
    initialConfig: BrandKitConfig,
    onSaveBrandKit: (BrandKitConfig) -> Unit,
    onInsertWatermark: (BrandKitConfig) -> Unit,
    onInsertIntroCard: (BrandKitConfig) -> Unit,
    onInsertOutroCard: (BrandKitConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var savedFeedback by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            config = config.copy(logoUri = uri.toString())
        }
    }

    val colorPalette = remember {
        listOf(0xFFF59E0BL, 0xFFEF4444L, 0xFF38BDF8L, 0xFF10B981L, 0xFFA855F7L, 0xFFFFFFFFL)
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
                .testTag("brand_kit_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Creator Brand Kit", style = MaterialTheme.typography.titleMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text("Save channel logo, palette, watermark & 1-tap Intro/Outro cards", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
                FeatureHelpButton(topic = FeatureHelpTopic.BRAND_KIT)
            }

            if (savedFeedback != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(TrackOverlayEmerald.copy(alpha = 0.14f))
                        .border(1.dp, TrackOverlayEmerald.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(savedFeedback!!, style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Logo + Channel Name row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .border(1.5.dp, Color(config.primaryColorArgb), RoundedCornerShape(12.dp))
                        .clickable {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .testTag("brand_kit_pick_logo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (!config.logoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = config.logoUri,
                            contentDescription = "Channel logo",
                            modifier = Modifier.size(64.dp)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Image, contentDescription = "Pick logo", tint = CinemaAmber, modifier = Modifier.size(22.dp))
                            Text("Logo", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        }
                    }
                }
                OutlinedTextField(
                    value = config.channelName,
                    onValueChange = { config = config.copy(channelName = it) },
                    label = { Text("Channel / Brand Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Primary Brand Color", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                colorPalette.forEach { argb ->
                    val picked = config.primaryColorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (picked) 2.5.dp else 1.dp, if (picked) ChalkWhite else BorderHairline, CircleShape)
                            .clickable { config = config.copy(primaryColorArgb = argb) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Watermark Position", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WatermarkCorner.entries.forEach { corner ->
                    val picked = config.watermarkCorner == corner
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                            .clickable { config = config.copy(watermarkCorner = corner) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(corner.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text("Watermark Opacity: ${(config.watermarkOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
            Slider(
                value = config.watermarkOpacity,
                onValueChange = { config = config.copy(watermarkOpacity = it) },
                valueRange = 0.2f..1f,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
            )

            OutlinedTextField(
                value = config.introHeadline,
                onValueChange = { config = config.copy(introHeadline = it) },
                label = { Text("Intro Card Text") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = config.outroHeadline,
                onValueChange = { config = config.copy(outroHeadline = it) },
                label = { Text("Outro Call-to-Action Text") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = {
                    onSaveBrandKit(config)
                    savedFeedback = "Brand Kit saved for '${config.channelName}'"
                },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("brand_kit_save_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Brand Kit")
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("1-Tap Timeline Actions", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onSaveBrandKit(config)
                        onInsertWatermark(config)
                        savedFeedback = "Watermark inserted across timeline"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("brand_kit_apply_watermark_button")
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Watermark", color = ChalkWhite, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onSaveBrandKit(config)
                        onInsertIntroCard(config)
                        savedFeedback = "Intro title inserted at 00:00"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("brand_kit_insert_intro_button")
                ) {
                    Icon(Icons.Default.MovieFilter, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Intro", color = ChalkWhite, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        onSaveBrandKit(config)
                        onInsertOutroCard(config)
                        savedFeedback = "Outro CTA card inserted at end"
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .testTag("brand_kit_insert_outro_button")
                ) {
                    Text("+ Outro", color = ChalkWhite, maxLines = 1)
                }
            }
        }
    }
}

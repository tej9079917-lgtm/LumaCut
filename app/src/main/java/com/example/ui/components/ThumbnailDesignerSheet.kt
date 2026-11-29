package com.example.ui.components

import android.graphics.Bitmap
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.media.FrameThumbnailExtractor
import com.example.media.ThumbnailDesignSpec
import com.example.model.FeatureHelpTopic
import com.example.model.FilterPreset
import com.example.model.MainClip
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbnailDesignerSheet(
    clip: MainClip?,
    localTimelineMs: Long,
    projectTitle: String,
    onExportedMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var spec by remember(projectTitle) {
        mutableStateOf(
            ThumbnailDesignSpec(
                headline = projectTitle.uppercase().take(22).ifBlank { "MUST WATCH" },
                subtitle = "FULL VIDEO",
                badgeText = "4K 60FPS"
            )
        )
    }
    var rawFrame by remember(clip?.id) { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var exporting by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(clip?.id, localTimelineMs) {
        rawFrame = if (clip != null) {
            FrameThumbnailExtractor.extractClipFrameBitmap(context, clip, localTimelineMs, maxDim = 960)
        } else {
            null
        }
    }

    LaunchedEffect(rawFrame, spec) {
        previewBitmap = FrameThumbnailExtractor.renderThumbnailBitmap(rawFrame, spec)
    }

    val glowSwatches = remember {
        listOf(0xFFF59E0BL, 0xFFEF4444L, 0xFF38BDF8L, 0xFF10B981L, 0xFFA855F7L, 0xFFFFFFFFL)
    }
    val quickFilters = remember {
        listOf(
            FilterPreset.ORIGINAL,
            FilterPreset.CRISP_VIVID,
            FilterPreset.TEAL_ORANGE,
            FilterPreset.GOLDEN_HOUR,
            FilterPreset.NOIR,
            FilterPreset.MIDNIGHT_COOL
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
                .testTag("thumbnail_designer_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("YouTube / Reels Thumbnail Designer", style = MaterialTheme.typography.titleMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text("Capture playhead frame, add bold cover typography & glow, export PNG", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
                FeatureHelpButton(topic = FeatureHelpTopic.THUMBNAIL_DESIGNER)
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Format toggle (16:9 YouTube vs 9:16 Reels)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                listOf(false to "YouTube 16:9 (1280×720)", true to "Reels 9:16 (1080×1920)").forEach { (vertical, label) ->
                    val picked = spec.isVerticalReels == vertical
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(9.dp))
                            .clickable { spec = spec.copy(isVerticalReels = vertical) }
                            .padding(vertical = 9.dp)
                            .testTag(if (vertical) "thumb_ratio_9_16" else "thumb_ratio_16_9"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Live Rendered Thumbnail Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (spec.isVerticalReels) 240.dp else 185.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Thumbnail cover preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .aspectRatio(if (spec.isVerticalReels) 9f / 16f else 16f / 9f)
                    )
                }
            }

            if (savedBanner != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(TrackOverlayEmerald.copy(alpha = 0.14f))
                        .border(1.dp, TrackOverlayEmerald.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(savedBanner!!, style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = spec.headline,
                onValueChange = { spec = spec.copy(headline = it) },
                label = { Text("Cover Headline") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("thumb_headline_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = spec.subtitle,
                    onValueChange = { spec = spec.copy(subtitle = it) },
                    label = { Text("Subtext") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = spec.badgeText,
                    onValueChange = { spec = spec.copy(badgeText = it) },
                    label = { Text("Corner Badge") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier.weight(0.8f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Outline Glow & Accent Color", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                glowSwatches.forEach { argb ->
                    val picked = spec.glowColorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(if (picked) 2.5.dp else 1.dp, if (picked) ChalkWhite else BorderHairline, CircleShape)
                            .clickable { spec = spec.copy(glowColorArgb = argb) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text("Cover Color Look", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickFilters.forEach { preset ->
                    val picked = spec.filterPreset == preset
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, CircleShape)
                            .clickable { spec = spec.copy(filterPreset = preset) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(preset.displayName, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text("Cinema Vignette", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Slider(
                value = spec.vignetteStrength,
                onValueChange = { spec = spec.copy(vignetteStrength = it) },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
            )

            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    if (exporting) return@Button
                    exporting = true
                    scope.launch {
                        runCatching {
                            FrameThumbnailExtractor.exportThumbnailPng(context, rawFrame, spec, projectTitle)
                        }.onSuccess { res ->
                            val msg = "Thumbnail saved: ${res.displayName} (${String.format("%.2f MB", res.sizeMb)})"
                            savedBanner = msg
                            onExportedMessage(msg)
                        }.onFailure { err ->
                            savedBanner = "Export error: ${err.message}"
                        }
                        exporting = false
                    }
                },
                enabled = !exporting,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("export_thumbnail_png_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (exporting) "Rendering PNG…" else "Save High-Res Thumbnail PNG")
            }
        }
    }
}

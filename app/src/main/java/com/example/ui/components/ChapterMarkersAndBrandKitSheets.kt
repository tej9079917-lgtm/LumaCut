package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.BrandKitConfig
import com.example.data.LogoEntrancePreset
import com.example.data.WatermarkCorner
import com.example.media.SmartEditingEngine
import com.example.model.FeatureHelpTopic
import com.example.model.KeyframeEasing
import com.example.model.KeyframeEvaluator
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
    availableFonts: List<com.example.model.StudioFont> = emptyList(),
    initialTab: Int = 0, // 0 = Outro Studio, 1 = Standalone Logo, 2 = Watermark
    onSaveBrandKit: (BrandKitConfig) -> Unit,
    onInsertStandaloneLogo: (BrandKitConfig) -> Unit = {},
    onInsertWatermark: (BrandKitConfig) -> Unit,
    onInsertIntroCard: (BrandKitConfig) -> Unit,
    onInsertOutroCard: (BrandKitConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var savedFeedback by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            config = config.copy(logoUri = uri.toString(), includeLogoInWatermark = true)
            savedFeedback = "Channel logo uploaded!"
        }
    }

    val colorPalette = remember {
        listOf(
            0xFFFF0033L, 0xFFE1306CL, 0xFFF59E0BL, 0xFF38BDF8L,
            0xFF10B981L, 0xFFA855F7L, 0xFFFFFFFFL, 0xFFFDE047L
        )
    }
    val bgPalette = remember {
        listOf(
            0xDD0A0C10L, 0xDD111827L, 0xDD1E1B4BL, 0xDD3B0764L,
            0xDD064E3BL, 0xDD450A0AL, 0xCC000000L
        )
    }
    val previewFont = remember(config.defaultFontId, availableFonts) {
        if (availableFonts.isNotEmpty()) {
            com.example.media.FontResolver.resolveComposeFont(config.defaultFontId, availableFonts)
        } else {
            androidx.compose.ui.text.font.FontFamily.SansSerif
        }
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
                    Text(
                        text = "Outro Studio, Logo & Brand Kit",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Custom outro FX, fonts, icons, channel logo upload & standalone logo overlay",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                FeatureHelpButton(topic = FeatureHelpTopic.BRAND_KIT)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3-Mode Studio Tabs: Outro Studio | Standalone Logo | Watermark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    0 to "Outro Studio",
                    1 to "Logo Overlay",
                    2 to "Watermark"
                ).forEach { (idx, label) ->
                    val picked = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (picked) AmberContainer else ActiveRail)
                            .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(10.dp))
                            .clickable { activeTab = idx }
                            .padding(vertical = 10.dp)
                            .testTag("brand_studio_tab_$idx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) CinemaAmber else ChalkWhite,
                            fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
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

            // Shared Channel Logo Upload Bar (visible on every tab)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val logoShapeClip = when (config.logoShape) {
                    com.example.data.LogoFrameShape.CIRCLE -> CircleShape
                    com.example.data.LogoFrameShape.ROUNDED -> RoundedCornerShape(14.dp)
                    com.example.data.LogoFrameShape.BADGE -> RoundedCornerShape(22.dp)
                    com.example.data.LogoFrameShape.ORIGINAL -> RoundedCornerShape(4.dp)
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(logoShapeClip)
                        .background(ObsidianBg)
                        .border(
                            width = if (config.logoBorderEnabled) 2.dp else 1.dp,
                            color = Color(config.primaryColorArgb),
                            shape = logoShapeClip
                        )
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
                            modifier = Modifier.size(68.dp).clip(logoShapeClip)
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.Image, contentDescription = "Upload channel logo", tint = CinemaAmber, modifier = Modifier.size(22.dp))
                            Text("Upload", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = config.channelName,
                        onValueChange = { config = config.copy(channelName = it) },
                        label = { Text("Channel / Brand Name") },
                        singleLine = true,
                        colors = brandFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(
                            onClick = {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f).height(40.dp).testTag("btn_upload_channel_logo")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (config.logoUri.isNullOrBlank()) "Upload Logo" else "Change Logo", color = ChalkWhite, style = MaterialTheme.typography.labelSmall)
                        }
                        if (!config.logoUri.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { config = config.copy(logoUri = null) },
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove logo", tint = ErrorCrimson, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (activeTab) {
                // =========================================================================
                // TAB 0: OUTRO STUDIO (Effects, Transitions, Fonts, Styles, Colors, Icons)
                // =========================================================================
                0 -> {
                    // Live Outro Card Preview (with live looping logo entrance scale & rotation)
                    val previewTitle = if (config.outroUppercase) config.channelName.uppercase() else config.channelName
                    val previewCta = if (config.outroUppercase) config.outroHeadline.uppercase() else config.outroHeadline
                    val (outroLogoAnimScale, outroLogoAnimRot, outroLogoAnimAlpha) = rememberLogoEntrancePreviewState(
                        preset = config.outroLogoEntrancePreset,
                        startScale = config.outroLogoEntranceStartScale,
                        startRotationDeg = config.outroLogoEntranceStartRotationDeg,
                        durationMs = config.outroLogoEntranceDurationMs,
                        easing = config.outroLogoEntranceEasing
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(config.outroBgColorArgb))
                            .border(1.5.dp, Color(config.primaryColorArgb), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                            .testTag("outro_live_preview_card"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "IN: ${config.outroMotion.label} · FX: ${config.outroTextEffect.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(config.accentColorArgb)
                            )
                            Text(
                                text = "OUT: ${config.outroExitTransition.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                        if (!config.logoUri.isNullOrBlank()) {
                            val shape = when (config.logoShape) {
                                com.example.data.LogoFrameShape.CIRCLE -> CircleShape
                                com.example.data.LogoFrameShape.ROUNDED -> RoundedCornerShape(12.dp)
                                com.example.data.LogoFrameShape.BADGE -> RoundedCornerShape(20.dp)
                                com.example.data.LogoFrameShape.ORIGINAL -> RoundedCornerShape(4.dp)
                            }
                            AsyncImage(
                                model = config.logoUri,
                                contentDescription = "Outro preview logo",
                                modifier = Modifier
                                    .size(54.dp)
                                    .graphicsLayer {
                                        scaleX = outroLogoAnimScale
                                        scaleY = outroLogoAnimScale
                                        rotationZ = outroLogoAnimRot
                                        alpha = outroLogoAnimAlpha
                                    }
                                    .clip(shape)
                                    .border(if (config.logoBorderEnabled) 2.dp else 0.dp, Color(config.primaryColorArgb), shape)
                            )
                        }
                        Text(
                            text = "${if (config.outroIcon.symbol.isNotEmpty()) "${config.outroIcon.symbol}  " else ""}$previewTitle",
                            fontFamily = previewFont,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (config.outroBold) FontWeight.ExtraBold else FontWeight.Medium,
                            fontStyle = if (config.outroItalic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                            color = Color(config.outroTextColorArgb)
                        )
                        Text(
                            text = previewCta,
                            fontFamily = previewFont,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(config.primaryColorArgb),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${config.outroBgStyle.label} · ${config.outroDurationMs / 1000L}s · Logo: ${config.outroLogoEntrancePreset.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LogoEntranceControlsSection(
                        title = "Outro Channel Logo Entrance (Scale & Rotation)",
                        tagPrefix = "outro_logo_entrance",
                        preset = config.outroLogoEntrancePreset,
                        startScale = config.outroLogoEntranceStartScale,
                        startRotationDeg = config.outroLogoEntranceStartRotationDeg,
                        durationMs = config.outroLogoEntranceDurationMs,
                        easing = config.outroLogoEntranceEasing,
                        onSelectPreset = { p ->
                            config = config.copy(
                                outroLogoEntrancePreset = p,
                                outroLogoEntranceStartScale = p.startScale,
                                outroLogoEntranceStartRotationDeg = p.startRotationDeg,
                                outroLogoEntranceDurationMs = p.durationMs,
                                outroLogoEntranceEasing = p.easing
                            )
                        },
                        onStartScaleChange = { config = config.copy(outroLogoEntranceStartScale = it) },
                        onStartRotationChange = { config = config.copy(outroLogoEntranceStartRotationDeg = it) },
                        onDurationChange = { config = config.copy(outroLogoEntranceDurationMs = it) },
                        onEasingChange = { config = config.copy(outroLogoEntranceEasing = it) },
                        onReset = {
                            config = config.copy(
                                outroLogoEntrancePreset = LogoEntrancePreset.NONE,
                                outroLogoEntranceStartScale = 1.0f,
                                outroLogoEntranceStartRotationDeg = 0f,
                                outroLogoEntranceDurationMs = 400L,
                                outroLogoEntranceEasing = KeyframeEasing.EASE_OUT
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // Outro Templates
                    Text("Outro Template", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.lumacut.shared.SharedOutroTemplate.entries.forEach { tpl ->
                            val picked = config.outroTemplate == tpl
                            val accent = Color(tpl.defaultAccentHex.removePrefix("#").toLongOrNull(16)?.or(0xFF000000L) ?: 0xFFFF0033L)
                            Column(
                                modifier = Modifier
                                    .width(138.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (picked) accent.copy(alpha = 0.18f) else ObsidianBg)
                                    .border(1.dp, if (picked) accent else BorderHairline, RoundedCornerShape(10.dp))
                                    .clickable { config = config.copy(outroTemplate = tpl, outroHeadline = tpl.defaultCta) }
                                    .padding(9.dp)
                            ) {
                                Text(tpl.label, style = MaterialTheme.typography.labelSmall, color = if (picked) accent else ChalkWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tpl.subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 12 Entrance Motions
                    Text("Entrance Motion (12)", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.OutroMotionPreset.entries.forEach { motion ->
                            val picked = config.outroMotion == motion
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(outroMotion = motion) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("outro_motion_${motion.name.lowercase()}")
                            ) {
                                Text(motion.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 5 Exit Transitions
                    Text("Exit Transition", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.OutroExitTransition.entries.forEach { exit ->
                            val picked = config.outroExitTransition == exit
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) TrackOverlayEmerald.copy(alpha = 0.2f) else ActiveRail)
                                    .border(1.dp, if (picked) TrackOverlayEmerald else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(outroExitTransition = exit) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(exit.label, style = MaterialTheme.typography.labelSmall, color = if (picked) TrackOverlayEmerald else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 10 Text Effects
                    Text("Text Effect (10)", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.OutroTextEffect.entries.forEach { fx ->
                            val picked = config.outroTextEffect == fx
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(outroTextEffect = fx) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(fx.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 8 Background Styles
                    Text("Background Style (8)", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.OutroBgStyle.entries.forEach { bg ->
                            val picked = config.outroBgStyle == bg
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(outroBgStyle = bg) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(bg.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 12 Custom Icons
                    Text("Custom Icon Badge (12)", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.example.data.OutroIconKind.entries.forEach { icon ->
                            val picked = config.outroIcon == icon
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(outroIcon = icon) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                                    .testTag("outro_icon_${icon.name.lowercase()}")
                            ) {
                                Text(
                                    text = if (icon.symbol.isNotEmpty()) "${icon.symbol} ${icon.label}" else icon.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (picked) CinemaAmber else ChalkWhite
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Fonts & Text Styles (Bold / Italic / UPPERCASE)
                    if (availableFonts.isNotEmpty()) {
                        Text("Outro Font", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableFonts.forEach { font ->
                                val picked = config.defaultFontId == font.id
                                val fam = remember(font.id, availableFonts) {
                                    com.example.media.FontResolver.resolveComposeFont(font.id, availableFonts)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (picked) AmberContainer else ActiveRail)
                                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                        .clickable { config = config.copy(defaultFontId = font.id) }
                                        .padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Text(font.displayName, fontFamily = fam, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            Triple("Bold", config.outroBold) { config = config.copy(outroBold = !config.outroBold) },
                            Triple("Italic", config.outroItalic) { config = config.copy(outroItalic = !config.outroItalic) },
                            Triple("UPPERCASE", config.outroUppercase) { config = config.copy(outroUppercase = !config.outroUppercase) }
                        ).forEach { (label, active, onToggle) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) AmberContainer else ActiveRail)
                                    .border(1.dp, if (active) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { onToggle() }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) CinemaAmber else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Accent & Text Color", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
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
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Card Background Color", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        bgPalette.forEach { argb ->
                            val picked = config.outroBgColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(if (picked) 2.5.dp else 1.dp, if (picked) CinemaAmber else BorderHairline, CircleShape)
                                    .clickable { config = config.copy(outroBgColorArgb = argb) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Outro Duration", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        Text("${(config.outroDurationMs / 1000f).roundToInt()}s", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    }
                    Slider(
                        value = config.outroDurationMs.toFloat(),
                        onValueChange = { config = config.copy(outroDurationMs = (it / 500f).roundToInt() * 500L) },
                        valueRange = 2000f..10000f,
                        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                    )

                    OutlinedTextField(
                        value = config.editorName,
                        onValueChange = { config = config.copy(editorName = it) },
                        label = { Text("Editor Credit") },
                        singleLine = true,
                        colors = brandFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = config.instagramHandle,
                            onValueChange = { config = config.copy(instagramHandle = it) },
                            label = { Text("Instagram") },
                            singleLine = true,
                            colors = brandFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = config.youtubeHandle,
                            onValueChange = { config = config.copy(youtubeHandle = it) },
                            label = { Text("YouTube") },
                            singleLine = true,
                            colors = brandFieldColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = config.outroHeadline,
                        onValueChange = { config = config.copy(outroHeadline = it) },
                        label = { Text("Outro Call-to-Action") },
                        singleLine = true,
                        colors = brandFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = config.introHeadline,
                        onValueChange = { config = config.copy(introHeadline = it) },
                        label = { Text("Intro Headline") },
                        singleLine = true,
                        colors = brandFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                onSaveBrandKit(config)
                                onInsertIntroCard(config)
                                savedFeedback = "Intro card inserted at 00:00"
                            },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("brand_kit_insert_intro_button")
                        ) {
                            Icon(Icons.Default.MovieFilter, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Intro", color = ChalkWhite)
                        }
                        Button(
                            onClick = {
                                onSaveBrandKit(config)
                                onInsertOutroCard(config)
                                savedFeedback = "${config.outroTemplate.label} outro inserted!"
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                            modifier = Modifier.weight(1.3f).height(48.dp).testTag("brand_kit_insert_outro_button")
                        ) {
                            Text("+ Add Outro to Timeline")
                        }
                    }
                }

                // =========================================================================
                // TAB 1: STANDALONE CHANNEL LOGO OVERLAY
                // =========================================================================
                1 -> {
                    // Live Looping Entrance Preview for Standalone Logo
                    val (logoAnimScale, logoAnimRot, logoAnimAlpha) = rememberLogoEntrancePreviewState(
                        preset = config.logoEntrancePreset,
                        startScale = config.logoEntranceStartScale,
                        startRotationDeg = config.logoEntranceStartRotationDeg,
                        durationMs = config.logoEntranceDurationMs,
                        easing = config.logoEntranceEasing
                    )
                    val previewShape = when (config.logoShape) {
                        com.example.data.LogoFrameShape.CIRCLE -> CircleShape
                        com.example.data.LogoFrameShape.ROUNDED -> RoundedCornerShape(14.dp)
                        com.example.data.LogoFrameShape.BADGE -> RoundedCornerShape(22.dp)
                        com.example.data.LogoFrameShape.ORIGINAL -> RoundedCornerShape(4.dp)
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
                            .testTag("standalone_logo_live_preview"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (!config.logoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = config.logoUri,
                                contentDescription = "Animated standalone logo preview",
                                modifier = Modifier
                                    .size(58.dp)
                                    .graphicsLayer {
                                        scaleX = logoAnimScale
                                        scaleY = logoAnimScale
                                        rotationZ = logoAnimRot
                                        alpha = logoAnimAlpha * config.watermarkOpacity
                                    }
                                    .clip(previewShape)
                                    .border(
                                        width = if (config.logoBorderEnabled) 2.dp else 0.dp,
                                        color = Color(config.primaryColorArgb),
                                        shape = previewShape
                                    )
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .graphicsLayer {
                                        scaleX = logoAnimScale
                                        scaleY = logoAnimScale
                                        rotationZ = logoAnimRot
                                        alpha = logoAnimAlpha
                                    }
                                    .clip(previewShape)
                                    .background(AmberContainer)
                                    .border(1.5.dp, CinemaAmber, previewShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Image,
                                    contentDescription = "Sample animated logo",
                                    tint = CinemaAmber,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "${config.logoEntrancePreset.label} · ${(config.logoEntranceStartScale * 100).roundToInt()}% · ${config.logoEntranceStartRotationDeg.roundToInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text("Logo Frame Shape", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.example.data.LogoFrameShape.entries.forEach { shape ->
                            val picked = config.logoShape == shape
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(logoShape = shape) }
                                    .padding(vertical = 8.dp)
                                    .testTag("logo_shape_${shape.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(shape.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite, maxLines = 1)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Corner Placement", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WatermarkCorner.entries.forEach { corner ->
                            val picked = config.watermarkCorner == corner
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) AmberContainer else ActiveRail)
                                    .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { config = config.copy(watermarkCorner = corner) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(corner.label, style = MaterialTheme.typography.labelSmall, color = if (picked) CinemaAmber else ChalkWhite)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (config.logoGlowEnabled) AmberContainer else ActiveRail)
                                .border(1.dp, if (config.logoGlowEnabled) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                .clickable { config = config.copy(logoGlowEnabled = !config.logoGlowEnabled) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (config.logoGlowEnabled) "Drop Glow: ON" else "Drop Glow: OFF", style = MaterialTheme.typography.labelSmall, color = if (config.logoGlowEnabled) CinemaAmber else ChalkWhite)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (config.logoBorderEnabled) AmberContainer else ActiveRail)
                                .border(1.dp, if (config.logoBorderEnabled) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                                .clickable { config = config.copy(logoBorderEnabled = !config.logoBorderEnabled) }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(if (config.logoBorderEnabled) "Brand Rim: ON" else "Brand Rim: OFF", style = MaterialTheme.typography.labelSmall, color = if (config.logoBorderEnabled) CinemaAmber else ChalkWhite)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Logo Size", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        Text("${(config.logoOverlayScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    }
                    Slider(
                        value = config.logoOverlayScale,
                        onValueChange = { config = config.copy(logoOverlayScale = it) },
                        valueRange = 0.05f..0.55f,
                        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Logo Opacity", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                        Text("${(config.watermarkOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    }
                    Slider(
                        value = config.watermarkOpacity,
                        onValueChange = { config = config.copy(watermarkOpacity = it) },
                        valueRange = 0.10f..1f,
                        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    LogoEntranceControlsSection(
                        title = "Entrance Scale & Rotation",
                        tagPrefix = "standalone_logo_entrance",
                        preset = config.logoEntrancePreset,
                        startScale = config.logoEntranceStartScale,
                        startRotationDeg = config.logoEntranceStartRotationDeg,
                        durationMs = config.logoEntranceDurationMs,
                        easing = config.logoEntranceEasing,
                        onSelectPreset = { p ->
                            config = config.copy(
                                logoEntrancePreset = p,
                                logoEntranceStartScale = p.startScale,
                                logoEntranceStartRotationDeg = p.startRotationDeg,
                                logoEntranceDurationMs = p.durationMs,
                                logoEntranceEasing = p.easing
                            )
                        },
                        onStartScaleChange = { config = config.copy(logoEntranceStartScale = it) },
                        onStartRotationChange = { config = config.copy(logoEntranceStartRotationDeg = it) },
                        onDurationChange = { config = config.copy(logoEntranceDurationMs = it) },
                        onEasingChange = { config = config.copy(logoEntranceEasing = it) },
                        onReset = {
                            config = config.copy(
                                logoEntrancePreset = LogoEntrancePreset.NONE,
                                logoEntranceStartScale = 1.0f,
                                logoEntranceStartRotationDeg = 0f,
                                logoEntranceDurationMs = 400L,
                                logoEntranceEasing = KeyframeEasing.EASE_OUT
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            if (config.logoUri.isNullOrBlank()) {
                                logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            } else {
                                onSaveBrandKit(config)
                                onInsertStandaloneLogo(config)
                                savedFeedback = "Channel logo overlay added to timeline!"
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_add_standalone_logo_timeline")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (config.logoUri.isNullOrBlank()) "Upload Channel Logo First" else "Add Logo Overlay to Timeline")
                    }
                }

                // =========================================================================
                // TAB 2: TEXT + LOGO BRAND WATERMARK
                // =========================================================================
                else -> {
                    Text("Custom Watermark Platform", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        com.lumacut.shared.SharedWatermarkPlatform.entries.forEach { platform ->
                            val picked = config.watermarkPlatform == platform
                            val accentLong = platform.defaultAccentHex.removePrefix("#").toLongOrNull(16)?.or(0xFF000000L) ?: 0xFFFF0033L
                            val chipColor = Color(accentLong)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) chipColor.copy(alpha = 0.22f) else ActiveRail)
                                    .border(1.dp, if (picked) chipColor else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable {
                                        config = config.copy(
                                            watermarkPlatform = platform,
                                            primaryColorArgb = accentLong,
                                            watermarkText = if (config.watermarkText.isBlank()) platform.placeholderText else config.watermarkText
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "${platform.badgePrefix} · ${platform.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (picked) chipColor else ChalkWhite,
                                    fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = config.watermarkText,
                        onValueChange = { config = config.copy(watermarkText = it) },
                        label = { Text("Watermark Handle (@insta / YouTube / Page)") },
                        placeholder = { Text(config.watermarkPlatform.placeholderText) },
                        singleLine = true,
                        colors = brandFieldColors(),
                        modifier = Modifier.fillMaxWidth().testTag("brand_watermark_text_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Opacity: ${(config.watermarkOpacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                        Text("Scale: ${(config.watermarkScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                    }
                    Slider(
                        value = config.watermarkOpacity,
                        onValueChange = { config = config.copy(watermarkOpacity = it) },
                        valueRange = 0.15f..1f,
                        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                    )
                    Slider(
                        value = config.watermarkScale,
                        onValueChange = { config = config.copy(watermarkScale = it) },
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail)
                    )

                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onSaveBrandKit(config)
                            onInsertWatermark(config)
                            savedFeedback = "Watermark & logo inserted across timeline"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("brand_kit_apply_watermark_button")
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Apply Watermark + Logo to Timeline")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    onSaveBrandKit(config)
                    savedFeedback = "Brand Kit & Outro saved for '${config.channelName}'"
                },
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("brand_kit_save_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Save Defaults", color = ChalkWhite)
            }
        }
    }
}

@Composable
private fun rememberLogoEntrancePreviewState(
    preset: LogoEntrancePreset,
    startScale: Float,
    startRotationDeg: Float,
    durationMs: Long,
    easing: KeyframeEasing
): Triple<Float, Float, Float> {
    val s0 = startScale.coerceIn(0.10f, 2.50f)
    val r0 = startRotationDeg.coerceIn(-360f, 360f)
    val isStatic = preset == LogoEntrancePreset.NONE &&
        kotlin.math.abs(s0 - 1.0f) <= 0.01f &&
        kotlin.math.abs(r0) <= 0.5f
    if (isStatic) return Triple(1f, 0f, 1f)

    val dur = durationMs.coerceIn(150L, 2_000L).toInt()
    val holdMs = 900
    val cycleMs = dur + holdMs
    val transition = rememberInfiniteTransition(label = "logo_entrance_preview")
    val elapsed by transition.animateFloat(
        initialValue = 0f,
        targetValue = cycleMs.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = cycleMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_entrance_elapsed"
    )
    val rawT = (elapsed / dur.toFloat()).coerceIn(0f, 1f)
    val eased = KeyframeEvaluator.applyEasing(rawT, easing)
    val scale = (s0 + (1f - s0) * eased).coerceIn(0.05f, 3.0f)
    val rot = r0 * (1f - eased)
    val alpha = rawT.coerceIn(0f, 1f)
    return Triple(scale, rot, alpha)
}

@Composable
private fun LogoEntranceControlsSection(
    title: String,
    tagPrefix: String,
    preset: LogoEntrancePreset,
    startScale: Float,
    startRotationDeg: Float,
    durationMs: Long,
    easing: KeyframeEasing,
    onSelectPreset: (LogoEntrancePreset) -> Unit,
    onStartScaleChange: (Float) -> Unit,
    onStartRotationChange: (Float) -> Unit,
    onDurationChange: (Long) -> Unit,
    onEasingChange: (KeyframeEasing) -> Unit,
    onReset: () -> Unit
) {
    val easingChoices = remember {
        listOf(
            KeyframeEasing.LINEAR,
            KeyframeEasing.EASE_OUT,
            KeyframeEasing.EASE_IN_OUT,
            KeyframeEasing.SPRING,
            KeyframeEasing.BOUNCE
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("${tagPrefix}_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = ChalkWhite,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { onReset() }
                    .padding(horizontal = 12.dp)
                    .testTag("${tagPrefix}_reset"),
                contentAlignment = Alignment.Center
            ) {
                Text("Reset", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LogoEntrancePreset.entries.forEach { item ->
                val picked = preset == item
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (picked) AmberContainer else ActiveRail)
                        .border(1.dp, if (picked) CinemaAmber else BorderHairline, RoundedCornerShape(8.dp))
                        .clickable { onSelectPreset(item) }
                        .padding(horizontal = 12.dp)
                        .testTag("${tagPrefix}_preset_${item.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (picked) CinemaAmber else ChalkWhite,
                        fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Start Scale", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                Text("${(startScale * 100f).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
            }
            Slider(
                value = startScale.coerceIn(0.10f, 2.50f),
                onValueChange = onStartScaleChange,
                valueRange = 0.10f..2.50f,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail),
                modifier = Modifier.testTag("${tagPrefix}_scale_slider")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Start Rotation", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                Text("${startRotationDeg.roundToInt()}°", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
            }
            Slider(
                value = startRotationDeg.coerceIn(-360f, 360f),
                onValueChange = { onStartRotationChange((it / 5f).roundToInt() * 5f) },
                valueRange = -360f..360f,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail),
                modifier = Modifier.testTag("${tagPrefix}_rotation_slider")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Entrance Duration", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                Text("${durationMs}ms", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
            }
            Slider(
                value = durationMs.coerceIn(150L, 2_000L).toFloat(),
                onValueChange = { onDurationChange(((it / 10f).roundToInt() * 10L).coerceIn(150L, 2_000L)) },
                valueRange = 150f..2_000f,
                colors = SliderDefaults.colors(thumbColor = CinemaAmber, activeTrackColor = CinemaAmber, inactiveTrackColor = ActiveRail),
                modifier = Modifier.testTag("${tagPrefix}_duration_slider")
            )
        }

        Text("Easing Curve", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            easingChoices.forEach { curve ->
                val picked = easing == curve
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (picked) TrackOverlayEmerald.copy(alpha = 0.2f) else ActiveRail)
                        .border(1.dp, if (picked) TrackOverlayEmerald else BorderHairline, RoundedCornerShape(8.dp))
                        .clickable { onEasingChange(curve) }
                        .padding(horizontal = 12.dp)
                        .testTag("${tagPrefix}_easing_${curve.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = curve.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (picked) TrackOverlayEmerald else ChalkWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun brandFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = CinemaAmber,
    unfocusedBorderColor = BorderHairline,
    focusedTextColor = ChalkWhite,
    unfocusedTextColor = ChalkWhite
)

package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AddOnCategory
import com.example.data.AddOnPackCatalog
import com.example.model.FeatureHelpTopic
import com.example.model.MainClip
import com.example.model.TransitionCategory
import com.example.model.TransitionEasing
import com.example.model.TransitionSpec
import com.example.model.TransitionType
import com.example.model.TransitionVisualEvaluator
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.OnAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.StudioTeal
import java.util.Locale

/**
 * Full-featured Transition Picker Modal allowing creators to live-preview and apply
 * 54 transitions (Cross-Dissolve, Wipes, Slides, Zooms, 3D Spins, Cinema FX, Glitch, Shapes)
 * between two clips on the timeline, with downloadable Add-On pack integration.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransitionPickerModal(
    clips: List<MainClip>,
    selectedClipId: String?,
    installedPackIds: Set<String>,
    onSelectSeamClip: (String) -> Unit,
    onApplyTransition: (clipId: String, spec: TransitionSpec) -> Unit,
    onApplyToAllCuts: (TransitionSpec) -> Unit,
    onPreviewOnTimeline: (clipId: String) -> Unit,
    onOpenAddOnStore: (AddOnCategory) -> Unit,
    onPreviewTransition: (TransitionType?) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val seams = remember(clips) {
        if (clips.size < 2) emptyList()
        else (0 until clips.size - 1).map { idx -> Triple(idx, clips[idx], clips[idx + 1]) }
    }
    val activeSeam = seams.firstOrNull { it.second.id == selectedClipId } ?: seams.firstOrNull()
    val currentSpec = activeSeam?.second?.transitionToNext ?: TransitionSpec()

    var previewType by remember(activeSeam?.second?.id, currentSpec.type) {
        mutableStateOf(currentSpec.type)
    }
    var durationMs by remember(activeSeam?.second?.id, currentSpec.durationMs) {
        mutableStateOf(currentSpec.durationMs.coerceIn(200L, 2000L))
    }
    var selectedEasing by remember(activeSeam?.second?.id, currentSpec.easing) {
        mutableStateOf(currentSpec.easing)
    }
    var activeCategory by remember { mutableStateOf(TransitionCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var isPreviewPlaying by remember { mutableStateOf(true) }
    var manualProgress by remember { mutableFloatStateOf(0.5f) }

    LaunchedEffect(previewType) {
        onPreviewTransition(if (previewType == TransitionType.NONE) null else previewType)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onPreviewTransition(null) }
    }

    val filteredTransitions = remember(activeCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val byCat = if (activeCategory == TransitionCategory.ALL) {
            TransitionType.entries
        } else {
            listOf(TransitionType.NONE) + TransitionType.entries.filter {
                it != TransitionType.NONE && it.category == activeCategory
            }
        }
        if (q.isEmpty()) byCat else byCat.filter {
            it.displayName.lowercase().contains(q) || it.category.label.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSlate,
        contentColor = StudioInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("transition_picker_modal"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header with ? Help + Add-Ons shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Transition Studio (${TransitionType.entries.size} FX)",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeSeam != null) {
                            "Cut #${activeSeam.first + 1}: ${activeSeam.second.displayName.take(12)} → ${activeSeam.third.displayName.take(12)}"
                        } else {
                            "Add at least 2 clips on V1 to apply seam transitions"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(CinemaAmber.copy(alpha = 0.16f))
                            .border(1.dp, CinemaAmber.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                            .clickable { onOpenAddOnStore(AddOnCategory.TRANSITIONS) }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                            .testTag("transition_modal_addons_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "More transition packs",
                                tint = CinemaAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Packs",
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    FeatureHelpButton(topic = FeatureHelpTopic.TRANSITIONS)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("transition_modal_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close transitions", tint = StudioMuted)
                    }
                }
            }

            // Seam selector chips if multiple cuts exist
            if (seams.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    seams.forEach { (idx, fromClip, toClip) ->
                        val selected = fromClip.id == activeSeam?.second?.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (selected) CinemaAmber.copy(alpha = 0.18f) else StudioCard)
                                .border(
                                    1.dp,
                                    if (selected) CinemaAmber else StudioBorder,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable { onSelectSeamClip(fromClip.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("transition_modal_seam_$idx")
                        ) {
                            Text(
                                text = "Cut ${idx + 1}: ${fromClip.displayName.take(7)} → ${toClip.displayName.take(7)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) CinemaAmber else StudioInk,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Live Animated Dual-Clip Transition Preview Stage
            LiveTransitionPreviewStage(
                transitionType = previewType,
                durationMs = durationMs,
                easing = selectedEasing,
                isPlaying = isPreviewPlaying,
                manualProgress = manualProgress,
                onTogglePlay = { isPreviewPlaying = !isPreviewPlaying },
                onScrub = {
                    isPreviewPlaying = false
                    manualProgress = it
                },
                clipALabel = activeSeam?.second?.displayName?.take(10) ?: "Clip A",
                clipBLabel = activeSeam?.third?.displayName?.take(10) ?: "Clip B"
            )

            // Search bar + Category tabs
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search 54 transitions (dissolve, wipe, slide, 3D...)", color = StudioMuted, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = StudioMuted, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioObsidian,
                    unfocusedContainerColor = StudioObsidian,
                    focusedTextColor = StudioInk,
                    unfocusedTextColor = StudioInk
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transition_modal_search")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransitionCategory.entries.forEach { cat ->
                    val selected = cat == activeCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) CinemaAmber.copy(alpha = 0.2f) else StudioCard)
                            .border(
                                1.dp,
                                if (selected) CinemaAmber else StudioBorder,
                                RoundedCornerShape(9.dp)
                            )
                            .clickable { activeCategory = cat }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("transition_modal_cat_${cat.name.lowercase()}")
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) CinemaAmber else StudioInk,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            // 3-Column Transition Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 170.dp, max = 235.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTransitions, key = { it.name }) { type ->
                    val unlocked = type.requiredPackId == null || type.requiredPackId in installedPackIds
                    val isSelected = type == previewType
                    val packName = AddOnPackCatalog.packForId(type.requiredPackId)?.title

                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) CinemaAmber.copy(alpha = 0.16f)
                                else StudioCard
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = when {
                                    isSelected -> CinemaAmber
                                    !unlocked -> StudioBorder.copy(alpha = 0.65f)
                                    else -> StudioBorder
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                if (unlocked) {
                                    previewType = type
                                    isPreviewPlaying = true
                                } else {
                                    onOpenAddOnStore(AddOnCategory.TRANSITIONS)
                                }
                            }
                            .padding(8.dp)
                            .testTag("transition_modal_item_${type.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF1E3A8A),
                                            Color(0xFF0E7490),
                                            Color(0xFFD97706)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!unlocked) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(StudioObsidian.copy(alpha = 0.85f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = "Locked add-on: ${packName ?: "Pack"}",
                                        tint = CinemaAmber,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Add-On",
                                        fontSize = 9.sp,
                                        color = CinemaAmber,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = type.category.label.take(6).uppercase(),
                                    fontSize = 9.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = type.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) CinemaAmber else StudioInk,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Duration Presets + Slider
            if (previewType != TransitionType.NONE) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioCard)
                        .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Duration: ${String.format(Locale.US, "%.2fs", durationMs / 1000f)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = StudioInk,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(300L to "0.3s", 600L to "0.6s", 1000L to "1.0s", 1500L to "1.5s").forEach { (ms, label) ->
                                val active = durationMs == ms
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (active) CinemaAmber.copy(alpha = 0.22f) else StudioObsidian)
                                        .border(1.dp, if (active) CinemaAmber else StudioBorder, RoundedCornerShape(7.dp))
                                        .clickable { durationMs = ms }
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        color = if (active) CinemaAmber else StudioMuted,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    Slider(
                        value = durationMs.toFloat(),
                        onValueChange = { durationMs = ((it / 50f).toInt() * 50L).coerceIn(200L, 2000L) },
                        valueRange = 200f..2000f,
                        colors = SliderDefaults.colors(
                            thumbColor = CinemaAmber,
                            activeTrackColor = CinemaAmber,
                            inactiveTrackColor = StudioObsidian
                        ),
                        modifier = Modifier.testTag("transition_modal_duration_slider")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Easing:",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioMuted
                        )
                        TransitionEasing.entries.forEach { curve ->
                            val isActive = selectedEasing == curve
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (isActive) CinemaAmber.copy(alpha = 0.22f) else StudioObsidian)
                                    .border(1.dp, if (isActive) CinemaAmber else StudioBorder, RoundedCornerShape(7.dp))
                                    .clickable { selectedEasing = curve }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("transition_modal_easing_${curve.name.lowercase()}")
                            ) {
                                Text(
                                    text = curve.displayName,
                                    fontSize = 10.sp,
                                    color = if (isActive) CinemaAmber else StudioMuted,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Action Footer
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val seam = activeSeam ?: return@OutlinedButton
                        val spec = TransitionSpec(previewType, durationMs, selectedEasing)
                        onApplyTransition(seam.second.id, spec)
                        onPreviewOnTimeline(seam.second.id)
                        onDismiss()
                    },
                    enabled = activeSeam != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("transition_modal_preview_timeline")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = StudioTeal, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Preview", color = StudioTeal, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                OutlinedButton(
                    onClick = {
                        onApplyToAllCuts(TransitionSpec(previewType, durationMs, selectedEasing))
                        onDismiss()
                    },
                    enabled = seams.isNotEmpty(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("transition_modal_apply_all")
                ) {
                    Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("All Cuts", color = CinemaAmber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        val seam = activeSeam ?: return@Button
                        onApplyTransition(seam.second.id, TransitionSpec(previewType, durationMs, selectedEasing))
                        onDismiss()
                    },
                    enabled = activeSeam != null,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaAmber,
                        contentColor = OnAmber
                    ),
                    modifier = Modifier
                        .weight(1.1f)
                        .height(46.dp)
                        .testTag("transition_modal_apply")
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun LiveTransitionPreviewStage(
    transitionType: TransitionType,
    durationMs: Long,
    easing: TransitionEasing,
    isPlaying: Boolean,
    manualProgress: Float,
    onTogglePlay: () -> Unit,
    onScrub: (Float) -> Unit,
    clipALabel: String,
    clipBLabel: String
) {
    val infinite = rememberInfiniteTransition(label = "transition_live_preview")
    val animProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (durationMs.coerceIn(300L, 2000L) + 450L).toInt(),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "transition_progress"
    )
    val progress = if (isPlaying) animProgress else manualProgress
    val visual = remember(transitionType, progress, easing) {
        TransitionVisualEvaluator.evaluate(transitionType, progress, easing = easing)
    }
    val inIncomingHalf = progress >= 0.5f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioObsidian)
            .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xFF090B10))
                .testTag("transition_live_preview_canvas")
        ) {
            // Partner layer behind
            if (visual.showPartnerBehind && visual.partnerAlpha > 0.01f) {
                PreviewMockClipCard(
                    isClipB = !inIncomingHalf,
                    label = if (!inIncomingHalf) clipBLabel else clipALabel,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = visual.partnerAlpha.coerceIn(0f, 1f)
                            translationX = visual.partnerTranslationXFrac * size.width
                            translationY = visual.partnerTranslationYFrac * size.height
                            scaleX = visual.partnerScale
                            scaleY = visual.partnerScale
                            rotationZ = visual.partnerRotationDegrees
                        }
                )
            }

            // Active layer in front
            PreviewMockClipCard(
                isClipB = inIncomingHalf,
                label = if (inIncomingHalf) clipBLabel else clipALabel,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = visual.activeAlpha.coerceIn(0f, 1f)
                        translationX = visual.activeTranslationXFrac * size.width
                        translationY = visual.activeTranslationYFrac * size.height
                        scaleX = visual.activeScaleX
                        scaleY = visual.activeScaleY
                        rotationZ = visual.activeRotationDegrees
                    }
            )

            // FX veils (dip black/white/gold, film burn, light leak, glitch, wipe bar)
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (visual.wipeClipStartFrac > 0.01f || visual.wipeClipEndFrac < 0.99f) {
                    val xEdge = if (visual.wipeClipStartFrac > 0.01f) {
                        visual.wipeClipStartFrac * size.width
                    } else {
                        visual.wipeClipEndFrac * size.width
                    }
                    drawLine(
                        color = CinemaAmber,
                        start = Offset(xEdge, 0f),
                        end = Offset(xEdge, size.height),
                        strokeWidth = 3f
                    )
                }
                if (visual.wipeClipTopFrac > 0.01f || visual.wipeClipBottomFrac < 0.99f) {
                    val yEdge = if (visual.wipeClipTopFrac > 0.01f) {
                        visual.wipeClipTopFrac * size.height
                    } else {
                        visual.wipeClipBottomFrac * size.height
                    }
                    drawLine(
                        color = CinemaAmber,
                        start = Offset(0f, yEdge),
                        end = Offset(size.width, yEdge),
                        strokeWidth = 3f
                    )
                }
                if (visual.dipBlackAlpha > 0.01f) {
                    drawRect(Color.Black.copy(alpha = visual.dipBlackAlpha))
                }
                if (visual.dipWhiteAlpha > 0.01f) {
                    drawRect(Color.White.copy(alpha = visual.dipWhiteAlpha))
                }
                if (visual.dipGoldAlpha > 0.01f) {
                    drawRect(Color(0xFFF59E0B).copy(alpha = visual.dipGoldAlpha))
                }
                if (visual.filmBurnStrength > 0.02f) {
                    drawRect(
                        Brush.radialGradient(
                            listOf(
                                Color(0xFFFFF7AE).copy(alpha = 0.8f * visual.filmBurnStrength),
                                Color(0xFFF97316).copy(alpha = 0.55f * visual.filmBurnStrength),
                                Color.Transparent
                            )
                        )
                    )
                }
                if (visual.lightLeakStrength > 0.02f || visual.prismFlareStrength > 0.02f) {
                    val str = maxOf(visual.lightLeakStrength, visual.prismFlareStrength)
                    drawRect(
                        Brush.horizontalGradient(
                            listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.35f * str),
                                Color(0xFFFDE047).copy(alpha = 0.45f * str),
                                Color(0xFFF43F5E).copy(alpha = 0.35f * str)
                            )
                        )
                    )
                }
                if (visual.glitchStrength > 0.02f) {
                    val g = visual.glitchStrength
                    for (i in 0 until 5) {
                        val y = (i / 5f) * size.height
                        drawRect(
                            color = (if (i % 2 == 0) Color(0xFF00E5FF) else Color(0xFFFF2D55)).copy(alpha = 0.3f * g),
                            topLeft = Offset(0f, y),
                            size = Size(size.width, size.height / 7f)
                        )
                    }
                }
            }

            // Live badge overlay
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "LIVE • ${transitionType.displayName}",
                    fontSize = 10.sp,
                    color = CinemaAmber,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(CinemaAmber.copy(alpha = 0.2f))
                    .clickable(onClick = onTogglePlay)
                    .testTag("transition_preview_play_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause transition preview" else "Play transition preview",
                    tint = CinemaAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
            Slider(
                value = progress,
                onValueChange = onScrub,
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = CinemaAmber,
                    activeTrackColor = CinemaAmber,
                    inactiveTrackColor = StudioCard
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = StudioMuted,
                modifier = Modifier.width(34.dp)
            )
        }
    }
}

@Composable
private fun PreviewMockClipCard(
    isClipB: Boolean,
    label: String,
    modifier: Modifier = Modifier
) {
    val gradient = if (!isClipB) {
        Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0E7490), Color(0xFF0F172A)))
    } else {
        Brush.linearGradient(listOf(Color(0xFFB45309), Color(0xFFBE185D), Color(0xFF1E1B4B)))
    }
    Box(
        modifier = modifier.background(gradient),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (!isClipB) "CLIP A" else "CLIP B",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                letterSpacing = 1.4.sp
            )
            Text(
                text = label,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AddOnCategory
import com.example.media.FrameThumbnailExtractor
import com.example.model.ColorAdjustments
import com.example.model.ColorMatrixEngine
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
import kotlin.math.roundToInt

enum class FilterGalleryCategory(val label: String) {
    ALL("All (24)"),
    CINEMA("Cinema"),
    FILM_STOCK("35mm Film"),
    NEON("Neon & Night"),
    TRAVEL("Travel & Creator")
}

private fun FilterPreset.galleryCategory(): FilterGalleryCategory = when (requiredPackId) {
    null -> FilterGalleryCategory.CINEMA
    "pack_filter_film_stock" -> FilterGalleryCategory.FILM_STOCK
    "pack_filter_neon_cyber" -> FilterGalleryCategory.NEON
    else -> FilterGalleryCategory.TRAVEL
}

/**
 * Loads the live current frame [ImageBitmap] for [clip] at [localTimelineMs]
 * so both the compact FilterInspector strip and the full Visual Filter Gallery
 * render real-time color-graded thumbnails of the user's actual footage.
 */
@Composable
fun rememberLiveClipFrameBitmap(
    clip: MainClip?,
    localTimelineMs: Long,
    maxDim: Int = 360
): ImageBitmap? {
    val context = LocalContext.current
    val bucket = (localTimelineMs / 350L)
    var frameBitmap by remember(clip?.id) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(clip?.id, clip?.uri, bucket) {
        if (clip == null) {
            frameBitmap = null
        } else {
            val bmp = FrameThumbnailExtractor.extractClipFrameBitmap(
                context = context,
                clip = clip,
                localTimelineMs = localTimelineMs,
                maxDim = maxDim
            )
            if (bmp != null) {
                frameBitmap = bmp.asImageBitmap()
            }
        }
    }
    return frameBitmap
}

/**
 * Real-Time Visual Filter Gallery Modal displaying live color-graded thumbnails
 * rendered directly onto the user's current playhead frame before applying.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisualFilterGalleryModal(
    clip: MainClip?,
    localTimelineMs: Long,
    currentPreset: FilterPreset,
    currentIntensity: Float,
    installedPackIds: Set<String>,
    onApplyFilter: (FilterPreset, Float) -> Unit,
    onApplyToAllClips: (FilterPreset, Float) -> Unit,
    onOpenAddOnStore: (AddOnCategory) -> Unit,
    onPreviewFilter: (FilterPreset?) -> Unit = {},
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val liveFrame = rememberLiveClipFrameBitmap(clip = clip, localTimelineMs = localTimelineMs, maxDim = 480)

    var selectedPreset by remember(currentPreset) { mutableStateOf(currentPreset) }
    var selectedIntensity by remember(currentIntensity) { mutableFloatStateOf(currentIntensity.coerceIn(0f, 1f)) }
    var selectedCategory by remember { mutableStateOf(FilterGalleryCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var holdingCompareOriginal by remember { mutableStateOf(false) }

    LaunchedEffect(selectedPreset, holdingCompareOriginal) {
        onPreviewFilter(if (holdingCompareOriginal) FilterPreset.ORIGINAL else selectedPreset)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onPreviewFilter(null) }
    }

    val filteredPresets = remember(selectedCategory, searchQuery) {
        FilterPreset.entries.filter { preset ->
            val catMatch = selectedCategory == FilterGalleryCategory.ALL ||
                preset.galleryCategory() == selectedCategory
            val qMatch = searchQuery.isBlank() ||
                preset.displayName.contains(searchQuery.trim(), ignoreCase = true)
            catMatch && qMatch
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
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("visual_filter_gallery_modal")
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Visual Filter Gallery",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Real-time color grading preview on your current frame",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FeatureHelpButton(topic = FeatureHelpTopic.FILTER_GALLERY)
                    OutlinedButton(
                        onClick = { onOpenAddOnStore(AddOnCategory.FILTERS) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("filter_gallery_addons_button")
                    ) {
                        Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(14.dp), tint = CinemaAmber)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Packs", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Large Live Graded Frame Hero with Hold-to-Compare Original
            val heroColorFilter = remember(selectedPreset, selectedIntensity, holdingCompareOriginal) {
                if (holdingCompareOriginal || selectedPreset == FilterPreset.ORIGINAL) {
                    null
                } else {
                    ColorMatrixEngine.toComposeColorFilter(selectedPreset, selectedIntensity, ColorAdjustments())
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(168.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                    .testTag("filter_gallery_hero_preview"),
                contentAlignment = Alignment.Center
            ) {
                if (liveFrame != null) {
                    Image(
                        bitmap = liveFrame,
                        contentDescription = "Live graded frame preview",
                        contentScale = ContentScale.Crop,
                        colorFilter = heroColorFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(selectedPreset.swatchHex), ObsidianBg)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = selectedPreset.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkWhite
                        )
                    }
                }

                // Bottom gradient badge + Hold-to-Compare button
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, ObsidianBg.copy(alpha = 0.85f))
                            )
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (holdingCompareOriginal) "ORIGINAL (UNGRADED)" else "${selectedPreset.displayName} • ${(selectedIntensity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (holdingCompareOriginal) ChalkWhite else CinemaAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(ActiveRail.copy(alpha = 0.9f))
                            .border(1.dp, CinemaAmber.copy(alpha = 0.7f), CircleShape)
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        holdingCompareOriginal = true
                                        tryAwaitRelease()
                                        holdingCompareOriginal = false
                                    }
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("filter_gallery_compare_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Compare, contentDescription = "Hold to compare", tint = CinemaAmber, modifier = Modifier.size(14.dp))
                        Text("Hold Compare", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    }
                }
            }

            // Intensity Slider
            if (selectedPreset != FilterPreset.ORIGINAL) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Strength", style = MaterialTheme.typography.labelSmall, color = SilverMuted, modifier = Modifier.width(62.dp))
                    Slider(
                        value = selectedIntensity,
                        onValueChange = { selectedIntensity = it },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = CinemaAmber,
                            activeTrackColor = CinemaAmber,
                            inactiveTrackColor = ActiveRail
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("filter_gallery_intensity_slider")
                    )
                    Text("${(selectedIntensity * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = CinemaAmber, modifier = Modifier.width(38.dp))
                }
            } else {
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Search + Category Pills
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search 24 color presets…", style = MaterialTheme.typography.bodySmall) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("filter_gallery_search_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterGalleryCategory.entries.forEach { cat ->
                    val active = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) AmberContainer else ActiveRail)
                            .border(1.dp, if (active) CinemaAmber else BorderHairline, CircleShape)
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("filter_cat_${cat.name.lowercase()}")
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) CinemaAmber else SilverMuted,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3-Column Live-Frame Thumbnail Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .testTag("filter_gallery_grid")
            ) {
                items(filteredPresets, key = { it.name }) { preset ->
                    val isSelected = preset == selectedPreset
                    val isLocked = preset.requiredPackId != null && preset.requiredPackId !in installedPackIds
                    val thumbColorFilter = remember(preset) {
                        ColorMatrixEngine.toComposeColorFilter(preset, 1f, ColorAdjustments())
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                if (isLocked) {
                                    onOpenAddOnStore(AddOnCategory.FILTERS)
                                } else {
                                    selectedPreset = preset
                                }
                            }
                            .testTag("gallery_filter_${preset.name.lowercase()}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ObsidianBg)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (liveFrame != null) {
                                Image(
                                    bitmap = liveFrame,
                                    contentDescription = preset.displayName,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = thumbColorFilter,
                                    alpha = if (isLocked) 0.45f else 1f,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(preset.swatchHex), ObsidianBg)
                                            )
                                        )
                                )
                            }
                            if (isLocked) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBg.copy(alpha = 0.78f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = "Locked add-on", tint = CinemaAmber, modifier = Modifier.size(14.dp))
                                }
                            } else if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(CinemaAmber),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = OnAmber, modifier = Modifier.size(13.dp))
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) CinemaAmber else ChalkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Apply Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onApplyToAllClips(selectedPreset, selectedIntensity)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("filter_gallery_apply_all_button")
                ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply All", color = ChalkWhite)
                }
                Button(
                    onClick = {
                        onApplyFilter(selectedPreset, selectedIntensity)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaAmber,
                        contentColor = OnAmber
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("filter_gallery_apply_button")
                ) {
                    Text("Apply ${selectedPreset.displayName}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

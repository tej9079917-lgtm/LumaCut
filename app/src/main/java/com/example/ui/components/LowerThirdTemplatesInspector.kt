package com.example.ui.components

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.media.FontResolver
import com.example.model.FeatureHelpTopic
import com.example.model.LowerThirdTemplate
import com.example.model.OutroTemplatePreset
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.StudioFont
import com.example.model.TextMotionEvaluator
import com.example.model.TitlePreviewSpec
import com.example.model.TitleTemplateCategory
import com.example.model.formatShortDuration
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnAmber
import com.example.ui.theme.SilverMuted

@Composable
fun LowerThirdTemplatesInspector(
    availableFonts: List<StudioFont>,
    onInsertTemplate: (LowerThirdTemplate) -> Unit,
    onClose: () -> Unit,
    timelineTitles: List<OverlayLayer> = emptyList(),
    selectedOverlayId: String? = null,
    previewTitleSpec: TitlePreviewSpec? = null,
    onPreviewTitle: (TitlePreviewSpec?) -> Unit = {},
    onAddBlankTitle: () -> Unit = {},
    onEditTitle: (String) -> Unit = {},
    onDuplicateTitle: (String) -> Unit = {},
    onDeleteTitle: (String) -> Unit = {},
    onInsertOutroTemplate: (OutroTemplatePreset) -> Unit = {}
) {
    DisposableEffect(Unit) {
        onDispose { onPreviewTitle(null) }
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Titles (40), 1 = Outros (14)
    var selectedCategory by remember { mutableStateOf(TitleTemplateCategory.ALL) }
    var searchQuery by remember { mutableStateOf("") }

    val textOverlays = remember(timelineTitles) {
        timelineTitles.filter { it.type == OverlayType.TEXT }.sortedBy { it.startTimeMs }
    }
    val filteredTitles = remember(selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        LowerThirdTemplate.entries.filter { tpl ->
            val catOk = selectedCategory == TitleTemplateCategory.ALL || tpl.category == selectedCategory
            val qOk = q.isEmpty() ||
                tpl.displayName.lowercase().contains(q) ||
                tpl.subtitle.lowercase().contains(q) ||
                tpl.category.label.lowercase().contains(q) ||
                tpl.motionPreset.displayName.lowercase().contains(q)
            catOk && qOk
        }
    }
    val filteredOutros = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        OutroTemplatePreset.entries.filter { tpl ->
            q.isEmpty() ||
                tpl.displayName.lowercase().contains(q) ||
                tpl.subtitle.lowercase().contains(q) ||
                tpl.categoryLabel.lowercase().contains(q)
        }
    }

    val cardInf = rememberInfiniteTransition(label = "title_card_loop")
    val cardPhase by cardInf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "title_card_phase"
    )

    Surface(
        color = InspectorCharcoal,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lower_third_templates_inspector")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) {
            InspectorHeader(
                title = "Titles & Outros Library",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.LOWER_THIRDS,
                trailingAction = {
                    TextButton(
                        onClick = {
                            onPreviewTitle(null)
                            onAddBlankTitle()
                        },
                        modifier = Modifier.testTag("btn_add_blank_title")
                    ) {
                        Text("+ Blank Title", style = MaterialTheme.typography.labelMedium, color = CinemaAmber)
                    }
                }
            )

            // 1. Mode Switch: Titles | Outros
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Titles (${LowerThirdTemplate.entries.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberContainer,
                        selectedLabelColor = CinemaAmber
                    ),
                    modifier = Modifier.testTag("chip_tab_titles")
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Outros (${OutroTemplatePreset.entries.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberContainer,
                        selectedLabelColor = CinemaAmber
                    ),
                    modifier = Modifier.testTag("chip_tab_outros")
                )
            }

            // 2. Instant keyword search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                singleLine = true,
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = "Search presets", tint = SilverMuted)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search", tint = SilverMuted)
                        }
                    }
                },
                placeholder = {
                    Text(
                        if (activeTab == 0) "Search titles, styles, motions…" else "Search end cards & outros…",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite,
                    focusedContainerColor = ObsidianBg,
                    unfocusedContainerColor = ObsidianBg
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .testTag("input_title_template_search")
            )

            // 3. Category filter chips (Titles tab)
            if (activeTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TitleTemplateCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = CinemaAmber,
                                selectedLabelColor = OnAmber
                            ),
                            modifier = Modifier.testTag("chip_title_cat_${cat.name.lowercase()}")
                        )
                    }
                }
            }

            // 4. Active Timeline Titles Manager (Edit / Duplicate / Delete)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                    .padding(10.dp)
                    .testTag("active_timeline_titles_section"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Active Timeline Titles (${textOverlays.size})",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = CinemaAmber
                )
                if (textOverlays.isEmpty()) {
                    Text(
                        text = "No titles on timeline yet. Tap Preview to see any template live on the monitor, then tap + Add.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                } else {
                    textOverlays.forEachIndexed { idx, ov ->
                        val isSelected = ov.id == selectedOverlayId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) AmberContainer.copy(alpha = 0.4f) else InspectorCharcoal)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onEditTitle(ov.id) }
                                .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("active_title_row_$idx"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ov.text.ifBlank { "(Untitled)" }.replace("\n", " "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChalkWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatShortDuration(ov.startTimeMs)} – ${formatShortDuration(ov.endTimeMs)} • ${ov.textMotionPreset.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onEditTitle(ov.id) },
                                modifier = Modifier.testTag("btn_edit_title_$idx")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit title", tint = CinemaAmber, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = { onDuplicateTitle(ov.id) },
                                modifier = Modifier.testTag("btn_duplicate_title_$idx")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate title", tint = ChalkWhite, modifier = Modifier.size(17.dp))
                            }
                            IconButton(
                                onClick = { onDeleteTitle(ov.id) },
                                modifier = Modifier.testTag("btn_delete_title_$idx")
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete title", tint = ErrorCrimson, modifier = Modifier.size(19.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5. Cards Grid
            if (activeTab == 0) {
                val rows = remember(filteredTitles) { filteredTitles.chunked(2) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (rows.isEmpty()) {
                        Text(
                            text = "No title presets match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        rows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { template ->
                                    val isLivePreviewing = previewTitleSpec?.name == template.displayName
                                    LowerThirdTemplateCard(
                                        template = template,
                                        availableFonts = availableFonts,
                                        loopPhase = cardPhase,
                                        isLivePreviewing = isLivePreviewing,
                                        onToggleLivePreview = {
                                            if (isLivePreviewing) {
                                                onPreviewTitle(null)
                                            } else {
                                                onPreviewTitle(
                                                    TitlePreviewSpec(
                                                        name = template.displayName,
                                                        text = template.defaultText,
                                                        subtitle = "",
                                                        fontId = template.fontId,
                                                        fontSizeSp = template.fontSizeSp,
                                                        textColorArgb = template.textColorArgb,
                                                        strokeColorArgb = template.strokeColorArgb,
                                                        hasStroke = template.hasStroke,
                                                        hasDropShadow = template.hasDropShadow,
                                                        backgroundColorArgb = template.backgroundColorArgb,
                                                        hasBackground = template.hasBackground,
                                                        offsetX = template.offsetX,
                                                        offsetY = template.offsetY,
                                                        motionPreset = template.motionPreset,
                                                        isBold = true
                                                    )
                                                )
                                            }
                                        },
                                        onInsert = {
                                            onPreviewTitle(null)
                                            onInsertTemplate(template)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                val outroRows = remember(filteredOutros) { filteredOutros.chunked(2) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (outroRows.isEmpty()) {
                        Text(
                            text = "No outro templates match \"$searchQuery\".",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        outroRows.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { outro ->
                                    OutroTemplateCard(
                                        outro = outro,
                                        availableFonts = availableFonts,
                                        loopPhase = cardPhase,
                                        onInsert = {
                                            onPreviewTitle(null)
                                            onInsertOutroTemplate(outro)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutroTemplateCard(
    outro: OutroTemplatePreset,
    availableFonts: List<StudioFont>,
    loopPhase: Float,
    onInsert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontFamily = remember(outro.fontId, availableFonts) {
        FontResolver.resolveComposeFont(outro.fontId, availableFonts)
    }
    val sampleOneLine = remember(outro.defaultText) { outro.defaultText.replace("\n", " • ") }
    val motionFrame = remember(outro.motionPreset, sampleOneLine, loopPhase) {
        TextMotionEvaluator.evaluate(
            preset = outro.motionPreset,
            fullText = sampleOneLine,
            rawProgress = (loopPhase * 1.45f).coerceIn(0f, 1f)
        )
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(8.dp)
            .testTag("outro_card_${outro.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (outro.hasBackground) Color(outro.backgroundColorArgb)
                    else Color(outro.previewSwatchArgb).copy(alpha = 0.18f)
                )
                .border(1.dp, Color(outro.previewSwatchArgb).copy(alpha = 0.75f), RoundedCornerShape(7.dp))
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = sampleOneLine,
                fontFamily = fontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color(outro.textColorArgb),
                letterSpacing = motionFrame.letterSpacingSp.coerceIn(-1f, 8f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    alpha = motionFrame.alpha
                    scaleX = motionFrame.scale
                    scaleY = motionFrame.scale
                    translationX = motionFrame.offsetXFraction * 64f
                    translationY = motionFrame.offsetYFraction * 30f
                    rotationZ = motionFrame.rotationDegrees
                }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(outro.displayName, style = MaterialTheme.typography.labelMedium, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${outro.categoryLabel} • ${outro.durationMs / 1000}s", style = MaterialTheme.typography.labelSmall, color = SilverMuted, maxLines = 1)
        Spacer(modifier = Modifier.height(6.dp))
        FilledTonalButton(
            onClick = onInsert,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = AmberContainer,
                contentColor = CinemaAmber
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_insert_outro_${outro.name.lowercase()}")
        ) {
            Icon(Icons.Default.AddCircleOutline, contentDescription = "Insert ${outro.displayName}", modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Outro", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun LowerThirdTemplateCard(
    template: LowerThirdTemplate,
    availableFonts: List<StudioFont>,
    loopPhase: Float,
    isLivePreviewing: Boolean,
    onToggleLivePreview: () -> Unit,
    onInsert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fontFamily = remember(template.fontId, availableFonts) {
        FontResolver.resolveComposeFont(template.fontId, availableFonts)
    }
    val sampleOneLine = remember(template.defaultText) {
        template.defaultText.replace("\n", " • ")
    }
    val motionFrame = remember(template.motionPreset, sampleOneLine, loopPhase) {
        TextMotionEvaluator.evaluate(
            preset = template.motionPreset,
            fullText = sampleOneLine,
            rawProgress = (loopPhase * 1.45f).coerceIn(0f, 1f)
        )
    }
    val visibleText = remember(sampleOneLine, motionFrame) {
        TextMotionEvaluator.sliceVisibleText(sampleOneLine, motionFrame)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(
                width = if (isLivePreviewing) 1.5.dp else 1.dp,
                color = if (isLivePreviewing) CinemaAmber else BorderHairline,
                shape = RoundedCornerShape(10.dp)
            )
            .padding(8.dp)
            .testTag("template_${template.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    if (template.hasBackground) Color(template.backgroundColorArgb)
                    else Color(template.previewSwatchArgb).copy(alpha = 0.16f)
                )
                .border(
                    width = if (template.category == TitleTemplateCategory.KINETIC) 1.25.dp else 1.dp,
                    color = Color(template.previewSwatchArgb).copy(
                        alpha = if (template.category == TitleTemplateCategory.KINETIC) {
                            (0.45f + 0.50f * kotlin.math.sin(loopPhase * Math.PI * 2.0).toFloat().let { kotlin.math.abs(it) })
                        } else {
                            0.7f
                        }
                    ),
                    shape = RoundedCornerShape(7.dp)
                )
                .clickable { onToggleLivePreview() }
                .testTag("template_preview_${template.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            if (template.category == TitleTemplateCategory.MOTION_GFX) {
                val barFraction = (0.28f + 0.72f * kotlin.math.abs(kotlin.math.sin(loopPhase * Math.PI).toFloat()))
                val sweepFraction = ((loopPhase * 1.35f).coerceIn(0f, 1f))
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(vertical = 4.dp)
                        .width(3.dp)
                        .fillMaxHeight(barFraction)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color(template.previewSwatchArgb))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(sweepFraction)
                        .height(2.dp)
                        .background(Color(template.previewSwatchArgb).copy(alpha = 0.85f))
                )
            } else if (template.category == TitleTemplateCategory.KINETIC) {
                val pulseWidth = (0.18f + 0.52f * kotlin.math.abs(kotlin.math.sin(loopPhase * Math.PI * 2.0).toFloat()))
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(pulseWidth)
                        .height(2.dp)
                        .background(Color(template.previewSwatchArgb).copy(alpha = 0.8f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth(pulseWidth)
                        .height(2.dp)
                        .background(Color(template.previewSwatchArgb).copy(alpha = 0.8f))
                )
            }
            Text(
                text = visibleText.ifEmpty { sampleOneLine },
                fontFamily = fontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = Color(template.textColorArgb),
                letterSpacing = motionFrame.letterSpacingSp.coerceIn(-1f, 8f).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .graphicsLayer {
                        alpha = motionFrame.alpha
                        scaleX = motionFrame.scale
                        scaleY = motionFrame.scale
                        translationX = motionFrame.offsetXFraction * 64f
                        translationY = motionFrame.offsetYFraction * 30f
                        rotationZ = motionFrame.rotationDegrees
                    }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = template.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${template.category.label} • ${template.motionPreset.displayName}",
            style = MaterialTheme.typography.labelSmall,
            color = SilverMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = onToggleLivePreview,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (isLivePreviewing) CinemaAmber else InspectorCharcoal,
                    contentColor = if (isLivePreviewing) OnAmber else ChalkWhite
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_live_preview_template_${template.name.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.Visibility,
                    contentDescription = "Preview ${template.displayName}",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = if (isLivePreviewing) "Live" else "View",
                    style = MaterialTheme.typography.labelSmall
                )
            }
            FilledTonalButton(
                onClick = onInsert,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = AmberContainer,
                    contentColor = CinemaAmber
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("btn_insert_template_${template.name.lowercase()}")
            ) {
                Icon(
                    imageVector = Icons.Default.AddCircleOutline,
                    contentDescription = "Insert ${template.displayName}",
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text("Add", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

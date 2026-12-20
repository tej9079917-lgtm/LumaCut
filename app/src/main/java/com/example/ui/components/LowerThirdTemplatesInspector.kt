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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.FontResolver
import com.example.model.FeatureHelpTopic
import com.example.model.LowerThirdTemplate
import com.example.model.OverlayLayer
import com.example.model.OverlayType
import com.example.model.StudioFont
import com.example.model.TextMotionEvaluator
import com.example.model.TitlePreviewSpec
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
    onDeleteTitle: (String) -> Unit = {}
) {
    DisposableEffect(Unit) {
        onDispose { onPreviewTitle(null) }
    }

    val textOverlays = remember(timelineTitles) {
        timelineTitles.filter { it.type == OverlayType.TEXT }.sortedBy { it.startTimeMs }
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
                .heightIn(max = 380.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) {
            InspectorHeader(
                title = "Titles & Animated Templates",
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

            // 1. Active Timeline Titles Manager (Edit / Duplicate / Delete)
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
                        text = "No titles on timeline yet. Tap Preview on any template below to see it live on the video, then tap + Add.",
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
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit title",
                                    tint = CinemaAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDuplicateTitle(ov.id) },
                                modifier = Modifier.testTag("btn_duplicate_title_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = "Duplicate title",
                                    tint = ChalkWhite,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteTitle(ov.id) },
                                modifier = Modifier.testTag("btn_delete_title_$idx")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Delete title",
                                    tint = ErrorCrimson,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 2. Animated Title Template Cards (Animated preview inside card + Live Main-Monitor Preview)
            val rows = remember { LowerThirdTemplate.entries.chunked(2) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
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
        // Animated mini title preview pill (tap to toggle live preview on main monitor)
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
                    1.dp,
                    Color(template.previewSwatchArgb).copy(alpha = 0.7f),
                    RoundedCornerShape(7.dp)
                )
                .clickable { onToggleLivePreview() }
                .padding(horizontal = 8.dp)
                .testTag("template_preview_${template.name.lowercase()}"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = visibleText.ifEmpty { sampleOneLine },
                fontFamily = fontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = Color(template.textColorArgb),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.graphicsLayer {
                    alpha = motionFrame.alpha
                    scaleX = motionFrame.scale
                    scaleY = motionFrame.scale
                    translationY = motionFrame.offsetYFraction * 30f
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
            text = template.motionPreset.displayName,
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

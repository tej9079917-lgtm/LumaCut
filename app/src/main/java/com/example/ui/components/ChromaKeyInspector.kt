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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChromaKeyColor
import com.example.model.ChromaKeySettings
import com.example.model.FeatureHelpTopic
import com.example.model.OverlayLayer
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

@Composable
fun VideoOverlayChromaInspector(
    overlay: OverlayLayer,
    isSamplingColor: Boolean = false,
    onToggleColorPicker: () -> Unit = {},
    onUpdateOverlay: ((OverlayLayer) -> OverlayLayer) -> Unit,
    onMoveLayerZ: (Boolean) -> Unit,
    onResetTransform: () -> Unit,
    onClose: () -> Unit
) {
    val chroma = overlay.chromaKey
    var showCustomRgb by remember { mutableStateOf(chroma.customColorArgb != null) }
    var lastSpillStrength by remember { mutableFloatStateOf(chroma.spillSuppression.coerceAtLeast(0.50f)) }
    val (effR, effG, effB) = chroma.effectiveKeyRgb()
    val rInt = (effR * 255f).roundToInt().coerceIn(0, 255)
    val gInt = (effG * 255f).roundToInt().coerceIn(0, 255)
    val bInt = (effB * 255f).roundToInt().coerceIn(0, 255)
    val currentHexText = remember(rInt, gInt, bInt) {
        String.format("#%02X%02X%02X", rInt, gInt, bInt)
    }
    var hexDraft by remember(currentHexText) { mutableStateOf(currentHexText) }

    fun updateCustomRgb(r: Int, g: Int, b: Int) {
        val argb = (0xFFL shl 24) or
            ((r.coerceIn(0, 255).toLong() and 0xFFL) shl 16) or
            ((g.coerceIn(0, 255).toLong() and 0xFFL) shl 8) or
            (b.coerceIn(0, 255).toLong() and 0xFFL)
        onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(customColorArgb = argb)) }
    }

    Surface(color = InspectorCharcoal, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 370.dp)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) {
            InspectorHeader(
                title = "Chroma Key • Z${overlay.zIndex}",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.CHROMA_KEY,
                trailingAction = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chroma.enabled) {
                            TextButton(
                                onClick = {
                                    showCustomRgb = false
                                    onUpdateOverlay {
                                        it.copy(
                                            chromaKey = ChromaKeySettings(
                                                enabled = true,
                                                keyColor = chroma.keyColor
                                            )
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("chroma_key_reset_button")
                            ) {
                                Text("Reset Key", color = CinemaAmber, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(onClick = { onMoveLayerZ(false) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.ArrowDownward,
                                contentDescription = "Send overlay backward",
                                tint = SilverMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { onMoveLayerZ(true) }, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.ArrowUpward,
                                contentDescription = "Bring overlay forward",
                                tint = SilverMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = onResetTransform, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Reset overlay transform",
                                tint = SilverMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            )

            // Master Background Removal (Media3 GlEffect) Toggle Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (chroma.enabled) AmberContainer.copy(alpha = 0.7f) else ActiveRail)
                    .border(
                        width = 1.dp,
                        color = if (chroma.enabled) CinemaAmber else BorderHairline,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            if (chroma.enabled) TrackOverlayEmerald.copy(alpha = 0.22f)
                            else ObsidianBg.copy(alpha = 0.7f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = if (chroma.enabled) TrackOverlayEmerald else SilverMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Remove Green / Blue / Custom Screen",
                        style = MaterialTheme.typography.titleSmall,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (chroma.enabled) {
                            val srcLabel = if (chroma.customColorArgb != null) {
                                "Custom $currentHexText"
                            } else {
                                chroma.keyColor.displayName
                            }
                            "$srcLabel • Real-Time GPU Shader"
                        } else {
                            "Enable GPU chroma key on video overlay"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (chroma.enabled) CinemaAmber else SilverMuted
                    )
                }
                Switch(
                    checked = chroma.enabled,
                    onCheckedChange = { enabled ->
                        onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(enabled = enabled)) }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = OnAmber,
                        checkedTrackColor = CinemaAmber,
                        uncheckedThumbColor = SilverMuted,
                        uncheckedTrackColor = ObsidianBg
                    ),
                    modifier = Modifier.testTag("chroma_key_toggle")
                )
            }

            if (chroma.enabled) {
                Spacer(modifier = Modifier.height(10.dp))

                // Key Screen Color Selector Strip + Eyedropper + Custom RGB Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Eyedropper Tap-to-Sample Button
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSamplingColor) AmberContainer else ActiveRail)
                            .border(
                                width = if (isSamplingColor) 1.5.dp else 1.dp,
                                color = if (isSamplingColor) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { onToggleColorPicker() }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("chroma_eyedropper_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Colorize,
                            contentDescription = "Sample screen color",
                            tint = if (isSamplingColor) CinemaAmber else ChalkWhite,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (isSamplingColor) "Tap Video…" else "Eyedropper",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSamplingColor) CinemaAmber else ChalkWhite
                        )
                    }

                    // Custom RGB Picker Chip (Windows parity)
                    val customSelected = showCustomRgb || chroma.customColorArgb != null
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (customSelected) AmberContainer else ActiveRail)
                            .border(
                                width = if (customSelected) 1.5.dp else 1.dp,
                                color = if (customSelected) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable {
                                showCustomRgb = !showCustomRgb
                                if (showCustomRgb && chroma.customColorArgb == null) {
                                    updateCustomRgb(rInt, gInt, bInt)
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .testTag("chroma_custom_rgb_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(Color(chroma.effectiveSwatchHex))
                                .border(1.dp, ChalkWhite, CircleShape)
                        )
                        Text(
                            text = "Custom RGB",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (customSelected) CinemaAmber else ChalkWhite
                        )
                    }

                    ChromaKeyColor.entries.forEach { keyColor ->
                        val isSelected = chroma.customColorArgb == null && chroma.keyColor == keyColor
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isSelected) AmberContainer else ActiveRail)
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    showCustomRgb = false
                                    onUpdateOverlay {
                                        it.copy(
                                            chromaKey = it.chromaKey.copy(
                                                keyColor = keyColor,
                                                customColorArgb = null
                                            )
                                        )
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("chroma_color_${keyColor.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(keyColor.swatchHex))
                                    .border(1.dp, ChalkWhite.copy(alpha = 0.7f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected key color",
                                        tint = Color.Black,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                            Text(
                                text = keyColor.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) CinemaAmber else ChalkWhite
                            )
                        }
                    }
                }

                // Inline Custom RGB & Hex Color Picker Panel
                if (showCustomRgb) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ObsidianBg)
                            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                            .testTag("chroma_custom_rgb_panel"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(chroma.effectiveSwatchHex))
                                    .border(1.dp, ChalkWhite.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            )
                            OutlinedTextField(
                                value = hexDraft,
                                onValueChange = { raw ->
                                    val clean = raw.uppercase().take(7)
                                    hexDraft = clean
                                    val stripped = clean.removePrefix("#")
                                    if (stripped.length == 6) {
                                        stripped.toLongOrNull(16)?.let { rgb ->
                                            val pr = ((rgb shr 16) and 0xFFL).toInt()
                                            val pg = ((rgb shr 8) and 0xFFL).toInt()
                                            val pb = (rgb and 0xFFL).toInt()
                                            updateCustomRgb(pr, pg, pb)
                                        }
                                    }
                                },
                                label = { Text("Hex Key Color") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = CinemaAmber,
                                    unfocusedBorderColor = BorderHairline,
                                    focusedTextColor = ChalkWhite,
                                    unfocusedTextColor = ChalkWhite
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chroma_custom_hex_input")
                            )
                        }
                        ChromaRgbChannelSlider(
                            label = "R",
                            value = rInt,
                            tint = Color(0xFFEF4444),
                            onValueChange = { updateCustomRgb(it, gInt, bInt) },
                            testTag = "slider_chroma_rgb_r"
                        )
                        ChromaRgbChannelSlider(
                            label = "G",
                            value = gInt,
                            tint = Color(0xFF22C55E),
                            onValueChange = { updateCustomRgb(rInt, it, bInt) },
                            testTag = "slider_chroma_rgb_g"
                        )
                        ChromaRgbChannelSlider(
                            label = "B",
                            value = bInt,
                            tint = Color(0xFF3B82F6),
                            onValueChange = { updateCustomRgb(rInt, gInt, it) },
                            testTag = "slider_chroma_rgb_b"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                ChromaSliderRow(
                    label = "Tolerance",
                    valueText = "${(chroma.similarity * 100).roundToInt()}%",
                    value = chroma.similarity,
                    range = 0.05f..0.85f,
                    onValueChange = { v ->
                        onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(similarity = v)) }
                    },
                    testTag = "slider_chroma_similarity"
                )
                ChromaSliderRow(
                    label = "Edge Softness",
                    valueText = "${(chroma.smoothness * 100).roundToInt()}%",
                    value = chroma.smoothness,
                    range = 0.01f..0.40f,
                    onValueChange = { v ->
                        onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(smoothness = v)) }
                    },
                    testTag = "slider_chroma_smoothness"
                )

                // Spill Suppression toggle + strength (matching Windows parity)
                val spillActive = chroma.spillSuppression > 0.005f
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = if (spillActive) TrackOverlayEmerald else SilverMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Spill Suppression",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkWhite
                        )
                    }
                    Switch(
                        checked = spillActive,
                        onCheckedChange = { enable ->
                            if (enable) {
                                val restored = lastSpillStrength.coerceIn(0.15f, 1.0f)
                                onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(spillSuppression = restored)) }
                            } else {
                                if (chroma.spillSuppression > 0.05f) lastSpillStrength = chroma.spillSuppression
                                onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(spillSuppression = 0f)) }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OnAmber,
                            checkedTrackColor = TrackOverlayEmerald,
                            uncheckedThumbColor = SilverMuted,
                            uncheckedTrackColor = ObsidianBg
                        ),
                        modifier = Modifier.testTag("chroma_spill_toggle")
                    )
                }

                if (spillActive) {
                    ChromaSliderRow(
                        label = "Spill Strength",
                        valueText = "${(chroma.spillSuppression * 100).roundToInt()}%",
                        value = chroma.spillSuppression,
                        range = 0f..1f,
                        onValueChange = { v ->
                            if (v > 0.05f) lastSpillStrength = v
                            onUpdateOverlay { it.copy(chromaKey = it.chromaKey.copy(spillSuppression = v)) }
                        },
                        testTag = "slider_chroma_spill"
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            ChromaSliderRow(
                label = "Opacity",
                valueText = "${(overlay.opacity * 100).roundToInt()}%",
                value = overlay.opacity,
                range = 0.05f..1f,
                onValueChange = { v -> onUpdateOverlay { it.copy(opacity = v) } },
                testTag = "slider_video_overlay_opacity"
            )
            ChromaSliderRow(
                label = "Corners",
                valueText = "${overlay.cornerRadiusDp.roundToInt()}dp",
                value = overlay.cornerRadiusDp,
                range = 0f..48f,
                onValueChange = { v -> onUpdateOverlay { it.copy(cornerRadiusDp = v) } },
                testTag = "slider_video_overlay_corners"
            )
        }
    }
}

@Composable
private fun ChromaRgbChannelSlider(
    label: String,
    value: Int,
    tint: Color,
    onValueChange: (Int) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            modifier = Modifier.width(22.dp)
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(0, 255)) },
            valueRange = 0f..255f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = ActiveRail
            ),
            modifier = Modifier
                .weight(1f)
                .height(26.dp)
                .testTag(testTag)
        )
        Text(
            text = "$value",
            style = MaterialTheme.typography.labelSmall,
            color = ChalkWhite,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun ChromaSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    testTag: String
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
            modifier = Modifier.width(92.dp)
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
                .testTag(testTag)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkWhite,
            modifier = Modifier.width(46.dp)
        )
    }
}

package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Camera
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterCenterFocus
import androidx.compose.material.icons.filled.Flare
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.LensBlur
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.FeatureHelpTopic
import com.example.model.FxLayer
import com.example.model.FxShape
import com.example.model.FxType
import com.example.model.OverlayBlendMode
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
import com.example.ui.theme.TrackFxBg
import com.example.ui.theme.TrackFxViolet
import kotlin.math.roundToInt

private val fxAccentSwatches = listOf(
    0xFFF59E0BL, // Amber Gold
    0xFF00E5FFL, // Neon Cyan
    0xFFFF3366L, // Cyber Magenta
    0xFF8B5CF6L, // Electric Violet
    0xFF22C55EL, // Matrix Emerald
    0xFFFFFFFFL  // Pure White
)

private data class FusionMacroPreset(
    val id: String,
    val label: String,
    val fxType: FxType,
    val fullFrame: Boolean
)

private val fusionMacroPresets = listOf(
    FusionMacroPreset("cinema_dream", "Cinema Dream", FxType.GLOW_BLOOM, true),
    FusionMacroPreset("cyber_glitch", "Cyberpunk Glitch", FxType.GLITCH_VHS, true),
    FusionMacroPreset("retro_leak", "Warm Light Leak", FxType.LIGHT_LEAK, true),
    FusionMacroPreset("action_shake", "Action Shake", FxType.CAMERA_SHAKE, true),
    FusionMacroPreset("privacy_blur", "Privacy Blur", FxType.MOSAIC, false)
)

@Composable
fun VisualFxInspector(
    fxLayers: List<FxLayer>,
    selectedFx: FxLayer?,
    onAddFx: (FxType, Boolean) -> Unit,
    onSelectFx: (String) -> Unit,
    onUpdateFx: ((FxLayer) -> FxLayer) -> Unit,
    onDeleteSelectedFx: () -> Unit,
    onClose: () -> Unit,
    previewFxType: FxType? = null,
    onPreviewFx: (FxType?) -> Unit = {},
    compactDocked: Boolean = false
) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { onPreviewFx(null) }
    }
    val fxInf = rememberInfiniteTransition(label = "fx_card_loop")
    val fxPulse by fxInf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_300),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fx_card_pulse"
    )
    Surface(
        color = InspectorCharcoal,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("visual_fx_inspector")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (compactDocked) Modifier else Modifier.heightIn(max = 380.dp))
                .verticalScroll(rememberScrollState())
                .padding(bottom = 12.dp)
        ) {
            InspectorHeader(
                title = "Fusion FX Studio • 12 VFX & Macros",
                onClose = onClose,
                helpTopic = FeatureHelpTopic.VISUAL_FX,
                trailingAction = {
                    if (selectedFx != null) {
                        IconButton(
                            onClick = onDeleteSelectedFx,
                            modifier = Modifier.testTag("btn_delete_fx")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete FX layer",
                                tint = ErrorCrimson,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )

            // 0. One-Tap Fusion VFX Macros
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MACROS", style = MaterialTheme.typography.labelSmall, color = CinemaAmber)
                fusionMacroPresets.forEach { macro ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AmberContainer.copy(alpha = 0.7f))
                            .border(1.dp, CinemaAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            .clickable { onAddFx(macro.fxType, macro.fullFrame) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("fx_macro_${macro.id}")
                    ) {
                        Text(
                            text = "✦ ${macro.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // 1. Animated FX Preview Cards (Tap Preview to live-audition on main monitor, tap + Add to apply)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FxType.entries.forEach { fxType ->
                    val defaultFull = fxType in setOf(
                        FxType.GLOW_BLOOM,
                        FxType.CHROMATIC_ABERRATION,
                        FxType.GLITCH_VHS,
                        FxType.LIGHT_LEAK,
                        FxType.VIGNETTE_FOCUS,
                        FxType.LENS_DISTORTION,
                        FxType.CAMERA_SHAKE,
                        FxType.KALEIDOSCOPE,
                        FxType.DUOTONE_HALFTONE
                    )
                    val isPreviewing = previewFxType == fxType
                    Column(
                        modifier = Modifier
                            .width(114.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isPreviewing) TrackFxBg else ObsidianBg)
                            .border(
                                width = if (isPreviewing) 1.5.dp else 1.dp,
                                color = if (isPreviewing) CinemaAmber else BorderHairline,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .padding(7.dp)
                            .testTag("fx_card_${fxType.name.lowercase()}"),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    TrackFxViolet.copy(
                                        alpha = if (isPreviewing) (0.28f + 0.35f * fxPulse) else (0.14f + 0.16f * fxPulse)
                                    )
                                )
                                .clickable {
                                    onPreviewFx(if (isPreviewing) null else fxType)
                                }
                                .testTag("btn_preview_fx_${fxType.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = fxIconFor(fxType),
                                    contentDescription = "Preview ${fxType.displayName}",
                                    tint = if (isPreviewing) CinemaAmber else ChalkWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isPreviewing) "LIVE" else "Preview",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isPreviewing) CinemaAmber else SilverMuted
                                )
                            }
                        }
                        Text(
                            text = fxType.displayName,
                            style = MaterialTheme.typography.labelSmall,
                            color = ChalkWhite,
                            maxLines = 1
                        )
                        FilledTonalButton(
                            onClick = {
                                onPreviewFx(null)
                                onAddFx(fxType, defaultFull)
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AmberContainer,
                                contentColor = CinemaAmber
                            ),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_add_fx_${fxType.name.lowercase()}")
                        ) {
                            Text("+ Add", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // 2. Existing FX Layers strip selector
            if (fxLayers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    fxLayers.sortedBy { it.startTimeMs }.forEachIndexed { idx, fx ->
                        val picked = fx.id == selectedFx?.id
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (picked) TrackFxBg else ObsidianBg)
                                .border(
                                    width = if (picked) 1.5.dp else 1.dp,
                                    color = if (picked) TrackFxViolet else BorderHairline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectFx(fx.id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("fx_pill_$idx")
                        ) {
                            Text(
                                text = "${fx.type.displayName}${if (fx.fullFrame) " (Full)" else ""}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (picked) ChalkWhite else SilverMuted
                            )
                            Text(
                                text = "${formatShortDuration(fx.startTimeMs)}–${formatShortDuration(fx.endTimeMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TrackFxViolet
                            )
                        }
                    }
                }
            }

            // 3. Active FX Layer Inspector Controls
            if (selectedFx != null) {
                Spacer(modifier = Modifier.height(8.dp))

                // Switch FX Type (all 12 Fusion types in scrollable strip)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FxType.entries.forEach { fxType ->
                        val active = selectedFx.type == fxType
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) AmberContainer else ActiveRail)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onUpdateFx { it.copy(type = fxType) } }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("fx_type_${fxType.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = fxType.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) CinemaAmber else ChalkWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Placement Mode: Movable Spot Region vs Full-Clip Frame
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FxModeChip(
                        icon = Icons.Default.CropFree,
                        label = "Movable Spot",
                        selected = !selectedFx.fullFrame,
                        onClick = { onUpdateFx { it.copy(fullFrame = false) } },
                        modifier = Modifier.weight(1f).testTag("fx_mode_spot")
                    )
                    FxModeChip(
                        icon = Icons.Default.Fullscreen,
                        label = "Full Clip",
                        selected = selectedFx.fullFrame,
                        onClick = { onUpdateFx { it.copy(fullFrame = true) } },
                        modifier = Modifier.weight(1f).testTag("fx_mode_full")
                    )
                }

                if (!selectedFx.fullFrame) {
                    Spacer(modifier = Modifier.height(6.dp))
                    // Shape toggle (Circle vs Rounded Rect)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FxModeChip(
                            icon = Icons.Default.RadioButtonUnchecked,
                            label = "Circle Lens",
                            selected = selectedFx.shape == FxShape.CIRCLE,
                            onClick = { onUpdateFx { it.copy(shape = FxShape.CIRCLE) } },
                            modifier = Modifier.weight(1f).testTag("fx_shape_circle")
                        )
                        FxModeChip(
                            icon = Icons.Default.CropSquare,
                            label = "Rectangle",
                            selected = selectedFx.shape == FxShape.ROUNDED_RECT,
                            onClick = { onUpdateFx { it.copy(shape = FxShape.ROUNDED_RECT) } },
                            modifier = Modifier.weight(1f).testTag("fx_shape_rect")
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Invert Mask Region", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                        Switch(
                            checked = selectedFx.invertMask,
                            onCheckedChange = { onUpdateFx { fx -> fx.copy(invertMask = it) } },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = OnAmber,
                                checkedTrackColor = CinemaAmber,
                                uncheckedThumbColor = SilverMuted,
                                uncheckedTrackColor = ActiveRail
                            ),
                            modifier = Modifier.testTag("switch_fx_invert_mask")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Blend Mode Selector (7 pro blend modes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Blend", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                    OverlayBlendMode.entries.forEach { mode ->
                        val picked = selectedFx.blendMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (picked) AmberContainer else ActiveRail)
                                .border(
                                    width = if (picked) 1.5.dp else 1.dp,
                                    color = if (picked) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onUpdateFx { it.copy(blendMode = mode) } }
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                                .testTag("fx_blend_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (picked) CinemaAmber else ChalkWhite
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Effect-specific primary parameter
                when (selectedFx.type) {
                    FxType.MAGNIFIER -> {
                        FxSliderRow(
                            label = "Zoom",
                            valueText = String.format("%.1fx", selectedFx.magnification),
                            value = selectedFx.magnification,
                            range = 1.2f..4.0f,
                            onValueChange = { v -> onUpdateFx { it.copy(magnification = v) } },
                            testTag = "slider_fx_magnification"
                        )
                        if (!selectedFx.fullFrame) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Glass Lens Rim", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                                Switch(
                                    checked = selectedFx.showBorderRing,
                                    onCheckedChange = { onUpdateFx { fx -> fx.copy(showBorderRing = it) } },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = OnAmber,
                                        checkedTrackColor = CinemaAmber,
                                        uncheckedThumbColor = SilverMuted,
                                        uncheckedTrackColor = ActiveRail
                                    ),
                                    modifier = Modifier.testTag("switch_fx_lens_rim")
                                )
                            }
                        }
                    }
                    FxType.MOSAIC -> {
                        FxSliderRow(
                            label = "Block Size",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_mosaic_size"
                        )
                    }
                    FxType.BLUR -> {
                        FxSliderRow(
                            label = "Blur Radius",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_blur_radius"
                        )
                    }
                    FxType.GLOW_BLOOM -> {
                        FxSliderRow(
                            label = "Bloom Glow",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_glow_bloom"
                        )
                    }
                    FxType.CHROMATIC_ABERRATION -> {
                        FxSliderRow(
                            label = "RGB Split",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_chromatic"
                        )
                    }
                    FxType.GLITCH_VHS -> {
                        FxSliderRow(
                            label = "Glitch Amt",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_glitch"
                        )
                    }
                    FxType.LIGHT_LEAK -> {
                        FxSliderRow(
                            label = "Leak Flare",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_light_leak"
                        )
                    }
                    FxType.VIGNETTE_FOCUS -> {
                        FxSliderRow(
                            label = "Vignette",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_vignette"
                        )
                    }
                    FxType.LENS_DISTORTION -> {
                        FxSliderRow(
                            label = "Warp Curve",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_lens_warp"
                        )
                    }
                    FxType.CAMERA_SHAKE -> {
                        FxSliderRow(
                            label = "Shake Amp",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_shake"
                        )
                    }
                    FxType.KALEIDOSCOPE -> {
                        FxSliderRow(
                            label = "Facets",
                            valueText = "${(2 + (selectedFx.intensity * 10).roundToInt())}x",
                            value = selectedFx.intensity,
                            range = 0.1f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_kaleidoscope"
                        )
                    }
                    FxType.DUOTONE_HALFTONE -> {
                        FxSliderRow(
                            label = "Duotone",
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_duotone"
                        )
                    }
                    FxType.FILM_BURN,
                    FxType.HALATION,
                    FxType.CRT_SCANLINES,
                    FxType.NIGHT_VISION,
                    FxType.THERMAL,
                    FxType.RADIAL_BLUR,
                    FxType.PRISM_SPLIT,
                    FxType.SHARPEN_CRISP,
                    FxType.SEPIA_NOIR_FX,
                    FxType.BLUEPRINT,
                    FxType.NEGATIVE,
                    FxType.STARLIGHT -> {
                        FxSliderRow(
                            label = selectedFx.type.displayName,
                            valueText = "${(selectedFx.intensity * 100).roundToInt()}%",
                            value = selectedFx.intensity,
                            range = 0.08f..1f,
                            onValueChange = { v -> onUpdateFx { it.copy(intensity = v) } },
                            testTag = "slider_fx_${selectedFx.type.name.lowercase()}"
                        )
                    }
                }

                // Accent Tint Swatches for Glow, Light Leak, Duotone
                if (selectedFx.type in setOf(FxType.GLOW_BLOOM, FxType.LIGHT_LEAK, FxType.DUOTONE_HALFTONE)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("FX Tint", style = MaterialTheme.typography.labelMedium, color = SilverMuted, modifier = Modifier.width(66.dp))
                        fxAccentSwatches.forEach { argb ->
                            val picked = selectedFx.accentColorArgb == argb
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (picked) 2.5.dp else 1.dp,
                                        color = if (picked) ChalkWhite else BorderHairline,
                                        shape = CircleShape
                                    )
                                    .clickable { onUpdateFx { it.copy(accentColorArgb = argb) } }
                                    .testTag("fx_tint_${argb.toString(16)}")
                            )
                        }
                    }
                }

                // Animation Speed for motion VFX
                if (selectedFx.type in setOf(FxType.GLITCH_VHS, FxType.CAMERA_SHAKE, FxType.LIGHT_LEAK, FxType.KALEIDOSCOPE)) {
                    FxSliderRow(
                        label = "Speed",
                        valueText = String.format("%.1fx", selectedFx.animationSpeed),
                        value = selectedFx.animationSpeed,
                        range = 0.2f..3.0f,
                        onValueChange = { v -> onUpdateFx { it.copy(animationSpeed = v) } },
                        testTag = "slider_fx_anim_speed"
                    )
                }

                FxSliderRow(
                    label = "Opacity",
                    valueText = "${(selectedFx.opacity * 100).roundToInt()}%",
                    value = selectedFx.opacity,
                    range = 0.1f..1f,
                    onValueChange = { v -> onUpdateFx { it.copy(opacity = v) } },
                    testTag = "slider_fx_opacity"
                )

                if (!selectedFx.fullFrame) {
                    FxSliderRow(
                        label = "Feather",
                        valueText = "${(selectedFx.feather * 100).roundToInt()}%",
                        value = selectedFx.feather,
                        range = 0f..0.28f,
                        onValueChange = { v -> onUpdateFx { it.copy(feather = v) } },
                        testTag = "slider_fx_feather"
                    )
                    FxSliderRow(
                        label = "Size W",
                        valueText = "${(selectedFx.width * 100).roundToInt()}%",
                        value = selectedFx.width,
                        range = 0.14f..0.95f,
                        onValueChange = { v -> onUpdateFx { it.copy(width = v) } },
                        testTag = "slider_fx_width"
                    )
                    FxSliderRow(
                        label = "Size H",
                        valueText = "${(selectedFx.height * 100).roundToInt()}%",
                        value = selectedFx.height,
                        range = 0.14f..0.95f,
                        onValueChange = { v -> onUpdateFx { it.copy(height = v) } },
                        testTag = "slider_fx_height"
                    )
                }

                FxSliderRow(
                    label = "Duration",
                    valueText = String.format("%.1fs", selectedFx.durationMs / 1000f),
                    value = selectedFx.durationMs.toFloat(),
                    range = 500f..15000f,
                    onValueChange = { v -> onUpdateFx { it.copy(durationMs = v.toLong()) } },
                    testTag = "slider_fx_duration"
                )
            } else {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap any 1-tap Fusion Macro or choose from 24 VFX nodes (Film Burn, Halation, CRT, Night Vision, Thermal, Zoom Blur, Prism, Sharpen, Blueprint, Negative, Starlight, and more).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

private fun fxIconFor(type: FxType): ImageVector = when (type) {
    FxType.MAGNIFIER -> Icons.Default.Search
    FxType.MOSAIC -> Icons.Default.GridOn
    FxType.BLUR -> Icons.Default.BlurOn
    FxType.GLOW_BLOOM -> Icons.Default.WbSunny
    FxType.CHROMATIC_ABERRATION -> Icons.Default.LensBlur
    FxType.GLITCH_VHS -> Icons.Default.Bolt
    FxType.LIGHT_LEAK -> Icons.Default.Flare
    FxType.VIGNETTE_FOCUS -> Icons.Default.FilterCenterFocus
    FxType.LENS_DISTORTION -> Icons.Default.Camera
    FxType.CAMERA_SHAKE -> Icons.Default.Vibration
    FxType.KALEIDOSCOPE -> Icons.Default.AutoAwesome
    FxType.DUOTONE_HALFTONE -> Icons.Default.Contrast
    FxType.FILM_BURN -> Icons.Default.Flare
    FxType.HALATION -> Icons.Default.WbSunny
    FxType.CRT_SCANLINES -> Icons.Default.GridOn
    FxType.NIGHT_VISION -> Icons.Default.FilterCenterFocus
    FxType.THERMAL -> Icons.Default.Contrast
    FxType.RADIAL_BLUR -> Icons.Default.BlurOn
    FxType.PRISM_SPLIT -> Icons.Default.LensBlur
    FxType.SHARPEN_CRISP -> Icons.Default.CropFree
    FxType.SEPIA_NOIR_FX -> Icons.Default.Camera
    FxType.BLUEPRINT -> Icons.Default.CropSquare
    FxType.NEGATIVE -> Icons.Default.Bolt
    FxType.STARLIGHT -> Icons.Default.AutoAwesome
}

@Composable
private fun FxQuickAddButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FilledTonalButton(
        onClick = onClick,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = TrackFxBg,
            contentColor = ChalkWhite
        ),
        modifier = modifier.height(38.dp)
    ) {
        Icon(icon, contentDescription = null, tint = TrackFxViolet, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun FxModeChip(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) AmberContainer else ActiveRail)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CinemaAmber else BorderHairline,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) CinemaAmber else SilverMuted, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) CinemaAmber else ChalkWhite)
    }
}

@Composable
private fun FxSliderRow(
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
            modifier = Modifier.width(74.dp)
        )
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = TrackFxViolet,
                activeTrackColor = TrackFxViolet,
                inactiveTrackColor = ActiveRail
            ),
            modifier = Modifier.weight(1f).testTag(testTag)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall,
            color = ChalkWhite,
            modifier = Modifier.width(46.dp)
        )
    }
}

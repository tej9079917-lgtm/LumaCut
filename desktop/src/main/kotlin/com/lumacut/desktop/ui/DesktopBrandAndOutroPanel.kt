package com.lumacut.desktop.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.BrandingWatermark
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorController
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.shared.SharedOutroTemplate
import com.lumacut.shared.SharedWatermarkPlatform
import com.lumacut.shared.SharedWatermarkPosition
import java.io.File

/**
 * Windows Desktop Brand Watermark (Instagram, YouTube, Channels, Pages),
 * Logo Image Placement, and Branded Outro Builder (Editor/Channel Logo + Name).
 */
@Composable
fun BrandAndOutroDesktopPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onPickLogoFile: () -> Unit
) {
    val wm = state.timeline.brandWatermark
    val outro = state.timeline.brandOutro
    val accentSwatches = listOf("#FF0033", "#E1306C", "#C8FF00", "#38BDF8", "#A855F7", "#F59E0B")

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Custom Watermark Card (Instagram / YouTube / Channel / Page)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSlate)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.AutoMirrored.Filled.BrandingWatermark, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                    Text("Custom Watermark & Logo", style = MaterialTheme.typography.titleSmall, color = ChalkWhite, fontWeight = FontWeight.Bold)
                }
                Switch(
                    checked = wm.enabled,
                    onCheckedChange = { enabled -> controller.updateBrandWatermark { it.copy(enabled = enabled) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime),
                    modifier = Modifier.testTag("desktop_watermark_toggle")
                )
            }

            // Platform Badge Selector (Instagram, YouTube, Channel, Page, Custom)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SharedWatermarkPlatform.entries.forEach { platform ->
                    val selected = wm.platform == platform
                    val chipColor = parseDesktopHex(platform.defaultAccentHex, ElectricLime)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (selected) chipColor.copy(alpha = 0.22f) else ActiveRail)
                            .border(1.dp, if (selected) chipColor else BorderHairline, RoundedCornerShape(7.dp))
                            .clickable {
                                controller.updateBrandWatermark {
                                    it.copy(
                                        enabled = true,
                                        platform = platform,
                                        accentHex = platform.defaultAccentHex,
                                        customText = if (it.customText.isBlank()) platform.placeholderText else it.customText
                                    )
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${platform.badgePrefix} · ${platform.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) chipColor else SilverMuted,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            // Custom Watermark Handle / Page / Channel Text
            OutlinedTextField(
                value = wm.customText,
                onValueChange = { txt -> controller.updateBrandWatermark { it.copy(customText = txt, enabled = true) } },
                label = { Text("Watermark Text (Insta / YT / Channel / Page)") },
                placeholder = { Text(wm.platform.placeholderText) },
                singleLine = true,
                colors = desktopBrandTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { controller.setTextInputFocused(it.isFocused) }
                    .testTag("desktop_watermark_text_input")
            )

            // Logo Image Placement Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickLogoFile,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).testTag("desktop_pick_logo_button")
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = wm.logoFilePath?.let { File(it).name } ?: "Place Logo (PNG/JPG)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChalkWhite
                    )
                }
                if (!wm.logoFilePath.isNullOrBlank()) {
                    IconButton(onClick = { controller.clearBrandLogo() }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear Logo", tint = SilverMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Position Selector (4 corners + Center + Tiled)
            Text("Placement Position", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                SharedWatermarkPosition.entries.forEach { pos ->
                    val active = wm.position == pos
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) ElectricLime.copy(alpha = 0.2f) else ActiveRail)
                            .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { controller.updateBrandWatermark { it.copy(position = pos, enabled = true) } }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(pos.label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricLime else ChalkWhite)
                    }
                }
            }

            // Opacity & Scale Sliders
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Opacity ${(wm.opacity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                Text("Scale ${(wm.scale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Slider(
                value = wm.opacity,
                onValueChange = { v -> controller.updateBrandWatermark { it.copy(opacity = v) } },
                valueRange = 0.2f..1.0f,
                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
            )
            Slider(
                value = wm.scale,
                onValueChange = { v -> controller.updateBrandWatermark { it.copy(scale = v) } },
                valueRange = 0.5f..1.8f,
                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Pill Background Plate", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                Switch(
                    checked = wm.showPillBackground,
                    onCheckedChange = { pill -> controller.updateBrandWatermark { it.copy(showPillBackground = pill) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
                )
            }
        }

        HorizontalDivider(color = BorderHairline)

        // 2. Branded Outro Builder (Logo + Channel Name + Editor Name + Social Handles)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSlate)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.MovieCreation, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                Text("Branded Outro Templates", style = MaterialTheme.typography.titleSmall, color = ChalkWhite, fontWeight = FontWeight.Bold)
            }

            // Template Cards Strip
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SharedOutroTemplate.entries.forEach { tpl ->
                    val selected = outro.template == tpl
                    val accent = parseDesktopHex(tpl.defaultAccentHex, ElectricLime)
                    Column(
                        modifier = Modifier
                            .width(136.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) accent.copy(alpha = 0.16f) else ObsidianBg)
                            .border(1.dp, if (selected) accent else BorderHairline, RoundedCornerShape(8.dp))
                            .clickable {
                                controller.updateBrandOutro {
                                    it.copy(template = tpl, accentHex = tpl.defaultAccentHex)
                                }
                            }
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(tpl.label, style = MaterialTheme.typography.labelSmall, color = if (selected) accent else ChalkWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(tpl.subtitle, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SilverMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            OutlinedTextField(
                value = outro.channelName,
                onValueChange = { v -> controller.updateBrandOutro { it.copy(channelName = v) } },
                label = { Text("Brand / Channel Name") },
                singleLine = true,
                colors = desktopBrandTextFieldColors(),
                modifier = Modifier.fillMaxWidth().onFocusChanged { controller.setTextInputFocused(it.isFocused) }
            )

            OutlinedTextField(
                value = outro.editorName,
                onValueChange = { v -> controller.updateBrandOutro { it.copy(editorName = v) } },
                label = { Text("Editor Name / Credit") },
                singleLine = true,
                colors = desktopBrandTextFieldColors(),
                modifier = Modifier.fillMaxWidth().onFocusChanged { controller.setTextInputFocused(it.isFocused) }
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = outro.instagramHandle,
                    onValueChange = { v -> controller.updateBrandOutro { it.copy(instagramHandle = v) } },
                    label = { Text("Instagram") },
                    singleLine = true,
                    colors = desktopBrandTextFieldColors(),
                    modifier = Modifier.weight(1f).onFocusChanged { controller.setTextInputFocused(it.isFocused) }
                )
                OutlinedTextField(
                    value = outro.youtubeHandle,
                    onValueChange = { v -> controller.updateBrandOutro { it.copy(youtubeHandle = v) } },
                    label = { Text("YouTube") },
                    singleLine = true,
                    colors = desktopBrandTextFieldColors(),
                    modifier = Modifier.weight(1f).onFocusChanged { controller.setTextInputFocused(it.isFocused) }
                )
            }

            // Accent Color Swatches + Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    accentSwatches.forEach { hex ->
                        val c = parseDesktopHex(hex, ElectricLime)
                        val active = outro.accentHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (active) 2.dp else 1.dp, if (active) ChalkWhite else BorderHairline, CircleShape)
                                .clickable { controller.updateBrandOutro { it.copy(accentHex = hex) } }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(3_000L, 4_000L, 5_000L).forEach { dur ->
                        val active = outro.durationMs == dur
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (active) ElectricLime else ActiveRail)
                                .clickable { controller.updateBrandOutro { it.copy(durationMs = dur) } }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text("${dur / 1000L}s", style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite)
                        }
                    }
                }
            }

            Button(
                onClick = { controller.insertBrandedOutroAtEnd() },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth().height(38.dp).testTag("desktop_insert_outro_button")
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Render & Append Branded Outro", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun desktopBrandTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ElectricLime,
    unfocusedBorderColor = BorderHairline,
    focusedTextColor = ChalkWhite,
    unfocusedTextColor = ChalkWhite,
    focusedLabelColor = ElectricLime,
    unfocusedLabelColor = SilverMuted
)

internal fun parseDesktopHex(hex: String, fallback: Color): Color = runCatching {
    Color(hex.trim().removePrefix("#").toLong(16) or 0xFF000000L)
}.getOrDefault(fallback)

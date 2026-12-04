package com.lumacut.desktop.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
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
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.shared.SharedAnimationSlot
import com.lumacut.shared.SharedCreativeCatalog
import com.lumacut.shared.SharedEffectCategory
import com.lumacut.shared.SharedMaskKind
import com.lumacut.shared.SharedSfxSynthesizer
import com.lumacut.shared.SharedShapeKind
import com.lumacut.shared.SharedSpeedCurvePreset
import com.lumacut.shared.SharedVoiceEffectPreset

/**
 * Windows Desktop Creative Pro Panel:
 * - 100+ Effects, Cinematic Looks & Transitions
 * - Live-Playing In / Out / Loop Animation Cards
 * - 25 Offline Procedural Sound Effects (Audition + Timeline Insert)
 * - Chroma Key, Multi-Mask Stack, Enhance 2K, Stabilize & Speed Ramp Curves
 */
@Composable
fun DesktopProCreativeFxPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    var subTab by remember { mutableStateOf("FX") }
    var fxCategory by remember { mutableStateOf(SharedEffectCategory.CINEMATIC) }
    var animSlot by remember { mutableStateOf(SharedAnimationSlot.IN) }
    var sfxCategory by remember { mutableStateOf<SharedSfxSynthesizer.SfxCategory?>(null) }

    val selectedClip = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip

    // Shared infinite clock so every In / Out / Loop card plays its live preview continuously!
    val infiniteTransition = rememberInfiniteTransition(label = "anim_cards")
    val cardClock by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anim_progress"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Sub-navigation Pills
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(
                "FX" to "${SharedCreativeCatalog.totalCreativeCount}+ FX",
                "ANIM" to "In/Out/Loop",
                "TRANS" to "Transitions",
                "SFX" to "25 SFX",
                "PRO" to "Key/Mask/2K"
            ).forEach { (key, label) ->
                val active = subTab == key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) ElectricLime else ActiveRail)
                        .clickable { subTab = key }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite, fontWeight = FontWeight.Bold)
                }
            }
        }

        when (subTab) {
            "FX" -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    SharedEffectCategory.entries.forEach { cat ->
                        val active = fxCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) ElectricLime.copy(alpha = 0.2f) else ObsidianBg)
                                .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(6.dp))
                                .clickable { fxCategory = cat }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(cat.label, style = MaterialTheme.typography.labelSmall, color = if (active) ElectricLime else SilverMuted)
                        }
                    }
                }
                OutlinedButton(
                    onClick = { controller.applyVisualEffectToSelected(null) },
                    modifier = Modifier.fillMaxWidth().height(32.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Text("Reset / Original Look", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                }
                val filtered = SharedCreativeCatalog.visualEffects.filter { it.category == fxCategory }
                filtered.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { fx ->
                            val isSelected = selectedClip?.effectId == fx.id
                            val accent = parseDesktopHex(fx.previewAccentHex, ElectricLime)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.22f) else StudioSlate)
                                    .border(1.dp, if (isSelected) accent else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { controller.applyVisualEffectToSelected(fx.id) }
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(accent.copy(alpha = 0.35f))
                                )
                                Text(fx.name, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            "ANIM" -> {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SharedAnimationSlot.entries.forEach { slot ->
                        val active = animSlot == slot
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) ElectricLime else ActiveRail)
                                .clickable { animSlot = slot }
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text("${slot.label} Motion", style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Live preview plays on every card before you apply:", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                val list = SharedCreativeCatalog.animations.filter { it.slot == animSlot }
                list.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { anim ->
                            val activeId = when (animSlot) {
                                SharedAnimationSlot.IN -> selectedClip?.inAnimationId
                                SharedAnimationSlot.OUT -> selectedClip?.outAnimationId
                                SharedAnimationSlot.LOOP -> selectedClip?.loopAnimationId
                            }
                            val selected = activeId == anim.id
                            val accent = parseDesktopHex(anim.accentHex, ElectricLime)
                            val tf = SharedCreativeCatalog.evaluateAnimation(anim.id, cardClock)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accent.copy(alpha = 0.2f) else StudioSlate)
                                    .border(1.dp, if (selected) accent else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { controller.applyAnimationToSelected(animSlot, anim.id) }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ObsidianBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                alpha = tf.alpha
                                                scaleX = tf.scaleX
                                                scaleY = tf.scaleY
                                                translationX = tf.translationXNorm * 28f
                                                translationY = tf.translationYNorm * 18f
                                                rotationZ = tf.rotationDeg
                                            }
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(accent)
                                    )
                                }
                                Text(anim.name, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            "TRANS" -> {
                Text("Select a transition applied at the start of the active clip:", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                SharedCreativeCatalog.transitions.chunked(2).forEach { pair ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { tr ->
                            val selected = selectedClip?.transitionInId == tr.id
                            val accent = parseDesktopHex(tr.accentHex, ElectricLime)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) accent.copy(alpha = 0.22f) else StudioSlate)
                                    .border(1.dp, if (selected) accent else BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { controller.applyTransitionToSelected(tr.id, tr.defaultDurationMs) }
                                    .padding(8.dp)
                            ) {
                                Text(tr.name, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                                Text("${tr.category} · ${tr.defaultDurationMs}ms", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SilverMuted)
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            "SFX" -> {
                Text("25 Offline Procedural Sound Effects — 100% Local", style = MaterialTheme.typography.labelSmall, color = ElectricLime, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    val allSelected = sfxCategory == null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (allSelected) ElectricLime else ActiveRail)
                            .clickable { sfxCategory = null }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("All (25)", style = MaterialTheme.typography.labelSmall, color = if (allSelected) OnLime else ChalkWhite)
                    }
                    SharedSfxSynthesizer.SfxCategory.entries.forEach { cat ->
                        val active = sfxCategory == cat
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) ElectricLime else ActiveRail)
                                .clickable { sfxCategory = cat }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(cat.label, style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite)
                        }
                    }
                }
                val sfxList = if (sfxCategory == null) SharedSfxSynthesizer.allPresets else SharedSfxSynthesizer.allPresets.filter { it.category == sfxCategory }
                sfxList.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSlate)
                            .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(preset.displayName, style = MaterialTheme.typography.labelSmall, color = ChalkWhite, fontWeight = FontWeight.SemiBold)
                            Text("${preset.category.label} · ${preset.durationMs}ms", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SilverMuted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ActiveRail)
                                    .clickable { controller.auditionOfflineSfx(preset) }
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Audition", tint = ElectricLime, modifier = Modifier.size(15.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ElectricLime)
                                    .clickable { controller.insertOfflineSfxAtPlayhead(preset) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("+ A1", style = MaterialTheme.typography.labelSmall, color = OnLime, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            "PRO" -> {
                val clip = selectedClip
                if (clip == null) {
                    Text("Import or select a video clip to use Chroma Key, Masks, Enhance 2K, Stabilize, and Speed Curves.", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
                } else {
                    // Enhance 2K & Stabilize
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(StudioSlate).border(1.dp, BorderHairline, RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.AutoFixHigh, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                            Text("Enhance (2K) & Stabilize", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Restore & Sharpen (up to 2K)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                            Switch(
                                checked = clip.enhance.enhance2KEnabled,
                                onCheckedChange = { on -> controller.updateSelectedEnhance { it.copy(enhance2KEnabled = on) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Video Stabilize (Deshake)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                            Switch(
                                checked = clip.enhance.stabilizeEnabled,
                                onCheckedChange = { on -> controller.updateSelectedEnhance { it.copy(stabilizeEnabled = on) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { controller.toggleSelectedFlip(horizontal = true) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(7.dp)) {
                                Text(if (clip.flipHorizontal) "Flip H: ON" else "Flip H", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                            }
                            OutlinedButton(onClick = { controller.toggleSelectedFlip(horizontal = false) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(7.dp)) {
                                Text(if (clip.flipVertical) "Flip V: ON" else "Flip V", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                            }
                        }
                        Button(
                            onClick = { controller.generateProxyForSelectedClip() },
                            enabled = !state.isGeneratingProxy,
                            colors = ButtonDefaults.buttonColors(containerColor = ActiveRail, contentColor = ElectricLime),
                            modifier = Modifier.fillMaxWidth().height(34.dp),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(if (state.isGeneratingProxy) "Generating 720p Proxy..." else if (clip.proxyFilePath != null) "720p Proxy Active ✓" else "Build 720p Scrubbing Proxy", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Chroma Key & Background Cutout
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(StudioSlate).border(1.dp, BorderHairline, RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto Chroma Key / Cutout", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                            Switch(
                                checked = clip.chromaKey.enabled,
                                onCheckedChange = { on -> controller.updateSelectedChromaKey { it.copy(enabled = on) } },
                                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
                            )
                        }
                        if (clip.chromaKey.enabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("#00FF00" to "Green Screen", "#0047FF" to "Blue Screen").forEach { (hex, label) ->
                                    val active = clip.chromaKey.keyColorHex.equals(hex, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(if (active) ElectricLime.copy(alpha = 0.2f) else ObsidianBg)
                                            .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(6.dp))
                                            .clickable { controller.updateSelectedChromaKey { it.copy(keyColorHex = hex) } }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                                    }
                                }
                            }
                            Text("Key Tolerance ${(clip.chromaKey.similarity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            Slider(
                                value = clip.chromaKey.similarity,
                                onValueChange = { v -> controller.updateSelectedChromaKey { it.copy(similarity = v) } },
                                valueRange = 0.08f..0.65f,
                                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
                            )
                        }
                    }

                    // Multi-Mask Stack
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(StudioSlate).border(1.dp, BorderHairline, RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Mask Stack (${clip.masks.size} layers)", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SharedMaskKind.entries.forEach { mk ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ActiveRail)
                                        .clickable { controller.addMaskLayerToSelected(mk) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("+ ${mk.label}", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                                }
                            }
                        }
                        clip.masks.forEach { mask ->
                            Row(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(ObsidianBg).padding(horizontal = 8.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${mask.kind.label} ${if (mask.inverted) "(Inverted)" else ""}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Invert", style = MaterialTheme.typography.labelSmall, color = ElectricLime, modifier = Modifier.clickable { controller.toggleMaskInvertOnSelected(mask.id) })
                                    Text("Del", style = MaterialTheme.typography.labelSmall, color = ErrorCrimson, modifier = Modifier.clickable { controller.removeMaskLayerFromSelected(mask.id) })
                                }
                            }
                        }
                    }

                    // Speed Ramp Curves + Curve Visualizer
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(StudioSlate).border(1.dp, BorderHairline, RoundedCornerShape(8.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Speed Ramp Curve (${clip.speedCurve.label})", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(6.dp)).background(ObsidianBg)) {
                            val pts = clip.speedCurve.controlPoints
                            if (pts.size >= 2) {
                                val path = Path()
                                pts.forEachIndexed { idx, v ->
                                    val x = (idx.toFloat() / (pts.size - 1)) * size.width
                                    val y = size.height - ((v.coerceIn(0.2f, 3f) / 3f) * (size.height - 12f) + 6f)
                                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    drawCircle(ElectricLime, radius = 3.5f, center = Offset(x, y))
                                }
                                drawPath(path, color = ElectricLime, style = Stroke(width = 2.5f))
                            }
                        }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            SharedSpeedCurvePreset.entries.forEach { curve ->
                                val active = clip.speedCurve == curve
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) ElectricLime else ActiveRail)
                                        .clickable { controller.applySpeedCurveToSelected(curve) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(curve.label, style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Voice Isolation (independent Voice / Background sliders), One-Switch Voice Cleanup,
 * Voice FX (Chipmunk, Robot, Telephone, Deep Bass, Echo, Radio, Studio),
 * Live Mic Voiceover REC, and Local Offline TTS + Voice Cloning.
 */
@Composable
fun DesktopVoiceProControls(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    val clip = state.selectedVideoClip ?: state.timeline.videoClipAt(state.playheadMs)?.clip
    val vc = clip?.voiceIsolation ?: com.lumacut.shared.SharedVoiceIsolationConfig()
    var localTtsText by remember { mutableStateOf("Welcome back to our channel! Everything runs 100% locally.") }
    var voicePitch by remember { mutableStateOf(1.0f) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.GraphicEq, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
            Text("Voice Isolation, Cleanup & Voiceover", style = MaterialTheme.typography.labelLarge, color = ChalkWhite, fontWeight = FontWeight.Bold)
        }

        // Live Mic Voiceover Recorder Button
        Button(
            onClick = { controller.toggleMicVoiceoverRecording() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.isRecordingMic) ErrorCrimson else ElectricLime,
                contentColor = if (state.isRecordingMic) ChalkWhite else OnLime
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(36.dp).testTag("desktop_mic_record_button")
        ) {
            Icon(if (state.isRecordingMic) Icons.Default.Stop else Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (state.isRecordingMic) "Stop & Insert Mic Voiceover" else "Record Live Voiceover (Local Mic)", fontWeight = FontWeight.Bold)
        }

        // One-Switch Voice Cleanup + Voice Isolation
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("One-Switch Voice Cleanup (Denoise + LUFS)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
            Switch(
                checked = vc.oneSwitchCleanup,
                onCheckedChange = { on -> controller.updateSelectedVoiceIsolation { it.copy(oneSwitchCleanup = on) } },
                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Voice Isolation (Voice vs Music)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
            Switch(
                checked = vc.enabled,
                onCheckedChange = { on -> controller.updateSelectedVoiceIsolation { it.copy(enabled = on) } },
                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
            )
        }
        if (vc.enabled) {
            Text("Voice Level ${(vc.voiceLevel * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ElectricLime)
            Slider(
                value = vc.voiceLevel,
                onValueChange = { v -> controller.updateSelectedVoiceIsolation { it.copy(voiceLevel = v) } },
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
            )
            Text("Background / Music Level ${(vc.backgroundLevel * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            Slider(
                value = vc.backgroundLevel,
                onValueChange = { v -> controller.updateSelectedVoiceIsolation { it.copy(backgroundLevel = v) } },
                valueRange = 0f..2f,
                colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
            )
        }

        // Voice Character Effects
        Text("Voice Effects (Chipmunk, Robot, Telephone...)", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            SharedVoiceEffectPreset.entries.forEach { fx ->
                val active = vc.voiceEffect == fx
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) ElectricLime else ActiveRail)
                        .clickable { controller.updateSelectedVoiceIsolation { it.copy(voiceEffect = fx) } }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(fx.label, style = MaterialTheme.typography.labelSmall, color = if (active) OnLime else ChalkWhite)
                }
            }
        }

        HorizontalDivider(color = BorderHairline)

        // 100% Local Offline TTS + Pitch Voice Cloning
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(15.dp))
            Text("Local Offline TTS & Voice Cloning", style = MaterialTheme.typography.labelMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = localTtsText,
            onValueChange = { localTtsText = it },
            label = { Text("Narration Script (100% Offline)") },
            maxLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ElectricLime,
                unfocusedBorderColor = BorderHairline,
                focusedTextColor = ChalkWhite,
                unfocusedTextColor = ChalkWhite
            ),
            modifier = Modifier.fillMaxWidth().onFocusChanged { controller.setTextInputFocused(it.isFocused) }
        )
        Text("Voice Pitch / Clone Match ${String.format("%.2f", voicePitch)}x", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Slider(
            value = voicePitch,
            onValueChange = { voicePitch = it },
            valueRange = 0.75f..1.35f,
            colors = SliderDefaults.colors(thumbColor = ElectricLime, activeTrackColor = ElectricLime)
        )
        Button(
            onClick = { controller.generateLocalOfflineTts(localTtsText, pitchFactor = voicePitch) },
            enabled = !state.isGeneratingTts,
            colors = ButtonDefaults.buttonColors(containerColor = ActiveRail, contentColor = ElectricLime),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(34.dp)
        ) {
            Text(if (state.isGeneratingTts) "Synthesizing Locally..." else "Generate Offline Voice & Insert", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Vector Shapes & 13-Language Multilingual Title Presets helper section for Titles & Shapes tab.
 */
@Composable
fun DesktopShapesAndMultilingualSection(
    state: DesktopEditorUiState,
    controller: DesktopEditorController
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Multilingual Title Presets (13 Languages + Emoji)", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SharedCreativeCatalog.multilingualTitlePresets.forEach { preset ->
                val plate = parseDesktopHex(preset.plateColorHex, ActiveRail)
                Column(
                    modifier = Modifier
                        .width(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(plate.copy(alpha = 0.28f))
                        .border(1.dp, plate.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .clickable { controller.addMultilingualTitlePreset(preset) }
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("${preset.emojiBadge} ${preset.languageName}", style = MaterialTheme.typography.labelSmall, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text(preset.sampleText, style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        Text("Vector Shapes (Gradients, Outlines & Shadows)", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            SharedShapeKind.entries.forEach { kind ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(ActiveRail)
                        .border(1.dp, BorderHairline, RoundedCornerShape(7.dp))
                        .clickable { controller.addShapeOverlayAtPlayhead(kind, label = kind.label) }
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(13.dp))
                        Text(kind.label, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    }
                }
            }
        }

        if (state.timeline.shapeOverlays.isNotEmpty()) {
            state.timeline.shapeOverlays.forEach { shape ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(ObsidianBg).padding(horizontal = 8.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${shape.kind.label} (${shape.durationMs / 1000L}s)", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    Text("Remove", style = MaterialTheme.typography.labelSmall, color = ErrorCrimson, modifier = Modifier.clickable { controller.removeShapeOverlay(shape.id) })
                }
            }
        }
    }
}

/**
 * Embedded Local MCP Server & JSON-RPC 2.0 Console for Claude Desktop / Scripts.
 */
@Composable
fun DesktopMcpAutomationPanel(
    state: DesktopEditorUiState,
    controller: DesktopEditorController,
    onCopyToClipboard: (String, String) -> Unit
) {
    var rpcPayload by remember {
        mutableStateOf("""{"jsonrpc":"2.0","id":1,"method":"timeline.status","params":{}}""")
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 100% Local Offline Lock Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(9.dp))
                .background(if (state.timeline.localOnlyMode) ElectricLime.copy(alpha = 0.14f) else StudioSlate)
                .border(1.dp, if (state.timeline.localOnlyMode) ElectricLime else BorderHairline, RoundedCornerShape(9.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                Column {
                    Text("100% Local Offline Studio", style = MaterialTheme.typography.labelMedium, color = ChalkWhite, fontWeight = FontWeight.Bold)
                    Text("Nothing uploads. Loopback only.", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = SilverMuted)
                }
            }
            Switch(
                checked = state.timeline.localOnlyMode,
                onCheckedChange = { controller.toggleLocalOnlyMode(it) },
                colors = SwitchDefaults.colors(checkedThumbColor = OnLime, checkedTrackColor = ElectricLime)
            )
        }

        // Embedded MCP Server Control
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(StudioSlate).border(1.dp, BorderHairline, RoundedCornerShape(9.dp)).padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.Terminal, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                Text("Built-In MCP & JSON-RPC Server", style = MaterialTheme.typography.labelLarge, color = ChalkWhite, fontWeight = FontWeight.Bold)
            }
            Text(
                text = if (state.mcpServerRunning) "Listening on http://127.0.0.1:${state.mcpServerPort}/mcp" else "Server stopped (binds strictly to 127.0.0.1)",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = if (state.mcpServerRunning) ElectricLime else SilverMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = { controller.toggleMcpServer() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (state.mcpServerRunning) ErrorCrimson else ElectricLime,
                        contentColor = if (state.mcpServerRunning) ChalkWhite else OnLime
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(34.dp).testTag("desktop_mcp_toggle_button")
                ) {
                    Text(if (state.mcpServerRunning) "Stop Server" else "Start MCP Server", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = { onCopyToClipboard(controller.getMcpOneLineConfig(), "MCP Config") },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("1-Line Config", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                }
            }

            // Quick JSON-RPC Command Presets
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf(
                    "tools/list" to """{"jsonrpc":"2.0","id":1,"method":"tools/list"}""",
                    "Status" to """{"jsonrpc":"2.0","id":2,"method":"timeline.status"}""",
                    "IG Watermark" to """{"jsonrpc":"2.0","id":3,"method":"brand.setWatermark","params":{"platform":"INSTAGRAM","text":"@my.creator.page"}}""",
                    "Add Outro" to """{"jsonrpc":"2.0","id":4,"method":"brand.insertOutro","params":{"channelName":"My Channel","editorName":"Edited by Me"}}""",
                    "Whoosh SFX" to """{"jsonrpc":"2.0","id":5,"method":"sfx.insert","params":{"presetId":"sfx_whoosh"}}"""
                ).forEach { (label, json) ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ActiveRail)
                            .clickable {
                                rpcPayload = json
                                controller.runLocalJsonRpcScript(json)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = ElectricLime)
                    }
                }
            }

            OutlinedTextField(
                value = rpcPayload,
                onValueChange = { rpcPayload = it },
                label = { Text("JSON-RPC 2.0 / MCP Command") },
                maxLines = 3,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricLime,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier.fillMaxWidth().onFocusChanged { controller.setTextInputFocused(it.isFocused) }
            )
            Button(
                onClick = { controller.runLocalJsonRpcScript(rpcPayload) },
                colors = ButtonDefaults.buttonColors(containerColor = ActiveRail, contentColor = ElectricLime),
                shape = RoundedCornerShape(7.dp),
                modifier = Modifier.fillMaxWidth().height(34.dp)
            ) {
                Text("Execute Local JSON-RPC", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }

            if (state.lastMcpResponse.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                        .padding(8.dp)
                ) {
                    Text(state.lastMcpResponse, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ElectricLime, maxLines = 6, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

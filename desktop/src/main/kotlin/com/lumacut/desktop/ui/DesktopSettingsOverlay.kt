package com.lumacut.desktop.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.lumacut.desktop.input.DesktopKeyEventHandler
import com.lumacut.desktop.state.DesktopAppSettings
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopSettingsSection
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.ErrorCrimson
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.shared.SharedAiProvider

/**
 * 2-Column Windows Desktop Settings Overlay modeled on the uploaded desktop Settings screenshot:
 * Left category sidebar (General, Appearance, Shortcuts, Automation, Version, About) +
 * Right grouped preference cards with Electric Lime toggles, dropdown selectors & shortcut reference.
 */
@Composable
fun DesktopSettingsOverlay(
    state: DesktopEditorUiState,
    onSelectSection: (DesktopSettingsSection) -> Unit,
    onUpdateSettings: ((DesktopAppSettings) -> DesktopAppSettings) -> Unit,
    onToggleAudioMeter: () -> Unit,
    onResetLayout: () -> Unit,
    onVerifyAndSaveAiKey: (SharedAiProvider, String, (Result<String>) -> Unit) -> Unit = { _, _, _ -> },
    onRemoveAiKey: (SharedAiProvider) -> Unit = {},
    onSelectCaptionProvider: (SharedAiProvider) -> Unit = {},
    onSelectTtsProvider: (SharedAiProvider) -> Unit = {},
    onTextInputFocusChanged: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable { onDismiss() }
            .testTag("desktop_settings_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(820.dp)
                .height(580.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                .clickable(enabled = false) {}
        ) {
            // Top Settings Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(StudioSlate)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(34.dp).testTag("desktop_settings_close")
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close Settings", tint = SilverMuted)
                }
            }
            HorizontalDivider(color = BorderHairline, thickness = 1.dp)

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Left Category Rail
                Column(
                    modifier = Modifier
                        .width(206.dp)
                        .fillMaxHeight()
                        .background(StudioSlate.copy(alpha = 0.65f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DesktopSettingsSection.entries.forEach { section ->
                        val active = state.activeSettingsSection == section
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) LimeContainer else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (active) ElectricLime.copy(alpha = 0.45f) else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectSection(section) }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("settings_nav_${section.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = sectionIcon(section),
                                contentDescription = null,
                                tint = if (active) ElectricLime else SilverMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = section.label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) ElectricLime else ChalkWhite,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(BorderHairline))

                // Right Content Column
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (state.activeSettingsSection) {
                        DesktopSettingsSection.GENERAL -> GeneralSettingsContent(
                            settings = state.desktopSettings,
                            onUpdate = onUpdateSettings
                        )
                        DesktopSettingsSection.AI_KEYS -> AiApiKeysSettingsContent(
                            state = state,
                            onVerifyAndSave = onVerifyAndSaveAiKey,
                            onRemove = onRemoveAiKey,
                            onSelectCaptionProvider = onSelectCaptionProvider,
                            onSelectTtsProvider = onSelectTtsProvider,
                            onTextInputFocusChanged = onTextInputFocusChanged
                        )
                        DesktopSettingsSection.APPEARANCE -> AppearanceSettingsContent(
                            showAudioMeter = state.showAudioMeter,
                            rememberLayout = state.desktopSettings.rememberLayout,
                            onToggleAudioMeter = onToggleAudioMeter,
                            onToggleRememberLayout = { v -> onUpdateSettings { it.copy(rememberLayout = v) } },
                            onResetLayout = onResetLayout
                        )
                        DesktopSettingsSection.SHORTCUTS -> ShortcutsSettingsContent()
                        DesktopSettingsSection.AUTOMATION -> AutomationSettingsContent(state)
                        DesktopSettingsSection.VERSION -> VersionSettingsContent()
                        DesktopSettingsSection.ABOUT -> AboutSettingsContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun GeneralSettingsContent(
    settings: DesktopAppSettings,
    onUpdate: ((DesktopAppSettings) -> DesktopAppSettings) -> Unit
) {
    Text("General", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    SettingsCardGroup {
        SettingsLimeToggleRow(
            title = "Magnetic timeline",
            subtitle = "Snap clip edges, playhead, and chapter markers automatically during scrubbing",
            checked = settings.magneticTimeline,
            onCheckedChange = { checked -> onUpdate { it.copy(magneticTimeline = checked) } }
        )
        SettingsCardDivider()
        SettingsLimeToggleRow(
            title = "Playhead snapping",
            subtitle = "Align splits and trims to nearby clip boundaries",
            checked = settings.playheadSnapping,
            onCheckedChange = { checked -> onUpdate { it.copy(playheadSnapping = checked) } }
        )
        SettingsCardDivider()
        SettingsLimeToggleRow(
            title = "Auto-save drafts",
            subtitle = "Track recent projects automatically when saving .lumacut.json files",
            checked = settings.autoSaveDrafts,
            onCheckedChange = { checked -> onUpdate { it.copy(autoSaveDrafts = checked) } }
        )
        SettingsCardDivider()
        SettingsLimeToggleRow(
            title = "Draw preview on GPU",
            subtitle = "Hardware-accelerated Skia canvas rendering for smooth scrubbing",
            checked = settings.gpuPreviewAccel,
            onCheckedChange = { checked -> onUpdate { it.copy(gpuPreviewAccel = checked) } }
        )
    }

    Text("Default Project Output", style = MaterialTheme.typography.titleMedium, color = ChalkWhite)
    SettingsCardGroup {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Default Export Resolution", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
                Text("Used for new timelines and quick exports", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(720, 1080, 2160).forEach { h ->
                    val picked = settings.defaultExportHeight == h
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (picked) ElectricLime else ActiveRail)
                            .clickable { onUpdate { it.copy(defaultExportHeight = h) } }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = if (h == 2160) "4K" else "${h}p",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) OnLime else ChalkWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
        SettingsCardDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Default Frame Rate", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
                Text("Timeline & MP4 export cadence", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(24, 30, 60).forEach { fps ->
                    val picked = settings.defaultExportFps == fps
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (picked) ElectricLime else ActiveRail)
                            .clickable { onUpdate { it.copy(defaultExportFps = fps) } }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "$fps fps",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (picked) OnLime else ChalkWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsContent(
    showAudioMeter: Boolean,
    rememberLayout: Boolean,
    onToggleAudioMeter: () -> Unit,
    onToggleRememberLayout: (Boolean) -> Unit,
    onResetLayout: () -> Unit
) {
    Text("Appearance & Workspace", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    SettingsCardGroup {
        SettingsLimeToggleRow(
            title = "Stereo L/R Audio Level Meter",
            subtitle = "Show the live vertical 0 to -60 dB meter docked on the right edge of Timeline 1",
            checked = showAudioMeter,
            onCheckedChange = { onToggleAudioMeter() }
        )
        SettingsCardDivider()
        SettingsLimeToggleRow(
            title = "Remember panel layout",
            subtitle = "Keep modular card visibility (Library, Preview, Inspector, Timeline) across sessions",
            checked = rememberLayout,
            onCheckedChange = onToggleRememberLayout
        )
        SettingsCardDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Reset 4-Card Modular Layout", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
                Text("Restore Library, Preview, Details/Inspector, and Timeline cards", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ActiveRail)
                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                    .clickable { onResetLayout() }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Text("Reset Layout", style = MaterialTheme.typography.labelMedium, color = ElectricLime, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ShortcutsSettingsContent() {
    Text("Keyboard Shortcuts", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    Text(
        text = "Standard NLE shortcuts active across the Windows Studio Workspace (automatically paused while typing in text inputs).",
        style = MaterialTheme.typography.bodySmall,
        color = SilverMuted
    )
    val grouped = DesktopKeyEventHandler.cheatsheet.groupBy { it.category }
    grouped.forEach { (category, entries) ->
        Text(category, style = MaterialTheme.typography.titleSmall, color = ElectricLime)
        SettingsCardGroup {
            entries.forEachIndexed { idx, entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(entry.label, style = MaterialTheme.typography.bodySmall, color = ChalkWhite)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(ActiveRail)
                            .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = entry.keys,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ElectricLime
                        )
                    }
                }
                if (idx < entries.lastIndex) SettingsCardDivider()
            }
        }
    }
}

@Composable
private fun AutomationSettingsContent(state: DesktopEditorUiState) {
    Text("FFmpeg & Project Interop", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    SettingsCardGroup {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = if (state.ffmpegAvailability.isAvailable) "Bundled / System FFmpeg Detected" else "FFmpeg Not Detected",
                style = MaterialTheme.typography.titleSmall,
                color = if (state.ffmpegAvailability.isAvailable) ElectricLime else ChalkWhite
            )
            Text(
                text = "FFmpeg binary: ${state.ffmpegAvailability.ffmpegPath.ifBlank { "Not found on PATH or bundled resources" }}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = SilverMuted
            )
            Text(
                text = "FFprobe binary: ${state.ffmpegAvailability.ffprobePath.ifBlank { "Not found" }}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = SilverMuted
            )
        }
        SettingsCardDivider()
        Text(
            text = "Cross-Platform Project Format (.lumacut.json)",
            style = MaterialTheme.typography.titleSmall,
            color = ChalkWhite
        )
        Text(
            text = "Projects saved on Windows Desktop use the identical shared JSON timeline schema as LumaCut Android — including video clips, speed/reverse, color grading, text overlays, chapter markers, and global mute state.",
            style = MaterialTheme.typography.bodySmall,
            color = SilverMuted
        )
    }
}

@Composable
private fun VersionSettingsContent() {
    Text("Version", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    SettingsCardGroup {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("LumaCut Desktop", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Text("v1.0.0 (Windows x64)", style = MaterialTheme.typography.bodyMedium, color = ElectricLime, fontWeight = FontWeight.SemiBold)
        }
        SettingsCardDivider()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("UI Engine", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Text("Compose Multiplatform Desktop (Skia)", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        }
        SettingsCardDivider()
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Shared Core", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Text("LumaCut Kotlin Multi-Module Timeline", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
        }
    }
}

@Composable
private fun AboutSettingsContent() {
    Text("About LumaCut Studio", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    SettingsCardGroup {
        Text(
            text = "LumaCut Studio is an offline-first multi-track video editor built for both Android and Windows Desktop. Edit with frame-accurate zoom, magnetic snapping, non-destructive color grading, titles, chapter markers, and direct FFmpeg MP4 rendering.",
            style = MaterialTheme.typography.bodyMedium,
            color = SilverMuted
        )
    }
}

@Composable
private fun SettingsCardGroup(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
}

@Composable
private fun SettingsLimeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnLime,
                checkedTrackColor = ElectricLime,
                uncheckedThumbColor = SilverMuted,
                uncheckedTrackColor = ActiveRail,
                uncheckedBorderColor = BorderHairline
            )
        )
    }
}

@Composable
private fun SettingsCardDivider() {
    HorizontalDivider(color = BorderHairline.copy(alpha = 0.6f), thickness = 0.75.dp)
}

@Composable
private fun AiApiKeysSettingsContent(
    state: DesktopEditorUiState,
    onVerifyAndSave: (SharedAiProvider, String, (Result<String>) -> Unit) -> Unit,
    onRemove: (SharedAiProvider) -> Unit,
    onSelectCaptionProvider: (SharedAiProvider) -> Unit,
    onSelectTtsProvider: (SharedAiProvider) -> Unit,
    onTextInputFocusChanged: (Boolean) -> Unit
) {
    val creds = state.aiCredentials
    var selectedProvider by remember { mutableStateOf(SharedAiProvider.GEMINI) }
    var keyDraft by remember(selectedProvider) { mutableStateOf("") }
    var isVerifying by remember { mutableStateOf(false) }
    var feedback by remember(selectedProvider) { mutableStateOf<String?>(null) }
    var errorMsg by remember(selectedProvider) { mutableStateOf<String?>(null) }

    Text("AI & API Keys", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
    Text(
        text = "Add your own Gemini, OpenAI, or ElevenLabs API keys to unlock multilingual Auto-Captions (Native, Romanized Pronunciation, Translated English) and neural Text-to-Speech. Keys are encrypted locally on this PC.",
        style = MaterialTheme.typography.bodySmall,
        color = SilverMuted
    )

    // Active Default Engines Card
    SettingsCardGroup {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Auto-Captions Engine", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
                Text("Native script, English pronunciation, or English translation", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(SharedAiProvider.GEMINI, SharedAiProvider.OPENAI).forEach { p ->
                    val picked = creds.activeCaptionProvider == p
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (picked) ElectricLime else ActiveRail)
                            .clickable { onSelectCaptionProvider(p) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(p.shortBadge, style = MaterialTheme.typography.labelMedium, color = if (picked) OnLime else ChalkWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        SettingsCardDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Text-to-Speech Engine", style = MaterialTheme.typography.bodyMedium, color = ChalkWhite)
                Text("Voiceover synthesis added straight onto A1", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SharedAiProvider.entries.forEach { p ->
                    val picked = creds.activeTtsProvider == p
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (picked) ElectricLime else ActiveRail)
                            .clickable { onSelectTtsProvider(p) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(p.shortBadge, style = MaterialTheme.typography.labelMedium, color = if (picked) OnLime else ChalkWhite, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    // Provider Key Configuration Card
    SettingsCardGroup {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SharedAiProvider.entries.forEach { provider ->
                val active = selectedProvider == provider
                val configured = creds.hasKeyFor(provider)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) LimeContainer else ActiveRail)
                        .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(8.dp))
                        .clickable { selectedProvider = provider }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("desktop_ai_provider_${provider.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (configured) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TrackOverlayEmerald, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = provider.shortBadge,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (active) ElectricLime else ChalkWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        val capabilities = buildList {
            if (selectedProvider.supportsCaptions) add("Multilingual Auto-Captions")
            if (selectedProvider.supportsTts) add("Neural Text-to-Speech")
        }.joinToString(" + ")
        Text("${selectedProvider.displayName} · $capabilities", style = MaterialTheme.typography.labelSmall, color = SilverMuted)

        if (creds.hasKeyFor(selectedProvider)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Saved key: ${creds.maskedKeyFor(selectedProvider)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TrackOverlayEmerald
                )
                IconButton(
                    onClick = {
                        onRemove(selectedProvider)
                        feedback = "Removed ${selectedProvider.shortBadge} key"
                        errorMsg = null
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove key", tint = ErrorCrimson, modifier = Modifier.size(16.dp))
                }
            }
        }

        OutlinedTextField(
            value = keyDraft,
            onValueChange = { keyDraft = it },
            label = { Text("${selectedProvider.shortBadge} API Key", color = SilverMuted) },
            placeholder = { Text(selectedProvider.keyHint, color = SilverMuted.copy(alpha = 0.6f)) },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = ChalkWhite,
                unfocusedTextColor = ChalkWhite,
                focusedBorderColor = ElectricLime,
                unfocusedBorderColor = BorderHairline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onTextInputFocusChanged(it.isFocused) }
                .testTag("desktop_ai_key_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                enabled = !isVerifying && keyDraft.isNotBlank(),
                onClick = {
                    isVerifying = true
                    feedback = null
                    errorMsg = null
                    onVerifyAndSave(selectedProvider, keyDraft) { res ->
                        isVerifying = false
                        res.onSuccess { msg ->
                            keyDraft = ""
                            feedback = msg
                        }.onFailure { err ->
                            errorMsg = err.localizedMessage ?: "Verification failed"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricLime, contentColor = OnLime),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(38.dp).testTag("desktop_ai_verify_save_btn")
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(color = OnLime, strokeWidth = 2.dp, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verifying…", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify & Save Key", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = "Get key: ${selectedProvider.signupUrl}",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }

        if (!feedback.isNullOrBlank()) {
            Text(feedback!!, style = MaterialTheme.typography.labelSmall, color = TrackOverlayEmerald)
        }
        if (!errorMsg.isNullOrBlank()) {
            Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = ErrorCrimson)
        }
    }
}

private fun sectionIcon(section: DesktopSettingsSection): ImageVector = when (section) {
    DesktopSettingsSection.GENERAL -> Icons.Default.Settings
    DesktopSettingsSection.AI_KEYS -> Icons.Default.Key
    DesktopSettingsSection.APPEARANCE -> Icons.Default.Palette
    DesktopSettingsSection.SHORTCUTS -> Icons.Default.Keyboard
    DesktopSettingsSection.AUTOMATION -> Icons.Default.Terminal
    DesktopSettingsSection.VERSION -> Icons.Default.Verified
    DesktopSettingsSection.ABOUT -> Icons.Default.Info
}

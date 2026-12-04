package com.lumacut.desktop.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.state.DesktopSettingsSection
import com.lumacut.desktop.state.RecentProjectEntry
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.ChalkWhite
import com.lumacut.desktop.theme.ElectricLime
import com.lumacut.desktop.theme.LimeContainer
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.OnLime
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import com.lumacut.desktop.theme.StudioSlate
import com.lumacut.desktop.theme.TrackAudioRose
import com.lumacut.desktop.theme.TrackOverlayEmerald
import com.lumacut.desktop.theme.TrackVideoBlue
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.formatSharedTimecode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Windows Desktop Welcome / Project Hub modeled on the uploaded desktop reference screenshot:
 * - Bold "Welcome back" title with Electric Lime accent
 * - High-contrast white "+ New project" card + dark "Open project" card
 * - "Recent projects" grid with duration pills, resolution/fps metadata & quick templates
 * - Right-column gradient "What's new" banner + "Learn and community" studio quick links
 */
@Composable
fun DesktopWelcomeHubScreen(
    state: DesktopEditorUiState,
    onCreateNewProject: (String, SharedAspectRatio) -> Unit,
    onOpenProjectDialog: () -> Unit,
    onOpenRecentProject: (RecentProjectEntry) -> Unit,
    onRemoveRecentProject: (String) -> Unit,
    onOpenSettings: (DesktopSettingsSection) -> Unit,
    onResetLayout: () -> Unit
) {
    var selectedAspect by remember { mutableStateOf(SharedAspectRatio.RATIO_16_9) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(horizontal = 36.dp, vertical = 24.dp)
            .testTag("desktop_welcome_hub")
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ElectricLime),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Movie, contentDescription = null, tint = OnLime, modifier = Modifier.size(18.dp))
                }
                Text(
                    text = "LumaCut Studio",
                    style = MaterialTheme.typography.titleLarge,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (state.ffmpegAvailability.isAvailable) LimeContainer else ActiveRail)
                        .border(
                            1.dp,
                            if (state.ffmpegAvailability.isAvailable) ElectricLime.copy(alpha = 0.5f) else BorderHairline,
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (state.ffmpegAvailability.isAvailable) "FFmpeg Ready" else "FFmpeg Offline",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.ffmpegAvailability.isAvailable) ElectricLime else SilverMuted
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSlate)
                        .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                        .clickable { onOpenSettings(DesktopSettingsSection.SHORTCUTS) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Keyboard, contentDescription = null, tint = SilverMuted, modifier = Modifier.size(15.dp))
                    Text("Shortcuts", style = MaterialTheme.typography.labelMedium, color = ChalkWhite)
                }
                IconButton(
                    onClick = { onOpenSettings(DesktopSettingsSection.GENERAL) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioSlate)
                        .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                        .testTag("welcome_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Open Settings", tint = ChalkWhite, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))

        // Main Two-Column Hub Body
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // LEFT COLUMN (67%): Welcome Heading, New/Open Hero Cards, Recent Projects Grid
            Column(
                modifier = Modifier
                    .weight(0.67f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = buildAnnotatedString {
                            append("Welcome ")
                            withStyle(SpanStyle(color = ElectricLime)) {
                                append("back")
                            }
                        },
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = ChalkWhite
                    )
                    Text(
                        text = "Start a new multi-track timeline or reopen a recent .lumacut.json studio project.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SilverMuted
                    )
                }

                // Aspect ratio quick selector pills above hero cards
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Default Canvas:", style = MaterialTheme.typography.labelMedium, color = SilverMuted)
                    SharedAspectRatio.entries.forEach { ratio ->
                        val active = selectedAspect == ratio
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) LimeContainer else StudioSlate)
                                .border(1.dp, if (active) ElectricLime else BorderHairline, RoundedCornerShape(999.dp))
                                .clickable { selectedAspect = ratio }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = ratio.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ElectricLime else SilverMuted,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Side-by-side High-Contrast White "+ New project" & Dark "Open project" cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // White "+ New project" primary card (matching reference screenshot)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(ChalkWhite)
                            .clickable {
                                onCreateNewProject("Untitled LumaCut Project", selectedAspect)
                            }
                            .padding(18.dp)
                            .testTag("welcome_new_project_card"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ObsidianBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = "New project",
                                style = MaterialTheme.typography.titleLarge,
                                color = ObsidianBg,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Create blank ${selectedAspect.label} timeline",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF4A4A55)
                            )
                        }
                    }

                    // Dark "Open project" card
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSlate)
                            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                            .clickable { onOpenProjectDialog() }
                            .padding(18.dp)
                            .testTag("welcome_open_project_card"),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ActiveRail),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text(
                                text = "Open project",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChalkWhite,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Load .lumacut.json from disk or Android",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }
                    }
                }

                // Recent Projects Grid
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Recent projects",
                            style = MaterialTheme.typography.titleLarge,
                            color = ChalkWhite,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (state.recentProjects.isEmpty()) "Quick Starters" else "${state.recentProjects.size} saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }

                    if (state.recentProjects.isEmpty()) {
                        // Clean starter presets row so first launch looks rich & immediately actionable
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StarterDesktopPresetCard(
                                title = "YouTube 1080p",
                                subtitle = "1920 × 1080 · 30 fps",
                                badge = "16:9",
                                accent = TrackVideoBlue,
                                onClick = { onCreateNewProject("YouTube Cut", SharedAspectRatio.RATIO_16_9) },
                                modifier = Modifier.weight(1f)
                            )
                            StarterDesktopPresetCard(
                                title = "Vertical Reels",
                                subtitle = "1080 × 1920 · 30 fps",
                                badge = "9:16",
                                accent = ElectricLime,
                                onClick = { onCreateNewProject("Vertical Short", SharedAspectRatio.RATIO_9_16) },
                                modifier = Modifier.weight(1f)
                            )
                            StarterDesktopPresetCard(
                                title = "Social Square",
                                subtitle = "1080 × 1080 · 30 fps",
                                badge = "1:1",
                                accent = TrackAudioRose,
                                onClick = { onCreateNewProject("Square Promo", SharedAspectRatio.RATIO_1_1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        state.recentProjects.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { entry ->
                                    RecentProjectCard(
                                        entry = entry,
                                        thumbnail = state.recentThumbnails[entry.filePath],
                                        isLoadingThumbnail = entry.filePath in state.loadingThumbnails,
                                        onOpen = { onOpenRecentProject(entry) },
                                        onRemove = { onRemoveRecentProject(entry.filePath) },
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

            // RIGHT COLUMN (33%): Gradient "What's new" Banner + "Learn and community" Links
            Column(
                modifier = Modifier
                    .weight(0.33f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Gradient What's New Card (matching reference screenshot)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF28350E),
                                    Color(0xFF1A2216),
                                    StudioSlate
                                )
                            )
                        )
                        .border(1.dp, ElectricLime.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(16.dp))
                        Text(
                            text = "What's new",
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricLime,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Modular 4-Card NLE Workspace",
                        style = MaterialTheme.typography.titleLarge,
                        color = ChalkWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• Media & Assets Library card with instant clip & title add\n" +
                            "• Live Stereo L/R Audio Level Meter (0 to -60 dB)\n" +
                            "• Playhead-anchored Ctrl+Scroll timeline zoom & Fit-to-View\n" +
                            "• Full J/K/L shuttle, Split (S), and portable .lumacut.json sync",
                        style = MaterialTheme.typography.bodySmall,
                        color = SilverMuted,
                        lineHeight = 18.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ElectricLime)
                            .clickable { onCreateNewProject("Studio Cut", selectedAspect) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Open Studio Workspace",
                            style = MaterialTheme.typography.labelLarge,
                            color = OnLime,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Learn & Quick Studio Controls Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioSlate)
                        .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Studio resources",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    HubResourceRow(
                        icon = Icons.Default.Key,
                        title = "AI API Keys (Captions & TTS)",
                        subtitle = "Configure Gemini, OpenAI & ElevenLabs keys",
                        onClick = { onOpenSettings(DesktopSettingsSection.AI_KEYS) }
                    )
                    HubResourceRow(
                        icon = Icons.Default.Keyboard,
                        title = "Keyboard shortcuts",
                        subtitle = "Space, J/K/L shuttle, S split, Ctrl+Z/Y",
                        onClick = { onOpenSettings(DesktopSettingsSection.SHORTCUTS) }
                    )
                    HubResourceRow(
                        icon = Icons.Default.Settings,
                        title = "Workspace & timeline settings",
                        subtitle = "Magnetic timeline, defaults & GPU preview",
                        onClick = { onOpenSettings(DesktopSettingsSection.GENERAL) }
                    )
                    HubResourceRow(
                        icon = Icons.Default.Tune,
                        title = "Reset 4-card panel layout",
                        subtitle = "Restore Library, Preview, Inspector & Timeline",
                        onClick = onResetLayout
                    )
                    HubResourceRow(
                        icon = Icons.Default.VideoLibrary,
                        title = "FFmpeg render engine",
                        subtitle = if (state.ffmpegAvailability.isAvailable) "Active & ready for MP4 export" else "Configure FFmpeg path in Settings",
                        onClick = { onOpenSettings(DesktopSettingsSection.AUTOMATION) }
                    )
                }
            }
        }
    }
}

@Composable
private fun StarterDesktopPresetCard(
    title: String,
    subtitle: String,
    badge: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.linearGradient(
                        listOf(accent.copy(alpha = 0.25f), ActiveRail)
                    )
                )
                .padding(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianBg.copy(alpha = 0.8f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
            }
            Icon(
                imageVector = Icons.Default.Movie,
                contentDescription = null,
                tint = accent.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.Center).size(26.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = ChalkWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted, maxLines = 1)
        }
    }
}

@Composable
private fun RecentProjectCard(
    entry: RecentProjectEntry,
    thumbnail: ImageBitmap?,
    isLoadingThumbnail: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateLabel = remember(entry.updatedAtMs) {
        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(entry.updatedAtMs))
    }
    val shimmerTransition = rememberInfiniteTransition(label = "thumb_shimmer")
    val shimmerAlpha by shimmerTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "thumb_shimmer_alpha"
    )

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .clickable { onOpen() }
            .padding(12.dp)
            .testTag("recent_project_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    Brush.linearGradient(
                        listOf(ActiveRail, ObsidianBg)
                    )
                )
        ) {
            Crossfade(
                targetState = thumbnail,
                animationSpec = tween(260),
                label = "recent_thumb_fade",
                modifier = Modifier.fillMaxSize()
            ) { bmp ->
                if (bmp != null) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Thumbnail for ${entry.title}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle bottom scrim so duration pill stays crisp over bright frames
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(34.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                                    )
                                )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (isLoadingThumbnail) ActiveRail.copy(alpha = shimmerAlpha)
                                else Color.Transparent
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Movie,
                            contentDescription = null,
                            tint = SlateDim,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(ObsidianBg.copy(alpha = 0.85f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = formatSharedTimecode(entry.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = ElectricLime
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ObsidianBg.copy(alpha = 0.78f))
                    .clickable { onRemove() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Close, contentDescription = "Remove from recents", tint = SilverMuted, modifier = Modifier.size(13.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleSmall,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${entry.resolutionLabel} · ${entry.fps} fps · $dateLabel",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HubResourceRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ActiveRail.copy(alpha = 0.6f))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ElectricLime, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = SilverMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

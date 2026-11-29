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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.history.CheckpointUi
import com.example.history.CommandCategory
import com.example.history.HistorySnapshotUi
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
import com.example.ui.theme.SlateDim
import com.example.ui.theme.TrackAudioRose
import com.example.ui.theme.TrackFxViolet
import com.example.ui.theme.TrackOverlayEmerald
import com.example.ui.theme.TrackVideoBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_CHECKPOINT_NAMES = listOf("Rough Cut", "Before Grade", "Audio Lock", "Final Cut")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditHistoryBottomSheet(
    history: HistorySnapshotUi,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onJumpToIndex: (Int) -> Unit,
    onClearHistory: () -> Unit,
    onSaveCheckpoint: (name: String, note: String) -> Unit = { _, _ -> },
    onRestoreCheckpoint: (checkpointId: String) -> Unit = {},
    onDeleteCheckpoint: (checkpointId: String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Actions, 1 = Checkpoints
    var checkpointNameDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = InspectorCharcoal,
        contentColor = ChalkWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Global Command History",
                            style = MaterialTheme.typography.titleLarge,
                            color = ChalkWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${history.appliedCount} of ${history.totalCount} steps",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                        if (history.isPersistedCrossSession) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TrackOverlayEmerald.copy(alpha = 0.14f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = "Persisted across sessions",
                                    tint = TrackOverlayEmerald,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Saved Across Sessions",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TrackOverlayEmerald
                                )
                            }
                        }
                    }
                }
                FeatureHelpButton(topic = com.example.model.FeatureHelpTopic.UNDO_REDO)
                if (selectedTab == 0 && history.totalCount > 0) {
                    Spacer(modifier = Modifier.width(4.dp))
                    TextButton(
                        onClick = onClearHistory,
                        modifier = Modifier.testTag("history_clear_button")
                    ) {
                        Text("Clear", color = SilverMuted, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Segmented Tabs: Actions vs Checkpoints
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HistorySegmentTab(
                    label = "Actions (${history.totalCount})",
                    icon = Icons.Default.History,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    testTag = "history_tab_actions",
                    modifier = Modifier.weight(1f)
                )
                HistorySegmentTab(
                    label = "Checkpoints (${history.checkpoints.size})",
                    icon = Icons.Default.Flag,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    testTag = "history_tab_checkpoints",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedTab == 0) {
                // Quick Undo / Redo Action Row with explicit Command labels
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onUndo,
                        enabled = history.canUndo,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ActiveRail,
                            contentColor = ChalkWhite,
                            disabledContainerColor = ActiveRail.copy(alpha = 0.4f),
                            disabledContentColor = SlateDim
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("history_sheet_undo")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = history.undoLabel?.let { "Undo: $it" } ?: "Undo",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = onRedo,
                        enabled = history.canRedo,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ActiveRail,
                            contentColor = ChalkWhite,
                            disabledContainerColor = ActiveRail.copy(alpha = 0.4f),
                            disabledContentColor = SlateDim
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("history_sheet_redo")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = history.redoLabel?.let { "Redo: $it" } ?: "Redo",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (history.entries.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ActiveRail.copy(alpha = 0.5f))
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Every cut, move, trim, filter, mute, and grouped edit is saved here across sessions.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item(key = "initial_state") {
                            val isAtStart = history.appliedCount == 0
                            HistoryRowCard(
                                icon = Icons.Default.Restore,
                                accent = SilverMuted,
                                label = "Session Start",
                                stepText = "#0",
                                groupedCount = 1,
                                isApplied = true,
                                isCurrent = isAtStart,
                                onClick = { onJumpToIndex(0) },
                                testTag = "history_entry_0"
                            )
                        }

                        items(history.entries, key = { "${it.index}_${it.label}_${it.timestampMs}" }) { entry ->
                            HistoryRowCard(
                                icon = entry.category.icon(),
                                accent = entry.category.accentColor(),
                                label = entry.label,
                                stepText = "#${entry.index}",
                                groupedCount = entry.groupedCount,
                                isApplied = entry.isApplied,
                                isCurrent = entry.isCurrent,
                                onClick = { onJumpToIndex(entry.index) },
                                testTag = "history_entry_${entry.index}"
                            )
                        }
                    }
                }
            } else {
                // Checkpoints Tab: Save Milestone + Restore List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ObsidianBg)
                        .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Create Named Checkpoint",
                        style = MaterialTheme.typography.titleSmall,
                        color = ChalkWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = checkpointNameDraft,
                            onValueChange = { checkpointNameDraft = it.take(40) },
                            placeholder = {
                                Text(
                                    text = "e.g. Rough Cut, Before Color…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateDim
                                )
                            },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CinemaAmber,
                                unfocusedBorderColor = BorderHairline,
                                focusedTextColor = ChalkWhite,
                                unfocusedTextColor = ChalkWhite,
                                cursorColor = CinemaAmber
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("checkpoint_name_input")
                        )
                        Button(
                            onClick = {
                                onSaveCheckpoint(checkpointNameDraft, "")
                                checkpointNameDraft = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaAmber,
                                contentColor = OnAmber
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("save_checkpoint_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.BookmarkAdded,
                                contentDescription = "Save checkpoint",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Quick Preset Name Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QUICK_CHECKPOINT_NAMES.forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ActiveRail)
                                    .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                                    .clickable { checkpointNameDraft = preset }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (history.checkpoints.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ActiveRail.copy(alpha = 0.5f))
                            .padding(vertical = 24.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No checkpoints saved yet. Pin milestones above to restore anytime—even after clearing history or restarting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(history.checkpoints, key = { it.id }) { cp ->
                            CheckpointRowCard(
                                checkpoint = cp,
                                onRestore = { onRestoreCheckpoint(cp.id) },
                                onDelete = { onDeleteCheckpoint(cp.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) AmberContainer else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) CinemaAmber else Color.Transparent,
                shape = RoundedCornerShape(9.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) CinemaAmber else SilverMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) CinemaAmber else SilverMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CheckpointRowCard(
    checkpoint: CheckpointUi,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val timeLabel = remember(checkpoint.createdAtMs) {
        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(checkpoint.createdAtMs))
    }
    val durSec = checkpoint.durationMs / 1000L
    val durLabel = String.format(Locale.US, "%02d:%02d", durSec / 60L, durSec % 60L)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ActiveRail)
            .border(1.dp, BorderHairline, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
            .testTag("checkpoint_card_${checkpoint.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(AmberContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Flag,
                contentDescription = null,
                tint = CinemaAmber,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = checkpoint.name,
                style = MaterialTheme.typography.titleSmall,
                color = ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${checkpoint.clipCount} clip${if (checkpoint.clipCount == 1) "" else "s"} • $durLabel • $timeLabel",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }
        FilledTonalButton(
            onClick = onRestore,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = AmberContainer,
                contentColor = CinemaAmber
            ),
            modifier = Modifier
                .heightIn(min = 38.dp)
                .testTag("restore_checkpoint_${checkpoint.id}")
        ) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Restore", style = MaterialTheme.typography.labelSmall)
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier
                .size(44.dp)
                .testTag("delete_checkpoint_${checkpoint.id}")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = "Delete checkpoint ${checkpoint.name}",
                tint = ErrorCrimson.copy(alpha = 0.85f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HistoryRowCard(
    icon: ImageVector,
    accent: Color,
    label: String,
    stepText: String,
    groupedCount: Int,
    isApplied: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isApplied) 1f else 0.5f)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isCurrent) AmberContainer else ActiveRail)
            .border(
                width = if (isCurrent) 1.5.dp else 1.dp,
                color = if (isCurrent) CinemaAmber else BorderHairline,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isCurrent) CinemaAmber else accent,
                modifier = Modifier.size(15.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) CinemaAmber else ChalkWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (groupedCount > 1) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = "Grouped command",
                        tint = TrackFxViolet,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Grouped • $groupedCount actions",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrackFxViolet
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isCurrent) "Active" else if (isApplied) stepText else "Redo $stepText",
            style = MaterialTheme.typography.labelSmall,
            color = if (isCurrent) CinemaAmber else SilverMuted
        )
        if (isCurrent) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "Current state",
                tint = CinemaAmber,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun CommandCategory.icon(): ImageVector = when (this) {
    CommandCategory.CUT -> Icons.Default.ContentCut
    CommandCategory.MOVE -> Icons.Default.OpenWith
    CommandCategory.TRIM -> Icons.Default.Straighten
    CommandCategory.MEDIA -> Icons.Default.VideoLibrary
    CommandCategory.FILTER -> Icons.Default.AutoAwesome
    CommandCategory.COLOR -> Icons.Default.Tune
    CommandCategory.AUDIO -> Icons.Default.GraphicEq
    CommandCategory.TRANSITION -> Icons.Default.MovieFilter
    CommandCategory.STYLE -> Icons.Default.TextFields
    CommandCategory.CANVAS -> Icons.Default.AspectRatio
    CommandCategory.MOTION -> Icons.Default.Animation
    CommandCategory.SPEED -> Icons.Default.Speed
    CommandCategory.CUTOUT -> Icons.Default.AutoFixHigh
    CommandCategory.MASK -> Icons.Default.CropFree
    CommandCategory.CAPTIONS -> Icons.Default.Subtitles
    CommandCategory.FX -> Icons.Default.BlurOn
}

private fun CommandCategory.accentColor(): Color = when (this) {
    CommandCategory.CUT -> CinemaAmber
    CommandCategory.MOVE -> TrackOverlayEmerald
    CommandCategory.TRIM -> TrackVideoBlue
    CommandCategory.MEDIA -> TrackVideoBlue
    CommandCategory.FILTER -> CinemaAmber
    CommandCategory.COLOR -> CinemaAmber
    CommandCategory.AUDIO -> TrackAudioRose
    CommandCategory.TRANSITION -> CinemaAmber
    CommandCategory.STYLE -> CinemaAmber
    CommandCategory.CANVAS -> SilverMuted
    CommandCategory.MOTION -> TrackOverlayEmerald
    CommandCategory.SPEED -> TrackAudioRose
    CommandCategory.CUTOUT -> TrackOverlayEmerald
    CommandCategory.MASK -> TrackVideoBlue
    CommandCategory.CAPTIONS -> CinemaAmber
    CommandCategory.FX -> TrackFxViolet
}

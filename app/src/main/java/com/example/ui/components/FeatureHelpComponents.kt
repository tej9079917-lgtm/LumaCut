package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.FeatureHelpTopic
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.OnAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.StudioTeal

/**
 * Universal `?` question-mark help button placed beside every LumaCut feature.
 * Tapping opens a structured guide explaining what the feature is for, how to use it, and a pro tip.
 */
@Composable
fun FeatureHelpButton(
    topic: FeatureHelpTopic,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    tint: Color = StudioTeal
) {
    var showGuide by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .size(if (compact) 30.dp else 36.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.45f), CircleShape)
            .clickable { showGuide = true }
            .testTag("help_button_${topic.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
            contentDescription = "Help for ${topic.title}",
            tint = tint,
            modifier = Modifier.size(if (compact) 16.dp else 20.dp)
        )
    }

    if (showGuide) {
        FeatureHelpDialog(
            topic = topic,
            onDismiss = { showGuide = false }
        )
    }
}

@Composable
fun FeatureHelpDialog(
    topic: FeatureHelpTopic,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .testTag("feature_help_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = StudioSlate,
            tonalElevation = 8.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(StudioTeal.copy(alpha = 0.18f))
                                .border(1.dp, StudioTeal.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = StudioTeal,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = topic.category.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CinemaAmber,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = topic.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = StudioInk,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("feature_help_close")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close help",
                            tint = StudioMuted
                        )
                    }
                }

                HorizontalDivider(color = StudioBorder)

                // Section 1: What is this used for?
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(StudioCard)
                        .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "What is this used for?",
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioTeal,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = topic.purpose,
                        style = MaterialTheme.typography.bodySmall,
                        color = StudioInk,
                        lineHeight = 18.sp
                    )
                }

                // Section 2: How to use it
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "How to use it",
                        style = MaterialTheme.typography.labelMedium,
                        color = CinemaAmber,
                        fontWeight = FontWeight.Bold
                    )
                    topic.howToSteps.forEachIndexed { index, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(CinemaAmber.copy(alpha = 0.18f))
                                    .border(1.dp, CinemaAmber.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioInk,
                                lineHeight = 18.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Section 3: Pro Tip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(CinemaAmber.copy(alpha = 0.12f))
                        .border(1.dp, CinemaAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = CinemaAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "PRO TIP",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = topic.proTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = StudioInk,
                            lineHeight = 17.sp
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("feature_help_got_it"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaAmber,
                        contentColor = OnAmber
                    )
                ) {
                    Text(
                        text = "Got It",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * Full searchable Studio Guide modal accessible from the Editor top bar `?` icon,
 * allowing creators to inspect instructions for every tool in LumaCut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioHelpDirectoryModal(
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedTopic by remember { mutableStateOf<FeatureHelpTopic?>(null) }

    val filtered = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) FeatureHelpTopic.entries
        else FeatureHelpTopic.entries.filter { topic ->
            topic.title.lowercase().contains(q) ||
                topic.category.lowercase().contains(q) ||
                topic.purpose.lowercase().contains(q)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSlate,
        contentColor = StudioInk
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 18.dp)
                .testTag("studio_help_directory_modal"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "LumaCut Feature Guide",
                        style = MaterialTheme.typography.titleMedium,
                        color = StudioInk,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any feature — or any ? icon in the editor — to learn how it works",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioMuted
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close guide", tint = StudioMuted)
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search tools (trim, radial, transitions, audio...)", color = StudioMuted) },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = StudioMuted)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioObsidian,
                    unfocusedContainerColor = StudioObsidian,
                    focusedTextColor = StudioInk,
                    unfocusedTextColor = StudioInk
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_help_search")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.name }) { topic ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioCard)
                            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
                            .clickable { selectedTopic = topic }
                            .padding(12.dp)
                            .testTag("help_directory_item_${topic.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(StudioTeal.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                contentDescription = null,
                                tint = StudioTeal,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = topic.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StudioInk,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "• ${topic.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaAmber
                                )
                            }
                            Text(
                                text = topic.purpose,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioMuted,
                                maxLines = 2
                            )
                        }
                    }
                }
            }
        }
    }

    selectedTopic?.let { topic ->
        FeatureHelpDialog(
            topic = topic,
            onDismiss = { selectedTopic = null }
        )
    }
}

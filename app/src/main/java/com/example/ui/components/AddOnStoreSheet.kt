package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.example.data.AddOnCategory
import com.example.data.AddOnInstallStatus
import com.example.data.AddOnPackUiState
import com.example.model.FeatureHelpTopic
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.OnAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.StudioTeal

/**
 * Downloadable Add-On Store modal for installing additional Text Styles, Transitions,
 * Filters/LUTs, and Audio Extensions locally with live progress feedback.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddOnStoreSheet(
    packs: List<AddOnPackUiState>,
    initialCategory: AddOnCategory = AddOnCategory.ALL,
    statusMessage: String?,
    onDownloadPack: (String) -> Unit,
    onInstallAllInCategory: (AddOnCategory) -> Unit,
    onUninstallPack: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }

    val filteredPacks = remember(packs, selectedCategory) {
        if (selectedCategory == AddOnCategory.ALL) packs
        else packs.filter { it.spec.category == selectedCategory }
    }
    val installedCount = packs.count { it.status == AddOnInstallStatus.INSTALLED }
    val pendingInCategory = filteredPacks.count { it.status == AddOnInstallStatus.AVAILABLE }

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
                .testTag("addon_store_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CinemaAmber.copy(alpha = 0.18f))
                            .border(1.dp, CinemaAmber.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Extension,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Add-On Packs Store",
                            style = MaterialTheme.typography.titleMedium,
                            color = StudioInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$installedCount/${packs.size} packs installed • 100% Free & Offline-Ready",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioMuted
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FeatureHelpButton(topic = FeatureHelpTopic.ADDON_STORE)
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("addon_store_close")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Add-On Store", tint = StudioMuted)
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioTeal.copy(alpha = 0.14f))
                        .border(1.dp, StudioTeal.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DownloadDone,
                        contentDescription = null,
                        tint = StudioTeal,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioInk
                    )
                }
            }

            // Category Filter Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AddOnCategory.entries.forEach { cat ->
                    val active = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CinemaAmber.copy(alpha = 0.2f) else StudioCard)
                            .border(
                                1.dp,
                                if (active) CinemaAmber else StudioBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("addon_cat_${cat.name.lowercase()}")
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) CinemaAmber else StudioInk,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (pendingInCategory > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$pendingInCategory pack${if (pendingInCategory == 1) "" else "s"} ready to download",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioMuted
                    )
                    OutlinedButton(
                        onClick = { onInstallAllInCategory(selectedCategory) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("addon_install_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = CinemaAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Download All (${selectedCategory.label})",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaAmber,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Pack List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredPacks, key = { it.spec.id }) { item ->
                    val accent = Color(item.spec.accentHex)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(StudioCard)
                            .border(
                                1.dp,
                                if (item.status == AddOnInstallStatus.INSTALLED) accent.copy(alpha = 0.55f) else StudioBorder,
                                RoundedCornerShape(16.dp)
                            )
                            .padding(13.dp)
                            .testTag("addon_pack_card_${item.spec.id}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = item.spec.category.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp
                                    )
                                    Text(
                                        text = "• ${item.spec.itemCount} items • ${item.spec.sizeLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioMuted
                                    )
                                }
                                Text(
                                    text = item.spec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StudioInk,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = item.spec.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StudioMuted,
                                    lineHeight = 16.sp
                                )
                            }

                            Spacer(Modifier.width(8.dp))

                            when (item.status) {
                                AddOnInstallStatus.AVAILABLE -> {
                                    Button(
                                        onClick = { onDownloadPack(item.spec.id) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CinemaAmber,
                                            contentColor = OnAmber
                                        ),
                                        modifier = Modifier
                                            .height(38.dp)
                                            .testTag("addon_download_${item.spec.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Download,
                                            contentDescription = "Download ${item.spec.title}",
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "Get",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                AddOnInstallStatus.DOWNLOADING -> {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(CinemaAmber.copy(alpha = 0.16f))
                                            .padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Text(
                                            text = "${item.progressPercent}%",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = CinemaAmber,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                AddOnInstallStatus.INSTALLED -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(StudioTeal.copy(alpha = 0.18f))
                                                .padding(horizontal = 8.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Installed",
                                                tint = StudioTeal,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = "Installed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StudioTeal,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        IconButton(
                                            onClick = { onUninstallPack(item.spec.id) },
                                            modifier = Modifier
                                                .size(32.dp)
                                                .testTag("addon_remove_${item.spec.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${item.spec.title}",
                                                tint = StudioRose,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (item.status == AddOnInstallStatus.DOWNLOADING) {
                            LinearProgressIndicator(
                                progress = { item.progressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = CinemaAmber,
                                trackColor = StudioObsidian
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.spec.previewTags.forEach { tag ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(StudioObsidian)
                                        .border(1.dp, StudioBorder, RoundedCornerShape(7.dp))
                                        .padding(horizontal = 7.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StudioInk,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

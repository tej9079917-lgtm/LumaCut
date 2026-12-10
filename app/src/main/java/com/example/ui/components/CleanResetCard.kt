package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AppStorageBreakdown
import com.example.data.CleanResetManager
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.TrackOverlayEmerald
import kotlinx.coroutines.launch

/**
 * Storage & Clean Reset card matching the Windows desktop Clean Uninstall / Clean Reset
 * capability — calculates local storage usage and performs a 2-step confirmed wipe of
 * saved AI API keys, model IDs, downloaded offline packs, proxies, thumbnails, and caches.
 */
@Composable
fun CleanResetCard(
    onResetComplete: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var breakdown by remember { mutableStateOf(AppStorageBreakdown()) }
    var isCalculating by remember { mutableStateOf(true) }
    var isResetting by remember { mutableStateOf(false) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    fun refreshUsage() {
        scope.launch {
            isCalculating = true
            breakdown = CleanResetManager.calculateStorageBreakdown(context)
            isCalculating = false
        }
    }

    LaunchedEffect(Unit) {
        refreshUsage()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(InspectorCharcoal)
            .border(1.dp, ErrorCrimson.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("settings_clean_reset_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CleaningServices,
                contentDescription = null,
                tint = ErrorCrimson,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Storage & Clean Reset",
                    style = MaterialTheme.typography.titleSmall,
                    color = ChalkWhite
                )
                Text(
                    text = "Inspect cached proxies, offline models, and saved keys — or run a full Clean Reset before uninstalling.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }
            IconButton(
                onClick = { refreshUsage() },
                enabled = !isCalculating && !isResetting,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("clean_reset_refresh_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Refresh storage usage",
                    tint = CinemaAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StorageUsageRow("Cache & Temp Files", CleanResetManager.formatBytes(breakdown.cacheBytes))
            StorageUsageRow("Proxies & Media Files", CleanResetManager.formatBytes(breakdown.mediaAndProxyBytes))
            StorageUsageRow("Offline Models & Packs", CleanResetManager.formatBytes(breakdown.offlineModelsBytes))
            StorageUsageRow("Saved Keys & Settings", CleanResetManager.formatBytes(breakdown.preferencesBytes))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Total App Data",
                    style = MaterialTheme.typography.labelMedium,
                    color = CinemaAmber
                )
                Text(
                    text = if (isCalculating) "Calculating…" else CleanResetManager.formatBytes(breakdown.totalBytes),
                    style = MaterialTheme.typography.labelMedium,
                    color = CinemaAmber
                )
            }
        }

        OutlinedButton(
            enabled = !isResetting,
            onClick = { showConfirmDialog = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("settings_clean_reset_button")
        ) {
            if (isResetting) {
                CircularProgressIndicator(
                    color = ErrorCrimson,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Wiping App Data…", style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(
                    imageVector = Icons.Default.DeleteForever,
                    contentDescription = null,
                    tint = ErrorCrimson,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clean Reset All Models, Keys & Caches", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage!!,
                style = MaterialTheme.typography.labelSmall,
                color = TrackOverlayEmerald,
                modifier = Modifier.testTag("clean_reset_status_text")
            )
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            containerColor = InspectorCharcoal,
            titleContentColor = ChalkWhite,
            textContentColor = SilverMuted,
            title = { Text("Clean Reset LumaCut Data?") },
            text = {
                Text(
                    "This permanently deletes all saved AI API keys (Gemini, OpenAI, Claude, DeepSeek, Groq, Voice Clone), custom model selections, downloaded offline packs, video proxies, thumbnails, and cached files. This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        scope.launch {
                            isResetting = true
                            val summary = CleanResetManager.performCleanReset(context)
                            breakdown = CleanResetManager.calculateStorageBreakdown(context)
                            val msg = "Clean Reset complete — freed ${CleanResetManager.formatBytes(summary.freedBytes)} and cleared all saved keys & models."
                            statusMessage = msg
                            onResetComplete(msg)
                            isResetting = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorCrimson, contentColor = ChalkWhite),
                    modifier = Modifier.testTag("clean_reset_confirm_button")
                ) {
                    Text("Wipe Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmDialog = false },
                    modifier = Modifier.testTag("clean_reset_cancel_button")
                ) {
                    Text("Cancel", color = SilverMuted)
                }
            }
        )
    }
}

@Composable
private fun StorageUsageRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SilverMuted)
        Text(text = value, style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
    }
}

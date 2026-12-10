package com.example.ui.components

import android.content.Intent
import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.AiFeatureSlot
import com.example.ai.AiModelCatalog
import com.example.ai.MultiProviderTranscriptionEngine
import com.example.security.AiCaptionProvider
import com.example.security.SecureCredentialStore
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
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackOverlayEmerald
import com.example.ui.theme.TrackVideoBlue
import kotlinx.coroutines.launch

/**
 * Reusable Windows-parity AI Providers, Live Fetch Models, Custom Model ID,
 * and Per-Feature Routing panel shared by both Settings and the Editor AI Setup sheet.
 */
@Composable
fun AiProviderHubPanel(
    credentialStore: SecureCredentialStore,
    modifier: Modifier = Modifier,
    containerBackground: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val aiState by credentialStore.aiState.collectAsStateWithLifecycle()

    var selectedProvider by remember { mutableStateOf(aiState.activeProvider) }
    var apiKeyDraft by remember(selectedProvider) { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var verifying by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val currentPrimaryModel = aiState.modelIdFor(selectedProvider, isAudioSlot = false)
    val currentAudioModel = aiState.modelIdFor(selectedProvider, isAudioSlot = true)
    var customModelDraft by remember(selectedProvider, currentPrimaryModel) {
        mutableStateOf(currentPrimaryModel)
    }
    var customAudioModelDraft by remember(selectedProvider, currentAudioModel) {
        mutableStateOf(currentAudioModel)
    }

    val fetchedChatModels = remember { mutableStateMapOf<AiCaptionProvider, List<String>>() }
    val fetchedAudioModels = remember { mutableStateMapOf<AiCaptionProvider, List<String>>() }

    val rootModifier = if (containerBackground) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(InspectorCharcoal)
            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("ai_provider_hub_panel")
    } else {
        modifier
            .fillMaxWidth()
            .testTag("ai_provider_hub_panel")
    }

    Column(
        modifier = rootModifier,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = TrackOverlayEmerald,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Providers, Models & Routing",
                    style = MaterialTheme.typography.titleSmall,
                    color = ChalkWhite
                )
                Text(
                    text = "Connect Gemini, OpenAI, Claude, DeepSeek, or Groq — choose 2026 models, fetch live catalogs, or route each AI tool separately.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }
        }

        // Startup Deprecated Model Auto-Upgrade Notice
        if (!aiState.migrationNotice.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AmberContainer.copy(alpha = 0.7f))
                    .border(1.dp, CinemaAmber, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("ai_model_migration_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = aiState.migrationNotice!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { credentialStore.dismissMigrationNotice() },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Dismiss migration notice",
                        tint = CinemaAmber,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // 1. Per-Feature AI Routing Strip (Captions / Assistant / Translation)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(ObsidianBg)
                .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                .padding(10.dp)
                .testTag("ai_feature_routing_section"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Per-Feature Provider Routing",
                    style = MaterialTheme.typography.labelMedium,
                    color = CinemaAmber
                )
            }

            AiFeatureSlot.entries.forEach { slot ->
                val allowed = if (slot == AiFeatureSlot.CAPTIONS) {
                    AiCaptionProvider.audioCapableProviders
                } else {
                    AiCaptionProvider.creativeTextProviders
                }
                val explicitOverride = aiState.overrideFor(slot)
                val effective = aiState.effectiveProviderFor(slot)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slot.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = ChalkWhite
                        )
                        Text(
                            text = aiState.activeBadgeFor(slot),
                            style = MaterialTheme.typography.labelSmall,
                            color = TrackOverlayEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val isAuto = explicitOverride == null
                        RoutingChip(
                            label = "Default",
                            selected = isAuto,
                            connected = true,
                            onClick = { credentialStore.setFeatureProvider(slot, null) },
                            testTag = "route_${slot.name.lowercase()}_default"
                        )
                        allowed.forEach { prov ->
                            val isPicked = explicitOverride == prov
                            val hasKey = aiState.hasKeyFor(prov)
                            RoutingChip(
                                label = prov.shortBadge,
                                selected = isPicked,
                                connected = hasKey,
                                isEffectiveFallback = isAuto && effective == prov,
                                onClick = {
                                    credentialStore.setFeatureProvider(slot, prov)
                                    if (!hasKey && prov.requiresUserKey) {
                                        selectedProvider = prov
                                        statusMsg = "Add your ${prov.shortBadge} API key below to activate it for ${slot.displayName}."
                                    }
                                },
                                testTag = "route_${slot.name.lowercase()}_${prov.name.lowercase()}"
                            )
                        }
                    }
                }
            }
        }

        // 2. Provider Selector Strip (All 6 Providers)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            AiCaptionProvider.entries.forEach { provider ->
                val picked = selectedProvider == provider
                val hasKey = aiState.hasKeyFor(provider)
                val isGlobalDefault = aiState.activeProvider == provider
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (picked) AmberContainer else ActiveRail)
                        .border(
                            width = if (picked) 1.5.dp else 1.dp,
                            color = when {
                                picked -> CinemaAmber
                                isGlobalDefault -> TrackOverlayEmerald
                                else -> BorderHairline
                            },
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable {
                            selectedProvider = provider
                            statusMsg = null
                            errorMsg = null
                            if (!provider.requiresUserKey || hasKey) {
                                credentialStore.setActiveAiProvider(provider)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("ai_provider_chip_${provider.name.lowercase()}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (hasKey) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = if (provider.requiresUserKey) TrackOverlayEmerald else TrackVideoBlue,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = provider.shortBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (picked) CinemaAmber else ChalkWhite
                        )
                    }
                }
            }
        }

        Text(
            text = selectedProvider.description,
            style = MaterialTheme.typography.labelSmall,
            color = SilverMuted
        )

        // 3. Credentials Card for Selected Provider
        if (selectedProvider == AiCaptionProvider.FIREBASE_BUILTIN) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(ObsidianBg)
                    .border(1.dp, TrackVideoBlue.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = TrackOverlayEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Built-in Resilient Failover Active",
                        style = MaterialTheme.typography.labelMedium,
                        color = ChalkWhite
                    )
                    Text(
                        text = "Primary: ${AiModelCatalog.FIREBASE_PRIMARY_MODEL} → Automatic fallback: ${AiModelCatalog.FIREBASE_FALLBACK_MODEL}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }
        } else {
            val savedKey = remember(selectedProvider, aiState) {
                credentialStore.getAiApiKey(selectedProvider).orEmpty()
            }
            val hasSavedKey = savedKey.isNotEmpty()

            if (hasSavedKey) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianBg)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Saved key: ${SecureCredentialStore.maskSecret(savedKey)}" +
                            if (aiState.activeProvider == selectedProvider) " • Default" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = TrackOverlayEmerald
                    )
                    IconButton(
                        onClick = {
                            credentialStore.clearAiApiKey(selectedProvider)
                            statusMsg = "Removed ${selectedProvider.shortBadge} key"
                            errorMsg = null
                        },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("ai_clear_key_${selectedProvider.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove saved API key",
                            tint = ErrorCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = {
                    apiKeyDraft = it
                    errorMsg = null
                },
                label = { Text("${selectedProvider.shortBadge} API Key") },
                placeholder = { Text(selectedProvider.keyHint) },
                singleLine = true,
                visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showSecret = !showSecret }) {
                        Icon(
                            imageVector = if (showSecret) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle key visibility",
                            tint = SilverMuted
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_hub_api_key_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !verifying && apiKeyDraft.isNotBlank(),
                    onClick = {
                        scope.launch {
                            verifying = true
                            errorMsg = null
                            statusMsg = null
                            val check = MultiProviderTranscriptionEngine.verifyCredentials(
                                provider = selectedProvider,
                                rawApiKey = apiKeyDraft
                            )
                            check.onSuccess { msg ->
                                credentialStore.saveAiApiKey(selectedProvider, apiKeyDraft)
                                apiKeyDraft = ""
                                statusMsg = msg
                            }.onFailure { err ->
                                errorMsg = err.localizedMessage ?: "Key verification failed"
                            }
                            verifying = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TrackOverlayEmerald, contentColor = ObsidianBg),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("ai_hub_verify_save_button")
                ) {
                    if (verifying) {
                        CircularProgressIndicator(color = ObsidianBg, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Verifying…", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Verify & Save Key", style = MaterialTheme.typography.labelMedium)
                    }
                }

                if (selectedProvider.signupUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(selectedProvider.signupUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        },
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = CinemaAmber, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Get Key", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                    }
                }
            }

            // 4. Model Picker + Live Fetch Models + Custom Model ID
            val hasSeparateAudioModel = selectedProvider == AiCaptionProvider.OPENAI_WHISPER ||
                selectedProvider == AiCaptionProvider.GROQ_WHISPER

            ModelPickerBlock(
                title = if (hasSeparateAudioModel) "${selectedProvider.shortBadge} Chat & Assistant Model" else "${selectedProvider.shortBadge} Active Model",
                activeModel = currentPrimaryModel,
                presets = AiModelCatalog.presetsFor(selectedProvider, isAudioSlot = false),
                fetchedModels = fetchedChatModels[selectedProvider].orEmpty(),
                customDraft = customModelDraft,
                isFetching = fetchingModels,
                canFetch = hasSavedKey || apiKeyDraft.isNotBlank(),
                onSelectModel = { model ->
                    credentialStore.setModelId(selectedProvider, model, isAudioSlot = false)
                    customModelDraft = model
                    statusMsg = "${selectedProvider.shortBadge} model set to $model"
                },
                onCustomDraftChange = { customModelDraft = it },
                onApplyCustom = {
                    val clean = AiModelCatalog.sanitizeModelId(customModelDraft)
                    if (clean.isNotBlank()) {
                        credentialStore.setModelId(selectedProvider, clean, isAudioSlot = false)
                        customModelDraft = clean
                        statusMsg = "${selectedProvider.shortBadge} custom model saved: $clean"
                    }
                },
                onFetchLiveModels = {
                    val keyToUse = apiKeyDraft.trim().ifBlank { savedKey }
                    scope.launch {
                        fetchingModels = true
                        errorMsg = null
                        val res = MultiProviderTranscriptionEngine.fetchModels(
                            provider = selectedProvider,
                            rawApiKey = keyToUse,
                            isAudioSlot = false
                        )
                        res.onSuccess { list ->
                            fetchedChatModels[selectedProvider] = list
                            statusMsg = "Fetched ${list.size} live ${selectedProvider.shortBadge} models"
                        }.onFailure { err ->
                            errorMsg = err.localizedMessage ?: "Could not fetch models"
                        }
                        if (hasSeparateAudioModel) {
                            MultiProviderTranscriptionEngine.fetchModels(
                                provider = selectedProvider,
                                rawApiKey = keyToUse,
                                isAudioSlot = true
                            ).onSuccess { audioList ->
                                fetchedAudioModels[selectedProvider] = audioList
                            }
                        }
                        fetchingModels = false
                    }
                },
                tagPrefix = "model_primary_${selectedProvider.name.lowercase()}"
            )

            if (hasSeparateAudioModel) {
                ModelPickerBlock(
                    title = "${selectedProvider.shortBadge} Audio Speech-to-Text Model",
                    activeModel = currentAudioModel,
                    presets = AiModelCatalog.presetsFor(selectedProvider, isAudioSlot = true),
                    fetchedModels = fetchedAudioModels[selectedProvider].orEmpty(),
                    customDraft = customAudioModelDraft,
                    isFetching = fetchingModels,
                    canFetch = hasSavedKey || apiKeyDraft.isNotBlank(),
                    onSelectModel = { model ->
                        credentialStore.setModelId(selectedProvider, model, isAudioSlot = true)
                        customAudioModelDraft = model
                        statusMsg = "${selectedProvider.shortBadge} audio model set to $model"
                    },
                    onCustomDraftChange = { customAudioModelDraft = it },
                    onApplyCustom = {
                        val clean = AiModelCatalog.sanitizeModelId(customAudioModelDraft)
                        if (clean.isNotBlank()) {
                            credentialStore.setModelId(selectedProvider, clean, isAudioSlot = true)
                            customAudioModelDraft = clean
                            statusMsg = "${selectedProvider.shortBadge} audio model saved: $clean"
                        }
                    },
                    onFetchLiveModels = null,
                    tagPrefix = "model_audio_${selectedProvider.name.lowercase()}"
                )
            }
        }

        if (!statusMsg.isNullOrBlank()) {
            Text(
                text = statusMsg!!,
                style = MaterialTheme.typography.labelSmall,
                color = TrackOverlayEmerald,
                modifier = Modifier.testTag("ai_hub_status_text")
            )
        }
        if (!errorMsg.isNullOrBlank()) {
            Text(
                text = errorMsg!!,
                style = MaterialTheme.typography.labelSmall,
                color = ErrorCrimson,
                modifier = Modifier.testTag("ai_hub_error_text")
            )
        }
    }
}

@Composable
private fun RoutingChip(
    label: String,
    selected: Boolean,
    connected: Boolean,
    isEffectiveFallback: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) AmberContainer else StudioSlate)
            .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = when {
                    selected -> CinemaAmber
                    isEffectiveFallback -> TrackOverlayEmerald.copy(alpha = 0.6f)
                    else -> BorderHairline
                },
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (connected && label != "Default") {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(TrackOverlayEmerald)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) CinemaAmber else ChalkWhite
            )
        }
    }
}

@Composable
private fun ModelPickerBlock(
    title: String,
    activeModel: String,
    presets: List<String>,
    fetchedModels: List<String>,
    customDraft: String,
    isFetching: Boolean,
    canFetch: Boolean,
    onSelectModel: (String) -> Unit,
    onCustomDraftChange: (String) -> Unit,
    onApplyCustom: () -> Unit,
    onFetchLiveModels: (() -> Unit)?,
    tagPrefix: String
) {
    val combinedModels = remember(presets, fetchedModels, activeModel) {
        linkedSetOf<String>().apply {
            add(activeModel)
            addAll(presets)
            addAll(fetchedModels)
        }.toList()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = ChalkWhite,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (onFetchLiveModels != null) {
                OutlinedButton(
                    enabled = canFetch && !isFetching,
                    onClick = onFetchLiveModels,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("${tagPrefix}_fetch_button")
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            color = CinemaAmber,
                            strokeWidth = 1.8.dp,
                            modifier = Modifier.size(13.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = "Fetch live models",
                            tint = CinemaAmber,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Fetch Models", style = MaterialTheme.typography.labelSmall, color = ChalkWhite)
                }
            }
        }

        // Preset + Live Fetched Model Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            combinedModels.forEach { model ->
                val isSelected = model == activeModel
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (isSelected) AmberContainer else ActiveRail)
                        .border(
                            1.dp,
                            if (isSelected) CinemaAmber else BorderHairline,
                            RoundedCornerShape(7.dp)
                        )
                        .clickable { onSelectModel(model) }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                        .testTag("${tagPrefix}_chip_$model")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = CinemaAmber,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = model,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) CinemaAmber else ChalkWhite
                        )
                    }
                }
            }
        }

        // Custom Model ID input + Apply
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = customDraft,
                onValueChange = onCustomDraftChange,
                label = { Text("Custom Model ID") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${tagPrefix}_custom_input")
            )
            Button(
                onClick = onApplyCustom,
                enabled = customDraft.isNotBlank() && AiModelCatalog.sanitizeModelId(customDraft) != activeModel,
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("${tagPrefix}_custom_apply")
            ) {
                Text("Use", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

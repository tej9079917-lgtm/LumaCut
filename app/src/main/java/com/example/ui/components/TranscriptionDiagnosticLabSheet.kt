package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ai.diagnostics.DiagnosticCaseResult
import com.example.ai.diagnostics.DiagnosticFilter
import com.example.ai.diagnostics.DiagnosticProviderKind
import com.example.ai.diagnostics.DiagnosticStatus
import com.example.ai.diagnostics.DiagnosticSuiteReport
import com.example.ai.diagnostics.LiveProbeBatchResult
import com.example.ai.diagnostics.LiveTranscriptionProbeRunner
import com.example.ai.diagnostics.ProbeLanguage
import com.example.ai.diagnostics.ProviderScorecard
import com.example.ai.diagnostics.TranscriptionDiagnosticSuite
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * Compact dark-cinema telemetry card placed in Settings and AI Setup to open the
 * Gemini & Whisper Transcription Diagnostic Lab.
 */
@Composable
fun TranscriptionDiagnosticEntryCard(
    lastReport: DiagnosticSuiteReport?,
    onOpenLab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (lastReport?.overallStatus) {
        DiagnosticStatus.PASS -> TrackOverlayEmerald
        DiagnosticStatus.WARN -> CinemaAmber
        DiagnosticStatus.FAIL -> ErrorCrimson
        null -> CinemaAmber
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    colors = listOf(StudioSlate, InspectorCharcoal)
                )
            )
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("transcription_diagnostic_entry_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = stringResource(R.string.cd_transcription_diagnostic_lab),
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.transcription_diag_lab_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = ChalkWhite
                )
                Text(
                    text = if (lastReport != null) {
                        "${lastReport.passedCount}/${lastReport.cases.size} offline checks passed • Gemini WER ${fmtPct(lastReport.geminiSummary.averageWer)} • Whisper WER ${fmtPct(lastReport.whisperSummary.averageWer)}"
                    } else {
                        stringResource(R.string.transcription_diag_lab_subtitle)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (lastReport != null) accent else SilverMuted
                )
            }
            FilledTonalButton(
                onClick = onOpenLab,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = AmberContainer,
                    contentColor = CinemaAmber
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_open_transcription_diagnostic_lab")
            ) {
                Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.transcription_diag_open_lab),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

/**
 * Full-featured in-app Gemini & Whisper Transcription Diagnostic Lab.
 * Runs deterministic offline accuracy/sync benchmarks (English + Indic scripts)
 * and optional live API probes using real on-device TTS speech synthesis.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TranscriptionDiagnosticLabSheet(
    initialReport: DiagnosticSuiteReport?,
    onReportUpdated: (DiagnosticSuiteReport) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val credentialStore = remember(context) { SecureCredentialStore.getInstance(context) }
    val aiState by credentialStore.aiState.collectAsStateWithLifecycle()

    var suiteReport by remember { mutableStateOf(initialReport) }
    var isRunningOffline by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(DiagnosticFilter.ALL) }
    var expandedIds by remember { mutableStateOf(setOf<String>()) }
    var copyFeedback by remember { mutableStateOf<String?>(null) }

    // Live Probe state
    var selectedLiveProviders by remember {
        mutableStateOf(setOf(AiCaptionProvider.FIREBASE_BUILTIN))
    }
    var selectedProbeLang by remember { mutableStateOf(ProbeLanguage.ENGLISH) }
    var isRunningLive by remember { mutableStateOf(false) }
    var liveProgressStep by remember { mutableStateOf("") }
    var liveBatchResult by remember { mutableStateOf<LiveProbeBatchResult?>(null) }

    val filteredCases = remember(suiteReport, selectedFilter) {
        val all = suiteReport?.cases.orEmpty()
        when (selectedFilter) {
            DiagnosticFilter.ALL -> all
            DiagnosticFilter.GEMINI -> all.filter {
                it.providerKind == DiagnosticProviderKind.GEMINI_STRUCTURED ||
                    it.providerKind == DiagnosticProviderKind.GEMINI_FENCED
            }
            DiagnosticFilter.WHISPER -> all.filter {
                it.providerKind == DiagnosticProviderKind.WHISPER_VERBOSE ||
                    it.providerKind == DiagnosticProviderKind.WHISPER_FLAT
            }
            DiagnosticFilter.INDIC -> all.filter { it.isIndicCase }
            DiagnosticFilter.SYNC -> all.filter { it.isSyncFocusCase }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianBg,
        contentColor = ChalkWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .testTag("transcription_diagnostic_lab_sheet")
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Science,
                    contentDescription = null,
                    tint = CinemaAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.transcription_diag_lab_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "WER • CER • Indic Script • Timeline Sync",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
                if (suiteReport != null || liveBatchResult != null) {
                    IconButton(
                        onClick = {
                            val text = buildCombinedClipboardReport(suiteReport, liveBatchResult)
                            copyTextToClipboard(context, text)
                            copyFeedback = "Diagnostic report copied to clipboard"
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_copy_diagnostic_report")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_diagnostic_report),
                            tint = CinemaAmber
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("btn_close_diagnostic_lab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_diagnostic_lab),
                        tint = ChalkWhite
                    )
                }
            }

            if (copyFeedback != null) {
                Text(
                    text = copyFeedback!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = TrackOverlayEmerald,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
            ) {
                // 1. Offline Benchmark Launcher & Scorecards
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSlate)
                            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Benchmark Suite",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ChalkWhite
                                )
                                Text(
                                    text = "10 deterministic checks across English, Telugu, Hindi, Tamil & Kannada",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SilverMuted
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    scope.launch {
                                        isRunningOffline = true
                                        copyFeedback = null
                                        val report = withContext(Dispatchers.Default) {
                                            TranscriptionDiagnosticSuite.runOfflineBenchmarks()
                                        }
                                        suiteReport = report
                                        onReportUpdated(report)
                                        isRunningOffline = false
                                    }
                                },
                                enabled = !isRunningOffline,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = CinemaAmber,
                                    contentColor = OnAmber
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_run_offline_suite")
                            ) {
                                if (isRunningOffline) {
                                    CircularProgressIndicator(
                                        color = OnAmber,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Run Suite", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        val activeReport = suiteReport
                        if (activeReport != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ProviderScorecardTile(
                                    card = activeReport.geminiSummary,
                                    modifier = Modifier.weight(1f)
                                )
                                ProviderScorecardTile(
                                    card = activeReport.whisperSummary,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Filter Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DiagnosticFilter.entries.forEach { filter ->
                                    val selected = selectedFilter == filter
                                    Box(
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(if (selected) AmberContainer else ActiveRail)
                                            .border(
                                                1.dp,
                                                if (selected) CinemaAmber else BorderHairline,
                                                RoundedCornerShape(9.dp)
                                            )
                                            .clickable { selectedFilter = filter }
                                            .padding(horizontal = 12.dp, vertical = 7.dp)
                                            .testTag("diag_filter_${filter.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) CinemaAmber else ChalkWhite
                                        )
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(ObsidianBg.copy(alpha = 0.7f))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Tap Run Suite to verify Gemini JSON, Whisper verbose_json/flat parsers, Indic Unicode matras, overlap removal, and SRT sync fidelity with zero network usage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SilverMuted
                                )
                            }
                        }
                    }
                }

                // 2. Offline Case Cards
                items(filteredCases, key = { it.id }) { item ->
                    val isExpanded = item.id in expandedIds
                    DiagnosticCaseRowCard(
                        item = item,
                        expanded = isExpanded,
                        onToggleExpand = {
                            expandedIds = if (isExpanded) expandedIds - item.id else expandedIds + item.id
                        }
                    )
                }

                // 3. Optional Live API Probe Section
                item {
                    HorizontalDivider(color = BorderHairline, modifier = Modifier.padding(vertical = 4.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(InspectorCharcoal)
                            .border(1.dp, CinemaAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(14.dp)
                            .testTag("live_probe_section"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column {
                            Text(
                                text = "Live Provider Probe (Optional)",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChalkWhite
                            )
                            Text(
                                text = "Synthesizes a real spoken reference WAV via Android TTS and grades live Gemini / Whisper accuracy & latency.",
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted
                            )
                        }

                        // Provider selector pills
                        Text(
                            text = "Target Providers",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaAmber
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiveTranscriptionProbeRunner.supportedLiveProviders.forEach { provider ->
                                val selected = provider in selectedLiveProviders
                                val connected = aiState.hasKeyFor(provider)
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AmberContainer else ObsidianBg)
                                        .border(
                                            1.dp,
                                            if (selected) CinemaAmber else BorderHairline,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable {
                                            selectedLiveProviders = if (selected && selectedLiveProviders.size > 1) {
                                                selectedLiveProviders - provider
                                            } else {
                                                selectedLiveProviders + provider
                                            }
                                        }
                                        .padding(horizontal = 11.dp, vertical = 8.dp)
                                        .testTag("live_provider_chip_${provider.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (connected) TrackOverlayEmerald else SilverMuted)
                                        )
                                        Text(
                                            text = provider.shortBadge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) CinemaAmber else ChalkWhite
                                        )
                                    }
                                }
                            }
                        }

                        // Probe language selector
                        Text(
                            text = "Reference Speech Language",
                            style = MaterialTheme.typography.labelSmall,
                            color = CinemaAmber
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProbeLanguage.entries.forEach { lang ->
                                val selected = selectedProbeLang == lang
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AmberContainer else ObsidianBg)
                                        .border(
                                            1.dp,
                                            if (selected) CinemaAmber else BorderHairline,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedProbeLang = lang }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                        .testTag("live_lang_chip_${lang.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = lang.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) CinemaAmber else ChalkWhite
                                    )
                                }
                            }
                        }

                        // Reference script preview box
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg)
                                .border(1.dp, BorderHairline, RoundedCornerShape(8.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "Reference: \"${selectedProbeLang.referenceTranscript}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = ChalkWhite
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    isRunningLive = true
                                    copyFeedback = null
                                    liveProgressStep = "Preparing live probe…"
                                    val batch = LiveTranscriptionProbeRunner.runLiveProbe(
                                        context = context,
                                        providers = selectedLiveProviders.toList(),
                                        language = selectedProbeLang,
                                        onProgress = { msg -> liveProgressStep = msg }
                                    )
                                    liveBatchResult = batch
                                    isRunningLive = false
                                    liveProgressStep = ""
                                }
                            },
                            enabled = !isRunningLive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_run_live_probe")
                        ) {
                            if (isRunningLive) {
                                CircularProgressIndicator(
                                    color = CinemaAmber,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = liveProgressStep.ifBlank { "Running live probe…" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CinemaAmber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CinemaAmber)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Run Live ${selectedProbeLang.languageHint} API Probe",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ChalkWhite
                                )
                            }
                        }

                        liveBatchResult?.synthesisError?.let { err ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(ErrorCrimson.copy(alpha = 0.14f))
                                    .border(1.dp, ErrorCrimson.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .padding(10.dp)
                                    .testTag("live_probe_error_banner")
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ChalkWhite
                                )
                            }
                        }
                    }
                }

                // 4. Live Probe Result Cards
                val liveResults = liveBatchResult?.results.orEmpty()
                if (liveResults.isNotEmpty()) {
                    items(liveResults, key = { it.id }) { item ->
                        val isExpanded = item.id in expandedIds
                        DiagnosticCaseRowCard(
                            item = item,
                            expanded = isExpanded,
                            onToggleExpand = {
                                expandedIds = if (isExpanded) expandedIds - item.id else expandedIds + item.id
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderScorecardTile(
    card: ProviderScorecard,
    modifier: Modifier = Modifier
) {
    val accent = when {
        card.failedCases > 0 -> ErrorCrimson
        card.warnCases > 0 -> CinemaAmber
        else -> TrackOverlayEmerald
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ObsidianBg)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = card.providerLabel,
                style = MaterialTheme.typography.labelLarge,
                color = ChalkWhite,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${card.passedCases}/${card.totalCases}",
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                color = accent
            )
        }
        Text(
            text = "WER ${fmtPct(card.averageWer)}  •  CER ${fmtPct(card.averageCer)}",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = SilverMuted
        )
        Text(
            text = "Max Drift ±${card.maxDriftMs}ms",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = accent
        )
    }
}

@Composable
private fun DiagnosticCaseRowCard(
    item: DiagnosticCaseResult,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val tint = statusColor(item.status)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSlate)
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onToggleExpand)
            .padding(12.dp)
            .testTag("diag_case_${item.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = when (item.status) {
                    DiagnosticStatus.PASS -> Icons.Default.CheckCircle
                    DiagnosticStatus.WARN -> Icons.Default.WarningAmber
                    DiagnosticStatus.FAIL -> Icons.Default.ErrorOutline
                },
                contentDescription = item.status.name,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.providerKind.label} • ${item.languageLabel} • ${item.latencyMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse details" else "Expand details",
                tint = SilverMuted,
                modifier = Modifier.size(20.dp)
            )
        }

        // Compact numeric telemetry strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MetricPill("WER ${fmtPct(item.accuracy.wordErrorRate)}", tint, Modifier.weight(1f))
            MetricPill("CER ${fmtPct(item.accuracy.characterErrorRate)}", tint, Modifier.weight(1f))
            MetricPill("Drift ±${item.sync.maxDriftMs}ms", if (item.sync.passed) TrackOverlayEmerald else ErrorCrimson, Modifier.weight(1f))
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianBg)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Reference: ${item.referenceTranscript}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SilverMuted
                )
                Text(
                    text = "Output: ${item.sampleTranscript.ifBlank { "(none)" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChalkWhite
                )
                Text(
                    text = "Sync: ${item.sync.segmentCount} cues • Overlaps ${item.sync.overlapCount} • Out-of-order ${item.sync.outOfOrderCount} • SRT ±${item.sync.srtRoundTripDriftMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = CinemaAmber
                )
                item.notes.forEach { note ->
                    Text(
                        text = "• $note",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianBg)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = ChalkWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun statusColor(status: DiagnosticStatus): Color = when (status) {
    DiagnosticStatus.PASS -> TrackOverlayEmerald
    DiagnosticStatus.WARN -> CinemaAmber
    DiagnosticStatus.FAIL -> ErrorCrimson
}

private fun fmtPct(ratio: Double): String =
    String.format(Locale.US, "%.1f%%", (ratio * 100.0).coerceAtLeast(0.0))

private fun buildCombinedClipboardReport(
    offlineReport: DiagnosticSuiteReport?,
    liveBatch: LiveProbeBatchResult?
): String = buildString {
    if (offlineReport != null) {
        append(offlineReport.formatPlainTextReport())
    }
    if (liveBatch != null) {
        if (isNotEmpty()) appendLine("\n=== LIVE API PROBE (${liveBatch.probeLanguage.displayName}) ===")
        liveBatch.synthesisError?.let { appendLine("Synthesis Error: $it") }
        liveBatch.results.forEach { r ->
            appendLine(
                "[${r.status}] ${r.title} (${r.latencyMs}ms) — " +
                    "WER ${fmtPct(r.accuracy.wordErrorRate)}, CER ${fmtPct(r.accuracy.characterErrorRate)}, " +
                    "Cues ${r.sync.segmentCount}, Overlaps ${r.sync.overlapCount}"
            )
            if (r.sampleTranscript.isNotBlank()) appendLine("  Output: ${r.sampleTranscript}")
            if (r.notes.isNotEmpty()) appendLine("  Notes: ${r.notes.joinToString(" | ")}")
        }
    }
}

private fun copyTextToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("LumaCut Transcription Diagnostics", text))
}

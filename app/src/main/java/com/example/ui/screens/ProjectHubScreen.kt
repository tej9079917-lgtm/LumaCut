package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FontDownload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueuePlayNext
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoSettings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ProjectSummary
import com.example.data.RenderJobStatus
import com.example.media.FontResolver
import com.example.media.RenderQueueManager
import com.example.model.AspectRatio
import com.example.model.StudioFont
import com.example.model.formatShortDuration
import com.example.ui.components.AiCaptionSetupBottomSheet
import com.example.ui.components.RenderQueueBottomSheet
import com.example.ui.components.YouTubeStudioBottomSheet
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
import com.example.viewmodel.ProjectsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralGradientEnd
import com.example.ui.theme.CoralGradientStart
import com.example.ui.theme.CoralRed
import com.example.ui.theme.OnCoral
import com.example.ui.theme.TrackAudioRose
import com.example.ui.theme.TrackFxViolet
import com.example.ui.theme.TrackVideoBlue

private enum class HomeBottomTab(val label: String, val icon: ImageVector) {
    EDIT("Edit", Icons.Default.MovieCreation),
    TEMPLATES("Templates", Icons.Default.Style),
    MATERIAL("Material", Icons.Default.FontDownload),
    QUEUE("Queue", Icons.Default.QueuePlayNext),
    ME("Settings", Icons.Default.Settings)
}

private data class StarterTemplateSpec(
    val title: String,
    val badge: String,
    val ratio: AspectRatio,
    val accent: Color
)

private val STARTER_TEMPLATES = listOf(
    StarterTemplateSpec("Reels & Shorts", "9:16 • 60fps", AspectRatio.PORTRAIT_9_16, Color(0xFFFF424D)),
    StarterTemplateSpec("Cinema Vlog", "16:9 • 1080p", AspectRatio.LANDSCAPE_16_9, Color(0xFF3B82F6)),
    StarterTemplateSpec("Square Promo", "1:1 • Feed", AspectRatio.SQUARE_1_1, Color(0xFF9333EA)),
    StarterTemplateSpec("Story Beat Cut", "9:16 • Fast", AspectRatio.PORTRAIT_9_16, Color(0xFF10B981))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectHubScreen(
    viewModel: ProjectsViewModel,
    onOpenProject: (String) -> Unit,
    onOpenSettings: () -> Unit = {}
) {
    val context = LocalContext.current
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val fonts by viewModel.fonts.collectAsStateWithLifecycle()
    val renderQueueManager = remember(context) { RenderQueueManager.getInstance(context) }
    val renderJobs by renderQueueManager.jobs.collectAsStateWithLifecycle()
    val bannerState by renderQueueManager.bannerState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeBottomTab by remember { mutableStateOf(HomeBottomTab.EDIT) }
    var showNewProjectDialog by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var showRenderQueueSheet by remember { mutableStateOf(false) }
    var showAiSetupSheet by remember { mutableStateOf(false) }
    var youtubeSheetTab by remember { mutableStateOf<Int?>(null) }
    var youtubeUploadUri by remember { mutableStateOf<String?>(null) }
    var youtubeUploadTitle by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }

    val activeQueueCount = renderJobs.count {
        it.status == RenderJobStatus.RENDERING || it.status == RenderJobStatus.QUEUED
    }

    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFont(it) }
    }

    val openLatestOrCreate: (String, AspectRatio) -> Unit = { defaultTitle, ratio ->
        val latest = projects.firstOrNull()
        if (latest != null) {
            onOpenProject(latest.id)
        } else {
            viewModel.createProject(defaultTitle, ratio, onOpenProject)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            HomeBottomNavigationBar(
                activeTab = activeBottomTab,
                activeQueueCount = activeQueueCount,
                onSelectTab = { tab ->
                    when (tab) {
                        HomeBottomTab.EDIT -> activeBottomTab = HomeBottomTab.EDIT
                        HomeBottomTab.TEMPLATES -> activeBottomTab = HomeBottomTab.TEMPLATES
                        HomeBottomTab.MATERIAL -> showFontSheet = true
                        HomeBottomTab.QUEUE -> showRenderQueueSheet = true
                        HomeBottomTab.ME -> onOpenSettings()
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 164.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 6.dp,
                bottom = innerPadding.calculateBottomPadding() + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianBg)
        ) {
            // 1. Minimal Studio Top Header (matching uploaded mobile Home screenshots)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = ChalkWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Offline Mobile Video Studio",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = { showFontSheet = true },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = StudioSlate,
                                contentColor = ChalkWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("hub_font_studio_button")
                        ) {
                            Icon(Icons.Default.FontDownload, contentDescription = null, tint = CoralBright, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (fonts.count { it.isCustom } > 0) "Fonts (+${fonts.count { it.isCustom }})" else "Fonts",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(StudioSlate)
                                .border(1.dp, BorderHairline, CircleShape)
                                .testTag("hub_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Open Property Settings",
                                tint = ChalkWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // 2. Coral-Red Gradient "+ New editing" Hero Banner + Secondary AI/YouTube Quick Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(126.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(CoralGradientStart, CoralRed, CoralGradientEnd)
                                )
                            )
                            .clickable { showNewProjectDialog = true }
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                            .testTag("new_project_button")
                    ) {
                        // Top-left "All Tools Free" / Offline pill
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .clip(RoundedCornerShape(999.dp))
                                .background(ObsidianBg.copy(alpha = 0.24f))
                                .padding(horizontal = 10.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "All Tools Ready • Offline",
                                style = MaterialTheme.typography.labelSmall,
                                color = OnCoral,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        // Centered "+ New editing" CTA
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(OnCoral),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = CoralRed,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Text(
                                text = "New editing",
                                style = MaterialTheme.typography.headlineSmall,
                                color = OnCoral,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Text(
                            text = if (projects.isEmpty()) "Start your first cut" else "${projects.size} local draft${if (projects.size > 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnCoral.copy(alpha = 0.85f),
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }

                    // Dual Secondary Action Cards (YouTube Bridge + AI & Packs)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioSlate)
                                .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                                .clickable {
                                    youtubeUploadUri = null
                                    youtubeUploadTitle = ""
                                    youtubeSheetTab = 0
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("hub_youtube_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.PlayCircle, contentDescription = null, tint = CoralRed, modifier = Modifier.size(20.dp))
                            Column {
                                Text("YouTube", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                                Text("Import & upload", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(StudioSlate)
                                .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
                                .clickable { showAiSetupSheet = true }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("hub_ai_models_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = TrackFxViolet, modifier = Modifier.size(20.dp))
                            Column {
                                Text("AI & Packs", style = MaterialTheme.typography.labelLarge, color = ChalkWhite)
                                Text("Captions & TTS", style = MaterialTheme.typography.labelSmall, color = SilverMuted)
                            }
                        }
                    }
                }
            }

            // 3. 2-Row x 5-Column Quick-Tool Icon Grid (matching uploaded Android Home layout)
            item(span = { GridItemSpan(maxLineSpan) }) {
                QuickToolIconGrid(
                    activeQueueCount = activeQueueCount,
                    onNewEdit = { showNewProjectDialog = true },
                    onOpenFonts = { showFontSheet = true },
                    onOpenAiSetup = { showAiSetupSheet = true },
                    onOpenQueue = { showRenderQueueSheet = true },
                    onOpenSettings = onOpenSettings,
                    onQuickOpenDraft = { title -> openLatestOrCreate(title, AspectRatio.PORTRAIT_9_16) }
                )
            }

            // Active background render progress banner if running
            if (bannerState.isRunning || activeQueueCount > 0) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(StudioSlate)
                            .border(1.dp, CoralRed.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                            .clickable { showRenderQueueSheet = true }
                            .padding(12.dp)
                            .testTag("hub_active_render_banner")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.QueuePlayNext, contentDescription = null, tint = CoralBright, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Rendering: ${bannerState.activeTitle.ifBlank { "Queued jobs" }}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ChalkWhite,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(bannerState.progress * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = CoralBright
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { bannerState.progress.coerceIn(0.02f, 1f) },
                            color = CoralRed,
                            trackColor = ActiveRail,
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${bannerState.stageMessage} • Tap to manage queue",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                }
            }

            // 4. Trending Starter Templates Strip
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Trending",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Quick Start Presets",
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        STARTER_TEMPLATES.forEach { tpl ->
                            Box(
                                modifier = Modifier
                                    .width(138.dp)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(tpl.accent.copy(alpha = 0.28f), StudioSlate)
                                        )
                                    )
                                    .border(1.dp, tpl.accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                                    .clickable {
                                        viewModel.createProject(tpl.title, tpl.ratio, onOpenProject)
                                    }
                                    .padding(10.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = tpl.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tpl.accent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = tpl.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ChalkWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Local Drafts Header (matching uploaded "Local Draft" section)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Local Draft",
                        style = MaterialTheme.typography.titleMedium,
                        color = ChalkWhite,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${projects.size} saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = SilverMuted
                    )
                }
            }

            if (projects.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyProjectsCard(onNewProject = { showNewProjectDialog = true })
                }
            } else {
                items(projects, key = { it.id }) { project ->
                    ProjectCard(
                        project = project,
                        onOpen = { onOpenProject(project.id) },
                        onQueueBackgroundRender = {
                            renderQueueManager.enqueueProject(
                                projectId = project.id,
                                projectTitle = project.title,
                                aspectRatio = project.aspectRatio
                            )
                            viewModel.emitToast("Queued '${project.title}' for background export")
                        },
                        onRename = { renameTarget = project },
                        onDuplicate = { viewModel.duplicateProject(project.id) },
                        onDelete = { viewModel.deleteProject(project.id) }
                    )
                }
            }
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { title, ratio ->
                showNewProjectDialog = false
                viewModel.createProject(title, ratio, onOpenProject)
            }
        )
    }

    renameTarget?.let { target ->
        RenameProjectDialog(
            initialTitle = target.title,
            onDismiss = { renameTarget = null },
            onConfirm = { newTitle ->
                viewModel.renameProject(target.id, newTitle)
                renameTarget = null
            }
        )
    }

    if (showFontSheet) {
        FontManagerModalSheet(
            fonts = fonts,
            onImportFont = {
                fontPickerLauncher.launch(
                    arrayOf("font/ttf", "font/otf", "application/x-font-ttf", "application/octet-stream", "*/*")
                )
            },
            onDeleteFont = { viewModel.deleteFont(it) },
            onDismiss = { showFontSheet = false }
        )
    }

    if (showRenderQueueSheet) {
        RenderQueueBottomSheet(
            jobs = renderJobs,
            onCancelJob = { renderQueueManager.cancelJob(it) },
            onRetryJob = { renderQueueManager.retryJob(it) },
            onRemoveJob = { renderQueueManager.removeJob(it) },
            onClearFinished = { renderQueueManager.clearFinished() },
            onUploadToYouTube = { uri, title ->
                showRenderQueueSheet = false
                youtubeUploadUri = uri
                youtubeUploadTitle = title
                youtubeSheetTab = 1
            },
            onDismiss = { showRenderQueueSheet = false }
        )
    }

    if (showAiSetupSheet) {
        AiCaptionSetupBottomSheet(
            initialTab = 0,
            onDismiss = { showAiSetupSheet = false }
        )
    }

    youtubeSheetTab?.let { tabIdx ->
        YouTubeStudioBottomSheet(
            initialTab = tabIdx,
            exportVideoUri = youtubeUploadUri,
            defaultExportTitle = youtubeUploadTitle,
            onImportedAsset = { asset ->
                viewModel.createProjectFromYouTubeAsset(asset, onOpenProject)
            },
            onDismiss = { youtubeSheetTab = null }
        )
    }
}

@Composable
private fun QuickToolIconGrid(
    activeQueueCount: Int,
    onNewEdit: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenAiSetup: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickOpenDraft: (String) -> Unit
) {
    val row1 = listOf(
        Triple("Camera", Icons.Default.CameraAlt) { onQuickOpenDraft("Camera Cut") },
        Triple("Material", Icons.Default.FontDownload, onOpenFonts),
        Triple("Captions", Icons.Default.Subtitles, onOpenAiSetup),
        Triple("Filter", Icons.Default.FilterVintage) { onQuickOpenDraft("Color Edit") },
        Triple("Adjust", Icons.Default.Tune) { onQuickOpenDraft("Grade Cut") }
    )
    val row2 = listOf(
        Triple("Audio", Icons.Default.GraphicEq) { onQuickOpenDraft("Audio Mix") },
        Triple("Transition", Icons.Default.Layers) { onQuickOpenDraft("Transition Cut") },
        Triple("Speed", Icons.Default.Speed) { onQuickOpenDraft("Speed Ramp") },
        Triple(if (activeQueueCount > 0) "Queue ($activeQueueCount)" else "Queue", Icons.Default.QueuePlayNext, onOpenQueue),
        Triple("Settings", Icons.Default.Settings, onOpenSettings)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        listOf(row1, row2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                rowItems.forEach { (label, icon, action) ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { action() }
                            .padding(vertical = 4.dp)
                            .then(
                                if (label.startsWith("Queue")) Modifier.testTag("hub_render_queue_button")
                                else Modifier
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(InspectorCharcoal),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = ChalkWhite,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = SilverMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBottomNavigationBar(
    activeTab: HomeBottomTab,
    activeQueueCount: Int,
    onSelectTab: (HomeBottomTab) -> Unit
) {
    Surface(
        color = StudioSlate,
        tonalElevation = 4.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(0.5.dp, BorderHairline)
                .navigationBarsPadding()
                .height(60.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HomeBottomTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) CoralRed else SilverMuted,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (tab == HomeBottomTab.QUEUE && activeQueueCount > 0) "Queue ($activeQueueCount)" else tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) CoralBright else SilverMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyProjectsCard(onNewProject: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(AmberContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.VideoSettings,
                contentDescription = null,
                tint = CinemaAmber,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.empty_projects_title),
            style = MaterialTheme.typography.titleLarge,
            color = ChalkWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.empty_projects_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = SilverMuted
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedButton(onClick = onNewProject) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Create First Edit")
        }
    }
}

@Composable
private fun ProjectCard(
    project: ProjectSummary,
    onOpen: () -> Unit,
    onQueueBackgroundRender: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(project.updatedAtMs) {
        SimpleDateFormat("MMM d", Locale.US).format(Date(project.updatedAtMs))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            .clickable { onOpen() }
            .testTag("project_card_${project.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 10f)
                .background(InspectorCharcoal),
            contentAlignment = Alignment.Center
        ) {
            if (project.coverUri != null) {
                AsyncImage(
                    model = project.coverUri,
                    contentDescription = project.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Movie,
                    contentDescription = null,
                    tint = SilverMuted.copy(alpha = 0.5f),
                    modifier = Modifier.size(34.dp)
                )
            }

            // Aspect Ratio Pill
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg.copy(alpha = 0.82f))
                    .border(1.dp, BorderHairline, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = project.aspectRatio.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaAmber
                )
            }

            // Duration Badge
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianBg.copy(alpha = 0.82f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = formatShortDuration(project.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ChalkWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Edited $dateStr",
                    style = MaterialTheme.typography.labelSmall,
                    color = SilverMuted
                )
            }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Project options",
                        tint = SilverMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = InspectorCharcoal
                ) {
                    DropdownMenuItem(
                        text = { Text("Queue Background Render", color = CinemaAmber) },
                        leadingIcon = { Icon(Icons.Default.QueuePlayNext, contentDescription = null, tint = CinemaAmber) },
                        onClick = {
                            menuExpanded = false
                            onQueueBackgroundRender()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename", color = ChalkWhite) },
                        leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = SilverMuted) },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate", color = ChalkWhite) },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = SilverMuted) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = ErrorCrimson) },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = ErrorCrimson) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, AspectRatio) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedRatio by remember { mutableStateOf(AspectRatio.PORTRAIT_9_16) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = InspectorCharcoal,
        titleContentColor = ChalkWhite,
        textContentColor = ChalkWhite,
        title = {
            Text("New Cinema Project", style = MaterialTheme.typography.headlineSmall)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Project Name") },
                    placeholder = { Text("Summer Reel Cut") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CinemaAmber,
                        unfocusedBorderColor = BorderHairline,
                        focusedLabelColor = CinemaAmber,
                        focusedTextColor = ChalkWhite,
                        unfocusedTextColor = ChalkWhite
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("new_project_title_input")
                )

                Text(
                    text = "Canvas Aspect Ratio",
                    style = MaterialTheme.typography.labelLarge,
                    color = SilverMuted
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AspectRatio.entries.forEach { ratio ->
                        val picked = selectedRatio == ratio
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (picked) AmberContainer else ActiveRail)
                                .border(
                                    width = if (picked) 2.dp else 1.dp,
                                    color = if (picked) CinemaAmber else BorderHairline,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { selectedRatio = ratio }
                                .padding(vertical = 10.dp, horizontal = 4.dp)
                                .testTag("dialog_ratio_${ratio.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(26.dp)
                                    .width(
                                        when (ratio) {
                                            AspectRatio.PORTRAIT_9_16 -> 16.dp
                                            AspectRatio.LANDSCAPE_16_9 -> 34.dp
                                            AspectRatio.SQUARE_1_1 -> 24.dp
                                        }
                                    )
                                    .border(
                                        1.5.dp,
                                        if (picked) CinemaAmber else SilverMuted,
                                        RoundedCornerShape(3.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = ratio.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (picked) CinemaAmber else ChalkWhite
                            )
                            Text(
                                text = ratio.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = SilverMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title.ifBlank { "Cinema Edit" }, selectedRatio) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = CinemaAmber,
                    contentColor = OnAmber
                ),
                modifier = Modifier.testTag("confirm_create_project_button")
            ) {
                Text("Start Editing")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SilverMuted)
            }
        }
    )
}

@Composable
private fun RenameProjectDialog(
    initialTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = InspectorCharcoal,
        title = { Text("Rename Project", color = ChalkWhite) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaAmber,
                    focusedTextColor = ChalkWhite,
                    unfocusedTextColor = ChalkWhite
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = SilverMuted) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FontManagerModalSheet(
    fonts: List<StudioFont>,
    onImportFont: () -> Unit,
    onDeleteFont: (StudioFont) -> Unit,
    onDismiss: () -> Unit
) {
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Studio Font Library", style = MaterialTheme.typography.headlineSmall, color = ChalkWhite)
                    Text("Import custom .ttf or .otf typefaces for title layers", style = MaterialTheme.typography.bodySmall, color = SilverMuted)
                }
                Button(
                    onClick = onImportFont,
                    colors = ButtonDefaults.buttonColors(containerColor = CinemaAmber, contentColor = OnAmber),
                    modifier = Modifier.testTag("sheet_import_font_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Import")
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(fonts, key = { it.id }) { font ->
                    val family = remember(font.id, fonts) { FontResolver.resolveComposeFont(font.id, fonts) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(ActiveRail)
                            .border(1.dp, BorderHairline, RoundedCornerShape(10.dp))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Cinema Title Preview",
                                fontFamily = family,
                                style = MaterialTheme.typography.titleMedium,
                                color = ChalkWhite
                            )
                            Text(
                                text = "${font.displayName} • ${if (font.isCustom) "Imported Custom Font" else "Bundled Studio"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (font.isCustom) CinemaAmber else SilverMuted
                            )
                        }
                        if (font.isCustom) {
                            IconButton(onClick = { onDeleteFont(font) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete font", tint = ErrorCrimson)
                            }
                        }
                    }
                }
            }
        }
    }
}

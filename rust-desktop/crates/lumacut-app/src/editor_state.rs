use crate::ai_assistant::{
    fetch_provider_models_async, run_ai_prompt_async, run_ai_script_to_captions_async,
    run_ai_transcribe_clip_async, run_ai_translate_captions_async, test_ai_provider_key_async,
    AiCaptionStylePreset, AiChatMessage, AiEditAction, AiSubtitleRequest,
};
use crate::catalog::{default_export_presets, find_effect, OutroTemplate};
use crate::ffmpeg_engine::{BackgroundEvent, FfmpegService, LoudnessReport};
use crate::models::{
    evaluate_clip_transform, new_id, ActiveWorkspace, AiProviderKind, AspectRatio, AudioClip,
    ChapterMarker, ColorGradeGraph, ColorNode, ColorSpace, CompositeMode, ContainerFormat,
    CustomOutroConfig, EasingCurve, EditTool, EncoderMode, ExportPreset, GalleryStill,
    KeyframeProperty, MediaAsset, MediaKind, OutroMotion, PerformanceMode, ProjectDocument,
    RecentProjectEntry, RenderJob, RenderJobStatus, RenderRangeMode, SubtitleCue,
    SubtitleTransitionKind, TextAppearEffect, TextOverlay, TimelineSequence, TransformKeyframe,
    VfxNodeGraph, VfxNodeKind, VideoClip, VideoCodec, WorkspaceSettings, CLAUDE_MODEL_PRESETS,
    DEEPSEEK_MODEL_PRESETS, GEMINI_MODEL_PRESETS, OPENAI_CHAT_MODEL_PRESETS,
    OPENAI_STT_MODEL_PRESETS,
};
use crate::offline_models::{find_model_spec, resolve_models_dir, OfflineModelManager};
use crate::thumbnails::ThumbnailCache;
use lumacut_mpv::{MpvGpuPlayer, MpvVisualParams};
use std::collections::{HashMap, HashSet};
use std::path::PathBuf;
use std::time::{Instant, SystemTime, UNIX_EPOCH};

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LibraryTab {
    Media,
    Audio,
    Text,
    Transitions,
    Effects,
    Outros,
    Logo,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum RightDockMode {
    Inspector,
    Library,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SettingsTab {
    Hardware,
    CloudAiKeys,
    OfflineModels,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AiStudioTab {
    Assistant,
    Subtitles,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum MediaSortMode {
    Recent,
    NameAsc,
    DurationDesc,
}

impl MediaSortMode {
    pub const ALL: [MediaSortMode; 3] = [
        MediaSortMode::Recent,
        MediaSortMode::NameAsc,
        MediaSortMode::DurationDesc,
    ];

    pub fn label(self) -> &'static str {
        match self {
            MediaSortMode::Recent => "Recent",
            MediaSortMode::NameAsc => "Name A–Z",
            MediaSortMode::DurationDesc => "Duration",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum InspectorTab {
    Video,
    Audio,
    Effects,
    Transition,
    Subtitles,
    File,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ColorToolTab {
    PrimaryWheels,
    LogHdr,
    HslSecondary,
    SplitToningOptics,
    Curves,
    QualifierHsl,
    PowerWindows,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum ScopeKind {
    Waveform,
    RgbParade,
    Vectorscope,
    Histogram,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Selection {
    None,
    Video(String),
    Text(String),
    Audio(String),
}

pub struct LumaCutState {
    pub project: ProjectDocument,
    pub settings: WorkspaceSettings,
    pub project_file_path: Option<PathBuf>,
    pub unsaved_changes: bool,
    pub show_welcome_hub: bool,
    pub recovery_available: bool,

    // Active 7-page workspace & panel visibility toggles
    pub active_workspace: ActiveWorkspace,
    pub active_tool: EditTool,
    pub show_ai_drawer: bool,
    pub show_inline_mixer: bool,
    pub show_inspector: bool,
    pub show_media_pool: bool,
    pub show_toolbox: bool,
    pub show_settings_modal: bool,
    pub show_shortcuts_modal: bool,
    pub confirm_clean_reset: bool,
    pub right_dock_mode: RightDockMode,
    pub settings_tab: SettingsTab,

    // Welcome Back hub inline New Project creator
    pub welcome_new_project_open: bool,
    pub welcome_new_title: String,
    pub welcome_new_aspect: AspectRatio,
    pub welcome_new_fps: u32,

    // Playback & timeline navigation
    pub playhead_ms: u64,
    pub is_playing: bool,
    pub shuttle_rate: f32,
    pub dp_per_second: f32,
    pub show_keyframe_drawer: bool,
    pub selected_kf_property: KeyframeProperty,
    pub selected_kf_id: Option<String>,
    pub snap_guide_label: Option<String>,

    // Media Workspace & Edit Media Pool state
    pub selected_bin_folder: String, // "all", "4k", "proxies", "video", "audio", "images", "duplicates", or folder id
    pub media_pool_category: String, // "all", "video", "audio", "images", "speech", "processed"
    pub media_sort_mode: MediaSortMode,
    pub media_search: String,
    pub selected_media_asset_id: Option<String>,
    pub new_bin_name: String,
    pub new_tag_input: String,

    // Edit Workspace library (Right Dock), Outro Builder & Inspector
    pub library_tab: LibraryTab,
    pub transition_category: String,
    pub effect_category: String,
    pub title_category: String,
    pub search_query: String,
    pub inspector_tab: InspectorTab,
    pub selection: Selection,
    pub outro_draft: CustomOutroConfig,
    pub outro_draft_duration_secs: f32,
    pub outro_target_track: usize,
    pub active_subtitle_track: usize,

    // Transient live-monitor hover/card preview states (cleared on apply or mouse exit)
    pub preview_effect_id: Option<String>,
    pub preview_transition_id: Option<String>,
    pub preview_title_preset: Option<usize>,

    // Video thumbnail GPU cache & offline AI model downloader
    pub thumbnails: ThumbnailCache,
    pub offline_models: OfflineModelManager,

    // Color Workspace state
    pub selected_color_node_idx: usize,
    pub selected_hsl_band_idx: usize,
    pub color_tool_tab: ColorToolTab,
    pub active_scope: ScopeKind,
    pub new_still_name: String,

    // VFX Workspace state
    pub selected_vfx_node_id: Option<String>,

    // Fairlight Audio Workspace state
    pub selected_audio_channel_idx: usize,
    pub loudness_report: LoudnessReport,
    pub scanned_vst3_plugins: Vec<String>,

    // Deliver Workspace & Render Queue state
    pub selected_export_preset_id: String,
    pub deliver_file_name: String,
    pub deliver_location: String,
    pub deliver_format: ContainerFormat,
    pub deliver_codec: VideoCodec,
    pub deliver_encoder: EncoderMode,
    pub deliver_width: u32,
    pub deliver_height: u32,
    pub deliver_fps: u32,
    pub deliver_video_bitrate_kbps: u32,
    pub deliver_audio_bitrate_kbps: u32,
    pub deliver_audio_sample_rate: u32,
    pub deliver_color_space: ColorSpace,
    pub deliver_range_mode: RenderRangeMode,
    pub deliver_subtab: usize, // 0 = Video, 1 = Audio, 2 = File
    pub render_queue: Vec<RenderJob>,
    pub batch_rendering_active: bool,
    pub new_preset_name: String,

    // AI Studio (Assistant + Subtitles & Captions) state
    pub ai_studio_tab: AiStudioTab,
    pub ai_prompt_input: String,
    pub ai_busy: bool,
    pub ai_messages: Vec<AiChatMessage>,
    pub ai_sub_busy: bool,
    pub ai_sub_status: String,
    pub ai_sub_last_error: Option<String>,
    pub ai_sub_script_input: String,
    pub ai_sub_language: String,
    pub ai_sub_translate_lang: String,
    pub ai_sub_max_words: usize,
    pub ai_sub_style: AiCaptionStylePreset,
    pub ai_sub_font_size_px: f32,
    pub ai_sub_uppercase: bool,
    pub ai_sub_include_speaker: bool,
    pub ai_sub_replace_layer: bool,
    pub ai_key_test_busy: bool,
    pub ai_key_test_status: Option<(String, bool, String)>,
    pub ai_models_fetching: bool,
    pub fetched_provider_models: HashMap<AiProviderKind, Vec<String>>,
    pub fetched_openai_stt_models: Vec<String>,
    pub ai_models_fetch_status: Option<(bool, String)>,

    // Status & Background jobs
    pub status_banner: String,
    pub proxy_generating: HashSet<String>,

    // Undo / Redo & Autosave
    undo_stack: Vec<ProjectDocument>,
    redo_stack: Vec<ProjectDocument>,
    last_autosave: Instant,

    // Playback synchronization internals
    pub active_mpv_clip_id: Option<String>,
    pub active_mpv_clip_start_ms: u64,
    pub active_mpv_trim_start_ms: u64,
    pub active_mpv_clip_speed: f32,
    pub playback_governor: AdaptivePlaybackGovernor,
    last_vf_fingerprint: Option<u64>,
    last_vf_chain: String,
    last_wall_tick: Instant,
    last_seek_wall: Instant,
    last_mpv_load_wall: Instant,
}

impl LumaCutState {
    pub fn new() -> Self {
        let mut settings = load_workspace_settings();
        let migrated = settings.ai_config.migrate_deprecated_models();
        if !migrated.is_empty() {
            save_workspace_settings(&settings);
        }
        let default_dir = directories::UserDirs::new()
            .and_then(|u| u.video_dir().map(|p| p.to_path_buf()))
            .unwrap_or_else(|| PathBuf::from("."));
        let recovery_available = autosave_file_path().exists();
        let vst3_list = scan_vst3_directories();
        let models_dir = resolve_models_dir(&settings.ai_config.offline_models_dir);
        let offline_models = OfflineModelManager::new(&models_dir);
        let initial_banner = if !migrated.is_empty() {
            format!("Auto-upgraded AI models: {}", migrated.join(", "))
        } else {
            "LumaCut Studio Ready • Direct3D 11 / Vulkan GPU".to_string()
        };

        Self {
            project: ProjectDocument::default(),
            settings,
            project_file_path: None,
            unsaved_changes: false,
            show_welcome_hub: true,
            recovery_available,
            active_workspace: ActiveWorkspace::Edit,
            active_tool: EditTool::Select,
            show_ai_drawer: false,
            show_inline_mixer: true,
            show_inspector: true,
            show_media_pool: true,
            show_toolbox: false,
            show_settings_modal: false,
            show_shortcuts_modal: false,
            confirm_clean_reset: false,
            right_dock_mode: RightDockMode::Inspector,
            settings_tab: SettingsTab::Hardware,
            welcome_new_project_open: false,
            welcome_new_title: "Untitled Project".to_string(),
            welcome_new_aspect: AspectRatio::Landscape16x9,
            welcome_new_fps: 30,
            playhead_ms: 0,
            is_playing: false,
            shuttle_rate: 1.0,
            dp_per_second: 64.0,
            show_keyframe_drawer: false,
            selected_kf_property: KeyframeProperty::Scale,
            selected_kf_id: None,
            snap_guide_label: None,
            selected_bin_folder: "all".to_string(),
            media_pool_category: "all".to_string(),
            media_sort_mode: MediaSortMode::Recent,
            media_search: String::new(),
            selected_media_asset_id: None,
            new_bin_name: String::new(),
            new_tag_input: String::new(),
            library_tab: LibraryTab::Transitions,
            transition_category: "All".to_string(),
            effect_category: "All".to_string(),
            title_category: "All".to_string(),
            search_query: String::new(),
            inspector_tab: InspectorTab::Video,
            selection: Selection::None,
            outro_draft: CustomOutroConfig::default(),
            outro_draft_duration_secs: 5.0,
            outro_target_track: 0,
            active_subtitle_track: 0,
            preview_effect_id: None,
            preview_transition_id: None,
            preview_title_preset: None,
            thumbnails: ThumbnailCache::new(),
            offline_models,
            selected_color_node_idx: 0,
            selected_hsl_band_idx: 0,
            color_tool_tab: ColorToolTab::PrimaryWheels,
            active_scope: ScopeKind::RgbParade,
            new_still_name: "Look 01".to_string(),
            selected_vfx_node_id: None,
            selected_audio_channel_idx: 0,
            loudness_report: LoudnessReport {
                integrated_lufs: -16.0,
                loudness_range_lu: 6.4,
                true_peak_db: -1.8,
            },
            scanned_vst3_plugins: vst3_list,
            selected_export_preset_id: "preset_yt_1080".to_string(),
            deliver_file_name: "LumaCut_Master".to_string(),
            deliver_location: default_dir.to_string_lossy().to_string(),
            deliver_format: ContainerFormat::Mp4,
            deliver_codec: VideoCodec::H264,
            deliver_encoder: EncoderMode::Auto,
            deliver_width: 1920,
            deliver_height: 1080,
            deliver_fps: 30,
            deliver_video_bitrate_kbps: 16_000,
            deliver_audio_bitrate_kbps: 256,
            deliver_audio_sample_rate: 48_000,
            deliver_color_space: ColorSpace::Rec709,
            deliver_range_mode: RenderRangeMode::EntireTimeline,
            deliver_subtab: 0,
            render_queue: Vec::new(),
            batch_rendering_active: false,
            new_preset_name: "Custom Studio 1080p".to_string(),
            ai_studio_tab: AiStudioTab::Assistant,
            ai_prompt_input: String::new(),
            ai_busy: false,
            ai_messages: vec![AiChatMessage {
                is_user: false,
                text: "Ask me to grade footage, detect scenes, remove silences, build a vertical 9:16 Reel, clean dialogue audio, or generate AI subtitles & captions. Every AI edit is non-destructive and undoable.".to_string(),
                badge: Some("Local + BYOK".to_string()),
            }],
            ai_sub_busy: false,
            ai_sub_status: "Ready — Choose your Captions AI model above and auto-transcribe, paste a script, or translate layers.".to_string(),
            ai_sub_last_error: None,
            ai_sub_script_input: String::new(),
            ai_sub_language: "Auto-Detect".to_string(),
            ai_sub_translate_lang: "English".to_string(),
            ai_sub_max_words: 6,
            ai_sub_style: AiCaptionStylePreset::YoutubeClean,
            ai_sub_font_size_px: crate::models::SUBTITLE_FONT_SIZE_DEFAULT_PX,
            ai_sub_uppercase: false,
            ai_sub_include_speaker: false,
            ai_sub_replace_layer: true,
            ai_key_test_busy: false,
            ai_key_test_status: None,
            ai_models_fetching: false,
            fetched_provider_models: HashMap::new(),
            fetched_openai_stt_models: Vec::new(),
            ai_models_fetch_status: None,
            status_banner: initial_banner,
            proxy_generating: HashSet::new(),
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
            last_autosave: Instant::now(),
            active_mpv_clip_id: None,
            active_mpv_clip_start_ms: 0,
            active_mpv_trim_start_ms: 0,
            active_mpv_clip_speed: 1.0,
            playback_governor: AdaptivePlaybackGovernor::new(),
            last_vf_fingerprint: None,
            last_vf_chain: String::new(),
            last_wall_tick: Instant::now(),
            last_seek_wall: Instant::now(),
            last_mpv_load_wall: Instant::now(),
        }
    }

    pub fn can_undo(&self) -> bool {
        !self.undo_stack.is_empty()
    }

    pub fn can_redo(&self) -> bool {
        !self.redo_stack.is_empty()
    }

    pub fn push_undo_snapshot(&mut self) {
        if self.undo_stack.len() >= 60 {
            self.undo_stack.remove(0);
        }
        self.undo_stack.push(self.project.clone());
        self.redo_stack.clear();
        self.unsaved_changes = true;
    }

    pub fn undo(&mut self) {
        if let Some(prev) = self.undo_stack.pop() {
            self.redo_stack.push(self.project.clone());
            self.project = prev;
            self.clamp_playhead();
            self.status_banner = "Undo applied".to_string();
        }
    }

    pub fn redo(&mut self) {
        if let Some(next) = self.redo_stack.pop() {
            self.undo_stack.push(self.project.clone());
            self.project = next;
            self.clamp_playhead();
            self.status_banner = "Redo applied".to_string();
        }
    }

    /// Periodic background autosave every 45 seconds for crash recovery.
    pub fn tick_autosave(&mut self) {
        if !self.settings.autosave_enabled || !self.unsaved_changes {
            return;
        }
        if self.last_autosave.elapsed().as_secs() >= 45 {
            self.last_autosave = Instant::now();
            if let Ok(json) = serde_json::to_string(&self.project) {
                let _ = std::fs::write(autosave_file_path(), json);
                self.recovery_available = true;
            }
        }
    }

    pub fn restore_autosave_recovery(&mut self) {
        let p = autosave_file_path();
        if p.exists() {
            self.open_project_file(p);
            self.status_banner = "Restored project from automatic crash recovery snapshot".to_string();
        }
    }

    pub fn set_performance_mode(&mut self, mode: PerformanceMode) {
        self.settings.performance_mode = mode;
        self.settings.use_proxies_for_preview = !matches!(mode, PerformanceMode::MaxQuality);
        self.persist_settings();
        self.status_banner = format!("Performance profile set to {}", mode.label());
    }

    pub fn all_export_presets(&self) -> Vec<ExportPreset> {
        let mut all = default_export_presets();
        all.extend(self.settings.custom_presets.clone());
        all
    }

    pub fn apply_export_preset(&mut self, preset: &ExportPreset) {
        self.selected_export_preset_id = preset.id.clone();
        self.deliver_width = preset.width;
        self.deliver_height = preset.height;
        self.deliver_fps = preset.fps;
        self.deliver_codec = preset.codec;
        self.deliver_video_bitrate_kbps = preset.bitrate_kbps;
        self.deliver_format = match preset.codec {
            VideoCodec::ProRes | VideoCodec::DnxHr => ContainerFormat::Mov,
            _ => ContainerFormat::Mp4,
        };
        self.status_banner = format!("Loaded Deliver preset: {}", preset.name);
    }

    pub fn save_custom_export_preset(&mut self) {
        let name = self.new_preset_name.trim();
        if name.is_empty() {
            return;
        }
        let id = format!("custom_{}", &new_id()[..8]);
        let preset = ExportPreset {
            id: id.clone(),
            name: name.to_string(),
            width: self.deliver_width.clamp(320, 7680),
            height: self.deliver_height.clamp(240, 4320),
            fps: self.deliver_fps.clamp(24, 60),
            codec: self.deliver_codec,
            bitrate_kbps: self.deliver_video_bitrate_kbps.clamp(1_000, 200_000),
            is_custom: true,
        };
        self.settings.custom_presets.push(preset);
        self.selected_export_preset_id = id;
        save_workspace_settings(&self.settings);
        self.status_banner = format!("Saved custom export preset '{}'", self.new_preset_name.trim());
    }

    pub fn delete_custom_export_preset(&mut self, id: &str) {
        self.settings.custom_presets.retain(|p| p.id != id);
        save_workspace_settings(&self.settings);
    }

    pub fn add_current_deliver_job_to_queue(&mut self) {
        let file_base = if self.deliver_file_name.trim().is_empty() {
            self.project.title.replace(' ', "_")
        } else {
            self.deliver_file_name.trim().to_string()
        };
        let ext = self.deliver_format.extension();
        let full_path = PathBuf::from(&self.deliver_location)
            .join(format!("{file_base}.{ext}"))
            .to_string_lossy()
            .to_string();
        let seq = self.project.active_seq();
        let in_ms = seq.in_point_ms.unwrap_or(0);
        let out_ms = seq.out_point_ms.unwrap_or_else(|| seq.total_duration_ms());

        let job = RenderJob {
            id: format!("job_{}", &new_id()[..8]),
            title: format!("{file_base}.{ext}"),
            output_path: full_path,
            format: self.deliver_format,
            codec: self.deliver_codec,
            encoder_mode: self.deliver_encoder,
            width: self.deliver_width,
            height: self.deliver_height,
            fps: self.deliver_fps,
            video_bitrate_kbps: self.deliver_video_bitrate_kbps,
            audio_bitrate_kbps: self.deliver_audio_bitrate_kbps,
            audio_sample_rate: self.deliver_audio_sample_rate,
            color_space: self.deliver_color_space,
            range_mode: self.deliver_range_mode,
            in_ms,
            out_ms,
            status: RenderJobStatus::Queued,
        };
        self.render_queue.push(job);
        self.status_banner = format!("Added '{file_base}.{ext}' to Deliver Render Queue");
    }

    pub fn start_next_queued_render(&mut self, ffmpeg: &FfmpegService) {
        let next_idx = self
            .render_queue
            .iter()
            .position(|j| matches!(j.status, RenderJobStatus::Queued));
        if let Some(idx) = next_idx {
            self.batch_rendering_active = true;
            self.render_queue[idx].status = RenderJobStatus::Rendering {
                fraction: 0.02,
                status: "Preparing FFmpeg graph…".to_string(),
            };
            let job_clone = self.render_queue[idx].clone();
            ffmpeg.start_render_job_async(self.project.clone(), job_clone);
        } else {
            self.batch_rendering_active = false;
        }
    }

    pub fn persist_settings(&self) {
        save_workspace_settings(&self.settings);
    }

    pub fn models_dir(&self) -> PathBuf {
        resolve_models_dir(&self.settings.ai_config.offline_models_dir)
    }

    pub fn new_project(&mut self, aspect: AspectRatio) {
        self.new_project_configured("Untitled LumaCut Project".to_string(), aspect, 30);
    }

    pub fn new_project_configured(&mut self, title: String, aspect: AspectRatio, fps: u32) {
        self.is_playing = false;
        let clean_title = if title.trim().is_empty() {
            "Untitled LumaCut Project".to_string()
        } else {
            title.trim().to_string()
        };
        let mut doc = ProjectDocument {
            title: clean_title.clone(),
            aspect_ratio: aspect,
            ..ProjectDocument::default()
        };
        if let Some(seq) = doc.sequences.first_mut() {
            seq.fps = fps.clamp(24, 60);
        }
        self.project = doc;
        let (w, h) = aspect.dimensions_for_height(1080);
        self.deliver_width = w;
        self.deliver_height = h;
        self.deliver_fps = fps.clamp(24, 60);
        self.playhead_ms = 0;
        self.selection = Selection::None;
        self.project_file_path = None;
        self.unsaved_changes = false;
        self.show_welcome_hub = false;
        self.welcome_new_project_open = false;
        self.active_workspace = ActiveWorkspace::Edit;
        self.undo_stack.clear();
        self.redo_stack.clear();
        self.active_mpv_clip_id = None;
        self.status_banner = format!("Created '{clean_title}' ({} • {} fps)", aspect.label(), fps);
    }

    pub fn record_recent_project(&mut self, path: &PathBuf) {
        let path_s = path.to_string_lossy().to_string();
        self.settings.recent_projects.retain(|p| p != &path_s);
        self.settings.recent_projects.insert(0, path_s.clone());
        self.settings.recent_projects.truncate(12);

        let (w, h) = self.project.aspect_ratio.dimensions_for_height(1080);
        let seq = self.project.active_seq();
        let dur_ms = seq.total_duration_ms();
        let fps = seq.fps.clamp(24, 60);
        let preview_media_path = seq
            .video_clips
            .first()
            .map(|c| c.file_path.clone())
            .or_else(|| {
                self.project
                    .media_bin
                    .iter()
                    .find(|a| a.kind != MediaKind::Audio)
                    .map(|a| a.file_path.clone())
            });
        let thumbnail_path = preview_media_path
            .as_deref()
            .map(|p| crate::thumbnails::cached_thumb_path_for(p).to_string_lossy().to_string());
        let now_secs = SystemTime::now()
            .duration_since(UNIX_EPOCH)
            .map(|d| d.as_secs())
            .unwrap_or(0);

        let entry = RecentProjectEntry {
            path: path_s.clone(),
            title: self.project.title.clone(),
            width: w,
            height: h,
            fps,
            duration_ms: dur_ms,
            updated_epoch_secs: now_secs,
            thumbnail_path,
            preview_media_path,
        };
        self.settings.recent_project_entries.retain(|e| e.path != path_s);
        self.settings.recent_project_entries.insert(0, entry);
        self.settings.recent_project_entries.truncate(12);
        save_workspace_settings(&self.settings);
    }

    pub fn remove_recent_project(&mut self, path_str: &str) {
        self.settings.recent_projects.retain(|p| p != path_str);
        self.settings.recent_project_entries.retain(|e| e.path != path_str);
        save_workspace_settings(&self.settings);
    }

    pub fn open_project_file(&mut self, path: PathBuf) {
        match std::fs::read_to_string(&path)
            .map_err(|e| e.to_string())
            .and_then(|txt| serde_json::from_str::<ProjectDocument>(&txt).map_err(|e| e.to_string()))
        {
            Ok(mut doc) => {
                doc.active_seq_mut().ensure_audio_channels();
                self.is_playing = false;
                self.project = doc;
                self.playhead_ms = 0;
                self.selection = Selection::None;
                self.project_file_path = Some(path.clone());
                self.unsaved_changes = false;
                self.show_welcome_hub = false;
                self.undo_stack.clear();
                self.redo_stack.clear();
                self.active_mpv_clip_id = None;
                self.record_recent_project(&path);
                self.status_banner = format!("Opened '{}'", self.project.title);
            }
            Err(e) => {
                self.status_banner = format!("Failed to open project: {e}");
            }
        }
    }

    pub fn save_project_to(&mut self, path: PathBuf) {
        match serde_json::to_string_pretty(&self.project)
            .map_err(|e| e.to_string())
            .and_then(|json| std::fs::write(&path, json).map_err(|e| e.to_string()))
        {
            Ok(()) => {
                self.project_file_path = Some(path.clone());
                self.unsaved_changes = false;
                self.record_recent_project(&path);
                self.status_banner = format!("Saved project to {}", path.display());
            }
            Err(e) => {
                self.status_banner = format!("Save failed: {e}");
            }
        }
    }

    pub fn submit_ai_prompt(&mut self, prompt: String, ffmpeg: &FfmpegService) {
        let trimmed = prompt.trim().to_string();
        if trimmed.is_empty() || self.ai_busy {
            return;
        }
        self.ai_messages.push(AiChatMessage {
            is_user: true,
            text: trimmed.clone(),
            badge: None,
        });
        self.ai_busy = true;
        let seq = self.project.active_seq();
        let ctx_str = format!(
            "{} video clips, {} audio clips, {} subtitles, aspect {}",
            seq.video_clips.len(),
            seq.audio_clips.len(),
            seq.subtitle_cues.len(),
            self.project.aspect_ratio.label()
        );
        run_ai_prompt_async(
            trimmed,
            self.settings.ai_config.clone(),
            ctx_str,
            ffmpeg.sender(),
        );
    }

    pub fn apply_ai_actions(&mut self, actions: Vec<AiEditAction>, ffmpeg: &FfmpegService) {
        if actions.is_empty() {
            return;
        }
        self.push_undo_snapshot();
        for action in actions {
            match action {
                AiEditAction::ApplyCinematicLook { .. } => {
                    if let Some(c) = self.ensure_target_video_clip_mut() {
                        let node = c
                            .color_graph
                            .nodes
                            .first_mut()
                            .expect("default primary node");
                        node.contrast = 1.16;
                        node.saturation = 1.14;
                        node.temperature = 0.14;
                        node.lift_rgb = [-0.04, 0.01, 0.06];
                        node.gain_rgb = [0.08, 0.03, -0.05];
                    }
                }
                AiEditAction::ApplyDarkThrillerLook => {
                    if let Some(c) = self.ensure_target_video_clip_mut() {
                        let node = c
                            .color_graph
                            .nodes
                            .first_mut()
                            .expect("default primary node");
                        node.contrast = 1.32;
                        node.saturation = 0.72;
                        node.exposure = -0.22;
                        node.temperature = -0.25;
                        node.lift_rgb = [-0.06, -0.02, 0.09];
                    }
                }
                AiEditAction::ApplyFilmLook => {
                    if let Some(c) = self.ensure_target_video_clip_mut() {
                        let node = c
                            .color_graph
                            .nodes
                            .first_mut()
                            .expect("default primary node");
                        node.contrast = 1.14;
                        node.saturation = 1.08;
                        node.temperature = 0.10;
                        node.master_curve = [0.04, 0.24, 0.50, 0.76, 0.96];
                        c.vfx_graph.insert_node_before_output(VfxNodeKind::FilmGrain);
                    }
                }
                AiEditAction::MatchClipColors => {
                    let source_graph = self
                        .selected_video_clip()
                        .or_else(|| self.project.active_seq().video_clips.first())
                        .map(|c| c.color_graph.clone());
                    if let Some(g) = source_graph {
                        for c in &mut self.project.active_seq_mut().video_clips {
                            c.color_graph = g.clone();
                        }
                    }
                }
                AiEditAction::ConvertAspectRatio { aspect } => {
                    self.project.aspect_ratio = match aspect.as_str() {
                        "9:16" => AspectRatio::Portrait9x16,
                        "1:1" => AspectRatio::Square1x1,
                        "4:5" => AspectRatio::Social4x5,
                        _ => AspectRatio::Landscape16x9,
                    };
                }
                AiEditAction::AddSmoothTransitions { transition_id } => {
                    for c in &mut self.project.active_seq_mut().video_clips {
                        if c.track_index == 0 {
                            c.transition_id = Some(transition_id.clone());
                            c.transition_duration_ms = 650;
                        }
                    }
                }
                AiEditAction::CleanDialogueAudio => {
                    let seq = self.project.active_seq_mut();
                    seq.ensure_audio_channels();
                    for ch in &mut seq.audio_channels {
                        ch.noise_reduction_enabled = true;
                        ch.compressor_enabled = true;
                        ch.deesser_enabled = true;
                        ch.loudnorm_enabled = true;
                    }
                    for v in &mut seq.video_clips {
                        v.voice_cleanup = true;
                    }
                }
                AiEditAction::DetectScenes => {
                    if let Some(c) = self
                        .selected_video_clip()
                        .or_else(|| self.project.active_seq().video_clips.first())
                        .cloned()
                    {
                        ffmpeg.detect_scenes_async(c.file_path, c.id);
                    }
                }
                AiEditAction::DetectSilences => {
                    if let Some(c) = self
                        .selected_video_clip()
                        .or_else(|| self.project.active_seq().video_clips.first())
                        .cloned()
                    {
                        ffmpeg.detect_silences_async(c.file_path, c.id);
                    }
                }
                AiEditAction::GenerateSmartSubtitles => {
                    let placed = self.project.active_seq().placed_video_clips();
                    let seq = self.project.active_seq_mut();
                    if seq.subtitle_cues.is_empty() {
                        for (idx, p) in placed.iter().enumerate() {
                            seq.subtitle_cues.push(SubtitleCue {
                                id: new_id(),
                                start_ms: p.start_ms,
                                end_ms: p.end_ms.min(p.start_ms + 3_500),
                                text: format!("Scene {} — {}", idx + 1, p.clip.display_name),
                                track_index: 0,
                                speaker: "Speaker 1".to_string(),
                                language: "en".to_string(),
                                font_size_px: self.ai_sub_font_size_px.clamp(
                                    crate::models::SUBTITLE_FONT_SIZE_MIN_PX,
                                    crate::models::SUBTITLE_FONT_SIZE_MAX_PX,
                                ),
                                color_hex: "#FFFFFF".to_string(),
                                background_plate: true,
                                pos_y_norm: 0.90,
                                outline_enabled: true,
                                plate_opacity: 0.72,
                                word_pop: false,
                                ..Default::default()
                            });
                        }
                    }
                }
                AiEditAction::AddAnimatedTitle { text } => {
                    self.add_text_overlay(text);
                }
                AiEditAction::BlurBackground => {
                    if let Some(c) = self.ensure_target_video_clip_mut() {
                        c.vfx_graph
                            .insert_node_before_output(VfxNodeKind::GaussianBlur);
                        c.vfx_graph.insert_node_before_output(VfxNodeKind::Vignette);
                    }
                }
                AiEditAction::BuildRoughCut { max_seconds } => {
                    let bin_videos: Vec<_> = self
                        .project
                        .media_bin
                        .iter()
                        .filter(|a| a.kind == MediaKind::Video)
                        .cloned()
                        .collect();
                    let mut budget_ms = max_seconds * 1000;
                    for asset in bin_videos {
                        if budget_ms < 1000 {
                            break;
                        }
                        let take_ms = asset.duration_ms.min(budget_ms).min(6_000).max(1_500);
                        self.add_asset_to_video_track(&asset, 0);
                        if let Some(last) = self.project.active_seq_mut().video_clips.last_mut() {
                            last.trim_end_ms = last.trim_start_ms + take_ms;
                            last.transition_id = Some("tr_dissolve".to_string());
                        }
                        budget_ms = budget_ms.saturating_sub(take_ms);
                    }
                }
            }
        }
    }

    pub fn trigger_ai_auto_transcribe(&mut self, ffmpeg: &FfmpegService) {
        if self.ai_sub_busy {
            return;
        }
        // Resolve the selected (or first) placed video clip with exact timeline offset, trim range, and speed
        let selected_vid_id = self.selected_video_id().map(|s| s.to_string());
        let placed_list = self.project.active_seq().placed_video_clips();
        let target_placed = selected_vid_id
            .as_deref()
            .and_then(|id| placed_list.iter().find(|p| p.clip.id == id))
            .or_else(|| placed_list.first());

        let target: Option<(String, String, u64, u64, u64, f32, u64)> =
            if let Some(p) = target_placed {
                let trim_start = p.clip.trim_start_ms;
                let src_dur = p.clip.trim_end_ms.saturating_sub(trim_start);
                let trim_end = if src_dur > 250 {
                    p.clip.trim_end_ms
                } else {
                    trim_start + p.clip.duration_ms().max(4_000)
                };
                Some((
                    p.clip.file_path.clone(),
                    p.clip.display_name.clone(),
                    p.start_ms,
                    trim_start,
                    trim_end,
                    p.clip.speed.clamp(0.25, 4.0),
                    p.clip.duration_ms().max(4_000),
                ))
            } else {
                self.project.active_seq().audio_clips.first().map(|a| {
                    let dur = a.duration_ms.max(4_000);
                    (
                        a.file_path.clone(),
                        a.display_name.clone(),
                        a.start_time_ms,
                        0,
                        dur,
                        1.0_f32,
                        dur,
                    )
                })
            };

        let Some((path, name, timeline_start_ms, trim_start, trim_end, speed, dur_ms)) = target
        else {
            let msg =
                "Place a video or audio clip on the timeline first to auto-transcribe.".to_string();
            self.ai_sub_last_error = Some(msg.clone());
            self.ai_sub_status = msg.clone();
            self.status_banner = msg;
            return;
        };

        let models_dir_path = self.models_dir();
        let models_dir = models_dir_path.to_string_lossy().to_string();
        let resolved_whisper = self
            .offline_models
            .resolve_downloaded_whisper_model(&self.settings.ai_config.selected_offline_whisper_id);
        let (whisper_model_path, whisper_model_label) = match resolved_whisper {
            Some((id, p)) => {
                let lbl = find_model_spec(&id)
                    .map(|s| s.name.to_string())
                    .unwrap_or(id);
                (Some(p.to_string_lossy().to_string()), lbl)
            }
            None => (None, "Whisper".to_string()),
        };

        let req = AiSubtitleRequest {
            source_media_path: Some(path),
            clip_display_name: name.clone(),
            timeline_start_ms,
            source_trim_start_ms: trim_start,
            source_trim_end_ms: trim_end,
            playback_speed: speed,
            timeline_duration_ms: dur_ms,
            script_text: String::new(),
            language: self.ai_sub_language.clone(),
            max_words_per_cue: self.ai_sub_max_words,
            style: self.ai_sub_style,
            font_size_px: self.ai_sub_font_size_px.clamp(
                crate::models::SUBTITLE_FONT_SIZE_MIN_PX,
                crate::models::SUBTITLE_FONT_SIZE_MAX_PX,
            ),
            uppercase: self.ai_sub_uppercase,
            include_speaker: self.ai_sub_include_speaker,
            track_index: self.active_subtitle_track,
            replace_layer: self.ai_sub_replace_layer,
            models_dir,
            whisper_model_path,
            whisper_model_label,
        };
        self.ai_sub_busy = true;
        self.ai_sub_last_error = None;
        self.ai_sub_status = format!(
            "Starting {} transcription for '{name}' → Sub{} ({})…",
            self.settings.ai_config.captions_engine.short_label(),
            self.active_subtitle_track + 1,
            self.ai_sub_language
        );
        self.status_banner = self.ai_sub_status.clone();
        run_ai_transcribe_clip_async(
            req,
            self.settings.ai_config.clone(),
            ffmpeg.paths.ffmpeg.clone(),
            ffmpeg.paths.available,
            ffmpeg.sender(),
        );
    }

    pub fn trigger_ai_script_captions(&mut self, ffmpeg: &FfmpegService) {
        if self.ai_sub_busy {
            return;
        }
        if self.ai_sub_script_input.trim().is_empty() {
            self.ai_sub_status =
                "Paste a voiceover script, dialogue lines, or video topic first.".to_string();
            return;
        }
        let duration_ms = self.project.active_seq().total_duration_ms().max(8_000);
        let req = AiSubtitleRequest {
            source_media_path: None,
            clip_display_name: self.project.title.clone(),
            timeline_start_ms: 0,
            source_trim_start_ms: 0,
            source_trim_end_ms: duration_ms,
            playback_speed: 1.0,
            timeline_duration_ms: duration_ms,
            script_text: self.ai_sub_script_input.clone(),
            language: self.ai_sub_language.clone(),
            max_words_per_cue: self.ai_sub_max_words,
            style: self.ai_sub_style,
            font_size_px: self.ai_sub_font_size_px.clamp(
                crate::models::SUBTITLE_FONT_SIZE_MIN_PX,
                crate::models::SUBTITLE_FONT_SIZE_MAX_PX,
            ),
            uppercase: self.ai_sub_uppercase,
            include_speaker: self.ai_sub_include_speaker,
            track_index: self.active_subtitle_track,
            replace_layer: self.ai_sub_replace_layer,
            models_dir: self.models_dir().to_string_lossy().to_string(),
            whisper_model_path: None,
            whisper_model_label: String::new(),
        };
        self.ai_sub_busy = true;
        self.ai_sub_last_error = None;
        self.ai_sub_status = format!(
            "Generating timed AI captions on Sub{}…",
            self.active_subtitle_track + 1
        );
        self.status_banner = self.ai_sub_status.clone();
        run_ai_script_to_captions_async(req, self.settings.ai_config.clone(), ffmpeg.sender());
    }

    pub fn trigger_test_ai_provider(&mut self, provider: AiProviderKind, ffmpeg: &FfmpegService) {
        if self.ai_key_test_busy {
            return;
        }
        self.persist_settings();
        self.ai_key_test_busy = true;
        self.ai_key_test_status = Some((
            provider.label().to_string(),
            true,
            "Testing connection…".to_string(),
        ));
        test_ai_provider_key_async(provider, self.settings.ai_config.clone(), ffmpeg.sender());
    }

    pub fn trigger_fetch_provider_models(
        &mut self,
        provider: AiProviderKind,
        ffmpeg: &FfmpegService,
    ) {
        if self.ai_models_fetching {
            return;
        }
        self.persist_settings();
        self.ai_models_fetching = true;
        self.ai_models_fetch_status = Some((
            true,
            format!("Fetching live {} models…", provider.label()),
        ));
        fetch_provider_models_async(provider, self.settings.ai_config.clone(), ffmpeg.sender());
    }

    /// Returns merged model IDs for a cloud provider: live fetched models first, followed by
    /// latest 2026 presets and the currently selected custom model ID (deduplicated).
    pub fn available_models_for(&self, provider: AiProviderKind) -> Vec<String> {
        let mut out: Vec<String> = Vec::new();
        let mut push_unique = |s: &str| {
            let clean = s.trim();
            if !clean.is_empty() && !out.iter().any(|x| x == clean) {
                out.push(clean.to_string());
            }
        };
        if let Some(live) = self.fetched_provider_models.get(&provider) {
            for m in live {
                push_unique(m);
            }
        }
        let (presets, current): (&[&str], &str) = match provider {
            AiProviderKind::Gemini => (GEMINI_MODEL_PRESETS, &self.settings.ai_config.gemini_model),
            AiProviderKind::OpenAi => {
                (OPENAI_CHAT_MODEL_PRESETS, &self.settings.ai_config.openai_model)
            }
            AiProviderKind::Claude => (CLAUDE_MODEL_PRESETS, &self.settings.ai_config.claude_model),
            AiProviderKind::DeepSeek => {
                (DEEPSEEK_MODEL_PRESETS, &self.settings.ai_config.deepseek_model)
            }
            _ => (&[], ""),
        };
        for p in presets {
            push_unique(p);
        }
        push_unique(current);
        out
    }

    /// Returns merged OpenAI speech-to-text models (live fetched + 2026 presets + current custom ID).
    pub fn available_openai_stt_models(&self) -> Vec<String> {
        let mut out: Vec<String> = Vec::new();
        let mut push_unique = |s: &str| {
            let clean = s.trim();
            if !clean.is_empty() && !out.iter().any(|x| x == clean) {
                out.push(clean.to_string());
            }
        };
        for m in &self.fetched_openai_stt_models {
            push_unique(m);
        }
        for p in OPENAI_STT_MODEL_PRESETS {
            push_unique(p);
        }
        push_unique(&self.settings.ai_config.openai_transcribe_model);
        out
    }

    pub fn trigger_ai_translate_captions(&mut self, to_new_layer: bool, ffmpeg: &FfmpegService) {
        if self.ai_sub_busy {
            return;
        }
        let source_track = self.active_subtitle_track;
        let mut source_cues: Vec<SubtitleCue> = self
            .project
            .active_seq()
            .subtitle_cues
            .iter()
            .filter(|c| c.track_index == source_track)
            .cloned()
            .collect();
        if source_cues.is_empty() {
            source_cues = self.project.active_seq().subtitle_cues.clone();
        }
        if source_cues.is_empty() {
            self.ai_sub_status =
                "No subtitles to translate yet. Auto-transcribe or generate captions first."
                    .to_string();
            return;
        }
        let target_track = if to_new_layer {
            let next = (source_track + 1).min(7);
            let seq = self.project.active_seq_mut();
            if seq.subtitle_track_count <= next {
                seq.subtitle_track_count = (next + 1).min(8);
            }
            next
        } else {
            source_track
        };
        self.ai_sub_busy = true;
        self.ai_sub_last_error = None;
        self.ai_sub_status = format!(
            "Translating {} cues to {} on Sub{}…",
            source_cues.len(),
            self.ai_sub_translate_lang,
            target_track + 1
        );
        self.status_banner = self.ai_sub_status.clone();
        run_ai_translate_captions_async(
            source_cues,
            self.ai_sub_translate_lang.clone(),
            target_track,
            true,
            self.ai_sub_style,
            self.settings.ai_config.clone(),
            ffmpeg.sender(),
        );
    }

    pub fn apply_caption_style_preset_to_layer(
        &mut self,
        style: AiCaptionStylePreset,
        track_index: usize,
    ) {
        self.push_undo_snapshot();
        let upper = self.ai_sub_uppercase;
        let target_size = self.ai_sub_font_size_px.clamp(
            crate::models::SUBTITLE_FONT_SIZE_MIN_PX,
            crate::models::SUBTITLE_FONT_SIZE_MAX_PX,
        );
        let mut updated = 0usize;
        for cue in &mut self.project.active_seq_mut().subtitle_cues {
            if cue.track_index == track_index {
                style.apply_to_cue(cue);
                cue.font_size_px = target_size;
                if upper {
                    cue.text = cue.text.to_uppercase();
                }
                updated += 1;
            }
        }
        self.status_banner = format!(
            "Applied '{}' caption style ({:.0}px) to {updated} cue(s) on Sub{}",
            style.label(),
            target_size,
            track_index + 1
        );
        self.ai_sub_status = self.status_banner.clone();
    }

    /// Applies a uniform subtitle font size (clamped to 6..=120px) across either the active
    /// subtitle layer or all subtitle layers in one atomic Undo step.
    pub fn apply_subtitle_size_to_all(&mut self, size_px: f32, active_track_only: bool) {
        let clamped = size_px.clamp(
            crate::models::SUBTITLE_FONT_SIZE_MIN_PX,
            crate::models::SUBTITLE_FONT_SIZE_MAX_PX,
        );
        self.ai_sub_font_size_px = clamped;
        let active_trk = self.active_subtitle_track;
        let count = self
            .project
            .active_seq()
            .subtitle_cues
            .iter()
            .filter(|c| !active_track_only || c.track_index == active_trk)
            .count();
        if count == 0 {
            self.status_banner = format!("Default caption size set to {:.0}px", clamped);
            return;
        }
        self.push_undo_snapshot();
        for cue in &mut self.project.active_seq_mut().subtitle_cues {
            if !active_track_only || cue.track_index == active_trk {
                cue.font_size_px = clamped;
            }
        }
        let scope = if active_track_only {
            format!("Sub{}", active_trk + 1)
        } else {
            "all tracks".to_string()
        };
        let msg = format!(
            "Applied {:.0}px to {count} captions on {scope} (Ctrl+Z to undo)",
            clamped
        );
        self.ai_sub_status = msg.clone();
        self.status_banner = msg;
    }

    /// Applies entrance/exit transition presets, timing, and easing across captions with atomic Undo.
    pub fn apply_subtitle_animation_to_all(
        &mut self,
        entrance: SubtitleTransitionKind,
        exit: SubtitleTransitionKind,
        entrance_ms: u64,
        exit_ms: u64,
        easing: EasingCurve,
        active_track_only: bool,
    ) {
        let active_trk = self.active_subtitle_track;
        let count = self
            .project
            .active_seq()
            .subtitle_cues
            .iter()
            .filter(|c| !active_track_only || c.track_index == active_trk)
            .count();
        if count == 0 {
            return;
        }
        self.push_undo_snapshot();
        for cue in &mut self.project.active_seq_mut().subtitle_cues {
            if !active_track_only || cue.track_index == active_trk {
                cue.entrance_anim = entrance;
                cue.exit_anim = exit;
                cue.entrance_ms = entrance_ms.clamp(100, 1_500);
                cue.exit_ms = exit_ms.clamp(100, 1_500);
                cue.anim_easing = easing;
            }
        }
        let msg = format!(
            "Applied {} / {} animation to {count} captions (Ctrl+Z to undo)",
            entrance.label(),
            exit.label()
        );
        self.ai_sub_status = msg.clone();
        self.status_banner = msg;
    }

    fn ensure_target_video_clip_mut(&mut self) -> Option<&mut VideoClip> {
        if self.selected_video_id().is_some() {
            return self.selected_video_clip_mut();
        }
        self.project.active_seq_mut().video_clips.first_mut()
    }

    pub fn handle_background_events(&mut self, events: Vec<BackgroundEvent>, ffmpeg: &FfmpegService) {
        for ev in events {
            match ev {
                BackgroundEvent::AssetProbed(asset) => {
                    let is_4k = asset.is_high_res_4k();
                    let src_path = asset.file_path.clone();
                    let name = asset.display_name.clone();
                    if !self
                        .project
                        .media_bin
                        .iter()
                        .any(|a| a.file_path == asset.file_path)
                    {
                        self.selected_media_asset_id = Some(asset.id.clone());
                        self.project.media_bin.push(asset);
                    }
                    self.unsaved_changes = true;
                    if is_4k && !self.proxy_generating.contains(&src_path) {
                        self.proxy_generating.insert(src_path.clone());
                        ffmpeg.generate_proxy_720p_async(src_path);
                        self.status_banner = format!(
                            "Imported 4K '{name}' to Media Pool • Building 720p editing proxy…"
                        );
                    } else {
                        self.status_banner = format!("Imported '{name}' to Media Pool");
                    }
                }
                BackgroundEvent::ProxyReady {
                    source_path,
                    proxy_path,
                } => {
                    self.proxy_generating.remove(&source_path);
                    for a in &mut self.project.media_bin {
                        if a.file_path == source_path {
                            a.proxy_file_path = Some(proxy_path.clone());
                        }
                    }
                    for seq in &mut self.project.sequences {
                        for c in &mut seq.video_clips {
                            if c.file_path == source_path {
                                c.proxy_file_path = Some(proxy_path.clone());
                            }
                        }
                    }
                    self.status_banner =
                        "720p editing proxy ready • Smooth preview active, 4K master preserved"
                            .to_string();
                }
                BackgroundEvent::ProxyFailed { source_path } => {
                    self.proxy_generating.remove(&source_path);
                }
                BackgroundEvent::ThumbnailReady {
                    source_path,
                    thumb_path,
                } => {
                    self.thumbnails.mark_ready(&source_path);
                    for a in &mut self.project.media_bin {
                        if a.file_path == source_path {
                            a.thumbnail_path = Some(thumb_path.clone());
                        }
                    }
                    for entry in &mut self.settings.recent_project_entries {
                        if entry.preview_media_path.as_deref() == Some(source_path.as_str()) {
                            entry.thumbnail_path = Some(thumb_path.clone());
                        }
                    }
                }
                BackgroundEvent::ThumbnailFailed { source_path } => {
                    self.thumbnails.mark_failed(&source_path);
                }
                BackgroundEvent::ModelDownloadProgress {
                    model_id,
                    downloaded_bytes,
                    total_bytes,
                } => {
                    self.offline_models
                        .on_progress(model_id, downloaded_bytes, total_bytes);
                }
                BackgroundEvent::ModelDownloadFinished {
                    model_id,
                    path,
                    size_bytes,
                } => {
                    self.offline_models
                        .on_finished(model_id.clone(), PathBuf::from(&path), size_bytes);
                    self.status_banner = format!(
                        "Offline AI model '{model_id}' downloaded ({})",
                        crate::offline_models::format_bytes_human(size_bytes)
                    );
                }
                BackgroundEvent::ModelDownloadFailed { model_id, error } => {
                    let msg = error.clone();
                    self.offline_models.on_failed(model_id.clone(), error);
                    self.status_banner = format!("Offline model '{model_id}': {msg}");
                }
                BackgroundEvent::ScenesDetected {
                    clip_id,
                    cut_times_ms,
                } => {
                    let clip_start = self
                        .project
                        .active_seq()
                        .placed_video_clips()
                        .into_iter()
                        .find(|p| p.clip.id == clip_id)
                        .map(|p| p.start_ms)
                        .unwrap_or(0);
                    let count = cut_times_ms.len();
                    let seq = self.project.active_seq_mut();
                    for (idx, ms) in cut_times_ms.into_iter().take(40).enumerate() {
                        seq.chapter_markers.push(ChapterMarker {
                            id: new_id(),
                            time_ms: clip_start + ms,
                            label: format!("Scene {}", idx + 1),
                        });
                    }
                    self.status_banner = if count == 0 {
                        "Scene detection finished — no hard cuts detected".to_string()
                    } else {
                        format!("Scene detection placed {count} scene cut markers on timeline")
                    };
                }
                BackgroundEvent::SilencesDetected {
                    clip_id,
                    ranges_ms,
                } => {
                    let clip_start = self
                        .project
                        .active_seq()
                        .placed_video_clips()
                        .into_iter()
                        .find(|p| p.clip.id == clip_id)
                        .map(|p| p.start_ms)
                        .unwrap_or(0);
                    let count = ranges_ms.len();
                    let seq = self.project.active_seq_mut();
                    for (idx, (st, en)) in ranges_ms.into_iter().take(30).enumerate() {
                        seq.chapter_markers.push(ChapterMarker {
                            id: new_id(),
                            time_ms: clip_start + st,
                            label: format!("Silence {} ({:.1}s)", idx + 1, (en - st) as f32 / 1000.0),
                        });
                    }
                    self.status_banner = format!(
                        "Silence analysis found {count} dead-space intervals — marked on timeline"
                    );
                }
                BackgroundEvent::LoudnessMeasured { report } => {
                    self.status_banner = format!(
                        "BS.1770 Loudness: {:.1} LUFS • LRA {:.1} LU • Peak {:.1} dBTP",
                        report.integrated_lufs, report.loudness_range_lu, report.true_peak_db
                    );
                    self.loudness_report = report;
                }
                BackgroundEvent::AiCommandResult {
                    prompt: _,
                    summary,
                    actions_json,
                    used_cloud,
                } => {
                    self.ai_busy = false;
                    if let Some(json) = actions_json {
                        if let Ok(actions) = serde_json::from_str::<Vec<AiEditAction>>(&json) {
                            self.apply_ai_actions(actions, ffmpeg);
                        }
                    }
                    self.ai_messages.push(AiChatMessage {
                        is_user: false,
                        text: summary,
                        badge: Some(if used_cloud {
                            "Cloud AI + Editable".to_string()
                        } else {
                            "Local AI Engine".to_string()
                        }),
                    });
                }
                BackgroundEvent::AiSubtitlesProgress { status } => {
                    self.ai_sub_status = status.clone();
                    self.status_banner = status;
                }
                BackgroundEvent::AiSubtitlesReady {
                    cues,
                    track_index,
                    replace_layer,
                    summary,
                    engine_badge,
                } => {
                    self.ai_sub_busy = false;
                    self.ai_sub_last_error = None;
                    self.push_undo_snapshot();
                    let seq = self.project.active_seq_mut();
                    if seq.subtitle_track_count <= track_index {
                        seq.subtitle_track_count = (track_index + 1).min(8);
                    }
                    if replace_layer {
                        seq.subtitle_cues.retain(|c| c.track_index != track_index);
                    }
                    seq.subtitle_cues.extend(cues);
                    seq.subtitle_cues.sort_by_key(|c| c.start_ms);
                    self.active_subtitle_track = track_index;
                    self.ai_sub_status = format!("[{engine_badge}] {summary}");
                    self.status_banner = summary;
                }
                BackgroundEvent::AiSubtitlesFailed { error } => {
                    self.ai_sub_busy = false;
                    self.ai_sub_last_error = Some(error.clone());
                    self.ai_sub_status = format!("Failed: {error}");
                    self.status_banner = format!("AI Subtitles: {error}");
                }
                BackgroundEvent::AiKeyTestResult {
                    provider,
                    ok,
                    message,
                } => {
                    self.ai_key_test_busy = false;
                    self.status_banner = format!("{provider}: {message}");
                    self.ai_key_test_status = Some((provider, ok, message));
                }
                BackgroundEvent::AiModelsFetched {
                    provider,
                    models,
                    stt_models,
                    error,
                } => {
                    self.ai_models_fetching = false;
                    if let Some(err) = error {
                        self.ai_models_fetch_status =
                            Some((false, format!("{} fetch failed: {err}", provider.label())));
                        self.status_banner = format!("{} models fetch failed", provider.label());
                    } else {
                        let count = models.len();
                        let stt_count = stt_models.len();
                        if !models.is_empty() {
                            // If current model is missing from the live account catalog, select best flash/mini model
                            match provider {
                                AiProviderKind::Gemini => {
                                    if !models.iter().any(|m| m == &self.settings.ai_config.gemini_model) {
                                        let pick = models
                                            .iter()
                                            .find(|m| m.contains("flash-lite"))
                                            .or_else(|| models.iter().find(|m| m.contains("flash")))
                                            .unwrap_or(&models[0]);
                                        self.settings.ai_config.gemini_model = pick.clone();
                                        self.persist_settings();
                                    }
                                }
                                AiProviderKind::OpenAi => {
                                    if !models.iter().any(|m| m == &self.settings.ai_config.openai_model) {
                                        let pick = models
                                            .iter()
                                            .find(|m| m.contains("mini"))
                                            .unwrap_or(&models[0]);
                                        self.settings.ai_config.openai_model = pick.clone();
                                        self.persist_settings();
                                    }
                                }
                                AiProviderKind::Claude => {
                                    if !models.iter().any(|m| m == &self.settings.ai_config.claude_model) {
                                        let pick = models
                                            .iter()
                                            .find(|m| m.contains("sonnet"))
                                            .unwrap_or(&models[0]);
                                        self.settings.ai_config.claude_model = pick.clone();
                                        self.persist_settings();
                                    }
                                }
                                AiProviderKind::DeepSeek => {
                                    if !models.iter().any(|m| m == &self.settings.ai_config.deepseek_model) {
                                        self.settings.ai_config.deepseek_model = models[0].clone();
                                        self.persist_settings();
                                    }
                                }
                                _ => {}
                            }
                            self.fetched_provider_models.insert(provider, models);
                        }
                        if !stt_models.is_empty() {
                            if !stt_models
                                .iter()
                                .any(|m| m == &self.settings.ai_config.openai_transcribe_model)
                            {
                                let pick = stt_models
                                    .iter()
                                    .find(|m| m.as_str() == "gpt-transcribe")
                                    .or_else(|| stt_models.iter().find(|m| m.contains("transcribe")))
                                    .unwrap_or(&stt_models[0]);
                                self.settings.ai_config.openai_transcribe_model = pick.clone();
                                self.persist_settings();
                            }
                            self.fetched_openai_stt_models = stt_models;
                        }
                        let summary = if stt_count > 0 {
                            format!(
                                "Loaded {count} live {} models + {stt_count} audio transcription models",
                                provider.label()
                            )
                        } else {
                            format!("Loaded {count} live {} models", provider.label())
                        };
                        self.ai_models_fetch_status = Some((true, summary.clone()));
                        self.ai_sub_last_error = None;
                        self.status_banner = summary;
                    }
                }
                BackgroundEvent::RenderJobProgress {
                    job_id,
                    fraction,
                    status,
                } => {
                    if let Some(j) = self.render_queue.iter_mut().find(|x| x.id == job_id) {
                        j.status = RenderJobStatus::Rendering { fraction, status };
                    }
                }
                BackgroundEvent::RenderJobCompleted {
                    job_id,
                    output_path,
                    verified_bytes,
                } => {
                    if let Some(j) = self.render_queue.iter_mut().find(|x| x.id == job_id) {
                        j.status = RenderJobStatus::Completed { verified_bytes };
                    }
                    self.status_banner = format!(
                        "Validated render saved: {output_path} ({:.2} MB)",
                        verified_bytes as f64 / (1024.0 * 1024.0)
                    );
                    if self.batch_rendering_active {
                        self.start_next_queued_render(ffmpeg);
                    }
                }
                BackgroundEvent::RenderJobFailed { job_id, error } => {
                    if let Some(j) = self.render_queue.iter_mut().find(|x| x.id == job_id) {
                        j.status = if error.contains("cancelled") {
                            RenderJobStatus::Cancelled
                        } else {
                            RenderJobStatus::Failed {
                                error: error.clone(),
                            }
                        };
                    }
                    self.batch_rendering_active = false;
                    self.status_banner = error;
                }
            }
        }
    }

    pub fn relink_missing_asset(&mut self, asset_id: &str, new_path: PathBuf) {
        let new_str = new_path.to_string_lossy().to_string();
        let old_path = self
            .project
            .media_bin
            .iter()
            .find(|a| a.id == asset_id)
            .map(|a| a.file_path.clone());
        let Some(old_str) = old_path else { return };
        self.push_undo_snapshot();
        for a in &mut self.project.media_bin {
            if a.id == asset_id {
                a.file_path = new_str.clone();
            }
        }
        for seq in &mut self.project.sequences {
            for c in &mut seq.video_clips {
                if c.file_path == old_str {
                    c.file_path = new_str.clone();
                }
            }
            for a in &mut seq.audio_clips {
                if a.file_path == old_str {
                    a.file_path = new_str.clone();
                }
            }
        }
        self.status_banner = format!("Relinked media to {new_str}");
    }

    pub fn add_asset_to_video_track(&mut self, asset: &MediaAsset, track_index: usize) {
        self.push_undo_snapshot();
        let has_v1 = self
            .project
            .active_seq()
            .video_clips
            .iter()
            .any(|c| c.track_index == 0);
        let default_scale = if track_index == 0 || !has_v1 { 1.0 } else { 0.65 };
        let start_ms = if track_index == 0 { 0 } else { self.playhead_ms };
        let clip_id = new_id();
        let clip = VideoClip {
            id: clip_id.clone(),
            file_path: asset.file_path.clone(),
            proxy_file_path: asset.proxy_file_path.clone(),
            display_name: asset.display_name.clone(),
            source_duration_ms: asset.duration_ms.max(500),
            trim_start_ms: 0,
            trim_end_ms: asset.duration_ms.max(500),
            track_index,
            start_time_ms: start_ms,
            speed: 1.0,
            volume: 1.0,
            is_muted: self.project.mute_all_imported_videos,
            scale: default_scale,
            opacity: 1.0,
            rotation_deg: 0.0,
            offset_x_norm: 0.5,
            offset_y_norm: 0.5,
            brightness: 0.0,
            contrast: 1.0,
            saturation: 1.0,
            effect_id: None,
            transition_id: None,
            transition_duration_ms: 600,
            chroma_key_enabled: false,
            chroma_key_color_hex: "#00FF00".to_string(),
            chroma_key_similarity: 0.28,
            is_reversed: false,
            flip_h: false,
            flip_v: false,
            is_freeze_frame: asset.kind == MediaKind::Image,
            voice_cleanup: false,
            width: asset.width,
            height: asset.height,
            has_audio_stream: asset.has_audio_stream,
            keyframes: Vec::new(),
            crop_left: 0.0,
            crop_right: 0.0,
            crop_top: 0.0,
            crop_bottom: 0.0,
            anchor_x: 0.5,
            anchor_y: 0.5,
            composite_mode: CompositeMode::Normal,
            stabilize_enabled: false,
            color_graph: ColorGradeGraph::default(),
            vfx_graph: VfxNodeGraph::default(),
            crop_feather: 0.0,
            vignette_amount: 0.0,
            sharpen_amount: 0.0,
            blur_amount: 0.0,
            temperature: 0.0,
            tint: 0.0,
            highlights: 0.0,
            shadows: 0.0,
            chroma_key_blend: 0.12,
            chroma_spill_suppress: false,
            chroma_key_spill: 0.45,
            incoming_transition_id: None,
            incoming_transition_duration_ms: None,
            incoming_transition_curve: None,
            transition_curve: EasingCurve::EaseInOut,
            retime_optical_flow: false,
            effect_intensity: 1.0,
            effect_bypass: false,
            audio_pan: 0.0,
            audio_pitch_semitones: 0.0,
            audio_ducking: false,
        };
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.video_track_count {
            seq.video_track_count = track_index + 1;
        }
        seq.video_clips.push(clip);
        self.selection = Selection::Video(clip_id);
        self.inspector_tab = InspectorTab::Video;
        self.status_banner = format!("Placed '{}' on V{}", asset.display_name, track_index + 1);
    }

    pub fn add_asset_to_audio_track(&mut self, asset: &MediaAsset, track_index: usize) {
        self.push_undo_snapshot();
        let id = new_id();
        let clip = AudioClip {
            id: id.clone(),
            file_path: asset.file_path.clone(),
            display_name: asset.display_name.clone(),
            track_index,
            start_time_ms: self.playhead_ms,
            duration_ms: asset.duration_ms.max(500),
            volume: 1.0,
            is_muted: false,
            fade_in_ms: 0,
            fade_out_ms: 0,
            pan: 0.0,
            pitch_semitones: 0.0,
            fade_curve: EasingCurve::EaseInOut,
            auto_ducking: false,
            eq_bass_db: 0.0,
            eq_mid_db: 0.0,
            eq_treble_db: 0.0,
        };
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.audio_track_count {
            seq.audio_track_count = track_index + 1;
        }
        seq.ensure_audio_channels();
        seq.audio_clips.push(clip);
        self.selection = Selection::Audio(id);
        self.status_banner = format!("Placed '{}' on A{}", asset.display_name, track_index + 1);
    }

    pub fn add_text_overlay(&mut self, text: impl Into<String>) {
        let track = self.outro_target_track;
        self.add_text_overlay_on_track(text, track);
    }

    pub fn add_text_overlay_on_track(&mut self, text: impl Into<String>, track_index: usize) {
        self.push_undo_snapshot();
        let id = new_id();
        let t = TextOverlay {
            id: id.clone(),
            text: text.into(),
            track_index,
            start_time_ms: self.playhead_ms,
            duration_ms: 4_000,
            font_size_px: 44.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.80,
            bold: true,
            background_plate: true,
            motion: OutroMotion::SlideUp,
            text_effect: TextAppearEffect::FadeRise,
            outro: None,
            ..TextOverlay::default()
        };
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.title_track_count {
            seq.title_track_count = track_index + 1;
        }
        seq.text_overlays.push(t);
        self.selection = Selection::Text(id);
        self.right_dock_mode = RightDockMode::Inspector;
        self.status_banner = format!("Added title overlay on T{}", track_index + 1);
    }

    pub fn add_title_preset_overlay(&mut self, preset_idx: usize) {
        self.push_undo_snapshot();
        let track_index = self.outro_target_track;
        let ov = crate::models::build_title_preset_overlay(preset_idx, self.playhead_ms, track_index);
        let id = ov.id.clone();
        let title_name = crate::models::TITLE_PRESET_LABELS
            .get(preset_idx)
            .map(|(n, _)| *n)
            .unwrap_or("Title Preset");
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.title_track_count {
            seq.title_track_count = track_index + 1;
        }
        seq.text_overlays.push(ov);
        self.selection = Selection::Text(id);
        self.right_dock_mode = RightDockMode::Inspector;
        self.status_banner = format!("Added '{}' on T{}", title_name, track_index + 1);
    }

    pub fn delete_text_overlay(&mut self, id: &str) {
        let exists = self
            .project
            .active_seq()
            .text_overlays
            .iter()
            .any(|t| t.id == id);
        if !exists {
            return;
        }
        self.push_undo_snapshot();
        self.project
            .active_seq_mut()
            .text_overlays
            .retain(|t| t.id != id);
        if matches!(&self.selection, Selection::Text(sel_id) if sel_id == id) {
            self.selection = Selection::None;
        }
        self.status_banner = "Deleted title overlay (Ctrl+Z to undo)".to_string();
    }

    pub fn duplicate_text_overlay(&mut self, id: &str) {
        let Some(orig) = self
            .project
            .active_seq()
            .text_overlays
            .iter()
            .find(|t| t.id == id)
            .cloned()
        else {
            return;
        };
        self.push_undo_snapshot();
        let mut dup = orig;
        let new_tid = new_id();
        dup.id = new_tid.clone();
        dup.start_time_ms = dup.start_time_ms.saturating_add(dup.duration_ms.min(500));
        dup.pos_y_norm = (dup.pos_y_norm - 0.06).clamp(0.08, 0.92);
        self.project.active_seq_mut().text_overlays.push(dup);
        self.selection = Selection::Text(new_tid);
        self.right_dock_mode = RightDockMode::Inspector;
        self.status_banner = "Duplicated title overlay".to_string();
    }

    pub fn split_text_overlay_at_playhead(&mut self, id: &str) {
        let Some(idx) = self
            .project
            .active_seq()
            .text_overlays
            .iter()
            .position(|t| t.id == id)
        else {
            return;
        };
        let orig = self.project.active_seq().text_overlays[idx].clone();
        let min_piece = 250u64;
        let end_ms = orig.start_time_ms.saturating_add(orig.duration_ms);
        let split_ms = if self.playhead_ms > orig.start_time_ms + min_piece
            && self.playhead_ms + min_piece < end_ms
        {
            self.playhead_ms
        } else if orig.duration_ms >= min_piece * 2 {
            orig.start_time_ms + orig.duration_ms / 2
        } else {
            self.status_banner = "Title is too short to split".to_string();
            return;
        };
        self.push_undo_snapshot();
        let left_dur = split_ms.saturating_sub(orig.start_time_ms);
        let right_dur = end_ms.saturating_sub(split_ms);
        let mut right = orig.clone();
        let right_id = new_id();
        right.id = right_id.clone();
        right.start_time_ms = split_ms;
        right.duration_ms = right_dur;
        let seq = self.project.active_seq_mut();
        seq.text_overlays[idx].duration_ms = left_dur;
        seq.text_overlays.insert(idx + 1, right);
        self.selection = Selection::Text(right_id);
        self.status_banner = "Split title into two clips".to_string();
    }

    pub fn add_custom_outro(&mut self, at_end: bool) {
        self.push_undo_snapshot();
        let start_ms = if at_end {
            self.project.active_seq().total_duration_ms()
        } else {
            self.playhead_ms
        };
        let dur_ms = (self.outro_draft_duration_secs.clamp(2.0, 20.0) * 1000.0).round() as u64;
        let cfg = self.outro_draft.clone();
        let track_idx = self.outro_target_track;
        let headline = if cfg.channel_name.trim().is_empty() {
            cfg.platform.label().to_string()
        } else {
            cfg.channel_name.trim().to_string()
        };
        let id = new_id();
        let ov = TextOverlay {
            id: id.clone(),
            text: headline.clone(),
            track_index: track_idx,
            start_time_ms: start_ms,
            duration_ms: dur_ms,
            font_size_px: 52.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.5,
            bold: true,
            background_plate: true,
            motion: cfg.motion,
            text_effect: cfg.text_effect,
            outro: Some(cfg.clone()),
            ..TextOverlay::default()
        };
        let seq = self.project.active_seq_mut();
        if track_idx + 1 > seq.title_track_count {
            seq.title_track_count = track_idx + 1;
        }
        seq.text_overlays.push(ov);
        self.playhead_ms = start_ms;
        self.selection = Selection::Text(id);
        self.status_banner = format!(
            "Added {} outro '{}' ({} + {}) on T{}",
            cfg.platform.label(),
            headline,
            cfg.motion.label(),
            cfg.text_effect.label(),
            track_idx + 1
        );
    }

    pub fn drop_outro_template_at_end(&mut self, tpl: &OutroTemplate) {
        self.push_undo_snapshot();
        let end_ms = self.project.active_seq().total_duration_ms();
        let id_head = new_id();
        let id_cta = new_id();
        let seq = self.project.active_seq_mut();
        seq.text_overlays.push(TextOverlay {
            id: id_head.clone(),
            text: tpl.headline.to_string(),
            track_index: 0,
            start_time_ms: end_ms,
            duration_ms: tpl.duration_ms,
            font_size_px: 52.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.42,
            bold: true,
            background_plate: true,
            motion: OutroMotion::SlideUp,
            text_effect: TextAppearEffect::Typewriter,
            outro: None,
            ..TextOverlay::default()
        });
        seq.text_overlays.push(TextOverlay {
            id: id_cta,
            text: tpl.cta_text.to_string(),
            track_index: 0,
            start_time_ms: end_ms,
            duration_ms: tpl.duration_ms,
            font_size_px: 30.0,
            color_hex: tpl.accent_hex.to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.62,
            bold: true,
            background_plate: true,
            motion: OutroMotion::ZoomPop,
            text_effect: TextAppearEffect::WordPop,
            outro: None,
            ..TextOverlay::default()
        });
        self.playhead_ms = end_ms;
        self.selection = Selection::Text(id_head);
        self.status_banner = format!("Dropped '{}' outro at end of timeline", tpl.name);
    }

    pub fn add_chapter_marker(&mut self) {
        self.push_undo_snapshot();
        let count = self.project.active_seq().chapter_markers.len() + 1;
        let t = self.playhead_ms;
        self.project.active_seq_mut().chapter_markers.push(ChapterMarker {
            id: new_id(),
            time_ms: t,
            label: format!("Marker {count}"),
        });
        self.status_banner = format!("Added Marker {count}");
    }

    pub fn add_sequence(&mut self) {
        self.push_undo_snapshot();
        let next_num = self.project.sequences.len() + 1;
        let name = format!("Timeline {next_num}");
        self.project.sequences.push(TimelineSequence::new(&name));
        self.project.active_sequence_index = self.project.sequences.len() - 1;
        self.playhead_ms = 0;
        self.selection = Selection::None;
        self.status_banner = format!("Created sequence '{name}'");
    }

    pub fn add_video_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.video_track_count < 16 {
            seq.video_track_count += 1;
            let n = seq.video_track_count;
            self.status_banner = format!("Added Video Layer V{n}");
        }
    }

    pub fn add_audio_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.audio_track_count < 16 {
            seq.audio_track_count += 1;
            seq.ensure_audio_channels();
            let n = seq.audio_track_count;
            self.status_banner = format!("Added Audio Layer A{n}");
        }
    }

    pub fn add_title_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.title_track_count < 8 {
            seq.title_track_count += 1;
            let n = seq.title_track_count;
            self.outro_target_track = n - 1;
            self.status_banner = format!("Added Title / Outro Layer T{n}");
        }
    }

    pub fn add_subtitle_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.subtitle_track_count < 8 {
            seq.subtitle_track_count += 1;
            let n = seq.subtitle_track_count;
            self.active_subtitle_track = n - 1;
            self.status_banner = format!("Added Subtitle Layer Sub{n}");
        }
    }

    pub fn split_at_time(&mut self, cut_ms: u64) {
        let placed = self.project.active_seq().placed_video_clips();
        let locked = self.project.active_seq().locked_video_tracks.clone();
        let target = match &self.selection {
            Selection::Video(id) => placed
                .iter()
                .find(|p| {
                    &p.clip.id == id
                        && !locked.contains(&p.clip.track_index)
                        && cut_ms > p.start_ms + 120
                        && cut_ms + 120 < p.end_ms
                })
                .cloned(),
            _ => None,
        }
        .or_else(|| {
            placed
                .into_iter()
                .filter(|p| {
                    !locked.contains(&p.clip.track_index)
                        && cut_ms > p.start_ms + 120
                        && cut_ms + 120 < p.end_ms
                })
                .max_by_key(|p| p.clip.track_index)
        });

        let Some(hit) = target else {
            self.status_banner = "Place playhead inside an unlocked clip to split".to_string();
            return;
        };

        self.push_undo_snapshot();
        let local_ms = cut_ms.saturating_sub(hit.start_ms);
        let split_source_offset =
            ((local_ms as f64) * (hit.clip.speed.clamp(0.25, 4.0) as f64)).round() as u64;
        let split_src = (hit.clip.trim_start_ms + split_source_offset).clamp(
            hit.clip.trim_start_ms + 100,
            hit.clip.trim_end_ms.saturating_sub(100),
        );

        let seq = self.project.active_seq_mut();
        if let Some(pos) = seq.video_clips.iter().position(|c| c.id == hit.clip.id) {
            let mut right = seq.video_clips[pos].clone();
            right.id = new_id();
            right.trim_start_ms = split_src;
            if right.track_index > 0 {
                right.start_time_ms = cut_ms;
            }
            right.keyframes.clear();

            seq.video_clips[pos].trim_end_ms = split_src;
            seq.video_clips.insert(pos + 1, right.clone());
            // Keep active mpv tracking anchored to the right half at the cut timestamp so
            // resuming playback glides seamlessly from `split_src` without reloading or jumping to 0.
            if self.active_mpv_clip_id.as_deref() == Some(hit.clip.id.as_str())
                && self.playhead_ms >= cut_ms
            {
                self.active_mpv_clip_id = Some(right.id.clone());
                self.active_mpv_clip_start_ms = cut_ms;
                self.active_mpv_trim_start_ms = split_src;
                self.active_mpv_clip_speed = right.speed.clamp(0.25, 4.0);
            }
            self.selection = Selection::Video(right.id);
            self.status_banner = "Blade cut applied cleanly".to_string();
        }
    }

    pub fn split_at_playhead(&mut self) {
        self.split_at_time(self.playhead_ms);
    }

    /// One-tap Razor All Unlocked Tracks at the current playhead with full Undo support.
    pub fn split_all_tracks_at_playhead(&mut self) {
        let cut_ms = self.playhead_ms;
        let prev_v1_id = self.active_mpv_clip_id.clone();
        self.push_undo_snapshot();
        let (cuts, right_v1_id) = self.project.active_seq_mut().split_all_unlocked_at(cut_ms);
        if cuts == 0 {
            self.undo_stack.pop();
            self.status_banner = "Move playhead inside unlocked clips to cut all tracks".to_string();
            return;
        }
        if let Some(ref rid) = right_v1_id {
            if prev_v1_id.is_some() {
                if let Some(placed) = self
                    .project
                    .active_seq()
                    .placed_video_clips()
                    .into_iter()
                    .find(|p| &p.clip.id == rid)
                {
                    self.active_mpv_clip_id = Some(rid.clone());
                    self.active_mpv_clip_start_ms = placed.start_ms;
                    self.active_mpv_trim_start_ms = placed.clip.trim_start_ms;
                    self.active_mpv_clip_speed = placed.clip.speed.clamp(0.25, 4.0);
                }
            }
            self.selection = Selection::Video(rid.clone());
        }
        self.status_banner = format!(
            "Cut {cuts} unlocked track{} at playhead",
            if cuts == 1 { "" } else { "s" }
        );
    }

    /// One-tap Ripple Trim In (`trim_start = true`) or Trim Out (`trim_start = false`) of the
    /// active V1 clip to the playhead, keeping all unlocked overlays, titles, audio, and captions synced.
    pub fn ripple_trim_v1_to_playhead(&mut self, trim_start: bool) {
        let playhead = self.playhead_ms;
        let placed = self.project.active_seq().placed_video_clips();
        let locked = self.project.active_seq().locked_video_tracks.clone();
        if locked.contains(&0) {
            self.status_banner = "Unlock V1 Video track to trim".to_string();
            return;
        }
        let target = match &self.selection {
            Selection::Video(id) => placed
                .iter()
                .find(|p| p.clip.track_index == 0 && &p.clip.id == id)
                .cloned(),
            _ => None,
        }
        .or_else(|| {
            placed
                .into_iter()
                .find(|p| p.clip.track_index == 0 && playhead >= p.start_ms && playhead <= p.end_ms)
        });

        let Some(hit) = target else {
            self.status_banner = "Place playhead inside a V1 clip to ripple-trim".to_string();
            return;
        };
        if playhead <= hit.start_ms + 150 || playhead >= hit.end_ms.saturating_sub(150) {
            self.status_banner = "Move playhead inside the clip to trim".to_string();
            return;
        }

        self.push_undo_snapshot();
        let sync_on = self.project.ripple_sync_enabled;
        let speed = hit.clip.speed.clamp(0.25, 4.0) as f64;
        let seq = self.project.active_seq_mut();
        let trimmed = if let Some(c) = seq.video_clips.iter_mut().find(|c| c.id == hit.clip.id) {
            if trim_start {
                let cut_dur = playhead.saturating_sub(hit.start_ms);
                let src_delta = ((cut_dur as f64) * speed).round() as u64;
                c.trim_start_ms = c
                    .trim_start_ms
                    .saturating_add(src_delta)
                    .min(c.trim_end_ms.saturating_sub(150));
            } else {
                let cut_dur = hit.end_ms.saturating_sub(playhead);
                let src_delta = ((cut_dur as f64) * speed).round() as u64;
                c.trim_end_ms = c
                    .trim_end_ms
                    .saturating_sub(src_delta)
                    .max(c.trim_start_ms.saturating_add(150));
            }
            true
        } else {
            false
        };
        if trimmed {
            if trim_start {
                if sync_on {
                    seq.apply_v1_ripple_remove(hit.start_ms, playhead);
                }
                self.playhead_ms = hit.start_ms;
                self.status_banner = if sync_on {
                    "Ripple-trimmed In to playhead (synced)".to_string()
                } else {
                    "Trimmed In-point to playhead".to_string()
                };
            } else {
                if sync_on {
                    seq.apply_v1_ripple_remove(playhead, hit.end_ms);
                }
                self.status_banner = if sync_on {
                    "Ripple-trimmed Out to playhead (synced)".to_string()
                } else {
                    "Trimmed Out-point to playhead".to_string()
                };
            }
        }
        self.clamp_playhead();
    }

    pub fn duplicate_selected(&mut self) {
        match self.selection.clone() {
            Selection::Video(id) => {
                let placed = self.project.active_seq().placed_video_clips();
                let placed_hit = placed.into_iter().find(|p| p.clip.id == id);
                if let Some(idx) = self
                    .project
                    .active_seq()
                    .video_clips
                    .iter()
                    .position(|c| c.id == id)
                {
                    self.push_undo_snapshot();
                    let sync_on = self.project.ripple_sync_enabled;
                    let mut dup = self.project.active_seq().video_clips[idx].clone();
                    let dup_dur = dup.duration_ms();
                    let is_v1 = dup.track_index == 0;
                    dup.id = new_id();
                    if !is_v1 {
                        dup.start_time_ms += dup_dur;
                    }
                    let new_sel = dup.id.clone();
                    let seq = self.project.active_seq_mut();
                    seq.video_clips.insert(idx + 1, dup);
                    if is_v1 && sync_on {
                        if let Some(ph) = placed_hit {
                            seq.apply_v1_ripple_delta(ph.end_ms, dup_dur as i64);
                        }
                    }
                    self.selection = Selection::Video(new_sel);
                    self.status_banner = if is_v1 && sync_on {
                        "Duplicated clip & synced downstream tracks".to_string()
                    } else {
                        "Duplicated video clip".to_string()
                    };
                }
            }
            Selection::Text(id) => {
                if let Some(t) = self
                    .project
                    .active_seq()
                    .text_overlays
                    .iter()
                    .find(|x| x.id == id)
                    .cloned()
                {
                    self.push_undo_snapshot();
                    let mut dup = t;
                    dup.id = new_id();
                    dup.start_time_ms += dup.duration_ms;
                    let new_sel = dup.id.clone();
                    self.project.active_seq_mut().text_overlays.push(dup);
                    self.selection = Selection::Text(new_sel);
                }
            }
            Selection::Audio(id) => {
                if let Some(a) = self
                    .project
                    .active_seq()
                    .audio_clips
                    .iter()
                    .find(|x| x.id == id)
                    .cloned()
                {
                    self.push_undo_snapshot();
                    let mut dup = a;
                    dup.id = new_id();
                    dup.start_time_ms += dup.duration_ms;
                    let new_sel = dup.id.clone();
                    self.project.active_seq_mut().audio_clips.push(dup);
                    self.selection = Selection::Audio(new_sel);
                }
            }
            Selection::None => {}
        }
    }

    pub fn delete_selected(&mut self) {
        match self.selection.clone() {
            Selection::Video(id) => {
                let placed_hit = self
                    .project
                    .active_seq()
                    .placed_video_clips()
                    .into_iter()
                    .find(|p| p.clip.id == id);
                if let Some(ref hit) = placed_hit {
                    if self
                        .project
                        .active_seq()
                        .locked_video_tracks
                        .contains(&hit.clip.track_index)
                    {
                        self.status_banner = format!(
                            "Unlock V{} track to delete clip",
                            hit.clip.track_index + 1
                        );
                        return;
                    }
                }
                self.push_undo_snapshot();
                let sync_on = self.project.ripple_sync_enabled;
                let seq = self.project.active_seq_mut();
                seq.video_clips.retain(|c| c.id != id);
                let mut synced = false;
                if sync_on {
                    if let Some(hit) = placed_hit {
                        if hit.clip.track_index == 0 {
                            seq.apply_v1_ripple_remove(hit.start_ms, hit.end_ms);
                            synced = true;
                        }
                    }
                }
                self.selection = Selection::None;
                self.clamp_playhead();
                self.status_banner = if synced {
                    "Ripple-deleted clip & kept tracks in sync".to_string()
                } else {
                    "Deleted video clip".to_string()
                };
            }
            Selection::Text(id) => {
                let locked_t = self.project.active_seq().locked_title_tracks.clone();
                if let Some(t) = self
                    .project
                    .active_seq()
                    .text_overlays
                    .iter()
                    .find(|t| t.id == id)
                {
                    if locked_t.contains(&t.track_index) {
                        self.status_banner =
                            format!("Unlock T{} track to delete title", t.track_index + 1);
                        return;
                    }
                }
                self.push_undo_snapshot();
                self.project.active_seq_mut().text_overlays.retain(|t| t.id != id);
                self.selection = Selection::None;
                self.status_banner = "Deleted title overlay".to_string();
            }
            Selection::Audio(id) => {
                if let Some(ac) = self
                    .project
                    .active_seq()
                    .audio_clips
                    .iter()
                    .find(|a| a.id == id)
                {
                    let is_locked = self
                        .project
                        .active_seq()
                        .audio_channels
                        .get(ac.track_index)
                        .map(|ch| ch.locked)
                        .unwrap_or(false);
                    if is_locked {
                        self.status_banner =
                            format!("Unlock A{} track to delete audio", ac.track_index + 1);
                        return;
                    }
                }
                self.push_undo_snapshot();
                self.project.active_seq_mut().audio_clips.retain(|a| a.id != id);
                self.selection = Selection::None;
                self.status_banner = "Deleted audio clip".to_string();
            }
            Selection::None => {}
        }
    }

    /// Removes all subtitle cues across the active sequence in one click with full Undo support.
    pub fn clear_all_subtitles(&mut self) {
        let count = self.project.active_seq().subtitle_cues.len();
        if count == 0 {
            self.status_banner = "No captions to delete".to_string();
            return;
        }
        self.push_undo_snapshot();
        self.project.active_seq_mut().subtitle_cues.clear();
        self.ai_sub_status = format!("Deleted {count} captions (Ctrl+Z to undo)");
        self.status_banner = format!("Deleted {count} captions (Ctrl+Z to undo)");
    }

    pub fn save_current_grade_as_still(&mut self) {
        let Some(clip) = self
            .selected_video_clip()
            .or_else(|| self.project.active_seq().video_clips.first())
            .cloned()
        else {
            return;
        };
        let label = if self.new_still_name.trim().is_empty() {
            format!("Still {}", self.project.gallery_stills.len() + 1)
        } else {
            self.new_still_name.trim().to_string()
        };
        self.project.gallery_stills.push(GalleryStill {
            id: new_id(),
            name: label.clone(),
            graph: clip.color_graph,
        });
        self.status_banner = format!("Saved Color Gallery Still '{label}'");
    }

    pub fn add_serial_color_node(&mut self) {
        if let Some(c) = self.ensure_target_video_clip_mut() {
            let idx = c.color_graph.nodes.len();
            c.color_graph
                .nodes
                .push(ColorNode::new_corrector(idx, format!("{:02} Serial", idx + 1)));
            self.selected_color_node_idx = idx;
            self.status_banner = format!("Added serial Color Node {:02}", idx + 1);
        }
    }

    pub fn add_or_update_keyframe_at_playhead(&mut self) {
        let Some(clip_id) = self.selected_video_id() else {
            self.status_banner = "Select a video clip first to add a keyframe".to_string();
            return;
        };
        let placed = self
            .project
            .active_seq()
            .placed_video_clips()
            .into_iter()
            .find(|p| p.clip.id == clip_id);
        let Some(p) = placed else { return };
        let local_ms = self
            .playhead_ms
            .saturating_sub(p.start_ms)
            .min(p.clip.duration_ms());
        let eval = evaluate_clip_transform(&p.clip, local_ms);

        self.push_undo_snapshot();
        if let Some(clip) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            if let Some(existing) = clip
                .keyframes
                .iter_mut()
                .find(|k| k.time_offset_ms.abs_diff(local_ms) <= 80)
            {
                existing.scale = eval.scale;
                existing.opacity = eval.opacity;
                existing.rotation_deg = eval.rotation_deg;
                existing.offset_x_norm = eval.offset_x_norm;
                existing.offset_y_norm = eval.offset_y_norm;
                self.selected_kf_id = Some(existing.id.clone());
            } else {
                let kf = TransformKeyframe {
                    id: new_id(),
                    time_offset_ms: local_ms,
                    scale: eval.scale,
                    opacity: eval.opacity,
                    rotation_deg: eval.rotation_deg,
                    offset_x_norm: eval.offset_x_norm,
                    offset_y_norm: eval.offset_y_norm,
                    easing: EasingCurve::EaseInOut,
                    bezier_x1: 0.42,
                    bezier_y1: 0.0,
                    bezier_x2: 0.58,
                    bezier_y2: 1.0,
                };
                self.selected_kf_id = Some(kf.id.clone());
                clip.keyframes.push(kf);
                clip.keyframes.sort_by_key(|k| k.time_offset_ms);
            }
            self.show_keyframe_drawer = true;
            self.status_banner = "Keyframe added at playhead".to_string();
        }
    }

    pub fn set_selected_keyframe_easing(&mut self, easing: EasingCurve) {
        let Some(clip_id) = self.selected_video_id() else { return };
        let clip_start = self
            .project
            .active_seq()
            .placed_video_clips()
            .into_iter()
            .find(|p| p.clip.id == clip_id)
            .map(|p| p.start_ms)
            .unwrap_or(0);
        let local_ms = self.playhead_ms.saturating_sub(clip_start);
        let kf_id_opt = self.selected_kf_id.clone();

        self.push_undo_snapshot();
        if let Some(clip) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            let target_kf = if let Some(ref kid) = kf_id_opt {
                clip.keyframes.iter_mut().find(|k| &k.id == kid)
            } else {
                clip.keyframes
                    .iter_mut()
                    .min_by_key(|k| k.time_offset_ms.abs_diff(local_ms))
            };
            if let Some(kf) = target_kf {
                kf.easing = easing;
                self.selected_kf_id = Some(kf.id.clone());
                self.status_banner = format!("Easing curve set to {}", easing.label());
            }
        }
    }

    pub fn delete_nearest_keyframe_at_playhead(&mut self) {
        let Some(clip_id) = self.selected_video_id() else { return };
        let clip_start = self
            .project
            .active_seq()
            .placed_video_clips()
            .into_iter()
            .find(|p| p.clip.id == clip_id)
            .map(|p| p.start_ms)
            .unwrap_or(0);
        let local_ms = self.playhead_ms.saturating_sub(clip_start);
        let chosen_id = self.selected_kf_id.take().or_else(|| {
            self.selected_video_clip().and_then(|c| {
                c.keyframes
                    .iter()
                    .min_by_key(|k| k.time_offset_ms.abs_diff(local_ms))
                    .map(|k| k.id.clone())
            })
        });
        let Some(kf_id) = chosen_id else { return };
        self.push_undo_snapshot();
        if let Some(clip) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            clip.keyframes.retain(|k| k.id != kf_id);
            self.status_banner = "Deleted keyframe".to_string();
        }
    }

    pub fn placed_start_ms_for_clip(&self, clip_id: &str) -> u64 {
        self.project
            .active_seq()
            .placed_video_clips()
            .into_iter()
            .find(|p| p.clip.id == clip_id)
            .map(|p| p.start_ms)
            .unwrap_or(0)
    }

    pub fn upsert_clip_keyframe_values(
        &mut self,
        clip_id: &str,
        local_ms: u64,
        scale: f32,
        offset_x_norm: f32,
        offset_y_norm: f32,
        rotation_deg: f32,
        opacity: f32,
    ) {
        if let Some(clip) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            let clamped_ms = local_ms.min(clip.duration_ms());
            if let Some(existing) = clip
                .keyframes
                .iter_mut()
                .find(|k| k.time_offset_ms.abs_diff(clamped_ms) <= 60)
            {
                existing.scale = scale;
                existing.offset_x_norm = offset_x_norm;
                existing.offset_y_norm = offset_y_norm;
                existing.rotation_deg = rotation_deg;
                existing.opacity = opacity;
                self.selected_kf_id = Some(existing.id.clone());
            } else {
                let kf = TransformKeyframe {
                    id: new_id(),
                    time_offset_ms: clamped_ms,
                    scale,
                    opacity,
                    rotation_deg,
                    offset_x_norm,
                    offset_y_norm,
                    easing: EasingCurve::EaseInOut,
                    bezier_x1: 0.42,
                    bezier_y1: 0.0,
                    bezier_x2: 0.58,
                    bezier_y2: 1.0,
                };
                self.selected_kf_id = Some(kf.id.clone());
                clip.keyframes.push(kf);
                clip.keyframes.sort_by_key(|k| k.time_offset_ms);
            }
            self.unsaved_changes = true;
        }
    }

    pub fn toggle_clip_keyframe_at_playhead(&mut self, clip_id: &str) {
        let clip_start = self.placed_start_ms_for_clip(clip_id);
        let local_ms = self.playhead_ms.saturating_sub(clip_start);
        let existing_id = self
            .project
            .active_seq()
            .video_clips
            .iter()
            .find(|c| c.id == clip_id)
            .and_then(|c| {
                c.keyframes
                    .iter()
                    .find(|k| k.time_offset_ms.abs_diff(local_ms) <= 60)
                    .map(|k| k.id.clone())
            });
        if let Some(kid) = existing_id {
            self.push_undo_snapshot();
            if let Some(clip) = self
                .project
                .active_seq_mut()
                .video_clips
                .iter_mut()
                .find(|c| c.id == clip_id)
            {
                clip.keyframes.retain(|k| k.id != kid);
                if self.selected_kf_id.as_deref() == Some(kid.as_str()) {
                    self.selected_kf_id = clip.keyframes.first().map(|k| k.id.clone());
                }
                self.status_banner = "Removed keyframe at playhead".to_string();
            }
        } else {
            let eval = self
                .project
                .active_seq()
                .video_clips
                .iter()
                .find(|c| c.id == clip_id)
                .map(|c| evaluate_clip_transform(c, local_ms));
            if let Some(ev) = eval {
                self.push_undo_snapshot();
                self.upsert_clip_keyframe_values(
                    clip_id,
                    local_ms,
                    ev.scale,
                    ev.offset_x_norm,
                    ev.offset_y_norm,
                    ev.rotation_deg,
                    ev.opacity,
                );
                self.status_banner = "Added keyframe at playhead".to_string();
            }
        }
    }

    pub fn jump_to_adjacent_keyframe(&mut self, clip_id: &str, forward: bool) {
        let clip_start = self.placed_start_ms_for_clip(clip_id);
        let local_ms = self.playhead_ms.saturating_sub(clip_start);
        let target = self
            .project
            .active_seq()
            .video_clips
            .iter()
            .find(|c| c.id == clip_id)
            .and_then(|c| {
                let mut sorted: Vec<&TransformKeyframe> = c.keyframes.iter().collect();
                sorted.sort_by_key(|k| k.time_offset_ms);
                if forward {
                    sorted
                        .into_iter()
                        .find(|k| k.time_offset_ms > local_ms.saturating_add(40))
                        .map(|k| (k.id.clone(), k.time_offset_ms))
                } else {
                    sorted
                        .into_iter()
                        .rev()
                        .find(|k| k.time_offset_ms.saturating_add(40) < local_ms)
                        .map(|k| (k.id.clone(), k.time_offset_ms))
                }
            });
        if let Some((kid, offset_ms)) = target {
            self.selected_kf_id = Some(kid);
            self.playhead_ms = clip_start.saturating_add(offset_ms);
            self.is_playing = false;
            self.status_banner = format!("Jumped to keyframe at {:.2}s", offset_ms as f32 / 1000.0);
        }
    }

    pub fn clear_clip_keyframes(&mut self, clip_id: &str) {
        self.push_undo_snapshot();
        if let Some(clip) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            clip.keyframes.clear();
            self.selected_kf_id = None;
            self.status_banner = "Cleared all keyframes on clip".to_string();
        }
    }

    pub fn move_clip_to_overlay_track(&mut self, clip_id: &str) {
        let placed_start = self.placed_start_ms_for_clip(clip_id);
        self.push_undo_snapshot();
        let seq = self.project.active_seq_mut();
        if seq.video_track_count < 2 {
            seq.video_track_count = 2;
        }
        if let Some(clip) = seq.video_clips.iter_mut().find(|c| c.id == clip_id) {
            clip.track_index = 1;
            clip.start_time_ms = placed_start;
            self.status_banner = format!("Moved '{}' to Overlay Track V2", clip.display_name);
        }
    }

    /// Computes live disk usage `(offline_models_bytes, cache_bytes, config_bytes)` for Clean Reset.
    pub fn calculate_app_data_usage_bytes(&self) -> (u64, u64, u64) {
        let models_dir = resolve_models_dir(&self.settings.ai_config.offline_models_dir);
        let models_bytes = dir_size_bytes(&models_dir);

        let cache_dir = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio")
            .map(|d| d.cache_dir().to_path_buf())
            .unwrap_or_else(|| std::env::temp_dir().join("lumacut_cache"));
        let cache_bytes = dir_size_bytes(&cache_dir);

        let cfg_dir = config_dir();
        let config_bytes = dir_size_bytes(&cfg_dir);

        (models_bytes, cache_bytes, config_bytes)
    }

    /// Permanently removes all downloaded AI models, saved API keys/settings, autosave snapshots,
    /// proxy files, and thumbnail caches, resetting LumaCut Studio to a clean factory state.
    pub fn perform_clean_reset(&mut self) {
        let custom_models_dir = resolve_models_dir(&self.settings.ai_config.offline_models_dir);
        let default_models_dir = resolve_models_dir("");

        safe_remove_dir_contents(&custom_models_dir);
        if default_models_dir != custom_models_dir {
            safe_remove_dir_contents(&default_models_dir);
        }

        if let Some(dirs) = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio") {
            safe_remove_dir_contents(dirs.cache_dir());
            safe_remove_dir_contents(dirs.config_dir());
        } else {
            let _ = std::fs::remove_file(settings_file_path());
            let _ = std::fs::remove_file(autosave_file_path());
        }

        // Remove temporary FFmpeg / Whisper scratch artifacts in system temp
        if let Ok(entries) = std::fs::read_dir(std::env::temp_dir()) {
            for entry in entries.flatten() {
                let name = entry.file_name().to_string_lossy().to_ascii_lowercase();
                if name.starts_with("lumacut_") {
                    let p = entry.path();
                    if p.is_dir() {
                        let _ = std::fs::remove_dir_all(&p);
                    } else {
                        let _ = std::fs::remove_file(&p);
                    }
                }
            }
        }

        self.settings = WorkspaceSettings::default();
        self.thumbnails = ThumbnailCache::new();
        self.offline_models = OfflineModelManager::new(&resolve_models_dir(""));
        self.recovery_available = false;
        self.confirm_clean_reset = false;
        self.fetched_provider_models.clear();
        self.fetched_openai_stt_models.clear();
        self.ai_key_test_status = None;
        self.ai_models_fetch_status = None;
        self.status_banner =
            "Clean Reset complete — all AI models, API keys, settings, and caches deleted."
                .to_string();
    }

    pub fn selected_video_id(&self) -> Option<String> {
        match &self.selection {
            Selection::Video(id) => Some(id.clone()),
            _ => None,
        }
    }

    pub fn selected_video_clip(&self) -> Option<&VideoClip> {
        let id = self.selected_video_id()?;
        self.project.active_seq().video_clips.iter().find(|c| c.id == id)
    }

    pub fn selected_video_clip_mut(&mut self) -> Option<&mut VideoClip> {
        let id = self.selected_video_id()?;
        self.project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == id)
    }

    /// Sets or clears a clip's outgoing transition with undo snapshot and unsaved tracking.
    pub fn set_clip_outgoing_transition(&mut self, clip_id: &str, transition_id: Option<String>) {
        self.push_undo_snapshot();
        if let Some(c) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            c.transition_id = transition_id.clone();
            self.unsaved_changes = true;
            self.status_banner = match transition_id {
                Some(ref id) => {
                    let name = crate::catalog::find_transition(Some(id.as_str()))
                        .map(|t| t.name)
                        .unwrap_or("Transition");
                    format!("Applied outgoing '{}' transition to '{}'", name, c.display_name)
                }
                None => format!("Cleared outgoing transition on '{}'", c.display_name),
            };
        }
    }

    /// Sets or clears a clip's incoming (start-of-clip) transition with undo snapshot.
    pub fn set_clip_incoming_transition(&mut self, clip_id: &str, transition_id: Option<String>) {
        self.push_undo_snapshot();
        if let Some(c) = self
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        {
            c.incoming_transition_id = transition_id.clone();
            self.unsaved_changes = true;
            self.status_banner = match transition_id {
                Some(ref id) => {
                    let name = crate::catalog::find_transition(Some(id.as_str()))
                        .map(|t| t.name)
                        .unwrap_or("Transition");
                    format!("Applied incoming '{}' transition to '{}'", name, c.display_name)
                }
                None => format!("Cleared incoming transition on '{}'", c.display_name),
            };
        }
    }

    /// Applies one transition, duration, and easing curve to every V1 seam cut with single-step undo.
    pub fn apply_transition_to_all_v1_cuts(
        &mut self,
        transition_id: &str,
        duration_ms: u64,
        curve: EasingCurve,
    ) {
        let v1_ids: Vec<String> = self
            .project
            .active_seq()
            .video_clips
            .iter()
            .filter(|c| c.track_index == 0)
            .map(|c| c.id.clone())
            .collect();
        if v1_ids.len() < 2 {
            self.status_banner = "Add at least 2 clips on V1 to apply transitions across cuts".to_string();
            return;
        }
        self.push_undo_snapshot();
        let seam_count = v1_ids.len() - 1;
        let seam_ids: HashSet<String> = v1_ids.into_iter().take(seam_count).collect();
        let clamped_dur = duration_ms.clamp(200, 3_000);
        for c in &mut self.project.active_seq_mut().video_clips {
            if c.track_index == 0 && seam_ids.contains(&c.id) {
                c.transition_id = Some(transition_id.to_string());
                c.transition_duration_ms = clamped_dur;
                c.transition_curve = curve;
            }
        }
        self.unsaved_changes = true;
        let name = crate::catalog::find_transition(Some(transition_id))
            .map(|t| t.name)
            .unwrap_or("Transition");
        self.status_banner = format!("Applied '{name}' ({:.2}s) to all {seam_count} V1 cuts", clamped_dur as f32 / 1000.0);
    }

    /// Clears all outgoing and incoming transitions across V1 with single-step undo.
    pub fn clear_all_v1_transitions(&mut self) {
        self.push_undo_snapshot();
        for c in &mut self.project.active_seq_mut().video_clips {
            if c.track_index == 0 {
                c.transition_id = None;
                c.incoming_transition_id = None;
            }
        }
        self.unsaved_changes = true;
        self.status_banner = "Cleared all V1 transitions (hard cuts restored)".to_string();
    }

    pub fn clamp_playhead(&mut self) {
        let max_ms = self.project.active_seq().total_duration_ms();
        if self.playhead_ms > max_ms {
            self.playhead_ms = max_ms;
        }
    }

    pub fn scrub_to(&mut self, raw_ms: u64, allow_snap: bool, mpv: Option<&mut MpvGpuPlayer>) {
        self.is_playing = false;
        self.shuttle_rate = 1.0;
        self.playback_governor.on_paused();
        let max_ms = self.project.active_seq().total_duration_ms();
        let mut target = raw_ms.min(max_ms);
        self.snap_guide_label = None;

        if allow_snap && self.project.magnetic_snap_enabled {
            let threshold_ms = ((10.0 / self.dp_per_second.max(8.0)) * 1000.0).round() as u64;
            let mut boundaries = Vec::<u64>::new();
            for p in self.project.active_seq().placed_video_clips() {
                boundaries.push(p.start_ms);
                boundaries.push(p.end_ms);
            }
            for m in &self.project.active_seq().chapter_markers {
                boundaries.push(m.time_ms);
            }
            if let Some(best) = boundaries
                .into_iter()
                .min_by_key(|&b| b.abs_diff(target))
            {
                if best.abs_diff(target) <= threshold_ms.max(40) {
                    target = best;
                    self.snap_guide_label = Some("Snapped".to_string());
                }
            }
        }

        self.playhead_ms = target.min(max_ms);
        if let Some(player) = mpv {
            player.set_preview_scale(1.0);
            player.set_paused(true);
            self.sync_mpv_to_playhead(player, true);
        }
    }

    pub fn toggle_play_pause(&mut self, mpv: Option<&mut MpvGpuPlayer>) {
        let max_ms = self.project.active_seq().total_duration_ms();
        if max_ms == 0 {
            self.status_banner = "Add a clip from Media Pool to play".to_string();
            return;
        }
        if self.is_playing {
            self.is_playing = false;
            self.shuttle_rate = 1.0;
            self.playback_governor.on_paused();
            if let Some(player) = mpv {
                player.set_preview_scale(1.0);
                player.set_paused(true);
                self.sync_mpv_to_playhead(player, false);
            }
        } else {
            if self.playhead_ms >= max_ms.saturating_sub(40) {
                self.playhead_ms = 0;
            }
            self.is_playing = true;
            self.last_wall_tick = Instant::now();
            if let Some(player) = mpv {
                self.sync_mpv_to_playhead(player, true);
                player.set_paused(false);
            }
        }
    }

    /// Processes a fresh telemetry sample from `libmpv` and returns a source clip path
    /// that should have a background 720p editing proxy generated automatically.
    pub fn update_playback_governor(
        &mut self,
        player: &mut MpvGpuPlayer,
        recent_drops: i64,
        ffmpeg_available: bool,
    ) -> Option<String> {
        let (target_scale, wants_proxy) = self.playback_governor.on_telemetry_sample(
            self.is_playing,
            recent_drops,
            player.telemetry.render_ms,
        );
        player.set_preview_scale(target_scale);
        if !wants_proxy || !ffmpeg_available {
            return None;
        }
        let active_id = self.active_mpv_clip_id.as_deref()?;
        let clip = self
            .project
            .active_seq()
            .video_clips
            .iter()
            .find(|c| c.id == active_id)?;
        if clip.proxy_file_path.is_some() || self.proxy_generating.contains(&clip.file_path) {
            return None;
        }
        if !self.playback_governor.mark_auto_proxy_requested(&clip.file_path) {
            return None;
        }
        // Automatically enable proxy playback when lag triggers auto-proxy generation.
        self.settings.use_proxies_for_preview = true;
        self.proxy_generating.insert(clip.file_path.clone());
        self.status_banner = format!(
            "Adaptive smoothing active ({}% preview) • Building 720p proxy for '{}'…",
            (target_scale * 100.0).round() as u32,
            clip.display_name
        );
        Some(clip.file_path.clone())
    }

    pub fn tick_playback(&mut self, mpv: Option<&mut MpvGpuPlayer>) {
        let now = Instant::now();
        let dt_ms = now.duration_since(self.last_wall_tick).as_millis().min(100) as u64;
        self.last_wall_tick = now;

        let total_ms = self.project.active_seq().total_duration_ms();
        if !self.is_playing {
            if let Some(player) = mpv {
                let sampled = player.time_pos_seconds();
                self.sync_mpv_to_playhead_inner(player, false, sampled);
            }
            return;
        }
        if total_ms == 0 {
            self.is_playing = false;
            self.playback_governor.on_paused();
            return;
        }

        // Single synchronous libmpv clock read per frame (eliminates double lock contention).
        let sampled_mpv_secs = mpv.as_ref().and_then(|player| player.time_pos_seconds());
        let mut advanced_from_mpv = false;
        let past_grace = self.last_mpv_load_wall.elapsed().as_millis() >= 260
            && self.last_seek_wall.elapsed().as_millis() >= 180;
        if let Some(ref player) = mpv {
            if past_grace
                && self.active_mpv_clip_id.is_some()
                && !player.is_paused
                && (self.shuttle_rate - 1.0).abs() < 0.05
            {
                if let Some(mpv_sec) = sampled_mpv_secs {
                    let mpv_ms = (mpv_sec * 1000.0).round() as u64;
                    if mpv_ms >= self.active_mpv_trim_start_ms {
                        let speed = self.active_mpv_clip_speed.clamp(0.25, 4.0) as f64;
                        let local =
                            (((mpv_ms - self.active_mpv_trim_start_ms) as f64) / speed).round()
                                as u64;
                        let candidate = self.active_mpv_clip_start_ms + local;
                        let behind = self.playhead_ms.saturating_sub(candidate);
                        let ahead = candidate.saturating_sub(self.playhead_ms);
                        if behind <= 280 && ahead < 2_000 {
                            self.playhead_ms = candidate.min(total_ms);
                            advanced_from_mpv = true;
                        }
                    }
                }
            }
        }

        if !advanced_from_mpv {
            let delta = ((dt_ms as f32) * self.shuttle_rate).round() as i64;
            let next = (self.playhead_ms as i64 + delta).clamp(0, total_ms as i64) as u64;
            self.playhead_ms = next;
        }

        if self.playhead_ms >= total_ms && self.shuttle_rate > 0.0 {
            self.playhead_ms = total_ms;
            self.is_playing = false;
            self.shuttle_rate = 1.0;
            self.playback_governor.on_paused();
            if let Some(player) = mpv {
                player.set_preview_scale(1.0);
                player.set_paused(true);
                self.sync_mpv_to_playhead_inner(player, false, sampled_mpv_secs);
            }
            return;
        }
        if self.playhead_ms == 0 && self.shuttle_rate < 0.0 {
            self.is_playing = false;
            self.shuttle_rate = 1.0;
            self.playback_governor.on_paused();
            if let Some(player) = mpv {
                player.set_preview_scale(1.0);
                player.set_paused(true);
                self.sync_mpv_to_playhead_inner(player, false, sampled_mpv_secs);
            }
            return;
        }

        if let Some(player) = mpv {
            self.sync_mpv_to_playhead_inner(player, false, sampled_mpv_secs);
        }
    }

    pub fn sync_mpv_to_playhead(&mut self, player: &mut MpvGpuPlayer, force_seek: bool) {
        let sampled = player.time_pos_seconds();
        self.sync_mpv_to_playhead_inner(player, force_seek, sampled);
    }

    fn sync_mpv_to_playhead_inner(
        &mut self,
        player: &mut MpvGpuPlayer,
        force_seek: bool,
        current_mpv_secs: Option<f64>,
    ) {
        player.settle_pending_seek(current_mpv_secs);
        let hit = self.project.active_seq().topmost_video_at(self.playhead_ms);
        let Some(placed) = hit else {
            if self.active_mpv_clip_id.is_some() {
                player.stop_playback();
                self.active_mpv_clip_id = None;
                self.last_vf_fingerprint = None;
                self.last_vf_chain.clear();
            }
            return;
        };

        let clip = &placed.clip;
        let path = clip
            .playable_path(self.settings.use_proxies_for_preview)
            .to_string();
        let using_proxy = clip
            .proxy_file_path
            .as_deref()
            .map(|p| p == path.as_str())
            .unwrap_or(false);
        let clip_speed = clip.speed.clamp(0.25, 4.0);
        let local_ms = self.playhead_ms.saturating_sub(placed.start_ms);
        let src_offset_ms = clip.trim_start_ms
            + ((local_ms as f64) * (clip_speed as f64)).round() as u64;
        let src_secs = (src_offset_ms.min(clip.trim_end_ms) as f64) / 1000.0;

        let same_file = player.loaded_path.as_deref() == Some(path.as_str());
        let same_clip = self.active_mpv_clip_id.as_deref() == Some(clip.id.as_str());
        let allow_drift_seek = self.last_mpv_load_wall.elapsed().as_millis() >= 1_200
            && self.last_seek_wall.elapsed().as_millis() >= 1_800;

        let action = plan_clip_playback_action(
            same_file,
            same_clip,
            self.is_playing,
            force_seek,
            allow_drift_seek,
            current_mpv_secs,
            src_secs,
        );

        if !same_clip {
            self.playback_governor.on_clip_change();
        }

        // Always keep active clip clock metadata aligned to the current placed clip
        self.active_mpv_clip_id = Some(clip.id.clone());
        self.active_mpv_clip_start_ms = placed.start_ms;
        self.active_mpv_trim_start_ms = clip.trim_start_ms;
        self.active_mpv_clip_speed = clip_speed;

        match action {
            ClipPlaybackAction::LoadFile(target_secs) => {
                player.load_file(&path, target_secs, !self.is_playing);
                self.last_mpv_load_wall = Instant::now();
                self.last_seek_wall = Instant::now();
                self.last_vf_fingerprint = None;
            }
            ClipPlaybackAction::SeekOnly(target_secs) => {
                if !same_clip || !force_seek || self.last_seek_wall.elapsed().as_millis() >= 25 {
                    player.seek_seconds(target_secs, !self.is_playing || !same_clip);
                    self.last_seek_wall = Instant::now();
                }
            }
            ClipPlaybackAction::KeepPlaying => {}
        }

        // Dual-mode playback quality: lightweight GPU-native FX while playing (zero CPU lavfi stalls),
        // full WYSIWYG FX/color/VFX node graph whenever paused or scrubbing.
        let fx_light_mode = self.is_playing && self.preview_effect_id.is_none();
        let vf_fp = clip_vf_fingerprint(clip, self.preview_effect_id.as_deref(), fx_light_mode);
        if self.last_vf_fingerprint != Some(vf_fp) {
            self.last_vf_chain =
                compile_live_vf_chain(clip, self.preview_effect_id.as_deref(), fx_light_mode);
            self.last_vf_fingerprint = Some(vf_fp);
        }

        let eval = evaluate_clip_transform(clip, local_ms);
        let seq = self.project.active_seq();
        let master_lin = 10.0_f32.powf(seq.master_gain_db.clamp(-48.0, 12.0) / 20.0);
        let ch0_lin = seq
            .audio_channels
            .first()
            .map(|c| {
                if c.muted {
                    0.0
                } else {
                    10.0_f32.powf(c.gain_db.clamp(-48.0, 12.0) / 20.0)
                }
            })
            .unwrap_or(1.0);

        player.set_playback_mode_flags(fx_light_mode, using_proxy);
        let visuals = MpvVisualParams {
            speed: (clip.speed * self.shuttle_rate.abs()).clamp(0.25, 4.0),
            muted: self.project.mute_all_imported_videos || clip.is_muted || seq.master_muted,
            volume_pct: (clip.volume * ch0_lin * master_lin * 100.0).clamp(0.0, 150.0),
            rotation_deg: eval.rotation_deg.round() as i32,
            brightness: (clip.brightness * 100.0).round() as i32,
            contrast: ((clip.contrast - 1.0) * 100.0).round() as i32,
            saturation: ((clip.saturation - 1.0) * 100.0).round() as i32,
            vf_chain: self.last_vf_chain.clone(),
        };
        player.apply_visuals(visuals);
        player.set_paused(!self.is_playing);
    }
}

fn scan_vst3_directories() -> Vec<String> {
    let mut found = Vec::new();
    let dirs = [
        PathBuf::from(r"C:\Program Files\Common Files\VST3"),
        PathBuf::from("/usr/lib/vst3"),
        PathBuf::from("/Library/Audio/Plug-Ins/VST3"),
    ];
    for dir in dirs {
        if let Ok(entries) = std::fs::read_dir(dir) {
            for e in entries.flatten() {
                let name = e.file_name().to_string_lossy().to_string();
                if name.to_ascii_lowercase().ends_with(".vst3") {
                    found.push(name);
                }
            }
        }
    }
    found.sort();
    found
}

fn config_dir() -> PathBuf {
    if let Some(dirs) = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio") {
        let dir = dirs.config_dir().to_path_buf();
        let _ = std::fs::create_dir_all(&dir);
        dir
    } else {
        PathBuf::from(".")
    }
}

fn settings_file_path() -> PathBuf {
    config_dir().join("workspace_settings.json")
}

fn autosave_file_path() -> PathBuf {
    config_dir().join("autosave_recovery.lumacut.json")
}

fn load_workspace_settings() -> WorkspaceSettings {
    let p = settings_file_path();
    std::fs::read_to_string(p)
        .ok()
        .and_then(|s| serde_json::from_str(&s).ok())
        .unwrap_or_default()
}

fn save_workspace_settings(settings: &WorkspaceSettings) {
    let p = settings_file_path();
    if let Ok(json) = serde_json::to_string_pretty(settings) {
        let _ = std::fs::write(p, json);
    }
}

fn dir_size_bytes(path: &std::path::Path) -> u64 {
    if !path.exists() {
        return 0;
    }
    let mut total = 0u64;
    let Ok(entries) = std::fs::read_dir(path) else {
        return path.metadata().map(|m| m.len()).unwrap_or(0);
    };
    for entry in entries.flatten() {
        let p = entry.path();
        if p.is_dir() {
            total = total.saturating_add(dir_size_bytes(&p));
        } else if let Ok(meta) = p.metadata() {
            total = total.saturating_add(meta.len());
        }
    }
    total
}

fn safe_remove_dir_contents(path: &std::path::Path) {
    // Guard against empty paths or filesystem roots (e.g. C:\ or /)
    if path.as_os_str().is_empty() || path.parent().is_none() || !path.exists() {
        return;
    }
    if let Ok(entries) = std::fs::read_dir(path) {
        for entry in entries.flatten() {
            let p = entry.path();
            if p.is_dir() {
                let _ = std::fs::remove_dir_all(&p);
            } else {
                let _ = std::fs::remove_file(&p);
            }
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub enum ClipPlaybackAction {
    KeepPlaying,
    SeekOnly(f64),
    LoadFile(f64),
}

pub fn plan_clip_playback_action(
    same_file: bool,
    same_clip: bool,
    is_playing: bool,
    force_seek: bool,
    allow_drift_seek: bool,
    current_mpv_secs: Option<f64>,
    target_secs: f64,
) -> ClipPlaybackAction {
    let target = target_secs.max(0.0);
    if !same_file {
        return ClipPlaybackAction::LoadFile(target);
    }
    if !same_clip {
        // Continuous cut boundary inside the same source file: let decoder keep flowing with zero seek/reload
        if is_playing {
            if let Some(cur) = current_mpv_secs {
                if (cur - target).abs() <= 0.28 {
                    return ClipPlaybackAction::KeepPlaying;
                }
            }
        }
        return ClipPlaybackAction::SeekOnly(target);
    }
    if force_seek {
        return ClipPlaybackAction::SeekOnly(target);
    }
    if is_playing && allow_drift_seek {
        if let Some(cur) = current_mpv_secs {
            if (cur - target).abs() > 1.25 {
                return ClipPlaybackAction::SeekOnly(target);
            }
        }
    }
    ClipPlaybackAction::KeepPlaying
}

/// Adaptive playback quality & lag-recovery governor.
/// Keeps full 100% WYSIWYG FX/resolution when paused, and during active playback steps down
/// preview FBO scale (`1.0 -> 0.75 -> 0.5`) and requests a 720p proxy on sustained frame drops.
#[derive(Debug, Clone)]
pub struct AdaptivePlaybackGovernor {
    pub preview_scale: f32,
    smooth_windows: u32,
    drop_windows: u32,
    last_scale_change: Instant,
    auto_proxied_paths: HashSet<String>,
}

impl Default for AdaptivePlaybackGovernor {
    fn default() -> Self {
        Self::new()
    }
}

impl AdaptivePlaybackGovernor {
    pub fn new() -> Self {
        Self {
            preview_scale: 1.0,
            smooth_windows: 0,
            drop_windows: 0,
            last_scale_change: Instant::now(),
            auto_proxied_paths: HashSet::new(),
        }
    }

    pub fn on_paused(&mut self) {
        self.preview_scale = 1.0;
        self.smooth_windows = 0;
        self.drop_windows = 0;
    }

    pub fn on_clip_change(&mut self) {
        self.smooth_windows = 0;
        self.drop_windows = 0;
    }

    pub fn mark_auto_proxy_requested(&mut self, source_path: &str) -> bool {
        self.auto_proxied_paths.insert(source_path.to_string())
    }

    /// Evaluates one ~250ms telemetry window. Returns `(target_preview_scale, should_request_proxy)`.
    pub fn on_telemetry_sample(
        &mut self,
        is_playing: bool,
        recent_drops: i64,
        render_ms: f64,
    ) -> (f32, bool) {
        if !is_playing {
            self.on_paused();
            return (1.0, false);
        }
        let lagging = recent_drops >= 2 || render_ms >= 24.0;
        let smooth = recent_drops == 0 && render_ms < 14.0;
        let elapsed_ms = self.last_scale_change.elapsed().as_millis();

        if lagging {
            self.drop_windows = self.drop_windows.saturating_add(1);
            self.smooth_windows = 0;
            if self.drop_windows >= 2 && elapsed_ms >= 600 {
                let next_scale = if self.preview_scale > 0.80 {
                    0.75
                } else {
                    0.5
                };
                self.preview_scale = next_scale;
                self.drop_windows = 0;
                self.last_scale_change = Instant::now();
                return (self.preview_scale, true);
            }
            return (self.preview_scale, false);
        }

        if smooth {
            self.smooth_windows = self.smooth_windows.saturating_add(1);
            self.drop_windows = 0;
            if self.smooth_windows >= 16 && self.preview_scale < 0.99 && elapsed_ms >= 2_000 {
                let next_scale = if self.preview_scale < 0.70 {
                    0.75
                } else {
                    1.0
                };
                self.preview_scale = next_scale;
                self.smooth_windows = 0;
                self.last_scale_change = Instant::now();
            }
        } else {
            self.drop_windows = 0;
            self.smooth_windows = 0;
        }
        (self.preview_scale, false)
    }

    #[cfg(test)]
    fn force_cooldown_elapsed(&mut self, ago: std::time::Duration) {
        if let Some(t) = Instant::now().checked_sub(ago) {
            self.last_scale_change = t;
        }
    }
}

/// Computes a fast stack-only fingerprint of clip visual filter inputs so unchanged clips
/// never reallocate or rebuild `lavfi` strings on every frame.
fn clip_vf_fingerprint(
    clip: &VideoClip,
    preview_effect_id: Option<&str>,
    light_mode: bool,
) -> u64 {
    use std::collections::hash_map::DefaultHasher;
    use std::hash::{Hash, Hasher};
    let mut h = DefaultHasher::new();
    clip.id.hash(&mut h);
    light_mode.hash(&mut h);
    clip.flip_h.hash(&mut h);
    clip.flip_v.hash(&mut h);
    if !light_mode {
        preview_effect_id.hash(&mut h);
        clip.effect_bypass.hash(&mut h);
        clip.effect_id.hash(&mut h);
        clip.chroma_key_enabled.hash(&mut h);
        clip.chroma_key_color_hex.hash(&mut h);
        clip.chroma_key_similarity.to_bits().hash(&mut h);
        clip.chroma_key_blend.to_bits().hash(&mut h);
        clip.chroma_spill_suppress.hash(&mut h);
        clip.chroma_key_spill.to_bits().hash(&mut h);
        clip.sharpen_amount.to_bits().hash(&mut h);
        clip.blur_amount.to_bits().hash(&mut h);
        clip.vignette_amount.to_bits().hash(&mut h);
        clip.temperature.to_bits().hash(&mut h);
        clip.tint.to_bits().hash(&mut h);
        clip.color_graph.bypass_all.hash(&mut h);
        clip.color_graph.compare_split.hash(&mut h);
        clip.color_graph.nodes.len().hash(&mut h);
        for n in &clip.color_graph.nodes {
            n.enabled.hash(&mut h);
            n.exposure.to_bits().hash(&mut h);
            n.contrast.to_bits().hash(&mut h);
            n.saturation.to_bits().hash(&mut h);
            n.temperature.to_bits().hash(&mut h);
            n.tint.to_bits().hash(&mut h);
            n.shadows.to_bits().hash(&mut h);
            n.highlights.to_bits().hash(&mut h);
            n.vibrance.to_bits().hash(&mut h);
            n.dehaze.to_bits().hash(&mut h);
            n.clarity.to_bits().hash(&mut h);
            n.vignette_strength.to_bits().hash(&mut h);
            n.split_shadow_hue.to_bits().hash(&mut h);
            n.split_shadow_amt.to_bits().hash(&mut h);
            n.split_highlight_hue.to_bits().hash(&mut h);
            n.split_highlight_amt.to_bits().hash(&mut h);
            std::mem::discriminant(&n.window_shape).hash(&mut h);
            n.window_feather.to_bits().hash(&mut h);
            n.window_invert.hash(&mut h);
            n.lut_path.hash(&mut h);
            n.lut_strength.to_bits().hash(&mut h);
            for v in n.lift_rgb {
                v.to_bits().hash(&mut h);
            }
            for v in n.gamma_rgb {
                v.to_bits().hash(&mut h);
            }
            for v in n.gain_rgb {
                v.to_bits().hash(&mut h);
            }
            for v in n.offset_rgb {
                v.to_bits().hash(&mut h);
            }
            for v in n.master_curve {
                v.to_bits().hash(&mut h);
            }
            for band in n.hsl_bands {
                for v in band {
                    v.to_bits().hash(&mut h);
                }
            }
        }
        clip.vfx_graph.nodes.len().hash(&mut h);
        clip.vfx_graph.connections.len().hash(&mut h);
        for n in &clip.vfx_graph.nodes {
            n.enabled.hash(&mut h);
            n.amount.to_bits().hash(&mut h);
            n.secondary.to_bits().hash(&mut h);
            n.text_param.hash(&mut h);
        }
    }
    h.finish()
}

/// Builds the live `libmpv` video filter chain.
/// When `light_mode` is true (active playback), skips heavy CPU-bound `lavfi` filters so frames
/// stay smooth while GPU-native brightness/contrast/saturation/rotation/speed remain active.
pub fn compile_live_vf_chain(
    clip: &VideoClip,
    preview_effect_id: Option<&str>,
    light_mode: bool,
) -> String {
    let mut vf_parts = Vec::<String>::new();
    if clip.flip_h {
        vf_parts.push("hflip".to_string());
    }
    if clip.flip_v {
        vf_parts.push("vflip".to_string());
    }
    if light_mode {
        return vf_parts.join(",");
    }
    if let Some(ck_vf) = clip.build_chroma_key_vf() {
        vf_parts.push(format!("lavfi=[{ck_vf}]"));
    }
    if let Some(fx_id) = preview_effect_id {
        if let Some(fx) = find_effect(Some(fx_id)) {
            vf_parts.push(format!("lavfi=[{}]", fx.ffmpeg_vf));
        }
    } else if !clip.effect_bypass {
        if let Some(fx) = find_effect(clip.effect_id.as_deref()) {
            vf_parts.push(format!("lavfi=[{}]", fx.ffmpeg_vf));
        }
    }
    if clip.sharpen_amount > 0.03 {
        let amt = (clip.sharpen_amount * 2.2).clamp(0.1, 2.5);
        vf_parts.push(format!("lavfi=[unsharp=5:5:{amt:.2}:5:5:0.0]"));
    }
    if clip.blur_amount > 0.03 {
        let sigma = (clip.blur_amount * 14.0).clamp(0.4, 16.0);
        vf_parts.push(format!("lavfi=[gblur=sigma={sigma:.2}]"));
    }
    if clip.vignette_amount > 0.03 {
        let ang = (0.3 + clip.vignette_amount * 1.1).clamp(0.25, 1.45);
        vf_parts.push(format!("lavfi=[vignette=angle={ang:.2}]"));
    }
    if clip.temperature.abs() > 0.03 || clip.tint.abs() > 0.03 {
        let rs = (clip.temperature * 0.14).clamp(-0.6, 0.6);
        let bs = (-clip.temperature * 0.14).clamp(-0.6, 0.6);
        let gm = (-clip.tint * 0.14).clamp(-0.6, 0.6);
        vf_parts.push(format!(
            "lavfi=[colorbalance=rs={rs:.3}:bs={bs:.3}:gm={gm:.3}]"
        ));
    }
    // Live Color Grading Node Graph preview (unless Before/After Compare Split is toggled)
    if !clip.color_graph.compare_split {
        let color_vf = clip.color_graph.compile_vf();
        if !color_vf.is_empty() {
            vf_parts.push(format!("lavfi=[{}]", color_vf.join(",")));
        }
    }
    // Live Fusion VFX Node Graph preview
    let vfx_vf = clip.vfx_graph.compile_vf();
    if !vfx_vf.is_empty() {
        vf_parts.push(format!("lavfi=[{}]", vfx_vf.join(",")));
    }
    vf_parts.join(",")
}

#[cfg(test)]
mod playback_sync_tests {
    use super::*;

    #[test]
    fn continuous_same_file_cut_keeps_playing_without_reload_or_seek() {
        let action = plan_clip_playback_action(
            true,
            false,
            true,
            false,
            true,
            Some(5.02),
            5.0,
        );
        assert_eq!(action, ClipPlaybackAction::KeepPlaying);
    }

    #[test]
    fn non_contiguous_same_file_cut_seeks_directly_to_target_without_reload() {
        let action = plan_clip_playback_action(
            true,
            false,
            true,
            false,
            true,
            Some(4.95),
            12.5,
        );
        assert_eq!(action, ClipPlaybackAction::SeekOnly(12.5));
    }

    #[test]
    fn different_file_loads_at_exact_trim_offset() {
        let action = plan_clip_playback_action(
            false,
            false,
            true,
            false,
            true,
            Some(5.0),
            8.25,
        );
        assert_eq!(action, ClipPlaybackAction::LoadFile(8.25));
    }

    #[test]
    fn excessive_drift_triggers_seek_while_small_jitter_keeps_playing() {
        assert_eq!(
            plan_clip_playback_action(true, true, true, false, true, Some(3.9), 3.0),
            ClipPlaybackAction::KeepPlaying
        );
        assert_eq!(
            plan_clip_playback_action(true, true, true, false, true, Some(4.5), 3.0),
            ClipPlaybackAction::SeekOnly(3.0)
        );
    }

    #[test]
    fn adaptive_governor_scales_down_on_drops_and_restores_on_pause() {
        let mut gov = AdaptivePlaybackGovernor::new();
        gov.force_cooldown_elapsed(std::time::Duration::from_secs(2));

        // First lagging sample does not immediately thrash resolution
        let (s1, p1) = gov.on_telemetry_sample(true, 4, 28.0);
        assert_eq!(s1, 1.0);
        assert!(!p1);

        // Second sustained lagging sample steps to 75% and requests auto-proxy
        let (s2, p2) = gov.on_telemetry_sample(true, 5, 30.0);
        assert!((s2 - 0.75).abs() < 0.01);
        assert!(p2);

        // Auto-proxy request dedupes per source path
        assert!(gov.mark_auto_proxy_requested("clip_4k.mp4"));
        assert!(!gov.mark_auto_proxy_requested("clip_4k.mp4"));

        // Further lag after cooldown steps down to 50%
        gov.force_cooldown_elapsed(std::time::Duration::from_secs(2));
        gov.on_telemetry_sample(true, 3, 26.0);
        let (s3, p3) = gov.on_telemetry_sample(true, 3, 26.0);
        assert!((s3 - 0.5).abs() < 0.01);
        assert!(p3);

        // Pausing immediately restores crisp 100% full-resolution inspection
        let (s_paused, p_paused) = gov.on_telemetry_sample(false, 0, 0.0);
        assert_eq!(s_paused, 1.0);
        assert!(!p_paused);
    }

    #[test]
    fn light_fx_mode_skips_cpu_lavfi_while_keeping_flip_and_full_mode_preserves_all() {
        let clip = VideoClip {
            id: "test_clip".to_string(),
            file_path: "sample.mp4".to_string(),
            proxy_file_path: None,
            display_name: "Sample".to_string(),
            source_duration_ms: 5_000,
            trim_start_ms: 0,
            trim_end_ms: 5_000,
            track_index: 0,
            start_time_ms: 0,
            speed: 1.0,
            volume: 1.0,
            is_muted: false,
            scale: 1.0,
            opacity: 1.0,
            rotation_deg: 0.0,
            offset_x_norm: 0.5,
            offset_y_norm: 0.5,
            brightness: 0.0,
            contrast: 1.0,
            saturation: 1.0,
            effect_id: None,
            transition_id: None,
            transition_duration_ms: 600,
            chroma_key_enabled: false,
            chroma_key_color_hex: "#00FF00".to_string(),
            chroma_key_similarity: 0.28,
            is_reversed: false,
            flip_h: true,
            flip_v: false,
            is_freeze_frame: false,
            voice_cleanup: false,
            width: 1920,
            height: 1080,
            has_audio_stream: true,
            keyframes: Vec::new(),
            crop_left: 0.0,
            crop_right: 0.0,
            crop_top: 0.0,
            crop_bottom: 0.0,
            anchor_x: 0.5,
            anchor_y: 0.5,
            composite_mode: CompositeMode::Normal,
            stabilize_enabled: false,
            color_graph: ColorGradeGraph::default(),
            vfx_graph: VfxNodeGraph::default(),
            crop_feather: 0.0,
            vignette_amount: 0.5,
            sharpen_amount: 0.4,
            blur_amount: 0.6,
            temperature: 0.0,
            tint: 0.0,
            highlights: 0.0,
            shadows: 0.0,
            chroma_key_blend: 0.12,
            chroma_spill_suppress: false,
            chroma_key_spill: 0.45,
            incoming_transition_id: None,
            incoming_transition_duration_ms: None,
            incoming_transition_curve: None,
            transition_curve: EasingCurve::EaseInOut,
            retime_optical_flow: false,
            effect_intensity: 1.0,
            effect_bypass: false,
            audio_pan: 0.0,
            audio_pitch_semitones: 0.0,
            audio_ducking: false,
        };

        let light = compile_live_vf_chain(&clip, None, true);
        assert_eq!(light, "hflip");
        assert!(!light.contains("lavfi"));

        let full = compile_live_vf_chain(&clip, None, false);
        assert!(full.contains("hflip"));
        assert!(full.contains("gblur"));
        assert!(full.contains("vignette"));
        assert!(full.contains("unsharp"));
    }
}


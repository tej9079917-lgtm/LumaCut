use crate::ai_assistant::{run_ai_prompt_async, AiChatMessage, AiEditAction};
use crate::catalog::{default_export_presets, find_effect, OutroTemplate};
use crate::ffmpeg_engine::{BackgroundEvent, FfmpegService, LoudnessReport};
use crate::models::{
    evaluate_clip_transform, new_id, ActiveWorkspace, AspectRatio, AudioClip, ChapterMarker,
    ColorGradeGraph, ColorNode, ColorSpace, CompositeMode, ContainerFormat, EasingCurve, EditTool,
    EncoderMode, ExportPreset, GalleryStill, KeyframeProperty, MediaAsset, MediaKind,
    PerformanceMode, ProjectDocument, RenderJob, RenderJobStatus, RenderRangeMode, SubtitleCue,
    TextOverlay, TimelineSequence, TransformKeyframe, VfxNodeGraph, VfxNodeKind, VideoClip,
    VideoCodec, WorkspaceSettings,
};
use lumacut_mpv::{MpvGpuPlayer, MpvVisualParams};
use std::collections::HashSet;
use std::path::PathBuf;
use std::time::Instant;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LibraryTab {
    Media,
    Audio,
    Text,
    Transitions,
    Effects,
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

    // Playback & timeline navigation
    pub playhead_ms: u64,
    pub is_playing: bool,
    pub shuttle_rate: f32,
    pub dp_per_second: f32,
    pub show_keyframe_drawer: bool,
    pub selected_kf_property: KeyframeProperty,
    pub selected_kf_id: Option<String>,
    pub snap_guide_label: Option<String>,

    // Media Workspace state
    pub selected_bin_folder: String, // "all", "4k", "proxies", "video", "audio", "images", "duplicates", or folder id
    pub media_search: String,
    pub selected_media_asset_id: Option<String>,
    pub new_bin_name: String,
    pub new_tag_input: String,

    // Edit Workspace library & inspector
    pub library_tab: LibraryTab,
    pub transition_category: String,
    pub effect_category: String,
    pub search_query: String,
    pub inspector_tab: InspectorTab,
    pub selection: Selection,

    // Color Workspace state
    pub selected_color_node_idx: usize,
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

    // AI Creative Assistant state
    pub ai_prompt_input: String,
    pub ai_busy: bool,
    pub ai_messages: Vec<AiChatMessage>,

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
    last_wall_tick: Instant,
    last_seek_wall: Instant,
}

impl LumaCutState {
    pub fn new() -> Self {
        let settings = load_workspace_settings();
        let default_dir = directories::UserDirs::new()
            .and_then(|u| u.video_dir().map(|p| p.to_path_buf()))
            .unwrap_or_else(|| PathBuf::from("."));
        let recovery_available = autosave_file_path().exists();
        let vst3_list = scan_vst3_directories();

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
            show_toolbox: true,
            show_settings_modal: false,
            playhead_ms: 0,
            is_playing: false,
            shuttle_rate: 1.0,
            dp_per_second: 64.0,
            show_keyframe_drawer: false,
            selected_kf_property: KeyframeProperty::Scale,
            selected_kf_id: None,
            snap_guide_label: None,
            selected_bin_folder: "all".to_string(),
            media_search: String::new(),
            selected_media_asset_id: None,
            new_bin_name: String::new(),
            new_tag_input: String::new(),
            library_tab: LibraryTab::Transitions,
            transition_category: "All".to_string(),
            effect_category: "All".to_string(),
            search_query: String::new(),
            inspector_tab: InspectorTab::Video,
            selection: Selection::None,
            selected_color_node_idx: 0,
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
            ai_prompt_input: String::new(),
            ai_busy: false,
            ai_messages: vec![AiChatMessage {
                is_user: false,
                text: "Ask me to grade footage, detect scenes, remove silences, build a vertical 9:16 Reel, clean dialogue audio, or generate subtitles. Every AI edit is non-destructive and undoable.".to_string(),
                badge: Some("Local + BYOK".to_string()),
            }],
            status_banner: "LumaCut Studio Ready • Direct3D 11 / Vulkan GPU".to_string(),
            proxy_generating: HashSet::new(),
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
            last_autosave: Instant::now(),
            active_mpv_clip_id: None,
            active_mpv_clip_start_ms: 0,
            active_mpv_trim_start_ms: 0,
            last_wall_tick: Instant::now(),
            last_seek_wall: Instant::now(),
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

    pub fn new_project(&mut self, aspect: AspectRatio) {
        self.is_playing = false;
        self.project = ProjectDocument {
            aspect_ratio: aspect,
            ..ProjectDocument::default()
        };
        self.playhead_ms = 0;
        self.selection = Selection::None;
        self.project_file_path = None;
        self.unsaved_changes = false;
        self.show_welcome_hub = false;
        self.active_workspace = ActiveWorkspace::Edit;
        self.undo_stack.clear();
        self.redo_stack.clear();
        self.active_mpv_clip_id = None;
        self.status_banner = format!("Created new {} project", aspect.label());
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
                let path_s = path.to_string_lossy().to_string();
                self.settings.recent_projects.retain(|p| p != &path_s);
                self.settings.recent_projects.insert(0, path_s);
                self.settings.recent_projects.truncate(12);
                save_workspace_settings(&self.settings);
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
                let path_s = path.to_string_lossy().to_string();
                self.settings.recent_projects.retain(|p| p != &path_s);
                self.settings.recent_projects.insert(0, path_s);
                self.settings.recent_projects.truncate(12);
                save_workspace_settings(&self.settings);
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
                                speaker: "Speaker 1".to_string(),
                                language: "en".to_string(),
                                font_size_px: 34.0,
                                color_hex: "#FFFFFF".to_string(),
                                background_plate: true,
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
        self.push_undo_snapshot();
        let id = new_id();
        let t = TextOverlay {
            id: id.clone(),
            text: text.into(),
            start_time_ms: self.playhead_ms,
            duration_ms: 4_000,
            font_size_px: 44.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.80,
            bold: true,
            background_plate: true,
        };
        self.project.active_seq_mut().text_overlays.push(t);
        self.selection = Selection::Text(id);
        self.status_banner = "Added title overlay on T1".to_string();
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
            start_time_ms: end_ms,
            duration_ms: tpl.duration_ms,
            font_size_px: 52.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.42,
            bold: true,
            background_plate: true,
        });
        seq.text_overlays.push(TextOverlay {
            id: id_cta,
            text: tpl.cta_text.to_string(),
            start_time_ms: end_ms,
            duration_ms: tpl.duration_ms,
            font_size_px: 30.0,
            color_hex: tpl.accent_hex.to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.62,
            bold: true,
            background_plate: true,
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
            self.status_banner = format!("Added Video Track V{n}");
        }
    }

    pub fn add_audio_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.audio_track_count < 16 {
            seq.audio_track_count += 1;
            seq.ensure_audio_channels();
            let n = seq.audio_track_count;
            self.status_banner = format!("Added Audio Track A{n}");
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
            self.selection = Selection::Video(right.id);
            self.status_banner = "Blade cut applied cleanly".to_string();
        }
    }

    pub fn split_at_playhead(&mut self) {
        self.split_at_time(self.playhead_ms);
    }

    pub fn duplicate_selected(&mut self) {
        match self.selection.clone() {
            Selection::Video(id) => {
                if let Some(idx) = self
                    .project
                    .active_seq()
                    .video_clips
                    .iter()
                    .position(|c| c.id == id)
                {
                    self.push_undo_snapshot();
                    let mut dup = self.project.active_seq().video_clips[idx].clone();
                    dup.id = new_id();
                    if dup.track_index > 0 {
                        dup.start_time_ms += dup.duration_ms();
                    }
                    let new_sel = dup.id.clone();
                    self.project.active_seq_mut().video_clips.insert(idx + 1, dup);
                    self.selection = Selection::Video(new_sel);
                    self.status_banner = "Duplicated video clip".to_string();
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
                self.push_undo_snapshot();
                self.project.active_seq_mut().video_clips.retain(|c| c.id != id);
                self.selection = Selection::None;
                self.clamp_playhead();
                self.status_banner = "Deleted video clip".to_string();
            }
            Selection::Text(id) => {
                self.push_undo_snapshot();
                self.project.active_seq_mut().text_overlays.retain(|t| t.id != id);
                self.selection = Selection::None;
                self.status_banner = "Deleted title overlay".to_string();
            }
            Selection::Audio(id) => {
                self.push_undo_snapshot();
                self.project.active_seq_mut().audio_clips.retain(|a| a.id != id);
                self.selection = Selection::None;
                self.status_banner = "Deleted audio clip".to_string();
            }
            Selection::None => {}
        }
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

    pub fn clamp_playhead(&mut self) {
        let max_ms = self.project.active_seq().total_duration_ms();
        if self.playhead_ms > max_ms {
            self.playhead_ms = max_ms;
        }
    }

    pub fn scrub_to(&mut self, raw_ms: u64, allow_snap: bool, mpv: Option<&mut MpvGpuPlayer>) {
        self.is_playing = false;
        self.shuttle_rate = 1.0;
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
            if let Some(player) = mpv {
                player.set_paused(true);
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

    pub fn tick_playback(&mut self, mpv: Option<&mut MpvGpuPlayer>) {
        let now = Instant::now();
        let dt_ms = now.duration_since(self.last_wall_tick).as_millis().min(100) as u64;
        self.last_wall_tick = now;

        let total_ms = self.project.active_seq().total_duration_ms();
        if !self.is_playing {
            if let Some(player) = mpv {
                self.sync_mpv_to_playhead(player, false);
            }
            return;
        }
        if total_ms == 0 {
            self.is_playing = false;
            return;
        }

        let mut advanced_from_mpv = false;
        if let Some(ref player) = mpv {
            if self.active_mpv_clip_id.is_some()
                && !player.is_paused
                && (self.shuttle_rate - 1.0).abs() < 0.05
            {
                if let Some(mpv_sec) = player.time_pos_seconds() {
                    let mpv_ms = (mpv_sec * 1000.0).round() as u64;
                    if mpv_ms >= self.active_mpv_trim_start_ms {
                        let local = mpv_ms - self.active_mpv_trim_start_ms;
                        let candidate = self.active_mpv_clip_start_ms + local;
                        if candidate >= self.playhead_ms
                            && candidate.saturating_sub(self.playhead_ms) < 2_500
                        {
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
            if let Some(player) = mpv {
                player.set_paused(true);
            }
            return;
        }
        if self.playhead_ms == 0 && self.shuttle_rate < 0.0 {
            self.is_playing = false;
            self.shuttle_rate = 1.0;
            if let Some(player) = mpv {
                player.set_paused(true);
            }
            return;
        }

        if let Some(player) = mpv {
            self.sync_mpv_to_playhead(player, false);
        }
    }

    pub fn sync_mpv_to_playhead(&mut self, player: &mut MpvGpuPlayer, force_seek: bool) {
        let hit = self.project.active_seq().topmost_video_at(self.playhead_ms);
        let Some(placed) = hit else {
            if self.active_mpv_clip_id.is_some() {
                player.stop_playback();
                self.active_mpv_clip_id = None;
            }
            return;
        };

        let clip = &placed.clip;
        let path = clip
            .playable_path(self.settings.use_proxies_for_preview)
            .to_string();
        let local_ms = self.playhead_ms.saturating_sub(placed.start_ms);
        let src_offset_ms = clip.trim_start_ms
            + ((local_ms as f64) * (clip.speed.clamp(0.25, 4.0) as f64)).round() as u64;
        let src_secs = (src_offset_ms.min(clip.trim_end_ms) as f64) / 1000.0;

        let switched_clip = self.active_mpv_clip_id.as_deref() != Some(clip.id.as_str())
            || player.loaded_path.as_deref() != Some(path.as_str());

        if switched_clip {
            self.active_mpv_clip_id = Some(clip.id.clone());
            self.active_mpv_clip_start_ms = placed.start_ms;
            self.active_mpv_trim_start_ms = clip.trim_start_ms;
            player.load_file(&path, src_secs, !self.is_playing);
            self.last_seek_wall = Instant::now();
        } else if force_seek && self.last_seek_wall.elapsed().as_millis() >= 25 {
            player.seek_seconds(src_secs, !self.is_playing);
            self.last_seek_wall = Instant::now();
        }

        let eval = evaluate_clip_transform(clip, local_ms);
        let mut vf_parts = Vec::<String>::new();
        if clip.flip_h {
            vf_parts.push("hflip".to_string());
        }
        if clip.flip_v {
            vf_parts.push("vflip".to_string());
        }
        if let Some(fx) = find_effect(clip.effect_id.as_deref()) {
            vf_parts.push(format!("lavfi=[{}]", fx.ffmpeg_vf));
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

        let visuals = MpvVisualParams {
            speed: (clip.speed * self.shuttle_rate.abs()).clamp(0.25, 4.0),
            muted: self.project.mute_all_imported_videos || clip.is_muted || seq.master_muted,
            volume_pct: (clip.volume * ch0_lin * master_lin * 100.0).clamp(0.0, 150.0),
            rotation_deg: eval.rotation_deg.round() as i32,
            brightness: (clip.brightness * 100.0).round() as i32,
            contrast: ((clip.contrast - 1.0) * 100.0).round() as i32,
            saturation: ((clip.saturation - 1.0) * 100.0).round() as i32,
            vf_chain: vf_parts.join(","),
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

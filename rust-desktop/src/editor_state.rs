use crate::catalog::{default_export_presets, find_effect, OutroTemplate};
use crate::ffmpeg_engine::{BackgroundEvent, FfmpegService};
use crate::models::{
    evaluate_clip_transform, new_id, AspectRatio, AudioClip, ChapterMarker, EasingCurve,
    ExportPreset, KeyframeProperty, MediaAsset, MediaKind, ProjectDocument, TextOverlay,
    TimelineSequence, TransformKeyframe, VideoClip, VideoCodec, WorkspaceSettings,
};
use crate::mpv_engine::{MpvGpuPlayer, MpvVisualParams};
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
    Clip,
    BrandOutro,
    FxAndSfx,
    AudioPro,
    LocalAi,
}

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Selection {
    None,
    Video(String),
    Text(String),
    Audio(String),
}

#[derive(Debug, Clone)]
pub enum ExportUiStatus {
    Idle,
    Running { fraction: f32, message: String },
    Done { output_path: String },
    Error { message: String },
}

pub struct LumaCutState {
    pub project: ProjectDocument,
    pub settings: WorkspaceSettings,
    pub project_file_path: Option<PathBuf>,
    pub unsaved_changes: bool,
    pub show_welcome_hub: bool,

    // Playback & timeline navigation
    pub playhead_ms: u64,
    pub is_playing: bool,
    pub shuttle_rate: f32,
    pub dp_per_second: f32,
    pub show_audio_meter: bool,
    pub show_keyframe_drawer: bool,
    pub selected_kf_property: KeyframeProperty,
    pub selected_kf_id: Option<String>,
    pub snap_guide_label: Option<String>,

    // UI selection & tabs
    pub library_tab: LibraryTab,
    pub transition_category: String,
    pub effect_category: String,
    pub search_query: String,
    pub inspector_tab: InspectorTab,
    pub selection: Selection,

    // Modals & status
    pub show_export_modal: bool,
    pub show_settings_modal: bool,
    pub selected_export_preset_id: String,
    pub new_preset_name: String,
    pub new_preset_w: u32,
    pub new_preset_h: u32,
    pub new_preset_fps: u32,
    pub new_preset_codec: VideoCodec,
    pub export_status: ExportUiStatus,
    pub status_banner: String,

    // Background proxy tracking
    pub proxy_generating: HashSet<String>,

    // Undo / Redo snapshots
    undo_stack: Vec<ProjectDocument>,
    redo_stack: Vec<ProjectDocument>,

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
        Self {
            project: ProjectDocument::default(),
            settings,
            project_file_path: None,
            unsaved_changes: false,
            show_welcome_hub: true,
            playhead_ms: 0,
            is_playing: false,
            shuttle_rate: 1.0,
            dp_per_second: 64.0,
            show_audio_meter: true,
            show_keyframe_drawer: false,
            selected_kf_property: KeyframeProperty::Scale,
            selected_kf_id: None,
            snap_guide_label: None,
            library_tab: LibraryTab::Media,
            transition_category: "All".to_string(),
            effect_category: "All".to_string(),
            search_query: String::new(),
            inspector_tab: InspectorTab::Clip,
            selection: Selection::None,
            show_export_modal: false,
            show_settings_modal: false,
            selected_export_preset_id: "preset_yt_1080".to_string(),
            new_preset_name: "Custom 1080p".to_string(),
            new_preset_w: 1920,
            new_preset_h: 1080,
            new_preset_fps: 60,
            new_preset_codec: VideoCodec::H264,
            export_status: ExportUiStatus::Idle,
            status_banner: "100% Local Rust Studio • GPU libmpv Ready".to_string(),
            proxy_generating: HashSet::new(),
            undo_stack: Vec::new(),
            redo_stack: Vec::new(),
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

    pub fn all_export_presets(&self) -> Vec<ExportPreset> {
        let mut all = default_export_presets();
        all.extend(self.settings.custom_presets.clone());
        all
    }

    pub fn active_export_preset(&self) -> ExportPreset {
        let all = self.all_export_presets();
        all.iter()
            .find(|p| p.id == self.selected_export_preset_id)
            .cloned()
            .unwrap_or_else(|| all[0].clone())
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
            width: self.new_preset_w.clamp(320, 7680),
            height: self.new_preset_h.clamp(240, 4320),
            fps: self.new_preset_fps.clamp(24, 60),
            codec: self.new_preset_codec,
            bitrate_kbps: if self.new_preset_h >= 2160 { 36_000 } else { 14_000 },
            is_custom: true,
        };
        self.settings.custom_presets.push(preset);
        self.selected_export_preset_id = id;
        save_workspace_settings(&self.settings);
        self.status_banner = format!("Saved export preset '{}'", self.new_preset_name.trim());
    }

    pub fn delete_custom_export_preset(&mut self, id: &str) {
        self.settings.custom_presets.retain(|p| p.id != id);
        save_workspace_settings(&self.settings);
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
            Ok(doc) => {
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
                self.settings.recent_projects.truncate(8);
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
                self.settings.recent_projects.truncate(8);
                save_workspace_settings(&self.settings);
                self.status_banner = format!("Saved project to {}", path.display());
            }
            Err(e) => {
                self.status_banner = format!("Save failed: {e}");
            }
        }
    }

    pub fn handle_background_events(&mut self, events: Vec<BackgroundEvent>, ffmpeg: &FfmpegService) {
        for ev in events {
            match ev {
                BackgroundEvent::AssetProbed(asset) => {
                    let is_4k = asset.is_high_res_4k();
                    let src_path = asset.file_path.clone();
                    let name = asset.display_name.clone();
                    if !self.project.media_bin.iter().any(|a| a.file_path == asset.file_path) {
                        self.project.media_bin.push(asset);
                    }
                    self.unsaved_changes = true;
                    if is_4k && !self.proxy_generating.contains(&src_path) {
                        self.proxy_generating.insert(src_path.clone());
                        ffmpeg.generate_proxy_720p_async(src_path);
                        self.status_banner =
                            format!("Imported 4K '{name}' to Media Bin • Building 720p editing proxy…");
                    } else {
                        self.status_banner =
                            format!("Imported '{name}' to Media Bin • Click +V1/+V2/+A1 to add to timeline");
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
                        "720p editing proxy ready • Smooth preview active, 4K export preserved".to_string();
                }
                BackgroundEvent::ProxyFailed { source_path } => {
                    self.proxy_generating.remove(&source_path);
                }
                BackgroundEvent::ExportProgress { fraction, status } => {
                    self.export_status = ExportUiStatus::Running {
                        fraction,
                        message: status,
                    };
                }
                BackgroundEvent::ExportFinished { output_path } => {
                    self.export_status = ExportUiStatus::Done {
                        output_path: output_path.clone(),
                    };
                    self.status_banner = format!("Export complete: {output_path}");
                }
                BackgroundEvent::ExportFailed { error } => {
                    self.export_status = ExportUiStatus::Error {
                        message: error.clone(),
                    };
                    self.status_banner = error;
                }
            }
        }
    }

    /// Manually adds a Media Bin video/image asset to any chosen video track (V1, V2, V3...)
    /// Dead-centered (`0.5, 0.5`) with full scale on empty V1/V2 or clean 65% PiP when V1 has media.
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
        };
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.video_track_count {
            seq.video_track_count = track_index + 1;
        }
        seq.video_clips.push(clip);
        self.selection = Selection::Video(clip_id);
        self.inspector_tab = InspectorTab::Clip;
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
        };
        let seq = self.project.active_seq_mut();
        if track_index + 1 > seq.audio_track_count {
            seq.audio_track_count = track_index + 1;
        }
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
            label: format!("Chapter {count}"),
        });
        self.status_banner = format!("Added Chapter {count} marker");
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
        if seq.video_track_count < 8 {
            seq.video_track_count += 1;
            let n = seq.video_track_count;
            self.status_banner = format!("Added Video Layer V{n}");
        }
    }

    pub fn add_audio_track_layer(&mut self) {
        let seq = self.project.active_seq_mut();
        if seq.audio_track_count < 8 {
            seq.audio_track_count += 1;
            let n = seq.audio_track_count;
            self.status_banner = format!("Added Audio Track A{n}");
        }
    }

    /// Splits the selected video clip (or any video clip under the fixed center cutting cursor) at `playhead_ms`.
    pub fn split_at_playhead(&mut self) {
        let ph = self.playhead_ms;
        let placed = self.project.active_seq().placed_video_clips();
        let target = match &self.selection {
            Selection::Video(id) => placed
                .iter()
                .find(|p| &p.clip.id == id && ph > p.start_ms + 120 && ph + 120 < p.end_ms)
                .cloned(),
            _ => None,
        }
        .or_else(|| {
            placed
                .into_iter()
                .filter(|p| ph > p.start_ms + 120 && ph + 120 < p.end_ms)
                .max_by_key(|p| p.clip.track_index)
        });

        let Some(hit) = target else {
            self.status_banner = "Move the center cursor inside a clip to split".to_string();
            return;
        };

        self.push_undo_snapshot();
        let local_ms = ph.saturating_sub(hit.start_ms);
        let split_source_offset =
            ((local_ms as f64) * (hit.clip.speed.clamp(0.25, 4.0) as f64)).round() as u64;
        let split_src = (hit.clip.trim_start_ms + split_source_offset)
            .clamp(hit.clip.trim_start_ms + 100, hit.clip.trim_end_ms.saturating_sub(100));

        let seq = self.project.active_seq_mut();
        if let Some(pos) = seq.video_clips.iter().position(|c| c.id == hit.clip.id) {
            let mut right = seq.video_clips[pos].clone();
            right.id = new_id();
            right.trim_start_ms = split_src;
            if right.track_index > 0 {
                right.start_time_ms = ph;
            }
            right.keyframes.clear();

            seq.video_clips[pos].trim_end_ms = split_src;
            seq.video_clips.insert(pos + 1, right.clone());
            self.selection = Selection::Video(right.id);
            self.status_banner = "Split clip cleanly at center cursor".to_string();
        }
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

    /// Scrubs cleanly to `raw_ms` clamped to `0..=total_duration_ms`.
    /// NEVER wraps or snaps back to 0 when reaching the end of the timeline!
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
            self.status_banner = "Add a clip from Media Bin to play".to_string();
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

    /// Called once per frame on the UI thread to keep `libmpv`'s hardware clock & GPU preview
    /// locked cleanly to the multi-track timeline without ever freezing or jumping to 0 at the end.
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

        // Prefer libmpv's hardware WASAPI audio clock when actively playing a clip at +1x!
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
                        if candidate >= self.playhead_ms && candidate.saturating_sub(self.playhead_ms) < 2_500 {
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

        // Park cleanly at the end of the timeline — NEVER snap back to 0!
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
        let path = clip.playable_path(self.settings.use_proxies_for_preview).to_string();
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

        let visuals = MpvVisualParams {
            speed: (clip.speed * self.shuttle_rate.abs()).clamp(0.25, 4.0),
            muted: self.project.mute_all_imported_videos || clip.is_muted,
            volume_pct: (clip.volume * 100.0).clamp(0.0, 150.0),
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

fn settings_file_path() -> PathBuf {
    if let Some(dirs) = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio") {
        let dir = dirs.config_dir();
        let _ = std::fs::create_dir_all(dir);
        dir.join("workspace_settings.json")
    } else {
        PathBuf::from("lumacut_settings.json")
    }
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

use lumacut_mpv::HwAccelProfile;
use serde::{Deserialize, Serialize};
use uuid::Uuid;

pub fn new_id() -> String {
    Uuid::new_v4().to_string()
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum AspectRatio {
    Landscape16x9,
    Portrait9x16,
    Square1x1,
    Social4x5,
}

impl AspectRatio {
    pub const ALL: [AspectRatio; 4] = [
        AspectRatio::Landscape16x9,
        AspectRatio::Portrait9x16,
        AspectRatio::Square1x1,
        AspectRatio::Social4x5,
    ];

    pub fn label(self) -> &'static str {
        match self {
            AspectRatio::Landscape16x9 => "16:9",
            AspectRatio::Portrait9x16 => "9:16",
            AspectRatio::Square1x1 => "1:1",
            AspectRatio::Social4x5 => "4:5",
        }
    }

    pub fn ratio(self) -> f32 {
        match self {
            AspectRatio::Landscape16x9 => 16.0 / 9.0,
            AspectRatio::Portrait9x16 => 9.0 / 16.0,
            AspectRatio::Square1x1 => 1.0,
            AspectRatio::Social4x5 => 4.0 / 5.0,
        }
    }

    #[allow(dead_code)]
    pub fn dimensions_for_height(self, target_h: u32) -> (u32, u32) {
        let h = (target_h / 2) * 2;
        let raw_w = ((h as f32) * self.ratio()).round() as u32;
        let w = ((raw_w / 2) * 2).max(2);
        (w, h.max(2))
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum EasingCurve {
    Linear,
    EaseIn,
    EaseOut,
    EaseInOut,
    Overshoot,
    Bounce,
}

impl EasingCurve {
    pub const ALL: [EasingCurve; 6] = [
        EasingCurve::Linear,
        EasingCurve::EaseIn,
        EasingCurve::EaseOut,
        EasingCurve::EaseInOut,
        EasingCurve::Overshoot,
        EasingCurve::Bounce,
    ];

    pub fn label(self) -> &'static str {
        match self {
            EasingCurve::Linear => "Linear",
            EasingCurve::EaseIn => "Ease In",
            EasingCurve::EaseOut => "Ease Out",
            EasingCurve::EaseInOut => "Ease In-Out",
            EasingCurve::Overshoot => "Spring Back",
            EasingCurve::Bounce => "Bounce Out",
        }
    }

    pub fn evaluate(self, raw_t: f32) -> f32 {
        let t = raw_t.clamp(0.0, 1.0);
        match self {
            EasingCurve::Linear => t,
            EasingCurve::EaseIn => t * t * t,
            EasingCurve::EaseOut => 1.0 - (1.0 - t).powi(3),
            EasingCurve::EaseInOut => {
                if t < 0.5 {
                    4.0 * t * t * t
                } else {
                    1.0 - (-2.0 * t + 2.0).powi(3) / 2.0
                }
            }
            EasingCurve::Overshoot => {
                let c1 = 1.70158_f32;
                let c3 = c1 + 1.0;
                1.0 + c3 * (t - 1.0).powi(3) + c1 * (t - 1.0).powi(2)
            }
            EasingCurve::Bounce => {
                let n1 = 7.5625_f32;
                let d1 = 2.75_f32;
                if t < 1.0 / d1 {
                    n1 * t * t
                } else if t < 2.0 / d1 {
                    let u = t - 1.5 / d1;
                    n1 * u * u + 0.75
                } else if t < 2.5 / d1 {
                    let u = t - 2.25 / d1;
                    n1 * u * u + 0.9375
                } else {
                    let u = t - 2.625 / d1;
                    n1 * u * u + 0.984375
                }
            }
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum KeyframeProperty {
    Scale,
    Opacity,
    Rotation,
    PositionX,
    PositionY,
}

impl KeyframeProperty {
    pub const ALL: [KeyframeProperty; 5] = [
        KeyframeProperty::Scale,
        KeyframeProperty::Opacity,
        KeyframeProperty::Rotation,
        KeyframeProperty::PositionX,
        KeyframeProperty::PositionY,
    ];

    pub fn label(self) -> &'static str {
        match self {
            KeyframeProperty::Scale => "Scale",
            KeyframeProperty::Opacity => "Opacity",
            KeyframeProperty::Rotation => "Rotation",
            KeyframeProperty::PositionX => "Pos X",
            KeyframeProperty::PositionY => "Pos Y",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TransformKeyframe {
    pub id: String,
    #[serde(rename = "timeOffsetMs")]
    pub time_offset_ms: u64,
    pub scale: f32,
    pub opacity: f32,
    #[serde(rename = "rotationDeg")]
    pub rotation_deg: f32,
    #[serde(rename = "offsetXNorm")]
    pub offset_x_norm: f32,
    #[serde(rename = "offsetYNorm")]
    pub offset_y_norm: f32,
    pub easing: EasingCurve,
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct EvaluatedTransform {
    pub scale: f32,
    pub opacity: f32,
    pub rotation_deg: f32,
    pub offset_x_norm: f32,
    pub offset_y_norm: f32,
}

impl EvaluatedTransform {
    pub fn normalized_value(self, prop: KeyframeProperty) -> f32 {
        match prop {
            KeyframeProperty::Scale => ((self.scale - 0.15) / 1.85).clamp(0.0, 1.0),
            KeyframeProperty::Opacity => self.opacity.clamp(0.0, 1.0),
            KeyframeProperty::Rotation => ((self.rotation_deg + 180.0) / 360.0).clamp(0.0, 1.0),
            KeyframeProperty::PositionX => self.offset_x_norm.clamp(0.0, 1.0),
            KeyframeProperty::PositionY => self.offset_y_norm.clamp(0.0, 1.0),
        }
    }
}

pub fn evaluate_clip_transform(clip: &VideoClip, local_ms: u64) -> EvaluatedTransform {
    let base = EvaluatedTransform {
        scale: clip.scale,
        opacity: clip.opacity,
        rotation_deg: clip.rotation_deg,
        offset_x_norm: clip.offset_x_norm,
        offset_y_norm: clip.offset_y_norm,
    };
    if clip.keyframes.is_empty() {
        return base;
    }
    let mut sorted = clip.keyframes.clone();
    sorted.sort_by_key(|k| k.time_offset_ms);
    if sorted.len() == 1 || local_ms <= sorted[0].time_offset_ms {
        let k = &sorted[0];
        return EvaluatedTransform {
            scale: k.scale,
            opacity: k.opacity,
            rotation_deg: k.rotation_deg,
            offset_x_norm: k.offset_x_norm,
            offset_y_norm: k.offset_y_norm,
        };
    }
    if let Some(last) = sorted.last() {
        if local_ms >= last.time_offset_ms {
            return EvaluatedTransform {
                scale: last.scale,
                opacity: last.opacity,
                rotation_deg: last.rotation_deg,
                offset_x_norm: last.offset_x_norm,
                offset_y_norm: last.offset_y_norm,
            };
        }
    }
    for pair in sorted.windows(2) {
        let a = &pair[0];
        let b = &pair[1];
        if local_ms >= a.time_offset_ms && local_ms <= b.time_offset_ms {
            let span = (b.time_offset_ms.saturating_sub(a.time_offset_ms)).max(1) as f32;
            let t = ((local_ms - a.time_offset_ms) as f32 / span).clamp(0.0, 1.0);
            let e = b.easing.evaluate(t);
            return EvaluatedTransform {
                scale: lerp(a.scale, b.scale, e).clamp(0.05, 3.5),
                opacity: lerp(a.opacity, b.opacity, e).clamp(0.0, 1.0),
                rotation_deg: lerp(a.rotation_deg, b.rotation_deg, e),
                offset_x_norm: lerp(a.offset_x_norm, b.offset_x_norm, e).clamp(-0.5, 1.5),
                offset_y_norm: lerp(a.offset_y_norm, b.offset_y_norm, e).clamp(-0.5, 1.5),
            };
        }
    }
    base
}

fn lerp(a: f32, b: f32, t: f32) -> f32 {
    a + (b - a) * t
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum MediaKind {
    Video,
    Image,
    Audio,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct MediaAsset {
    pub id: String,
    #[serde(rename = "filePath")]
    pub file_path: String,
    #[serde(rename = "proxyFilePath", default)]
    pub proxy_file_path: Option<String>,
    #[serde(rename = "displayName")]
    pub display_name: String,
    pub kind: MediaKind,
    #[serde(rename = "durationMs")]
    pub duration_ms: u64,
    pub width: u32,
    pub height: u32,
    #[serde(rename = "hasAudioStream")]
    pub has_audio_stream: bool,
}

impl MediaAsset {
    pub fn is_high_res_4k(&self) -> bool {
        self.kind == MediaKind::Video
            && (self.width.max(self.height) >= 2560 || self.width.min(self.height) >= 1440)
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct VideoClip {
    pub id: String,
    #[serde(rename = "filePath")]
    pub file_path: String,
    #[serde(rename = "proxyFilePath", default)]
    pub proxy_file_path: Option<String>,
    #[serde(rename = "displayName")]
    pub display_name: String,
    #[serde(rename = "sourceDurationMs")]
    pub source_duration_ms: u64,
    #[serde(rename = "trimStartMs")]
    pub trim_start_ms: u64,
    #[serde(rename = "trimEndMs")]
    pub trim_end_ms: u64,
    #[serde(rename = "trackIndex", default)]
    pub track_index: usize,
    #[serde(rename = "startTimeMs", default)]
    pub start_time_ms: u64,
    #[serde(default = "default_one")]
    pub speed: f32,
    #[serde(default = "default_one")]
    pub volume: f32,
    #[serde(rename = "isMuted", default)]
    pub is_muted: bool,
    #[serde(default = "default_one")]
    pub scale: f32,
    #[serde(default = "default_one")]
    pub opacity: f32,
    #[serde(rename = "rotationDeg", default)]
    pub rotation_deg: f32,
    #[serde(rename = "offsetXNorm", default = "default_half")]
    pub offset_x_norm: f32,
    #[serde(rename = "offsetYNorm", default = "default_half")]
    pub offset_y_norm: f32,
    #[serde(default)]
    pub brightness: f32,
    #[serde(default = "default_one")]
    pub contrast: f32,
    #[serde(default = "default_one")]
    pub saturation: f32,
    #[serde(rename = "effectId", default)]
    pub effect_id: Option<String>,
    #[serde(rename = "transitionId", default)]
    pub transition_id: Option<String>,
    #[serde(rename = "transitionDurationMs", default = "default_transition_ms")]
    pub transition_duration_ms: u64,
    #[serde(rename = "chromaKeyEnabled", default)]
    pub chroma_key_enabled: bool,
    #[serde(rename = "chromaKeyColorHex", default = "default_green_hex")]
    pub chroma_key_color_hex: String,
    #[serde(rename = "chromaKeySimilarity", default = "default_chroma_sim")]
    pub chroma_key_similarity: f32,
    #[serde(rename = "isReversed", default)]
    pub is_reversed: bool,
    #[serde(rename = "flipH", default)]
    pub flip_h: bool,
    #[serde(rename = "flipV", default)]
    pub flip_v: bool,
    #[serde(rename = "isFreezeFrame", default)]
    pub is_freeze_frame: bool,
    #[serde(rename = "voiceCleanup", default)]
    pub voice_cleanup: bool,
    #[serde(default = "default_1920")]
    pub width: u32,
    #[serde(default = "default_1080")]
    pub height: u32,
    #[serde(rename = "hasAudioStream", default = "default_true")]
    pub has_audio_stream: bool,
    #[serde(default)]
    pub keyframes: Vec<TransformKeyframe>,
}

fn default_one() -> f32 {
    1.0
}
fn default_half() -> f32 {
    0.5
}
fn default_transition_ms() -> u64 {
    600
}
fn default_green_hex() -> String {
    "#00FF00".to_string()
}
fn default_chroma_sim() -> f32 {
    0.28
}
fn default_1920() -> u32 {
    1920
}
fn default_1080() -> u32 {
    1080
}
fn default_true() -> bool {
    true
}

impl VideoClip {
    pub fn duration_ms(&self) -> u64 {
        let raw = self.trim_end_ms.saturating_sub(self.trim_start_ms).max(100);
        let spd = self.speed.clamp(0.25, 4.0) as f64;
        ((raw as f64) / spd).round().max(100.0) as u64
    }

    #[allow(dead_code)]
    pub fn is_high_res_4k(&self) -> bool {
        self.width.max(self.height) >= 2560 || self.width.min(self.height) >= 1440
    }

    pub fn playable_path(&self, use_proxies: bool) -> &str {
        if use_proxies {
            if let Some(ref p) = self.proxy_file_path {
                if !p.is_empty() && std::path::Path::new(p).exists() {
                    return p.as_str();
                }
            }
        }
        self.file_path.as_str()
    }
}

#[derive(Debug, Clone)]
pub struct PlacedVideoClip {
    pub clip: VideoClip,
    pub start_ms: u64,
    pub end_ms: u64,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TextOverlay {
    pub id: String,
    pub text: String,
    #[serde(rename = "startTimeMs")]
    pub start_time_ms: u64,
    #[serde(rename = "durationMs")]
    pub duration_ms: u64,
    #[serde(rename = "fontSizePx")]
    pub font_size_px: f32,
    #[serde(rename = "colorHex")]
    pub color_hex: String,
    #[serde(rename = "posXNorm")]
    pub pos_x_norm: f32,
    #[serde(rename = "posYNorm")]
    pub pos_y_norm: f32,
    pub bold: bool,
    pub background_plate: bool,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AudioClip {
    pub id: String,
    #[serde(rename = "filePath")]
    pub file_path: String,
    #[serde(rename = "displayName")]
    pub display_name: String,
    #[serde(rename = "trackIndex", default)]
    pub track_index: usize,
    #[serde(rename = "startTimeMs")]
    pub start_time_ms: u64,
    #[serde(rename = "durationMs")]
    pub duration_ms: u64,
    pub volume: f32,
    #[serde(rename = "isMuted")]
    pub is_muted: bool,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ChapterMarker {
    pub id: String,
    #[serde(rename = "timeMs")]
    pub time_ms: u64,
    pub label: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum WatermarkPosition {
    TopLeft,
    TopRight,
    BottomLeft,
    BottomRight,
    Center,
}

impl WatermarkPosition {
    pub const ALL: [WatermarkPosition; 5] = [
        WatermarkPosition::TopLeft,
        WatermarkPosition::TopRight,
        WatermarkPosition::BottomLeft,
        WatermarkPosition::BottomRight,
        WatermarkPosition::Center,
    ];

    pub fn label(self) -> &'static str {
        match self {
            WatermarkPosition::TopLeft => "Top Left",
            WatermarkPosition::TopRight => "Top Right",
            WatermarkPosition::BottomLeft => "Bottom Left",
            WatermarkPosition::BottomRight => "Bottom Right",
            WatermarkPosition::Center => "Center",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct BrandWatermarkConfig {
    pub enabled: bool,
    pub text: String,
    pub logo_path: Option<String>,
    pub opacity: f32,
    pub position: WatermarkPosition,
    pub font_size: f32,
}

impl Default for BrandWatermarkConfig {
    fn default() -> Self {
        Self {
            enabled: false,
            text: "@YourChannel".to_string(),
            logo_path: None,
            opacity: 0.72,
            position: WatermarkPosition::BottomRight,
            font_size: 24.0,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum VideoCodec {
    H264,
    Hevc,
    Av1,
}

impl VideoCodec {
    pub const ALL: [VideoCodec; 3] = [VideoCodec::H264, VideoCodec::Hevc, VideoCodec::Av1];

    pub fn label(self) -> &'static str {
        match self {
            VideoCodec::H264 => "H.264 (MP4)",
            VideoCodec::Hevc => "HEVC (H.265)",
            VideoCodec::Av1 => "AV1",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ExportPreset {
    pub id: String,
    pub name: String,
    pub width: u32,
    pub height: u32,
    pub fps: u32,
    pub codec: VideoCodec,
    pub bitrate_kbps: u32,
    pub is_custom: bool,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TimelineSequence {
    pub id: String,
    pub name: String,
    #[serde(rename = "videoClips", default)]
    pub video_clips: Vec<VideoClip>,
    #[serde(rename = "textOverlays", default)]
    pub text_overlays: Vec<TextOverlay>,
    #[serde(rename = "audioClips", default)]
    pub audio_clips: Vec<AudioClip>,
    #[serde(rename = "chapterMarkers", default)]
    pub chapter_markers: Vec<ChapterMarker>,
    #[serde(rename = "videoTrackCount", default = "default_two")]
    pub video_track_count: usize,
    #[serde(rename = "audioTrackCount", default = "default_two")]
    pub audio_track_count: usize,
}

fn default_two() -> usize {
    2
}

impl TimelineSequence {
    pub fn new(name: impl Into<String>) -> Self {
        Self {
            id: new_id(),
            name: name.into(),
            video_clips: Vec::new(),
            text_overlays: Vec::new(),
            audio_clips: Vec::new(),
            chapter_markers: Vec::new(),
            video_track_count: 2,
            audio_track_count: 2,
        }
    }

    pub fn effective_video_tracks(&self) -> usize {
        let max_used = self
            .video_clips
            .iter()
            .map(|c| c.track_index + 1)
            .max()
            .unwrap_or(0);
        self.video_track_count.max(max_used).max(2)
    }

    pub fn effective_audio_tracks(&self) -> usize {
        let max_used = self
            .audio_clips
            .iter()
            .map(|c| c.track_index + 1)
            .max()
            .unwrap_or(0);
        self.audio_track_count.max(max_used).max(2)
    }

    pub fn placed_video_clips(&self) -> Vec<PlacedVideoClip> {
        let mut out = Vec::with_capacity(self.video_clips.len());
        let mut v1_cursor = 0u64;
        for clip in &self.video_clips {
            let dur = clip.duration_ms();
            if clip.track_index == 0 {
                let start = v1_cursor;
                let end = start + dur;
                out.push(PlacedVideoClip {
                    clip: clip.clone(),
                    start_ms: start,
                    end_ms: end,
                });
                v1_cursor = end;
            } else {
                let start = clip.start_time_ms;
                let end = start + dur;
                out.push(PlacedVideoClip {
                    clip: clip.clone(),
                    start_ms: start,
                    end_ms: end,
                });
            }
        }
        out
    }

    pub fn total_duration_ms(&self) -> u64 {
        let max_v = self
            .placed_video_clips()
            .iter()
            .map(|p| p.end_ms)
            .max()
            .unwrap_or(0);
        let max_t = self
            .text_overlays
            .iter()
            .map(|t| t.start_time_ms + t.duration_ms)
            .max()
            .unwrap_or(0);
        let max_a = self
            .audio_clips
            .iter()
            .map(|a| a.start_time_ms + a.duration_ms)
            .max()
            .unwrap_or(0);
        max_v.max(max_t).max(max_a)
    }

    /// Returns the topmost visible video clip at `time_ms` (preferring highest track_index).
    pub fn topmost_video_at(&self, time_ms: u64) -> Option<PlacedVideoClip> {
        let placed = self.placed_video_clips();
        let active: Vec<PlacedVideoClip> = placed
            .into_iter()
            .filter(|p| time_ms >= p.start_ms && time_ms < p.end_ms)
            .collect();
        if active.is_empty() {
            if time_ms > 0 {
                let placed_end = self.placed_video_clips();
                return placed_end
                    .into_iter()
                    .filter(|p| time_ms <= p.end_ms && time_ms >= p.start_ms)
                    .max_by_key(|p| p.clip.track_index);
            }
            return None;
        }
        active.into_iter().max_by_key(|p| p.clip.track_index)
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ProjectDocument {
    #[serde(rename = "schemaVersion")]
    pub schema_version: u32,
    pub title: String,
    #[serde(rename = "aspectRatio")]
    pub aspect_ratio: AspectRatio,
    #[serde(rename = "mediaBin", default)]
    pub media_bin: Vec<MediaAsset>,
    #[serde(default)]
    pub sequences: Vec<TimelineSequence>,
    #[serde(rename = "activeSequenceIndex", default)]
    pub active_sequence_index: usize,
    #[serde(rename = "magneticSnapEnabled", default = "default_true")]
    pub magnetic_snap_enabled: bool,
    #[serde(rename = "muteAllImportedVideos", default)]
    pub mute_all_imported_videos: bool,
    #[serde(default)]
    pub watermark: BrandWatermarkConfig,
}

impl Default for ProjectDocument {
    fn default() -> Self {
        Self {
            schema_version: 5,
            title: "Untitled LumaCut Project".to_string(),
            aspect_ratio: AspectRatio::Landscape16x9,
            media_bin: Vec::new(),
            sequences: vec![TimelineSequence::new("Timeline 1")],
            active_sequence_index: 0,
            magnetic_snap_enabled: true,
            mute_all_imported_videos: false,
            watermark: BrandWatermarkConfig::default(),
        }
    }
}

impl ProjectDocument {
    pub fn active_seq(&self) -> &TimelineSequence {
        let idx = self
            .active_sequence_index
            .min(self.sequences.len().saturating_sub(1));
        &self.sequences[idx]
    }

    pub fn active_seq_mut(&mut self) -> &mut TimelineSequence {
        if self.sequences.is_empty() {
            self.sequences.push(TimelineSequence::new("Timeline 1"));
        }
        let idx = self.active_sequence_index.min(self.sequences.len() - 1);
        self.active_sequence_index = idx;
        &mut self.sequences[idx]
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize, Default)]
pub struct AiProviderConfig {
    pub gemini_api_key: String,
    pub openai_api_key: String,
    pub elevenlabs_api_key: String,
    pub caption_mode: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct WorkspaceSettings {
    #[serde(default = "default_true")]
    pub use_proxies_for_preview: bool,
    #[serde(default)]
    pub hw_accel_profile: HwAccelProfile,
    #[serde(default = "default_true")]
    pub hw_encode_enabled: bool,
    #[serde(default)]
    pub custom_presets: Vec<ExportPreset>,
    #[serde(default)]
    pub recent_projects: Vec<String>,
    #[serde(default)]
    pub ai_config: AiProviderConfig,
}

impl Default for WorkspaceSettings {
    fn default() -> Self {
        Self {
            use_proxies_for_preview: true,
            hw_accel_profile: HwAccelProfile::Direct3D11Priority,
            hw_encode_enabled: true,
            custom_presets: Vec::new(),
            recent_projects: Vec::new(),
            ai_config: AiProviderConfig {
                caption_mode: "Native Audio Language".to_string(),
                ..Default::default()
            },
        }
    }
}

pub fn format_timecode(ms: u64, fps: u32) -> String {
    let fps_u = fps.max(1) as u64;
    let total_secs = ms / 1000;
    let hours = total_secs / 3600;
    let mins = (total_secs % 3600) / 60;
    let secs = total_secs % 60;
    let frames = ((ms % 1000) * fps_u) / 1000;
    if hours > 0 {
        format!("{hours:02}:{mins:02}:{secs:02}:{frames:02}")
    } else {
        format!("{mins:02}:{secs:02}:{frames:02}")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn easing_curves_start_at_zero_and_end_at_one() {
        for curve in EasingCurve::ALL {
            assert!((curve.evaluate(0.0) - 0.0).abs() < 0.001, "{:?} start", curve);
            assert!((curve.evaluate(1.0) - 1.0).abs() < 0.001, "{:?} end", curve);
        }
    }

    #[test]
    fn aspect_ratio_dimensions_are_even() {
        for ratio in AspectRatio::ALL {
            let (w, h) = ratio.dimensions_for_height(1080);
            assert_eq!(w % 2, 0);
            assert_eq!(h % 2, 0);
        }
    }

    #[test]
    fn keyframe_interpolation_evaluates_scale_and_opacity() {
        let clip = VideoClip {
            id: "c1".to_string(),
            file_path: "C:/video/clip.mp4".to_string(),
            proxy_file_path: None,
            display_name: "clip".to_string(),
            source_duration_ms: 4_000,
            trim_start_ms: 0,
            trim_end_ms: 4_000,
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
            flip_h: false,
            flip_v: false,
            is_freeze_frame: false,
            voice_cleanup: false,
            width: 3840,
            height: 2160,
            has_audio_stream: true,
            keyframes: vec![
                TransformKeyframe {
                    id: "k1".to_string(),
                    time_offset_ms: 0,
                    scale: 1.0,
                    opacity: 0.2,
                    rotation_deg: 0.0,
                    offset_x_norm: 0.5,
                    offset_y_norm: 0.5,
                    easing: EasingCurve::Linear,
                },
                TransformKeyframe {
                    id: "k2".to_string(),
                    time_offset_ms: 2_000,
                    scale: 2.0,
                    opacity: 1.0,
                    rotation_deg: 90.0,
                    offset_x_norm: 0.5,
                    offset_y_norm: 0.5,
                    easing: EasingCurve::Linear,
                },
            ],
        };
        assert!(clip.is_high_res_4k());
        let mid = evaluate_clip_transform(&clip, 1_000);
        assert!((mid.scale - 1.5).abs() < 0.01);
        assert!((mid.opacity - 0.6).abs() < 0.01);
        assert!((mid.rotation_deg - 45.0).abs() < 0.01);
    }

    #[test]
    fn project_document_json_v5_round_trip() {
        let doc = ProjectDocument::default();
        assert_eq!(doc.schema_version, 5);
        let json = serde_json::to_string(&doc).expect("serialize");
        let parsed: ProjectDocument = serde_json::from_str(&json).expect("deserialize");
        assert_eq!(doc, parsed);
    }
}

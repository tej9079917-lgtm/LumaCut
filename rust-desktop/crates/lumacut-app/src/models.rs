use lumacut_mpv::HwAccelProfile;
use serde::{Deserialize, Serialize};
use uuid::Uuid;

pub fn new_id() -> String {
    Uuid::new_v4().to_string()
}

/// The 7 DaVinci-inspired dedicated post-production pages in LumaCut Studio.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum ActiveWorkspace {
    Media,
    Cut,
    Edit,
    Vfx,
    Color,
    Audio,
    Deliver,
}

impl Default for ActiveWorkspace {
    fn default() -> Self {
        Self::Edit
    }
}

impl ActiveWorkspace {
    pub const ALL: [ActiveWorkspace; 7] = [
        ActiveWorkspace::Media,
        ActiveWorkspace::Cut,
        ActiveWorkspace::Edit,
        ActiveWorkspace::Vfx,
        ActiveWorkspace::Color,
        ActiveWorkspace::Audio,
        ActiveWorkspace::Deliver,
    ];

    pub fn label(self) -> &'static str {
        match self {
            ActiveWorkspace::Media => "Media",
            ActiveWorkspace::Cut => "Cut",
            ActiveWorkspace::Edit => "Edit",
            ActiveWorkspace::Vfx => "Fusion",
            ActiveWorkspace::Color => "Color",
            ActiveWorkspace::Audio => "Fairlight",
            ActiveWorkspace::Deliver => "Deliver",
        }
    }

    pub fn shortcut_hint(self) -> &'static str {
        match self {
            ActiveWorkspace::Media => "Alt+1 / Shift+2",
            ActiveWorkspace::Cut => "Alt+2 / Shift+3",
            ActiveWorkspace::Edit => "Alt+3 / Shift+4",
            ActiveWorkspace::Vfx => "Alt+4 / Shift+5",
            ActiveWorkspace::Color => "Alt+5 / Shift+6",
            ActiveWorkspace::Audio => "Alt+6 / Shift+7",
            ActiveWorkspace::Deliver => "Alt+7 / Shift+8",
        }
    }

    pub fn icon(self) -> &'static str {
        match self {
            ActiveWorkspace::Media => "▣",
            ActiveWorkspace::Cut => "✂",
            ActiveWorkspace::Edit => "▤",
            ActiveWorkspace::Vfx => "✦",
            ActiveWorkspace::Color => "◎",
            ActiveWorkspace::Audio => "♫",
            ActiveWorkspace::Deliver => "▲",
        }
    }
}

/// Three adaptive laptop/workstation performance profiles.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum PerformanceMode {
    Performance,
    Balanced,
    MaxQuality,
}

impl Default for PerformanceMode {
    fn default() -> Self {
        Self::Balanced
    }
}

impl PerformanceMode {
    pub const ALL: [PerformanceMode; 3] = [
        PerformanceMode::Performance,
        PerformanceMode::Balanced,
        PerformanceMode::MaxQuality,
    ];

    pub fn label(self) -> &'static str {
        match self {
            PerformanceMode::Performance => "Performance (Fast 720p)",
            PerformanceMode::Balanced => "Balanced (Auto Proxy)",
            PerformanceMode::MaxQuality => "Max Quality (Full Res)",
        }
    }

    pub fn short_label(self) -> &'static str {
        match self {
            PerformanceMode::Performance => "Perf",
            PerformanceMode::Balanced => "Balanced",
            PerformanceMode::MaxQuality => "Max HQ",
        }
    }
}

/// Timeline editing tool modes (A / T / B / R).
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum EditTool {
    Select,
    Trim,
    Blade,
    Range,
}

impl EditTool {
    pub fn label(self) -> &'static str {
        match self {
            EditTool::Select => "Select (A)",
            EditTool::Trim => "Trim (T)",
            EditTool::Blade => "Blade (B)",
            EditTool::Range => "Range (R)",
        }
    }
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
pub enum CompositeMode {
    Normal,
    Add,
    Multiply,
    Screen,
    Overlay,
    SoftLight,
    Difference,
}

impl Default for CompositeMode {
    fn default() -> Self {
        Self::Normal
    }
}

impl CompositeMode {
    pub const ALL: [CompositeMode; 7] = [
        CompositeMode::Normal,
        CompositeMode::Add,
        CompositeMode::Multiply,
        CompositeMode::Screen,
        CompositeMode::Overlay,
        CompositeMode::SoftLight,
        CompositeMode::Difference,
    ];

    pub fn label(self) -> &'static str {
        match self {
            CompositeMode::Normal => "Normal",
            CompositeMode::Add => "Add",
            CompositeMode::Multiply => "Multiply",
            CompositeMode::Screen => "Screen",
            CompositeMode::Overlay => "Overlay",
            CompositeMode::SoftLight => "Soft Light",
            CompositeMode::Difference => "Difference",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum ColorSpace {
    Rec709,
    Rec2020,
    Srgb,
    DciP3,
    AcesCct,
}

impl Default for ColorSpace {
    fn default() -> Self {
        Self::Rec709
    }
}

impl ColorSpace {
    pub const ALL: [ColorSpace; 5] = [
        ColorSpace::Rec709,
        ColorSpace::Rec2020,
        ColorSpace::Srgb,
        ColorSpace::DciP3,
        ColorSpace::AcesCct,
    ];

    pub fn label(self) -> &'static str {
        match self {
            ColorSpace::Rec709 => "Rec.709 (Broadcast)",
            ColorSpace::Rec2020 => "Rec.2020 (HDR)",
            ColorSpace::Srgb => "sRGB (Web)",
            ColorSpace::DciP3 => "DCI-P3 (Cinema)",
            ColorSpace::AcesCct => "ACEScct",
        }
    }

    pub fn ffmpeg_colorspace_args(self) -> (&'static str, &'static str, &'static str) {
        match self {
            ColorSpace::Rec709 | ColorSpace::Srgb => ("bt709", "bt709", "bt709"),
            ColorSpace::Rec2020 => ("bt2020", "bt2020nc", "smpte2084"),
            ColorSpace::DciP3 | ColorSpace::AcesCct => ("smpte432", "bt709", "bt709"),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum PowerWindowShape {
    None,
    Circle,
    Linear,
    Polygon,
}

impl Default for PowerWindowShape {
    fn default() -> Self {
        Self::None
    }
}

impl PowerWindowShape {
    pub const ALL: [PowerWindowShape; 4] = [
        PowerWindowShape::None,
        PowerWindowShape::Circle,
        PowerWindowShape::Linear,
        PowerWindowShape::Polygon,
    ];

    pub fn label(self) -> &'static str {
        match self {
            PowerWindowShape::None => "Off",
            PowerWindowShape::Circle => "Circular",
            PowerWindowShape::Linear => "Linear Grad",
            PowerWindowShape::Polygon => "Polygon",
        }
    }
}

/// One node in a clip's serial Color Grading Node Graph (bypassable, reorderable, editable).
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ColorNode {
    pub id: String,
    pub label: String,
    #[serde(default = "default_true")]
    pub enabled: bool,
    // Primary color wheels: [R, G, B] deltas (-0.5..0.5)
    #[serde(default)]
    pub lift_rgb: [f32; 3],
    #[serde(default)]
    pub gamma_rgb: [f32; 3],
    #[serde(default)]
    pub gain_rgb: [f32; 3],
    #[serde(default)]
    pub offset_rgb: [f32; 3],
    // Primary sliders
    #[serde(default = "default_one")]
    pub contrast: f32,
    #[serde(default = "default_half")]
    pub pivot: f32,
    #[serde(default = "default_one")]
    pub saturation: f32,
    #[serde(default)]
    pub temperature: f32, // -1.0 cool .. +1.0 warm
    #[serde(default)]
    pub tint: f32, // -1.0 green .. +1.0 magenta
    #[serde(default)]
    pub exposure: f32, // -2.0 .. +2.0 EV
    #[serde(default)]
    pub highlights: f32,
    #[serde(default)]
    pub shadows: f32,
    // RGB custom curve control points (5-point master/R/G/B curve normalized 0..1)
    #[serde(default = "default_curve_pts")]
    pub master_curve: [f32; 5],
    // HSL Qualifier + Matte Finesse
    #[serde(default)]
    pub qualifier_enabled: bool,
    #[serde(default = "default_50")]
    pub qual_hue_center: f32,
    #[serde(default = "default_100")]
    pub qual_hue_width: f32,
    #[serde(default)]
    pub qual_hue_soft: f32,
    #[serde(default)]
    pub qual_sat_low: f32,
    #[serde(default = "default_100")]
    pub qual_sat_high: f32,
    #[serde(default)]
    pub qual_luma_low: f32,
    #[serde(default = "default_100")]
    pub qual_luma_high: f32,
    #[serde(default)]
    pub matte_blur: f32,
    // Power Window Mask
    #[serde(default)]
    pub window_shape: PowerWindowShape,
    #[serde(default = "default_half")]
    pub window_feather: f32,
    #[serde(default)]
    pub window_invert: bool,
    // External .cube 3D LUT path
    #[serde(default)]
    pub lut_path: Option<String>,
    #[serde(default = "default_one")]
    pub lut_strength: f32,
    // Pro Optics & Split Toning
    #[serde(default)]
    pub vibrance: f32,
    #[serde(default)]
    pub clarity: f32,
    #[serde(default)]
    pub dehaze: f32,
    #[serde(default)]
    pub vignette_strength: f32,
    #[serde(default = "default_split_shadow_hue")]
    pub split_shadow_hue: f32,
    #[serde(default)]
    pub split_shadow_amt: f32,
    #[serde(default = "default_split_hi_hue")]
    pub split_highlight_hue: f32,
    #[serde(default)]
    pub split_highlight_amt: f32,
    #[serde(default)]
    pub split_balance: f32,
    // 8-band HSL Secondary: [Hue (-30..30), Sat (-1..1), Luma (-1..1)] for Red, Orange, Yellow, Green, Aqua, Blue, Purple, Magenta
    #[serde(default)]
    pub hsl_bands: [[f32; 3]; 8],
    // Visual graph node position
    #[serde(default)]
    pub pos_x: f32,
    #[serde(default)]
    pub pos_y: f32,
}

fn default_split_shadow_hue() -> f32 {
    210.0
}
fn default_split_hi_hue() -> f32 {
    38.0
}
fn default_curve_pts() -> [f32; 5] {
    [0.0, 0.25, 0.5, 0.75, 1.0]
}
fn default_50() -> f32 {
    50.0
}
fn default_100() -> f32 {
    100.0
}

pub const HSL_BAND_LABELS: [&str; 8] = [
    "Red", "Orange", "Yellow", "Green", "Aqua", "Blue", "Purple", "Magenta",
];

impl ColorNode {
    pub fn new_corrector(index: usize, label: impl Into<String>) -> Self {
        Self {
            id: new_id(),
            label: label.into(),
            enabled: true,
            lift_rgb: [0.0; 3],
            gamma_rgb: [0.0; 3],
            gain_rgb: [0.0; 3],
            offset_rgb: [0.0; 3],
            contrast: 1.0,
            pivot: 0.5,
            saturation: 1.0,
            temperature: 0.0,
            tint: 0.0,
            exposure: 0.0,
            highlights: 0.0,
            shadows: 0.0,
            master_curve: default_curve_pts(),
            qualifier_enabled: false,
            qual_hue_center: 50.0,
            qual_hue_width: 100.0,
            qual_hue_soft: 0.0,
            qual_sat_low: 0.0,
            qual_sat_high: 100.0,
            qual_luma_low: 0.0,
            qual_luma_high: 100.0,
            matte_blur: 0.0,
            window_shape: PowerWindowShape::None,
            window_feather: 0.35,
            window_invert: false,
            lut_path: None,
            lut_strength: 1.0,
            vibrance: 0.0,
            clarity: 0.0,
            dehaze: 0.0,
            vignette_strength: 0.0,
            split_shadow_hue: 210.0,
            split_shadow_amt: 0.0,
            split_highlight_hue: 38.0,
            split_highlight_amt: 0.0,
            split_balance: 0.0,
            hsl_bands: [[0.0; 3]; 8],
            pos_x: 110.0 + (index as f32) * 145.0,
            pos_y: 85.0,
        }
    }

    pub fn is_neutral(&self) -> bool {
        self.lift_rgb.iter().all(|v| v.abs() < 0.005)
            && self.gamma_rgb.iter().all(|v| v.abs() < 0.005)
            && self.gain_rgb.iter().all(|v| v.abs() < 0.005)
            && self.offset_rgb.iter().all(|v| v.abs() < 0.005)
            && (self.contrast - 1.0).abs() < 0.005
            && (self.saturation - 1.0).abs() < 0.005
            && self.temperature.abs() < 0.005
            && self.tint.abs() < 0.005
            && self.exposure.abs() < 0.005
            && self.highlights.abs() < 0.005
            && self.shadows.abs() < 0.005
            && self.vibrance.abs() < 0.005
            && self.clarity.abs() < 0.005
            && self.dehaze.abs() < 0.005
            && self.vignette_strength.abs() < 0.005
            && self.split_shadow_amt.abs() < 0.005
            && self.split_highlight_amt.abs() < 0.005
            && self.hsl_bands.iter().all(|b| b[0].abs() < 0.01 && b[1].abs() < 0.01 && b[2].abs() < 0.01)
            && self.lut_path.is_none()
            && self.window_shape == PowerWindowShape::None
            && (self.master_curve[1] - 0.25).abs() < 0.01
            && (self.master_curve[2] - 0.5).abs() < 0.01
            && (self.master_curve[3] - 0.75).abs() < 0.01
    }

    /// Compiles this single color grading node into real FFmpeg/libmpv `lavfi` filters.
    pub fn compile_vf(&self) -> Vec<String> {
        if !self.enabled || self.is_neutral() {
            return Vec::new();
        }
        let mut out = Vec::new();

        // 1. Primary Exposure, Contrast, Saturation, Offset/Lift brightness + Vibrance + Dehaze + HSL averages
        let hsl_sat_avg: f32 = self.hsl_bands.iter().map(|b| b[1]).sum::<f32>() / 8.0;
        let hsl_luma_avg: f32 = self.hsl_bands.iter().map(|b| b[2]).sum::<f32>() / 8.0;
        let avg_offset = (self.offset_rgb[0] + self.offset_rgb[1] + self.offset_rgb[2]) / 3.0;
        let avg_gamma = (self.gamma_rgb[0] + self.gamma_rgb[1] + self.gamma_rgb[2]) / 3.0;
        let brightness = (self.exposure * 0.16 + avg_offset * 0.4 + self.shadows * 0.08 - self.dehaze * 0.06 + hsl_luma_avg * 0.08).clamp(-0.6, 0.6);
        let gamma = (1.0 + avg_gamma * 0.9 + self.highlights * 0.12).clamp(0.35, 2.8);
        let contrast = (self.contrast + self.dehaze * 0.28 + self.clarity * 0.14).clamp(0.2, 2.5);
        let sat = (self.saturation + self.vibrance * 0.45 + self.dehaze * 0.12 + hsl_sat_avg * 0.45).clamp(0.0, 2.5);

        if brightness.abs() > 0.005
            || (contrast - 1.0).abs() > 0.005
            || (sat - 1.0).abs() > 0.005
            || (gamma - 1.0).abs() > 0.01
        {
            out.push(format!(
                "eq=brightness={brightness:.3}:contrast={contrast:.3}:saturation={sat:.3}:gamma={gamma:.3}"
            ));
        }

        // 2. Lift / Gamma / Gain RGB Color Wheels + Temperature & Tint + Split Toning -> FFmpeg `colorbalance`
        let sh_rad = self.split_shadow_hue.to_radians();
        let sh_w = self.split_shadow_amt.clamp(0.0, 1.0) * 0.25;
        let hi_rad = self.split_highlight_hue.to_radians();
        let hi_w = self.split_highlight_amt.clamp(0.0, 1.0) * 0.25;

        let rs = (self.lift_rgb[0] + self.temperature * 0.12 + sh_rad.cos() * sh_w).clamp(-0.9, 0.9);
        let gs = (self.lift_rgb[1] - self.tint * 0.10 + (sh_rad - 2.094).cos() * sh_w).clamp(-0.9, 0.9);
        let bs = (self.lift_rgb[2] - self.temperature * 0.12 + (sh_rad + 2.094).cos() * sh_w).clamp(-0.9, 0.9);

        let rm = (self.gamma_rgb[0] + self.temperature * 0.15 + self.tint * 0.06).clamp(-0.9, 0.9);
        let gm = (self.gamma_rgb[1] - self.tint * 0.12).clamp(-0.9, 0.9);
        let bm = (self.gamma_rgb[2] - self.temperature * 0.15 + self.tint * 0.06).clamp(-0.9, 0.9);

        let rh = (self.gain_rgb[0] + self.temperature * 0.10 + hi_rad.cos() * hi_w).clamp(-0.9, 0.9);
        let gh = (self.gain_rgb[1] - self.tint * 0.08 + (hi_rad - 2.094).cos() * hi_w).clamp(-0.9, 0.9);
        let bh = (self.gain_rgb[2] - self.temperature * 0.10 + (hi_rad + 2.094).cos() * hi_w).clamp(-0.9, 0.9);

        if [rs, gs, bs, rm, gm, bm, rh, gh, bh]
            .iter()
            .any(|v| v.abs() > 0.008)
        {
            out.push(format!(
                "colorbalance=rs={rs:.3}:gs={gs:.3}:bs={bs:.3}:rm={rm:.3}:gm={gm:.3}:bm={bm:.3}:rh={rh:.3}:gh={gh:.3}:bh={bh:.3}"
            ));
        }

        // 2b. Clarity local contrast (unsharp)
        if self.clarity.abs() > 0.04 {
            let amt = (self.clarity * 1.4).clamp(-1.5, 1.5);
            out.push(format!("unsharp=5:5:{amt:.2}:5:5:0.0"));
        }

        // 3. Master Curve (5-point spline)
        if (self.master_curve[0] - 0.0).abs() > 0.01
            || (self.master_curve[1] - 0.25).abs() > 0.01
            || (self.master_curve[2] - 0.5).abs() > 0.01
            || (self.master_curve[3] - 0.75).abs() > 0.01
            || (self.master_curve[4] - 1.0).abs() > 0.01
        {
            let p = self.master_curve;
            out.push(format!(
                "curves=m='0/{:.2} 0.25/{:.2} 0.5/{:.2} 0.75/{:.2} 1/{:.2}'",
                p[0].clamp(0.0, 1.0),
                p[1].clamp(0.0, 1.0),
                p[2].clamp(0.0, 1.0),
                p[3].clamp(0.0, 1.0),
                p[4].clamp(0.0, 1.0),
            ));
        }

        // 4. Power Window Circular Vignette or Optics Vignette
        if self.window_shape == PowerWindowShape::Circle || self.vignette_strength > 0.04 {
            let v = if self.window_shape == PowerWindowShape::Circle {
                self.window_feather
            } else {
                self.vignette_strength
            };
            let angle = (0.35 + v * 0.85).clamp(0.25, 1.45);
            let mode = if self.window_invert { "backward" } else { "forward" };
            out.push(format!("vignette=angle={angle:.2}:mode={mode}"));
        }

        // 5. External `.cube` 3D LUT
        if let Some(ref lut) = self.lut_path {
            if !lut.trim().is_empty() && std::path::Path::new(lut).exists() {
                let esc = lut.replace('\\', "/").replace(':', "\\:");
                out.push(format!("lut3d=file='{esc}'"));
            }
        }

        out
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct ColorGradeGraph {
    #[serde(default = "default_color_nodes")]
    pub nodes: Vec<ColorNode>,
    #[serde(default)]
    pub bypass_all: bool,
    #[serde(default)]
    pub compare_split: bool,
}

fn default_color_nodes() -> Vec<ColorNode> {
    vec![ColorNode::new_corrector(0, "01 Primary")]
}

impl Default for ColorGradeGraph {
    fn default() -> Self {
        Self {
            nodes: default_color_nodes(),
            bypass_all: false,
            compare_split: false,
        }
    }
}

impl ColorGradeGraph {
    pub fn compile_vf(&self) -> Vec<String> {
        if self.bypass_all {
            return Vec::new();
        }
        let mut filters = Vec::new();
        for node in &self.nodes {
            filters.extend(node.compile_vf());
        }
        filters
    }

    pub fn has_active_grade(&self) -> bool {
        !self.bypass_all && self.nodes.iter().any(|n| n.enabled && !n.is_neutral())
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct GalleryStill {
    pub id: String,
    pub name: String,
    pub graph: ColorGradeGraph,
}

/// Visual Effects node types for the Fusion-style Node Graph Compositor.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum VfxNodeKind {
    MediaIn,
    ChromaKey,
    LumaKey,
    GaussianBlur,
    DirectionalBlur,
    MotionBlur,
    Glow,
    Sharpen,
    FilmGrain,
    Vignette,
    ChromaticAberration,
    GlitchVhs,
    LightLeak,
    LensDistortion,
    CameraShake,
    Kaleidoscope,
    DuotoneHalftone,
    MosaicCensor,
    MagnifierLens,
    Transform,
    Text3D,
    ShapeMask,
    Merge,
    MediaOut,
}

impl VfxNodeKind {
    pub const ADDABLE: [VfxNodeKind; 22] = [
        VfxNodeKind::ChromaKey,
        VfxNodeKind::LumaKey,
        VfxNodeKind::GaussianBlur,
        VfxNodeKind::DirectionalBlur,
        VfxNodeKind::MotionBlur,
        VfxNodeKind::Glow,
        VfxNodeKind::Sharpen,
        VfxNodeKind::FilmGrain,
        VfxNodeKind::Vignette,
        VfxNodeKind::ChromaticAberration,
        VfxNodeKind::GlitchVhs,
        VfxNodeKind::LightLeak,
        VfxNodeKind::LensDistortion,
        VfxNodeKind::CameraShake,
        VfxNodeKind::Kaleidoscope,
        VfxNodeKind::DuotoneHalftone,
        VfxNodeKind::MosaicCensor,
        VfxNodeKind::MagnifierLens,
        VfxNodeKind::Transform,
        VfxNodeKind::Text3D,
        VfxNodeKind::ShapeMask,
        VfxNodeKind::Merge,
    ];

    pub fn label(self) -> &'static str {
        match self {
            VfxNodeKind::MediaIn => "MediaIn",
            VfxNodeKind::ChromaKey => "Chroma Key",
            VfxNodeKind::LumaKey => "Luma Key",
            VfxNodeKind::GaussianBlur => "Gaussian Blur",
            VfxNodeKind::DirectionalBlur => "Directional Blur",
            VfxNodeKind::MotionBlur => "Motion Blur",
            VfxNodeKind::Glow => "Bloom Glow",
            VfxNodeKind::Sharpen => "Unsharp Mask",
            VfxNodeKind::FilmGrain => "Film Grain",
            VfxNodeKind::Vignette => "Lens Vignette",
            VfxNodeKind::ChromaticAberration => "Chromatic Shift",
            VfxNodeKind::GlitchVhs => "Glitch VHS",
            VfxNodeKind::LightLeak => "Light Leak",
            VfxNodeKind::LensDistortion => "Lens Warp",
            VfxNodeKind::CameraShake => "Camera Shake",
            VfxNodeKind::Kaleidoscope => "Kaleidoscope",
            VfxNodeKind::DuotoneHalftone => "Duotone",
            VfxNodeKind::MosaicCensor => "Mosaic Censor",
            VfxNodeKind::MagnifierLens => "Magnifier Lens",
            VfxNodeKind::Transform => "2D/3D Transform",
            VfxNodeKind::Text3D => "3D Title / Light",
            VfxNodeKind::ShapeMask => "Alpha Mask",
            VfxNodeKind::Merge => "Merge Comp",
            VfxNodeKind::MediaOut => "MediaOut",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct VfxNode {
    pub id: String,
    pub kind: VfxNodeKind,
    pub label: String,
    #[serde(default = "default_true")]
    pub enabled: bool,
    pub pos_x: f32,
    pub pos_y: f32,
    #[serde(default = "default_half")]
    pub amount: f32, // Primary intensity/radius (0..1)
    #[serde(default = "default_half")]
    pub secondary: f32, // Secondary tolerance/softness (0..1)
    #[serde(default)]
    pub text_param: String, // Used by Text3D / ChromaKey hex / Expression
    #[serde(default)]
    pub blend_mode: CompositeMode,
    #[serde(default)]
    pub invert_mask: bool,
    #[serde(default = "default_one")]
    pub anim_speed: f32,
    #[serde(default = "default_amber_hex")]
    pub accent_hex: String,
}

fn default_amber_hex() -> String {
    "#F59E0B".to_string()
}

impl VfxNode {
    pub fn compile_vf(&self) -> Option<String> {
        if !self.enabled {
            return None;
        }
        match self.kind {
            VfxNodeKind::MediaIn | VfxNodeKind::MediaOut | VfxNodeKind::Merge => None,
            VfxNodeKind::ChromaKey => {
                let hex = if self.text_param.trim().is_empty() {
                    "0x00FF00".to_string()
                } else {
                    format!("0x{}", self.text_param.trim().trim_start_matches('#'))
                };
                let sim = (0.05 + self.amount * 0.65).clamp(0.05, 0.70);
                let blend = (self.secondary * 0.25).clamp(0.01, 0.25);
                Some(format!("colorkey={hex}:{sim:.2}:{blend:.2}"))
            }
            VfxNodeKind::LumaKey => {
                let thr = self.amount.clamp(0.05, 0.95);
                let tol = (0.05 + self.secondary * 0.35).clamp(0.02, 0.45);
                Some(format!("lumakey=threshold={thr:.2}:tolerance={tol:.2}"))
            }
            VfxNodeKind::GaussianBlur => {
                let sigma = (0.5 + self.amount * 18.0).clamp(0.5, 20.0);
                Some(format!("gblur=sigma={sigma:.2}"))
            }
            VfxNodeKind::DirectionalBlur => {
                let rad = (1.0 + self.amount * 14.0).round() as i32;
                Some(format!("boxblur={rad}:1:0:1"))
            }
            VfxNodeKind::MotionBlur => {
                let shutter = (self.amount.clamp(0.0, 1.0) * 0.7
                    + (self.anim_speed.clamp(0.1, 4.0) / 4.0) * 0.3)
                    .clamp(0.0, 1.0);
                let frames = (2.0 + shutter * 5.0).round().clamp(2.0, 7.0) as usize;
                let decay = (0.45 + self.secondary.clamp(0.0, 1.0) * 0.45).clamp(0.35, 0.90);
                let weights: Vec<String> = (0..frames)
                    .map(|i| format!("{:.2}", decay.powi(i as i32)))
                    .collect();
                Some(format!(
                    "tmix=frames={frames}:weights='{}'",
                    weights.join(" ")
                ))
            }
            VfxNodeKind::Glow => {
                let sigma = (1.0 + self.amount * 6.0).clamp(1.0, 8.0);
                let boost = (1.0 + self.secondary * 0.4).clamp(1.0, 1.5);
                Some(format!("gblur=sigma={sigma:.1},eq=contrast={boost:.2}:brightness=0.04"))
            }
            VfxNodeKind::Sharpen => {
                let amt = (self.amount * 2.4).clamp(0.1, 2.5);
                Some(format!("unsharp=5:5:{amt:.2}:5:5:0.0"))
            }
            VfxNodeKind::FilmGrain => {
                let strength = (4.0 + self.amount * 36.0).round() as i32;
                Some(format!("noise=alls={strength}:allf=t+u"))
            }
            VfxNodeKind::Vignette => {
                let angle = (0.3 + self.amount * 1.1).clamp(0.25, 1.45);
                let mode = if self.invert_mask { "backward" } else { "forward" };
                Some(format!("vignette=angle={angle:.2}:mode={mode}"))
            }
            VfxNodeKind::ChromaticAberration => {
                let shift = (1.0 + self.amount * 8.0).round() as i32;
                Some(format!("rgbashift=rh=-{shift}:bh={shift}"))
            }
            VfxNodeKind::GlitchVhs => {
                let shift = (2.0 + self.amount * 12.0).round() as i32;
                let grain = (8.0 + self.amount * 28.0).round() as i32;
                Some(format!("rgbashift=rh=-{shift}:bh={shift}:gv=2,noise=alls={grain}:allf=t"))
            }
            VfxNodeKind::LightLeak => {
                let boost = (0.12 + self.amount * 0.35).clamp(0.05, 0.55);
                Some(format!("colorbalance=rh={boost:.2}:gh={:.2}:bh=-0.08", boost * 0.55))
            }
            VfxNodeKind::LensDistortion => {
                let k1 = ((self.amount - 0.5) * 0.7).clamp(-0.45, 0.45);
                Some(format!("lenscorrection=cx=0.5:cy=0.5:k1={k1:.3}:k2=0.0"))
            }
            VfxNodeKind::CameraShake => {
                let amp = (3.0 + self.amount * 18.0).round() as i32;
                let spd = (self.anim_speed * 12.0).clamp(2.0, 40.0);
                Some(format!(
                    "crop=iw-{}:ih-{}:{amp}+{amp}*sin(t*{spd:.1}):{amp}+{amp}*cos(t*{:.1}),scale=iw+{}:ih+{}",
                    amp * 2,
                    amp * 2,
                    spd * 1.3,
                    amp * 2,
                    amp * 2
                ))
            }
            VfxNodeKind::Kaleidoscope => {
                Some("split[a][b];[b]hflip[bf];[a][bf]blend=all_mode=lighten".to_string())
            }
            VfxNodeKind::DuotoneHalftone => {
                let c = (1.15 + self.amount * 0.45).clamp(1.0, 1.8);
                Some(format!("hue=s=0,colorbalance=rs=0.18:bs=0.35:rh=0.35:gh=0.12:bh=-0.15,eq=contrast={c:.2}"))
            }
            VfxNodeKind::MosaicCensor => {
                let div = (4.0 + self.amount * 26.0).round() as i32;
                Some(format!("scale=iw/{div}:ih/{div}:flags=neighbor,scale=iw*{div}:ih*{div}:flags=neighbor"))
            }
            VfxNodeKind::MagnifierLens => {
                let zoom = (1.2 + self.amount * 1.4).clamp(1.1, 2.6);
                Some(format!("scale=iw*{zoom:.2}:ih*{zoom:.2},crop=iw/{zoom:.2}:ih/{zoom:.2}"))
            }
            VfxNodeKind::Transform => {
                let zoom = (1.0 + (self.amount - 0.5) * 0.8).clamp(0.6, 1.8);
                if (zoom - 1.0).abs() > 0.02 {
                    Some(format!("scale=iw*{zoom:.2}:ih*{zoom:.2},crop=iw/{zoom:.2}:ih/{zoom:.2}"))
                } else {
                    None
                }
            }
            VfxNodeKind::Text3D => {
                let clean = self.text_param.trim().replace('\'', "").replace(':', "\\:");
                if clean.is_empty() {
                    None
                } else {
                    let sz = (28.0 + self.amount * 56.0).round() as u32;
                    Some(format!(
                        "drawtext=text='{clean}':fontcolor=white:fontsize={sz}:shadowcolor=black@0.75:shadowx=4:shadowy=4:x=(w-text_w)/2:y=(h-text_h)/2"
                    ))
                }
            }
            VfxNodeKind::ShapeMask => {
                let pad = (self.amount * 0.22).clamp(0.02, 0.25);
                Some(format!(
                    "drawbox=x=0:y=0:w=iw:h=ih*{pad:.3}:color=black:t=fill,drawbox=x=0:y=ih*{:.3}:w=iw:h=ih*{pad:.3}:color=black:t=fill",
                    1.0 - pad
                ))
            }
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct VfxConnection {
    pub from_node_id: String,
    pub to_node_id: String,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct VfxNodeGraph {
    #[serde(default = "default_vfx_nodes")]
    pub nodes: Vec<VfxNode>,
    #[serde(default = "default_vfx_connections")]
    pub connections: Vec<VfxConnection>,
}

fn default_vfx_nodes() -> Vec<VfxNode> {
    vec![
        VfxNode {
            id: "vfx_in".to_string(),
            kind: VfxNodeKind::MediaIn,
            label: "MediaIn1".to_string(),
            enabled: true,
            pos_x: 50.0,
            pos_y: 120.0,
            amount: 0.5,
            secondary: 0.5,
            text_param: String::new(),
            blend_mode: CompositeMode::Normal,
            invert_mask: false,
            anim_speed: 1.0,
            accent_hex: default_amber_hex(),
        },
        VfxNode {
            id: "vfx_out".to_string(),
            kind: VfxNodeKind::MediaOut,
            label: "MediaOut1".to_string(),
            enabled: true,
            pos_x: 520.0,
            pos_y: 120.0,
            amount: 0.5,
            secondary: 0.5,
            text_param: String::new(),
            blend_mode: CompositeMode::Normal,
            invert_mask: false,
            anim_speed: 1.0,
            accent_hex: default_amber_hex(),
        },
    ]
}

fn default_vfx_connections() -> Vec<VfxConnection> {
    vec![VfxConnection {
        from_node_id: "vfx_in".to_string(),
        to_node_id: "vfx_out".to_string(),
    }]
}

impl Default for VfxNodeGraph {
    fn default() -> Self {
        Self {
            nodes: default_vfx_nodes(),
            connections: default_vfx_connections(),
        }
    }
}

impl VfxNodeGraph {
    /// Walks directed connections from MediaIn to MediaOut and compiles active VFX filters.
    pub fn compile_vf(&self) -> Vec<String> {
        let mut out = Vec::new();
        let mut visited = std::collections::HashSet::new();
        let mut current = self
            .nodes
            .iter()
            .find(|n| n.kind == VfxNodeKind::MediaIn)
            .map(|n| n.id.clone());

        while let Some(cid) = current {
            if !visited.insert(cid.clone()) {
                break;
            }
            if let Some(node) = self.nodes.iter().find(|n| n.id == cid) {
                if let Some(vf) = node.compile_vf() {
                    out.push(vf);
                }
                if node.kind == VfxNodeKind::MediaOut {
                    break;
                }
            }
            current = self
                .connections
                .iter()
                .find(|e| e.from_node_id == cid)
                .map(|e| e.to_node_id.clone());
        }
        out
    }

    /// Inserts a new VFX node inline right before `MediaOut`.
    pub fn insert_node_before_output(&mut self, kind: VfxNodeKind) -> String {
        let id = format!("vfx_{}", &new_id()[..8]);
        let count = self.nodes.len();
        let node = VfxNode {
            id: id.clone(),
            kind,
            label: format!("{}{}", kind.label(), count),
            enabled: true,
            pos_x: (160.0 + ((count.saturating_sub(2)) as f32) * 140.0).min(460.0),
            pos_y: 120.0 + if count % 2 == 0 { 0.0 } else { 36.0 },
            amount: 0.45,
            secondary: 0.35,
            text_param: if kind == VfxNodeKind::ChromaKey {
                "#00FF00".to_string()
            } else if kind == VfxNodeKind::Text3D {
                "LUMACUT 3D TITLE".to_string()
            } else {
                String::new()
            },
            blend_mode: CompositeMode::Normal,
            invert_mask: false,
            anim_speed: 1.0,
            accent_hex: default_amber_hex(),
        };
        let out_id = self
            .nodes
            .iter()
            .find(|n| n.kind == VfxNodeKind::MediaOut)
            .map(|n| n.id.clone())
            .unwrap_or_else(|| "vfx_out".to_string());

        if let Some(edge) = self.connections.iter_mut().find(|e| e.to_node_id == out_id) {
            edge.to_node_id = id.clone();
            self.connections.push(VfxConnection {
                from_node_id: id.clone(),
                to_node_id: out_id,
            });
        }
        self.nodes.push(node);
        id
    }
}

/// Fairlight-style per-track audio channel strip & DSP rack.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AudioTrackChannel {
    pub track_index: usize,
    pub name: String,
    #[serde(default)]
    pub gain_db: f32, // -48.0 .. +12.0 dB
    #[serde(default)]
    pub pan: f32, // -1.0 L .. +1.0 R
    #[serde(default)]
    pub muted: bool,
    #[serde(default)]
    pub solo: bool,
    #[serde(default)]
    pub armed: bool,
    #[serde(default)]
    pub locked: bool,
    // 7-Band Parametric EQ: 60Hz sub + core 5 bands (160Hz, 400Hz, 1kHz, 3kHz, 8kHz) + 14kHz air
    #[serde(default)]
    pub eq_enabled: bool,
    #[serde(default)]
    pub eq_bands_db: [f32; 5],
    #[serde(default)]
    pub eq_sub_60_db: f32,
    #[serde(default)]
    pub eq_air_14k_db: f32,
    // High-Pass & Low-Pass Filters
    #[serde(default)]
    pub high_pass_hz: f32, // 0 = off, else 20..300 Hz
    #[serde(default = "default_lpf_hz")]
    pub low_pass_hz: f32, // 20000 = off, else 2000..20000 Hz
    // Dynamics: Compressor + Limiter + Noise Gate
    #[serde(default)]
    pub compressor_enabled: bool,
    #[serde(default = "default_comp_thr")]
    pub compressor_threshold_db: f32,
    #[serde(default = "default_comp_ratio")]
    pub compressor_ratio: f32,
    #[serde(default = "default_comp_atk")]
    pub comp_attack_ms: f32,
    #[serde(default = "default_comp_rel")]
    pub comp_release_ms: f32,
    #[serde(default)]
    pub comp_makeup_db: f32,
    #[serde(default)]
    pub limiter_enabled: bool,
    #[serde(default = "default_lim_ceil")]
    pub limiter_ceiling_db: f32,
    #[serde(default)]
    pub noise_gate_enabled: bool,
    #[serde(default = "default_gate_thr")]
    pub gate_threshold_db: f32,
    // Creative FX & Cleanup
    #[serde(default)]
    pub reverb_wet: f32, // 0..1
    #[serde(default = "default_reverb_room")]
    pub reverb_room_size: f32, // 0..1
    #[serde(default)]
    pub delay_ms: f32, // 0..600
    #[serde(default = "default_echo_fb")]
    pub echo_feedback: f32, // 0.05..0.85
    #[serde(default)]
    pub auto_duck_db: f32, // -24..0
    #[serde(default)]
    pub deesser_enabled: bool,
    #[serde(default = "default_half")]
    pub deesser_amount: f32,
    #[serde(default)]
    pub noise_reduction_enabled: bool,
    #[serde(default)]
    pub loudnorm_enabled: bool,
    #[serde(default = "default_target_lufs")]
    pub target_lufs: f32, // -14, -16, -23, -9
}

fn default_comp_thr() -> f32 {
    -18.0
}
fn default_comp_ratio() -> f32 {
    3.5
}
fn default_comp_atk() -> f32 {
    12.0
}
fn default_comp_rel() -> f32 {
    140.0
}
fn default_lim_ceil() -> f32 {
    -1.0
}
fn default_gate_thr() -> f32 {
    -38.0
}
fn default_lpf_hz() -> f32 {
    20_000.0
}
fn default_reverb_room() -> f32 {
    0.45
}
fn default_echo_fb() -> f32 {
    0.35
}
fn default_target_lufs() -> f32 {
    -14.0
}

impl AudioTrackChannel {
    pub fn new(track_index: usize) -> Self {
        Self {
            track_index,
            name: format!("Audio {}", track_index + 1),
            gain_db: 0.0,
            pan: 0.0,
            muted: false,
            solo: false,
            armed: false,
            locked: false,
            eq_enabled: false,
            eq_bands_db: [0.0; 5],
            eq_sub_60_db: 0.0,
            eq_air_14k_db: 0.0,
            high_pass_hz: 0.0,
            low_pass_hz: 20_000.0,
            compressor_enabled: false,
            compressor_threshold_db: -18.0,
            compressor_ratio: 3.5,
            comp_attack_ms: 12.0,
            comp_release_ms: 140.0,
            comp_makeup_db: 0.0,
            limiter_enabled: false,
            limiter_ceiling_db: -1.0,
            noise_gate_enabled: false,
            gate_threshold_db: -38.0,
            reverb_wet: 0.0,
            reverb_room_size: 0.45,
            delay_ms: 0.0,
            echo_feedback: 0.35,
            auto_duck_db: 0.0,
            deesser_enabled: false,
            deesser_amount: 0.5,
            noise_reduction_enabled: false,
            loudnorm_enabled: false,
            target_lufs: -14.0,
        }
    }

    /// Compiles this Fairlight channel strip's active DSP rack into real FFmpeg audio filters.
    pub fn compile_af(&self) -> Vec<String> {
        let mut af = Vec::new();
        if self.high_pass_hz > 25.0 {
            af.push(format!("highpass=f={:.0}", self.high_pass_hz.clamp(25.0, 300.0)));
        }
        if self.low_pass_hz < 19_500.0 {
            af.push(format!("lowpass=f={:.0}", self.low_pass_hz.clamp(2000.0, 19500.0)));
        }
        if self.noise_reduction_enabled {
            af.push("highpass=f=80,afftdn=nf=-25".to_string());
        }
        if self.noise_gate_enabled {
            let lin_gate = 10.0_f32.powf(self.gate_threshold_db.clamp(-60.0, -10.0) / 20.0);
            af.push(format!("agate=threshold={lin_gate:.5}:ratio=3"));
        }
        if self.deesser_enabled {
            let cut = -(2.0 + self.deesser_amount.clamp(0.0, 1.0) * 6.0);
            af.push(format!("equalizer=f=6800:width_type=q:w=2.0:g={cut:.1}"));
        }
        if self.eq_enabled {
            if self.eq_sub_60_db.abs() > 0.25 {
                af.push(format!(
                    "equalizer=f=60:width_type=q:w=1.2:g={:.1}",
                    self.eq_sub_60_db.clamp(-12.0, 12.0)
                ));
            }
            const FREQS: [u32; 5] = [80, 250, 1000, 4000, 12000];
            for (freq, gain) in FREQS.iter().zip(self.eq_bands_db.iter()) {
                if gain.abs() > 0.25 {
                    af.push(format!(
                        "equalizer=f={freq}:width_type=q:w=1.2:g={:.1}",
                        gain.clamp(-12.0, 12.0)
                    ));
                }
            }
            if self.eq_air_14k_db.abs() > 0.25 {
                af.push(format!(
                    "equalizer=f=14000:width_type=q:w=1.2:g={:.1}",
                    self.eq_air_14k_db.clamp(-12.0, 12.0)
                ));
            }
        }
        if self.compressor_enabled {
            let lin_thr = 10.0_f32.powf(self.compressor_threshold_db.clamp(-40.0, -2.0) / 20.0);
            let atk = self.comp_attack_ms.clamp(1.0, 100.0);
            let rel = self.comp_release_ms.clamp(20.0, 800.0);
            let mk = 10.0_f32.powf(self.comp_makeup_db.clamp(0.0, 12.0) / 20.0);
            af.push(format!(
                "acompressor=threshold={lin_thr:.4}:ratio={:.1}:attack={atk:.0}:release={rel:.0}:makeup={mk:.2}",
                self.compressor_ratio.clamp(1.2, 12.0)
            ));
        }
        if self.reverb_wet > 0.04 {
            let decay = (0.15 + self.reverb_wet * 0.55).clamp(0.1, 0.75);
            let d1 = (28.0 + self.reverb_room_size.clamp(0.0, 1.0) * 60.0).round() as u32;
            let d2 = d1 * 2;
            af.push(format!("aecho=0.8:0.85:{d1}|{d2}:{decay:.2}|{:.2}", decay * 0.6));
        }
        if self.delay_ms > 20.0 {
            let ms = self.delay_ms.clamp(20.0, 600.0).round() as u32;
            let fb = self.echo_feedback.clamp(0.05, 0.85);
            af.push(format!("aecho=0.8:0.7:{ms}:{fb:.2}"));
        }
        if self.limiter_enabled {
            let lin_lim = 10.0_f32.powf(self.limiter_ceiling_db.clamp(-12.0, -0.1) / 20.0);
            af.push(format!("alimiter=limit={lin_lim:.4}"));
        }
        if self.loudnorm_enabled {
            let lufs = self.target_lufs.clamp(-24.0, -6.0);
            af.push(format!("loudnorm=I={lufs:.0}:TP=-1.0:LRA=11"));
        }
        let total_gain = self.gain_db + self.auto_duck_db.clamp(-24.0, 0.0);
        if total_gain.abs() > 0.1 {
            af.push(format!("volume={:.1}dB", total_gain.clamp(-48.0, 12.0)));
        }
        if self.pan.abs() > 0.04 {
            let l = (1.0 - self.pan.max(0.0)).clamp(0.0, 1.0);
            let r = (1.0 + self.pan.min(0.0)).clamp(0.0, 1.0);
            af.push(format!("pan=stereo|c0={l:.2}*c0|c1={r:.2}*c1"));
        }
        af
    }
}

pub const SUBTITLE_FONT_SIZE_MIN_PX: f32 = 6.0;
pub const SUBTITLE_FONT_SIZE_MAX_PX: f32 = 120.0;
pub const SUBTITLE_FONT_SIZE_DEFAULT_PX: f32 = 16.0;

/// 16 Pro Subtitle Entrance & Exit Transition Presets (parity with Android SubtitleTransitionType).
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum SubtitleTransitionKind {
    None,
    Fade,
    SlideUp,
    SlideDown,
    SlideLeft,
    SlideRight,
    Pop,
    ZoomIn,
    ZoomOut,
    Bounce,
    Flip3D,
    RotateSpin,
    Typewriter,
    GlitchRgb,
    WaveRise,
    BlurFocus,
}

impl Default for SubtitleTransitionKind {
    fn default() -> Self {
        Self::None
    }
}

impl SubtitleTransitionKind {
    pub const ALL: [SubtitleTransitionKind; 16] = [
        SubtitleTransitionKind::None,
        SubtitleTransitionKind::Fade,
        SubtitleTransitionKind::SlideUp,
        SubtitleTransitionKind::SlideDown,
        SubtitleTransitionKind::SlideLeft,
        SubtitleTransitionKind::SlideRight,
        SubtitleTransitionKind::Pop,
        SubtitleTransitionKind::ZoomIn,
        SubtitleTransitionKind::ZoomOut,
        SubtitleTransitionKind::Bounce,
        SubtitleTransitionKind::Flip3D,
        SubtitleTransitionKind::RotateSpin,
        SubtitleTransitionKind::Typewriter,
        SubtitleTransitionKind::GlitchRgb,
        SubtitleTransitionKind::WaveRise,
        SubtitleTransitionKind::BlurFocus,
    ];

    pub fn label(self) -> &'static str {
        match self {
            SubtitleTransitionKind::None => "None",
            SubtitleTransitionKind::Fade => "Fade",
            SubtitleTransitionKind::SlideUp => "Slide Up",
            SubtitleTransitionKind::SlideDown => "Slide Down",
            SubtitleTransitionKind::SlideLeft => "Slide Left",
            SubtitleTransitionKind::SlideRight => "Slide Right",
            SubtitleTransitionKind::Pop => "Pop",
            SubtitleTransitionKind::ZoomIn => "Zoom In",
            SubtitleTransitionKind::ZoomOut => "Zoom Out",
            SubtitleTransitionKind::Bounce => "Bounce",
            SubtitleTransitionKind::Flip3D => "3D Flip",
            SubtitleTransitionKind::RotateSpin => "Spin",
            SubtitleTransitionKind::Typewriter => "Typewriter",
            SubtitleTransitionKind::GlitchRgb => "Glitch RGB",
            SubtitleTransitionKind::WaveRise => "Wave Rise",
            SubtitleTransitionKind::BlurFocus => "Blur Focus",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SubtitleKeyframe {
    pub id: String,
    pub time_offset_ms: u64,
    #[serde(default)]
    pub offset_x: f32,
    #[serde(default)]
    pub offset_y: f32,
    #[serde(default = "default_one")]
    pub scale: f32,
    #[serde(default)]
    pub rotation_deg: f32,
    #[serde(default = "default_one")]
    pub opacity: f32,
}

fn default_sub_anim_in_ms() -> u64 {
    350
}
fn default_sub_anim_out_ms() -> u64 {
    300
}

/// Timed subtitle cue supporting SRT/VTT import, editing, styling, keyframe animation, and export.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct SubtitleCue {
    pub id: String,
    pub start_ms: u64,
    pub end_ms: u64,
    pub text: String,
    #[serde(default)]
    pub track_index: usize,
    #[serde(default)]
    pub speaker: String,
    #[serde(default = "default_lang")]
    pub language: String,
    #[serde(default = "default_sub_size")]
    pub font_size_px: f32,
    #[serde(default = "default_white_hex")]
    pub color_hex: String,
    #[serde(default = "default_true")]
    pub background_plate: bool,
    #[serde(default = "default_sub_pos_y")]
    pub pos_y_norm: f32,
    #[serde(default = "default_true")]
    pub outline_enabled: bool,
    #[serde(default = "default_plate_opacity")]
    pub plate_opacity: f32,
    #[serde(default)]
    pub word_pop: bool,
    // Keyframe Animation & In/Out Transition fields
    #[serde(default)]
    pub entrance_anim: SubtitleTransitionKind,
    #[serde(default)]
    pub exit_anim: SubtitleTransitionKind,
    #[serde(default = "default_sub_anim_in_ms")]
    pub entrance_ms: u64,
    #[serde(default = "default_sub_anim_out_ms")]
    pub exit_ms: u64,
    #[serde(default)]
    pub anim_easing: EasingCurve,
    #[serde(default)]
    pub keyframes: Vec<SubtitleKeyframe>,
}

impl Default for SubtitleCue {
    fn default() -> Self {
        Self {
            id: new_id(),
            start_ms: 0,
            end_ms: 3_000,
            text: String::new(),
            track_index: 0,
            speaker: String::new(),
            language: default_lang(),
            font_size_px: SUBTITLE_FONT_SIZE_DEFAULT_PX,
            color_hex: default_white_hex(),
            background_plate: true,
            pos_y_norm: default_sub_pos_y(),
            outline_enabled: true,
            plate_opacity: default_plate_opacity(),
            word_pop: false,
            entrance_anim: SubtitleTransitionKind::None,
            exit_anim: SubtitleTransitionKind::None,
            entrance_ms: default_sub_anim_in_ms(),
            exit_ms: default_sub_anim_out_ms(),
            anim_easing: EasingCurve::EaseOut,
            keyframes: Vec::new(),
        }
    }
}

fn default_lang() -> String {
    "en".to_string()
}
fn default_sub_size() -> f32 {
    SUBTITLE_FONT_SIZE_DEFAULT_PX
}
fn default_white_hex() -> String {
    "#FFFFFF".to_string()
}
fn default_sub_pos_y() -> f32 {
    0.90
}
fn default_plate_opacity() -> f32 {
    0.72
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct MediaBinFolder {
    pub id: String,
    pub name: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum EasingCurve {
    Linear,
    EaseIn,
    EaseOut,
    EaseInOut,
    Bezier,
    Overshoot,
    Bounce,
}

impl Default for EasingCurve {
    fn default() -> Self {
        Self::EaseInOut
    }
}

impl EasingCurve {
    pub const ALL: [EasingCurve; 7] = [
        EasingCurve::Linear,
        EasingCurve::EaseIn,
        EasingCurve::EaseOut,
        EasingCurve::EaseInOut,
        EasingCurve::Bezier,
        EasingCurve::Overshoot,
        EasingCurve::Bounce,
    ];

    pub fn label(self) -> &'static str {
        match self {
            EasingCurve::Linear => "Linear",
            EasingCurve::EaseIn => "Ease In",
            EasingCurve::EaseOut => "Ease Out",
            EasingCurve::EaseInOut => "Ease In-Out",
            EasingCurve::Bezier => "Cubic Bezier",
            EasingCurve::Overshoot => "Spring Back",
            EasingCurve::Bounce => "Bounce Out",
        }
    }

    pub fn evaluate(self, raw_t: f32) -> f32 {
        self.evaluate_with_handles(raw_t, 0.42, 0.0, 0.58, 1.0)
    }

    pub fn evaluate_with_handles(self, raw_t: f32, x1: f32, y1: f32, x2: f32, y2: f32) -> f32 {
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
            EasingCurve::Bezier => evaluate_cubic_bezier(t, x1, y1, x2, y2),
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

/// Evaluates a standard CSS/NLE cubic Bezier timing curve `P0=(0,0), P1=(x1,y1), P2=(x2,y2), P3=(1,1)`
/// at normalized time `x in [0, 1]` using 16-step monotonic binary search on `x(u) = t`.
pub fn evaluate_cubic_bezier(t: f32, x1: f32, y1: f32, x2: f32, y2: f32) -> f32 {
    let target_x = t.clamp(0.0, 1.0);
    if target_x <= 0.0 {
        return 0.0;
    }
    if target_x >= 1.0 {
        return 1.0;
    }
    let cx1 = x1.clamp(0.0, 1.0);
    let cx2 = x2.clamp(0.0, 1.0);
    let cy1 = y1.clamp(-0.6, 1.6);
    let cy2 = y2.clamp(-0.6, 1.6);

    let bez = |u: f32, p1: f32, p2: f32| -> f32 {
        let inv = 1.0 - u;
        3.0 * inv * inv * u * p1 + 3.0 * inv * u * u * p2 + u * u * u
    };

    let mut lo = 0.0_f32;
    let mut hi = 1.0_f32;
    let mut u = target_x;
    for _ in 0..16 {
        u = 0.5 * (lo + hi);
        let x = bez(u, cx1, cx2);
        if x < target_x {
            lo = u;
        } else {
            hi = u;
        }
    }
    bez(u, cy1, cy2)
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
    #[serde(default = "default_bez_x1")]
    pub bezier_x1: f32,
    #[serde(default)]
    pub bezier_y1: f32,
    #[serde(default = "default_bez_x2")]
    pub bezier_x2: f32,
    #[serde(default = "default_one")]
    pub bezier_y2: f32,
}

fn default_bez_x1() -> f32 {
    0.42
}
fn default_bez_x2() -> f32 {
    0.58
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
            let e = b
                .easing
                .evaluate_with_handles(t, b.bezier_x1, b.bezier_y1, b.bezier_x2, b.bezier_y2);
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
    // Schema v6 metadata & media management fields
    #[serde(default)]
    pub folder_id: Option<String>,
    #[serde(default)]
    pub tags: Vec<String>,
    #[serde(default = "default_fps_f32")]
    pub fps: f32,
    #[serde(default)]
    pub video_codec: String,
    #[serde(default)]
    pub audio_codec: String,
    #[serde(default)]
    pub audio_channels: u32,
    #[serde(default)]
    pub file_size_bytes: u64,
    #[serde(default)]
    pub file_hash: String,
    #[serde(default)]
    pub thumbnail_path: Option<String>,
    /// Optional generated bucket ("speech", "processed") for the Media Pool tree.
    #[serde(default)]
    pub generated_category: Option<String>,
}

fn default_fps_f32() -> f32 {
    30.0
}

impl MediaAsset {
    pub fn is_high_res_4k(&self) -> bool {
        self.kind == MediaKind::Video
            && (self.width.max(self.height) >= 2560 || self.width.min(self.height) >= 1440)
    }

    pub fn is_missing(&self) -> bool {
        !std::path::Path::new(&self.file_path).exists()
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
    // Schema v6 pro controls: Crop, Anchor, Composite, Stabilization, Color & VFX Node Graphs
    #[serde(default)]
    pub crop_left: f32,
    #[serde(default)]
    pub crop_right: f32,
    #[serde(default)]
    pub crop_top: f32,
    #[serde(default)]
    pub crop_bottom: f32,
    #[serde(default = "default_half")]
    pub anchor_x: f32,
    #[serde(default = "default_half")]
    pub anchor_y: f32,
    #[serde(default)]
    pub composite_mode: CompositeMode,
    #[serde(default)]
    pub stabilize_enabled: bool,
    #[serde(default)]
    pub color_graph: ColorGradeGraph,
    #[serde(default)]
    pub vfx_graph: VfxNodeGraph,
    // Schema v7 expanded Inspector controls (Video, Audio, Effects, Transitions)
    #[serde(default)]
    pub crop_feather: f32,
    #[serde(default)]
    pub vignette_amount: f32,
    #[serde(default)]
    pub sharpen_amount: f32,
    #[serde(default)]
    pub blur_amount: f32,
    #[serde(default)]
    pub temperature: f32,
    #[serde(default)]
    pub tint: f32,
    #[serde(default)]
    pub highlights: f32,
    #[serde(default)]
    pub shadows: f32,
    #[serde(default = "default_chroma_blend")]
    pub chroma_key_blend: f32,
    #[serde(default)]
    pub chroma_spill_suppress: bool,
    #[serde(default = "default_chroma_spill_amount")]
    pub chroma_key_spill: f32,
    #[serde(default)]
    pub incoming_transition_id: Option<String>,
    #[serde(default)]
    pub incoming_transition_duration_ms: Option<u64>,
    #[serde(default)]
    pub incoming_transition_curve: Option<EasingCurve>,
    #[serde(default)]
    pub transition_curve: EasingCurve,
    #[serde(default)]
    pub retime_optical_flow: bool,
    #[serde(default = "default_one")]
    pub effect_intensity: f32,
    #[serde(default)]
    pub effect_bypass: bool,
    #[serde(default)]
    pub audio_pan: f32,
    #[serde(default)]
    pub audio_pitch_semitones: f32,
    #[serde(default)]
    pub audio_ducking: bool,
}

fn default_chroma_blend() -> f32 {
    0.12
}
fn default_chroma_spill_amount() -> f32 {
    0.45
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

    /// Detects whether the configured Chroma Key color is blue-dominant or green-dominant
    /// for FFmpeg `despill=type=...` spill suppression.
    pub fn chroma_despill_type(&self) -> &'static str {
        let [_, g, b] = parse_hex_rgb(&self.chroma_key_color_hex);
        if b > g {
            "blue"
        } else {
            "green"
        }
    }

    /// Compiles the live FFmpeg/libmpv Chroma Key + Spill Suppression video filter chain.
    pub fn build_chroma_key_vf(&self) -> Option<String> {
        if !self.chroma_key_enabled {
            return None;
        }
        let rgb = parse_hex_rgb(&self.chroma_key_color_hex);
        let hex = format!("{:02X}{:02X}{:02X}", rgb[0], rgb[1], rgb[2]);
        let sim = self.chroma_key_similarity.clamp(0.01, 0.70);
        let blend = self.chroma_key_blend.clamp(0.00, 0.45);
        let mut chain = format!("chromakey=0x{hex}:{sim:.3}:{blend:.3}");
        if self.chroma_spill_suppress && self.chroma_key_spill > 0.01 {
            let spill = self.chroma_key_spill.clamp(0.01, 1.0);
            let dtype = self.chroma_despill_type();
            chain.push_str(&format!(",despill=type={dtype}:mix={spill:.2}:expand=0.1"));
        }
        Some(chain)
    }
}

/// Parses `#RRGGBB` or `RRGGBB` into `[r, g, b]`, defaulting to chroma green `#00B140`.
pub fn parse_hex_rgb(hex: &str) -> [u8; 3] {
    let clean = hex.trim().trim_start_matches('#');
    if clean.len() == 6 {
        if let (Ok(r), Ok(g), Ok(b)) = (
            u8::from_str_radix(&clean[0..2], 16),
            u8::from_str_radix(&clean[2..4], 16),
            u8::from_str_radix(&clean[4..6], 16),
        ) {
            return [r, g, b];
        }
    }
    [0, 177, 64]
}

/// Formats `[r, g, b]` into an uppercase `#RRGGBB` string.
pub fn format_hex_rgb(rgb: [u8; 3]) -> String {
    format!("#{:02X}{:02X}{:02X}", rgb[0], rgb[1], rgb[2])
}

#[derive(Debug, Clone)]
pub struct PlacedVideoClip {
    pub clip: VideoClip,
    pub start_ms: u64,
    pub end_ms: u64,
}

/// Resolved transition specification for either a V1 cut seam or a first-clip opening transition.
#[derive(Debug, Clone, PartialEq)]
pub struct ResolvedTransitionSpec {
    pub transition_id: String,
    pub duration_ms: u64,
    pub easing: EasingCurve,
    pub from_incoming_override: bool,
}

/// Live evaluated transition window at a specific timeline playhead timestamp.
#[derive(Debug, Clone, PartialEq)]
pub struct ActiveTransitionWindow {
    pub transition_id: String,
    pub duration_ms: u64,
    pub easing: EasingCurve,
    pub start_ms: u64,
    pub end_ms: u64,
    pub raw_progress: f32,
    pub eased_progress: f32,
    pub is_opening: bool,
    pub from_incoming_override: bool,
}

/// Clamps a requested transition duration safely against participating clip lengths (`<= 45%`).
/// Returns `0` when a clip is too short to host a valid transition (< 220ms).
pub fn clamp_transition_duration_ms(requested_ms: u64, clip_a_ms: u64, clip_b_ms: u64) -> u64 {
    let shortest = clip_a_ms.min(clip_b_ms);
    let max_safe = (shortest * 45) / 100;
    if max_safe < 100 {
        return 0;
    }
    requested_ms.clamp(100, max_safe)
}

/// Resolves the effective transition at the cut between `prev_clip` (outgoing) and `next_clip` (incoming).
/// Precedence: `next_clip.incoming_transition_id` overrides `prev_clip.transition_id` when set.
pub fn resolve_v1_seam_transition(
    prev_clip: &VideoClip,
    next_clip: &VideoClip,
) -> Option<ResolvedTransitionSpec> {
    let (id, raw_dur, easing, from_incoming) = if let Some(ref in_id) =
        next_clip.incoming_transition_id
    {
        if !in_id.trim().is_empty() {
            (
                in_id.clone(),
                next_clip
                    .incoming_transition_duration_ms
                    .unwrap_or(next_clip.transition_duration_ms),
                next_clip
                    .incoming_transition_curve
                    .unwrap_or(next_clip.transition_curve),
                true,
            )
        } else if let Some(ref out_id) = prev_clip.transition_id {
            if out_id.trim().is_empty() {
                return None;
            }
            (
                out_id.clone(),
                prev_clip.transition_duration_ms,
                prev_clip.transition_curve,
                false,
            )
        } else {
            return None;
        }
    } else if let Some(ref out_id) = prev_clip.transition_id {
        if out_id.trim().is_empty() {
            return None;
        }
        (
            out_id.clone(),
            prev_clip.transition_duration_ms,
            prev_clip.transition_curve,
            false,
        )
    } else {
        return None;
    };

    let dur = clamp_transition_duration_ms(raw_dur, prev_clip.duration_ms(), next_clip.duration_ms());
    if dur == 0 {
        return None;
    }
    Some(ResolvedTransitionSpec {
        transition_id: id,
        duration_ms: dur,
        easing,
        from_incoming_override: from_incoming,
    })
}

/// Resolves an opening incoming transition applied to the very first V1 clip.
pub fn resolve_opening_transition(first_clip: &VideoClip) -> Option<ResolvedTransitionSpec> {
    let in_id = first_clip.incoming_transition_id.as_deref()?.trim();
    if in_id.is_empty() {
        return None;
    }
    let raw_dur = first_clip
        .incoming_transition_duration_ms
        .unwrap_or(first_clip.transition_duration_ms);
    let dur = clamp_transition_duration_ms(raw_dur, first_clip.duration_ms(), first_clip.duration_ms());
    if dur == 0 {
        return None;
    }
    Some(ResolvedTransitionSpec {
        transition_id: in_id.to_string(),
        duration_ms: dur,
        easing: first_clip
            .incoming_transition_curve
            .unwrap_or(first_clip.transition_curve),
        from_incoming_override: true,
    })
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroPlatform {
    YouTube,
    Instagram,
    DualSocial,
}

impl Default for OutroPlatform {
    fn default() -> Self {
        Self::YouTube
    }
}

impl OutroPlatform {
    pub const ALL: [OutroPlatform; 3] = [
        OutroPlatform::YouTube,
        OutroPlatform::Instagram,
        OutroPlatform::DualSocial,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroPlatform::YouTube => "YouTube",
            OutroPlatform::Instagram => "Instagram",
            OutroPlatform::DualSocial => "YouTube + Instagram",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroMotion {
    None,
    SlideUp,
    SlideLeft,
    ZoomPop,
    ElasticBounce,
    Swing3D,
    CinematicDrift,
    Flip3D,
    CurtainReveal,
    SpiralSpin,
    PulseDrop,
    GlideRight,
}

impl Default for OutroMotion {
    fn default() -> Self {
        Self::SlideUp
    }
}

impl OutroMotion {
    pub const ALL: [OutroMotion; 12] = [
        OutroMotion::None,
        OutroMotion::SlideUp,
        OutroMotion::SlideLeft,
        OutroMotion::ZoomPop,
        OutroMotion::ElasticBounce,
        OutroMotion::Swing3D,
        OutroMotion::CinematicDrift,
        OutroMotion::Flip3D,
        OutroMotion::CurtainReveal,
        OutroMotion::SpiralSpin,
        OutroMotion::PulseDrop,
        OutroMotion::GlideRight,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroMotion::None => "Static",
            OutroMotion::SlideUp => "Slide Up",
            OutroMotion::SlideLeft => "Slide Left",
            OutroMotion::ZoomPop => "Zoom Pop",
            OutroMotion::ElasticBounce => "Elastic Bounce",
            OutroMotion::Swing3D => "3D Swing",
            OutroMotion::CinematicDrift => "Cinematic Drift",
            OutroMotion::Flip3D => "3D Flip",
            OutroMotion::CurtainReveal => "Curtain Reveal",
            OutroMotion::SpiralSpin => "Spiral Spin",
            OutroMotion::PulseDrop => "Pulse Drop",
            OutroMotion::GlideRight => "Glide Right",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroExitMotion {
    FadeOut,
    SlideDown,
    ZoomOut,
    WhipLeft,
    Instant,
}

impl Default for OutroExitMotion {
    fn default() -> Self {
        Self::FadeOut
    }
}

impl OutroExitMotion {
    pub const ALL: [OutroExitMotion; 5] = [
        OutroExitMotion::FadeOut,
        OutroExitMotion::SlideDown,
        OutroExitMotion::ZoomOut,
        OutroExitMotion::WhipLeft,
        OutroExitMotion::Instant,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroExitMotion::FadeOut => "Fade Out",
            OutroExitMotion::SlideDown => "Slide Down",
            OutroExitMotion::ZoomOut => "Zoom Out",
            OutroExitMotion::WhipLeft => "Whip Left",
            OutroExitMotion::Instant => "Cut",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum TextAppearEffect {
    None,
    Typewriter,
    LetterReveal,
    WordPop,
    FadeRise,
    GlitchReveal,
    NeonPulse,
    ScaleBlurIn,
    WaveCascade,
    CinematicTracking,
}

impl Default for TextAppearEffect {
    fn default() -> Self {
        Self::Typewriter
    }
}

impl TextAppearEffect {
    pub const ALL: [TextAppearEffect; 10] = [
        TextAppearEffect::None,
        TextAppearEffect::Typewriter,
        TextAppearEffect::LetterReveal,
        TextAppearEffect::WordPop,
        TextAppearEffect::FadeRise,
        TextAppearEffect::GlitchReveal,
        TextAppearEffect::NeonPulse,
        TextAppearEffect::ScaleBlurIn,
        TextAppearEffect::WaveCascade,
        TextAppearEffect::CinematicTracking,
    ];

    pub fn label(self) -> &'static str {
        match self {
            TextAppearEffect::None => "Instant",
            TextAppearEffect::Typewriter => "Typewriter",
            TextAppearEffect::LetterReveal => "Letter Reveal",
            TextAppearEffect::WordPop => "Word Pop",
            TextAppearEffect::FadeRise => "Fade & Rise",
            TextAppearEffect::GlitchReveal => "Glitch Reveal",
            TextAppearEffect::NeonPulse => "Neon Pulse",
            TextAppearEffect::ScaleBlurIn => "Scale Blur-In",
            TextAppearEffect::WaveCascade => "Wave Cascade",
            TextAppearEffect::CinematicTracking => "Wide Tracking",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroBgStyle {
    DarkGlass,
    NeonGradient,
    VignetteBanner,
    MinimalTransparent,
    CyberGrid,
    SunsetGradient,
    FilmLetterbox,
    SpotlightGlow,
}

impl Default for OutroBgStyle {
    fn default() -> Self {
        Self::DarkGlass
    }
}

impl OutroBgStyle {
    pub const ALL: [OutroBgStyle; 8] = [
        OutroBgStyle::DarkGlass,
        OutroBgStyle::NeonGradient,
        OutroBgStyle::VignetteBanner,
        OutroBgStyle::MinimalTransparent,
        OutroBgStyle::CyberGrid,
        OutroBgStyle::SunsetGradient,
        OutroBgStyle::FilmLetterbox,
        OutroBgStyle::SpotlightGlow,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroBgStyle::DarkGlass => "Dark Glass",
            OutroBgStyle::NeonGradient => "Neon Grad",
            OutroBgStyle::VignetteBanner => "Cinema Vignette",
            OutroBgStyle::MinimalTransparent => "Minimal",
            OutroBgStyle::CyberGrid => "Cyber Grid",
            OutroBgStyle::SunsetGradient => "Sunset Grad",
            OutroBgStyle::FilmLetterbox => "Letterbox",
            OutroBgStyle::SpotlightGlow => "Spotlight",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroFontStyle {
    ModernSans,
    CinemaSerif,
    TechMono,
    BoldDisplay,
    Editorial,
}

impl Default for OutroFontStyle {
    fn default() -> Self {
        Self::ModernSans
    }
}

impl OutroFontStyle {
    pub const ALL: [OutroFontStyle; 5] = [
        OutroFontStyle::ModernSans,
        OutroFontStyle::CinemaSerif,
        OutroFontStyle::TechMono,
        OutroFontStyle::BoldDisplay,
        OutroFontStyle::Editorial,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroFontStyle::ModernSans => "Modern Sans",
            OutroFontStyle::CinemaSerif => "Cinema Serif",
            OutroFontStyle::TechMono => "Tech Mono",
            OutroFontStyle::BoldDisplay => "Bold Display",
            OutroFontStyle::Editorial => "Editorial",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum OutroIconKind {
    None,
    Bell,
    PlayButton,
    Heart,
    Star,
    Sparkle,
    Verified,
    Camera,
    Crown,
    Flame,
    Bolt,
    Trophy,
}

impl Default for OutroIconKind {
    fn default() -> Self {
        Self::Bell
    }
}

impl OutroIconKind {
    pub const ALL: [OutroIconKind; 12] = [
        OutroIconKind::None,
        OutroIconKind::Bell,
        OutroIconKind::PlayButton,
        OutroIconKind::Heart,
        OutroIconKind::Star,
        OutroIconKind::Sparkle,
        OutroIconKind::Verified,
        OutroIconKind::Camera,
        OutroIconKind::Crown,
        OutroIconKind::Flame,
        OutroIconKind::Bolt,
        OutroIconKind::Trophy,
    ];

    pub fn label(self) -> &'static str {
        match self {
            OutroIconKind::None => "None",
            OutroIconKind::Bell => "Bell",
            OutroIconKind::PlayButton => "Play",
            OutroIconKind::Heart => "Heart",
            OutroIconKind::Star => "Star",
            OutroIconKind::Sparkle => "Sparkle",
            OutroIconKind::Verified => "Verified",
            OutroIconKind::Camera => "Camera",
            OutroIconKind::Crown => "Crown",
            OutroIconKind::Flame => "Flame",
            OutroIconKind::Bolt => "Bolt",
            OutroIconKind::Trophy => "Trophy",
        }
    }

    pub fn glyph(self) -> &'static str {
        match self {
            OutroIconKind::None => "",
            OutroIconKind::Bell => "🔔",
            OutroIconKind::PlayButton => "▶",
            OutroIconKind::Heart => "♥",
            OutroIconKind::Star => "★",
            OutroIconKind::Sparkle => "✦",
            OutroIconKind::Verified => "✔",
            OutroIconKind::Camera => "🎬",
            OutroIconKind::Crown => "👑",
            OutroIconKind::Flame => "🔥",
            OutroIconKind::Bolt => "⚡",
            OutroIconKind::Trophy => "🏆",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum LogoFrameShape {
    Circle,
    RoundedSquare,
    Pill,
    Raw,
}

impl Default for LogoFrameShape {
    fn default() -> Self {
        Self::Circle
    }
}

impl LogoFrameShape {
    pub const ALL: [LogoFrameShape; 4] = [
        LogoFrameShape::Circle,
        LogoFrameShape::RoundedSquare,
        LogoFrameShape::Pill,
        LogoFrameShape::Raw,
    ];

    pub fn label(self) -> &'static str {
        match self {
            LogoFrameShape::Circle => "Circle",
            LogoFrameShape::RoundedSquare => "Rounded",
            LogoFrameShape::Pill => "Pill Badge",
            LogoFrameShape::Raw => "Raw",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum LogoEntrancePreset {
    None,
    PopIn,
    ZoomDrop,
    SpinIn,
    SpiralPop,
    ElasticTilt,
}

impl Default for LogoEntrancePreset {
    fn default() -> Self {
        Self::PopIn
    }
}

impl LogoEntrancePreset {
    pub const ALL: [LogoEntrancePreset; 6] = [
        LogoEntrancePreset::None,
        LogoEntrancePreset::PopIn,
        LogoEntrancePreset::ZoomDrop,
        LogoEntrancePreset::SpinIn,
        LogoEntrancePreset::SpiralPop,
        LogoEntrancePreset::ElasticTilt,
    ];

    pub fn label(self) -> &'static str {
        match self {
            LogoEntrancePreset::None => "None",
            LogoEntrancePreset::PopIn => "Pop In",
            LogoEntrancePreset::ZoomDrop => "Zoom Drop",
            LogoEntrancePreset::SpinIn => "Spin In",
            LogoEntrancePreset::SpiralPop => "Spiral Pop",
            LogoEntrancePreset::ElasticTilt => "Elastic Tilt",
        }
    }

    /// Returns `(start_scale, start_rotation_deg, duration_ms, easing)` defaults for this preset.
    pub fn default_params(self) -> (f32, f32, u64, EasingCurve) {
        match self {
            LogoEntrancePreset::None => (1.0, 0.0, 400, EasingCurve::EaseOut),
            LogoEntrancePreset::PopIn => (0.25, 0.0, 520, EasingCurve::Overshoot),
            LogoEntrancePreset::ZoomDrop => (1.85, 0.0, 560, EasingCurve::EaseOut),
            LogoEntrancePreset::SpinIn => (0.40, -180.0, 620, EasingCurve::EaseOut),
            LogoEntrancePreset::SpiralPop => (0.20, -360.0, 720, EasingCurve::Overshoot),
            LogoEntrancePreset::ElasticTilt => (0.65, -28.0, 680, EasingCurve::Bounce),
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq)]
pub struct LogoEntranceEval {
    pub scale_mul: f32,
    pub rotation_deg: f32,
    pub alpha_mul: f32,
}

/// Evaluates entrance scale multiplier, rotation angle (degrees), and alpha fade for a channel logo.
pub fn evaluate_logo_entrance(
    preset: LogoEntrancePreset,
    start_scale: f32,
    start_rotation_deg: f32,
    duration_ms: u64,
    easing: EasingCurve,
    elapsed_ms: u64,
) -> LogoEntranceEval {
    let s0 = start_scale.clamp(0.10, 2.50);
    let r0 = start_rotation_deg.clamp(-360.0, 360.0);
    let has_custom_motion = (s0 - 1.0).abs() > 0.01 || r0.abs() > 0.5;
    if preset == LogoEntrancePreset::None && !has_custom_motion {
        return LogoEntranceEval {
            scale_mul: 1.0,
            rotation_deg: 0.0,
            alpha_mul: 1.0,
        };
    }
    let dur = duration_ms.clamp(150, 2_000) as f32;
    let raw_t = (elapsed_ms as f32 / dur).clamp(0.0, 1.0);
    if raw_t >= 1.0 {
        return LogoEntranceEval {
            scale_mul: 1.0,
            rotation_deg: 0.0,
            alpha_mul: 1.0,
        };
    }
    let e = easing.evaluate(raw_t);
    let scale_mul = (s0 + (1.0 - s0) * e).clamp(0.08, 3.0);
    let rotation_deg = r0 * (1.0 - e);
    let alpha_mul = (raw_t * 2.2).clamp(0.0, 1.0);
    LogoEntranceEval {
        scale_mul,
        rotation_deg,
        alpha_mul,
    }
}

fn default_logo_entrance_start_scale() -> f32 {
    0.25
}
fn default_logo_entrance_dur_ms() -> u64 {
    550
}
fn default_logo_entrance_easing() -> EasingCurve {
    EasingCurve::Overshoot
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct CustomOutroConfig {
    pub platform: OutroPlatform,
    pub channel_name: String,
    pub handle: String,
    pub cta_text: String,
    pub accent_hex: String,
    pub bg_style: OutroBgStyle,
    pub motion: OutroMotion,
    pub text_effect: TextAppearEffect,
    #[serde(default = "default_true")]
    pub glow_halo: bool,
    #[serde(default = "default_true")]
    pub accent_bar: bool,
    #[serde(default = "default_true")]
    pub sparkle_fx: bool,
    #[serde(default = "default_true")]
    pub drop_shadow: bool,
    // Pro Outro Studio extensions
    #[serde(default)]
    pub exit_motion: OutroExitMotion,
    #[serde(default)]
    pub font_style: OutroFontStyle,
    #[serde(default = "default_true")]
    pub bold: bool,
    #[serde(default)]
    pub italic: bool,
    #[serde(default)]
    pub uppercase: bool,
    #[serde(default = "default_white_hex")]
    pub text_color_hex: String,
    #[serde(default = "default_outro_bg2")]
    pub bg_secondary_hex: String,
    #[serde(default)]
    pub icon_kind: OutroIconKind,
    #[serde(default)]
    pub logo_path: Option<String>,
    #[serde(default)]
    pub logo_shape: LogoFrameShape,
    #[serde(default = "default_logo_scale")]
    pub logo_scale: f32,
    #[serde(default = "default_true")]
    pub logo_glow: bool,
    // Channel Logo Entrance Scaling & Rotation
    #[serde(default)]
    pub logo_entrance_preset: LogoEntrancePreset,
    #[serde(default = "default_logo_entrance_start_scale")]
    pub logo_entrance_start_scale: f32,
    #[serde(default)]
    pub logo_entrance_start_rotation_deg: f32,
    #[serde(default = "default_logo_entrance_dur_ms")]
    pub logo_entrance_duration_ms: u64,
    #[serde(default = "default_logo_entrance_easing")]
    pub logo_entrance_easing: EasingCurve,
}

fn default_outro_bg2() -> String {
    "#0D111A".to_string()
}
fn default_logo_scale() -> f32 {
    0.22
}

impl Default for CustomOutroConfig {
    fn default() -> Self {
        Self {
            platform: OutroPlatform::YouTube,
            channel_name: "Your Channel Name".to_string(),
            handle: "@yourhandle".to_string(),
            cta_text: "SUBSCRIBE & HIT THE BELL".to_string(),
            accent_hex: "#FF2D55".to_string(),
            bg_style: OutroBgStyle::DarkGlass,
            motion: OutroMotion::SlideUp,
            text_effect: TextAppearEffect::Typewriter,
            glow_halo: true,
            accent_bar: true,
            sparkle_fx: true,
            drop_shadow: true,
            exit_motion: OutroExitMotion::FadeOut,
            font_style: OutroFontStyle::ModernSans,
            bold: true,
            italic: false,
            uppercase: false,
            text_color_hex: "#FFFFFF".to_string(),
            bg_secondary_hex: default_outro_bg2(),
            icon_kind: OutroIconKind::Bell,
            logo_path: None,
            logo_shape: LogoFrameShape::Circle,
            logo_scale: default_logo_scale(),
            logo_glow: true,
            logo_entrance_preset: LogoEntrancePreset::PopIn,
            logo_entrance_start_scale: default_logo_entrance_start_scale(),
            logo_entrance_start_rotation_deg: 0.0,
            logo_entrance_duration_ms: default_logo_entrance_dur_ms(),
            logo_entrance_easing: default_logo_entrance_easing(),
        }
    }
}

/// Standalone persistent Channel Logo Overlay placed over the timeline & exported via FFmpeg.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct StandaloneLogoConfig {
    #[serde(default)]
    pub enabled: bool,
    #[serde(default)]
    pub logo_path: Option<String>,
    #[serde(default = "default_logo_corner")]
    pub position: WatermarkPosition,
    #[serde(default = "default_standalone_logo_scale")]
    pub scale: f32, // 0.05..0.50 of canvas height
    #[serde(default = "default_logo_opacity")]
    pub opacity: f32, // 0.10..1.0
    #[serde(default)]
    pub shape: LogoFrameShape,
    #[serde(default = "default_true")]
    pub show_border: bool,
    #[serde(default = "default_white_hex")]
    pub border_hex: String,
    #[serde(default)]
    pub glow: bool,
    #[serde(default = "default_logo_fade_ms")]
    pub fade_ms: u64,
    #[serde(default)]
    pub label_text: String,
    // Entrance Scaling & Rotation
    #[serde(default)]
    pub entrance_preset: LogoEntrancePreset,
    #[serde(default = "default_logo_entrance_start_scale")]
    pub entrance_start_scale: f32,
    #[serde(default)]
    pub entrance_start_rotation_deg: f32,
    #[serde(default = "default_logo_entrance_dur_ms")]
    pub entrance_duration_ms: u64,
    #[serde(default = "default_logo_entrance_easing")]
    pub entrance_easing: EasingCurve,
}

fn default_logo_corner() -> WatermarkPosition {
    WatermarkPosition::TopRight
}
fn default_standalone_logo_scale() -> f32 {
    0.14
}
fn default_logo_opacity() -> f32 {
    0.92
}
fn default_logo_fade_ms() -> u64 {
    300
}

impl Default for StandaloneLogoConfig {
    fn default() -> Self {
        Self {
            enabled: false,
            logo_path: None,
            position: WatermarkPosition::TopRight,
            scale: default_standalone_logo_scale(),
            opacity: default_logo_opacity(),
            shape: LogoFrameShape::Circle,
            show_border: true,
            border_hex: "#FFFFFF".to_string(),
            glow: false,
            fade_ms: default_logo_fade_ms(),
            label_text: String::new(),
            entrance_preset: LogoEntrancePreset::PopIn,
            entrance_start_scale: default_logo_entrance_start_scale(),
            entrance_start_rotation_deg: 0.0,
            entrance_duration_ms: default_logo_entrance_dur_ms(),
            entrance_easing: default_logo_entrance_easing(),
        }
    }
}

fn default_title_align() -> u8 {
    1
}
fn default_title_black_hex() -> String {
    "#000000".to_string()
}
fn default_title_outline_w() -> f32 {
    2.0
}
fn default_title_plate_hex() -> String {
    "#0A0C10".to_string()
}
fn default_title_plate_radius() -> f32 {
    8.0
}
fn default_title_in_ms() -> u64 {
    650
}
fn default_title_out_ms() -> u64 {
    450
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct TextOverlay {
    pub id: String,
    pub text: String,
    #[serde(default)]
    pub subtitle: String,
    #[serde(default)]
    pub track_index: usize,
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
    #[serde(default)]
    pub italic: bool,
    #[serde(default)]
    pub uppercase: bool,
    #[serde(default)]
    pub font_style: OutroFontStyle,
    #[serde(default = "default_title_align")]
    pub alignment: u8,
    #[serde(default = "default_one")]
    pub opacity: f32,
    #[serde(default = "default_one")]
    pub scale: f32,
    #[serde(default)]
    pub rotation_deg: f32,
    #[serde(default)]
    pub letter_spacing: f32,
    #[serde(default)]
    pub outline_enabled: bool,
    #[serde(default = "default_title_black_hex")]
    pub outline_color_hex: String,
    #[serde(default = "default_title_outline_w")]
    pub outline_width: f32,
    #[serde(default = "default_true")]
    pub shadow_enabled: bool,
    pub background_plate: bool,
    #[serde(default = "default_title_plate_hex")]
    pub plate_color_hex: String,
    #[serde(default = "default_plate_opacity")]
    pub plate_opacity: f32,
    #[serde(default = "default_title_plate_radius")]
    pub plate_radius: f32,
    #[serde(default)]
    pub motion: OutroMotion,
    #[serde(default)]
    pub exit_motion: OutroExitMotion,
    #[serde(default = "default_title_in_ms")]
    pub entrance_ms: u64,
    #[serde(default = "default_title_out_ms")]
    pub exit_ms: u64,
    #[serde(default)]
    pub text_effect: TextAppearEffect,
    #[serde(default)]
    pub outro: Option<CustomOutroConfig>,
}

impl Default for TextOverlay {
    fn default() -> Self {
        Self {
            id: new_id(),
            text: "CREATOR TITLE".to_string(),
            subtitle: String::new(),
            track_index: 0,
            start_time_ms: 0,
            duration_ms: 4_000,
            font_size_px: 44.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.5,
            pos_y_norm: 0.80,
            bold: true,
            italic: false,
            uppercase: false,
            font_style: OutroFontStyle::ModernSans,
            alignment: 1,
            opacity: 1.0,
            scale: 1.0,
            rotation_deg: 0.0,
            letter_spacing: 0.0,
            outline_enabled: false,
            outline_color_hex: "#000000".to_string(),
            outline_width: 2.0,
            shadow_enabled: true,
            background_plate: true,
            plate_color_hex: "#0A0C10".to_string(),
            plate_opacity: 0.72,
            plate_radius: 8.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            entrance_ms: 650,
            exit_ms: 450,
            text_effect: TextAppearEffect::FadeRise,
            outro: None,
        }
    }
}

pub const TITLE_PRESET_CATEGORIES: &[&str] = &[
    "All", "Broadcast", "Social", "Cinema", "Tech", "Podcast", "Minimal", "Kinetic", "Motion GFX",
];

pub const TITLE_PRESET_LABELS: &[(&str, &str)] = &[
    ("Lower Third Clean", "Slide Up + Subtitle Plate"),
    ("Bold Center Hook", "Zoom Pop + Word Reveal"),
    ("Typewriter Chapter", "Mono Typewriter + Slide"),
    ("Neon Gaming Callout", "Glitch + Cyan Outline"),
    ("Editorial Subtitle", "Minimal Serif + Fade"),
    ("Kinetic Split Bar", "Spring Bounce + Amber Plate"),
    ("Breaking News Bar", "Broadcast Red Lower Third"),
    ("Live Score Bug", "Top-Left Match Scoreboard"),
    ("Guest Nameplate", "Host / Speaker Bio Strap"),
    ("News Ticker Strip", "Bottom Amber Update Bar"),
    ("Viral 3s Hook", "Impact Yellow Opener"),
    ("Drop Alert Badge", "Pink Launch Callout Pill"),
    ("Comment Prompt", "Violet Question Card"),
    ("Follow CTA Pill", "Emerald Action Badge"),
    ("Epic Trailer Title", "Anamorphic Gold Serif"),
    ("Location Stamp", "Documentary Place & Date"),
    ("Festival Credit", "Wide-Track Opening Title"),
    ("HUD Telemetry", "Cyan Camera Spec Readout"),
    ("Neon Synth Title", "Electric Magenta Headline"),
    ("Spec Callout", "Tech Review Feature Chip"),
    ("Podcast Episode Tag", "EP Number Studio Pill"),
    ("Podcast Pull Quote", "Centered Serif Insight"),
    ("Minimal Date Stamp", "Subtle Journal Timestamp"),
    ("Hairline Lower", "Clean Modern Subtitle"),
    ("Beat Impact", "Double-pulse hook title"),
    ("Elastic Hook", "Rubber-band reel opener"),
    ("Stomp Headline", "Angled punchy callout"),
    ("Flash Cut Title", "Strobe hype opener"),
    ("Spin Drop Card", "Rotating energetic title"),
    ("Spiral Opener", "Twisting reveal title"),
    ("Hero Slam", "Massive zoom-out impact"),
    ("Cascade Wave", "Rolling lyric-style line"),
    ("Subscribe Alert", "Animated bell & CTA strip"),
    ("Social Stack", "Multi-platform @handle bar"),
    ("Chapter Slate", "Numbered scene card"),
    ("Stat Callout", "Metric highlight badge"),
    ("Split Lower 3rd", "Speaker & role card"),
    ("Cinema Timecode", "Live REC viewfinder tag"),
    ("Step Indicator", "Tutorial step marker"),
    ("Countdown Slate", "Starting soon bumper"),
];

pub const TITLE_PRESET_CAT_OF: &[&str] = &[
    "Broadcast", "Social", "Cinema", "Tech", "Minimal", "Social",
    "Broadcast", "Broadcast", "Broadcast", "Broadcast",
    "Social", "Social", "Social", "Social",
    "Cinema", "Cinema", "Cinema",
    "Tech", "Tech", "Tech",
    "Podcast", "Podcast",
    "Minimal", "Minimal",
    "Kinetic", "Kinetic", "Kinetic", "Kinetic",
    "Kinetic", "Kinetic", "Kinetic", "Kinetic",
    "Motion GFX", "Motion GFX", "Motion GFX", "Motion GFX",
    "Motion GFX", "Motion GFX", "Motion GFX", "Motion GFX",
];

pub fn build_title_preset_overlay(
    preset_idx: usize,
    start_time_ms: u64,
    track_index: usize,
) -> TextOverlay {
    match preset_idx {
        1 => TextOverlay {
            text: "WATCH UNTIL THE END".to_string(),
            subtitle: "BIG REVEAL AT 0:15".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_600,
            font_size_px: 58.0,
            color_hex: "#FFF176".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.46,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#000000".to_string(),
            outline_width: 3.0,
            background_plate: false,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        2 => TextOverlay {
            text: "CHAPTER 01 — INTRODUCTION".to_string(),
            subtitle: "BEHIND THE SCENES".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 38.0,
            color_hex: "#F4F5F7".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            plate_color_hex: "#10141C".to_string(),
            plate_opacity: 0.82,
            plate_radius: 4.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::Typewriter,
            ..TextOverlay::default()
        },
        3 => TextOverlay {
            text: "EPIC CLUTCH MOMENT".to_string(),
            subtitle: "LIVE STREAM HIGHLIGHT".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_400,
            font_size_px: 50.0,
            color_hex: "#00E5FF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.28,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#FF2D55".to_string(),
            outline_width: 2.5,
            plate_color_hex: "#0B0614".to_string(),
            plate_opacity: 0.78,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::GlitchReveal,
            ..TextOverlay::default()
        },
        4 => TextOverlay {
            text: "A quiet evening in Tokyo".to_string(),
            subtitle: "Directed & Edited in LumaCut".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_500,
            font_size_px: 40.0,
            color_hex: "#F8F4EA".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.78,
            bold: false,
            italic: true,
            font_style: OutroFontStyle::CinemaSerif,
            background_plate: false,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        5 => TextOverlay {
            text: "PRO CREATOR TIP".to_string(),
            subtitle: "CUT ON THE BEAT FOR MAXIMUM FLOW".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_800,
            font_size_px: 44.0,
            color_hex: "#0A0C10".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.80,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            shadow_enabled: false,
            plate_color_hex: "#D4FF00".to_string(),
            plate_opacity: 0.94,
            plate_radius: 6.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        6 => TextOverlay {
            text: "BREAKING STORY".to_string(),
            subtitle: "LIVE FROM STUDIO".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_500,
            font_size_px: 42.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.30,
            pos_y_norm: 0.84,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            plate_color_hex: "#B91C1C".to_string(),
            plate_opacity: 0.92,
            plate_radius: 4.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        7 => TextOverlay {
            text: "LIVE • MATCHDAY".to_string(),
            subtitle: "FINAL QUARTER 02:14".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_500,
            font_size_px: 34.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.24,
            pos_y_norm: 0.14,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            plate_color_hex: "#1E3A8A".to_string(),
            plate_opacity: 0.90,
            plate_radius: 6.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        8 => TextOverlay {
            text: "MAYA LIN".to_string(),
            subtitle: "CREATIVE DIRECTOR".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 5_000,
            font_size_px: 38.0,
            color_hex: "#F8FAFC".to_string(),
            pos_x_norm: 0.26,
            pos_y_norm: 0.82,
            alignment: 0,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#0F172A".to_string(),
            plate_opacity: 0.88,
            plate_radius: 6.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        9 => TextOverlay {
            text: "UPDATE • STUDIO BRIEFING LIVE".to_string(),
            subtitle: "FULL RECAP AT 8PM".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 5_200,
            font_size_px: 28.0,
            color_hex: "#0A0C10".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.90,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            shadow_enabled: false,
            plate_color_hex: "#FB923C".to_string(),
            plate_opacity: 0.95,
            plate_radius: 4.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        10 => TextOverlay {
            text: "WAIT FOR THE FINAL SHOT!".to_string(),
            subtitle: "WATCH IN 4K".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 2_800,
            font_size_px: 60.0,
            color_hex: "#FACC15".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.44,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#0A0C10".to_string(),
            outline_width: 3.5,
            background_plate: false,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        11 => TextOverlay {
            text: "NEW DROP • OUT NOW".to_string(),
            subtitle: "LIMITED RELEASE".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_400,
            font_size_px: 38.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.18,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#DB2777".to_string(),
            plate_opacity: 0.92,
            plate_radius: 10.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        12 => TextOverlay {
            text: "WHICH CUT DO YOU PREFER?".to_string(),
            subtitle: "COMMENT 1 OR 2 BELOW".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_000,
            font_size_px: 36.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.74,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#5B21B6".to_string(),
            plate_opacity: 0.90,
            plate_radius: 10.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        13 => TextOverlay {
            text: "FOLLOW FOR PART 2".to_string(),
            subtitle: "SAVE THIS VIDEO".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_600,
            font_size_px: 40.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.84,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            plate_color_hex: "#059669".to_string(),
            plate_opacity: 0.92,
            plate_radius: 8.0,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        14 => TextOverlay {
            text: "THE HORIZON AWAITS".to_string(),
            subtitle: "A FEATURE PRESENTATION".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_600,
            font_size_px: 56.0,
            color_hex: "#FDE68A".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::CinemaSerif,
            background_plate: false,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        15 => TextOverlay {
            text: "KYOTO, JAPAN".to_string(),
            subtitle: "OCTOBER 2026".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 34.0,
            color_hex: "#E2E8F0".to_string(),
            pos_x_norm: 0.24,
            pos_y_norm: 0.80,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#0F172A".to_string(),
            plate_opacity: 0.72,
            plate_radius: 4.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::Typewriter,
            ..TextOverlay::default()
        },
        16 => TextOverlay {
            text: "A FILM BY STUDIO NOIR".to_string(),
            subtitle: "OFFICIAL SELECTION".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_800,
            font_size_px: 44.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::CinemaSerif,
            background_plate: false,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        17 => TextOverlay {
            text: "ISO 800 • f/1.8 • 24FPS".to_string(),
            subtitle: "RAW LOG PIPELINE".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 28.0,
            color_hex: "#67E8F9".to_string(),
            pos_x_norm: 0.74,
            pos_y_norm: 0.14,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            plate_color_hex: "#031624".to_string(),
            plate_opacity: 0.80,
            plate_radius: 4.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::GlitchReveal,
            ..TextOverlay::default()
        },
        18 => TextOverlay {
            text: "CYBER SESSION LIVE".to_string(),
            subtitle: "SYNTHWAVE NIGHT".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_000,
            font_size_px: 52.0,
            color_hex: "#F0ABFC".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.46,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#701A75".to_string(),
            outline_width: 2.5,
            plate_color_hex: "#0A0C10".to_string(),
            plate_opacity: 0.68,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::GlitchReveal,
            ..TextOverlay::default()
        },
        19 => TextOverlay {
            text: "BATTERY • 18 HOURS".to_string(),
            subtitle: "BENCHMARK VERIFIED".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_800,
            font_size_px: 34.0,
            color_hex: "#022C22".to_string(),
            pos_x_norm: 0.72,
            pos_y_norm: 0.78,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            shadow_enabled: false,
            plate_color_hex: "#34D399".to_string(),
            plate_opacity: 0.94,
            plate_radius: 6.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        20 => TextOverlay {
            text: "EP 42 • CREATIVE SYSTEMS".to_string(),
            subtitle: "PODCAST SESSION".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_600,
            font_size_px: 32.0,
            color_hex: "#FEF3C7".to_string(),
            pos_x_norm: 0.28,
            pos_y_norm: 0.16,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#18181B".to_string(),
            plate_opacity: 0.90,
            plate_radius: 8.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        21 => TextOverlay {
            text: "\"POLISH EVERY FRAME.\"".to_string(),
            subtitle: "HOST: ALEX RIVERA".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 5_200,
            font_size_px: 42.0,
            color_hex: "#F8FAFC".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.56,
            italic: true,
            font_style: OutroFontStyle::CinemaSerif,
            plate_color_hex: "#0F172A".to_string(),
            plate_opacity: 0.78,
            plate_radius: 8.0,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        22 => TextOverlay {
            text: "01 • 01 • 2027".to_string(),
            subtitle: "JOURNAL ENTRY".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_000,
            font_size_px: 28.0,
            color_hex: "#F1F5F9".to_string(),
            pos_x_norm: 0.78,
            pos_y_norm: 0.86,
            font_style: OutroFontStyle::TechMono,
            background_plate: false,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::Typewriter,
            ..TextOverlay::default()
        },
        23 => TextOverlay {
            text: "STUDIO MONOLOGUE".to_string(),
            subtitle: "SCENE 04".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 34.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.26,
            pos_y_norm: 0.82,
            alignment: 0,
            font_style: OutroFontStyle::ModernSans,
            background_plate: false,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        24 => TextOverlay {
            text: "DROP THE BEAT NOW".to_string(),
            subtitle: "BEAT IMPACT".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 2_800,
            font_size_px: 56.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.48,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#7F1D1D".to_string(),
            outline_width: 3.0,
            plate_color_hex: "#991B1B".to_string(),
            plate_opacity: 0.90,
            plate_radius: 6.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        25 => TextOverlay {
            text: "STOP SCROLLING!".to_string(),
            subtitle: "WATCH THIS".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_000,
            font_size_px: 54.0,
            color_hex: "#0A0C10".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.46,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            shadow_enabled: false,
            plate_color_hex: "#FACC15".to_string(),
            plate_opacity: 0.96,
            plate_radius: 6.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        26 => TextOverlay {
            text: "BIG NEWS JUST DROPPED".to_string(),
            subtitle: "STOMP HEADLINE".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_200,
            font_size_px: 52.0,
            color_hex: "#FFEDD5".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#431407".to_string(),
            outline_width: 3.0,
            background_plate: false,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        27 => TextOverlay {
            text: "WAIT FOR IT…".to_string(),
            subtitle: "FLASH CUT".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 2_600,
            font_size_px: 50.0,
            color_hex: "#22D3EE".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            outline_enabled: true,
            outline_color_hex: "#083344".to_string(),
            outline_width: 2.5,
            plate_color_hex: "#020617".to_string(),
            plate_opacity: 0.85,
            plate_radius: 4.0,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::GlitchReveal,
            ..TextOverlay::default()
        },
        28 => TextOverlay {
            text: "BOOM! GAME CHANGER".to_string(),
            subtitle: "SPIN DROP".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_400,
            font_size_px: 48.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.48,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#500724".to_string(),
            outline_width: 2.5,
            plate_color_hex: "#BE185D".to_string(),
            plate_opacity: 0.90,
            plate_radius: 8.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        29 => TextOverlay {
            text: "INTRODUCING NEXT GEN".to_string(),
            subtitle: "SPIRAL OPENER".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_600,
            font_size_px: 46.0,
            color_hex: "#FAF5FF".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#581C87".to_string(),
            plate_opacity: 0.90,
            plate_radius: 8.0,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        30 => TextOverlay {
            text: "UNSTOPPABLE".to_string(),
            subtitle: "HERO SLAM".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_200,
            font_size_px: 62.0,
            color_hex: "#FDE68A".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#000000".to_string(),
            outline_width: 3.5,
            background_plate: false,
            motion: OutroMotion::ZoomPop,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        31 => TextOverlay {
            text: "EVERY FRAME TELLS A STORY".to_string(),
            subtitle: "CASCADE WAVE".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 38.0,
            color_hex: "#E0F2FE".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.64,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#0C4A6E".to_string(),
            plate_opacity: 0.80,
            plate_radius: 8.0,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        32 => TextOverlay {
            text: "SUBSCRIBE • TURN ON ALERTS".to_string(),
            subtitle: "BELL NOTIFICATION".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 36.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.30,
            pos_y_norm: 0.84,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#DC2626".to_string(),
            plate_opacity: 0.94,
            plate_radius: 8.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        33 => TextOverlay {
            text: "IG • YT • TT".to_string(),
            subtitle: "@LUMACUT.STUDIO".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_600,
            font_size_px: 32.0,
            color_hex: "#ECFDF5".to_string(),
            pos_x_norm: 0.26,
            pos_y_norm: 0.82,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            plate_color_hex: "#065F46".to_string(),
            plate_opacity: 0.92,
            plate_radius: 8.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::Typewriter,
            ..TextOverlay::default()
        },
        34 => TextOverlay {
            text: "PART 02".to_string(),
            subtitle: "THE BREAKDOWN".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_000,
            font_size_px: 46.0,
            color_hex: "#F8FAFC".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            plate_color_hex: "#0F172A".to_string(),
            plate_opacity: 0.85,
            plate_radius: 6.0,
            motion: OutroMotion::CinematicDrift,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        35 => TextOverlay {
            text: "+240% GROWTH".to_string(),
            subtitle: "IN 30 DAYS".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_400,
            font_size_px: 38.0,
            color_hex: "#022C22".to_string(),
            pos_x_norm: 0.72,
            pos_y_norm: 0.26,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            shadow_enabled: false,
            plate_color_hex: "#34D399".to_string(),
            plate_opacity: 0.95,
            plate_radius: 8.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        36 => TextOverlay {
            text: "JORDAN CHEN".to_string(),
            subtitle: "LEAD COLORIST".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_800,
            font_size_px: 36.0,
            color_hex: "#FEF3C7".to_string(),
            pos_x_norm: 0.28,
            pos_y_norm: 0.84,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#18181B".to_string(),
            plate_opacity: 0.90,
            plate_radius: 6.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::WhipLeft,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        37 => TextOverlay {
            text: "REC  00:14:22:08".to_string(),
            subtitle: "LIVE VIEWFINDER".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 5_000,
            font_size_px: 30.0,
            color_hex: "#FECACA".to_string(),
            pos_x_norm: 0.22,
            pos_y_norm: 0.12,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::TechMono,
            outline_enabled: true,
            outline_color_hex: "#450A0A".to_string(),
            outline_width: 2.0,
            plate_color_hex: "#0A0C10".to_string(),
            plate_opacity: 0.80,
            plate_radius: 4.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::FadeOut,
            text_effect: TextAppearEffect::GlitchReveal,
            ..TextOverlay::default()
        },
        38 => TextOverlay {
            text: "STEP 03 / 05".to_string(),
            subtitle: "COLOR GRADING".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_200,
            font_size_px: 36.0,
            color_hex: "#E0F2FE".to_string(),
            pos_x_norm: 0.26,
            pos_y_norm: 0.18,
            alignment: 0,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            plate_color_hex: "#0369A1".to_string(),
            plate_opacity: 0.90,
            plate_radius: 6.0,
            motion: OutroMotion::SlideLeft,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
        39 => TextOverlay {
            text: "STARTING IN 3… 2… 1".to_string(),
            subtitle: "GET READY".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 3_800,
            font_size_px: 48.0,
            color_hex: "#EDE9FE".to_string(),
            pos_x_norm: 0.50,
            pos_y_norm: 0.50,
            uppercase: true,
            font_style: OutroFontStyle::BoldDisplay,
            outline_enabled: true,
            outline_color_hex: "#2E1065".to_string(),
            outline_width: 2.5,
            plate_color_hex: "#4C1D95".to_string(),
            plate_opacity: 0.92,
            plate_radius: 8.0,
            motion: OutroMotion::ElasticBounce,
            exit_motion: OutroExitMotion::ZoomOut,
            text_effect: TextAppearEffect::WordPop,
            ..TextOverlay::default()
        },
        _ => TextOverlay {
            text: "ALEX RIVERA".to_string(),
            subtitle: "LEAD FILMMAKER • EPISODE 04".to_string(),
            track_index,
            start_time_ms,
            duration_ms: 4_000,
            font_size_px: 40.0,
            color_hex: "#FFFFFF".to_string(),
            pos_x_norm: 0.28,
            pos_y_norm: 0.82,
            alignment: 0,
            font_style: OutroFontStyle::ModernSans,
            plate_color_hex: "#12151E".to_string(),
            plate_opacity: 0.84,
            plate_radius: 8.0,
            motion: OutroMotion::SlideUp,
            exit_motion: OutroExitMotion::SlideDown,
            text_effect: TextAppearEffect::FadeRise,
            ..TextOverlay::default()
        },
    }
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
    #[serde(default)]
    pub fade_in_ms: u64,
    #[serde(default)]
    pub fade_out_ms: u64,
    #[serde(default)]
    pub pan: f32,
    #[serde(default)]
    pub pitch_semitones: f32,
    #[serde(default)]
    pub fade_curve: EasingCurve,
    #[serde(default)]
    pub auto_ducking: bool,
    #[serde(default)]
    pub eq_bass_db: f32,
    #[serde(default)]
    pub eq_mid_db: f32,
    #[serde(default)]
    pub eq_treble_db: f32,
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
pub enum ContainerFormat {
    Mp4,
    Mov,
    Mkv,
    Webm,
    Wav,
    Mp3,
    Aac,
}

impl Default for ContainerFormat {
    fn default() -> Self {
        Self::Mp4
    }
}

impl ContainerFormat {
    pub const ALL: [ContainerFormat; 7] = [
        ContainerFormat::Mp4,
        ContainerFormat::Mov,
        ContainerFormat::Mkv,
        ContainerFormat::Webm,
        ContainerFormat::Wav,
        ContainerFormat::Mp3,
        ContainerFormat::Aac,
    ];

    pub fn label(self) -> &'static str {
        match self {
            ContainerFormat::Mp4 => "MP4",
            ContainerFormat::Mov => "QuickTime (.mov)",
            ContainerFormat::Mkv => "Matroska (.mkv)",
            ContainerFormat::Webm => "WebM",
            ContainerFormat::Wav => "WAV (Audio)",
            ContainerFormat::Mp3 => "MP3 (Audio)",
            ContainerFormat::Aac => "AAC (Audio)",
        }
    }

    pub fn extension(self) -> &'static str {
        match self {
            ContainerFormat::Mp4 => "mp4",
            ContainerFormat::Mov => "mov",
            ContainerFormat::Mkv => "mkv",
            ContainerFormat::Webm => "webm",
            ContainerFormat::Wav => "wav",
            ContainerFormat::Mp3 => "mp3",
            ContainerFormat::Aac => "m4a",
        }
    }

    pub fn is_audio_only(self) -> bool {
        matches!(
            self,
            ContainerFormat::Wav | ContainerFormat::Mp3 | ContainerFormat::Aac
        )
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum VideoCodec {
    H264,
    Hevc,
    Av1,
    ProRes,
    DnxHr,
}

impl VideoCodec {
    pub const ALL: [VideoCodec; 5] = [
        VideoCodec::H264,
        VideoCodec::Hevc,
        VideoCodec::Av1,
        VideoCodec::ProRes,
        VideoCodec::DnxHr,
    ];

    pub fn label(self) -> &'static str {
        match self {
            VideoCodec::H264 => "H.264",
            VideoCodec::Hevc => "H.265 / HEVC",
            VideoCodec::Av1 => "AV1",
            VideoCodec::ProRes => "ProRes 422 (MOV)",
            VideoCodec::DnxHr => "DNxHR HQ (MOV)",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum EncoderMode {
    Auto,
    HardwareGpu,
    SoftwareCpu,
}

impl Default for EncoderMode {
    fn default() -> Self {
        Self::Auto
    }
}

impl EncoderMode {
    pub const ALL: [EncoderMode; 3] = [
        EncoderMode::Auto,
        EncoderMode::HardwareGpu,
        EncoderMode::SoftwareCpu,
    ];

    pub fn label(self) -> &'static str {
        match self {
            EncoderMode::Auto => "Auto (GPU Preferred)",
            EncoderMode::HardwareGpu => "Hardware (NVENC/AMF/QSV)",
            EncoderMode::SoftwareCpu => "Software CPU",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum RenderRangeMode {
    EntireTimeline,
    InOutRange,
}

impl Default for RenderRangeMode {
    fn default() -> Self {
        Self::EntireTimeline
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
pub enum RenderJobStatus {
    Queued,
    Rendering { fraction: f32, status: String },
    Completed { verified_bytes: u64 },
    Failed { error: String },
    Cancelled,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct RenderJob {
    pub id: String,
    pub title: String,
    pub output_path: String,
    pub format: ContainerFormat,
    pub codec: VideoCodec,
    pub encoder_mode: EncoderMode,
    pub width: u32,
    pub height: u32,
    pub fps: u32,
    pub video_bitrate_kbps: u32,
    pub audio_bitrate_kbps: u32,
    pub audio_sample_rate: u32,
    pub color_space: ColorSpace,
    pub range_mode: RenderRangeMode,
    pub in_ms: u64,
    pub out_ms: u64,
    pub status: RenderJobStatus,
}

impl RenderJob {
    pub fn estimated_size_mb(&self, duration_ms: u64) -> f64 {
        let secs = (duration_ms as f64 / 1000.0).max(0.5);
        let total_kbps = if self.format.is_audio_only() {
            self.audio_bitrate_kbps as f64
        } else {
            (self.video_bitrate_kbps + self.audio_bitrate_kbps) as f64
        };
        (total_kbps * secs) / 8192.0
    }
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
    #[serde(rename = "titleTrackCount", default = "default_one_usize")]
    pub title_track_count: usize,
    #[serde(rename = "subtitleTrackCount", default = "default_one_usize")]
    pub subtitle_track_count: usize,
    #[serde(default = "default_fps_u32")]
    pub fps: u32,
    // Schema v6/v7 pro timeline fields
    #[serde(default)]
    pub in_point_ms: Option<u64>,
    #[serde(default)]
    pub out_point_ms: Option<u64>,
    #[serde(default)]
    pub subtitle_cues: Vec<SubtitleCue>,
    #[serde(default)]
    pub audio_channels: Vec<AudioTrackChannel>,
    #[serde(default)]
    pub master_gain_db: f32,
    #[serde(default)]
    pub master_muted: bool,
    #[serde(default)]
    pub locked_video_tracks: Vec<usize>,
    #[serde(default)]
    pub disabled_video_tracks: Vec<usize>,
    #[serde(default)]
    pub locked_title_tracks: Vec<usize>,
    #[serde(default)]
    pub hidden_title_tracks: Vec<usize>,
    #[serde(default)]
    pub locked_subtitle_tracks: Vec<usize>,
    #[serde(default)]
    pub hidden_subtitle_tracks: Vec<usize>,
    #[serde(default)]
    pub color_space: ColorSpace,
}

fn default_two() -> usize {
    2
}
fn default_one_usize() -> usize {
    1
}
fn default_fps_u32() -> u32 {
    30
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
            title_track_count: 1,
            subtitle_track_count: 1,
            fps: 30,
            in_point_ms: None,
            out_point_ms: None,
            subtitle_cues: Vec::new(),
            audio_channels: vec![AudioTrackChannel::new(0), AudioTrackChannel::new(1)],
            master_gain_db: 0.0,
            master_muted: false,
            locked_video_tracks: Vec::new(),
            disabled_video_tracks: Vec::new(),
            locked_title_tracks: Vec::new(),
            hidden_title_tracks: Vec::new(),
            locked_subtitle_tracks: Vec::new(),
            hidden_subtitle_tracks: Vec::new(),
            color_space: ColorSpace::Rec709,
        }
    }

    pub fn ensure_audio_channels(&mut self) {
        let count = self.effective_audio_tracks();
        while self.audio_channels.len() < count {
            let idx = self.audio_channels.len();
            self.audio_channels.push(AudioTrackChannel::new(idx));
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

    pub fn effective_title_tracks(&self) -> usize {
        let max_used = self
            .text_overlays
            .iter()
            .map(|t| t.track_index + 1)
            .max()
            .unwrap_or(0);
        self.title_track_count.max(max_used).max(1)
    }

    pub fn effective_subtitle_tracks(&self) -> usize {
        let max_used = self
            .subtitle_cues
            .iter()
            .map(|s| s.track_index + 1)
            .max()
            .unwrap_or(0);
        self.subtitle_track_count.max(max_used).max(1)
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
        let max_s = self
            .subtitle_cues
            .iter()
            .map(|s| s.end_ms)
            .max()
            .unwrap_or(0);
        max_v.max(max_t).max(max_a).max(max_s)
    }

    /// Returns the topmost enabled video clip at `time_ms`.
    pub fn topmost_video_at(&self, time_ms: u64) -> Option<PlacedVideoClip> {
        let placed = self.placed_video_clips();
        let active: Vec<PlacedVideoClip> = placed
            .into_iter()
            .filter(|p| {
                !self.disabled_video_tracks.contains(&p.clip.track_index)
                    && time_ms >= p.start_ms
                    && time_ms < p.end_ms
            })
            .collect();
        if active.is_empty() {
            if time_ms > 0 {
                let placed_end = self.placed_video_clips();
                return placed_end
                    .into_iter()
                    .filter(|p| {
                        !self.disabled_video_tracks.contains(&p.clip.track_index)
                            && time_ms <= p.end_ms
                            && time_ms >= p.start_ms
                    })
                    .max_by_key(|p| p.clip.track_index);
            }
            return None;
        }
        active.into_iter().max_by_key(|p| p.clip.track_index)
    }

    /// Returns ordered V1 (`track_index == 0`) placed clips.
    pub fn v1_placed_clips(&self) -> Vec<PlacedVideoClip> {
        self.placed_video_clips()
            .into_iter()
            .filter(|p| p.clip.track_index == 0)
            .collect()
    }

    /// Resolves the active opening or seam transition window at `time_ms` for live preview parity.
    pub fn active_transition_at(&self, time_ms: u64) -> Option<ActiveTransitionWindow> {
        if self.disabled_video_tracks.contains(&0) {
            return None;
        }
        let v1 = self.v1_placed_clips();
        if v1.is_empty() {
            return None;
        }

        // 1. Check first-clip opening incoming transition
        if let Some(opening) = resolve_opening_transition(&v1[0].clip) {
            let start = v1[0].start_ms;
            let end = start + opening.duration_ms;
            if time_ms >= start && time_ms <= end && end > start {
                let raw = ((time_ms - start) as f32 / (end - start) as f32).clamp(0.0, 1.0);
                let eased = opening.easing.evaluate(raw).clamp(0.0, 1.0);
                return Some(ActiveTransitionWindow {
                    transition_id: opening.transition_id,
                    duration_ms: opening.duration_ms,
                    easing: opening.easing,
                    start_ms: start,
                    end_ms: end,
                    raw_progress: raw,
                    eased_progress: eased,
                    is_opening: true,
                    from_incoming_override: true,
                });
            }
        }

        // 2. Check every adjacent V1 seam cut (next.incoming overrides prev.outgoing)
        for pair in v1.windows(2) {
            let prev = &pair[0];
            let next = &pair[1];
            if let Some(spec) = resolve_v1_seam_transition(&prev.clip, &next.clip) {
                let half = (spec.duration_ms / 2).max(50);
                let seam = prev.end_ms;
                let start = seam.saturating_sub(half);
                let end = seam + half;
                if time_ms >= start && time_ms <= end && end > start {
                    let raw = ((time_ms - start) as f32 / (end - start) as f32).clamp(0.0, 1.0);
                    let eased = spec.easing.evaluate(raw).clamp(0.0, 1.0);
                    return Some(ActiveTransitionWindow {
                        transition_id: spec.transition_id,
                        duration_ms: spec.duration_ms,
                        easing: spec.easing,
                        start_ms: start,
                        end_ms: end,
                        raw_progress: raw,
                        eased_progress: eased,
                        is_opening: false,
                        from_incoming_override: spec.from_incoming_override,
                    });
                }
            }
        }
        None
    }

    /// Computes total V1 export duration after subtracting `xfade` transition overlaps.
    pub fn v1_export_duration_ms(&self) -> u64 {
        let v1 = self.v1_placed_clips();
        if v1.is_empty() {
            return 0;
        }
        let mut acc = v1[0].clip.duration_ms();
        for pair in v1.windows(2) {
            let next_dur = pair[1].clip.duration_ms();
            let overlap = resolve_v1_seam_transition(&pair[0].clip, &pair[1].clip)
                .map(|s| s.duration_ms.min((acc * 45) / 100))
                .unwrap_or(0);
            acc = acc.saturating_sub(overlap) + next_dur;
        }
        acc
    }

    /// Computes surviving `(new_start, new_end)` after `[cut_start, cut_end)` is ripple-removed.
    /// Returns `None` if wholly contained in the deleted interval or shrunk below 150ms.
    pub fn ripple_remove_range_ms(
        start: u64,
        end: u64,
        cut_start: u64,
        cut_end: u64,
    ) -> Option<(u64, u64)> {
        let removed_dur = cut_end.saturating_sub(cut_start);
        if removed_dur == 0 {
            return Some((start, end));
        }
        if end <= cut_start {
            Some((start, end))
        } else if start >= cut_end {
            Some((
                start.saturating_sub(removed_dur),
                end.saturating_sub(removed_dur),
            ))
        } else if start >= cut_start && end <= cut_end {
            None
        } else if start < cut_start && end > cut_end {
            let new_end = end.saturating_sub(removed_dur);
            if new_end.saturating_sub(start) < 150 {
                None
            } else {
                Some((start, new_end))
            }
        } else if start < cut_start && end <= cut_end {
            if cut_start.saturating_sub(start) < 150 {
                None
            } else {
                Some((start, cut_start))
            }
        } else {
            let remaining = end.saturating_sub(cut_end);
            if remaining < 150 {
                None
            } else {
                Some((cut_start, cut_start.saturating_add(remaining)))
            }
        }
    }

    fn shift_ms_signed(val: u64, delta_ms: i64) -> u64 {
        if delta_ms >= 0 {
            val.saturating_add(delta_ms as u64)
        } else {
            val.saturating_sub((-delta_ms) as u64)
        }
    }

    /// Keeps unlocked V2+ video overlays, titles, audio clips, subtitles, and chapter markers
    /// synchronized when a V1 spine range `[cut_start, cut_end)` is ripple-deleted.
    pub fn apply_v1_ripple_remove(&mut self, cut_start: u64, cut_end: u64) {
        let removed_dur = cut_end.saturating_sub(cut_start);
        if removed_dur == 0 {
            return;
        }

        // 1. Unlocked V2+ video overlay clips
        let locked_v = self.locked_video_tracks.clone();
        let mut next_video = Vec::with_capacity(self.video_clips.len());
        for mut c in self.video_clips.drain(..) {
            if c.track_index == 0 || locked_v.contains(&c.track_index) {
                next_video.push(c);
                continue;
            }
            let st = c.start_time_ms;
            let en = st.saturating_add(c.duration_ms());
            if let Some((ns, ne)) = Self::ripple_remove_range_ms(st, en, cut_start, cut_end) {
                let speed = c.speed.clamp(0.25, 4.0) as f64;
                if st >= cut_start && st < cut_end {
                    let trim_in_timeline = cut_end.saturating_sub(st);
                    let src_shift = ((trim_in_timeline as f64) * speed).round() as u64;
                    c.trim_start_ms = c
                        .trim_start_ms
                        .saturating_add(src_shift)
                        .min(c.trim_end_ms.saturating_sub(100));
                }
                let new_dur_ms = ne.saturating_sub(ns).max(150);
                let desired_src_dur = ((new_dur_ms as f64) * speed).round() as u64;
                c.trim_end_ms = c
                    .trim_start_ms
                    .saturating_add(desired_src_dur)
                    .min(c.source_duration_ms.max(c.trim_start_ms + 100));
                c.start_time_ms = ns;
                next_video.push(c);
            }
        }
        self.video_clips = next_video;

        // 2. Unlocked Title / Outro Overlays
        let locked_t = self.locked_title_tracks.clone();
        let mut next_titles = Vec::with_capacity(self.text_overlays.len());
        for mut ov in self.text_overlays.drain(..) {
            if locked_t.contains(&ov.track_index) {
                next_titles.push(ov);
                continue;
            }
            let st = ov.start_time_ms;
            let en = st.saturating_add(ov.duration_ms);
            if let Some((ns, ne)) = Self::ripple_remove_range_ms(st, en, cut_start, cut_end) {
                ov.start_time_ms = ns;
                ov.duration_ms = ne.saturating_sub(ns).max(150);
                next_titles.push(ov);
            }
        }
        self.text_overlays = next_titles;

        // 3. Unlocked Audio Clips
        let locked_a_flags: Vec<bool> = self.audio_channels.iter().map(|ch| ch.locked).collect();
        let mut next_audio = Vec::with_capacity(self.audio_clips.len());
        for mut ac in self.audio_clips.drain(..) {
            if locked_a_flags.get(ac.track_index).copied().unwrap_or(false) {
                next_audio.push(ac);
                continue;
            }
            let st = ac.start_time_ms;
            let en = st.saturating_add(ac.duration_ms);
            if let Some((ns, ne)) = Self::ripple_remove_range_ms(st, en, cut_start, cut_end) {
                ac.start_time_ms = ns;
                ac.duration_ms = ne.saturating_sub(ns).max(150);
                next_audio.push(ac);
            }
        }
        self.audio_clips = next_audio;

        // 4. Unlocked Subtitle Cues
        let locked_s = self.locked_subtitle_tracks.clone();
        let mut next_subs = Vec::with_capacity(self.subtitle_cues.len());
        for mut cue in self.subtitle_cues.drain(..) {
            if locked_s.contains(&cue.track_index) {
                next_subs.push(cue);
                continue;
            }
            if let Some((ns, ne)) =
                Self::ripple_remove_range_ms(cue.start_ms, cue.end_ms, cut_start, cut_end)
            {
                cue.start_ms = ns;
                cue.end_ms = ne.max(ns + 150);
                next_subs.push(cue);
            }
        }
        self.subtitle_cues = next_subs;

        // 5. Chapter Markers
        let mut next_markers = Vec::with_capacity(self.chapter_markers.len());
        for mut m in self.chapter_markers.drain(..) {
            if m.time_ms >= cut_start && m.time_ms < cut_end {
                continue;
            }
            if m.time_ms >= cut_end {
                m.time_ms = m.time_ms.saturating_sub(removed_dur);
            }
            next_markers.push(m);
        }
        self.chapter_markers = next_markers;
    }

    /// Shifts all unlocked downstream V2+ overlays, titles, audio clips, subtitles, and markers
    /// starting at or after `pivot_ms` by `delta_ms` so V1 trims and insertions stay synced.
    pub fn apply_v1_ripple_delta(&mut self, pivot_ms: u64, delta_ms: i64) {
        if delta_ms == 0 {
            return;
        }
        let threshold = pivot_ms.saturating_sub(10);

        let locked_v = self.locked_video_tracks.clone();
        for c in &mut self.video_clips {
            if c.track_index > 0
                && !locked_v.contains(&c.track_index)
                && c.start_time_ms >= threshold
            {
                c.start_time_ms = Self::shift_ms_signed(c.start_time_ms, delta_ms);
            }
        }

        let locked_t = self.locked_title_tracks.clone();
        for ov in &mut self.text_overlays {
            if !locked_t.contains(&ov.track_index) && ov.start_time_ms >= threshold {
                ov.start_time_ms = Self::shift_ms_signed(ov.start_time_ms, delta_ms);
            }
        }

        let locked_a_flags: Vec<bool> = self.audio_channels.iter().map(|ch| ch.locked).collect();
        for ac in &mut self.audio_clips {
            if !locked_a_flags.get(ac.track_index).copied().unwrap_or(false)
                && ac.start_time_ms >= threshold
            {
                ac.start_time_ms = Self::shift_ms_signed(ac.start_time_ms, delta_ms);
            }
        }

        let locked_s = self.locked_subtitle_tracks.clone();
        for cue in &mut self.subtitle_cues {
            if !locked_s.contains(&cue.track_index) && cue.start_ms >= threshold {
                let dur = cue.end_ms.saturating_sub(cue.start_ms);
                cue.start_ms = Self::shift_ms_signed(cue.start_ms, delta_ms);
                cue.end_ms = cue.start_ms.saturating_add(dur);
            }
        }

        for m in &mut self.chapter_markers {
            if m.time_ms >= threshold {
                m.time_ms = Self::shift_ms_signed(m.time_ms, delta_ms);
            }
        }
    }

    /// One-tap Razor All Unlocked Tracks: splits every unlocked video clip (V1..Vn), title overlay,
    /// audio clip, and subtitle cue crossing `cut_ms`. Returns `(total_cuts, right_v1_clip_id)`.
    pub fn split_all_unlocked_at(&mut self, cut_ms: u64) -> (usize, Option<String>) {
        let min_piece = 150u64;
        let mut cuts = 0usize;
        let mut right_v1_id: Option<String> = None;

        // 1. Unlocked Video Clips (V1..Vn)
        let placed = self.placed_video_clips();
        let locked_v = self.locked_video_tracks.clone();
        let video_hits: Vec<PlacedVideoClip> = placed
            .into_iter()
            .filter(|p| {
                !locked_v.contains(&p.clip.track_index)
                    && cut_ms > p.start_ms + min_piece
                    && cut_ms + min_piece < p.end_ms
            })
            .collect();

        for hit in video_hits {
            if let Some(pos) = self.video_clips.iter().position(|c| c.id == hit.clip.id) {
                let local_ms = cut_ms.saturating_sub(hit.start_ms);
                let speed = hit.clip.speed.clamp(0.25, 4.0) as f64;
                let src_off = ((local_ms as f64) * speed).round() as u64;
                let split_src = hit
                    .clip
                    .trim_start_ms
                    .saturating_add(src_off)
                    .clamp(
                        hit.clip.trim_start_ms + 100,
                        hit.clip.trim_end_ms.saturating_sub(100),
                    );
                let mut right = self.video_clips[pos].clone();
                right.id = new_id();
                right.trim_start_ms = split_src;
                if right.track_index > 0 {
                    right.start_time_ms = cut_ms;
                }
                right.keyframes = self.video_clips[pos]
                    .keyframes
                    .iter()
                    .filter(|k| k.time_offset_ms > local_ms)
                    .map(|k| {
                        let mut nk = k.clone();
                        nk.id = new_id();
                        nk.time_offset_ms = nk.time_offset_ms.saturating_sub(local_ms);
                        nk
                    })
                    .collect();
                self.video_clips[pos]
                    .keyframes
                    .retain(|k| k.time_offset_ms <= local_ms);
                self.video_clips[pos].trim_end_ms = split_src;
                if right.track_index == 0 {
                    right_v1_id = Some(right.id.clone());
                }
                self.video_clips.insert(pos + 1, right);
                cuts += 1;
            }
        }

        // 2. Unlocked Title Overlays
        let locked_t = self.locked_title_tracks.clone();
        let mut next_titles = Vec::with_capacity(self.text_overlays.len() + 2);
        for ov in self.text_overlays.drain(..) {
            let en = ov.start_time_ms.saturating_add(ov.duration_ms);
            if !locked_t.contains(&ov.track_index)
                && cut_ms > ov.start_time_ms + min_piece
                && cut_ms + min_piece < en
            {
                let mut left = ov.clone();
                left.duration_ms = cut_ms.saturating_sub(ov.start_time_ms);
                let mut right = ov;
                right.id = new_id();
                right.start_time_ms = cut_ms;
                right.duration_ms = en.saturating_sub(cut_ms);
                next_titles.push(left);
                next_titles.push(right);
                cuts += 1;
            } else {
                next_titles.push(ov);
            }
        }
        self.text_overlays = next_titles;

        // 3. Unlocked Audio Clips
        let locked_a_flags: Vec<bool> = self.audio_channels.iter().map(|ch| ch.locked).collect();
        let mut next_audio = Vec::with_capacity(self.audio_clips.len() + 2);
        for ac in self.audio_clips.drain(..) {
            let en = ac.start_time_ms.saturating_add(ac.duration_ms);
            let is_locked = locked_a_flags.get(ac.track_index).copied().unwrap_or(false);
            if !is_locked && cut_ms > ac.start_time_ms + min_piece && cut_ms + min_piece < en {
                let mut left = ac.clone();
                left.duration_ms = cut_ms.saturating_sub(ac.start_time_ms);
                let mut right = ac;
                right.id = new_id();
                right.start_time_ms = cut_ms;
                right.duration_ms = en.saturating_sub(cut_ms);
                next_audio.push(left);
                next_audio.push(right);
                cuts += 1;
            } else {
                next_audio.push(ac);
            }
        }
        self.audio_clips = next_audio;

        // 4. Unlocked Subtitle Cues
        let locked_s = self.locked_subtitle_tracks.clone();
        let mut next_subs = Vec::with_capacity(self.subtitle_cues.len() + 2);
        for cue in self.subtitle_cues.drain(..) {
            if !locked_s.contains(&cue.track_index)
                && cut_ms > cue.start_ms + min_piece
                && cut_ms + min_piece < cue.end_ms
            {
                let mut left = cue.clone();
                left.end_ms = cut_ms;
                let mut right = cue;
                right.id = new_id();
                right.start_ms = cut_ms;
                next_subs.push(left);
                next_subs.push(right);
                cuts += 1;
            } else {
                next_subs.push(cue);
            }
        }
        self.subtitle_cues = next_subs;

        (cuts, right_v1_id)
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
    pub bin_folders: Vec<MediaBinFolder>,
    #[serde(default)]
    pub sequences: Vec<TimelineSequence>,
    #[serde(rename = "activeSequenceIndex", default)]
    pub active_sequence_index: usize,
    #[serde(rename = "magneticSnapEnabled", default = "default_true")]
    pub magnetic_snap_enabled: bool,
    #[serde(rename = "rippleSyncEnabled", default = "default_true")]
    pub ripple_sync_enabled: bool,
    #[serde(rename = "muteAllImportedVideos", default)]
    pub mute_all_imported_videos: bool,
    #[serde(default)]
    pub watermark: BrandWatermarkConfig,
    #[serde(default)]
    pub logo_overlay: StandaloneLogoConfig,
    #[serde(default)]
    pub gallery_stills: Vec<GalleryStill>,
    #[serde(default)]
    pub lut_library: Vec<String>,
}

impl Default for ProjectDocument {
    fn default() -> Self {
        Self {
            schema_version: 6,
            title: "Untitled LumaCut Project".to_string(),
            aspect_ratio: AspectRatio::Landscape16x9,
            media_bin: Vec::new(),
            bin_folders: vec![
                MediaBinFolder {
                    id: "bin_master".to_string(),
                    name: "Master".to_string(),
                },
                MediaBinFolder {
                    id: "bin_broll".to_string(),
                    name: "B-Roll".to_string(),
                },
                MediaBinFolder {
                    id: "bin_audio".to_string(),
                    name: "Music & SFX".to_string(),
                },
            ],
            sequences: vec![TimelineSequence::new("Timeline 1")],
            active_sequence_index: 0,
            magnetic_snap_enabled: true,
            ripple_sync_enabled: true,
            mute_all_imported_videos: false,
            watermark: BrandWatermarkConfig::default(),
            logo_overlay: StandaloneLogoConfig::default(),
            gallery_stills: Vec::new(),
            lut_library: Vec::new(),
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

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum AiProviderKind {
    Auto,
    Gemini,
    OpenAi,
    Claude,
    DeepSeek,
    OfflineLocal,
}

impl Default for AiProviderKind {
    fn default() -> Self {
        Self::Auto
    }
}

impl AiProviderKind {
    pub const ALL: [AiProviderKind; 6] = [
        AiProviderKind::Auto,
        AiProviderKind::Gemini,
        AiProviderKind::OpenAi,
        AiProviderKind::Claude,
        AiProviderKind::DeepSeek,
        AiProviderKind::OfflineLocal,
    ];

    pub fn label(self) -> &'static str {
        match self {
            AiProviderKind::Auto => "Auto (Best Configured Key)",
            AiProviderKind::Gemini => "Google Gemini",
            AiProviderKind::OpenAi => "OpenAI",
            AiProviderKind::Claude => "Anthropic Claude",
            AiProviderKind::DeepSeek => "DeepSeek",
            AiProviderKind::OfflineLocal => "Offline Local Model",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum AiCaptionsEngine {
    Auto,
    GeminiAudio,
    OpenAiWhisper,
    LocalWhisper,
    FfmpegSpeechTiming,
}

impl Default for AiCaptionsEngine {
    fn default() -> Self {
        Self::Auto
    }
}

impl AiCaptionsEngine {
    #[allow(dead_code)]
    pub const ALL: [AiCaptionsEngine; 5] = [
        AiCaptionsEngine::Auto,
        AiCaptionsEngine::GeminiAudio,
        AiCaptionsEngine::OpenAiWhisper,
        AiCaptionsEngine::LocalWhisper,
        AiCaptionsEngine::FfmpegSpeechTiming,
    ];

    /// User-selectable speech-to-text engines shown in dropdowns (hides legacy
    /// placeholder `FfmpegSpeechTiming` so subtitles always use real AI STT).
    pub const USER_SELECTABLE: [AiCaptionsEngine; 4] = [
        AiCaptionsEngine::Auto,
        AiCaptionsEngine::GeminiAudio,
        AiCaptionsEngine::OpenAiWhisper,
        AiCaptionsEngine::LocalWhisper,
    ];

    pub fn label(self) -> &'static str {
        match self {
            AiCaptionsEngine::Auto => "Auto (Best Ready Engine)",
            AiCaptionsEngine::GeminiAudio => "Google Gemini Audio",
            AiCaptionsEngine::OpenAiWhisper => "OpenAI Whisper API",
            AiCaptionsEngine::LocalWhisper => "Local Whisper (Offline GGML)",
            AiCaptionsEngine::FfmpegSpeechTiming => "FFmpeg Speech Timing (Offline)",
        }
    }

    pub fn short_label(self) -> &'static str {
        match self {
            AiCaptionsEngine::Auto => "Auto",
            AiCaptionsEngine::GeminiAudio => "Gemini Audio",
            AiCaptionsEngine::OpenAiWhisper => "OpenAI Whisper",
            AiCaptionsEngine::LocalWhisper => "Local Whisper",
            AiCaptionsEngine::FfmpegSpeechTiming => "FFmpeg Timing",
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct AiProviderConfig {
    #[serde(default)]
    pub preferred_provider: AiProviderKind,
    #[serde(default)]
    pub captions_engine: AiCaptionsEngine,
    #[serde(default = "default_openai_transcribe_model")]
    pub openai_transcribe_model: String,
    #[serde(default)]
    pub assistant_provider: AiProviderKind,
    #[serde(default)]
    pub translation_provider: AiProviderKind,
    #[serde(default)]
    pub gemini_api_key: String,
    #[serde(default = "default_gemini_model")]
    pub gemini_model: String,
    #[serde(default)]
    pub openai_api_key: String,
    #[serde(default = "default_openai_model")]
    pub openai_model: String,
    #[serde(default)]
    pub claude_api_key: String,
    #[serde(default = "default_claude_model")]
    pub claude_model: String,
    #[serde(default)]
    pub deepseek_api_key: String,
    #[serde(default = "default_deepseek_model")]
    pub deepseek_model: String,
    #[serde(default)]
    pub elevenlabs_api_key: String,
    #[serde(default)]
    pub caption_mode: String,
    #[serde(default)]
    pub offline_models_dir: String,
    #[serde(default = "default_local_llm_url")]
    pub local_llm_endpoint: String,
    #[serde(default = "default_whisper_id")]
    pub selected_offline_whisper_id: String,
    #[serde(default = "default_gguf_id")]
    pub selected_offline_llm_id: String,
}

pub const GEMINI_MODEL_PRESETS: &[&str] = &[
    "gemini-3.5-flash-lite",
    "gemini-3.5-flash",
    "gemini-3.5-pro",
    "gemini-3-flash",
];
pub const OPENAI_CHAT_MODEL_PRESETS: &[&str] = &["gpt-5-mini", "gpt-5", "gpt-4.1-mini", "gpt-4.1"];
pub const OPENAI_STT_MODEL_PRESETS: &[&str] = &[
    "gpt-transcribe",
    "gpt-4o-mini-transcribe",
    "gpt-4o-transcribe",
    "whisper-1",
];
pub const CLAUDE_MODEL_PRESETS: &[&str] = &[
    "claude-sonnet-5-5",
    "claude-haiku-5-5",
    "claude-opus-5-5",
    "claude-sonnet-4-5",
];
pub const DEEPSEEK_MODEL_PRESETS: &[&str] = &["deepseek-chat", "deepseek-reasoner"];

fn default_gemini_model() -> String {
    "gemini-3.5-flash-lite".to_string()
}
fn default_openai_model() -> String {
    "gpt-5-mini".to_string()
}
fn default_openai_transcribe_model() -> String {
    "gpt-transcribe".to_string()
}
fn default_claude_model() -> String {
    "claude-sonnet-5-5".to_string()
}
fn default_deepseek_model() -> String {
    "deepseek-chat".to_string()
}
fn default_local_llm_url() -> String {
    "http://127.0.0.1:11434/v1/chat/completions".to_string()
}
fn default_whisper_id() -> String {
    "whisper_base".to_string()
}
fn default_gguf_id() -> String {
    "qwen25_1_5b".to_string()
}

impl AiProviderConfig {
    pub fn effective_assistant_provider(&self) -> AiProviderKind {
        if self.assistant_provider != AiProviderKind::Auto {
            self.assistant_provider
        } else {
            self.preferred_provider
        }
    }

    pub fn effective_translation_provider(&self) -> AiProviderKind {
        if self.translation_provider != AiProviderKind::Auto {
            self.translation_provider
        } else {
            self.preferred_provider
        }
    }

    /// Automatically migrates retired/deprecated saved model IDs (e.g. `gemini-2.5-flash`,
    /// `gpt-4o-mini`, `whisper-1`, `claude-3-5-sonnet-latest`) to their latest active 2026
    /// equivalents on startup while leaving custom or current model IDs untouched.
    pub fn migrate_deprecated_models(&mut self) -> Vec<String> {
        let mut notes = Vec::new();

        // Strip accidental "models/" prefix if pasted directly from Google API docs/errors
        let gem_clean = self
            .gemini_model
            .trim()
            .strip_prefix("models/")
            .unwrap_or(self.gemini_model.trim())
            .to_string();
        if gem_clean != self.gemini_model {
            self.gemini_model = gem_clean;
        }

        let gem_lower = self.gemini_model.to_lowercase();
        if gem_lower.is_empty()
            || gem_lower == "gemini-2.5-flash"
            || gem_lower == "gemini-2.0-flash"
            || gem_lower == "gemini-2.0-flash-exp"
            || gem_lower.starts_with("gemini-1.5-")
            || gem_lower.starts_with("gemini-1.0-")
        {
            let old = self.gemini_model.clone();
            self.gemini_model = default_gemini_model();
            notes.push(format!("Gemini {old} → {}", self.gemini_model));
        } else if gem_lower == "gemini-2.5-pro" {
            self.gemini_model = "gemini-3.5-pro".to_string();
            notes.push("Gemini gemini-2.5-pro → gemini-3.5-pro".to_string());
        }

        let oai_lower = self.openai_model.trim().to_lowercase();
        if oai_lower.is_empty() || oai_lower == "gpt-4o-mini" {
            let old = self.openai_model.clone();
            self.openai_model = default_openai_model();
            notes.push(format!("OpenAI {old} → {}", self.openai_model));
        } else if oai_lower == "gpt-4o" {
            self.openai_model = "gpt-5".to_string();
            notes.push("OpenAI gpt-4o → gpt-5".to_string());
        }

        let stt_lower = self.openai_transcribe_model.trim().to_lowercase();
        if stt_lower.is_empty() || stt_lower == "whisper-1" {
            let old = self.openai_transcribe_model.clone();
            self.openai_transcribe_model = default_openai_transcribe_model();
            notes.push(format!(
                "OpenAI STT {old} → {}",
                self.openai_transcribe_model
            ));
        }

        let claude_lower = self.claude_model.trim().to_lowercase();
        if claude_lower.is_empty()
            || claude_lower == "claude-3-5-sonnet-latest"
            || claude_lower == "claude-3-7-sonnet-latest"
        {
            let old = self.claude_model.clone();
            self.claude_model = default_claude_model();
            notes.push(format!("Claude {old} → {}", self.claude_model));
        } else if claude_lower == "claude-3-5-haiku-latest" {
            self.claude_model = "claude-haiku-5-5".to_string();
            notes.push("Claude claude-3-5-haiku-latest → claude-haiku-5-5".to_string());
        }

        if self.deepseek_model.trim().is_empty() {
            self.deepseek_model = default_deepseek_model();
        }

        if self.captions_engine == AiCaptionsEngine::FfmpegSpeechTiming {
            self.captions_engine = AiCaptionsEngine::Auto;
            notes.push("Captions engine FFmpeg Speech Timing → Auto (AI STT)".to_string());
        }

        notes
    }
}

impl Default for AiProviderConfig {
    fn default() -> Self {
        Self {
            preferred_provider: AiProviderKind::Auto,
            captions_engine: AiCaptionsEngine::Auto,
            openai_transcribe_model: default_openai_transcribe_model(),
            assistant_provider: AiProviderKind::Auto,
            translation_provider: AiProviderKind::Auto,
            gemini_api_key: String::new(),
            gemini_model: default_gemini_model(),
            openai_api_key: String::new(),
            openai_model: default_openai_model(),
            claude_api_key: String::new(),
            claude_model: default_claude_model(),
            deepseek_api_key: String::new(),
            deepseek_model: default_deepseek_model(),
            elevenlabs_api_key: String::new(),
            caption_mode: "Native Audio Language".to_string(),
            offline_models_dir: String::new(),
            local_llm_endpoint: default_local_llm_url(),
            selected_offline_whisper_id: default_whisper_id(),
            selected_offline_llm_id: default_gguf_id(),
        }
    }
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct RecentProjectEntry {
    pub path: String,
    pub title: String,
    #[serde(default = "default_1920")]
    pub width: u32,
    #[serde(default = "default_1080")]
    pub height: u32,
    #[serde(default = "default_fps_u32")]
    pub fps: u32,
    #[serde(default)]
    pub duration_ms: u64,
    #[serde(default)]
    pub updated_epoch_secs: u64,
    #[serde(default)]
    pub thumbnail_path: Option<String>,
    #[serde(default)]
    pub preview_media_path: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
pub struct WorkspaceSettings {
    #[serde(default = "default_true")]
    pub use_proxies_for_preview: bool,
    #[serde(default)]
    pub performance_mode: PerformanceMode,
    #[serde(default)]
    pub hw_accel_profile: HwAccelProfile,
    #[serde(default = "default_true")]
    pub hw_encode_enabled: bool,
    #[serde(default = "default_true")]
    pub autosave_enabled: bool,
    #[serde(default)]
    pub custom_presets: Vec<ExportPreset>,
    #[serde(default)]
    pub recent_projects: Vec<String>,
    #[serde(default)]
    pub recent_project_entries: Vec<RecentProjectEntry>,
    #[serde(default)]
    pub ai_config: AiProviderConfig,
}

impl Default for WorkspaceSettings {
    fn default() -> Self {
        Self {
            use_proxies_for_preview: true,
            performance_mode: PerformanceMode::Balanced,
            hw_accel_profile: HwAccelProfile::Direct3D11Priority,
            hw_encode_enabled: true,
            autosave_enabled: true,
            custom_presets: Vec::new(),
            recent_projects: Vec::new(),
            recent_project_entries: Vec::new(),
            ai_config: AiProviderConfig::default(),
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
    format!("{hours:02}:{mins:02}:{secs:02}:{frames:02}")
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
    fn color_node_graph_compiles_wheels_curves_and_respects_bypass() {
        let mut graph = ColorGradeGraph::default();
        assert!(graph.compile_vf().is_empty());

        graph.nodes[0].contrast = 1.25;
        graph.nodes[0].temperature = 0.4;
        graph.nodes[0].master_curve = [0.0, 0.20, 0.55, 0.80, 1.0];
        let compiled = graph.compile_vf();
        assert!(compiled.iter().any(|f| f.starts_with("eq=")));
        assert!(compiled.iter().any(|f| f.starts_with("colorbalance=")));
        assert!(compiled.iter().any(|f| f.starts_with("curves=")));

        graph.bypass_all = true;
        assert!(graph.compile_vf().is_empty());
    }

    #[test]
    fn vfx_node_graph_inserts_and_compiles_filters_in_order() {
        let mut graph = VfxNodeGraph::default();
        assert!(graph.compile_vf().is_empty());
        graph.insert_node_before_output(VfxNodeKind::GaussianBlur);
        graph.insert_node_before_output(VfxNodeKind::FilmGrain);
        let filters = graph.compile_vf();
        assert_eq!(filters.len(), 2);
        assert!(filters[0].starts_with("gblur="));
        assert!(filters[1].starts_with("noise="));
    }

    #[test]
    fn fairlight_audio_channel_compiles_dsp_rack() {
        let mut ch = AudioTrackChannel::new(0);
        ch.eq_enabled = true;
        ch.eq_bands_db = [3.0, 0.0, -2.0, 4.0, 0.0];
        ch.compressor_enabled = true;
        ch.limiter_enabled = true;
        ch.noise_reduction_enabled = true;
        ch.gain_db = -3.0;
        let af = ch.compile_af();
        assert!(af.iter().any(|f| f.contains("afftdn")));
        assert!(af.iter().any(|f| f.contains("equalizer=f=80")));
        assert!(af.iter().any(|f| f.contains("acompressor")));
        assert!(af.iter().any(|f| f.contains("alimiter")));
        assert!(af.iter().any(|f| f.contains("volume=-3.0dB")));
    }

    #[test]
    fn project_document_json_v6_round_trip() {
        let doc = ProjectDocument::default();
        assert_eq!(doc.schema_version, 6);
        let json = serde_json::to_string(&doc).expect("serialize");
        let parsed: ProjectDocument = serde_json::from_str(&json).expect("deserialize");
        assert_eq!(doc, parsed);
    }

    #[test]
    fn cubic_bezier_and_chroma_key_filter_compile_accurately() {
        let mid = evaluate_cubic_bezier(0.5, 0.42, 0.0, 0.58, 1.0);
        assert!((mid - 0.5).abs() < 0.02);
        let fast_start = evaluate_cubic_bezier(0.3, 0.0, 0.9, 0.2, 1.0);
        assert!(fast_start > 0.5);

        assert_eq!(parse_hex_rgb("#0047BB"), [0, 71, 187]);
        assert_eq!(format_hex_rgb([0, 177, 64]), "#00B140");
    }

    #[test]
    fn logo_entrance_presets_evaluate_scale_rotation_and_settle() {
        for preset in LogoEntrancePreset::ALL {
            let (s0, r0, dur, easing) = preset.default_params();
            let start = evaluate_logo_entrance(preset, s0, r0, dur, easing, 0);
            let mid = evaluate_logo_entrance(preset, s0, r0, dur, easing, dur / 2);
            let end = evaluate_logo_entrance(preset, s0, r0, dur, easing, dur);

            assert!(start.scale_mul.is_finite() && mid.scale_mul.is_finite());
            assert!(start.rotation_deg.is_finite() && mid.rotation_deg.is_finite());
            assert!((end.scale_mul - 1.0).abs() < 0.001);
            assert!(end.rotation_deg.abs() < 0.001);
            assert!((end.alpha_mul - 1.0).abs() < 0.001);
        }
        let spin = evaluate_logo_entrance(
            LogoEntrancePreset::SpiralPop,
            0.20,
            -360.0,
            720,
            EasingCurve::Linear,
            360,
        );
        assert!((spin.scale_mul - 0.60).abs() < 0.02);
        assert!((spin.rotation_deg - (-180.0)).abs() < 1.0);
    }

    #[test]
    fn vfx_motion_blur_node_compiles_tmix_and_respects_bypass() {
        assert_eq!(VfxNodeKind::MotionBlur.label(), "Motion Blur");
        assert!(VfxNodeKind::ADDABLE.contains(&VfxNodeKind::MotionBlur));

        let mut graph = VfxNodeGraph::default();
        graph.insert_node_before_output(VfxNodeKind::MotionBlur);
        let node = graph
            .nodes
            .iter_mut()
            .find(|n| n.kind == VfxNodeKind::MotionBlur)
            .expect("MotionBlur node inserted");
        node.amount = 0.2;
        node.anim_speed = 0.5;
        let subtle = node.compile_vf().expect("subtle tmix filter");
        assert!(subtle.starts_with("tmix=frames="));
        assert!(subtle.contains(":weights='1.00 "));

        node.amount = 1.0;
        node.anim_speed = 4.0;
        let heavy = node.compile_vf().expect("heavy tmix filter");
        assert!(heavy.starts_with("tmix=frames=7:weights='"));

        node.enabled = false;
        assert!(node.compile_vf().is_none());
    }

    #[test]
    fn all_addable_vfx_nodes_and_templates_compile_cleanly() {
        assert_eq!(VfxNodeKind::ADDABLE.len(), 22);
        for kind in VfxNodeKind::ADDABLE {
            assert!(!kind.label().is_empty());
            let mut graph = VfxNodeGraph::default();
            graph.insert_node_before_output(kind);
            if let Some(node) = graph.nodes.iter_mut().find(|n| n.kind == kind) {
                if kind == VfxNodeKind::Transform {
                    node.amount = 0.85;
                }
                let vf = node.compile_vf();
                if kind != VfxNodeKind::Merge {
                    assert!(
                        vf.as_deref().map(|s| !s.is_empty()).unwrap_or(false),
                        "Expected non-empty FFmpeg filter for {:?}",
                        kind
                    );
                }
            }
        }

        // Verify all 5 One-Click VFX Templates compile cleanly in order
        let templates: &[&[VfxNodeKind]] = &[
            &[VfxNodeKind::Glow, VfxNodeKind::FilmGrain, VfxNodeKind::Vignette],
            &[VfxNodeKind::ChromaKey, VfxNodeKind::Sharpen],
            &[VfxNodeKind::ChromaticAberration, VfxNodeKind::ShapeMask],
            &[
                VfxNodeKind::GlitchVhs,
                VfxNodeKind::ChromaticAberration,
                VfxNodeKind::Vignette,
            ],
            &[
                VfxNodeKind::CameraShake,
                VfxNodeKind::LightLeak,
                VfxNodeKind::MotionBlur,
            ],
        ];
        for tpl in templates {
            let mut graph = VfxNodeGraph::default();
            for &kind in *tpl {
                graph.insert_node_before_output(kind);
            }
            let filters = graph.compile_vf();
            assert_eq!(filters.len(), tpl.len());
        }
    }

    #[test]
    fn multitrack_ripple_sync_keeps_unlocked_tracks_aligned_and_respects_locks() {
        let mut seq = TimelineSequence::new("Sync Test");
        let mut t1 = TextOverlay::default();
        t1.track_index = 0;
        t1.start_time_ms = 6_000;
        t1.duration_ms = 2_000;
        let mut t_locked = TextOverlay::default();
        t_locked.track_index = 1;
        t_locked.start_time_ms = 6_000;
        t_locked.duration_ms = 2_000;
        seq.text_overlays = vec![t1, t_locked];
        seq.locked_title_tracks = vec![1];

        let mut cue = SubtitleCue::default();
        cue.start_ms = 5_500;
        cue.end_ms = 7_500;
        seq.subtitle_cues = vec![cue];

        seq.audio_clips = vec![AudioClip {
            id: "a1".to_string(),
            file_path: "vo.wav".to_string(),
            display_name: "VO".to_string(),
            track_index: 0,
            start_time_ms: 6_000,
            duration_ms: 3_000,
            volume: 1.0,
            is_muted: false,
            fade_in_ms: 0,
            fade_out_ms: 0,
            pan: 0.0,
            pitch_semitones: 0.0,
            fade_curve: EasingCurve::Linear,
            auto_ducking: false,
            eq_bass_db: 0.0,
            eq_mid_db: 0.0,
            eq_treble_db: 0.0,
        }];
        seq.chapter_markers = vec![ChapterMarker {
            id: "m1".to_string(),
            time_ms: 6_500,
            label: "Act 2".to_string(),
        }];

        // Delete 2,000ms V1 segment [2_000..4_000) -> unlocked items shift left by 2,000ms
        seq.apply_v1_ripple_remove(2_000, 4_000);
        assert_eq!(seq.text_overlays[0].start_time_ms, 4_000);
        assert_eq!(seq.text_overlays[1].start_time_ms, 6_000); // Locked track stays put!
        assert_eq!(seq.subtitle_cues[0].start_ms, 3_500);
        assert_eq!(seq.subtitle_cues[0].end_ms, 5_500);
        assert_eq!(seq.audio_clips[0].start_time_ms, 4_000);
        assert_eq!(seq.chapter_markers[0].time_ms, 4_500);

        // Split all unlocked tracks at 4_500ms -> splits unlocked title, subtitle, and audio; skips locked title!
        let (cuts, _) = seq.split_all_unlocked_at(4_500);
        assert_eq!(cuts, 3);
        assert_eq!(seq.text_overlays.len(), 3); // 2 from split unlocked title + 1 untouched locked title
        assert_eq!(seq.subtitle_cues.len(), 2);
        assert_eq!(seq.audio_clips.len(), 2);
    }

    #[test]
    fn v1_transition_seam_opening_clamping_and_easing_work_consistently() {
        assert_eq!(clamp_transition_duration_ms(600, 180, 4_000), 0);
        assert_eq!(clamp_transition_duration_ms(1_200, 1_000, 4_000), 450);
        assert_eq!(clamp_transition_duration_ms(600, 4_000, 4_000), 600);

        let mut c0 = VideoClip::default();
        c0.id = "c0".to_string();
        c0.track_index = 0;
        c0.trim_start_ms = 0;
        c0.trim_end_ms = 4_000;
        c0.incoming_transition_id = Some("tr_fadeblack".to_string());
        c0.incoming_transition_duration_ms = Some(1_000);
        c0.incoming_transition_curve = Some(EasingCurve::EaseOut);
        c0.transition_id = Some("tr_fade".to_string());
        c0.transition_duration_ms = 600;
        c0.transition_curve = EasingCurve::EaseIn;

        let mut c1 = VideoClip::default();
        c1.id = "c1".to_string();
        c1.track_index = 0;
        c1.trim_start_ms = 0;
        c1.trim_end_ms = 4_000;
        c1.incoming_transition_id = Some("tr_wipeleft".to_string());
        c1.incoming_transition_duration_ms = Some(800);
        c1.incoming_transition_curve = Some(EasingCurve::Linear);

        let opening = resolve_opening_transition(&c0).expect("opening transition should resolve");
        assert_eq!(opening.transition_id, "tr_fadeblack");
        assert_eq!(opening.duration_ms, 1_000);
        assert_eq!(opening.easing, EasingCurve::EaseOut);
        assert!(opening.from_incoming_override);

        // Next clip's incoming override wins over previous clip's outgoing transition.
        let seam = resolve_v1_seam_transition(&c0, &c1).expect("seam should resolve");
        assert_eq!(seam.transition_id, "tr_wipeleft");
        assert_eq!(seam.duration_ms, 800);
        assert_eq!(seam.easing, EasingCurve::Linear);
        assert!(seam.from_incoming_override);

        let mut seq = TimelineSequence::new("Transitions Test");
        seq.video_clips = vec![c0, c1];

        let open_win = seq.active_transition_at(500).expect("opening window active");
        assert!(open_win.is_opening);
        assert!((open_win.raw_progress - 0.5).abs() < 0.01);
        assert!(open_win.eased_progress > 0.5);

        let seam_win = seq.active_transition_at(3_900).expect("seam window active");
        assert!(!seam_win.is_opening);
        assert!(seam_win.from_incoming_override);
        assert_eq!(seam_win.transition_id, "tr_wipeleft");

        // 4000 + 4000 - 800 overlap = 7200ms export length
        assert_eq!(seq.v1_export_duration_ms(), 7_200);
    }
}

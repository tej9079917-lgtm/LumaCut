use eframe::egui::{self, Color32, CornerRadius, Margin, Stroke, Visuals};

// Dark Graphite Pro-Suite Palette (modeled on DaVinci Resolve 21 screenshots) + LumaCut Studio Accents
pub const GRAPHITE_CANVAS: Color32 = Color32::from_rgb(0x14, 0x15, 0x18);
pub const PANEL_SURFACE: Color32 = Color32::from_rgb(0x1C, 0x1E, 0x22);
pub const ELEVATED_CTRL: Color32 = Color32::from_rgb(0x24, 0x27, 0x2D);
pub const HOVER_CTRL: Color32 = Color32::from_rgb(0x2C, 0x30, 0x38);
pub const BORDER_HAIRLINE: Color32 = Color32::from_rgb(0x2E, 0x32, 0x3A);

// Signature Pro-Suite Accents
pub const PRO_CRIMSON: Color32 = Color32::from_rgb(0xE0, 0x48, 0x3E); // Playhead blade, active page dock underline, mute/record alert
pub const ELECTRIC_LIME: Color32 = Color32::from_rgb(0xC8, 0xFF, 0x00); // LumaCut signature primary CTA & active selection
pub const ON_LIME: Color32 = Color32::from_rgb(0x10, 0x12, 0x14);
pub const CHALK_WHITE: Color32 = Color32::from_rgb(0xEC, 0xEE, 0xF2);
pub const SILVER_MUTED: Color32 = Color32::from_rgb(0x8E, 0x95, 0xA2);
pub const SLATE_DIM: Color32 = Color32::from_rgb(0x5E, 0x65, 0x73);
pub const ERROR_CRIMSON: Color32 = Color32::from_rgb(0xEF, 0x44, 0x44);

// Track & Discipline Semantic Accents (matching screenshot color coding)
pub const TRACK_VIDEO_BLUE: Color32 = Color32::from_rgb(0x3B, 0x7D, 0xD8);
pub const TRACK_VIDEO_FILL: Color32 = Color32::from_rgb(0x22, 0x3B, 0x5C);
pub const TRACK_OVERLAY_CYAN: Color32 = Color32::from_rgb(0x06, 0xB6, 0xD4);
pub const TRACK_AUDIO_EMERALD: Color32 = Color32::from_rgb(0x2D, 0x9A, 0x6F);
pub const TRACK_AUDIO_FILL: Color32 = Color32::from_rgb(0x1A, 0x4A, 0x37);
pub const TRACK_TITLE_AMBER: Color32 = Color32::from_rgb(0xF5, 0x9E, 0x0B);
pub const TRACK_VFX_VIOLET: Color32 = Color32::from_rgb(0x9B, 0x5D, 0xE5);
pub const TRACK_SUBTITLE_TEAL: Color32 = Color32::from_rgb(0x14, 0xB8, 0xA6);
pub const TRACK_AUDIO_ROSE: Color32 = Color32::from_rgb(0xE0, 0x48, 0x3E);

// Backward-compatible aliases used across studio panels
pub const OBSIDIAN_BG: Color32 = GRAPHITE_CANVAS;
pub const STUDIO_SLATE: Color32 = PANEL_SURFACE;
pub const ACTIVE_RAIL: Color32 = ELEVATED_CTRL;
pub const TRACK_TITLE_EMERALD: Color32 = TRACK_AUDIO_EMERALD;

pub fn video_track_color(track_idx: usize) -> Color32 {
    match track_idx % 4 {
        0 => TRACK_VIDEO_BLUE,
        1 => TRACK_OVERLAY_CYAN,
        2 => TRACK_VFX_VIOLET,
        _ => TRACK_TITLE_AMBER,
    }
}

pub fn audio_track_color(track_idx: usize) -> Color32 {
    match track_idx % 4 {
        0 => TRACK_AUDIO_EMERALD,
        1 => TRACK_SUBTITLE_TEAL,
        2 => TRACK_TITLE_AMBER,
        _ => TRACK_VFX_VIOLET,
    }
}

pub fn apply_lumacut_theme(ctx: &egui::Context) {
    let mut visuals = Visuals::dark();
    visuals.panel_fill = GRAPHITE_CANVAS;
    visuals.window_fill = PANEL_SURFACE;
    visuals.faint_bg_color = ELEVATED_CTRL;
    visuals.extreme_bg_color = Color32::from_rgb(0x0E, 0x0F, 0x12);
    visuals.window_stroke = Stroke::new(1.0_f32, BORDER_HAIRLINE);
    visuals.window_corner_radius = CornerRadius::same(6);
    visuals.selection.bg_fill = Color32::from_rgba_unmultiplied(0xC8, 0xFF, 0x00, 42);
    visuals.selection.stroke = Stroke::new(1.0_f32, ELECTRIC_LIME);

    visuals.widgets.noninteractive.bg_fill = PANEL_SURFACE;
    visuals.widgets.noninteractive.weak_bg_fill = PANEL_SURFACE;
    visuals.widgets.noninteractive.bg_stroke = Stroke::new(1.0_f32, BORDER_HAIRLINE);
    visuals.widgets.noninteractive.fg_stroke = Stroke::new(1.0_f32, CHALK_WHITE);
    visuals.widgets.noninteractive.corner_radius = CornerRadius::same(4);

    visuals.widgets.inactive.bg_fill = ELEVATED_CTRL;
    visuals.widgets.inactive.weak_bg_fill = ELEVATED_CTRL;
    visuals.widgets.inactive.bg_stroke = Stroke::new(1.0_f32, BORDER_HAIRLINE);
    visuals.widgets.inactive.fg_stroke = Stroke::new(1.0_f32, CHALK_WHITE);
    visuals.widgets.inactive.corner_radius = CornerRadius::same(4);

    visuals.widgets.hovered.bg_fill = HOVER_CTRL;
    visuals.widgets.hovered.weak_bg_fill = HOVER_CTRL;
    visuals.widgets.hovered.bg_stroke = Stroke::new(1.0_f32, Color32::from_rgb(0x4E, 0x55, 0x64));
    visuals.widgets.hovered.fg_stroke = Stroke::new(1.0_f32, CHALK_WHITE);
    visuals.widgets.hovered.corner_radius = CornerRadius::same(4);

    visuals.widgets.active.bg_fill = ELECTRIC_LIME;
    visuals.widgets.active.weak_bg_fill = ELECTRIC_LIME;
    visuals.widgets.active.bg_stroke = Stroke::new(1.0_f32, ELECTRIC_LIME);
    visuals.widgets.active.fg_stroke = Stroke::new(1.5_f32, ON_LIME);
    visuals.widgets.active.corner_radius = CornerRadius::same(4);

    ctx.set_visuals(visuals);
}

pub fn studio_card_frame() -> egui::Frame {
    egui::Frame::new()
        .fill(PANEL_SURFACE)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(5))
        .inner_margin(Margin::same(8))
}

pub fn inset_panel_frame() -> egui::Frame {
    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(4))
        .inner_margin(Margin::same(6))
}

pub fn parse_hex_color(hex: &str, fallback: Color32) -> Color32 {
    let clean = hex.trim().trim_start_matches('#');
    if clean.len() == 6 {
        if let (Ok(r), Ok(g), Ok(b)) = (
            u8::from_str_radix(&clean[0..2], 16),
            u8::from_str_radix(&clean[2..4], 16),
            u8::from_str_radix(&clean[4..6], 16),
        ) {
            return Color32::from_rgb(r, g, b);
        }
    }
    fallback
}

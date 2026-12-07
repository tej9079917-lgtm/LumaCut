use eframe::egui::{self, Color32, CornerRadius, Margin, Stroke, Visuals};

pub const OBSIDIAN_BG: Color32 = Color32::from_rgb(0x0A, 0x0C, 0x10);
pub const STUDIO_SLATE: Color32 = Color32::from_rgb(0x12, 0x16, 0x1E);
pub const ACTIVE_RAIL: Color32 = Color32::from_rgb(0x1B, 0x21, 0x2D);
pub const BORDER_HAIRLINE: Color32 = Color32::from_rgb(0x25, 0x2C, 0x3B);
pub const ELECTRIC_LIME: Color32 = Color32::from_rgb(0xC8, 0xFF, 0x00);
pub const ON_LIME: Color32 = Color32::from_rgb(0x0A, 0x0C, 0x10);
pub const CHALK_WHITE: Color32 = Color32::from_rgb(0xF4, 0xF5, 0xF7);
pub const SILVER_MUTED: Color32 = Color32::from_rgb(0x94, 0xA3, 0xB8);
pub const SLATE_DIM: Color32 = Color32::from_rgb(0x64, 0x74, 0x8B);
pub const ERROR_CRIMSON: Color32 = Color32::from_rgb(0xEF, 0x44, 0x44);

pub const TRACK_VIDEO_BLUE: Color32 = Color32::from_rgb(0x3B, 0x82, 0xF6);
pub const TRACK_OVERLAY_CYAN: Color32 = Color32::from_rgb(0x06, 0xB6, 0xD4);
pub const TRACK_TITLE_EMERALD: Color32 = Color32::from_rgb(0x10, 0xB9, 0x81);
pub const TRACK_AUDIO_ROSE: Color32 = Color32::from_rgb(0xF4, 0x3F, 0x5E);
pub const TRACK_VIOLET: Color32 = Color32::from_rgb(0xA8, 0x55, 0xF7);
pub const TRACK_AMBER: Color32 = Color32::from_rgb(0xF5, 0x9E, 0x0B);

pub fn video_track_color(track_idx: usize) -> Color32 {
    match track_idx % 4 {
        0 => TRACK_VIDEO_BLUE,
        1 => TRACK_OVERLAY_CYAN,
        2 => TRACK_VIOLET,
        _ => TRACK_AMBER,
    }
}

pub fn audio_track_color(track_idx: usize) -> Color32 {
    match track_idx % 4 {
        0 => TRACK_AUDIO_ROSE,
        1 => TRACK_AMBER,
        2 => TRACK_TITLE_EMERALD,
        _ => TRACK_VIOLET,
    }
}

pub fn apply_lumacut_theme(ctx: &egui::Context) {
    let mut visuals = Visuals::dark();
    visuals.panel_fill = OBSIDIAN_BG;
    visuals.window_fill = STUDIO_SLATE;
    visuals.faint_bg_color = ACTIVE_RAIL;
    visuals.extreme_bg_color = OBSIDIAN_BG;
    visuals.window_stroke = Stroke::new(1.0, BORDER_HAIRLINE);
    visuals.window_corner_radius = CornerRadius::same(10);
    visuals.selection.bg_fill = Color32::from_rgba_unmultiplied(0xC8, 0xFF, 0x00, 48);
    visuals.selection.stroke = Stroke::new(1.0, ELECTRIC_LIME);

    visuals.widgets.noninteractive.bg_fill = STUDIO_SLATE;
    visuals.widgets.noninteractive.weak_bg_fill = STUDIO_SLATE;
    visuals.widgets.noninteractive.bg_stroke = Stroke::new(1.0, BORDER_HAIRLINE);
    visuals.widgets.noninteractive.fg_stroke = Stroke::new(1.0, CHALK_WHITE);
    visuals.widgets.noninteractive.corner_radius = CornerRadius::same(6);

    visuals.widgets.inactive.bg_fill = ACTIVE_RAIL;
    visuals.widgets.inactive.weak_bg_fill = ACTIVE_RAIL;
    visuals.widgets.inactive.bg_stroke = Stroke::new(1.0, BORDER_HAIRLINE);
    visuals.widgets.inactive.fg_stroke = Stroke::new(1.0, CHALK_WHITE);
    visuals.widgets.inactive.corner_radius = CornerRadius::same(6);

    visuals.widgets.hovered.bg_fill = Color32::from_rgb(0x23, 0x2B, 0x3A);
    visuals.widgets.hovered.weak_bg_fill = Color32::from_rgb(0x23, 0x2B, 0x3A);
    visuals.widgets.hovered.bg_stroke = Stroke::new(1.0, ELECTRIC_LIME);
    visuals.widgets.hovered.fg_stroke = Stroke::new(1.0, CHALK_WHITE);
    visuals.widgets.hovered.corner_radius = CornerRadius::same(6);

    visuals.widgets.active.bg_fill = ELECTRIC_LIME;
    visuals.widgets.active.weak_bg_fill = ELECTRIC_LIME;
    visuals.widgets.active.bg_stroke = Stroke::new(1.0, ELECTRIC_LIME);
    visuals.widgets.active.fg_stroke = Stroke::new(1.5, ON_LIME);
    visuals.widgets.active.corner_radius = CornerRadius::same(6);

    ctx.set_visuals(visuals);
}

pub fn studio_card_frame() -> egui::Frame {
    egui::Frame::new()
        .fill(STUDIO_SLATE)
        .stroke(Stroke::new(1.0, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(10))
        .inner_margin(Margin::same(10))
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

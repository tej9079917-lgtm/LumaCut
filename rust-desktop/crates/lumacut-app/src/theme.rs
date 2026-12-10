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
    install_unicode_fallback_fonts(ctx);
}

/// Candidate system Unicode font files covering Indic (Telugu, Hindi/Devanagari, Tamil, Kannada,
/// Malayalam, Bengali), Arabic, UI Symbols, and East Asian (Korean, Japanese, Chinese) scripts.
/// Appending these as fallback families prevents tofu boxes (`☐☐☐`) in live captions and timeline labels.
fn unicode_fallback_font_candidates() -> &'static [(&'static str, &'static str)] {
    #[cfg(windows)]
    {
        &[
            // Windows 10/11 Pan-Indic UI font (Telugu, Hindi, Tamil, Kannada, Malayalam, Bengali, Gujarati, etc.)
            ("nirmala_ttf", r"C:\Windows\Fonts\Nirmala.ttf"),
            ("nirmala_ui_ttf", r"C:\Windows\Fonts\NirmalaUI.ttf"),
            ("nirmala_ttc", r"C:\Windows\Fonts\Nirmala.ttc"),
            // Dedicated Windows Indic fallback fonts
            ("gautami_telugu", r"C:\Windows\Fonts\gautami.ttf"),
            ("vani_telugu", r"C:\Windows\Fonts\Vani.ttf"),
            ("mangal_hindi", r"C:\Windows\Fonts\mangal.ttf"),
            ("latha_tamil", r"C:\Windows\Fonts\latha.ttf"),
            // Windows UI Symbols & pan-European / Arabic / Hebrew coverage
            ("segoe_ui", r"C:\Windows\Fonts\segoeui.ttf"),
            ("segoe_sym", r"C:\Windows\Fonts\seguisym.ttf"),
            ("tahoma", r"C:\Windows\Fonts\tahoma.ttf"),
            ("arial", r"C:\Windows\Fonts\arial.ttf"),
            // East Asian (Korean, Chinese, Japanese)
            ("malgun_ko", r"C:\Windows\Fonts\malgun.ttf"),
            ("msyh_zh", r"C:\Windows\Fonts\msyh.ttc"),
            ("yugoth_ja", r"C:\Windows\Fonts\YuGothR.ttc"),
            ("meiryo_ja", r"C:\Windows\Fonts\meiryo.ttc"),
        ]
    }
    #[cfg(not(windows))]
    {
        &[
            ("noto_telugu", "/usr/share/fonts/truetype/noto/NotoSansTelugu-Regular.ttf"),
            ("noto_devanagari", "/usr/share/fonts/truetype/noto/NotoSansDevanagari-Regular.ttf"),
            ("noto_tamil", "/usr/share/fonts/truetype/noto/NotoSansTamil-Regular.ttf"),
            ("noto_sans", "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf"),
            ("dejavu_sans", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"),
            ("mac_telugu", "/System/Library/Fonts/Supplemental/Telugu MN.ttc"),
            ("mac_arial_uni", "/Library/Fonts/Arial Unicode.ttf"),
        ]
    }
}

/// Returns the first available pan-Unicode system font file on disk (e.g. `C:\Windows\Fonts\Nirmala.ttf`)
/// so FFmpeg `drawtext` caption burn-in renders Telugu, Hindi, Tamil, and international scripts properly.
pub fn find_system_unicode_font_path() -> Option<String> {
    for (_, path) in unicode_fallback_font_candidates() {
        if std::path::Path::new(path).is_file() {
            return Some((*path).to_string());
        }
    }
    None
}

/// Registers system Unicode fallback fonts into `egui::FontDefinitions` behind the default UI font
/// so international captions (Telugu, Hindi, Tamil, Arabic, Korean, Japanese) and symbols render cleanly.
pub fn install_unicode_fallback_fonts(ctx: &egui::Context) {
    let mut fonts = egui::FontDefinitions::default();
    let mut loaded_names: Vec<String> = Vec::new();
    let mut loaded_indic = false;
    let mut loaded_cjk = 0usize;

    for (id, path) in unicode_fallback_font_candidates() {
        // Avoid loading redundant Indic duplicates once Nirmala is loaded
        if loaded_indic
            && matches!(
                *id,
                "nirmala_ui_ttf" | "nirmala_ttc" | "gautami_telugu" | "vani_telugu" | "mangal_hindi" | "latha_tamil"
            )
        {
            continue;
        }
        // Cap heavy CJK fallback files to keep startup fast
        if matches!(*id, "malgun_ko" | "msyh_zh" | "yugoth_ja" | "meiryo_ja") && loaded_cjk >= 2 {
            continue;
        }
        if let Ok(bytes) = std::fs::read(path) {
            if bytes.len() < 1024 {
                continue;
            }
            let key = (*id).to_string();
            fonts.font_data.insert(
                key.clone(),
                std::sync::Arc::new(egui::FontData::from_owned(bytes)),
            );
            loaded_names.push(key);
            if matches!(*id, "nirmala_ttf" | "nirmala_ui_ttf" | "nirmala_ttc") {
                loaded_indic = true;
            }
            if matches!(*id, "malgun_ko" | "msyh_zh" | "yugoth_ja" | "meiryo_ja") {
                loaded_cjk += 1;
            }
        }
    }

    if !loaded_names.is_empty() {
        if let Some(prop) = fonts.families.get_mut(&egui::FontFamily::Proportional) {
            prop.extend(loaded_names.iter().cloned());
        }
        if let Some(mono) = fonts.families.get_mut(&egui::FontFamily::Monospace) {
            mono.extend(loaded_names);
        }
        ctx.set_fonts(fonts);
    }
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

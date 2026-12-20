use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    evaluate_logo_entrance, CustomOutroConfig, EasingCurve, LogoEntrancePreset, LogoFrameShape,
    OutroBgStyle, OutroExitMotion, OutroFontStyle, OutroIconKind, OutroMotion, OutroPlatform,
    StandaloneLogoConfig, TextAppearEffect, TextOverlay, WatermarkPosition,
};
use crate::theme::{
    inset_panel_frame, parse_hex_color, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ERROR_CRIMSON, ON_LIME, SILVER_MUTED, SLATE_DIM, TRACK_OVERLAY_CYAN,
    TRACK_TITLE_AMBER, TRACK_VFX_VIOLET,
};
use crate::ui_panels::tab_chip;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind,
    TextureId, Vec2,
};

/// Shared interactive UI block for Logo Entrance Scaling & Rotation (Presets + Custom Controls).
fn render_logo_entrance_controls(
    ui: &mut egui::Ui,
    id_prefix: &str,
    preset: &mut LogoEntrancePreset,
    start_scale: &mut f32,
    start_rotation_deg: &mut f32,
    duration_ms: &mut u64,
    easing: &mut EasingCurve,
) -> bool {
    let mut changed = false;
    ui.add_space(4.0);
    ui.label(
        RichText::new("Logo Entrance Scaling & Rotation")
            .strong()
            .color(TRACK_OVERLAY_CYAN)
            .size(10.5),
    );
    ui.horizontal_wrapped(|ui| {
        for p in LogoEntrancePreset::ALL {
            if tab_chip(ui, p.label(), *preset == p) {
                *preset = p;
                let (s0, r0, dur, ease) = p.default_params();
                *start_scale = s0;
                *start_rotation_deg = r0;
                *duration_ms = dur;
                *easing = ease;
                changed = true;
            }
        }
    });
    ui.add_space(3.0);
    if ui
        .add(egui::Slider::new(start_scale, 0.10..=2.50).text("Start Scale x"))
        .changed()
    {
        changed = true;
    }
    if ui
        .add(
            egui::Slider::new(start_rotation_deg, -360.0..=360.0)
                .suffix("°")
                .text("Start Angle"),
        )
        .changed()
    {
        changed = true;
    }
    let mut dur_f = (*duration_ms).clamp(150, 2_000) as f32;
    if ui
        .add(
            egui::Slider::new(&mut dur_f, 150.0..=2000.0)
                .suffix(" ms")
                .text("Entrance Dur"),
        )
        .changed()
    {
        *duration_ms = dur_f.round() as u64;
        changed = true;
    }
    ui.horizontal(|ui| {
        ui.label(RichText::new("Easing:").color(SILVER_MUTED).size(10.0));
        egui::ComboBox::from_id_salt(format!("{id_prefix}_logo_ease_combo"))
            .selected_text(easing.label())
            .show_ui(ui, |ui| {
                for ez in EasingCurve::ALL {
                    if ui.selectable_value(easing, ez, ez.label()).changed() {
                        changed = true;
                    }
                }
            });
        if ui.small_button("Reset").clicked() {
            *preset = LogoEntrancePreset::None;
            *start_scale = 1.0;
            *start_rotation_deg = 0.0;
            *duration_ms = 450;
            *easing = EasingCurve::EaseOut;
            changed = true;
        }
    });
    changed
}

/// Interactive YouTube & Instagram Custom Channel Outro Builder (docked in Right-Side Library).
pub fn render_outro_builder_panel(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    // Request smooth animation repaint while previewing the live animated outro card
    ui.ctx().request_repaint_after(std::time::Duration::from_millis(33));

    // Prefetch channel logo texture if one is configured
    let logo_tex = state
        .outro_draft
        .logo_path
        .clone()
        .and_then(|p| state.thumbnails.get_or_request(ui.ctx(), ffmpeg, &p));

    egui::ScrollArea::vertical()
        .id_salt("right_dock_outro_builder")
        .show(ui, |ui| {
            ui.label(
                RichText::new("Pro Outro Studio — YouTube & Instagram")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(12.0),
            );
            ui.label(
                RichText::new(
                    "12 entrance motions, 5 exit transitions, 10 text FX, 8 styles, custom icons & animated channel logo upload.",
                )
                .color(SILVER_MUTED)
                .size(10.0),
            );
            ui.add_space(6.0);

            // Live Animated Mini-Preview Canvas (loops every 3.6 seconds)
            let preview_w = ui.available_width();
            let preview_h = (preview_w * 9.0 / 16.0).clamp(118.0, 170.0);
            let (preview_rect, _) =
                ui.allocate_exact_size(Vec2::new(preview_w, preview_h), egui::Sense::hover());
            let p = ui.painter_at(preview_rect);
            p.rect(
                preview_rect,
                CornerRadius::same(8),
                Color32::from_rgb(0x0A, 0x0C, 0x10),
                Stroke::new(1.0_f32, BORDER_HAIRLINE),
                StrokeKind::Inside,
            );
            let t_sec = ui.input(|i| i.time);
            let demo_dur_ms = 3_600u64;
            let demo_ph = ((t_sec * 1000.0) as u64) % demo_dur_ms;
            let preview_overlay = TextOverlay {
                id: "preview_outro".to_string(),
                text: state.outro_draft.channel_name.clone(),
                track_index: 0,
                start_time_ms: 0,
                duration_ms: demo_dur_ms,
                font_size_px: 48.0,
                color_hex: state.outro_draft.text_color_hex.clone(),
                pos_x_norm: 0.5,
                pos_y_norm: 0.5,
                bold: state.outro_draft.bold,
                background_plate: true,
                motion: state.outro_draft.motion,
                text_effect: state.outro_draft.text_effect,
                outro: Some(state.outro_draft.clone()),
                ..TextOverlay::default()
            };
            render_animated_overlay_on_canvas(&p, preview_rect, &preview_overlay, demo_ph, logo_tex);

            ui.add_space(6.0);

            // 1. Channel Logo Upload, Framing & Entrance Scaling/Rotation
            inset_panel_frame().show(ui, |ui| {
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Channel Logo Upload")
                            .strong()
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if state.outro_draft.logo_path.is_some()
                            && ui
                                .small_button(RichText::new("Clear").color(ERROR_CRIMSON))
                                .clicked()
                        {
                            state.outro_draft.logo_path = None;
                        }
                        if ui
                            .add(
                                egui::Button::new(
                                    RichText::new("Upload Logo").strong().color(ON_LIME).size(10.0),
                                )
                                .fill(ELECTRIC_LIME),
                            )
                            .clicked()
                        {
                            if let Some(file) = rfd::FileDialog::new()
                                .add_filter("Images", &["png", "jpg", "jpeg", "webp", "bmp"])
                                .pick_file()
                            {
                                let path_str = file.to_string_lossy().to_string();
                                state.outro_draft.logo_path = Some(path_str.clone());
                                let _ = state.thumbnails.get_or_request(ui.ctx(), ffmpeg, &path_str);
                                state.status_banner = "Loaded channel logo into Outro Studio".to_string();
                            }
                        }
                    });
                });
                if let Some(ref lp) = state.outro_draft.logo_path {
                    let fname = std::path::Path::new(lp)
                        .file_name()
                        .and_then(|n| n.to_str())
                        .unwrap_or(lp);
                    ui.label(
                        RichText::new(format!("Active logo: {fname}"))
                            .color(TRACK_OVERLAY_CYAN)
                            .size(9.5),
                    );
                } else {
                    ui.label(
                        RichText::new("No logo uploaded (showing custom icon / initial badge)")
                            .color(SLATE_DIM)
                            .size(9.5),
                    );
                }
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    ui.label(RichText::new("Frame:").color(SILVER_MUTED).size(10.0));
                    for shape in LogoFrameShape::ALL {
                        if tab_chip(ui, shape.label(), state.outro_draft.logo_shape == shape) {
                            state.outro_draft.logo_shape = shape;
                        }
                    }
                });
                ui.add(
                    egui::Slider::new(&mut state.outro_draft.logo_scale, 0.10..=0.42)
                        .text("Logo Size"),
                );
                ui.horizontal(|ui| {
                    ui.checkbox(&mut state.outro_draft.logo_glow, "Logo Accent Glow");
                    if state.outro_draft.logo_path.is_some()
                        && ui
                            .small_button(RichText::new("Use as Timeline Logo").color(TRACK_OVERLAY_CYAN))
                            .clicked()
                    {
                        state.project.logo_overlay.logo_path = state.outro_draft.logo_path.clone();
                        state.project.logo_overlay.entrance_preset =
                            state.outro_draft.logo_entrance_preset;
                        state.project.logo_overlay.entrance_start_scale =
                            state.outro_draft.logo_entrance_start_scale;
                        state.project.logo_overlay.entrance_start_rotation_deg =
                            state.outro_draft.logo_entrance_start_rotation_deg;
                        state.project.logo_overlay.entrance_duration_ms =
                            state.outro_draft.logo_entrance_duration_ms;
                        state.project.logo_overlay.entrance_easing =
                            state.outro_draft.logo_entrance_easing;
                        state.project.logo_overlay.enabled = true;
                        state.unsaved_changes = true;
                        state.status_banner =
                            "Synced channel logo & entrance animation to timeline overlay".to_string();
                    }
                });

                render_logo_entrance_controls(
                    ui,
                    "outro_draft",
                    &mut state.outro_draft.logo_entrance_preset,
                    &mut state.outro_draft.logo_entrance_start_scale,
                    &mut state.outro_draft.logo_entrance_start_rotation_deg,
                    &mut state.outro_draft.logo_entrance_duration_ms,
                    &mut state.outro_draft.logo_entrance_easing,
                );
            });

            ui.add_space(5.0);

            // 2. Platform & Channel Copy
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Channel & Platform")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for plat in OutroPlatform::ALL {
                        if tab_chip(ui, plat.label(), state.outro_draft.platform == plat) {
                            state.outro_draft.platform = plat;
                            match plat {
                                OutroPlatform::YouTube => {
                                    state.outro_draft.accent_hex = "#FF2D55".to_string();
                                    if state.outro_draft.cta_text.contains("FOLLOW") {
                                        state.outro_draft.cta_text =
                                            "SUBSCRIBE & HIT THE BELL".to_string();
                                    }
                                }
                                OutroPlatform::Instagram => {
                                    state.outro_draft.accent_hex = "#E1306C".to_string();
                                    if state.outro_draft.cta_text.contains("SUBSCRIBE") {
                                        state.outro_draft.cta_text =
                                            "FOLLOW FOR MORE REELS".to_string();
                                    }
                                }
                                OutroPlatform::DualSocial => {
                                    state.outro_draft.accent_hex = "#C8FF00".to_string();
                                    state.outro_draft.cta_text =
                                        "SUBSCRIBE ON YT • FOLLOW ON IG".to_string();
                                }
                            }
                        }
                    }
                });
                ui.add_space(4.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Channel:").color(SILVER_MUTED).size(10.5));
                    ui.add(
                        egui::TextEdit::singleline(&mut state.outro_draft.channel_name)
                            .desired_width(ui.available_width())
                            .hint_text("Your Channel Name"),
                    );
                });
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Handle:").color(SILVER_MUTED).size(10.5));
                    ui.add(
                        egui::TextEdit::singleline(&mut state.outro_draft.handle)
                            .desired_width(ui.available_width())
                            .hint_text("@yourhandle"),
                    );
                });
                ui.horizontal(|ui| {
                    ui.label(RichText::new("CTA:").color(SILVER_MUTED).size(10.5));
                    ui.add(
                        egui::TextEdit::singleline(&mut state.outro_draft.cta_text)
                            .desired_width(ui.available_width())
                            .hint_text("SUBSCRIBE & FOLLOW"),
                    );
                });
                ui.add(
                    egui::Slider::new(&mut state.outro_draft_duration_secs, 2.0..=15.0)
                        .text("Duration (s)"),
                );
            });

            ui.add_space(5.0);

            // 3. Custom Icon Selector (12 Icons)
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Custom Icon Badge (12 Icons)")
                        .strong()
                        .color(TRACK_VFX_VIOLET)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for icon in OutroIconKind::ALL {
                        let lbl = if icon.glyph().is_empty() {
                            icon.label().to_string()
                        } else {
                            format!("{} {}", icon.glyph(), icon.label())
                        };
                        if tab_chip(ui, &lbl, state.outro_draft.icon_kind == icon) {
                            state.outro_draft.icon_kind = icon;
                        }
                    }
                });
            });

            ui.add_space(5.0);

            // 4. Entrance & Exit Transitions (12 In / 5 Out)
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Entrance Motion (12 Presets)")
                        .strong()
                        .color(TRACK_OVERLAY_CYAN)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for m in OutroMotion::ALL {
                        if tab_chip(ui, m.label(), state.outro_draft.motion == m) {
                            state.outro_draft.motion = m;
                        }
                    }
                });
                ui.add_space(5.0);
                ui.label(
                    RichText::new("Exit Transition (5 Presets)")
                        .strong()
                        .color(TRACK_OVERLAY_CYAN)
                        .size(10.5),
                );
                ui.horizontal_wrapped(|ui| {
                    for ex in OutroExitMotion::ALL {
                        if tab_chip(ui, ex.label(), state.outro_draft.exit_motion == ex) {
                            state.outro_draft.exit_motion = ex;
                        }
                    }
                });
            });

            ui.add_space(5.0);

            // 5. Text-Appearing Effects (10) & Font Styling
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Text Effect (10) & Typography")
                        .strong()
                        .color(TRACK_TITLE_AMBER)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for fx in TextAppearEffect::ALL {
                        if tab_chip(ui, fx.label(), state.outro_draft.text_effect == fx) {
                            state.outro_draft.text_effect = fx;
                        }
                    }
                });
                ui.add_space(4.0);
                ui.horizontal_wrapped(|ui| {
                    ui.label(RichText::new("Font:").color(SILVER_MUTED).size(10.0));
                    for font in OutroFontStyle::ALL {
                        if tab_chip(ui, font.label(), state.outro_draft.font_style == font) {
                            state.outro_draft.font_style = font;
                        }
                    }
                });
                ui.horizontal_wrapped(|ui| {
                    ui.checkbox(&mut state.outro_draft.bold, "Bold");
                    ui.checkbox(&mut state.outro_draft.italic, "Italic");
                    ui.checkbox(&mut state.outro_draft.uppercase, "UPPERCASE");
                });
            });

            ui.add_space(5.0);

            // 6. Background Style (8), Colors & Visual FX
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Card Background (8), Colors & FX")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for bg in OutroBgStyle::ALL {
                        if tab_chip(ui, bg.label(), state.outro_draft.bg_style == bg) {
                            state.outro_draft.bg_style = bg;
                        }
                    }
                });
                ui.add_space(4.0);
                render_hex_swatch_row(
                    ui,
                    "Accent:",
                    &mut state.outro_draft.accent_hex,
                    &["#FF2D55", "#E1306C", "#C8FF00", "#06B6D4", "#F59E0B", "#8B5CF6"],
                );
                render_hex_swatch_row(
                    ui,
                    "Text:",
                    &mut state.outro_draft.text_color_hex,
                    &["#FFFFFF", "#C8FF00", "#FFE566", "#38BDF8", "#F9A8D4", "#E5E7EB"],
                );
                render_hex_swatch_row(
                    ui,
                    "BG 2:",
                    &mut state.outro_draft.bg_secondary_hex,
                    &["#0D111A", "#1E1B4B", "#31102F", "#042F2E", "#1F1209", "#111827"],
                );
                ui.horizontal_wrapped(|ui| {
                    ui.checkbox(&mut state.outro_draft.glow_halo, "Glow Halo");
                    ui.checkbox(&mut state.outro_draft.accent_bar, "Accent Bar");
                    ui.checkbox(&mut state.outro_draft.sparkle_fx, "Sparkles");
                    ui.checkbox(&mut state.outro_draft.drop_shadow, "Shadow");
                });
            });

            ui.add_space(5.0);

            // Target Title Layer Selector + Add Buttons
            let t_tracks = state.project.active_seq().effective_title_tracks();
            if state.outro_target_track >= t_tracks {
                state.outro_target_track = t_tracks.saturating_sub(1);
            }
            ui.horizontal_wrapped(|ui| {
                ui.label(RichText::new("Target Layer:").color(SILVER_MUTED).size(10.5));
                for idx in 0..t_tracks {
                    if tab_chip(ui, &format!("T{}", idx + 1), state.outro_target_track == idx) {
                        state.outro_target_track = idx;
                    }
                }
                if ui
                    .small_button(RichText::new("+T Layer").color(TRACK_TITLE_AMBER))
                    .clicked()
                {
                    state.add_title_track_layer();
                }
            });

            ui.add_space(6.0);
            if ui
                .add_sized(
                    [ui.available_width(), 30.0],
                    egui::Button::new(
                        RichText::new("+ Add Custom Outro at End of Timeline")
                            .strong()
                            .color(ON_LIME)
                            .size(11.5),
                    )
                    .fill(ELECTRIC_LIME)
                    .corner_radius(CornerRadius::same(6)),
                )
                .clicked()
            {
                state.add_custom_outro(true);
            }
            ui.add_space(4.0);
            if ui
                .add_sized(
                    [ui.available_width(), 26.0],
                    egui::Button::new(
                        RichText::new("+ Insert Outro at Current Playhead")
                            .color(CHALK_WHITE)
                            .size(11.0),
                    )
                    .fill(ELEVATED_CTRL)
                    .corner_radius(CornerRadius::same(6)),
                )
                .clicked()
            {
                state.add_custom_outro(false);
            }
        });
}

/// Standalone Persistent Channel Logo Overlay Studio (Right-Side Library -> Logo tab & Top Bar Logo shortcut).
pub fn render_logo_studio_panel(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    // Repaint smoothly so entrance scale & rotation animate in the mini-preview loop
    ui.ctx().request_repaint_after(std::time::Duration::from_millis(33));

    let logo_tex = state
        .project
        .logo_overlay
        .logo_path
        .clone()
        .and_then(|p| state.thumbnails.get_or_request(ui.ctx(), ffmpeg, &p));

    egui::ScrollArea::vertical()
        .id_salt("right_dock_logo_studio")
        .show(ui, |ui| {
            ui.label(
                RichText::new("Channel Logo Overlay")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(12.0),
            );
            ui.label(
                RichText::new(
                    "Pin your channel logo with animated entrance scale & rotation across the timeline and FFmpeg exports.",
                )
                .color(SILVER_MUTED)
                .size(10.0),
            );
            ui.add_space(6.0);

            // Live Looping Mini Preview showing placement + entrance scaling & rotation
            let preview_w = ui.available_width();
            let preview_h = (preview_w * 9.0 / 16.0).clamp(108.0, 150.0);
            let (preview_rect, _) =
                ui.allocate_exact_size(Vec2::new(preview_w, preview_h), egui::Sense::hover());
            let p = ui.painter_at(preview_rect);
            p.rect(
                preview_rect,
                CornerRadius::same(8),
                Color32::from_rgb(0x11, 0x13, 0x18),
                Stroke::new(1.0_f32, BORDER_HAIRLINE),
                StrokeKind::Inside,
            );
            let t_sec = ui.input(|i| i.time);
            let loop_ms = (state.project.logo_overlay.entrance_duration_ms + 1_400).max(2_200);
            let demo_ph = ((t_sec * 1000.0) as u64) % loop_ms;
            let mut preview_cfg = state.project.logo_overlay.clone();
            preview_cfg.enabled = true;
            render_standalone_logo_on_canvas(&p, preview_rect, &preview_cfg, logo_tex, demo_ph);

            ui.add_space(6.0);

            inset_panel_frame().show(ui, |ui| {
                let mut changed = false;
                if ui
                    .checkbox(
                        &mut state.project.logo_overlay.enabled,
                        "Enable Persistent Timeline Logo Overlay",
                    )
                    .changed()
                {
                    changed = true;
                }
                ui.add_space(4.0);
                ui.horizontal(|ui| {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("Upload Channel Logo")
                                    .strong()
                                    .color(ON_LIME)
                                    .size(11.0),
                            )
                            .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        if let Some(file) = rfd::FileDialog::new()
                            .add_filter("Images", &["png", "jpg", "jpeg", "webp", "bmp"])
                            .pick_file()
                        {
                            let path_str = file.to_string_lossy().to_string();
                            state.project.logo_overlay.logo_path = Some(path_str.clone());
                            state.project.logo_overlay.enabled = true;
                            let _ = state.thumbnails.get_or_request(ui.ctx(), ffmpeg, &path_str);
                            changed = true;
                            state.status_banner = "Uploaded standalone channel logo overlay".to_string();
                        }
                    }
                    if state.project.logo_overlay.logo_path.is_some()
                        && ui
                            .small_button(RichText::new("Clear").color(ERROR_CRIMSON))
                            .clicked()
                    {
                        state.project.logo_overlay.logo_path = None;
                        changed = true;
                    }
                });
                if let Some(ref lp) = state.project.logo_overlay.logo_path {
                    let fname = std::path::Path::new(lp)
                        .file_name()
                        .and_then(|n| n.to_str())
                        .unwrap_or(lp);
                    ui.label(
                        RichText::new(format!("File: {fname}"))
                            .color(TRACK_OVERLAY_CYAN)
                            .size(9.5),
                    );
                }

                ui.add_space(4.0);
                ui.horizontal_wrapped(|ui| {
                    if state.project.logo_overlay.logo_path.is_some()
                        && ui.small_button("Copy Logo → Outro").clicked()
                    {
                        state.outro_draft.logo_path = state.project.logo_overlay.logo_path.clone();
                        state.outro_draft.logo_entrance_preset =
                            state.project.logo_overlay.entrance_preset;
                        state.outro_draft.logo_entrance_start_scale =
                            state.project.logo_overlay.entrance_start_scale;
                        state.outro_draft.logo_entrance_start_rotation_deg =
                            state.project.logo_overlay.entrance_start_rotation_deg;
                        state.outro_draft.logo_entrance_duration_ms =
                            state.project.logo_overlay.entrance_duration_ms;
                        state.outro_draft.logo_entrance_easing =
                            state.project.logo_overlay.entrance_easing;
                        state.status_banner =
                            "Copied timeline logo & entrance animation into Outro Studio".to_string();
                    }
                    if state.outro_draft.logo_path.is_some()
                        && ui.small_button("Use Outro Logo").clicked()
                    {
                        state.project.logo_overlay.logo_path = state.outro_draft.logo_path.clone();
                        state.project.logo_overlay.entrance_preset =
                            state.outro_draft.logo_entrance_preset;
                        state.project.logo_overlay.entrance_start_scale =
                            state.outro_draft.logo_entrance_start_scale;
                        state.project.logo_overlay.entrance_start_rotation_deg =
                            state.outro_draft.logo_entrance_start_rotation_deg;
                        state.project.logo_overlay.entrance_duration_ms =
                            state.outro_draft.logo_entrance_duration_ms;
                        state.project.logo_overlay.entrance_easing =
                            state.outro_draft.logo_entrance_easing;
                        state.project.logo_overlay.enabled = true;
                        changed = true;
                    }
                });

                if changed {
                    state.unsaved_changes = true;
                }
            });

            ui.add_space(5.0);

            // Entrance Scaling & Rotation Panel
            inset_panel_frame().show(ui, |ui| {
                let logo_cfg = &mut state.project.logo_overlay;
                if render_logo_entrance_controls(
                    ui,
                    "standalone",
                    &mut logo_cfg.entrance_preset,
                    &mut logo_cfg.entrance_start_scale,
                    &mut logo_cfg.entrance_start_rotation_deg,
                    &mut logo_cfg.entrance_duration_ms,
                    &mut logo_cfg.entrance_easing,
                ) {
                    state.unsaved_changes = true;
                }
            });

            ui.add_space(5.0);

            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Position, Frame & Style")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    for pos in WatermarkPosition::ALL {
                        if tab_chip(ui, pos.label(), state.project.logo_overlay.position == pos) {
                            state.project.logo_overlay.position = pos;
                            state.unsaved_changes = true;
                        }
                    }
                });
                ui.add_space(4.0);
                ui.horizontal_wrapped(|ui| {
                    ui.label(RichText::new("Frame:").color(SILVER_MUTED).size(10.0));
                    for shape in LogoFrameShape::ALL {
                        if tab_chip(ui, shape.label(), state.project.logo_overlay.shape == shape) {
                            state.project.logo_overlay.shape = shape;
                            state.unsaved_changes = true;
                        }
                    }
                });
                ui.add_space(4.0);
                let mut pct = state.project.logo_overlay.scale * 100.0;
                if ui
                    .add(egui::Slider::new(&mut pct, 5.0..=50.0).text("Size %"))
                    .changed()
                {
                    state.project.logo_overlay.scale = (pct / 100.0).clamp(0.05, 0.50);
                    state.unsaved_changes = true;
                }
                let mut op_pct = state.project.logo_overlay.opacity * 100.0;
                if ui
                    .add(egui::Slider::new(&mut op_pct, 10.0..=100.0).text("Opacity %"))
                    .changed()
                {
                    state.project.logo_overlay.opacity = (op_pct / 100.0).clamp(0.10, 1.0);
                    state.unsaved_changes = true;
                }
                ui.horizontal_wrapped(|ui| {
                    if ui
                        .checkbox(&mut state.project.logo_overlay.show_border, "Border")
                        .changed()
                    {
                        state.unsaved_changes = true;
                    }
                    if ui
                        .checkbox(&mut state.project.logo_overlay.glow, "Glow")
                        .changed()
                    {
                        state.unsaved_changes = true;
                    }
                });
                render_hex_swatch_row(
                    ui,
                    "Border:",
                    &mut state.project.logo_overlay.border_hex,
                    &["#FFFFFF", "#C8FF00", "#FF2D55", "#06B6D4", "#F59E0B"],
                );
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Label:").color(SILVER_MUTED).size(10.5));
                    if ui
                        .add(
                            egui::TextEdit::singleline(&mut state.project.logo_overlay.label_text)
                                .desired_width(ui.available_width())
                                .hint_text("Optional channel tag under logo"),
                        )
                        .changed()
                    {
                        state.unsaved_changes = true;
                    }
                });
            });
        });
}

/// Draws a UV-mapped GPU texture rotated around `center` by `angle_rad` using `egui::Mesh`.
fn draw_rotated_textured_quad(
    painter: &egui::Painter,
    tid: TextureId,
    center: Pos2,
    size: Vec2,
    angle_rad: f32,
    tint: Color32,
) {
    let hw = size.x * 0.5;
    let hh = size.y * 0.5;
    let (s, c) = angle_rad.sin_cos();
    let rot = |x: f32, y: f32| Pos2::new(center.x + x * c - y * s, center.y + x * s + y * c);
    let mut mesh = egui::Mesh::with_texture(tid);
    mesh.vertices.push(egui::epaint::Vertex {
        pos: rot(-hw, -hh),
        uv: Pos2::new(0.0, 0.0),
        color: tint,
    });
    mesh.vertices.push(egui::epaint::Vertex {
        pos: rot(hw, -hh),
        uv: Pos2::new(1.0, 0.0),
        color: tint,
    });
    mesh.vertices.push(egui::epaint::Vertex {
        pos: rot(hw, hh),
        uv: Pos2::new(1.0, 1.0),
        color: tint,
    });
    mesh.vertices.push(egui::epaint::Vertex {
        pos: rot(-hw, hh),
        uv: Pos2::new(0.0, 1.0),
        color: tint,
    });
    mesh.indices.extend_from_slice(&[0, 1, 2, 0, 2, 3]);
    painter.add(egui::Shape::mesh(mesh));
}

/// Draws a rotated rectangular outline around `center` (used when logo angle != 0).
fn draw_rotated_rect_outline(
    painter: &egui::Painter,
    center: Pos2,
    size: Vec2,
    angle_rad: f32,
    stroke: Stroke,
) {
    let hw = size.x * 0.5;
    let hh = size.y * 0.5;
    let (s, c) = angle_rad.sin_cos();
    let rot = |x: f32, y: f32| Pos2::new(center.x + x * c - y * s, center.y + x * s + y * c);
    let pts = vec![rot(-hw, -hh), rot(hw, -hh), rot(hw, hh), rot(-hw, hh)];
    painter.add(egui::Shape::closed_line(pts, stroke));
}

/// Renders the persistent Standalone Channel Logo Overlay onto the preview canvas with live entrance scale & rotation.
pub fn render_standalone_logo_on_canvas(
    painter: &egui::Painter,
    canvas_rect: Rect,
    cfg: &StandaloneLogoConfig,
    tex: Option<TextureId>,
    playhead_ms: u64,
) {
    if !cfg.enabled {
        return;
    }
    let ent = evaluate_logo_entrance(
        cfg.entrance_preset,
        cfg.entrance_start_scale,
        cfg.entrance_start_rotation_deg,
        cfg.entrance_duration_ms,
        cfg.entrance_easing,
        playhead_ms,
    );
    let alpha = (cfg.opacity.clamp(0.10, 1.0) * ent.alpha_mul).clamp(0.0, 1.0);
    if alpha <= 0.02 {
        return;
    }
    let base_side = (canvas_rect.height() * cfg.scale.clamp(0.05, 0.50))
        .clamp(20.0, canvas_rect.height() * 0.52);
    let pad = (canvas_rect.height() * 0.04).clamp(8.0, 22.0);
    let (base_w, base_h) = match cfg.shape {
        LogoFrameShape::Pill => (base_side * 1.45, base_side * 0.82),
        _ => (base_side, base_side),
    };
    let center = match cfg.position {
        WatermarkPosition::TopLeft => Pos2::new(
            canvas_rect.left() + pad + base_w * 0.5,
            canvas_rect.top() + pad + base_h * 0.5,
        ),
        WatermarkPosition::TopRight => Pos2::new(
            canvas_rect.right() - pad - base_w * 0.5,
            canvas_rect.top() + pad + base_h * 0.5,
        ),
        WatermarkPosition::BottomLeft => Pos2::new(
            canvas_rect.left() + pad + base_w * 0.5,
            canvas_rect.bottom() - pad - base_h * 0.5,
        ),
        WatermarkPosition::BottomRight => Pos2::new(
            canvas_rect.right() - pad - base_w * 0.5,
            canvas_rect.bottom() - pad - base_h * 0.5,
        ),
        WatermarkPosition::Center => canvas_rect.center(),
    };
    let w = (base_w * ent.scale_mul).clamp(8.0, canvas_rect.width() * 0.90);
    let h = (base_h * ent.scale_mul).clamp(8.0, canvas_rect.height() * 0.90);
    let side = w.min(h);
    let rect = Rect::from_center_size(center, Vec2::new(w, h));
    let border_col = parse_hex_color(&cfg.border_hex, CHALK_WHITE);
    let angle_rad = ent.rotation_deg.to_radians();

    if cfg.glow {
        let glow_rad = (side * 0.12).clamp(3.0, 9.0);
        if cfg.shape == LogoFrameShape::Circle {
            painter.circle_filled(
                center,
                side * 0.5 + glow_rad,
                with_alpha(border_col, 0.24 * alpha),
            );
        } else {
            painter.rect_filled(
                rect.expand(glow_rad),
                CornerRadius::same(12),
                with_alpha(border_col, 0.24 * alpha),
            );
        }
    }

    let rounding = match cfg.shape {
        LogoFrameShape::Circle => CornerRadius::same((side * 0.5).min(255.0) as u8),
        LogoFrameShape::RoundedSquare => CornerRadius::same((side * 0.22).clamp(4.0, 22.0) as u8),
        LogoFrameShape::Pill => CornerRadius::same((h * 0.5).min(255.0) as u8),
        LogoFrameShape::Raw => CornerRadius::ZERO,
    };

    if let Some(tid) = tex {
        let tint = Color32::from_rgba_unmultiplied(255, 255, 255, (alpha * 255.0).round() as u8);
        if angle_rad.abs() > 0.005 {
            draw_rotated_textured_quad(painter, tid, center, Vec2::new(w, h), angle_rad, tint);
        } else {
            let uv = Rect::from_min_max(Pos2::new(0.0, 0.0), Pos2::new(1.0, 1.0));
            painter.image(tid, rect, uv, tint);
        }
    } else {
        painter.rect_filled(
            rect,
            rounding,
            Color32::from_rgba_unmultiplied(20, 24, 34, (215.0 * alpha).round() as u8),
        );
        let badge = cfg
            .label_text
            .trim()
            .chars()
            .take(2)
            .collect::<String>()
            .to_uppercase();
        let fallback = if badge.is_empty() { "LC".to_string() } else { badge };
        painter.text(
            center,
            Align2::CENTER_CENTER,
            fallback,
            FontId::proportional((h * 0.42).clamp(9.0, 28.0)),
            with_alpha(border_col, alpha),
        );
    }

    if cfg.show_border && cfg.shape != LogoFrameShape::Raw {
        let stroke = Stroke::new(1.6_f32, with_alpha(border_col, 0.92 * alpha));
        if cfg.shape == LogoFrameShape::Circle {
            painter.circle_stroke(center, side * 0.5, stroke);
        } else if angle_rad.abs() > 0.005 {
            draw_rotated_rect_outline(painter, center, Vec2::new(w, h), angle_rad, stroke);
        } else {
            painter.rect_stroke(rect, rounding, stroke, StrokeKind::Inside);
        }
    }

    if !cfg.label_text.trim().is_empty() {
        let lbl_sz = (canvas_rect.height() * 0.028).clamp(8.5, 14.0);
        painter.text(
            Pos2::new(center.x, rect.bottom() + lbl_sz * 0.7),
            Align2::CENTER_CENTER,
            cfg.label_text.trim(),
            FontId::proportional(lbl_sz),
            with_alpha(CHALK_WHITE, alpha),
        );
    }
}

/// Renders either a custom animated YouTube/Instagram Channel Outro card OR a standard animated Title
/// directly onto the GPU Preview Canvas with live Motion & Text-Appearing Effects.
pub fn render_animated_overlay_on_canvas(
    painter: &egui::Painter,
    canvas_rect: Rect,
    ov: &TextOverlay,
    playhead_ms: u64,
    logo_tex: Option<TextureId>,
) {
    if playhead_ms < ov.start_time_ms || playhead_ms > ov.start_time_ms + ov.duration_ms {
        return;
    }
    let local_ms = playhead_ms.saturating_sub(ov.start_time_ms);
    let dur_ms = ov.duration_ms.max(1);
    let intro_dur = ov.entrance_ms.clamp(150, dur_ms.max(150)) as f32;
    let outro_fade_dur = ov.exit_ms.clamp(150, (dur_ms / 2).max(150));
    let outro_fade_start = dur_ms.saturating_sub(outro_fade_dur);
    let raw_in = (local_ms as f32 / intro_dur).clamp(0.0, 1.0);
    let raw_out = if local_ms >= outro_fade_start && dur_ms > 500 {
        ((local_ms - outro_fade_start) as f32 / outro_fade_dur as f32).clamp(0.0, 1.0)
    } else {
        0.0
    };

    if let Some(ref cfg) = ov.outro {
        render_custom_outro_card(
            painter,
            canvas_rect,
            cfg,
            local_ms,
            raw_in,
            raw_out,
            logo_tex,
        );
        return;
    }

    // Standard Pro Animated Title Overlay
    let (dx_in, dy_in, scale_in, motion_alpha) =
        compute_motion_offset(ov.motion, raw_in, canvas_rect, local_ms);
    let (dx_out, dy_out, scale_out, exit_alpha) =
        compute_exit_offset(ov.exit_motion, raw_out, canvas_rect);

    let formatted_src = format_outro_copy(&ov.text, ov.uppercase, ov.font_style);
    let (visible_text, text_alpha, glitch_dx, text_scale) =
        apply_text_appear_effect(&formatted_src, ov.text_effect, raw_in, local_ms);

    let alpha = (ov.opacity.clamp(0.05, 1.0) * motion_alpha * text_alpha * exit_alpha).clamp(0.0, 1.0);
    if alpha <= 0.02 || visible_text.is_empty() {
        return;
    }

    let base_pos = Pos2::new(
        canvas_rect.left() + canvas_rect.width() * ov.pos_x_norm.clamp(0.05, 0.95) + dx_in + dx_out + glitch_dx,
        canvas_rect.top() + canvas_rect.height() * ov.pos_y_norm.clamp(0.05, 0.95) + dy_in + dy_out,
    );
    let base_col = parse_hex_color(&ov.color_hex, CHALK_WHITE);
    let col = with_alpha(base_col, alpha);
    let user_scale = ov.scale.clamp(0.25, 3.0);
    let scaled_sz = (ov.font_size_px
        * (canvas_rect.height() / 720.0)
        * user_scale
        * scale_in
        * scale_out
        * text_scale)
        .clamp(8.0, 96.0);
    let font_id = outro_font_id(ov.font_style, scaled_sz);
    let max_wrap_w = (canvas_rect.width() * 0.86).max(80.0);
    let galley = painter.layout(visible_text.clone(), font_id.clone(), col, max_wrap_w);

    let sub_text = if ov.subtitle.trim().is_empty() {
        None
    } else {
        Some(format_outro_copy(ov.subtitle.trim(), ov.uppercase, ov.font_style))
    };
    let sub_sz = (scaled_sz * 0.46).clamp(8.0, 34.0);
    let sub_galley = sub_text.as_ref().map(|st| {
        painter.layout(
            st.clone(),
            outro_font_id(ov.font_style, sub_sz),
            with_alpha(base_col, alpha * 0.86),
            max_wrap_w,
        )
    });

    let block_w = galley
        .size()
        .x
        .max(sub_galley.as_ref().map(|g| g.size().x).unwrap_or(0.0));
    let sub_gap = if sub_galley.is_some() { 4.0 } else { 0.0 };
    let block_h = galley.size().y + sub_gap + sub_galley.as_ref().map(|g| g.size().y).unwrap_or(0.0);
    let pad_x = (scaled_sz * 0.42).clamp(10.0, 26.0);
    let pad_y = (scaled_sz * 0.24).clamp(6.0, 18.0);
    let block_rect = Rect::from_center_size(base_pos, Vec2::new(block_w + pad_x * 2.0, block_h + pad_y * 2.0));

    if ov.background_plate {
        let pcol = parse_hex_color(&ov.plate_color_hex, Color32::from_rgb(10, 12, 16));
        let pa = (ov.plate_opacity.clamp(0.0, 1.0) * alpha * 255.0).round() as u8;
        painter.rect_filled(
            block_rect,
            CornerRadius::same(ov.plate_radius.clamp(0.0, 28.0).round() as u8),
            Color32::from_rgba_unmultiplied(pcol.r(), pcol.g(), pcol.b(), pa),
        );
    }

    let aligned_x = |line_w: f32| -> f32 {
        match ov.alignment {
            0 => block_rect.left() + pad_x,
            2 => block_rect.right() - pad_x - line_w,
            _ => base_pos.x - line_w * 0.5,
        }
    };

    let main_origin = Pos2::new(aligned_x(galley.size().x), block_rect.top() + pad_y);

    if ov.text_effect == TextAppearEffect::GlitchReveal && raw_in < 0.85 {
        let g_red = painter.layout(
            visible_text.clone(),
            font_id.clone(),
            Color32::from_rgba_unmultiplied(255, 45, 85, (140.0 * alpha).round() as u8),
            max_wrap_w,
        );
        painter.galley(
            Pos2::new(main_origin.x + 2.5, main_origin.y),
            g_red,
            Color32::RED,
        );
    }
    if ov.shadow_enabled {
        let sh = painter.layout(
            visible_text.clone(),
            font_id.clone(),
            Color32::from_rgba_unmultiplied(0, 0, 0, (195.0 * alpha).round() as u8),
            max_wrap_w,
        );
        let soff = (scaled_sz * 0.06).clamp(1.2, 4.0);
        painter.galley(
            Pos2::new(main_origin.x + soff, main_origin.y + soff),
            sh,
            Color32::BLACK,
        );
    }
    if ov.outline_enabled {
        let ocol = with_alpha(parse_hex_color(&ov.outline_color_hex, Color32::BLACK), alpha);
        let ow = ov.outline_width.clamp(0.8, 5.0);
        for (ox, oy) in [(-ow, 0.0), (ow, 0.0), (0.0, -ow), (0.0, ow)] {
            let og = painter.layout(visible_text.clone(), font_id.clone(), ocol, max_wrap_w);
            painter.galley(Pos2::new(main_origin.x + ox, main_origin.y + oy), og, ocol);
        }
    }
    painter.galley(main_origin, galley.clone(), col);
    if ov.bold && ov.font_style != OutroFontStyle::BoldDisplay {
        painter.galley(Pos2::new(main_origin.x + 0.65, main_origin.y), galley, col);
    }

    if let Some(sg) = sub_galley {
        let sub_origin = Pos2::new(
            aligned_x(sg.size().x),
            main_origin.y + (block_h - sg.size().y),
        );
        painter.galley(sub_origin, sg, with_alpha(base_col, alpha * 0.86));
    }
}

fn outro_font_id(style: OutroFontStyle, size: f32) -> FontId {
    match style {
        OutroFontStyle::TechMono => FontId::monospace(size * 0.94),
        OutroFontStyle::BoldDisplay => FontId::proportional(size * 1.08),
        OutroFontStyle::CinemaSerif => FontId::proportional(size * 1.02),
        OutroFontStyle::Editorial => FontId::proportional(size * 0.98),
        OutroFontStyle::ModernSans => FontId::proportional(size),
    }
}

fn format_outro_copy(src: &str, uppercase: bool, style: OutroFontStyle) -> String {
    if uppercase || style == OutroFontStyle::BoldDisplay {
        src.to_uppercase()
    } else {
        src.to_string()
    }
}

fn compute_exit_offset(
    exit: OutroExitMotion,
    raw_out: f32,
    canvas: Rect,
) -> (f32, f32, f32, f32) {
    if raw_out <= 0.001 {
        return (0.0, 0.0, 1.0, 1.0);
    }
    let e = EasingCurve::EaseIn.evaluate(raw_out);
    match exit {
        OutroExitMotion::FadeOut => (0.0, 0.0, 1.0, 1.0 - e),
        OutroExitMotion::SlideDown => (0.0, e * canvas.height() * 0.28, 1.0, 1.0 - e),
        OutroExitMotion::ZoomOut => (0.0, 0.0, (1.0 - 0.35 * e).max(0.45), 1.0 - e),
        OutroExitMotion::WhipLeft => (-e * canvas.width() * 0.36, 0.0, 1.0, 1.0 - e),
        OutroExitMotion::Instant => (0.0, 0.0, 1.0, if raw_out < 0.95 { 1.0 } else { 0.0 }),
    }
}

fn render_custom_outro_card(
    painter: &egui::Painter,
    canvas_rect: Rect,
    cfg: &CustomOutroConfig,
    local_ms: u64,
    raw_in: f32,
    raw_out: f32,
    logo_tex: Option<TextureId>,
) {
    let (dx_in, dy_in, scale_in, alpha_in) =
        compute_motion_offset(cfg.motion, raw_in, canvas_rect, local_ms);
    let (dx_out, dy_out, scale_out, alpha_out) =
        compute_exit_offset(cfg.exit_motion, raw_out, canvas_rect);

    let dx = dx_in + dx_out;
    let dy = dy_in + dy_out;
    let scale_mul = (scale_in * scale_out).clamp(0.35, 1.35);
    let accent = parse_hex_color(&cfg.accent_hex, ELECTRIC_LIME);
    let bg2 = parse_hex_color(&cfg.bg_secondary_hex, Color32::from_rgb(13, 17, 26));
    let txt_col = parse_hex_color(&cfg.text_color_hex, Color32::WHITE);
    let master_alpha = (alpha_in * alpha_out).clamp(0.0, 1.0);
    if master_alpha <= 0.02 {
        return;
    }

    let card_w = (canvas_rect.width() * 0.76 * scale_mul).clamp(155.0, canvas_rect.width() * 0.94);
    let card_h = (canvas_rect.height() * 0.64 * scale_mul).clamp(96.0, canvas_rect.height() * 0.88);
    let center = Pos2::new(canvas_rect.center().x + dx, canvas_rect.center().y + dy);
    let card_rect = Rect::from_center_size(center, Vec2::new(card_w, card_h));

    // Optional outer glow halo
    if cfg.glow_halo {
        let pulse = 0.8 + 0.2 * ((local_ms as f32 * 0.005).sin());
        let glow_rect = card_rect.expand(7.0 * pulse);
        painter.rect_filled(
            glow_rect,
            CornerRadius::same(16),
            with_alpha(accent, 0.20 * master_alpha * pulse),
        );
    }

    // Background Card Style (8 Pro Styles)
    match cfg.bg_style {
        OutroBgStyle::DarkGlass => {
            painter.rect(
                card_rect,
                CornerRadius::same(14),
                Color32::from_rgba_unmultiplied(12, 14, 19, (224.0 * master_alpha).round() as u8),
                Stroke::new(1.5_f32, with_alpha(accent, 0.85 * master_alpha)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::NeonGradient => {
            let top_r = Rect::from_min_max(
                card_rect.min,
                Pos2::new(card_rect.right(), card_rect.center().y),
            );
            let bot_r = Rect::from_min_max(
                Pos2::new(card_rect.left(), card_rect.center().y),
                card_rect.max,
            );
            painter.rect_filled(
                top_r,
                CornerRadius { nw: 14, ne: 14, sw: 0, se: 0 },
                with_alpha(accent, 0.34 * master_alpha),
            );
            painter.rect_filled(
                bot_r,
                CornerRadius { nw: 0, ne: 0, sw: 14, se: 14 },
                with_alpha(bg2, 0.92 * master_alpha),
            );
            painter.rect_stroke(
                card_rect,
                CornerRadius::same(14),
                Stroke::new(1.8_f32, with_alpha(accent, 0.95 * master_alpha)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::VignetteBanner => {
            painter.rect_filled(
                canvas_rect,
                CornerRadius::ZERO,
                Color32::from_rgba_unmultiplied(6, 7, 10, (145.0 * master_alpha).round() as u8),
            );
            painter.rect(
                card_rect,
                CornerRadius::same(8),
                with_alpha(bg2, 0.86 * master_alpha),
                Stroke::new(1.2_f32, Color32::from_rgba_unmultiplied(255, 255, 255, 45)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::CyberGrid => {
            painter.rect(
                card_rect,
                CornerRadius::same(10),
                with_alpha(bg2, 0.92 * master_alpha),
                Stroke::new(1.6_f32, with_alpha(accent, 0.92 * master_alpha)),
                StrokeKind::Inside,
            );
            let grid_col = with_alpha(accent, 0.16 * master_alpha);
            for i in 1..6 {
                let x = card_rect.left() + card_w * (i as f32 / 6.0);
                painter.line_segment(
                    [Pos2::new(x, card_rect.top()), Pos2::new(x, card_rect.bottom())],
                    Stroke::new(0.8_f32, grid_col),
                );
            }
            for j in 1..4 {
                let y = card_rect.top() + card_h * (j as f32 / 4.0);
                painter.line_segment(
                    [Pos2::new(card_rect.left(), y), Pos2::new(card_rect.right(), y)],
                    Stroke::new(0.8_f32, grid_col),
                );
            }
        }
        OutroBgStyle::SunsetGradient => {
            let warm = Color32::from_rgb(249, 115, 22);
            let bands = 4;
            let bh = card_h / bands as f32;
            for b in 0..bands {
                let f = b as f32 / (bands as f32 - 1.0);
                let col = lerp_c(accent, lerp_c(warm, bg2, 0.55), f);
                let r = Rect::from_min_size(
                    Pos2::new(card_rect.left(), card_rect.top() + b as f32 * bh),
                    Vec2::new(card_w, bh + 1.0),
                );
                painter.rect_filled(r, CornerRadius::same(2), with_alpha(col, 0.82 * master_alpha));
            }
            painter.rect_stroke(
                card_rect,
                CornerRadius::same(14),
                Stroke::new(1.6_f32, with_alpha(Color32::WHITE, 0.45 * master_alpha)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::FilmLetterbox => {
            let bar_h = canvas_rect.height() * 0.11;
            painter.rect_filled(
                Rect::from_min_size(canvas_rect.min, Vec2::new(canvas_rect.width(), bar_h)),
                CornerRadius::ZERO,
                Color32::from_rgba_unmultiplied(0, 0, 0, (235.0 * master_alpha).round() as u8),
            );
            painter.rect_filled(
                Rect::from_min_size(
                    Pos2::new(canvas_rect.left(), canvas_rect.bottom() - bar_h),
                    Vec2::new(canvas_rect.width(), bar_h),
                ),
                CornerRadius::ZERO,
                Color32::from_rgba_unmultiplied(0, 0, 0, (235.0 * master_alpha).round() as u8),
            );
            painter.rect(
                card_rect,
                CornerRadius::same(4),
                Color32::from_rgba_unmultiplied(10, 11, 14, (190.0 * master_alpha).round() as u8),
                Stroke::new(1.0_f32, with_alpha(accent, 0.7 * master_alpha)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::SpotlightGlow => {
            painter.rect_filled(
                card_rect,
                CornerRadius::same(14),
                with_alpha(bg2, 0.90 * master_alpha),
            );
            painter.circle_filled(
                center,
                card_h * 0.46,
                with_alpha(accent, 0.22 * master_alpha),
            );
            painter.circle_filled(
                center,
                card_h * 0.28,
                with_alpha(accent, 0.16 * master_alpha),
            );
            painter.rect_stroke(
                card_rect,
                CornerRadius::same(14),
                Stroke::new(1.4_f32, with_alpha(accent, 0.85 * master_alpha)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::MinimalTransparent => {}
    }

    // Channel Logo Avatar (top-center) with Entrance Scaling & Rotation
    let has_logo_slot = logo_tex.is_some() || cfg.logo_path.is_some();
    if has_logo_slot {
        let logo_ent = evaluate_logo_entrance(
            cfg.logo_entrance_preset,
            cfg.logo_entrance_start_scale,
            cfg.logo_entrance_start_rotation_deg,
            cfg.logo_entrance_duration_ms,
            cfg.logo_entrance_easing,
            local_ms,
        );
        let logo_alpha = (master_alpha * logo_ent.alpha_mul).clamp(0.0, 1.0);
        let base_logo_sz = (card_h * cfg.logo_scale.clamp(0.10, 0.42)).clamp(18.0, card_h * 0.36);
        let logo_sz = (base_logo_sz * logo_ent.scale_mul).clamp(6.0, card_h * 0.72);
        let lcenter = Pos2::new(card_rect.center().x, card_rect.top() + card_h * 0.19);
        let lrect = Rect::from_center_size(lcenter, Vec2::splat(logo_sz));
        let langle_rad = logo_ent.rotation_deg.to_radians();

        if logo_alpha > 0.02 {
            if cfg.logo_glow {
                painter.circle_filled(
                    lcenter,
                    logo_sz * 0.5 + 4.0,
                    with_alpha(accent, 0.28 * logo_alpha),
                );
            }
            if let Some(tid) = logo_tex {
                let tint = Color32::from_rgba_unmultiplied(
                    255,
                    255,
                    255,
                    (logo_alpha * 255.0).round() as u8,
                );
                if langle_rad.abs() > 0.005 {
                    draw_rotated_textured_quad(
                        painter,
                        tid,
                        lcenter,
                        Vec2::splat(logo_sz),
                        langle_rad,
                        tint,
                    );
                } else {
                    let uv = Rect::from_min_max(Pos2::new(0.0, 0.0), Pos2::new(1.0, 1.0));
                    painter.image(tid, lrect, uv, tint);
                }
            } else {
                painter.circle_filled(
                    lcenter,
                    logo_sz * 0.5,
                    with_alpha(accent, 0.85 * logo_alpha),
                );
                let init = cfg
                    .channel_name
                    .chars()
                    .next()
                    .unwrap_or('L')
                    .to_uppercase()
                    .to_string();
                painter.text(
                    lcenter,
                    Align2::CENTER_CENTER,
                    init,
                    FontId::proportional((logo_sz * 0.48).clamp(8.0, 24.0)),
                    with_alpha(Color32::WHITE, logo_alpha),
                );
            }
            if cfg.logo_shape != LogoFrameShape::Raw {
                let stroke = Stroke::new(1.5_f32, with_alpha(accent, 0.95 * logo_alpha));
                if cfg.logo_shape == LogoFrameShape::Circle {
                    painter.circle_stroke(lcenter, logo_sz * 0.5, stroke);
                } else if langle_rad.abs() > 0.005 {
                    draw_rotated_rect_outline(
                        painter,
                        lcenter,
                        Vec2::splat(logo_sz),
                        langle_rad,
                        stroke,
                    );
                } else {
                    let r = match cfg.logo_shape {
                        LogoFrameShape::Circle => (logo_sz * 0.5).min(255.0) as u8,
                        LogoFrameShape::RoundedSquare => (logo_sz * 0.22).clamp(3.0, 18.0) as u8,
                        LogoFrameShape::Pill => (logo_sz * 0.45).min(255.0) as u8,
                        LogoFrameShape::Raw => 0,
                    };
                    painter.rect_stroke(lrect, CornerRadius::same(r), stroke, StrokeKind::Inside);
                }
            }
        }
    }

    // Platform + Custom Icon Badge Pill
    let badge_y = card_rect.top() + card_h * if has_logo_slot { 0.36 } else { 0.20 };
    let icon_glyph = cfg.icon_kind.glyph();
    let plat_label = match cfg.platform {
        OutroPlatform::YouTube => "YOUTUBE",
        OutroPlatform::Instagram => "INSTAGRAM",
        OutroPlatform::DualSocial => "YOUTUBE • INSTAGRAM",
    };
    let badge_text = if icon_glyph.is_empty() {
        plat_label.to_string()
    } else {
        format!("{icon_glyph}  {plat_label}")
    };
    let badge_sz = (card_h * 0.095).clamp(8.0, 12.5);
    let badge_galley = painter.layout_no_wrap(
        badge_text,
        FontId::proportional(badge_sz),
        with_alpha(Color32::WHITE, master_alpha),
    );
    let badge_rect = Rect::from_center_size(
        Pos2::new(card_rect.center().x, badge_y),
        badge_galley.size() + Vec2::new(16.0, 5.0),
    );
    painter.rect_filled(
        badge_rect,
        CornerRadius::same(10),
        with_alpha(accent, 0.92 * master_alpha),
    );
    painter.galley(
        Pos2::new(
            badge_rect.center().x - badge_galley.size().x * 0.5,
            badge_rect.center().y - badge_galley.size().y * 0.5,
        ),
        badge_galley,
        Color32::WHITE,
    );

    // Animated Channel Name with Text-Appearing Effect & Custom Font Style
    let styled_channel = format_outro_copy(&cfg.channel_name, cfg.uppercase, cfg.font_style);
    let (ch_vis, ch_alpha, ch_glitch_dx, ch_scale) =
        apply_text_appear_effect(&styled_channel, cfg.text_effect, raw_in, local_ms);
    let title_alpha = (master_alpha * ch_alpha).clamp(0.0, 1.0);
    let title_sz = (card_h * 0.20 * ch_scale).clamp(11.0, 36.0);
    let title_pos = Pos2::new(
        card_rect.center().x + ch_glitch_dx,
        card_rect.top() + card_h * if has_logo_slot { 0.55 } else { 0.47 },
    );

    if !ch_vis.is_empty() && title_alpha > 0.02 {
        let font_id = outro_font_id(cfg.font_style, title_sz);
        if cfg.drop_shadow {
            painter.text(
                Pos2::new(title_pos.x + 2.0, title_pos.y + 2.0),
                Align2::CENTER_CENTER,
                &ch_vis,
                font_id.clone(),
                Color32::from_rgba_unmultiplied(0, 0, 0, (175.0 * title_alpha).round() as u8),
            );
        }
        if cfg.text_effect == TextAppearEffect::GlitchReveal && raw_in < 0.85 {
            painter.text(
                Pos2::new(title_pos.x - 2.5, title_pos.y),
                Align2::CENTER_CENTER,
                &ch_vis,
                font_id.clone(),
                with_alpha(TRACK_OVERLAY_CYAN, 0.7 * title_alpha),
            );
            painter.text(
                Pos2::new(title_pos.x + 2.5, title_pos.y),
                Align2::CENTER_CENTER,
                &ch_vis,
                font_id.clone(),
                with_alpha(accent, 0.7 * title_alpha),
            );
        }
        let title_col = if cfg.text_effect == TextAppearEffect::NeonPulse {
            let glow = 0.7 + 0.3 * ((local_ms as f32 * 0.012).sin().abs());
            lerp_c(txt_col, accent, 1.0 - glow)
        } else {
            txt_col
        };
        painter.text(
            title_pos,
            Align2::CENTER_CENTER,
            &ch_vis,
            font_id,
            with_alpha(title_col, title_alpha),
        );
    }

    // Animated Accent Bar Wipe
    if cfg.accent_bar {
        let bar_progress = EasingCurve::EaseOut.evaluate(raw_in);
        let half_w = (card_w * 0.32 * bar_progress).max(4.0);
        let bar_y = card_rect.top() + card_h * if has_logo_slot { 0.67 } else { 0.61 };
        painter.line_segment(
            [
                Pos2::new(card_rect.center().x - half_w, bar_y),
                Pos2::new(card_rect.center().x + half_w, bar_y),
            ],
            Stroke::new(2.4_f32, with_alpha(accent, master_alpha)),
        );
    }

    // Handle (@yourhandle)
    let handle_in = ((raw_in - 0.18) / 0.82).clamp(0.0, 1.0);
    let (hdl_vis, hdl_alpha, _, _) =
        apply_text_appear_effect(&cfg.handle, cfg.text_effect, handle_in, local_ms);
    if !hdl_vis.is_empty() && hdl_alpha > 0.02 {
        let h_sz = (card_h * 0.115).clamp(9.0, 19.0);
        painter.text(
            Pos2::new(
                card_rect.center().x,
                card_rect.top() + card_h * if has_logo_slot { 0.76 } else { 0.72 },
            ),
            Align2::CENTER_CENTER,
            &hdl_vis,
            outro_font_id(cfg.font_style, h_sz),
            with_alpha(accent, master_alpha * hdl_alpha),
        );
    }

    // CTA Line
    let cta_in = ((raw_in - 0.32) / 0.68).clamp(0.0, 1.0);
    let cta_src = format_outro_copy(&cfg.cta_text, cfg.uppercase, cfg.font_style);
    let (cta_vis, cta_alpha, _, _) =
        apply_text_appear_effect(&cta_src, cfg.text_effect, cta_in, local_ms);
    if !cta_vis.is_empty() && cta_alpha > 0.02 {
        let cta_sz = (card_h * 0.095).clamp(8.0, 15.0);
        painter.text(
            Pos2::new(card_rect.center().x, card_rect.top() + card_h * 0.88),
            Align2::CENTER_CENTER,
            &cta_vis,
            outro_font_id(cfg.font_style, cta_sz),
            with_alpha(SILVER_MUTED, master_alpha * cta_alpha),
        );
    }

    // Animated Sparkle Particles
    if cfg.sparkle_fx {
        let t = local_ms as f32 * 0.0035;
        let pts = [
            (0.12, 0.22, 0.0),
            (0.88, 0.24, 1.4),
            (0.15, 0.80, 2.7),
            (0.86, 0.78, 4.1),
        ];
        for (nx, ny, phase) in pts {
            let tw = ((t + phase).sin() * 0.5 + 0.5).clamp(0.1, 1.0);
            let px = card_rect.left() + card_rect.width() * nx;
            let py = card_rect.top() + card_rect.height() * ny;
            let r = 2.0 + 2.8 * tw;
            let c = with_alpha(accent, master_alpha * tw * 0.9);
            painter.line_segment(
                [Pos2::new(px - r, py), Pos2::new(px + r, py)],
                Stroke::new(1.3_f32, c),
            );
            painter.line_segment(
                [Pos2::new(px, py - r), Pos2::new(px, py + r)],
                Stroke::new(1.3_f32, c),
            );
        }
    }
}

fn compute_motion_offset(
    motion: OutroMotion,
    raw_in: f32,
    canvas: Rect,
    local_ms: u64,
) -> (f32, f32, f32, f32) {
    let e_out = EasingCurve::EaseOut.evaluate(raw_in);
    let e_spring = EasingCurve::Overshoot.evaluate(raw_in);
    let e_bounce = EasingCurve::Bounce.evaluate(raw_in);
    match motion {
        OutroMotion::None => (0.0, 0.0, 1.0, 1.0),
        OutroMotion::SlideUp => (0.0, (1.0 - e_out) * canvas.height() * 0.28, 1.0, e_out),
        OutroMotion::SlideLeft => ((1.0 - e_out) * canvas.width() * 0.34, 0.0, 1.0, e_out),
        OutroMotion::ZoomPop => (0.0, 0.0, (0.55 + 0.45 * e_spring).clamp(0.4, 1.18), raw_in.min(1.0)),
        OutroMotion::ElasticBounce => (
            0.0,
            (1.0 - e_bounce) * canvas.height() * 0.32,
            0.9 + 0.1 * e_bounce,
            raw_in.clamp(0.0, 1.0),
        ),
        OutroMotion::Swing3D => {
            let sway = ((1.0 - e_out) * 32.0) + (local_ms as f32 * 0.002).sin() * 3.0;
            let scale = (0.72 + 0.28 * e_out).clamp(0.5, 1.1);
            (sway, (1.0 - e_out) * 14.0, scale, e_out)
        }
        OutroMotion::CinematicDrift => {
            let drift = (local_ms as f32 * 0.0005).min(1.0);
            let scale = 0.94 + 0.08 * drift;
            (0.0, (1.0 - e_out) * 16.0, scale, e_out)
        }
        OutroMotion::Flip3D => {
            let flip_scale = (0.30 + 0.70 * e_out).clamp(0.30, 1.0);
            let lift = (1.0 - e_out) * -18.0;
            (0.0, lift, flip_scale, e_out)
        }
        OutroMotion::CurtainReveal => {
            let scale = (0.82 + 0.18 * e_out).clamp(0.8, 1.0);
            (0.0, 0.0, scale, e_out)
        }
        OutroMotion::SpiralSpin => {
            let angle = (1.0 - e_out) * std::f32::consts::TAU * 0.75;
            let r = (1.0 - e_out) * canvas.height() * 0.16;
            (angle.cos() * r, angle.sin() * r, (0.45 + 0.55 * e_out).clamp(0.4, 1.05), e_out)
        }
        OutroMotion::PulseDrop => {
            let drop = -(1.0 - e_bounce) * canvas.height() * 0.30;
            let pulse = 1.0 + 0.04 * ((local_ms as f32 * 0.007).sin());
            (0.0, drop, pulse, raw_in.min(1.0))
        }
        OutroMotion::GlideRight => (-(1.0 - e_out) * canvas.width() * 0.34, 0.0, 1.0, e_out),
    }
}

fn apply_text_appear_effect(
    text: &str,
    effect: TextAppearEffect,
    t: f32,
    local_ms: u64,
) -> (String, f32, f32, f32) {
    let clamped = t.clamp(0.0, 1.0);
    let chars: Vec<char> = text.chars().collect();
    if chars.is_empty() {
        return (String::new(), 0.0, 0.0, 1.0);
    }
    match effect {
        TextAppearEffect::None => (text.to_string(), 1.0, 0.0, 1.0),
        TextAppearEffect::Typewriter => {
            let count = ((chars.len() as f32) * clamped).ceil() as usize;
            let mut s: String = chars.iter().take(count.max(1)).collect();
            if clamped < 0.98 && (local_ms / 240) % 2 == 0 {
                s.push('▍');
            }
            (s, 1.0, 0.0, 1.0)
        }
        TextAppearEffect::LetterReveal => {
            let count = ((chars.len() as f32) * EasingCurve::EaseOut.evaluate(clamped)).ceil() as usize;
            let s: String = chars.iter().take(count.max(1)).collect();
            (s, (0.35 + 0.65 * clamped).min(1.0), 0.0, 1.0)
        }
        TextAppearEffect::WordPop => {
            let words: Vec<&str> = text.split_whitespace().collect();
            let count = ((words.len() as f32) * clamped).ceil().max(1.0) as usize;
            let s = words.into_iter().take(count).collect::<Vec<_>>().join(" ");
            let pop = 0.92 + 0.12 * (1.0 - (clamped * 3.0).fract()).max(0.0) * (1.0 - clamped);
            (s, 1.0, 0.0, pop)
        }
        TextAppearEffect::FadeRise => (text.to_string(), EasingCurve::EaseOut.evaluate(clamped), 0.0, 1.0),
        TextAppearEffect::GlitchReveal => {
            let jitter = if clamped < 0.82 {
                (((local_ms / 45) % 5) as f32 - 2.0) * 3.2 * (1.0 - clamped)
            } else {
                0.0
            };
            (text.to_string(), (0.4 + 0.6 * clamped).min(1.0), jitter, 1.0)
        }
        TextAppearEffect::NeonPulse => {
            let pulse = 0.72 + 0.28 * ((local_ms as f32 * 0.01).sin() * 0.5 + 0.5);
            (text.to_string(), (clamped * 1.4).min(1.0) * pulse, 0.0, 1.0)
        }
        TextAppearEffect::ScaleBlurIn => {
            let e = EasingCurve::EaseOut.evaluate(clamped);
            (text.to_string(), e, 0.0, 1.32 - 0.32 * e)
        }
        TextAppearEffect::WaveCascade => {
            let wave = ((local_ms as f32 * 0.008).sin()) * 2.5 * (1.0 - clamped * 0.5);
            let e = EasingCurve::EaseOut.evaluate(clamped);
            (text.to_string(), e, wave, 0.94 + 0.06 * e)
        }
        TextAppearEffect::CinematicTracking => {
            let e = EasingCurve::EaseOut.evaluate(clamped);
            let s = if clamped < 0.82 {
                chars
                    .iter()
                    .map(|c| c.to_string())
                    .collect::<Vec<_>>()
                    .join(" ")
            } else {
                text.to_string()
            };
            (s, e, 0.0, 0.92 + 0.08 * e)
        }
    }
}

fn render_hex_swatch_row(ui: &mut egui::Ui, label: &str, hex_value: &mut String, swatches: &[&str]) {
    ui.horizontal(|ui| {
        ui.label(RichText::new(label).color(SILVER_MUTED).size(10.0));
        for hex in swatches {
            let c = parse_hex_color(hex, ELECTRIC_LIME);
            let (r, resp) = ui.allocate_exact_size(Vec2::new(16.0, 16.0), egui::Sense::click());
            ui.painter().circle_filled(r.center(), 7.0, c);
            if hex_value.eq_ignore_ascii_case(hex) {
                ui.painter().circle_stroke(
                    r.center(),
                    7.5,
                    Stroke::new(1.5_f32, Color32::WHITE),
                );
            }
            if resp.clicked() {
                *hex_value = (*hex).to_string();
            }
        }
        ui.add(egui::TextEdit::singleline(hex_value).desired_width(62.0));
    });
}

fn with_alpha(c: Color32, alpha: f32) -> Color32 {
    let a = (c.a() as f32 * alpha.clamp(0.0, 1.0)).round() as u8;
    Color32::from_rgba_unmultiplied(c.r(), c.g(), c.b(), a)
}

fn lerp_c(a: Color32, b: Color32, t: f32) -> Color32 {
    let u = t.clamp(0.0, 1.0);
    Color32::from_rgb(
        (a.r() as f32 + (b.r() as f32 - a.r() as f32) * u).round() as u8,
        (a.g() as f32 + (b.g() as f32 - a.g() as f32) * u).round() as u8,
        (a.b() as f32 + (b.b() as f32 - a.b() as f32) * u).round() as u8,
    )
}

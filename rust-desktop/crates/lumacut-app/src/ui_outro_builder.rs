use crate::editor_state::LumaCutState;
use crate::models::{
    CustomOutroConfig, EasingCurve, OutroBgStyle, OutroMotion, OutroPlatform, TextAppearEffect,
    TextOverlay,
};
use crate::theme::{
    inset_panel_frame, parse_hex_color, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ON_LIME, SILVER_MUTED, SLATE_DIM, TRACK_OVERLAY_CYAN, TRACK_TITLE_AMBER,
};
use crate::ui_panels::tab_chip;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};

/// Interactive YouTube & Instagram Custom Channel Outro Builder (docked in Right-Side Library).
pub fn render_outro_builder_panel(ui: &mut egui::Ui, state: &mut LumaCutState) {
    // Request smooth animation repaint while previewing the live animated outro card
    ui.ctx().request_repaint_after(std::time::Duration::from_millis(33));

    egui::ScrollArea::vertical()
        .id_salt("right_dock_outro_builder")
        .show(ui, |ui| {
            ui.label(
                RichText::new("Custom YouTube & Instagram Outros")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(12.0),
            );
            ui.label(
                RichText::new("Animated channel end-cards with motion & text-appearing effects.")
                    .color(SILVER_MUTED)
                    .size(10.0),
            );
            ui.add_space(6.0);

            // Live Animated Mini-Preview Canvas (loops every 3.5 seconds so motion & text FX are visible!)
            let preview_w = ui.available_width();
            let preview_h = (preview_w * 9.0 / 16.0).clamp(115.0, 165.0);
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
                color_hex: "#FFFFFF".to_string(),
                pos_x_norm: 0.5,
                pos_y_norm: 0.5,
                bold: true,
                background_plate: true,
                motion: state.outro_draft.motion,
                text_effect: state.outro_draft.text_effect,
                outro: Some(state.outro_draft.clone()),
            };
            render_animated_overlay_on_canvas(&p, preview_rect, &preview_overlay, demo_ph);

            ui.add_space(6.0);

            // Platform Selection (YouTube / Instagram / Dual)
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

            // Motion Options
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Motion Animation")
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
            });

            ui.add_space(5.0);

            // Text-Appearing Effects
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Text Appearing Effect")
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
            });

            ui.add_space(5.0);

            // Style, Accent Swatches & FX Toggles
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Look, Color & Visual FX")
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
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Accent:").color(SILVER_MUTED).size(10.5));
                    for hex in [
                        "#FF2D55", "#E1306C", "#C8FF00", "#06B6D4", "#F59E0B", "#8B5CF6",
                    ] {
                        let c = parse_hex_color(hex, ELECTRIC_LIME);
                        let (r, resp) =
                            ui.allocate_exact_size(Vec2::new(18.0, 18.0), egui::Sense::click());
                        ui.painter().circle_filled(r.center(), 8.0, c);
                        if state.outro_draft.accent_hex.eq_ignore_ascii_case(hex) {
                            ui.painter().circle_stroke(
                                r.center(),
                                8.5,
                                Stroke::new(1.6_f32, Color32::WHITE),
                            );
                        }
                        if resp.clicked() {
                            state.outro_draft.accent_hex = hex.to_string();
                        }
                    }
                    ui.add(
                        egui::TextEdit::singleline(&mut state.outro_draft.accent_hex)
                            .desired_width(66.0),
                    );
                });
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
            ui.add_space(6.0);
            ui.label(
                RichText::new(
                    "Tip: Select any outro clip on T1..Tn to fine-tune its text, motion, or text effect in the Inspector.",
                )
                .color(SLATE_DIM)
                .size(9.5),
            );
        });
}

/// Renders either a custom animated YouTube/Instagram Channel Outro card OR a standard animated Title
/// directly onto the GPU Preview Canvas with live Motion & Text-Appearing Effects.
pub fn render_animated_overlay_on_canvas(
    painter: &egui::Painter,
    canvas_rect: Rect,
    ov: &TextOverlay,
    playhead_ms: u64,
) {
    if playhead_ms < ov.start_time_ms || playhead_ms > ov.start_time_ms + ov.duration_ms {
        return;
    }
    let local_ms = playhead_ms.saturating_sub(ov.start_time_ms);
    let dur_ms = ov.duration_ms.max(1);
    let intro_dur = (dur_ms / 3).clamp(450, 1_400) as f32;
    let outro_fade_start = dur_ms.saturating_sub(420);
    let raw_in = (local_ms as f32 / intro_dur).clamp(0.0, 1.0);
    let fade_out = if local_ms >= outro_fade_start && dur_ms > 800 {
        let rem = dur_ms.saturating_sub(local_ms) as f32;
        (rem / 420.0).clamp(0.0, 1.0)
    } else {
        1.0
    };

    if let Some(ref cfg) = ov.outro {
        render_custom_outro_card(painter, canvas_rect, cfg, local_ms, raw_in, fade_out);
        return;
    }

    // Standard Animated Title Overlay
    let (dx, dy, scale_mul, motion_alpha) =
        compute_motion_offset(ov.motion, raw_in, canvas_rect, local_ms);
    let (visible_text, text_alpha, glitch_dx, text_scale) =
        apply_text_appear_effect(&ov.text, ov.text_effect, raw_in, local_ms);

    let alpha = (motion_alpha * text_alpha * fade_out).clamp(0.0, 1.0);
    if alpha <= 0.02 || visible_text.is_empty() {
        return;
    }

    let base_pos = Pos2::new(
        canvas_rect.left() + canvas_rect.width() * ov.pos_x_norm.clamp(0.05, 0.95) + dx + glitch_dx,
        canvas_rect.top() + canvas_rect.height() * ov.pos_y_norm.clamp(0.05, 0.95) + dy,
    );
    let base_col = parse_hex_color(&ov.color_hex, CHALK_WHITE);
    let col = with_alpha(base_col, alpha);
    let scaled_sz =
        (ov.font_size_px * (canvas_rect.height() / 720.0) * scale_mul * text_scale).clamp(10.0, 52.0);
    let galley = painter.layout_no_wrap(visible_text.clone(), FontId::proportional(scaled_sz), col);
    let text_rect = Rect::from_center_size(base_pos, galley.size() + Vec2::new(16.0, 8.0));

    if ov.background_plate {
        painter.rect_filled(
            text_rect,
            CornerRadius::same(5),
            Color32::from_rgba_unmultiplied(10, 12, 16, (185.0 * alpha).round() as u8),
        );
    }
    if ov.text_effect == TextAppearEffect::GlitchReveal && raw_in < 0.85 {
        let g_red = painter.layout_no_wrap(
            visible_text,
            FontId::proportional(scaled_sz),
            Color32::from_rgba_unmultiplied(255, 45, 85, (140.0 * alpha).round() as u8),
        );
        painter.galley(
            Pos2::new(
                base_pos.x - g_red.size().x * 0.5 + 2.5,
                base_pos.y - g_red.size().y * 0.5,
            ),
            g_red,
            Color32::RED,
        );
    }
    painter.galley(
        Pos2::new(
            base_pos.x - galley.size().x * 0.5,
            base_pos.y - galley.size().y * 0.5,
        ),
        galley,
        col,
    );
}

fn render_custom_outro_card(
    painter: &egui::Painter,
    canvas_rect: Rect,
    cfg: &CustomOutroConfig,
    local_ms: u64,
    raw_in: f32,
    fade_out: f32,
) {
    let (dx, dy, scale_mul, motion_alpha) =
        compute_motion_offset(cfg.motion, raw_in, canvas_rect, local_ms);
    let accent = parse_hex_color(&cfg.accent_hex, ELECTRIC_LIME);
    let master_alpha = (motion_alpha * fade_out).clamp(0.0, 1.0);
    if master_alpha <= 0.02 {
        return;
    }

    let card_w = (canvas_rect.width() * 0.72 * scale_mul).clamp(150.0, canvas_rect.width() * 0.92);
    let card_h = (canvas_rect.height() * 0.58 * scale_mul).clamp(90.0, canvas_rect.height() * 0.86);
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

    // Background Card Style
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
                CornerRadius {
                    nw: 14,
                    ne: 14,
                    sw: 0,
                    se: 0,
                },
                with_alpha(accent, 0.34 * master_alpha),
            );
            painter.rect_filled(
                bot_r,
                CornerRadius {
                    nw: 0,
                    ne: 0,
                    sw: 14,
                    se: 14,
                },
                Color32::from_rgba_unmultiplied(14, 14, 24, (230.0 * master_alpha).round() as u8),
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
                Color32::from_rgba_unmultiplied(18, 20, 25, (215.0 * master_alpha).round() as u8),
                Stroke::new(1.2_f32, Color32::from_rgba_unmultiplied(255, 255, 255, 45)),
                StrokeKind::Inside,
            );
        }
        OutroBgStyle::MinimalTransparent => {}
    }

    // Platform Badge Pill (YouTube / Instagram / Dual)
    let badge_y = card_rect.top() + card_h * 0.21;
    let badge_text = match cfg.platform {
        OutroPlatform::YouTube => "▶  YOUTUBE",
        OutroPlatform::Instagram => "◈  INSTAGRAM",
        OutroPlatform::DualSocial => "▶ YOUTUBE   •   ◈ INSTAGRAM",
    };
    let badge_sz = (card_h * 0.105).clamp(8.5, 13.0);
    let badge_galley = painter.layout_no_wrap(
        badge_text.to_string(),
        FontId::proportional(badge_sz),
        with_alpha(Color32::WHITE, master_alpha),
    );
    let badge_rect = Rect::from_center_size(
        Pos2::new(card_rect.center().x, badge_y),
        badge_galley.size() + Vec2::new(16.0, 6.0),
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

    // Animated Channel Name with Text-Appearing Effect
    let (ch_vis, ch_alpha, ch_glitch_dx, ch_scale) =
        apply_text_appear_effect(&cfg.channel_name, cfg.text_effect, raw_in, local_ms);
    let title_alpha = (master_alpha * ch_alpha).clamp(0.0, 1.0);
    let title_sz = (card_h * 0.22 * ch_scale).clamp(12.0, 38.0);
    let title_pos = Pos2::new(
        card_rect.center().x + ch_glitch_dx,
        card_rect.top() + card_h * 0.47,
    );

    if !ch_vis.is_empty() && title_alpha > 0.02 {
        if cfg.drop_shadow {
            painter.text(
                Pos2::new(title_pos.x + 2.0, title_pos.y + 2.0),
                Align2::CENTER_CENTER,
                &ch_vis,
                FontId::proportional(title_sz),
                Color32::from_rgba_unmultiplied(0, 0, 0, (175.0 * title_alpha).round() as u8),
            );
        }
        if cfg.text_effect == TextAppearEffect::GlitchReveal && raw_in < 0.85 {
            painter.text(
                Pos2::new(title_pos.x - 2.5, title_pos.y),
                Align2::CENTER_CENTER,
                &ch_vis,
                FontId::proportional(title_sz),
                with_alpha(TRACK_OVERLAY_CYAN, 0.7 * title_alpha),
            );
            painter.text(
                Pos2::new(title_pos.x + 2.5, title_pos.y),
                Align2::CENTER_CENTER,
                &ch_vis,
                FontId::proportional(title_sz),
                with_alpha(accent, 0.7 * title_alpha),
            );
        }
        let title_col = if cfg.text_effect == TextAppearEffect::NeonPulse {
            let glow = 0.7 + 0.3 * ((local_ms as f32 * 0.012).sin().abs());
            lerp_c(Color32::WHITE, accent, 1.0 - glow)
        } else {
            Color32::WHITE
        };
        painter.text(
            title_pos,
            Align2::CENTER_CENTER,
            &ch_vis,
            FontId::proportional(title_sz),
            with_alpha(title_col, title_alpha),
        );
    }

    // Animated Accent Bar Wipe
    if cfg.accent_bar {
        let bar_progress = EasingCurve::EaseOut.evaluate(raw_in);
        let half_w = (card_w * 0.32 * bar_progress).max(4.0);
        let bar_y = card_rect.top() + card_h * 0.61;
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
        let h_sz = (card_h * 0.125).clamp(9.5, 20.0);
        painter.text(
            Pos2::new(card_rect.center().x, card_rect.top() + card_h * 0.72),
            Align2::CENTER_CENTER,
            &hdl_vis,
            FontId::proportional(h_sz),
            with_alpha(accent, master_alpha * hdl_alpha),
        );
    }

    // CTA Line ("SUBSCRIBE & HIT THE BELL")
    let cta_in = ((raw_in - 0.32) / 0.68).clamp(0.0, 1.0);
    let (cta_vis, cta_alpha, _, _) =
        apply_text_appear_effect(&cfg.cta_text, cfg.text_effect, cta_in, local_ms);
    if !cta_vis.is_empty() && cta_alpha > 0.02 {
        let cta_sz = (card_h * 0.10).clamp(8.5, 16.0);
        painter.text(
            Pos2::new(card_rect.center().x, card_rect.top() + card_h * 0.86),
            Align2::CENTER_CENTER,
            &cta_vis,
            FontId::proportional(cta_sz),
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
    }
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

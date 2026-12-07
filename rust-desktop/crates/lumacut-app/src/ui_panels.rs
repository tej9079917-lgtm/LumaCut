use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    evaluate_clip_transform, format_timecode, ActiveWorkspace, AspectRatio, PerformanceMode,
    WatermarkPosition,
};
use crate::theme::{
    parse_hex_color, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PANEL_SURFACE, PRO_CRIMSON,
    SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD, TRACK_OVERLAY_CYAN, TRACK_VFX_VIOLET,
};
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use eframe::egui_glow;
use lumacut_mpv::{HwAccelProfile, MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

/// Top DaVinci-inspired Broadcast Chrome Bar shared across all 7 workspaces.
pub fn render_top_header(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_source: Option<&str>,
    mpv_telemetry: Option<&MpvTelemetry>,
    ffmpeg_label: &str,
) {
    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .inner_margin(egui::Margin::symmetric(10, 5))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                // Left: Project File Controls + Contextual Panel Toggles
                if ui
                    .add(
                        egui::Button::new(RichText::new("⌂ Projects").color(CHALK_WHITE).size(11.5))
                            .fill(ELEVATED_CTRL),
                    )
                    .clicked()
                {
                    state.show_welcome_hub = !state.show_welcome_hub;
                }
                if ui
                    .small_button(RichText::new("Open").color(SILVER_MUTED))
                    .clicked()
                {
                    if let Some(p) = rfd::FileDialog::new()
                        .add_filter("LumaCut Project", &["lumacut", "json"])
                        .pick_file()
                    {
                        state.open_project_file(p);
                    }
                }
                if ui
                    .small_button(RichText::new("Save").color(SILVER_MUTED))
                    .clicked()
                {
                    if let Some(p) = state.project_file_path.clone() {
                        state.save_project_to(p);
                    } else if let Some(p) = rfd::FileDialog::new()
                        .set_file_name(format!("{}.lumacut.json", state.project.title))
                        .add_filter("LumaCut Project", &["json", "lumacut"])
                        .save_file()
                    {
                        state.save_project_to(p);
                    }
                }

                ui.separator();

                if state.active_workspace == ActiveWorkspace::Edit {
                    if tab_chip(ui, "Media Pool", state.show_media_pool) {
                        state.show_media_pool = !state.show_media_pool;
                    }
                    if tab_chip(ui, "Effects", state.show_toolbox) {
                        state.show_toolbox = !state.show_toolbox;
                    }
                }

                if tab_chip(ui, "✦ AI Studio", state.show_ai_drawer) {
                    state.show_ai_drawer = !state.show_ai_drawer;
                }

                ui.separator();

                // Center-Left: Project Title & Live Hardware Telemetry
                ui.label(
                    RichText::new(&state.project.title)
                        .strong()
                        .color(CHALK_WHITE)
                        .size(12.5),
                );
                if state.unsaved_changes {
                    pill_badge(ui, "Edited", SILVER_MUTED, ELEVATED_CTRL);
                }

                if let Some(src) = mpv_source {
                    let (badge_txt, fg) = if let Some(t) = mpv_telemetry {
                        let col = if t.dropped_frames > 10 {
                            ERROR_CRIMSON
                        } else {
                            TRACK_OVERLAY_CYAN
                        };
                        (t.short_badge(), col)
                    } else {
                        ("GPU libmpv".to_string(), TRACK_OVERLAY_CYAN)
                    };
                    let tip = if let Some(t) = mpv_telemetry {
                        format!(
                            "DLL: {src}\nProfile: {}\nBitrate: {:.1} Mbps",
                            state.settings.hw_accel_profile.label(),
                            t.video_bitrate_mbps
                        )
                    } else {
                        format!("Loaded: {src}")
                    };
                    pill_badge(
                        ui,
                        &badge_txt,
                        fg,
                        Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 24),
                    )
                    .on_hover_text(tip);
                } else {
                    pill_badge(
                        ui,
                        "libmpv Missing",
                        ERROR_CRIMSON,
                        Color32::from_rgba_unmultiplied(0xEF, 0x44, 0x44, 26),
                    );
                }

                if !state.proxy_generating.is_empty() {
                    pill_badge(
                        ui,
                        &format!("Proxying ({})…", state.proxy_generating.len()),
                        ELECTRIC_LIME,
                        ELEVATED_CTRL,
                    );
                }

                // Right: Performance Profile, Mixer, Inspector, Quick Export
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    let export_btn = egui::Button::new(
                        RichText::new("Quick Deliver")
                            .strong()
                            .color(ON_LIME)
                            .size(11.5),
                    )
                    .fill(ELECTRIC_LIME)
                    .corner_radius(CornerRadius::same(4));
                    if ui.add(export_btn).clicked() {
                        state.active_workspace = ActiveWorkspace::Deliver;
                    }

                    if state.active_workspace == ActiveWorkspace::Edit {
                        if tab_chip(ui, "Inspector", state.show_inspector) {
                            state.show_inspector = !state.show_inspector;
                        }
                        if tab_chip(ui, "Mixer", state.show_inline_mixer) {
                            state.show_inline_mixer = !state.show_inline_mixer;
                        }
                    }

                    // Cycle Performance / Balanced / Max Quality
                    let perf_lbl = format!("⚡ {}", state.settings.performance_mode.short_label());
                    if ui
                        .small_button(RichText::new(perf_lbl).color(ELECTRIC_LIME))
                        .on_hover_text("Click to cycle Performance / Balanced / Max Quality mode")
                        .clicked()
                    {
                        let next = match state.settings.performance_mode {
                            PerformanceMode::Performance => PerformanceMode::Balanced,
                            PerformanceMode::Balanced => PerformanceMode::MaxQuality,
                            PerformanceMode::MaxQuality => PerformanceMode::Performance,
                        };
                        state.set_performance_mode(next);
                    }

                    ui.label(RichText::new(ffmpeg_label).color(SLATE_DIM).size(10.5));
                });
            });
        });
}

/// Persistent DaVinci-inspired 7-Workspace Bottom Dock (`Media | Cut | Edit | VFX | Color | Audio | Deliver`).
pub fn render_bottom_workspace_dock(ui: &mut egui::Ui, state: &mut LumaCutState) {
    egui::Frame::new()
        .fill(Color32::from_rgb(0x11, 0x12, 0x15))
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .inner_margin(egui::Margin::symmetric(12, 4))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                // Left Brand Identity
                ui.label(
                    RichText::new("◆ LumaCut Studio")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.5),
                );
                ui.label(RichText::new("v6").color(ELECTRIC_LIME).size(10.0));

                // Right Home & Settings docked icons
                let avail_w = ui.available_width();
                let dock_w = 590.0_f32.min((avail_w - 110.0).max(280.0));
                let left_pad = ((avail_w - dock_w - 90.0) * 0.5).max(8.0);
                ui.add_space(left_pad);

                for ws in ActiveWorkspace::ALL {
                    let active = state.active_workspace == ws;
                    let (rect, resp) =
                        ui.allocate_exact_size(Vec2::new(82.0, 26.0), egui::Sense::click());
                    let painter = ui.painter_at(rect);
                    if active {
                        painter.rect_filled(
                            rect,
                            CornerRadius::same(4),
                            Color32::from_rgb(0x21, 0x24, 0x2B),
                        );
                        painter.line_segment(
                            [
                                Pos2::new(rect.left() + 6.0, rect.bottom() - 1.5),
                                Pos2::new(rect.right() - 6.0, rect.bottom() - 1.5),
                            ],
                            Stroke::new(2.5_f32, PRO_CRIMSON),
                        );
                    } else if resp.hovered() {
                        painter.rect_filled(rect, CornerRadius::same(4), ELEVATED_CTRL);
                    }
                    painter.text(
                        rect.center(),
                        Align2::CENTER_CENTER,
                        format!("{} {}", ws.icon(), ws.label()),
                        FontId::proportional(11.5),
                        if active { CHALK_WHITE } else { SILVER_MUTED },
                    );
                    if resp
                        .on_hover_text(format!("{} Workspace ({})", ws.label(), ws.shortcut_hint()))
                        .clicked()
                    {
                        state.active_workspace = ws;
                        state.show_welcome_hub = false;
                    }
                }

                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .small_button(RichText::new("⚙").color(SILVER_MUTED).size(13.0))
                        .on_hover_text("Preferences & GPU Settings")
                        .clicked()
                    {
                        state.show_settings_modal = true;
                    }
                    if ui
                        .small_button(RichText::new("⌂").color(SILVER_MUTED).size(13.0))
                        .on_hover_text("Project Manager Hub")
                        .clicked()
                    {
                        state.show_welcome_hub = true;
                    }
                });
            });
        });
}

/// Reusable Dead-Centered GPU `libmpv` Preview Stage with aspect canvas, subtitles, titles, watermark, and transport.
pub fn render_center_preview_card(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
    compact_mode: bool,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        if !compact_mode {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new(state.project.active_seq().name.as_str())
                        .strong()
                        .color(CHALK_WHITE)
                        .size(12.0),
                );
                if let Some(t) = mpv_telemetry {
                    if t.video_bitrate_mbps > 0.1 {
                        ui.label(
                            RichText::new(format!("{:.1} Mbps", t.video_bitrate_mbps))
                                .monospace()
                                .color(SLATE_DIM)
                                .size(10.5),
                        );
                    }
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    for aspect in AspectRatio::ALL.iter().rev() {
                        if tab_chip(ui, aspect.label(), state.project.aspect_ratio == *aspect) {
                            state.project.aspect_ratio = *aspect;
                        }
                    }
                    let proxy_lbl = if state.settings.use_proxies_for_preview {
                        "720p Proxy"
                    } else {
                        "Master Res"
                    };
                    if ui
                        .small_button(RichText::new(proxy_lbl).color(ELECTRIC_LIME))
                        .clicked()
                    {
                        state.settings.use_proxies_for_preview =
                            !state.settings.use_proxies_for_preview;
                        state.persist_settings();
                    }
                });
            });
            ui.add_space(4.0);
        }

        let transport_h = if compact_mode { 28.0 } else { 38.0 };
        let avail = ui.available_size();
        let stage_area_h = (avail.y - transport_h).max(110.0);
        let (outer_rect, _) =
            ui.allocate_exact_size(Vec2::new(avail.x, stage_area_h), egui::Sense::hover());
        let painter = ui.painter();
        painter.rect(
            outer_rect,
            CornerRadius::same(4),
            Color32::BLACK,
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        let target_ratio = state.project.aspect_ratio.ratio();
        let inner_pad = 6.0;
        let max_w = (outer_rect.width() - inner_pad * 2.0).max(40.0);
        let max_h = (outer_rect.height() - inner_pad * 2.0).max(40.0);
        let (canvas_w, canvas_h) = if max_w / max_h > target_ratio {
            (max_h * target_ratio, max_h)
        } else {
            (max_w, max_w / target_ratio)
        };
        let canvas_rect =
            Rect::from_center_size(outer_rect.center(), Vec2::new(canvas_w, canvas_h));
        painter.rect_stroke(
            canvas_rect,
            CornerRadius::same(2),
            Stroke::new(1.0_f32, Color32::from_rgb(0x2A, 0x2E, 0x36)),
            StrokeKind::Inside,
        );

        let active_placed = state
            .project
            .active_seq()
            .topmost_video_at(state.playhead_ms);
        if let Some(placed) = active_placed {
            let local_ms = state.playhead_ms.saturating_sub(placed.start_ms);
            let eval = evaluate_clip_transform(&placed.clip, local_ms);

            let draw_w = (canvas_w * eval.scale.clamp(0.1, 2.5)).max(16.0);
            let draw_h = (canvas_h * eval.scale.clamp(0.1, 2.5)).max(16.0);
            let center = Pos2::new(
                canvas_rect.center().x + canvas_w * (eval.offset_x_norm - 0.5),
                canvas_rect.center().y + canvas_h * (eval.offset_y_norm - 0.5),
            );
            let video_rect = Rect::from_center_size(center, Vec2::new(draw_w, draw_h));
            let clipped_rect = video_rect.intersect(canvas_rect);

            if clipped_rect.width() > 2.0 && clipped_rect.height() > 2.0 {
                let mpv_cb = mpv_arc.clone();
                let callback = egui::PaintCallback {
                    rect: clipped_rect,
                    callback: Arc::new(egui_glow::CallbackFn::new(move |info, gl_painter| {
                        let vp = info.viewport_in_pixels();
                        if let Ok(mut guard) = mpv_cb.lock() {
                            if let Some(ref mut player) = *guard {
                                player.render_into_viewport(
                                    gl_painter.gl(),
                                    gl_painter.intermediate_fbo(),
                                    vp.left_px,
                                    vp.from_bottom_px,
                                    vp.width_px,
                                    vp.height_px,
                                );
                            }
                        }
                    })),
                };
                ui.painter().add(callback);

                if eval.opacity < 0.99 {
                    let alpha = ((1.0 - eval.opacity.clamp(0.0, 1.0)) * 255.0).round() as u8;
                    ui.painter().rect_filled(
                        clipped_rect,
                        CornerRadius::ZERO,
                        Color32::from_rgba_unmultiplied(0, 0, 0, alpha),
                    );
                }

                if placed.clip.color_graph.compare_split {
                    ui.painter().text(
                        Pos2::new(canvas_rect.left() + 10.0, canvas_rect.top() + 12.0),
                        Align2::LEFT_TOP,
                        "ORIGINAL (BYPASS COMPARE)",
                        FontId::proportional(10.5),
                        PRO_CRIMSON,
                    );
                }
            }
        } else {
            let msg = if let Some(err) = mpv_error {
                format!("GPU Preview Standby ({err})\nImport media in Media Pool and add to V1")
            } else {
                "Import media into Media Pool, then click +V1 to preview".to_string()
            };
            ui.painter().text(
                canvas_rect.center(),
                Align2::CENTER_CENTER,
                msg,
                FontId::proportional(12.0),
                SILVER_MUTED,
            );
        }

        // Live Title Overlays on T1
        let ph = state.playhead_ms;
        for ov in &state.project.active_seq().text_overlays {
            if ph >= ov.start_time_ms && ph <= ov.start_time_ms + ov.duration_ms {
                let pos = Pos2::new(
                    canvas_rect.left() + canvas_w * ov.pos_x_norm.clamp(0.05, 0.95),
                    canvas_rect.top() + canvas_h * ov.pos_y_norm.clamp(0.05, 0.95),
                );
                let col = parse_hex_color(&ov.color_hex, CHALK_WHITE);
                let scaled_sz = (ov.font_size_px * (canvas_h / 720.0)).clamp(11.0, 44.0);
                let galley = ui.painter().layout_no_wrap(
                    ov.text.clone(),
                    FontId::proportional(scaled_sz),
                    col,
                );
                let text_rect =
                    Rect::from_center_size(pos, galley.size() + Vec2::new(14.0, 6.0));
                if ov.background_plate {
                    ui.painter().rect_filled(
                        text_rect,
                        CornerRadius::same(4),
                        Color32::from_rgba_unmultiplied(10, 12, 16, 185),
                    );
                }
                ui.painter().galley(
                    Pos2::new(
                        pos.x - galley.size().x * 0.5,
                        pos.y - galley.size().y * 0.5,
                    ),
                    galley,
                    col,
                );
            }
        }

        // Live Subtitle Overlay (Sub1)
        for cue in &state.project.active_seq().subtitle_cues {
            if ph >= cue.start_ms && ph <= cue.end_ms {
                let line = if cue.speaker.trim().is_empty() {
                    cue.text.clone()
                } else {
                    format!("{}: {}", cue.speaker.trim(), cue.text)
                };
                let sz = (cue.font_size_px * (canvas_h / 720.0)).clamp(10.0, 32.0);
                let galley = ui
                    .painter()
                    .layout_no_wrap(line, FontId::proportional(sz), CHALK_WHITE);
                let pos = Pos2::new(canvas_rect.center().x, canvas_rect.bottom() - 22.0);
                if cue.background_plate {
                    let r = Rect::from_center_size(pos, galley.size() + Vec2::new(14.0, 6.0));
                    ui.painter().rect_filled(
                        r,
                        CornerRadius::same(4),
                        Color32::from_rgba_unmultiplied(0, 0, 0, 185),
                    );
                }
                ui.painter().galley(
                    Pos2::new(pos.x - galley.size().x * 0.5, pos.y - galley.size().y * 0.5),
                    galley,
                    CHALK_WHITE,
                );
            }
        }

        // Brand Watermark Preview
        if state.project.watermark.enabled && !state.project.watermark.text.trim().is_empty() {
            let wm = &state.project.watermark;
            let (align, pos) = match wm.position {
                WatermarkPosition::TopLeft => (
                    Align2::LEFT_TOP,
                    Pos2::new(canvas_rect.left() + 12.0, canvas_rect.top() + 10.0),
                ),
                WatermarkPosition::TopRight => (
                    Align2::RIGHT_TOP,
                    Pos2::new(canvas_rect.right() - 12.0, canvas_rect.top() + 10.0),
                ),
                WatermarkPosition::BottomLeft => (
                    Align2::LEFT_BOTTOM,
                    Pos2::new(canvas_rect.left() + 12.0, canvas_rect.bottom() - 10.0),
                ),
                WatermarkPosition::BottomRight => (
                    Align2::RIGHT_BOTTOM,
                    Pos2::new(canvas_rect.right() - 12.0, canvas_rect.bottom() - 10.0),
                ),
                WatermarkPosition::Center => (Align2::CENTER_CENTER, canvas_rect.center()),
            };
            let alpha = (wm.opacity.clamp(0.1, 1.0) * 255.0).round() as u8;
            ui.painter().text(
                pos,
                align,
                wm.text.trim(),
                FontId::proportional((wm.font_size * 0.72).clamp(10.0, 26.0)),
                Color32::from_rgba_unmultiplied(244, 245, 247, alpha),
            );
        }

        ui.add_space(4.0);

        // Broadcast Transport Controls Row
        let total_ms = state.project.active_seq().total_duration_ms();
        ui.horizontal(|ui| {
            ui.label(
                RichText::new(format_timecode(state.playhead_ms, 30))
                    .monospace()
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.5),
            );
            if !compact_mode {
                ui.label(
                    RichText::new(format!("/ {}", format_timecode(total_ms, 30)))
                        .monospace()
                        .color(SLATE_DIM)
                        .size(10.5),
                );
            }

            ui.with_layout(
                egui::Layout::centered_and_justified(egui::Direction::LeftToRight),
                |ui| {
                    ui.horizontal(|ui| {
                        if ui.small_button("|◀").on_hover_text("Start").clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(0, false, g.as_mut());
                            }
                        }
                        if ui.small_button("◀").on_hover_text("-1 Frame").clicked() {
                            let next = state.playhead_ms.saturating_sub(33);
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next, false, g.as_mut());
                            }
                        }
                        let play_lbl = if state.is_playing { " ⏸ " } else { " ▶ " };
                        let play_btn = egui::Button::new(
                            RichText::new(play_lbl).strong().color(ON_LIME).size(12.0),
                        )
                        .fill(ELECTRIC_LIME)
                        .corner_radius(CornerRadius::same(12));
                        if ui.add(play_btn).clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.toggle_play_pause(g.as_mut());
                            }
                        }
                        if ui.small_button("▶").on_hover_text("+1 Frame").clicked() {
                            let next = state.playhead_ms + 33;
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next, false, g.as_mut());
                            }
                        }
                        if ui.small_button("▶|").on_hover_text("End").clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(total_ms, false, g.as_mut());
                            }
                        }
                        if !compact_mode {
                            ui.separator();
                            if ui.small_button("I").on_hover_text("Mark In Point (I)").clicked() {
                                state.project.active_seq_mut().in_point_ms =
                                    Some(state.playhead_ms);
                                state.status_banner =
                                    format!("Marked IN at {}", format_timecode(state.playhead_ms, 30));
                            }
                            if ui.small_button("O").on_hover_text("Mark Out Point (O)").clicked() {
                                state.project.active_seq_mut().out_point_ms =
                                    Some(state.playhead_ms);
                                state.status_banner = format!(
                                    "Marked OUT at {}",
                                    format_timecode(state.playhead_ms, 30)
                                );
                            }
                        }
                    });
                },
            );
        });
    });
}

/// Project Manager Hub modeled on Screenshot 1 (Local Projects Grid, New Project Crimson Card, Recovery).
pub fn render_project_manager_modal(ctx: &egui::Context, state: &mut LumaCutState) {
    if !state.show_welcome_hub {
        return;
    }
    egui::Window::new("LumaCut Studio — Project Manager")
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(720.0, 440.0))
        .show(ctx, |ui| {
            ui.horizontal(|ui| {
                pill_badge(ui, "Local Projects", CHALK_WHITE, ELEVATED_CTRL);
                pill_badge(ui, "7-Workspace Pro Suite", ELECTRIC_LIME, ELEVATED_CTRL);
                if state.recovery_available {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("↺ Restore Crash Autosave")
                                    .color(CHALK_WHITE)
                                    .size(11.0),
                            )
                            .fill(PRO_CRIMSON),
                        )
                        .clicked()
                    {
                        state.restore_autosave_recovery();
                    }
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui.button("Continue Workspace").clicked() {
                        state.show_welcome_hub = false;
                    }
                });
            });
            ui.add_space(10.0);
            ui.separator();
            ui.add_space(10.0);

            // Visual Project Grid (modeled directly on Screenshot 1)
            ui.horizontal_wrapped(|ui| {
                for aspect in AspectRatio::ALL {
                    let card_sz = Vec2::new(162.0, 108.0);
                    let (rect, resp) = ui.allocate_exact_size(card_sz, egui::Sense::click());
                    let p = ui.painter_at(rect);
                    let border = if aspect == AspectRatio::Landscape16x9 {
                        PRO_CRIMSON
                    } else if resp.hovered() {
                        ELECTRIC_LIME
                    } else {
                        BORDER_HAIRLINE
                    };
                    p.rect(
                        rect,
                        CornerRadius::same(6),
                        if resp.hovered() {
                            ELEVATED_CTRL
                        } else {
                            PANEL_SURFACE
                        },
                        Stroke::new(if aspect == AspectRatio::Landscape16x9 { 1.6_f32 } else { 1.0_f32 }, border),
                        StrokeKind::Inside,
                    );
                    p.text(
                        Pos2::new(rect.center().x, rect.center().y - 12.0),
                        Align2::CENTER_CENTER,
                        "+",
                        FontId::proportional(28.0),
                        if aspect == AspectRatio::Landscape16x9 {
                            ELECTRIC_LIME
                        } else {
                            SILVER_MUTED
                        },
                    );
                    p.text(
                        Pos2::new(rect.center().x, rect.bottom() - 22.0),
                        Align2::CENTER_CENTER,
                        format!("New {} Project", aspect.label()),
                        FontId::proportional(11.5),
                        CHALK_WHITE,
                    );
                    if resp.clicked() {
                        state.new_project(aspect);
                    }
                    ui.add_space(6.0);
                }
            });

            ui.add_space(14.0);
            ui.label(
                RichText::new("Recent Projects")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(12.5),
            );
            ui.add_space(4.0);
            let recents = state.settings.recent_projects.clone();
            egui::ScrollArea::vertical().max_height(140.0).show(ui, |ui| {
                if recents.is_empty() {
                    ui.label(
                        RichText::new("No saved projects yet. Create a new project above or import an existing .lumacut.json project.")
                            .color(SLATE_DIM)
                            .size(11.5),
                    );
                } else {
                    for path_str in recents {
                        let name = std::path::Path::new(&path_str)
                            .file_name()
                            .and_then(|n| n.to_str())
                            .unwrap_or(&path_str);
                        if ui
                            .add_sized(
                                [ui.available_width(), 28.0],
                                egui::Button::new(
                                    RichText::new(format!("▣  {name}   —   {path_str}"))
                                        .color(CHALK_WHITE)
                                        .size(11.5),
                                )
                                .fill(GRAPHITE_CANVAS),
                            )
                            .clicked()
                        {
                            state.open_project_file(std::path::PathBuf::from(&path_str));
                        }
                        ui.add_space(3.0);
                    }
                }
            });

            ui.add_space(10.0);
            ui.separator();
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                if ui.button("Import Project…").clicked() {
                    if let Some(p) = rfd::FileDialog::new()
                        .add_filter("LumaCut Project", &["json", "lumacut"])
                        .pick_file()
                    {
                        state.open_project_file(p);
                    }
                }
                if ui.button("Export Current Project Backup…").clicked() {
                    if let Some(p) = rfd::FileDialog::new()
                        .set_file_name(format!("{}.lumacut.json", state.project.title))
                        .add_filter("LumaCut Project", &["json"])
                        .save_file()
                    {
                        state.save_project_to(p);
                    }
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(
                            egui::Button::new(RichText::new("New 16:9 Project").strong().color(ON_LIME))
                                .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        state.new_project(AspectRatio::Landscape16x9);
                    }
                });
            });
        });
}

/// Slide-over LumaCut AI Creative Assistant Panel (Local FFmpeg + Optional Gemini/OpenAI BYOK).
pub fn render_ai_assistant_drawer(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("✦ LumaCut AI Creative Assistant")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(12.5),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui.small_button("✕").clicked() {
                    state.show_ai_drawer = false;
                }
            });
        });
        ui.label(
            RichText::new("Non-destructive & undoable (Ctrl+Z). Runs locally via FFmpeg + optional Gemini/OpenAI key.")
                .color(SILVER_MUTED)
                .size(10.5),
        );
        ui.add_space(6.0);

        // Quick One-Click AI Post-Production Actions
        ui.horizontal_wrapped(|ui| {
            let quick = [
                ("Cinematic Look", "Make this video cinematic with teal and orange grade"),
                ("Dark Thriller", "Give this footage a dark thriller look"),
                ("Detect Scenes", "Detect scene cuts in my active clip"),
                ("Remove Silences", "Detect silences and dead space for jump cuts"),
                ("Clean Audio", "Remove background noise and clean dialogue voice"),
                ("Auto Subtitles", "Create subtitles for this timeline"),
                ("9:16 Reel", "Convert this landscape video into a vertical 9:16 Reel"),
                ("Build Rough Cut", "Generate a 30-second rough cut with smooth transitions"),
            ];
            for (lbl, cmd) in quick {
                if ui
                    .small_button(RichText::new(lbl).color(TRACK_OVERLAY_CYAN))
                    .clicked()
                {
                    state.submit_ai_prompt(cmd.to_string(), ffmpeg);
                }
            }
        });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(4.0);

        let chat_h = (ui.available_height() - 88.0).max(120.0);
        egui::ScrollArea::vertical()
            .id_salt("ai_chat_scroll")
            .max_height(chat_h)
            .stick_to_bottom(true)
            .show(ui, |ui| {
                for msg in &state.ai_messages {
                    let bg = if msg.is_user {
                        Color32::from_rgb(0x23, 0x2A, 0x36)
                    } else {
                        GRAPHITE_CANVAS
                    };
                    egui::Frame::new()
                        .fill(bg)
                        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
                        .corner_radius(CornerRadius::same(6))
                        .inner_margin(egui::Margin::same(7))
                        .show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new(if msg.is_user { "You" } else { "LumaCut AI" })
                                        .strong()
                                        .color(if msg.is_user {
                                            CHALK_WHITE
                                        } else {
                                            ELECTRIC_LIME
                                        })
                                        .size(10.5),
                                );
                                if let Some(ref b) = msg.badge {
                                    pill_badge(ui, b, TRACK_VFX_VIOLET, ELEVATED_CTRL);
                                }
                            });
                            ui.label(RichText::new(&msg.text).color(CHALK_WHITE).size(11.0));
                        });
                    ui.add_space(4.0);
                }
                if state.ai_busy {
                    ui.label(
                        RichText::new("Analyzing timeline & executing AI plan…")
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                }
            });

        ui.add_space(6.0);
        ui.horizontal(|ui| {
            let resp = ui.add(
                egui::TextEdit::singleline(&mut state.ai_prompt_input)
                    .desired_width((ui.available_width() - 62.0).max(120.0))
                    .hint_text("e.g. Make it cinematic and clean audio…"),
            );
            let enter = resp.lost_focus() && ui.input(|i| i.key_pressed(egui::Key::Enter));
            if (ui
                .add_enabled(
                    !state.ai_busy,
                    egui::Button::new(RichText::new("Run").strong().color(ON_LIME))
                        .fill(ELECTRIC_LIME),
                )
                .clicked()
                || enter)
                && !state.ai_prompt_input.trim().is_empty()
            {
                let prompt = std::mem::take(&mut state.ai_prompt_input);
                state.submit_ai_prompt(prompt, ffmpeg);
            }
        });
        ui.horizontal(|ui| {
            if ui
                .small_button("↶ Undo Last AI Edit")
                .clicked()
            {
                state.undo();
            }
            if ui
                .small_button(RichText::new("⚙ API Keys").color(SILVER_MUTED))
                .clicked()
            {
                state.show_settings_modal = true;
            }
        });
    });
}

/// Unified GPU, Performance, Autosave, and Optional Cloud AI API Keys Settings Modal.
pub fn render_settings_modal(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    if !state.show_settings_modal {
        return;
    }
    let mut open = state.show_settings_modal;
    egui::Window::new("LumaCut Studio — Hardware, Performance & AI Settings")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(500.0, 440.0))
        .show(ctx, |ui| {
            ui.label(
                RichText::new("Windows GPU Hardware Decoding (libmpv)")
                    .strong()
                    .color(ELECTRIC_LIME),
            );
            ui.add_space(3.0);
            for profile in HwAccelProfile::ALL {
                if tab_chip(ui, profile.label(), state.settings.hw_accel_profile == profile) {
                    state.settings.hw_accel_profile = profile;
                    if let Ok(mut guard) = mpv_arc.lock() {
                        if let Some(ref mut player) = *guard {
                            player.set_hw_accel_profile(profile);
                        }
                    }
                    state.persist_settings();
                }
                ui.add_space(2.0);
            }

            ui.add_space(8.0);
            ui.separator();
            ui.label(
                RichText::new("Adaptive Performance Profile")
                    .strong()
                    .color(CHALK_WHITE),
            );
            ui.horizontal_wrapped(|ui| {
                for mode in PerformanceMode::ALL {
                    if tab_chip(ui, mode.label(), state.settings.performance_mode == mode) {
                        state.set_performance_mode(mode);
                    }
                }
            });
            ui.checkbox(
                &mut state.settings.hw_encode_enabled,
                "GPU Hardware Export Encoding (NVENC / AMF / QSV with CPU fallback)",
            );
            ui.checkbox(
                &mut state.settings.autosave_enabled,
                "Automatic 45s Crash-Recovery Autosave Snapshots",
            );

            ui.add_space(8.0);
            ui.separator();
            ui.label(
                RichText::new("Optional AI Provider Keys (Stored Locally — Media Stays Private)")
                    .strong()
                    .color(TRACK_AUDIO_EMERALD),
            );
            ui.horizontal(|ui| {
                ui.label("Gemini API Key:");
                ui.add(
                    egui::TextEdit::singleline(&mut state.settings.ai_config.gemini_api_key)
                        .password(true),
                );
            });
            ui.horizontal(|ui| {
                ui.label("OpenAI API Key:");
                ui.add(
                    egui::TextEdit::singleline(&mut state.settings.ai_config.openai_api_key)
                        .password(true),
                );
            });
            ui.add_space(10.0);
            if ui
                .add(
                    egui::Button::new(RichText::new("Save All Preferences").strong().color(ON_LIME))
                        .fill(ELECTRIC_LIME),
                )
                .clicked()
            {
                state.persist_settings();
                state.status_banner = "Saved studio hardware & AI preferences".to_string();
            }
        });
    state.show_settings_modal = open;
}

pub fn pill_badge(ui: &mut egui::Ui, label: &str, fg: Color32, bg: Color32) -> egui::Response {
    egui::Frame::new()
        .fill(bg)
        .stroke(Stroke::new(1.0_f32, fg.linear_multiply(0.45)))
        .corner_radius(CornerRadius::same(8))
        .inner_margin(egui::Margin::symmetric(7, 2))
        .show(ui, |ui| {
            ui.label(RichText::new(label).color(fg).size(10.0).strong());
        })
        .response
}

pub fn tab_chip(ui: &mut egui::Ui, label: &str, active: bool) -> bool {
    let btn = egui::Button::new(
        RichText::new(label)
            .color(if active { ON_LIME } else { SILVER_MUTED })
            .size(11.0)
            .strong(),
    )
    .fill(if active { ELECTRIC_LIME } else { ELEVATED_CTRL })
    .corner_radius(CornerRadius::same(4));
    ui.add(btn).clicked()
}

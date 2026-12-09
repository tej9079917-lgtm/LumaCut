use crate::editor_state::{LumaCutState, RightDockMode, SettingsTab};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    evaluate_clip_transform, format_timecode, ActiveWorkspace, AiProviderKind, AspectRatio,
    PerformanceMode, WatermarkPosition,
};
use crate::offline_models::{
    format_bytes_human, OfflineModelCategory, OfflineModelStatus, OFFLINE_MODEL_CATALOG,
};
use crate::theme::{
    inset_panel_frame, parse_hex_color, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE,
    ELECTRIC_LIME, ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PANEL_SURFACE,
    PRO_CRIMSON, SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD, TRACK_OVERLAY_CYAN,
    TRACK_VFX_VIOLET,
};
use crate::ui_outro_builder::render_animated_overlay_on_canvas;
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
                    let lib_active =
                        state.show_inspector && state.right_dock_mode == RightDockMode::Library;
                    if tab_chip(ui, "FX & Outros", lib_active) {
                        if lib_active {
                            state.right_dock_mode = RightDockMode::Inspector;
                        } else {
                            state.show_inspector = true;
                            state.right_dock_mode = RightDockMode::Library;
                        }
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

        // Live Animated Title & Custom Channel Outro Overlays across T1..Tn
        let ph = state.playhead_ms;
        let seq_snap = state.project.active_seq();
        for ov in &seq_snap.text_overlays {
            if seq_snap.hidden_title_tracks.contains(&ov.track_index) {
                continue;
            }
            if ph >= ov.start_time_ms && ph <= ov.start_time_ms + ov.duration_ms {
                render_animated_overlay_on_canvas(ui.painter(), canvas_rect, ov, ph);
            }
        }

        // Live Multi-Layer Subtitles (Sub1..Subn) with position, plate opacity, outline & word-pop
        for cue in &seq_snap.subtitle_cues {
            if seq_snap.hidden_subtitle_tracks.contains(&cue.track_index) {
                continue;
            }
            if ph >= cue.start_ms && ph <= cue.end_ms {
                let raw_line = if cue.speaker.trim().is_empty() {
                    cue.text.clone()
                } else {
                    format!("{}: {}", cue.speaker.trim(), cue.text)
                };
                let line = if cue.word_pop {
                    let span = cue.end_ms.saturating_sub(cue.start_ms).max(1) as f32;
                    let frac = (ph.saturating_sub(cue.start_ms) as f32 / span).clamp(0.0, 1.0);
                    let words: Vec<&str> = raw_line.split_whitespace().collect();
                    let take = ((words.len() as f32) * (frac * 1.15).min(1.0))
                        .ceil()
                        .max(1.0) as usize;
                    words.into_iter().take(take).collect::<Vec<_>>().join(" ")
                } else {
                    raw_line
                };
                let sub_col = parse_hex_color(&cue.color_hex, CHALK_WHITE);
                let sz = (cue.font_size_px * (canvas_h / 720.0)).clamp(10.0, 34.0);
                let galley = ui
                    .painter()
                    .layout_no_wrap(line.clone(), FontId::proportional(sz), sub_col);
                // Stack secondary subtitle layers gently above Sub1 if multiple cues overlap
                let layer_lift = (cue.track_index as f32) * (sz + 14.0);
                let base_y = (canvas_rect.top() + canvas_h * cue.pos_y_norm.clamp(0.12, 0.95))
                    - layer_lift;
                let pos = Pos2::new(
                    canvas_rect.center().x,
                    base_y.clamp(canvas_rect.top() + 18.0, canvas_rect.bottom() - 16.0),
                );
                if cue.background_plate {
                    let r = Rect::from_center_size(pos, galley.size() + Vec2::new(16.0, 7.0));
                    let a = (cue.plate_opacity.clamp(0.0, 1.0) * 255.0).round() as u8;
                    ui.painter().rect_filled(
                        r,
                        CornerRadius::same(5),
                        Color32::from_rgba_unmultiplied(0, 0, 0, a),
                    );
                }
                let origin = Pos2::new(
                    pos.x - galley.size().x * 0.5,
                    pos.y - galley.size().y * 0.5,
                );
                if cue.outline_enabled {
                    let shadow = ui.painter().layout_no_wrap(
                        line,
                        FontId::proportional(sz),
                        Color32::from_rgba_unmultiplied(0, 0, 0, 220),
                    );
                    ui.painter()
                        .galley(Pos2::new(origin.x + 1.5, origin.y + 1.5), shadow, Color32::BLACK);
                }
                ui.painter().galley(origin, galley, sub_col);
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

/// Legacy Project Manager modal retained for fallback; primary launch uses full-screen `ui_welcome`.
#[allow(dead_code)]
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
                .small_button(RichText::new("⚙ API Keys").color(ELECTRIC_LIME))
                .clicked()
            {
                state.settings_tab = SettingsTab::CloudAiKeys;
                state.show_settings_modal = true;
            }
            if ui
                .small_button(RichText::new("⬇ Offline Models").color(TRACK_OVERLAY_CYAN))
                .clicked()
            {
                state.settings_tab = SettingsTab::OfflineModels;
                state.show_settings_modal = true;
            }
        });
    });
}

/// Unified 3-Tab Settings Modal:
/// 1) Hardware & GPU Acceleration
/// 2) Cloud AI API Keys (Gemini, OpenAI, Claude, DeepSeek, ElevenLabs)
/// 3) Offline AI Models Manager (Download Whisper GGML & GGUF LLMs with progress/cancel/delete)
pub fn render_settings_modal(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    ffmpeg: &FfmpegService,
) {
    if !state.show_settings_modal {
        return;
    }
    let mut open = state.show_settings_modal;
    egui::Window::new("LumaCut Studio — Hardware, AI API Keys & Offline Models")
        .open(&mut open)
        .collapsible(false)
        .resizable(true)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .default_size(Vec2::new(660.0, 560.0))
        .min_size(Vec2::new(560.0, 440.0))
        .show(ctx, |ui| {
            // Top 3-Tab Switcher
            ui.horizontal_wrapped(|ui| {
                if tab_chip(
                    ui,
                    "⚡ Hardware & GPU",
                    state.settings_tab == SettingsTab::Hardware,
                ) {
                    state.settings_tab = SettingsTab::Hardware;
                }
                if tab_chip(
                    ui,
                    "✦ Cloud AI API Keys",
                    state.settings_tab == SettingsTab::CloudAiKeys,
                ) {
                    state.settings_tab = SettingsTab::CloudAiKeys;
                }
                let offline_lbl = format!(
                    "⬇ Offline AI Models ({})",
                    state.offline_models.downloaded_count()
                );
                if tab_chip(
                    ui,
                    &offline_lbl,
                    state.settings_tab == SettingsTab::OfflineModels,
                ) {
                    state.settings_tab = SettingsTab::OfflineModels;
                }
            });
            ui.add_space(6.0);
            ui.separator();
            ui.add_space(8.0);

            egui::ScrollArea::vertical()
                .id_salt("settings_modal_body")
                .max_height(430.0)
                .show(ui, |ui| match state.settings_tab {
                    SettingsTab::Hardware => {
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(
                                RichText::new("Windows GPU Hardware Decoding (libmpv)")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(12.0),
                            );
                            ui.add_space(4.0);
                            for profile in HwAccelProfile::ALL {
                                if tab_chip(
                                    ui,
                                    profile.label(),
                                    state.settings.hw_accel_profile == profile,
                                ) {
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
                        });
                        ui.add_space(8.0);
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(
                                RichText::new("Adaptive Performance & Autosave")
                                    .strong()
                                    .color(CHALK_WHITE)
                                    .size(12.0),
                            );
                            ui.add_space(4.0);
                            ui.horizontal_wrapped(|ui| {
                                for mode in PerformanceMode::ALL {
                                    if tab_chip(
                                        ui,
                                        mode.label(),
                                        state.settings.performance_mode == mode,
                                    ) {
                                        state.set_performance_mode(mode);
                                    }
                                }
                            });
                            ui.add_space(4.0);
                            ui.checkbox(
                                &mut state.settings.use_proxies_for_preview,
                                "Use 720p Proxies for smooth 4K timeline playback",
                            );
                            ui.checkbox(
                                &mut state.settings.hw_encode_enabled,
                                "GPU Hardware Export Encoding (NVENC / AMF / QSV with CPU fallback)",
                            );
                            ui.checkbox(
                                &mut state.settings.autosave_enabled,
                                "Automatic 45s Crash-Recovery Autosave Snapshots",
                            );
                        });
                    }
                    SettingsTab::CloudAiKeys => {
                        ui.label(
                            RichText::new("Bring Your Own API Keys (Stored Locally — Media Never Leaves Your PC)")
                                .color(SILVER_MUTED)
                                .size(11.0),
                        );
                        ui.add_space(6.0);

                        inset_panel_frame().show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Active AI Provider:")
                                        .strong()
                                        .color(ELECTRIC_LIME)
                                        .size(11.5),
                                );
                                egui::ComboBox::from_id_salt("ai_provider_combo")
                                    .selected_text(state.settings.ai_config.preferred_provider.label())
                                    .show_ui(ui, |ui| {
                                        for kind in AiProviderKind::ALL {
                                            ui.selectable_value(
                                                &mut state.settings.ai_config.preferred_provider,
                                                kind,
                                                kind.label(),
                                            );
                                        }
                                    });
                            });
                        });
                        ui.add_space(6.0);

                        // 1. Google Gemini
                        ai_key_card(
                            ui,
                            "Google Gemini",
                            "Recommended for fast multimodal & editing plans (gemini-2.5-flash)",
                            ELECTRIC_LIME,
                            &mut state.settings.ai_config.gemini_api_key,
                            &mut state.settings.ai_config.gemini_model,
                            &["gemini-2.5-flash", "gemini-2.5-pro", "gemini-2.0-flash"],
                        );
                        ui.add_space(5.0);

                        // 2. OpenAI
                        ai_key_card(
                            ui,
                            "OpenAI",
                            "GPT-4o / GPT-4.1 models for creative script & timeline edits",
                            TRACK_AUDIO_EMERALD,
                            &mut state.settings.ai_config.openai_api_key,
                            &mut state.settings.ai_config.openai_model,
                            &["gpt-4o-mini", "gpt-4o", "gpt-4.1-mini"],
                        );
                        ui.add_space(5.0);

                        // 3. Anthropic Claude
                        ai_key_card(
                            ui,
                            "Anthropic Claude",
                            "Claude 3.5 / 3.7 Sonnet for nuanced narrative & color direction",
                            TRACK_VFX_VIOLET,
                            &mut state.settings.ai_config.claude_api_key,
                            &mut state.settings.ai_config.claude_model,
                            &[
                                "claude-3-5-sonnet-latest",
                                "claude-3-5-haiku-latest",
                                "claude-3-7-sonnet-latest",
                            ],
                        );
                        ui.add_space(5.0);

                        // 4. DeepSeek
                        ai_key_card(
                            ui,
                            "DeepSeek",
                            "DeepSeek Chat / Reasoner OpenAI-compatible cloud models",
                            TRACK_OVERLAY_CYAN,
                            &mut state.settings.ai_config.deepseek_api_key,
                            &mut state.settings.ai_config.deepseek_model,
                            &["deepseek-chat", "deepseek-reasoner"],
                        );
                        ui.add_space(5.0);

                        // 5. ElevenLabs (Optional Voiceover / TTS)
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(
                                RichText::new("ElevenLabs Voice & Dubbing (Optional)")
                                    .strong()
                                    .color(CHALK_WHITE)
                                    .size(11.5),
                            );
                            ui.horizontal(|ui| {
                                ui.label(RichText::new("API Key:").color(SILVER_MUTED).size(10.5));
                                ui.add(
                                    egui::TextEdit::singleline(
                                        &mut state.settings.ai_config.elevenlabs_api_key,
                                    )
                                    .password(true)
                                    .desired_width(ui.available_width())
                                    .hint_text("sk_..."),
                                );
                            });
                        });
                    }
                    SettingsTab::OfflineModels => {
                        let models_dir = state.models_dir();
                        inset_panel_frame().show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Offline Model Storage Folder:")
                                        .strong()
                                        .color(CHALK_WHITE)
                                        .size(11.0),
                                );
                                ui.with_layout(
                                    egui::Layout::right_to_left(egui::Align::Center),
                                    |ui| {
                                        if ui.small_button("Rescan").clicked() {
                                            state.offline_models.scan_disk(&models_dir);
                                        }
                                        if ui.small_button("Choose Folder…").clicked() {
                                            if let Some(dir) = rfd::FileDialog::new().pick_folder() {
                                                state.settings.ai_config.offline_models_dir =
                                                    dir.to_string_lossy().to_string();
                                                state.offline_models.scan_disk(&dir);
                                                state.persist_settings();
                                            }
                                        }
                                    },
                                );
                            });
                            ui.label(
                                RichText::new(models_dir.to_string_lossy().to_string())
                                    .monospace()
                                    .color(SILVER_MUTED)
                                    .size(10.0),
                            );
                            ui.add_space(4.0);
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Local LLM Endpoint (Ollama / llama-server):")
                                        .color(SILVER_MUTED)
                                        .size(10.5),
                                );
                                ui.add(
                                    egui::TextEdit::singleline(
                                        &mut state.settings.ai_config.local_llm_endpoint,
                                    )
                                    .desired_width(ui.available_width()),
                                );
                            });
                        });

                        ui.add_space(8.0);

                        for cat in [
                            OfflineModelCategory::SpeechWhisper,
                            OfflineModelCategory::LocalLlmGguf,
                        ] {
                            ui.label(
                                RichText::new(cat.label())
                                    .strong()
                                    .color(if cat == OfflineModelCategory::SpeechWhisper {
                                        TRACK_OVERLAY_CYAN
                                    } else {
                                        ELECTRIC_LIME
                                    })
                                    .size(12.0),
                            );
                            ui.add_space(4.0);

                            for spec in OFFLINE_MODEL_CATALOG.iter().filter(|m| m.category == cat) {
                                let st = state.offline_models.status(spec.id);
                                let is_selected = match cat {
                                    OfflineModelCategory::SpeechWhisper => {
                                        state.settings.ai_config.selected_offline_whisper_id
                                            == spec.id
                                    }
                                    OfflineModelCategory::LocalLlmGguf => {
                                        state.settings.ai_config.selected_offline_llm_id == spec.id
                                    }
                                };

                                inset_panel_frame().show(ui, |ui| {
                                    ui.horizontal(|ui| {
                                        ui.label(
                                            RichText::new(spec.name)
                                                .strong()
                                                .color(CHALK_WHITE)
                                                .size(11.5),
                                        );
                                        pill_badge(ui, spec.size_label, SILVER_MUTED, ELEVATED_CTRL);
                                        if is_selected {
                                            pill_badge(ui, "ACTIVE", ELECTRIC_LIME, ELEVATED_CTRL);
                                        }
                                        ui.with_layout(
                                            egui::Layout::right_to_left(egui::Align::Center),
                                            |ui| match &st {
                                                OfflineModelStatus::NotDownloaded
                                                | OfflineModelStatus::Failed(_) => {
                                                    if ui
                                                        .add(
                                                            egui::Button::new(
                                                                RichText::new("⬇ Download")
                                                                    .strong()
                                                                    .color(ON_LIME)
                                                                    .size(10.5),
                                                            )
                                                            .fill(ELECTRIC_LIME),
                                                        )
                                                        .clicked()
                                                    {
                                                        state.offline_models.start_download(
                                                            spec.id,
                                                            models_dir.clone(),
                                                            ffmpeg.sender(),
                                                        );
                                                    }
                                                }
                                                OfflineModelStatus::Downloading { .. } => {
                                                    if ui
                                                        .add(
                                                            egui::Button::new(
                                                                RichText::new("Cancel")
                                                                    .color(CHALK_WHITE)
                                                                    .size(10.5),
                                                            )
                                                            .fill(PRO_CRIMSON),
                                                        )
                                                        .clicked()
                                                    {
                                                        state.offline_models.cancel_download(spec.id);
                                                    }
                                                }
                                                OfflineModelStatus::Downloaded { .. } => {
                                                    if ui
                                                        .small_button(
                                                            RichText::new("Delete")
                                                                .color(ERROR_CRIMSON),
                                                        )
                                                        .clicked()
                                                    {
                                                        state
                                                            .offline_models
                                                            .delete_model(spec.id, &models_dir);
                                                    }
                                                    if !is_selected
                                                        && ui
                                                            .small_button(
                                                                RichText::new("Use Model")
                                                                    .color(ELECTRIC_LIME),
                                                            )
                                                            .clicked()
                                                    {
                                                        match cat {
                                                            OfflineModelCategory::SpeechWhisper => {
                                                                state
                                                                    .settings
                                                                    .ai_config
                                                                    .selected_offline_whisper_id =
                                                                    spec.id.to_string();
                                                            }
                                                            OfflineModelCategory::LocalLlmGguf => {
                                                                state
                                                                    .settings
                                                                    .ai_config
                                                                    .selected_offline_llm_id =
                                                                    spec.id.to_string();
                                                            }
                                                        }
                                                        state.persist_settings();
                                                    }
                                                }
                                            },
                                        );
                                    });
                                    ui.label(
                                        RichText::new(spec.description)
                                            .color(SILVER_MUTED)
                                            .size(10.0),
                                    );
                                    match &st {
                                        OfflineModelStatus::Downloading {
                                            downloaded_bytes,
                                            total_bytes,
                                        } => {
                                            let frac = (*downloaded_bytes as f32
                                                / (*total_bytes).max(1) as f32)
                                                .clamp(0.0, 1.0);
                                            ui.add_space(3.0);
                                            ui.add(
                                                egui::ProgressBar::new(frac)
                                                    .text(format!(
                                                        "{} / {} ({:.0}%)",
                                                        format_bytes_human(*downloaded_bytes),
                                                        format_bytes_human(*total_bytes),
                                                        frac * 100.0
                                                    ))
                                                    .animate(true),
                                            );
                                        }
                                        OfflineModelStatus::Downloaded { size_bytes, .. } => {
                                            ui.label(
                                                RichText::new(format!(
                                                    "✓ Installed locally ({})",
                                                    format_bytes_human(*size_bytes)
                                                ))
                                                .color(TRACK_AUDIO_EMERALD)
                                                .size(10.0),
                                            );
                                        }
                                        OfflineModelStatus::Failed(err) => {
                                            ui.label(
                                                RichText::new(format!("Error: {err}"))
                                                    .color(ERROR_CRIMSON)
                                                    .size(10.0),
                                            );
                                        }
                                        OfflineModelStatus::NotDownloaded => {}
                                    }
                                });
                                ui.add_space(4.0);
                            }
                            ui.add_space(6.0);
                        }
                    }
                });

            ui.add_space(8.0);
            ui.separator();
            ui.add_space(6.0);
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("API keys and downloaded models are stored locally on your machine.")
                        .color(SLATE_DIM)
                        .size(10.0),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("Save All Preferences")
                                    .strong()
                                    .color(ON_LIME),
                            )
                            .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        state.persist_settings();
                        state.status_banner =
                            "Saved hardware, Cloud AI keys & Offline model preferences".to_string();
                    }
                });
            });
        });
    state.show_settings_modal = open;
}

fn ai_key_card(
    ui: &mut egui::Ui,
    title: &str,
    subtitle: &str,
    accent: Color32,
    key_buf: &mut String,
    model_buf: &mut String,
    preset_models: &[&str],
) {
    inset_panel_frame().show(ui, |ui| {
        ui.horizontal(|ui| {
            ui.label(RichText::new(title).strong().color(accent).size(11.5));
            let has_key = !key_buf.trim().is_empty();
            pill_badge(
                ui,
                if has_key { "Configured" } else { "Not Set" },
                if has_key {
                    TRACK_AUDIO_EMERALD
                } else {
                    SLATE_DIM
                },
                ELEVATED_CTRL,
            );
        });
        ui.label(RichText::new(subtitle).color(SLATE_DIM).size(9.5));
        ui.add_space(3.0);
        ui.horizontal(|ui| {
            ui.label(RichText::new("API Key:").color(SILVER_MUTED).size(10.5));
            ui.add(
                egui::TextEdit::singleline(key_buf)
                    .password(true)
                    .desired_width((ui.available_width() - 10.0).max(160.0))
                    .hint_text("Paste API key…"),
            );
        });
        ui.horizontal_wrapped(|ui| {
            ui.label(RichText::new("Model:").color(SILVER_MUTED).size(10.5));
            ui.add(egui::TextEdit::singleline(model_buf).desired_width(185.0));
            for m in preset_models {
                if ui.small_button(*m).clicked() {
                    *model_buf = (*m).to_string();
                }
            }
        });
    });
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

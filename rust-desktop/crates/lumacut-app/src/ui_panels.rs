use crate::ai_assistant::{
    resolve_effective_captions_engine, AiCaptionStylePreset, AI_CAPTION_LANGUAGES,
};
use crate::catalog::{find_effect, find_transition};
use crate::editor_state::{AiStudioTab, LibraryTab, LumaCutState, RightDockMode, SettingsTab};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    build_title_preset_overlay, evaluate_clip_transform, format_timecode, ActiveWorkspace,
    AiCaptionsEngine, AiProviderKind, AspectRatio, PerformanceMode, WatermarkPosition,
    TITLE_PRESET_LABELS,
};
use crate::offline_models::{
    detect_whisper_cli_binary, find_model_spec, format_bytes_human, OfflineModelCategory,
    OfflineModelStatus, OFFLINE_MODEL_CATALOG,
};
use crate::subtitles::{evaluate_subtitle_anim, format_srt, parse_subtitles};
use crate::theme::{
    inset_panel_frame, parse_hex_color, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE,
    ELECTRIC_LIME, ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PANEL_SURFACE,
    PRO_CRIMSON, SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD, TRACK_OVERLAY_CYAN,
    TRACK_SUBTITLE_TEAL, TRACK_TITLE_AMBER, TRACK_VFX_VIOLET,
};
use crate::ui_outro_builder::{
    render_animated_overlay_on_canvas, render_standalone_logo_on_canvas,
};
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use eframe::egui_glow;
use lumacut_mpv::{HwAccelProfile, MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

fn telemetry_badge_colors(t: &MpvTelemetry) -> (Color32, Color32) {
    if t.recent_drops >= 2 || t.dropped_frames > 10 {
        (
            ERROR_CRIMSON,
            Color32::from_rgba_unmultiplied(0xEF, 0x44, 0x44, 28),
        )
    } else if t.preview_scale < 0.99 || t.fx_light_mode || t.active_hwdec == "no" {
        (
            TRACK_TITLE_AMBER,
            Color32::from_rgba_unmultiplied(0xF5, 0x9E, 0x0B, 28),
        )
    } else {
        (
            TRACK_AUDIO_EMERALD,
            Color32::from_rgba_unmultiplied(0x2D, 0x9A, 0x6F, 28),
        )
    }
}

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
                // Left: Projects Hub + Compact File Menu + Primary Dock Toggles
                if ui
                    .add(
                        egui::Button::new(RichText::new("⌂ Projects").color(CHALK_WHITE).size(11.5))
                            .fill(ELEVATED_CTRL),
                    )
                    .clicked()
                {
                    state.show_welcome_hub = !state.show_welcome_hub;
                }

                ui.menu_button(RichText::new("File ▾").color(SILVER_MUTED).size(11.5), |ui| {
                    if ui.button("Open Project…").clicked() {
                        ui.close_menu();
                        if let Some(p) = rfd::FileDialog::new()
                            .add_filter("LumaCut Project", &["lumacut", "json"])
                            .pick_file()
                        {
                            state.open_project_file(p);
                        }
                    }
                    if ui.button("Save Project").clicked() {
                        ui.close_menu();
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
                    if ui.button("Save Project As…").clicked() {
                        ui.close_menu();
                        if let Some(p) = rfd::FileDialog::new()
                            .set_file_name(format!("{}.lumacut.json", state.project.title))
                            .add_filter("LumaCut Project", &["json", "lumacut"])
                            .save_file()
                        {
                            state.save_project_to(p);
                        }
                    }
                });

                ui.separator();

                let narrow_screen = ui.ctx().screen_rect().width() < 1520.0;
                if state.active_workspace == ActiveWorkspace::Edit {
                    if tab_chip(ui, "Media", state.show_media_pool) {
                        state.show_media_pool = !state.show_media_pool;
                    }
                    let lib_active =
                        state.show_inspector && state.right_dock_mode == RightDockMode::Library;
                    if tab_chip(ui, "Library", lib_active) {
                        if lib_active {
                            state.right_dock_mode = RightDockMode::Inspector;
                        } else {
                            state.show_inspector = true;
                            state.right_dock_mode = RightDockMode::Library;
                            if narrow_screen {
                                state.show_ai_drawer = false;
                            }
                        }
                    }
                }

                if tab_chip(ui, "✦ AI", state.show_ai_drawer) {
                    state.show_ai_drawer = !state.show_ai_drawer;
                    if state.show_ai_drawer && narrow_screen {
                        state.show_inspector = false;
                    }
                }

                ui.separator();

                // Center-Left: Project Title & Compact Hardware/FFmpeg Telemetry Badge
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
                    let (badge_txt, fg, bg) = if let Some(t) = mpv_telemetry {
                        let (fg, bg) = telemetry_badge_colors(t);
                        (t.timing_badge(), fg, bg)
                    } else {
                        (
                            "GPU libmpv".to_string(),
                            TRACK_OVERLAY_CYAN,
                            Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 24),
                        )
                    };
                    let tip = if let Some(t) = mpv_telemetry {
                        t.tooltip_summary(src, state.settings.hw_accel_profile.label(), ffmpeg_label)
                    } else {
                        format!("Loaded: {src}\nFFmpeg: {ffmpeg_label}")
                    };
                    pill_badge(ui, &badge_txt, fg, bg).on_hover_text(tip);
                } else {
                    pill_badge(
                        ui,
                        "libmpv Missing",
                        ERROR_CRIMSON,
                        Color32::from_rgba_unmultiplied(0xEF, 0x44, 0x44, 26),
                    )
                    .on_hover_text(format!("FFmpeg: {ffmpeg_label}"));
                }

                if !state.proxy_generating.is_empty() {
                    pill_badge(
                        ui,
                        &format!("Proxying ({})…", state.proxy_generating.len()),
                        ELECTRIC_LIME,
                        ELEVATED_CTRL,
                    );
                }

                // Right: Performance Profile, Mixer, Inspector, Quick Deliver
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    let export_btn = egui::Button::new(
                        RichText::new("Deliver")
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
                            if state.show_inspector && narrow_screen {
                                state.show_ai_drawer = false;
                            }
                        }
                        if tab_chip(ui, "Mixer", state.show_inline_mixer) {
                            state.show_inline_mixer = !state.show_inline_mixer;
                        }
                    }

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
                    let (fg, bg) = telemetry_badge_colors(t);
                    let scale_pct = (t.preview_scale.clamp(0.5, 1.0) * 100.0).round() as u32;
                    let tip = format!(
                        "Decoder: {} ({})\nFPS: {:.1}  |  Bitrate: {:.1} Mbps\nRender pass: {:.2} ms  |  UI frame: {:.1} ms\nDropped frames: {} (recent: {})\nPreview scale: {scale_pct}%  |  Proxy: {}  |  FX: {}",
                        if t.active_hwdec.is_empty() {
                            "standby"
                        } else {
                            &t.active_hwdec
                        },
                        state.settings.hw_accel_profile.label(),
                        t.estimated_fps,
                        t.video_bitrate_mbps,
                        t.render_ms,
                        t.ui_frame_ms,
                        t.dropped_frames.max(0),
                        t.recent_drops.max(0),
                        if t.using_proxy { "720p Active" } else { "Master" },
                        if t.fx_light_mode {
                            "Light (Playing)"
                        } else {
                            "Full (WYSIWYG)"
                        },
                    );
                    pill_badge(ui, &t.timing_badge(), fg, bg).on_hover_text(tip);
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
        let clip_w = ui.clip_rect().width().max(80.0);
        let avail = ui.available_size();
        let stage_w = avail.x.min(clip_w).max(80.0);
        let stage_area_h = (avail.y - transport_h).max(110.0);
        let (outer_rect, _) =
            ui.allocate_exact_size(Vec2::new(stage_w, stage_area_h), egui::Sense::hover());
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
            let clipped_rect = video_rect
                .intersect(canvas_rect)
                .intersect(outer_rect)
                .intersect(ui.clip_rect());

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

        // Pre-resolve cached GPU logo textures for active Outro overlays & Standalone Logo
        let ph = state.playhead_ms;
        let overlay_logo_paths: Vec<Option<String>> = state
            .project
            .active_seq()
            .text_overlays
            .iter()
            .map(|ov| ov.outro.as_ref().and_then(|c| c.logo_path.clone()))
            .collect();
        let overlay_logo_texes: Vec<Option<egui::TextureId>> = overlay_logo_paths
            .iter()
            .map(|p| {
                p.as_deref()
                    .and_then(|path| state.thumbnails.get_cached_by_source(ui.ctx(), path))
            })
            .collect();
        let standalone_logo_tex = state
            .project
            .logo_overlay
            .logo_path
            .clone()
            .and_then(|path| state.thumbnails.get_cached_by_source(ui.ctx(), &path));

        // Live Animated Title & Custom Channel Outro Overlays across T1..Tn
        let seq_snap = state.project.active_seq();
        for (oi, ov) in seq_snap.text_overlays.iter().enumerate() {
            if seq_snap.hidden_title_tracks.contains(&ov.track_index) {
                continue;
            }
            if ph >= ov.start_time_ms && ph <= ov.start_time_ms + ov.duration_ms {
                let ltex = overlay_logo_texes.get(oi).copied().flatten();
                render_animated_overlay_on_canvas(ui.painter(), canvas_rect, ov, ph, ltex);
            }
        }

        // Live Multi-Layer Subtitles (Sub1..Subn) with 16-preset Keyframe Animations, position, plate opacity & outline
        for cue in &seq_snap.subtitle_cues {
            if seq_snap.hidden_subtitle_tracks.contains(&cue.track_index) {
                continue;
            }
            if ph >= cue.start_ms && ph <= cue.end_ms {
                let anim = evaluate_subtitle_anim(cue, ph, canvas_rect.width(), canvas_h);
                if anim.alpha <= 0.02 {
                    continue;
                }
                let raw_line = if cue.speaker.trim().is_empty() {
                    cue.text.clone()
                } else {
                    format!("{}: {}", cue.speaker.trim(), cue.text)
                };
                let mut line = if cue.word_pop {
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
                if anim.reveal_fraction < 0.999 {
                    let chars: Vec<char> = line.chars().collect();
                    let take = ((chars.len() as f32) * anim.reveal_fraction).ceil().max(1.0) as usize;
                    line = chars.into_iter().take(take).collect();
                }
                let base_col = parse_hex_color(&cue.color_hex, CHALK_WHITE);
                let sub_col = Color32::from_rgba_unmultiplied(
                    base_col.r(),
                    base_col.g(),
                    base_col.b(),
                    (base_col.a() as f32 * anim.alpha).round() as u8,
                );
                let anim_scale = ((anim.scale_x + anim.scale_y) * 0.5).clamp(0.25, 2.5);
                let sz = (cue.font_size_px.clamp(6.0, 120.0) * (canvas_h / 720.0) * anim_scale)
                    .clamp(4.0, 130.0);
                let galley = ui
                    .painter()
                    .layout_no_wrap(line.clone(), FontId::proportional(sz), sub_col);
                // Stack secondary subtitle layers gently above Sub1 if multiple cues overlap
                let layer_lift = (cue.track_index as f32) * (sz + (sz * 0.45).clamp(6.0, 20.0));
                let base_y = (canvas_rect.top() + canvas_h * cue.pos_y_norm.clamp(0.12, 0.95))
                    - layer_lift
                    + anim.offset_y_px;
                let pos = Pos2::new(
                    (canvas_rect.center().x + anim.offset_x_px)
                        .clamp(canvas_rect.left() + 16.0, canvas_rect.right() - 16.0),
                    base_y.clamp(canvas_rect.top() + 12.0, canvas_rect.bottom() - 10.0),
                );
                if cue.background_plate {
                    let pad_x = (sz * 0.55).clamp(4.0, 26.0);
                    let pad_y = (sz * 0.25).clamp(2.0, 14.0);
                    let r = Rect::from_center_size(pos, galley.size() + Vec2::new(pad_x, pad_y));
                    let a = (cue.plate_opacity.clamp(0.0, 1.0) * anim.alpha * 255.0).round() as u8;
                    ui.painter().rect_filled(
                        r,
                        CornerRadius::same((sz * 0.18).clamp(2.0, 10.0).round() as u8),
                        Color32::from_rgba_unmultiplied(0, 0, 0, a),
                    );
                }
                let origin = Pos2::new(
                    pos.x - galley.size().x * 0.5,
                    pos.y - galley.size().y * 0.5,
                );
                if anim.glitch_shift_px > 0.3 {
                    let g_cyan = ui.painter().layout_no_wrap(
                        line.clone(),
                        FontId::proportional(sz),
                        Color32::from_rgba_unmultiplied(0, 229, 255, (150.0 * anim.alpha).round() as u8),
                    );
                    let g_mag = ui.painter().layout_no_wrap(
                        line.clone(),
                        FontId::proportional(sz),
                        Color32::from_rgba_unmultiplied(255, 0, 110, (150.0 * anim.alpha).round() as u8),
                    );
                    ui.painter().galley(
                        Pos2::new(origin.x - anim.glitch_shift_px, origin.y),
                        g_cyan,
                        Color32::WHITE,
                    );
                    ui.painter().galley(
                        Pos2::new(origin.x + anim.glitch_shift_px, origin.y),
                        g_mag,
                        Color32::WHITE,
                    );
                }
                if cue.outline_enabled {
                    let shadow_off = (sz * 0.06).clamp(0.6, 3.0);
                    let shadow = ui.painter().layout_no_wrap(
                        line,
                        FontId::proportional(sz),
                        Color32::from_rgba_unmultiplied(0, 0, 0, (220.0 * anim.alpha).round() as u8),
                    );
                    ui.painter().galley(
                        Pos2::new(origin.x + shadow_off, origin.y + shadow_off),
                        shadow,
                        Color32::BLACK,
                    );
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

        // Standalone Persistent Channel Logo Overlay Preview
        if state.project.logo_overlay.enabled {
            render_standalone_logo_on_canvas(
                ui.painter(),
                canvas_rect,
                &state.project.logo_overlay,
                standalone_logo_tex,
                ph,
            );
        }

        // Live Monitor Transition Overlay: hover audition OR active timeline opening/seam transition
        let mut live_preview_banner: Option<String> = None;
        if let Some(ref tr_id) = state.preview_transition_id {
            ui.ctx().request_repaint();
            let tr_name = find_transition(Some(tr_id.as_str()))
                .map(|t| t.name)
                .unwrap_or("Transition");
            let tr_cat = find_transition(Some(tr_id.as_str()))
                .map(|t| t.category)
                .unwrap_or("Fade");
            let t_sec = ui.input(|i| i.time);
            let p = ((t_sec % 1.6) / 1.6) as f32;
            let p_smooth = p * p * (3.0 - 2.0 * p);
            render_transition_effect_overlay(
                &ui.painter_at(canvas_rect),
                canvas_rect,
                tr_id,
                tr_cat,
                p_smooth,
                false,
            );
            live_preview_banner = Some(format!("LIVE PREVIEW • Transition: {tr_name}"));
        } else if let Some(win) = state.project.active_seq().active_transition_at(ph) {
            if state.is_playing {
                ui.ctx().request_repaint();
            }
            let tr_name = find_transition(Some(win.transition_id.as_str()))
                .map(|t| t.name)
                .unwrap_or("Transition");
            let tr_cat = find_transition(Some(win.transition_id.as_str()))
                .map(|t| t.category)
                .unwrap_or("Fade");
            render_transition_effect_overlay(
                &ui.painter_at(canvas_rect),
                canvas_rect,
                &win.transition_id,
                tr_cat,
                win.eased_progress,
                win.is_opening,
            );
            let kind_lbl = if win.is_opening {
                "IN"
            } else if win.from_incoming_override {
                "IN→CUT"
            } else {
                "TR"
            };
            live_preview_banner = Some(format!(
                "{kind_lbl} • {tr_name} ({:.0}% • {})",
                win.eased_progress * 100.0,
                win.easing.label()
            ));
        }

        if let Some(preset_idx) = state.preview_title_preset {
            ui.ctx().request_repaint();
            let t_sec = ui.input(|i| i.time);
            let demo_ov = build_title_preset_overlay(preset_idx, 0, 0);
            let demo_dur = demo_ov.duration_ms.max(1_600);
            let demo_ph = ((t_sec * 1000.0) as u64) % demo_dur;
            render_animated_overlay_on_canvas(&ui.painter_at(canvas_rect), canvas_rect, &demo_ov, demo_ph, None);
            let preset_name = TITLE_PRESET_LABELS
                .get(preset_idx)
                .map(|(n, _)| *n)
                .unwrap_or("Title Preset");
            live_preview_banner = Some(format!("LIVE PREVIEW • Title: {preset_name}"));
        }

        if let Some(ref fx_id) = state.preview_effect_id {
            let fx_name = find_effect(Some(fx_id.as_str()))
                .map(|f| f.name)
                .unwrap_or("Effect");
            live_preview_banner = Some(format!("LIVE PREVIEW • Effect: {fx_name}"));
        }

        if let Some(banner_text) = live_preview_banner {
            let p = ui.painter_at(canvas_rect);
            let g = p.layout_no_wrap(banner_text, FontId::proportional(11.0), ON_LIME);
            let badge_rect = Rect::from_center_size(
                Pos2::new(canvas_rect.center().x, canvas_rect.top() + 18.0),
                g.size() + Vec2::new(18.0, 8.0),
            );
            p.rect_filled(badge_rect, CornerRadius::same(10), ELECTRIC_LIME);
            p.galley(
                Pos2::new(
                    badge_rect.center().x - g.size().x * 0.5,
                    badge_rect.center().y - g.size().y * 0.5,
                ),
                g,
                ON_LIME,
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

/// Slide-over LumaCut AI Studio Panel:
/// Tab 1: AI Creative Assistant (Local FFmpeg + Cloud/Offline BYOK LLMs)
/// Tab 2: AI Subtitles & Captions (Auto-Transcribe, Script->Timed Captions, Style Presets, AI Translate, Live Editor & SRT)
pub fn render_ai_assistant_drawer(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("✦ LumaCut AI Studio")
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

        ui.add_space(4.0);
        // 2-Tab AI Studio Switcher: Assistant | Subtitles & Captions
        ui.horizontal(|ui| {
            let sub_count = state.project.active_seq().subtitle_cues.len();
            let sub_label = if sub_count > 0 {
                format!("💬 Subtitles & Captions ({sub_count})")
            } else {
                "💬 Subtitles & Captions".to_string()
            };
            for (tab, lbl) in [
                (AiStudioTab::Assistant, "✦ Assistant".to_string()),
                (AiStudioTab::Subtitles, sub_label),
            ] {
                let active = state.ai_studio_tab == tab;
                let btn = egui::Button::new(
                    RichText::new(lbl)
                        .size(11.0)
                        .strong()
                        .color(if active { ON_LIME } else { CHALK_WHITE }),
                )
                .fill(if active { ELECTRIC_LIME } else { ELEVATED_CTRL })
                .corner_radius(CornerRadius::same(5));
                if ui.add(btn).clicked() {
                    state.ai_studio_tab = tab;
                }
            }
        });
        ui.add_space(4.0);
        ui.separator();
        ui.add_space(4.0);

        match state.ai_studio_tab {
            AiStudioTab::Assistant => render_ai_assistant_tab(ui, state, ffmpeg),
            AiStudioTab::Subtitles => render_ai_subtitles_tab(ui, state, ffmpeg),
        }
    });
}

fn render_ai_assistant_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    // Inline Assistant AI Model Selector
    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(5))
        .inner_margin(egui::Margin::symmetric(7, 5))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Assistant Model:")
                        .strong()
                        .color(SILVER_MUTED)
                        .size(10.5),
                );
                let prev = state.settings.ai_config.assistant_provider;
                egui::ComboBox::from_id_salt("ai_studio_assistant_provider")
                    .selected_text(state.settings.ai_config.assistant_provider.label())
                    .width((ui.available_width() - 8.0).max(120.0))
                    .show_ui(ui, |ui| {
                        for kind in AiProviderKind::ALL {
                            ui.selectable_value(
                                &mut state.settings.ai_config.assistant_provider,
                                kind,
                                kind.label(),
                            );
                        }
                    });
                if state.settings.ai_config.assistant_provider != prev {
                    state.persist_settings();
                }
            });
            ui.label(
                RichText::new(
                    "Non-destructive & undoable (Ctrl+Z). Combines your selected AI model with local timeline edits.",
                )
                .color(SLATE_DIM)
                .size(9.5),
            );
        });
    ui.add_space(6.0);

    // Quick One-Click AI Post-Production Actions
    ui.horizontal_wrapped(|ui| {
        if ui
            .add(
                egui::Button::new(
                    RichText::new("💬 AI Subtitles & Captions →")
                        .size(10.5)
                        .strong()
                        .color(TRACK_SUBTITLE_TEAL),
                )
                .fill(ELEVATED_CTRL)
                .stroke(Stroke::new(1.0_f32, TRACK_SUBTITLE_TEAL)),
            )
            .clicked()
        {
            state.ai_studio_tab = AiStudioTab::Subtitles;
        }
        let quick = [
            ("Cinematic Look", "Make this video cinematic with teal and orange grade"),
            ("Dark Thriller", "Give this footage a dark thriller look"),
            ("Detect Scenes", "Detect scene cuts in my active clip"),
            ("Remove Silences", "Detect silences and dead space for jump cuts"),
            ("Clean Audio", "Remove background noise and clean dialogue voice"),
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
        if ui.small_button("↶ Undo Last AI Edit").clicked() {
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
}

fn render_ai_subtitles_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    let models_dir = state.models_dir();
    let downloaded_whisper = state
        .offline_models
        .resolve_downloaded_whisper_model(&state.settings.ai_config.selected_offline_whisper_id);
    let has_whisper_model = downloaded_whisper.is_some();
    let has_whisper_cli = detect_whisper_cli_binary(&models_dir).is_some();
    let effective_engine = resolve_effective_captions_engine(
        &state.settings.ai_config,
        has_whisper_model,
        has_whisper_cli,
    );

    let (ready_badge, ready_color) = match effective_engine {
        AiCaptionsEngine::GeminiAudio => {
            if !state.settings.ai_config.gemini_api_key.trim().is_empty() {
                ("✓ Gemini Ready", ELECTRIC_LIME)
            } else {
                ("⚠ Gemini Key Missing", ERROR_CRIMSON)
            }
        }
        AiCaptionsEngine::OpenAiWhisper => {
            if !state.settings.ai_config.openai_api_key.trim().is_empty() {
                ("✓ OpenAI Ready", TRACK_OVERLAY_CYAN)
            } else {
                ("⚠ OpenAI Key Missing", ERROR_CRIMSON)
            }
        }
        AiCaptionsEngine::LocalWhisper => {
            if has_whisper_model && has_whisper_cli {
                ("✓ Local Whisper Ready", TRACK_SUBTITLE_TEAL)
            } else if !has_whisper_model {
                ("⚠ Download Whisper Model", TRACK_TITLE_AMBER)
            } else {
                ("⚠ whisper-cli.exe Missing", ERROR_CRIMSON)
            }
        }
        AiCaptionsEngine::FfmpegSpeechTiming | AiCaptionsEngine::Auto => {
            ("⚠ Add Gemini/OpenAI Key or Whisper", ERROR_CRIMSON)
        }
    };

    // Per-Feature Captions AI Engine & Model Selector Card
    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(5))
        .inner_margin(egui::Margin::symmetric(7, 6))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Captions Engine:")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(10.5),
                );
                let prev_engine = state.settings.ai_config.captions_engine;
                egui::ComboBox::from_id_salt("ai_sub_engine_combo")
                    .selected_text(state.settings.ai_config.captions_engine.label())
                    .width((ui.available_width() - 8.0).max(130.0))
                    .show_ui(ui, |ui| {
                        for eng in AiCaptionsEngine::USER_SELECTABLE {
                            ui.selectable_value(
                                &mut state.settings.ai_config.captions_engine,
                                eng,
                                eng.label(),
                            );
                        }
                    });
                if state.settings.ai_config.captions_engine != prev_engine {
                    state.persist_settings();
                }
            });

            // Model-level dropdown + live Fetch button matching the selected Captions engine
            ui.add_space(3.0);
            let fetch_busy = state.ai_models_fetching;
            match effective_engine {
                AiCaptionsEngine::GeminiAudio => {
                    let gemini_models = state.available_models_for(AiProviderKind::Gemini);
                    let mut trigger_fetch = false;
                    ui.horizontal(|ui| {
                        ui.label(RichText::new("Gemini Model:").size(10.0).color(SILVER_MUTED));
                        let prev = state.settings.ai_config.gemini_model.clone();
                        egui::ComboBox::from_id_salt("ai_sub_gemini_model")
                            .selected_text(&state.settings.ai_config.gemini_model)
                            .width((ui.available_width() - 62.0).max(105.0))
                            .show_ui(ui, |ui| {
                                for m in &gemini_models {
                                    ui.selectable_value(
                                        &mut state.settings.ai_config.gemini_model,
                                        m.clone(),
                                        m,
                                    );
                                }
                            });
                        if state.settings.ai_config.gemini_model != prev {
                            state.persist_settings();
                        }
                        if ui
                            .add_enabled(
                                !fetch_busy && !state.settings.ai_config.gemini_api_key.trim().is_empty(),
                                egui::Button::new(
                                    RichText::new(if fetch_busy { "…" } else { "↻ Fetch" })
                                        .size(9.5)
                                        .color(ELECTRIC_LIME),
                                )
                                .fill(ELEVATED_CTRL),
                            )
                            .on_hover_text("Fetch active models directly from Google Gemini API")
                            .clicked()
                        {
                            trigger_fetch = true;
                        }
                    });
                    if trigger_fetch {
                        state.trigger_fetch_provider_models(AiProviderKind::Gemini, ffmpeg);
                    }
                }
                AiCaptionsEngine::OpenAiWhisper => {
                    let stt_models = state.available_openai_stt_models();
                    let mut trigger_fetch = false;
                    ui.horizontal(|ui| {
                        ui.label(RichText::new("OpenAI STT:").size(10.0).color(SILVER_MUTED));
                        let prev = state.settings.ai_config.openai_transcribe_model.clone();
                        egui::ComboBox::from_id_salt("ai_sub_openai_model")
                            .selected_text(&state.settings.ai_config.openai_transcribe_model)
                            .width((ui.available_width() - 62.0).max(105.0))
                            .show_ui(ui, |ui| {
                                for m in &stt_models {
                                    ui.selectable_value(
                                        &mut state.settings.ai_config.openai_transcribe_model,
                                        m.clone(),
                                        m,
                                    );
                                }
                            });
                        if state.settings.ai_config.openai_transcribe_model != prev {
                            state.persist_settings();
                        }
                        if ui
                            .add_enabled(
                                !fetch_busy && !state.settings.ai_config.openai_api_key.trim().is_empty(),
                                egui::Button::new(
                                    RichText::new(if fetch_busy { "…" } else { "↻ Fetch" })
                                        .size(9.5)
                                        .color(TRACK_AUDIO_EMERALD),
                                )
                                .fill(ELEVATED_CTRL),
                            )
                            .on_hover_text("Fetch active models directly from OpenAI API")
                            .clicked()
                        {
                            trigger_fetch = true;
                        }
                    });
                    if trigger_fetch {
                        state.trigger_fetch_provider_models(AiProviderKind::OpenAi, ffmpeg);
                    }
                }
                AiCaptionsEngine::LocalWhisper => {
                    ui.horizontal(|ui| {
                        ui.label(RichText::new("Whisper Model:").size(10.0).color(SILVER_MUTED));
                        let cur_name = find_model_spec(
                            &state.settings.ai_config.selected_offline_whisper_id,
                        )
                        .map(|s| s.name)
                        .unwrap_or("Whisper Base (GGML)");
                        let prev = state.settings.ai_config.selected_offline_whisper_id.clone();
                        egui::ComboBox::from_id_salt("ai_sub_whisper_model")
                            .selected_text(cur_name)
                            .width((ui.available_width() - 8.0).max(120.0))
                            .show_ui(ui, |ui| {
                                for spec in OFFLINE_MODEL_CATALOG
                                    .iter()
                                    .filter(|m| m.category == OfflineModelCategory::SpeechWhisper)
                                {
                                    let installed = matches!(
                                        state.offline_models.status(spec.id),
                                        OfflineModelStatus::Downloaded { .. }
                                    );
                                    let lbl = if installed {
                                        format!("✓ {}", spec.name)
                                    } else {
                                        format!("{} (not downloaded)", spec.name)
                                    };
                                    ui.selectable_value(
                                        &mut state.settings.ai_config.selected_offline_whisper_id,
                                        spec.id.to_string(),
                                        lbl,
                                    );
                                }
                            });
                        if state.settings.ai_config.selected_offline_whisper_id != prev {
                            state.persist_settings();
                        }
                    });
                }
                AiCaptionsEngine::FfmpegSpeechTiming | AiCaptionsEngine::Auto => {}
            }

            if let Some((ok, msg)) = &state.ai_models_fetch_status {
                ui.add_space(2.0);
                ui.label(
                    RichText::new(msg)
                        .size(9.5)
                        .color(if *ok {
                            TRACK_AUDIO_EMERALD
                        } else {
                            ERROR_CRIMSON
                        }),
                );
            }

            ui.add_space(4.0);
            ui.horizontal_wrapped(|ui| {
                pill_badge(ui, ready_badge, ready_color, ELEVATED_CTRL);
                if ui
                    .small_button(RichText::new("⚙ API Keys").color(ELECTRIC_LIME))
                    .clicked()
                {
                    state.settings_tab = SettingsTab::CloudAiKeys;
                    state.show_settings_modal = true;
                }
                if ui
                    .small_button(RichText::new("⬇ Whisper").color(TRACK_OVERLAY_CYAN))
                    .clicked()
                {
                    state.settings_tab = SettingsTab::OfflineModels;
                    state.show_settings_modal = true;
                }
            });
        });

    ui.add_space(4.0);
    // Live Progress or Actionable Diagnostic Error Banner
    if let Some(ref err_text) = state.ai_sub_last_error.clone() {
        let mut fetch_err_provider: Option<AiProviderKind> = None;
        egui::Frame::new()
            .fill(Color32::from_rgb(0x2B, 0x16, 0x18))
            .stroke(Stroke::new(1.0_f32, ERROR_CRIMSON))
            .corner_radius(CornerRadius::same(5))
            .inner_margin(egui::Margin::symmetric(7, 5))
            .show(ui, |ui| {
                ui.label(
                    RichText::new(format!("⚠ {err_text}"))
                        .size(10.5)
                        .color(Color32::from_rgb(0xFF, 0xA8, 0xA8)),
                );
                ui.horizontal_wrapped(|ui| {
                    if matches!(
                        effective_engine,
                        AiCaptionsEngine::GeminiAudio | AiCaptionsEngine::OpenAiWhisper
                    ) {
                        let target_prov = if effective_engine == AiCaptionsEngine::GeminiAudio {
                            AiProviderKind::Gemini
                        } else {
                            AiProviderKind::OpenAi
                        };
                        if ui
                            .add_enabled(
                                !state.ai_models_fetching,
                                egui::Button::new(
                                    RichText::new("↻ Fetch Live Models")
                                        .size(10.0)
                                        .color(ELECTRIC_LIME),
                                )
                                .fill(ELEVATED_CTRL),
                            )
                            .clicked()
                        {
                            fetch_err_provider = Some(target_prov);
                        }
                    }
                    if ui
                        .small_button(RichText::new("Open API Keys").color(ELECTRIC_LIME))
                        .clicked()
                    {
                        state.settings_tab = SettingsTab::CloudAiKeys;
                        state.show_settings_modal = true;
                    }
                    if ui
                        .small_button(RichText::new("Open Offline Models").color(TRACK_OVERLAY_CYAN))
                        .clicked()
                    {
                        state.settings_tab = SettingsTab::OfflineModels;
                        state.show_settings_modal = true;
                    }
                    if ui.small_button("Dismiss").clicked() {
                        state.ai_sub_last_error = None;
                    }
                });
            });
        if let Some(prov) = fetch_err_provider {
            state.trigger_fetch_provider_models(prov, ffmpeg);
        }
    } else {
        egui::Frame::new()
            .fill(GRAPHITE_CANVAS)
            .stroke(Stroke::new(
                1.0_f32,
                if state.ai_sub_busy {
                    ELECTRIC_LIME
                } else {
                    BORDER_HAIRLINE
                },
            ))
            .corner_radius(CornerRadius::same(5))
            .inner_margin(egui::Margin::symmetric(7, 5))
            .show(ui, |ui| {
                ui.label(
                    RichText::new(&state.ai_sub_status)
                        .size(10.5)
                        .color(if state.ai_sub_busy {
                            ELECTRIC_LIME
                        } else {
                            SILVER_MUTED
                        }),
                );
            });
    }
    ui.add_space(5.0);

    egui::ScrollArea::vertical()
        .id_salt("ai_subtitles_studio_scroll")
        .auto_shrink([false, false])
        .show(ui, |ui| {
            // 1. AUTO-TRANSCRIBE CLIP AUDIO CARD
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("1. Auto-Transcribe Timeline Audio")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                let target_clip_name = state
                    .selected_video_clip()
                    .or_else(|| state.project.active_seq().video_clips.first())
                    .map(|c| c.display_name.clone())
                    .or_else(|| {
                        state
                            .project
                            .active_seq()
                            .audio_clips
                            .first()
                            .map(|a| a.display_name.clone())
                    });
                ui.label(
                    RichText::new(match &target_clip_name {
                        Some(name) => format!("Target clip: {name}"),
                        None => "No video/audio clip on timeline yet.".to_string(),
                    })
                    .size(10.0)
                    .color(SILVER_MUTED),
                );
                ui.add_space(4.0);
                let transcribe_btn = egui::Button::new(
                    RichText::new(if state.ai_sub_busy {
                        "⏳ Generating AI Subtitles…"
                    } else {
                        "🎙 Auto-Generate Subtitles from Audio"
                    })
                    .strong()
                    .size(11.0)
                    .color(ON_LIME),
                )
                .fill(ELECTRIC_LIME)
                .min_size(Vec2::new(ui.available_width(), 28.0));
                if ui
                    .add_enabled(!state.ai_sub_busy, transcribe_btn)
                    .clicked()
                {
                    state.trigger_ai_auto_transcribe(ffmpeg);
                }
                let sub_count = state.project.active_seq().subtitle_cues.len();
                if sub_count > 0 {
                    ui.add_space(5.0);
                    let clear_btn = egui::Button::new(
                        RichText::new(format!("🗑 Delete All Captions ({sub_count})"))
                            .strong()
                            .size(10.5)
                            .color(ERROR_CRIMSON),
                    )
                    .fill(Color32::from_rgba_unmultiplied(239, 68, 68, 28))
                    .stroke(Stroke::new(1.0, ERROR_CRIMSON.gamma_multiply(0.55)))
                    .min_size(Vec2::new(ui.available_width(), 24.0));
                    if ui
                        .add(clear_btn)
                        .on_hover_text("Delete all subtitles on the timeline in one click (Ctrl+Z to undo)")
                        .clicked()
                    {
                        state.clear_all_subtitles();
                    }
                }
            });

            ui.add_space(6.0);

            // 2. CAPTION STYLE, LAYER & LANGUAGE SETTINGS CARD
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("2. Caption Style, Language & Layer")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);

                // Target Subtitle Track Layer Picker
                ui.horizontal_wrapped(|ui| {
                    ui.label(RichText::new("Layer:").size(10.5).color(SILVER_MUTED));
                    let track_count = state.project.active_seq().subtitle_track_count.max(1);
                    for idx in 0..track_count {
                        let active = state.active_subtitle_track == idx;
                        if ui
                            .add(
                                egui::Button::new(
                                    RichText::new(format!("Sub{}", idx + 1))
                                        .size(10.0)
                                        .strong()
                                        .color(if active { ON_LIME } else { CHALK_WHITE }),
                                )
                                .fill(if active {
                                    TRACK_SUBTITLE_TEAL
                                } else {
                                    ELEVATED_CTRL
                                }),
                            )
                            .clicked()
                        {
                            state.active_subtitle_track = idx;
                        }
                    }
                    if ui
                        .small_button(RichText::new("+Sub").color(ELECTRIC_LIME))
                        .clicked()
                    {
                        state.add_subtitle_track_layer();
                    }
                });

                ui.add_space(3.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Language:").size(10.5).color(SILVER_MUTED));
                    egui::ComboBox::from_id_salt("ai_sub_lang_combo")
                        .selected_text(&state.ai_sub_language)
                        .width(135.0)
                        .show_ui(ui, |ui| {
                            for &lang in AI_CAPTION_LANGUAGES {
                                ui.selectable_value(
                                    &mut state.ai_sub_language,
                                    lang.to_string(),
                                    lang,
                                );
                            }
                        });
                });

                ui.horizontal(|ui| {
                    ui.label(RichText::new("Words/Cue:").size(10.5).color(SILVER_MUTED));
                    let mut w = state.ai_sub_max_words as u32;
                    if ui.add(egui::Slider::new(&mut w, 3..=14)).changed() {
                        state.ai_sub_max_words = w as usize;
                    }
                });

                // Full-Range Subtitle Font Size (6..=120 px) with -/+ Steppers, Quick Presets & Apply to All
                ui.add_space(4.0);
                let mut cur_sz = state.ai_sub_font_size_px.clamp(6.0, 120.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Font Size:").size(10.5).color(SILVER_MUTED));
                    if ui
                        .add_enabled(cur_sz > 6.0, egui::Button::new("−").small())
                        .on_hover_text("Decrease size by 1px")
                        .clicked()
                    {
                        cur_sz = (cur_sz - 1.0).clamp(6.0, 120.0);
                        state.ai_sub_font_size_px = cur_sz;
                    }
                    ui.scope(|ui| {
                        ui.spacing_mut().slider_width = 96.0;
                        if ui
                            .add(
                                egui::Slider::new(&mut cur_sz, 6.0..=120.0)
                                    .step_by(1.0)
                                    .suffix("px"),
                            )
                            .changed()
                        {
                            state.ai_sub_font_size_px = cur_sz;
                        }
                    });
                    if ui
                        .add_enabled(cur_sz < 120.0, egui::Button::new("+").small())
                        .on_hover_text("Increase size by 1px")
                        .clicked()
                    {
                        cur_sz = (cur_sz + 1.0).clamp(6.0, 120.0);
                        state.ai_sub_font_size_px = cur_sz;
                    }
                });
                ui.horizontal_wrapped(|ui| {
                    for &(lbl, px) in &[
                        ("8", 8.0_f32),
                        ("12", 12.0),
                        ("16", 16.0),
                        ("22", 22.0),
                        ("32", 32.0),
                        ("48", 48.0),
                        ("72", 72.0),
                        ("96", 96.0),
                        ("120", 120.0),
                    ] {
                        let active = (state.ai_sub_font_size_px - px).abs() < 0.5;
                        if ui
                            .add(
                                egui::Button::new(
                                    RichText::new(lbl)
                                        .size(9.5)
                                        .color(if active { ON_LIME } else { CHALK_WHITE }),
                                )
                                .fill(if active { ELECTRIC_LIME } else { ELEVATED_CTRL }),
                            )
                            .clicked()
                        {
                            state.ai_sub_font_size_px = px;
                        }
                    }
                });
                let total_subs = state.project.active_seq().subtitle_cues.len();
                if total_subs > 0 {
                    ui.add_space(3.0);
                    let apply_sz = state.ai_sub_font_size_px.clamp(6.0, 120.0);
                    ui.horizontal_wrapped(|ui| {
                        if ui
                            .small_button(
                                RichText::new(format!(
                                    "↔ Apply {:.0}px to All ({total_subs})",
                                    apply_sz
                                ))
                                .strong()
                                .color(ELECTRIC_LIME),
                            )
                            .on_hover_text("Resize all subtitle cues on every layer (Ctrl+Z to undo)")
                            .clicked()
                        {
                            state.apply_subtitle_size_to_all(apply_sz, false);
                        }
                        if ui
                            .small_button(
                                RichText::new(format!(
                                    "Sub{} only",
                                    state.active_subtitle_track + 1
                                ))
                                .color(TRACK_SUBTITLE_TEAL),
                            )
                            .clicked()
                        {
                            state.apply_subtitle_size_to_all(apply_sz, true);
                        }
                    });
                }

                ui.add_space(3.0);
                ui.horizontal_wrapped(|ui| {
                    ui.checkbox(&mut state.ai_sub_uppercase, "UPPERCASE");
                    ui.checkbox(&mut state.ai_sub_include_speaker, "Speaker");
                    ui.checkbox(&mut state.ai_sub_replace_layer, "Replace Layer");
                });

                ui.add_space(4.0);
                ui.label(
                    RichText::new("Caption Style Preset:")
                        .size(10.5)
                        .color(SILVER_MUTED),
                );
                ui.horizontal_wrapped(|ui| {
                    for preset in AiCaptionStylePreset::ALL {
                        let active = state.ai_sub_style == preset;
                        if ui
                            .add(
                                egui::Button::new(
                                    RichText::new(preset.label())
                                        .size(10.0)
                                        .color(if active { ON_LIME } else { CHALK_WHITE }),
                                )
                                .fill(if active { ELECTRIC_LIME } else { ELEVATED_CTRL }),
                            )
                            .clicked()
                        {
                            state.ai_sub_style = preset;
                        }
                    }
                });
                ui.add_space(3.0);
                if ui
                    .small_button(
                        RichText::new(format!(
                            "🎨 Apply '{}' to Sub{}",
                            state.ai_sub_style.label(),
                            state.active_subtitle_track + 1
                        ))
                        .color(TRACK_OVERLAY_CYAN),
                    )
                    .clicked()
                {
                    let style = state.ai_sub_style;
                    let track = state.active_subtitle_track;
                    state.apply_caption_style_preset_to_layer(style, track);
                }
            });

            ui.add_space(6.0);

            // 3. SCRIPT / TOPIC -> TIMED CAPTIONS CARD
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("3. Script / Topic → Timed Captions")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.add(
                    egui::TextEdit::multiline(&mut state.ai_sub_script_input)
                        .desired_rows(3)
                        .desired_width(ui.available_width())
                        .hint_text(
                            "Paste voiceover dialogue (e.g. 'Host: Welcome back!') or a video topic…",
                        ),
                );
                ui.add_space(4.0);
                if ui
                    .add_enabled(
                        !state.ai_sub_busy && !state.ai_sub_script_input.trim().is_empty(),
                        egui::Button::new(
                            RichText::new("✨ Generate Timed Captions from Script")
                                .strong()
                                .size(10.5)
                                .color(CHALK_WHITE),
                        )
                        .fill(Color32::from_rgb(0x1F, 0x4E, 0x4A))
                        .min_size(Vec2::new(ui.available_width(), 24.0)),
                    )
                    .clicked()
                {
                    state.trigger_ai_script_captions(ffmpeg);
                }
            });

            ui.add_space(6.0);

            // 4. AI TRANSLATE CAPTIONS CARD
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("4. AI Translate Captions & Script Model")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add_space(3.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("AI Model:").size(10.5).color(SILVER_MUTED));
                    let prev_tr = state.settings.ai_config.translation_provider;
                    egui::ComboBox::from_id_salt("ai_sub_translation_provider_combo")
                        .selected_text(state.settings.ai_config.translation_provider.label())
                        .width((ui.available_width() - 8.0).max(120.0))
                        .show_ui(ui, |ui| {
                            for kind in AiProviderKind::ALL {
                                ui.selectable_value(
                                    &mut state.settings.ai_config.translation_provider,
                                    kind,
                                    kind.label(),
                                );
                            }
                        });
                    if state.settings.ai_config.translation_provider != prev_tr {
                        state.persist_settings();
                    }
                });
                ui.add_space(3.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Translate to:").size(10.5).color(SILVER_MUTED));
                    egui::ComboBox::from_id_salt("ai_sub_translate_combo")
                        .selected_text(&state.ai_sub_translate_lang)
                        .width(120.0)
                        .show_ui(ui, |ui| {
                            for &lang in AI_CAPTION_LANGUAGES.iter().skip(1) {
                                ui.selectable_value(
                                    &mut state.ai_sub_translate_lang,
                                    lang.to_string(),
                                    lang,
                                );
                            }
                        });
                });
                ui.add_space(3.0);
                let next_sub = (state.active_subtitle_track + 1).min(7) + 1;
                ui.horizontal_wrapped(|ui| {
                    if ui
                        .add_enabled(
                            !state.ai_sub_busy,
                            egui::Button::new(
                                RichText::new(format!("🌍 Translate → Sub{next_sub}"))
                                    .size(10.5)
                                    .color(TRACK_OVERLAY_CYAN),
                            )
                            .fill(ELEVATED_CTRL),
                        )
                        .clicked()
                    {
                        state.trigger_ai_translate_captions(true, ffmpeg);
                    }
                    if ui
                        .add_enabled(
                            !state.ai_sub_busy,
                            egui::Button::new(
                                RichText::new(format!(
                                    "Replace Sub{}",
                                    state.active_subtitle_track + 1
                                ))
                                .size(10.5)
                                .color(SILVER_MUTED),
                            )
                            .fill(ELEVATED_CTRL),
                        )
                        .clicked()
                    {
                        state.trigger_ai_translate_captions(false, ffmpeg);
                    }
                });
            });

            ui.add_space(6.0);

            // 5. LIVE CUE EDITOR & SRT IMPORT/EXPORT CARD
            inset_panel_frame().show(ui, |ui| {
                let active_track = state.active_subtitle_track;
                let layer_cue_count = state
                    .project
                    .active_seq()
                    .subtitle_cues
                    .iter()
                    .filter(|c| c.track_index == active_track)
                    .count();
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new(format!(
                            "5. Sub{} Cues ({layer_cue_count})",
                            active_track + 1
                        ))
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui
                            .small_button(RichText::new("Export .SRT").color(ELECTRIC_LIME))
                            .clicked()
                        {
                            let cues: Vec<_> = state
                                .project
                                .active_seq()
                                .subtitle_cues
                                .iter()
                                .filter(|c| c.track_index == active_track)
                                .cloned()
                                .collect();
                            if !cues.is_empty() {
                                if let Some(path) = rfd::FileDialog::new()
                                    .set_file_name(format!("Sub{}_captions.srt", active_track + 1))
                                    .add_filter("SubRip Subtitles", &["srt"])
                                    .save_file()
                                {
                                    let srt = format_srt(&cues);
                                    if std::fs::write(&path, srt).is_ok() {
                                        state.status_banner = format!(
                                            "Exported {} cues to {}",
                                            cues.len(),
                                            path.display()
                                        );
                                        state.ai_sub_status = state.status_banner.clone();
                                    }
                                }
                            } else {
                                state.ai_sub_status =
                                    format!("Sub{} has no cues to export yet.", active_track + 1);
                            }
                        }
                        if ui
                            .small_button(RichText::new("Import .SRT").color(TRACK_OVERLAY_CYAN))
                            .clicked()
                        {
                            if let Some(path) = rfd::FileDialog::new()
                                .add_filter("Subtitles", &["srt", "vtt"])
                                .pick_file()
                            {
                                if let Ok(raw) = std::fs::read_to_string(&path) {
                                    let mut parsed = parse_subtitles(&raw);
                                    let style = state.ai_sub_style;
                                    for c in &mut parsed {
                                        c.track_index = active_track;
                                        style.apply_to_cue(c);
                                    }
                                    let imported = parsed.len();
                                    state.push_undo_snapshot();
                                    let seq = state.project.active_seq_mut();
                                    seq.subtitle_cues.extend(parsed);
                                    seq.subtitle_cues.sort_by_key(|c| c.start_ms);
                                    state.status_banner = format!(
                                        "Imported {imported} cues into Sub{}",
                                        active_track + 1
                                    );
                                    state.ai_sub_status = state.status_banner.clone();
                                }
                            }
                        }
                    });
                });

                ui.add_space(4.0);
                if layer_cue_count == 0 {
                    ui.label(
                        RichText::new("No captions on this layer yet. Use Auto-Transcribe, Script Generator, or Import .SRT above.")
                            .size(10.0)
                            .color(SLATE_DIM),
                    );
                } else {
                    let mut remove_id: Option<String> = None;
                    let mut seek_to_ms: Option<u64> = None;
                    let fps = state.project.active_seq().fps;
                    for cue in &mut state.project.active_seq_mut().subtitle_cues {
                        if cue.track_index != active_track {
                            continue;
                        }
                        ui.horizontal(|ui| {
                            let tc = format!(
                                "{}–{}",
                                format_timecode(cue.start_ms, fps),
                                format_timecode(cue.end_ms, fps)
                            );
                            if ui
                                .small_button(RichText::new(tc).size(9.5).color(TRACK_SUBTITLE_TEAL))
                                .on_hover_text("Jump playhead to caption")
                                .clicked()
                            {
                                seek_to_ms = Some(cue.start_ms);
                            }
                            ui.with_layout(
                                egui::Layout::right_to_left(egui::Align::Center),
                                |ui| {
                                    if ui
                                        .small_button(RichText::new("✕").color(ERROR_CRIMSON))
                                        .clicked()
                                    {
                                        remove_id = Some(cue.id.clone());
                                    }
                                },
                            );
                        });
                        ui.add(
                            egui::TextEdit::singleline(&mut cue.text)
                                .desired_width(ui.available_width()),
                        );
                        ui.add_space(3.0);
                    }
                    if let Some(ms) = seek_to_ms {
                        state.playhead_ms = ms;
                    }
                    if let Some(id) = remove_id {
                        state.push_undo_snapshot();
                        state
                            .project
                            .active_seq_mut()
                            .subtitle_cues
                            .retain(|c| c.id != id);
                    }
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
                        ui.add_space(8.0);
                        render_clean_reset_card(ui, state);
                    }
                    SettingsTab::CloudAiKeys => {
                        ui.label(
                            RichText::new("Bring Your Own API Keys (Stored Locally — Media Never Leaves Your PC)")
                                .color(SILVER_MUTED)
                                .size(11.0),
                        );
                        ui.add_space(6.0);

                        // Per-Feature AI Model Routing Card
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(
                                RichText::new("Per-Feature AI Model Routing")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(11.5),
                            );
                            ui.label(
                                RichText::new(
                                    "Choose which AI engine powers Captions, the Creative Assistant, and Translation/Scripts independently.",
                                )
                                .color(SLATE_DIM)
                                .size(9.5),
                            );
                            ui.add_space(4.0);

                            // 1. Captions / Transcription Engine
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Captions & Subtitles:")
                                        .color(CHALK_WHITE)
                                        .size(10.5),
                                );
                                egui::ComboBox::from_id_salt("settings_captions_engine_combo")
                                    .selected_text(state.settings.ai_config.captions_engine.label())
                                    .width(235.0)
                                    .show_ui(ui, |ui| {
                                        for eng in AiCaptionsEngine::USER_SELECTABLE {
                                            ui.selectable_value(
                                                &mut state.settings.ai_config.captions_engine,
                                                eng,
                                                eng.label(),
                                            );
                                        }
                                    });
                            });

                            let openai_stt_models = state.available_openai_stt_models();
                            ui.horizontal_wrapped(|ui| {
                                ui.label(
                                    RichText::new("OpenAI STT Model:")
                                        .color(SILVER_MUTED)
                                        .size(10.0),
                                );
                                egui::ComboBox::from_id_salt("settings_openai_stt_model_combo")
                                    .selected_text(&state.settings.ai_config.openai_transcribe_model)
                                    .width(175.0)
                                    .show_ui(ui, |ui| {
                                        for m in &openai_stt_models {
                                            ui.selectable_value(
                                                &mut state.settings.ai_config.openai_transcribe_model,
                                                m.clone(),
                                                m,
                                            );
                                        }
                                    });
                                ui.add(
                                    egui::TextEdit::singleline(
                                        &mut state.settings.ai_config.openai_transcribe_model,
                                    )
                                    .desired_width(150.0)
                                    .hint_text("Custom STT ID…"),
                                );
                            });

                            ui.add_space(3.0);
                            // 2. Creative Assistant Provider
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("AI Creative Assistant:")
                                        .color(CHALK_WHITE)
                                        .size(10.5),
                                );
                                egui::ComboBox::from_id_salt("settings_assistant_provider_combo")
                                    .selected_text(
                                        state.settings.ai_config.assistant_provider.label(),
                                    )
                                    .width(235.0)
                                    .show_ui(ui, |ui| {
                                        for kind in AiProviderKind::ALL {
                                            ui.selectable_value(
                                                &mut state.settings.ai_config.assistant_provider,
                                                kind,
                                                kind.label(),
                                            );
                                        }
                                    });
                            });

                            // 3. Translation & Script Captions Provider
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("Translation & Scripts:")
                                        .color(CHALK_WHITE)
                                        .size(10.5),
                                );
                                egui::ComboBox::from_id_salt("settings_translation_provider_combo")
                                    .selected_text(
                                        state.settings.ai_config.translation_provider.label(),
                                    )
                                    .width(235.0)
                                    .show_ui(ui, |ui| {
                                        for kind in AiProviderKind::ALL {
                                            ui.selectable_value(
                                                &mut state.settings.ai_config.translation_provider,
                                                kind,
                                                kind.label(),
                                            );
                                        }
                                    });
                            });

                            if let Some((prov, ok, msg)) = &state.ai_key_test_status {
                                ui.add_space(4.0);
                                let col = if *ok {
                                    TRACK_AUDIO_EMERALD
                                } else {
                                    ERROR_CRIMSON
                                };
                                ui.label(
                                    RichText::new(format!(
                                        "{} {prov}: {msg}",
                                        if *ok { "✓" } else { "⚠" }
                                    ))
                                    .color(col)
                                    .size(10.5),
                                );
                            }
                            if let Some((ok, msg)) = &state.ai_models_fetch_status {
                                ui.add_space(2.0);
                                ui.label(
                                    RichText::new(format!("{} {msg}", if *ok { "↻" } else { "⚠" }))
                                        .color(if *ok {
                                            TRACK_OVERLAY_CYAN
                                        } else {
                                            ERROR_CRIMSON
                                        })
                                        .size(10.0),
                                );
                            }
                        });
                        ui.add_space(6.0);

                        // 1. Google Gemini
                        let test_busy = state.ai_key_test_busy;
                        let fetch_busy = state.ai_models_fetching;
                        let gemini_models = state.available_models_for(AiProviderKind::Gemini);
                        let (gem_test, gem_fetch) = ai_key_card(
                            ui,
                            "Google Gemini",
                            "Recommended for fast multimodal Audio Captions & editing plans (gemini-3.5-flash-lite / 3.5-flash)",
                            ELECTRIC_LIME,
                            &mut state.settings.ai_config.gemini_api_key,
                            &mut state.settings.ai_config.gemini_model,
                            &gemini_models,
                            test_busy,
                            fetch_busy,
                        );
                        if gem_test {
                            state.trigger_test_ai_provider(AiProviderKind::Gemini, ffmpeg);
                        }
                        if gem_fetch {
                            state.trigger_fetch_provider_models(AiProviderKind::Gemini, ffmpeg);
                        }
                        ui.add_space(5.0);

                        // 2. OpenAI
                        let openai_models = state.available_models_for(AiProviderKind::OpenAi);
                        let (oai_test, oai_fetch) = ai_key_card(
                            ui,
                            "OpenAI",
                            "gpt-transcribe for Audio Captions + GPT-5 / GPT-4.1 for Assistant & Translation",
                            TRACK_AUDIO_EMERALD,
                            &mut state.settings.ai_config.openai_api_key,
                            &mut state.settings.ai_config.openai_model,
                            &openai_models,
                            test_busy,
                            fetch_busy,
                        );
                        if oai_test {
                            state.trigger_test_ai_provider(AiProviderKind::OpenAi, ffmpeg);
                        }
                        if oai_fetch {
                            state.trigger_fetch_provider_models(AiProviderKind::OpenAi, ffmpeg);
                        }
                        ui.add_space(5.0);

                        // 3. Anthropic Claude
                        let claude_models = state.available_models_for(AiProviderKind::Claude);
                        let (cl_test, cl_fetch) = ai_key_card(
                            ui,
                            "Anthropic Claude",
                            "Claude 5.5 Sonnet / Haiku / Opus for nuanced narrative, scripts & translation",
                            TRACK_VFX_VIOLET,
                            &mut state.settings.ai_config.claude_api_key,
                            &mut state.settings.ai_config.claude_model,
                            &claude_models,
                            test_busy,
                            fetch_busy,
                        );
                        if cl_test {
                            state.trigger_test_ai_provider(AiProviderKind::Claude, ffmpeg);
                        }
                        if cl_fetch {
                            state.trigger_fetch_provider_models(AiProviderKind::Claude, ffmpeg);
                        }
                        ui.add_space(5.0);

                        // 4. DeepSeek
                        let ds_models = state.available_models_for(AiProviderKind::DeepSeek);
                        let (ds_test, ds_fetch) = ai_key_card(
                            ui,
                            "DeepSeek",
                            "DeepSeek Chat / Reasoner OpenAI-compatible cloud models",
                            TRACK_OVERLAY_CYAN,
                            &mut state.settings.ai_config.deepseek_api_key,
                            &mut state.settings.ai_config.deepseek_model,
                            &ds_models,
                            test_busy,
                            fetch_busy,
                        );
                        if ds_test {
                            state.trigger_test_ai_provider(AiProviderKind::DeepSeek, ffmpeg);
                        }
                        if ds_fetch {
                            state.trigger_fetch_provider_models(AiProviderKind::DeepSeek, ffmpeg);
                        }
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
                        let detected_whisper_cli = detect_whisper_cli_binary(&models_dir);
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
                            match detected_whisper_cli {
                                Some(ref bin) => {
                                    ui.label(
                                        RichText::new(format!(
                                            "✓ Offline Whisper Engine Ready: {}",
                                            bin.display()
                                        ))
                                        .color(TRACK_AUDIO_EMERALD)
                                        .size(10.0),
                                    );
                                }
                                None => {
                                    ui.label(
                                        RichText::new(
                                            "⚠ whisper-cli.exe not found yet — bundled automatically in LumaCut Windows releases, or place whisper-cli.exe in the models folder above.",
                                        )
                                        .color(TRACK_TITLE_AMBER)
                                        .size(10.0),
                                    );
                                }
                            }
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
                        render_clean_reset_card(ui, state);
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
    if !open {
        state.confirm_clean_reset = false;
    }
    state.show_settings_modal = open;
}

fn render_clean_reset_card(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let (models_b, cache_b, config_b) = state.calculate_app_data_usage_bytes();
    let total_b = models_b.saturating_add(cache_b).saturating_add(config_b);
    egui::Frame::new()
        .fill(Color32::from_rgb(0x1E, 0x15, 0x17))
        .stroke(Stroke::new(1.0_f32, ERROR_CRIMSON.linear_multiply(0.55)))
        .corner_radius(CornerRadius::same(6))
        .inner_margin(egui::Margin::same(8))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Storage & Clean Reset")
                        .strong()
                        .color(ERROR_CRIMSON)
                        .size(11.5),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    pill_badge(
                        ui,
                        &format!("Total: {}", format_bytes_human(total_b)),
                        CHALK_WHITE,
                        Color32::from_rgb(0x36, 0x1D, 0x22),
                    );
                });
            });
            ui.add_space(3.0);
            ui.label(
                RichText::new(format!(
                    "Offline AI Models: {}  •  Proxies & Thumbnails Cache: {}  •  Settings & Keys: {}",
                    format_bytes_human(models_b),
                    format_bytes_human(cache_b),
                    format_bytes_human(config_b),
                ))
                .size(10.0)
                .color(SILVER_MUTED),
            );
            ui.label(
                RichText::new(
                    "Note: Uninstalling LumaCut Studio on Windows also prompts you for a full Clean Uninstall.",
                )
                .size(9.5)
                .color(SLATE_DIM),
            );
            ui.add_space(5.0);
            if !state.confirm_clean_reset {
                if ui
                    .add(
                        egui::Button::new(
                            RichText::new("Clean Reset (Delete All AI Models, API Keys & Caches)")
                                .strong()
                                .color(CHALK_WHITE)
                                .size(10.5),
                        )
                        .fill(PRO_CRIMSON),
                    )
                    .clicked()
                {
                    state.confirm_clean_reset = true;
                }
            } else {
                ui.label(
                    RichText::new(
                        "⚠ Permanently delete all downloaded Whisper/GGUF models, saved API keys, autosaves, and caches?",
                    )
                    .strong()
                    .color(Color32::from_rgb(0xFF, 0xB4, 0xB4))
                    .size(10.5),
                );
                ui.add_space(3.0);
                ui.horizontal(|ui| {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("Confirm Permanent Wipe")
                                    .strong()
                                    .color(CHALK_WHITE)
                                    .size(10.5),
                            )
                            .fill(ERROR_CRIMSON),
                        )
                        .clicked()
                    {
                        state.perform_clean_reset();
                    }
                    if ui.button("Cancel").clicked() {
                        state.confirm_clean_reset = false;
                    }
                });
            }
        });
}

fn ai_key_card(
    ui: &mut egui::Ui,
    title: &str,
    subtitle: &str,
    accent: Color32,
    key_buf: &mut String,
    model_buf: &mut String,
    available_models: &[String],
    test_busy: bool,
    fetch_busy: bool,
) -> (bool, bool) {
    let mut test_clicked = false;
    let mut fetch_clicked = false;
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
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui
                    .add_enabled(
                        has_key && !test_busy,
                        egui::Button::new(
                            RichText::new(if test_busy { "Testing…" } else { "Test Key" })
                                .size(10.0)
                                .color(CHALK_WHITE),
                        )
                        .fill(ELEVATED_CTRL),
                    )
                    .clicked()
                {
                    test_clicked = true;
                }
                if ui
                    .add_enabled(
                        has_key && !fetch_busy,
                        egui::Button::new(
                            RichText::new(if fetch_busy {
                                "Fetching…"
                            } else {
                                "↻ Fetch Models"
                            })
                            .size(10.0)
                            .color(accent),
                        )
                        .fill(ELEVATED_CTRL),
                    )
                    .on_hover_text("Query this provider's live API for your currently active models")
                    .clicked()
                {
                    fetch_clicked = true;
                }
            });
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
            egui::ComboBox::from_id_salt(format!("ai_card_model_combo_{title}"))
                .selected_text(model_buf.as_str())
                .width(195.0)
                .show_ui(ui, |ui| {
                    for m in available_models {
                        ui.selectable_value(model_buf, m.clone(), m);
                    }
                });
            ui.label(RichText::new("Custom ID:").color(SLATE_DIM).size(9.5));
            ui.add(
                egui::TextEdit::singleline(model_buf)
                    .desired_width(165.0)
                    .hint_text("Type any model ID…"),
            );
        });
    });
    (test_clicked, fetch_clicked)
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

/// Paints a smooth, direction- and easing-aware transition visual over the GPU monitor canvas.
/// Used for both hovered library auditions and live timeline opening/seam transitions.
fn render_transition_effect_overlay(
    painter: &egui::Painter,
    canvas_rect: Rect,
    tr_id: &str,
    tr_cat: &str,
    progress: f32,
    is_opening: bool,
) {
    let p = progress.clamp(0.0, 1.0);
    let peak = if is_opening {
        (1.0 - p).clamp(0.0, 1.0)
    } else {
        (1.0 - (p - 0.5).abs() * 2.0).clamp(0.0, 1.0)
    };

    if is_opening && tr_cat == "Fade" {
        let col = if tr_id == "tr_fadewhite" || tr_id == "tr_fadefast" {
            Color32::from_rgba_unmultiplied(255, 255, 255, (255.0 * peak) as u8)
        } else {
            Color32::from_rgba_unmultiplied(0, 0, 0, (255.0 * peak) as u8)
        };
        painter.rect_filled(canvas_rect, 0.0, col);
        return;
    }

    match tr_cat {
        "Wipe" | "Slide" => {
            let reverse = tr_id.contains("left") || tr_id.contains("up");
            let vertical = tr_id.contains("up") || tr_id.contains("down");
            if vertical {
                let frac = if reverse { 1.0 - p } else { p };
                let edge_y = canvas_rect.top() + canvas_rect.height() * frac;
                let veil = if reverse {
                    Rect::from_min_max(canvas_rect.min, Pos2::new(canvas_rect.right(), edge_y))
                } else {
                    Rect::from_min_max(Pos2::new(canvas_rect.left(), edge_y), canvas_rect.max)
                };
                painter.rect_filled(veil, 0.0, Color32::from_rgba_unmultiplied(10, 12, 18, (185.0 * (0.4 + 0.6 * peak)) as u8));
                painter.line_segment(
                    [Pos2::new(canvas_rect.left(), edge_y), Pos2::new(canvas_rect.right(), edge_y)],
                    Stroke::new(2.5, ELECTRIC_LIME),
                );
            } else {
                let frac = if reverse { 1.0 - p } else { p };
                let edge_x = canvas_rect.left() + canvas_rect.width() * frac;
                let veil = if reverse {
                    Rect::from_min_max(canvas_rect.min, Pos2::new(edge_x, canvas_rect.bottom()))
                } else {
                    Rect::from_min_max(Pos2::new(edge_x, canvas_rect.top()), canvas_rect.max)
                };
                painter.rect_filled(veil, 0.0, Color32::from_rgba_unmultiplied(10, 12, 18, (185.0 * (0.4 + 0.6 * peak)) as u8));
                painter.line_segment(
                    [Pos2::new(edge_x, canvas_rect.top()), Pos2::new(edge_x, canvas_rect.bottom())],
                    Stroke::new(2.5, ELECTRIC_LIME),
                );
            }
        }
        "Zoom" => {
            let inset = canvas_rect.width() * 0.16 * (1.0 - peak);
            let r = canvas_rect.shrink(inset.min(canvas_rect.height() * 0.36));
            painter.rect_stroke(
                r,
                CornerRadius::same(6),
                Stroke::new(2.2, Color32::from_rgba_unmultiplied(200, 255, 0, (220.0 * peak) as u8)),
                StrokeKind::Inside,
            );
            painter.rect_filled(
                canvas_rect,
                0.0,
                Color32::from_rgba_unmultiplied(255, 255, 255, (72.0 * peak) as u8),
            );
        }
        "3D & Spin" => {
            let inset_x = canvas_rect.width() * 0.42 * peak;
            let card = Rect::from_min_max(
                Pos2::new(canvas_rect.left() + inset_x, canvas_rect.top()),
                Pos2::new(canvas_rect.right() - inset_x, canvas_rect.bottom()),
            );
            painter.rect_filled(
                canvas_rect,
                0.0,
                Color32::from_rgba_unmultiplied(0, 0, 0, (140.0 * peak) as u8),
            );
            painter.rect_stroke(
                card,
                CornerRadius::same(4),
                Stroke::new(2.0, Color32::from_rgba_unmultiplied(6, 182, 212, (220.0 * peak) as u8)),
                StrokeKind::Inside,
            );
        }
        "Glitch" => {
            for s in 0..8 {
                let y0 = canvas_rect.top() + (s as f32 / 8.0) * canvas_rect.height();
                let h = canvas_rect.height() / 14.0;
                let shift = ((p * 28.0 + s as f32 * 1.7).sin()) * 22.0 * peak;
                let col = if s % 2 == 0 {
                    Color32::from_rgba_unmultiplied(0, 229, 255, (145.0 * peak) as u8)
                } else {
                    Color32::from_rgba_unmultiplied(255, 45, 85, (145.0 * peak) as u8)
                };
                painter.rect_filled(
                    Rect::from_min_size(
                        Pos2::new(canvas_rect.left() + shift, y0),
                        Vec2::new(canvas_rect.width(), h),
                    ),
                    0.0,
                    col,
                );
            }
        }
        "Light & FX" => {
            let col = if tr_id == "tr_distance" {
                Color32::from_rgba_unmultiplied(245, 130, 32, (165.0 * peak) as u8)
            } else {
                Color32::from_rgba_unmultiplied(255, 225, 160, (145.0 * peak) as u8)
            };
            painter.rect_filled(canvas_rect, 0.0, col);
        }
        "Shape" => {
            let max_r = (canvas_rect.width().max(canvas_rect.height()) * 0.65).max(16.0);
            let r = (max_r * (1.0 - peak)).max(6.0);
            painter.circle_stroke(
                canvas_rect.center(),
                r,
                Stroke::new(3.0, Color32::from_rgba_unmultiplied(200, 255, 0, (215.0 * peak) as u8)),
            );
            painter.rect_filled(
                canvas_rect,
                0.0,
                Color32::from_rgba_unmultiplied(0, 0, 0, (130.0 * peak) as u8),
            );
        }
        _ => {
            // Fade category: black, white, grays, dissolve
            let col = if tr_id == "tr_fadewhite" || tr_id == "tr_fadefast" {
                Color32::from_rgba_unmultiplied(255, 255, 255, (230.0 * peak) as u8)
            } else if tr_id == "tr_fadegrays" {
                Color32::from_rgba_unmultiplied(128, 132, 140, (210.0 * peak) as u8)
            } else {
                Color32::from_rgba_unmultiplied(0, 0, 0, (215.0 * peak) as u8)
            };
            painter.rect_filled(canvas_rect, 0.0, col);
        }
    }
}


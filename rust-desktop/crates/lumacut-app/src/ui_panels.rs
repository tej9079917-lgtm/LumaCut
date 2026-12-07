use crate::catalog::{
    EFFECTS_60, EFFECT_CATEGORIES, OUTRO_TEMPLATES, TRANSITIONS_50, TRANSITION_CATEGORIES,
};
use crate::editor_state::{ExportUiStatus, InspectorTab, LibraryTab, LumaCutState, Selection};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    evaluate_clip_transform, format_timecode, AspectRatio, MediaKind, VideoCodec, WatermarkPosition,
};
use crate::theme::{
    parse_hex_color, studio_card_frame, ACTIVE_RAIL, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ERROR_CRIMSON, OBSIDIAN_BG, ON_LIME, SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_ROSE,
    TRACK_OVERLAY_CYAN, TRACK_TITLE_EMERALD, TRACK_VIDEO_BLUE,
};
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use eframe::egui_glow;
use lumacut_mpv::{HwAccelProfile, MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

pub fn render_top_header(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_source: Option<&str>,
    mpv_telemetry: Option<&MpvTelemetry>,
    ffmpeg_label: &str,
) {
    egui::Frame::new()
        .fill(OBSIDIAN_BG)
        .stroke(Stroke::new(1.0, BORDER_HAIRLINE))
        .inner_margin(egui::Margin::symmetric(12, 6))
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                if ui
                    .button(RichText::new("⌂ Hub").color(CHALK_WHITE).size(12.0))
                    .clicked()
                {
                    state.show_welcome_hub = !state.show_welcome_hub;
                }

                if ui
                    .button(RichText::new("Open").color(SILVER_MUTED).size(12.0))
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
                    .button(RichText::new("Save").color(SILVER_MUTED).size(12.0))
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

                ui.label(
                    RichText::new(&state.project.title)
                        .strong()
                        .color(CHALK_WHITE)
                        .size(13.0),
                );
                if state.unsaved_changes {
                    pill_badge(ui, "unsaved", SILVER_MUTED, ACTIVE_RAIL);
                }
                pill_badge(
                    ui,
                    "100% Local Rust",
                    ELECTRIC_LIME,
                    Color32::from_rgba_unmultiplied(0xC8, 0xFF, 0x00, 28),
                );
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
                        Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 28),
                    )
                    .on_hover_text(tip);
                } else {
                    pill_badge(
                        ui,
                        "libmpv-2.dll Missing",
                        ERROR_CRIMSON,
                        Color32::from_rgba_unmultiplied(0xEF, 0x44, 0x44, 30),
                    );
                }
                if !state.proxy_generating.is_empty() {
                    pill_badge(
                        ui,
                        &format!("Building 720p Proxy ({})…", state.proxy_generating.len()),
                        ELECTRIC_LIME,
                        ACTIVE_RAIL,
                    );
                }

                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    let export_btn = egui::Button::new(
                        RichText::new("Export")
                            .strong()
                            .color(ON_LIME)
                            .size(12.5),
                    )
                    .fill(ELECTRIC_LIME)
                    .corner_radius(CornerRadius::same(7));
                    if ui.add(export_btn).clicked() {
                        state.show_export_modal = true;
                    }

                    if ui
                        .button(RichText::new("⚙ Settings").color(CHALK_WHITE).size(12.0))
                        .clicked()
                    {
                        state.show_settings_modal = true;
                    }

                    ui.label(
                        RichText::new(ffmpeg_label)
                            .color(SLATE_DIM)
                            .size(11.0),
                    );
                });
            });
        });
}

pub fn render_left_library_card(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Library & Media Bin")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(13.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                ui.label(
                    RichText::new(format!("{} Bin", state.project.media_bin.len()))
                        .color(SILVER_MUTED)
                        .size(11.0),
                );
            });
        });
        ui.add_space(6.0);

        ui.horizontal_wrapped(|ui| {
            if tab_chip(ui, "Media", state.library_tab == LibraryTab::Media) {
                state.library_tab = LibraryTab::Media;
            }
            if tab_chip(ui, "Audio", state.library_tab == LibraryTab::Audio) {
                state.library_tab = LibraryTab::Audio;
            }
            if tab_chip(ui, "Text", state.library_tab == LibraryTab::Text) {
                state.library_tab = LibraryTab::Text;
            }
            if tab_chip(
                ui,
                "Transitions (50)",
                state.library_tab == LibraryTab::Transitions,
            ) {
                state.library_tab = LibraryTab::Transitions;
            }
            if tab_chip(ui, "Effects (60)", state.library_tab == LibraryTab::Effects) {
                state.library_tab = LibraryTab::Effects;
            }
        });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(6.0);

        match state.library_tab {
            LibraryTab::Media => render_media_bin_tab(ui, state, ffmpeg, false),
            LibraryTab::Audio => render_media_bin_tab(ui, state, ffmpeg, true),
            LibraryTab::Text => render_text_presets_tab(ui, state),
            LibraryTab::Transitions => render_transitions_tab(ui, state),
            LibraryTab::Effects => render_effects_tab(ui, state),
        }
    });
}

fn render_media_bin_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    audio_only: bool,
) {
    ui.horizontal(|ui| {
        if ui
            .add(
                egui::Button::new(
                    RichText::new("+ Import Video / Image")
                        .color(ELECTRIC_LIME)
                        .size(12.0),
                )
                .fill(ACTIVE_RAIL),
            )
            .clicked()
        {
            if let Some(files) = rfd::FileDialog::new()
                .add_filter(
                    "Video & Images",
                    &["mp4", "mov", "mkv", "webm", "avi", "png", "jpg", "jpeg"],
                )
                .pick_files()
            {
                for p in files {
                    let ext = p
                        .extension()
                        .and_then(|e| e.to_str())
                        .unwrap_or("")
                        .to_ascii_lowercase();
                    let kind = if matches!(ext.as_str(), "png" | "jpg" | "jpeg" | "webp") {
                        MediaKind::Image
                    } else {
                        MediaKind::Video
                    };
                    ffmpeg.probe_asset_async(p, kind);
                }
            }
        }
        if ui
            .add(
                egui::Button::new(RichText::new("+ Audio").color(TRACK_AUDIO_ROSE).size(12.0))
                    .fill(ACTIVE_RAIL),
            )
            .clicked()
        {
            if let Some(files) = rfd::FileDialog::new()
                .add_filter("Audio Files", &["mp3", "wav", "m4a", "aac", "ogg", "flac"])
                .pick_files()
            {
                for p in files {
                    ffmpeg.probe_asset_async(p, MediaKind::Audio);
                }
            }
        }
    });

    ui.add_space(6.0);
    let items: Vec<_> = state
        .project
        .media_bin
        .iter()
        .filter(|a| if audio_only { a.kind == MediaKind::Audio } else { true })
        .cloned()
        .collect();

    if items.is_empty() {
        ui.add_space(16.0);
        ui.label(
            RichText::new(
                "Media Bin is empty.\nImported files stay here until you click +V1, +V2, or +A1.",
            )
            .color(SILVER_MUTED)
            .size(11.5),
        );
        return;
    }

    let v_tracks = state.project.active_seq().effective_video_tracks();
    let a_tracks = state.project.active_seq().effective_audio_tracks();

    egui::ScrollArea::vertical().show(ui, |ui| {
        for asset in items {
            egui::Frame::new()
                .fill(OBSIDIAN_BG)
                .stroke(Stroke::new(1.0, BORDER_HAIRLINE))
                .corner_radius(CornerRadius::same(8))
                .inner_margin(egui::Margin::same(8))
                .show(ui, |ui| {
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new(&asset.display_name)
                                .strong()
                                .color(CHALK_WHITE)
                                .size(12.0),
                        );
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if asset.is_high_res_4k() {
                                if asset.proxy_file_path.is_some() {
                                    pill_badge(ui, "720p Proxy", ELECTRIC_LIME, ACTIVE_RAIL);
                                } else if state.proxy_generating.contains(&asset.file_path) {
                                    pill_badge(ui, "Proxying…", TRACK_OVERLAY_CYAN, ACTIVE_RAIL);
                                }
                            }
                        });
                    });
                    ui.label(
                        RichText::new(format!(
                            "{} • {}×{}",
                            format_timecode(asset.duration_ms, 30),
                            asset.width,
                            asset.height
                        ))
                        .color(SILVER_MUTED)
                        .size(10.5),
                    );
                    ui.add_space(4.0);
                    ui.horizontal_wrapped(|ui| {
                        if asset.kind == MediaKind::Audio {
                            for a_idx in 0..a_tracks.min(4) {
                                if ui
                                    .small_button(
                                        RichText::new(format!("+A{}", a_idx + 1))
                                            .color(TRACK_AUDIO_ROSE),
                                    )
                                    .clicked()
                                {
                                    state.add_asset_to_audio_track(&asset, a_idx);
                                }
                            }
                        } else {
                            for v_idx in 0..v_tracks.min(4) {
                                let col = if v_idx == 0 {
                                    TRACK_VIDEO_BLUE
                                } else {
                                    TRACK_OVERLAY_CYAN
                                };
                                if ui
                                    .small_button(
                                        RichText::new(format!("+V{}", v_idx + 1)).color(col),
                                    )
                                    .clicked()
                                {
                                    state.add_asset_to_video_track(&asset, v_idx);
                                }
                            }
                        }
                    });
                });
            ui.add_space(5.0);
        }
    });
}

fn render_text_presets_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let presets = [
        ("Cinema Title", "CINEMA TITLE"),
        ("Lower Third", "Speaker Name • Creator"),
        ("Subscribe Badge", "SUBSCRIBE & HIT BELL"),
        ("Chapter Card", "PART 01 — INTRODUCTION"),
        ("Minimal Caption", "Subtitle caption text"),
    ];
    for (label, sample) in presets {
        if ui
            .add_sized(
                [ui.available_width(), 30.0],
                egui::Button::new(RichText::new(format!("+ {label}")).color(TRACK_TITLE_EMERALD))
                    .fill(OBSIDIAN_BG),
            )
            .clicked()
        {
            state.add_text_overlay(sample);
        }
        ui.add_space(4.0);
    }
}

fn render_transitions_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.add(
        egui::TextEdit::singleline(&mut state.search_query).hint_text("Search 50 transitions…"),
    );
    ui.add_space(4.0);
    ui.horizontal_wrapped(|ui| {
        for &cat in TRANSITION_CATEGORIES {
            if tab_chip(ui, cat, state.transition_category == cat) {
                state.transition_category = cat.to_string();
            }
        }
    });
    ui.add_space(5.0);
    let active_tr = state
        .selected_video_clip()
        .and_then(|c| c.transition_id.clone());
    let q = state.search_query.trim().to_ascii_lowercase();

    egui::ScrollArea::vertical().show(ui, |ui| {
        for tr in TRANSITIONS_50 {
            if state.transition_category != "All" && tr.category != state.transition_category {
                continue;
            }
            if !q.is_empty()
                && !tr.name.to_ascii_lowercase().contains(&q)
                && !tr.category.to_ascii_lowercase().contains(&q)
            {
                continue;
            }
            let picked = active_tr.as_deref() == Some(tr.id);
            let btn = egui::Button::new(
                RichText::new(format!("{}  ·  {}", tr.name, tr.category))
                    .color(if picked { ON_LIME } else { CHALK_WHITE })
                    .size(11.5),
            )
            .fill(if picked { ELECTRIC_LIME } else { OBSIDIAN_BG });
            if ui.add_sized([ui.available_width(), 26.0], btn).clicked() {
                if state.selected_video_id().is_some() {
                    state.push_undo_snapshot();
                    if let Some(c) = state.selected_video_clip_mut() {
                        c.transition_id = Some(tr.id.to_string());
                    }
                    state.status_banner = format!("Applied transition: {}", tr.name);
                } else {
                    state.status_banner = "Select a video clip on the timeline first".to_string();
                }
            }
            ui.add_space(3.0);
        }
    });
}

fn render_effects_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.add(
        egui::TextEdit::singleline(&mut state.search_query).hint_text("Search 60 visual effects…"),
    );
    ui.add_space(4.0);
    ui.horizontal_wrapped(|ui| {
        for &cat in EFFECT_CATEGORIES {
            if tab_chip(ui, cat, state.effect_category == cat) {
                state.effect_category = cat.to_string();
            }
        }
    });
    ui.add_space(5.0);
    let active_fx = state
        .selected_video_clip()
        .and_then(|c| c.effect_id.clone());
    let q = state.search_query.trim().to_ascii_lowercase();

    if ui
        .add_sized(
            [ui.available_width(), 24.0],
            egui::Button::new(
                RichText::new("Clear Effect (Original)")
                    .color(SILVER_MUTED)
                    .size(11.0),
            )
            .fill(ACTIVE_RAIL),
        )
        .clicked()
    {
        if state.selected_video_id().is_some() {
            state.push_undo_snapshot();
            if let Some(c) = state.selected_video_clip_mut() {
                c.effect_id = None;
            }
        }
    }
    ui.add_space(4.0);

    egui::ScrollArea::vertical().show(ui, |ui| {
        for fx in EFFECTS_60 {
            if state.effect_category != "All" && fx.category != state.effect_category {
                continue;
            }
            if !q.is_empty()
                && !fx.name.to_ascii_lowercase().contains(&q)
                && !fx.category.to_ascii_lowercase().contains(&q)
            {
                continue;
            }
            let picked = active_fx.as_deref() == Some(fx.id);
            let btn = egui::Button::new(
                RichText::new(format!("{}  ·  {}", fx.name, fx.category))
                    .color(if picked { ON_LIME } else { CHALK_WHITE })
                    .size(11.5),
            )
            .fill(if picked { ELECTRIC_LIME } else { OBSIDIAN_BG });
            if ui.add_sized([ui.available_width(), 26.0], btn).clicked() {
                if state.selected_video_id().is_some() {
                    state.push_undo_snapshot();
                    if let Some(c) = state.selected_video_clip_mut() {
                        c.effect_id = Some(fx.id.to_string());
                    }
                    state.status_banner = format!("Applied live effect: {}", fx.name);
                } else {
                    state.status_banner = "Select a video clip on the timeline first".to_string();
                }
            }
            ui.add_space(3.0);
        }
    });
}

pub fn render_center_preview_card(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        // Preview Top Telemetry Bar
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Preview")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(13.0),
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
                    let active = state.project.aspect_ratio == *aspect;
                    if tab_chip(ui, aspect.label(), active) {
                        state.project.aspect_ratio = *aspect;
                    }
                }
                let proxy_lbl = if state.settings.use_proxies_for_preview {
                    "720p Proxy ON"
                } else {
                    "Original 4K"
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

        ui.add_space(6.0);

        // Centered Aspect-Ratio GPU Stage
        let transport_h = 44.0;
        let avail = ui.available_size();
        let stage_area_h = (avail.y - transport_h).max(140.0);
        let (outer_rect, _) =
            ui.allocate_exact_size(Vec2::new(avail.x, stage_area_h), egui::Sense::hover());
        let painter = ui.painter();
        painter.rect(
            outer_rect,
            CornerRadius::same(8),
            Color32::BLACK,
            Stroke::new(1.0, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        let target_ratio = state.project.aspect_ratio.ratio();
        let inner_pad = 10.0;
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
            CornerRadius::same(4),
            Stroke::new(1.0, Color32::from_rgb(0x2A, 0x32, 0x44)),
            StrokeKind::Inside,
        );

        let active_placed = state
            .project
            .active_seq()
            .topmost_video_at(state.playhead_ms);
        if let Some(placed) = active_placed {
            let local_ms = state.playhead_ms.saturating_sub(placed.start_ms);
            let eval = evaluate_clip_transform(&placed.clip, local_ms);

            // Dead-center calculation: offset (0.5, 0.5) places video DEAD CENTER inside canvas_rect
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

                if state.selected_video_id().as_deref() == Some(placed.clip.id.as_str()) {
                    ui.painter().rect_stroke(
                        clipped_rect,
                        CornerRadius::same(2),
                        Stroke::new(1.5, ELECTRIC_LIME),
                        StrokeKind::Inside,
                    );
                }
            }
        } else {
            let msg = if let Some(err) = mpv_error {
                format!(
                    "GPU Preview Standby\n({err})\nImport media into Media Bin and click +V1"
                )
            } else {
                "Import media into Media Bin, then click +V1 or +V2 to preview".to_string()
            };
            ui.painter().text(
                canvas_rect.center(),
                Align2::CENTER_CENTER,
                msg,
                FontId::proportional(13.0),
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
                let scaled_sz = (ov.font_size_px * (canvas_h / 720.0)).clamp(12.0, 48.0);
                let galley = ui.painter().layout_no_wrap(
                    ov.text.clone(),
                    FontId::proportional(scaled_sz),
                    col,
                );
                let text_rect =
                    Rect::from_center_size(pos, galley.size() + Vec2::new(16.0, 8.0));
                if ov.background_plate {
                    ui.painter().rect_filled(
                        text_rect,
                        CornerRadius::same(6),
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

        // Live Brand Watermark Preview
        if state.project.watermark.enabled && !state.project.watermark.text.trim().is_empty() {
            let wm = &state.project.watermark;
            let (align, pos) = match wm.position {
                WatermarkPosition::TopLeft => (
                    Align2::LEFT_TOP,
                    Pos2::new(canvas_rect.left() + 14.0, canvas_rect.top() + 12.0),
                ),
                WatermarkPosition::TopRight => (
                    Align2::RIGHT_TOP,
                    Pos2::new(canvas_rect.right() - 14.0, canvas_rect.top() + 12.0),
                ),
                WatermarkPosition::BottomLeft => (
                    Align2::LEFT_BOTTOM,
                    Pos2::new(canvas_rect.left() + 14.0, canvas_rect.bottom() - 12.0),
                ),
                WatermarkPosition::BottomRight => (
                    Align2::RIGHT_BOTTOM,
                    Pos2::new(canvas_rect.right() - 14.0, canvas_rect.bottom() - 12.0),
                ),
                WatermarkPosition::Center => (Align2::CENTER_CENTER, canvas_rect.center()),
            };
            let alpha = (wm.opacity.clamp(0.1, 1.0) * 255.0).round() as u8;
            ui.painter().text(
                pos,
                align,
                wm.text.trim(),
                FontId::proportional((wm.font_size * 0.75).clamp(11.0, 28.0)),
                Color32::from_rgba_unmultiplied(244, 245, 247, alpha),
            );
        }

        ui.add_space(6.0);

        // Transport Controls Row
        let total_ms = state.project.active_seq().total_duration_ms();
        ui.horizontal(|ui| {
            ui.label(
                RichText::new(format!(
                    "{}  /  {}",
                    format_timecode(state.playhead_ms, 30),
                    format_timecode(total_ms, 30)
                ))
                .monospace()
                .color(ELECTRIC_LIME)
                .size(12.0),
            );

            ui.with_layout(
                egui::Layout::centered_and_justified(egui::Direction::LeftToRight),
                |ui| {
                    ui.horizontal(|ui| {
                        if ui.button("|◀").on_hover_text("Jump to Start").clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(0, false, g.as_mut());
                            }
                        }
                        if ui.button("◀").on_hover_text("Step Back 1 Frame").clicked() {
                            let next = state.playhead_ms.saturating_sub(33);
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next, false, g.as_mut());
                            }
                        }
                        let play_label = if state.is_playing {
                            " ⏸ Pause "
                        } else {
                            " ▶ Play "
                        };
                        let play_btn = egui::Button::new(
                            RichText::new(play_label).strong().color(ON_LIME).size(12.5),
                        )
                        .fill(ELECTRIC_LIME)
                        .corner_radius(CornerRadius::same(16));
                        if ui.add(play_btn).clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.toggle_play_pause(g.as_mut());
                            }
                        }
                        if ui
                            .button("▶")
                            .on_hover_text("Step Forward 1 Frame")
                            .clicked()
                        {
                            let next = state.playhead_ms + 33;
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next, false, g.as_mut());
                            }
                        }
                        if ui.button("▶|").on_hover_text("Jump to End").clicked() {
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(total_ms, false, g.as_mut());
                            }
                        }
                    });
                },
            );
        });
    });
}

pub fn render_right_inspector_card(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.label(
            RichText::new("Inspector")
                .strong()
                .color(CHALK_WHITE)
                .size(13.0),
        );
        ui.add_space(6.0);

        ui.horizontal_wrapped(|ui| {
            if tab_chip(ui, "Clip", state.inspector_tab == InspectorTab::Clip) {
                state.inspector_tab = InspectorTab::Clip;
            }
            if tab_chip(
                ui,
                "Brand & Outro",
                state.inspector_tab == InspectorTab::BrandOutro,
            ) {
                state.inspector_tab = InspectorTab::BrandOutro;
            }
            if tab_chip(
                ui,
                "FX & Color",
                state.inspector_tab == InspectorTab::FxAndSfx,
            ) {
                state.inspector_tab = InspectorTab::FxAndSfx;
            }
            if tab_chip(
                ui,
                "Audio Pro",
                state.inspector_tab == InspectorTab::AudioPro,
            ) {
                state.inspector_tab = InspectorTab::AudioPro;
            }
            if tab_chip(ui, "AI Keys", state.inspector_tab == InspectorTab::LocalAi) {
                state.inspector_tab = InspectorTab::LocalAi;
            }
        });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(6.0);

        egui::ScrollArea::vertical().show(ui, |ui| match state.inspector_tab {
            InspectorTab::Clip => render_clip_inspector(ui, state),
            InspectorTab::BrandOutro => render_brand_outro_inspector(ui, state),
            InspectorTab::FxAndSfx => render_fx_color_inspector(ui, state),
            InspectorTab::AudioPro => render_audio_pro_inspector(ui, state),
            InspectorTab::LocalAi => render_ai_keys_inspector(ui, state),
        });
    });
}

fn render_clip_inspector(ui: &mut egui::Ui, state: &mut LumaCutState) {
    match state.selection.clone() {
        Selection::Video(id) => {
            if let Some(clip) = state
                .project
                .active_seq_mut()
                .video_clips
                .iter_mut()
                .find(|c| c.id == id)
            {
                ui.label(
                    RichText::new(&clip.display_name)
                        .strong()
                        .color(ELECTRIC_LIME)
                        .size(12.5),
                );
                ui.label(
                    RichText::new(format!(
                        "Track V{} • {}×{} • Keyframes: {}",
                        clip.track_index + 1,
                        clip.width,
                        clip.height,
                        clip.keyframes.len()
                    ))
                    .color(SILVER_MUTED)
                    .size(11.0),
                );
                ui.add_space(6.0);

                ui.add(egui::Slider::new(&mut clip.scale, 0.15..=2.5).text("Scale"));
                ui.add(egui::Slider::new(&mut clip.rotation_deg, -180.0..=180.0).text("Rotation°"));
                ui.add(
                    egui::Slider::new(&mut clip.offset_x_norm, 0.0..=1.0)
                        .text("Pos X (0.5 = Center)"),
                );
                ui.add(
                    egui::Slider::new(&mut clip.offset_y_norm, 0.0..=1.0)
                        .text("Pos Y (0.5 = Center)"),
                );
                ui.add(egui::Slider::new(&mut clip.opacity, 0.0..=1.0).text("Opacity"));
                ui.add(egui::Slider::new(&mut clip.speed, 0.25..=4.0).text("Speed ×"));

                ui.add_space(6.0);
                ui.horizontal_wrapped(|ui| {
                    if ui.small_button("Center Full").clicked() {
                        clip.scale = 1.0;
                        clip.offset_x_norm = 0.5;
                        clip.offset_y_norm = 0.5;
                        clip.rotation_deg = 0.0;
                    }
                    if ui.small_button("PiP Top-R").clicked() {
                        clip.scale = 0.36;
                        clip.offset_x_norm = 0.80;
                        clip.offset_y_norm = 0.22;
                    }
                    if ui.small_button("PiP Bot-R").clicked() {
                        clip.scale = 0.36;
                        clip.offset_x_norm = 0.80;
                        clip.offset_y_norm = 0.78;
                    }
                    ui.checkbox(&mut clip.flip_h, "Flip H");
                    ui.checkbox(&mut clip.flip_v, "Flip V");
                    ui.checkbox(&mut clip.is_reversed, "Reverse");
                });
            }

            ui.add_space(8.0);
            ui.horizontal(|ui| {
                if ui
                    .add(
                        egui::Button::new(
                            RichText::new("+ ◆ Add Keyframe").strong().color(ON_LIME),
                        )
                        .fill(ELECTRIC_LIME),
                    )
                    .clicked()
                {
                    state.add_or_update_keyframe_at_playhead();
                }
                if ui.button("Split (S)").clicked() {
                    state.split_at_playhead();
                }
                if ui
                    .button(RichText::new("Delete").color(ERROR_CRIMSON))
                    .clicked()
                {
                    state.delete_selected();
                }
            });
        }
        Selection::Text(id) => {
            if let Some(ov) = state
                .project
                .active_seq_mut()
                .text_overlays
                .iter_mut()
                .find(|t| t.id == id)
            {
                ui.label(
                    RichText::new("Title Overlay")
                        .strong()
                        .color(TRACK_TITLE_EMERALD),
                );
                ui.text_edit_singleline(&mut ov.text);
                ui.add(egui::Slider::new(&mut ov.font_size_px, 16.0..=96.0).text("Font Size"));
                ui.add(egui::Slider::new(&mut ov.pos_x_norm, 0.05..=0.95).text("Pos X"));
                ui.add(egui::Slider::new(&mut ov.pos_y_norm, 0.05..=0.95).text("Pos Y"));
                ui.checkbox(&mut ov.background_plate, "Dark Backing Plate");
            }
            if ui
                .button(RichText::new("Delete Title").color(ERROR_CRIMSON))
                .clicked()
            {
                state.delete_selected();
            }
        }
        Selection::Audio(id) => {
            if let Some(a) = state
                .project
                .active_seq_mut()
                .audio_clips
                .iter_mut()
                .find(|x| x.id == id)
            {
                ui.label(
                    RichText::new(&a.display_name)
                        .strong()
                        .color(TRACK_AUDIO_ROSE),
                );
                ui.add(egui::Slider::new(&mut a.volume, 0.0..=2.0).text("Volume"));
                ui.checkbox(&mut a.is_muted, "Mute Track Clip");
            }
            if ui
                .button(RichText::new("Delete Audio").color(ERROR_CRIMSON))
                .clicked()
            {
                state.delete_selected();
            }
        }
        Selection::None => {
            ui.label(
                RichText::new("Select any Video, Title, or Audio clip on the timeline to edit transforms, keyframes, speed, and color.")
                    .color(SILVER_MUTED)
                    .size(11.5),
            );
        }
    }
}

fn render_brand_outro_inspector(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.label(
        RichText::new("Brand Watermark Overlay")
            .strong()
            .color(ELECTRIC_LIME),
    );
    ui.checkbox(
        &mut state.project.watermark.enabled,
        "Show Watermark on Preview & Export",
    );
    ui.horizontal(|ui| {
        ui.label("Text:");
        ui.text_edit_singleline(&mut state.project.watermark.text);
    });
    ui.add(egui::Slider::new(&mut state.project.watermark.opacity, 0.1..=1.0).text("Opacity"));
    ui.add(egui::Slider::new(&mut state.project.watermark.font_size, 14.0..=64.0).text("Size"));
    ui.horizontal_wrapped(|ui| {
        for pos in WatermarkPosition::ALL {
            if tab_chip(ui, pos.label(), state.project.watermark.position == pos) {
                state.project.watermark.position = pos;
            }
        }
    });

    ui.add_space(10.0);
    ui.separator();
    ui.add_space(6.0);
    ui.label(
        RichText::new("Outro Templates (Drop at End)")
            .strong()
            .color(CHALK_WHITE),
    );
    for tpl in OUTRO_TEMPLATES {
        if ui
            .add_sized(
                [ui.available_width(), 28.0],
                egui::Button::new(
                    RichText::new(format!("+ Drop: {}", tpl.name)).color(CHALK_WHITE),
                )
                .fill(OBSIDIAN_BG),
            )
            .clicked()
        {
            state.drop_outro_template_at_end(tpl);
        }
        ui.add_space(3.0);
    }
}

fn render_fx_color_inspector(ui: &mut egui::Ui, state: &mut LumaCutState) {
    if let Some(clip) = state.selected_video_clip_mut() {
        ui.label(
            RichText::new("Live GPU Color Grading")
                .strong()
                .color(ELECTRIC_LIME),
        );
        ui.add(egui::Slider::new(&mut clip.brightness, -0.5..=0.5).text("Brightness"));
        ui.add(egui::Slider::new(&mut clip.contrast, 0.2..=2.2).text("Contrast"));
        ui.add(egui::Slider::new(&mut clip.saturation, 0.0..=2.2).text("Saturation"));
        ui.add_space(6.0);
        ui.label(
            RichText::new("Chroma Key (Green Screen)")
                .strong()
                .color(TRACK_TITLE_EMERALD),
        );
        ui.checkbox(&mut clip.chroma_key_enabled, "Enable Chroma Key on Export");
        ui.add(
            egui::Slider::new(&mut clip.chroma_key_similarity, 0.05..=0.70).text("Key Tolerance"),
        );
        if ui.small_button("Reset Color").clicked() {
            clip.brightness = 0.0;
            clip.contrast = 1.0;
            clip.saturation = 1.0;
        }
    } else {
        ui.label(
            RichText::new("Select a video clip to adjust color grading & chroma key.")
                .color(SILVER_MUTED),
        );
    }
}

fn render_audio_pro_inspector(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.checkbox(
        &mut state.project.mute_all_imported_videos,
        "Mute All Imported Videos Globally",
    );
    ui.add_space(6.0);
    if let Some(clip) = state.selected_video_clip_mut() {
        ui.label(
            RichText::new("Clip Audio & Voice Cleanup")
                .strong()
                .color(TRACK_AUDIO_ROSE),
        );
        ui.add(egui::Slider::new(&mut clip.volume, 0.0..=2.0).text("Clip Gain"));
        ui.checkbox(&mut clip.is_muted, "Mute Selected Clip");
        ui.checkbox(
            &mut clip.voice_cleanup,
            "One-Switch Voice Denoise + Loudnorm",
        );
    } else {
        ui.label(
            RichText::new("Select a video clip for per-clip gain & voice cleanup.")
                .color(SILVER_MUTED),
        );
    }
}

fn render_ai_keys_inspector(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.label(
        RichText::new("Optional AI Provider Keys (TTS & Multilingual Captions)")
            .strong()
            .color(ELECTRIC_LIME),
    );
    ui.label(
        RichText::new("Stored locally on your PC. Core editing works 100% offline.")
            .color(SILVER_MUTED)
            .size(11.0),
    );
    ui.add_space(6.0);
    ui.label("Gemini API Key:");
    ui.add(egui::TextEdit::singleline(&mut state.settings.ai_config.gemini_api_key).password(true));
    ui.label("OpenAI API Key:");
    ui.add(egui::TextEdit::singleline(&mut state.settings.ai_config.openai_api_key).password(true));
    ui.label("ElevenLabs API Key:");
    ui.add(
        egui::TextEdit::singleline(&mut state.settings.ai_config.elevenlabs_api_key).password(true),
    );
    ui.add_space(6.0);
    ui.label("Auto-Caption Output Mode:");
    for mode in [
        "Native Audio Language",
        "Romanized English (Pronunciation)",
        "Translated English",
    ] {
        if tab_chip(ui, mode, state.settings.ai_config.caption_mode == mode) {
            state.settings.ai_config.caption_mode = mode.to_string();
        }
    }
    ui.add_space(6.0);
    if ui.button("Save AI Keys Locally").clicked() {
        state.persist_settings();
        state.status_banner = "Saved AI provider settings locally".to_string();
    }
}

pub fn render_welcome_hub_modal(ctx: &egui::Context, state: &mut LumaCutState) {
    if !state.show_welcome_hub {
        return;
    }
    egui::Window::new("LumaCut Studio — Native Rust Windows Hub")
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(560.0, 340.0))
        .show(ctx, |ui| {
            ui.label(
                RichText::new("100% Local Native Rust Video Editor • Direct3D 11 / Vulkan GPU")
                    .color(ELECTRIC_LIME)
                    .strong()
                    .size(14.0),
            );
            ui.label(
                RichText::new("Zero-lag hardware-accelerated libmpv playback, multi-track layering, 50 transitions, 60 effects, keyframes with visual easing curves, and automatic 4K proxies.")
                    .color(SILVER_MUTED)
                    .size(11.5),
            );
            ui.add_space(12.0);
            ui.label(RichText::new("Start New Project").strong().color(CHALK_WHITE));
            ui.horizontal(|ui| {
                for aspect in AspectRatio::ALL {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new(format!("New {}", aspect.label()))
                                    .color(ON_LIME)
                                    .strong(),
                            )
                            .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        state.new_project(aspect);
                    }
                }
            });

            ui.add_space(12.0);
            ui.separator();
            ui.add_space(8.0);
            ui.label(RichText::new("Recent Projects").strong().color(CHALK_WHITE));
            let recents = state.settings.recent_projects.clone();
            if recents.is_empty() {
                ui.label(RichText::new("No recent projects yet.").color(SLATE_DIM));
            } else {
                for path_str in recents.iter().take(5) {
                    if ui.link(path_str).clicked() {
                        state.open_project_file(std::path::PathBuf::from(path_str));
                    }
                }
            }
            ui.add_space(12.0);
            ui.horizontal(|ui| {
                if ui.button("Continue Current Workspace").clicked() {
                    state.show_welcome_hub = false;
                }
                if ui.button("Open Existing Project…").clicked() {
                    if let Some(p) = rfd::FileDialog::new()
                        .add_filter("LumaCut Project", &["json", "lumacut"])
                        .pick_file()
                    {
                        state.open_project_file(p);
                    }
                }
            });
        });
}

pub fn render_export_modal(ctx: &egui::Context, state: &mut LumaCutState, ffmpeg: &FfmpegService) {
    if !state.show_export_modal {
        return;
    }
    let mut open = state.show_export_modal;
    egui::Window::new("Export Video & Presets")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(540.0, 420.0))
        .show(ctx, |ui| {
            ui.label(
                RichText::new("All exports read directly from your ORIGINAL 4K source files.")
                    .color(ELECTRIC_LIME)
                    .size(11.5),
            );
            ui.add_space(6.0);

            let presets = state.all_export_presets();
            egui::ScrollArea::vertical().max_height(155.0).show(ui, |ui| {
                for p in presets {
                    let selected = state.selected_export_preset_id == p.id;
                    ui.horizontal(|ui| {
                        let btn = egui::Button::new(
                            RichText::new(format!(
                                "{}  ({}×{} @ {}fps · {})",
                                p.name,
                                p.width,
                                p.height,
                                p.fps,
                                p.codec.label()
                            ))
                            .color(if selected { ON_LIME } else { CHALK_WHITE }),
                        )
                        .fill(if selected { ELECTRIC_LIME } else { OBSIDIAN_BG });
                        if ui
                            .add_sized(
                                [
                                    ui.available_width() - if p.is_custom { 34.0 } else { 0.0 },
                                    26.0,
                                ],
                                btn,
                            )
                            .clicked()
                        {
                            state.selected_export_preset_id = p.id.clone();
                        }
                        if p.is_custom && ui.small_button("✕").clicked() {
                            state.delete_custom_export_preset(&p.id);
                        }
                    });
                    ui.add_space(3.0);
                }
            });

            ui.add_space(6.0);
            ui.separator();
            ui.label(
                RichText::new("Save New Custom Preset")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(12.0),
            );
            ui.horizontal(|ui| {
                ui.text_edit_singleline(&mut state.new_preset_name);
                ui.add(egui::DragValue::new(&mut state.new_preset_w).range(320..=7680).prefix("W:"));
                ui.add(egui::DragValue::new(&mut state.new_preset_h).range(240..=4320).prefix("H:"));
                ui.add(egui::DragValue::new(&mut state.new_preset_fps).range(24..=60).suffix("fps"));
                if ui.button("Save Preset").clicked() {
                    state.save_custom_export_preset();
                }
            });
            ui.horizontal(|ui| {
                for c in VideoCodec::ALL {
                    if tab_chip(ui, c.label(), state.new_preset_codec == c) {
                        state.new_preset_codec = c;
                    }
                }
            });

            ui.add_space(10.0);
            match &state.export_status {
                ExportUiStatus::Idle => {}
                ExportUiStatus::Running { fraction, message } => {
                    ui.add(egui::ProgressBar::new(*fraction).text(message.as_str()));
                    if ui
                        .button(RichText::new("Cancel Export").color(ERROR_CRIMSON))
                        .clicked()
                    {
                        ffmpeg.cancel_export();
                    }
                }
                ExportUiStatus::Done { output_path } => {
                    ui.label(
                        RichText::new(format!("✓ Saved: {output_path}")).color(ELECTRIC_LIME),
                    );
                }
                ExportUiStatus::Error { message } => {
                    ui.label(RichText::new(message).color(ERROR_CRIMSON));
                }
            }

            ui.add_space(8.0);
            let active_preset = state.active_export_preset();
            let is_running = matches!(state.export_status, ExportUiStatus::Running { .. });
            if ui
                .add_enabled(
                    !is_running,
                    egui::Button::new(
                        RichText::new(format!("Export MP4 ({})", active_preset.name))
                            .strong()
                            .color(ON_LIME),
                    )
                    .fill(ELECTRIC_LIME),
                )
                .clicked()
            {
                if let Some(out) = rfd::FileDialog::new()
                    .set_file_name(format!("{}.mp4", state.project.title.replace(' ', "_")))
                    .add_filter("MP4 Video", &["mp4"])
                    .save_file()
                {
                    ffmpeg.start_export_async(
                        state.project.clone(),
                        active_preset,
                        out,
                        state.settings.hw_encode_enabled,
                    );
                }
            }
        });
    state.show_export_modal = open;
}

pub fn render_settings_modal(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    if !state.show_settings_modal {
        return;
    }
    let mut open = state.show_settings_modal;
    egui::Window::new("LumaCut Studio — Windows GPU & Performance Settings")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(470.0, 290.0))
        .show(ctx, |ui| {
            ui.label(
                RichText::new("Windows Hardware Video Decoding (libmpv)")
                    .strong()
                    .color(ELECTRIC_LIME),
            );
            ui.add_space(4.0);
            for profile in HwAccelProfile::ALL {
                let active = state.settings.hw_accel_profile == profile;
                if tab_chip(ui, profile.label(), active) {
                    state.settings.hw_accel_profile = profile;
                    if let Ok(mut guard) = mpv_arc.lock() {
                        if let Some(ref mut player) = *guard {
                            player.set_hw_accel_profile(profile);
                        }
                    }
                    state.persist_settings();
                    state.status_banner = format!("GPU decode switched to {}", profile.label());
                }
                ui.add_space(3.0);
            }

            ui.add_space(8.0);
            ui.separator();
            ui.add_space(6.0);

            ui.checkbox(
                &mut state.settings.hw_encode_enabled,
                "GPU Hardware Export Encoding (NVENC / AMF / QSV)",
            );
            ui.checkbox(
                &mut state.settings.use_proxies_for_preview,
                "Auto 720p Proxies for 4K Media (Exports stay full 4K)",
            );
            ui.add_space(10.0);
            if ui.button("Save Settings").clicked() {
                state.persist_settings();
                state.status_banner = "Performance settings saved".to_string();
            }
        });
    state.show_settings_modal = open;
}

pub fn pill_badge(ui: &mut egui::Ui, label: &str, fg: Color32, bg: Color32) -> egui::Response {
    egui::Frame::new()
        .fill(bg)
        .stroke(Stroke::new(1.0, fg.linear_multiply(0.45)))
        .corner_radius(CornerRadius::same(10))
        .inner_margin(egui::Margin::symmetric(8, 2))
        .show(ui, |ui| {
            ui.label(RichText::new(label).color(fg).size(10.5).strong());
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
    .fill(if active { ELECTRIC_LIME } else { ACTIVE_RAIL })
    .corner_radius(CornerRadius::same(6));
    ui.add(btn).clicked()
}

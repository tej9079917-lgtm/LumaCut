use crate::catalog::{
    find_effect, find_transition, AUDIO_PRESETS_16, EFFECTS_60, EFFECT_CATEGORIES, OUTRO_TEMPLATES,
    TRANSITIONS_50, TRANSITION_CATEGORIES,
};
use crate::editor_state::{
    InspectorTab, LibraryTab, LumaCutState, MediaSortMode, RightDockMode, Selection,
};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    build_title_preset_overlay, evaluate_clip_transform, format_hex_rgb, format_timecode, new_id,
    parse_hex_rgb, AspectRatio, CompositeMode, EasingCurve, KeyframeProperty, LogoEntrancePreset,
    LogoFrameShape, MediaAsset, MediaKind, OutroBgStyle, OutroExitMotion, OutroFontStyle,
    OutroIconKind, OutroMotion, OutroPlatform, SubtitleCue, SubtitleKeyframe,
    SubtitleTransitionKind, TextAppearEffect, TextOverlay, VideoClip, WatermarkPosition,
    TITLE_PRESET_CATEGORIES, TITLE_PRESET_CAT_OF, TITLE_PRESET_LABELS,
};
use crate::subtitles::{format_srt, parse_subtitles};
use crate::theme::{
    inset_panel_frame, parse_hex_color, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE,
    ELECTRIC_LIME, ELEVATED_CTRL, GRAPHITE_CANVAS, ON_LIME, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM,
    TRACK_AUDIO_EMERALD, TRACK_AUDIO_FILL, TRACK_OVERLAY_CYAN, TRACK_SUBTITLE_TEAL,
    TRACK_TITLE_AMBER, TRACK_VFX_VIOLET, TRACK_VIDEO_BLUE, TRACK_VIDEO_FILL,
};
use crate::ui_outro_builder::{
    render_animated_overlay_on_canvas, render_logo_studio_panel, render_outro_builder_panel,
};
use crate::ui_panels::{pill_badge, render_center_preview_card, tab_chip};
use crate::ui_timeline::render_bottom_timeline_card;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

/// Workspace 3: EDIT — Pure Media Pool with Real Video Thumbnails on Left,
/// Dead-Centered GPU Viewer in Center, Right-Side Tabbed Dock (`Inspector | Library: Trans/FX/Titles/Outros`),
/// and Multi-Layer Timeline + Inline Mixer on Bottom.
pub fn render_edit_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    // Bottom Multi-Track Timeline & Keyframe Curve Card
    egui::TopBottomPanel::bottom("ws_edit_timeline")
        .resizable(true)
        .default_height(280.0)
        .min_height(190.0)
        .max_height(480.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_bottom_timeline_card(ui, state, mpv_arc);
        });

    // Left Resizable Pure Media Pool (modeled on Screenshots 3 & 4 — NO Transitions/FX/Titles here)
    if state.show_media_pool {
        egui::SidePanel::left("ws_edit_left")
            .resizable(true)
            .default_width(325.0)
            .min_width(265.0)
            .max_width(470.0)
            .frame(
                egui::Frame::new()
                    .fill(GRAPHITE_CANVAS)
                    .inner_margin(egui::Margin::symmetric(5, 4)),
            )
            .show(ctx, |ui| {
                render_edit_media_pool_panel(ui, state, ffmpeg);
            });
    }

    // Right Resizable Dock: Tabbed between `Inspector` (6 expanded tabs) and `Library` (Trans / FX / Titles / Outros)
    if state.show_inspector {
        egui::SidePanel::right("ws_edit_inspector")
            .resizable(true)
            .default_width(345.0)
            .min_width(280.0)
            .max_width(480.0)
            .frame(
                egui::Frame::new()
                    .fill(GRAPHITE_CANVAS)
                    .inner_margin(egui::Margin::symmetric(5, 4)),
            )
            .show(ctx, |ui| {
                render_edit_right_dock(ui, state, ffmpeg);
            });
    }

    // Center Dead-Centered GPU libmpv Viewer
    egui::CentralPanel::default()
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(2, 4)),
        )
        .show(ctx, |ui| {
            render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, false);
        });
}

/// Pure Media Pool matching Screenshots 3 & 4:
/// Left category tree (`Media`: All media/Video/Audio/Images + `Generated`: Speech/Processed),
/// Right grid with dashed `⬇ Import` button, sort dropdown, and real 16:9 video preview thumbnail cards.
fn render_edit_media_pool_panel(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        let all_count = state.project.media_bin.len();
        let vid_count = state
            .project
            .media_bin
            .iter()
            .filter(|a| a.kind == MediaKind::Video)
            .count();
        let aud_count = state
            .project
            .media_bin
            .iter()
            .filter(|a| a.kind == MediaKind::Audio)
            .count();
        let img_count = state
            .project
            .media_bin
            .iter()
            .filter(|a| a.kind == MediaKind::Image)
            .count();
        let speech_count = state
            .project
            .media_bin
            .iter()
            .filter(|a| a.generated_category.as_deref() == Some("speech"))
            .count();
        let proc_count = state
            .project
            .media_bin
            .iter()
            .filter(|a| a.generated_category.as_deref() == Some("processed"))
            .count();

        let avail = ui.available_size();
        let tree_w = 104.0_f32.min(avail.x * 0.36).max(88.0);
        let grid_w = (avail.x - tree_w - 10.0).max(140.0);

        ui.horizontal_top(|ui| {
            // Left Column: Category Tree (`Media` + `Generated`)
            ui.vertical(|ui| {
                ui.set_width(tree_w);
                ui.set_min_height(avail.y);

                ui.label(
                    RichText::new("▾  Media")
                        .color(SILVER_MUTED)
                        .strong()
                        .size(11.0),
                );
                ui.add_space(4.0);

                for (key, lbl, count) in [
                    ("all", "All media", all_count),
                    ("video", "Video", vid_count),
                    ("audio", "Audio", aud_count),
                    ("images", "Images", img_count),
                ] {
                    if media_tree_row(ui, lbl, count, state.media_pool_category == key) {
                        state.media_pool_category = key.to_string();
                    }
                }

                ui.add_space(10.0);
                ui.label(
                    RichText::new("▾  Generated")
                        .color(SILVER_MUTED)
                        .strong()
                        .size(11.0),
                );
                ui.add_space(4.0);

                for (key, lbl, count) in [
                    ("speech", "Speech", speech_count),
                    ("processed", "Processed", proc_count),
                ] {
                    if media_tree_row(ui, lbl, count, state.media_pool_category == key) {
                        state.media_pool_category = key.to_string();
                    }
                }
            });

            // Subtle vertical hairline divider matching Screenshots 3 & 4
            let (sep_rect, _) =
                ui.allocate_exact_size(Vec2::new(1.0, avail.y.max(120.0)), egui::Sense::hover());
            ui.painter()
                .rect_filled(sep_rect, CornerRadius::ZERO, BORDER_HAIRLINE);

            ui.add_space(4.0);

            // Right Column: Dashed Import button + Sort dropdown + 16:9 Rounded Thumbnail Grid
            ui.vertical(|ui| {
                ui.set_width(grid_w);

                // Top Row: Dashed rounded `⬇ Import` + Sort dropdown
                ui.horizontal(|ui| {
                    let import_w = (grid_w - 86.0).clamp(96.0, 145.0);
                    let (imp_rect, imp_resp) =
                        ui.allocate_exact_size(Vec2::new(import_w, 30.0), egui::Sense::click());
                    draw_dashed_import_button(
                        &ui.painter_at(imp_rect),
                        imp_rect,
                        imp_resp.hovered(),
                    );
                    if imp_resp
                        .on_hover_text("Import Video, Images, or Audio files")
                        .clicked()
                    {
                        import_any_media_dialog(ffmpeg);
                    }

                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        egui::ComboBox::from_id_salt("media_pool_sort_combo")
                            .width(74.0)
                            .selected_text(state.media_sort_mode.label())
                            .show_ui(ui, |ui| {
                                for m in MediaSortMode::ALL {
                                    ui.selectable_value(&mut state.media_sort_mode, m, m.label());
                                }
                            });
                    });
                });

                ui.add_space(8.0);

                // Filter & sort media items
                let cat = state.media_pool_category.clone();
                let mut assets: Vec<MediaAsset> = state
                    .project
                    .media_bin
                    .iter()
                    .filter(|a| match cat.as_str() {
                        "video" => a.kind == MediaKind::Video,
                        "audio" => a.kind == MediaKind::Audio,
                        "images" => a.kind == MediaKind::Image,
                        "speech" => a.generated_category.as_deref() == Some("speech"),
                        "processed" => a.generated_category.as_deref() == Some("processed"),
                        _ => true,
                    })
                    .cloned()
                    .collect();

                match state.media_sort_mode {
                    MediaSortMode::Recent => {}
                    MediaSortMode::NameAsc => {
                        assets.sort_by(|a, b| {
                            a.display_name
                                .to_ascii_lowercase()
                                .cmp(&b.display_name.to_ascii_lowercase())
                        });
                    }
                    MediaSortMode::DurationDesc => {
                        assets.sort_by(|a, b| b.duration_ms.cmp(&a.duration_ms));
                    }
                }

                let v_tracks = state.project.active_seq().effective_video_tracks();
                let a_tracks = state.project.active_seq().effective_audio_tracks();

                egui::ScrollArea::vertical()
                    .id_salt("edit_media_pool_thumb_grid")
                    .show(ui, |ui| {
                        if assets.is_empty() {
                            ui.add_space(16.0);
                            ui.label(
                                RichText::new(
                                    "Click ⬇ Import above to add video, images, or audio.",
                                )
                                .color(SLATE_DIM)
                                .size(11.0),
                            );
                            return;
                        }

                        // Responsive 1-or-2 column 16:9 thumbnail cards
                        let card_w = if grid_w >= 310.0 {
                            ((grid_w - 14.0) * 0.5).clamp(135.0, 195.0)
                        } else {
                            (grid_w - 6.0).clamp(135.0, 240.0)
                        };
                        let thumb_h = (card_w * 9.0 / 16.0).clamp(76.0, 128.0);

                        let mut add_video_req: Option<(MediaAsset, usize)> = None;
                        let mut add_audio_req: Option<(MediaAsset, usize)> = None;
                        let mut select_asset_req: Option<String> = None;

                        ui.horizontal_wrapped(|ui| {
                            ui.spacing_mut().item_spacing = Vec2::new(8.0, 10.0);
                            for asset in &assets {
                                let is_sel = state.selected_media_asset_id.as_deref()
                                    == Some(asset.id.as_str());
                                let tex_id = if asset.kind != MediaKind::Audio {
                                    state.thumbnails.get_or_request(
                                        ui.ctx(),
                                        ffmpeg,
                                        &asset.file_path,
                                    )
                                } else {
                                    None
                                };

                                ui.vertical(|ui| {
                                    ui.set_width(card_w);

                                    // 16:9 Rounded Preview Frame matching Screenshots 3 & 4
                                    let (thumb_rect, resp) = ui.allocate_exact_size(
                                        Vec2::new(card_w, thumb_h),
                                        egui::Sense::click(),
                                    );
                                    let p = ui.painter_at(thumb_rect);
                                    if let Some(tid) = tex_id {
                                        p.image(
                                            tid,
                                            thumb_rect,
                                            Rect::from_min_max(Pos2::ZERO, Pos2::new(1.0, 1.0)),
                                            Color32::WHITE,
                                        );
                                    } else {
                                        p.rect_filled(
                                            thumb_rect,
                                            CornerRadius::same(7),
                                            if asset.kind == MediaKind::Audio {
                                                TRACK_AUDIO_FILL
                                            } else {
                                                TRACK_VIDEO_FILL
                                            },
                                        );
                                        if asset.kind == MediaKind::Audio {
                                            // Stylized waveform preview bars for audio clips
                                            let base_y = thumb_rect.center().y;
                                            let mut wx = thumb_rect.left() + 10.0;
                                            let mut idx = 0u32;
                                            while wx < thumb_rect.right() - 10.0 {
                                                let h = 4.0
                                                    + ((idx * 29 + asset.display_name.len() as u32)
                                                        % 18)
                                                        as f32;
                                                p.line_segment(
                                                    [
                                                        Pos2::new(wx, base_y - h),
                                                        Pos2::new(wx, base_y + h),
                                                    ],
                                                    Stroke::new(2.0_f32, TRACK_AUDIO_EMERALD),
                                                );
                                                wx += 5.0;
                                                idx += 1;
                                            }
                                        } else {
                                            p.text(
                                                thumb_rect.center(),
                                                Align2::CENTER_CENTER,
                                                format!("{}×{}", asset.width, asset.height),
                                                FontId::monospace(10.0),
                                                SILVER_MUTED,
                                            );
                                        }
                                    }

                                    // Crisp rounded border highlight on hover/selection
                                    p.rect_stroke(
                                        thumb_rect,
                                        CornerRadius::same(7),
                                        Stroke::new(
                                            if is_sel { 1.8_f32 } else { 1.0_f32 },
                                            if is_sel {
                                                ELECTRIC_LIME
                                            } else if resp.hovered() {
                                                Color32::from_rgb(0x60, 0x66, 0x74)
                                            } else {
                                                Color32::from_rgba_unmultiplied(255, 255, 255, 24)
                                            },
                                        ),
                                        StrokeKind::Inside,
                                    );

                                    // Top-left compact badge (`4K` or `720p`)
                                    if asset.proxy_file_path.is_some() || asset.is_high_res_4k() {
                                        let b_txt = if asset.proxy_file_path.is_some() {
                                            "720p"
                                        } else {
                                            "4K"
                                        };
                                        let b_col = if asset.proxy_file_path.is_some() {
                                            ELECTRIC_LIME
                                        } else {
                                            TRACK_OVERLAY_CYAN
                                        };
                                        let br = Rect::from_min_size(
                                            Pos2::new(
                                                thumb_rect.left() + 5.0,
                                                thumb_rect.top() + 5.0,
                                            ),
                                            Vec2::new(30.0, 15.0),
                                        );
                                        p.rect_filled(
                                            br,
                                            CornerRadius::same(4),
                                            Color32::from_rgba_unmultiplied(10, 12, 16, 200),
                                        );
                                        p.text(
                                            br.center(),
                                            Align2::CENTER_CENTER,
                                            b_txt,
                                            FontId::proportional(8.5),
                                            b_col,
                                        );
                                    }

                                    // Bottom-right duration pill (e.g. `3:25`, matching Screenshots 3 & 4)
                                    let dur_lbl = format_mm_ss(asset.duration_ms);
                                    let pill_r = Rect::from_min_size(
                                        Pos2::new(
                                            thumb_rect.right() - 40.0,
                                            thumb_rect.bottom() - 20.0,
                                        ),
                                        Vec2::new(35.0, 15.0),
                                    );
                                    p.rect_filled(
                                        pill_r,
                                        CornerRadius::same(4),
                                        Color32::from_rgba_unmultiplied(8, 10, 14, 215),
                                    );
                                    p.text(
                                        pill_r.center(),
                                        Align2::CENTER_CENTER,
                                        dur_lbl,
                                        FontId::monospace(9.0),
                                        CHALK_WHITE,
                                    );

                                    if resp.double_clicked() {
                                        if asset.kind == MediaKind::Audio {
                                            add_audio_req = Some((asset.clone(), 0));
                                        } else {
                                            add_video_req = Some((asset.clone(), 0));
                                        }
                                    } else if resp.clicked() {
                                        select_asset_req = Some(asset.id.clone());
                                    }

                                    // Filename beneath preview card
                                    ui.add_space(3.0);
                                    ui.label(
                                        RichText::new(truncate_str(&asset.display_name, 22))
                                            .color(CHALK_WHITE)
                                            .size(10.5),
                                    )
                                    .on_hover_text(&asset.display_name);

                                    // Quick track placement chips (`+V1`, `+V2`, or `+A1`, `+A2`)
                                    ui.horizontal_wrapped(|ui| {
                                        ui.spacing_mut().item_spacing.x = 3.0;
                                        match asset.kind {
                                            MediaKind::Audio => {
                                                let max_btn = a_tracks.min(3);
                                                for ti in 0..max_btn {
                                                    if ui
                                                        .small_button(
                                                            RichText::new(format!("+A{}", ti + 1))
                                                                .color(TRACK_AUDIO_EMERALD)
                                                                .size(9.5),
                                                        )
                                                        .clicked()
                                                    {
                                                        add_audio_req = Some((asset.clone(), ti));
                                                    }
                                                }
                                            }
                                            MediaKind::Video | MediaKind::Image => {
                                                let max_btn = v_tracks.min(3);
                                                for ti in 0..max_btn {
                                                    let lbl = format!("+V{}", ti + 1);
                                                    let col = if ti == 0 {
                                                        ELECTRIC_LIME
                                                    } else {
                                                        TRACK_VIDEO_BLUE
                                                    };
                                                    if ui
                                                        .small_button(
                                                            RichText::new(lbl)
                                                                .color(col)
                                                                .size(9.5),
                                                        )
                                                        .clicked()
                                                    {
                                                        add_video_req = Some((asset.clone(), ti));
                                                    }
                                                }
                                            }
                                        }
                                    });
                                });
                            }
                        });

                        if let Some(sel) = select_asset_req {
                            state.selected_media_asset_id = Some(sel);
                        }
                        if let Some((asset, ti)) = add_video_req {
                            state.add_asset_to_video_track(&asset, ti);
                        }
                        if let Some((asset, ti)) = add_audio_req {
                            state.add_asset_to_audio_track(&asset, ti);
                        }
                    });
            });
        });
    });
}

fn media_tree_row(ui: &mut egui::Ui, label: &str, count: usize, active: bool) -> bool {
    let w = ui.available_width();
    let (rect, resp) = ui.allocate_exact_size(Vec2::new(w, 25.0), egui::Sense::click());
    let p = ui.painter_at(rect);
    if active {
        p.rect_filled(rect, CornerRadius::same(6), Color32::from_rgb(0x2F, 0x33, 0x3B));
    } else if resp.hovered() {
        p.rect_filled(rect, CornerRadius::same(6), Color32::from_rgb(0x20, 0x23, 0x29));
    }
    p.text(
        Pos2::new(rect.left() + 8.0, rect.center().y),
        Align2::LEFT_CENTER,
        label,
        FontId::proportional(11.0),
        if active { CHALK_WHITE } else { SILVER_MUTED },
    );
    if count > 0 {
        p.text(
            Pos2::new(rect.right() - 8.0, rect.center().y),
            Align2::RIGHT_CENTER,
            format!("{count}"),
            FontId::monospace(10.0),
            if active { CHALK_WHITE } else { SLATE_DIM },
        );
    }
    ui.add_space(2.0);
    resp.clicked()
}

fn draw_dashed_import_button(painter: &egui::Painter, rect: Rect, hovered: bool) {
    painter.rect_filled(
        rect,
        CornerRadius::same(7),
        if hovered {
            Color32::from_rgb(0x22, 0x25, 0x2D)
        } else {
            Color32::from_rgb(0x16, 0x18, 0x1D)
        },
    );
    let col = if hovered {
        ELECTRIC_LIME
    } else {
        Color32::from_rgb(0x47, 0x4C, 0x57)
    };
    let stroke = Stroke::new(1.2_f32, col);
    // Dashed top & bottom edges
    let step = 8.0;
    let dash = 4.5;
    let mut x = rect.left() + 6.0;
    while x < rect.right() - 6.0 {
        let x2 = (x + dash).min(rect.right() - 6.0);
        painter.line_segment([Pos2::new(x, rect.top() + 1.0), Pos2::new(x2, rect.top() + 1.0)], stroke);
        painter.line_segment(
            [Pos2::new(x, rect.bottom() - 1.0), Pos2::new(x2, rect.bottom() - 1.0)],
            stroke,
        );
        x += step;
    }
    // Dashed left & right edges
    let mut y = rect.top() + 5.0;
    while y < rect.bottom() - 5.0 {
        let y2 = (y + dash).min(rect.bottom() - 5.0);
        painter.line_segment([Pos2::new(rect.left() + 1.0, y), Pos2::new(rect.left() + 1.0, y2)], stroke);
        painter.line_segment(
            [Pos2::new(rect.right() - 1.0, y), Pos2::new(rect.right() - 1.0, y2)],
            stroke,
        );
        y += step;
    }
    painter.text(
        rect.center(),
        Align2::CENTER_CENTER,
        "⬇  Import",
        FontId::proportional(11.5),
        if hovered { ELECTRIC_LIME } else { CHALK_WHITE },
    );
}

fn import_any_media_dialog(ffmpeg: &FfmpegService) {
    if let Some(files) = rfd::FileDialog::new()
        .add_filter(
            "Video, Images & Audio",
            &[
                "mp4", "mov", "mkv", "avi", "webm", "mxf", "mts", "png", "jpg", "jpeg", "webp",
                "bmp", "tif", "tiff", "mp3", "wav", "aac", "flac", "ogg", "m4a",
            ],
        )
        .pick_files()
    {
        for p in files {
            let ext = p
                .extension()
                .and_then(|e| e.to_str())
                .unwrap_or("")
                .to_ascii_lowercase();
            let kind = if matches!(ext.as_str(), "mp3" | "wav" | "aac" | "flac" | "ogg" | "m4a") {
                MediaKind::Audio
            } else if matches!(
                ext.as_str(),
                "png" | "jpg" | "jpeg" | "webp" | "bmp" | "tif" | "tiff"
            ) {
                MediaKind::Image
            } else {
                MediaKind::Video
            };
            ffmpeg.probe_asset_async(p, kind);
        }
    }
}

fn format_mm_ss(ms: u64) -> String {
    let total = ms / 1000;
    let m = total / 60;
    let s = total % 60;
    format!("{m}:{s:02}")
}

fn truncate_str(s: &str, max_chars: usize) -> String {
    if s.chars().count() <= max_chars {
        s.to_string()
    } else {
        let mut out: String = s.chars().take(max_chars.saturating_sub(1)).collect();
        out.push('…');
        out
    }
}

/// Right-Side Dock: Segmented Switcher between `Inspector` (6 expanded tabs) and
/// `Library` (50 Transitions, 60 Effects, Titles, and Custom YT/IG Channel Outros).
fn render_edit_right_dock(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        // Top Mode Switcher: Inspector | Library (FX / Trans / Titles / Outros)
        ui.horizontal(|ui| {
            let half_w = ((ui.available_width() - 6.0) * 0.5).max(100.0);
            let insp_active = state.right_dock_mode == RightDockMode::Inspector;
            let lib_active = state.right_dock_mode == RightDockMode::Library;

            if ui
                .add_sized(
                    [half_w, 26.0],
                    egui::Button::new(
                        RichText::new("⚙ Inspector")
                            .strong()
                            .size(11.5)
                            .color(if insp_active { ON_LIME } else { SILVER_MUTED }),
                    )
                    .fill(if insp_active {
                        ELECTRIC_LIME
                    } else {
                        ELEVATED_CTRL
                    })
                    .corner_radius(CornerRadius::same(5)),
                )
                .clicked()
            {
                state.right_dock_mode = RightDockMode::Inspector;
            }
            if ui
                .add_sized(
                    [half_w, 26.0],
                    egui::Button::new(
                        RichText::new("✦ FX, Trans & Outros")
                            .strong()
                            .size(11.5)
                            .color(if lib_active { ON_LIME } else { SILVER_MUTED }),
                    )
                    .fill(if lib_active {
                        ELECTRIC_LIME
                    } else {
                        ELEVATED_CTRL
                    })
                    .corner_radius(CornerRadius::same(5)),
                )
                .clicked()
            {
                state.right_dock_mode = RightDockMode::Library;
            }
        });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(6.0);

        match state.right_dock_mode {
            RightDockMode::Inspector => render_edit_inspector_body(ui, state, ffmpeg),
            RightDockMode::Library => render_right_dock_library(ui, state, ffmpeg),
        }
    });
}

/// Separate Right-Side Studio Library: Transitions (50) | Effects (60) | Titles | Outros (YT/IG) | Logo.
fn render_right_dock_library(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    ui.horizontal_wrapped(|ui| {
        if tab_chip(
            ui,
            "Transitions (50)",
            state.library_tab == LibraryTab::Transitions,
        ) {
            state.library_tab = LibraryTab::Transitions;
        }
        if tab_chip(ui, "Effects (96)", state.library_tab == LibraryTab::Effects) {
            state.library_tab = LibraryTab::Effects;
        }
        if tab_chip(ui, "Titles (40)", state.library_tab == LibraryTab::Text) {
            state.library_tab = LibraryTab::Text;
        }
        if tab_chip(ui, "Outros (14)", state.library_tab == LibraryTab::Outros) {
            state.library_tab = LibraryTab::Outros;
        }
        if tab_chip(ui, "Logo", state.library_tab == LibraryTab::Logo) {
            state.library_tab = LibraryTab::Logo;
        }
    });
    ui.add_space(6.0);

    // Clear transient hover previews each frame; active hovered card sets it below
    state.preview_transition_id = None;
    state.preview_effect_id = None;
    state.preview_title_preset = None;
    let anim_t = ui.input(|i| i.time);

    match state.library_tab {
        LibraryTab::Media | LibraryTab::Audio => {
            ui.label(
                RichText::new(if state.library_tab == LibraryTab::Media {
                    "Browse and import video/image clips from the left Media Pool panel."
                } else {
                    "Browse audio tracks, SFX, and voiceover clips from the Audio workspace or Media Pool."
                })
                .color(SILVER_MUTED)
                .size(11.0),
            );
        }
        LibraryTab::Transitions => {
            ui.add(
                egui::TextEdit::singleline(&mut state.search_query)
                    .desired_width(ui.available_width())
                    .hint_text("Search 50 transitions (hover to live-preview)…"),
            );
            ui.add_space(4.0);
            ui.horizontal_wrapped(|ui| {
                for cat in TRANSITION_CATEGORIES {
                    if tab_chip(ui, cat, state.transition_category == *cat) {
                        state.transition_category = (*cat).to_string();
                    }
                }
            });
            ui.add_space(4.0);

            let q = state.search_query.to_ascii_lowercase();
            let selected_clip_id = state.selected_video_id();
            let active_tr = state
                .selected_video_clip()
                .and_then(|c| c.transition_id.clone());
            let active_dur = state
                .selected_video_clip()
                .map(|c| c.transition_duration_ms)
                .unwrap_or(600);
            let active_curve = state
                .selected_video_clip()
                .map(|c| c.transition_curve)
                .unwrap_or(EasingCurve::EaseInOut);

            let mut clear_selected = false;
            let mut clear_all = false;
            let mut apply_id: Option<(String, String)> = None;
            let mut apply_all_id: Option<String> = None;

            egui::ScrollArea::vertical()
                .id_salt("right_lib_transitions")
                .show(ui, |ui| {
                    ui.horizontal_wrapped(|ui| {
                        if ui.small_button("None (Hard Cut)").clicked() {
                            clear_selected = true;
                        }
                        if ui
                            .small_button(RichText::new("Clear All").color(ERROR_CRIMSON))
                            .clicked()
                        {
                            clear_all = true;
                        }
                        if let Some(ref cur_id) = active_tr {
                            if ui
                                .small_button(RichText::new("Apply to All Cuts").color(ELECTRIC_LIME))
                                .clicked()
                            {
                                apply_all_id = Some(cur_id.clone());
                            }
                        }
                    });
                    ui.add_space(4.0);
                    let phase = ((anim_t % 1.8) / 1.8) as f32;
                    for tr in TRANSITIONS_50 {
                        if state.transition_category != "All"
                            && tr.category != state.transition_category
                        {
                            continue;
                        }
                        if !q.is_empty() && !tr.name.to_ascii_lowercase().contains(&q) {
                            continue;
                        }
                        let is_cur = active_tr.as_deref() == Some(tr.id);
                        let (card_rect, resp) = ui.allocate_exact_size(
                            Vec2::new(ui.available_width().max(120.0), 40.0),
                            egui::Sense::click(),
                        );
                        let hovered = resp.hovered();
                        if hovered {
                            state.preview_transition_id = Some(tr.id.to_string());
                            ui.ctx().request_repaint();
                        }
                        let p = ui.painter_at(card_rect);
                        p.rect(
                            card_rect,
                            CornerRadius::same(5),
                            if is_cur {
                                Color32::from_rgb(0x23, 0x2B, 0x10)
                            } else if hovered {
                                Color32::from_rgb(0x1E, 0x22, 0x2B)
                            } else {
                                ELEVATED_CTRL
                            },
                            Stroke::new(
                                if is_cur || hovered { 1.4 } else { 1.0 },
                                if is_cur || hovered {
                                    ELECTRIC_LIME
                                } else {
                                    BORDER_HAIRLINE
                                },
                            ),
                            StrokeKind::Inside,
                        );
                        // Animated mini A->B transition preview strip on left
                        let thumb = Rect::from_min_size(
                            Pos2::new(card_rect.left() + 5.0, card_rect.top() + 5.0),
                            Vec2::new(50.0, 30.0),
                        );
                        let tp = if hovered { phase } else { 0.45 };
                        p.rect_filled(thumb, CornerRadius::same(3), Color32::from_rgb(0x1D, 0x4E, 0xD8));
                        let split_x = thumb.left() + thumb.width() * tp;
                        let right_r = Rect::from_min_max(Pos2::new(split_x, thumb.top()), thumb.max);
                        let b_col = match tr.category {
                            "Glitch" | "Light" => Color32::from_rgb(0xEC, 0x48, 0x99),
                            "Zoom" => Color32::from_rgb(0xF5, 0x9E, 0x0B),
                            _ => Color32::from_rgb(0x10, 0xB9, 0x81),
                        };
                        p.rect_filled(right_r, CornerRadius::same(2), b_col);
                        p.line_segment(
                            [Pos2::new(split_x, thumb.top()), Pos2::new(split_x, thumb.bottom())],
                            Stroke::new(1.5, ELECTRIC_LIME),
                        );
                        p.text(
                            Pos2::new(thumb.right() + 8.0, card_rect.top() + 12.0),
                            Align2::LEFT_CENTER,
                            tr.name,
                            FontId::proportional(11.0),
                            if is_cur { ELECTRIC_LIME } else { CHALK_WHITE },
                        );
                        p.text(
                            Pos2::new(thumb.right() + 8.0, card_rect.bottom() - 11.0),
                            Align2::LEFT_CENTER,
                            if hovered { "LIVE PREVIEW • Click to apply" } else { tr.category },
                            FontId::proportional(9.5),
                            if hovered { ELECTRIC_LIME } else { SILVER_MUTED },
                        );

                        if resp.clicked() {
                            apply_id = Some((tr.id.to_string(), tr.name.to_string()));
                        }
                        ui.add_space(3.0);
                    }
                });

            if clear_selected {
                if let Some(id) = selected_clip_id.as_deref() {
                    state.set_clip_outgoing_transition(id, None);
                } else {
                    state.status_banner = "Select a video clip on the timeline first".to_string();
                }
            }
            if clear_all {
                state.clear_all_v1_transitions();
            }
            if let Some((tr_id, tr_name)) = apply_id {
                if let Some(id) = selected_clip_id.as_deref() {
                    state.set_clip_outgoing_transition(id, Some(tr_id));
                    state.status_banner = format!("Applied '{tr_name}' transition to selected clip");
                } else {
                    state.status_banner = "Select a video clip on the timeline first".to_string();
                }
            }
            if let Some(tr_id) = apply_all_id {
                state.apply_transition_to_all_v1_cuts(&tr_id, active_dur, active_curve);
            }
        }
        LibraryTab::Effects => {
            ui.add(
                egui::TextEdit::singleline(&mut state.search_query)
                    .desired_width(ui.available_width())
                    .hint_text("Search 96 live GPU effects (hover to preview)…"),
            );
            ui.add_space(4.0);
            ui.horizontal_wrapped(|ui| {
                for cat in EFFECT_CATEGORIES {
                    if tab_chip(ui, cat, state.effect_category == *cat) {
                        state.effect_category = (*cat).to_string();
                    }
                }
            });
            ui.add_space(4.0);

            let q = state.search_query.to_ascii_lowercase();
            let active_fx = state
                .selected_video_clip()
                .and_then(|c| c.effect_id.clone());

            egui::ScrollArea::vertical()
                .id_salt("right_lib_effects")
                .show(ui, |ui| {
                    if ui.small_button("Clear Visual Effect").clicked() {
                        if let Some(c) = state.selected_video_clip_mut() {
                            c.effect_id = None;
                        }
                    }
                    ui.add_space(4.0);
                    let pulse = ((anim_t * 2.2).sin() * 0.5 + 0.5) as f32;
                    for fx in EFFECTS_60 {
                        if state.effect_category != "All" && fx.category != state.effect_category {
                            continue;
                        }
                        if !q.is_empty() && !fx.name.to_ascii_lowercase().contains(&q) {
                            continue;
                        }
                        let is_cur = active_fx.as_deref() == Some(fx.id);
                        let (card_rect, resp) = ui.allocate_exact_size(
                            Vec2::new(ui.available_width().max(120.0), 38.0),
                            egui::Sense::click(),
                        );
                        let hovered = resp.hovered();
                        if hovered {
                            state.preview_effect_id = Some(fx.id.to_string());
                            ui.ctx().request_repaint();
                        }
                        let p = ui.painter_at(card_rect);
                        p.rect(
                            card_rect,
                            CornerRadius::same(5),
                            if is_cur {
                                Color32::from_rgb(0x23, 0x2B, 0x10)
                            } else if hovered {
                                Color32::from_rgb(0x1E, 0x22, 0x2B)
                            } else {
                                ELEVATED_CTRL
                            },
                            Stroke::new(
                                if is_cur || hovered { 1.4 } else { 1.0 },
                                if is_cur || hovered {
                                    ELECTRIC_LIME
                                } else {
                                    BORDER_HAIRLINE
                                },
                            ),
                            StrokeKind::Inside,
                        );
                        let swatch = Rect::from_min_size(
                            Pos2::new(card_rect.left() + 6.0, card_rect.top() + 6.0),
                            Vec2::new(36.0, 26.0),
                        );
                        let accent = match fx.category {
                            "Cinematic" | "Color" => Color32::from_rgb(0xF5, 0x9E, 0x0B),
                            "Retro" | "Film" => Color32::from_rgb(0xD9, 0x77, 0x06),
                            "Glitch" | "Cyber" => Color32::from_rgb(0x06, 0xB6, 0xD4),
                            "Blur" | "Glow" => Color32::from_rgb(0xA8, 0x55, 0xF7),
                            _ => TRACK_VFX_VIOLET,
                        };
                        p.rect_filled(swatch, CornerRadius::same(4), Color32::from_rgb(0x10, 0x13, 0x1A));
                        let inner_alpha = if hovered { (140.0 + 100.0 * pulse) as u8 } else { 170 };
                        p.rect_filled(
                            swatch.shrink(3.0),
                            CornerRadius::same(3),
                            Color32::from_rgba_unmultiplied(accent.r(), accent.g(), accent.b(), inner_alpha),
                        );
                        p.text(
                            swatch.center(),
                            Align2::CENTER_CENTER,
                            "FX",
                            FontId::proportional(9.5),
                            Color32::WHITE,
                        );
                        p.text(
                            Pos2::new(swatch.right() + 8.0, card_rect.top() + 12.0),
                            Align2::LEFT_CENTER,
                            fx.name,
                            FontId::proportional(11.0),
                            if is_cur { ELECTRIC_LIME } else { CHALK_WHITE },
                        );
                        p.text(
                            Pos2::new(swatch.right() + 8.0, card_rect.bottom() - 10.0),
                            Align2::LEFT_CENTER,
                            if hovered { "LIVE ON MONITOR • Click to apply" } else { fx.category },
                            FontId::proportional(9.5),
                            if hovered { ELECTRIC_LIME } else { SILVER_MUTED },
                        );
                        if resp.clicked() {
                            if let Some(c) = state.selected_video_clip_mut() {
                                c.effect_id = Some(fx.id.to_string());
                                c.effect_bypass = false;
                                state.unsaved_changes = true;
                                state.status_banner = format!("Applied live effect '{}'", fx.name);
                            } else {
                                state.status_banner =
                                    "Select a video clip on the timeline first".to_string();
                            }
                        }
                        ui.add_space(3.0);
                    }
                });
        }
        LibraryTab::Text => {
            let t_tracks = state.project.active_seq().effective_title_tracks();
            if state.outro_target_track >= t_tracks {
                state.outro_target_track = t_tracks.saturating_sub(1);
            }
            egui::ScrollArea::vertical()
                .id_salt("right_lib_titles")
                .show(ui, |ui| {
                    // 1. Active Timeline Titles Manager (Edit / Duplicate / Delete)
                    let active_titles: Vec<(String, String, usize, u64, u64, bool)> = state
                        .project
                        .active_seq()
                        .text_overlays
                        .iter()
                        .map(|t| {
                            (
                                t.id.clone(),
                                t.text.clone(),
                                t.track_index,
                                t.start_time_ms,
                                t.duration_ms,
                                t.outro.is_some(),
                            )
                        })
                        .collect();

                    inset_panel_frame().show(ui, |ui| {
                        ui.horizontal(|ui| {
                            ui.label(
                                RichText::new(format!("Active Timeline Titles ({})", active_titles.len()))
                                    .strong()
                                    .color(TRACK_TITLE_AMBER)
                                    .size(11.5),
                            );
                            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                                if ui
                                    .small_button(RichText::new("+ Blank").color(ELECTRIC_LIME))
                                    .clicked()
                                {
                                    state.add_text_overlay("CREATOR TITLE");
                                }
                            });
                        });
                        ui.add_space(3.0);
                        if active_titles.is_empty() {
                            ui.label(
                                RichText::new("No titles on timeline yet — hover any preset below to live-preview, click to add.")
                                    .color(SILVER_MUTED)
                                    .size(10.0),
                            );
                        } else {
                            let mut edit_id: Option<(String, u64)> = None;
                            let mut dup_id: Option<String> = None;
                            let mut del_id: Option<String> = None;
                            for (tid, ttext, t_idx, st_ms, dur_ms, is_outro) in &active_titles {
                                let is_sel = matches!(&state.selection, Selection::Text(s) if s == tid);
                                egui::Frame::new()
                                    .fill(if is_sel {
                                        Color32::from_rgb(0x26, 0x2A, 0x16)
                                    } else {
                                        ELEVATED_CTRL
                                    })
                                    .stroke(Stroke::new(
                                        1.0,
                                        if is_sel { ELECTRIC_LIME } else { BORDER_HAIRLINE },
                                    ))
                                    .corner_radius(CornerRadius::same(4))
                                    .inner_margin(egui::Margin::symmetric(6, 4))
                                    .show(ui, |ui| {
                                        ui.horizontal(|ui| {
                                            let tag = if *is_outro { "OUTRO" } else { "TITLE" };
                                            let preview_txt: String = ttext.chars().take(20).collect();
                                            ui.label(
                                                RichText::new(format!("T{} • {} ", t_idx + 1, tag))
                                                    .color(TRACK_TITLE_AMBER)
                                                    .size(9.5)
                                                    .strong(),
                                            );
                                            ui.label(
                                                RichText::new(if preview_txt.is_empty() {
                                                    "(Empty)"
                                                } else {
                                                    &preview_txt
                                                })
                                                .color(CHALK_WHITE)
                                                .size(10.5),
                                            );
                                        });
                                        ui.horizontal(|ui| {
                                            ui.label(
                                                RichText::new(format!(
                                                    "{} • {:.1}s",
                                                    format_timecode(*st_ms, 30),
                                                    *dur_ms as f32 / 1000.0
                                                ))
                                                .monospace()
                                                .color(SILVER_MUTED)
                                                .size(9.5),
                                            );
                                            ui.with_layout(
                                                egui::Layout::right_to_left(egui::Align::Center),
                                                |ui| {
                                                    if ui
                                                        .add(
                                                            egui::Button::new(
                                                                RichText::new("Delete")
                                                                    .color(Color32::WHITE)
                                                                    .size(9.5),
                                                            )
                                                            .fill(PRO_CRIMSON),
                                                        )
                                                        .clicked()
                                                    {
                                                        del_id = Some(tid.clone());
                                                    }
                                                    if ui.small_button("Dup").clicked() {
                                                        dup_id = Some(tid.clone());
                                                    }
                                                    if ui
                                                        .add(
                                                            egui::Button::new(
                                                                RichText::new("Edit")
                                                                    .color(ON_LIME)
                                                                    .size(9.5)
                                                                    .strong(),
                                                            )
                                                            .fill(ELECTRIC_LIME),
                                                        )
                                                        .clicked()
                                                    {
                                                        edit_id = Some((tid.clone(), *st_ms));
                                                    }
                                                },
                                            );
                                        });
                                    });
                                ui.add_space(3.0);
                            }
                            if let Some((tid, st_ms)) = edit_id {
                                state.selection = Selection::Text(tid);
                                state.playhead_ms = st_ms.saturating_add(250);
                                state.right_dock_mode = RightDockMode::Inspector;
                            }
                            if let Some(tid) = dup_id {
                                state.duplicate_text_overlay(&tid);
                            }
                            if let Some(tid) = del_id {
                                state.delete_text_overlay(&tid);
                            }
                        }
                    });

                    ui.add_space(6.0);
                    ui.horizontal_wrapped(|ui| {
                        ui.label(RichText::new("Target Layer:").color(SILVER_MUTED).size(10.5));
                        for ti in 0..t_tracks {
                            if tab_chip(ui, &format!("T{}", ti + 1), state.outro_target_track == ti)
                            {
                                state.outro_target_track = ti;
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

                    ui.label(
                        RichText::new("Animated Title Presets (40 • Hover to Preview)")
                            .strong()
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                    ui.add_space(4.0);
                    ui.add(
                        egui::TextEdit::singleline(&mut state.search_query)
                            .desired_width(ui.available_width())
                            .hint_text("Search titles & end cards…"),
                    );
                    ui.add_space(4.0);
                    ui.horizontal_wrapped(|ui| {
                        for cat in TITLE_PRESET_CATEGORIES {
                            if tab_chip(ui, cat, state.title_category == *cat) {
                                state.title_category = (*cat).to_string();
                            }
                        }
                    });
                    ui.add_space(4.0);
                    let title_q = state.search_query.to_ascii_lowercase();

                    for (idx, (preset_name, preset_desc)) in TITLE_PRESET_LABELS.iter().enumerate() {
                        let cat = TITLE_PRESET_CAT_OF.get(idx).copied().unwrap_or("Broadcast");
                        if state.title_category != "All" && cat != state.title_category {
                            continue;
                        }
                        if !title_q.is_empty()
                            && !preset_name.to_ascii_lowercase().contains(&title_q)
                            && !preset_desc.to_ascii_lowercase().contains(&title_q)
                            && !cat.to_ascii_lowercase().contains(&title_q)
                        {
                            continue;
                        }
                        let (card_rect, resp) = ui.allocate_exact_size(
                            Vec2::new(ui.available_width().max(120.0), 66.0),
                            egui::Sense::click(),
                        );
                        let hovered = resp.hovered();
                        if hovered {
                            state.preview_title_preset = Some(idx);
                            ui.ctx().request_repaint();
                        }
                        let p = ui.painter_at(card_rect);
                        p.rect(
                            card_rect,
                            CornerRadius::same(6),
                            Color32::from_rgb(0x0E, 0x11, 0x17),
                            Stroke::new(
                                if hovered { 1.5 } else { 1.0 },
                                if hovered { ELECTRIC_LIME } else { BORDER_HAIRLINE },
                            ),
                            StrokeKind::Inside,
                        );
                        let stage_r = Rect::from_min_max(
                            Pos2::new(card_rect.left() + 4.0, card_rect.top() + 4.0),
                            Pos2::new(card_rect.right() - 4.0, card_rect.bottom() - 20.0),
                        );
                        let demo_ov = build_title_preset_overlay(idx, 0, 0);
                        let demo_dur = demo_ov.duration_ms.max(1_600);
                        let demo_ph = if hovered {
                            ((anim_t * 1000.0) as u64) % demo_dur
                        } else {
                            demo_dur / 2
                        };
                        if cat == "Motion GFX" {
                            let phase_f = if hovered { (anim_t * 3.2) as f32 } else { 0.9_f32 };
                            let bar_h = stage_r.height() * (0.30 + 0.70 * phase_f.sin().abs());
                            let bar_top = stage_r.center().y - bar_h * 0.5;
                            let bar_color = Color32::from_rgb(0x38, 0xBD, 0xF8);
                            p.rect_filled(
                                Rect::from_min_max(
                                    Pos2::new(stage_r.left() + 1.0, bar_top),
                                    Pos2::new(stage_r.left() + 4.0, bar_top + bar_h),
                                ),
                                CornerRadius::same(2),
                                bar_color,
                            );
                            let sweep_w = stage_r.width() * (0.20 + 0.80 * ((phase_f * 0.5).sin().abs()));
                            p.rect_filled(
                                Rect::from_min_max(
                                    Pos2::new(stage_r.left() + 1.0, stage_r.bottom() - 2.0),
                                    Pos2::new(stage_r.left() + 1.0 + sweep_w, stage_r.bottom()),
                                ),
                                CornerRadius::same(1),
                                bar_color.linear_multiply(0.85),
                            );
                        } else if cat == "Kinetic" {
                            let pulse_f = if hovered { (anim_t * 4.5) as f32 } else { 0.7_f32 };
                            let edge_w = stage_r.width() * (0.18 + 0.48 * pulse_f.sin().abs());
                            let edge_x0 = stage_r.center().x - edge_w * 0.5;
                            let edge_color = Color32::from_rgb(0xFA, 0xCC, 0x15).linear_multiply(0.85);
                            p.rect_filled(
                                Rect::from_min_max(
                                    Pos2::new(edge_x0, stage_r.top()),
                                    Pos2::new(edge_x0 + edge_w, stage_r.top() + 2.0),
                                ),
                                CornerRadius::same(1),
                                edge_color,
                            );
                            p.rect_filled(
                                Rect::from_min_max(
                                    Pos2::new(edge_x0, stage_r.bottom() - 2.0),
                                    Pos2::new(edge_x0 + edge_w, stage_r.bottom()),
                                ),
                                CornerRadius::same(1),
                                edge_color,
                            );
                        }
                        render_animated_overlay_on_canvas(&ui.painter_at(stage_r), stage_r, &demo_ov, demo_ph, None);
                        p.text(
                            Pos2::new(card_rect.left() + 8.0, card_rect.bottom() - 10.0),
                            Align2::LEFT_CENTER,
                            format!("{preset_name} — {preset_desc}"),
                            FontId::proportional(9.5),
                            if hovered { ELECTRIC_LIME } else { SILVER_MUTED },
                        );
                        if resp.clicked() {
                            state.add_title_preset_overlay(idx);
                        }
                        ui.add_space(4.0);
                    }

                    ui.add_space(8.0);
                    ui.separator();
                    ui.add_space(6.0);
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new("Quick End-Card Presets")
                                .strong()
                                .color(TRACK_TITLE_AMBER)
                                .size(11.5),
                        );
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if ui
                                .small_button(
                                    RichText::new("Custom Builder →").color(ELECTRIC_LIME),
                                )
                                .clicked()
                            {
                                state.library_tab = LibraryTab::Outros;
                            }
                        });
                    });
                    ui.add_space(4.0);
                    for tpl in OUTRO_TEMPLATES {
                        if !title_q.is_empty()
                            && !tpl.name.to_ascii_lowercase().contains(&title_q)
                            && !tpl.headline.to_ascii_lowercase().contains(&title_q)
                        {
                            continue;
                        }
                        if ui
                            .add_sized(
                                [ui.available_width(), 26.0],
                                egui::Button::new(
                                    RichText::new(format!("+ {}", tpl.name))
                                        .color(CHALK_WHITE)
                                        .size(11.0),
                                )
                                .fill(ELEVATED_CTRL),
                            )
                            .clicked()
                        {
                            state.drop_outro_template_at_end(tpl);
                        }
                        ui.add_space(3.0);
                    }
                });
        }
        LibraryTab::Outros => {
            render_outro_builder_panel(ui, state, ffmpeg);
        }
        LibraryTab::Logo => {
            render_logo_studio_panel(ui, state, ffmpeg);
        }
    }
}

/// Expanded 6-Tab Inspector (`Video | Audio | Effects | Trans | Subs | File`).
fn render_edit_inspector_body(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    ui.horizontal_wrapped(|ui| {
        let tabs = [
            (InspectorTab::Video, "Video"),
            (InspectorTab::Audio, "Audio"),
            (InspectorTab::Effects, "Effects"),
            (InspectorTab::Transition, "Trans"),
            (InspectorTab::Subtitles, "Subs"),
            (InspectorTab::File, "File"),
        ];
        for (t, lbl) in tabs {
            if tab_chip(ui, lbl, state.inspector_tab == t) {
                state.inspector_tab = t;
            }
        }
    });
    ui.add_space(6.0);
    ui.separator();
    ui.add_space(6.0);

    egui::ScrollArea::vertical()
        .id_salt("edit_inspector_scroll")
        .show(ui, |ui| match state.inspector_tab {
            InspectorTab::Video => render_inspector_video_tab(ui, state, ffmpeg),
            InspectorTab::Audio => render_inspector_audio_tab(ui, state),
            InspectorTab::Effects => render_inspector_effects_tab(ui, state),
            InspectorTab::Transition => render_inspector_transition_tab(ui, state),
            InspectorTab::Subtitles => render_inspector_subtitles_tab(ui, state),
            InspectorTab::File => render_inspector_file_tab(ui, state, ffmpeg),
        });
}

fn render_inspector_video_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    match state.selection.clone() {
        Selection::Video(clip_id) => {
            let placed_start_ms = state.placed_start_ms_for_clip(&clip_id);
            let local_ms = state.playhead_ms.saturating_sub(placed_start_ms);
            let mut active_kf_id = state.selected_kf_id.clone();

            let mut toggle_kf = false;
            let mut jump_prev_kf = false;
            let mut jump_next_kf = false;
            let mut clear_all_kf = false;
            let mut open_kf_drawer = false;
            let mut move_to_v2 = false;
            let mut chosen_kf_prop: Option<KeyframeProperty> = None;
            let mut upsert_vals: Option<(f32, f32, f32, f32, f32)> = None;
            let mut detect_scenes_req: Option<(String, String)> = None;
            let mut detect_silences_req: Option<(String, String)> = None;

            {
                let Some(clip) = state
                    .project
                    .active_seq_mut()
                    .video_clips
                    .iter_mut()
                    .find(|c| c.id == clip_id)
                else {
                    return;
                };

                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new(&clip.display_name)
                            .strong()
                            .color(CHALK_WHITE)
                            .size(12.0),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        let track_lbl = format!("V{}", clip.track_index + 1);
                        let track_col = if clip.track_index == 0 {
                            TRACK_VIDEO_BLUE
                        } else {
                            TRACK_OVERLAY_CYAN
                        };
                        pill_badge(ui, &track_lbl, track_col, CHALK_WHITE);
                    });
                });
                ui.add_space(4.0);

                // Transform & Keyframe Interpolation Section
                let eval = evaluate_clip_transform(clip, local_ms);
                let has_kfs = !clip.keyframes.is_empty();
                let on_kf = clip
                    .keyframes
                    .iter()
                    .any(|k| k.time_offset_ms.abs_diff(local_ms) <= 60);

                let mut val_scale = eval.scale;
                let mut val_x = eval.offset_x_norm;
                let mut val_y = eval.offset_y_norm;
                let mut val_rot = eval.rotation_deg;
                let mut val_opacity = eval.opacity;
                let mut transform_edited = false;

                inset_panel_frame().show(ui, |ui| {
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new("Transform & Keyframes")
                                .strong()
                                .color(ELECTRIC_LIME)
                                .size(11.0),
                        );
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if has_kfs {
                                pill_badge(
                                    ui,
                                    &format!("{} KFs", clip.keyframes.len()),
                                    Color32::from_rgb(30, 56, 20),
                                    ELECTRIC_LIME,
                                );
                            } else {
                                ui.label(RichText::new("Static").size(10.0).color(SILVER_MUTED));
                            }
                        });
                    });
                    ui.add_space(3.0);

                    // Per-property sliders with keyframe diamonds
                    let (chg_s, clk_s) = keyframed_slider_row(
                        ui,
                        "Zoom",
                        &mut val_scale,
                        0.15..=2.5,
                        on_kf,
                        has_kfs,
                    );
                    if clk_s {
                        chosen_kf_prop = Some(KeyframeProperty::Scale);
                        toggle_kf = true;
                    }
                    let (chg_x, clk_x) = keyframed_slider_row(
                        ui,
                        "Position X",
                        &mut val_x,
                        0.0..=1.0,
                        on_kf,
                        has_kfs,
                    );
                    if clk_x {
                        chosen_kf_prop = Some(KeyframeProperty::PositionX);
                        toggle_kf = true;
                    }
                    let (chg_y, clk_y) = keyframed_slider_row(
                        ui,
                        "Position Y",
                        &mut val_y,
                        0.0..=1.0,
                        on_kf,
                        has_kfs,
                    );
                    if clk_y {
                        chosen_kf_prop = Some(KeyframeProperty::PositionY);
                        toggle_kf = true;
                    }
                    let (chg_r, clk_r) = keyframed_slider_row(
                        ui,
                        "Rotation°",
                        &mut val_rot,
                        -180.0..=180.0,
                        on_kf,
                        has_kfs,
                    );
                    if clk_r {
                        chosen_kf_prop = Some(KeyframeProperty::Rotation);
                        toggle_kf = true;
                    }
                    let (chg_o, clk_o) = keyframed_slider_row(
                        ui,
                        "Opacity",
                        &mut val_opacity,
                        0.0..=1.0,
                        on_kf,
                        has_kfs,
                    );
                    if clk_o {
                        chosen_kf_prop = Some(KeyframeProperty::Opacity);
                        toggle_kf = true;
                    }

                    if chg_s || chg_x || chg_y || chg_r || chg_o {
                        transform_edited = true;
                        if has_kfs {
                            upsert_vals = Some((val_scale, val_x, val_y, val_rot, val_opacity));
                        } else {
                            clip.scale = val_scale;
                            clip.offset_x_norm = val_x;
                            clip.offset_y_norm = val_y;
                            clip.rotation_deg = val_rot;
                            clip.opacity = val_opacity;
                        }
                    }

                    ui.add(egui::Slider::new(&mut clip.anchor_x, 0.0..=1.0).text("Anchor X"));
                    ui.add(egui::Slider::new(&mut clip.anchor_y, 0.0..=1.0).text("Anchor Y"));
                    ui.horizontal(|ui| {
                        ui.checkbox(&mut clip.flip_h, "Flip H");
                        ui.checkbox(&mut clip.flip_v, "Flip V");
                        if ui.small_button("Reset").clicked() {
                            clip.scale = 1.0;
                            clip.offset_x_norm = 0.5;
                            clip.offset_y_norm = 0.5;
                            clip.rotation_deg = 0.0;
                            clip.opacity = 1.0;
                            clip.anchor_x = 0.5;
                            clip.anchor_y = 0.5;
                            clip.flip_h = false;
                            clip.flip_v = false;
                            if has_kfs {
                                upsert_vals = Some((1.0, 0.5, 0.5, 0.0, 1.0));
                            }
                        }
                    });

                    ui.separator();

                    // Keyframe Navigation & Interpolation Controls
                    ui.horizontal_wrapped(|ui| {
                        if ui
                            .add_enabled(has_kfs, egui::Button::new(RichText::new("◀").size(10.5)))
                            .on_hover_text("Jump to previous keyframe")
                            .clicked()
                        {
                            jump_prev_kf = true;
                        }
                        let toggle_lbl = if on_kf { "◆ Del KF" } else { "◇ Add KF" };
                        let toggle_col = if on_kf { ELECTRIC_LIME } else { CHALK_WHITE };
                        if ui
                            .small_button(RichText::new(toggle_lbl).color(toggle_col).strong())
                            .on_hover_text("Add or remove keyframe at current playhead")
                            .clicked()
                        {
                            toggle_kf = true;
                        }
                        if ui
                            .add_enabled(has_kfs, egui::Button::new(RichText::new("▶").size(10.5)))
                            .on_hover_text("Jump to next keyframe")
                            .clicked()
                        {
                            jump_next_kf = true;
                        }
                        if has_kfs {
                            if ui
                                .small_button(RichText::new("Drawer").color(TRACK_OVERLAY_CYAN))
                                .on_hover_text("Toggle timeline keyframe curve drawer")
                                .clicked()
                            {
                                open_kf_drawer = true;
                            }
                            if ui
                                .small_button(RichText::new("Clear").color(PRO_CRIMSON))
                                .on_hover_text("Delete all keyframes on this clip")
                                .clicked()
                            {
                                clear_all_kf = true;
                            }
                        }
                    });

                    if has_kfs {
                        ui.add_space(4.0);
                        // Compute active segment playhead progress (if playhead sits between two keyframes)
                        let mut sorted_times: Vec<u64> =
                            clip.keyframes.iter().map(|k| k.time_offset_ms).collect();
                        sorted_times.sort_unstable();
                        let live_seg_t: Option<f32> = sorted_times.windows(2).find_map(|w| {
                            if local_ms >= w[0] && local_ms <= w[1] && w[1] > w[0] {
                                Some((local_ms - w[0]) as f32 / (w[1] - w[0]) as f32)
                            } else {
                                None
                            }
                        });

                        // Target the selected keyframe, or the nearest keyframe to playhead
                        let target_idx = active_kf_id
                            .as_ref()
                            .and_then(|kid| clip.keyframes.iter().position(|k| &k.id == kid))
                            .or_else(|| {
                                clip.keyframes
                                    .iter()
                                    .enumerate()
                                    .min_by_key(|(_, k)| k.time_offset_ms.abs_diff(local_ms))
                                    .map(|(i, _)| i)
                            });

                        if let Some(idx) = target_idx {
                            let kf = &mut clip.keyframes[idx];
                            active_kf_id = Some(kf.id.clone());

                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new(format!(
                                        "KF @ {:.2}s:",
                                        kf.time_offset_ms as f32 / 1000.0
                                    ))
                                    .size(10.5)
                                    .color(SILVER_MUTED),
                                );
                                egui::ComboBox::from_id_salt("inspector_kf_easing")
                                    .selected_text(kf.easing.label())
                                    .width(126.0)
                                    .show_ui(ui, |ui| {
                                        for curve in EasingCurve::ALL {
                                            ui.selectable_value(
                                                &mut kf.easing,
                                                curve,
                                                curve.label(),
                                            );
                                        }
                                    });
                            });

                            if kf.easing == EasingCurve::Bezier {
                                ui.add_space(3.0);
                                ui.horizontal_wrapped(|ui| {
                                    if ui.small_button("Smooth").clicked() {
                                        kf.bezier_x1 = 0.42;
                                        kf.bezier_y1 = 0.0;
                                        kf.bezier_x2 = 0.58;
                                        kf.bezier_y2 = 1.0;
                                    }
                                    if ui.small_button("Snappy").clicked() {
                                        kf.bezier_x1 = 0.16;
                                        kf.bezier_y1 = 1.0;
                                        kf.bezier_x2 = 0.30;
                                        kf.bezier_y2 = 1.0;
                                    }
                                    if ui.small_button("Ease Back").clicked() {
                                        kf.bezier_x1 = 0.34;
                                        kf.bezier_y1 = 1.45;
                                        kf.bezier_x2 = 0.64;
                                        kf.bezier_y2 = 1.0;
                                    }
                                    if ui.small_button("Slow-Mo").clicked() {
                                        kf.bezier_x1 = 0.70;
                                        kf.bezier_y1 = 0.0;
                                        kf.bezier_x2 = 0.30;
                                        kf.bezier_y2 = 1.0;
                                    }
                                });
                                ui.horizontal(|ui| {
                                    ui.label(RichText::new("In:").size(10.0).color(TRACK_OVERLAY_CYAN));
                                    ui.add(
                                        egui::DragValue::new(&mut kf.bezier_x1)
                                            .speed(0.02)
                                            .range(0.0..=1.0)
                                            .prefix("x1 "),
                                    );
                                    ui.add(
                                        egui::DragValue::new(&mut kf.bezier_y1)
                                            .speed(0.02)
                                            .range(-0.5..=1.5)
                                            .prefix("y1 "),
                                    );
                                });
                                ui.horizontal(|ui| {
                                    ui.label(RichText::new("Out:").size(10.0).color(TRACK_OVERLAY_CYAN));
                                    ui.add(
                                        egui::DragValue::new(&mut kf.bezier_x2)
                                            .speed(0.02)
                                            .range(0.0..=1.0)
                                            .prefix("x2 "),
                                    );
                                    ui.add(
                                        egui::DragValue::new(&mut kf.bezier_y2)
                                            .speed(0.02)
                                            .range(-0.5..=1.5)
                                            .prefix("y2 "),
                                    );
                                });
                            }

                            ui.add_space(4.0);
                            render_mini_easing_curve(
                                ui,
                                kf.easing,
                                kf.bezier_x1,
                                kf.bezier_y1,
                                kf.bezier_x2,
                                kf.bezier_y2,
                                live_seg_t,
                            );
                        }
                    } else {
                        ui.label(
                            RichText::new(
                                "Click any ◇ diamond to animate Zoom, Position, Rotation, or Opacity over time.",
                            )
                            .size(10.0)
                            .color(SILVER_MUTED),
                        );
                    }
                    let _ = transform_edited;
                });
                ui.add_space(5.0);

                // Real-Time Chroma Key / Green Screen Card (ideal for V2-V8 overlays)
                render_chroma_key_card(ui, clip, &mut move_to_v2);
                ui.add_space(5.0);

                // Cropping & Feather Section
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Cropping & Matte")
                            .strong()
                            .color(CHALK_WHITE)
                            .size(11.0),
                    );
                    ui.add(egui::Slider::new(&mut clip.crop_left, 0.0..=0.45).text("Left"));
                    ui.add(egui::Slider::new(&mut clip.crop_right, 0.0..=0.45).text("Right"));
                    ui.add(egui::Slider::new(&mut clip.crop_top, 0.0..=0.45).text("Top"));
                    ui.add(egui::Slider::new(&mut clip.crop_bottom, 0.0..=0.45).text("Bottom"));
                    ui.add(
                        egui::Slider::new(&mut clip.crop_feather, 0.0..=1.0).text("Edge Feather"),
                    );
                });
                ui.add_space(5.0);

                // Composite, Lens & Retime Section
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Composite, Speed & Retime")
                            .strong()
                            .color(CHALK_WHITE)
                            .size(11.0),
                    );
                    egui::ComboBox::from_label("Composite")
                        .selected_text(clip.composite_mode.label())
                        .show_ui(ui, |ui| {
                            for mode in CompositeMode::ALL {
                                ui.selectable_value(&mut clip.composite_mode, mode, mode.label());
                            }
                        });
                    ui.add(egui::Slider::new(&mut clip.speed, 0.25..=4.0).text("Speed ×"));
                    ui.horizontal_wrapped(|ui| {
                        ui.checkbox(&mut clip.is_reversed, "Reverse");
                        ui.checkbox(&mut clip.is_freeze_frame, "Freeze");
                        ui.checkbox(&mut clip.stabilize_enabled, "Stabilize");
                        ui.checkbox(&mut clip.retime_optical_flow, "Optical Flow");
                    });
                });
                ui.add_space(5.0);

                // Quick Lens Finishing
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Lens & Optical Finishing")
                            .strong()
                            .color(TRACK_OVERLAY_CYAN)
                            .size(11.0),
                    );
                    ui.add(
                        egui::Slider::new(&mut clip.vignette_amount, 0.0..=1.0).text("Vignette"),
                    );
                    ui.add(egui::Slider::new(&mut clip.sharpen_amount, 0.0..=1.0).text("Sharpen"));
                    ui.add(egui::Slider::new(&mut clip.blur_amount, 0.0..=1.0).text("Soft Blur"));
                });

                let clip_path = clip.file_path.clone();
                let cid = clip.id.clone();

                ui.add_space(6.0);
                ui.horizontal_wrapped(|ui| {
                    if ui
                        .small_button(RichText::new("✦ Detect Scenes").color(TRACK_OVERLAY_CYAN))
                        .clicked()
                    {
                        detect_scenes_req = Some((clip_path.clone(), cid.clone()));
                    }
                    if ui
                        .small_button(RichText::new("✂ Detect Silences").color(TRACK_AUDIO_EMERALD))
                        .clicked()
                    {
                        detect_silences_req = Some((clip_path, cid));
                    }
                });
            }

            state.selected_kf_id = active_kf_id;
            if let Some(prop) = chosen_kf_prop {
                state.selected_kf_property = prop;
            }
            if let Some((s, x, y, r, o)) = upsert_vals {
                state.upsert_clip_keyframe_values(&clip_id, local_ms, s, x, y, r, o);
            }
            if toggle_kf {
                state.toggle_clip_keyframe_at_playhead(&clip_id);
            }
            if jump_prev_kf {
                state.jump_to_adjacent_keyframe(&clip_id, false);
            }
            if jump_next_kf {
                state.jump_to_adjacent_keyframe(&clip_id, true);
            }
            if open_kf_drawer {
                state.show_keyframe_drawer = !state.show_keyframe_drawer;
            }
            if clear_all_kf {
                state.clear_clip_keyframes(&clip_id);
            }
            if move_to_v2 {
                state.move_clip_to_overlay_track(&clip_id);
            }
            if let Some((p, cid)) = detect_scenes_req {
                ffmpeg.detect_scenes_async(p, cid);
                state.status_banner = "Running local FFmpeg scene-cut detection…".to_string();
            }
            if let Some((p, cid)) = detect_silences_req {
                ffmpeg.detect_silences_async(p, cid);
                state.status_banner = "Scanning clip audio for dead-space silences…".to_string();
            }
        }
        Selection::Text(tid) => {
            let t_tracks = state.project.active_seq().effective_title_tracks();
            let mut req_duplicate = false;
            let mut req_split = false;
            let mut req_delete = false;
            let mut req_jump_start = false;

            if let Some(ov) = state
                .project
                .active_seq_mut()
                .text_overlays
                .iter_mut()
                .find(|t| t.id == tid)
            {
                ui.label(
                    RichText::new(if ov.outro.is_some() {
                        "Custom Channel Outro Inspector"
                    } else {
                        "Pro Animated Title Inspector"
                    })
                    .strong()
                    .color(TRACK_TITLE_AMBER)
                    .size(12.0),
                );
                ui.add_space(4.0);

                // Top Quick Actions Bar (Duplicate / Split / Center / Reset / Delete)
                ui.horizontal_wrapped(|ui| {
                    if ui.small_button("Jump Start").clicked() {
                        req_jump_start = true;
                    }
                    if ui.small_button("Duplicate").clicked() {
                        req_duplicate = true;
                    }
                    if ui.small_button("Split").clicked() {
                        req_split = true;
                    }
                    if ui.small_button("Center").clicked() {
                        ov.pos_x_norm = 0.50;
                        ov.pos_y_norm = 0.50;
                    }
                    if ui.small_button("Reset").clicked() {
                        let keep_id = ov.id.clone();
                        let keep_text = ov.text.clone();
                        let keep_sub = ov.subtitle.clone();
                        let keep_start = ov.start_time_ms;
                        let keep_dur = ov.duration_ms;
                        let keep_track = ov.track_index;
                        let keep_outro = ov.outro.clone();
                        *ov = TextOverlay {
                            id: keep_id,
                            text: keep_text,
                            subtitle: keep_sub,
                            start_time_ms: keep_start,
                            duration_ms: keep_dur,
                            track_index: keep_track,
                            outro: keep_outro,
                            ..TextOverlay::default()
                        };
                    }
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("Delete Title").color(Color32::WHITE).strong().size(10.5),
                            )
                            .fill(PRO_CRIMSON),
                        )
                        .clicked()
                    {
                        req_delete = true;
                    }
                });
                ui.add_space(5.0);

                inset_panel_frame().show(ui, |ui| {
                    ui.label(RichText::new("Title Text").color(SILVER_MUTED).size(10.0));
                    ui.add(
                        egui::TextEdit::multiline(&mut ov.text)
                            .desired_rows(2)
                            .desired_width(ui.available_width()),
                    );
                    ui.horizontal(|ui| {
                        ui.label("Subtitle:");
                        ui.text_edit_singleline(&mut ov.subtitle);
                    });
                    let mut start_s = ov.start_time_ms as f32 / 1000.0;
                    if ui
                        .add(egui::Slider::new(&mut start_s, 0.0..=300.0).text("Start (s)"))
                        .changed()
                    {
                        ov.start_time_ms = (start_s.max(0.0) * 1000.0).round() as u64;
                    }
                    let mut dur_s = ov.duration_ms as f32 / 1000.0;
                    if ui
                        .add(egui::Slider::new(&mut dur_s, 0.4..=30.0).text("Duration (s)"))
                        .changed()
                    {
                        ov.duration_ms = (dur_s * 1000.0).round() as u64;
                    }
                    ui.horizontal_wrapped(|ui| {
                        ui.label("Layer:");
                        for ti in 0..t_tracks {
                            if tab_chip(ui, &format!("T{}", ti + 1), ov.track_index == ti) {
                                ov.track_index = ti;
                            }
                        }
                    });
                });

                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Typography, Color & Plate")
                            .strong()
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                    egui::ComboBox::from_id_salt("title_font_style_cb")
                        .selected_text(ov.font_style.label())
                        .show_ui(ui, |ui| {
                            for f in OutroFontStyle::ALL {
                                ui.selectable_value(&mut ov.font_style, f, f.label());
                            }
                        });
                    ui.horizontal_wrapped(|ui| {
                        ui.checkbox(&mut ov.bold, "Bold");
                        ui.checkbox(&mut ov.italic, "Italic");
                        ui.checkbox(&mut ov.uppercase, "UPPER");
                        if tab_chip(ui, "L", ov.alignment == 0) {
                            ov.alignment = 0;
                        }
                        if tab_chip(ui, "C", ov.alignment == 1) {
                            ov.alignment = 1;
                        }
                        if tab_chip(ui, "R", ov.alignment == 2) {
                            ov.alignment = 2;
                        }
                    });
                    ui.add(egui::Slider::new(&mut ov.font_size_px, 14.0..=110.0).text("Font px"));
                    ui.add(egui::Slider::new(&mut ov.scale, 0.40..=2.50).text("Scale"));
                    ui.add(egui::Slider::new(&mut ov.opacity, 0.10..=1.0).text("Opacity"));
                    ui.horizontal_wrapped(|ui| {
                        ui.label("Color:");
                        for hex in ["#FFFFFF", "#D4FF00", "#FFF176", "#00E5FF", "#FF2D55", "#0A0C10"] {
                            let c = parse_hex_color(hex, CHALK_WHITE);
                            if ui
                                .add(
                                    egui::Button::new("  ")
                                        .fill(c)
                                        .stroke(Stroke::new(
                                            if ov.color_hex.eq_ignore_ascii_case(hex) { 2.0 } else { 1.0 },
                                            if ov.color_hex.eq_ignore_ascii_case(hex) {
                                                ELECTRIC_LIME
                                            } else {
                                                BORDER_HAIRLINE
                                            },
                                        )),
                                )
                                .clicked()
                            {
                                ov.color_hex = hex.to_string();
                            }
                        }
                        ui.add(egui::TextEdit::singleline(&mut ov.color_hex).desired_width(68.0));
                    });
                    ui.horizontal_wrapped(|ui| {
                        ui.checkbox(&mut ov.shadow_enabled, "Drop Shadow");
                        ui.checkbox(&mut ov.outline_enabled, "Outline");
                        ui.checkbox(&mut ov.background_plate, "Bg Plate");
                    });
                    if ov.outline_enabled {
                        ui.horizontal(|ui| {
                            ui.label("Outline Hex:");
                            ui.add(egui::TextEdit::singleline(&mut ov.outline_color_hex).desired_width(72.0));
                        });
                        ui.add(egui::Slider::new(&mut ov.outline_width, 1.0..=6.0).text("Outline W"));
                    }
                    if ov.background_plate {
                        ui.horizontal(|ui| {
                            ui.label("Plate Hex:");
                            ui.add(egui::TextEdit::singleline(&mut ov.plate_color_hex).desired_width(72.0));
                        });
                        ui.add(egui::Slider::new(&mut ov.plate_opacity, 0.10..=1.0).text("Plate Alpha"));
                        ui.add(egui::Slider::new(&mut ov.plate_radius, 0.0..=24.0).text("Plate Radius"));
                    }
                });

                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Position & 9-Point Snap")
                            .strong()
                            .color(TRACK_OVERLAY_CYAN)
                            .size(11.0),
                    );
                    let anchors = [
                        ("TL", 0.22f32, 0.16f32),
                        ("TC", 0.50, 0.16),
                        ("TR", 0.78, 0.16),
                        ("ML", 0.22, 0.50),
                        ("MC", 0.50, 0.50),
                        ("MR", 0.78, 0.50),
                        ("BL", 0.22, 0.82),
                        ("BC", 0.50, 0.82),
                        ("BR", 0.78, 0.82),
                    ];
                    for row in 0..3 {
                        ui.horizontal(|ui| {
                            for col in 0..3 {
                                let (lbl, ax, ay) = anchors[row * 3 + col];
                                let near = (ov.pos_x_norm - ax).abs() < 0.06 && (ov.pos_y_norm - ay).abs() < 0.06;
                                if tab_chip(ui, lbl, near) {
                                    ov.pos_x_norm = ax;
                                    ov.pos_y_norm = ay;
                                }
                            }
                        });
                    }
                    ui.add(egui::Slider::new(&mut ov.pos_x_norm, 0.05..=0.95).text("Pos X"));
                    ui.add(egui::Slider::new(&mut ov.pos_y_norm, 0.05..=0.95).text("Pos Y"));
                });

                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Entrance, Exit & Text Effects")
                            .strong()
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                    egui::ComboBox::from_label("Entrance Motion")
                        .selected_text(ov.motion.label())
                        .show_ui(ui, |ui| {
                            for m in OutroMotion::ALL {
                                ui.selectable_value(&mut ov.motion, m, m.label());
                            }
                        });
                    let mut in_ms_f = ov.entrance_ms.clamp(150, 2_500) as f32;
                    if ui
                        .add(egui::Slider::new(&mut in_ms_f, 150.0..=2500.0).suffix(" ms").text("In Dur"))
                        .changed()
                    {
                        ov.entrance_ms = in_ms_f.round() as u64;
                    }
                    egui::ComboBox::from_label("Exit Motion")
                        .selected_text(ov.exit_motion.label())
                        .show_ui(ui, |ui| {
                            for ex in OutroExitMotion::ALL {
                                ui.selectable_value(&mut ov.exit_motion, ex, ex.label());
                            }
                        });
                    let mut out_ms_f = ov.exit_ms.clamp(150, 2_000) as f32;
                    if ui
                        .add(egui::Slider::new(&mut out_ms_f, 150.0..=2000.0).suffix(" ms").text("Out Dur"))
                        .changed()
                    {
                        ov.exit_ms = out_ms_f.round() as u64;
                    }
                    egui::ComboBox::from_label("Text Effect")
                        .selected_text(ov.text_effect.label())
                        .show_ui(ui, |ui| {
                            for fx in TextAppearEffect::ALL {
                                ui.selectable_value(&mut ov.text_effect, fx, fx.label());
                            }
                        });
                    if let Some(ref mut cfg) = ov.outro {
                        cfg.motion = ov.motion;
                        cfg.exit_motion = ov.exit_motion;
                        cfg.text_effect = ov.text_effect;
                        ui.separator();
                        ui.horizontal_wrapped(|ui| {
                            for plat in OutroPlatform::ALL {
                                if tab_chip(ui, plat.label(), cfg.platform == plat) {
                                    cfg.platform = plat;
                                }
                            }
                        });
                        ui.horizontal(|ui| {
                            ui.label("Channel:");
                            ui.text_edit_singleline(&mut cfg.channel_name);
                        });
                        ov.text = cfg.channel_name.clone();
                        ui.horizontal(|ui| {
                            ui.label("Handle:");
                            ui.text_edit_singleline(&mut cfg.handle);
                        });
                        ui.horizontal(|ui| {
                            ui.label("CTA:");
                            ui.text_edit_singleline(&mut cfg.cta_text);
                        });
                        egui::ComboBox::from_label("Custom Icon")
                            .selected_text(cfg.icon_kind.label())
                            .show_ui(ui, |ui| {
                                for ic in OutroIconKind::ALL {
                                    ui.selectable_value(&mut cfg.icon_kind, ic, ic.label());
                                }
                            });
                        egui::ComboBox::from_label("Card Style")
                            .selected_text(cfg.bg_style.label())
                            .show_ui(ui, |ui| {
                                for bg in OutroBgStyle::ALL {
                                    ui.selectable_value(&mut cfg.bg_style, bg, bg.label());
                                }
                            });
                        egui::ComboBox::from_label("Logo Shape")
                            .selected_text(cfg.logo_shape.label())
                            .show_ui(ui, |ui| {
                                for sh in LogoFrameShape::ALL {
                                    ui.selectable_value(&mut cfg.logo_shape, sh, sh.label());
                                }
                            });
                        ui.horizontal(|ui| {
                            ui.label("Accent:");
                            ui.text_edit_singleline(&mut cfg.accent_hex);
                        });
                        ui.horizontal(|ui| {
                            ui.label("Text Col:");
                            ui.text_edit_singleline(&mut cfg.text_color_hex);
                        });
                        ui.horizontal(|ui| {
                            if ui.small_button("Upload Channel Logo").clicked() {
                                if let Some(file) = rfd::FileDialog::new()
                                    .add_filter("Images", &["png", "jpg", "jpeg", "webp", "bmp"])
                                    .pick_file()
                                {
                                    cfg.logo_path = Some(file.to_string_lossy().to_string());
                                }
                            }
                            if cfg.logo_path.is_some() && ui.small_button("Clear Logo").clicked() {
                                cfg.logo_path = None;
                            }
                        });
                        egui::ComboBox::from_label("Logo Entrance")
                            .selected_text(cfg.logo_entrance_preset.label())
                            .show_ui(ui, |ui| {
                                for p in LogoEntrancePreset::ALL {
                                    if ui
                                        .selectable_value(&mut cfg.logo_entrance_preset, p, p.label())
                                        .changed()
                                    {
                                        let (s0, r0, dur, ez) = p.default_params();
                                        cfg.logo_entrance_start_scale = s0;
                                        cfg.logo_entrance_start_rotation_deg = r0;
                                        cfg.logo_entrance_duration_ms = dur;
                                        cfg.logo_entrance_easing = ez;
                                    }
                                }
                            });
                        ui.add(
                            egui::Slider::new(&mut cfg.logo_entrance_start_scale, 0.10..=2.50)
                                .text("Logo Start Scale"),
                        );
                        ui.add(
                            egui::Slider::new(
                                &mut cfg.logo_entrance_start_rotation_deg,
                                -360.0..=360.0,
                            )
                            .suffix("°")
                            .text("Logo Start Angle"),
                        );
                        let mut logo_dur_f = cfg.logo_entrance_duration_ms.clamp(150, 2_000) as f32;
                        if ui
                            .add(
                                egui::Slider::new(&mut logo_dur_f, 150.0..=2000.0)
                                    .suffix(" ms")
                                    .text("Logo Ent Dur"),
                            )
                            .changed()
                        {
                            cfg.logo_entrance_duration_ms = logo_dur_f.round() as u64;
                        }
                        ui.horizontal_wrapped(|ui| {
                            ui.checkbox(&mut cfg.uppercase, "UPPER");
                            ui.checkbox(&mut cfg.glow_halo, "Glow");
                            ui.checkbox(&mut cfg.accent_bar, "Accent Bar");
                            ui.checkbox(&mut cfg.sparkle_fx, "Sparkles");
                            ui.checkbox(&mut cfg.drop_shadow, "Shadow");
                        });
                    }
                });
            }

            if req_jump_start {
                if let Some(st) = state
                    .project
                    .active_seq()
                    .text_overlays
                    .iter()
                    .find(|x| x.id == tid)
                    .map(|x| x.start_time_ms)
                {
                    state.playhead_ms = st;
                }
            }
            if req_duplicate {
                state.duplicate_text_overlay(&tid);
            } else if req_split {
                state.split_text_overlay_at_playhead(&tid);
            } else if req_delete {
                state.delete_text_overlay(&tid);
            }

            // Prefetch any newly uploaded outro logo on this clip
            let maybe_logo = state
                .project
                .active_seq()
                .text_overlays
                .iter()
                .find(|x| x.id == tid)
                .and_then(|x| x.outro.as_ref())
                .and_then(|c| c.logo_path.clone());
            if let Some(lp) = maybe_logo {
                let _ = state.thumbnails.get_or_request(ui.ctx(), ffmpeg, &lp);
            }
        }
        Selection::Audio(_) => {
            ui.label(
                RichText::new(
                    "Audio clip selected — switch to the Audio tab above or Fairlight Audio page below.",
                )
                .color(SILVER_MUTED)
                .size(11.0),
            );
        }
        Selection::None => {
            ui.label(
                RichText::new(
                    "Select any video, title, outro, or audio clip on the timeline to inspect Transform, Crop, Retime, Motion, and Lens controls.",
                )
                .color(SILVER_MUTED)
                .size(11.0),
            );
        }
    }
}

fn render_inspector_audio_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    match state.selection.clone() {
        Selection::Video(id) => {
            if let Some(c) = state
                .project
                .active_seq_mut()
                .video_clips
                .iter_mut()
                .find(|x| x.id == id)
            {
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new(format!("Clip Audio — {}", c.display_name))
                            .strong()
                            .color(TRACK_AUDIO_EMERALD),
                    );
                    ui.add(egui::Slider::new(&mut c.volume, 0.0..=2.0).text("Volume"));
                    ui.add(egui::Slider::new(&mut c.audio_pan, -1.0..=1.0).text("Stereo Pan"));
                    ui.add(
                        egui::Slider::new(&mut c.audio_pitch_semitones, -12.0..=12.0)
                            .text("Pitch (st)"),
                    );
                    ui.checkbox(&mut c.is_muted, "Mute Clip Audio");
                    ui.checkbox(&mut c.voice_cleanup, "Voice Isolation (HPF + Denoise)");
                    ui.checkbox(&mut c.audio_ducking, "Auto-Duck Background Music");
                    if ui.small_button("Reset Clip Audio").clicked() {
                        c.volume = 1.0;
                        c.audio_pan = 0.0;
                        c.audio_pitch_semitones = 0.0;
                        c.is_muted = false;
                        c.voice_cleanup = false;
                        c.audio_ducking = false;
                    }
                    ui.add_space(6.0);
                    ui.label(
                        RichText::new("Voice & Audio Presets (16)")
                            .strong()
                            .color(TRACK_OVERLAY_CYAN)
                            .size(10.5),
                    );
                    ui.horizontal_wrapped(|ui| {
                        for preset in AUDIO_PRESETS_16 {
                            if ui
                                .small_button(preset.name)
                                .on_hover_text(preset.subtitle)
                                .clicked()
                            {
                                c.volume = preset.volume;
                                c.audio_pitch_semitones = preset.pitch_semitones;
                                c.voice_cleanup = preset.voice_cleanup;
                                state.unsaved_changes = true;
                                state.status_banner =
                                    format!("Applied audio preset '{}'", preset.name);
                            }
                        }
                    });
                });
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
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new(format!("Audio Clip — {}", a.display_name))
                            .strong()
                            .color(TRACK_AUDIO_EMERALD),
                    );
                    ui.add(egui::Slider::new(&mut a.volume, 0.0..=2.0).text("Volume"));
                    ui.add(egui::Slider::new(&mut a.pan, -1.0..=1.0).text("Stereo Pan"));
                    ui.add(
                        egui::Slider::new(&mut a.pitch_semitones, -12.0..=12.0).text("Pitch (st)"),
                    );
                    ui.horizontal(|ui| {
                        ui.checkbox(&mut a.is_muted, "Mute");
                        ui.checkbox(&mut a.auto_ducking, "Auto-Duck Under Speech");
                    });
                });
                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Fades & Envelope")
                            .strong()
                            .color(CHALK_WHITE)
                            .size(11.0),
                    );
                    let mut fi = a.fade_in_ms as f32 / 1000.0;
                    let mut fo = a.fade_out_ms as f32 / 1000.0;
                    if ui
                        .add(egui::Slider::new(&mut fi, 0.0..=6.0).text("Fade In (s)"))
                        .changed()
                    {
                        a.fade_in_ms = (fi * 1000.0).round() as u64;
                    }
                    if ui
                        .add(egui::Slider::new(&mut fo, 0.0..=6.0).text("Fade Out (s)"))
                        .changed()
                    {
                        a.fade_out_ms = (fo * 1000.0).round() as u64;
                    }
                    egui::ComboBox::from_label("Fade Curve")
                        .selected_text(a.fade_curve.label())
                        .show_ui(ui, |ui| {
                            for curve in EasingCurve::ALL {
                                ui.selectable_value(&mut a.fade_curve, curve, curve.label());
                            }
                        });
                });
                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("3-Band Clip Tone EQ")
                            .strong()
                            .color(TRACK_OVERLAY_CYAN)
                            .size(11.0),
                    );
                    ui.add(egui::Slider::new(&mut a.eq_bass_db, -12.0..=12.0).text("Bass (dB)"));
                    ui.add(egui::Slider::new(&mut a.eq_mid_db, -12.0..=12.0).text("Mid (dB)"));
                    ui.add(
                        egui::Slider::new(&mut a.eq_treble_db, -12.0..=12.0).text("Treble (dB)"),
                    );
                });
                ui.add_space(5.0);
                inset_panel_frame().show(ui, |ui| {
                    ui.label(
                        RichText::new("Voice & EQ Presets (16)")
                            .strong()
                            .color(TRACK_AUDIO_EMERALD)
                            .size(11.0),
                    );
                    ui.horizontal_wrapped(|ui| {
                        for preset in AUDIO_PRESETS_16 {
                            if ui
                                .small_button(preset.name)
                                .on_hover_text(preset.subtitle)
                                .clicked()
                            {
                                a.volume = preset.volume;
                                a.pitch_semitones = preset.pitch_semitones;
                                a.eq_bass_db = preset.eq_bass_db;
                                a.eq_mid_db = preset.eq_mid_db;
                                a.eq_treble_db = preset.eq_treble_db;
                                a.fade_in_ms = preset.fade_in_ms;
                                a.fade_out_ms = preset.fade_out_ms;
                                state.unsaved_changes = true;
                                state.status_banner =
                                    format!("Applied audio preset '{}'", preset.name);
                            }
                        }
                    });
                });
            }
        }
        _ => {
            ui.label(
                RichText::new(
                    "Select a video or audio clip to adjust Volume, Pan, Pitch, Voice Isolation, Fades, Auto-Ducking, and 3-Band EQ.",
                )
                .color(SILVER_MUTED)
                .size(11.0),
            );
        }
    }
}

fn render_inspector_effects_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let mut open_fx_library = false;
    let mut move_v2_fx_id: Option<String> = None;
    if let Some(c) = state.selected_video_clip_mut() {
        let fx_name = find_effect(c.effect_id.as_deref())
            .map(|e| e.name)
            .unwrap_or("None");
        inset_panel_frame().show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new(format!("Active FX: {fx_name}"))
                        .strong()
                        .color(ELECTRIC_LIME),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if c.effect_id.is_some() && ui.small_button("Clear").clicked() {
                        c.effect_id = None;
                    }
                    if ui
                        .small_button(RichText::new("60 FX →").color(TRACK_OVERLAY_CYAN))
                        .clicked()
                    {
                        open_fx_library = true;
                    }
                });
            });
            ui.add(egui::Slider::new(&mut c.effect_intensity, 0.0..=1.5).text("FX Intensity"));
            ui.checkbox(&mut c.effect_bypass, "Bypass Effect (Compare Original)");
        });

        ui.add_space(5.0);
        inset_panel_frame().show(ui, |ui| {
            ui.label(
                RichText::new("Color & Tone Adjustments")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.0),
            );
            ui.add(egui::Slider::new(&mut c.brightness, -0.5..=0.5).text("Brightness"));
            ui.add(egui::Slider::new(&mut c.contrast, 0.2..=2.0).text("Contrast"));
            ui.add(egui::Slider::new(&mut c.saturation, 0.0..=2.5).text("Saturation"));
            ui.add(egui::Slider::new(&mut c.temperature, -1.0..=1.0).text("Temperature"));
            ui.add(egui::Slider::new(&mut c.tint, -1.0..=1.0).text("Tint"));
            ui.add(egui::Slider::new(&mut c.highlights, -1.0..=1.0).text("Highlights"));
            ui.add(egui::Slider::new(&mut c.shadows, -1.0..=1.0).text("Shadows"));
            if ui.small_button("Reset Adjustments").clicked() {
                c.brightness = 0.0;
                c.contrast = 1.0;
                c.saturation = 1.0;
                c.temperature = 0.0;
                c.tint = 0.0;
                c.highlights = 0.0;
                c.shadows = 0.0;
            }
        });

        ui.add_space(5.0);
        inset_panel_frame().show(ui, |ui| {
            ui.label(
                RichText::new("Detail, Blur & Vignette")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.0),
            );
            ui.add(egui::Slider::new(&mut c.sharpen_amount, 0.0..=1.0).text("Sharpen"));
            ui.add(egui::Slider::new(&mut c.blur_amount, 0.0..=1.0).text("Gaussian Blur"));
            ui.add(egui::Slider::new(&mut c.vignette_amount, 0.0..=1.0).text("Vignette"));
        });

        ui.add_space(5.0);
        let mut move_v2_fx = false;
        let selected_cid = c.id.clone();
        render_chroma_key_card(ui, c, &mut move_v2_fx);

        ui.add_space(5.0);
        ui.label(
            RichText::new(format!(
                "VFX Node Graph: {} filters • Color Nodes: {}",
                c.vfx_graph.compile_vf().len(),
                c.color_graph.nodes.len()
            ))
            .color(SILVER_MUTED)
            .size(10.5),
        );
        if move_v2_fx {
            move_v2_fx_id = Some(selected_cid);
        }
    } else {
        ui.label(
            RichText::new("Select a video clip to inspect effects, color tone, blur/sharpen, and chroma key.")
                .color(SILVER_MUTED)
                .size(11.0),
        );
        if ui
            .small_button(RichText::new("Open 60 Effects Library →").color(ELECTRIC_LIME))
            .clicked()
        {
            open_fx_library = true;
        }
    }
    if let Some(cid) = move_v2_fx_id {
        state.move_clip_to_overlay_track(&cid);
    }
    if open_fx_library {
        state.right_dock_mode = RightDockMode::Library;
        state.library_tab = LibraryTab::Effects;
    }
}

fn keyframed_slider_row(
    ui: &mut egui::Ui,
    label: &str,
    value: &mut f32,
    range: std::ops::RangeInclusive<f32>,
    on_kf: bool,
    has_kfs: bool,
) -> (bool, bool) {
    let mut slider_changed = false;
    let mut diamond_clicked = false;
    ui.horizontal(|ui| {
        let resp = ui.add(egui::Slider::new(value, range).text(label));
        if resp.changed() {
            slider_changed = true;
        }
        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
            let (glyph, col) = if on_kf {
                ("◆", ELECTRIC_LIME)
            } else if has_kfs {
                ("◇", TRACK_TITLE_AMBER)
            } else {
                ("◇", SILVER_MUTED)
            };
            if ui
                .add(
                    egui::Button::new(RichText::new(glyph).color(col).size(12.0))
                        .frame(false),
                )
                .on_hover_text(if on_kf {
                    "Remove keyframe at playhead"
                } else {
                    "Add keyframe at playhead"
                })
                .clicked()
            {
                diamond_clicked = true;
            }
        });
    });
    (slider_changed, diamond_clicked)
}

fn render_mini_easing_curve(
    ui: &mut egui::Ui,
    curve: EasingCurve,
    bx1: f32,
    by1: f32,
    bx2: f32,
    by2: f32,
    live_progress: Option<f32>,
) {
    let desired = Vec2::new(ui.available_width().max(160.0), 78.0);
    let (rect, _resp) = ui.allocate_exact_size(desired, egui::Sense::hover());
    let p = ui.painter_at(rect);

    p.rect_filled(rect, CornerRadius::same(5), Color32::from_rgb(13, 15, 20));
    p.rect_stroke(
        rect,
        CornerRadius::same(5),
        Stroke::new(1.0_f32, BORDER_HAIRLINE),
        StrokeKind::Inside,
    );

    let pad_x = 12.0_f32;
    let pad_y = 12.0_f32;
    let plot = Rect::from_min_max(
        Pos2::new(rect.left() + pad_x, rect.top() + pad_y),
        Pos2::new(rect.right() - pad_x, rect.bottom() - pad_y),
    );

    // Subtle 4x4 grid
    for step in 1..4 {
        let f = step as f32 / 4.0;
        let gx = plot.left() + plot.width() * f;
        let gy = plot.top() + plot.height() * f;
        p.line_segment(
            [Pos2::new(gx, plot.top()), Pos2::new(gx, plot.bottom())],
            Stroke::new(0.7_f32, Color32::from_rgb(28, 32, 40)),
        );
        p.line_segment(
            [Pos2::new(plot.left(), gy), Pos2::new(plot.right(), gy)],
            Stroke::new(0.7_f32, Color32::from_rgb(28, 32, 40)),
        );
    }

    // Map normalized (x in 0..1, y in -0.25..1.25) to canvas coordinates
    let to_pt = |nx: f32, ny: f32| -> Pos2 {
        let clamped_y = ny.clamp(-0.22, 1.22);
        let y_norm = (clamped_y + 0.15) / 1.30;
        Pos2::new(
            plot.left() + nx.clamp(0.0, 1.0) * plot.width(),
            plot.bottom() - y_norm * plot.height(),
        )
    };

    // Linear baseline reference
    p.line_segment(
        [to_pt(0.0, 0.0), to_pt(1.0, 1.0)],
        Stroke::new(0.9_f32, Color32::from_rgb(56, 62, 74)),
    );

    // Sampled easing curve polyline (32 segments)
    let samples = 32usize;
    let mut pts = Vec::with_capacity(samples + 1);
    for i in 0..=samples {
        let t = i as f32 / samples as f32;
        let y = curve.evaluate_with_handles(t, bx1, by1, bx2, by2);
        pts.push(to_pt(t, y));
    }
    p.add(egui::Shape::line(pts, Stroke::new(2.0_f32, ELECTRIC_LIME)));

    // Cubic Bezier tangent handles
    if curve == EasingCurve::Bezier {
        let p0 = to_pt(0.0, 0.0);
        let h1 = to_pt(bx1, by1);
        let p3 = to_pt(1.0, 1.0);
        let h2 = to_pt(bx2, by2);
        p.line_segment([p0, h1], Stroke::new(1.2_f32, TRACK_OVERLAY_CYAN));
        p.line_segment([p3, h2], Stroke::new(1.2_f32, TRACK_OVERLAY_CYAN));
        p.circle_filled(h1, 3.5, TRACK_OVERLAY_CYAN);
        p.circle_filled(h2, 3.5, TRACK_OVERLAY_CYAN);
    }

    // Endpoints
    p.circle_filled(to_pt(0.0, 0.0), 2.8, CHALK_WHITE);
    p.circle_filled(to_pt(1.0, 1.0), 2.8, CHALK_WHITE);

    // Live playhead progress marker along curve
    if let Some(t) = live_progress {
        let y = curve.evaluate_with_handles(t, bx1, by1, bx2, by2);
        let dot = to_pt(t, y);
        p.circle_filled(dot, 5.5, Color32::from_rgba_unmultiplied(186, 255, 57, 70));
        p.circle_filled(dot, 3.2, ELECTRIC_LIME);
    }

    p.text(
        Pos2::new(rect.left() + 6.0, rect.top() + 3.0),
        Align2::LEFT_TOP,
        curve.label(),
        FontId::proportional(9.5),
        SILVER_MUTED,
    );
}

fn render_chroma_key_card(ui: &mut egui::Ui, clip: &mut VideoClip, move_to_v2: &mut bool) {
    inset_panel_frame().show(ui, |ui| {
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Chroma Key / Green Screen")
                    .strong()
                    .color(TRACK_VFX_VIOLET)
                    .size(11.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if clip.track_index >= 1 {
                    pill_badge(
                        ui,
                        &format!("Overlay V{}", clip.track_index + 1),
                        Color32::from_rgb(16, 56, 72),
                        TRACK_OVERLAY_CYAN,
                    );
                } else if ui
                    .small_button(RichText::new("→ Move V2").color(TRACK_OVERLAY_CYAN))
                    .on_hover_text("Move this clip to Overlay Track V2 so keyed areas reveal V1 beneath")
                    .clicked()
                {
                    *move_to_v2 = true;
                }
            });
        });

        ui.checkbox(&mut clip.chroma_key_enabled, "Enable Real-Time Chroma Key");
        if clip.chroma_key_enabled {
            ui.add_space(3.0);
            let mut rgb = parse_hex_rgb(&clip.chroma_key_color_hex);

            ui.horizontal_wrapped(|ui| {
                let swatches: [(&str, [u8; 3], &str); 3] = [
                    ("Studio Green", [0, 177, 64], "#00B140"),
                    ("Pure Green", [0, 255, 0], "#00FF00"),
                    ("Studio Blue", [0, 71, 187], "#0047BB"),
                ];
                for (name, sw_rgb, hex) in swatches {
                    let active = clip.chroma_key_color_hex.eq_ignore_ascii_case(hex);
                    let sw_col = Color32::from_rgb(sw_rgb[0], sw_rgb[1], sw_rgb[2]);
                    let btn = egui::Button::new(RichText::new(name).size(10.0).color(CHALK_WHITE))
                        .fill(if active {
                            Color32::from_rgb(42, 52, 66)
                        } else {
                            ELEVATED_CTRL
                        })
                        .stroke(Stroke::new(
                            if active { 1.4_f32 } else { 0.8_f32 },
                            if active { ELECTRIC_LIME } else { sw_col },
                        ));
                    if ui.add(btn).clicked() {
                        clip.chroma_key_color_hex = hex.to_string();
                        rgb = sw_rgb;
                    }
                }
            });

            ui.add_space(2.0);
            ui.horizontal(|ui| {
                ui.label(RichText::new("Custom Color:").size(10.5).color(SILVER_MUTED));
                if egui::color_picker::color_edit_button_srgb(ui, &mut rgb).changed() {
                    clip.chroma_key_color_hex = format_hex_rgb(rgb);
                }
                ui.add(
                    egui::TextEdit::singleline(&mut clip.chroma_key_color_hex)
                        .desired_width(72.0),
                );
            });

            ui.add(
                egui::Slider::new(&mut clip.chroma_key_similarity, 0.01..=0.65)
                    .text("Tolerance"),
            );
            ui.add(
                egui::Slider::new(&mut clip.chroma_key_blend, 0.0..=0.40)
                    .text("Edge Softness"),
            );

            ui.horizontal(|ui| {
                let despill_tag = if clip.chroma_despill_type() == "blue" {
                    "Spill Suppress (Blue)"
                } else {
                    "Spill Suppress (Green)"
                };
                ui.checkbox(&mut clip.chroma_spill_suppress, despill_tag);
            });
            if clip.chroma_spill_suppress {
                ui.add(
                    egui::Slider::new(&mut clip.chroma_key_spill, 0.0..=1.0)
                        .text("Spill Strength"),
                );
            }

            ui.horizontal(|ui| {
                if ui.small_button("Reset Key").clicked() {
                    clip.chroma_key_color_hex = "#00B140".to_string();
                    clip.chroma_key_similarity = 0.28;
                    clip.chroma_key_blend = 0.12;
                    clip.chroma_spill_suppress = true;
                    clip.chroma_key_spill = 0.45;
                }
                ui.label(
                    RichText::new("Live GPU Preview + Export")
                        .size(9.5)
                        .color(SILVER_MUTED),
                );
            });
        }
    });
}

fn render_inspector_transition_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let mut open_tr_library = false;
    let mut pending_outgoing: Option<Option<String>> = None;
    let mut pending_incoming: Option<Option<String>> = None;
    let mut apply_all_spec: Option<(String, u64, EasingCurve)> = None;
    let mut clear_all = false;
    let mut mark_dirty = false;
    let selected_id = state.selected_video_id();

    if let Some(c) = state.selected_video_clip_mut() {
        let out_name = find_transition(c.transition_id.as_deref())
            .map(|t| t.name)
            .unwrap_or("Hard Cut (None)");
        let in_name = find_transition(c.incoming_transition_id.as_deref())
            .map(|t| t.name)
            .unwrap_or("Hard Cut (None)");

        inset_panel_frame().show(ui, |ui| {
            ui.label(
                RichText::new("Outgoing Transition (After This Clip)")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(11.5),
            );
            egui::ComboBox::from_id_salt("out_tr_combo")
                .selected_text(out_name)
                .show_ui(ui, |ui| {
                    if ui
                        .selectable_label(c.transition_id.is_none(), "Hard Cut (None)")
                        .clicked()
                    {
                        pending_outgoing = Some(None);
                    }
                    for tr in TRANSITIONS_50 {
                        let sel = c.transition_id.as_deref() == Some(tr.id);
                        if ui
                            .selectable_label(sel, format!("{} [{}]", tr.name, tr.category))
                            .clicked()
                        {
                            pending_outgoing = Some(Some(tr.id.to_string()));
                        }
                    }
                });

            let mut secs = c.transition_duration_ms as f32 / 1000.0;
            if ui
                .add(egui::Slider::new(&mut secs, 0.2..=3.0).text("Out Duration (s)"))
                .changed()
            {
                c.transition_duration_ms = (secs * 1000.0).round() as u64;
                mark_dirty = true;
            }
            let prev_curve = c.transition_curve;
            egui::ComboBox::from_id_salt("out_tr_easing")
                .selected_text(c.transition_curve.label())
                .show_ui(ui, |ui| {
                    for curve in EasingCurve::ALL {
                        ui.selectable_value(&mut c.transition_curve, curve, curve.label());
                    }
                });
            if c.transition_curve != prev_curve {
                mark_dirty = true;
            }

            ui.add_space(8.0);
            ui.separator();
            ui.add_space(4.0);
            ui.label(
                RichText::new("Incoming Transition (Start of Clip / Seam Override)")
                    .strong()
                    .color(TRACK_OVERLAY_CYAN)
                    .size(11.5),
            );
            egui::ComboBox::from_id_salt("in_tr_combo")
                .selected_text(in_name)
                .show_ui(ui, |ui| {
                    if ui
                        .selectable_label(c.incoming_transition_id.is_none(), "Hard Cut (None)")
                        .clicked()
                    {
                        pending_incoming = Some(None);
                    }
                    for tr in TRANSITIONS_50 {
                        let sel = c.incoming_transition_id.as_deref() == Some(tr.id);
                        if ui
                            .selectable_label(sel, format!("{} [{}]", tr.name, tr.category))
                            .clicked()
                        {
                            pending_incoming = Some(Some(tr.id.to_string()));
                        }
                    }
                });

            if c.incoming_transition_id.is_some() {
                let mut in_secs = c
                    .incoming_transition_duration_ms
                    .unwrap_or(c.transition_duration_ms) as f32
                    / 1000.0;
                if ui
                    .add(egui::Slider::new(&mut in_secs, 0.2..=3.0).text("In Duration (s)"))
                    .changed()
                {
                    c.incoming_transition_duration_ms = Some((in_secs * 1000.0).round() as u64);
                    mark_dirty = true;
                }
                let cur_in_curve = c.incoming_transition_curve.unwrap_or(c.transition_curve);
                let mut next_in_curve = cur_in_curve;
                egui::ComboBox::from_id_salt("in_tr_easing")
                    .selected_text(cur_in_curve.label())
                    .show_ui(ui, |ui| {
                        for curve in EasingCurve::ALL {
                            ui.selectable_value(&mut next_in_curve, curve, curve.label());
                        }
                    });
                if next_in_curve != cur_in_curve {
                    c.incoming_transition_curve = Some(next_in_curve);
                    mark_dirty = true;
                }
            }

            ui.add_space(6.0);
            ui.horizontal_wrapped(|ui| {
                if ui
                    .small_button(RichText::new("Quick Dissolve").color(ELECTRIC_LIME))
                    .clicked()
                {
                    pending_outgoing = Some(Some("tr_dissolve".to_string()));
                    c.transition_duration_ms = 650;
                    mark_dirty = true;
                }
                if let Some(ref cur_id) = c.transition_id {
                    if ui
                        .small_button(RichText::new("Apply to All Cuts").color(TRACK_OVERLAY_CYAN))
                        .clicked()
                    {
                        apply_all_spec =
                            Some((cur_id.clone(), c.transition_duration_ms, c.transition_curve));
                    }
                }
                if (c.transition_id.is_some() || c.incoming_transition_id.is_some())
                    && ui.small_button("Clear Both").clicked()
                {
                    pending_outgoing = Some(None);
                    pending_incoming = Some(None);
                }
                if ui.small_button(RichText::new("Clear All V1").color(ERROR_CRIMSON)).clicked() {
                    clear_all = true;
                }
                if ui
                    .small_button(RichText::new("Browse 50 Trans →").color(TRACK_OVERLAY_CYAN))
                    .clicked()
                {
                    open_tr_library = true;
                }
            });
        });
    } else {
        ui.label(
            RichText::new(
                "Select a video clip on the timeline to configure incoming & outgoing transitions, duration, and easing curves.",
            )
            .color(SILVER_MUTED)
            .size(11.0),
        );
    }

    if mark_dirty {
        state.unsaved_changes = true;
    }
    if let Some(ref id) = selected_id {
        if let Some(next_out) = pending_outgoing {
            state.set_clip_outgoing_transition(id, next_out);
        }
        if let Some(next_in) = pending_incoming {
            state.set_clip_incoming_transition(id, next_in);
        }
    }
    if let Some((tr_id, dur, curve)) = apply_all_spec {
        state.apply_transition_to_all_v1_cuts(&tr_id, dur, curve);
    }
    if clear_all {
        state.clear_all_v1_transitions();
    }
    if open_tr_library {
        state.right_dock_mode = RightDockMode::Library;
        state.library_tab = LibraryTab::Transitions;
    }
}

fn render_inspector_subtitles_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let sub_tracks = state.project.active_seq().effective_subtitle_tracks();
    if state.active_subtitle_track >= sub_tracks {
        state.active_subtitle_track = sub_tracks.saturating_sub(1);
    }

    // Subtitle Layer Picker + Add Layer
    ui.horizontal_wrapped(|ui| {
        ui.label(RichText::new("Sub Layer:").color(SILVER_MUTED).size(10.5));
        for si in 0..sub_tracks {
            if tab_chip(ui, &format!("Sub{}", si + 1), state.active_subtitle_track == si) {
                state.active_subtitle_track = si;
            }
        }
        if ui
            .small_button(RichText::new("+Sub Layer").color(TRACK_SUBTITLE_TEAL))
            .clicked()
        {
            state.add_subtitle_track_layer();
        }
    });
    ui.add_space(4.0);

    ui.horizontal_wrapped(|ui| {
        if ui
            .add(
                egui::Button::new(RichText::new("+ Cue at Playhead").strong().color(ON_LIME))
                    .fill(ELECTRIC_LIME),
            )
            .clicked()
        {
            let st = state.playhead_ms;
            let trk = state.active_subtitle_track;
            state.project.active_seq_mut().subtitle_cues.push(SubtitleCue {
                id: new_id(),
                start_ms: st,
                end_ms: st + 3_000,
                text: "New subtitle line".to_string(),
                track_index: trk,
                speaker: "Speaker 1".to_string(),
                language: "en".to_string(),
                font_size_px: state.ai_sub_font_size_px.clamp(6.0, 120.0),
                color_hex: "#FFFFFF".to_string(),
                background_plate: true,
                pos_y_norm: 0.90,
                outline_enabled: true,
                plate_opacity: 0.72,
                word_pop: false,
                ..Default::default()
            });
            state.status_banner = format!("Added subtitle cue on Sub{}", trk + 1);
        }
        if ui.small_button("Import SRT/VTT").clicked() {
            if let Some(p) = rfd::FileDialog::new()
                .add_filter("Subtitles", &["srt", "vtt"])
                .pick_file()
            {
                if let Ok(txt) = std::fs::read_to_string(&p) {
                    let trk = state.active_subtitle_track;
                    let mut parsed = parse_subtitles(&txt);
                    for cue in &mut parsed {
                        cue.track_index = trk;
                    }
                    let cnt = parsed.len();
                    state.project.active_seq_mut().subtitle_cues.extend(parsed);
                    state.status_banner =
                        format!("Imported {cnt} subtitle cues onto Sub{}", trk + 1);
                }
            }
        }
        if ui.small_button("Export SRT").clicked() {
            if let Some(p) = rfd::FileDialog::new()
                .set_file_name(format!("{}.srt", state.project.title))
                .add_filter("SRT", &["srt"])
                .save_file()
            {
                let srt = format_srt(&state.project.active_seq().subtitle_cues);
                let _ = std::fs::write(&p, srt);
                state.status_banner = format!("Exported SRT to {}", p.display());
            }
        }
    });

    ui.add_space(6.0);
    // Global Subtitle Style Preset Bar (applies to all cues on active subtitle layer)
    inset_panel_frame().show(ui, |ui| {
        ui.label(
            RichText::new(format!(
                "Style Presets — Sub{}",
                state.active_subtitle_track + 1
            ))
            .strong()
            .color(TRACK_SUBTITLE_TEAL)
            .size(11.0),
        );
        ui.horizontal_wrapped(|ui| {
            let trk = state.active_subtitle_track;
            if ui.small_button("Classic Cinema").clicked() {
                for c in &mut state.project.active_seq_mut().subtitle_cues {
                    if c.track_index == trk {
                        c.color_hex = "#FFFFFF".to_string();
                        c.font_size_px = 16.0;
                        c.background_plate = true;
                        c.plate_opacity = 0.72;
                        c.outline_enabled = true;
                        c.word_pop = false;
                        c.pos_y_norm = 0.90;
                    }
                }
                state.ai_sub_font_size_px = 16.0;
            }
            if ui.small_button("Viral Reels Pop").clicked() {
                for c in &mut state.project.active_seq_mut().subtitle_cues {
                    if c.track_index == trk {
                        c.color_hex = "#FFE600".to_string();
                        c.font_size_px = 26.0;
                        c.background_plate = true;
                        c.plate_opacity = 0.85;
                        c.outline_enabled = true;
                        c.word_pop = true;
                        c.pos_y_norm = 0.74;
                    }
                }
                state.ai_sub_font_size_px = 26.0;
            }
            if ui.small_button("Minimal Outline").clicked() {
                for c in &mut state.project.active_seq_mut().subtitle_cues {
                    if c.track_index == trk {
                        c.color_hex = "#FFFFFF".to_string();
                        c.font_size_px = 16.0;
                        c.background_plate = false;
                        c.outline_enabled = true;
                        c.word_pop = false;
                        c.pos_y_norm = 0.91;
                    }
                }
                state.ai_sub_font_size_px = 16.0;
            }
        });
    });

    ui.add_space(6.0);
    let mut delete_id: Option<String> = None;
    let mut apply_size_all_px: Option<f32> = None;
    let mut apply_anim_all: Option<(
        SubtitleTransitionKind,
        SubtitleTransitionKind,
        u64,
        u64,
        EasingCurve,
    )> = None;
    let current_ph_ms = state.playhead_ms;
    let active_sub_trk = state.active_subtitle_track;
    for cue in &mut state.project.active_seq_mut().subtitle_cues {
        if cue.track_index != active_sub_trk {
            continue;
        }
        inset_panel_frame().show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new(format!(
                        "Sub{} • {} → {}",
                        cue.track_index + 1,
                        format_timecode(cue.start_ms, 30),
                        format_timecode(cue.end_ms, 30)
                    ))
                    .monospace()
                    .color(TRACK_SUBTITLE_TEAL)
                    .size(9.5),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .small_button(RichText::new("✕").color(PRO_CRIMSON))
                        .clicked()
                    {
                        delete_id = Some(cue.id.clone());
                    }
                });
            });
            ui.text_edit_singleline(&mut cue.text);
            ui.horizontal(|ui| {
                ui.label(RichText::new("Speaker:").color(SILVER_MUTED).size(10.0));
                ui.add(egui::TextEdit::singleline(&mut cue.speaker).desired_width(110.0));
                ui.label(RichText::new("Hex:").color(SILVER_MUTED).size(10.0));
                ui.add(egui::TextEdit::singleline(&mut cue.color_hex).desired_width(66.0));
            });
            ui.horizontal(|ui| {
                if ui
                    .add_enabled(cue.font_size_px > 6.0, egui::Button::new("−").small())
                    .on_hover_text("Decrease size by 1px")
                    .clicked()
                {
                    cue.font_size_px = (cue.font_size_px - 1.0).clamp(6.0, 120.0);
                }
                ui.add(
                    egui::Slider::new(&mut cue.font_size_px, 6.0..=120.0)
                        .step_by(1.0)
                        .text("px"),
                );
                if ui
                    .add_enabled(cue.font_size_px < 120.0, egui::Button::new("+").small())
                    .on_hover_text("Increase size by 1px")
                    .clicked()
                {
                    cue.font_size_px = (cue.font_size_px + 1.0).clamp(6.0, 120.0);
                }
                if ui
                    .small_button(RichText::new("Apply All").color(ELECTRIC_LIME))
                    .on_hover_text("Apply this exact size to all subtitles (Ctrl+Z to undo)")
                    .clicked()
                {
                    apply_size_all_px = Some(cue.font_size_px);
                }
            });
            ui.add(egui::Slider::new(&mut cue.pos_y_norm, 0.15..=0.95).text("Vertical Y"));
            ui.horizontal_wrapped(|ui| {
                ui.checkbox(&mut cue.background_plate, "Plate");
                ui.checkbox(&mut cue.outline_enabled, "Outline");
                ui.checkbox(&mut cue.word_pop, "Word Pop");
            });
            if cue.background_plate {
                ui.add(egui::Slider::new(&mut cue.plate_opacity, 0.1..=1.0).text("Plate Opacity"));
            }

            // Keyframe Animation & 16-Preset Entrance/Exit Transitions
            egui::CollapsingHeader::new(
                RichText::new(format!(
                    "✦ Animation ({} / {} • {} KF)",
                    cue.entrance_anim.label(),
                    cue.exit_anim.label(),
                    cue.keyframes.len()
                ))
                .color(TRACK_TITLE_AMBER)
                .size(10.5),
            )
            .id_salt(format!("sub_anim_hdr_{}", cue.id))
            .show(ui, |ui| {
                ui.horizontal(|ui| {
                    egui::ComboBox::from_id_salt(format!("sub_in_{}", cue.id))
                        .selected_text(format!("In: {}", cue.entrance_anim.label()))
                        .width(120.0)
                        .show_ui(ui, |ui| {
                            for kind in SubtitleTransitionKind::ALL {
                                ui.selectable_value(&mut cue.entrance_anim, kind, kind.label());
                            }
                        });
                    egui::ComboBox::from_id_salt(format!("sub_out_{}", cue.id))
                        .selected_text(format!("Out: {}", cue.exit_anim.label()))
                        .width(120.0)
                        .show_ui(ui, |ui| {
                            for kind in SubtitleTransitionKind::ALL {
                                ui.selectable_value(&mut cue.exit_anim, kind, kind.label());
                            }
                        });
                });
                let mut in_ms = cue.entrance_ms as f32;
                if ui
                    .add(egui::Slider::new(&mut in_ms, 100.0..=1500.0).text("In ms"))
                    .changed()
                {
                    cue.entrance_ms = in_ms.round() as u64;
                }
                let mut out_ms = cue.exit_ms as f32;
                if ui
                    .add(egui::Slider::new(&mut out_ms, 100.0..=1500.0).text("Out ms"))
                    .changed()
                {
                    cue.exit_ms = out_ms.round() as u64;
                }
                ui.horizontal(|ui| {
                    egui::ComboBox::from_id_salt(format!("sub_ease_{}", cue.id))
                        .selected_text(format!("Ease: {}", cue.anim_easing.label()))
                        .width(130.0)
                        .show_ui(ui, |ui| {
                            for curve in EasingCurve::ALL {
                                ui.selectable_value(&mut cue.anim_easing, curve, curve.label());
                            }
                        });
                    if ui
                        .small_button(RichText::new("Apply Anim All").color(ELECTRIC_LIME))
                        .on_hover_text("Apply In/Out transitions, speed, and easing to all captions")
                        .clicked()
                    {
                        apply_anim_all = Some((
                            cue.entrance_anim,
                            cue.exit_anim,
                            cue.entrance_ms,
                            cue.exit_ms,
                            cue.anim_easing,
                        ));
                    }
                });
                ui.separator();
                ui.horizontal(|ui| {
                    if ui
                        .small_button(RichText::new("+ Keyframe at Playhead").color(TRACK_OVERLAY_CYAN))
                        .clicked()
                    {
                        let local = current_ph_ms
                            .saturating_sub(cue.start_ms)
                            .min(cue.end_ms.saturating_sub(cue.start_ms));
                        cue.keyframes.push(SubtitleKeyframe {
                            id: new_id(),
                            time_offset_ms: local,
                            offset_x: 0.0,
                            offset_y: 0.0,
                            scale: 1.0,
                            rotation_deg: 0.0,
                            opacity: 1.0,
                        });
                        cue.keyframes.sort_by_key(|k| k.time_offset_ms);
                    }
                    if !cue.keyframes.is_empty() && ui.small_button("Clear KF").clicked() {
                        cue.keyframes.clear();
                    }
                });
                let mut rm_kf_idx: Option<usize> = None;
                for (kidx, kf) in cue.keyframes.iter_mut().enumerate() {
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new(format!("◆ {:.2}s", kf.time_offset_ms as f32 / 1000.0))
                                .monospace()
                                .color(ELECTRIC_LIME)
                                .size(9.5),
                        );
                        ui.add(egui::DragValue::new(&mut kf.offset_x).speed(0.01).range(-0.8..=0.8).prefix("X "));
                        ui.add(egui::DragValue::new(&mut kf.offset_y).speed(0.01).range(-0.8..=0.8).prefix("Y "));
                        ui.add(egui::DragValue::new(&mut kf.scale).speed(0.02).range(0.2..=2.5).prefix("S "));
                        ui.add(egui::DragValue::new(&mut kf.opacity).speed(0.02).range(0.0..=1.0).prefix("α "));
                        if ui.small_button("✕").clicked() {
                            rm_kf_idx = Some(kidx);
                        }
                    });
                }
                if let Some(rm) = rm_kf_idx {
                    cue.keyframes.remove(rm);
                }
            });
        });
        ui.add_space(3.0);
    }
    if let Some(did) = delete_id {
        state
            .project
            .active_seq_mut()
            .subtitle_cues
            .retain(|c| c.id != did);
    }
    if let Some(sz) = apply_size_all_px {
        state.apply_subtitle_size_to_all(sz, false);
    }
    if let Some((e_in, e_out, in_ms, out_ms, ease)) = apply_anim_all {
        state.apply_subtitle_animation_to_all(e_in, e_out, in_ms, out_ms, ease, false);
    }
}

fn render_inspector_file_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    // Project Identity & Timeline Settings
    inset_panel_frame().show(ui, |ui| {
        ui.label(
            RichText::new("Project & Sequence Settings")
                .strong()
                .color(ELECTRIC_LIME)
                .size(11.0),
        );
        ui.horizontal(|ui| {
            ui.label(RichText::new("Title:").color(SILVER_MUTED).size(10.5));
            ui.text_edit_singleline(&mut state.project.title);
        });
        ui.horizontal_wrapped(|ui| {
            ui.label(RichText::new("Aspect:").color(SILVER_MUTED).size(10.5));
            for asp in AspectRatio::ALL {
                if tab_chip(ui, asp.label(), state.project.aspect_ratio == asp) {
                    state.project.aspect_ratio = asp;
                }
            }
        });
        ui.horizontal_wrapped(|ui| {
            ui.label(RichText::new("FPS:").color(SILVER_MUTED).size(10.5));
            let cur_fps = state.project.active_seq().fps;
            for fps in [24u32, 30, 60] {
                if tab_chip(ui, &format!("{fps}"), cur_fps == fps) {
                    state.project.active_seq_mut().fps = fps;
                }
            }
        });
        ui.add_space(4.0);
        ui.horizontal_wrapped(|ui| {
            if ui.small_button("Save Project…").clicked() {
                if let Some(p) = rfd::FileDialog::new()
                    .set_file_name(format!("{}.lumacut.json", state.project.title))
                    .add_filter("LumaCut Project", &["json", "lumacut"])
                    .save_file()
                {
                    state.save_project_to(p);
                }
            }
            if ui.small_button("Open Project…").clicked() {
                if let Some(p) = rfd::FileDialog::new()
                    .add_filter("LumaCut Project", &["json", "lumacut"])
                    .pick_file()
                {
                    state.open_project_file(p);
                }
            }
        });
    });

    ui.add_space(6.0);

    // Brand Watermark Configuration
    inset_panel_frame().show(ui, |ui| {
        ui.label(
            RichText::new("Brand Watermark")
                .strong()
                .color(CHALK_WHITE)
                .size(11.0),
        );
        let wm = &mut state.project.watermark;
        ui.checkbox(&mut wm.enabled, "Burn Brand Watermark");
        ui.text_edit_singleline(&mut wm.text);
        ui.add(egui::Slider::new(&mut wm.font_size, 12.0..=56.0).text("Font Size"));
        ui.add(egui::Slider::new(&mut wm.opacity, 0.1..=1.0).text("Opacity"));
        egui::ComboBox::from_label("Position")
            .selected_text(wm.position.label())
            .show_ui(ui, |ui| {
                for pos in WatermarkPosition::ALL {
                    ui.selectable_value(&mut wm.position, pos, pos.label());
                }
            });
    });

    ui.add_space(6.0);
    if let Some(clip) = state.selected_video_clip().cloned() {
        inset_panel_frame().show(ui, |ui| {
            ui.label(
                RichText::new("Selected Source Clip")
                    .strong()
                    .color(TRACK_OVERLAY_CYAN)
                    .size(11.0),
            );
            ui.label(
                RichText::new(format!("Name: {}", clip.display_name))
                    .color(CHALK_WHITE)
                    .size(10.5),
            );
            ui.label(
                RichText::new(format!(
                    "Resolution: {}×{} • Duration: {}",
                    clip.width,
                    clip.height,
                    format_timecode(clip.duration_ms(), 30)
                ))
                .color(SILVER_MUTED)
                .size(10.5),
            );
            ui.label(
                RichText::new(format!(
                    "Proxy: {}",
                    if clip.proxy_file_path.is_some() {
                        "720p Ready"
                    } else {
                        "Original Master"
                    }
                ))
                .color(ELECTRIC_LIME)
                .size(10.5),
            );
            ui.label(RichText::new(&clip.file_path).color(SLATE_DIM).size(9.5));
            ui.add_space(4.0);
            ui.horizontal(|ui| {
                if ui.small_button("Build 720p Proxy").clicked() {
                    state.proxy_generating.insert(clip.file_path.clone());
                    ffmpeg.generate_proxy_720p_async(clip.file_path.clone());
                    state.status_banner = format!("Generating 720p proxy for '{}'…", clip.display_name);
                }
            });
        });
    } else {
        ui.label(
            RichText::new("Select a clip on the timeline to inspect source metadata and proxy status.")
                .color(SILVER_MUTED)
                .size(10.5),
        );
    }
}

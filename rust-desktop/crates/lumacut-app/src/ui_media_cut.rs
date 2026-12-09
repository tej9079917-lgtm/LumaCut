use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{format_timecode, new_id, MediaBinFolder, MediaKind};
use crate::subtitles::{format_srt, parse_subtitles};
use crate::theme::{
    inset_panel_frame, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM,
    TRACK_AUDIO_EMERALD, TRACK_AUDIO_FILL, TRACK_OVERLAY_CYAN, TRACK_SUBTITLE_TEAL,
    TRACK_VIDEO_BLUE, TRACK_VIDEO_FILL,
};
use crate::ui_panels::{pill_badge, render_center_preview_card};
use crate::ui_timeline::render_bottom_timeline_card;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, Vec2,
};
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::collections::HashMap;
use std::sync::{Arc, Mutex};

/// Workspace 1: MEDIA — Bins, Smart Bins, Duplicate Detector, Relink Missing Media, Proxies, Metadata & Subtitles Import.
pub fn render_media_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    // Left Panel: Bins & Smart Bins
    egui::SidePanel::left("ws_media_bins")
        .resizable(true)
        .default_width(235.0)
        .min_width(190.0)
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(5, 4)))
        .show(ctx, |ui| {
            studio_card_frame().show(ui, |ui| {
                ui.set_min_size(ui.available_size());
                ui.label(RichText::new("Media Bins").strong().color(CHALK_WHITE).size(12.5));
                ui.add_space(4.0);

                let bin_items: Vec<(String, String)> = state
                    .project
                    .bin_folders
                    .iter()
                    .map(|b| (b.id.clone(), b.name.clone()))
                    .collect();

                if bin_row(ui, "▣ All Media", state.selected_bin_folder == "all") {
                    state.selected_bin_folder = "all".to_string();
                }
                for (id, name) in bin_items {
                    if bin_row(ui, &format!("📁 {name}"), state.selected_bin_folder == id) {
                        state.selected_bin_folder = id;
                    }
                }

                ui.add_space(6.0);
                ui.horizontal(|ui| {
                    ui.add(
                        egui::TextEdit::singleline(&mut state.new_bin_name)
                            .desired_width(120.0)
                            .hint_text("New bin…"),
                    );
                    if ui.small_button("+ Bin").clicked() && !state.new_bin_name.trim().is_empty() {
                        let name = std::mem::take(&mut state.new_bin_name);
                        state.project.bin_folders.push(MediaBinFolder {
                            id: format!("bin_{}", &new_id()[..6]),
                            name: name.trim().to_string(),
                        });
                    }
                });

                ui.add_space(10.0);
                ui.separator();
                ui.add_space(6.0);
                ui.label(RichText::new("Smart Bins").strong().color(ELECTRIC_LIME).size(12.0));
                ui.add_space(4.0);

                for (key, lbl) in [
                    ("4k", "✦ 4K / High-Res"),
                    ("proxies", "⚡ 720p Proxies Ready"),
                    ("video", "▣ Video Clips"),
                    ("audio", "♫ Audio & Music"),
                    ("images", "◈ Stills & Graphics"),
                    ("duplicates", "⚠ Duplicate Files"),
                ] {
                    if bin_row(ui, lbl, state.selected_bin_folder == key) {
                        state.selected_bin_folder = key.to_string();
                    }
                }
            });
        });

    // Right Panel: Source Monitor + Full Technical Metadata & Tagging Inspector
    egui::SidePanel::right("ws_media_metadata")
        .resizable(true)
        .default_width(340.0)
        .min_width(270.0)
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(5, 4)))
        .show(ctx, |ui| {
            studio_card_frame().show(ui, |ui| {
                ui.set_min_size(ui.available_size());
                ui.label(
                    RichText::new("Metadata & Source Inspector")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(12.5),
                );
                ui.add_space(6.0);
                ui.allocate_ui(Vec2::new(ui.available_width(), 195.0), |ui| {
                    render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, true);
                });
                ui.add_space(8.0);
                ui.separator();
                ui.add_space(6.0);

                let selected_id = state.selected_media_asset_id.clone();
                if let Some(sel_id) = selected_id {
                    if let Some(asset) = state
                        .project
                        .media_bin
                        .iter()
                        .find(|a| a.id == sel_id)
                        .cloned()
                    {
                        ui.label(RichText::new(&asset.display_name).strong().color(ELECTRIC_LIME));
                        ui.label(
                            RichText::new(format!(
                                "{}×{} • {:.2} fps • {}",
                                asset.width,
                                asset.height,
                                asset.fps,
                                format_timecode(asset.duration_ms, 30)
                            ))
                            .monospace()
                            .color(CHALK_WHITE)
                            .size(11.0),
                        );
                        ui.label(
                            RichText::new(format!(
                                "Video Codec: {}  |  Audio: {} ({} ch)",
                                if asset.video_codec.is_empty() {
                                    "N/A"
                                } else {
                                    &asset.video_codec
                                },
                                if asset.audio_codec.is_empty() {
                                    "None"
                                } else {
                                    &asset.audio_codec
                                },
                                asset.audio_channels
                            ))
                            .color(SILVER_MUTED)
                            .size(11.0),
                        );
                        ui.label(
                            RichText::new(format!(
                                "Size: {:.2} MB • Hash: {}",
                                asset.file_size_bytes as f64 / (1024.0 * 1024.0),
                                if asset.file_hash.is_empty() {
                                    "—"
                                } else {
                                    &asset.file_hash
                                }
                            ))
                            .color(SLATE_DIM)
                            .size(10.5),
                        );
                        ui.add_space(6.0);

                        if asset.is_missing() {
                            pill_badge(ui, "OFFLINE / MISSING FILE", ERROR_CRIMSON, ELEVATED_CTRL);
                            if ui.button("Relink Missing Media…").clicked() {
                                if let Some(new_p) = rfd::FileDialog::new().pick_file() {
                                    state.relink_missing_asset(&asset.id, new_p);
                                }
                            }
                        }

                        ui.horizontal_wrapped(|ui| {
                            if asset.kind != MediaKind::Audio {
                                if ui
                                    .add(
                                        egui::Button::new(RichText::new("+ Append to V1").color(ON_LIME))
                                            .fill(ELECTRIC_LIME),
                                    )
                                    .clicked()
                                {
                                    state.add_asset_to_video_track(&asset, 0);
                                }
                                if ui.button("+ Overlay V2").clicked() {
                                    state.add_asset_to_video_track(&asset, 1);
                                }
                                if ui.button("Build 720p Proxy").clicked() {
                                    state.proxy_generating.insert(asset.file_path.clone());
                                    ffmpeg.generate_proxy_720p_async(asset.file_path.clone());
                                }
                            } else if ui
                                .add(
                                    egui::Button::new(RichText::new("+ Add to A1").color(ON_LIME))
                                        .fill(TRACK_AUDIO_EMERALD),
                                )
                                .clicked()
                            {
                                state.add_asset_to_audio_track(&asset, 0);
                            }
                        });

                        ui.add_space(8.0);
                        ui.label(RichText::new("Media Tags").strong().color(CHALK_WHITE).size(11.0));
                        ui.horizontal_wrapped(|ui| {
                            for tag in &asset.tags {
                                pill_badge(ui, tag, TRACK_OVERLAY_CYAN, ELEVATED_CTRL);
                            }
                        });
                        ui.horizontal(|ui| {
                            ui.add(
                                egui::TextEdit::singleline(&mut state.new_tag_input)
                                    .desired_width(140.0)
                                    .hint_text("Add tag (e.g. A-Roll)…"),
                            );
                            if ui.small_button("+ Tag").clicked()
                                && !state.new_tag_input.trim().is_empty()
                            {
                                let t = std::mem::take(&mut state.new_tag_input).trim().to_string();
                                if let Some(a) = state
                                    .project
                                    .media_bin
                                    .iter_mut()
                                    .find(|x| x.id == sel_id)
                                {
                                    if !a.tags.contains(&t) {
                                        a.tags.push(t);
                                    }
                                }
                            }
                        });
                    }
                } else {
                    ui.label(
                        RichText::new("Select any clip in the Media Pool to inspect technical codecs, tags, proxies, or relink offline media.")
                            .color(SILVER_MUTED)
                            .size(11.0),
                    );
                }
            });
        });

    // Center Panel: Media Pool Grid + Import Toolbar
    egui::CentralPanel::default()
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(2, 4)))
        .show(ctx, |ui| {
            studio_card_frame().show(ui, |ui| {
                ui.set_min_size(ui.available_size());
                ui.horizontal_wrapped(|ui| {
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("+ Import Video / Images").strong().color(ON_LIME),
                            )
                            .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        import_media_dialog(ffmpeg);
                    }
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("+ Import Audio").color(TRACK_AUDIO_EMERALD),
                            )
                            .fill(ELEVATED_CTRL),
                        )
                        .clicked()
                    {
                        import_audio_dialog(ffmpeg);
                    }
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("+ Import Subtitles (SRT/VTT)")
                                    .color(TRACK_SUBTITLE_TEAL),
                            )
                            .fill(ELEVATED_CTRL),
                        )
                        .clicked()
                    {
                        if let Some(p) = rfd::FileDialog::new()
                            .add_filter("Subtitles", &["srt", "vtt"])
                            .pick_file()
                        {
                            if let Ok(raw) = std::fs::read_to_string(&p) {
                                let cues = parse_subtitles(&raw);
                                let count = cues.len();
                                state.push_undo_snapshot();
                                state.project.active_seq_mut().subtitle_cues = cues;
                                state.status_banner = format!("Imported {count} subtitle cues");
                            }
                        }
                    }
                    if !state.project.active_seq().subtitle_cues.is_empty()
                        && ui.small_button("Export .SRT").clicked()
                    {
                        if let Some(p) = rfd::FileDialog::new()
                            .set_file_name("subtitles.srt")
                            .add_filter("SRT Subtitles", &["srt"])
                            .save_file()
                        {
                            let srt = format_srt(&state.project.active_seq().subtitle_cues);
                            let _ = std::fs::write(&p, srt);
                            state.status_banner = format!("Exported SRT to {}", p.display());
                        }
                    }
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        ui.add(
                            egui::TextEdit::singleline(&mut state.media_search)
                                .desired_width(180.0)
                                .hint_text("Search media or tags…"),
                        );
                    });
                });

                ui.add_space(8.0);
                ui.separator();
                ui.add_space(8.0);

                // Compute duplicate file hashes
                let mut hash_counts: HashMap<String, usize> = HashMap::new();
                for a in &state.project.media_bin {
                    if !a.file_hash.is_empty() {
                        *hash_counts.entry(a.file_hash.clone()).or_insert(0) += 1;
                    }
                }

                let q = state.media_search.trim().to_ascii_lowercase();
                let filter_key = state.selected_bin_folder.clone();
                let filtered: Vec<_> = state
                    .project
                    .media_bin
                    .iter()
                    .filter(|a| {
                        let bin_ok = match filter_key.as_str() {
                            "all" => true,
                            "4k" => a.is_high_res_4k(),
                            "proxies" => a.proxy_file_path.is_some(),
                            "video" => a.kind == MediaKind::Video,
                            "audio" => a.kind == MediaKind::Audio,
                            "images" => a.kind == MediaKind::Image,
                            "duplicates" => {
                                !a.file_hash.is_empty()
                                    && hash_counts.get(&a.file_hash).copied().unwrap_or(0) > 1
                            }
                            folder_id => a.folder_id.as_deref() == Some(folder_id),
                        };
                        let search_ok = q.is_empty()
                            || a.display_name.to_ascii_lowercase().contains(&q)
                            || a.tags.iter().any(|t| t.to_ascii_lowercase().contains(&q));
                        bin_ok && search_ok
                    })
                    .cloned()
                    .collect();

                if filtered.is_empty() {
                    ui.centered_and_justified(|ui| {
                        ui.label(
                            RichText::new("No media in this bin.\nImport MP4, MOV, MKV, MXF, WAV, MP3, PNG, or SRT files above.")
                                .color(SILVER_MUTED)
                                .size(12.5),
                        );
                    });
                } else {
                    egui::ScrollArea::vertical().show(ui, |ui| {
                        ui.horizontal_wrapped(|ui| {
                            for asset in filtered {
                                let is_sel = state.selected_media_asset_id.as_deref()
                                    == Some(asset.id.as_str());
                                let is_dup = !asset.file_hash.is_empty()
                                    && hash_counts.get(&asset.file_hash).copied().unwrap_or(0) > 1;
                                let frame_stroke = if asset.is_missing() {
                                    ERROR_CRIMSON
                                } else if is_sel {
                                    ELECTRIC_LIME
                                } else {
                                    BORDER_HAIRLINE
                                };
                                egui::Frame::new()
                                    .fill(GRAPHITE_CANVAS)
                                    .stroke(Stroke::new(if is_sel { 1.6_f32 } else { 1.0_f32 }, frame_stroke))
                                    .corner_radius(CornerRadius::same(6))
                                    .inner_margin(egui::Margin::same(8))
                                    .show(ui, |ui| {
                                        ui.set_width(185.0);
                                        let kind_col = match asset.kind {
                                            MediaKind::Video => TRACK_VIDEO_BLUE,
                                            MediaKind::Audio => TRACK_AUDIO_EMERALD,
                                            MediaKind::Image => TRACK_OVERLAY_CYAN,
                                        };
                                        let (thumb_rect, resp) = ui.allocate_exact_size(
                                            Vec2::new(185.0, 104.0),
                                            egui::Sense::click(),
                                        );
                                        let tex_id = if asset.kind != MediaKind::Audio {
                                            state.thumbnails.get_or_request(
                                                ui.ctx(),
                                                ffmpeg,
                                                &asset.file_path,
                                            )
                                        } else {
                                            None
                                        };
                                        let p = ui.painter_at(thumb_rect);
                                        if let Some(tid) = tex_id {
                                            p.image(
                                                tid,
                                                thumb_rect,
                                                Rect::from_min_max(
                                                    Pos2::ZERO,
                                                    Pos2::new(1.0, 1.0),
                                                ),
                                                Color32::WHITE,
                                            );
                                        } else {
                                            p.rect_filled(
                                                thumb_rect,
                                                CornerRadius::same(5),
                                                if asset.kind == MediaKind::Audio {
                                                    TRACK_AUDIO_FILL
                                                } else {
                                                    TRACK_VIDEO_FILL
                                                },
                                            );
                                            let thumb_label = if asset.kind == MediaKind::Audio {
                                                "♫ AUDIO WAVE".to_string()
                                            } else {
                                                format!("{}×{}", asset.width, asset.height)
                                            };
                                            p.text(
                                                thumb_rect.center(),
                                                Align2::CENTER_CENTER,
                                                thumb_label,
                                                FontId::monospace(10.5),
                                                kind_col,
                                            );
                                        }
                                        let dur_sec = asset.duration_ms / 1000;
                                        let dur_pill = Rect::from_min_size(
                                            Pos2::new(
                                                thumb_rect.right() - 42.0,
                                                thumb_rect.bottom() - 20.0,
                                            ),
                                            Vec2::new(37.0, 15.0),
                                        );
                                        p.rect_filled(
                                            dur_pill,
                                            CornerRadius::same(4),
                                            Color32::from_rgba_unmultiplied(8, 10, 14, 210),
                                        );
                                        p.text(
                                            dur_pill.center(),
                                            Align2::CENTER_CENTER,
                                            format!("{}:{:02}", dur_sec / 60, dur_sec % 60),
                                            FontId::monospace(9.0),
                                            CHALK_WHITE,
                                        );
                                        if resp.clicked() {
                                            state.selected_media_asset_id = Some(asset.id.clone());
                                        }
                                        ui.add_space(4.0);
                                        ui.label(
                                            RichText::new(&asset.display_name)
                                                .strong()
                                                .color(CHALK_WHITE)
                                                .size(11.0),
                                        );
                                        ui.horizontal(|ui| {
                                            ui.label(
                                                RichText::new(format!(
                                                    "{} • {:.0}fps",
                                                    format_timecode(asset.duration_ms, 30),
                                                    asset.fps
                                                ))
                                                .monospace()
                                                .color(SILVER_MUTED)
                                                .size(9.5),
                                            );
                                            if is_dup {
                                                pill_badge(ui, "DUP", PRO_CRIMSON, ELEVATED_CTRL);
                                            }
                                        });
                                        ui.add_space(3.0);
                                        ui.horizontal(|ui| {
                                            if asset.kind == MediaKind::Audio {
                                                if ui.small_button("+A1").clicked() {
                                                    state.add_asset_to_audio_track(&asset, 0);
                                                }
                                                if ui.small_button("+A2").clicked() {
                                                    state.add_asset_to_audio_track(&asset, 1);
                                                }
                                            } else {
                                                if ui.small_button("+V1").clicked() {
                                                    state.add_asset_to_video_track(&asset, 0);
                                                }
                                                if ui.small_button("+V2").clicked() {
                                                    state.add_asset_to_video_track(&asset, 1);
                                                }
                                            }
                                        });
                                    });
                                ui.add_space(6.0);
                            }
                        });
                    });
                }
            });
        });
}

/// Workspace 2: CUT — Modeled on Screenshot 2 (Left Media Pool, Right GPU Viewer, Bottom Dual Overview + Detail Timeline).
pub fn render_cut_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    // Bottom Dual Timeline Panel (Full Overview Tape + Detailed Zoomed Cut Timeline)
    egui::TopBottomPanel::bottom("ws_cut_dual_timeline")
        .resizable(true)
        .default_height(300.0)
        .min_height(220.0)
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(5, 4)))
        .show(ctx, |ui| {
            // Top Overview Tape Strip (shows entire sequence at once, click anywhere to jump!)
            inset_panel_frame().show(ui, |ui| {
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("FULL SEQUENCE OVERVIEW")
                            .strong()
                            .color(SILVER_MUTED)
                            .size(10.0),
                    );
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("✂ Smart Split (S)").strong().color(ON_LIME).size(10.5),
                            )
                            .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        state.split_at_playhead();
                    }
                    if ui.small_button("Ripple Delete").clicked() {
                        state.delete_selected();
                    }
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        ui.label(
                            RichText::new(format_timecode(state.playhead_ms, 30))
                                .monospace()
                                .color(CHALK_WHITE)
                                .size(11.0),
                        );
                    });
                });
                ui.add_space(3.0);
                let total_ms = state.project.active_seq().total_duration_ms().max(1_000);
                let (rect, resp) = ui.allocate_exact_size(
                    Vec2::new(ui.available_width(), 44.0),
                    egui::Sense::click_and_drag(),
                );
                let p = ui.painter_at(rect);
                p.rect_filled(rect, CornerRadius::same(3), Color32::from_rgb(0x0E, 0x10, 0x14));

                let placed = state.project.active_seq().placed_video_clips();
                for pl in &placed {
                    let x0 = rect.left() + (pl.start_ms as f32 / total_ms as f32) * rect.width();
                    let x1 = rect.left() + (pl.end_ms as f32 / total_ms as f32) * rect.width();
                    let cr = Rect::from_min_max(
                        Pos2::new(x0, rect.top() + 4.0),
                        Pos2::new(x1.max(x0 + 3.0), rect.top() + 20.0),
                    );
                    p.rect_filled(cr, CornerRadius::same(2), TRACK_VIDEO_BLUE);
                }
                for ac in &state.project.active_seq().audio_clips {
                    let x0 = rect.left()
                        + (ac.start_time_ms as f32 / total_ms as f32) * rect.width();
                    let x1 = rect.left()
                        + ((ac.start_time_ms + ac.duration_ms) as f32 / total_ms as f32)
                            * rect.width();
                    let ar = Rect::from_min_max(
                        Pos2::new(x0, rect.top() + 24.0),
                        Pos2::new(x1.max(x0 + 3.0), rect.bottom() - 4.0),
                    );
                    p.rect_filled(ar, CornerRadius::same(2), TRACK_AUDIO_EMERALD);
                }

                let ph_x = rect.left()
                    + (state.playhead_ms.min(total_ms) as f32 / total_ms as f32) * rect.width();
                p.line_segment(
                    [Pos2::new(ph_x, rect.top()), Pos2::new(ph_x, rect.bottom())],
                    Stroke::new(2.0_f32, PRO_CRIMSON),
                );

                if (resp.clicked() || resp.dragged()) && resp.interact_pointer_pos().is_some() {
                    if let Some(pos) = resp.interact_pointer_pos() {
                        let frac = ((pos.x - rect.left()) / rect.width()).clamp(0.0, 1.0);
                        let target = (total_ms as f32 * frac).round() as u64;
                        if let Ok(mut g) = mpv_arc.lock() {
                            state.scrub_to(target, false, g.as_mut());
                        }
                    }
                }
            });

            ui.add_space(4.0);
            render_bottom_timeline_card(ui, state, mpv_arc);
        });

    // Left Quick Media Pool Strip
    egui::SidePanel::left("ws_cut_media_pool")
        .resizable(true)
        .default_width(340.0)
        .min_width(240.0)
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(5, 4)))
        .show(ctx, |ui| {
            studio_card_frame().show(ui, |ui| {
                ui.set_min_size(ui.available_size());
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Media Pool").strong().color(CHALK_WHITE).size(12.0));
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui
                            .small_button(RichText::new("+ Import").color(ELECTRIC_LIME))
                            .clicked()
                        {
                            import_media_dialog(ffmpeg);
                        }
                    });
                });
                ui.add_space(4.0);
                let items = state.project.media_bin.clone();
                egui::ScrollArea::vertical().show(ui, |ui| {
                    for asset in items {
                        inset_panel_frame().show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new(&asset.display_name)
                                        .color(CHALK_WHITE)
                                        .size(11.0),
                                );
                                ui.with_layout(
                                    egui::Layout::right_to_left(egui::Align::Center),
                                    |ui| {
                                        if asset.kind == MediaKind::Audio {
                                            if ui.small_button("+A1").clicked() {
                                                state.add_asset_to_audio_track(&asset, 0);
                                            }
                                        } else {
                                            if ui.small_button("Append V1").clicked() {
                                                state.add_asset_to_video_track(&asset, 0);
                                            }
                                        }
                                    },
                                );
                            });
                        });
                        ui.add_space(3.0);
                    }
                });
            });
        });

    // Right Full-Height GPU Preview Stage
    egui::CentralPanel::default()
        .frame(egui::Frame::new().fill(GRAPHITE_CANVAS).inner_margin(egui::Margin::symmetric(2, 4)))
        .show(ctx, |ui| {
            render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, false);
        });
}

pub fn import_media_dialog(ffmpeg: &FfmpegService) {
    if let Some(files) = rfd::FileDialog::new()
        .add_filter(
            "Video & Images",
            &[
                "mp4", "mov", "mkv", "avi", "webm", "mxf", "mts", "png", "jpg", "jpeg", "tiff",
                "bmp", "webp", "exr", "dpx",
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
            let kind = if matches!(
                ext.as_str(),
                "png" | "jpg" | "jpeg" | "tiff" | "bmp" | "webp" | "exr" | "dpx"
            ) {
                MediaKind::Image
            } else {
                MediaKind::Video
            };
            ffmpeg.probe_asset_async(p, kind);
        }
    }
}

pub fn import_audio_dialog(ffmpeg: &FfmpegService) {
    if let Some(files) = rfd::FileDialog::new()
        .add_filter("Audio Files", &["wav", "mp3", "aac", "flac", "aiff", "ogg", "m4a"])
        .pick_files()
    {
        for p in files {
            ffmpeg.probe_asset_async(p, MediaKind::Audio);
        }
    }
}

fn bin_row(ui: &mut egui::Ui, label: &str, active: bool) -> bool {
    let btn = egui::Button::new(
        RichText::new(label)
            .color(if active { CHALK_WHITE } else { SILVER_MUTED })
            .size(11.5),
    )
    .fill(if active { ELEVATED_CTRL } else { Color32::TRANSPARENT })
    .stroke(Stroke::new(
        1.0_f32,
        if active { PRO_CRIMSON } else { Color32::TRANSPARENT },
    ));
    ui.add_sized([ui.available_width(), 24.0], btn).clicked()
}

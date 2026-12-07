use crate::catalog::{
    find_effect, find_transition, EFFECTS_60, EFFECT_CATEGORIES, OUTRO_TEMPLATES, TRANSITIONS_50,
    TRANSITION_CATEGORIES,
};
use crate::editor_state::{InspectorTab, LibraryTab, LumaCutState, Selection};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    format_timecode, new_id, CompositeMode, MediaKind, SubtitleCue, WatermarkPosition,
};
use crate::subtitles::{format_srt, parse_subtitles};
use crate::theme::{
    inset_panel_frame, studio_card_frame, CHALK_WHITE, ELECTRIC_LIME, ELEVATED_CTRL,
    GRAPHITE_CANVAS, ON_LIME, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD,
    TRACK_OVERLAY_CYAN, TRACK_SUBTITLE_TEAL, TRACK_TITLE_AMBER, TRACK_VFX_VIOLET,
    TRACK_VIDEO_BLUE,
};
use crate::ui_panels::{pill_badge, render_center_preview_card, tab_chip};
use crate::ui_timeline::render_bottom_timeline_card;
use eframe::egui::{self, CornerRadius, RichText};
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

/// Workspace 3: EDIT — Full Multi-Track NLE matching Screenshots 3 & 7:
/// Left Split (Media Pool + 50 Transitions / 60 Effects / Titles Toolbox),
/// Center Dead-Centered GPU Viewer, Right Tabbed Pro Inspector, Bottom Multi-Track Timeline + Inline Mixer.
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
        .default_height(275.0)
        .min_height(185.0)
        .max_height(460.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_bottom_timeline_card(ui, state, mpv_arc);
        });

    // Left Resizable Media Pool + Toolbox Split
    if state.show_media_pool || state.show_toolbox {
        egui::SidePanel::left("ws_edit_left")
            .resizable(true)
            .default_width(305.0)
            .min_width(240.0)
            .max_width(430.0)
            .frame(
                egui::Frame::new()
                    .fill(GRAPHITE_CANVAS)
                    .inner_margin(egui::Margin::symmetric(5, 4)),
            )
            .show(ctx, |ui| {
                render_edit_left_split(ui, state, ffmpeg);
            });
    }

    // Right Resizable Pro Inspector (Video | Audio | Effects | Transition | Subtitles | File)
    if state.show_inspector {
        egui::SidePanel::right("ws_edit_inspector")
            .resizable(true)
            .default_width(315.0)
            .min_width(250.0)
            .max_width(440.0)
            .frame(
                egui::Frame::new()
                    .fill(GRAPHITE_CANVAS)
                    .inner_margin(egui::Margin::symmetric(5, 4)),
            )
            .show(ctx, |ui| {
                render_edit_inspector_panel(ui, state, ffmpeg);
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

fn render_edit_left_split(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        let avail_h = ui.available_height();

        // Top half: Compact Media Pool (if enabled)
        if state.show_media_pool {
            let pool_h = if state.show_toolbox {
                (avail_h * 0.43).max(140.0)
            } else {
                avail_h
            };
            ui.allocate_ui(egui::Vec2::new(ui.available_width(), pool_h), |ui| {
                ui.horizontal(|ui| {
                    ui.label(
                        RichText::new("Media Pool")
                            .strong()
                            .color(CHALK_WHITE)
                            .size(12.0),
                    );
                    ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                        if ui
                            .small_button(RichText::new("+ Audio").color(TRACK_AUDIO_EMERALD))
                            .clicked()
                        {
                            if let Some(files) = rfd::FileDialog::new()
                                .add_filter("Audio", &["mp3", "wav", "aac", "flac", "ogg", "m4a"])
                                .pick_files()
                            {
                                for p in files {
                                    ffmpeg.probe_asset_async(p, MediaKind::Audio);
                                }
                            }
                        }
                        if ui
                            .small_button(RichText::new("+ Media").color(ELECTRIC_LIME))
                            .clicked()
                        {
                            if let Some(files) = rfd::FileDialog::new()
                                .add_filter(
                                    "Video & Images",
                                    &[
                                        "mp4", "mov", "mkv", "avi", "webm", "mxf", "mts", "png",
                                        "jpg", "jpeg", "webp",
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
                    });
                });
                ui.add_space(4.0);

                let assets = state.project.media_bin.clone();
                egui::ScrollArea::vertical()
                    .id_salt("edit_media_pool_scroll")
                    .show(ui, |ui| {
                        if assets.is_empty() {
                            ui.label(
                                RichText::new("Click + Media or + Audio to import clips.")
                                    .color(SLATE_DIM)
                                    .size(11.0),
                            );
                        }
                        for asset in &assets {
                            inset_panel_frame().show(ui, |ui| {
                                ui.horizontal(|ui| {
                                    let col = match asset.kind {
                                        MediaKind::Video => TRACK_VIDEO_BLUE,
                                        MediaKind::Image => TRACK_OVERLAY_CYAN,
                                        MediaKind::Audio => TRACK_AUDIO_EMERALD,
                                    };
                                    ui.label(
                                        RichText::new(&asset.display_name)
                                            .color(CHALK_WHITE)
                                            .size(11.0)
                                            .strong(),
                                    );
                                    if asset.proxy_file_path.is_some() {
                                        pill_badge(ui, "720p", ELECTRIC_LIME, ELEVATED_CTRL);
                                    } else if asset.is_high_res_4k() {
                                        pill_badge(ui, "4K", col, ELEVATED_CTRL);
                                    }
                                });
                                ui.horizontal(|ui| {
                                    ui.label(
                                        RichText::new(format!(
                                            "{} • {}×{}",
                                            format_timecode(asset.duration_ms, 30),
                                            asset.width,
                                            asset.height
                                        ))
                                        .color(SILVER_MUTED)
                                        .size(9.5),
                                    );
                                    ui.with_layout(
                                        egui::Layout::right_to_left(egui::Align::Center),
                                        |ui| match asset.kind {
                                            MediaKind::Audio => {
                                                if ui.small_button("+A1").clicked() {
                                                    state.add_asset_to_audio_track(asset, 0);
                                                }
                                                if ui.small_button("+A2").clicked() {
                                                    state.add_asset_to_audio_track(asset, 1);
                                                }
                                            }
                                            MediaKind::Video | MediaKind::Image => {
                                                if ui.small_button("+V2").clicked() {
                                                    state.add_asset_to_video_track(asset, 1);
                                                }
                                                if ui
                                                    .small_button(
                                                        RichText::new("+V1").color(ELECTRIC_LIME),
                                                    )
                                                    .clicked()
                                                {
                                                    state.add_asset_to_video_track(asset, 0);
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
        }

        if state.show_media_pool && state.show_toolbox {
            ui.add_space(4.0);
            ui.separator();
            ui.add_space(4.0);
        }

        // Bottom half: Toolbox (50 Video Transitions, 60 Effects, Titles & Outros)
        if state.show_toolbox {
            ui.horizontal_wrapped(|ui| {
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
                if tab_chip(ui, "Titles", state.library_tab == LibraryTab::Text) {
                    state.library_tab = LibraryTab::Text;
                }
            });
            ui.add_space(4.0);

            match state.library_tab {
                LibraryTab::Transitions | LibraryTab::Media | LibraryTab::Audio => {
                    ui.add(
                        egui::TextEdit::singleline(&mut state.search_query)
                            .desired_width(ui.available_width())
                            .hint_text("Search 50 transitions…"),
                    );
                    ui.add_space(3.0);
                    ui.horizontal_wrapped(|ui| {
                        for cat in TRANSITION_CATEGORIES {
                            if tab_chip(ui, cat, state.transition_category == *cat) {
                                state.transition_category = (*cat).to_string();
                            }
                        }
                    });
                    ui.add_space(4.0);

                    let q = state.search_query.to_ascii_lowercase();
                    let active_tr = state
                        .selected_video_clip()
                        .and_then(|c| c.transition_id.clone());

                    egui::ScrollArea::vertical()
                        .id_salt("edit_toolbox_tr")
                        .show(ui, |ui| {
                            if ui.small_button("None (Hard Cut)").clicked() {
                                if let Some(c) = state.selected_video_clip_mut() {
                                    c.transition_id = None;
                                }
                            }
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
                                let btn = egui::Button::new(
                                    RichText::new(format!("{}  [{}]", tr.name, tr.category))
                                        .color(if is_cur { ON_LIME } else { CHALK_WHITE })
                                        .size(11.0),
                                )
                                .fill(if is_cur { ELECTRIC_LIME } else { ELEVATED_CTRL })
                                .corner_radius(CornerRadius::same(4));
                                if ui.add_sized([ui.available_width(), 24.0], btn).clicked() {
                                    if let Some(c) = state.selected_video_clip_mut() {
                                        c.transition_id = Some(tr.id.to_string());
                                        state.unsaved_changes = true;
                                        state.status_banner =
                                            format!("Applied '{}' transition", tr.name);
                                    } else {
                                        state.status_banner =
                                            "Select a video clip on the timeline first".to_string();
                                    }
                                }
                                ui.add_space(2.0);
                            }
                        });
                }
                LibraryTab::Effects => {
                    ui.add(
                        egui::TextEdit::singleline(&mut state.search_query)
                            .desired_width(ui.available_width())
                            .hint_text("Search 60 live GPU effects…"),
                    );
                    ui.add_space(3.0);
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
                        .id_salt("edit_toolbox_fx")
                        .show(ui, |ui| {
                            if ui.small_button("Clear Visual Effect").clicked() {
                                if let Some(c) = state.selected_video_clip_mut() {
                                    c.effect_id = None;
                                }
                            }
                            for fx in EFFECTS_60 {
                                if state.effect_category != "All"
                                    && fx.category != state.effect_category
                                {
                                    continue;
                                }
                                if !q.is_empty() && !fx.name.to_ascii_lowercase().contains(&q) {
                                    continue;
                                }
                                let is_cur = active_fx.as_deref() == Some(fx.id);
                                let btn = egui::Button::new(
                                    RichText::new(format!("{}  [{}]", fx.name, fx.category))
                                        .color(if is_cur { ON_LIME } else { CHALK_WHITE })
                                        .size(11.0),
                                )
                                .fill(if is_cur { ELECTRIC_LIME } else { ELEVATED_CTRL })
                                .corner_radius(CornerRadius::same(4));
                                if ui.add_sized([ui.available_width(), 24.0], btn).clicked() {
                                    if let Some(c) = state.selected_video_clip_mut() {
                                        c.effect_id = Some(fx.id.to_string());
                                        state.unsaved_changes = true;
                                        state.status_banner =
                                            format!("Applied live effect '{}'", fx.name);
                                    } else {
                                        state.status_banner =
                                            "Select a video clip on the timeline first".to_string();
                                    }
                                }
                                ui.add_space(2.0);
                            }
                        });
                }
                LibraryTab::Text => {
                    egui::ScrollArea::vertical()
                        .id_salt("edit_toolbox_titles")
                        .show(ui, |ui| {
                            if ui
                                .add_sized(
                                    [ui.available_width(), 26.0],
                                    egui::Button::new(
                                        RichText::new("+ Lower Third Title")
                                            .strong()
                                            .color(ON_LIME),
                                    )
                                    .fill(ELECTRIC_LIME),
                                )
                                .clicked()
                            {
                                state.add_text_overlay("CREATOR TITLE");
                            }
                            ui.add_space(6.0);
                            ui.label(
                                RichText::new("End-Card Outro Templates")
                                    .strong()
                                    .color(TRACK_TITLE_AMBER)
                                    .size(11.5),
                            );
                            for tpl in OUTRO_TEMPLATES {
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
            }
        }
    });
}

/// Right Tabbed Inspector modeled on Screenshot 3 (`Video | Audio | Effects | Transition | Subtitles | File`).
fn render_edit_inspector_panel(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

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
                InspectorTab::File => render_inspector_file_tab(ui, state),
            });
    });
}

fn render_inspector_video_tab(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    match state.selection.clone() {
        Selection::Video(clip_id) => {
            let Some(clip) = state
                .project
                .active_seq_mut()
                .video_clips
                .iter_mut()
                .find(|c| c.id == clip_id)
            else {
                return;
            };
            ui.label(
                RichText::new(&clip.display_name)
                    .strong()
                    .color(CHALK_WHITE)
                    .size(12.0),
            );
            ui.add_space(4.0);

            // Transform Section (matching Screenshot 3)
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Transform")
                        .strong()
                        .color(ELECTRIC_LIME)
                        .size(11.0),
                );
                ui.add(egui::Slider::new(&mut clip.scale, 0.15..=2.5).text("Zoom"));
                ui.add(egui::Slider::new(&mut clip.offset_x_norm, 0.0..=1.0).text("Position X"));
                ui.add(egui::Slider::new(&mut clip.offset_y_norm, 0.0..=1.0).text("Position Y"));
                ui.add(egui::Slider::new(&mut clip.rotation_deg, -180.0..=180.0).text("Rotation°"));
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
                        clip.anchor_x = 0.5;
                        clip.anchor_y = 0.5;
                        clip.flip_h = false;
                        clip.flip_v = false;
                    }
                });
            });
            ui.add_space(5.0);

            // Cropping Section
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Cropping")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.add(egui::Slider::new(&mut clip.crop_left, 0.0..=0.45).text("Left"));
                ui.add(egui::Slider::new(&mut clip.crop_right, 0.0..=0.45).text("Right"));
                ui.add(egui::Slider::new(&mut clip.crop_top, 0.0..=0.45).text("Top"));
                ui.add(egui::Slider::new(&mut clip.crop_bottom, 0.0..=0.45).text("Bottom"));
            });
            ui.add_space(5.0);

            // Composite & Speed Section
            inset_panel_frame().show(ui, |ui| {
                ui.label(
                    RichText::new("Composite & Speed")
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
                ui.add(egui::Slider::new(&mut clip.opacity, 0.0..=1.0).text("Opacity"));
                ui.add(egui::Slider::new(&mut clip.speed, 0.25..=4.0).text("Speed ×"));
                ui.horizontal(|ui| {
                    ui.checkbox(&mut clip.is_reversed, "Reverse");
                    ui.checkbox(&mut clip.is_freeze_frame, "Freeze");
                    ui.checkbox(&mut clip.stabilize_enabled, "Stabilize");
                });
            });

            let clip_path = clip.file_path.clone();
            let cid = clip.id.clone();

            ui.add_space(6.0);
            ui.horizontal_wrapped(|ui| {
                if ui
                    .small_button(RichText::new("+ ◆ Keyframe").color(ELECTRIC_LIME))
                    .clicked()
                {
                    state.add_or_update_keyframe_at_playhead();
                }
                if ui
                    .small_button(RichText::new("✦ Detect Scenes").color(TRACK_OVERLAY_CYAN))
                    .clicked()
                {
                    ffmpeg.detect_scenes_async(clip_path.clone(), cid.clone());
                    state.status_banner = "Running local FFmpeg scene-cut detection…".to_string();
                }
                if ui
                    .small_button(RichText::new("✂ Detect Silences").color(TRACK_AUDIO_EMERALD))
                    .clicked()
                {
                    ffmpeg.detect_silences_async(clip_path, cid);
                    state.status_banner = "Scanning clip audio for dead-space silences…".to_string();
                }
            });
        }
        Selection::Text(tid) => {
            if let Some(ov) = state
                .project
                .active_seq_mut()
                .text_overlays
                .iter_mut()
                .find(|t| t.id == tid)
            {
                ui.label(
                    RichText::new("Title Overlay Inspector")
                        .strong()
                        .color(TRACK_TITLE_AMBER)
                        .size(12.0),
                );
                ui.add(egui::TextEdit::singleline(&mut ov.text).hint_text("Title text"));
                ui.add(egui::Slider::new(&mut ov.font_size_px, 16.0..=96.0).text("Font px"));
                ui.add(egui::Slider::new(&mut ov.pos_x_norm, 0.05..=0.95).text("Pos X"));
                ui.add(egui::Slider::new(&mut ov.pos_y_norm, 0.05..=0.95).text("Pos Y"));
                ui.horizontal(|ui| {
                    ui.label("Color Hex:");
                    ui.text_edit_singleline(&mut ov.color_hex);
                });
                ui.checkbox(&mut ov.background_plate, "Dark Title Plate");
            }
        }
        Selection::Audio(_) => {
            ui.label(
                RichText::new("Audio clip selected — switch to the Audio tab above or Fairlight Audio page below.")
                    .color(SILVER_MUTED)
                    .size(11.0),
            );
        }
        Selection::None => {
            ui.label(
                RichText::new("Select any video, title, or audio clip on the timeline to inspect Transform, Crop, Composite, and Speed.")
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
                ui.label(
                    RichText::new(format!("Clip Audio — {}", c.display_name))
                        .strong()
                        .color(TRACK_AUDIO_EMERALD),
                );
                ui.add(egui::Slider::new(&mut c.volume, 0.0..=2.0).text("Volume"));
                ui.checkbox(&mut c.is_muted, "Mute Clip Audio");
                ui.checkbox(&mut c.voice_cleanup, "Voice Isolation / Cleanup (HPF + Denoise)");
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
                    RichText::new(format!("Audio Clip — {}", a.display_name))
                        .strong()
                        .color(TRACK_AUDIO_EMERALD),
                );
                ui.add(egui::Slider::new(&mut a.volume, 0.0..=2.0).text("Volume"));
                ui.checkbox(&mut a.is_muted, "Mute");
                let mut fi = a.fade_in_ms as f32 / 1000.0;
                let mut fo = a.fade_out_ms as f32 / 1000.0;
                if ui.add(egui::Slider::new(&mut fi, 0.0..=5.0).text("Fade In (s)")).changed() {
                    a.fade_in_ms = (fi * 1000.0).round() as u64;
                }
                if ui.add(egui::Slider::new(&mut fo, 0.0..=5.0).text("Fade Out (s)")).changed() {
                    a.fade_out_ms = (fo * 1000.0).round() as u64;
                }
            }
        }
        _ => {
            ui.label(
                RichText::new("Select a video or audio clip to adjust clip gain, fades, and voice cleanup. Use the Fairlight Audio page below for full 5-band EQ & Dynamics.")
                    .color(SILVER_MUTED)
                    .size(11.0),
            );
        }
    }
}

fn render_inspector_effects_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    if let Some(c) = state.selected_video_clip_mut() {
        let fx_name = find_effect(c.effect_id.as_deref())
            .map(|e| e.name)
            .unwrap_or("None");
        ui.horizontal(|ui| {
            ui.label(RichText::new(format!("Active FX: {fx_name}")).strong().color(ELECTRIC_LIME));
            if c.effect_id.is_some() && ui.small_button("Clear").clicked() {
                c.effect_id = None;
            }
        });
        ui.add_space(6.0);
        inset_panel_frame().show(ui, |ui| {
            ui.label(RichText::new("Quick Clip Grade").strong().color(CHALK_WHITE).size(11.0));
            ui.add(egui::Slider::new(&mut c.brightness, -0.5..=0.5).text("Brightness"));
            ui.add(egui::Slider::new(&mut c.contrast, 0.2..=2.0).text("Contrast"));
            ui.add(egui::Slider::new(&mut c.saturation, 0.0..=2.5).text("Saturation"));
        });
        ui.add_space(6.0);
        inset_panel_frame().show(ui, |ui| {
            ui.label(RichText::new("Chroma Key (Green Screen)").strong().color(TRACK_VFX_VIOLET).size(11.0));
            ui.checkbox(&mut c.chroma_key_enabled, "Enable Chroma Key");
            if c.chroma_key_enabled {
                ui.horizontal(|ui| {
                    ui.label("Key Hex:");
                    ui.text_edit_singleline(&mut c.chroma_key_color_hex);
                });
                ui.add(egui::Slider::new(&mut c.chroma_key_similarity, 0.05..=0.65).text("Tolerance"));
            }
        });
        ui.add_space(6.0);
        ui.label(
            RichText::new(format!(
                "VFX Node Graph: {} active filters • Color Nodes: {}",
                c.vfx_graph.compile_vf().len(),
                c.color_graph.nodes.len()
            ))
            .color(SILVER_MUTED)
            .size(10.5),
        );
    } else {
        ui.label(
            RichText::new("Select a video clip to inspect applied effects, quick grade, and chroma key.")
                .color(SILVER_MUTED)
                .size(11.0),
        );
    }
}

fn render_inspector_transition_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    if let Some(c) = state.selected_video_clip_mut() {
        let tr_name = find_transition(c.transition_id.as_deref())
            .map(|t| t.name)
            .unwrap_or("Hard Cut (None)");
        ui.label(
            RichText::new(format!("Outgoing Transition: {tr_name}"))
                .strong()
                .color(ELECTRIC_LIME),
        );
        let mut secs = c.transition_duration_ms as f32 / 1000.0;
        if ui
            .add(egui::Slider::new(&mut secs, 0.2..=2.5).text("Duration (s)"))
            .changed()
        {
            c.transition_duration_ms = (secs * 1000.0).round() as u64;
        }
        if c.transition_id.is_some() && ui.small_button("Remove Transition").clicked() {
            c.transition_id = None;
        }
    } else {
        ui.label(
            RichText::new("Select a V1 clip and pick any of the 50 transitions from the left Toolbox.")
                .color(SILVER_MUTED)
                .size(11.0),
        );
    }
}

fn render_inspector_subtitles_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    ui.horizontal_wrapped(|ui| {
        if ui
            .add(
                egui::Button::new(RichText::new("+ Cue at Playhead").strong().color(ON_LIME))
                    .fill(ELECTRIC_LIME),
            )
            .clicked()
        {
            let st = state.playhead_ms;
            state.project.active_seq_mut().subtitle_cues.push(SubtitleCue {
                id: new_id(),
                start_ms: st,
                end_ms: st + 3_000,
                text: "New subtitle line".to_string(),
                speaker: "Speaker 1".to_string(),
                language: "en".to_string(),
                font_size_px: 34.0,
                color_hex: "#FFFFFF".to_string(),
                background_plate: true,
            });
        }
        if ui.small_button("Import SRT/VTT").clicked() {
            if let Some(p) = rfd::FileDialog::new()
                .add_filter("Subtitles", &["srt", "vtt"])
                .pick_file()
            {
                if let Ok(txt) = std::fs::read_to_string(&p) {
                    let parsed = parse_subtitles(&txt);
                    let cnt = parsed.len();
                    state.project.active_seq_mut().subtitle_cues.extend(parsed);
                    state.status_banner = format!("Imported {cnt} subtitle cues");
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

    let mut delete_id: Option<String> = None;
    for cue in &mut state.project.active_seq_mut().subtitle_cues {
        inset_panel_frame().show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new(format!(
                        "{} → {}",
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
                ui.text_edit_singleline(&mut cue.speaker);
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
}

fn render_inspector_file_tab(ui: &mut egui::Ui, state: &mut LumaCutState) {
    // Brand Watermark & Project Metadata
    inset_panel_frame().show(ui, |ui| {
        ui.label(
            RichText::new("Brand Watermark")
                .strong()
                .color(ELECTRIC_LIME)
                .size(11.0),
        );
        let wm = &mut state.project.watermark;
        ui.checkbox(&mut wm.enabled, "Burn Brand Watermark");
        ui.text_edit_singleline(&mut wm.text);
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
    if let Some(clip) = state.selected_video_clip() {
        inset_panel_frame().show(ui, |ui| {
            ui.label(RichText::new("Selected Clip File").strong().color(CHALK_WHITE).size(11.0));
            ui.label(RichText::new(format!("Name: {}", clip.display_name)).color(SILVER_MUTED).size(10.5));
            ui.label(
                RichText::new(format!("Resolution: {}×{}", clip.width, clip.height))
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
        });
    } else {
        ui.label(
            RichText::new("Select a clip to view its source file path and resolution.")
                .color(SILVER_MUTED)
                .size(10.5),
        );
    }
}

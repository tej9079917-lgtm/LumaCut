use crate::catalog::find_transition;
use crate::editor_state::{InspectorTab, LumaCutState, Selection};
use crate::models::{
    evaluate_clip_transform, format_timecode, resolve_opening_transition,
    resolve_v1_seam_transition, EasingCurve, EditTool, KeyframeProperty,
};
use crate::theme::{
    audio_track_color, studio_card_frame, video_track_color, BORDER_HAIRLINE, CHALK_WHITE,
    ELECTRIC_LIME, ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, HOVER_CTRL, ON_LIME,
    PANEL_SURFACE, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD, TRACK_AUDIO_FILL,
    TRACK_OVERLAY_CYAN, TRACK_SUBTITLE_TEAL, TRACK_TITLE_AMBER, TRACK_VIDEO_BLUE, TRACK_VIDEO_FILL,
};
use crate::ui_panels::tab_chip;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use lumacut_mpv::MpvGpuPlayer;
use std::sync::{Arc, Mutex};

/// Multi-track DaVinci-inspired Timeline with Crimson Center Cutting Cursor, Tool Modes,
/// Track Lock/Disable/Solo/Mute controls, Subtitle Track (Sub1), Keyframe Curve Drawer,
/// and optional Compact Inline Audio Mixer (A1/A2/Bus1).
pub fn render_bottom_timeline_card(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        // Row 1: Sequence Tabs + Tool Modes (A/T/B/R) + Precision Editing Toolbar
        render_timeline_toolbar(ui, state, mpv_arc);
        ui.add_space(4.0);

        // Optional Row 2: Visual Keyframe & Easing Curve Drawer
        if state.show_keyframe_drawer {
            render_keyframe_curve_drawer(ui, state, mpv_arc);
            ui.add_space(5.0);
        }

        // Row 3: Multi-Track Timeline Canvas + Optional Inline Audio Mixer Dock (matching Screenshot 3)
        render_centered_multitrack_canvas(ui, state, mpv_arc);
    });
}

fn render_timeline_toolbar(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    ui.horizontal_wrapped(|ui| {
        // Sequence Tabs
        let seq_count = state.project.sequences.len();
        let active_idx = state.project.active_sequence_index;
        for idx in 0..seq_count {
            let name = state.project.sequences[idx].name.clone();
            if tab_chip(ui, &name, idx == active_idx) {
                state.project.active_sequence_index = idx;
                state.selection = Selection::None;
                if let Ok(mut g) = mpv_arc.lock() {
                    state.scrub_to(0, false, g.as_mut());
                }
            }
        }
        if ui
            .small_button(RichText::new("+ Seq").color(ELECTRIC_LIME))
            .on_hover_text("Create a new Timeline Sequence")
            .clicked()
        {
            state.add_sequence();
        }

        ui.separator();

        // Tool Mode Buttons (Select A, Trim T, Blade B, Range R)
        for tool in [
            EditTool::Select,
            EditTool::Trim,
            EditTool::Blade,
            EditTool::Range,
        ] {
            let active = state.active_tool == tool;
            let short = match tool {
                EditTool::Select => "➤ A",
                EditTool::Trim => "⇤⇥ T",
                EditTool::Blade => "✂ B",
                EditTool::Range => "⬚ R",
            };
            let btn = egui::Button::new(
                RichText::new(short)
                    .size(11.0)
                    .strong()
                    .color(if active { CHALK_WHITE } else { SILVER_MUTED }),
            )
            .fill(if active { PRO_CRIMSON } else { ELEVATED_CTRL })
            .corner_radius(CornerRadius::same(4));
            if ui.add(btn).on_hover_text(tool.label()).clicked() {
                state.active_tool = tool;
            }
        }

        ui.separator();

        if ui
            .add_enabled(state.can_undo(), egui::Button::new("↶").small())
            .on_hover_text("Undo (Ctrl+Z)")
            .clicked()
        {
            state.undo();
        }
        if ui
            .add_enabled(state.can_redo(), egui::Button::new("↷").small())
            .on_hover_text("Redo (Ctrl+Y)")
            .clicked()
        {
            state.redo();
        }
        if ui
            .add(
                egui::Button::new(
                    RichText::new("✂ Split (S)")
                        .color(ON_LIME)
                        .strong()
                        .size(11.0),
                )
                .fill(ELECTRIC_LIME)
                .corner_radius(CornerRadius::same(4)),
            )
            .on_hover_text("Split active clip directly at crimson playhead blade (S)")
            .clicked()
        {
            state.split_at_playhead();
        }
        if ui
            .small_button(RichText::new("✂ All").color(ELECTRIC_LIME).strong())
            .on_hover_text("Split ALL unlocked tracks (video, overlays, titles, audio & captions) at playhead (Shift+S)")
            .clicked()
        {
            state.split_all_tracks_at_playhead();
        }
        if ui
            .small_button(RichText::new("⇤ In").color(CHALK_WHITE))
            .on_hover_text("Ripple trim V1 clip start to playhead (Q)")
            .clicked()
        {
            state.ripple_trim_v1_to_playhead(true);
        }
        if ui
            .small_button(RichText::new("Out ⇥").color(CHALK_WHITE))
            .on_hover_text("Ripple trim V1 clip end to playhead (W)")
            .clicked()
        {
            state.ripple_trim_v1_to_playhead(false);
        }
        if ui
            .small_button("⧉ Dup")
            .on_hover_text("Duplicate Selected (Ctrl+D)")
            .clicked()
        {
            state.duplicate_selected();
        }
        if ui
            .small_button(RichText::new("🗑 Del").color(ERROR_CRIMSON))
            .on_hover_text("Delete Selected (Del) — ripple-syncs unlocked tracks when Sync is ON")
            .clicked()
        {
            state.delete_selected();
        }

        ui.separator();

        if tab_chip(ui, "🧲 Snap", state.project.magnetic_snap_enabled) {
            state.project.magnetic_snap_enabled = !state.project.magnetic_snap_enabled;
        }
        let sync_label = if state.project.ripple_sync_enabled {
            "🔗 Sync"
        } else {
            "⛓ Unlinked"
        };
        let sync_btn = egui::Button::new(
            RichText::new(sync_label)
                .size(10.5)
                .strong()
                .color(if state.project.ripple_sync_enabled {
                    TRACK_AUDIO_EMERALD
                } else {
                    SILVER_MUTED
                }),
        )
        .fill(if state.project.ripple_sync_enabled {
            Color32::from_rgba_unmultiplied(16, 185, 129, 36)
        } else {
            ELEVATED_CTRL
        })
        .stroke(Stroke::new(
            1.0,
            if state.project.ripple_sync_enabled {
                TRACK_AUDIO_EMERALD
            } else {
                BORDER_HAIRLINE
            },
        ))
        .corner_radius(CornerRadius::same(4));
        if ui
            .add(sync_btn)
            .on_hover_text("Multi-Track Ripple Sync: unlocked overlays, titles, audio & captions follow V1 cuts/trims. Lock individual tracks to pin them.")
            .clicked()
        {
            state.project.ripple_sync_enabled = !state.project.ripple_sync_enabled;
            state.status_banner = if state.project.ripple_sync_enabled {
                "Multi-track Ripple Sync ON — unlocked overlays, titles & audio stay synced on cuts"
                    .to_string()
            } else {
                "Multi-track Ripple Sync OFF — V1 edits move independently".to_string()
            };
        }
        if tab_chip(ui, "🔇 Mute V", state.project.mute_all_imported_videos) {
            state.project.mute_all_imported_videos = !state.project.mute_all_imported_videos;
        }
        if ui
            .small_button(RichText::new("+ Title").color(TRACK_TITLE_AMBER))
            .clicked()
        {
            state.add_text_overlay("NEW TITLE");
        }
        if ui
            .small_button(RichText::new("+ Marker").color(TRACK_OVERLAY_CYAN))
            .clicked()
        {
            state.add_chapter_marker();
        }
        if ui
            .small_button(RichText::new("+V").color(TRACK_VIDEO_BLUE))
            .on_hover_text("Add Video Track (V1..V8)")
            .clicked()
        {
            state.add_video_track_layer();
        }
        if ui
            .small_button(RichText::new("+T").color(TRACK_TITLE_AMBER))
            .on_hover_text("Add Title / Outro Layer (T1..T8)")
            .clicked()
        {
            state.add_title_track_layer();
        }
        if ui
            .small_button(RichText::new("+Sub").color(TRACK_SUBTITLE_TEAL))
            .on_hover_text("Add Subtitle Layer (Sub1..Sub8)")
            .clicked()
        {
            state.add_subtitle_track_layer();
        }
        if ui
            .small_button(RichText::new("+A").color(TRACK_AUDIO_EMERALD))
            .on_hover_text("Add Audio Track (A1..A8)")
            .clicked()
        {
            state.add_audio_track_layer();
        }

        let sub_count = state.project.active_seq().subtitle_cues.len();
        if sub_count > 0 {
            let clear_subs_btn = egui::Button::new(
                RichText::new(format!("🗑 Clear Subs ({sub_count})"))
                    .strong()
                    .size(10.0)
                    .color(ERROR_CRIMSON),
            )
            .fill(Color32::from_rgba_unmultiplied(239, 68, 68, 26))
            .stroke(Stroke::new(1.0, ERROR_CRIMSON.gamma_multiply(0.55)));
            if ui
                .add(clear_subs_btn)
                .on_hover_text("Delete all captions on timeline in one click (Ctrl+Z to undo)")
                .clicked()
            {
                state.clear_all_subtitles();
            }
        }

        ui.separator();

        if tab_chip(ui, "◆ Keyframes", state.show_keyframe_drawer) {
            state.show_keyframe_drawer = !state.show_keyframe_drawer;
        }
        if ui
            .small_button(RichText::new("+◆").color(ELECTRIC_LIME))
            .on_hover_text("Add/Update Keyframe at Playhead")
            .clicked()
        {
            state.add_or_update_keyframe_at_playhead();
            state.show_keyframe_drawer = true;
        }

        ui.separator();

        if ui
            .small_button("Fit")
            .on_hover_text("Fit sequence to timeline width")
            .clicked()
        {
            let dur_sec =
                (state.project.active_seq().total_duration_ms() as f32 / 1000.0).max(5.0);
            state.dp_per_second = (720.0 / dur_sec).clamp(18.0, 180.0);
        }
        ui.label(RichText::new("Zoom").color(SILVER_MUTED).size(10.5));
        ui.scope(|ui| {
            ui.spacing_mut().slider_width = 76.0;
            ui.add(
                egui::Slider::new(&mut state.dp_per_second, 18.0..=260.0)
                    .show_value(false),
            );
        });
        if tab_chip(ui, "Mixer", state.show_inline_mixer) {
            state.show_inline_mixer = !state.show_inline_mixer;
        }

        let rem_w = ui.available_width();
        if rem_w > 110.0 && !state.status_banner.is_empty() {
            ui.add_sized(
                [rem_w.min(240.0), 18.0],
                egui::Label::new(
                    RichText::new(&state.status_banner)
                        .color(SILVER_MUTED)
                        .size(10.5),
                )
                .truncate(),
            )
            .on_hover_text(&state.status_banner);
        }
    });
}

fn render_keyframe_curve_drawer(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    let selected_clip_info = state.selected_video_clip().map(|c| {
        let placed_start = state
            .project
            .active_seq()
            .placed_video_clips()
            .into_iter()
            .find(|p| p.clip.id == c.id)
            .map(|p| p.start_ms)
            .unwrap_or(0);
        (c.clone(), placed_start)
    });

    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(5))
        .inner_margin(egui::Margin::same(7))
        .show(ui, |ui| {
            ui.horizontal_wrapped(|ui| {
                ui.label(
                    RichText::new("◆ Keyframe & Easing Curve Editor")
                        .strong()
                        .color(ELECTRIC_LIME)
                        .size(11.0),
                );
                ui.separator();
                for prop in KeyframeProperty::ALL {
                    if tab_chip(ui, prop.label(), state.selected_kf_property == prop) {
                        state.selected_kf_property = prop;
                    }
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .small_button(RichText::new("Delete ◆").color(ERROR_CRIMSON))
                        .clicked()
                    {
                        state.delete_nearest_keyframe_at_playhead();
                    }
                    if ui
                        .add(
                            egui::Button::new(
                                RichText::new("+ ◆ Add / Update")
                                    .color(ON_LIME)
                                    .strong()
                                    .size(10.5),
                            )
                            .fill(ELECTRIC_LIME)
                            .corner_radius(CornerRadius::same(4)),
                        )
                        .clicked()
                    {
                        state.add_or_update_keyframe_at_playhead();
                    }
                });
            });

            ui.add_space(5.0);

            let Some((clip, clip_start_ms)) = selected_clip_info else {
                ui.label(
                    RichText::new("Select any video clip on the timeline to animate Scale, Opacity, Rotation, or Position with visual easing curves.")
                        .color(SILVER_MUTED)
                        .size(10.5),
                );
                return;
            };

            let clip_dur_ms = clip.duration_ms().max(1);
            let local_ms = state
                .playhead_ms
                .saturating_sub(clip_start_ms)
                .min(clip_dur_ms);
            let active_prop = state.selected_kf_property;

            let active_easing = clip
                .keyframes
                .iter()
                .min_by_key(|k| k.time_offset_ms.abs_diff(local_ms))
                .map(|k| k.easing)
                .unwrap_or(EasingCurve::EaseInOut);

            ui.horizontal(|ui| {
                let graph_w = (ui.available_width() - 250.0).max(200.0);
                let graph_h = 84.0;
                let (rect, response) = ui.allocate_exact_size(
                    Vec2::new(graph_w, graph_h),
                    egui::Sense::click_and_drag(),
                );
                let painter = ui.painter_at(rect);

                painter.rect(
                    rect,
                    CornerRadius::same(4),
                    Color32::from_rgb(0x10, 0x11, 0x14),
                    Stroke::new(1.0_f32, BORDER_HAIRLINE),
                    StrokeKind::Inside,
                );

                for i in 1..4 {
                    let y = rect.top() + rect.height() * (i as f32 / 4.0);
                    painter.line_segment(
                        [Pos2::new(rect.left(), y), Pos2::new(rect.right(), y)],
                        Stroke::new(1.0_f32, Color32::from_rgba_unmultiplied(0x2E, 0x32, 0x3A, 110)),
                    );
                }

                let pad_x = 12.0;
                let pad_y = 9.0;
                let inner_w = (rect.width() - pad_x * 2.0).max(10.0);
                let inner_h = (rect.height() - pad_y * 2.0).max(10.0);
                let map_pt = |ms: u64, nval: f32| -> Pos2 {
                    let tx = (ms as f32 / clip_dur_ms as f32).clamp(0.0, 1.0);
                    Pos2::new(
                        rect.left() + pad_x + tx * inner_w,
                        rect.bottom() - pad_y - nval * inner_h,
                    )
                };

                let steps = 80usize;
                let mut prev: Option<Pos2> = None;
                for s in 0..=steps {
                    let sample_ms =
                        (clip_dur_ms as f64 * (s as f64 / steps as f64)).round() as u64;
                    let ev = evaluate_clip_transform(&clip, sample_ms);
                    let pt = map_pt(sample_ms, ev.normalized_value(active_prop));
                    if let Some(p0) = prev {
                        painter.line_segment([p0, pt], Stroke::new(2.0_f32, ELECTRIC_LIME));
                    }
                    prev = Some(pt);
                }

                for kf in &clip.keyframes {
                    let ev = evaluate_clip_transform(&clip, kf.time_offset_ms);
                    let c = map_pt(kf.time_offset_ms, ev.normalized_value(active_prop));
                    let is_near = kf.time_offset_ms.abs_diff(local_ms) <= 150;
                    draw_diamond(
                        &painter,
                        c,
                        if is_near { 5.8 } else { 4.5 },
                        if is_near { CHALK_WHITE } else { ELECTRIC_LIME },
                        Stroke::new(1.2_f32, ON_LIME),
                    );
                }

                let ev_now = evaluate_clip_transform(&clip, local_ms);
                let now_pt = map_pt(local_ms, ev_now.normalized_value(active_prop));
                painter.line_segment(
                    [
                        Pos2::new(now_pt.x, rect.top()),
                        Pos2::new(now_pt.x, rect.bottom()),
                    ],
                    Stroke::new(1.5_f32, PRO_CRIMSON),
                );
                painter.circle_filled(now_pt, 3.8, PRO_CRIMSON);

                if (response.clicked() || response.dragged())
                    && response.interact_pointer_pos().is_some()
                {
                    if let Some(pos) = response.interact_pointer_pos() {
                        let frac = ((pos.x - (rect.left() + pad_x)) / inner_w).clamp(0.0, 1.0);
                        let target_ms =
                            clip_start_ms + (clip_dur_ms as f32 * frac).round() as u64;
                        if let Ok(mut g) = mpv_arc.lock() {
                            state.scrub_to(target_ms, true, g.as_mut());
                        }
                    }
                }

                ui.vertical(|ui| {
                    ui.label(
                        RichText::new("Easing Curve")
                            .color(SILVER_MUTED)
                            .size(10.0),
                    );
                    ui.add_space(2.0);
                    egui::Grid::new("easing_presets_grid")
                        .num_columns(2)
                        .spacing([5.0, 4.0])
                        .show(ui, |ui| {
                            for (i, curve) in EasingCurve::ALL.iter().enumerate() {
                                let picked = active_easing == *curve;
                                if render_easing_mini_button(ui, *curve, picked) {
                                    state.set_selected_keyframe_easing(*curve);
                                }
                                if i % 2 == 1 {
                                    ui.end_row();
                                }
                            }
                        });
                });
            });
        });
}

fn render_easing_mini_button(ui: &mut egui::Ui, curve: EasingCurve, active: bool) -> bool {
    let desired = Vec2::new(112.0, 22.0);
    let (rect, resp) = ui.allocate_exact_size(desired, egui::Sense::click());
    let painter = ui.painter_at(rect);

    let bg = if active {
        ELECTRIC_LIME
    } else if resp.hovered() {
        HOVER_CTRL
    } else {
        ELEVATED_CTRL
    };
    let fg = if active { ON_LIME } else { CHALK_WHITE };

    painter.rect(
        rect,
        CornerRadius::same(4),
        bg,
        Stroke::new(1.0_f32, if active { ELECTRIC_LIME } else { BORDER_HAIRLINE }),
        StrokeKind::Inside,
    );

    let icon_rect = Rect::from_min_size(
        Pos2::new(rect.left() + 6.0, rect.top() + 4.0),
        Vec2::new(18.0, 13.0),
    );
    let mut prev: Option<Pos2> = None;
    for step in 0..=12 {
        let t = step as f32 / 12.0;
        let y_norm = curve.evaluate(t).clamp(-0.2, 1.25);
        let mapped_y = ((y_norm + 0.2) / 1.45).clamp(0.0, 1.0);
        let p = Pos2::new(
            icon_rect.left() + t * icon_rect.width(),
            icon_rect.bottom() - mapped_y * icon_rect.height(),
        );
        if let Some(p0) = prev {
            painter.line_segment([p0, p], Stroke::new(1.4_f32, fg));
        }
        prev = Some(p);
    }

    painter.text(
        Pos2::new(icon_rect.right() + 5.0, rect.center().y),
        Align2::LEFT_CENTER,
        curve.label(),
        FontId::proportional(10.0),
        fg,
    );

    resp.clicked()
}

fn render_centered_multitrack_canvas(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    state.project.active_seq_mut().ensure_audio_channels();
    let seq = state.project.active_seq().clone();
    let v_tracks = seq.effective_video_tracks();
    let t_tracks = seq.effective_title_tracks();
    let s_tracks = seq.effective_subtitle_tracks();
    let a_tracks = seq.effective_audio_tracks();
    let placed_videos = seq.placed_video_clips();
    let total_ms = seq.total_duration_ms();

    let header_w = 132.0;
    let mixer_w = if state.show_inline_mixer { 166.0 } else { 0.0 };
    let ruler_h = 24.0;
    let video_row_h = 38.0;
    let title_row_h = 26.0;
    let sub_row_h = 24.0;
    let audio_row_h = 34.0;

    let total_rows_h = ruler_h
        + (v_tracks as f32) * video_row_h
        + (t_tracks as f32) * title_row_h
        + (s_tracks as f32) * sub_row_h
        + (a_tracks as f32) * audio_row_h
        + 8.0;

    let avail = ui.available_size();
    let canvas_w = (avail.x - header_w - mixer_w - 14.0).max(180.0);

    let mut toggle_lock_v: Option<usize> = None;
    let mut toggle_disable_v: Option<usize> = None;
    let mut toggle_lock_t: Option<usize> = None;
    let mut toggle_hide_t: Option<usize> = None;
    let mut toggle_lock_s: Option<usize> = None;
    let mut toggle_hide_s: Option<usize> = None;
    let mut toggle_mute_a: Option<usize> = None;
    let mut toggle_solo_a: Option<usize> = None;

    ui.horizontal_top(|ui| {
        egui::ScrollArea::vertical()
            .id_salt("timeline_tracks_scroll")
            .max_height(avail.y.max(120.0))
            .show(ui, |ui| {
                ui.horizontal_top(|ui| {
                    // Left Track Headers Column with interactive Lock / Disable / Solo / Mute badges
                    let (hdr_rect, hdr_resp) = ui.allocate_exact_size(
                        Vec2::new(header_w, total_rows_h),
                        egui::Sense::click(),
                    );
                    let hdr_click = if hdr_resp.clicked() {
                        hdr_resp.interact_pointer_pos()
                    } else {
                        None
                    };
                    let hp = ui.painter_at(hdr_rect);
                    hp.rect_filled(hdr_rect, CornerRadius::same(4), GRAPHITE_CANVAS);

                    hp.text(
                        Pos2::new(hdr_rect.left() + 8.0, hdr_rect.top() + ruler_h * 0.5),
                        Align2::LEFT_CENTER,
                        format_timecode(state.playhead_ms, 30),
                        FontId::monospace(10.5),
                        CHALK_WHITE,
                    );

                    let mut y = hdr_rect.top() + ruler_h;
                    for v_idx in (0..v_tracks).rev() {
                        let row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, video_row_h),
                        );
                        let is_locked = seq.locked_video_tracks.contains(&v_idx);
                        let is_disabled = seq.disabled_video_tracks.contains(&v_idx);
                        draw_track_header_row(
                            &hp,
                            row,
                            &format!("V{}", v_idx + 1),
                            if v_idx == 0 { "Video 1" } else { "Overlay" },
                            video_track_color(v_idx),
                        );
                        let lock_r = Rect::from_min_size(
                            Pos2::new(row.right() - 46.0, row.center().y - 9.0),
                            Vec2::new(19.0, 18.0),
                        );
                        let eye_r = Rect::from_min_size(
                            Pos2::new(row.right() - 24.0, row.center().y - 9.0),
                            Vec2::new(19.0, 18.0),
                        );
                        draw_mini_toggle(&hp, lock_r, "🔒", is_locked, PRO_CRIMSON);
                        draw_mini_toggle(&hp, eye_r, "👁", is_disabled, PRO_CRIMSON);
                        if let Some(cp) = hdr_click {
                            if lock_r.contains(cp) {
                                toggle_lock_v = Some(v_idx);
                            } else if eye_r.contains(cp) {
                                toggle_disable_v = Some(v_idx);
                            }
                        }
                        y += video_row_h;
                    }

                    for t_idx in (0..t_tracks).rev() {
                        let t_row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, title_row_h),
                        );
                        let is_locked = seq.locked_title_tracks.contains(&t_idx);
                        let is_hidden = seq.hidden_title_tracks.contains(&t_idx);
                        draw_track_header_row(
                            &hp,
                            t_row,
                            &format!("T{}", t_idx + 1),
                            if t_idx == 0 {
                                "Titles / Outros"
                            } else {
                                "Title Layer"
                            },
                            TRACK_TITLE_AMBER,
                        );
                        let lock_r = Rect::from_min_size(
                            Pos2::new(t_row.right() - 46.0, t_row.center().y - 8.0),
                            Vec2::new(19.0, 16.0),
                        );
                        let eye_r = Rect::from_min_size(
                            Pos2::new(t_row.right() - 24.0, t_row.center().y - 8.0),
                            Vec2::new(19.0, 16.0),
                        );
                        draw_mini_toggle(&hp, lock_r, "🔒", is_locked, PRO_CRIMSON);
                        draw_mini_toggle(&hp, eye_r, "👁", is_hidden, PRO_CRIMSON);
                        if let Some(cp) = hdr_click {
                            if lock_r.contains(cp) {
                                toggle_lock_t = Some(t_idx);
                            } else if eye_r.contains(cp) {
                                toggle_hide_t = Some(t_idx);
                            }
                        }
                        y += title_row_h;
                    }

                    for s_idx in 0..s_tracks {
                        let sub_row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, sub_row_h),
                        );
                        let is_locked = seq.locked_subtitle_tracks.contains(&s_idx);
                        let is_hidden = seq.hidden_subtitle_tracks.contains(&s_idx);
                        draw_track_header_row(
                            &hp,
                            sub_row,
                            &format!("Sub{}", s_idx + 1),
                            if s_idx == 0 {
                                "Subtitles"
                            } else {
                                "Sub Layer"
                            },
                            TRACK_SUBTITLE_TEAL,
                        );
                        let lock_r = Rect::from_min_size(
                            Pos2::new(sub_row.right() - 46.0, sub_row.center().y - 8.0),
                            Vec2::new(19.0, 16.0),
                        );
                        let eye_r = Rect::from_min_size(
                            Pos2::new(sub_row.right() - 24.0, sub_row.center().y - 8.0),
                            Vec2::new(19.0, 16.0),
                        );
                        draw_mini_toggle(&hp, lock_r, "🔒", is_locked, PRO_CRIMSON);
                        draw_mini_toggle(&hp, eye_r, "👁", is_hidden, PRO_CRIMSON);
                        if let Some(cp) = hdr_click {
                            if lock_r.contains(cp) {
                                toggle_lock_s = Some(s_idx);
                            } else if eye_r.contains(cp) {
                                toggle_hide_s = Some(s_idx);
                            }
                        }
                        y += sub_row_h;
                    }

                    for a_idx in 0..a_tracks {
                        let row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, audio_row_h),
                        );
                        let ch = seq.audio_channels.get(a_idx);
                        let is_muted = ch.map(|c| c.muted).unwrap_or(false);
                        let is_solo = ch.map(|c| c.solo).unwrap_or(false);
                        draw_track_header_row(
                            &hp,
                            row,
                            &format!("A{}", a_idx + 1),
                            if a_idx == 0 { "Audio 1" } else { "SFX / Music" },
                            audio_track_color(a_idx),
                        );
                        let solo_r = Rect::from_min_size(
                            Pos2::new(row.right() - 46.0, row.center().y - 9.0),
                            Vec2::new(19.0, 18.0),
                        );
                        let mute_r = Rect::from_min_size(
                            Pos2::new(row.right() - 24.0, row.center().y - 9.0),
                            Vec2::new(19.0, 18.0),
                        );
                        draw_mini_toggle(&hp, solo_r, "S", is_solo, TRACK_TITLE_AMBER);
                        draw_mini_toggle(&hp, mute_r, "M", is_muted, PRO_CRIMSON);
                        if let Some(cp) = hdr_click {
                            if solo_r.contains(cp) {
                                toggle_solo_a = Some(a_idx);
                            } else if mute_r.contains(cp) {
                                toggle_mute_a = Some(a_idx);
                            }
                        }
                        y += audio_row_h;
                    }

                    ui.add_space(4.0);

                    // Main Timeline Canvas with Center Cutting Playhead Blade
                    let (canvas_rect, resp) = ui.allocate_exact_size(
                        Vec2::new(canvas_w, total_rows_h),
                        egui::Sense::click_and_drag(),
                    );
                    let painter = ui.painter_at(canvas_rect);
                    painter.rect(
                        canvas_rect,
                        CornerRadius::same(4),
                        Color32::from_rgb(0x11, 0x12, 0x15),
                        Stroke::new(1.0_f32, BORDER_HAIRLINE),
                        StrokeKind::Inside,
                    );

                    let dp_per_sec = state.dp_per_second.max(10.0);
                    let center_x = canvas_rect.center().x;

                    if resp.dragged() {
                        let dx = resp.drag_delta().x;
                        if dx.abs() > 0.01 {
                            let delta_ms = (-dx / dp_per_sec * 1000.0).round() as i64;
                            let next_ph = (state.playhead_ms as i64 + delta_ms)
                                .clamp(0, total_ms as i64)
                                as u64;
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next_ph, true, g.as_mut());
                            }
                        }
                    }

                    if resp.hovered() {
                        let (scroll_delta, ctrl_down) = ui.input(|i| {
                            (
                                i.raw_scroll_delta,
                                i.modifiers.ctrl || i.modifiers.command,
                            )
                        });
                        if ctrl_down && scroll_delta.y.abs() > 0.1 {
                            let factor = if scroll_delta.y > 0.0 { 1.12 } else { 0.89 };
                            state.dp_per_second = (state.dp_per_second * factor).clamp(18.0, 260.0);
                        } else if scroll_delta.x.abs() > 0.1 {
                            let delta_ms = (-scroll_delta.x / dp_per_sec * 1000.0).round() as i64;
                            let next_ph = (state.playhead_ms as i64 + delta_ms)
                                .clamp(0, total_ms as i64)
                                as u64;
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next_ph, true, g.as_mut());
                            }
                        }
                    }

                    let playhead_ms = state.playhead_ms;
                    let dp_per_sec = state.dp_per_second.max(10.0);
                    let time_to_x = |ms: u64| -> f32 {
                        center_x + ((ms as f64 - playhead_ms as f64) / 1000.0) as f32 * dp_per_sec
                    };

                    // Timecode Ruler
                    let ruler_rect = Rect::from_min_size(
                        canvas_rect.min,
                        Vec2::new(canvas_rect.width(), ruler_h),
                    );
                    painter.rect_filled(ruler_rect, CornerRadius::ZERO, PANEL_SURFACE);
                    painter.line_segment(
                        [
                            Pos2::new(ruler_rect.left(), ruler_rect.bottom()),
                            Pos2::new(ruler_rect.right(), ruler_rect.bottom()),
                        ],
                        Stroke::new(1.0_f32, BORDER_HAIRLINE),
                    );

                    // In/Out Range Highlight Bar
                    if seq.in_point_ms.is_some() || seq.out_point_ms.is_some() {
                        let in_ms = seq.in_point_ms.unwrap_or(0);
                        let out_ms = seq.out_point_ms.unwrap_or(total_ms).max(in_ms);
                        let ix0 = time_to_x(in_ms).clamp(canvas_rect.left(), canvas_rect.right());
                        let ix1 = time_to_x(out_ms).clamp(canvas_rect.left(), canvas_rect.right());
                        if ix1 > ix0 + 1.0 {
                            painter.rect_filled(
                                Rect::from_min_max(
                                    Pos2::new(ix0, ruler_rect.bottom() - 4.0),
                                    Pos2::new(ix1, ruler_rect.bottom()),
                                ),
                                CornerRadius::ZERO,
                                ELECTRIC_LIME,
                            );
                        }
                    }

                    let tick_sec: u64 = if dp_per_sec >= 120.0 {
                        1
                    } else if dp_per_sec >= 55.0 {
                        2
                    } else if dp_per_sec >= 28.0 {
                        5
                    } else {
                        10
                    };
                    let visible_half_ms =
                        ((canvas_rect.width() * 0.5) / dp_per_sec * 1000.0) as u64
                            + tick_sec * 1000;
                    let start_sec =
                        (playhead_ms.saturating_sub(visible_half_ms) / 1000 / tick_sec) * tick_sec;
                    let end_sec = ((playhead_ms + visible_half_ms) / 1000) + tick_sec;

                    let mut sec = start_sec;
                    while sec <= end_sec {
                        let x = time_to_x(sec * 1000);
                        if x >= canvas_rect.left() - 40.0 && x <= canvas_rect.right() + 40.0 {
                            painter.line_segment(
                                [
                                    Pos2::new(x, ruler_rect.bottom() - 6.0),
                                    Pos2::new(x, ruler_rect.bottom()),
                                ],
                                Stroke::new(1.0_f32, SLATE_DIM),
                            );
                            painter.text(
                                Pos2::new(x + 3.0, ruler_rect.top() + 9.0),
                                Align2::LEFT_CENTER,
                                format_timecode(sec * 1000, 30),
                                FontId::monospace(9.5),
                                SILVER_MUTED,
                            );
                        }
                        sec += tick_sec;
                    }

                    // Chapter & AI Scene/Silence Markers
                    for marker in &seq.chapter_markers {
                        let mx = time_to_x(marker.time_ms);
                        if mx >= canvas_rect.left() && mx <= canvas_rect.right() {
                            painter.line_segment(
                                [
                                    Pos2::new(mx, ruler_rect.top()),
                                    Pos2::new(mx, canvas_rect.bottom()),
                                ],
                                Stroke::new(
                                    1.0_f32,
                                    Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 100),
                                ),
                            );
                            draw_diamond(
                                &painter,
                                Pos2::new(mx, ruler_rect.center().y),
                                4.0,
                                TRACK_OVERLAY_CYAN,
                                Stroke::new(1.0_f32, CHALK_WHITE),
                            );
                        }
                    }

                    let clicked_pos = if resp.clicked() {
                        resp.interact_pointer_pos()
                    } else {
                        None
                    };
                    let mut hit_selection: Option<Selection> = None;
                    let mut hit_transition_seam: Option<(String, String)> = None;
                    let mut blade_cut_ms: Option<u64> = None;

                    // Video Tracks (V2..V1)
                    let mut row_y = canvas_rect.top() + ruler_h;
                    for v_idx in (0..v_tracks).rev() {
                        let row_rect = Rect::from_min_size(
                            Pos2::new(canvas_rect.left(), row_y),
                            Vec2::new(canvas_rect.width(), video_row_h),
                        );
                        painter.line_segment(
                            [
                                Pos2::new(row_rect.left(), row_rect.bottom()),
                                Pos2::new(row_rect.right(), row_rect.bottom()),
                            ],
                            Stroke::new(1.0_f32, BORDER_HAIRLINE),
                        );

                        let is_disabled = seq.disabled_video_tracks.contains(&v_idx);
                        let accent = video_track_color(v_idx);
                        for placed in placed_videos.iter().filter(|p| p.clip.track_index == v_idx) {
                            let x0 = time_to_x(placed.start_ms);
                            let x1 = time_to_x(placed.end_ms);
                            if x1 < canvas_rect.left() || x0 > canvas_rect.right() {
                                continue;
                            }
                            let clip_rect = Rect::from_min_max(
                                Pos2::new(x0.max(canvas_rect.left() - 2.0), row_y + 3.0),
                                Pos2::new(
                                    x1.min(canvas_rect.right() + 2.0),
                                    row_y + video_row_h - 3.0,
                                ),
                            );
                            let is_sel = matches!(&state.selection, Selection::Video(id) if id == &placed.clip.id);
                            if let Some(cp) = clicked_pos {
                                if clip_rect.contains(cp) {
                                    hit_selection = Some(Selection::Video(placed.clip.id.clone()));
                                    if state.active_tool == EditTool::Blade {
                                        let off = ((cp.x - center_x) / dp_per_sec * 1000.0).round() as i64;
                                        blade_cut_ms = Some(
                                            (state.playhead_ms as i64 + off).clamp(0, total_ms as i64)
                                                as u64,
                                        );
                                    }
                                }
                            }

                            let fill = if is_disabled {
                                Color32::from_rgb(0x20, 0x22, 0x26)
                            } else if v_idx == 0 {
                                TRACK_VIDEO_FILL
                            } else {
                                Color32::from_rgb(0x14, 0x35, 0x42)
                            };
                            painter.rect(
                                clip_rect,
                                CornerRadius::same(4),
                                fill,
                                Stroke::new(
                                    if is_sel { 1.8_f32 } else { 1.0_f32 },
                                    if is_sel { ELECTRIC_LIME } else { accent },
                                ),
                                StrokeKind::Inside,
                            );

                            let cap_rect = Rect::from_min_size(
                                clip_rect.min,
                                Vec2::new(clip_rect.width(), 3.0),
                            );
                            painter.rect_filled(cap_rect, CornerRadius::ZERO, accent);

                            // Embedded Waveform Preview Strip
                            let wave_y_base = clip_rect.bottom() - 3.0;
                            let mut wx = clip_rect.left() + 4.0;
                            let mut idx_bar = 0u32;
                            while wx < clip_rect.right() - 4.0 {
                                let amp = 2.0
                                    + (((idx_bar * 37 + placed.clip.display_name.len() as u32) % 9)
                                        as f32);
                                painter.line_segment(
                                    [
                                        Pos2::new(wx, wave_y_base),
                                        Pos2::new(wx, wave_y_base - amp),
                                    ],
                                    Stroke::new(
                                        1.2_f32,
                                        Color32::from_rgba_unmultiplied(0x2D, 0x9A, 0x6F, 140),
                                    ),
                                );
                                wx += 4.5;
                                idx_bar += 1;
                            }

                            if clip_rect.width() > 36.0 {
                                let mut tag = placed.clip.display_name.clone();
                                if placed.clip.effect_id.is_some()
                                    || !placed.clip.vfx_graph.compile_vf().is_empty()
                                {
                                    tag.push_str(" • FX");
                                }
                                if placed.clip.color_graph.has_active_grade() {
                                    tag.push_str(" • CLR");
                                }
                                if v_idx == 0 {
                                    if resolve_opening_transition(&placed.clip).is_some()
                                        && placed_videos
                                            .iter()
                                            .find(|p| p.clip.track_index == 0)
                                            .map(|p| p.clip.id == placed.clip.id)
                                            .unwrap_or(false)
                                    {
                                        tag.push_str(" • IN");
                                    }
                                    if placed.clip.incoming_transition_id.is_some() {
                                        tag.push_str(" • IN*");
                                    }
                                    if placed.clip.transition_id.is_some() {
                                        tag.push_str(" • TR");
                                    }
                                } else if placed.clip.transition_id.is_some() {
                                    tag.push_str(" • TR");
                                }
                                painter.text(
                                    Pos2::new(clip_rect.left() + 6.0, clip_rect.top() + 12.0),
                                    Align2::LEFT_CENTER,
                                    tag,
                                    FontId::proportional(10.0),
                                    if is_disabled { SLATE_DIM } else { CHALK_WHITE },
                                );
                            }

                            for kf in &placed.clip.keyframes {
                                let kx = time_to_x(placed.start_ms + kf.time_offset_ms);
                                if kx >= clip_rect.left() && kx <= clip_rect.right() {
                                    draw_diamond(
                                        &painter,
                                        Pos2::new(kx, clip_rect.center().y),
                                        4.0,
                                        ELECTRIC_LIME,
                                        Stroke::new(1.0_f32, ON_LIME),
                                    );
                                }
                            }
                        }

                        // Clickable V1 Opening IN badge & Cut-Seam Transition Diamonds
                        if v_idx == 0 {
                            let v1_placed: Vec<_> = placed_videos
                                .iter()
                                .filter(|p| p.clip.track_index == 0)
                                .collect();
                            if let Some(first) = v1_placed.first() {
                                let open_spec = resolve_opening_transition(&first.clip);
                                let ox = time_to_x(first.start_ms) + 6.0;
                                if ox >= canvas_rect.left() - 10.0 && ox <= canvas_rect.right() + 10.0 {
                                    let badge_pos = Pos2::new(ox, row_y + video_row_h * 0.5);
                                    let hit_rect = Rect::from_center_size(badge_pos, Vec2::new(16.0, 20.0));
                                    let has_open = open_spec.is_some();
                                    if has_open || state.selection == Selection::Video(first.clip.id.clone()) {
                                        draw_diamond(
                                            &painter,
                                            badge_pos,
                                            if has_open { 6.0 } else { 4.5 },
                                            if has_open { TRACK_OVERLAY_CYAN } else { Color32::from_rgb(0x28, 0x2C, 0x34) },
                                            Stroke::new(1.1_f32, if has_open { CHALK_WHITE } else { SILVER_MUTED }),
                                        );
                                        if let Some(cp) = clicked_pos {
                                            if hit_rect.contains(cp) {
                                                let msg = if let Some(ref s) = open_spec {
                                                    let name = find_transition(Some(s.transition_id.as_str()))
                                                        .map(|t| t.name)
                                                        .unwrap_or(s.transition_id.as_str());
                                                    format!("Opening Transition: {name} ({}ms, {})", s.duration_ms, s.easing.label())
                                                } else {
                                                    format!("Selected opening edge of {}", first.clip.display_name)
                                                };
                                                hit_transition_seam = Some((first.clip.id.clone(), msg));
                                            }
                                        }
                                    }
                                }
                            }
                            for pair in v1_placed.windows(2) {
                                let prev = pair[0];
                                let next = pair[1];
                                let seam_x = time_to_x(prev.end_ms);
                                if seam_x < canvas_rect.left() - 12.0 || seam_x > canvas_rect.right() + 12.0 {
                                    continue;
                                }
                                let resolved = resolve_v1_seam_transition(&prev.clip, &next.clip);
                                let center = Pos2::new(seam_x, row_y + video_row_h * 0.5);
                                let hit_rect = Rect::from_center_size(center, Vec2::new(18.0, 24.0));
                                let (fill, stroke_col, rad) = match &resolved {
                                    Some(spec) if spec.from_incoming_override => {
                                        (TRACK_OVERLAY_CYAN, CHALK_WHITE, 6.5)
                                    }
                                    Some(_) => (ELECTRIC_LIME, ON_LIME, 6.5),
                                    None => (Color32::from_rgb(0x26, 0x29, 0x31), SILVER_MUTED, 4.5),
                                };
                                draw_diamond(&painter, center, rad, fill, Stroke::new(1.2_f32, stroke_col));
                                if let Some(cp) = clicked_pos {
                                    if hit_rect.contains(cp) {
                                        let target_id = if resolved
                                            .as_ref()
                                            .map(|s| s.from_incoming_override)
                                            .unwrap_or(false)
                                        {
                                            next.clip.id.clone()
                                        } else {
                                            prev.clip.id.clone()
                                        };
                                        let msg = if let Some(ref s) = resolved {
                                            let name = find_transition(Some(s.transition_id.as_str()))
                                                .map(|t| t.name)
                                                .unwrap_or(s.transition_id.as_str());
                                            let tag = if s.from_incoming_override { "IN Override" } else { "Cut" };
                                            format!("{tag} Transition: {name} ({}ms, {})", s.duration_ms, s.easing.label())
                                        } else {
                                            format!("Edit transition between {} → {}", prev.clip.display_name, next.clip.display_name)
                                        };
                                        hit_transition_seam = Some((target_id, msg));
                                    }
                                }
                            }
                        }

                        row_y += video_row_h;
                    }

                    // Titles & Custom Outros Tracks (Tn..T1)
                    for t_idx in (0..t_tracks).rev() {
                        let is_hidden = seq.hidden_title_tracks.contains(&t_idx);
                        painter.line_segment(
                            [
                                Pos2::new(canvas_rect.left(), row_y + title_row_h),
                                Pos2::new(canvas_rect.right(), row_y + title_row_h),
                            ],
                            Stroke::new(1.0_f32, BORDER_HAIRLINE),
                        );
                        for ov in seq.text_overlays.iter().filter(|o| o.track_index == t_idx) {
                            let x0 = time_to_x(ov.start_time_ms);
                            let x1 = time_to_x(ov.start_time_ms + ov.duration_ms);
                            if x1 < canvas_rect.left() || x0 > canvas_rect.right() {
                                continue;
                            }
                            let r = Rect::from_min_max(
                                Pos2::new(x0.max(canvas_rect.left() - 2.0), row_y + 3.0),
                                Pos2::new(
                                    x1.min(canvas_rect.right() + 2.0),
                                    row_y + title_row_h - 3.0,
                                ),
                            );
                            let is_sel =
                                matches!(&state.selection, Selection::Text(id) if id == &ov.id);
                            if let Some(cp) = clicked_pos {
                                if r.contains(cp) {
                                    hit_selection = Some(Selection::Text(ov.id.clone()));
                                }
                            }
                            let fill = if is_hidden {
                                Color32::from_rgb(0x20, 0x22, 0x26)
                            } else if ov.outro.is_some() {
                                Color32::from_rgb(0x3B, 0x20, 0x45)
                            } else {
                                Color32::from_rgb(0x42, 0x2E, 0x10)
                            };
                            painter.rect(
                                r,
                                CornerRadius::same(3),
                                fill,
                                Stroke::new(
                                    if is_sel { 1.8_f32 } else { 1.0_f32 },
                                    if is_sel {
                                        ELECTRIC_LIME
                                    } else {
                                        TRACK_TITLE_AMBER
                                    },
                                ),
                                StrokeKind::Inside,
                            );
                            if r.width() > 26.0 {
                                let label = if ov.outro.is_some() {
                                    format!("✦ {}", ov.text)
                                } else {
                                    ov.text.clone()
                                };
                                painter.text(
                                    Pos2::new(r.left() + 5.0, r.center().y),
                                    Align2::LEFT_CENTER,
                                    label,
                                    FontId::proportional(9.5),
                                    if is_hidden { SLATE_DIM } else { CHALK_WHITE },
                                );
                            }
                        }
                        row_y += title_row_h;
                    }

                    // Subtitles Tracks (Sub1..Subn)
                    for s_idx in 0..s_tracks {
                        let is_hidden = seq.hidden_subtitle_tracks.contains(&s_idx);
                        painter.line_segment(
                            [
                                Pos2::new(canvas_rect.left(), row_y + sub_row_h),
                                Pos2::new(canvas_rect.right(), row_y + sub_row_h),
                            ],
                            Stroke::new(1.0_f32, BORDER_HAIRLINE),
                        );
                        for cue in seq.subtitle_cues.iter().filter(|c| c.track_index == s_idx) {
                            let x0 = time_to_x(cue.start_ms);
                            let x1 = time_to_x(cue.end_ms);
                            if x1 < canvas_rect.left() || x0 > canvas_rect.right() {
                                continue;
                            }
                            let r = Rect::from_min_max(
                                Pos2::new(x0.max(canvas_rect.left() - 2.0), row_y + 3.0),
                                Pos2::new(
                                    x1.min(canvas_rect.right() + 2.0),
                                    row_y + sub_row_h - 3.0,
                                ),
                            );
                            let fill = if is_hidden {
                                Color32::from_rgb(0x20, 0x22, 0x26)
                            } else {
                                Color32::from_rgb(0x10, 0x35, 0x36)
                            };
                            painter.rect(
                                r,
                                CornerRadius::same(3),
                                fill,
                                Stroke::new(1.0_f32, TRACK_SUBTITLE_TEAL),
                                StrokeKind::Inside,
                            );
                            if r.width() > 24.0 {
                                painter.text(
                                    Pos2::new(r.left() + 4.0, r.center().y),
                                    Align2::LEFT_CENTER,
                                    &cue.text,
                                    FontId::proportional(9.0),
                                    if is_hidden { SLATE_DIM } else { CHALK_WHITE },
                                );
                            }
                        }
                        row_y += sub_row_h;
                    }

                    // Audio Tracks (A1..An — Emerald Green matching DaVinci Resolve screenshots)
                    for a_idx in 0..a_tracks {
                        let a_accent = audio_track_color(a_idx);
                        painter.line_segment(
                            [
                                Pos2::new(canvas_rect.left(), row_y + audio_row_h),
                                Pos2::new(canvas_rect.right(), row_y + audio_row_h),
                            ],
                            Stroke::new(1.0_f32, BORDER_HAIRLINE),
                        );
                        for ac in seq.audio_clips.iter().filter(|a| a.track_index == a_idx) {
                            let x0 = time_to_x(ac.start_time_ms);
                            let x1 = time_to_x(ac.start_time_ms + ac.duration_ms);
                            if x1 < canvas_rect.left() || x0 > canvas_rect.right() {
                                continue;
                            }
                            let r = Rect::from_min_max(
                                Pos2::new(x0.max(canvas_rect.left() - 2.0), row_y + 3.0),
                                Pos2::new(
                                    x1.min(canvas_rect.right() + 2.0),
                                    row_y + audio_row_h - 3.0,
                                ),
                            );
                            let is_sel =
                                matches!(&state.selection, Selection::Audio(id) if id == &ac.id);
                            if let Some(cp) = clicked_pos {
                                if r.contains(cp) {
                                    hit_selection = Some(Selection::Audio(ac.id.clone()));
                                }
                            }
                            painter.rect(
                                r,
                                CornerRadius::same(3),
                                TRACK_AUDIO_FILL,
                                Stroke::new(
                                    if is_sel { 1.8_f32 } else { 1.0_f32 },
                                    if is_sel { ELECTRIC_LIME } else { a_accent },
                                ),
                                StrokeKind::Inside,
                            );
                            if r.width() > 28.0 {
                                painter.text(
                                    Pos2::new(r.left() + 5.0, r.center().y),
                                    Align2::LEFT_CENTER,
                                    &ac.display_name,
                                    FontId::proportional(9.5),
                                    CHALK_WHITE,
                                );
                            }
                        }
                        row_y += audio_row_h;
                    }

                    if let Some((clip_id, banner)) = hit_transition_seam {
                        state.selection = Selection::Video(clip_id);
                        state.show_inspector = true;
                        state.inspector_tab = InspectorTab::Transition;
                        state.status_banner = banner;
                    } else if let Some(sel) = hit_selection {
                        state.selection = sel;
                        if let Some(cut_t) = blade_cut_ms {
                            state.split_at_time(cut_t);
                        }
                    } else if let Some(cp) = clicked_pos {
                        if ruler_rect.contains(cp) {
                            let offset_ms =
                                ((cp.x - center_x) / dp_per_sec * 1000.0).round() as i64;
                            let next_ph = (state.playhead_ms as i64 + offset_ms)
                                .clamp(0, total_ms as i64)
                                as u64;
                            if state.active_tool == EditTool::Range {
                                let s = state.project.active_seq_mut();
                                if s.in_point_ms.is_none() {
                                    s.in_point_ms = Some(next_ph);
                                } else {
                                    s.out_point_ms = Some(next_ph);
                                }
                            }
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next_ph, true, g.as_mut());
                            }
                        }
                    }

                    // Pro Crimson Center Cutting Playhead Blade (modeled on Screenshots 2, 3, 5, 7)
                    let head_poly = vec![
                        Pos2::new(center_x - 6.0, ruler_rect.top() + 1.0),
                        Pos2::new(center_x + 6.0, ruler_rect.top() + 1.0),
                        Pos2::new(center_x + 6.0, ruler_rect.top() + 9.0),
                        Pos2::new(center_x, ruler_rect.top() + 15.0),
                        Pos2::new(center_x - 6.0, ruler_rect.top() + 9.0),
                    ];
                    painter.add(egui::Shape::convex_polygon(
                        head_poly,
                        PRO_CRIMSON,
                        Stroke::NONE,
                    ));
                    painter.line_segment(
                        [
                            Pos2::new(center_x, ruler_rect.top() + 14.0),
                            Pos2::new(center_x, canvas_rect.bottom()),
                        ],
                        Stroke::new(2.0_f32, PRO_CRIMSON),
                    );
                    if let Some(ref snap_txt) = state.snap_guide_label {
                        painter.text(
                            Pos2::new(center_x + 9.0, ruler_rect.top() + 10.0),
                            Align2::LEFT_CENTER,
                            snap_txt,
                            FontId::proportional(9.5),
                            ELECTRIC_LIME,
                        );
                    }
                });
            });

        // Optional Compact Inline Audio Mixer Dock (matching Screenshot 3 bottom-right Mixer)
        if state.show_inline_mixer {
            ui.add_space(4.0);
            render_compact_inline_mixer(ui, state, avail.y.max(120.0));
        }
    });

    // Apply track header toggle clicks cleanly outside immutable borrow
    if let Some(v) = toggle_lock_v {
        let locks = &mut state.project.active_seq_mut().locked_video_tracks;
        if let Some(pos) = locks.iter().position(|x| *x == v) {
            locks.remove(pos);
        } else {
            locks.push(v);
        }
    }
    if let Some(v) = toggle_disable_v {
        let dis = &mut state.project.active_seq_mut().disabled_video_tracks;
        if let Some(pos) = dis.iter().position(|x| *x == v) {
            dis.remove(pos);
        } else {
            dis.push(v);
        }
    }
    if let Some(t) = toggle_lock_t {
        let locks = &mut state.project.active_seq_mut().locked_title_tracks;
        if let Some(pos) = locks.iter().position(|x| *x == t) {
            locks.remove(pos);
        } else {
            locks.push(t);
        }
    }
    if let Some(t) = toggle_hide_t {
        let hidden = &mut state.project.active_seq_mut().hidden_title_tracks;
        if let Some(pos) = hidden.iter().position(|x| *x == t) {
            hidden.remove(pos);
        } else {
            hidden.push(t);
        }
    }
    if let Some(s) = toggle_lock_s {
        let locks = &mut state.project.active_seq_mut().locked_subtitle_tracks;
        if let Some(pos) = locks.iter().position(|x| *x == s) {
            locks.remove(pos);
        } else {
            locks.push(s);
        }
    }
    if let Some(s) = toggle_hide_s {
        let hidden = &mut state.project.active_seq_mut().hidden_subtitle_tracks;
        if let Some(pos) = hidden.iter().position(|x| *x == s) {
            hidden.remove(pos);
        } else {
            hidden.push(s);
        }
    }
    if let Some(a) = toggle_mute_a {
        if let Some(ch) = state.project.active_seq_mut().audio_channels.get_mut(a) {
            ch.muted = !ch.muted;
        }
    }
    if let Some(a) = toggle_solo_a {
        if let Some(ch) = state.project.active_seq_mut().audio_channels.get_mut(a) {
            ch.solo = !ch.solo;
        }
    }
}

fn draw_mini_toggle(
    painter: &egui::Painter,
    rect: Rect,
    text: &str,
    active: bool,
    active_col: Color32,
) {
    painter.rect(
        rect,
        CornerRadius::same(3),
        if active { active_col } else { ELEVATED_CTRL },
        Stroke::new(1.0_f32, BORDER_HAIRLINE),
        StrokeKind::Inside,
    );
    painter.text(
        rect.center(),
        Align2::CENTER_CENTER,
        text,
        FontId::proportional(9.0),
        if active { CHALK_WHITE } else { SILVER_MUTED },
    );
}

fn draw_track_header_row(
    painter: &egui::Painter,
    rect: Rect,
    code: &str,
    subtitle: &str,
    accent: Color32,
) {
    painter.line_segment(
        [
            Pos2::new(rect.left(), rect.bottom()),
            Pos2::new(rect.right(), rect.bottom()),
        ],
        Stroke::new(1.0_f32, BORDER_HAIRLINE),
    );
    let strip = Rect::from_min_size(
        Pos2::new(rect.left() + 2.0, rect.top() + 4.0),
        Vec2::new(3.0, (rect.height() - 8.0).max(4.0)),
    );
    painter.rect_filled(strip, CornerRadius::same(2), accent);
    painter.text(
        Pos2::new(rect.left() + 9.0, rect.top() + rect.height() * 0.34),
        Align2::LEFT_CENTER,
        code,
        FontId::proportional(10.5),
        CHALK_WHITE,
    );
    painter.text(
        Pos2::new(rect.left() + 9.0, rect.top() + rect.height() * 0.72),
        Align2::LEFT_CENTER,
        subtitle,
        FontId::proportional(8.5),
        SILVER_MUTED,
    );
}

fn draw_diamond(
    painter: &egui::Painter,
    center: Pos2,
    radius: f32,
    fill: Color32,
    stroke: Stroke,
) {
    let pts = vec![
        Pos2::new(center.x, center.y - radius),
        Pos2::new(center.x + radius, center.y),
        Pos2::new(center.x, center.y + radius),
        Pos2::new(center.x - radius, center.y),
    ];
    painter.add(egui::Shape::convex_polygon(pts, fill, stroke));
}

/// Compact 3-channel inline Mixer (A1, A2, Bus1) docked on the right of the Edit timeline.
fn render_compact_inline_mixer(ui: &mut egui::Ui, state: &mut LumaCutState, height: f32) {
    egui::Frame::new()
        .fill(GRAPHITE_CANVAS)
        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(4))
        .inner_margin(egui::Margin::same(6))
        .show(ui, |ui| {
            ui.set_min_size(Vec2::new(152.0, (height - 14.0).max(110.0)));
            ui.label(
                RichText::new("Mixer")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(10.5),
            );
            ui.add_space(3.0);

            let is_playing = state.is_playing;
            let ph = state.playhead_ms;
            let muted_all = state.project.mute_all_imported_videos;
            let seq = state.project.active_seq_mut();
            seq.ensure_audio_channels();

            ui.horizontal(|ui| {
                for ch_idx in 0..2usize {
                    if let Some(ch) = seq.audio_channels.get_mut(ch_idx) {
                        ui.vertical(|ui| {
                            ui.set_width(44.0);
                            ui.label(
                                RichText::new(format!("A{}", ch_idx + 1))
                                    .color(TRACK_AUDIO_EMERALD)
                                    .size(9.5)
                                    .strong(),
                            );
                            ui.add(
                                egui::Slider::new(&mut ch.gain_db, -36.0..=12.0)
                                    .vertical()
                                    .show_value(false),
                            );
                            ui.label(
                                RichText::new(format!("{:.0}", ch.gain_db))
                                    .monospace()
                                    .color(SILVER_MUTED)
                                    .size(8.5),
                            );
                        });
                    }
                }
                ui.vertical(|ui| {
                    ui.set_width(44.0);
                    ui.label(
                        RichText::new("Bus1")
                            .color(ELECTRIC_LIME)
                            .size(9.5)
                            .strong(),
                    );
                    ui.add(
                        egui::Slider::new(&mut seq.master_gain_db, -36.0..=12.0)
                            .vertical()
                            .show_value(false),
                    );
                    let lvl = if is_playing && !muted_all && !seq.master_muted {
                        let t = (ph as f32) * 0.015;
                        format!("{:.0}dB", -14.0 + 6.0 * t.sin().abs())
                    } else {
                        "-∞".to_string()
                    };
                    ui.label(RichText::new(lvl).monospace().color(SILVER_MUTED).size(8.5));
                });
            });
        });
}

use crate::editor_state::{LumaCutState, Selection};
use crate::models::{evaluate_clip_transform, format_timecode, EasingCurve, KeyframeProperty};
use crate::theme::{
    audio_track_color, studio_card_frame, video_track_color, ACTIVE_RAIL, BORDER_HAIRLINE,
    CHALK_WHITE, ELECTRIC_LIME, ERROR_CRIMSON, OBSIDIAN_BG, ON_LIME, SILVER_MUTED, SLATE_DIM,
    TRACK_AUDIO_ROSE, TRACK_OVERLAY_CYAN, TRACK_TITLE_EMERALD, TRACK_VIDEO_BLUE,
};
use crate::ui_panels::tab_chip;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use lumacut_mpv::MpvGpuPlayer;
use std::sync::{Arc, Mutex};

pub fn render_bottom_timeline_card(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        // Row 1: Sequence Tabs + Precision Editing Toolbar
        render_timeline_toolbar(ui, state, mpv_arc);
        ui.add_space(5.0);

        // Optional Row 2: Visual Keyframe & Easing Curve Drawer
        if state.show_keyframe_drawer {
            render_keyframe_curve_drawer(ui, state, mpv_arc);
            ui.add_space(6.0);
        }

        // Row 3: Multi-Track Timeline Canvas (Fixed Center Cutting Cursor) + Stereo dB Meter
        render_centered_multitrack_canvas(ui, state, mpv_arc);
    });
}

fn render_timeline_toolbar(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    ui.horizontal_wrapped(|ui| {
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
            .small_button(RichText::new("+ Cut").color(ELECTRIC_LIME))
            .clicked()
        {
            state.add_sequence();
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
                .corner_radius(CornerRadius::same(6)),
            )
            .on_hover_text("Split clip directly at center cutting cursor")
            .clicked()
        {
            state.split_at_playhead();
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
            .on_hover_text("Delete Selected (Del)")
            .clicked()
        {
            state.delete_selected();
        }

        ui.separator();

        if tab_chip(ui, "Snap", state.project.magnetic_snap_enabled) {
            state.project.magnetic_snap_enabled = !state.project.magnetic_snap_enabled;
        }
        if tab_chip(ui, "Mute Videos", state.project.mute_all_imported_videos) {
            state.project.mute_all_imported_videos = !state.project.mute_all_imported_videos;
        }
        if ui
            .small_button(RichText::new("+ Title").color(TRACK_TITLE_EMERALD))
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
            .small_button(RichText::new("+V Layer").color(TRACK_VIDEO_BLUE))
            .clicked()
        {
            state.add_video_track_layer();
        }
        if ui
            .small_button(RichText::new("+A Track").color(TRACK_AUDIO_ROSE))
            .clicked()
        {
            state.add_audio_track_layer();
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

        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
            if tab_chip(ui, "dB", state.show_audio_meter) {
                state.show_audio_meter = !state.show_audio_meter;
            }
            ui.add(
                egui::Slider::new(&mut state.dp_per_second, 18.0..=260.0)
                    .show_value(false)
                    .text("Zoom"),
            );
            if ui
                .small_button("Fit")
                .on_hover_text("Fit timeline to width")
                .clicked()
            {
                let dur_sec =
                    (state.project.active_seq().total_duration_ms() as f32 / 1000.0).max(5.0);
                state.dp_per_second = (720.0 / dur_sec).clamp(18.0, 180.0);
            }
            ui.label(
                RichText::new(&state.status_banner)
                    .color(SILVER_MUTED)
                    .size(11.0),
            );
        });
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
        .fill(OBSIDIAN_BG)
        .stroke(Stroke::new(1.0, BORDER_HAIRLINE))
        .corner_radius(CornerRadius::same(8))
        .inner_margin(egui::Margin::same(8))
        .show(ui, |ui| {
            ui.horizontal_wrapped(|ui| {
                ui.label(
                    RichText::new("◆ Keyframe & Easing Curve Editor")
                        .strong()
                        .color(ELECTRIC_LIME)
                        .size(11.5),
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
                                    .size(11.0),
                            )
                            .fill(ELECTRIC_LIME)
                            .corner_radius(CornerRadius::same(6)),
                        )
                        .clicked()
                    {
                        state.add_or_update_keyframe_at_playhead();
                    }
                });
            });

            ui.add_space(6.0);

            let Some((clip, clip_start_ms)) = selected_clip_info else {
                ui.label(
                    RichText::new("Select any video clip on the timeline to draw Scale, Opacity, Rotation, or Position keyframes with easing curves.")
                        .color(SILVER_MUTED)
                        .size(11.0),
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
                let graph_w = (ui.available_width() - 255.0).max(220.0);
                let graph_h = 92.0;
                let (rect, response) = ui.allocate_exact_size(
                    Vec2::new(graph_w, graph_h),
                    egui::Sense::click_and_drag(),
                );
                let painter = ui.painter_at(rect);

                painter.rect(
                    rect,
                    CornerRadius::same(6),
                    Color32::from_rgb(0x0B, 0x0E, 0x15),
                    Stroke::new(1.0, BORDER_HAIRLINE),
                    StrokeKind::Inside,
                );

                for i in 1..4 {
                    let y = rect.top() + rect.height() * (i as f32 / 4.0);
                    painter.line_segment(
                        [Pos2::new(rect.left(), y), Pos2::new(rect.right(), y)],
                        Stroke::new(1.0, Color32::from_rgba_unmultiplied(0x2A, 0x32, 0x44, 100)),
                    );
                }

                let pad_x = 12.0;
                let pad_y = 10.0;
                let inner_w = (rect.width() - pad_x * 2.0).max(10.0);
                let inner_h = (rect.height() - pad_y * 2.0).max(10.0);
                let map_pt = |ms: u64, nval: f32| -> Pos2 {
                    let tx = (ms as f32 / clip_dur_ms as f32).clamp(0.0, 1.0);
                    Pos2::new(
                        rect.left() + pad_x + tx * inner_w,
                        rect.bottom() - pad_y - nval * inner_h,
                    )
                };

                let steps = 88usize;
                let mut prev: Option<Pos2> = None;
                for s in 0..=steps {
                    let sample_ms =
                        (clip_dur_ms as f64 * (s as f64 / steps as f64)).round() as u64;
                    let ev = evaluate_clip_transform(&clip, sample_ms);
                    let pt = map_pt(sample_ms, ev.normalized_value(active_prop));
                    if let Some(p0) = prev {
                        painter.line_segment([p0, pt], Stroke::new(2.0, ELECTRIC_LIME));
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
                        if is_near { 6.0 } else { 4.8 },
                        if is_near { CHALK_WHITE } else { ELECTRIC_LIME },
                        Stroke::new(1.2, ON_LIME),
                    );
                }

                let ev_now = evaluate_clip_transform(&clip, local_ms);
                let now_pt = map_pt(local_ms, ev_now.normalized_value(active_prop));
                painter.line_segment(
                    [
                        Pos2::new(now_pt.x, rect.top()),
                        Pos2::new(now_pt.x, rect.bottom()),
                    ],
                    Stroke::new(1.4, TRACK_OVERLAY_CYAN),
                );
                painter.circle_filled(now_pt, 4.0, TRACK_OVERLAY_CYAN);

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
                        RichText::new("Easing Curve Preset")
                            .color(SILVER_MUTED)
                            .size(10.5),
                    );
                    ui.add_space(2.0);
                    egui::Grid::new("easing_presets_grid")
                        .num_columns(2)
                        .spacing([6.0, 5.0])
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
    let desired = Vec2::new(116.0, 24.0);
    let (rect, resp) = ui.allocate_exact_size(desired, egui::Sense::click());
    let painter = ui.painter_at(rect);

    let bg = if active {
        ELECTRIC_LIME
    } else if resp.hovered() {
        Color32::from_rgb(0x28, 0x30, 0x42)
    } else {
        ACTIVE_RAIL
    };
    let fg = if active { ON_LIME } else { CHALK_WHITE };

    painter.rect(
        rect,
        CornerRadius::same(6),
        bg,
        Stroke::new(1.0, if active { ELECTRIC_LIME } else { BORDER_HAIRLINE }),
        StrokeKind::Inside,
    );

    let icon_rect = Rect::from_min_size(
        Pos2::new(rect.left() + 6.0, rect.top() + 5.0),
        Vec2::new(20.0, 14.0),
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
            painter.line_segment([p0, p], Stroke::new(1.5, fg));
        }
        prev = Some(p);
    }

    painter.text(
        Pos2::new(icon_rect.right() + 6.0, rect.center().y),
        Align2::LEFT_CENTER,
        curve.label(),
        FontId::proportional(10.5),
        fg,
    );

    resp.clicked()
}

fn render_centered_multitrack_canvas(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    let seq = state.project.active_seq().clone();
    let v_tracks = seq.effective_video_tracks();
    let a_tracks = seq.effective_audio_tracks();
    let placed_videos = seq.placed_video_clips();
    let total_ms = seq.total_duration_ms();

    let header_w = 108.0;
    let meter_w = if state.show_audio_meter { 32.0 } else { 0.0 };
    let ruler_h = 24.0;
    let video_row_h = 36.0;
    let title_row_h = 28.0;
    let audio_row_h = 32.0;

    let total_rows_h = ruler_h
        + (v_tracks as f32) * video_row_h
        + title_row_h
        + (a_tracks as f32) * audio_row_h
        + 8.0;

    let avail = ui.available_size();
    let canvas_w = (avail.x - header_w - meter_w - 10.0).max(180.0);

    ui.horizontal_top(|ui| {
        egui::ScrollArea::vertical()
            .id_salt("timeline_tracks_scroll")
            .max_height(avail.y.max(120.0))
            .show(ui, |ui| {
                ui.horizontal_top(|ui| {
                    let (hdr_rect, _) = ui.allocate_exact_size(
                        Vec2::new(header_w, total_rows_h),
                        egui::Sense::hover(),
                    );
                    let hp = ui.painter_at(hdr_rect);
                    hp.rect_filled(hdr_rect, CornerRadius::same(6), OBSIDIAN_BG);

                    hp.text(
                        Pos2::new(hdr_rect.left() + 8.0, hdr_rect.top() + ruler_h * 0.5),
                        Align2::LEFT_CENTER,
                        format!("TRACKS ({v_tracks}V·{a_tracks}A)"),
                        FontId::proportional(9.5),
                        SILVER_MUTED,
                    );

                    let mut y = hdr_rect.top() + ruler_h;
                    for v_idx in (0..v_tracks).rev() {
                        let row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, video_row_h),
                        );
                        draw_track_header_row(
                            &hp,
                            row,
                            &format!("V{}", v_idx + 1),
                            if v_idx == 0 {
                                "Main Video"
                            } else {
                                "Overlay PiP"
                            },
                            video_track_color(v_idx),
                        );
                        y += video_row_h;
                    }
                    let t_row = Rect::from_min_size(
                        Pos2::new(hdr_rect.left(), y),
                        Vec2::new(header_w, title_row_h),
                    );
                    draw_track_header_row(&hp, t_row, "T1", "Titles", TRACK_TITLE_EMERALD);
                    y += title_row_h;

                    for a_idx in 0..a_tracks {
                        let row = Rect::from_min_size(
                            Pos2::new(hdr_rect.left(), y),
                            Vec2::new(header_w, audio_row_h),
                        );
                        draw_track_header_row(
                            &hp,
                            row,
                            &format!("A{}", a_idx + 1),
                            if a_idx == 0 {
                                "Audio Mix"
                            } else {
                                "SFX / Music"
                            },
                            audio_track_color(a_idx),
                        );
                        y += audio_row_h;
                    }

                    ui.add_space(4.0);

                    let (canvas_rect, resp) = ui.allocate_exact_size(
                        Vec2::new(canvas_w, total_rows_h),
                        egui::Sense::click_and_drag(),
                    );
                    let painter = ui.painter_at(canvas_rect);
                    painter.rect(
                        canvas_rect,
                        CornerRadius::same(6),
                        Color32::from_rgb(0x0B, 0x0D, 0x13),
                        Stroke::new(1.0, BORDER_HAIRLINE),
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

                    let ruler_rect = Rect::from_min_size(
                        canvas_rect.min,
                        Vec2::new(canvas_rect.width(), ruler_h),
                    );
                    painter.rect_filled(
                        ruler_rect,
                        CornerRadius::ZERO,
                        Color32::from_rgb(0x11, 0x15, 0x20),
                    );
                    painter.line_segment(
                        [
                            Pos2::new(ruler_rect.left(), ruler_rect.bottom()),
                            Pos2::new(ruler_rect.right(), ruler_rect.bottom()),
                        ],
                        Stroke::new(1.0, BORDER_HAIRLINE),
                    );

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
                                    Pos2::new(x, ruler_rect.bottom() - 7.0),
                                    Pos2::new(x, ruler_rect.bottom()),
                                ],
                                Stroke::new(1.0, SLATE_DIM),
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

                    for marker in &seq.chapter_markers {
                        let mx = time_to_x(marker.time_ms);
                        if mx >= canvas_rect.left() && mx <= canvas_rect.right() {
                            painter.line_segment(
                                [
                                    Pos2::new(mx, ruler_rect.top()),
                                    Pos2::new(mx, canvas_rect.bottom()),
                                ],
                                Stroke::new(
                                    1.0,
                                    Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 110),
                                ),
                            );
                            draw_diamond(
                                &painter,
                                Pos2::new(mx, ruler_rect.center().y),
                                4.5,
                                TRACK_OVERLAY_CYAN,
                                Stroke::new(1.0, CHALK_WHITE),
                            );
                        }
                    }

                    let clicked_pos = if resp.clicked() {
                        resp.interact_pointer_pos()
                    } else {
                        None
                    };
                    let mut hit_selection: Option<Selection> = None;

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
                            Stroke::new(
                                1.0,
                                Color32::from_rgba_unmultiplied(0x23, 0x2A, 0x3B, 140),
                            ),
                        );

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
                                    hit_selection =
                                        Some(Selection::Video(placed.clip.id.clone()));
                                }
                            }

                            let fill = if v_idx == 0 {
                                Color32::from_rgb(0x16, 0x26, 0x42)
                            } else {
                                Color32::from_rgb(0x10, 0x2E, 0x3A)
                            };
                            painter.rect(
                                clip_rect,
                                CornerRadius::same(5),
                                fill,
                                Stroke::new(
                                    if is_sel { 1.8 } else { 1.0 },
                                    if is_sel { ELECTRIC_LIME } else { accent },
                                ),
                                StrokeKind::Inside,
                            );

                            let cap_rect = Rect::from_min_size(
                                clip_rect.min,
                                Vec2::new(clip_rect.width(), 3.0),
                            );
                            painter.rect_filled(cap_rect, CornerRadius::ZERO, accent);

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
                                        1.5,
                                        Color32::from_rgba_unmultiplied(0x06, 0xB6, 0xD4, 150),
                                    ),
                                );
                                wx += 4.5;
                                idx_bar += 1;
                            }

                            if clip_rect.width() > 36.0 {
                                let mut tag = placed.clip.display_name.clone();
                                if placed.clip.effect_id.is_some() {
                                    tag.push_str(" • FX");
                                }
                                if placed.clip.transition_id.is_some() {
                                    tag.push_str(" • TR");
                                }
                                painter.text(
                                    Pos2::new(clip_rect.left() + 6.0, clip_rect.top() + 12.0),
                                    Align2::LEFT_CENTER,
                                    tag,
                                    FontId::proportional(10.5),
                                    CHALK_WHITE,
                                );
                            }

                            for kf in &placed.clip.keyframes {
                                let kx = time_to_x(placed.start_ms + kf.time_offset_ms);
                                if kx >= clip_rect.left() && kx <= clip_rect.right() {
                                    draw_diamond(
                                        &painter,
                                        Pos2::new(kx, clip_rect.center().y),
                                        4.2,
                                        ELECTRIC_LIME,
                                        Stroke::new(1.0, ON_LIME),
                                    );
                                }
                            }
                        }

                        row_y += video_row_h;
                    }

                    painter.line_segment(
                        [
                            Pos2::new(canvas_rect.left(), row_y + title_row_h),
                            Pos2::new(canvas_rect.right(), row_y + title_row_h),
                        ],
                        Stroke::new(1.0, Color32::from_rgba_unmultiplied(0x23, 0x2A, 0x3B, 140)),
                    );
                    for ov in &seq.text_overlays {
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
                        painter.rect(
                            r,
                            CornerRadius::same(4),
                            Color32::from_rgb(0x0D, 0x35, 0x29),
                            Stroke::new(
                                if is_sel { 1.8 } else { 1.0 },
                                if is_sel {
                                    ELECTRIC_LIME
                                } else {
                                    TRACK_TITLE_EMERALD
                                },
                            ),
                            StrokeKind::Inside,
                        );
                        if r.width() > 28.0 {
                            painter.text(
                                Pos2::new(r.left() + 5.0, r.center().y),
                                Align2::LEFT_CENTER,
                                &ov.text,
                                FontId::proportional(10.0),
                                CHALK_WHITE,
                            );
                        }
                    }
                    row_y += title_row_h;

                    for a_idx in 0..a_tracks {
                        let a_accent = audio_track_color(a_idx);
                        painter.line_segment(
                            [
                                Pos2::new(canvas_rect.left(), row_y + audio_row_h),
                                Pos2::new(canvas_rect.right(), row_y + audio_row_h),
                            ],
                            Stroke::new(
                                1.0,
                                Color32::from_rgba_unmultiplied(0x23, 0x2A, 0x3B, 140),
                            ),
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
                                CornerRadius::same(4),
                                Color32::from_rgb(0x3B, 0x16, 0x26),
                                Stroke::new(
                                    if is_sel { 1.8 } else { 1.0 },
                                    if is_sel { ELECTRIC_LIME } else { a_accent },
                                ),
                                StrokeKind::Inside,
                            );
                            if r.width() > 28.0 {
                                painter.text(
                                    Pos2::new(r.left() + 5.0, r.center().y),
                                    Align2::LEFT_CENTER,
                                    &ac.display_name,
                                    FontId::proportional(10.0),
                                    CHALK_WHITE,
                                );
                            }
                        }
                        row_y += audio_row_h;
                    }

                    if let Some(sel) = hit_selection {
                        state.selection = sel;
                    } else if let Some(cp) = clicked_pos {
                        if ruler_rect.contains(cp) {
                            let offset_ms =
                                ((cp.x - center_x) / dp_per_sec * 1000.0).round() as i64;
                            let next_ph = (state.playhead_ms as i64 + offset_ms)
                                .clamp(0, total_ms as i64)
                                as u64;
                            if let Ok(mut g) = mpv_arc.lock() {
                                state.scrub_to(next_ph, true, g.as_mut());
                            }
                        }
                    }

                    let head_poly = vec![
                        Pos2::new(center_x - 6.5, ruler_rect.top() + 1.0),
                        Pos2::new(center_x + 6.5, ruler_rect.top() + 1.0),
                        Pos2::new(center_x + 6.5, ruler_rect.top() + 10.0),
                        Pos2::new(center_x, ruler_rect.top() + 16.5),
                        Pos2::new(center_x - 6.5, ruler_rect.top() + 10.0),
                    ];
                    painter.add(egui::Shape::convex_polygon(
                        head_poly,
                        ELECTRIC_LIME,
                        Stroke::NONE,
                    ));
                    painter.line_segment(
                        [
                            Pos2::new(center_x, ruler_rect.top() + 15.0),
                            Pos2::new(center_x, canvas_rect.bottom()),
                        ],
                        Stroke::new(2.0, ELECTRIC_LIME),
                    );
                    if let Some(ref snap_txt) = state.snap_guide_label {
                        painter.text(
                            Pos2::new(center_x + 10.0, ruler_rect.top() + 10.0),
                            Align2::LEFT_CENTER,
                            snap_txt,
                            FontId::proportional(9.5),
                            ELECTRIC_LIME,
                        );
                    }
                });
            });

        if state.show_audio_meter {
            ui.add_space(4.0);
            render_stereo_db_meter(ui, state, avail.y.max(120.0));
        }
    });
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
        Stroke::new(1.0, BORDER_HAIRLINE),
    );
    let strip = Rect::from_min_size(
        Pos2::new(rect.left() + 2.0, rect.top() + 4.0),
        Vec2::new(3.0, (rect.height() - 8.0).max(4.0)),
    );
    painter.rect_filled(strip, CornerRadius::same(2), accent);
    painter.text(
        Pos2::new(rect.left() + 10.0, rect.top() + rect.height() * 0.35),
        Align2::LEFT_CENTER,
        code,
        FontId::proportional(11.0),
        CHALK_WHITE,
    );
    painter.text(
        Pos2::new(rect.left() + 10.0, rect.top() + rect.height() * 0.72),
        Align2::LEFT_CENTER,
        subtitle,
        FontId::proportional(9.0),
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

fn render_stereo_db_meter(ui: &mut egui::Ui, state: &LumaCutState, height: f32) {
    let (rect, _) = ui.allocate_exact_size(Vec2::new(28.0, height), egui::Sense::hover());
    let painter = ui.painter_at(rect);
    painter.rect(
        rect,
        CornerRadius::same(6),
        OBSIDIAN_BG,
        Stroke::new(1.0, BORDER_HAIRLINE),
        StrokeKind::Inside,
    );

    painter.text(
        Pos2::new(rect.center().x, rect.top() + 9.0),
        Align2::CENTER_CENTER,
        "dB",
        FontId::proportional(9.0),
        SILVER_MUTED,
    );

    let bar_top = rect.top() + 18.0;
    let bar_bot = rect.bottom() - 6.0;
    let bar_h = (bar_bot - bar_top).max(20.0);

    let active_lvl = if state.is_playing && !state.project.mute_all_imported_videos {
        let t = (state.playhead_ms as f32) * 0.015;
        let l = (0.55 + 0.30 * t.sin().abs() + 0.10 * (t * 2.7).cos().abs()).clamp(0.1, 0.96);
        let r = (0.52 + 0.30 * (t * 1.13).cos().abs() + 0.12 * (t * 2.1).sin().abs())
            .clamp(0.1, 0.96);
        (l, r)
    } else {
        (0.0, 0.0)
    };

    let segments = 16usize;
    let seg_gap = 2.0;
    let seg_h = ((bar_h - seg_gap * (segments as f32 - 1.0)) / segments as f32).max(2.0);
    for (ch_idx, lvl) in [active_lvl.0, active_lvl.1].iter().enumerate() {
        let bx = rect.left() + 5.0 + (ch_idx as f32) * 10.0;
        for s in 0..segments {
            let frac = (s as f32 + 1.0) / segments as f32;
            let sy = bar_bot - (s as f32 + 1.0) * seg_h - (s as f32) * seg_gap;
            let lit = *lvl >= frac;
            let col = if !lit {
                Color32::from_rgb(0x1C, 0x22, 0x30)
            } else if frac > 0.85 {
                ERROR_CRIMSON
            } else if frac > 0.65 {
                ELECTRIC_LIME
            } else {
                TRACK_TITLE_EMERALD
            };
            painter.rect_filled(
                Rect::from_min_size(Pos2::new(bx, sy), Vec2::new(7.5, seg_h)),
                CornerRadius::same(1),
                col,
            );
        }
    }
}

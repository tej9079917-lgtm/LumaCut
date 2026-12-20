use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{
    format_timecode, ColorSpace, ContainerFormat, EncoderMode, MediaKind, RenderJob,
    RenderJobStatus, RenderRangeMode, VideoCodec,
};
use crate::theme::{
    inset_panel_frame, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM,
    TRACK_AUDIO_EMERALD, TRACK_OVERLAY_CYAN, TRACK_TITLE_AMBER, TRACK_VFX_VIOLET,
};
use crate::ui_panels::{pill_badge, render_center_preview_card, tab_chip};
use crate::ui_timeline::render_bottom_timeline_card;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

/// Workspace 6: FAIRLIGHT AUDIO — Modeled on Screenshot 5:
/// Top Peak Meter Bridge + Control Room TP + BS.1770-1 Loudness LUFS + Mini Video Monitor,
/// Right Pro Channel Strip Mixer + Clickable 5-Band EQ / Dynamics / FX DSP Rack + VST3 Scanner,
/// Center Multitrack Audio Timeline.
pub fn render_audio_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    state.project.active_seq_mut().ensure_audio_channels();

    // Top Bridge: Multi-track Peak Meters + Control Room + BS.1770-1 Loudness + Mini Video Monitor
    egui::TopBottomPanel::top("ws_audio_meter_bridge")
        .resizable(true)
        .default_height(175.0)
        .min_height(145.0)
        .max_height(240.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(6, 4)),
        )
        .show(ctx, |ui| {
            let avail_w = ui.available_width();
            let monitor_w = (avail_w * 0.25).clamp(210.0, 320.0);
            let loudness_w = 240.0;
            let bridge_w = (avail_w - monitor_w - loudness_w - 14.0).max(200.0);

            ui.horizontal_top(|ui| {
                // Multi-Track Peak Meter Bridge
                ui.allocate_ui(Vec2::new(bridge_w, ui.available_height()), |ui| {
                    render_peak_meter_bridge(ui, state);
                });
                ui.add_space(5.0);

                // Control Room & BS.1770-1 Loudness Meter
                ui.allocate_ui(Vec2::new(loudness_w, ui.available_height()), |ui| {
                    render_loudness_control_room(ui, state, ffmpeg);
                });
                ui.add_space(5.0);

                // Mini Video Monitor (top-right matching Screenshot 5)
                ui.allocate_ui(Vec2::new(monitor_w, ui.available_height()), |ui| {
                    render_center_preview_card(
                        ui,
                        state,
                        mpv_arc,
                        mpv_telemetry,
                        mpv_error,
                        true,
                    );
                });
            });
        });

    // Right Pro Channel Strip Console & DSP Rack (5-Band EQ, Compressor, Limiter, Gate, Reverb, Delay, Denoise, VST3)
    egui::SidePanel::right("ws_audio_mixer_console")
        .resizable(true)
        .default_width(390.0)
        .min_width(310.0)
        .max_width(540.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_fairlight_mixer_and_dsp(ui, state);
        });

    // Center Multitrack Audio Timeline
    egui::CentralPanel::default()
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("♫ Fairlight Multitrack Audio Workstation")
                        .strong()
                        .color(TRACK_AUDIO_EMERALD)
                        .size(12.0),
                );
                if ui
                    .small_button(RichText::new("+ Import Audio").color(ELECTRIC_LIME))
                    .clicked()
                {
                    if let Some(files) = rfd::FileDialog::new()
                        .add_filter("Audio", &["wav", "mp3", "aac", "flac", "ogg", "m4a"])
                        .pick_files()
                    {
                        for p in files {
                            ffmpeg.probe_asset_async(p, MediaKind::Audio);
                        }
                    }
                }
                if ui.small_button("+ Audio Track").clicked() {
                    state.add_audio_track_layer();
                }
            });
            ui.add_space(4.0);
            render_bottom_timeline_card(ui, state, mpv_arc);
        });
}

fn render_peak_meter_bridge(ui: &mut egui::Ui, state: &LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Track Peak Meter Bridge (dBFS)")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                pill_badge(
                    ui,
                    if state.is_playing { "LIVE" } else { "STANDBY" },
                    if state.is_playing {
                        ELECTRIC_LIME
                    } else {
                        SILVER_MUTED
                    },
                    ELEVATED_CTRL,
                );
            });
        });
        ui.add_space(4.0);

        let avail = ui.available_size();
        let (rect, _) =
            ui.allocate_exact_size(Vec2::new(avail.x, avail.y.max(90.0)), egui::Sense::hover());
        let p = ui.painter_at(rect);
        p.rect(
            rect,
            CornerRadius::same(4),
            Color32::from_rgb(0x0F, 0x10, 0x13),
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        let seq = state.project.active_seq();
        let ch_count = seq.audio_channels.len().max(2).min(8);
        let col_w = ((rect.width() - 16.0) / (ch_count as f32 + 1.0)).min(48.0);
        let bar_top = rect.top() + 18.0;
        let bar_bot = rect.bottom() - 8.0;
        let bar_h = (bar_bot - bar_top).max(20.0);
        let t = (state.playhead_ms as f32) * 0.015;

        for idx in 0..=ch_count {
            let is_bus = idx == ch_count;
            let x = rect.left() + 10.0 + (idx as f32) * col_w;
            let label = if is_bus {
                "Bus1".to_string()
            } else {
                format!("A{}", idx + 1)
            };
            let muted = if is_bus {
                seq.master_muted
            } else {
                seq.audio_channels.get(idx).map(|c| c.muted).unwrap_or(false)
            };
            let gain = if is_bus {
                seq.master_gain_db
            } else {
                seq.audio_channels
                    .get(idx)
                    .map(|c| c.gain_db)
                    .unwrap_or(0.0)
            };
            let level = if state.is_playing && !muted && !state.project.mute_all_imported_videos {
                let gain_lin = 10.0_f32.powf(gain.clamp(-36.0, 12.0) / 20.0);
                let wave = 0.45 + 0.35 * ((t + idx as f32 * 0.9).sin().abs());
                (wave * gain_lin).clamp(0.05, 0.98)
            } else {
                0.0
            };

            p.text(
                Pos2::new(x + 10.0, rect.top() + 9.0),
                Align2::CENTER_CENTER,
                label,
                FontId::proportional(9.5),
                if is_bus {
                    ELECTRIC_LIME
                } else {
                    TRACK_AUDIO_EMERALD
                },
            );

            // Stereo L/R segmented LED columns
            for lr in 0..2 {
                let bx = x + (lr as f32) * 9.0;
                let segs = 14usize;
                let gap = 1.5;
                let sh = ((bar_h - gap * (segs as f32 - 1.0)) / segs as f32).max(2.0);
                let lr_lvl = (level * if lr == 0 { 1.0 } else { 0.94 }).clamp(0.0, 0.98);
                for s in 0..segs {
                    let frac = (s as f32 + 1.0) / segs as f32;
                    let sy = bar_bot - (s as f32 + 1.0) * sh - (s as f32) * gap;
                    let col = if lr_lvl < frac {
                        Color32::from_rgb(0x1D, 0x20, 0x26)
                    } else if frac > 0.86 {
                        PRO_CRIMSON
                    } else if frac > 0.68 {
                        TRACK_TITLE_AMBER
                    } else {
                        TRACK_AUDIO_EMERALD
                    };
                    p.rect_filled(
                        Rect::from_min_size(Pos2::new(bx, sy), Vec2::new(7.0, sh)),
                        CornerRadius::same(1),
                        col,
                    );
                }
            }
        }
    });
}

fn render_loudness_control_room(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Loudness • BS.1770-1")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui
                    .add(
                        egui::Button::new(RichText::new("Measure").strong().color(ON_LIME).size(10.0))
                            .fill(ELECTRIC_LIME),
                    )
                    .clicked()
                {
                    let path = state
                        .selected_video_clip()
                        .or_else(|| state.project.active_seq().video_clips.first())
                        .map(|c| c.file_path.clone())
                        .or_else(|| {
                            state
                                .project
                                .active_seq()
                                .audio_clips
                                .first()
                                .map(|a| a.file_path.clone())
                        });
                    if let Some(p) = path {
                        ffmpeg.measure_loudness_async(p);
                        state.status_banner =
                            "Measuring BS.1770-1 Loudness via FFmpeg ebur128…".to_string();
                    } else {
                        state.status_banner = "Add media first to measure loudness".to_string();
                    }
                }
            });
        });
        ui.add_space(6.0);

        let rpt = &state.loudness_report;
        egui::Grid::new("loudness_grid")
            .num_columns(2)
            .spacing([12.0, 5.0])
            .show(ui, |ui| {
                ui.label(RichText::new("Integrated:").color(SILVER_MUTED).size(10.5));
                ui.label(
                    RichText::new(format!("{:.1} LUFS", rpt.integrated_lufs))
                        .monospace()
                        .strong()
                        .color(ELECTRIC_LIME)
                        .size(11.5),
                );
                ui.end_row();
                ui.label(RichText::new("Range (LRA):").color(SILVER_MUTED).size(10.5));
                ui.label(
                    RichText::new(format!("{:.1} LU", rpt.loudness_range_lu))
                        .monospace()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                ui.end_row();
                ui.label(RichText::new("True Peak:").color(SILVER_MUTED).size(10.5));
                ui.label(
                    RichText::new(format!("{:.1} dBTP", rpt.true_peak_db))
                        .monospace()
                        .color(if rpt.true_peak_db > -1.0 {
                            PRO_CRIMSON
                        } else {
                            TRACK_AUDIO_EMERALD
                        })
                        .size(11.0),
                );
                ui.end_row();
            });

        ui.add_space(6.0);
        ui.separator();
        ui.horizontal(|ui| {
            let seq = state.project.active_seq_mut();
            ui.checkbox(&mut seq.master_muted, "DIM / Mute Bus 1");
            ui.label(
                RichText::new(format!("{:+.1} dB", seq.master_gain_db))
                    .monospace()
                    .color(ELECTRIC_LIME)
                    .size(10.0),
            );
        });
    });
}

fn render_fairlight_mixer_and_dsp(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.label(
            RichText::new("Mixer Console & Channel DSP Rack")
                .strong()
                .color(CHALK_WHITE)
                .size(12.0),
        );
        ui.add_space(4.0);

        let sel_idx = state.selected_audio_channel_idx;
        let vst_list = state.scanned_vst3_plugins.clone();
        let mut next_selected_ch: Option<usize> = None;

        // Top Half: Channel Strips (A1, A2, ... + Bus 1) matching Screenshot 5 right Mixer
        {
            let seq = state.project.active_seq_mut();
            seq.ensure_audio_channels();
            egui::ScrollArea::horizontal()
                .id_salt("fairlight_strips_h")
                .max_height(195.0)
                .show(ui, |ui| {
                    ui.horizontal(|ui| {
                        let count = seq.audio_channels.len();
                        for i in 0..count {
                            let ch = &mut seq.audio_channels[i];
                            let is_sel = i == sel_idx;
                            egui::Frame::new()
                                .fill(if is_sel { ELEVATED_CTRL } else { GRAPHITE_CANVAS })
                                .stroke(Stroke::new(
                                    if is_sel { 1.5_f32 } else { 1.0_f32 },
                                    if is_sel { ELECTRIC_LIME } else { BORDER_HAIRLINE },
                                ))
                                .corner_radius(CornerRadius::same(4))
                                .inner_margin(egui::Margin::same(5))
                                .show(ui, |ui| {
                                    ui.set_width(72.0);
                                    if ui
                                        .small_button(
                                            RichText::new(format!("A{}", i + 1))
                                                .strong()
                                                .color(TRACK_AUDIO_EMERALD),
                                        )
                                        .clicked()
                                    {
                                        next_selected_ch = Some(i);
                                    }
                                    // Clickable FX / DY / EQ active badges
                                    ui.horizontal(|ui| {
                                        let fx_on = ch.reverb_wet > 0.04 || ch.delay_ms > 20.0;
                                        let dy_on = ch.compressor_enabled
                                            || ch.limiter_enabled
                                            || ch.noise_gate_enabled;
                                        if ui
                                            .small_button(RichText::new("FX").size(8.5).color(
                                                if fx_on { ELECTRIC_LIME } else { SLATE_DIM },
                                            ))
                                            .clicked()
                                        {
                                            next_selected_ch = Some(i);
                                        }
                                        if ui
                                            .small_button(RichText::new("DY").size(8.5).color(
                                                if dy_on { TRACK_OVERLAY_CYAN } else { SLATE_DIM },
                                            ))
                                            .clicked()
                                        {
                                            next_selected_ch = Some(i);
                                        }
                                        if ui
                                            .small_button(RichText::new("EQ").size(8.5).color(
                                                if ch.eq_enabled {
                                                    TRACK_AUDIO_EMERALD
                                                } else {
                                                    SLATE_DIM
                                                },
                                            ))
                                            .clicked()
                                        {
                                            next_selected_ch = Some(i);
                                        }
                                    });
                                // R / S / M switches
                                ui.horizontal(|ui| {
                                    if ui
                                        .add(
                                            egui::Button::new(RichText::new("R").size(9.0))
                                                .small()
                                                .fill(if ch.armed { PRO_CRIMSON } else { ELEVATED_CTRL }),
                                        )
                                        .clicked()
                                    {
                                        ch.armed = !ch.armed;
                                    }
                                    if ui
                                        .add(
                                            egui::Button::new(RichText::new("S").size(9.0))
                                                .small()
                                                .fill(if ch.solo {
                                                    TRACK_TITLE_AMBER
                                                } else {
                                                    ELEVATED_CTRL
                                                }),
                                        )
                                        .clicked()
                                    {
                                        ch.solo = !ch.solo;
                                    }
                                    if ui
                                        .add(
                                            egui::Button::new(RichText::new("M").size(9.0))
                                                .small()
                                                .fill(if ch.muted { PRO_CRIMSON } else { ELEVATED_CTRL }),
                                        )
                                        .clicked()
                                    {
                                        ch.muted = !ch.muted;
                                    }
                                });
                                ui.add(
                                    egui::Slider::new(&mut ch.pan, -1.0..=1.0)
                                        .show_value(false)
                                        .text("P"),
                                );
                                ui.add(
                                    egui::Slider::new(&mut ch.gain_db, -48.0..=12.0)
                                        .vertical()
                                        .show_value(false),
                                );
                                ui.label(
                                    RichText::new(format!("{:+.1}dB", ch.gain_db))
                                        .monospace()
                                        .color(CHALK_WHITE)
                                        .size(9.0),
                                );
                            });
                    }

                    // Master Bus 1 Strip
                    egui::Frame::new()
                        .fill(GRAPHITE_CANVAS)
                        .stroke(Stroke::new(1.2_f32, ELECTRIC_LIME))
                        .corner_radius(CornerRadius::same(4))
                        .inner_margin(egui::Margin::same(5))
                        .show(ui, |ui| {
                            ui.set_width(72.0);
                            ui.label(
                                RichText::new("Bus 1")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(10.5),
                            );
                            if ui
                                .add(
                                    egui::Button::new(RichText::new("MUTE").size(9.0))
                                        .small()
                                        .fill(if seq.master_muted {
                                            PRO_CRIMSON
                                        } else {
                                            ELEVATED_CTRL
                                        }),
                                )
                                .clicked()
                            {
                                seq.master_muted = !seq.master_muted;
                            }
                            ui.add(
                                egui::Slider::new(&mut seq.master_gain_db, -48.0..=12.0)
                                    .vertical()
                                    .show_value(false),
                            );
                            ui.label(
                                RichText::new(format!("{:+.1}dB", seq.master_gain_db))
                                    .monospace()
                                    .color(ELECTRIC_LIME)
                                    .size(9.0),
                            );
                        });
                });
            });
        }

        if let Some(idx) = next_selected_ch {
            state.selected_audio_channel_idx = idx;
        }

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(5.0);

        // Bottom Half: Full DSP Rack for Selected Audio Track
        let sel_ch_idx = state.selected_audio_channel_idx;
        let seq = state.project.active_seq_mut();
        let clamped_ch = sel_ch_idx.min(seq.audio_channels.len().saturating_sub(1));
        if let Some(ch) = seq.audio_channels.get_mut(clamped_ch) {
            egui::ScrollArea::vertical()
                .id_salt("fairlight_dsp_rack")
                .show(ui, |ui| {
                    ui.label(
                        RichText::new(format!("DSP Rack — {} (Compiled in FFmpeg Deliver)", ch.name))
                            .strong()
                            .color(ELECTRIC_LIME)
                            .size(11.0),
                    );
                    ui.add_space(4.0);

                    // 7-Band Parametric EQ + 7 Pro Presets + HPF/LPF
                    inset_panel_frame().show(ui, |ui| {
                        ui.checkbox(&mut ch.eq_enabled, "7-Band Parametric EQ (60Hz – 14kHz)");
                        if ch.eq_enabled {
                            ui.horizontal_wrapped(|ui| {
                                let presets: [(&str, f32, [f32; 5], f32); 7] = [
                                    ("Flat", 0.0, [0.0, 0.0, 0.0, 0.0, 0.0], 0.0),
                                    ("Broadcast", -3.0, [1.5, -1.5, 1.0, 3.0, 2.5], 2.0),
                                    ("Podcast Warm", 2.0, [2.5, -1.0, 0.5, 2.5, 1.5], 1.0),
                                    ("Cinema Bass", 5.5, [3.0, -1.0, 0.0, 1.5, 2.0], 2.5),
                                    ("Crisp Voice", -4.0, [-1.0, -1.5, 1.5, 4.0, 3.5], 3.0),
                                    ("Phone Lo-Fi", -12.0, [-6.0, 3.5, 5.0, 2.0, -8.0], -12.0),
                                    ("Music Duck", -2.0, [-1.5, -3.5, -4.5, -2.5, 0.5], 1.0),
                                ];
                                for (name, sub, mid5, air) in presets {
                                    if ui
                                        .small_button(RichText::new(name).size(9.0).color(CHALK_WHITE))
                                        .clicked()
                                    {
                                        ch.eq_sub_60_db = sub;
                                        ch.eq_bands_db = mid5;
                                        ch.eq_air_14k_db = air;
                                    }
                                }
                            });
                            ui.add_space(3.0);
                            ui.add(
                                egui::Slider::new(&mut ch.eq_sub_60_db, -12.0..=12.0).text("60Hz Sub"),
                            );
                            let labels = ["160Hz Low", "400Hz Mud", "1kHz Mid", "3kHz Pres", "8kHz Bril"];
                            for (idx, lbl) in labels.iter().enumerate() {
                                ui.add(
                                    egui::Slider::new(&mut ch.eq_bands_db[idx], -12.0..=12.0)
                                        .text(*lbl),
                                );
                            }
                            ui.add(
                                egui::Slider::new(&mut ch.eq_air_14k_db, -12.0..=12.0).text("14kHz Air"),
                            );
                        }
                        ui.add_space(3.0);
                        ui.add(
                            egui::Slider::new(&mut ch.high_pass_hz, 0.0..=300.0)
                                .text("HPF Cut Hz"),
                        );
                        ui.add(
                            egui::Slider::new(&mut ch.low_pass_hz, 2000.0..=20000.0)
                                .text("LPF Cut Hz"),
                        );
                    });
                    ui.add_space(4.0);

                    // Dynamics (Compressor, Limiter, Noise Gate)
                    inset_panel_frame().show(ui, |ui| {
                        ui.label(RichText::new("Dynamics").strong().color(TRACK_OVERLAY_CYAN).size(10.5));
                        ui.checkbox(&mut ch.compressor_enabled, "Compressor");
                        if ch.compressor_enabled {
                            ui.add(
                                egui::Slider::new(&mut ch.compressor_threshold_db, -40.0..=-2.0)
                                    .text("Thresh dB"),
                            );
                            ui.add(
                                egui::Slider::new(&mut ch.compressor_ratio, 1.2..=12.0)
                                    .text("Ratio :1"),
                            );
                            ui.add(
                                egui::Slider::new(&mut ch.comp_attack_ms, 1.0..=150.0)
                                    .text("Attack ms"),
                            );
                            ui.add(
                                egui::Slider::new(&mut ch.comp_release_ms, 20.0..=800.0)
                                    .text("Release ms"),
                            );
                            ui.add(
                                egui::Slider::new(&mut ch.comp_makeup_db, 0.0..=18.0)
                                    .text("Makeup dB"),
                            );
                        }
                        ui.checkbox(&mut ch.limiter_enabled, "Brickwall Limiter");
                        if ch.limiter_enabled {
                            ui.add(
                                egui::Slider::new(&mut ch.limiter_ceiling_db, -12.0..=-0.1)
                                    .text("Ceiling dB"),
                            );
                        }
                        ui.checkbox(&mut ch.noise_gate_enabled, "Noise Gate");
                        if ch.noise_gate_enabled {
                            ui.add(
                                egui::Slider::new(&mut ch.gate_threshold_db, -70.0..=-10.0)
                                    .text("Gate Thresh dB"),
                            );
                        }
                    });
                    ui.add_space(4.0);

                    // Cleanup, Space FX & Broadcast LUFS Targets
                    inset_panel_frame().show(ui, |ui| {
                        ui.label(RichText::new("Cleanup, Space FX & LUFS").strong().color(TRACK_VFX_VIOLET).size(10.5));
                        ui.horizontal_wrapped(|ui| {
                            ui.checkbox(&mut ch.noise_reduction_enabled, "AI Denoise");
                            ui.checkbox(&mut ch.deesser_enabled, "De-Esser");
                            ui.checkbox(&mut ch.loudnorm_enabled, "Loudnorm");
                        });
                        if ch.deesser_enabled {
                            ui.add(
                                egui::Slider::new(&mut ch.deesser_amount, 0.0..=1.0)
                                    .text("De-Esser Amt"),
                            );
                        }
                        if ch.loudnorm_enabled {
                            ui.horizontal_wrapped(|ui| {
                                ui.label(RichText::new("Target:").color(SILVER_MUTED).size(9.5));
                                for (lbl, lufs) in [
                                    ("-14 YT", -14.0_f32),
                                    ("-16 Pod", -16.0_f32),
                                    ("-23 TV", -23.0_f32),
                                    ("-9 Club", -9.0_f32),
                                ] {
                                    if tab_chip(ui, lbl, (ch.target_lufs - lufs).abs() < 0.5) {
                                        ch.target_lufs = lufs;
                                    }
                                }
                            });
                        }
                        ui.add(egui::Slider::new(&mut ch.reverb_wet, 0.0..=1.0).text("Reverb Wet"));
                        ui.add(egui::Slider::new(&mut ch.reverb_room_size, 0.1..=1.0).text("Room Size"));
                        ui.add(egui::Slider::new(&mut ch.delay_ms, 0.0..=600.0).text("Echo Delay ms"));
                        ui.add(egui::Slider::new(&mut ch.echo_feedback, 0.05..=0.85).text("Echo Feedback"));
                        ui.add(egui::Slider::new(&mut ch.auto_duck_db, -24.0..=0.0).text("Auto-Duck dB"));
                    });
                    ui.add_space(4.0);

                    // Honest System VST3 Plugin Scanner Readout
                    inset_panel_frame().show(ui, |ui| {
                        ui.label(
                            RichText::new(format!(
                                "System VST3 Scanner ({} found)",
                                vst_list.len()
                            ))
                            .strong()
                            .color(SILVER_MUTED)
                            .size(10.5),
                        );
                        if vst_list.is_empty() {
                            ui.label(
                                RichText::new("No .vst3 bundles found in C:\\Program Files\\Common Files\\VST3. Built-in FFmpeg DSP rack handles real-time/export processing.")
                                    .color(SLATE_DIM)
                                    .size(9.5),
                            );
                        } else {
                            for plug in vst_list.iter().take(6) {
                                ui.label(RichText::new(format!("• {plug}")).color(CHALK_WHITE).size(9.5));
                            }
                        }
                    });
                });
        }
    });
}

/// Workspace 7: DELIVER / EXPORT — Modeled on Screenshot 6:
/// Left Render Settings (Presets, File Name, Location+Browse, Video/Audio/File tabs, Format/Codec/Encoder/ColorSpace,
/// Estimated Size, Add to Render Queue), Center Viewer + Filmstrip + Render Range, Right Batch Render Queue + Render All.
pub fn render_deliver_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    // Left: Render Settings Panel (matching Screenshot 6 left column)
    egui::SidePanel::left("ws_deliver_settings")
        .resizable(true)
        .default_width(360.0)
        .min_width(305.0)
        .max_width(470.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_deliver_settings_panel(ui, state);
        });

    // Right: Batch Render Queue Panel (matching Screenshot 6 right column)
    egui::SidePanel::right("ws_deliver_queue")
        .resizable(true)
        .default_width(335.0)
        .min_width(260.0)
        .max_width(460.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_deliver_queue_panel(ui, state, ffmpeg);
        });

    // Center: Preview Monitor + Timeline Render Range Strip
    egui::CentralPanel::default()
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(2, 4)),
        )
        .show(ctx, |ui| {
            let total_ms = state.project.active_seq().total_duration_ms();
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Render Range:")
                        .strong()
                        .color(CHALK_WHITE)
                        .size(11.0),
                );
                if tab_chip(
                    ui,
                    "Entire Timeline",
                    state.deliver_range_mode == RenderRangeMode::EntireTimeline,
                ) {
                    state.deliver_range_mode = RenderRangeMode::EntireTimeline;
                }
                if tab_chip(
                    ui,
                    "In / Out Range",
                    state.deliver_range_mode == RenderRangeMode::InOutRange,
                ) {
                    state.deliver_range_mode = RenderRangeMode::InOutRange;
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    ui.label(
                        RichText::new(format!("Duration: {}", format_timecode(total_ms, 30)))
                            .monospace()
                            .color(ELECTRIC_LIME)
                            .size(10.5),
                    );
                });
            });
            ui.add_space(4.0);
            render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, false);
        });
}

fn render_deliver_settings_panel(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.label(
            RichText::new("Render Settings")
                .strong()
                .color(CHALK_WHITE)
                .size(12.5),
        );
        ui.add_space(4.0);

        // Quick Delivery Preset Pills
        let presets = state.all_export_presets();
        egui::ScrollArea::horizontal()
            .id_salt("deliver_presets_h")
            .show(ui, |ui| {
                ui.horizontal(|ui| {
                    for preset in &presets {
                        let active = state.selected_export_preset_id == preset.id;
                        if tab_chip(ui, &preset.name, active) {
                            state.apply_export_preset(preset);
                        }
                        if preset.is_custom && ui.small_button("✕").clicked() {
                            state.delete_custom_export_preset(&preset.id);
                        }
                    }
                });
            });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(5.0);

        egui::ScrollArea::vertical()
            .id_salt("deliver_settings_scroll")
            .show(ui, |ui| {
                // File Name & Output Location Folder Picker
                ui.horizontal(|ui| {
                    ui.label(RichText::new("File Name:").color(SILVER_MUTED).size(11.0));
                    ui.add(
                        egui::TextEdit::singleline(&mut state.deliver_file_name)
                            .desired_width(ui.available_width()),
                    );
                });
                ui.add_space(3.0);
                ui.horizontal(|ui| {
                    ui.label(RichText::new("Location:").color(SILVER_MUTED).size(11.0));
                    ui.add(
                        egui::TextEdit::singleline(&mut state.deliver_location)
                            .desired_width((ui.available_width() - 68.0).max(90.0)),
                    );
                    if ui.small_button("Browse…").clicked() {
                        if let Some(dir) = rfd::FileDialog::new().pick_folder() {
                            state.deliver_location = dir.to_string_lossy().to_string();
                        }
                    }
                });

                ui.add_space(6.0);
                // Video | Audio | File subtabs (matching Screenshot 6)
                ui.horizontal(|ui| {
                    if tab_chip(ui, "Video", state.deliver_subtab == 0) {
                        state.deliver_subtab = 0;
                    }
                    if tab_chip(ui, "Audio", state.deliver_subtab == 1) {
                        state.deliver_subtab = 1;
                    }
                    if tab_chip(ui, "File & Presets", state.deliver_subtab == 2) {
                        state.deliver_subtab = 2;
                    }
                });
                ui.add_space(6.0);

                match state.deliver_subtab {
                    0 => {
                        inset_panel_frame().show(ui, |ui| {
                            egui::ComboBox::from_label("Format")
                                .selected_text(state.deliver_format.label())
                                .show_ui(ui, |ui| {
                                    for fmt in ContainerFormat::ALL {
                                        ui.selectable_value(&mut state.deliver_format, fmt, fmt.label());
                                    }
                                });
                            if !state.deliver_format.is_audio_only() {
                                egui::ComboBox::from_label("Codec")
                                    .selected_text(state.deliver_codec.label())
                                    .show_ui(ui, |ui| {
                                        for c in VideoCodec::ALL {
                                            ui.selectable_value(&mut state.deliver_codec, c, c.label());
                                        }
                                    });
                                egui::ComboBox::from_label("Encoder")
                                    .selected_text(state.deliver_encoder.label())
                                    .show_ui(ui, |ui| {
                                        for e in EncoderMode::ALL {
                                            ui.selectable_value(&mut state.deliver_encoder, e, e.label());
                                        }
                                    });
                                egui::ComboBox::from_label("Color Space")
                                    .selected_text(state.deliver_color_space.label())
                                    .show_ui(ui, |ui| {
                                        for cs in ColorSpace::ALL {
                                            ui.selectable_value(
                                                &mut state.deliver_color_space,
                                                cs,
                                                cs.label(),
                                            );
                                        }
                                    });
                                ui.add_space(4.0);
                                ui.horizontal_wrapped(|ui| {
                                    ui.label(RichText::new("Quick Res:").color(SILVER_MUTED).size(10.5));
                                    for (lbl, w, h) in [
                                        ("720p", 1280u32, 720u32),
                                        ("1080p", 1920, 1080),
                                        ("4K", 3840, 2160),
                                        ("9:16", 1080, 1920),
                                    ] {
                                        if ui.small_button(lbl).clicked() {
                                            state.deliver_width = w;
                                            state.deliver_height = h;
                                        }
                                    }
                                });
                                ui.horizontal(|ui| {
                                    ui.label("Resolution:");
                                    ui.add(egui::DragValue::new(&mut state.deliver_width).range(320..=7680).speed(16));
                                    ui.label("×");
                                    ui.add(egui::DragValue::new(&mut state.deliver_height).range(240..=4320).speed(16));
                                });
                                ui.horizontal(|ui| {
                                    ui.label("Frame Rate:");
                                    for fps in [24u32, 30, 60] {
                                        if tab_chip(ui, &format!("{fps} fps"), state.deliver_fps == fps) {
                                            state.deliver_fps = fps;
                                        }
                                    }
                                });
                                ui.add(
                                    egui::Slider::new(
                                        &mut state.deliver_video_bitrate_kbps,
                                        2_000..=150_000,
                                    )
                                    .text("Video kbps"),
                                );
                            }
                        });
                    }
                    1 => {
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(RichText::new("Audio Export Settings").strong().color(TRACK_AUDIO_EMERALD).size(11.0));
                            ui.horizontal(|ui| {
                                ui.label("Sample Rate:");
                                for sr in [44_100u32, 48_000] {
                                    if tab_chip(
                                        ui,
                                        &format!("{:.1} kHz", sr as f32 / 1000.0),
                                        state.deliver_audio_sample_rate == sr,
                                    ) {
                                        state.deliver_audio_sample_rate = sr;
                                    }
                                }
                            });
                            ui.add(
                                egui::Slider::new(
                                    &mut state.deliver_audio_bitrate_kbps,
                                    96..=512,
                                )
                                .text("Audio kbps"),
                            );
                        });
                    }
                    _ => {
                        inset_panel_frame().show(ui, |ui| {
                            ui.label(RichText::new("Save Custom Deliver Preset").strong().color(CHALK_WHITE).size(11.0));
                            ui.horizontal(|ui| {
                                ui.add(
                                    egui::TextEdit::singleline(&mut state.new_preset_name)
                                        .desired_width((ui.available_width() - 80.0).max(100.0)),
                                );
                                if ui.button("Save Preset").clicked() {
                                    state.save_custom_export_preset();
                                }
                            });
                        });
                    }
                }

                ui.add_space(8.0);
                // Live Estimated Output Size Preview
                let preview_job = RenderJob {
                    id: String::new(),
                    title: String::new(),
                    output_path: String::new(),
                    format: state.deliver_format,
                    codec: state.deliver_codec,
                    encoder_mode: state.deliver_encoder,
                    width: state.deliver_width,
                    height: state.deliver_height,
                    fps: state.deliver_fps,
                    video_bitrate_kbps: state.deliver_video_bitrate_kbps,
                    audio_bitrate_kbps: state.deliver_audio_bitrate_kbps,
                    audio_sample_rate: state.deliver_audio_sample_rate,
                    color_space: state.deliver_color_space,
                    range_mode: state.deliver_range_mode,
                    in_ms: 0,
                    out_ms: 0,
                    status: RenderJobStatus::Queued,
                };
                let est_mb = preview_job
                    .estimated_size_mb(state.project.active_seq().total_duration_ms());
                ui.label(
                    RichText::new(format!(
                        "Estimated File Size: {:.1} MB • Full Master Source Pipeline",
                        est_mb
                    ))
                    .color(SILVER_MUTED)
                    .size(10.5),
                );
                ui.add_space(6.0);

                if ui
                    .add_sized(
                        [ui.available_width(), 32.0],
                        egui::Button::new(
                            RichText::new("+ Add to Render Queue")
                                .strong()
                                .color(ON_LIME)
                                .size(12.5),
                        )
                        .fill(ELECTRIC_LIME)
                        .corner_radius(CornerRadius::same(4)),
                    )
                    .clicked()
                {
                    state.add_current_deliver_job_to_queue();
                }
            });
    });
}

fn render_deliver_queue_panel(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new(format!("Render Queue ({})", state.render_queue.len()))
                    .strong()
                    .color(CHALK_WHITE)
                    .size(12.5),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui.small_button("Clear Done").clicked() {
                    state.render_queue.retain(|j| {
                        !matches!(
                            j.status,
                            RenderJobStatus::Completed { .. } | RenderJobStatus::Cancelled
                        )
                    });
                }
            });
        });
        ui.add_space(6.0);

        let mut remove_id: Option<String> = None;
        let mut retry_id: Option<String> = None;
        let list_h = (ui.available_height() - 48.0).max(120.0);

        egui::ScrollArea::vertical()
            .id_salt("deliver_queue_scroll")
            .max_height(list_h)
            .show(ui, |ui| {
                if state.render_queue.is_empty() {
                    ui.label(
                        RichText::new("No jobs queued.\nConfigure your format & codec on the left and click 'Add to Render Queue'.")
                            .color(SLATE_DIM)
                            .size(11.0),
                    );
                }
                for job in &state.render_queue {
                    inset_panel_frame().show(ui, |ui| {
                        ui.horizontal(|ui| {
                            ui.label(
                                RichText::new(&job.title)
                                    .strong()
                                    .color(CHALK_WHITE)
                                    .size(11.5),
                            );
                            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                                if !matches!(job.status, RenderJobStatus::Rendering { .. })
                                    && ui.small_button("✕").clicked()
                                {
                                    remove_id = Some(job.id.clone());
                                }
                            });
                        });
                        ui.label(
                            RichText::new(format!(
                                "{} • {}×{} @ {}fps • {}",
                                job.codec.label(),
                                job.width,
                                job.height,
                                job.fps,
                                job.color_space.label()
                            ))
                            .color(SILVER_MUTED)
                            .size(9.5),
                        );
                        ui.label(RichText::new(&job.output_path).color(SLATE_DIM).size(9.0));
                        ui.add_space(3.0);

                        match &job.status {
                            RenderJobStatus::Queued => {
                                pill_badge(ui, "QUEUED", TRACK_OVERLAY_CYAN, ELEVATED_CTRL);
                            }
                            RenderJobStatus::Rendering { fraction, status } => {
                                ui.add(
                                    egui::ProgressBar::new(*fraction)
                                        .show_percentage()
                                        .animate(true),
                                );
                                ui.label(
                                    RichText::new(status)
                                        .color(ELECTRIC_LIME)
                                        .size(9.5),
                                );
                            }
                            RenderJobStatus::Completed { verified_bytes } => {
                                pill_badge(
                                    ui,
                                    &format!(
                                        "✓ VALIDATED ({:.2} MB)",
                                        *verified_bytes as f64 / (1024.0 * 1024.0)
                                    ),
                                    TRACK_AUDIO_EMERALD,
                                    ELEVATED_CTRL,
                                );
                            }
                            RenderJobStatus::Failed { error } => {
                                ui.label(RichText::new(error).color(ERROR_CRIMSON).size(9.5));
                                if ui.small_button("↺ Retry").clicked() {
                                    retry_id = Some(job.id.clone());
                                }
                            }
                            RenderJobStatus::Cancelled => {
                                pill_badge(ui, "CANCELLED", PRO_CRIMSON, ELEVATED_CTRL);
                                if ui.small_button("↺ Re-Queue").clicked() {
                                    retry_id = Some(job.id.clone());
                                }
                            }
                        }
                    });
                    ui.add_space(4.0);
                }
            });

        if let Some(id) = remove_id {
            state.render_queue.retain(|j| j.id != id);
        }
        if let Some(id) = retry_id {
            if let Some(j) = state.render_queue.iter_mut().find(|x| x.id == id) {
                j.status = RenderJobStatus::Queued;
            }
        }

        ui.add_space(6.0);
        ui.horizontal(|ui| {
            let has_queued = state
                .render_queue
                .iter()
                .any(|j| matches!(j.status, RenderJobStatus::Queued));
            let is_rendering = state
                .render_queue
                .iter()
                .any(|j| matches!(j.status, RenderJobStatus::Rendering { .. }));

            if ui
                .add_enabled(
                    has_queued && !is_rendering,
                    egui::Button::new(
                        RichText::new("▶ Render All")
                            .strong()
                            .color(ON_LIME)
                            .size(12.0),
                    )
                    .fill(ELECTRIC_LIME),
                )
                .clicked()
            {
                state.start_next_queued_render(ffmpeg);
            }
            if is_rendering
                && ui
                    .add(
                        egui::Button::new(RichText::new("■ Cancel Render").color(CHALK_WHITE))
                            .fill(PRO_CRIMSON),
                    )
                    .clicked()
            {
                ffmpeg.cancel_export();
            }
        });
    });
}

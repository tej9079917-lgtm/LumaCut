use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::theme::{apply_lumacut_theme, OBSIDIAN_BG};
use crate::ui_panels::{
    render_center_preview_card, render_export_modal, render_left_library_card,
    render_right_inspector_card, render_settings_modal, render_top_header,
    render_welcome_hub_modal,
};
use crate::ui_timeline::render_bottom_timeline_card;
use eframe::egui::{self, Key};
use eframe::glow;
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};
use std::time::Duration;

pub struct LumaCutApp {
    state: LumaCutState,
    ffmpeg: FfmpegService,
    mpv: Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_error: Option<String>,
}

impl LumaCutApp {
    pub fn new(cc: &eframe::CreationContext<'_>) -> Self {
        apply_lumacut_theme(&cc.egui_ctx);

        let state = LumaCutState::new();
        let ffmpeg = FfmpegService::new();

        let (mpv_player, mpv_error) = match MpvGpuPlayer::initialize(
            cc.egui_ctx.clone(),
            state.settings.hw_accel_profile,
        ) {
            Ok(player) => (Some(player), None),
            Err(err) => (None, Some(err)),
        };

        Self {
            state,
            ffmpeg,
            mpv: Arc::new(Mutex::new(mpv_player)),
            mpv_error,
        }
    }

    fn handle_shortcuts(&mut self, ctx: &egui::Context) {
        if ctx.wants_keyboard_input() {
            return;
        }
        let mut toggle_play = false;
        let mut split = false;
        let mut undo = false;
        let mut redo = false;
        let mut dup = false;
        let mut del = false;
        let mut step_delta_ms: i64 = 0;

        ctx.input(|i| {
            let ctrl = i.modifiers.ctrl || i.modifiers.command;
            if i.key_pressed(Key::Space) {
                toggle_play = true;
            }
            if !ctrl && i.key_pressed(Key::S) {
                split = true;
            }
            if ctrl && i.key_pressed(Key::Z) {
                undo = true;
            }
            if ctrl && i.key_pressed(Key::Y) {
                redo = true;
            }
            if ctrl && i.key_pressed(Key::D) {
                dup = true;
            }
            if i.key_pressed(Key::Delete) || i.key_pressed(Key::Backspace) {
                del = true;
            }
            if i.key_pressed(Key::ArrowLeft) {
                step_delta_ms = -33;
            }
            if i.key_pressed(Key::ArrowRight) {
                step_delta_ms = 33;
            }
            if i.key_pressed(Key::J) {
                step_delta_ms = -1000;
            }
            if i.key_pressed(Key::K) {
                toggle_play = true;
            }
            if i.key_pressed(Key::L) {
                step_delta_ms = 1000;
            }
        });

        if toggle_play {
            if let Ok(mut g) = self.mpv.lock() {
                self.state.toggle_play_pause(g.as_mut());
            }
        }
        if split {
            self.state.split_at_playhead();
        }
        if undo {
            self.state.undo();
        }
        if redo {
            self.state.redo();
        }
        if dup {
            self.state.duplicate_selected();
        }
        if del {
            self.state.delete_selected();
        }
        if step_delta_ms != 0 {
            let total_ms = self.state.project.active_seq().total_duration_ms();
            let next = (self.state.playhead_ms as i64 + step_delta_ms)
                .clamp(0, total_ms as i64) as u64;
            if let Ok(mut g) = self.mpv.lock() {
                self.state.scrub_to(next, false, g.as_mut());
            }
        }
    }
}

impl eframe::App for LumaCutApp {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        // 1. Drain background FFmpeg probe / 4K proxy / export events
        let events = self.ffmpeg.poll_events();
        if !events.is_empty() {
            self.state.handle_background_events(events, &self.ffmpeg);
        }

        // 2. Global keyboard shortcuts (Space, S, Ctrl+Z/Y/D, J/K/L, Arrows, Del)
        self.handle_shortcuts(ctx);

        // 3. Synchronize timeline playhead with libmpv's hardware audio/video clock & sample telemetry
        let mut mpv_source: Option<String> = None;
        let mut mpv_telemetry: Option<MpvTelemetry> = None;
        if let Ok(mut guard) = self.mpv.lock() {
            self.state.tick_playback(guard.as_mut());
            if let Some(ref mut player) = *guard {
                player.refresh_telemetry();
                mpv_source = Some(player.source_label.clone());
                mpv_telemetry = Some(player.telemetry.clone());
            }
        }

        // Keep UI smoothly ticking during playback or active background jobs
        if self.state.is_playing || !self.state.proxy_generating.is_empty() {
            ctx.request_repaint_after(Duration::from_millis(16));
        }

        let ffmpeg_label = self.ffmpeg.paths.label.clone();

        // 4. Top Studio Header Bar
        egui::TopBottomPanel::top("lumacut_top_header")
            .frame(egui::Frame::new().fill(OBSIDIAN_BG))
            .show(ctx, |ui| {
                render_top_header(
                    ui,
                    &mut self.state,
                    mpv_source.as_deref(),
                    mpv_telemetry.as_ref(),
                    &ffmpeg_label,
                );
            });

        // 5. Bottom Resizable Multi-Track Timeline & Keyframe Curve Card
        egui::TopBottomPanel::bottom("lumacut_bottom_timeline")
            .resizable(true)
            .default_height(285.0)
            .min_height(190.0)
            .max_height(460.0)
            .frame(
                egui::Frame::new()
                    .fill(OBSIDIAN_BG)
                    .inner_margin(egui::Margin::symmetric(6, 4)),
            )
            .show(ctx, |ui| {
                render_bottom_timeline_card(ui, &mut self.state, &self.mpv);
            });

        // 6. Left Resizable Media Bin / Transitions (50) / Effects (60) Card
        egui::SidePanel::left("lumacut_left_library")
            .resizable(true)
            .default_width(305.0)
            .min_width(240.0)
            .max_width(440.0)
            .frame(
                egui::Frame::new()
                    .fill(OBSIDIAN_BG)
                    .inner_margin(egui::Margin::symmetric(6, 4)),
            )
            .show(ctx, |ui| {
                render_left_library_card(ui, &mut self.state, &self.ffmpeg);
            });

        // 7. Right Resizable Inspector Card (Clip, Brand & Outro, FX & Color, Audio Pro, AI Keys)
        egui::SidePanel::right("lumacut_right_inspector")
            .resizable(true)
            .default_width(310.0)
            .min_width(245.0)
            .max_width(440.0)
            .frame(
                egui::Frame::new()
                    .fill(OBSIDIAN_BG)
                    .inner_margin(egui::Margin::symmetric(6, 4)),
            )
            .show(ctx, |ui| {
                render_right_inspector_card(ui, &mut self.state);
            });

        // 8. Center Dead-Centered GPU libmpv Video Preview Stage
        egui::CentralPanel::default()
            .frame(
                egui::Frame::new()
                    .fill(OBSIDIAN_BG)
                    .inner_margin(egui::Margin::symmetric(2, 4)),
            )
            .show(ctx, |ui| {
                render_center_preview_card(
                    ui,
                    &mut self.state,
                    &self.mpv,
                    mpv_telemetry.as_ref(),
                    self.mpv_error.as_deref(),
                );
            });

        // 9. Modals (Welcome Hub, Export & Presets, Engine Settings)
        render_welcome_hub_modal(ctx, &mut self.state);
        render_export_modal(ctx, &mut self.state, &self.ffmpeg);
        render_settings_modal(ctx, &mut self.state, &self.mpv);
    }

    fn on_exit(&mut self, gl: Option<&glow::Context>) {
        self.ffmpeg.cancel_export();
        if let Ok(mut guard) = self.mpv.lock() {
            if let Some(mut player) = guard.take() {
                player.destroy(gl);
            }
        }
    }
}

use crate::editor_state::LumaCutState;
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{ActiveWorkspace, EditTool, RenderJobStatus};
use crate::theme::{apply_lumacut_theme, GRAPHITE_CANVAS};
use crate::ui_audio_deliver::{render_audio_workspace, render_deliver_workspace};
use crate::ui_edit_panels::render_edit_workspace;
use crate::ui_media_cut::{render_cut_workspace, render_media_workspace};
use crate::ui_panels::{
    render_ai_assistant_drawer, render_bottom_workspace_dock, render_settings_modal,
    render_top_header,
};
use crate::ui_vfx_color::{render_color_workspace, render_vfx_workspace};
use crate::ui_welcome::{render_shortcuts_modal, render_welcome_hub_screen};
use eframe::egui::{self, Key};
use eframe::glow;
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

pub struct LumaCutApp {
    state: LumaCutState,
    ffmpeg: FfmpegService,
    mpv: Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_error: Option<String>,
    last_frame_start: Instant,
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
            last_frame_start: Instant::now(),
        }
    }

    fn handle_shortcuts(&mut self, ctx: &egui::Context) {
        if self.state.show_welcome_hub || ctx.wants_keyboard_input() {
            return;
        }
        let mut toggle_play = false;
        let mut split = false;
        let mut undo = false;
        let mut redo = false;
        let mut dup = false;
        let mut del = false;
        let mut split_all = false;
        let mut ripple_trim_in = false;
        let mut ripple_trim_out = false;
        let mut mark_in = false;
        let mut mark_out = false;
        let mut tool_switch: Option<EditTool> = None;
        let mut workspace_switch: Option<ActiveWorkspace> = None;
        let mut step_delta_ms: i64 = 0;

        ctx.input(|i| {
            let ctrl = i.modifiers.ctrl || i.modifiers.command;
            let alt = i.modifiers.alt;
            let shift = i.modifiers.shift;
            if alt && !ctrl {
                if i.key_pressed(Key::Num1) {
                    workspace_switch = Some(ActiveWorkspace::Media);
                } else if i.key_pressed(Key::Num2) {
                    workspace_switch = Some(ActiveWorkspace::Cut);
                } else if i.key_pressed(Key::Num3) {
                    workspace_switch = Some(ActiveWorkspace::Edit);
                } else if i.key_pressed(Key::Num4) {
                    workspace_switch = Some(ActiveWorkspace::Vfx);
                } else if i.key_pressed(Key::Num5) {
                    workspace_switch = Some(ActiveWorkspace::Color);
                } else if i.key_pressed(Key::Num6) {
                    workspace_switch = Some(ActiveWorkspace::Audio);
                } else if i.key_pressed(Key::Num7) {
                    workspace_switch = Some(ActiveWorkspace::Deliver);
                }
            } else if shift && !ctrl && !alt {
                if i.key_pressed(Key::Num2) {
                    workspace_switch = Some(ActiveWorkspace::Media);
                } else if i.key_pressed(Key::Num3) {
                    workspace_switch = Some(ActiveWorkspace::Cut);
                } else if i.key_pressed(Key::Num4) {
                    workspace_switch = Some(ActiveWorkspace::Edit);
                } else if i.key_pressed(Key::Num5) {
                    workspace_switch = Some(ActiveWorkspace::Vfx);
                } else if i.key_pressed(Key::Num6) {
                    workspace_switch = Some(ActiveWorkspace::Color);
                } else if i.key_pressed(Key::Num7) {
                    workspace_switch = Some(ActiveWorkspace::Audio);
                } else if i.key_pressed(Key::Num8) {
                    workspace_switch = Some(ActiveWorkspace::Deliver);
                }
            }
            if i.key_pressed(Key::Space) {
                toggle_play = true;
            }
            if !ctrl && i.key_pressed(Key::A) {
                tool_switch = Some(EditTool::Select);
            }
            if !ctrl && i.key_pressed(Key::T) {
                tool_switch = Some(EditTool::Trim);
            }
            if !ctrl && i.key_pressed(Key::B) {
                tool_switch = Some(EditTool::Blade);
            }
            if !ctrl && i.key_pressed(Key::R) {
                tool_switch = Some(EditTool::Range);
            }
            if !ctrl && !alt && i.key_pressed(Key::S) {
                if shift {
                    split_all = true;
                } else {
                    split = true;
                }
            }
            if !ctrl && !alt && !shift && i.key_pressed(Key::Q) {
                ripple_trim_in = true;
            }
            if !ctrl && !alt && !shift && i.key_pressed(Key::W) {
                ripple_trim_out = true;
            }
            if !ctrl && i.key_pressed(Key::I) {
                mark_in = true;
            }
            if !ctrl && i.key_pressed(Key::O) {
                mark_out = true;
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

        if let Some(ws) = workspace_switch {
            self.state.active_workspace = ws;
            self.state.show_welcome_hub = false;
            self.state.status_banner = format!("Workspace: {}", ws.label());
        }
        if let Some(tool) = tool_switch {
            self.state.active_tool = tool;
            self.state.status_banner = format!("Tool: {}", tool.label());
        }
        if toggle_play {
            if let Ok(mut g) = self.mpv.lock() {
                self.state.toggle_play_pause(g.as_mut());
            }
        }
        if split {
            self.state.split_at_playhead();
        }
        if split_all {
            self.state.split_all_tracks_at_playhead();
        }
        if ripple_trim_in {
            self.state.ripple_trim_v1_to_playhead(true);
        }
        if ripple_trim_out {
            self.state.ripple_trim_v1_to_playhead(false);
        }
        if mark_in {
            let ph = self.state.playhead_ms;
            self.state.project.active_seq_mut().in_point_ms = Some(ph);
        }
        if mark_out {
            let ph = self.state.playhead_ms;
            self.state.project.active_seq_mut().out_point_ms = Some(ph);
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
        // 1. Drain background FFmpeg probe / proxy / scene / loudness / AI / render queue events
        let events = self.ffmpeg.poll_events();
        if !events.is_empty() {
            self.state.handle_background_events(events, &self.ffmpeg);
        }

        // 2. Periodic 45-second crash-recovery autosave
        self.state.tick_autosave();

        // 3. Global NLE shortcuts (Space, A/T/B/R, S, I/O, J/K/L, Arrows, Ctrl+Z/Y/D, Del)
        self.handle_shortcuts(ctx);

        // 4. Synchronize timeline playhead with libmpv's hardware audio/video clock & sample telemetry
        let now = Instant::now();
        let ui_frame_ms = now.duration_since(self.last_frame_start).as_secs_f64() * 1000.0;
        self.last_frame_start = now;

        let mut mpv_source: Option<String> = None;
        let mut mpv_telemetry: Option<MpvTelemetry> = None;
        let mut auto_proxy_to_queue: Option<String> = None;
        let ffmpeg_available = self.ffmpeg.paths.available;
        if let Ok(mut guard) = self.mpv.lock() {
            self.state.tick_playback(guard.as_mut());
            if let Some(ref mut player) = *guard {
                player.record_ui_frame_ms(ui_frame_ms);
                if let Some(recent_drops) = player.refresh_telemetry() {
                    auto_proxy_to_queue = self.state.update_playback_governor(
                        player,
                        recent_drops,
                        ffmpeg_available,
                    );
                }
                mpv_source = Some(player.source_label.clone());
                mpv_telemetry = Some(player.telemetry.clone());
            }
        }
        if let Some(src_path) = auto_proxy_to_queue {
            self.ffmpeg.generate_proxy_720p_async(src_path);
        }

        let any_rendering = self
            .state
            .render_queue
            .iter()
            .any(|j| matches!(j.status, RenderJobStatus::Rendering { .. }));
        if self.state.is_playing
            || !self.state.proxy_generating.is_empty()
            || self.state.ai_busy
            || self.state.ai_sub_busy
            || any_rendering
            || self.state.offline_models.any_downloading()
            || self.state.ai_key_test_busy
            || self.state.ai_models_fetching
        {
            // 40ms fallback UI clock while libmpv's wakeup callback drives native video frame repaints
            ctx.request_repaint_after(Duration::from_millis(40));
        }

        // 4b. Full-screen Welcome Back Project Hub (opens on launch or via Projects button)
        if self.state.show_welcome_hub {
            render_welcome_hub_screen(ctx, &mut self.state, &self.ffmpeg);
            render_settings_modal(ctx, &mut self.state, &self.mpv, &self.ffmpeg);
            render_shortcuts_modal(ctx, &mut self.state);
            return;
        }

        let ffmpeg_label = self.ffmpeg.paths.label.clone();

        // 5. Persistent Top Chrome Bar
        egui::TopBottomPanel::top("lumacut_top_header")
            .frame(egui::Frame::new().fill(GRAPHITE_CANVAS))
            .show(ctx, |ui| {
                render_top_header(
                    ui,
                    &mut self.state,
                    mpv_source.as_deref(),
                    mpv_telemetry.as_ref(),
                    &ffmpeg_label,
                );
            });

        // 6. Persistent Bottom 7-Workspace Navigation Dock (Media | Cut | Edit | VFX | Color | Audio | Deliver)
        egui::TopBottomPanel::bottom("lumacut_bottom_workspace_dock")
            .resizable(false)
            .frame(egui::Frame::new().fill(GRAPHITE_CANVAS))
            .show(ctx, |ui| {
                render_bottom_workspace_dock(ui, &mut self.state);
            });

        // 7. Optional Slide-Over LumaCut AI Creative Assistant Drawer (accessible from any workspace)
        // On laptop / standard screens (< 1520dp), keep right-side AI Studio and Edit Inspector mutually
        // exclusive so the central GPU video monitor always preserves generous viewing space.
        let viewport_w = ctx.screen_rect().width();
        if viewport_w < 1520.0 && self.state.show_ai_drawer && self.state.show_inspector {
            self.state.show_inspector = false;
        }
        if self.state.show_ai_drawer {
            egui::SidePanel::right("lumacut_ai_assistant_drawer")
                .resizable(true)
                .default_width(340.0)
                .min_width(290.0)
                .max_width(480.0)
                .frame(
                    egui::Frame::new()
                        .fill(GRAPHITE_CANVAS)
                        .inner_margin(egui::Margin::symmetric(5, 4)),
                )
                .show(ctx, |ui| {
                    render_ai_assistant_drawer(ui, &mut self.state, &self.ffmpeg);
                });
        }

        // 8. Route Active Workspace without losing project or timeline state
        match self.state.active_workspace {
            ActiveWorkspace::Media => render_media_workspace(
                ctx,
                &mut self.state,
                &self.ffmpeg,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Cut => render_cut_workspace(
                ctx,
                &mut self.state,
                &self.ffmpeg,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Edit => render_edit_workspace(
                ctx,
                &mut self.state,
                &self.ffmpeg,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Vfx => render_vfx_workspace(
                ctx,
                &mut self.state,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Color => render_color_workspace(
                ctx,
                &mut self.state,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Audio => render_audio_workspace(
                ctx,
                &mut self.state,
                &self.ffmpeg,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
            ActiveWorkspace::Deliver => render_deliver_workspace(
                ctx,
                &mut self.state,
                &self.ffmpeg,
                &self.mpv,
                mpv_telemetry.as_ref(),
                self.mpv_error.as_deref(),
            ),
        }

        // 9. Global Modals (Hardware/AI/Offline Models Settings & Keyboard Shortcuts)
        render_settings_modal(ctx, &mut self.state, &self.mpv, &self.ffmpeg);
        render_shortcuts_modal(ctx, &mut self.state);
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

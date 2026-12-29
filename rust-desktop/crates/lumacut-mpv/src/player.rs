use crate::ffi::{
    MpvHandle, MpvOpenglFbo, MpvOpenglInitParams, MpvRenderContext, MpvRenderParam, MpvVtable,
    MPV_FORMAT_DOUBLE, MPV_FORMAT_FLAG, MPV_RENDER_PARAM_API_TYPE,
    MPV_RENDER_PARAM_BLOCK_FOR_TARGET_TIME, MPV_RENDER_PARAM_FLIP_Y, MPV_RENDER_PARAM_INVALID,
    MPV_RENDER_PARAM_OPENGL_FBO, MPV_RENDER_PARAM_OPENGL_INIT_PARAMS, MPV_RENDER_UPDATE_FRAME,
};
use crate::gl_bridge::{mpv_gl_get_proc_address, GlProcLoader, OffscreenFbo};
use eframe::egui;
use eframe::glow::{self, HasContext};
use serde::{Deserialize, Serialize};
use std::ffi::{c_double, c_int, c_void, CString};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::time::Instant;

/// Windows GPU hardware video decoding priority profile.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum HwAccelProfile {
    /// Automatic GPU copy-back (`d3d11va-copy` -> `dxva2-copy` -> `vulkan-copy`) tuned for smooth OpenGL interop.
    Direct3D11Priority,
    /// Vulkan copy-back first, cascading through Direct3D 11 copy-back and zero-copy fallbacks.
    VulkanPriority,
    /// Strict zero-copy Direct3D 11 -> Vulkan interop (opt-in for drivers with native GL interop).
    ZeroCopyD3d11,
    /// Multi-threaded CPU software decoding (diagnostic fallback for broken GPU drivers).
    SoftwareCpu,
}

impl Default for HwAccelProfile {
    fn default() -> Self {
        Self::Direct3D11Priority
    }
}

impl HwAccelProfile {
    pub const ALL: [HwAccelProfile; 4] = [
        HwAccelProfile::Direct3D11Priority,
        HwAccelProfile::VulkanPriority,
        HwAccelProfile::ZeroCopyD3d11,
        HwAccelProfile::SoftwareCpu,
    ];

    pub fn label(self) -> &'static str {
        match self {
            HwAccelProfile::Direct3D11Priority => "GPU Copy-Back (Recommended)",
            HwAccelProfile::VulkanPriority => "Vulkan Copy-Back -> D3D11",
            HwAccelProfile::ZeroCopyD3d11 => "Zero-Copy D3D11 -> Vulkan (Experimental)",
            HwAccelProfile::SoftwareCpu => "Software CPU Only",
        }
    }

    /// Returns the exact libmpv `hwdec` cascade list tuned for Windows OpenGL (`egui_glow`) hosts.
    /// Defaults to GPU copy-back + PBO uploads to avoid stalling WGL drivers without ANGLE.
    pub fn mpv_hwdec_string(self) -> &'static str {
        #[cfg(windows)]
        {
            match self {
                HwAccelProfile::Direct3D11Priority => {
                    "d3d11va-copy,dxva2-copy,vulkan-copy,auto-copy-safe,auto-safe"
                }
                HwAccelProfile::VulkanPriority => {
                    "vulkan-copy,d3d11va-copy,dxva2-copy,vulkan,d3d11va,auto-safe"
                }
                HwAccelProfile::ZeroCopyD3d11 => {
                    "d3d11va,vulkan,d3d11va-copy,vulkan-copy,dxva2-copy,auto-safe"
                }
                HwAccelProfile::SoftwareCpu => "no",
            }
        }
        #[cfg(not(windows))]
        {
            match self {
                HwAccelProfile::Direct3D11Priority => "auto-copy-safe,auto-safe",
                HwAccelProfile::VulkanPriority => "vulkan-copy,vulkan,auto-safe",
                HwAccelProfile::ZeroCopyD3d11 => "auto-safe",
                HwAccelProfile::SoftwareCpu => "no",
            }
        }
    }
}

/// Real-time hardware decoder & frame-timing diagnostics sampled non-blockingly from `libmpv`.
#[derive(Debug, Clone)]
pub struct MpvTelemetry {
    pub active_hwdec: String,
    pub estimated_fps: f64,
    pub video_bitrate_mbps: f64,
    pub dropped_frames: i64,
    pub recent_drops: i64,
    pub ui_frame_ms: f64,
    pub render_ms: f64,
    pub preview_scale: f32,
    pub fx_light_mode: bool,
    pub using_proxy: bool,
}

impl Default for MpvTelemetry {
    fn default() -> Self {
        Self {
            active_hwdec: String::new(),
            estimated_fps: 0.0,
            video_bitrate_mbps: 0.0,
            dropped_frames: 0,
            recent_drops: 0,
            ui_frame_ms: 0.0,
            render_ms: 0.0,
            preview_scale: 1.0,
            fx_light_mode: false,
            using_proxy: false,
        }
    }
}

impl MpvTelemetry {
    pub fn short_badge(&self) -> String {
        let dec = match self.active_hwdec.as_str() {
            "" => return "GPU Ready".to_string(),
            "no" => "CPU".to_string(),
            other => other.to_ascii_uppercase(),
        };
        if self.estimated_fps > 0.5 {
            format!(
                "{dec} • {:.1} fps • {} drops",
                self.estimated_fps,
                self.dropped_frames.max(0)
            )
        } else {
            format!("GPU {dec}")
        }
    }

    /// Compact live frame-timing pill for the studio header & monitor bar.
    pub fn timing_badge(&self) -> String {
        let dec = match self.active_hwdec.as_str() {
            "" => return "GPU Ready".to_string(),
            "no" => "CPU".to_string(),
            other => other.to_ascii_uppercase(),
        };
        let mut parts = Vec::<String>::with_capacity(5);
        parts.push(dec);
        if self.estimated_fps > 0.5 {
            parts.push(format!("{:.0} fps", self.estimated_fps));
        }
        if self.render_ms > 0.05 {
            parts.push(format!("{:.1}ms", self.render_ms));
        }
        if self.dropped_frames > 0 {
            parts.push(format!("{} drop", self.dropped_frames));
        }
        let scale_pct = (self.preview_scale.clamp(0.5, 1.0) * 100.0).round() as u32;
        if scale_pct < 100 {
            parts.push(format!("{scale_pct}%"));
        }
        if self.using_proxy {
            parts.push("PXY".to_string());
        }
        if self.fx_light_mode {
            parts.push("LiteFX".to_string());
        }
        parts.join(" • ")
    }

    pub fn tooltip_summary(
        &self,
        source_dll: &str,
        profile_label: &str,
        ffmpeg_label: &str,
    ) -> String {
        let scale_pct = (self.preview_scale.clamp(0.5, 1.0) * 100.0).round() as u32;
        format!(
            "DLL: {source_dll}\nProfile: {profile_label}\nDecoder: {}\nFPS: {:.1}  |  Bitrate: {:.1} Mbps\nRender pass: {:.2} ms  |  UI frame: {:.1} ms\nDropped frames: {} (recent: {})\nPreview scale: {scale_pct}%  |  Proxy: {}  |  FX: {}\nFFmpeg: {ffmpeg_label}",
            if self.active_hwdec.is_empty() { "standby" } else { &self.active_hwdec },
            self.estimated_fps,
            self.video_bitrate_mbps,
            self.render_ms,
            self.ui_frame_ms,
            self.dropped_frames.max(0),
            self.recent_drops.max(0),
            if self.using_proxy { "720p Active" } else { "Master" },
            if self.fx_light_mode { "Light (Playing)" } else { "Full (WYSIWYG)" },
        )
    }
}

/// Live visual parameters synchronized to `libmpv` whenever the active clip or playhead changes.
#[derive(Debug, Clone, PartialEq)]
pub struct MpvVisualParams {
    pub speed: f32,
    pub muted: bool,
    pub volume_pct: f32,
    pub rotation_deg: i32,
    pub brightness: i32, // -100..100
    pub contrast: i32,   // -100..100
    pub saturation: i32, // -100..100
    pub vf_chain: String,
}

impl Default for MpvVisualParams {
    fn default() -> Self {
        Self {
            speed: 1.0,
            muted: false,
            volume_pct: 100.0,
            rotation_deg: 0,
            brightness: 0,
            contrast: 0,
            saturation: 0,
            vf_chain: String::new(),
        }
    }
}

struct WakeupContext {
    needs_redraw: Arc<AtomicBool>,
    egui_ctx: egui::Context,
}

unsafe extern "C" fn mpv_render_wakeup_cb(ctx: *mut c_void) {
    if ctx.is_null() {
        return;
    }
    let wake = &*(ctx as *const WakeupContext);
    wake.needs_redraw.store(true, Ordering::Release);
    wake.egui_ctx.request_repaint();
}

/// Embedded hardware-accelerated `libmpv` GPU playback engine linked directly to `eframe`/`egui_glow`.
/// Supports Windows Direct3D 11 (`d3d11va`) & Vulkan hardware decoding, high-bitrate 256MiB demuxing,
/// frame-paced `mpv_render_context_update()` rendering into an isolated OpenGL FBO, and live telemetry.
pub struct MpvGpuPlayer {
    vtable: MpvVtable,
    handle: *mut MpvHandle,
    render_ctx: *mut MpvRenderContext,
    _gl_loader: Box<GlProcLoader>,
    _wakeup: Box<WakeupContext>,
    needs_redraw: Arc<AtomicBool>,
    fbo: Option<OffscreenFbo>,
    pub loaded_path: Option<String>,
    pub is_paused: bool,
    pub source_label: String,
    pub hw_profile: HwAccelProfile,
    pub telemetry: MpvTelemetry,
    last_visuals: MpvVisualParams,
    last_telemetry_poll: Instant,
    last_dropped_frames: i64,
    preview_scale: f32,
    pending_start_seek: Option<f64>,
    load_wall: Instant,
    destroyed: bool,
}

// SAFETY: MpvGpuPlayer is always held behind a Mutex; libmpv property APIs are thread-safe
// and OpenGL rendering executes strictly on the host GL thread inside egui_glow::CallbackFn.
unsafe impl Send for MpvGpuPlayer {}

impl MpvGpuPlayer {
    pub fn initialize(egui_ctx: egui::Context, hw_profile: HwAccelProfile) -> Result<Self, String> {
        let (vtable, source_label) = MpvVtable::load()?;
        let handle = unsafe { (vtable.create)() };
        if handle.is_null() {
            return Err("mpv_create() returned null".to_string());
        }

        let set_opt = |k: &str, v: &str| {
            if let (Ok(ck), Ok(cv)) = (CString::new(k), CString::new(v)) {
                unsafe {
                    (vtable.set_option_string)(handle, ck.as_ptr(), cv.as_ptr());
                }
            }
        };

        // Core embedded render mode + Windows GPU copy-back cascade tuned for OpenGL interop
        set_opt("vo", "libmpv");
        set_opt("hwdec", hw_profile.mpv_hwdec_string());
        set_opt("hwdec-codecs", "all");
        let use_dr = matches!(hw_profile, HwAccelProfile::ZeroCopyD3d11);
        set_opt("vd-lavc-dr", if use_dr { "yes" } else { "no" });
        set_opt("opengl-pbo", "yes");

        // Smooth frame pacing, non-stalling drop recovery & multi-threaded fallback
        set_opt("keep-open", "yes");
        set_opt("idle", "yes");
        set_opt("hr-seek", "yes");
        set_opt("hr-seek-framedrop", "yes");
        set_opt("framedrop", "decoder+vo");
        set_opt("video-latency-hacks", "yes");
        set_opt("vd-lavc-threads", "0");
        set_opt("video-sync", "audio");
        set_opt("audio-buffer", "0.15");
        set_opt("opengl-waitvsync", "no");
        set_opt("cache", "yes");
        set_opt("demuxer-max-bytes", "192MiB");
        set_opt("demuxer-max-back-bytes", "48MiB");
        set_opt("demuxer-readahead-secs", "3");

        // Clean headless embedding (no mpv OSD or key hijack)
        set_opt("osd-level", "0");
        set_opt("input-default-bindings", "no");
        set_opt("input-vo-keyboard", "no");
        set_opt("audio-client-name", "LumaCut Studio");
        set_opt("pause", "yes");

        let init_rc = unsafe { (vtable.initialize)(handle) };
        if init_rc < 0 {
            unsafe { (vtable.terminate_destroy)(handle) };
            return Err(format!("mpv_initialize() failed with code {init_rc}"));
        }

        let mut gl_loader = Box::new(GlProcLoader::new());
        let mut gl_init = MpvOpenglInitParams {
            get_proc_address: mpv_gl_get_proc_address,
            get_proc_address_ctx: (&mut *gl_loader as *mut GlProcLoader) as *mut c_void,
        };
        let api_type = CString::new("opengl").expect("static string");
        let mut params = [
            MpvRenderParam {
                param_type: MPV_RENDER_PARAM_API_TYPE,
                data: api_type.as_ptr() as *mut c_void,
            },
            MpvRenderParam {
                param_type: MPV_RENDER_PARAM_OPENGL_INIT_PARAMS,
                data: (&mut gl_init as *mut MpvOpenglInitParams) as *mut c_void,
            },
            MpvRenderParam {
                param_type: MPV_RENDER_PARAM_INVALID,
                data: std::ptr::null_mut(),
            },
        ];

        let mut render_ctx: *mut MpvRenderContext = std::ptr::null_mut();
        let gl_rc = unsafe {
            (vtable.render_context_create)(&mut render_ctx, handle, params.as_mut_ptr())
        };
        if gl_rc < 0 || render_ctx.is_null() {
            unsafe { (vtable.terminate_destroy)(handle) };
            return Err(format!("mpv_render_context_create(opengl) failed with code {gl_rc}"));
        }

        let needs_redraw = Arc::new(AtomicBool::new(true));
        let mut wakeup = Box::new(WakeupContext {
            needs_redraw: needs_redraw.clone(),
            egui_ctx,
        });
        unsafe {
            (vtable.render_context_set_update_callback)(
                render_ctx,
                Some(mpv_render_wakeup_cb),
                (&mut *wakeup as *mut WakeupContext) as *mut c_void,
            );
        }

        Ok(Self {
            vtable,
            handle,
            render_ctx,
            _gl_loader: gl_loader,
            _wakeup: wakeup,
            needs_redraw,
            fbo: None,
            loaded_path: None,
            is_paused: true,
            source_label,
            hw_profile,
            telemetry: MpvTelemetry::default(),
            last_visuals: MpvVisualParams::default(),
            last_telemetry_poll: Instant::now(),
            last_dropped_frames: 0,
            preview_scale: 1.0,
            pending_start_seek: None,
            load_wall: Instant::now(),
            destroyed: false,
        })
    }

    /// Switches the active Windows GPU hardware acceleration profile live at runtime.
    pub fn set_hw_accel_profile(&mut self, profile: HwAccelProfile) {
        if self.destroyed || self.hw_profile == profile {
            return;
        }
        self.hw_profile = profile;
        self.set_string_prop("hwdec", profile.mpv_hwdec_string());
        let use_dr = matches!(profile, HwAccelProfile::ZeroCopyD3d11);
        self.set_string_prop("vd-lavc-dr", if use_dr { "yes" } else { "no" });
        self.last_dropped_frames = 0;
        self.needs_redraw.store(true, Ordering::Release);
    }

    /// Updates adaptive offscreen preview FBO scale factor (`0.5..=1.0`).
    pub fn set_preview_scale(&mut self, scale: f32) {
        let clamped = scale.clamp(0.5, 1.0);
        if (self.preview_scale - clamped).abs() > 0.01 {
            self.preview_scale = clamped;
            self.telemetry.preview_scale = clamped;
            self.needs_redraw.store(true, Ordering::Release);
        }
    }

    pub fn record_ui_frame_ms(&mut self, frame_ms: f64) {
        if !frame_ms.is_finite() || frame_ms <= 0.0 {
            return;
        }
        let clamped = frame_ms.min(250.0);
        if self.telemetry.ui_frame_ms <= 0.01 {
            self.telemetry.ui_frame_ms = clamped;
        } else {
            self.telemetry.ui_frame_ms = self.telemetry.ui_frame_ms * 0.8 + clamped * 0.2;
        }
    }

    pub fn set_playback_mode_flags(&mut self, fx_light_mode: bool, using_proxy: bool) {
        self.telemetry.fx_light_mode = fx_light_mode;
        self.telemetry.using_proxy = using_proxy;
    }

    pub fn load_file(&mut self, path: &str, start_secs: f64, paused: bool) {
        if self.destroyed {
            return;
        }
        let clamped_start = start_secs.max(0.0);
        self.set_paused(paused);
        // Set libmpv's `start` option BEFORE `loadfile` so the async loader opens
        // directly at the trimmed/cut timestamp instead of restarting from 00:00.
        if clamped_start > 0.02 {
            self.set_string_prop("start", &format!("{clamped_start:.3}"));
            self.pending_start_seek = Some(clamped_start);
        } else {
            self.set_string_prop("start", "none");
            self.pending_start_seek = None;
        }
        let c_cmd = CString::new("loadfile").unwrap_or_default();
        let Ok(c_path) = CString::new(path) else {
            return;
        };
        let c_replace = CString::new("replace").unwrap_or_default();
        let args = [
            c_cmd.as_ptr(),
            c_path.as_ptr(),
            c_replace.as_ptr(),
            std::ptr::null(),
        ];
        // Async load prevents UI stalls when switching clips or crossing cuts.
        unsafe {
            (self.vtable.command_async)(self.handle, 0, args.as_ptr());
        }
        self.loaded_path = Some(path.to_string());
        self.load_wall = Instant::now();
        self.last_dropped_frames = 0;
        self.telemetry.dropped_frames = 0;
        self.telemetry.recent_drops = 0;
        self.needs_redraw.store(true, Ordering::Release);
    }

    /// Verifies after async `loadfile` finishes opening that libmpv actually landed at
    /// the requested cut/trim start offset (guarding against demuxers that ignore `start`).
    pub fn settle_pending_seek(&mut self, current_time_pos: Option<f64>) {
        let Some(target) = self.pending_start_seek else {
            return;
        };
        if self.load_wall.elapsed().as_millis() > 2_500 {
            self.pending_start_seek = None;
            return;
        }
        if let Some(cur) = current_time_pos {
            if (cur - target).abs() > 0.30 {
                self.seek_seconds(target, true);
            }
            self.pending_start_seek = None;
        }
    }

    pub fn stop_playback(&mut self) {
        if self.destroyed {
            return;
        }
        self.set_paused(true);
        let c_cmd = CString::new("stop").unwrap_or_default();
        let args = [c_cmd.as_ptr(), std::ptr::null()];
        unsafe {
            (self.vtable.command_async)(self.handle, 0, args.as_ptr());
        }
        self.loaded_path = None;
        self.pending_start_seek = None;
        self.last_dropped_frames = 0;
        let prev_ui_ms = self.telemetry.ui_frame_ms;
        let prev_scale = self.preview_scale;
        self.telemetry = MpvTelemetry {
            ui_frame_ms: prev_ui_ms,
            preview_scale: prev_scale,
            ..Default::default()
        };
    }

    pub fn set_paused(&mut self, paused: bool) {
        if self.destroyed || self.is_paused == paused {
            return;
        }
        self.is_paused = paused;
        self.set_flag_prop("pause", paused);
    }

    pub fn seek_seconds(&mut self, target_secs: f64, exact: bool) {
        if self.destroyed || self.loaded_path.is_none() {
            return;
        }
        let secs = target_secs.max(0.0);
        let c_cmd = CString::new("seek").unwrap_or_default();
        let c_pos = CString::new(format!("{secs:.3}")).unwrap_or_default();
        let c_mode = CString::new(if exact {
            "absolute+exact"
        } else {
            "absolute+keyframes"
        })
        .unwrap_or_default();
        let args = [
            c_cmd.as_ptr(),
            c_pos.as_ptr(),
            c_mode.as_ptr(),
            std::ptr::null(),
        ];
        unsafe {
            (self.vtable.command_async)(self.handle, 0, args.as_ptr());
        }
        self.needs_redraw.store(true, Ordering::Release);
    }

    pub fn time_pos_seconds(&self) -> Option<f64> {
        if self.destroyed || self.loaded_path.is_none() {
            return None;
        }
        self.vtable
            .get_double(self.handle, "time-pos")
            .filter(|v| *v >= 0.0)
    }

    /// Samples active hardware decoder, live FPS, bitrate, and dropped frames at ~4 Hz.
    /// Returns `Some(recent_drops)` when a fresh sample window completed.
    pub fn refresh_telemetry(&mut self) -> Option<i64> {
        if self.destroyed || self.loaded_path.is_none() {
            return None;
        }
        if self.last_telemetry_poll.elapsed().as_millis() < 250 {
            return None;
        }
        self.last_telemetry_poll = Instant::now();
        self.telemetry.active_hwdec = self
            .vtable
            .get_string(self.handle, "hwdec-current")
            .unwrap_or_else(|| "no".to_string());
        self.telemetry.estimated_fps = self
            .vtable
            .get_double(self.handle, "estimated-vf-fps")
            .unwrap_or(0.0);
        let bps = self
            .vtable
            .get_double(self.handle, "video-bitrate")
            .unwrap_or(0.0);
        self.telemetry.video_bitrate_mbps = (bps / 1_000_000.0).max(0.0);
        let drops = self
            .vtable
            .get_i64(self.handle, "frame-drop-count")
            .unwrap_or(0)
            .max(0);
        let recent = (drops - self.last_dropped_frames).max(0);
        self.last_dropped_frames = drops;
        self.telemetry.dropped_frames = drops;
        self.telemetry.recent_drops = recent;
        self.telemetry.preview_scale = self.preview_scale;
        Some(recent)
    }

    pub fn apply_visuals(&mut self, next: MpvVisualParams) {
        if self.destroyed || next == self.last_visuals {
            return;
        }
        if (next.speed - self.last_visuals.speed).abs() > 0.005 {
            self.set_double_prop("speed", next.speed.clamp(0.25, 4.0) as f64);
        }
        if next.muted != self.last_visuals.muted {
            self.set_flag_prop("mute", next.muted);
        }
        if (next.volume_pct - self.last_visuals.volume_pct).abs() > 0.5 {
            self.set_double_prop("volume", next.volume_pct.clamp(0.0, 150.0) as f64);
        }
        if next.rotation_deg != self.last_visuals.rotation_deg {
            let norm_rot = ((next.rotation_deg % 360) + 360) % 360;
            self.set_string_prop("video-rotate", &norm_rot.to_string());
        }
        if next.brightness != self.last_visuals.brightness {
            self.set_double_prop("brightness", next.brightness.clamp(-100, 100) as f64);
        }
        if next.contrast != self.last_visuals.contrast {
            self.set_double_prop("contrast", next.contrast.clamp(-100, 100) as f64);
        }
        if next.saturation != self.last_visuals.saturation {
            self.set_double_prop("saturation", next.saturation.clamp(-100, 100) as f64);
        }
        if next.vf_chain != self.last_visuals.vf_chain {
            self.set_string_prop("vf", &next.vf_chain);
        }
        self.last_visuals = next;
        self.needs_redraw.store(true, Ordering::Release);
    }

    fn set_double_prop(&self, key: &str, val: f64) {
        let mut d: c_double = val;
        if let Ok(ck) = CString::new(key) {
            unsafe {
                (self.vtable.set_property)(
                    self.handle,
                    ck.as_ptr(),
                    MPV_FORMAT_DOUBLE,
                    (&mut d as *mut c_double) as *mut c_void,
                );
            }
        }
    }

    fn set_flag_prop(&self, key: &str, val: bool) {
        let mut f: c_int = if val { 1 } else { 0 };
        if let Ok(ck) = CString::new(key) {
            unsafe {
                (self.vtable.set_property)(
                    self.handle,
                    ck.as_ptr(),
                    MPV_FORMAT_FLAG,
                    (&mut f as *mut c_int) as *mut c_void,
                );
            }
        }
    }

    fn set_string_prop(&self, key: &str, val: &str) {
        if let (Ok(ck), Ok(cv)) = (CString::new(key), CString::new(val)) {
            unsafe {
                (self.vtable.set_property_string)(self.handle, ck.as_ptr(), cv.as_ptr());
            }
        }
    }

    /// Non-blocking, frame-paced OpenGL render step invoked inside `egui_glow::CallbackFn`.
    /// Sets `MPV_RENDER_PARAM_BLOCK_FOR_TARGET_TIME = 0` so libmpv never stalls the UI thread,
    /// scales the offscreen FBO by `self.preview_scale`, and blits linearly onto `egui`'s target.
    pub fn render_into_viewport(
        &mut self,
        gl: &glow::Context,
        intermediate_fbo: Option<glow::Framebuffer>,
        dst_x: i32,
        dst_y: i32,
        dst_w: i32,
        dst_h: i32,
    ) {
        if self.destroyed || dst_w <= 2 || dst_h <= 2 || self.loaded_path.is_none() {
            return;
        }
        let render_start = Instant::now();
        let scale = self.preview_scale.clamp(0.5, 1.0);
        let fbo_w = (((dst_w as f32) * scale).round() as i32 / 2 * 2).max(64);
        let fbo_h = (((dst_h as f32) * scale).round() as i32 / 2 * 2).max(64);
        unsafe {
            let (fbo_opt, resized) = OffscreenFbo::ensure_size(gl, self.fbo.take(), fbo_w, fbo_h);
            let Some(fbo) = fbo_opt else {
                return;
            };

            let update_flags = (self.vtable.render_context_update)(self.render_ctx);
            let pending_redraw = self.needs_redraw.swap(false, Ordering::AcqRel);
            let has_new_video_frame = (update_flags & MPV_RENDER_UPDATE_FRAME) != 0;
            let should_draw_frame = resized || pending_redraw || has_new_video_frame;

            if should_draw_frame {
                let mut mpv_fbo = MpvOpenglFbo {
                    fbo: fbo.fbo.0.get() as c_int,
                    w: fbo.width,
                    h: fbo.height,
                    internal_format: 0,
                };
                // OpenGL FBOs place (0,0) at bottom-left whereas decoded video frames are top-down;
                // FLIP_Y = 1 renders upright for glBlitFramebuffer onto egui.
                let mut flip_y: c_int = 1;
                // Non-blocking presentation prevents libmpv from stalling the entire egui UI thread!
                let mut block_for_target_time: c_int = 0;
                let mut params = [
                    MpvRenderParam {
                        param_type: MPV_RENDER_PARAM_OPENGL_FBO,
                        data: (&mut mpv_fbo as *mut MpvOpenglFbo) as *mut c_void,
                    },
                    MpvRenderParam {
                        param_type: MPV_RENDER_PARAM_FLIP_Y,
                        data: (&mut flip_y as *mut c_int) as *mut c_void,
                    },
                    MpvRenderParam {
                        param_type: MPV_RENDER_PARAM_BLOCK_FOR_TARGET_TIME,
                        data: (&mut block_for_target_time as *mut c_int) as *mut c_void,
                    },
                    MpvRenderParam {
                        param_type: MPV_RENDER_PARAM_INVALID,
                        data: std::ptr::null_mut(),
                    },
                ];
                (self.vtable.render_context_render)(self.render_ctx, params.as_mut_ptr());
            }

            // Disable any scissor state left over from libmpv's internal OpenGL pass
            // before blitting our isolated RGBA8 video surface cleanly onto egui's render target.
            gl.disable(glow::SCISSOR_TEST);
            gl.bind_framebuffer(glow::READ_FRAMEBUFFER, Some(fbo.fbo));
            gl.bind_framebuffer(glow::DRAW_FRAMEBUFFER, intermediate_fbo);
            gl.blit_framebuffer(
                0,
                0,
                fbo.width,
                fbo.height,
                dst_x,
                dst_y,
                dst_x + dst_w,
                dst_y + dst_h,
                glow::COLOR_BUFFER_BIT,
                glow::LINEAR,
            );
            // Always restore egui's active framebuffer before returning
            gl.bind_framebuffer(glow::FRAMEBUFFER, intermediate_fbo);
            if should_draw_frame {
                if let Some(report_swap) = self.vtable.render_context_report_swap {
                    report_swap(self.render_ctx);
                }
                let elapsed_ms = render_start.elapsed().as_secs_f64() * 1000.0;
                if self.telemetry.render_ms <= 0.01 {
                    self.telemetry.render_ms = elapsed_ms;
                } else {
                    self.telemetry.render_ms = self.telemetry.render_ms * 0.8 + elapsed_ms * 0.2;
                }
            }

            self.fbo = Some(fbo);
        }
    }

    pub fn destroy(&mut self, gl: Option<&glow::Context>) {
        if self.destroyed {
            return;
        }
        self.destroyed = true;
        unsafe {
            if !self.render_ctx.is_null() {
                (self.vtable.render_context_set_update_callback)(
                    self.render_ctx,
                    None,
                    std::ptr::null_mut(),
                );
                (self.vtable.render_context_free)(self.render_ctx);
                self.render_ctx = std::ptr::null_mut();
            }
            if !self.handle.is_null() {
                (self.vtable.terminate_destroy)(self.handle);
                self.handle = std::ptr::null_mut();
            }
            if let (Some(gl_ctx), Some(fbo)) = (gl, self.fbo.take()) {
                fbo.destroy(gl_ctx);
            }
        }
    }
}

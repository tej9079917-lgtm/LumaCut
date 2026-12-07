use eframe::egui;
use eframe::glow::{self, HasContext};
use libloading::Library;
use std::ffi::{c_char, c_double, c_int, c_void, CStr, CString};
use std::path::PathBuf;
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;

// libmpv C ABI constants verified against <mpv/client.h> & <mpv/render.h>
const MPV_FORMAT_FLAG: c_int = 3;
const MPV_FORMAT_DOUBLE: c_int = 5;

const MPV_RENDER_PARAM_INVALID: c_int = 0;
const MPV_RENDER_PARAM_API_TYPE: c_int = 1;
const MPV_RENDER_PARAM_OPENGL_INIT_PARAMS: c_int = 2;
const MPV_RENDER_PARAM_OPENGL_FBO: c_int = 3;
const MPV_RENDER_PARAM_FLIP_Y: c_int = 4;

#[repr(C)]
struct MpvHandle {
    _private: [u8; 0],
}

#[repr(C)]
struct MpvRenderContext {
    _private: [u8; 0],
}

#[repr(C)]
struct MpvRenderParam {
    param_type: c_int,
    data: *mut c_void,
}

#[repr(C)]
struct MpvOpenglInitParams {
    get_proc_address: unsafe extern "C" fn(ctx: *mut c_void, name: *const c_char) -> *mut c_void,
    get_proc_address_ctx: *mut c_void,
}

#[repr(C)]
struct MpvOpenglFbo {
    fbo: c_int,
    w: c_int,
    h: c_int,
    internal_format: c_int,
}

type FnMpvCreate = unsafe extern "C" fn() -> *mut MpvHandle;
type FnMpvInitialize = unsafe extern "C" fn(*mut MpvHandle) -> c_int;
type FnMpvTerminateDestroy = unsafe extern "C" fn(*mut MpvHandle);
type FnMpvSetOptionString = unsafe extern "C" fn(*mut MpvHandle, *const c_char, *const c_char) -> c_int;
type FnMpvCommand = unsafe extern "C" fn(*mut MpvHandle, *const *const c_char) -> c_int;
type FnMpvCommandAsync = unsafe extern "C" fn(*mut MpvHandle, u64, *const *const c_char) -> c_int;
type FnMpvSetProperty = unsafe extern "C" fn(*mut MpvHandle, *const c_char, c_int, *mut c_void) -> c_int;
type FnMpvSetPropertyString = unsafe extern "C" fn(*mut MpvHandle, *const c_char, *const c_char) -> c_int;
type FnMpvGetProperty = unsafe extern "C" fn(*mut MpvHandle, *const c_char, c_int, *mut c_void) -> c_int;
type FnMpvRenderContextCreate = unsafe extern "C" fn(
    *mut *mut MpvRenderContext,
    *mut MpvHandle,
    *mut MpvRenderParam,
) -> c_int;
type FnMpvRenderContextFree = unsafe extern "C" fn(*mut MpvRenderContext);
type FnMpvRenderContextRender = unsafe extern "C" fn(*mut MpvRenderContext, *mut MpvRenderParam) -> c_int;
type FnMpvRenderContextSetUpdateCallback = unsafe extern "C" fn(
    *mut MpvRenderContext,
    Option<unsafe extern "C" fn(*mut c_void)>,
    *mut c_void,
);

struct MpvVtable {
    _lib: Library,
    create: FnMpvCreate,
    initialize: FnMpvInitialize,
    terminate_destroy: FnMpvTerminateDestroy,
    set_option_string: FnMpvSetOptionString,
    command: FnMpvCommand,
    command_async: FnMpvCommandAsync,
    set_property: FnMpvSetProperty,
    set_property_string: FnMpvSetPropertyString,
    get_property: FnMpvGetProperty,
    render_context_create: FnMpvRenderContextCreate,
    render_context_free: FnMpvRenderContextFree,
    render_context_render: FnMpvRenderContextRender,
    render_context_set_update_callback: FnMpvRenderContextSetUpdateCallback,
}

impl MpvVtable {
    fn load() -> Result<(Self, String), String> {
        let mut candidates: Vec<PathBuf> = Vec::new();
        if let Ok(exe) = std::env::current_exe() {
            if let Some(dir) = exe.parent() {
                for name in Self::dll_names() {
                    candidates.push(dir.join(name));
                    candidates.push(dir.join("resources").join(name));
                    candidates.push(dir.join("resources").join("windows").join(name));
                }
            }
        }
        for name in Self::dll_names() {
            candidates.push(PathBuf::from("resources/windows").join(name));
            candidates.push(PathBuf::from(name));
        }

        let mut last_err = String::from("libmpv-2.dll not found beside LumaCut.exe or on PATH");
        for path in candidates {
            let load_res = unsafe { Library::new(&path) };
            if let Ok(lib) = load_res {
                let label = path.display().to_string();
                let vtable = unsafe { Self::bind(lib)? };
                return Ok((vtable, label));
            } else if let Err(e) = load_res {
                last_err = e.to_string();
            }
        }
        Err(last_err)
    }

    #[cfg(windows)]
    fn dll_names() -> &'static [&'static str] {
        &["libmpv-2.dll", "mpv-2.dll", "libmpv-1.dll", "mpv-1.dll"]
    }

    #[cfg(target_os = "macos")]
    fn dll_names() -> &'static [&'static str] {
        &["libmpv.2.dylib", "libmpv.dylib"]
    }

    #[cfg(all(unix, not(target_os = "macos")))]
    fn dll_names() -> &'static [&'static str] {
        &["libmpv.so.2", "libmpv.so"]
    }

    unsafe fn bind(lib: Library) -> Result<Self, String> {
        let create = *lib.get::<FnMpvCreate>(b"mpv_create\0").map_err(|e| e.to_string())?;
        let initialize = *lib.get::<FnMpvInitialize>(b"mpv_initialize\0").map_err(|e| e.to_string())?;
        let terminate_destroy = *lib
            .get::<FnMpvTerminateDestroy>(b"mpv_terminate_destroy\0")
            .map_err(|e| e.to_string())?;
        let set_option_string = *lib
            .get::<FnMpvSetOptionString>(b"mpv_set_option_string\0")
            .map_err(|e| e.to_string())?;
        let command = *lib.get::<FnMpvCommand>(b"mpv_command\0").map_err(|e| e.to_string())?;
        let command_async = *lib
            .get::<FnMpvCommandAsync>(b"mpv_command_async\0")
            .map_err(|e| e.to_string())?;
        let set_property = *lib
            .get::<FnMpvSetProperty>(b"mpv_set_property\0")
            .map_err(|e| e.to_string())?;
        let set_property_string = *lib
            .get::<FnMpvSetPropertyString>(b"mpv_set_property_string\0")
            .map_err(|e| e.to_string())?;
        let get_property = *lib
            .get::<FnMpvGetProperty>(b"mpv_get_property\0")
            .map_err(|e| e.to_string())?;
        let render_context_create = *lib
            .get::<FnMpvRenderContextCreate>(b"mpv_render_context_create\0")
            .map_err(|e| e.to_string())?;
        let render_context_free = *lib
            .get::<FnMpvRenderContextFree>(b"mpv_render_context_free\0")
            .map_err(|e| e.to_string())?;
        let render_context_render = *lib
            .get::<FnMpvRenderContextRender>(b"mpv_render_context_render\0")
            .map_err(|e| e.to_string())?;
        let render_context_set_update_callback = *lib
            .get::<FnMpvRenderContextSetUpdateCallback>(b"mpv_render_context_set_update_callback\0")
            .map_err(|e| e.to_string())?;

        Ok(Self {
            _lib: lib,
            create,
            initialize,
            terminate_destroy,
            set_option_string,
            command,
            command_async,
            set_property,
            set_property_string,
            get_property,
            render_context_create,
            render_context_free,
            render_context_render,
            render_context_set_update_callback,
        })
    }
}

/// Cross-platform dynamic OpenGL proc address loader (Windows WGL + opengl32.dll core fallback).
struct GlProcLoader {
    #[cfg(windows)]
    opengl32: Option<Library>,
    #[cfg(windows)]
    wgl_get_proc: Option<unsafe extern "system" fn(*const c_char) -> *const c_void>,
    #[cfg(not(windows))]
    gl_lib: Option<Library>,
    #[cfg(not(windows))]
    get_proc: Option<unsafe extern "C" fn(*const c_char) -> *const c_void>,
}

impl GlProcLoader {
    fn new() -> Self {
        #[cfg(windows)]
        {
            let lib = unsafe { Library::new("opengl32.dll").ok() };
            let wgl = lib.as_ref().and_then(|l| unsafe {
                l.get::<unsafe extern "system" fn(*const c_char) -> *const c_void>(
                    b"wglGetProcAddress\0",
                )
                .ok()
                .map(|s| *s)
            });
            Self {
                opengl32: lib,
                wgl_get_proc: wgl,
            }
        }
        #[cfg(not(windows))]
        {
            let lib = unsafe {
                Library::new("libEGL.so.1")
                    .or_else(|_| Library::new("libGL.so.1"))
                    .ok()
            };
            let proc_fn = lib.as_ref().and_then(|l| unsafe {
                l.get::<unsafe extern "C" fn(*const c_char) -> *const c_void>(b"eglGetProcAddress\0")
                    .or_else(|_| {
                        l.get::<unsafe extern "C" fn(*const c_char) -> *const c_void>(
                            b"glXGetProcAddressARB\0",
                        )
                    })
                    .ok()
                    .map(|s| *s)
            });
            Self {
                gl_lib: lib,
                get_proc: proc_fn,
            }
        }
    }

    unsafe fn resolve(&self, name: *const c_char) -> *mut c_void {
        if name.is_null() {
            return std::ptr::null_mut();
        }
        #[cfg(windows)]
        {
            if let Some(wgl) = self.wgl_get_proc {
                let ptr = wgl(name);
                let addr = ptr as usize;
                // Windows WGL returns 0, 1, 2, 3, or -1 for OpenGL 1.1 core functions
                if addr != 0 && addr != 1 && addr != 2 && addr != 3 && addr != usize::MAX {
                    return ptr as *mut c_void;
                }
            }
            if let Some(ref lib) = self.opengl32 {
                let cstr = CStr::from_ptr(name);
                if let Ok(sym) = lib.get::<*const c_void>(cstr.to_bytes_with_nul()) {
                    return *sym as *mut c_void;
                }
            }
            std::ptr::null_mut()
        }
        #[cfg(not(windows))]
        {
            if let Some(f) = self.get_proc {
                let ptr = f(name);
                if !ptr.is_null() {
                    return ptr as *mut c_void;
                }
            }
            if let Some(ref lib) = self.gl_lib {
                let cstr = CStr::from_ptr(name);
                if let Ok(sym) = lib.get::<*const c_void>(cstr.to_bytes_with_nul()) {
                    return *sym as *mut c_void;
                }
            }
            std::ptr::null_mut()
        }
    }
}

unsafe extern "C" fn mpv_gl_get_proc_address(ctx: *mut c_void, name: *const c_char) -> *mut c_void {
    if ctx.is_null() {
        return std::ptr::null_mut();
    }
    let loader = &*(ctx as *const GlProcLoader);
    loader.resolve(name)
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

struct OffscreenFbo {
    fbo: glow::Framebuffer,
    texture: glow::Texture,
    width: i32,
    height: i32,
}

impl OffscreenFbo {
    unsafe fn create_or_resize(
        gl: &glow::Context,
        existing: Option<Self>,
        width: i32,
        height: i32,
    ) -> Option<Self> {
        let w = width.clamp(64, 1920);
        let h = height.clamp(64, 1080);
        if let Some(f) = existing {
            if f.width == w && f.height == h {
                return Some(f);
            }
            gl.delete_framebuffer(f.fbo);
            gl.delete_texture(f.texture);
        }
        let fbo = gl.create_framebuffer().ok()?;
        let texture = gl.create_texture().ok()?;

        gl.bind_texture(glow::TEXTURE_2D, Some(texture));
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_MIN_FILTER, glow::LINEAR as i32);
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_MAG_FILTER, glow::LINEAR as i32);
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_WRAP_S, glow::CLAMP_TO_EDGE as i32);
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_WRAP_T, glow::CLAMP_TO_EDGE as i32);
        gl.tex_image_2d(
            glow::TEXTURE_2D,
            0,
            glow::RGBA8 as i32,
            w,
            h,
            0,
            glow::RGBA,
            glow::UNSIGNED_BYTE,
            glow::PixelUnpackData::Slice(None),
        );

        gl.bind_framebuffer(glow::FRAMEBUFFER, Some(fbo));
        gl.framebuffer_texture_2d(
            glow::FRAMEBUFFER,
            glow::COLOR_ATTACHMENT0,
            glow::TEXTURE_2D,
            Some(texture),
            0,
        );
        gl.bind_framebuffer(glow::FRAMEBUFFER, None);
        gl.bind_texture(glow::TEXTURE_2D, None);

        Some(Self {
            fbo,
            texture,
            width: w,
            height: h,
        })
    }

    unsafe fn destroy(self, gl: &glow::Context) {
        gl.delete_framebuffer(self.fbo);
        gl.delete_texture(self.texture);
    }
}

/// Live visual parameters synced to libmpv whenever the active clip or playhead changes.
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

/// Embedded hardware-accelerated libmpv GPU playback engine.
/// Renders zero-copy decoded frames directly into an isolated OpenGL FBO and blits
/// straight onto egui's preview viewport with scissor clipping.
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
    last_visuals: MpvVisualParams,
    destroyed: bool,
}

// SAFETY: MpvGpuPlayer is always accessed behind a Mutex on the UI/GL thread;
// libmpv handle & render_ctx are thread-safe for property calls and GL render happens strictly inside glow PaintCallback.
unsafe impl Send for MpvGpuPlayer {}

impl MpvGpuPlayer {
    pub fn initialize(egui_ctx: egui::Context, hw_decode: bool) -> Result<Self, String> {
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

        set_opt("vo", "libmpv");
        set_opt("hwdec", if hw_decode { "auto-safe" } else { "no" });
        set_opt("keep-open", "yes");
        set_opt("idle", "yes");
        set_opt("hr-seek", "yes");
        set_opt("hr-seek-framedrop", "yes");
        set_opt("video-sync", "audio");
        set_opt("cache", "yes");
        set_opt("demuxer-max-bytes", "96MiB");
        set_opt("demuxer-max-back-bytes", "32MiB");
        set_opt("osd-level", "0");
        set_opt("input-default-bindings", "no");
        set_opt("input-vo-keyboard", "no");
        set_opt("audio-client-name", "LumaCut Studio");
        set_opt("pause", "yes");

        let init_rc = unsafe { (vtable.initialize)(handle) };
        if init_rc < 0 {
            unsafe { (vtable.terminate_destroy)(handle) };
            return Err(format!("mpv_initialize() failed with error code {init_rc}"));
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
        let gl_rc = unsafe { (vtable.render_context_create)(&mut render_ctx, handle, params.as_mut_ptr()) };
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
            last_visuals: MpvVisualParams::default(),
            destroyed: false,
        })
    }

    pub fn load_file(&mut self, path: &str, start_secs: f64, paused: bool) {
        if self.destroyed {
            return;
        }
        self.set_paused(paused);
        let c_cmd = CString::new("loadfile").unwrap_or_default();
        let c_path = match CString::new(path) {
            Ok(c) => c,
            Err(_) => return,
        };
        let c_replace = CString::new("replace").unwrap_or_default();
        let args = [c_cmd.as_ptr(), c_path.as_ptr(), c_replace.as_ptr(), std::ptr::null()];
        unsafe {
            (self.vtable.command)(self.handle, args.as_ptr());
        }
        self.loaded_path = Some(path.to_string());
        if start_secs > 0.02 {
            self.seek_seconds(start_secs, true);
        }
        self.needs_redraw.store(true, Ordering::Release);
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
    }

    pub fn set_paused(&mut self, paused: bool) {
        if self.destroyed || self.is_paused == paused {
            return;
        }
        self.is_paused = paused;
        let mut flag: c_int = if paused { 1 } else { 0 };
        if let Ok(name) = CString::new("pause") {
            unsafe {
                (self.vtable.set_property)(
                    self.handle,
                    name.as_ptr(),
                    MPV_FORMAT_FLAG,
                    (&mut flag as *mut c_int) as *mut c_void,
                );
            }
        }
    }

    pub fn seek_seconds(&mut self, target_secs: f64, exact: bool) {
        if self.destroyed || self.loaded_path.is_none() {
            return;
        }
        let secs = target_secs.max(0.0);
        let c_cmd = CString::new("seek").unwrap_or_default();
        let c_pos = CString::new(format!("{secs:.3}")).unwrap_or_default();
        let c_mode = CString::new(if exact { "absolute+exact" } else { "absolute+keyframes" })
            .unwrap_or_default();
        let args = [c_cmd.as_ptr(), c_pos.as_ptr(), c_mode.as_ptr(), std::ptr::null()];
        unsafe {
            (self.vtable.command_async)(self.handle, 0, args.as_ptr());
        }
        self.needs_redraw.store(true, Ordering::Release);
    }

    pub fn time_pos_seconds(&self) -> Option<f64> {
        if self.destroyed || self.loaded_path.is_none() {
            return None;
        }
        let mut val: c_double = 0.0;
        let name = CString::new("time-pos").ok()?;
        let rc = unsafe {
            (self.vtable.get_property)(
                self.handle,
                name.as_ptr(),
                MPV_FORMAT_DOUBLE,
                (&mut val as *mut c_double) as *mut c_void,
            )
        };
        if rc >= 0 && val.is_finite() && val >= 0.0 {
            Some(val)
        } else {
            None
        }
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

    /// Renders the latest GPU-decoded video frame into our isolated FBO and blits it
    /// cleanly onto egui's active framebuffer at `(dst_x, dst_y, dst_w, dst_h)` (bottom-left GL coords).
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
        unsafe {
            let fbo_opt = OffscreenFbo::create_or_resize(gl, self.fbo.take(), dst_w, dst_h);
            let Some(fbo) = fbo_opt else {
                return;
            };

            let mut mpv_fbo = MpvOpenglFbo {
                fbo: fbo.fbo.0.get() as c_int,
                w: fbo.width,
                h: fbo.height,
                internal_format: 0,
            };
            let mut flip_y: c_int = 0;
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
                    param_type: MPV_RENDER_PARAM_INVALID,
                    data: std::ptr::null_mut(),
                },
            ];

            (self.vtable.render_context_render)(self.render_ctx, params.as_mut_ptr());
            self.needs_redraw.store(false, Ordering::Release);

            // Blit isolated video FBO cleanly onto egui's render target (respecting scissor rect!)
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
            // Always restore egui's expected framebuffer before returning
            gl.bind_framebuffer(glow::FRAMEBUFFER, intermediate_fbo);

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

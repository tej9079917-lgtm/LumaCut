use libloading::Library;
use std::ffi::{c_char, c_double, c_int, c_void, CStr, CString};
use std::path::PathBuf;

// Verified libmpv C ABI constants (<mpv/client.h> and <mpv/render.h>)
pub const MPV_FORMAT_FLAG: c_int = 3;
pub const MPV_FORMAT_INT64: c_int = 4;
pub const MPV_FORMAT_DOUBLE: c_int = 5;

pub const MPV_RENDER_PARAM_INVALID: c_int = 0;
pub const MPV_RENDER_PARAM_API_TYPE: c_int = 1;
pub const MPV_RENDER_PARAM_OPENGL_INIT_PARAMS: c_int = 2;
pub const MPV_RENDER_PARAM_OPENGL_FBO: c_int = 3;
pub const MPV_RENDER_PARAM_FLIP_Y: c_int = 4;
/// Controls whether `mpv_render_context_render()` blocks until target presentation time (`0` = non-blocking).
pub const MPV_RENDER_PARAM_BLOCK_FOR_TARGET_TIME: c_int = 12;

/// Bitmask returned by `mpv_render_context_update()` indicating a fresh video frame is ready.
pub const MPV_RENDER_UPDATE_FRAME: u64 = 1 << 0;

#[repr(C)]
pub struct MpvHandle {
    _private: [u8; 0],
}

#[repr(C)]
pub struct MpvRenderContext {
    _private: [u8; 0],
}

#[repr(C)]
pub struct MpvRenderParam {
    pub param_type: c_int,
    pub data: *mut c_void,
}

#[repr(C)]
pub struct MpvOpenglInitParams {
    pub get_proc_address: unsafe extern "C" fn(ctx: *mut c_void, name: *const c_char) -> *mut c_void,
    pub get_proc_address_ctx: *mut c_void,
}

#[repr(C)]
pub struct MpvOpenglFbo {
    pub fbo: c_int,
    pub w: c_int,
    pub h: c_int,
    pub internal_format: c_int,
}

pub type FnMpvCreate = unsafe extern "C" fn() -> *mut MpvHandle;
pub type FnMpvInitialize = unsafe extern "C" fn(*mut MpvHandle) -> c_int;
pub type FnMpvTerminateDestroy = unsafe extern "C" fn(*mut MpvHandle);
pub type FnMpvSetOptionString =
    unsafe extern "C" fn(*mut MpvHandle, *const c_char, *const c_char) -> c_int;
pub type FnMpvCommand = unsafe extern "C" fn(*mut MpvHandle, *const *const c_char) -> c_int;
pub type FnMpvCommandAsync =
    unsafe extern "C" fn(*mut MpvHandle, u64, *const *const c_char) -> c_int;
pub type FnMpvSetProperty =
    unsafe extern "C" fn(*mut MpvHandle, *const c_char, c_int, *mut c_void) -> c_int;
pub type FnMpvSetPropertyString =
    unsafe extern "C" fn(*mut MpvHandle, *const c_char, *const c_char) -> c_int;
pub type FnMpvGetProperty =
    unsafe extern "C" fn(*mut MpvHandle, *const c_char, c_int, *mut c_void) -> c_int;
pub type FnMpvGetPropertyString =
    unsafe extern "C" fn(*mut MpvHandle, *const c_char) -> *mut c_char;
pub type FnMpvFree = unsafe extern "C" fn(*mut c_void);
pub type FnMpvRenderContextCreate = unsafe extern "C" fn(
    *mut *mut MpvRenderContext,
    *mut MpvHandle,
    *mut MpvRenderParam,
) -> c_int;
pub type FnMpvRenderContextFree = unsafe extern "C" fn(*mut MpvRenderContext);
pub type FnMpvRenderContextUpdate = unsafe extern "C" fn(*mut MpvRenderContext) -> u64;
pub type FnMpvRenderContextRender =
    unsafe extern "C" fn(*mut MpvRenderContext, *mut MpvRenderParam) -> c_int;
pub type FnMpvRenderContextSetUpdateCallback = unsafe extern "C" fn(
    *mut MpvRenderContext,
    Option<unsafe extern "C" fn(*mut c_void)>,
    *mut c_void,
);
pub type FnMpvRenderContextReportSwap = unsafe extern "C" fn(*mut MpvRenderContext);

/// Dynamically loaded `libmpv-2.dll` function table (zero MSVC `.lib` compile-time dependency).
pub struct MpvVtable {
    _lib: Library,
    pub create: FnMpvCreate,
    pub initialize: FnMpvInitialize,
    pub terminate_destroy: FnMpvTerminateDestroy,
    pub set_option_string: FnMpvSetOptionString,
    pub command: FnMpvCommand,
    pub command_async: FnMpvCommandAsync,
    pub set_property: FnMpvSetProperty,
    pub set_property_string: FnMpvSetPropertyString,
    pub get_property: FnMpvGetProperty,
    pub get_property_string: FnMpvGetPropertyString,
    pub free: FnMpvFree,
    pub render_context_create: FnMpvRenderContextCreate,
    pub render_context_free: FnMpvRenderContextFree,
    pub render_context_update: FnMpvRenderContextUpdate,
    pub render_context_render: FnMpvRenderContextRender,
    pub render_context_set_update_callback: FnMpvRenderContextSetUpdateCallback,
    pub render_context_report_swap: Option<FnMpvRenderContextReportSwap>,
}

impl MpvVtable {
    pub fn candidate_paths() -> Vec<PathBuf> {
        let mut candidates = Vec::new();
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
        candidates
    }

    pub fn load() -> Result<(Self, String), String> {
        let mut last_err =
            String::from("libmpv-2.dll not found beside LumaCut.exe or on Windows PATH");
        for path in Self::candidate_paths() {
            let load_res = unsafe { Library::new(&path) };
            match load_res {
                Ok(lib) => {
                    let label = path.display().to_string();
                    let vtable = unsafe { Self::bind(lib)? };
                    return Ok((vtable, label));
                }
                Err(e) => {
                    last_err = e.to_string();
                }
            }
        }
        Err(last_err)
    }

    #[cfg(windows)]
    pub fn dll_names() -> &'static [&'static str] {
        &["libmpv-2.dll", "mpv-2.dll", "libmpv-1.dll", "mpv-1.dll"]
    }

    #[cfg(target_os = "macos")]
    pub fn dll_names() -> &'static [&'static str] {
        &["libmpv.2.dylib", "libmpv.dylib"]
    }

    #[cfg(all(unix, not(target_os = "macos")))]
    pub fn dll_names() -> &'static [&'static str] {
        &["libmpv.so.2", "libmpv.so"]
    }

    unsafe fn bind(lib: Library) -> Result<Self, String> {
        let create = *lib.get::<FnMpvCreate>(b"mpv_create\0").map_err(|e| e.to_string())?;
        let initialize = *lib
            .get::<FnMpvInitialize>(b"mpv_initialize\0")
            .map_err(|e| e.to_string())?;
        let terminate_destroy = *lib
            .get::<FnMpvTerminateDestroy>(b"mpv_terminate_destroy\0")
            .map_err(|e| e.to_string())?;
        let set_option_string = *lib
            .get::<FnMpvSetOptionString>(b"mpv_set_option_string\0")
            .map_err(|e| e.to_string())?;
        let command = *lib
            .get::<FnMpvCommand>(b"mpv_command\0")
            .map_err(|e| e.to_string())?;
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
        let get_property_string = *lib
            .get::<FnMpvGetPropertyString>(b"mpv_get_property_string\0")
            .map_err(|e| e.to_string())?;
        let free = *lib
            .get::<FnMpvFree>(b"mpv_free\0")
            .map_err(|e| e.to_string())?;
        let render_context_create = *lib
            .get::<FnMpvRenderContextCreate>(b"mpv_render_context_create\0")
            .map_err(|e| e.to_string())?;
        let render_context_free = *lib
            .get::<FnMpvRenderContextFree>(b"mpv_render_context_free\0")
            .map_err(|e| e.to_string())?;
        let render_context_update = *lib
            .get::<FnMpvRenderContextUpdate>(b"mpv_render_context_update\0")
            .map_err(|e| e.to_string())?;
        let render_context_render = *lib
            .get::<FnMpvRenderContextRender>(b"mpv_render_context_render\0")
            .map_err(|e| e.to_string())?;
        let render_context_set_update_callback = *lib
            .get::<FnMpvRenderContextSetUpdateCallback>(b"mpv_render_context_set_update_callback\0")
            .map_err(|e| e.to_string())?;
        let render_context_report_swap = lib
            .get::<FnMpvRenderContextReportSwap>(b"mpv_render_context_report_swap\0")
            .ok()
            .map(|sym| *sym);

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
            get_property_string,
            free,
            render_context_create,
            render_context_free,
            render_context_update,
            render_context_render,
            render_context_set_update_callback,
            render_context_report_swap,
        })
    }

    pub fn get_double(&self, handle: *mut MpvHandle, key: &str) -> Option<f64> {
        let name = CString::new(key).ok()?;
        let mut val: c_double = 0.0;
        let rc = unsafe {
            (self.get_property)(
                handle,
                name.as_ptr(),
                MPV_FORMAT_DOUBLE,
                (&mut val as *mut c_double) as *mut c_void,
            )
        };
        if rc >= 0 && val.is_finite() {
            Some(val)
        } else {
            None
        }
    }

    pub fn get_i64(&self, handle: *mut MpvHandle, key: &str) -> Option<i64> {
        let name = CString::new(key).ok()?;
        let mut val: i64 = 0;
        let rc = unsafe {
            (self.get_property)(
                handle,
                name.as_ptr(),
                MPV_FORMAT_INT64,
                (&mut val as *mut i64) as *mut c_void,
            )
        };
        if rc >= 0 {
            Some(val)
        } else {
            None
        }
    }

    pub fn get_string(&self, handle: *mut MpvHandle, key: &str) -> Option<String> {
        let name = CString::new(key).ok()?;
        let raw = unsafe { (self.get_property_string)(handle, name.as_ptr()) };
        if raw.is_null() {
            return None;
        }
        let result = unsafe { CStr::from_ptr(raw) }.to_string_lossy().into_owned();
        unsafe {
            (self.free)(raw as *mut c_void);
        }
        Some(result)
    }
}

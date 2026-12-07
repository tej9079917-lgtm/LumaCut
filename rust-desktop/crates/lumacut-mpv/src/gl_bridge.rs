use eframe::glow::{self, HasContext};
use libloading::Library;
use std::ffi::{c_char, c_void, CStr};

/// Cross-platform OpenGL function pointer resolver for `mpv_render_context_create`.
/// On Windows, queries `wglGetProcAddress` first (handling WGL's 0/1/2/3/-1 core sentinels)
/// and falls back to `GetProcAddress` inside `opengl32.dll` for OpenGL 1.1 core symbols.
pub struct GlProcLoader {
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
    pub fn new() -> Self {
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

    pub unsafe fn resolve(&self, name: *const c_char) -> *mut c_void {
        if name.is_null() {
            return std::ptr::null_mut();
        }
        #[cfg(windows)]
        {
            if let Some(wgl) = self.wgl_get_proc {
                let ptr = wgl(name);
                let addr = ptr as usize;
                // WGL returns 0, 1, 2, 3, or -1 (usize::MAX) for OpenGL 1.1 core functions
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

pub unsafe extern "C" fn mpv_gl_get_proc_address(
    ctx: *mut c_void,
    name: *const c_char,
) -> *mut c_void {
    if ctx.is_null() {
        return std::ptr::null_mut();
    }
    let loader = &*(ctx as *const GlProcLoader);
    loader.resolve(name)
}

/// Isolated OpenGL RGBA8 offscreen framebuffer owned by `MpvGpuPlayer`.
/// Decouples libmpv's OpenGL render passes from egui's active pipeline state and blits
/// straight onto `painter.intermediate_fbo()` inside the preview viewport rect.
pub struct OffscreenFbo {
    pub fbo: glow::Framebuffer,
    pub texture: glow::Texture,
    pub width: i32,
    pub height: i32,
}

impl OffscreenFbo {
    /// Returns `(Some(fbo), resized)` so callers know whether a fresh render pass is required.
    pub unsafe fn ensure_size(
        gl: &glow::Context,
        existing: Option<Self>,
        width: i32,
        height: i32,
    ) -> (Option<Self>, bool) {
        let w = width.clamp(64, 3840);
        let h = height.clamp(64, 2160);
        if let Some(f) = existing {
            if f.width == w && f.height == h {
                return (Some(f), false);
            }
            gl.delete_framebuffer(f.fbo);
            gl.delete_texture(f.texture);
        }
        let Ok(fbo) = gl.create_framebuffer() else {
            return (None, false);
        };
        let Ok(texture) = gl.create_texture() else {
            gl.delete_framebuffer(fbo);
            return (None, false);
        };

        gl.bind_texture(glow::TEXTURE_2D, Some(texture));
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_MIN_FILTER, glow::LINEAR as i32);
        gl.tex_parameter_i32(glow::TEXTURE_2D, glow::TEXTURE_MAG_FILTER, glow::LINEAR as i32);
        gl.tex_parameter_i32(
            glow::TEXTURE_2D,
            glow::TEXTURE_WRAP_S,
            glow::CLAMP_TO_EDGE as i32,
        );
        gl.tex_parameter_i32(
            glow::TEXTURE_2D,
            glow::TEXTURE_WRAP_T,
            glow::CLAMP_TO_EDGE as i32,
        );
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

        (
            Some(Self {
                fbo,
                texture,
                width: w,
                height: h,
            }),
            true,
        )
    }

    pub unsafe fn destroy(self, gl: &glow::Context) {
        gl.delete_framebuffer(self.fbo);
        gl.delete_texture(self.texture);
    }
}

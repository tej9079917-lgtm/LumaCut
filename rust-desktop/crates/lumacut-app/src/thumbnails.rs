use crate::ffmpeg_engine::FfmpegService;
use eframe::egui::{self, ColorImage, TextureHandle, TextureId, TextureOptions};
use sha2::{Digest, Sha256};
use std::collections::{HashMap, HashSet};
use std::path::{Path, PathBuf};

/// Local disk cache directory for extracted 16:9 video & project thumbnails (`.ppm` P6).
pub fn thumb_cache_dir() -> PathBuf {
    let base = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio")
        .map(|d| d.cache_dir().to_path_buf())
        .unwrap_or_else(std::env::temp_dir);
    let dir = base.join("thumbs");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

/// Deterministic cached `.ppm` thumbnail path for any source media file path.
pub fn cached_thumb_path_for(media_path: &str) -> PathBuf {
    let mut hasher = Sha256::new();
    hasher.update(media_path.as_bytes());
    let hex = format!("{:x}", hasher.finalize());
    thumb_cache_dir().join(format!("thumb_{}.ppm", &hex[..20]))
}

/// Parses a binary PPM (`P6`) image emitted by FFmpeg into an `egui::ColorImage` with zero extra crates.
pub fn parse_ppm_p6_to_color_image(bytes: &[u8]) -> Option<ColorImage> {
    if bytes.len() < 11 || &bytes[0..2] != b"P6" {
        return None;
    }
    let mut idx = 2usize;
    let mut tokens: Vec<usize> = Vec::with_capacity(3);
    while tokens.len() < 3 && idx < bytes.len() {
        // Skip ASCII whitespace & `#` comments
        while idx < bytes.len() {
            let b = bytes[idx];
            if b == b'#' {
                while idx < bytes.len() && bytes[idx] != b'\n' {
                    idx += 1;
                }
            } else if b.is_ascii_whitespace() {
                idx += 1;
            } else {
                break;
            }
        }
        let start = idx;
        while idx < bytes.len() && !bytes[idx].is_ascii_whitespace() && bytes[idx] != b'#' {
            idx += 1;
        }
        if start == idx {
            return None;
        }
        let s = std::str::from_utf8(&bytes[start..idx]).ok()?;
        tokens.push(s.parse::<usize>().ok()?);
    }
    if tokens.len() != 3 || idx >= bytes.len() {
        return None;
    }
    // Single whitespace byte immediately precedes binary RGB payload in P6 PPM
    idx += 1;
    let w = tokens[0];
    let h = tokens[1];
    let maxval = tokens[2];
    if w == 0 || h == 0 || w > 2048 || h > 2048 || maxval != 255 {
        return None;
    }
    let expected = w.checked_mul(h)?.checked_mul(3)?;
    let rgb = bytes.get(idx..idx + expected)?;
    Some(ColorImage::from_rgb([w, h], rgb))
}

/// GPU texture cache for real Media Pool & Welcome Hub video preview thumbnails.
#[derive(Default)]
pub struct ThumbnailCache {
    textures: HashMap<String, TextureHandle>,
    in_flight: HashSet<String>,
    failed: HashSet<String>,
}

impl ThumbnailCache {
    pub fn new() -> Self {
        Self::default()
    }

    /// Marks a thumbnail as ready (called when background FFmpeg finishes writing the `.ppm` file).
    pub fn mark_ready(&mut self, source_path: &str) {
        self.in_flight.remove(source_path);
        self.failed.remove(source_path);
        self.textures.remove(source_path);
    }

    pub fn mark_failed(&mut self, source_path: &str) {
        self.in_flight.remove(source_path);
        self.failed.insert(source_path.to_string());
    }

    /// Returns an uploaded `TextureId` if ready; loads from disk cache immediately if present,
    /// or triggers non-blocking FFmpeg thumbnail extraction once.
    pub fn get_or_request(
        &mut self,
        ctx: &egui::Context,
        ffmpeg: &FfmpegService,
        source_path: &str,
    ) -> Option<TextureId> {
        if source_path.trim().is_empty() {
            return None;
        }
        if let Some(handle) = self.textures.get(source_path) {
            return Some(handle.id());
        }
        let ppm_path = cached_thumb_path_for(source_path);
        if let Some(id) = self.try_load_ppm_file(ctx, source_path, &ppm_path) {
            return Some(id);
        }
        if !self.in_flight.contains(source_path)
            && !self.failed.contains(source_path)
            && Path::new(source_path).exists()
        {
            self.in_flight.insert(source_path.to_string());
            ffmpeg.extract_thumbnail_async(source_path.to_string(), ppm_path);
        }
        None
    }

    /// Loads an already-saved thumbnail `.ppm` path directly (used by Welcome Hub recent projects).
    pub fn get_cached_ppm(
        &mut self,
        ctx: &egui::Context,
        ppm_path: &str,
    ) -> Option<TextureId> {
        if ppm_path.trim().is_empty() {
            return None;
        }
        if let Some(handle) = self.textures.get(ppm_path) {
            return Some(handle.id());
        }
        self.try_load_ppm_file(ctx, ppm_path, Path::new(ppm_path))
    }

    /// Returns a cached GPU texture for a source image/video path without spawning FFmpeg.
    /// Used by the preview canvas to render uploaded channel logos once prefetched.
    pub fn get_cached_by_source(
        &mut self,
        ctx: &egui::Context,
        source_path: &str,
    ) -> Option<TextureId> {
        if source_path.trim().is_empty() {
            return None;
        }
        if let Some(handle) = self.textures.get(source_path) {
            return Some(handle.id());
        }
        let ppm_path = cached_thumb_path_for(source_path);
        self.try_load_ppm_file(ctx, source_path, &ppm_path)
    }

    fn try_load_ppm_file(
        &mut self,
        ctx: &egui::Context,
        cache_key: &str,
        ppm_path: &Path,
    ) -> Option<TextureId> {
        let bytes = std::fs::read(ppm_path).ok()?;
        let image = parse_ppm_p6_to_color_image(&bytes)?;
        let handle = ctx.load_texture(
            format!("thumb_{cache_key}"),
            image,
            TextureOptions::LINEAR,
        );
        let id = handle.id();
        self.textures.insert(cache_key.to_string(), handle);
        Some(id)
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use eframe::egui::Color32;

    #[test]
    fn parses_valid_ppm_p6_frame_into_color_image() {
        let mut raw = b"P6\n# LumaCut thumb\n2 1\n255\n".to_vec();
        raw.extend_from_slice(&[200, 255, 0, 16, 18, 22]);
        let img = parse_ppm_p6_to_color_image(&raw).expect("valid ppm");
        assert_eq!(img.size, [2, 1]);
        assert_eq!(img.pixels[0], Color32::from_rgb(200, 255, 0));
        assert_eq!(img.pixels[1], Color32::from_rgb(16, 18, 22));
    }
}

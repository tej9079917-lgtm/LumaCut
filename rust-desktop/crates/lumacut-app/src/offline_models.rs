use crate::ffmpeg_engine::BackgroundEvent;
use std::collections::HashMap;
use std::io::{Read, Write};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::Sender;
use std::sync::Arc;
use std::thread;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum OfflineModelCategory {
    SpeechWhisper,
    LocalLlmGguf,
}

impl OfflineModelCategory {
    pub fn label(self) -> &'static str {
        match self {
            OfflineModelCategory::SpeechWhisper => "Offline Speech-to-Text (Whisper)",
            OfflineModelCategory::LocalLlmGguf => "Offline Creative AI Assistant (GGUF LLM)",
        }
    }
}

#[derive(Debug, Clone)]
pub struct OfflineModelSpec {
    pub id: &'static str,
    pub name: &'static str,
    pub category: OfflineModelCategory,
    pub file_name: &'static str,
    pub size_label: &'static str,
    pub approx_bytes: u64,
    pub description: &'static str,
    pub download_url: &'static str,
}

pub const OFFLINE_MODEL_CATALOG: &[OfflineModelSpec] = &[
    OfflineModelSpec {
        id: "whisper_tiny",
        name: "Whisper Tiny (GGML)",
        category: OfflineModelCategory::SpeechWhisper,
        file_name: "ggml-tiny.bin",
        size_label: "75 MB",
        approx_bytes: 77_691_713,
        description: "Ultra-fast offline auto-subtitles & transcription on any CPU/laptop.",
        download_url: "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin",
    },
    OfflineModelSpec {
        id: "whisper_base",
        name: "Whisper Base (GGML)",
        category: OfflineModelCategory::SpeechWhisper,
        file_name: "ggml-base.bin",
        size_label: "142 MB",
        approx_bytes: 147_951_465,
        description: "Balanced accuracy & speed for multilingual offline captioning.",
        download_url: "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
    },
    OfflineModelSpec {
        id: "whisper_small",
        name: "Whisper Small (GGML)",
        category: OfflineModelCategory::SpeechWhisper,
        file_name: "ggml-small.bin",
        size_label: "466 MB",
        approx_bytes: 487_601_967,
        description: "High-accuracy studio speech recognition for dialogue & interviews.",
        download_url: "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin",
    },
    OfflineModelSpec {
        id: "qwen25_1_5b",
        name: "Qwen 2.5 1.5B Instruct (Q4_K_M)",
        category: OfflineModelCategory::LocalLlmGguf,
        file_name: "qwen2.5-1.5b-instruct-q4_k_m.gguf",
        size_label: "1.0 GB",
        approx_bytes: 1_117_320_736,
        description: "Fast lightweight local editing assistant & script/title generator.",
        download_url: "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf",
    },
    OfflineModelSpec {
        id: "llama32_3b",
        name: "Llama 3.2 3B Instruct (Q4_K_M)",
        category: OfflineModelCategory::LocalLlmGguf,
        file_name: "Llama-3.2-3B-Instruct-Q4_K_M.gguf",
        size_label: "2.0 GB",
        approx_bytes: 2_019_377_696,
        description: "Strong offline post-production copilot for hooks, titles, and cuts.",
        download_url: "https://huggingface.co/bartowski/Llama-3.2-3B-Instruct-GGUF/resolve/main/Llama-3.2-3B-Instruct-Q4_K_M.gguf",
    },
    OfflineModelSpec {
        id: "phi35_mini",
        name: "Phi-3.5 Mini Instruct (Q4_K_M)",
        category: OfflineModelCategory::LocalLlmGguf,
        file_name: "Phi-3.5-mini-instruct-Q4_K_M.gguf",
        size_label: "2.3 GB",
        approx_bytes: 2_393_231_072,
        description: "Compact high-reasoning Microsoft offline LLM for structured edit plans.",
        download_url: "https://huggingface.co/bartowski/Phi-3.5-mini-instruct-GGUF/resolve/main/Phi-3.5-mini-instruct-Q4_K_M.gguf",
    },
];

#[derive(Debug, Clone)]
pub enum OfflineModelStatus {
    NotDownloaded,
    Downloading {
        downloaded_bytes: u64,
        total_bytes: u64,
    },
    Downloaded {
        path: PathBuf,
        size_bytes: u64,
    },
    Failed(String),
}

pub fn default_offline_models_dir() -> PathBuf {
    let base = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio")
        .map(|d| d.data_local_dir().to_path_buf())
        .unwrap_or_else(std::env::temp_dir);
    let dir = base.join("models");
    let _ = std::fs::create_dir_all(&dir);
    dir
}

pub fn resolve_models_dir(custom_dir: &str) -> PathBuf {
    if !custom_dir.trim().is_empty() {
        let p = PathBuf::from(custom_dir.trim());
        let _ = std::fs::create_dir_all(&p);
        return p;
    }
    default_offline_models_dir()
}

pub fn find_model_spec(model_id: &str) -> Option<&'static OfflineModelSpec> {
    OFFLINE_MODEL_CATALOG.iter().find(|m| m.id == model_id)
}

/// Manages local disk presence and real background HTTPS downloads for offline Whisper & GGUF models.
pub struct OfflineModelManager {
    pub statuses: HashMap<String, OfflineModelStatus>,
    cancel_flags: HashMap<String, Arc<AtomicBool>>,
}

impl OfflineModelManager {
    pub fn new(models_dir: &Path) -> Self {
        let mut mgr = Self {
            statuses: HashMap::new(),
            cancel_flags: HashMap::new(),
        };
        mgr.scan_disk(models_dir);
        mgr
    }

    pub fn scan_disk(&mut self, models_dir: &Path) {
        for spec in OFFLINE_MODEL_CATALOG {
            if matches!(
                self.statuses.get(spec.id),
                Some(OfflineModelStatus::Downloading { .. })
            ) {
                continue;
            }
            let target = models_dir.join(spec.file_name);
            if let Ok(meta) = std::fs::metadata(&target) {
                if meta.len() > 1_000_000 {
                    self.statuses.insert(
                        spec.id.to_string(),
                        OfflineModelStatus::Downloaded {
                            path: target,
                            size_bytes: meta.len(),
                        },
                    );
                    continue;
                }
            }
            self.statuses
                .insert(spec.id.to_string(), OfflineModelStatus::NotDownloaded);
        }
    }

    pub fn any_downloading(&self) -> bool {
        self.statuses
            .values()
            .any(|s| matches!(s, OfflineModelStatus::Downloading { .. }))
    }

    pub fn downloaded_count(&self) -> usize {
        self.statuses
            .values()
            .filter(|s| matches!(s, OfflineModelStatus::Downloaded { .. }))
            .count()
    }

    pub fn resolve_downloaded_whisper_model(&self, preferred_id: &str) -> Option<(String, PathBuf)> {
        if let Some(OfflineModelStatus::Downloaded { path, .. }) = self.statuses.get(preferred_id) {
            if path.exists() {
                return Some((preferred_id.to_string(), path.clone()));
            }
        }
        for spec in OFFLINE_MODEL_CATALOG {
            if spec.category != OfflineModelCategory::SpeechWhisper {
                continue;
            }
            if let Some(OfflineModelStatus::Downloaded { path, .. }) = self.statuses.get(spec.id) {
                if path.exists() {
                    return Some((spec.id.to_string(), path.clone()));
                }
            }
        }
        None
    }

    pub fn status(&self, model_id: &str) -> OfflineModelStatus {
        self.statuses
            .get(model_id)
            .cloned()
            .unwrap_or(OfflineModelStatus::NotDownloaded)
    }

    pub fn start_download(
        &mut self,
        model_id: &str,
        models_dir: PathBuf,
        tx: Sender<BackgroundEvent>,
    ) {
        let Some(spec) = find_model_spec(model_id) else {
            return;
        };
        if matches!(
            self.statuses.get(model_id),
            Some(OfflineModelStatus::Downloading { .. })
        ) {
            return;
        }
        let _ = std::fs::create_dir_all(&models_dir);
        let cancel = Arc::new(AtomicBool::new(false));
        self.cancel_flags.insert(model_id.to_string(), cancel.clone());
        self.statuses.insert(
            model_id.to_string(),
            OfflineModelStatus::Downloading {
                downloaded_bytes: 0,
                total_bytes: spec.approx_bytes,
            },
        );

        let id = spec.id.to_string();
        let url = spec.download_url.to_string();
        let final_path = models_dir.join(spec.file_name);
        let part_path = models_dir.join(format!("{}.part", spec.file_name));
        let fallback_total = spec.approx_bytes;

        thread::spawn(move || {
            let resp = match ureq::get(&url).call() {
                Ok(r) => r,
                Err(e) => {
                    let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                        model_id: id,
                        error: format!("Download request failed: {e}"),
                    });
                    return;
                }
            };
            let total_bytes = resp
                .header("Content-Length")
                .and_then(|s| s.parse::<u64>().ok())
                .unwrap_or(fallback_total);

            let mut file = match std::fs::File::create(&part_path) {
                Ok(f) => f,
                Err(e) => {
                    let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                        model_id: id,
                        error: format!("Cannot write model file: {e}"),
                    });
                    return;
                }
            };

            let mut reader = resp.into_reader();
            let mut buf = vec![0u8; 64 * 1024];
            let mut downloaded: u64 = 0;
            let mut last_report: u64 = 0;

            loop {
                if cancel.load(Ordering::Relaxed) {
                    drop(file);
                    let _ = std::fs::remove_file(&part_path);
                    let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                        model_id: id,
                        error: "Cancelled by user".to_string(),
                    });
                    return;
                }
                match reader.read(&mut buf) {
                    Ok(0) => break,
                    Ok(n) => {
                        if let Err(e) = file.write_all(&buf[..n]) {
                            drop(file);
                            let _ = std::fs::remove_file(&part_path);
                            let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                                model_id: id,
                                error: format!("Disk write error: {e}"),
                            });
                            return;
                        }
                        downloaded += n as u64;
                        if downloaded.saturating_sub(last_report) >= 512 * 1024 {
                            last_report = downloaded;
                            let _ = tx.send(BackgroundEvent::ModelDownloadProgress {
                                model_id: id.clone(),
                                downloaded_bytes: downloaded,
                                total_bytes: total_bytes.max(downloaded),
                            });
                        }
                    }
                    Err(e) => {
                        drop(file);
                        let _ = std::fs::remove_file(&part_path);
                        let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                            model_id: id,
                            error: format!("Network interrupted: {e}"),
                        });
                        return;
                    }
                }
            }

            let _ = file.flush();
            drop(file);
            if let Err(e) = std::fs::rename(&part_path, &final_path) {
                let _ = std::fs::remove_file(&part_path);
                let _ = tx.send(BackgroundEvent::ModelDownloadFailed {
                    model_id: id,
                    error: format!("Failed to finalize model file: {e}"),
                });
                return;
            }
            let _ = tx.send(BackgroundEvent::ModelDownloadFinished {
                model_id: id,
                path: final_path.to_string_lossy().to_string(),
                size_bytes: downloaded,
            });
        });
    }

    pub fn cancel_download(&mut self, model_id: &str) {
        if let Some(flag) = self.cancel_flags.get(model_id) {
            flag.store(true, Ordering::Relaxed);
        }
    }

    pub fn delete_model(&mut self, model_id: &str, models_dir: &Path) {
        if let Some(spec) = find_model_spec(model_id) {
            let _ = std::fs::remove_file(models_dir.join(spec.file_name));
            let _ = std::fs::remove_file(models_dir.join(format!("{}.part", spec.file_name)));
        }
        self.statuses
            .insert(model_id.to_string(), OfflineModelStatus::NotDownloaded);
    }

    pub fn on_progress(&mut self, model_id: String, downloaded_bytes: u64, total_bytes: u64) {
        self.statuses.insert(
            model_id,
            OfflineModelStatus::Downloading {
                downloaded_bytes,
                total_bytes,
            },
        );
    }

    pub fn on_finished(&mut self, model_id: String, path: PathBuf, size_bytes: u64) {
        self.cancel_flags.remove(&model_id);
        self.statuses.insert(
            model_id,
            OfflineModelStatus::Downloaded { path, size_bytes },
        );
    }

    pub fn on_failed(&mut self, model_id: String, error: String) {
        self.cancel_flags.remove(&model_id);
        if error == "Cancelled by user" {
            self.statuses
                .insert(model_id, OfflineModelStatus::NotDownloaded);
        } else {
            self.statuses
                .insert(model_id, OfflineModelStatus::Failed(error));
        }
    }
}

/// Locates a local `whisper-cli.exe` / `whisper-cli` binary for offline GGML speech transcription.
/// Checks: (1) alongside the LumaCut executable, (2) inside `models_dir` and `models_dir/bin`, (3) system `PATH`.
pub fn detect_whisper_cli_binary(models_dir: &Path) -> Option<PathBuf> {
    let candidates: &[&str] = if cfg!(windows) {
        &["whisper-cli.exe", "whisper.exe", "main.exe"]
    } else {
        &["whisper-cli", "whisper"]
    };

    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            for name in candidates {
                let p = dir.join(name);
                if p.is_file() {
                    return Some(p);
                }
            }
            for name in candidates {
                let p = dir.join("whisper").join(name);
                if p.is_file() {
                    return Some(p);
                }
            }
        }
    }

    for sub in [models_dir.to_path_buf(), models_dir.join("bin")] {
        for name in candidates {
            let p = sub.join(name);
            if p.is_file() {
                return Some(p);
            }
        }
    }

    if let Some(path_os) = std::env::var_os("PATH") {
        for dir in std::env::split_paths(&path_os) {
            for name in candidates {
                let p = dir.join(name);
                if p.is_file() {
                    return Some(p);
                }
            }
        }
    }

    None
}

pub fn format_bytes_human(bytes: u64) -> String {
    if bytes >= 1_073_741_824 {
        format!("{:.2} GB", bytes as f64 / 1_073_741_824.0)
    } else if bytes >= 1_048_576 {
        format!("{:.1} MB", bytes as f64 / 1_048_576.0)
    } else if bytes >= 1024 {
        format!("{:.0} KB", bytes as f64 / 1024.0)
    } else {
        format!("{bytes} B")
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn offline_model_catalog_has_whisper_and_gguf_entries() {
        assert!(OFFLINE_MODEL_CATALOG
            .iter()
            .any(|m| m.category == OfflineModelCategory::SpeechWhisper));
        assert!(OFFLINE_MODEL_CATALOG
            .iter()
            .any(|m| m.category == OfflineModelCategory::LocalLlmGguf));
        assert_eq!(format_bytes_human(150 * 1024 * 1024), "150.0 MB");
    }
}

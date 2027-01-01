use crate::catalog::find_effect;
use crate::models::{
    evaluate_clip_transform, resolve_opening_transition, resolve_v1_seam_transition,
    AiProviderKind, ContainerFormat, EasingCurve, EncoderMode, EvaluatedTransform,
    LogoEntrancePreset, MediaAsset, MediaKind, OutroExitMotion, OutroMotion, ProjectDocument,
    RenderJob, RenderRangeMode, ResolvedTransitionSpec, SubtitleCue, TextOverlay, VideoClip,
    VideoCodec, WatermarkPosition,
};
use crate::theme::find_system_unicode_font_path;
use sha2::{Digest, Sha256};
use std::io::{BufRead, BufReader};
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc::{self, Receiver, Sender};
use std::sync::{Arc, Mutex};
use std::thread;

#[cfg(windows)]
use std::os::windows::process::CommandExt;

#[cfg(windows)]
const CREATE_NO_WINDOW: u32 = 0x08000000;

#[derive(Debug, Clone)]
pub struct FfmpegPaths {
    pub available: bool,
    pub ffmpeg: String,
    pub ffprobe: String,
    pub label: String,
}

#[derive(Debug, Clone)]
pub struct LoudnessReport {
    pub integrated_lufs: f32,
    pub loudness_range_lu: f32,
    pub true_peak_db: f32,
}

#[derive(Debug, Clone)]
pub enum BackgroundEvent {
    AssetProbed(MediaAsset),
    ProxyReady {
        source_path: String,
        proxy_path: String,
    },
    ProxyFailed {
        source_path: String,
    },
    ScenesDetected {
        clip_id: String,
        cut_times_ms: Vec<u64>,
    },
    SilencesDetected {
        clip_id: String,
        ranges_ms: Vec<(u64, u64)>,
    },
    LoudnessMeasured {
        report: LoudnessReport,
    },
    AiCommandResult {
        prompt: String,
        summary: String,
        actions_json: Option<String>,
        used_cloud: bool,
    },
    RenderJobProgress {
        job_id: String,
        fraction: f32,
        status: String,
    },
    RenderJobCompleted {
        job_id: String,
        output_path: String,
        verified_bytes: u64,
    },
    RenderJobFailed {
        job_id: String,
        error: String,
    },
    ThumbnailReady {
        source_path: String,
        thumb_path: String,
    },
    ThumbnailFailed {
        source_path: String,
    },
    ModelDownloadProgress {
        model_id: String,
        downloaded_bytes: u64,
        total_bytes: u64,
    },
    ModelDownloadFinished {
        model_id: String,
        path: String,
        size_bytes: u64,
    },
    ModelDownloadFailed {
        model_id: String,
        error: String,
    },
    AiSubtitlesProgress {
        status: String,
    },
    AiSubtitlesReady {
        cues: Vec<SubtitleCue>,
        track_index: usize,
        replace_layer: bool,
        summary: String,
        engine_badge: String,
    },
    AiSubtitlesFailed {
        error: String,
    },
    AiKeyTestResult {
        provider: String,
        ok: bool,
        message: String,
    },
    AiModelsFetched {
        provider: AiProviderKind,
        models: Vec<String>,
        stt_models: Vec<String>,
        error: Option<String>,
    },
}

pub struct FfmpegService {
    pub paths: FfmpegPaths,
    tx: Sender<BackgroundEvent>,
    rx: Receiver<BackgroundEvent>,
    export_cancel: Arc<AtomicBool>,
    active_export_pid: Arc<Mutex<Option<u32>>>,
}

impl FfmpegService {
    pub fn new() -> Self {
        let (tx, rx) = mpsc::channel();
        let paths = detect_ffmpeg_paths();
        Self {
            paths,
            tx,
            rx,
            export_cancel: Arc::new(AtomicBool::new(false)),
            active_export_pid: Arc::new(Mutex::new(None)),
        }
    }

    pub fn sender(&self) -> Sender<BackgroundEvent> {
        self.tx.clone()
    }

    pub fn poll_events(&self) -> Vec<BackgroundEvent> {
        let mut out = Vec::new();
        while let Ok(ev) = self.rx.try_recv() {
            out.push(ev);
        }
        out
    }

    /// Probes media metadata (resolution, duration, fps, codecs, audio channels, hash) on a background thread.
    pub fn probe_asset_async(&self, file_path: PathBuf, kind: MediaKind) {
        let tx = self.tx.clone();
        let ffprobe = self.paths.ffprobe.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        let available = self.paths.available;
        thread::spawn(move || {
            let mut asset = probe_media_sync(&ffprobe, available, &file_path, kind);
            if available && kind != MediaKind::Audio {
                let thumb_path = crate::thumbnails::cached_thumb_path_for(&asset.file_path);
                if extract_thumbnail_ppm_sync(&ffmpeg, &asset.file_path, &thumb_path) {
                    let t_str = thumb_path.to_string_lossy().to_string();
                    asset.thumbnail_path = Some(t_str.clone());
                    let _ = tx.send(BackgroundEvent::ThumbnailReady {
                        source_path: asset.file_path.clone(),
                        thumb_path: t_str,
                    });
                }
            }
            let _ = tx.send(BackgroundEvent::AssetProbed(asset));
        });
    }

    /// Extracts a 320x180 16:9 PPM thumbnail frame asynchronously for Media Pool and Welcome Hub previews.
    pub fn extract_thumbnail_async(&self, source_path: String, out_ppm_path: PathBuf) {
        if !self.paths.available {
            let _ = self.tx.send(BackgroundEvent::ThumbnailFailed { source_path });
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            if extract_thumbnail_ppm_sync(&ffmpeg, &source_path, &out_ppm_path) {
                let _ = tx.send(BackgroundEvent::ThumbnailReady {
                    source_path,
                    thumb_path: out_ppm_path.to_string_lossy().to_string(),
                });
            } else {
                let _ = tx.send(BackgroundEvent::ThumbnailFailed { source_path });
            }
        });
    }

    /// Generates a lightweight 720p H.264 editing proxy with `-threads 2` so laptops never freeze.
    pub fn generate_proxy_720p_async(&self, source_path: String) {
        if !self.paths.available {
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            let proxy_dir = proxy_cache_dir();
            let _ = std::fs::create_dir_all(&proxy_dir);
            let mut hasher = Sha256::new();
            hasher.update(source_path.as_bytes());
            let digest = format!("{:x}", hasher.finalize());
            let proxy_path = proxy_dir.join(format!("proxy_720p_{}.mp4", &digest[..16]));
            let proxy_str = proxy_path.to_string_lossy().to_string();

            if proxy_path.exists()
                && std::fs::metadata(&proxy_path)
                    .map(|m| m.len() > 20_000)
                    .unwrap_or(false)
            {
                let _ = tx.send(BackgroundEvent::ProxyReady {
                    source_path,
                    proxy_path: proxy_str,
                });
                return;
            }

            let mut cmd = hidden_command(&ffmpeg);
            cmd.args([
                "-y",
                "-threads",
                "2",
                "-i",
                &source_path,
                "-vf",
                "scale='min(1280,iw)':'min(720,ih)':force_original_aspect_ratio=decrease,scale=trunc(iw/2)*2:trunc(ih/2)*2",
                "-c:v",
                "libx264",
                "-preset",
                "ultrafast",
                "-crf",
                "24",
                "-g",
                "30",
                "-pix_fmt",
                "yuv420p",
                "-c:a",
                "aac",
                "-b:a",
                "128k",
                "-movflags",
                "+faststart",
                &proxy_str,
            ]);
            let ok = cmd.output().map(|o| o.status.success()).unwrap_or(false)
                && std::fs::metadata(&proxy_path)
                    .map(|m| m.len() > 20_000)
                    .unwrap_or(false);
            if ok {
                let _ = tx.send(BackgroundEvent::ProxyReady {
                    source_path,
                    proxy_path: proxy_str,
                });
            } else {
                let _ = std::fs::remove_file(&proxy_path);
                let _ = tx.send(BackgroundEvent::ProxyFailed { source_path });
            }
        });
    }

    /// Runs local FFmpeg `scdet` scene-change detection on a clip without touching the original file.
    pub fn detect_scenes_async(&self, file_path: String, clip_id: String) {
        if !self.paths.available {
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            let mut cmd = hidden_command(&ffmpeg);
            cmd.args([
                "-threads",
                "2",
                "-i",
                &file_path,
                "-vf",
                "scdet=threshold=14",
                "-f",
                "null",
                "-",
            ]);
            let mut cuts = Vec::new();
            if let Ok(out) = cmd.output() {
                let stderr = String::from_utf8_lossy(&out.stderr);
                for line in stderr.lines() {
                    if let Some(pos) = line.find("lavfi.scd.time:") {
                        let rest = line[pos + "lavfi.scd.time:".len()..].trim();
                        let num = rest.split_whitespace().next().unwrap_or("");
                        if let Ok(sec) = num.parse::<f64>() {
                            if sec > 0.3 {
                                cuts.push((sec * 1000.0).round() as u64);
                            }
                        }
                    }
                }
            }
            cuts.sort_unstable();
            cuts.dedup();
            let _ = tx.send(BackgroundEvent::ScenesDetected {
                clip_id,
                cut_times_ms: cuts,
            });
        });
    }

    /// Runs local FFmpeg `silencedetect` to identify dead-space / silent pauses for jump-cut editing.
    pub fn detect_silences_async(&self, file_path: String, clip_id: String) {
        if !self.paths.available {
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            let mut cmd = hidden_command(&ffmpeg);
            cmd.args([
                "-threads",
                "2",
                "-i",
                &file_path,
                "-af",
                "silencedetect=noise=-32dB:d=0.65",
                "-f",
                "null",
                "-",
            ]);
            let mut ranges = Vec::new();
            let mut open_start: Option<u64> = None;
            if let Ok(out) = cmd.output() {
                let stderr = String::from_utf8_lossy(&out.stderr);
                for line in stderr.lines() {
                    if let Some(p) = line.find("silence_start:") {
                        let tok = line[p + 14..].trim().split_whitespace().next().unwrap_or("");
                        if let Ok(s) = tok.parse::<f64>() {
                            open_start = Some((s * 1000.0).round() as u64);
                        }
                    } else if let Some(p) = line.find("silence_end:") {
                        let tok = line[p + 12..].trim().split_whitespace().next().unwrap_or("");
                        if let (Some(st), Ok(en)) = (open_start.take(), tok.parse::<f64>()) {
                            let end_ms = (en * 1000.0).round() as u64;
                            if end_ms > st + 250 {
                                ranges.push((st, end_ms));
                            }
                        }
                    }
                }
            }
            let _ = tx.send(BackgroundEvent::SilencesDetected {
                clip_id,
                ranges_ms: ranges,
            });
        });
    }

    /// Measures broadcast BS.1770-1 Loudness (LUFS, LRA, True Peak) using FFmpeg `ebur128`.
    pub fn measure_loudness_async(&self, file_path: String) {
        if !self.paths.available {
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            let mut cmd = hidden_command(&ffmpeg);
            cmd.args([
                "-threads",
                "2",
                "-i",
                &file_path,
                "-af",
                "ebur128=peak=true",
                "-f",
                "null",
                "-",
            ]);
            let mut integrated = -18.0_f32;
            let mut lra = 6.0_f32;
            let mut peak = -1.5_f32;
            if let Ok(out) = cmd.output() {
                let stderr = String::from_utf8_lossy(&out.stderr);
                for line in stderr.lines() {
                    let t = line.trim();
                    if let Some(rest) = t.strip_prefix("I:") {
                        if let Some(v) = rest.trim().split_whitespace().next() {
                            if let Ok(parsed) = v.parse::<f32>() {
                                integrated = parsed;
                            }
                        }
                    } else if let Some(rest) = t.strip_prefix("LRA:") {
                        if let Some(v) = rest.trim().split_whitespace().next() {
                            if let Ok(parsed) = v.parse::<f32>() {
                                lra = parsed;
                            }
                        }
                    } else if let Some(rest) = t.strip_prefix("Peak:") {
                        if let Some(v) = rest.trim().split_whitespace().next() {
                            if let Ok(parsed) = v.parse::<f32>() {
                                peak = parsed;
                            }
                        }
                    }
                }
            }
            let _ = tx.send(BackgroundEvent::LoudnessMeasured {
                report: LoudnessReport {
                    integrated_lufs: integrated,
                    loudness_range_lu: lra,
                    true_peak_db: peak,
                },
            });
        });
    }

    pub fn cancel_export(&self) {
        self.export_cancel.store(true, Ordering::SeqCst);
        if let Ok(guard) = self.active_export_pid.lock() {
            if let Some(pid) = *guard {
                kill_process_by_pid(pid);
            }
        }
    }

    /// Executes a Deliver Render Queue job from ORIGINAL high-resolution source files
    /// and validates the output file exists on disk with non-zero bytes before completing.
    pub fn start_render_job_async(&self, doc: ProjectDocument, job: RenderJob) {
        self.export_cancel.store(false, Ordering::SeqCst);
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        let available = self.paths.available;
        let cancel_flag = self.export_cancel.clone();
        let pid_slot = self.active_export_pid.clone();

        thread::spawn(move || {
            let job_id = job.id.clone();
            if !available {
                let _ = tx.send(BackgroundEvent::RenderJobFailed {
                    job_id,
                    error: "FFmpeg binary not found beside LumaCut.exe or on Windows PATH."
                        .to_string(),
                });
                return;
            }
            let seq = doc.active_seq();
            if seq.video_clips.is_empty() && seq.audio_clips.is_empty() {
                let _ = tx.send(BackgroundEvent::RenderJobFailed {
                    job_id,
                    error: "Timeline is empty. Add media before rendering.".to_string(),
                });
                return;
            }

            let out_path = PathBuf::from(&job.output_path);
            if let Some(parent) = out_path.parent() {
                if !parent.as_os_str().is_empty() {
                    let _ = std::fs::create_dir_all(parent);
                }
            }

            let use_hw = !matches!(job.encoder_mode, EncoderMode::SoftwareCpu);
            let mut args = build_render_ffmpeg_args(&doc, &job, use_hw);
            let total_ms = match job.range_mode {
                RenderRangeMode::InOutRange if job.out_ms > job.in_ms => job.out_ms - job.in_ms,
                _ => seq.total_duration_ms().max(500),
            };

            let _ = tx.send(BackgroundEvent::RenderJobProgress {
                job_id: job_id.clone(),
                fraction: 0.04,
                status: format!("Starting {} render…", job.codec.label()),
            });

            let run_once = |cmd_args: &[String]| -> Result<(), String> {
                let mut cmd = hidden_command(&ffmpeg);
                cmd.args(cmd_args)
                    .stdout(Stdio::null())
                    .stderr(Stdio::piped());

                let mut child = cmd
                    .spawn()
                    .map_err(|e| format!("Failed to start FFmpeg: {e}"))?;
                if let Ok(mut g) = pid_slot.lock() {
                    *g = Some(child.id());
                }

                let mut last_err_line = String::new();
                if let Some(stderr) = child.stderr.take() {
                    let reader = BufReader::new(stderr);
                    for line in reader.lines().map_while(Result::ok) {
                        if cancel_flag.load(Ordering::SeqCst) {
                            let _ = child.kill();
                            break;
                        }
                        if let Some(ms) = parse_ffmpeg_time_ms(&line) {
                            let frac = (ms as f32 / total_ms as f32).clamp(0.05, 0.98);
                            let _ = tx.send(BackgroundEvent::RenderJobProgress {
                                job_id: job_id.clone(),
                                fraction: frac,
                                status: format!("Rendering… {}%", (frac * 100.0).round() as u32),
                            });
                        }
                        if !line.trim().is_empty() {
                            last_err_line = line;
                        }
                    }
                }

                let status = child
                    .wait()
                    .map_err(|e| format!("FFmpeg wait error: {e}"))?;
                if let Ok(mut g) = pid_slot.lock() {
                    *g = None;
                }
                if cancel_flag.load(Ordering::SeqCst) {
                    return Err("Render cancelled by user.".to_string());
                }
                if !status.success() {
                    return Err(format!("FFmpeg failed: {last_err_line}"));
                }
                Ok(())
            };

            let mut result = run_once(&args);
            // Automatic CPU software fallback if Auto mode tried a GPU encoder unsupported on this machine
            if result.is_err()
                && !cancel_flag.load(Ordering::SeqCst)
                && matches!(job.encoder_mode, EncoderMode::Auto)
                && !job.format.is_audio_only()
            {
                let _ = tx.send(BackgroundEvent::RenderJobProgress {
                    job_id: job_id.clone(),
                    fraction: 0.08,
                    status: "Switching to CPU software encoder…".to_string(),
                });
                args = build_render_ffmpeg_args(&doc, &job, false);
                result = run_once(&args);
            }

            match result {
                Ok(()) => {
                    // Strict post-render file verification: NEVER claim success without a valid file on disk!
                    match std::fs::metadata(&out_path) {
                        Ok(meta) if meta.len() > 256 => {
                            let _ = tx.send(BackgroundEvent::RenderJobCompleted {
                                job_id,
                                output_path: job.output_path,
                                verified_bytes: meta.len(),
                            });
                        }
                        _ => {
                            let _ = tx.send(BackgroundEvent::RenderJobFailed {
                                job_id,
                                error: "FFmpeg finished but output file was missing or empty."
                                    .to_string(),
                            });
                        }
                    }
                }
                Err(error) => {
                    let _ = tx.send(BackgroundEvent::RenderJobFailed { job_id, error });
                }
            }
        });
    }
}

/// Builds a complete FFmpeg argument list compiling multi-track video, Color Nodes, VFX Nodes,
/// Cropping, 50 Transitions, 60 Effects, Fairlight Audio DSP racks, Watermark, and Color Space metadata.
pub fn build_render_ffmpeg_args(
    doc: &ProjectDocument,
    job: &RenderJob,
    prefer_hw_encoder: bool,
) -> Vec<String> {
    let seq = doc.active_seq();
    let placed = seq.placed_video_clips();
    let out_w = (job.width / 2 * 2).max(320);
    let out_h = (job.height / 2 * 2).max(240);
    let fps = job.fps.clamp(24, 60);

    let mut args = vec!["-y".to_string(), "-hide_banner".to_string()];

    // Audio-only export mode (WAV / MP3 / AAC)
    if job.format.is_audio_only() {
        let mut input_idx = 0usize;
        let mut mix_labels = Vec::new();
        let mut filter_parts = Vec::new();
        for ac in &seq.audio_clips {
            if ac.is_muted {
                continue;
            }
            args.push("-i".to_string());
            args.push(ac.file_path.clone());
            let mut af = vec![format!("volume={:.2}", ac.volume.clamp(0.0, 2.0))];
            if let Some(ch) = seq.audio_channels.get(ac.track_index) {
                if !ch.muted {
                    af.extend(ch.compile_af());
                }
            }
            if ac.start_time_ms > 0 {
                af.push(format!("adelay={}|{}", ac.start_time_ms, ac.start_time_ms));
            }
            let lbl = format!("amix{input_idx}");
            filter_parts.push(format!("[{input_idx}:a]{}[{lbl}]", af.join(",")));
            mix_labels.push(format!("[{lbl}]"));
            input_idx += 1;
        }
        if mix_labels.is_empty() {
            if let Some(first_v) = placed.first() {
                args.push("-i".to_string());
                args.push(first_v.clip.file_path.clone());
                args.push("-vn".to_string());
            }
        } else {
            let mut graph = filter_parts.join(";");
            graph.push_str(&format!(
                ";{}amix=inputs={}:normalize=0[aout]",
                mix_labels.join(""),
                mix_labels.len()
            ));
            args.push("-filter_complex".to_string());
            args.push(graph);
            args.push("-map".to_string());
            args.push("[aout]".to_string());
        }
        args.push("-ar".to_string());
        args.push(job.audio_sample_rate.to_string());
        match job.format {
            ContainerFormat::Wav => {
                args.push("-c:a".to_string());
                args.push("pcm_s16le".to_string());
            }
            ContainerFormat::Mp3 => {
                args.push("-c:a".to_string());
                args.push("libmp3lame".to_string());
                args.push("-b:a".to_string());
                args.push(format!("{}k", job.audio_bitrate_kbps));
            }
            _ => {
                args.push("-c:a".to_string());
                args.push("aac".to_string());
                args.push("-b:a".to_string());
                args.push(format!("{}k", job.audio_bitrate_kbps));
            }
        }
        args.push(job.output_path.clone());
        return args;
    }

    let mut v1_clips: Vec<_> = placed
        .iter()
        .filter(|p| p.clip.track_index == 0 && !seq.disabled_video_tracks.contains(&0))
        .collect();
    let mut overlay_clips: Vec<_> = placed
        .iter()
        .filter(|p| p.clip.track_index > 0 && !seq.disabled_video_tracks.contains(&p.clip.track_index))
        .collect();
    overlay_clips.sort_by_key(|p| p.clip.track_index);

    if v1_clips.is_empty() && !overlay_clips.is_empty() {
        v1_clips.push(overlay_clips.remove(0));
    }

    let mut input_idx = 0usize;
    let mut filter_parts = Vec::<String>::new();
    let mut v1_labels = Vec::<(String, u64)>::new();
    let mut audio_mix_labels = Vec::<String>::new();

    // Resolve opening incoming transition (Clip 0) and exact seam transitions (Clip i -> Clip i+1)
    // using the same single-source-of-truth resolver as live preview (eliminates off-by-one shifts).
    let v1_opening = v1_clips
        .first()
        .and_then(|p| resolve_opening_transition(&p.clip));
    let v1_seams: Vec<Option<ResolvedTransitionSpec>> = v1_clips
        .windows(2)
        .map(|w| resolve_v1_seam_transition(&w[0].clip, &w[1].clip))
        .collect();
    let v1_durations_ms: Vec<u64> = v1_clips.iter().map(|p| p.clip.duration_ms()).collect();
    let v1_audio_schedule =
        compute_xfade_audio_schedule(&v1_durations_ms, &v1_seams, v1_opening.as_ref());

    for (clip_i, p) in v1_clips.iter().enumerate() {
        let c = &p.clip;
        let idx = input_idx;
        input_idx += 1;

        if c.is_freeze_frame {
            args.push("-loop".to_string());
            args.push("1".to_string());
            args.push("-t".to_string());
            args.push(format!("{:.3}", c.duration_ms() as f64 / 1000.0));
            args.push("-i".to_string());
            args.push(c.file_path.clone());
        } else {
            args.push("-ss".to_string());
            args.push(format!("{:.3}", c.trim_start_ms as f64 / 1000.0));
            args.push("-t".to_string());
            args.push(format!(
                "{:.3}",
                c.trim_end_ms.saturating_sub(c.trim_start_ms).max(100) as f64 / 1000.0
            ));
            args.push("-i".to_string());
            args.push(c.file_path.clone());
        }

        let eval = evaluate_clip_transform(c, 0);
        let mut vf = vec![format!(
            "scale={out_w}:{out_h}:force_original_aspect_ratio=decrease,pad={out_w}:{out_h}:(ow-iw)/2:(oh-ih)/2:black,setsar=1,fps={fps},settb=AVTB"
        )];
        if (c.speed - 1.0).abs() > 0.02 {
            vf.push(format!("setpts=PTS/{:.3}", c.speed.clamp(0.25, 4.0)));
        }
        if c.flip_h {
            vf.push("hflip".to_string());
        }
        if c.flip_v {
            vf.push("vflip".to_string());
        }
        if c.is_reversed {
            vf.push("reverse".to_string());
        }
        if c.crop_left > 0.005 || c.crop_right > 0.005 || c.crop_top > 0.005 || c.crop_bottom > 0.005 {
            let cw = (1.0 - c.crop_left - c.crop_right).clamp(0.15, 1.0);
            let ch = (1.0 - c.crop_top - c.crop_bottom).clamp(0.15, 1.0);
            vf.push(format!(
                "crop=iw*{cw:.3}:ih*{ch:.3}:iw*{:.3}:ih*{:.3},scale={out_w}:{out_h}:force_original_aspect_ratio=decrease,pad={out_w}:{out_h}:(ow-iw)/2:(oh-ih)/2:black",
                c.crop_left.clamp(0.0, 0.8),
                c.crop_top.clamp(0.0, 0.8)
            ));
        }
        if (c.brightness).abs() > 0.01
            || (c.contrast - 1.0).abs() > 0.01
            || (c.saturation - 1.0).abs() > 0.01
        {
            vf.push(format!(
                "eq=brightness={:.3}:contrast={:.3}:saturation={:.3}",
                c.brightness.clamp(-0.6, 0.6),
                c.contrast.clamp(0.2, 2.5),
                c.saturation.clamp(0.0, 2.5)
            ));
        }
        if c.keyframes.len() >= 2
            && c.keyframes
                .iter()
                .any(|k| (k.rotation_deg - eval.rotation_deg).abs() > 0.25)
        {
            let rot_expr =
                compile_keyframe_time_expr(c, 0.0, |ev| ev.rotation_deg.to_radians());
            vf.push(format!("rotate='{rot_expr}':fillcolor=black"));
        } else if eval.rotation_deg.abs() > 0.5 {
            let rad = eval.rotation_deg.to_radians();
            vf.push(format!("rotate={rad:.4}:fillcolor=black"));
        }
        if let Some(ck_vf) = c.build_chroma_key_vf() {
            vf.push(format!("format=rgba,{ck_vf}"));
        }
        if !c.effect_bypass {
            if let Some(fx) = find_effect(c.effect_id.as_deref()) {
                vf.push(fx.ffmpeg_vf.to_string());
            }
        }
        if c.sharpen_amount > 0.02 {
            let amt = (c.sharpen_amount * 2.2).clamp(0.1, 2.5);
            vf.push(format!("unsharp=5:5:{amt:.2}:5:5:0.0"));
        }
        if c.blur_amount > 0.02 {
            let sig = (c.blur_amount * 12.0).clamp(0.4, 15.0);
            vf.push(format!("gblur=sigma={sig:.2}"));
        }
        if c.vignette_amount > 0.02 {
            let ang = (0.25 + c.vignette_amount * 1.1).clamp(0.25, 1.45);
            vf.push(format!("vignette=angle={ang:.2}"));
        }
        if c.temperature.abs() > 0.02 || c.tint.abs() > 0.02 {
            let rm = (c.temperature * 0.18 + c.tint * 0.06).clamp(-0.6, 0.6);
            let gm = (-c.tint * 0.14).clamp(-0.6, 0.6);
            let bm = (-c.temperature * 0.18 + c.tint * 0.06).clamp(-0.6, 0.6);
            vf.push(format!("colorbalance=rm={rm:.3}:gm={gm:.3}:bm={bm:.3}"));
        }
        // Compile Color Node Graph & VFX Node Graph directly into export!
        vf.extend(c.color_graph.compile_vf());
        vf.extend(c.vfx_graph.compile_vf());
        // Apply first-clip opening incoming transition (e.g. Fade In / Dip from White)
        if clip_i == 0 {
            if let Some(ref op) = v1_opening {
                if lookup_xfade_name(&op.transition_id).is_some() {
                    let d_s = (op.duration_ms as f64 / 1000.0)
                        .clamp(0.10, ((c.duration_ms() as f64 / 1000.0) * 0.45).max(0.10));
                    if op.transition_id == "tr_fadewhite" || op.transition_id == "tr_fadefast" {
                        vf.push(format!("fade=t=in:st=0:d={d_s:.3}:c=white"));
                    } else {
                        vf.push(format!("fade=t=in:st=0:d={d_s:.3}"));
                    }
                }
            }
        }
        vf.push("format=yuv420p".to_string());

        let v_lbl = format!("vbase{idx}");
        filter_parts.push(format!("[{idx}:v]{}[{v_lbl}]", vf.join(",")));
        v1_labels.push((v_lbl, c.duration_ms()));

        if c.has_audio_stream && !c.is_muted && !doc.mute_all_imported_videos && !seq.master_muted {
            let mut af = vec![format!("volume={:.2}", c.volume.clamp(0.0, 2.0))];
            if (c.speed - 1.0).abs() > 0.02 {
                af.extend(build_atempo_chain(c.speed.clamp(0.25, 4.0)));
            }
            if c.is_reversed {
                af.push("areverse".to_string());
            }
            if c.voice_cleanup {
                af.push("highpass=f=85,afftdn=nf=-25,loudnorm=I=-16:TP=-1.5:LRA=11".to_string());
            }
            if let Some(ch0) = seq.audio_channels.first() {
                if !ch0.muted {
                    af.extend(ch0.compile_af());
                }
            }
            let sched = v1_audio_schedule
                .get(clip_i)
                .copied()
                .unwrap_or((p.start_ms, 0, 0));
            let clip_dur_s = (c.duration_ms() as f64) / 1000.0;
            if sched.1 >= 80 {
                let d_in = (sched.1 as f64 / 1000.0).min(clip_dur_s * 0.45);
                if d_in >= 0.05 {
                    af.push(format!("afade=t=in:st=0:d={d_in:.3}"));
                }
            }
            if sched.2 >= 80 {
                let d_out = (sched.2 as f64 / 1000.0).min(clip_dur_s * 0.45);
                let st_out = (clip_dur_s - d_out).max(0.0);
                if d_out >= 0.05 {
                    af.push(format!("afade=t=out:st={st_out:.3}:d={d_out:.3}"));
                }
            }
            if sched.0 > 0 {
                af.push(format!("adelay={}|{}", sched.0, sched.0));
            }
            let a_lbl = format!("vaud{idx}");
            filter_parts.push(format!("[{idx}:a]{}[{a_lbl}]", af.join(",")));
            audio_mix_labels.push(format!("[{a_lbl}]"));
        }
    }

    let mut current_v = if v1_labels.len() == 1 {
        v1_labels[0].0.clone()
    } else {
        let mut acc_lbl = v1_labels[0].0.clone();
        let mut acc_dur_s = v1_labels[0].1 as f64 / 1000.0;
        for (step, seam_opt) in v1_seams.iter().enumerate() {
            let (ref next_lbl, next_dur_ms) = v1_labels[step + 1];
            let next_dur_s = next_dur_ms as f64 / 1000.0;
            let out_lbl = format!("vx{step}");
            if let Some(seam) = seam_opt {
                if let Some(tr_name) = lookup_xfade_name(&seam.transition_id) {
                    let max_d = (acc_dur_s.min(next_dur_s) * 0.45).max(0.0);
                    if max_d >= 0.10 {
                        let d_s = (seam.duration_ms as f64 / 1000.0).clamp(0.10, max_d);
                        let offset_s = (acc_dur_s - d_s).max(0.0);
                        let xf = format_xfade_filter(tr_name, d_s, offset_s, seam.easing);
                        filter_parts.push(format!("[{acc_lbl}][{next_lbl}]{xf}[{out_lbl}]"));
                        acc_dur_s += next_dur_s - d_s;
                        acc_lbl = out_lbl;
                        continue;
                    }
                }
            }
            filter_parts.push(format!(
                "[{acc_lbl}][{next_lbl}]concat=n=2:v=1:a=0[{out_lbl}]"
            ));
            acc_dur_s += next_dur_s;
            acc_lbl = out_lbl;
        }
        acc_lbl
    };

    // Multi-track Video Overlays (V2+)
    for (ov_i, p) in overlay_clips.iter().enumerate() {
        let c = &p.clip;
        let idx = input_idx;
        input_idx += 1;
        args.push("-ss".to_string());
        args.push(format!("{:.3}", c.trim_start_ms as f64 / 1000.0));
        args.push("-t".to_string());
        args.push(format!(
            "{:.3}",
            c.trim_end_ms.saturating_sub(c.trim_start_ms).max(100) as f64 / 1000.0
        ));
        args.push("-i".to_string());
        args.push(c.file_path.clone());

        let eval = evaluate_clip_transform(c, 0);
        let ov_w = ((out_w as f32) * eval.scale.clamp(0.1, 2.0)).round() as u32;
        let ov_h = ((out_h as f32) * eval.scale.clamp(0.1, 2.0)).round() as u32;
        let ov_w = (ov_w / 2 * 2).max(16);
        let ov_h = (ov_h / 2 * 2).max(16);
        let start_s = p.start_ms as f64 / 1000.0;
        let end_s = p.end_ms as f64 / 1000.0;

        let mut ov_vf = vec![format!(
            "scale={ov_w}:{ov_h}:force_original_aspect_ratio=decrease,fps={fps}"
        )];
        if (c.speed - 1.0).abs() > 0.02 {
            ov_vf.push(format!("setpts=PTS/{:.3}", c.speed.clamp(0.25, 4.0)));
        }
        if c.flip_h {
            ov_vf.push("hflip".to_string());
        }
        if c.flip_v {
            ov_vf.push("vflip".to_string());
        }
        if c.is_reversed {
            ov_vf.push("reverse".to_string());
        }
        if (c.brightness).abs() > 0.01
            || (c.contrast - 1.0).abs() > 0.01
            || (c.saturation - 1.0).abs() > 0.01
        {
            ov_vf.push(format!(
                "eq=brightness={:.3}:contrast={:.3}:saturation={:.3}",
                c.brightness.clamp(-0.6, 0.6),
                c.contrast.clamp(0.2, 2.5),
                c.saturation.clamp(0.0, 2.5)
            ));
        }
        if !c.effect_bypass {
            if let Some(fx) = find_effect(c.effect_id.as_deref()) {
                ov_vf.push(fx.ffmpeg_vf.to_string());
            }
        }
        if c.sharpen_amount > 0.02 {
            let amt = (c.sharpen_amount * 2.2).clamp(0.1, 2.5);
            ov_vf.push(format!("unsharp=5:5:{amt:.2}:5:5:0.0"));
        }
        if c.blur_amount > 0.02 {
            let sig = (c.blur_amount * 12.0).clamp(0.4, 15.0);
            ov_vf.push(format!("gblur=sigma={sig:.2}"));
        }
        if c.temperature.abs() > 0.02 || c.tint.abs() > 0.02 {
            let rm = (c.temperature * 0.18 + c.tint * 0.06).clamp(-0.6, 0.6);
            let gm = (-c.tint * 0.14).clamp(-0.6, 0.6);
            let bm = (-c.temperature * 0.18 + c.tint * 0.06).clamp(-0.6, 0.6);
            ov_vf.push(format!("colorbalance=rm={rm:.3}:gm={gm:.3}:bm={bm:.3}"));
        }
        ov_vf.push("format=rgba".to_string());
        ov_vf.push(format!("setpts=PTS-STARTPTS+{start_s:.3}/TB"));
        if let Some(ck_vf) = c.build_chroma_key_vf() {
            ov_vf.push(ck_vf);
        }
        if c.keyframes.len() >= 2
            && c.keyframes
                .iter()
                .any(|k| (k.rotation_deg - eval.rotation_deg).abs() > 0.25)
        {
            let rot_expr =
                compile_keyframe_time_expr(c, start_s, |ev| ev.rotation_deg.to_radians());
            ov_vf.push(format!("rotate='{rot_expr}':fillcolor=none"));
        } else if eval.rotation_deg.abs() > 0.5 {
            let rad = eval.rotation_deg.to_radians();
            ov_vf.push(format!("rotate={rad:.4}:fillcolor=none"));
        }
        if eval.opacity < 0.99 {
            ov_vf.push(format!(
                "colorchannelmixer=aa={:.2}",
                eval.opacity.clamp(0.0, 1.0)
            ));
        }
        ov_vf.extend(c.color_graph.compile_vf());
        ov_vf.extend(c.vfx_graph.compile_vf());

        let ov_lbl = format!("ovsrc{ov_i}");
        let comp_lbl = format!("ovcomp{ov_i}");
        filter_parts.push(format!("[{idx}:v]{}[{ov_lbl}]", ov_vf.join(",")));
        let x_expr = if c.keyframes.len() >= 2
            && c.keyframes
                .iter()
                .any(|k| (k.offset_x_norm - eval.offset_x_norm).abs() > 0.002)
        {
            let kx =
                compile_keyframe_time_expr(c, start_s, |ev| ev.offset_x_norm.clamp(0.0, 1.0));
            format!("'(W*({kx})-w/2)'")
        } else {
            format!("(W*{:.3}-w/2)", eval.offset_x_norm.clamp(0.0, 1.0))
        };
        let y_expr = if c.keyframes.len() >= 2
            && c.keyframes
                .iter()
                .any(|k| (k.offset_y_norm - eval.offset_y_norm).abs() > 0.002)
        {
            let ky =
                compile_keyframe_time_expr(c, start_s, |ev| ev.offset_y_norm.clamp(0.0, 1.0));
            format!("'(H*({ky})-h/2)'")
        } else {
            format!("(H*{:.3}-h/2)", eval.offset_y_norm.clamp(0.0, 1.0))
        };
        filter_parts.push(format!(
            "[{current_v}][{ov_lbl}]overlay=x={x_expr}:y={y_expr}:enable='between(t,{start_s:.3},{end_s:.3})':eof_action=pass[{comp_lbl}]"
        ));
        current_v = comp_lbl;
    }

    // Audio Track Clips (A1..An) with Fairlight Channel Strip DSP racks
    for (ai, ac) in seq.audio_clips.iter().enumerate() {
        let ch_muted = seq
            .audio_channels
            .get(ac.track_index)
            .map(|c| c.muted)
            .unwrap_or(false);
        if ac.is_muted || ch_muted || seq.master_muted {
            continue;
        }
        let idx = input_idx;
        input_idx += 1;
        args.push("-i".to_string());
        args.push(ac.file_path.clone());
        let mut af = vec![format!("volume={:.2}", ac.volume.clamp(0.0, 2.0))];
        if ac.fade_in_ms > 50 {
            af.push(format!("afade=t=in:st=0:d={:.2}", ac.fade_in_ms as f64 / 1000.0));
        }
        if ac.fade_out_ms > 50 && ac.duration_ms > ac.fade_out_ms {
            let st = (ac.duration_ms - ac.fade_out_ms) as f64 / 1000.0;
            af.push(format!(
                "afade=t=out:st={st:.2}:d={:.2}",
                ac.fade_out_ms as f64 / 1000.0
            ));
        }
        if let Some(ch) = seq.audio_channels.get(ac.track_index) {
            af.extend(ch.compile_af());
        }
        if ac.start_time_ms > 0 {
            af.push(format!("adelay={}|{}", ac.start_time_ms, ac.start_time_ms));
        }
        let a_lbl = format!("aud{ai}");
        filter_parts.push(format!("[{idx}:a]{}[{a_lbl}]", af.join(",")));
        audio_mix_labels.push(format!("[{a_lbl}]"));
    }

    let unicode_font_opt = ffmpeg_drawtext_fontfile_opt();

    // Brand Watermark Burn-In
    if doc.watermark.enabled && !doc.watermark.text.trim().is_empty() {
        let clean = doc
            .watermark
            .text
            .trim()
            .replace('\'', "")
            .replace(':', "\\:");
        let (x, y) = match doc.watermark.position {
            WatermarkPosition::TopLeft => ("24", "24"),
            WatermarkPosition::TopRight => ("w-tw-24", "24"),
            WatermarkPosition::BottomLeft => ("24", "h-th-24"),
            WatermarkPosition::BottomRight => ("w-tw-24", "h-th-24"),
            WatermarkPosition::Center => ("(w-tw)/2", "(h-th)/2"),
        };
        let alpha = doc.watermark.opacity.clamp(0.1, 1.0);
        let sz = doc.watermark.font_size.clamp(14.0, 72.0).round() as u32;
        let wm_lbl = "vwm".to_string();
        filter_parts.push(format!(
            "[{current_v}]drawtext=text='{clean}'{unicode_font_opt}:fontcolor=white@{alpha:.2}:fontsize={sz}:x={x}:y={y}[{wm_lbl}]"
        ));
        current_v = wm_lbl;
    }

    // Standalone Persistent Channel Logo Overlay Composite (with animated entrance scale & rotation)
    if doc.logo_overlay.enabled {
        if let Some(ref lp) = doc.logo_overlay.logo_path {
            if std::path::Path::new(lp).exists() {
                let logo_in = input_idx;
                input_idx += 1;
                let s0 = doc.logo_overlay.entrance_start_scale.clamp(0.10, 2.50);
                let r0 = doc.logo_overlay.entrance_start_rotation_deg.clamp(-360.0, 360.0);
                let needs_anim = doc.logo_overlay.entrance_preset != LogoEntrancePreset::None
                    || (s0 - 1.0).abs() > 0.01
                    || r0.abs() > 0.5;
                if needs_anim {
                    let total_s = (seq.total_duration_ms().max(2_000) as f64) / 1000.0;
                    args.push("-loop".to_string());
                    args.push("1".to_string());
                    args.push("-framerate".to_string());
                    args.push(fps.to_string());
                    args.push("-t".to_string());
                    args.push(format!("{total_s:.3}"));
                }
                args.push("-i".to_string());
                args.push(lp.clone());
                let side = ((out_h as f32) * doc.logo_overlay.scale.clamp(0.05, 0.50))
                    .round()
                    .clamp(24.0, (out_h as f32) * 0.52) as u32;
                let side = (side / 2 * 2).max(24);
                let half_s = side / 2;
                let alpha = doc.logo_overlay.opacity.clamp(0.10, 1.0);
                let (lx, ly) = match doc.logo_overlay.position {
                    WatermarkPosition::TopLeft => {
                        (format!("28+{half_s}-w/2"), format!("28+{half_s}-h/2"))
                    }
                    WatermarkPosition::TopRight => {
                        (format!("W-28-{half_s}-w/2"), format!("28+{half_s}-h/2"))
                    }
                    WatermarkPosition::BottomLeft => {
                        (format!("28+{half_s}-w/2"), format!("H-28-{half_s}-h/2"))
                    }
                    WatermarkPosition::BottomRight => {
                        (format!("W-28-{half_s}-w/2"), format!("H-28-{half_s}-h/2"))
                    }
                    WatermarkPosition::Center => {
                        ("(W-w)/2".to_string(), "(H-h)/2".to_string())
                    }
                };
                let logo_vf = build_logo_entrance_vf(
                    side,
                    alpha,
                    doc.logo_overlay.entrance_preset,
                    s0,
                    r0,
                    doc.logo_overlay.entrance_duration_ms,
                    0.0,
                );
                filter_parts.push(format!("[{logo_in}:v]{logo_vf}[vlogo_src]"));
                filter_parts.push(format!(
                    "[{current_v}][vlogo_src]overlay=x='{lx}':y='{ly}':eof_action=pass[vlogo_out]"
                ));
                current_v = "vlogo_out".to_string();
            }
        }
    }

    // Titles & Custom YouTube/Instagram Outros Burn-In (T1..Tn) with WYSIWYG entrance/exit motion
    for (ti, ov) in seq.text_overlays.iter().take(48).enumerate() {
        if seq.hidden_title_tracks.contains(&ov.track_index) {
            continue;
        }
        let st = ov.start_time_ms as f64 / 1000.0;
        let en = (ov.start_time_ms + ov.duration_ms.max(250)) as f64 / 1000.0;
        let drawtext_filters = build_animated_title_drawtext_filters(ov, &unicode_font_opt);
        for (pass_i, dt_filter) in drawtext_filters.into_iter().enumerate() {
            let t_lbl = format!("vtxt{ti}_{pass_i}");
            filter_parts.push(format!("[{current_v}]{dt_filter}[{t_lbl}]"));
            current_v = t_lbl;
        }

        // Custom Outro Uploaded Channel Logo Composite (with animated entrance scale & rotation)
        if let Some(ref outro) = ov.outro {
            if let Some(ref lp) = outro.logo_path {
                if std::path::Path::new(lp).exists() {
                    let outro_logo_in = input_idx;
                    input_idx += 1;
                    let outro_dur_s = (ov.duration_ms.max(250) as f64) / 1000.0;
                    args.push("-loop".to_string());
                    args.push("1".to_string());
                    args.push("-framerate".to_string());
                    args.push(fps.to_string());
                    args.push("-t".to_string());
                    args.push(format!("{outro_dur_s:.3}"));
                    args.push("-i".to_string());
                    args.push(lp.clone());
                    let side = ((out_h as f32) * outro.logo_scale.clamp(0.08, 0.45))
                        .round()
                        .clamp(32.0, (out_h as f32) * 0.45) as u32;
                    let side = (side / 2 * 2).max(32);
                    let outro_vf = build_logo_entrance_vf(
                        side,
                        1.0,
                        outro.logo_entrance_preset,
                        outro.logo_entrance_start_scale,
                        outro.logo_entrance_start_rotation_deg,
                        outro.logo_entrance_duration_ms,
                        st,
                    );
                    let src_lbl = format!("voutro_logo_src{ti}");
                    let out_lbl = format!("voutro_logo_out{ti}");
                    filter_parts.push(format!("[{outro_logo_in}:v]{outro_vf}[{src_lbl}]"));
                    filter_parts.push(format!(
                        "[{current_v}][{src_lbl}]overlay=x='(W-w)/2':y='(H*0.28-h/2)':enable='between(t,{st:.3},{en:.3})':eof_action=pass[{out_lbl}]"
                    ));
                    current_v = out_lbl;
                }
            }
        }
    }

    // Subtitle Burn-In (when cues exist across Sub1..Subn, Unicode fontfile enabled)
    for (si, cue) in seq.subtitle_cues.iter().take(200).enumerate() {
        if seq.hidden_subtitle_tracks.contains(&cue.track_index) {
            continue;
        }
        let clean = cue.text.trim().replace('\'', "").replace(':', "\\:");
        if clean.is_empty() {
            continue;
        }
        let st = cue.start_ms as f64 / 1000.0;
        let en = cue.end_ms.max(cue.start_ms + 250) as f64 / 1000.0;
        let sz = cue.font_size_px.clamp(6.0, 120.0).round() as u32;
        let hex = cue.color_hex.trim().trim_start_matches('#');
        let fcol = if hex.len() == 6 {
            format!("0x{hex}")
        } else {
            "white".to_string()
        };
        let sub_lbl = format!("vsub{si}");
        let box_border = ((sz as f32 * 0.28).round() as u32).clamp(3, 24);
        let shadow_px = ((sz as f32 * 0.07).round() as u32).clamp(1, 4);
        let box_part = if cue.background_plate {
            format!(
                ":box=1:boxcolor=black@{:.2}:boxborderw={box_border}",
                cue.plate_opacity.clamp(0.1, 1.0)
            )
        } else {
            String::new()
        };
        let y_norm = cue.pos_y_norm.clamp(0.1, 0.95);
        let in_sec = (cue.entrance_ms.clamp(100, 1_500) as f64) / 1000.0;
        let out_sec = (cue.exit_ms.clamp(100, 1_500) as f64) / 1000.0;
        let alpha_expr = if cue.entrance_anim != crate::models::SubtitleTransitionKind::None
            || cue.exit_anim != crate::models::SubtitleTransitionKind::None
        {
            format!(
                ":alpha='if(lt(t,{:.3}),(t-{:.3})/{:.3},if(gt(t,{:.3}),({:.3}-t)/{:.3},1))'",
                st + in_sec,
                st,
                in_sec.max(0.05),
                (en - out_sec).max(st),
                en,
                out_sec.max(0.05)
            )
        } else {
            String::new()
        };
        let y_expr = match cue.entrance_anim {
            crate::models::SubtitleTransitionKind::SlideUp
            | crate::models::SubtitleTransitionKind::Bounce
            | crate::models::SubtitleTransitionKind::WaveRise => format!(
                "(h*{y_norm:.3}-th/2)+if(lt(t,{:.3}),(1-(t-{:.3})/{:.3})*h*0.08,0)",
                st + in_sec,
                st,
                in_sec.max(0.05)
            ),
            crate::models::SubtitleTransitionKind::SlideDown => format!(
                "(h*{y_norm:.3}-th/2)-if(lt(t,{:.3}),(1-(t-{:.3})/{:.3})*h*0.08,0)",
                st + in_sec,
                st,
                in_sec.max(0.05)
            ),
            _ => format!("(h*{y_norm:.3}-th/2)"),
        };
        filter_parts.push(format!(
            "[{current_v}]drawtext=text='{clean}'{unicode_font_opt}:fontcolor={fcol}:fontsize={sz}{box_part}{alpha_expr}:shadowcolor=black@0.75:shadowx={shadow_px}:shadowy={shadow_px}:x=(w-text_w)/2:y='{y_expr}':enable='between(t,{st:.3},{en:.3})'[{sub_lbl}]"
        ));
        current_v = sub_lbl;
    }

    let final_audio_lbl = if audio_mix_labels.len() > 1 {
        let master_vol = if seq.master_gain_db.abs() > 0.1 {
            format!(",volume={:.1}dB", seq.master_gain_db.clamp(-48.0, 12.0))
        } else {
            String::new()
        };
        filter_parts.push(format!(
            "{}amix=inputs={}:duration=longest:normalize=0{master_vol}[amixout]",
            audio_mix_labels.join(""),
            audio_mix_labels.len()
        ));
        Some("[amixout]".to_string())
    } else {
        audio_mix_labels.first().cloned()
    };

    args.push("-filter_complex".to_string());
    args.push(filter_parts.join(";"));
    args.push("-map".to_string());
    args.push(format!("[{current_v}]"));
    if let Some(a_map) = final_audio_lbl {
        args.push("-map".to_string());
        args.push(a_map);
        args.push("-c:a".to_string());
        args.push(if job.format == ContainerFormat::Webm {
            "libopus".to_string()
        } else {
            "aac".to_string()
        });
        args.push("-b:a".to_string());
        args.push(format!("{}k", job.audio_bitrate_kbps));
        args.push("-ar".to_string());
        args.push(job.audio_sample_rate.to_string());
    } else {
        args.push("-an".to_string());
    }

    // In/Out Range trimming
    if job.range_mode == RenderRangeMode::InOutRange && job.out_ms > job.in_ms {
        args.push("-ss".to_string());
        args.push(format!("{:.3}", job.in_ms as f64 / 1000.0));
        args.push("-t".to_string());
        args.push(format!("{:.3}", (job.out_ms - job.in_ms) as f64 / 1000.0));
    }

    // Video Codec & Hardware Acceleration Selection
    match (job.codec, prefer_hw_encoder) {
        (VideoCodec::H264, true) => {
            args.extend(["-c:v".to_string(), "h264_nvenc".to_string()]);
        }
        (VideoCodec::H264, false) => {
            args.extend([
                "-c:v".to_string(),
                "libx264".to_string(),
                "-preset".to_string(),
                "medium".to_string(),
                "-crf".to_string(),
                "19".to_string(),
            ]);
        }
        (VideoCodec::Hevc, true) => {
            args.extend(["-c:v".to_string(), "hevc_nvenc".to_string()]);
        }
        (VideoCodec::Hevc, false) => {
            args.extend([
                "-c:v".to_string(),
                "libx265".to_string(),
                "-preset".to_string(),
                "medium".to_string(),
                "-crf".to_string(),
                "22".to_string(),
            ]);
        }
        (VideoCodec::Av1, _) => {
            args.extend(["-c:v".to_string(), "libsvtav1".to_string()]);
        }
        (VideoCodec::ProRes, _) => {
            args.extend([
                "-c:v".to_string(),
                "prores_ks".to_string(),
                "-profile:v".to_string(),
                "2".to_string(),
            ]);
        }
        (VideoCodec::DnxHr, _) => {
            args.extend([
                "-c:v".to_string(),
                "dnxhd".to_string(),
                "-profile:v".to_string(),
                "dnxhr_hq".to_string(),
            ]);
        }
    }

    if !matches!(job.codec, VideoCodec::ProRes | VideoCodec::DnxHr) {
        args.push("-b:v".to_string());
        args.push(format!("{}k", job.video_bitrate_kbps));
    }

    // Color Space Tagging (Rec.709 / Rec.2020 / sRGB / DCI-P3)
    let (prim, space, trc) = job.color_space.ffmpeg_colorspace_args();
    args.extend([
        "-color_primaries".to_string(),
        prim.to_string(),
        "-colorspace".to_string(),
        space.to_string(),
        "-color_trc".to_string(),
        trc.to_string(),
        "-pix_fmt".to_string(),
        "yuv420p".to_string(),
    ]);
    if job.format == ContainerFormat::Mp4 || job.format == ContainerFormat::Mov {
        args.extend(["-movflags".to_string(), "+faststart".to_string()]);
    }
    args.push(job.output_path.clone());
    args
}

fn lookup_xfade_name(transition_id: &str) -> Option<&'static str> {
    crate::catalog::TRANSITIONS_50
        .iter()
        .find(|t| t.id == transition_id)
        .map(|t| t.xfade_name)
}

fn probe_media_sync(
    ffprobe: &str,
    available: bool,
    file_path: &Path,
    kind: MediaKind,
) -> MediaAsset {
    let display_name = file_path
        .file_name()
        .and_then(|n| n.to_str())
        .unwrap_or("Imported Media")
        .to_string();
    let path_str = file_path.to_string_lossy().to_string();
    let file_size_bytes = std::fs::metadata(file_path).map(|m| m.len()).unwrap_or(0);
    let file_hash = compute_fast_file_hash(file_path, file_size_bytes);

    let mut duration_ms = if kind == MediaKind::Image { 5_000 } else { 10_000 };
    let mut width = 1920u32;
    let mut height = 1080u32;
    let mut has_audio = kind != MediaKind::Image;
    let mut fps = 30.0_f32;
    let mut video_codec = String::new();
    let mut audio_codec = String::new();
    let mut audio_channels = if kind == MediaKind::Image { 0 } else { 2 };

    if available {
        let mut cmd = hidden_command(ffprobe);
        cmd.args([
            "-v",
            "error",
            "-print_format",
            "json",
            "-show_format",
            "-show_streams",
            &path_str,
        ]);
        if let Ok(output) = cmd.output() {
            if output.status.success() {
                if let Ok(val) = serde_json::from_slice::<serde_json::Value>(&output.stdout) {
                    if let Some(dur_s) = val
                        .get("format")
                        .and_then(|f| f.get("duration"))
                        .and_then(|d| d.as_str())
                        .and_then(|s| s.parse::<f64>().ok())
                    {
                        if dur_s.is_finite() && dur_s > 0.05 {
                            duration_ms = (dur_s * 1000.0).round() as u64;
                        }
                    }
                    if let Some(streams) = val.get("streams").and_then(|s| s.as_array()) {
                        has_audio = false;
                        for st in streams {
                            let ctype = st
                                .get("codec_type")
                                .and_then(|v| v.as_str())
                                .unwrap_or("");
                            let cname = st
                                .get("codec_name")
                                .and_then(|v| v.as_str())
                                .unwrap_or("")
                                .to_ascii_uppercase();
                            if ctype == "video" {
                                if let Some(w) = st.get("width").and_then(|v| v.as_u64()) {
                                    width = w as u32;
                                }
                                if let Some(h) = st.get("height").and_then(|v| v.as_u64()) {
                                    height = h as u32;
                                }
                                if !cname.is_empty() {
                                    video_codec = cname;
                                }
                                if let Some(rate) = st
                                    .get("avg_frame_rate")
                                    .and_then(|v| v.as_str())
                                    .and_then(parse_fps_fraction)
                                {
                                    fps = rate;
                                }
                            } else if ctype == "audio" {
                                has_audio = true;
                                if !cname.is_empty() {
                                    audio_codec = cname;
                                }
                                if let Some(ch) = st.get("channels").and_then(|v| v.as_u64()) {
                                    audio_channels = ch as u32;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    MediaAsset {
        id: crate::models::new_id(),
        file_path: path_str,
        proxy_file_path: None,
        display_name,
        kind,
        duration_ms,
        width,
        height,
        has_audio_stream: has_audio,
        folder_id: Some("bin_master".to_string()),
        tags: Vec::new(),
        fps,
        video_codec,
        audio_codec,
        audio_channels,
        file_size_bytes,
        file_hash,
        thumbnail_path: None,
        generated_category: None,
    }
}

fn extract_thumbnail_ppm_sync(ffmpeg_bin: &str, source_path: &str, out_ppm: &Path) -> bool {
    if out_ppm.exists()
        && std::fs::metadata(out_ppm)
            .map(|m| m.len() > 256)
            .unwrap_or(false)
    {
        return true;
    }
    if let Some(parent) = out_ppm.parent() {
        let _ = std::fs::create_dir_all(parent);
    }
    let out_str = out_ppm.to_string_lossy().to_string();
    let vf = "scale=320:180:force_original_aspect_ratio=decrease,pad=320:180:(ow-iw)/2:(oh-ih)/2:color=#101216";

    // Try 1.0s into the clip first (avoids black intro frames), then fall back to 0.0s for images / short clips
    for seek in ["1.0", "0.0"] {
        let mut cmd = hidden_command(ffmpeg_bin);
        cmd.args([
            "-y",
            "-ss",
            seek,
            "-i",
            source_path,
            "-frames:v",
            "1",
            "-vf",
            vf,
            "-f",
            "image2",
            "-vcodec",
            "ppm",
            &out_str,
        ]);
        let ok = cmd.output().map(|o| o.status.success()).unwrap_or(false)
            && std::fs::metadata(out_ppm)
                .map(|m| m.len() > 256)
                .unwrap_or(false);
        if ok {
            return true;
        }
    }
    false
}

fn parse_fps_fraction(raw: &str) -> Option<f32> {
    if let Some((num, den)) = raw.split_once('/') {
        let n: f32 = num.parse().ok()?;
        let d: f32 = den.parse().ok()?;
        if d > 0.0 && n > 0.0 {
            let v = n / d;
            if v.is_finite() && v > 1.0 && v <= 240.0 {
                return Some(v);
            }
        }
    }
    None
}

fn compute_fast_file_hash(path: &Path, size: u64) -> String {
    use std::io::Read;
    let mut hasher = Sha256::new();
    hasher.update(size.to_le_bytes());
    if let Ok(mut f) = std::fs::File::open(path) {
        let mut buf = [0u8; 8192];
        if let Ok(n) = f.read(&mut buf) {
            hasher.update(&buf[..n]);
        }
    }
    let hex = format!("{:x}", hasher.finalize());
    hex[..16].to_string()
}

fn parse_ffmpeg_time_ms(line: &str) -> Option<u64> {
    let pos = line.find("time=")?;
    let slice = &line[pos + 5..];
    let token = slice.split_whitespace().next()?;
    let parts: Vec<&str> = token.split(':').collect();
    if parts.len() != 3 {
        return None;
    }
    let h: f64 = parts[0].parse().ok()?;
    let m: f64 = parts[1].parse().ok()?;
    let s: f64 = parts[2].parse().ok()?;
    Some(((h * 3600.0 + m * 60.0 + s) * 1000.0).round() as u64)
}

fn detect_ffmpeg_paths() -> FfmpegPaths {
    let exe_dir = std::env::current_exe()
        .ok()
        .and_then(|p| p.parent().map(|d| d.to_path_buf()));
    let bin_ext = if cfg!(windows) { ".exe" } else { "" };

    if let Some(dir) = exe_dir {
        let candidates = [
            dir.join(format!("ffmpeg{bin_ext}")),
            dir.join("resources")
                .join("windows")
                .join(format!("ffmpeg{bin_ext}")),
        ];
        for cand in candidates {
            if cand.exists() {
                let probe = cand.with_file_name(format!("ffprobe{bin_ext}"));
                return FfmpegPaths {
                    available: true,
                    ffmpeg: cand.to_string_lossy().to_string(),
                    ffprobe: if probe.exists() {
                        probe.to_string_lossy().to_string()
                    } else {
                        format!("ffprobe{bin_ext}")
                    },
                    label: "FFmpeg Bundled".to_string(),
                };
            }
        }
    }

    let ok = hidden_command("ffmpeg")
        .arg("-version")
        .output()
        .map(|o| o.status.success())
        .unwrap_or(false);
    if ok {
        FfmpegPaths {
            available: true,
            ffmpeg: "ffmpeg".to_string(),
            ffprobe: "ffprobe".to_string(),
            label: "FFmpeg Ready".to_string(),
        }
    } else {
        FfmpegPaths {
            available: false,
            ffmpeg: "ffmpeg".to_string(),
            ffprobe: "ffprobe".to_string(),
            label: "FFmpeg Missing".to_string(),
        }
    }
}

fn proxy_cache_dir() -> PathBuf {
    if let Some(dirs) = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio") {
        dirs.cache_dir().join("proxies")
    } else {
        std::env::temp_dir().join("lumacut_proxies")
    }
}

fn hidden_command(program: &str) -> Command {
    let mut cmd = Command::new(program);
    #[cfg(windows)]
    {
        cmd.creation_flags(CREATE_NO_WINDOW);
    }
    cmd
}

fn kill_process_by_pid(pid: u32) {
    let pid_str = pid.to_string();
    #[cfg(windows)]
    {
        let _ = hidden_command("taskkill")
            .args(["/F", "/T", "/PID", &pid_str])
            .output();
    }
    #[cfg(not(windows))]
    {
        let _ = Command::new("kill").args(["-9", &pid_str]).output();
    }
}

fn ffmpeg_drawtext_fontfile_opt() -> String {
    let Some(path) = find_system_unicode_font_path() else {
        return String::new();
    };
    let escaped = path
        .replace('\\', "/")
        .replace(':', "\\:")
        .replace('\'', "");
    format!(":fontfile='{escaped}'")
}

/// Compiles a clip's keyframe animation (supporting Linear, Ease, Cubic Bezier, Spring, and Bounce)
/// into a piecewise FFmpeg `t` expression sampled across keyframe intervals.
fn compile_keyframe_time_expr(
    clip: &VideoClip,
    time_offset_s: f64,
    extract: impl Fn(&EvaluatedTransform) -> f32,
) -> String {
    let mut kfs = clip.keyframes.clone();
    kfs.sort_by_key(|k| k.time_offset_ms);
    if kfs.is_empty() {
        let v = extract(&evaluate_clip_transform(clip, 0));
        return format!("{v:.4}");
    }
    let start_ms = kfs.first().map(|k| k.time_offset_ms).unwrap_or(0);
    let end_ms = kfs.last().map(|k| k.time_offset_ms).unwrap_or(start_ms);
    if end_ms <= start_ms {
        let v = extract(&evaluate_clip_transform(clip, start_ms));
        return format!("{v:.4}");
    }

    // Build up to 16 sampled knots across the animated span so Bezier/Spring/Bounce curves render smoothly
    let steps: usize = 16;
    let mut samples: Vec<(f64, f32)> = Vec::with_capacity(steps + 1);
    for i in 0..=steps {
        let frac = (i as f64) / (steps as f64);
        let local_ms = start_ms + (((end_ms - start_ms) as f64) * frac).round() as u64;
        let t_s = time_offset_s + (local_ms as f64 / 1000.0);
        let val = extract(&evaluate_clip_transform(clip, local_ms));
        samples.push((t_s, val));
    }

    let last_val = samples.last().map(|s| s.1).unwrap_or(0.0);
    let mut expr = format!("{last_val:.4}");
    for win in samples.windows(2).rev() {
        let (t0, v0) = win[0];
        let (t1, v1) = win[1];
        let dt = (t1 - t0).max(0.001);
        let dv = v1 - v0;
        let seg = if dv.abs() < 0.0001 {
            format!("{v0:.4}")
        } else {
            format!("({v0:.4}+({dv:.4})*(t-{t0:.3})/{dt:.3})")
        };
        expr = format!("if(lt(t,{t1:.3}),{seg},{expr})");
    }
    let (first_t, first_v) = samples[0];
    format!("if(lt(t,{first_t:.3}),{first_v:.4},{expr})")
}

/// Builds an FFmpeg video filter chain for a channel logo overlay with optional
/// time-based entrance scaling and rotation (evaluated per-frame) and timeline delay.
pub fn build_logo_entrance_vf(
    base_side: u32,
    opacity: f32,
    preset: LogoEntrancePreset,
    start_scale: f32,
    start_rot_deg: f32,
    duration_ms: u64,
    delay_sec: f64,
) -> String {
    let side = (base_side / 2 * 2).max(24);
    let alpha = opacity.clamp(0.05, 1.0);
    let s0 = start_scale.clamp(0.10, 2.50);
    let r0 = start_rot_deg.clamp(-360.0, 360.0);
    let dur_s = (duration_ms.clamp(150, 2_000) as f64) / 1000.0;

    let mut chain = vec![format!(
        "scale={side}:{side}:force_original_aspect_ratio=decrease,format=rgba"
    )];

    let anim_active =
        preset != LogoEntrancePreset::None || (s0 - 1.0).abs() > 0.01 || r0.abs() > 0.5;
    if anim_active {
        // Cubic ease-out 0..1 across [0, dur_s] in logo-local time `t`
        let e = format!("(1-pow(1-min(1\\,t/{dur_s:.3})\\,3))");
        if (s0 - 1.0).abs() > 0.01 {
            chain.push(format!(
                "scale=w='max(8\\,trunc(iw*({s0:.3}+(1-{s0:.3})*{e})/2)*2)':h='max(8\\,trunc(ih*({s0:.3}+(1-{s0:.3})*{e})/2)*2)':eval=frame"
            ));
        }
        if r0.abs() > 0.5 {
            let r0_rad = r0.to_radians();
            chain.push(format!(
                "rotate=a='{r0_rad:.4}*(1-{e})':ow='hypot(iw\\,ih)':oh='hypot(iw\\,ih)':c=none"
            ));
        }
    }

    chain.push(format!("colorchannelmixer=aa={alpha:.2}"));
    if delay_sec > 0.001 {
        chain.push(format!("setpts=PTS-STARTPTS+{delay_sec:.3}/TB"));
    }
    chain.join(",")
}

/// Builds a chained FFmpeg `atempo` filter list supporting speeds from 0.25x to 4.0x
/// (FFmpeg's single `atempo` instance only accepts [0.5..2.0]).
pub fn build_atempo_chain(speed: f32) -> Vec<String> {
    let mut rem = speed.clamp(0.25, 4.0) as f64;
    let mut chain = Vec::new();
    while rem > 2.0 + 1e-4 {
        chain.push("atempo=2.000".to_string());
        rem /= 2.0;
    }
    while rem < 0.5 - 1e-4 {
        chain.push("atempo=0.500".to_string());
        rem /= 0.5;
    }
    if (rem - 1.0).abs() > 0.005 {
        chain.push(format!("atempo={rem:.3}"));
    }
    chain
}

/// Formats an FFmpeg `xfade` filter string, baking easing polynomials into `fade` transitions
/// via `transition=custom` while preserving native shapes on all 49 named presets.
pub fn format_xfade_filter(
    xfade_name: &str,
    duration_s: f64,
    offset_s: f64,
    easing: EasingCurve,
) -> String {
    if xfade_name == "fade" {
        let expr = match easing {
            EasingCurve::Linear => Some("A*(1-P)+B*P"),
            EasingCurve::EaseIn => Some("A*(1-P*P*P)+B*P*P*P"),
            EasingCurve::EaseOut => Some("A*pow(1-P,3)+B*(1-pow(1-P,3))"),
            EasingCurve::EaseInOut | EasingCurve::Bezier => {
                Some("A*(1-P*P*(3-2*P))+B*P*P*(3-2*P)")
            }
            EasingCurve::Overshoot | EasingCurve::Bounce => None,
        };
        if let Some(e) = expr {
            return format!(
                "xfade=transition=custom:duration={duration_s:.3}:offset={offset_s:.3}:expr='{e}'"
            );
        }
    }
    format!("xfade=transition={xfade_name}:duration={duration_s:.3}:offset={offset_s:.3}")
}

/// Computes `(effective_start_ms, fade_in_ms, fade_out_ms)` for each V1 clip from exact
/// seam-indexed transitions (`seams.len() == durations_ms.len().saturating_sub(1)`) and an
/// optional Clip 0 opening transition, keeping V1 audio frame-locked to `xfade`.
pub fn compute_xfade_audio_schedule(
    durations_ms: &[u64],
    seams: &[Option<ResolvedTransitionSpec>],
    opening: Option<&ResolvedTransitionSpec>,
) -> Vec<(u64, u64, u64)> {
    if durations_ms.is_empty() {
        return Vec::new();
    }
    let mut starts_ms = vec![0u64; durations_ms.len()];
    let mut fade_in_ms = vec![0u64; durations_ms.len()];
    let mut fade_out_ms = vec![0u64; durations_ms.len()];

    if let Some(op) = opening {
        if lookup_xfade_name(&op.transition_id).is_some() {
            let max_op = ((durations_ms[0] as f64) * 0.45).round() as u64;
            if max_op >= 100 {
                fade_in_ms[0] = op.duration_ms.clamp(100, max_op);
            }
        }
    }

    let mut acc_dur_s = durations_ms[0] as f64 / 1000.0;
    for i in 1..durations_ms.len() {
        let next_dur_s = durations_ms[i] as f64 / 1000.0;
        let seam_opt = seams.get(i - 1).and_then(|o| o.as_ref());
        let mut applied = false;
        if let Some(seam) = seam_opt {
            if lookup_xfade_name(&seam.transition_id).is_some() {
                let max_d = acc_dur_s.min(next_dur_s) * 0.45;
                if max_d >= 0.10 {
                    let d_s = (seam.duration_ms as f64 / 1000.0).clamp(0.10, max_d);
                    let offset_s = (acc_dur_s - d_s).max(0.0);
                    let d_ms = (d_s * 1000.0).round() as u64;
                    starts_ms[i] = (offset_s * 1000.0).round() as u64;
                    fade_out_ms[i - 1] = d_ms;
                    fade_in_ms[i] = d_ms;
                    acc_dur_s += next_dur_s - d_s;
                    applied = true;
                }
            }
        }
        if !applied {
            starts_ms[i] = (acc_dur_s * 1000.0).round() as u64;
            acc_dur_s += next_dur_s;
        }
    }

    (0..durations_ms.len())
        .map(|i| (starts_ms[i], fade_in_ms[i], fade_out_ms[i]))
        .collect()
}

/// Escapes text safely for FFmpeg `drawtext=text='...'`.
pub fn escape_ffmpeg_drawtext(raw: &str) -> String {
    raw.trim()
        .replace('\\', "\\\\")
        .replace('\'', "")
        .replace(':', "\\:")
        .replace('%', "\\%")
}

/// Compiles a [TextOverlay] into 1 or 2 FFmpeg `drawtext` filters (headline + optional subtitle)
/// with per-frame entrance/exit opacity and motion expressions matching live preview.
pub fn build_animated_title_drawtext_filters(
    ov: &TextOverlay,
    unicode_font_opt: &str,
) -> Vec<String> {
    let dur_ms = ov.duration_ms.max(250);
    let st = ov.start_time_ms as f64 / 1000.0;
    let en = (ov.start_time_ms + dur_ms) as f64 / 1000.0;
    let dur_s = dur_ms as f64 / 1000.0;

    let raw_headline = if let Some(ref outro) = ov.outro {
        format!("{} • {} • {}", outro.channel_name, outro.handle, outro.cta_text)
    } else {
        ov.text.clone()
    };
    let shaped_headline = if ov.uppercase {
        raw_headline.to_uppercase()
    } else {
        raw_headline
    };
    let clean_headline = escape_ffmpeg_drawtext(&shaped_headline);
    if clean_headline.is_empty() {
        return Vec::new();
    }

    let clean_sub = if ov.outro.is_none() && !ov.subtitle.trim().is_empty() {
        let shaped_sub = if ov.uppercase {
            ov.subtitle.to_uppercase()
        } else {
            ov.subtitle.clone()
        };
        escape_ffmpeg_drawtext(&shaped_sub)
    } else {
        String::new()
    };

    let sz = (ov.font_size_px * ov.scale.clamp(0.35, 3.0))
        .clamp(14.0, 128.0)
        .round() as u32;
    let op = ov.opacity.clamp(0.05, 1.0);
    let hex = ov.color_hex.trim().trim_start_matches('#');
    let fcol_rgb = if hex.len() == 6 {
        format!("0x{hex}")
    } else {
        "white".to_string()
    };

    let in_s = ((ov.entrance_ms.clamp(120, 2_500) as f64) / 1000.0).min(dur_s * 0.45);
    let out_s = ((ov.exit_ms.clamp(120, 2_500) as f64) / 1000.0).min(dur_s * 0.45);
    let has_in = ov.motion != OutroMotion::None && in_s >= 0.05;
    let has_out = ov.exit_motion != OutroExitMotion::Instant && out_s >= 0.05;

    let in_prog = format!("min(1\\,max(0\\,(t-{st:.3})/{in_s:.3}))");
    let out_prog = format!("min(1\\,max(0\\,({en:.3}-t)/{out_s:.3}))");

    let alpha_expr = match (has_in, has_out) {
        (true, true) => format!("'{op:.2}*{in_prog}*{out_prog}'"),
        (true, false) => format!("'{op:.2}*{in_prog}'"),
        (false, true) => format!("'{op:.2}*{out_prog}'"),
        (false, false) => format!("{op:.2}"),
    };

    let px = ov.pos_x_norm.clamp(0.05, 0.95);
    let py = ov.pos_y_norm.clamp(0.05, 0.95);
    let base_x = match ov.alignment {
        0 => format!("w*{px:.3}"),
        2 => format!("w*{px:.3}-text_w"),
        _ => format!("w*{px:.3}-text_w/2"),
    };

    let in_dx = if has_in {
        match ov.motion {
            OutroMotion::SlideLeft => format!("+w*0.18*pow(1-{in_prog}\\,3)"),
            OutroMotion::GlideRight => format!("-w*0.18*pow(1-{in_prog}\\,3)"),
            OutroMotion::CinematicDrift => format!("+w*0.05*(1-{in_prog})"),
            _ => String::new(),
        }
    } else {
        String::new()
    };
    let out_dx = if has_out && ov.exit_motion == OutroExitMotion::WhipLeft {
        format!("-w*0.24*pow(1-{out_prog}\\,2)")
    } else {
        String::new()
    };

    let in_dy = if has_in {
        match ov.motion {
            OutroMotion::SlideUp | OutroMotion::CurtainReveal => {
                format!("+h*0.10*pow(1-{in_prog}\\,3)")
            }
            OutroMotion::PulseDrop => format!("-h*0.12*pow(1-{in_prog}\\,3)"),
            OutroMotion::ElasticBounce => {
                format!("+h*0.09*exp(-4*{in_prog})*cos(10*{in_prog})*(1-{in_prog})")
            }
            _ => String::new(),
        }
    } else {
        String::new()
    };
    let out_dy = if has_out && ov.exit_motion == OutroExitMotion::SlideDown {
        format!("+h*0.10*pow(1-{out_prog}\\,2)")
    } else {
        String::new()
    };

    let x_expr = format!("'({base_x}{in_dx}{out_dx})'");
    let y_expr = format!("'(h*{py:.3}-text_h/2{in_dy}{out_dy})'");

    let box_part = if ov.background_plate || ov.outro.is_some() {
        let phex = ov.plate_color_hex.trim().trim_start_matches('#');
        let pcol = if phex.len() == 6 {
            format!("0x{phex}")
        } else {
            "black".to_string()
        };
        let pa = (ov.plate_opacity.clamp(0.0, 1.0) * op).clamp(0.05, 1.0);
        format!(":box=1:boxcolor={pcol}@{pa:.2}:boxborderw=14")
    } else {
        String::new()
    };
    let border_part = if ov.outline_enabled {
        let ohex = ov.outline_color_hex.trim().trim_start_matches('#');
        let ocol = if ohex.len() == 6 {
            format!("0x{ohex}")
        } else {
            "black".to_string()
        };
        let ow = ov.outline_width.clamp(1.0, 8.0).round() as u32;
        format!(":borderw={ow}:bordercolor={ocol}")
    } else {
        String::new()
    };
    let shadow_part = if ov.shadow_enabled {
        format!(
            ":shadowcolor=black@{:.2}:shadowx=2:shadowy=2",
            (0.72 * op).clamp(0.05, 0.9)
        )
    } else {
        String::new()
    };

    let mut out = vec![format!(
        "drawtext=text='{clean_headline}'{unicode_font_opt}:fontcolor={fcol_rgb}:alpha={alpha_expr}:fontsize={sz}{box_part}{border_part}{shadow_part}:x={x_expr}:y={y_expr}:enable='between(t,{st:.3},{en:.3})'"
    )];

    if !clean_sub.is_empty() {
        let sub_sz = ((sz as f32) * 0.56).clamp(12.0, 72.0).round() as u32;
        let sub_y_off = ((sz as f32) * 0.82).round() as u32;
        let sub_y_expr = format!("'(h*{py:.3}+({sub_y_off}){in_dy}{out_dy})'");
        out.push(format!(
            "drawtext=text='{clean_sub}'{unicode_font_opt}:fontcolor={fcol_rgb}:alpha={alpha_expr}:fontsize={sub_sz}{border_part}{shadow_part}:x={x_expr}:y={sub_y_expr}:enable='between(t,{st:.3},{en:.3})'"
        ));
    }

    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::models::{ColorSpace, RenderJobStatus};

    #[test]
    fn parses_ffmpeg_progress_time_correctly() {
        let line = "frame=  240 fps= 60 q=21.0 size= 2048kB time=00:01:12.50 bitrate= 420.0kbits/s";
        assert_eq!(parse_ffmpeg_time_ms(line), Some(72_500));
    }

    #[test]
    fn render_job_estimated_size_and_fps_fraction_work() {
        assert!((parse_fps_fraction("24000/1001").unwrap() - 23.976).abs() < 0.01);
        let job = RenderJob {
            id: "j1".to_string(),
            title: "Test".to_string(),
            output_path: "out.mp4".to_string(),
            format: ContainerFormat::Mp4,
            codec: VideoCodec::H264,
            encoder_mode: EncoderMode::Auto,
            width: 1920,
            height: 1080,
            fps: 30,
            video_bitrate_kbps: 16_000,
            audio_bitrate_kbps: 256,
            audio_sample_rate: 48_000,
            color_space: ColorSpace::Rec709,
            range_mode: RenderRangeMode::EntireTimeline,
            in_ms: 0,
            out_ms: 0,
            status: RenderJobStatus::Queued,
        };
        assert!(job.estimated_size_mb(10_000) > 15.0);
    }

    #[test]
    fn logo_entrance_vf_builds_static_and_animated_scale_rotation_filters() {
        let static_vf = build_logo_entrance_vf(
            180,
            0.85,
            LogoEntrancePreset::None,
            1.0,
            0.0,
            500,
            0.0,
        );
        assert!(static_vf.contains("scale=180:180"));
        assert!(!static_vf.contains("eval=frame"));
        assert!(!static_vf.contains("rotate="));
        assert!(!static_vf.contains("setpts="));

        let spiral_vf = build_logo_entrance_vf(
            200,
            1.0,
            LogoEntrancePreset::SpiralPop,
            0.20,
            -360.0,
            720,
            12.5,
        );
        assert!(spiral_vf.contains("eval=frame"));
        assert!(spiral_vf.contains("rotate=a="));
        assert!(spiral_vf.contains("ow='hypot(iw\\,ih)'"));
        assert!(spiral_vf.contains("setpts=PTS-STARTPTS+12.500/TB"));
    }

    #[test]
    fn atempo_chain_handles_extreme_speeds_safely() {
        assert_eq!(build_atempo_chain(1.0), Vec::<String>::new());
        assert_eq!(build_atempo_chain(1.5), vec!["atempo=1.500"]);
        assert_eq!(build_atempo_chain(4.0), vec!["atempo=2.000", "atempo=2.000"]);
        assert_eq!(build_atempo_chain(0.25), vec!["atempo=0.500", "atempo=0.500"]);
    }

    #[test]
    fn xfade_audio_schedule_keeps_clips_synced_across_transitions() {
        let opening = ResolvedTransitionSpec {
            transition_id: "tr_fadeblack".to_string(),
            duration_ms: 500,
            easing: EasingCurve::EaseOut,
            from_incoming_override: true,
        };
        let seams = vec![
            Some(ResolvedTransitionSpec {
                transition_id: "tr_fade".to_string(),
                duration_ms: 1_000,
                easing: EasingCurve::EaseInOut,
                from_incoming_override: false,
            }),
            None,
        ];
        let sched = compute_xfade_audio_schedule(&[5_000, 4_000, 3_000], &seams, Some(&opening));
        assert_eq!(sched.len(), 3);
        assert_eq!(sched[0], (0, 500, 1_000));
        assert_eq!(sched[1], (4_000, 1_000, 0));
        assert_eq!(sched[2], (8_000, 0, 0));

        // Short incoming clip clamps overlap safely to <= 45% of its length
        let short_seams = vec![Some(ResolvedTransitionSpec {
            transition_id: "tr_wipeleft".to_string(),
            duration_ms: 2_000,
            easing: EasingCurve::Linear,
            from_incoming_override: false,
        })];
        let short_sched = compute_xfade_audio_schedule(&[5_000, 1_000], &short_seams, None);
        assert_eq!(short_sched[0], (0, 0, 450));
        assert_eq!(short_sched[1], (4_550, 450, 0));

        // Fade easing compiles into custom xfade expression while named wipes stay native
        let custom = format_xfade_filter("fade", 0.8, 4.2, EasingCurve::EaseIn);
        assert!(custom.contains("transition=custom"));
        assert!(custom.contains("P*P*P"));
        let wipe = format_xfade_filter("wipeleft", 0.6, 3.4, EasingCurve::EaseOut);
        assert_eq!(wipe, "xfade=transition=wipeleft:duration=0.600:offset=3.400");
    }

    #[test]
    fn animated_title_drawtext_exports_motion_alignment_and_subtitle() {
        let mut ov = TextOverlay::default();
        ov.text = "100% Pro: Title".to_string();
        ov.subtitle = "Episode 1".to_string();
        ov.start_time_ms = 2_000;
        ov.duration_ms = 4_000;
        ov.alignment = 0;
        ov.motion = OutroMotion::SlideUp;
        ov.exit_motion = OutroExitMotion::WhipLeft;
        let filters = build_animated_title_drawtext_filters(&ov, "");
        assert_eq!(filters.len(), 2);
        assert!(filters[0].contains("100\\% Pro\\: Title"));
        assert!(filters[0].contains("alpha='1.00*"));
        assert!(filters[0].contains("-w*0.24*pow"));
        assert!(filters[0].contains("+h*0.10*pow"));
        assert!(filters[0].contains("x='(w*0.500"));
        assert!(filters[1].contains("Episode 1"));
    }
}

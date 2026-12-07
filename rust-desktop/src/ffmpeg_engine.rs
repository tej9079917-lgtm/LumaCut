use crate::catalog::find_effect;
use crate::models::{
    evaluate_clip_transform, ExportPreset, MediaAsset, MediaKind, ProjectDocument, VideoCodec,
    WatermarkPosition,
};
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
pub enum BackgroundEvent {
    AssetProbed(MediaAsset),
    ProxyReady {
        source_path: String,
        proxy_path: String,
    },
    ProxyFailed {
        source_path: String,
    },
    ExportProgress {
        fraction: f32,
        status: String,
    },
    ExportFinished {
        output_path: String,
    },
    ExportFailed {
        error: String,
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
        Self {
            paths: resolve_ffmpeg_paths(),
            tx,
            rx,
            export_cancel: Arc::new(AtomicBool::new(false)),
            active_export_pid: Arc::new(Mutex::new(None)),
        }
    }

    pub fn poll_events(&self) -> Vec<BackgroundEvent> {
        let mut out = Vec::new();
        while let Ok(ev) = self.rx.try_recv() {
            out.push(ev);
        }
        out
    }

    pub fn probe_asset_async(&self, path: PathBuf, kind: MediaKind) {
        let tx = self.tx.clone();
        let ffprobe = self.paths.ffprobe.clone();
        let available = self.paths.available;
        thread::spawn(move || {
            let file_path = path.to_string_lossy().to_string();
            let display_name = path
                .file_stem()
                .map(|s| s.to_string_lossy().to_string())
                .unwrap_or_else(|| "Media Clip".to_string());

            let (duration_ms, width, height, has_audio) = if kind == MediaKind::Image {
                (5_000, 1920, 1080, false)
            } else if available {
                run_ffprobe(&ffprobe, &path).unwrap_or((8_000, 1920, 1080, true))
            } else {
                (8_000, 1920, 1080, true)
            };

            let asset = MediaAsset {
                id: crate::models::new_id(),
                file_path,
                proxy_file_path: None,
                display_name,
                kind,
                duration_ms,
                width,
                height,
                has_audio_stream: has_audio,
            };
            let _ = tx.send(BackgroundEvent::AssetProbed(asset));
        });
    }

    /// Automatically generates a lightweight 720p H.264 editing proxy for 4K media
    /// using a strict `-threads 2` CPU budget so laptops stay quiet and responsive.
    pub fn generate_proxy_720p_async(&self, source_path: String) {
        if !self.paths.available {
            let _ = self.tx.send(BackgroundEvent::ProxyFailed { source_path });
            return;
        }
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        thread::spawn(move || {
            let proxy_dir = proxy_cache_dir();
            let _ = std::fs::create_dir_all(&proxy_dir);

            let mut hasher = Sha256::new();
            hasher.update(source_path.as_bytes());
            let hash_hex: String = hasher
                .finalize()
                .iter()
                .take(8)
                .map(|b| format!("{b:02x}"))
                .collect();

            let final_path = proxy_dir.join(format!("proxy_{hash_hex}_720p.mp4"));
            if final_path.exists()
                && std::fs::metadata(&final_path)
                    .map(|m| m.len() > 32_768)
                    .unwrap_or(false)
            {
                let _ = tx.send(BackgroundEvent::ProxyReady {
                    source_path,
                    proxy_path: final_path.to_string_lossy().to_string(),
                });
                return;
            }

            let temp_path = proxy_dir.join(format!("proxy_{hash_hex}_720p.tmp.mp4"));
            let mut cmd = hidden_command(&ffmpeg);
            cmd.args([
                "-y",
                "-hide_banner",
                "-loglevel",
                "error",
                "-threads",
                "2",
                "-i",
                &source_path,
                "-vf",
                "scale=-2:'min(720,ih)':flags=fast_bilinear,format=yuv420p",
                "-c:v",
                "libx264",
                "-preset",
                "ultrafast",
                "-crf",
                "25",
                "-g",
                "30",
                "-c:a",
                "aac",
                "-b:a",
                "128k",
                "-movflags",
                "+faststart",
            ])
            .arg(&temp_path)
            .stdout(Stdio::null())
            .stderr(Stdio::null());

            let ok = cmd
                .status()
                .map(|s| s.success())
                .unwrap_or(false)
                && temp_path.exists();
            if ok {
                let _ = std::fs::rename(&temp_path, &final_path);
                let _ = tx.send(BackgroundEvent::ProxyReady {
                    source_path,
                    proxy_path: final_path.to_string_lossy().to_string(),
                });
            } else {
                let _ = std::fs::remove_file(&temp_path);
                let _ = tx.send(BackgroundEvent::ProxyFailed { source_path });
            }
        });
    }

    pub fn cancel_export(&self) {
        self.export_cancel.store(true, Ordering::SeqCst);
        if let Ok(mut guard) = self.active_export_pid.lock() {
            if let Some(pid) = guard.take() {
                kill_pid(pid);
            }
        }
    }

    /// Exports the full multi-track timeline directly from ORIGINAL 4K source files (never 720p proxies).
    pub fn start_export_async(
        &self,
        project: ProjectDocument,
        preset: ExportPreset,
        output_path: PathBuf,
        prefer_hw_encode: bool,
    ) {
        if !self.paths.available {
            let _ = self.tx.send(BackgroundEvent::ExportFailed {
                error: "FFmpeg was not found beside LumaCut.exe or on PATH.".to_string(),
            });
            return;
        }
        self.export_cancel.store(false, Ordering::SeqCst);
        let tx = self.tx.clone();
        let ffmpeg = self.paths.ffmpeg.clone();
        let cancel_flag = self.export_cancel.clone();
        let pid_holder = self.active_export_pid.clone();

        thread::spawn(move || {
            let total_ms = project.active_seq().total_duration_ms().max(1);
            let encoder = select_video_encoder(&ffmpeg, preset.codec, prefer_hw_encode);
            let args = match build_export_args(&project, &preset, &output_path, &encoder) {
                Ok(a) => a,
                Err(e) => {
                    let _ = tx.send(BackgroundEvent::ExportFailed { error: e });
                    return;
                }
            };

            let _ = tx.send(BackgroundEvent::ExportProgress {
                fraction: 0.02,
                status: format!("Encoding {} ({encoder}) from original sources…", preset.name),
            });

            let mut cmd = hidden_command(&ffmpeg);
            cmd.args(&args)
                .stdout(Stdio::piped())
                .stderr(Stdio::null());

            let mut child = match cmd.spawn() {
                Ok(c) => c,
                Err(e) => {
                    let _ = tx.send(BackgroundEvent::ExportFailed {
                        error: format!("Could not launch FFmpeg: {e}"),
                    });
                    return;
                }
            };

            if let Ok(mut g) = pid_holder.lock() {
                *g = Some(child.id());
            }

            if let Some(stdout) = child.stdout.take() {
                let reader = BufReader::new(stdout);
                for line in reader.lines().map_while(Result::ok) {
                    if cancel_flag.load(Ordering::SeqCst) {
                        let _ = child.kill();
                        break;
                    }
                    if let Some(us_str) = line.strip_prefix("out_time_us=") {
                        if let Ok(us) = us_str.trim().parse::<u64>() {
                            let ms = us / 1000;
                            let frac = ((ms as f32) / (total_ms as f32)).clamp(0.02, 0.99);
                            let _ = tx.send(BackgroundEvent::ExportProgress {
                                fraction: frac,
                                status: format!(
                                    "Rendering {}% ({encoder})…",
                                    (frac * 100.0).round() as u32
                                ),
                            });
                        }
                    }
                }
            }

            let status = child.wait();
            if let Ok(mut g) = pid_holder.lock() {
                *g = None;
            }

            if cancel_flag.load(Ordering::SeqCst) {
                let _ = std::fs::remove_file(&output_path);
                let _ = tx.send(BackgroundEvent::ExportFailed {
                    error: "Export cancelled.".to_string(),
                });
                return;
            }

            match status {
                Ok(s) if s.success() => {
                    let _ = tx.send(BackgroundEvent::ExportFinished {
                        output_path: output_path.to_string_lossy().to_string(),
                    });
                }
                _ => {
                    let _ = tx.send(BackgroundEvent::ExportFailed {
                        error: "FFmpeg export failed. Verify source files exist and output folder is writable.".to_string(),
                    });
                }
            }
        });
    }
}

impl Drop for FfmpegService {
    fn drop(&mut self) {
        self.cancel_export();
    }
}

fn hidden_command(program: &str) -> Command {
    #[allow(unused_mut)]
    let mut cmd = Command::new(program);
    #[cfg(windows)]
    {
        cmd.creation_flags(CREATE_NO_WINDOW);
    }
    cmd
}

fn kill_pid(pid: u32) {
    #[cfg(windows)]
    {
        let _ = hidden_command("taskkill")
            .args(["/PID", &pid.to_string(), "/F", "/T"])
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .status();
    }
    #[cfg(not(windows))]
    {
        let _ = Command::new("kill")
            .args(["-9", &pid.to_string()])
            .stdout(Stdio::null())
            .stderr(Stdio::null())
            .status();
    }
}

fn proxy_cache_dir() -> PathBuf {
    if let Some(dirs) = directories::ProjectDirs::from("com", "LumaCut", "LumaCutStudio") {
        dirs.cache_dir().join("proxies")
    } else {
        std::env::temp_dir().join("lumacut_proxies")
    }
}

fn resolve_ffmpeg_paths() -> FfmpegPaths {
    let ff_name = if cfg!(windows) { "ffmpeg.exe" } else { "ffmpeg" };
    let fp_name = if cfg!(windows) { "ffprobe.exe" } else { "ffprobe" };

    let mut dirs = Vec::new();
    if let Ok(exe) = std::env::current_exe() {
        if let Some(parent) = exe.parent() {
            dirs.push(parent.to_path_buf());
            dirs.push(parent.join("resources"));
            dirs.push(parent.join("resources").join("windows"));
        }
    }
    dirs.push(PathBuf::from("desktop/resources/windows"));
    dirs.push(PathBuf::from("resources/windows"));
    dirs.push(PathBuf::from("."));

    for d in dirs {
        let ff = d.join(ff_name);
        if ff.exists() && ff.is_file() {
            let fp = d.join(fp_name);
            return FfmpegPaths {
                available: true,
                ffmpeg: ff.to_string_lossy().to_string(),
                ffprobe: if fp.exists() {
                    fp.to_string_lossy().to_string()
                } else {
                    fp_name.to_string()
                },
                label: "Bundled FFmpeg".to_string(),
            };
        }
    }

    let on_path = hidden_command(ff_name)
        .arg("-version")
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .status()
        .map(|s| s.success())
        .unwrap_or(false);

    FfmpegPaths {
        available: on_path,
        ffmpeg: ff_name.to_string(),
        ffprobe: fp_name.to_string(),
        label: if on_path {
            "System FFmpeg".to_string()
        } else {
            "FFmpeg Missing".to_string()
        },
    }
}

fn run_ffprobe(ffprobe: &str, path: &Path) -> Option<(u64, u32, u32, bool)> {
    let out = hidden_command(ffprobe)
        .args([
            "-v",
            "error",
            "-show_entries",
            "format=duration:stream=codec_type,width,height",
            "-of",
            "default=noprint_wrappers=1",
        ])
        .arg(path)
        .output()
        .ok()?;
    let text = String::from_utf8_lossy(&out.stdout);
    let mut dur_ms = 8_000u64;
    let mut w = 1920u32;
    let mut h = 1080u32;
    let mut has_audio = false;
    for line in text.lines() {
        let trimmed = line.trim();
        if let Some(v) = trimmed.strip_prefix("duration=") {
            if let Ok(sec) = v.parse::<f64>() {
                if sec.is_finite() && sec > 0.1 {
                    dur_ms = (sec * 1000.0).round() as u64;
                }
            }
        } else if let Some(v) = trimmed.strip_prefix("width=") {
            if let Ok(px) = v.parse::<u32>() {
                if px > 16 {
                    w = px;
                }
            }
        } else if let Some(v) = trimmed.strip_prefix("height=") {
            if let Ok(px) = v.parse::<u32>() {
                if px > 16 {
                    h = px;
                }
            }
        } else if trimmed == "codec_type=audio" {
            has_audio = true;
        }
    }
    Some((dur_ms, w, h, has_audio))
}

fn select_video_encoder(ffmpeg: &str, codec: VideoCodec, prefer_hw: bool) -> String {
    if prefer_hw {
        let out = hidden_command(ffmpeg)
            .args(["-hide_banner", "-encoders"])
            .output()
            .ok();
        let enc_list = out
            .map(|o| String::from_utf8_lossy(&o.stdout).to_string())
            .unwrap_or_default();
        let candidates: &[&str] = match codec {
            VideoCodec::H264 => &["h264_nvenc", "h264_amf", "h264_qsv"],
            VideoCodec::Hevc => &["hevc_nvenc", "hevc_amf", "hevc_qsv"],
            VideoCodec::Av1 => &["av1_nvenc", "av1_amf", "av1_qsv"],
        };
        for c in candidates {
            if enc_list.contains(c) {
                return (*c).to_string();
            }
        }
    }
    match codec {
        VideoCodec::H264 => "libx264".to_string(),
        VideoCodec::Hevc => "libx265".to_string(),
        VideoCodec::Av1 => "libsvtav1".to_string(),
    }
}

pub fn build_export_args(
    project: &ProjectDocument,
    preset: &ExportPreset,
    output_path: &Path,
    video_encoder: &str,
) -> Result<Vec<String>, String> {
    let seq = project.active_seq();
    let placed = seq.placed_video_clips();
    if placed.is_empty() {
        return Err("Add at least one video clip to the timeline before exporting.".to_string());
    }

    let w = (preset.width / 2) * 2;
    let h = (preset.height / 2) * 2;
    let fps = preset.fps.clamp(24, 60);

    let mut base_clips: Vec<_> = placed.iter().filter(|p| p.clip.track_index == 0).collect();
    let mut overlay_clips: Vec<_> = placed.iter().filter(|p| p.clip.track_index > 0).collect();
    if base_clips.is_empty() {
        base_clips.push(overlay_clips.remove(0));
    }

    let mut args = vec![
        "-y".to_string(),
        "-hide_banner".to_string(),
        "-loglevel".to_string(),
        "error".to_string(),
        "-progress".to_string(),
        "pipe:1".to_string(),
        "-nostats".to_string(),
    ];

    // Inputs: ALWAYS read original full-resolution clip.file_path (never proxy_file_path!)
    for p in &base_clips {
        args.push("-i".to_string());
        args.push(p.clip.file_path.clone());
    }
    let overlay_start_idx = base_clips.len();
    for p in &overlay_clips {
        args.push("-i".to_string());
        args.push(p.clip.file_path.clone());
    }
    let audio_start_idx = overlay_start_idx + overlay_clips.len();
    let audible_audios: Vec<_> = seq.audio_clips.iter().filter(|a| !a.is_muted).collect();
    for a in &audible_audios {
        args.push("-i".to_string());
        args.push(a.file_path.clone());
    }

    let mut fc = Vec::<String>::new();
    let mut v1_labels = Vec::<String>::new();
    let mut a1_labels = Vec::<String>::new();

    for (idx, p) in base_clips.iter().enumerate() {
        let clip = &p.clip;
        let t0 = clip.trim_start_ms as f64 / 1000.0;
        let t1 = clip.trim_end_ms as f64 / 1000.0;
        let spd = clip.speed.clamp(0.25, 4.0);
        let mut v_chain = vec![
            format!("trim=start={t0:.3}:end={t1:.3}"),
            format!("setpts=(PTS-STARTPTS)/{spd:.3}"),
            format!("scale={w}:{h}:force_original_aspect_ratio=decrease"),
            format!("pad={w}:{h}:(ow-iw)/2:(oh-ih)/2:black"),
            format!("fps={fps}"),
            "setsar=1".to_string(),
        ];
        if clip.flip_h {
            v_chain.push("hflip".to_string());
        }
        if clip.flip_v {
            v_chain.push("vflip".to_string());
        }
        if clip.is_reversed {
            v_chain.push("reverse".to_string());
        }
        if clip.brightness.abs() > 0.01
            || (clip.contrast - 1.0).abs() > 0.01
            || (clip.saturation - 1.0).abs() > 0.01
        {
            v_chain.push(format!(
                "eq=brightness={:.2}:contrast={:.2}:saturation={:.2}",
                clip.brightness.clamp(-0.5, 0.5),
                clip.contrast.clamp(0.2, 2.5),
                clip.saturation.clamp(0.0, 2.5)
            ));
        }
        if let Some(fx) = find_effect(clip.effect_id.as_deref()) {
            v_chain.push(fx.ffmpeg_vf.to_string());
        }
        v_chain.push("format=yuv420p".to_string());
        let v_lbl = format!("[v1_{idx}]");
        fc.push(format!("[{idx}:v]{}{v_lbl}", v_chain.join(",")));
        v1_labels.push(v_lbl);

        let a_lbl = format!("[a1_{idx}]");
        let muted = project.mute_all_imported_videos || clip.is_muted || !clip.has_audio_stream;
        if muted {
            let dur_s = clip.duration_ms() as f64 / 1000.0;
            fc.push(format!(
                "anullsrc=r=48000:cl=stereo,atrim=duration={dur_s:.3}{a_lbl}"
            ));
        } else {
            let mut a_chain = vec![
                format!("atrim=start={t0:.3}:end={t1:.3}"),
                "asetpts=PTS-STARTPTS".to_string(),
                format!("volume={:.2}", clip.volume.clamp(0.0, 2.0)),
            ];
            if clip.voice_cleanup {
                a_chain.push("highpass=f=85,afftdn=nf=-22,loudnorm=I=-16:TP=-1.5:LRA=11".to_string());
            }
            fc.push(format!("[{idx}:a]{}{a_lbl}", a_chain.join(",")));
        }
        a1_labels.push(a_lbl);
    }

    let mut current_v = if v1_labels.len() == 1 {
        v1_labels[0].clone()
    } else {
        // Apply FFmpeg xfade transitions between consecutive V1 clips when any clip selects a transition
        let has_any_tr = base_clips
            .iter()
            .skip(1)
            .any(|p| crate::catalog::find_transition(p.clip.transition_id.as_deref()).is_some());
        if has_any_tr {
            let mut acc_lbl = v1_labels[0].clone();
            let mut acc_dur_s = base_clips[0].clip.duration_ms() as f64 / 1000.0;
            for i in 1..v1_labels.len() {
                let tr_name = crate::catalog::find_transition(base_clips[i].clip.transition_id.as_deref())
                    .map(|t| t.xfade_name)
                    .unwrap_or("fade");
                let tr_dur = (base_clips[i].clip.transition_duration_ms as f64 / 1000.0)
                    .clamp(0.15, (acc_dur_s * 0.45).max(0.15));
                let offset = (acc_dur_s - tr_dur).max(0.0);
                let out_lbl = if i + 1 == v1_labels.len() {
                    "[v_base]".to_string()
                } else {
                    format!("[v_xf_{i}]")
                };
                fc.push(format!(
                    "{acc_lbl}{}xfade=transition={tr_name}:duration={tr_dur:.3}:offset={offset:.3}{out_lbl}",
                    v1_labels[i]
                ));
                acc_lbl = out_lbl;
                acc_dur_s = offset + (base_clips[i].clip.duration_ms() as f64 / 1000.0);
            }
            "[v_base]".to_string()
        } else {
            fc.push(format!(
                "{}concat=n={}:v=1:a=0[v_base]",
                v1_labels.join(""),
                v1_labels.len()
            ));
            "[v_base]".to_string()
        }
    };

    let base_a = if a1_labels.len() == 1 {
        a1_labels[0].clone()
    } else {
        fc.push(format!(
            "{}concat=n={}:v=0:a=1[a_base]",
            a1_labels.join(""),
            a1_labels.len()
        ));
        "[a_base]".to_string()
    };

    // Composite V2+ Video-on-Video overlays dead-centered at offsetX/Y (0.5, 0.5) with rotation & opacity
    for (o_i, p) in overlay_clips.iter().enumerate() {
        let in_idx = overlay_start_idx + o_i;
        let clip = &p.clip;
        let eval = evaluate_clip_transform(clip, clip.duration_ms() / 2);
        let ov_w = (((w as f32) * eval.scale.clamp(0.15, 2.0)).round() as u32 / 2 * 2).max(32);
        let ov_h = (((h as f32) * eval.scale.clamp(0.15, 2.0)).round() as u32 / 2 * 2).max(32);
        let t0 = clip.trim_start_ms as f64 / 1000.0;
        let t1 = clip.trim_end_ms as f64 / 1000.0;
        let start_s = p.start_ms as f64 / 1000.0;
        let end_s = p.end_ms as f64 / 1000.0;

        let mut ov_chain = vec![
            format!("trim=start={t0:.3}:end={t1:.3}"),
            format!("setpts=PTS-STARTPTS+{start_s:.3}/TB"),
            format!("scale={ov_w}:{ov_h}:force_original_aspect_ratio=decrease"),
            "format=rgba".to_string(),
        ];
        if clip.chroma_key_enabled {
            let hex = clip.chroma_key_color_hex.trim_start_matches('#');
            ov_chain.push(format!(
                "chromakey=0x{hex}:{:.2}:0.08",
                clip.chroma_key_similarity.clamp(0.05, 0.75)
            ));
        }
        if eval.rotation_deg.abs() > 0.25 {
            let rad = eval.rotation_deg.to_radians();
            ov_chain.push(format!("rotate={rad:.4}:ow=rotw(iw):oh=roth(ih):c=none"));
        }
        if eval.opacity < 0.99 {
            ov_chain.push(format!(
                "colorchannelmixer=aa={:.2}",
                eval.opacity.clamp(0.05, 1.0)
            ));
        }
        let ov_lbl = format!("[ov_{o_i}]");
        let next_v = format!("[v_comp_{o_i}]");
        fc.push(format!("[{in_idx}:v]{}{ov_lbl}", ov_chain.join(",")));
        fc.push(format!(
            "{current_v}{ov_lbl}overlay=x=W*{:.4}-w/2:y=H*{:.4}-h/2:enable='between(t,{start_s:.3},{end_s:.3})':shortest=0{next_v}",
            eval.offset_x_norm.clamp(0.0, 1.0),
            eval.offset_y_norm.clamp(0.0, 1.0)
        ));
        current_v = next_v;
    }

    // Burn brand watermark if enabled
    if project.watermark.enabled && !project.watermark.text.trim().is_empty() {
        let escaped = escape_drawtext(project.watermark.text.trim());
        let (wx, wy) = match project.watermark.position {
            WatermarkPosition::TopLeft => ("24", "24"),
            WatermarkPosition::TopRight => ("w-tw-24", "24"),
            WatermarkPosition::BottomLeft => ("24", "h-th-24"),
            WatermarkPosition::BottomRight => ("w-tw-24", "h-th-24"),
            WatermarkPosition::Center => ("(w-tw)/2", "(h-th)/2"),
        };
        let next_v = "[v_wm]".to_string();
        fc.push(format!(
            "{current_v}drawtext=text='{escaped}':fontsize={:.0}:fontcolor=white@{:.2}:x={wx}:y={wy}:box=1:boxcolor=black@0.45:boxborderw=8{next_v}",
            project.watermark.font_size.clamp(12.0, 96.0),
            project.watermark.opacity.clamp(0.1, 1.0)
        ));
        current_v = next_v;
    }

    // Mix additional audio tracks A1..An
    let final_a = if audible_audios.is_empty() {
        base_a
    } else {
        let mut mix_inputs = vec![base_a];
        for (i, a) in audible_audios.iter().enumerate() {
            let in_idx = audio_start_idx + i;
            let lbl = format!("[ax_{i}]");
            let dur_s = a.duration_ms as f64 / 1000.0;
            fc.push(format!(
                "[{in_idx}:a]atrim=duration={dur_s:.3},volume={:.2},adelay={}|{}{lbl}",
                a.volume.clamp(0.0, 2.0),
                a.start_time_ms,
                a.start_time_ms
            ));
            mix_inputs.push(lbl);
        }
        fc.push(format!(
            "{}amix=inputs={}:duration=first:dropout_transition=2[a_mix]",
            mix_inputs.join(""),
            mix_inputs.len()
        ));
        "[a_mix]".to_string()
    };

    args.push("-filter_complex".to_string());
    args.push(fc.join(";"));
    args.push("-map".to_string());
    args.push(current_v);
    args.push("-map".to_string());
    args.push(final_a);
    args.push("-c:v".to_string());
    args.push(video_encoder.to_string());
    args.push("-b:v".to_string());
    args.push(format!("{}k", preset.bitrate_kbps.clamp(2_000, 80_000)));
    args.push("-pix_fmt".to_string());
    args.push("yuv420p".to_string());
    args.push("-c:a".to_string());
    args.push("aac".to_string());
    args.push("-b:a".to_string());
    args.push("192k".to_string());
    args.push("-movflags".to_string());
    args.push("+faststart".to_string());
    args.push(output_path.to_string_lossy().to_string());

    Ok(args)
}

fn escape_drawtext(raw: &str) -> String {
    raw.replace('\\', "\\\\")
        .replace('\'', "\\'")
        .replace(':', "\\:")
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::catalog::default_export_presets;
    use crate::models::VideoClip;

    #[test]
    fn export_uses_original_4k_file_never_proxy_and_applies_xfade() {
        let mut project = ProjectDocument::default();
        let make_clip = |id: &str, src: &str, tr: Option<&str>| VideoClip {
            id: id.to_string(),
            file_path: src.to_string(),
            proxy_file_path: Some("C:/cache/proxy_720p.mp4".to_string()),
            display_name: id.to_string(),
            source_duration_ms: 5_000,
            trim_start_ms: 0,
            trim_end_ms: 5_000,
            track_index: 0,
            start_time_ms: 0,
            speed: 1.0,
            volume: 1.0,
            is_muted: false,
            scale: 1.0,
            opacity: 1.0,
            rotation_deg: 0.0,
            offset_x_norm: 0.5,
            offset_y_norm: 0.5,
            brightness: 0.0,
            contrast: 1.0,
            saturation: 1.0,
            effect_id: Some("fx_teal_orange".to_string()),
            transition_id: tr.map(str::to_string),
            transition_duration_ms: 600,
            chroma_key_enabled: false,
            chroma_key_color_hex: "#00FF00".to_string(),
            chroma_key_similarity: 0.28,
            is_reversed: false,
            flip_h: false,
            flip_v: false,
            is_freeze_frame: false,
            voice_cleanup: false,
            width: 3840,
            height: 2160,
            has_audio_stream: true,
            keyframes: Vec::new(),
        };

        let seq = project.active_seq_mut();
        seq.video_clips.push(make_clip("v1a", "C:/raw/shot_4k_a.mp4", None));
        seq.video_clips
            .push(make_clip("v1b", "C:/raw/shot_4k_b.mp4", Some("tr_wipeleft")));

        let preset = default_export_presets()[1].clone();
        let args = build_export_args(&project, &preset, Path::new("C:/out/final.mp4"), "libx265")
            .expect("export args");
        let joined = args.join(" ");

        assert!(joined.contains("C:/raw/shot_4k_a.mp4"));
        assert!(joined.contains("C:/raw/shot_4k_b.mp4"));
        assert!(!joined.contains("proxy_720p.mp4"));
        assert!(joined.contains("xfade=transition=wipeleft"));
    }
}


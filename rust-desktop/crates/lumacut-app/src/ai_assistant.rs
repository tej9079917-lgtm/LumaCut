use crate::ffmpeg_engine::BackgroundEvent;
use crate::models::{new_id, AiProviderConfig, AiProviderKind, SubtitleCue};
use crate::subtitles::parse_subtitles;
use serde::{Deserialize, Serialize};
use std::io::Write;
use std::process::Command;
use std::sync::mpsc::Sender;
use std::thread;

#[cfg(windows)]
use std::os::windows::process::CommandExt;

#[cfg(windows)]
const CREATE_NO_WINDOW: u32 = 0x08000000;

/// Supported languages for AI Subtitles, Auto-Transcription & Translation.
pub const AI_CAPTION_LANGUAGES: &[&str] = &[
    "Auto-Detect",
    "English",
    "Hindi",
    "Hinglish",
    "Telugu",
    "Tamil",
    "Spanish",
    "French",
    "German",
    "Japanese",
    "Korean",
    "Arabic",
    "Portuguese",
];

/// One-click visual styling presets for AI Subtitles & Captions.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AiCaptionStylePreset {
    YoutubeClean,
    ReelsViral,
    CinemaLetterbox,
    KaraokeBox,
    MinimalPodcast,
}

impl AiCaptionStylePreset {
    pub const ALL: [AiCaptionStylePreset; 5] = [
        AiCaptionStylePreset::YoutubeClean,
        AiCaptionStylePreset::ReelsViral,
        AiCaptionStylePreset::CinemaLetterbox,
        AiCaptionStylePreset::KaraokeBox,
        AiCaptionStylePreset::MinimalPodcast,
    ];

    pub fn label(self) -> &'static str {
        match self {
            AiCaptionStylePreset::YoutubeClean => "YouTube Clean",
            AiCaptionStylePreset::ReelsViral => "Reels / TikTok Viral",
            AiCaptionStylePreset::CinemaLetterbox => "Cinema Letterbox",
            AiCaptionStylePreset::KaraokeBox => "Karaoke Box",
            AiCaptionStylePreset::MinimalPodcast => "Minimal Podcast",
        }
    }

    pub fn apply_to_cue(self, cue: &mut SubtitleCue) {
        match self {
            AiCaptionStylePreset::YoutubeClean => {
                cue.font_size_px = 28.0;
                cue.color_hex = "#FFFFFF".to_string();
                cue.background_plate = true;
                cue.plate_opacity = 0.62;
                cue.outline_enabled = true;
                cue.pos_y_norm = 0.87;
                cue.word_pop = false;
            }
            AiCaptionStylePreset::ReelsViral => {
                cue.font_size_px = 40.0;
                cue.color_hex = "#D9FF00".to_string();
                cue.background_plate = false;
                cue.plate_opacity = 0.0;
                cue.outline_enabled = true;
                cue.pos_y_norm = 0.72;
                cue.word_pop = true;
            }
            AiCaptionStylePreset::CinemaLetterbox => {
                cue.font_size_px = 24.0;
                cue.color_hex = "#F5F0E1".to_string();
                cue.background_plate = false;
                cue.plate_opacity = 0.0;
                cue.outline_enabled = true;
                cue.pos_y_norm = 0.91;
                cue.word_pop = false;
            }
            AiCaptionStylePreset::KaraokeBox => {
                cue.font_size_px = 32.0;
                cue.color_hex = "#FFFFFF".to_string();
                cue.background_plate = true;
                cue.plate_opacity = 0.85;
                cue.outline_enabled = false;
                cue.pos_y_norm = 0.82;
                cue.word_pop = true;
            }
            AiCaptionStylePreset::MinimalPodcast => {
                cue.font_size_px = 26.0;
                cue.color_hex = "#E8ECF2".to_string();
                cue.background_plate = true;
                cue.plate_opacity = 0.48;
                cue.outline_enabled = false;
                cue.pos_y_norm = 0.86;
                cue.word_pop = false;
            }
        }
    }
}

#[derive(Debug, Clone)]
pub struct AiSubtitleRequest {
    pub source_media_path: Option<String>,
    pub clip_display_name: String,
    pub timeline_duration_ms: u64,
    pub script_text: String,
    pub language: String,
    pub max_words_per_cue: usize,
    pub style: AiCaptionStylePreset,
    pub uppercase: bool,
    pub include_speaker: bool,
    pub track_index: usize,
    pub replace_layer: bool,
}

#[derive(Debug, Clone)]
pub struct AiChatMessage {
    pub is_user: bool,
    pub text: String,
    pub badge: Option<String>,
}

/// Concrete, non-destructive, undoable editing actions produced by local or BYOK cloud AI.
#[derive(Debug, Clone, PartialEq, Serialize, Deserialize)]
#[serde(tag = "action")]
pub enum AiEditAction {
    ApplyCinematicLook { preset: String },
    ApplyDarkThrillerLook,
    ApplyFilmLook,
    MatchClipColors,
    ConvertAspectRatio { aspect: String },
    AddSmoothTransitions { transition_id: String },
    CleanDialogueAudio,
    DetectScenes,
    DetectSilences,
    GenerateSmartSubtitles,
    AddAnimatedTitle { text: String },
    BlurBackground,
    BuildRoughCut { max_seconds: u64 },
}

/// Deterministic offline natural-language planner so AI editing commands always produce real,
/// editable, undoable timeline changes even with zero internet or API keys.
pub fn plan_local_ai_actions(prompt: &str) -> (String, Vec<AiEditAction>) {
    let q = prompt.to_ascii_lowercase();
    let mut actions = Vec::new();
    let mut notes = Vec::new();

    if q.contains("thriller") || q.contains("dark") || q.contains("moody") || q.contains("noir") {
        actions.push(AiEditAction::ApplyDarkThrillerLook);
        notes.push("Applied a cool shadow / high-contrast Dark Thriller color node");
    } else if q.contains("film") || q.contains("kodak") || q.contains("vintage") {
        actions.push(AiEditAction::ApplyFilmLook);
        notes.push("Added 35mm film color node + subtle Film Grain VFX node");
    } else if q.contains("cinematic") || q.contains("color") || q.contains("grade") {
        actions.push(AiEditAction::ApplyCinematicLook {
            preset: "teal_orange".to_string(),
        });
        notes.push("Created an editable Teal & Orange primary color grading node");
    }

    if q.contains("match") && q.contains("color") {
        actions.push(AiEditAction::MatchClipColors);
        notes.push("Matched active clip's color node graph across V1 timeline clips");
    }

    if q.contains("vertical")
        || q.contains("reel")
        || q.contains("tiktok")
        || q.contains("shorts")
        || q.contains("9:16")
    {
        actions.push(AiEditAction::ConvertAspectRatio {
            aspect: "9:16".to_string(),
        });
        notes.push("Reframed project sequence to 9:16 vertical format");
    } else if q.contains("square") || q.contains("1:1") {
        actions.push(AiEditAction::ConvertAspectRatio {
            aspect: "1:1".to_string(),
        });
        notes.push("Reframed project sequence to 1:1 square format");
    }

    if q.contains("transition") || q.contains("smooth") || q.contains("dissolve") {
        actions.push(AiEditAction::AddSmoothTransitions {
            transition_id: "tr_dissolve".to_string(),
        });
        notes.push("Applied smooth Film Dissolve transitions across consecutive V1 cuts");
    }

    if q.contains("noise")
        || q.contains("clean")
        || q.contains("voice")
        || q.contains("dialogue")
        || q.contains("audio")
    {
        actions.push(AiEditAction::CleanDialogueAudio);
        notes.push("Enabled Fairlight Voice Denoise, Compressor, De-Esser & -14 LUFS Loudnorm");
    }

    if q.contains("scene") || q.contains("shot") {
        actions.push(AiEditAction::DetectScenes);
        notes.push("Launched local FFmpeg scene-cut detection on the selected clip");
    }

    if q.contains("silence") || q.contains("dead space") || q.contains("jump cut") {
        actions.push(AiEditAction::DetectSilences);
        notes.push("Launched local FFmpeg silence detection to mark dead-space cuts");
    }

    if q.contains("subtitle") || q.contains("caption") || q.contains("transcrib") {
        actions.push(AiEditAction::GenerateSmartSubtitles);
        notes.push("Generated editable timed subtitle cues on the Subtitle track");
    }

    if q.contains("title") || q.contains("intro") || q.contains("outro") {
        let title_text = if q.contains("intro") {
            "WELCOME BACK • LUMACUT STUDIO"
        } else if q.contains("outro") {
            "THANKS FOR WATCHING • SUBSCRIBE"
        } else {
            "CINEMATIC CHAPTER TITLE"
        };
        actions.push(AiEditAction::AddAnimatedTitle {
            text: title_text.to_string(),
        });
        notes.push("Inserted an editable animated title overlay at the playhead");
    }

    if q.contains("blur") && q.contains("background") {
        actions.push(AiEditAction::BlurBackground);
        notes.push("Inserted a Gaussian Blur + Vignette VFX node chain");
    }

    if q.contains("rough cut") || q.contains("highlight") || q.contains("travel") {
        let max_s = if q.contains("30") { 30 } else { 60 };
        actions.push(AiEditAction::BuildRoughCut { max_seconds: max_s });
        notes.push("Assembled a rough cut from your Media Bin with smooth transitions");
    }

    if actions.is_empty() {
        actions.push(AiEditAction::ApplyCinematicLook {
            preset: "balanced".to_string(),
        });
        actions.push(AiEditAction::AddSmoothTransitions {
            transition_id: "tr_fade".to_string(),
        });
        notes.push(
            "Applied a balanced cinematic color node and cross-dissolve transitions (all editable & undoable)",
        );
    }

    (notes.join(". ") + ".", actions)
}

/// Runs an AI assistant prompt asynchronously across Google Gemini, OpenAI, Anthropic Claude,
/// DeepSeek, or a local offline GGUF/Ollama endpoint, always paired with editable local timeline actions.
pub fn run_ai_prompt_async(
    prompt: String,
    ai_config: AiProviderConfig,
    timeline_context: String,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        use crate::models::AiProviderKind;

        let (local_summary, local_actions) = plan_local_ai_actions(&prompt);
        let actions_json = serde_json::to_string(&local_actions).ok();

        let sys_prompt = format!(
            "You are LumaCut Studio's pro NLE editing assistant. Give a concise 2-sentence post-production action plan for this request: '{prompt}'. Current timeline: {timeline_context}."
        );

        let try_gemini = |key: &str, model: &str| -> Option<(String, &'static str)> {
            if key.trim().is_empty() {
                return None;
            }
            let m = if model.trim().is_empty() { "gemini-2.5-flash" } else { model.trim() };
            let url = format!(
                "https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent?key={}",
                key.trim()
            );
            let body = serde_json::json!({
                "contents": [{"parts": [{"text": sys_prompt}]}]
            });
            let resp = ureq::post(&url).send_json(body).ok()?;
            let val = resp.into_json::<serde_json::Value>().ok()?;
            let txt = val.pointer("/candidates/0/content/parts/0/text")?.as_str()?;
            Some((txt.trim().to_string(), "Gemini"))
        };

        let try_openai_compat =
            |url: &str, key: &str, model: &str, tag: &'static str| -> Option<(String, &'static str)> {
                if tag != "Offline LLM" && key.trim().is_empty() {
                    return None;
                }
                let body = serde_json::json!({
                    "model": model.trim(),
                    "messages": [
                        {"role": "system", "content": "You are LumaCut Studio's NLE editing assistant. Reply in 2 concise sentences describing the edit."},
                        {"role": "user", "content": format!("Request: {prompt}. Timeline: {timeline_context}")}
                    ]
                });
                let mut req = ureq::post(url);
                if !key.trim().is_empty() {
                    req = req.set("Authorization", &format!("Bearer {}", key.trim()));
                }
                let resp = req.send_json(body).ok()?;
                let val = resp.into_json::<serde_json::Value>().ok()?;
                let txt = val.pointer("/choices/0/message/content")?.as_str()?;
                Some((txt.trim().to_string(), tag))
            };

        let try_claude = |key: &str, model: &str| -> Option<(String, &'static str)> {
            if key.trim().is_empty() {
                return None;
            }
            let m = if model.trim().is_empty() {
                "claude-3-5-sonnet-latest"
            } else {
                model.trim()
            };
            let body = serde_json::json!({
                "model": m,
                "max_tokens": 220,
                "messages": [{"role": "user", "content": sys_prompt}]
            });
            let resp = ureq::post("https://api.anthropic.com/v1/messages")
                .set("x-api-key", key.trim())
                .set("anthropic-version", "2023-06-01")
                .send_json(body)
                .ok()?;
            let val = resp.into_json::<serde_json::Value>().ok()?;
            let txt = val.pointer("/content/0/text")?.as_str()?;
            Some((txt.trim().to_string(), "Claude"))
        };

        let result: Option<(String, &'static str)> = match ai_config.preferred_provider {
            AiProviderKind::Gemini => try_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model),
            AiProviderKind::OpenAi => try_openai_compat(
                "https://api.openai.com/v1/chat/completions",
                &ai_config.openai_api_key,
                &ai_config.openai_model,
                "OpenAI",
            ),
            AiProviderKind::Claude => try_claude(&ai_config.claude_api_key, &ai_config.claude_model),
            AiProviderKind::DeepSeek => try_openai_compat(
                "https://api.deepseek.com/chat/completions",
                &ai_config.deepseek_api_key,
                &ai_config.deepseek_model,
                "DeepSeek",
            ),
            AiProviderKind::OfflineLocal => {
                if !ai_config.local_llm_endpoint.trim().is_empty() {
                    try_openai_compat(
                        &ai_config.local_llm_endpoint,
                        "",
                        &ai_config.selected_offline_llm_id,
                        "Offline LLM",
                    )
                } else {
                    None
                }
            }
            AiProviderKind::Auto => try_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model)
                .or_else(|| {
                    try_openai_compat(
                        "https://api.openai.com/v1/chat/completions",
                        &ai_config.openai_api_key,
                        &ai_config.openai_model,
                        "OpenAI",
                    )
                })
                .or_else(|| try_claude(&ai_config.claude_api_key, &ai_config.claude_model))
                .or_else(|| {
                    try_openai_compat(
                        "https://api.deepseek.com/chat/completions",
                        &ai_config.deepseek_api_key,
                        &ai_config.deepseek_model,
                        "DeepSeek",
                    )
                }),
        };

        if let Some((text, tag)) = result {
            let _ = tx.send(BackgroundEvent::AiCommandResult {
                prompt,
                summary: format!("[{tag}] {text}\nApplied: {local_summary}"),
                actions_json,
                used_cloud: tag != "Offline LLM",
            });
            return;
        }

        let _ = tx.send(BackgroundEvent::AiCommandResult {
            prompt,
            summary: local_summary,
            actions_json,
            used_cloud: false,
        });
    });
}

/// Pure-Rust base64 encoder (used for multimodal Gemini audio transcription without extra crates).
pub fn base64_encode(input: &[u8]) -> String {
    const TABLE: &[u8; 64] =
        b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    let mut out = String::with_capacity(input.len().div_ceil(3) * 4);
    for chunk in input.chunks(3) {
        let b0 = chunk[0] as u32;
        let b1 = if chunk.len() > 1 { chunk[1] as u32 } else { 0 };
        let b2 = if chunk.len() > 2 { chunk[2] as u32 } else { 0 };
        let triple = (b0 << 16) | (b1 << 8) | b2;
        out.push(TABLE[((triple >> 18) & 0x3F) as usize] as char);
        out.push(TABLE[((triple >> 12) & 0x3F) as usize] as char);
        if chunk.len() > 1 {
            out.push(TABLE[((triple >> 6) & 0x3F) as usize] as char);
        } else {
            out.push('=');
        }
        if chunk.len() > 2 {
            out.push(TABLE[(triple & 0x3F) as usize] as char);
        } else {
            out.push('=');
        }
    }
    out
}

/// Splits any voiceover script or dialogue lines into properly timed, styled `SubtitleCue`s.
pub fn chunk_script_into_cues(
    script: &str,
    total_duration_ms: u64,
    max_words: usize,
    language: &str,
    style: AiCaptionStylePreset,
    uppercase: bool,
    include_speaker: bool,
    track_index: usize,
) -> Vec<SubtitleCue> {
    let max_w = max_words.clamp(2, 18);
    let mut segments: Vec<(String, String)> = Vec::new();
    for raw_line in script.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        let (speaker, body) = if let Some(colon) = line.find(':') {
            let prefix = line[..colon].trim();
            let rest = line[colon + 1..].trim();
            if !prefix.is_empty() && prefix.len() <= 24 && !rest.is_empty() {
                (prefix.to_string(), rest)
            } else {
                ("Speaker 1".to_string(), line)
            }
        } else {
            ("Speaker 1".to_string(), line)
        };

        let words: Vec<&str> = body.split_whitespace().collect();
        let mut idx = 0usize;
        while idx < words.len() {
            let end = (idx + max_w).min(words.len());
            // Prefer breaking right after sentence punctuation if near chunk end
            let mut chosen_end = end;
            for k in (idx + 2).min(end)..end {
                let w = words[k - 1];
                if w.ends_with('.') || w.ends_with('!') || w.ends_with('?') {
                    chosen_end = k;
                    break;
                }
            }
            let phrase = words[idx..chosen_end].join(" ");
            if !phrase.is_empty() {
                segments.push((speaker.clone(), phrase));
            }
            idx = chosen_end;
        }
    }

    if segments.is_empty() {
        return Vec::new();
    }

    let total_ms = total_duration_ms.max((segments.len() as u64) * 1_600);
    let total_chars: usize = segments
        .iter()
        .map(|(_, t)| t.chars().count().max(4))
        .sum::<usize>()
        .max(1);

    let mut cursor_ms: u64 = 0;
    let seg_count = segments.len();
    let mut cues = Vec::with_capacity(seg_count);
    for (i, (speaker, raw_text)) in segments.into_iter().enumerate() {
        let weight = raw_text.chars().count().max(4) as f64 / total_chars as f64;
        let dur = ((total_ms as f64) * weight).round() as u64;
        let end_ms = if i + 1 == seg_count {
            total_ms
        } else {
            (cursor_ms + dur.max(900)).min(total_ms)
        };
        let mut text = if uppercase {
            raw_text.to_uppercase()
        } else {
            raw_text
        };
        if include_speaker && !speaker.is_empty() {
            text = format!("{speaker}: {text}");
        }
        let mut cue = SubtitleCue {
            id: new_id(),
            start_ms: cursor_ms,
            end_ms: end_ms.max(cursor_ms + 750),
            text,
            track_index,
            speaker: if include_speaker {
                speaker
            } else {
                String::new()
            },
            language: language.to_string(),
            font_size_px: 28.0,
            color_hex: "#FFFFFF".to_string(),
            background_plate: true,
            pos_y_norm: 0.86,
            outline_enabled: true,
            plate_opacity: 0.65,
            word_pop: false,
        };
        style.apply_to_cue(&mut cue);
        cues.push(cue);
        cursor_ms = end_ms;
    }
    cues
}

fn finalize_parsed_cues(
    mut cues: Vec<SubtitleCue>,
    req: &AiSubtitleRequest,
) -> Vec<SubtitleCue> {
    for cue in &mut cues {
        cue.id = new_id();
        cue.track_index = req.track_index;
        cue.language = req.language.clone();
        if req.uppercase {
            cue.text = cue.text.to_uppercase();
        }
        if !req.include_speaker {
            cue.speaker.clear();
        }
        req.style.apply_to_cue(cue);
    }
    cues
}

fn strip_code_fences(raw: &str) -> String {
    let trimmed = raw.trim();
    if let Some(rest) = trimmed.strip_prefix("```") {
        let after_lang = rest.find('\n').map(|i| &rest[i + 1..]).unwrap_or(rest);
        if let Some(end) = after_lang.rfind("```") {
            return after_lang[..end].trim().to_string();
        }
    }
    trimmed.to_string()
}

fn hidden_cmd(program: &str) -> Command {
    #[allow(unused_mut)]
    let mut cmd = Command::new(program);
    #[cfg(windows)]
    {
        cmd.creation_flags(CREATE_NO_WINDOW);
    }
    cmd
}

/// Extracts 16kHz mono WAV (up to 180s) via FFmpeg and auto-transcribes with:
/// 1) Gemini multimodal audio (when Gemini key is configured),
/// 2) OpenAI Whisper API (`/v1/audio/transcriptions`, when OpenAI key is configured),
/// 3) Local FFmpeg `silencedetect` speech-interval segmentation (100% offline fallback).
pub fn run_ai_transcribe_clip_async(
    req: AiSubtitleRequest,
    ai_config: AiProviderConfig,
    ffmpeg_bin: String,
    ffmpeg_available: bool,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        let Some(src_path) = req.source_media_path.clone() else {
            let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                error: "Place or select a video/audio clip on the timeline first to auto-transcribe."
                    .to_string(),
            });
            return;
        };

        // 1. Extract compact 16kHz mono WAV clip (max 150s / ~4.8MB) via FFmpeg
        let wav_path = std::env::temp_dir().join(format!("lumacut_sub_{}.wav", new_id()));
        let mut extracted_wav = false;
        if ffmpeg_available {
            let status = hidden_cmd(&ffmpeg_bin)
                .args([
                    "-y",
                    "-hide_banner",
                    "-loglevel",
                    "error",
                    "-i",
                    &src_path,
                    "-vn",
                    "-ac",
                    "1",
                    "-ar",
                    "16000",
                    "-t",
                    "150",
                    "-f",
                    "wav",
                ])
                .arg(&wav_path)
                .status();
            if status.map(|s| s.success()).unwrap_or(false) && wav_path.exists() {
                extracted_wav = true;
            }
        }

        // 2. Try Gemini Multimodal Audio Transcription if configured
        let use_gemini = !ai_config.gemini_api_key.trim().is_empty()
            && matches!(
                ai_config.preferred_provider,
                AiProviderKind::Auto | AiProviderKind::Gemini
            );
        if extracted_wav && use_gemini {
            if let Ok(wav_bytes) = std::fs::read(&wav_path) {
                if !wav_bytes.is_empty() && wav_bytes.len() <= 14 * 1024 * 1024 {
                    let b64 = base64_encode(&wav_bytes);
                    let model = if ai_config.gemini_model.trim().is_empty() {
                        "gemini-2.5-flash"
                    } else {
                        ai_config.gemini_model.trim()
                    };
                    let lang_hint = if req.language == "Auto-Detect" {
                        "the spoken language".to_string()
                    } else {
                        req.language.clone()
                    };
                    let prompt = format!(
                        "Transcribe this audio accurately into standard SRT subtitle format in {lang_hint}. Keep each subtitle concise (max {} words per cue) with accurate HH:MM:SS,mmm --> HH:MM:SS,mmm timestamps. Return ONLY raw SRT text with no commentary.",
                        req.max_words_per_cue
                    );
                    let url = format!(
                        "https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={}",
                        ai_config.gemini_api_key.trim()
                    );
                    let body = serde_json::json!({
                        "contents": [{
                            "parts": [
                                {"text": prompt},
                                {"inline_data": {"mime_type": "audio/wav", "data": b64}}
                            ]
                        }]
                    });
                    if let Ok(resp) = ureq::post(&url).send_json(body) {
                        if let Ok(val) = resp.into_json::<serde_json::Value>() {
                            if let Some(txt) =
                                val.pointer("/candidates/0/content/parts/0/text").and_then(|v| v.as_str())
                            {
                                let srt = strip_code_fences(txt);
                                let parsed = finalize_parsed_cues(parse_subtitles(&srt), &req);
                                if !parsed.is_empty() {
                                    let _ = std::fs::remove_file(&wav_path);
                                    let count = parsed.len();
                                    let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
                                        cues: parsed,
                                        track_index: req.track_index,
                                        replace_layer: req.replace_layer,
                                        summary: format!(
                                            "Gemini Audio transcribed {count} timed captions ({}) on Sub{}",
                                            req.language,
                                            req.track_index + 1
                                        ),
                                        engine_badge: "Gemini Audio AI".to_string(),
                                    });
                                    return;
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Try OpenAI Whisper API (`/v1/audio/transcriptions`) if configured
        let use_openai = !ai_config.openai_api_key.trim().is_empty()
            && matches!(
                ai_config.preferred_provider,
                AiProviderKind::Auto | AiProviderKind::OpenAi
            );
        if extracted_wav && use_openai {
            if let Ok(wav_bytes) = std::fs::read(&wav_path) {
                let boundary = format!("----LumaCutBoundary{}", new_id());
                let mut mp_body: Vec<u8> = Vec::with_capacity(wav_bytes.len() + 1024);
                let _ = write!(
                    mp_body,
                    "--{boundary}\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\nwhisper-1\r\n"
                );
                let _ = write!(
                    mp_body,
                    "--{boundary}\r\nContent-Disposition: form-data; name=\"response_format\"\r\n\r\nsrt\r\n"
                );
                let _ = write!(
                    mp_body,
                    "--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"clip.wav\"\r\nContent-Type: audio/wav\r\n\r\n"
                );
                mp_body.extend_from_slice(&wav_bytes);
                let _ = write!(mp_body, "\r\n--{boundary}--\r\n");

                let ctype = format!("multipart/form-data; boundary={boundary}");
                if let Ok(resp) = ureq::post("https://api.openai.com/v1/audio/transcriptions")
                    .set("Authorization", &format!("Bearer {}", ai_config.openai_api_key.trim()))
                    .set("Content-Type", &ctype)
                    .send_bytes(&mp_body)
                {
                    if let Ok(srt) = resp.into_string() {
                        let parsed = finalize_parsed_cues(parse_subtitles(&srt), &req);
                        if !parsed.is_empty() {
                            let _ = std::fs::remove_file(&wav_path);
                            let count = parsed.len();
                            let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
                                cues: parsed,
                                track_index: req.track_index,
                                replace_layer: req.replace_layer,
                                summary: format!(
                                    "OpenAI Whisper transcribed {count} timed captions on Sub{}",
                                    req.track_index + 1
                                ),
                                engine_badge: "OpenAI Whisper".to_string(),
                            });
                            return;
                        }
                    }
                }
            }
        }

        let _ = std::fs::remove_file(&wav_path);

        // 4. Local Offline FFmpeg Speech-Interval Detection Fallback (always works offline!)
        let mut speech_spans: Vec<(u64, u64)> = Vec::new();
        let total_ms = req.timeline_duration_ms.max(4_000);
        if ffmpeg_available {
            if let Ok(out) = hidden_cmd(&ffmpeg_bin)
                .args([
                    "-hide_banner",
                    "-i",
                    &src_path,
                    "-af",
                    "silencedetect=noise=-32dB:d=0.45",
                    "-f",
                    "null",
                    "-",
                ])
                .output()
            {
                let stderr = String::from_utf8_lossy(&out.stderr);
                let mut silences: Vec<(u64, u64)> = Vec::new();
                let mut cur_start: Option<u64> = None;
                for line in stderr.lines() {
                    if let Some(p) = line.find("silence_start:") {
                        if let Ok(s) = line[p + 14..].trim().split_whitespace().next().unwrap_or("").parse::<f64>() {
                            cur_start = Some((s * 1000.0).round() as u64);
                        }
                    } else if let Some(p) = line.find("silence_end:") {
                        if let Ok(e) = line[p + 12..].trim().split_whitespace().next().unwrap_or("").parse::<f64>() {
                            let end_ms = (e * 1000.0).round() as u64;
                            let start_ms = cur_start.take().unwrap_or(end_ms.saturating_sub(500));
                            silences.push((start_ms, end_ms));
                        }
                    }
                }
                let mut cursor = 0u64;
                for (s0, s1) in silences {
                    if s0 > cursor + 400 {
                        speech_spans.push((cursor, s0));
                    }
                    cursor = s1.max(cursor);
                }
                if total_ms > cursor + 400 {
                    speech_spans.push((cursor, total_ms));
                }
            }
        }

        if speech_spans.is_empty() {
            let step = 3_200u64;
            let mut t = 0u64;
            while t < total_ms && speech_spans.len() < 40 {
                speech_spans.push((t, (t + step).min(total_ms)));
                t += step;
            }
        }

        let mut cues = Vec::new();
        for (idx, (s, e)) in speech_spans.into_iter().take(60).enumerate() {
            // Split long speech spans into crisp ~3.5s caption blocks
            let mut cur = s;
            let mut sub_part = 0usize;
            while cur < e && cues.len() < 80 {
                let end = (cur + 3_500).min(e);
                let label = if sub_part == 0 {
                    format!("Speech segment {} — {}", idx + 1, req.clip_display_name)
                } else {
                    format!("Speech segment {}.{} (edit caption)", idx + 1, sub_part + 1)
                };
                let text = if req.uppercase {
                    label.to_uppercase()
                } else {
                    label
                };
                let mut cue = SubtitleCue {
                    id: new_id(),
                    start_ms: cur,
                    end_ms: end.max(cur + 600),
                    text,
                    track_index: req.track_index,
                    speaker: if req.include_speaker {
                        "Speaker 1".to_string()
                    } else {
                        String::new()
                    },
                    language: req.language.clone(),
                    font_size_px: 28.0,
                    color_hex: "#FFFFFF".to_string(),
                    background_plate: true,
                    pos_y_norm: 0.86,
                    outline_enabled: true,
                    plate_opacity: 0.65,
                    word_pop: false,
                };
                req.style.apply_to_cue(&mut cue);
                cues.push(cue);
                cur = end;
                sub_part += 1;
            }
        }

        let count = cues.len();
        let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
            cues,
            track_index: req.track_index,
            replace_layer: req.replace_layer,
            summary: format!(
                "Detected {count} speech-timed caption blocks on Sub{} (add a Gemini or OpenAI key in Settings for automatic word-for-word speech transcription).",
                req.track_index + 1
            ),
            engine_badge: "Local FFmpeg Speech Timing".to_string(),
        });
    });
}

/// Converts a pasted script or topic prompt into timed, styled subtitle cues using Cloud/Offline LLM or local smart chunking.
pub fn run_ai_script_to_captions_async(
    req: AiSubtitleRequest,
    ai_config: AiProviderConfig,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        let raw_input = req.script_text.trim().to_string();
        if raw_input.is_empty() {
            let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                error: "Enter a script, dialogue, or video topic first.".to_string(),
            });
            return;
        }

        let total_secs = (req.timeline_duration_ms.max(5_000) as f64 / 1000.0).round() as u64;
        let prompt = format!(
            "Convert or expand the following script/topic into standard SRT subtitles totaling about {total_secs} seconds in {} with at most {} words per cue. Return ONLY valid SRT text (no markdown fences or commentary):\n\n{raw_input}",
            req.language, req.max_words_per_cue
        );

        // Try configured LLM first for high-quality timing/captioning
        if let Some((reply, tag)) = call_configured_text_llm(&ai_config, &prompt) {
            let cleaned = strip_code_fences(&reply);
            let parsed = finalize_parsed_cues(parse_subtitles(&cleaned), &req);
            if !parsed.is_empty() {
                let count = parsed.len();
                let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
                    cues: parsed,
                    track_index: req.track_index,
                    replace_layer: req.replace_layer,
                    summary: format!(
                        "[{tag}] Generated {count} styled AI captions on Sub{}",
                        req.track_index + 1
                    ),
                    engine_badge: format!("{tag} Captions"),
                });
                return;
            }
        }

        // Local deterministic punctuation & word-rate caption chunker
        let cues = chunk_script_into_cues(
            &raw_input,
            req.timeline_duration_ms,
            req.max_words_per_cue,
            &req.language,
            req.style,
            req.uppercase,
            req.include_speaker,
            req.track_index,
        );
        let count = cues.len();
        let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
            cues,
            track_index: req.track_index,
            replace_layer: req.replace_layer,
            summary: format!(
                "Generated {count} timed captions ({} words/cue) on Sub{}",
                req.max_words_per_cue,
                req.track_index + 1
            ),
            engine_badge: "Smart Caption Chunker".to_string(),
        });
    });
}

/// Translates existing subtitle cues into a target language while preserving exact start/end timestamps.
pub fn run_ai_translate_captions_async(
    existing_cues: Vec<SubtitleCue>,
    target_language: String,
    target_track_index: usize,
    replace_layer: bool,
    style: AiCaptionStylePreset,
    ai_config: AiProviderConfig,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        if existing_cues.is_empty() {
            let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                error: "No existing subtitles to translate. Generate or import subtitles first."
                    .to_string(),
            });
            return;
        }

        let numbered: String = existing_cues
            .iter()
            .enumerate()
            .map(|(i, c)| format!("{}|{}", i + 1, c.text.replace('\n', " ")))
            .collect::<Vec<_>>()
            .join("\n");

        let prompt = format!(
            "Translate each numbered subtitle line into {target_language}. Preserve the exact 'NUMBER|TRANSLATED TEXT' format, one line per subtitle, with natural conversational phrasing and NO extra text:\n\n{numbered}"
        );

        let Some((reply, tag)) = call_configured_text_llm(&ai_config, &prompt) else {
            let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                error: "Configure a Gemini, OpenAI, Claude, DeepSeek API key or local Offline LLM in Settings to translate captions.".to_string(),
            });
            return;
        };

        let cleaned = strip_code_fences(&reply);
        let mut translated_lines: Vec<String> = Vec::new();
        for line in cleaned.lines() {
            let t = line.trim();
            if t.is_empty() {
                continue;
            }
            if let Some(pipe) = t.find('|') {
                translated_lines.push(t[pipe + 1..].trim().to_string());
            } else {
                translated_lines.push(t.to_string());
            }
        }

        let mut out_cues = Vec::with_capacity(existing_cues.len());
        for (idx, src) in existing_cues.into_iter().enumerate() {
            let text = translated_lines
                .get(idx)
                .filter(|s| !s.is_empty())
                .cloned()
                .unwrap_or(src.text);
            let mut cue = SubtitleCue {
                id: new_id(),
                start_ms: src.start_ms,
                end_ms: src.end_ms,
                text,
                track_index: target_track_index,
                speaker: src.speaker,
                language: target_language.clone(),
                font_size_px: src.font_size_px,
                color_hex: src.color_hex,
                background_plate: src.background_plate,
                pos_y_norm: src.pos_y_norm,
                outline_enabled: src.outline_enabled,
                plate_opacity: src.plate_opacity,
                word_pop: src.word_pop,
            };
            style.apply_to_cue(&mut cue);
            out_cues.push(cue);
        }

        let count = out_cues.len();
        let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
            cues: out_cues,
            track_index: target_track_index,
            replace_layer,
            summary: format!(
                "[{tag}] Translated {count} captions to {target_language} on Sub{}",
                target_track_index + 1
            ),
            engine_badge: format!("{tag} Translate"),
        });
    });
}

fn call_configured_text_llm(
    ai_config: &AiProviderConfig,
    user_prompt: &str,
) -> Option<(String, &'static str)> {
    let try_gemini = |key: &str, model: &str| -> Option<(String, &'static str)> {
        if key.trim().is_empty() {
            return None;
        }
        let m = if model.trim().is_empty() {
            "gemini-2.5-flash"
        } else {
            model.trim()
        };
        let url = format!(
            "https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent?key={}",
            key.trim()
        );
        let body = serde_json::json!({
            "contents": [{"parts": [{"text": user_prompt}]}]
        });
        let resp = ureq::post(&url).send_json(body).ok()?;
        let val = resp.into_json::<serde_json::Value>().ok()?;
        let txt = val.pointer("/candidates/0/content/parts/0/text")?.as_str()?;
        Some((txt.trim().to_string(), "Gemini"))
    };

    let try_openai_compat =
        |url: &str, key: &str, model: &str, tag: &'static str| -> Option<(String, &'static str)> {
            if tag != "Offline LLM" && key.trim().is_empty() {
                return None;
            }
            let body = serde_json::json!({
                "model": model.trim(),
                "messages": [
                    {"role": "system", "content": "You are a precise professional video subtitling and translation engine."},
                    {"role": "user", "content": user_prompt}
                ]
            });
            let mut req = ureq::post(url);
            if !key.trim().is_empty() {
                req = req.set("Authorization", &format!("Bearer {}", key.trim()));
            }
            let resp = req.send_json(body).ok()?;
            let val = resp.into_json::<serde_json::Value>().ok()?;
            let txt = val.pointer("/choices/0/message/content")?.as_str()?;
            Some((txt.trim().to_string(), tag))
        };

    let try_claude = |key: &str, model: &str| -> Option<(String, &'static str)> {
        if key.trim().is_empty() {
            return None;
        }
        let m = if model.trim().is_empty() {
            "claude-3-5-sonnet-latest"
        } else {
            model.trim()
        };
        let body = serde_json::json!({
            "model": m,
            "max_tokens": 1200,
            "messages": [{"role": "user", "content": user_prompt}]
        });
        let resp = ureq::post("https://api.anthropic.com/v1/messages")
            .set("x-api-key", key.trim())
            .set("anthropic-version", "2023-06-01")
            .send_json(body)
            .ok()?;
        let val = resp.into_json::<serde_json::Value>().ok()?;
        let txt = val.pointer("/content/0/text")?.as_str()?;
        Some((txt.trim().to_string(), "Claude"))
    };

    match ai_config.preferred_provider {
        AiProviderKind::Gemini => try_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model),
        AiProviderKind::OpenAi => try_openai_compat(
            "https://api.openai.com/v1/chat/completions",
            &ai_config.openai_api_key,
            &ai_config.openai_model,
            "OpenAI",
        ),
        AiProviderKind::Claude => try_claude(&ai_config.claude_api_key, &ai_config.claude_model),
        AiProviderKind::DeepSeek => try_openai_compat(
            "https://api.deepseek.com/chat/completions",
            &ai_config.deepseek_api_key,
            &ai_config.deepseek_model,
            "DeepSeek",
        ),
        AiProviderKind::OfflineLocal => {
            if !ai_config.local_llm_endpoint.trim().is_empty() {
                try_openai_compat(
                    &ai_config.local_llm_endpoint,
                    "",
                    &ai_config.selected_offline_llm_id,
                    "Offline LLM",
                )
            } else {
                None
            }
        }
        AiProviderKind::Auto => try_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model)
            .or_else(|| {
                try_openai_compat(
                    "https://api.openai.com/v1/chat/completions",
                    &ai_config.openai_api_key,
                    &ai_config.openai_model,
                    "OpenAI",
                )
            })
            .or_else(|| try_claude(&ai_config.claude_api_key, &ai_config.claude_model))
            .or_else(|| {
                try_openai_compat(
                    "https://api.deepseek.com/chat/completions",
                    &ai_config.deepseek_api_key,
                    &ai_config.deepseek_model,
                    "DeepSeek",
                )
            }),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn natural_language_planner_maps_complex_prompt_to_editable_actions() {
        let (summary, actions) = plan_local_ai_actions(
            "Make a 30-second vertical Instagram Reel, make it cinematic, clean the voice noise, and add subtitles",
        );
        assert!(!summary.is_empty());
        assert!(actions.contains(&AiEditAction::ConvertAspectRatio {
            aspect: "9:16".to_string()
        }));
        assert!(actions.contains(&AiEditAction::CleanDialogueAudio));
        assert!(actions.contains(&AiEditAction::GenerateSmartSubtitles));
    }

    #[test]
    fn script_chunker_and_base64_encode_work() {
        assert_eq!(base64_encode(b"LumaCut"), "THVtYUN1dA==");
        let cues = chunk_script_into_cues(
            "Host: Welcome to LumaCut Studio! Today we edit fast 4K videos with AI captions.",
            10_000,
            5,
            "English",
            AiCaptionStylePreset::ReelsViral,
            true,
            false,
            0,
        );
        assert!(cues.len() >= 2);
        assert!(cues[0].word_pop);
        assert_eq!(cues[0].color_hex, "#D9FF00");
        assert!(cues[0].text.contains("WELCOME"));
    }
}

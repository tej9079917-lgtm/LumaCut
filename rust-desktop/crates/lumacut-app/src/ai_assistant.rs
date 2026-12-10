use crate::ffmpeg_engine::BackgroundEvent;
use crate::models::{new_id, AiCaptionsEngine, AiProviderConfig, AiProviderKind, SubtitleCue};
use crate::offline_models::detect_whisper_cli_binary;
use crate::subtitles::parse_ai_caption_output;
use serde::{Deserialize, Serialize};
use std::io::Write;
use std::path::{Path, PathBuf};
use std::process::Command;
use std::sync::mpsc::Sender;
use std::thread;
use std::time::Duration;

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
    pub timeline_start_ms: u64,
    pub source_trim_start_ms: u64,
    pub source_trim_end_ms: u64,
    pub playback_speed: f32,
    pub timeline_duration_ms: u64,
    pub script_text: String,
    pub language: String,
    pub max_words_per_cue: usize,
    pub style: AiCaptionStylePreset,
    pub uppercase: bool,
    pub include_speaker: bool,
    pub track_index: usize,
    pub replace_layer: bool,
    pub models_dir: String,
    pub whisper_model_path: Option<String>,
    pub whisper_model_label: String,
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

/// Builds an HTTP client with generous timeouts for audio transcription and LLM requests.
fn build_ai_http_agent() -> ureq::Agent {
    ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(20))
        .timeout(Duration::from_secs(120))
        .build()
}

/// Extracts a concise human-readable error message from a `ureq::Error` (including API JSON error text).
fn format_ureq_error(err: ureq::Error) -> String {
    match err {
        ureq::Error::Status(code, resp) => {
            let body = resp.into_string().unwrap_or_default();
            if let Ok(val) = serde_json::from_str::<serde_json::Value>(&body) {
                if let Some(msg) = val
                    .pointer("/error/message")
                    .or_else(|| val.pointer("/message"))
                    .and_then(|v| v.as_str())
                {
                    let short: String = msg.chars().take(360).collect();
                    return format!("HTTP {code}: {short}");
                }
            }
            let snippet: String = body.trim().chars().take(320).collect();
            if snippet.is_empty() {
                format!("HTTP {code}")
            } else {
                format!("HTTP {code}: {snippet}")
            }
        }
        ureq::Error::Transport(t) => format!("Network/timeout error: {t}"),
    }
}

/// Parses a Gemini HTTP 404 deprecation error message for a suggested replacement model ID
/// (e.g. `use models/gemini-3.5-flash-lite`), or falls back to `gemini-3.5-flash-lite`.
fn extract_suggested_gemini_model(err_msg: &str, current_model: &str) -> Option<String> {
    if !err_msg.contains("404") {
        return None;
    }
    let current_norm = current_model.trim().strip_prefix("models/").unwrap_or(current_model.trim());
    // Scan every `models/<id>` token in the error text and pick the first one different from current_model
    let mut rest = err_msg;
    while let Some(pos) = rest.find("models/") {
        let after = &rest[pos + "models/".len()..];
        let token: String = after
            .chars()
            .take_while(|c| c.is_ascii_alphanumeric() || *c == '-' || *c == '.' || *c == '_')
            .collect();
        if !token.is_empty() && token != current_norm && token.starts_with("gemini-") {
            return Some(token);
        }
        rest = &rest[pos + "models/".len()..];
    }
    if current_norm != "gemini-3.5-flash-lite" {
        Some("gemini-3.5-flash-lite".to_string())
    } else {
        None
    }
}

/// Runs an AI assistant prompt asynchronously across the selected Assistant provider
/// (Google Gemini, OpenAI, Anthropic Claude, DeepSeek, or local Ollama/GGUF endpoint),
/// always paired with editable local timeline actions.
pub fn run_ai_prompt_async(
    prompt: String,
    ai_config: AiProviderConfig,
    timeline_context: String,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        let (local_summary, local_actions) = plan_local_ai_actions(&prompt);
        let actions_json = serde_json::to_string(&local_actions).ok();

        let sys_prompt = format!(
            "You are LumaCut Studio's pro NLE editing assistant. Give a concise 2-sentence post-production action plan for this request: '{prompt}'. Current timeline: {timeline_context}."
        );

        let provider = ai_config.effective_assistant_provider();
        match call_text_llm_for_provider(
            provider,
            &ai_config,
            "You are LumaCut Studio's NLE editing assistant. Reply in 2 concise sentences describing the edit.",
            &sys_prompt,
            260,
        ) {
            Ok((text, tag)) => {
                let _ = tx.send(BackgroundEvent::AiCommandResult {
                    prompt,
                    summary: format!("[{tag}] {text}\nApplied: {local_summary}"),
                    actions_json,
                    used_cloud: tag != "Offline LLM",
                });
            }
            Err(err) => {
                let summary = if provider != AiProviderKind::Auto {
                    format!(
                        "[{} unavailable: {err}]\nApplied locally: {local_summary}",
                        provider.label()
                    )
                } else {
                    local_summary
                };
                let _ = tx.send(BackgroundEvent::AiCommandResult {
                    prompt,
                    summary,
                    actions_json,
                    used_cloud: false,
                });
            }
        }
    });
}

/// Pings a single configured AI provider in the background so users can verify their API key & model ID.
pub fn test_ai_provider_key_async(
    provider: AiProviderKind,
    ai_config: AiProviderConfig,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        let prov_name = provider.label().to_string();
        match call_text_llm_for_provider(
            provider,
            &ai_config,
            "Reply with the single word OK.",
            "Connection check. Reply with OK.",
            16,
        ) {
            Ok((reply, tag)) => {
                let preview: String = reply.trim().chars().take(48).collect();
                let _ = tx.send(BackgroundEvent::AiKeyTestResult {
                    provider: prov_name,
                    ok: true,
                    message: format!("Connected to {tag} ({preview})"),
                });
            }
            Err(err) => {
                let _ = tx.send(BackgroundEvent::AiKeyTestResult {
                    provider: prov_name,
                    ok: false,
                    message: err,
                });
            }
        }
    });
}

/// Queries the selected cloud AI provider's live `/models` endpoint using the user's saved API key
/// so LumaCut always shows currently active, non-deprecated model IDs.
pub fn fetch_provider_models_async(
    provider: AiProviderKind,
    ai_config: AiProviderConfig,
    tx: Sender<BackgroundEvent>,
) {
    thread::spawn(move || {
        let agent = build_ai_http_agent();
        let res: Result<(Vec<String>, Vec<String>), String> = match provider {
            AiProviderKind::Gemini => {
                let key = ai_config.gemini_api_key.trim();
                if key.is_empty() {
                    Err("Enter your Google Gemini API key first.".to_string())
                } else {
                    let url = format!(
                        "https://generativelanguage.googleapis.com/v1beta/models?key={key}&pageSize=100"
                    );
                    agent
                        .get(&url)
                        .call()
                        .map_err(format_ureq_error)
                        .and_then(|resp| {
                            resp.into_json::<serde_json::Value>()
                                .map_err(|e| format!("Invalid Gemini models JSON: {e}"))
                        })
                        .map(|val| {
                            let mut list: Vec<String> = val
                                .get("models")
                                .and_then(|v| v.as_array())
                                .map(|arr| {
                                    arr.iter()
                                        .filter(|m| {
                                            m.get("supportedGenerationMethods")
                                                .and_then(|sm| sm.as_array())
                                                .map(|methods| {
                                                    methods.iter().any(|x| {
                                                        x.as_str() == Some("generateContent")
                                                    })
                                                })
                                                .unwrap_or(false)
                                        })
                                        .filter_map(|m| m.get("name").and_then(|n| n.as_str()))
                                        .map(|n| n.strip_prefix("models/").unwrap_or(n).to_string())
                                        .filter(|id| {
                                            let l = id.to_lowercase();
                                            l.starts_with("gemini-")
                                                && !l.contains("embedding")
                                                && !l.contains("imagen")
                                                && !l.contains("veo")
                                                && !l.contains("aqa")
                                                && !l.contains("-tts")
                                        })
                                        .collect()
                                })
                                .unwrap_or_default();
                            list.sort();
                            list.reverse();
                            list.dedup();
                            (list, Vec::new())
                        })
                }
            }
            AiProviderKind::OpenAi => {
                let key = ai_config.openai_api_key.trim();
                if key.is_empty() {
                    Err("Enter your OpenAI API key first.".to_string())
                } else {
                    agent
                        .get("https://api.openai.com/v1/models")
                        .set("Authorization", &format!("Bearer {key}"))
                        .call()
                        .map_err(format_ureq_error)
                        .and_then(|resp| {
                            resp.into_json::<serde_json::Value>()
                                .map_err(|e| format!("Invalid OpenAI models JSON: {e}"))
                        })
                        .map(|val| {
                            let mut chat = Vec::new();
                            let mut stt = Vec::new();
                            if let Some(arr) = val.get("data").and_then(|v| v.as_array()) {
                                for m in arr {
                                    if let Some(id) = m.get("id").and_then(|v| v.as_str()) {
                                        let l = id.to_lowercase();
                                        if l.contains("transcribe") || l.starts_with("whisper") {
                                            stt.push(id.to_string());
                                        } else if (l.starts_with("gpt-")
                                            || l.starts_with("o3")
                                            || l.starts_with("o4"))
                                            && !l.contains("realtime")
                                            && !l.contains("audio")
                                            && !l.contains("image")
                                            && !l.contains("tts")
                                            && !l.contains("search")
                                        {
                                            chat.push(id.to_string());
                                        }
                                    }
                                }
                            }
                            chat.sort();
                            chat.reverse();
                            chat.dedup();
                            stt.sort();
                            stt.reverse();
                            stt.dedup();
                            (chat, stt)
                        })
                }
            }
            AiProviderKind::Claude => {
                let key = ai_config.claude_api_key.trim();
                if key.is_empty() {
                    Err("Enter your Anthropic Claude API key first.".to_string())
                } else {
                    agent
                        .get("https://api.anthropic.com/v1/models")
                        .set("x-api-key", key)
                        .set("anthropic-version", "2023-06-01")
                        .call()
                        .map_err(format_ureq_error)
                        .and_then(|resp| {
                            resp.into_json::<serde_json::Value>()
                                .map_err(|e| format!("Invalid Claude models JSON: {e}"))
                        })
                        .map(|val| {
                            let mut list: Vec<String> = val
                                .get("data")
                                .and_then(|v| v.as_array())
                                .map(|arr| {
                                    arr.iter()
                                        .filter_map(|m| m.get("id").and_then(|v| v.as_str()))
                                        .map(|s| s.to_string())
                                        .collect()
                                })
                                .unwrap_or_default();
                            list.dedup();
                            (list, Vec::new())
                        })
                }
            }
            AiProviderKind::DeepSeek => {
                let key = ai_config.deepseek_api_key.trim();
                if key.is_empty() {
                    Err("Enter your DeepSeek API key first.".to_string())
                } else {
                    agent
                        .get("https://api.deepseek.com/models")
                        .set("Authorization", &format!("Bearer {key}"))
                        .call()
                        .map_err(format_ureq_error)
                        .and_then(|resp| {
                            resp.into_json::<serde_json::Value>()
                                .map_err(|e| format!("Invalid DeepSeek models JSON: {e}"))
                        })
                        .map(|val| {
                            let mut list: Vec<String> = val
                                .get("data")
                                .and_then(|v| v.as_array())
                                .map(|arr| {
                                    arr.iter()
                                        .filter_map(|m| m.get("id").and_then(|v| v.as_str()))
                                        .map(|s| s.to_string())
                                        .collect()
                                })
                                .unwrap_or_default();
                            list.dedup();
                            (list, Vec::new())
                        })
                }
            }
            _ => Err("Select a cloud provider (Gemini, OpenAI, Claude, or DeepSeek) to fetch live models.".to_string()),
        };

        match res {
            Ok((models, stt_models)) => {
                let _ = tx.send(BackgroundEvent::AiModelsFetched {
                    provider,
                    models,
                    stt_models,
                    error: None,
                });
            }
            Err(err) => {
                let _ = tx.send(BackgroundEvent::AiModelsFetched {
                    provider,
                    models: Vec::new(),
                    stt_models: Vec::new(),
                    error: Some(err),
                });
            }
        }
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

/// Maps user-facing language labels to Whisper/OpenAI ISO-639-1 codes.
pub fn language_to_iso_code(language: &str) -> Option<&'static str> {
    match language.trim() {
        "English" => Some("en"),
        "Hindi" => Some("hi"),
        "Telugu" => Some("te"),
        "Tamil" => Some("ta"),
        "Spanish" => Some("es"),
        "French" => Some("fr"),
        "German" => Some("de"),
        "Japanese" => Some("ja"),
        "Korean" => Some("ko"),
        "Arabic" => Some("ar"),
        "Portuguese" => Some("pt"),
        _ => None, // Auto-Detect / Hinglish let the STT engine auto-detect
    }
}

/// Remaps chunk-relative subtitle timestamps onto exact timeline coordinates,
/// honoring both the chunk offset, clip playback speed, and clip timeline start.
pub fn remap_chunk_cues_to_timeline(
    cues: &mut [SubtitleCue],
    chunk_offset_ms: u64,
    timeline_start_ms: u64,
    playback_speed: f32,
) {
    let spd = (playback_speed as f64).clamp(0.25, 4.0);
    for cue in cues {
        let src_start = chunk_offset_ms.saturating_add(cue.start_ms);
        let src_end = chunk_offset_ms.saturating_add(cue.end_ms.max(cue.start_ms + 250));
        cue.start_ms = timeline_start_ms.saturating_add(((src_start as f64) / spd).round() as u64);
        let mapped_end = timeline_start_ms.saturating_add(((src_end as f64) / spd).round() as u64);
        cue.end_ms = mapped_end.max(cue.start_ms + 300);
    }
}

/// Resolves which transcription engine runs when `AiCaptionsEngine::Auto` is selected.
pub fn resolve_effective_captions_engine(
    ai_config: &AiProviderConfig,
    has_downloaded_whisper: bool,
    has_whisper_cli: bool,
) -> AiCaptionsEngine {
    match ai_config.captions_engine {
        AiCaptionsEngine::Auto => {
            if !ai_config.gemini_api_key.trim().is_empty() {
                AiCaptionsEngine::GeminiAudio
            } else if !ai_config.openai_api_key.trim().is_empty() {
                AiCaptionsEngine::OpenAiWhisper
            } else if has_downloaded_whisper && has_whisper_cli {
                AiCaptionsEngine::LocalWhisper
            } else {
                AiCaptionsEngine::FfmpegSpeechTiming
            }
        }
        explicit => explicit,
    }
}

/// Extracts an audio slice (`start_ms..start_ms + duration_ms`) via FFmpeg.
/// When `prefer_mp3` is true, encodes compact 16 kHz mono 32 kbps MP3 (~480 KB per 2 min)
/// with automatic fallback to 16 kHz 16-bit mono PCM WAV if `libmp3lame` is unavailable.
fn extract_audio_slice(
    ffmpeg_bin: &str,
    src_path: &str,
    start_ms: u64,
    duration_ms: u64,
    prefer_mp3: bool,
) -> Result<(PathBuf, &'static str), String> {
    let start_sec = format!("{:.3}", start_ms as f64 / 1000.0);
    let dur_sec = format!("{:.3}", (duration_ms.max(500)) as f64 / 1000.0);

    if prefer_mp3 {
        let mp3_path = std::env::temp_dir().join(format!("lumacut_sub_{}.mp3", new_id()));
        let out = hidden_cmd(ffmpeg_bin)
            .args([
                "-y",
                "-hide_banner",
                "-loglevel",
                "error",
                "-ss",
                &start_sec,
                "-t",
                &dur_sec,
                "-i",
                src_path,
                "-vn",
                "-ac",
                "1",
                "-ar",
                "16000",
                "-c:a",
                "libmp3lame",
                "-b:a",
                "32k",
            ])
            .arg(&mp3_path)
            .output();
        if let Ok(o) = out {
            if o.status.success()
                && std::fs::metadata(&mp3_path)
                    .map(|m| m.len() > 256)
                    .unwrap_or(false)
            {
                return Ok((mp3_path, "audio/mp3"));
            }
        }
        let _ = std::fs::remove_file(&mp3_path);
    }

    let wav_path = std::env::temp_dir().join(format!("lumacut_sub_{}.wav", new_id()));
    let out = hidden_cmd(ffmpeg_bin)
        .args([
            "-y",
            "-hide_banner",
            "-loglevel",
            "error",
            "-ss",
            &start_sec,
            "-t",
            &dur_sec,
            "-i",
            src_path,
            "-vn",
            "-ac",
            "1",
            "-ar",
            "16000",
            "-c:a",
            "pcm_s16le",
            "-f",
            "wav",
        ])
        .arg(&wav_path)
        .output()
        .map_err(|e| format!("Failed to launch FFmpeg for audio extraction: {e}"))?;

    if !out.status.success() {
        let stderr = String::from_utf8_lossy(&out.stderr);
        let _ = std::fs::remove_file(&wav_path);
        return Err(format!(
            "FFmpeg audio extraction failed (does this clip have an audio track?): {}",
            stderr.trim().chars().take(160).collect::<String>()
        ));
    }
    if !std::fs::metadata(&wav_path)
        .map(|m| m.len() > 100)
        .unwrap_or(false)
    {
        let _ = std::fs::remove_file(&wav_path);
        return Err("Extracted audio clip is empty — check that the video contains an audio track.".to_string());
    }
    Ok((wav_path, "audio/wav"))
}

fn transcribe_with_gemini_chunks(
    req: &AiSubtitleRequest,
    ai_config: &AiProviderConfig,
    ffmpeg_bin: &str,
    src_path: &str,
    tx: &Sender<BackgroundEvent>,
) -> Result<(Vec<SubtitleCue>, String), String> {
    let key = ai_config.gemini_api_key.trim();
    if key.is_empty() {
        return Err(
            "Google Gemini API key is empty. Add your Gemini key in Settings → Cloud AI API Keys."
                .to_string(),
        );
    }
    let raw_model = ai_config
        .gemini_model
        .trim()
        .strip_prefix("models/")
        .unwrap_or(ai_config.gemini_model.trim());
    let mut active_model = if raw_model.is_empty() {
        "gemini-3.5-flash-lite".to_string()
    } else {
        raw_model.to_string()
    };

    let src_start = req.source_trim_start_ms;
    let total_src_ms = req
        .source_trim_end_ms
        .saturating_sub(src_start)
        .max(req.timeline_duration_ms)
        .max(1_000);
    const CHUNK_MS: u64 = 120_000;
    let total_chunks = ((total_src_ms + CHUNK_MS - 1) / CHUNK_MS).max(1);
    let agent = build_ai_http_agent();
    let lang_hint = if req.language == "Auto-Detect" {
        "the exact spoken language (keep original script or Romanized words as spoken)".to_string()
    } else {
        req.language.clone()
    };

    let mut all_cues: Vec<SubtitleCue> = Vec::new();
    for chunk_idx in 0..total_chunks {
        let chunk_offset_ms = chunk_idx * CHUNK_MS;
        let chunk_dur_ms = (total_src_ms - chunk_offset_ms).min(CHUNK_MS);
        let _ = tx.send(BackgroundEvent::AiSubtitlesProgress {
            status: format!(
                "Gemini ({active_model}): Extracting & transcribing chunk {}/{total_chunks}…",
                chunk_idx + 1
            ),
        });

        let (audio_path, mime_type) = extract_audio_slice(
            ffmpeg_bin,
            src_path,
            src_start + chunk_offset_ms,
            chunk_dur_ms,
            true,
        )?;
        let audio_bytes = std::fs::read(&audio_path).map_err(|e| {
            let _ = std::fs::remove_file(&audio_path);
            format!("Could not read extracted audio chunk: {e}")
        })?;
        let _ = std::fs::remove_file(&audio_path);

        let b64 = base64_encode(&audio_bytes);
        let prompt = format!(
            "Transcribe every spoken word in this audio clip accurately in {lang_hint}. \
             Return ONLY a valid JSON array of subtitle cues with timestamps relative to the start of THIS audio clip (0 to {chunk_dur_ms} ms). \
             Keep each cue concise (at most {} words per cue). \
             Schema: [{{\"start_ms\": 0, \"end_ms\": 2400, \"text\": \"exact spoken words\"}}]. \
             If there is no speech in this clip, return [].",
            req.max_words_per_cue
        );

        let body = serde_json::json!({
            "contents": [{
                "parts": [
                    {"text": prompt},
                    {"inline_data": {"mime_type": mime_type, "data": b64}}
                ]
            }],
            "generationConfig": {
                "temperature": 0.1,
                "responseMimeType": "application/json"
            }
        });

        let url = format!(
            "https://generativelanguage.googleapis.com/v1beta/models/{active_model}:generateContent?key={key}"
        );
        let resp = match agent.post(&url).send_json(body.clone()) {
            Ok(r) => r,
            Err(e) => {
                let err_str = format_ureq_error(e);
                if let Some(suggested) = extract_suggested_gemini_model(&err_str, &active_model) {
                    let _ = tx.send(BackgroundEvent::AiSubtitlesProgress {
                        status: format!(
                            "Gemini: '{active_model}' unavailable (404) — auto-switching to '{suggested}'…"
                        ),
                    });
                    active_model = suggested;
                    let retry_url = format!(
                        "https://generativelanguage.googleapis.com/v1beta/models/{active_model}:generateContent?key={key}"
                    );
                    agent.post(&retry_url).send_json(body).map_err(|e2| {
                        format!(
                            "Gemini ({active_model}) request failed: {}",
                            format_ureq_error(e2)
                        )
                    })?
                } else {
                    return Err(format!("Gemini ({active_model}) request failed: {err_str}"));
                }
            }
        };
        let val = resp
            .into_json::<serde_json::Value>()
            .map_err(|e| format!("Gemini returned invalid JSON response: {e}"))?;

        if let Some(err_msg) = val.pointer("/error/message").and_then(|v| v.as_str()) {
            return Err(format!("Gemini API error: {err_msg}"));
        }

        let txt = val
            .pointer("/candidates/0/content/parts/0/text")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim();
        if txt.is_empty() {
            continue;
        }

        let mut parsed = parse_ai_caption_output(txt);
        // Clamp any slightly out-of-range timestamps to this chunk's duration
        for c in &mut parsed {
            if c.start_ms > chunk_dur_ms {
                c.start_ms = chunk_dur_ms.saturating_sub(500);
            }
            if c.end_ms > chunk_dur_ms + 1_000 {
                c.end_ms = chunk_dur_ms;
            }
        }
        remap_chunk_cues_to_timeline(
            &mut parsed,
            chunk_offset_ms,
            req.timeline_start_ms,
            req.playback_speed,
        );
        all_cues.extend(parsed);
    }

    if all_cues.is_empty() {
        return Err(format!(
            "Gemini ({active_model}) completed but found no recognizable speech in '{}'. Verify the clip has audible voiceover.",
            req.clip_display_name
        ));
    }

    let final_cues = finalize_parsed_cues(all_cues, req);
    Ok((final_cues, format!("Gemini Audio ({active_model})")))
}

fn transcribe_with_openai_chunks(
    req: &AiSubtitleRequest,
    ai_config: &AiProviderConfig,
    ffmpeg_bin: &str,
    src_path: &str,
    tx: &Sender<BackgroundEvent>,
) -> Result<(Vec<SubtitleCue>, String), String> {
    let key = ai_config.openai_api_key.trim();
    if key.is_empty() {
        return Err(
            "OpenAI API key is empty. Add your OpenAI key in Settings → Cloud AI API Keys."
                .to_string(),
        );
    }
    let model = if ai_config.openai_transcribe_model.trim().is_empty() {
        "gpt-transcribe"
    } else {
        ai_config.openai_transcribe_model.trim()
    };
    let supports_srt = model == "whisper-1";

    let src_start = req.source_trim_start_ms;
    let total_src_ms = req
        .source_trim_end_ms
        .saturating_sub(src_start)
        .max(req.timeline_duration_ms)
        .max(1_000);
    const CHUNK_MS: u64 = 120_000;
    let total_chunks = ((total_src_ms + CHUNK_MS - 1) / CHUNK_MS).max(1);
    let agent = build_ai_http_agent();
    let iso_lang = language_to_iso_code(&req.language);

    let mut all_cues: Vec<SubtitleCue> = Vec::new();
    for chunk_idx in 0..total_chunks {
        let chunk_offset_ms = chunk_idx * CHUNK_MS;
        let chunk_dur_ms = (total_src_ms - chunk_offset_ms).min(CHUNK_MS);
        let _ = tx.send(BackgroundEvent::AiSubtitlesProgress {
            status: format!(
                "OpenAI ({model}): Transcribing chunk {}/{total_chunks}…",
                chunk_idx + 1
            ),
        });

        let (audio_path, mime_type) = extract_audio_slice(
            ffmpeg_bin,
            src_path,
            src_start + chunk_offset_ms,
            chunk_dur_ms,
            true,
        )?;
        let audio_bytes = std::fs::read(&audio_path).map_err(|e| {
            let _ = std::fs::remove_file(&audio_path);
            format!("Could not read extracted audio chunk: {e}")
        })?;
        let _ = std::fs::remove_file(&audio_path);

        let filename = if mime_type == "audio/mp3" {
            "clip.mp3"
        } else {
            "clip.wav"
        };
        let boundary = format!("----LumaCutBoundary{}", new_id());
        let mut mp_body: Vec<u8> = Vec::with_capacity(audio_bytes.len() + 1024);
        let _ = write!(
            mp_body,
            "--{boundary}\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\n{model}\r\n"
        );
        let resp_fmt = if supports_srt { "srt" } else { "json" };
        let _ = write!(
            mp_body,
            "--{boundary}\r\nContent-Disposition: form-data; name=\"response_format\"\r\n\r\n{resp_fmt}\r\n"
        );
        if let Some(code) = iso_lang {
            let _ = write!(
                mp_body,
                "--{boundary}\r\nContent-Disposition: form-data; name=\"language\"\r\n\r\n{code}\r\n"
            );
        }
        let _ = write!(
            mp_body,
            "--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{filename}\"\r\nContent-Type: {mime_type}\r\n\r\n"
        );
        mp_body.extend_from_slice(&audio_bytes);
        let _ = write!(mp_body, "\r\n--{boundary}--\r\n");

        let ctype = format!("multipart/form-data; boundary={boundary}");
        let resp = agent
            .post("https://api.openai.com/v1/audio/transcriptions")
            .set("Authorization", &format!("Bearer {key}"))
            .set("Content-Type", &ctype)
            .send_bytes(&mp_body)
            .map_err(|e| format!("OpenAI ({model}) request failed: {}", format_ureq_error(e)))?;

        let raw_resp = resp
            .into_string()
            .map_err(|e| format!("Could not read OpenAI transcription response: {e}"))?;

        let mut parsed = parse_ai_caption_output(&raw_resp);
        // `gpt-4o-mini-transcribe` / `gpt-4o-transcribe` return `{"text": "..."}` without segment timestamps
        if parsed.is_empty() {
            if let Ok(val) = serde_json::from_str::<serde_json::Value>(&raw_resp) {
                if let Some(text) = val.get("text").and_then(|v| v.as_str()) {
                    if !text.trim().is_empty() {
                        parsed = chunk_script_into_cues(
                            text,
                            chunk_dur_ms,
                            req.max_words_per_cue,
                            &req.language,
                            req.style,
                            false,
                            req.include_speaker,
                            req.track_index,
                        );
                    }
                }
            }
        }
        remap_chunk_cues_to_timeline(
            &mut parsed,
            chunk_offset_ms,
            req.timeline_start_ms,
            req.playback_speed,
        );
        all_cues.extend(parsed);
    }

    if all_cues.is_empty() {
        return Err(format!(
            "OpenAI ({model}) returned no speech cues for '{}'. Check that the clip has audible dialogue.",
            req.clip_display_name
        ));
    }

    let final_cues = finalize_parsed_cues(all_cues, req);
    Ok((final_cues, format!("OpenAI ({model})")))
}

fn transcribe_with_local_whisper(
    req: &AiSubtitleRequest,
    ffmpeg_bin: &str,
    src_path: &str,
    tx: &Sender<BackgroundEvent>,
) -> Result<(Vec<SubtitleCue>, String), String> {
    let Some(ref model_path_str) = req.whisper_model_path else {
        return Err(
            "No Offline Whisper model downloaded yet. Open Settings → Offline AI Models and download Whisper Tiny, Base, or Small."
                .to_string(),
        );
    };
    let model_path = PathBuf::from(model_path_str);
    if !model_path.is_file() {
        return Err(format!(
            "Whisper model file not found at '{}'. Re-download it in Settings → Offline AI Models.",
            model_path.display()
        ));
    }

    let models_dir = Path::new(&req.models_dir);
    let Some(whisper_bin) = detect_whisper_cli_binary(models_dir) else {
        return Err(
            "Local whisper-cli.exe engine not found next to LumaCut.exe or in your Offline Models folder. Install the latest LumaCut Windows release (which bundles whisper-cli.exe) or place whisper-cli.exe in your models folder."
                .to_string(),
        );
    };

    let src_start = req.source_trim_start_ms;
    let total_src_ms = req
        .source_trim_end_ms
        .saturating_sub(src_start)
        .max(req.timeline_duration_ms)
        .max(1_000);

    let _ = tx.send(BackgroundEvent::AiSubtitlesProgress {
        status: format!(
            "Local Whisper ({}): Extracting 16 kHz mono WAV…",
            req.whisper_model_label
        ),
    });

    let (wav_path, _) = extract_audio_slice(ffmpeg_bin, src_path, src_start, total_src_ms, false)?;
    let out_prefix = std::env::temp_dir().join(format!("lumacut_wout_{}", new_id()));
    let srt_path = PathBuf::from(format!("{}.srt", out_prefix.to_string_lossy()));

    let _ = tx.send(BackgroundEvent::AiSubtitlesProgress {
        status: format!(
            "Local Whisper ({}): Transcribing speech offline…",
            req.whisper_model_label
        ),
    });

    let lang_arg = language_to_iso_code(&req.language).unwrap_or("auto");
    let max_chars = (req.max_words_per_cue.clamp(3, 14) * 7).to_string();

    let run_whisper = |with_word_split: bool| -> std::io::Result<std::process::Output> {
        let mut cmd = hidden_cmd(&whisper_bin.to_string_lossy());
        cmd.arg("-m")
            .arg(&model_path)
            .arg("-f")
            .arg(&wav_path)
            .arg("-l")
            .arg(lang_arg)
            .arg("-osrt")
            .arg("-of")
            .arg(&out_prefix);
        if with_word_split {
            cmd.arg("-ml").arg(&max_chars).arg("--split-on-word");
        }
        cmd.output()
    };

    let mut out = run_whisper(true).map_err(|e| {
        let _ = std::fs::remove_file(&wav_path);
        format!("Failed to start whisper-cli: {e}")
    })?;
    if !out.status.success() || !srt_path.exists() {
        if let Ok(retry) = run_whisper(false) {
            out = retry;
        }
    }

    let _ = std::fs::remove_file(&wav_path);

    if !srt_path.exists() {
        let stderr = String::from_utf8_lossy(&out.stderr);
        let stdout = String::from_utf8_lossy(&out.stdout);
        let detail: String = if !stderr.trim().is_empty() {
            stderr.trim().chars().take(180).collect()
        } else {
            stdout.trim().chars().take(180).collect()
        };
        return Err(format!(
            "Local Whisper finished without producing an SRT file (exit {:?}): {detail}",
            out.status.code()
        ));
    }

    let srt_raw = std::fs::read_to_string(&srt_path).map_err(|e| {
        let _ = std::fs::remove_file(&srt_path);
        format!("Could not read Whisper SRT output: {e}")
    })?;
    let _ = std::fs::remove_file(&srt_path);

    let mut parsed = parse_ai_caption_output(&srt_raw);
    if parsed.is_empty() {
        return Err(format!(
            "Local Whisper ({}) detected no speech in '{}'.",
            req.whisper_model_label, req.clip_display_name
        ));
    }
    remap_chunk_cues_to_timeline(&mut parsed, 0, req.timeline_start_ms, req.playback_speed);
    let final_cues = finalize_parsed_cues(parsed, req);
    Ok((
        final_cues,
        format!("Local Whisper ({})", req.whisper_model_label),
    ))
}

fn transcribe_with_ffmpeg_speech_timing(
    req: &AiSubtitleRequest,
    ffmpeg_bin: &str,
    ffmpeg_available: bool,
    src_path: &str,
) -> (Vec<SubtitleCue>, String) {
    let src_start = req.source_trim_start_ms;
    let total_src_ms = req
        .source_trim_end_ms
        .saturating_sub(src_start)
        .max(req.timeline_duration_ms)
        .max(4_000);
    let mut speech_spans: Vec<(u64, u64)> = Vec::new();

    if ffmpeg_available {
        let start_sec = format!("{:.3}", src_start as f64 / 1000.0);
        let dur_sec = format!("{:.3}", total_src_ms as f64 / 1000.0);
        if let Ok(out) = hidden_cmd(ffmpeg_bin)
            .args([
                "-hide_banner",
                "-ss",
                &start_sec,
                "-t",
                &dur_sec,
                "-i",
                src_path,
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
                    if let Ok(s) = line[p + 14..]
                        .trim()
                        .split_whitespace()
                        .next()
                        .unwrap_or("")
                        .parse::<f64>()
                    {
                        cur_start = Some((s * 1000.0).round() as u64);
                    }
                } else if let Some(p) = line.find("silence_end:") {
                    if let Ok(e) = line[p + 12..]
                        .trim()
                        .split_whitespace()
                        .next()
                        .unwrap_or("")
                        .parse::<f64>()
                    {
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
            if total_src_ms > cursor + 400 {
                speech_spans.push((cursor, total_src_ms));
            }
        }
    }

    if speech_spans.is_empty() {
        let step = 3_200u64;
        let mut t = 0u64;
        while t < total_src_ms && speech_spans.len() < 80 {
            speech_spans.push((t, (t + step).min(total_src_ms)));
            t += step;
        }
    }

    let mut cues = Vec::new();
    for (idx, (s, e)) in speech_spans.into_iter().take(120).enumerate() {
        let mut cur = s;
        let mut sub_part = 0usize;
        while cur < e && cues.len() < 160 {
            let end = (cur + 3_500).min(e);
            let label = if sub_part == 0 {
                format!("Speech block {} (edit caption)", idx + 1)
            } else {
                format!("Speech block {}.{} (edit caption)", idx + 1, sub_part + 1)
            };
            cues.push(SubtitleCue {
                id: new_id(),
                start_ms: cur,
                end_ms: end.max(cur + 600),
                text: label,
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
            });
            cur = end;
            sub_part += 1;
        }
    }
    remap_chunk_cues_to_timeline(&mut cues, 0, req.timeline_start_ms, req.playback_speed);
    let final_cues = finalize_parsed_cues(cues, req);
    (final_cues, "FFmpeg Speech Timing".to_string())
}

/// Auto-transcribes the target clip across its full trimmed duration using the user's selected
/// Captions Engine (`Auto`, `GeminiAudio`, `OpenAiWhisper`, `LocalWhisper`, or `FfmpegSpeechTiming`).
/// Never silently substitutes placeholder speech blocks when an explicit AI engine fails.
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

        let has_whisper_model = req
            .whisper_model_path
            .as_deref()
            .map(|p| Path::new(p).is_file())
            .unwrap_or(false);
        let has_whisper_cli = detect_whisper_cli_binary(Path::new(&req.models_dir)).is_some();
        let engine =
            resolve_effective_captions_engine(&ai_config, has_whisper_model, has_whisper_cli);

        if !ffmpeg_available && engine != AiCaptionsEngine::FfmpegSpeechTiming {
            let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                error: "FFmpeg binary was not found — FFmpeg is required to extract audio for transcription."
                    .to_string(),
            });
            return;
        }

        let result: Result<(Vec<SubtitleCue>, String), String> = match engine {
            AiCaptionsEngine::GeminiAudio => {
                transcribe_with_gemini_chunks(&req, &ai_config, &ffmpeg_bin, &src_path, &tx)
            }
            AiCaptionsEngine::OpenAiWhisper => {
                transcribe_with_openai_chunks(&req, &ai_config, &ffmpeg_bin, &src_path, &tx)
            }
            AiCaptionsEngine::LocalWhisper => {
                transcribe_with_local_whisper(&req, &ffmpeg_bin, &src_path, &tx)
            }
            AiCaptionsEngine::FfmpegSpeechTiming | AiCaptionsEngine::Auto => {
                let (cues, badge) = transcribe_with_ffmpeg_speech_timing(
                    &req,
                    &ffmpeg_bin,
                    ffmpeg_available,
                    &src_path,
                );
                Ok((cues, badge))
            }
        };

        match result {
            Ok((cues, badge)) => {
                let count = cues.len();
                let summary = if engine == AiCaptionsEngine::FfmpegSpeechTiming
                    || (ai_config.captions_engine == AiCaptionsEngine::Auto
                        && badge == "FFmpeg Speech Timing")
                {
                    format!(
                        "Detected {count} speech-timed blocks on Sub{} (select Gemini Audio, OpenAI Whisper, or Local Whisper for word-for-word transcription).",
                        req.track_index + 1
                    )
                } else {
                    format!(
                        "{badge} transcribed {count} synced captions on Sub{}",
                        req.track_index + 1
                    )
                };
                let _ = tx.send(BackgroundEvent::AiSubtitlesReady {
                    cues,
                    track_index: req.track_index,
                    replace_layer: req.replace_layer,
                    summary,
                    engine_badge: badge,
                });
            }
            Err(error) => {
                let _ = tx.send(BackgroundEvent::AiSubtitlesFailed { error });
            }
        }
    });
}

/// Converts a pasted script or topic prompt into timed, styled subtitle cues using the selected
/// Translation/Script AI provider, with deterministic local smart chunking when in Auto mode.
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

        let provider = ai_config.effective_translation_provider();
        if let Ok((reply, tag)) = call_text_llm_for_provider(
            provider,
            &ai_config,
            "You are a precise professional video subtitling engine.",
            &prompt,
            1600,
        ) {
            let parsed = finalize_parsed_cues(parse_ai_caption_output(&reply), &req);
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

        let provider = ai_config.effective_translation_provider();
        let (reply, tag) = match call_text_llm_for_provider(
            provider,
            &ai_config,
            "You are a precise professional video subtitle translator.",
            &prompt,
            2048,
        ) {
            Ok(res) => res,
            Err(err) => {
                let _ = tx.send(BackgroundEvent::AiSubtitlesFailed {
                    error: format!("Translation failed ({}): {err}", provider.label()),
                });
                return;
            }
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

fn call_text_llm_for_provider(
    provider: AiProviderKind,
    ai_config: &AiProviderConfig,
    system_prompt: &str,
    user_prompt: &str,
    max_tokens: u32,
) -> Result<(String, &'static str), String> {
    let agent = build_ai_http_agent();

    let call_gemini = |key: &str, model: &str| -> Result<(String, &'static str), String> {
        if key.trim().is_empty() {
            return Err("Gemini API key is not configured.".to_string());
        }
        let cleaned = model.trim().strip_prefix("models/").unwrap_or(model.trim());
        let m = if cleaned.is_empty() {
            "gemini-3.5-flash-lite"
        } else {
            cleaned
        };
        let url = format!(
            "https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent?key={}",
            key.trim()
        );
        let body = serde_json::json!({
            "contents": [{"parts": [{"text": format!("{system_prompt}\n\n{user_prompt}")}]}]
        });
        let resp = match agent.post(&url).send_json(body.clone()) {
            Ok(r) => r,
            Err(e) => {
                let err_str = format_ureq_error(e);
                if let Some(suggested) = extract_suggested_gemini_model(&err_str, m) {
                    let retry_url = format!(
                        "https://generativelanguage.googleapis.com/v1beta/models/{suggested}:generateContent?key={}",
                        key.trim()
                    );
                    agent
                        .post(&retry_url)
                        .send_json(body)
                        .map_err(format_ureq_error)?
                } else {
                    return Err(err_str);
                }
            }
        };
        let val = resp
            .into_json::<serde_json::Value>()
            .map_err(|e| format!("Invalid Gemini JSON: {e}"))?;
        let txt = val
            .pointer("/candidates/0/content/parts/0/text")
            .and_then(|v| v.as_str())
            .ok_or_else(|| "Gemini returned an empty response.".to_string())?;
        Ok((txt.trim().to_string(), "Gemini"))
    };

    let call_openai_compat = |url: &str,
                              key: &str,
                              model: &str,
                              tag: &'static str|
     -> Result<(String, &'static str), String> {
        if tag != "Offline LLM" && key.trim().is_empty() {
            return Err(format!("{tag} API key is not configured."));
        }
        if url.trim().is_empty() {
            return Err(format!("{tag} endpoint URL is empty."));
        }
        let body = serde_json::json!({
            "model": model.trim(),
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt}
            ]
        });
        let mut req = agent.post(url.trim());
        if !key.trim().is_empty() {
            req = req.set("Authorization", &format!("Bearer {}", key.trim()));
        }
        let resp = req.send_json(body).map_err(format_ureq_error)?;
        let val = resp
            .into_json::<serde_json::Value>()
            .map_err(|e| format!("Invalid {tag} JSON: {e}"))?;
        let txt = val
            .pointer("/choices/0/message/content")
            .and_then(|v| v.as_str())
            .ok_or_else(|| format!("{tag} returned an empty response."))?;
        Ok((txt.trim().to_string(), tag))
    };

    let call_claude = |key: &str, model: &str| -> Result<(String, &'static str), String> {
        if key.trim().is_empty() {
            return Err("Anthropic Claude API key is not configured.".to_string());
        }
        let m = if model.trim().is_empty() {
            "claude-sonnet-5-5"
        } else {
            model.trim()
        };
        let body = serde_json::json!({
            "model": m,
            "max_tokens": max_tokens,
            "system": system_prompt,
            "messages": [{"role": "user", "content": user_prompt}]
        });
        let resp = agent
            .post("https://api.anthropic.com/v1/messages")
            .set("x-api-key", key.trim())
            .set("anthropic-version", "2023-06-01")
            .send_json(body)
            .map_err(format_ureq_error)?;
        let val = resp
            .into_json::<serde_json::Value>()
            .map_err(|e| format!("Invalid Claude JSON: {e}"))?;
        let txt = val
            .pointer("/content/0/text")
            .and_then(|v| v.as_str())
            .ok_or_else(|| "Claude returned an empty response.".to_string())?;
        Ok((txt.trim().to_string(), "Claude"))
    };

    match provider {
        AiProviderKind::Gemini => call_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model),
        AiProviderKind::OpenAi => call_openai_compat(
            "https://api.openai.com/v1/chat/completions",
            &ai_config.openai_api_key,
            &ai_config.openai_model,
            "OpenAI",
        ),
        AiProviderKind::Claude => call_claude(&ai_config.claude_api_key, &ai_config.claude_model),
        AiProviderKind::DeepSeek => call_openai_compat(
            "https://api.deepseek.com/chat/completions",
            &ai_config.deepseek_api_key,
            &ai_config.deepseek_model,
            "DeepSeek",
        ),
        AiProviderKind::OfflineLocal => call_openai_compat(
            &ai_config.local_llm_endpoint,
            "",
            &ai_config.selected_offline_llm_id,
            "Offline LLM",
        ),
        AiProviderKind::Auto => {
            let mut last_err = "No Cloud AI API key configured in Settings.".to_string();
            if !ai_config.gemini_api_key.trim().is_empty() {
                match call_gemini(&ai_config.gemini_api_key, &ai_config.gemini_model) {
                    Ok(ok) => return Ok(ok),
                    Err(e) => last_err = format!("Gemini: {e}"),
                }
            }
            if !ai_config.openai_api_key.trim().is_empty() {
                match call_openai_compat(
                    "https://api.openai.com/v1/chat/completions",
                    &ai_config.openai_api_key,
                    &ai_config.openai_model,
                    "OpenAI",
                ) {
                    Ok(ok) => return Ok(ok),
                    Err(e) => last_err = format!("OpenAI: {e}"),
                }
            }
            if !ai_config.claude_api_key.trim().is_empty() {
                match call_claude(&ai_config.claude_api_key, &ai_config.claude_model) {
                    Ok(ok) => return Ok(ok),
                    Err(e) => last_err = format!("Claude: {e}"),
                }
            }
            if !ai_config.deepseek_api_key.trim().is_empty() {
                match call_openai_compat(
                    "https://api.deepseek.com/chat/completions",
                    &ai_config.deepseek_api_key,
                    &ai_config.deepseek_model,
                    "DeepSeek",
                ) {
                    Ok(ok) => return Ok(ok),
                    Err(e) => last_err = format!("DeepSeek: {e}"),
                }
            }
            Err(last_err)
        }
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

    #[test]
    fn chunk_remapping_honors_timeline_offset_and_speed() {
        let mut cues = chunk_script_into_cues(
            "Testing synced captions.",
            4_000,
            6,
            "English",
            AiCaptionStylePreset::YoutubeClean,
            false,
            false,
            0,
        );
        cues[0].start_ms = 2_000;
        cues[0].end_ms = 6_000;
        // Chunk 2 starts at 120s source, clip starts at 10s on timeline, playing at 2x speed
        remap_chunk_cues_to_timeline(&mut cues, 120_000, 10_000, 2.0);
        // (120_000 + 2_000) / 2 + 10_000 = 71_000
        assert_eq!(cues[0].start_ms, 71_000);
        assert_eq!(cues[0].end_ms, 73_000);
    }

    #[test]
    fn auto_captions_engine_routes_by_available_keys_and_models() {
        let mut cfg = AiProviderConfig::default();
        assert_eq!(
            resolve_effective_captions_engine(&cfg, false, false),
            AiCaptionsEngine::FfmpegSpeechTiming
        );
        assert_eq!(
            resolve_effective_captions_engine(&cfg, true, true),
            AiCaptionsEngine::LocalWhisper
        );
        cfg.openai_api_key = "sk-test".to_string();
        assert_eq!(
            resolve_effective_captions_engine(&cfg, true, true),
            AiCaptionsEngine::OpenAiWhisper
        );
        cfg.gemini_api_key = "AIza-test".to_string();
        assert_eq!(
            resolve_effective_captions_engine(&cfg, true, true),
            AiCaptionsEngine::GeminiAudio
        );
        cfg.captions_engine = AiCaptionsEngine::LocalWhisper;
        assert_eq!(
            resolve_effective_captions_engine(&cfg, false, false),
            AiCaptionsEngine::LocalWhisper
        );
        assert_eq!(language_to_iso_code("Hindi"), Some("hi"));
        assert_eq!(language_to_iso_code("Auto-Detect"), None);
    }

    #[test]
    fn deprecated_model_migration_and_404_recovery_work() {
        let mut cfg = AiProviderConfig::default();
        cfg.gemini_model = "models/gemini-2.5-flash".to_string();
        cfg.openai_model = "gpt-4o-mini".to_string();
        cfg.openai_transcribe_model = "whisper-1".to_string();
        cfg.claude_model = "claude-3-5-sonnet-latest".to_string();
        let migrated = cfg.migrate_deprecated_models();
        assert_eq!(migrated.len(), 4);
        assert_eq!(cfg.gemini_model, "gemini-3.5-flash-lite");
        assert_eq!(cfg.openai_model, "gpt-5-mini");
        assert_eq!(cfg.openai_transcribe_model, "gpt-transcribe");
        assert_eq!(cfg.claude_model, "claude-sonnet-5-5");

        let err = "HTTP 404: This model models/gemini-2.5-flash is no longer available to new users. Please update your code to use models/gemini-3.5-flash-lite for the latest features.";
        assert_eq!(
            extract_suggested_gemini_model(err, "gemini-2.5-flash"),
            Some("gemini-3.5-flash-lite".to_string())
        );
    }
}

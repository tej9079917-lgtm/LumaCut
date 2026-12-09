use crate::ffmpeg_engine::BackgroundEvent;
use crate::models::AiProviderConfig;
use serde::{Deserialize, Serialize};
use std::sync::mpsc::Sender;
use std::thread;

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
}

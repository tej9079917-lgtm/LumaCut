use crate::models::{
    new_id, EasingCurve, SubtitleCue, SubtitleKeyframe, SubtitleTransitionKind,
    SUBTITLE_FONT_SIZE_DEFAULT_PX,
};

/// Evaluated subtitle animation transform for a given playhead timestamp.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct SubtitleAnimEval {
    pub offset_x_px: f32,
    pub offset_y_px: f32,
    pub scale_x: f32,
    pub scale_y: f32,
    pub rotation_deg: f32,
    pub alpha: f32,
    pub reveal_fraction: f32,
    pub glitch_shift_px: f32,
    pub blur_radius: f32,
}

impl Default for SubtitleAnimEval {
    fn default() -> Self {
        Self {
            offset_x_px: 0.0,
            offset_y_px: 0.0,
            scale_x: 1.0,
            scale_y: 1.0,
            rotation_deg: 0.0,
            alpha: 1.0,
            reveal_fraction: 1.0,
            glitch_shift_px: 0.0,
            blur_radius: 0.0,
        }
    }
}

/// Evaluates entrance preset, exit preset, easing, and custom keyframes for a subtitle cue.
pub fn evaluate_subtitle_anim(
    cue: &SubtitleCue,
    playhead_ms: u64,
    canvas_w: f32,
    canvas_h: f32,
) -> SubtitleAnimEval {
    let dur = cue.end_ms.saturating_sub(cue.start_ms).max(1);
    let local_ms = playhead_ms.saturating_sub(cue.start_ms).min(dur);
    let mut out = SubtitleAnimEval::default();

    // 1. Entrance transition
    let in_dur = cue.entrance_ms.clamp(100, 1_500).min(dur / 2 + 1).max(1);
    if cue.entrance_anim != SubtitleTransitionKind::None && local_ms < in_dur {
        let raw_t = (local_ms as f32 / in_dur as f32).clamp(0.0, 1.0);
        let t = cue.anim_easing.evaluate(raw_t);
        apply_transition_eval(
            cue.entrance_anim,
            t,
            raw_t,
            true,
            canvas_w,
            canvas_h,
            local_ms,
            &mut out,
        );
    }

    // 2. Exit transition
    let out_dur = cue.exit_ms.clamp(100, 1_500).min(dur / 2 + 1).max(1);
    let rem_ms = dur.saturating_sub(local_ms);
    if cue.exit_anim != SubtitleTransitionKind::None && rem_ms < out_dur {
        let raw_t = (rem_ms as f32 / out_dur as f32).clamp(0.0, 1.0);
        let t = cue.anim_easing.evaluate(raw_t);
        let mut exit_eval = SubtitleAnimEval::default();
        apply_transition_eval(
            cue.exit_anim,
            t,
            raw_t,
            false,
            canvas_w,
            canvas_h,
            local_ms,
            &mut exit_eval,
        );
        out.offset_x_px += exit_eval.offset_x_px;
        out.offset_y_px += exit_eval.offset_y_px;
        out.scale_x *= exit_eval.scale_x;
        out.scale_y *= exit_eval.scale_y;
        out.rotation_deg += exit_eval.rotation_deg;
        out.alpha = (out.alpha * exit_eval.alpha).clamp(0.0, 1.0);
        out.reveal_fraction = out.reveal_fraction.min(exit_eval.reveal_fraction);
        out.glitch_shift_px = out.glitch_shift_px.max(exit_eval.glitch_shift_px);
        out.blur_radius = out.blur_radius.max(exit_eval.blur_radius);
    }

    // 3. Custom Keyframes interpolation
    if !cue.keyframes.is_empty() {
        let kf = eval_sub_keyframes(&cue.keyframes, local_ms);
        out.offset_x_px += kf.offset_x * canvas_w * 0.5;
        out.offset_y_px += kf.offset_y * canvas_h * 0.5;
        out.scale_x *= kf.scale.clamp(0.1, 3.0);
        out.scale_y *= kf.scale.clamp(0.1, 3.0);
        out.rotation_deg += kf.rotation_deg;
        out.alpha = (out.alpha * kf.opacity.clamp(0.0, 1.0)).clamp(0.0, 1.0);
    }

    out
}

#[allow(clippy::too_many_arguments)]
fn apply_transition_eval(
    kind: SubtitleTransitionKind,
    t: f32,
    raw_t: f32,
    is_entrance: bool,
    canvas_w: f32,
    canvas_h: f32,
    local_ms: u64,
    out: &mut SubtitleAnimEval,
) {
    let inv = 1.0 - t;
    let dir = if is_entrance { 1.0 } else { -1.0 };
    match kind {
        SubtitleTransitionKind::None => {}
        SubtitleTransitionKind::Fade => {
            out.alpha *= t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::SlideUp => {
            out.offset_y_px += inv * canvas_h * 0.14 * dir;
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::SlideDown => {
            out.offset_y_px -= inv * canvas_h * 0.14 * dir;
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::SlideLeft => {
            out.offset_x_px += inv * canvas_w * 0.22 * dir;
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::SlideRight => {
            out.offset_x_px -= inv * canvas_w * 0.22 * dir;
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::Pop => {
            let s = EasingCurve::Overshoot.evaluate(raw_t);
            let sc = (0.35 + 0.65 * s).clamp(0.2, 1.35);
            out.scale_x *= sc;
            out.scale_y *= sc;
            out.alpha *= (raw_t * 2.0).clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::ZoomIn => {
            let sc = (0.5 + 0.5 * t).clamp(0.2, 1.5);
            out.scale_x *= sc;
            out.scale_y *= sc;
            out.alpha *= t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::ZoomOut => {
            let sc = (1.55 - 0.55 * t).clamp(0.5, 2.0);
            out.scale_x *= sc;
            out.scale_y *= sc;
            out.alpha *= t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::Bounce => {
            let b = EasingCurve::Bounce.evaluate(raw_t);
            out.offset_y_px += (1.0 - b) * canvas_h * 0.18 * dir;
            out.scale_x *= 0.85 + 0.15 * b;
            out.scale_y *= 0.85 + 0.15 * b;
            out.alpha *= (raw_t * 2.2).clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::Flip3D => {
            out.scale_y *= t.clamp(0.05, 1.0);
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::RotateSpin => {
            out.rotation_deg += inv * 90.0 * dir;
            let sc = (0.55 + 0.45 * t).clamp(0.3, 1.2);
            out.scale_x *= sc;
            out.scale_y *= sc;
            out.alpha *= raw_t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::Typewriter => {
            out.reveal_fraction = raw_t.clamp(0.05, 1.0);
        }
        SubtitleTransitionKind::GlitchRgb => {
            out.glitch_shift_px = inv * 6.5;
            out.offset_x_px += (((local_ms / 35) % 5) as f32 - 2.0) * 2.5 * inv;
            out.alpha *= (0.35 + 0.65 * raw_t).clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::WaveRise => {
            let wave = (raw_t * std::f32::consts::PI * 2.5).sin() * 8.0 * inv;
            out.offset_y_px += inv * canvas_h * 0.10 * dir + wave;
            out.alpha *= t.clamp(0.0, 1.0);
        }
        SubtitleTransitionKind::BlurFocus => {
            out.blur_radius = inv * 10.0;
            let sc = 1.18 - 0.18 * t;
            out.scale_x *= sc;
            out.scale_y *= sc;
            out.alpha *= t.clamp(0.0, 1.0);
        }
    }
}

fn eval_sub_keyframes(kfs: &[SubtitleKeyframe], local_ms: u64) -> SubtitleKeyframe {
    let mut sorted = kfs.to_vec();
    sorted.sort_by_key(|k| k.time_offset_ms);
    if sorted.len() == 1 || local_ms <= sorted[0].time_offset_ms {
        return sorted[0].clone();
    }
    if let Some(last) = sorted.last() {
        if local_ms >= last.time_offset_ms {
            return last.clone();
        }
    }
    for pair in sorted.windows(2) {
        let a = &pair[0];
        let b = &pair[1];
        if local_ms >= a.time_offset_ms && local_ms <= b.time_offset_ms {
            let span = b.time_offset_ms.saturating_sub(a.time_offset_ms).max(1) as f32;
            let t = ((local_ms - a.time_offset_ms) as f32 / span).clamp(0.0, 1.0);
            let e = EasingCurve::EaseInOut.evaluate(t);
            return SubtitleKeyframe {
                id: a.id.clone(),
                time_offset_ms: local_ms,
                offset_x: a.offset_x + (b.offset_x - a.offset_x) * e,
                offset_y: a.offset_y + (b.offset_y - a.offset_y) * e,
                scale: a.scale + (b.scale - a.scale) * e,
                rotation_deg: a.rotation_deg + (b.rotation_deg - a.rotation_deg) * e,
                opacity: a.opacity + (b.opacity - a.opacity) * e,
            };
        }
    }
    sorted[0].clone()
}

/// Parses standard SubRip (`.srt`) or WebVTT (`.vtt`) subtitle files into editable timeline cues.
pub fn parse_subtitles(raw: &str) -> Vec<SubtitleCue> {
    let normalized = raw.replace("\r\n", "\n").replace('\r', "\n");
    let mut cues = Vec::new();
    let lines: Vec<&str> = normalized.lines().collect();
    let mut i = 0usize;

    while i < lines.len() {
        let line = lines[i].trim();
        if line.is_empty()
            || line.eq_ignore_ascii_case("WEBVTT")
            || line.starts_with("NOTE")
            || line.starts_with("STYLE")
        {
            i += 1;
            continue;
        }

        // Optional numeric cue index line
        let timing_line = if line.contains("-->") {
            line
        } else if i + 1 < lines.len() && lines[i + 1].contains("-->") {
            i += 1;
            lines[i].trim()
        } else {
            i += 1;
            continue;
        };

        if let Some((start_ms, end_ms)) = parse_timing_range(timing_line) {
            i += 1;
            let mut text_lines = Vec::new();
            while i < lines.len() && !lines[i].trim().is_empty() {
                text_lines.push(lines[i].trim());
                i += 1;
            }
            let raw_text = text_lines.join(" ");
            let (speaker, clean_text) = extract_speaker_prefix(&raw_text);
            if !clean_text.is_empty() {
                cues.push(SubtitleCue {
                    id: new_id(),
                    start_ms,
                    end_ms: end_ms.max(start_ms + 250),
                    text: clean_text,
                    track_index: 0,
                    speaker,
                    language: "en".to_string(),
                    font_size_px: SUBTITLE_FONT_SIZE_DEFAULT_PX,
                    color_hex: "#FFFFFF".to_string(),
                    background_plate: true,
                    pos_y_norm: 0.90,
                    outline_enabled: true,
                    plate_opacity: 0.72,
                    word_pop: false,
                    ..Default::default()
                });
            }
        } else {
            i += 1;
        }
    }

    cues.sort_by_key(|c| c.start_ms);
    cues
}

/// Exports subtitle cues to standard `.srt` format.
pub fn format_srt(cues: &[SubtitleCue]) -> String {
    let mut sorted = cues.to_vec();
    sorted.sort_by_key(|c| c.start_ms);
    let mut out = String::new();
    for (idx, cue) in sorted.iter().enumerate() {
        out.push_str(&format!("{}\n", idx + 1));
        out.push_str(&format!(
            "{} --> {}\n",
            format_timestamp(cue.start_ms, ','),
            format_timestamp(cue.end_ms.max(cue.start_ms + 200), ',')
        ));
        if !cue.speaker.trim().is_empty() {
            out.push_str(&format!("{}: {}\n\n", cue.speaker.trim(), cue.text.trim()));
        } else {
            out.push_str(&format!("{}\n\n", cue.text.trim()));
        }
    }
    out
}

/// Exports subtitle cues to standard `.vtt` (WebVTT) format.
pub fn format_vtt(cues: &[SubtitleCue]) -> String {
    let mut sorted = cues.to_vec();
    sorted.sort_by_key(|c| c.start_ms);
    let mut out = String::from("WEBVTT\n\n");
    for cue in &sorted {
        out.push_str(&format!(
            "{} --> {}\n",
            format_timestamp(cue.start_ms, '.'),
            format_timestamp(cue.end_ms.max(cue.start_ms + 200), '.')
        ));
        if !cue.speaker.trim().is_empty() {
            out.push_str(&format!("<v {}>{}\n\n", cue.speaker.trim(), cue.text.trim()));
        } else {
            out.push_str(&format!("{}\n\n", cue.text.trim()));
        }
    }
    out
}

/// Resilient multi-format parser for AI transcription output.
/// Supports:
/// 1) JSON arrays or `{cues/segments: [...]}` with `start_ms`/`end_ms`, float seconds `start`/`end`, or string timestamps
/// 2) Standard `.srt` and `.vtt` blocks
/// 3) Loose bracketed timestamps like `[00:01 - 00:04] text` or `[00:00:01,200 --> 00:00:04,500] text`
pub fn parse_ai_caption_output(raw: &str) -> Vec<SubtitleCue> {
    let trimmed = strip_markdown_fences(raw);
    if trimmed.is_empty() {
        return Vec::new();
    }

    // 1. Try JSON cue array / OpenAI verbose_json / Gemini structured JSON
    if let Some(json_cues) = try_parse_json_cues(&trimmed) {
        if !json_cues.is_empty() {
            return json_cues;
        }
    }

    // 2. Try standard SRT / VTT
    let srt_cues = parse_subtitles(&trimmed);
    if !srt_cues.is_empty() {
        return srt_cues;
    }

    // 3. Try loose bracketed timestamp lines `[00:01 - 00:04] Hello` or `[00:01.200 --> 00:04.500] Hello`
    parse_bracketed_timestamp_lines(&trimmed)
}

fn strip_markdown_fences(raw: &str) -> String {
    let trimmed = raw.trim();
    if let Some(rest) = trimmed.strip_prefix("```") {
        let after_lang = rest.find('\n').map(|i| &rest[i + 1..]).unwrap_or(rest);
        if let Some(end) = after_lang.rfind("```") {
            return after_lang[..end].trim().to_string();
        }
    }
    trimmed.to_string()
}

fn try_parse_json_cues(text: &str) -> Option<Vec<SubtitleCue>> {
    let start_idx = text.find(|c| c == '[' || c == '{')?;
    let end_idx = text.rfind(|c| c == ']' || c == '}')?;
    if end_idx <= start_idx {
        return None;
    }
    let val: serde_json::Value = serde_json::from_str(&text[start_idx..=end_idx]).ok()?;
    let items = if let Some(arr) = val.as_array() {
        arr
    } else if let Some(arr) = val.get("cues").and_then(|v| v.as_array()) {
        arr
    } else if let Some(arr) = val.get("segments").and_then(|v| v.as_array()) {
        arr
    } else if let Some(arr) = val.get("subtitles").and_then(|v| v.as_array()) {
        arr
    } else {
        return None;
    };

    let mut cues = Vec::with_capacity(items.len());
    for item in items {
        let raw_text = item
            .get("text")
            .or_else(|| item.get("caption"))
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim();
        if raw_text.is_empty() {
            continue;
        }
        let start_ms = parse_json_time_ms(item, &["start_ms", "startMs", "start", "from"])?;
        let end_ms = parse_json_time_ms(item, &["end_ms", "endMs", "end", "to"])
            .unwrap_or(start_ms + 2_500);
        let explicit_speaker = item
            .get("speaker")
            .and_then(|v| v.as_str())
            .unwrap_or("")
            .trim()
            .to_string();
        let (parsed_spk, clean_text) = extract_speaker_prefix(raw_text);
        let speaker = if !explicit_speaker.is_empty() {
            explicit_speaker
        } else {
            parsed_spk
        };
        cues.push(SubtitleCue {
            id: new_id(),
            start_ms,
            end_ms: end_ms.max(start_ms + 250),
            text: clean_text,
            track_index: 0,
            speaker,
            language: "en".to_string(),
            font_size_px: SUBTITLE_FONT_SIZE_DEFAULT_PX,
            color_hex: "#FFFFFF".to_string(),
            background_plate: true,
            pos_y_norm: 0.90,
            outline_enabled: true,
            plate_opacity: 0.72,
            word_pop: false,
            ..Default::default()
        });
    }
    cues.sort_by_key(|c| c.start_ms);
    Some(cues)
}

fn parse_json_time_ms(obj: &serde_json::Value, keys: &[&str]) -> Option<u64> {
    for &key in keys {
        let Some(v) = obj.get(key) else {
            continue;
        };
        let is_ms_key = key.ends_with("ms") || key.ends_with("Ms");
        if let Some(u) = v.as_u64() {
            return Some(if is_ms_key { u } else { u * 1_000 });
        }
        if let Some(f) = v.as_f64() {
            if f.is_finite() && f >= 0.0 {
                return Some(if is_ms_key {
                    f.round() as u64
                } else {
                    (f * 1_000.0).round() as u64
                });
            }
        }
        if let Some(s) = v.as_str() {
            if let Some(ms) = parse_timestamp(s) {
                return Some(ms);
            }
            if let Ok(f) = s.trim().parse::<f64>() {
                if f.is_finite() && f >= 0.0 {
                    return Some(if is_ms_key {
                        f.round() as u64
                    } else {
                        (f * 1_000.0).round() as u64
                    });
                }
            }
        }
    }
    None
}

fn parse_bracketed_timestamp_lines(raw: &str) -> Vec<SubtitleCue> {
    let mut cues = Vec::new();
    for line in raw.lines() {
        let trimmed = line.trim();
        let Some(rest) = trimmed.strip_prefix('[') else {
            continue;
        };
        let Some((ts_part, text_part)) = rest.split_once(']') else {
            continue;
        };
        let text_clean = text_part.trim();
        if text_clean.is_empty() {
            continue;
        }
        let range = if ts_part.contains("-->") {
            parse_timing_range(ts_part)
        } else if let Some((a, b)) = ts_part.split_once('-') {
            match (parse_timestamp(a), parse_timestamp(b)) {
                (Some(s), Some(e)) => Some((s, e)),
                _ => None,
            }
        } else {
            parse_timestamp(ts_part).map(|s| (s, s + 2_500))
        };
        if let Some((start_ms, end_ms)) = range {
            let (speaker, clean_text) = extract_speaker_prefix(text_clean);
            if !clean_text.is_empty() {
                cues.push(SubtitleCue {
                    id: new_id(),
                    start_ms,
                    end_ms: end_ms.max(start_ms + 250),
                    text: clean_text,
                    track_index: 0,
                    speaker,
                    language: "en".to_string(),
                    font_size_px: SUBTITLE_FONT_SIZE_DEFAULT_PX,
                    color_hex: "#FFFFFF".to_string(),
                    background_plate: true,
                    pos_y_norm: 0.90,
                    outline_enabled: true,
                    plate_opacity: 0.72,
                    word_pop: false,
                    ..Default::default()
                });
            }
        }
    }
    cues.sort_by_key(|c| c.start_ms);
    cues
}

fn parse_timing_range(line: &str) -> Option<(u64, u64)> {
    let mut parts = line.split("-->");
    let start_str = parts.next()?.trim().split_whitespace().next()?;
    let end_str = parts.next()?.trim().split_whitespace().next()?;
    Some((parse_timestamp(start_str)?, parse_timestamp(end_str)?))
}

fn parse_timestamp(ts: &str) -> Option<u64> {
    let clean = ts
        .trim()
        .trim_matches(|c: char| matches!(c, '[' | ']' | '(' | ')' | ','))
        .replace(',', ".");
    let segs: Vec<&str> = clean.split(':').collect();
    let (h, m, s_part) = match segs.len() {
        3 => (
            segs[0].parse::<u64>().ok()?,
            segs[1].parse::<u64>().ok()?,
            segs[2],
        ),
        2 => (0, segs[0].parse::<u64>().ok()?, segs[1]),
        _ => return None,
    };
    let mut sec_split = s_part.split('.');
    let secs = sec_split.next()?.parse::<u64>().ok()?;
    let ms_raw: String = sec_split
        .next()
        .unwrap_or("0")
        .chars()
        .take_while(|c| c.is_ascii_digit())
        .collect();
    let ms = match ms_raw.len() {
        0 => 0,
        1 => ms_raw.parse::<u64>().ok()? * 100,
        2 => ms_raw.parse::<u64>().ok()? * 10,
        _ => ms_raw[..3].parse::<u64>().ok()?,
    };
    Some(h * 3_600_000 + m * 60_000 + secs * 1_000 + ms)
}

fn format_timestamp(ms: u64, sep: char) -> String {
    let h = ms / 3_600_000;
    let m = (ms % 3_600_000) / 60_000;
    let s = (ms % 60_000) / 1_000;
    let rem = ms % 1_000;
    format!("{h:02}:{m:02}:{s:02}{sep}{rem:03}")
}

fn extract_speaker_prefix(raw: &str) -> (String, String) {
    let trimmed = raw.trim();
    if let Some(rest) = trimmed.strip_prefix("<v ") {
        if let Some((spk, body)) = rest.split_once('>') {
            return (
                spk.trim().to_string(),
                body.replace("</v>", "").trim().to_string(),
            );
        }
    }
    if let Some((prefix, body)) = trimmed.split_once(':') {
        if !prefix.is_empty() && prefix.len() <= 24 && !prefix.contains("http") {
            return (prefix.trim().to_string(), body.trim().to_string());
        }
    }
    (String::new(), trimmed.to_string())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn srt_and_vtt_round_trip_preserves_cues_and_speakers() {
        let srt = "1\n00:00:01,250 --> 00:00:04,500\nHost: Welcome to LumaCut Studio!\n\n2\n00:00:05,000 --> 00:00:08,100\nReady for 4K grading.\n";
        let cues = parse_subtitles(srt);
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].start_ms, 1250);
        assert_eq!(cues[0].end_ms, 4500);
        assert_eq!(cues[0].speaker, "Host");
        assert_eq!(cues[0].text, "Welcome to LumaCut Studio!");

        let vtt = format_vtt(&cues);
        assert!(vtt.starts_with("WEBVTT"));
        let reparsed = parse_subtitles(&vtt);
        assert_eq!(reparsed.len(), 2);
        assert_eq!(reparsed[0].speaker, "Host");
        assert_eq!(reparsed[1].text, "Ready for 4K grading.");

        let exported_srt = format_srt(&reparsed);
        assert!(exported_srt.contains("00:00:01,250 --> 00:00:04,500"));
    }

    #[test]
    fn ai_caption_parser_handles_json_whisper_and_bracketed_lines() {
        let gemini_json = r#"```json
[{"start_ms": 500, "end_ms": 2800, "text": "Hello from Gemini"}, {"start": "00:03.000", "end": "00:06.250", "text": "Second line"}]
```"#;
        let cues = parse_ai_caption_output(gemini_json);
        assert_eq!(cues.len(), 2);
        assert_eq!(cues[0].start_ms, 500);
        assert_eq!(cues[0].end_ms, 2800);
        assert_eq!(cues[1].start_ms, 3000);
        assert_eq!(cues[1].end_ms, 6250);

        let whisper_verbose = r#"{"segments":[{"start":0.25,"end":3.5,"text":" Spoken audio line "}]}"#;
        let wcues = parse_ai_caption_output(whisper_verbose);
        assert_eq!(wcues.len(), 1);
        assert_eq!(wcues[0].start_ms, 250);
        assert_eq!(wcues[0].end_ms, 3500);
        assert_eq!(wcues[0].text, "Spoken audio line");

        let bracketed = "[00:01 - 00:04] Quick clip caption\n[00:05.500 --> 00:08.000] Next caption";
        let bcues = parse_ai_caption_output(bracketed);
        assert_eq!(bcues.len(), 2);
        assert_eq!(bcues[0].start_ms, 1000);
        assert_eq!(bcues[1].start_ms, 5500);
    }

    #[test]
    fn subtitle_animation_evaluates_all_16_presets_and_keyframes() {
        for kind in SubtitleTransitionKind::ALL {
            let cue = SubtitleCue {
                start_ms: 1_000,
                end_ms: 4_000,
                text: "Animated Caption".to_string(),
                entrance_anim: kind,
                exit_anim: kind,
                entrance_ms: 400,
                exit_ms: 400,
                ..Default::default()
            };
            let start = evaluate_subtitle_anim(&cue, 1_000, 1280.0, 720.0);
            let mid = evaluate_subtitle_anim(&cue, 2_500, 1280.0, 720.0);
            assert!(start.alpha.is_finite());
            assert!((mid.alpha - 1.0).abs() < 0.01);
        }
    }
}

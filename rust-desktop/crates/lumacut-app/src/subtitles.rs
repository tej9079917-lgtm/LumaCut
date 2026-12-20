use crate::models::{new_id, SubtitleCue, SUBTITLE_FONT_SIZE_DEFAULT_PX};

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
}

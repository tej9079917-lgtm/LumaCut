use crate::models::{new_id, SubtitleCue};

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
                    font_size_px: 34.0,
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

fn parse_timing_range(line: &str) -> Option<(u64, u64)> {
    let mut parts = line.split("-->");
    let start_str = parts.next()?.trim().split_whitespace().next()?;
    let end_str = parts.next()?.trim().split_whitespace().next()?;
    Some((parse_timestamp(start_str)?, parse_timestamp(end_str)?))
}

fn parse_timestamp(ts: &str) -> Option<u64> {
    let clean = ts.trim().replace(',', ".");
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
    let ms_raw = sec_split.next().unwrap_or("0");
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
}

use crate::models::{ExportPreset, VideoCodec};

#[derive(Debug, Clone, Copy)]
pub struct TransitionSpec {
    pub id: &'static str,
    pub name: &'static str,
    pub category: &'static str,
    pub xfade_name: &'static str,
}

#[derive(Debug, Clone, Copy)]
pub struct VisualEffectSpec {
    pub id: &'static str,
    pub name: &'static str,
    pub category: &'static str,
    pub ffmpeg_vf: &'static str,
}

#[derive(Debug, Clone, Copy)]
pub struct OutroTemplate {
    #[allow(dead_code)]
    pub id: &'static str,
    pub name: &'static str,
    pub headline: &'static str,
    pub cta_text: &'static str,
    pub duration_ms: u64,
    pub accent_hex: &'static str,
}

pub const TRANSITION_CATEGORIES: &[&str] = &[
    "All", "Fade", "Wipe", "Slide", "Zoom", "3D & Spin", "Light & FX", "Glitch", "Shape",
];

pub const EFFECT_CATEGORIES: &[&str] = &[
    "All", "Cinematic", "Camera", "Glitch & Retro", "Glow & Blur", "Stylized", "Color & LUT",
];

/// Complete catalog of 50 categorized transitions mapped to FFmpeg xfade transitions.
pub const TRANSITIONS_50: &[TransitionSpec] = &[
    // Fade (7)
    TransitionSpec { id: "tr_fade", name: "Cross Dissolve", category: "Fade", xfade_name: "fade" },
    TransitionSpec { id: "tr_fadeblack", name: "Dip to Black", category: "Fade", xfade_name: "fadeblack" },
    TransitionSpec { id: "tr_fadewhite", name: "Dip to White", category: "Fade", xfade_name: "fadewhite" },
    TransitionSpec { id: "tr_fadegrays", name: "Film Fade Grays", category: "Fade", xfade_name: "fadegrays" },
    TransitionSpec { id: "tr_dissolve", name: "Film Dissolve", category: "Fade", xfade_name: "dissolve" },
    TransitionSpec { id: "tr_fadefast", name: "Flash Cut Fade", category: "Fade", xfade_name: "fadefast" },
    TransitionSpec { id: "tr_fadeslow", name: "Dream Slow Fade", category: "Fade", xfade_name: "fadeslow" },
    // Wipe (10)
    TransitionSpec { id: "tr_wipeleft", name: "Wipe Left", category: "Wipe", xfade_name: "wipeleft" },
    TransitionSpec { id: "tr_wiperight", name: "Wipe Right", category: "Wipe", xfade_name: "wiperight" },
    TransitionSpec { id: "tr_wipeup", name: "Wipe Up", category: "Wipe", xfade_name: "wipeup" },
    TransitionSpec { id: "tr_wipedown", name: "Wipe Down", category: "Wipe", xfade_name: "wipedown" },
    TransitionSpec { id: "tr_wipetl", name: "Diagonal Top-Left", category: "Wipe", xfade_name: "wipetl" },
    TransitionSpec { id: "tr_wipetr", name: "Diagonal Top-Right", category: "Wipe", xfade_name: "wipetr" },
    TransitionSpec { id: "tr_wipebl", name: "Diagonal Bot-Left", category: "Wipe", xfade_name: "wipebl" },
    TransitionSpec { id: "tr_wipebr", name: "Diagonal Bot-Right", category: "Wipe", xfade_name: "wipebr" },
    TransitionSpec { id: "tr_horzopen", name: "Barn Door Open", category: "Wipe", xfade_name: "horzopen" },
    TransitionSpec { id: "tr_horzclose", name: "Barn Door Close", category: "Wipe", xfade_name: "horzclose" },
    // Slide (8)
    TransitionSpec { id: "tr_slideleft", name: "Slide Left", category: "Slide", xfade_name: "slideleft" },
    TransitionSpec { id: "tr_slideright", name: "Slide Right", category: "Slide", xfade_name: "slideright" },
    TransitionSpec { id: "tr_slideup", name: "Slide Up", category: "Slide", xfade_name: "slideup" },
    TransitionSpec { id: "tr_slidedown", name: "Slide Down", category: "Slide", xfade_name: "slidedown" },
    TransitionSpec { id: "tr_smoothleft", name: "Smooth Push Left", category: "Slide", xfade_name: "smoothleft" },
    TransitionSpec { id: "tr_smoothright", name: "Smooth Push Right", category: "Slide", xfade_name: "smoothright" },
    TransitionSpec { id: "tr_smoothup", name: "Smooth Push Up", category: "Slide", xfade_name: "smoothup" },
    TransitionSpec { id: "tr_smoothdown", name: "Smooth Push Down", category: "Slide", xfade_name: "smoothdown" },
    // Zoom (5)
    TransitionSpec { id: "tr_zoomin", name: "Punch Zoom In", category: "Zoom", xfade_name: "zoomin" },
    TransitionSpec { id: "tr_circleopen", name: "Iris Zoom Open", category: "Zoom", xfade_name: "circleopen" },
    TransitionSpec { id: "tr_circleclose", name: "Iris Zoom Close", category: "Zoom", xfade_name: "circleclose" },
    TransitionSpec { id: "tr_rectcrop", name: "Lens Frame Zoom", category: "Zoom", xfade_name: "rectcrop" },
    TransitionSpec { id: "tr_squeezeh", name: "Anamorphic Zoom", category: "Zoom", xfade_name: "squeezeh" },
    // 3D & Spin (5)
    TransitionSpec { id: "tr_radial", name: "Clock Radial Spin", category: "3D & Spin", xfade_name: "radial" },
    TransitionSpec { id: "tr_squeezev", name: "3D Vertical Flip", category: "3D & Spin", xfade_name: "squeezev" },
    TransitionSpec { id: "tr_coverleft", name: "3D Card Cover Left", category: "3D & Spin", xfade_name: "coverleft" },
    TransitionSpec { id: "tr_coverright", name: "3D Card Cover Right", category: "3D & Spin", xfade_name: "coverright" },
    TransitionSpec { id: "tr_revealleft", name: "Page Peel Reveal", category: "3D & Spin", xfade_name: "revealleft" },
    // Light & FX (6)
    TransitionSpec { id: "tr_hblur", name: "Whip Pan Blur", category: "Light & FX", xfade_name: "hblur" },
    TransitionSpec { id: "tr_hlwind", name: "Wind Streak Left", category: "Light & FX", xfade_name: "hlwind" },
    TransitionSpec { id: "tr_hrwind", name: "Wind Streak Right", category: "Light & FX", xfade_name: "hrwind" },
    TransitionSpec { id: "tr_vuwind", name: "Light Sweep Up", category: "Light & FX", xfade_name: "vuwind" },
    TransitionSpec { id: "tr_vdwind", name: "Light Sweep Down", category: "Light & FX", xfade_name: "vdwind" },
    TransitionSpec { id: "tr_distance", name: "Film Burn Glow", category: "Light & FX", xfade_name: "distance" },
    // Glitch (5)
    TransitionSpec { id: "tr_pixelize", name: "Pixel Melt", category: "Glitch", xfade_name: "pixelize" },
    TransitionSpec { id: "tr_hlslice", name: "RGB Slice Left", category: "Glitch", xfade_name: "hlslice" },
    TransitionSpec { id: "tr_hrslice", name: "RGB Slice Right", category: "Glitch", xfade_name: "hrslice" },
    TransitionSpec { id: "tr_vuslice", name: "Cyber Scan Up", category: "Glitch", xfade_name: "vuslice" },
    TransitionSpec { id: "tr_vdslice", name: "VHS Tear Down", category: "Glitch", xfade_name: "vdslice" },
    // Shape (4)
    TransitionSpec { id: "tr_circlecrop", name: "Circle Iris Crop", category: "Shape", xfade_name: "circlecrop" },
    TransitionSpec { id: "tr_diagtl", name: "Diamond Split TL", category: "Shape", xfade_name: "diagtl" },
    TransitionSpec { id: "tr_vertopen", name: "Curtain Open", category: "Shape", xfade_name: "vertopen" },
    TransitionSpec { id: "tr_vertclose", name: "Curtain Close", category: "Shape", xfade_name: "vertclose" },
];

/// Complete catalog of 60 categorized visual effects runnable in both live libmpv `lavfi` and FFmpeg export.
pub const EFFECTS_60: &[VisualEffectSpec] = &[
    // Cinematic (10)
    VisualEffectSpec { id: "fx_teal_orange", name: "Teal & Orange", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=.10:gs=-.02:bs=-.12:rm=.04:bm=-.04,eq=contrast=1.12:saturation=1.18" },
    VisualEffectSpec { id: "fx_noir", name: "Cinema Noir", category: "Cinematic", ffmpeg_vf: "hue=s=0,eq=contrast=1.32:brightness=-0.04,vignette=PI/4" },
    VisualEffectSpec { id: "fx_golden_hour", name: "Golden Hour", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=.14:gs=.06:bs=-.10,eq=saturation=1.20:brightness=0.03" },
    VisualEffectSpec { id: "fx_bleach_bypass", name: "Bleach Bypass", category: "Cinematic", ffmpeg_vf: "eq=contrast=1.35:saturation=0.55" },
    VisualEffectSpec { id: "fx_kodak_2383", name: "Kodak 2383 Film", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=.06:gs=.02:bs=-.05,eq=contrast=1.16:saturation=1.10" },
    VisualEffectSpec { id: "fx_midnight_blue", name: "Midnight Cinema", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=-.10:gs=-.03:bs=.16,eq=contrast=1.14:brightness=-0.05" },
    VisualEffectSpec { id: "fx_matte_fade", name: "Matte Film Lift", category: "Cinematic", ffmpeg_vf: "eq=contrast=0.92:brightness=0.05:saturation=0.88" },
    VisualEffectSpec { id: "fx_vignette_heavy", name: "Dark Vignette", category: "Cinematic", ffmpeg_vf: "vignette=PI/3.2" },
    VisualEffectSpec { id: "fx_anamorphic_bars", name: "2.39:1 Letterbox", category: "Cinematic", ffmpeg_vf: "drawbox=x=0:y=0:w=iw:h=ih*0.11:color=black:t=fill,drawbox=x=0:y=ih*0.89:w=iw:h=ih*0.11:color=black:t=fill" },
    VisualEffectSpec { id: "fx_warm_vintage", name: "35mm Warm Vintage", category: "Cinematic", ffmpeg_vf: "colorchannelmixer=.95:.10:0:0:.04:.92:.04:0:0:.08:.78,eq=contrast=1.08" },
    // Camera (10)
    VisualEffectSpec { id: "fx_handheld_shake", name: "Handheld Shake", category: "Camera", ffmpeg_vf: "crop=iw*0.92:ih*0.92:(iw*0.04)+sin(t*14)*iw*0.015:(ih*0.04)+cos(t*11)*ih*0.015,scale=iw:ih" },
    VisualEffectSpec { id: "fx_impact_hit", name: "Impact Bass Hit", category: "Camera", ffmpeg_vf: "crop=iw*0.88:ih*0.88:(iw*0.06)+sin(t*28)*iw*0.025:(ih*0.06)+cos(t*24)*ih*0.025,scale=iw:ih" },
    VisualEffectSpec { id: "fx_slow_zoom", name: "Slow Push Zoom", category: "Camera", ffmpeg_vf: "scale=iw*1.12:ih*1.12,crop=iw/1.12:ih/1.12" },
    VisualEffectSpec { id: "fx_mirror_h", name: "Mirror Horizontal", category: "Camera", ffmpeg_vf: "hflip" },
    VisualEffectSpec { id: "fx_mirror_v", name: "Flip Vertical", category: "Camera", ffmpeg_vf: "vflip" },
    VisualEffectSpec { id: "fx_fisheye", name: "Action Wide Lens", category: "Camera", ffmpeg_vf: "lenscorrection=k1=-0.22:k2=-0.04" },
    VisualEffectSpec { id: "fx_pincushion", name: "Telephoto Pull", category: "Camera", ffmpeg_vf: "lenscorrection=k1=0.18:k2=0.03" },
    VisualEffectSpec { id: "fx_stabilize_clean", name: "Crisp Sharpness", category: "Camera", ffmpeg_vf: "unsharp=5:5:1.25:5:5:0.0" },
    VisualEffectSpec { id: "fx_tilt_shift", name: "Miniature Focus", category: "Camera", ffmpeg_vf: "eq=saturation=1.28:contrast=1.12,vignette=PI/4" },
    VisualEffectSpec { id: "fx_dutch_angle", name: "Dutch Tilt 6°", category: "Camera", ffmpeg_vf: "rotate=6*PI/180:fillcolor=black" },
    // Glitch & Retro (10)
    VisualEffectSpec { id: "fx_rgb_split", name: "RGB Chromatic Split", category: "Glitch & Retro", ffmpeg_vf: "rgbashift=rh=-8:bh=8:rv=2:bv=-2" },
    VisualEffectSpec { id: "fx_vhs_90s", name: "90s VHS Tape", category: "Glitch & Retro", ffmpeg_vf: "rgbashift=rh=-4:bh=4,noise=alls=18:allf=t+u,eq=saturation=0.85:contrast=1.10" },
    VisualEffectSpec { id: "fx_crt_scanlines", name: "CRT Scanlines", category: "Glitch & Retro", ffmpeg_vf: "drawgrid=w=0:h=4:t=1:c=black@0.35,eq=contrast=1.15" },
    VisualEffectSpec { id: "fx_cyber_glitch", name: "Cyber Glitch", category: "Glitch & Retro", ffmpeg_vf: "rgbashift=rh=-12:bh=12,hue=h=15,eq=contrast=1.25" },
    VisualEffectSpec { id: "fx_film_grain", name: "35mm Film Grain", category: "Glitch & Retro", ffmpeg_vf: "noise=alls=14:allf=t+u" },
    VisualEffectSpec { id: "fx_sepia_1920", name: "1920s Silent Film", category: "Glitch & Retro", ffmpeg_vf: "colorchannelmixer=.393:.769:.189:0:.349:.686:.168:0:.272:.534:.131,noise=alls=12:allf=t" },
    VisualEffectSpec { id: "fx_pixel_retro", name: "8-Bit Pixelate", category: "Glitch & Retro", ffmpeg_vf: "scale=iw/10:ih/10:flags=neighbor,scale=iw*10:ih*10:flags=neighbor" },
    VisualEffectSpec { id: "fx_strobe_flash", name: "Neon Flicker", category: "Glitch & Retro", ffmpeg_vf: "eq=brightness=0.06:contrast=1.28:saturation=1.35" },
    VisualEffectSpec { id: "fx_camcorder", name: "DV Camcorder", category: "Glitch & Retro", ffmpeg_vf: "eq=contrast=1.14:saturation=0.92,unsharp=3:3:1.4,noise=alls=9:allf=t" },
    VisualEffectSpec { id: "fx_negative", name: "Film Negative", category: "Glitch & Retro", ffmpeg_vf: "negate" },
    // Glow & Blur (10)
    VisualEffectSpec { id: "fx_soft_blur", name: "Gaussian Soft Blur", category: "Glow & Blur", ffmpeg_vf: "gblur=sigma=6" },
    VisualEffectSpec { id: "fx_heavy_blur", name: "Privacy Heavy Blur", category: "Glow & Blur", ffmpeg_vf: "gblur=sigma=18" },
    VisualEffectSpec { id: "fx_dream_glow", name: "Dreamy Halation", category: "Glow & Blur", ffmpeg_vf: "gblur=sigma=1.6,eq=brightness=0.06:saturation=1.15" },
    VisualEffectSpec { id: "fx_motion_blur", name: "Directional Blur", category: "Glow & Blur", ffmpeg_vf: "boxblur=luma_radius=12:luma_power=1" },
    VisualEffectSpec { id: "fx_soft_skin", name: "Portrait Soften", category: "Glow & Blur", ffmpeg_vf: "smartblur=lr=2.5:ls=-0.5:lt=-5" },
    VisualEffectSpec { id: "fx_bloom_highlight", name: "Cinema Bloom", category: "Glow & Blur", ffmpeg_vf: "eq=gamma=1.12:brightness=0.04:saturation=1.16" },
    VisualEffectSpec { id: "fx_radial_haze", name: "Fog Mist Haze", category: "Glow & Blur", ffmpeg_vf: "eq=contrast=0.84:brightness=0.08:saturation=0.80" },
    VisualEffectSpec { id: "fx_prism_glow", name: "Prism Flare", category: "Glow & Blur", ffmpeg_vf: "rgbashift=rh=-5:gh=2:bh=6,eq=brightness=0.05:saturation=1.25" },
    VisualEffectSpec { id: "fx_starlight", name: "Starlight Sparkle", category: "Glow & Blur", ffmpeg_vf: "unsharp=5:5:1.5,eq=contrast=1.18:brightness=0.03" },
    VisualEffectSpec { id: "fx_frosted_glass", name: "Frosted Glass", category: "Glow & Blur", ffmpeg_vf: "boxblur=luma_radius=8:luma_power=2,noise=alls=8:allf=u" },
    // Stylized (10)
    VisualEffectSpec { id: "fx_neon_edges", name: "Neon Edge Glow", category: "Stylized", ffmpeg_vf: "edgedetect=low=0.1:high=0.35:mode=colormix" },
    VisualEffectSpec { id: "fx_pencil_sketch", name: "Pencil Sketch", category: "Stylized", ffmpeg_vf: "edgedetect=low=0.08:high=0.25,negate" },
    VisualEffectSpec { id: "fx_thermal", name: "Thermal Vision", category: "Stylized", ffmpeg_vf: "pseudocolor=preset=heat" },
    VisualEffectSpec { id: "fx_night_vision", name: "Night Vision", category: "Stylized", ffmpeg_vf: "colorchannelmixer=0:0:0:0:0.2:1.0:0.2:0:0:0:0,noise=alls=14:allf=t" },
    VisualEffectSpec { id: "fx_comic_pop", name: "Comic Book Pop", category: "Stylized", ffmpeg_vf: "eq=contrast=1.45:saturation=1.65,unsharp=5:5:1.8" },
    VisualEffectSpec { id: "fx_duotone_lime", name: "LumaCut Acid Lime", category: "Stylized", ffmpeg_vf: "hue=s=0,colorbalance=rs=.15:gs=.28:bs=-.25,eq=contrast=1.22" },
    VisualEffectSpec { id: "fx_duotone_cyber", name: "Synthwave Magenta", category: "Stylized", ffmpeg_vf: "colorbalance=rs=.22:gs=-.12:bs=.24,eq=contrast=1.22:saturation=1.35" },
    VisualEffectSpec { id: "fx_emboss", name: "3D Relief Emboss", category: "Stylized", ffmpeg_vf: "convolution=-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2:-2 -1 0 -1 1 1 0 1 2" },
    VisualEffectSpec { id: "fx_posterize", name: "Poster Art", category: "Stylized", ffmpeg_vf: "eq=contrast=1.55:saturation=1.45" },
    VisualEffectSpec { id: "fx_blueprint", name: "Cyan Blueprint", category: "Stylized", ffmpeg_vf: "edgedetect=low=0.1:high=0.3,colorbalance=rs=-.2:gs=.05:bs=.35" },
    // Color & LUT (10)
    VisualEffectSpec { id: "fx_vivid_hdr", name: "Vivid HDR Boost", category: "Color & LUT", ffmpeg_vf: "eq=contrast=1.18:saturation=1.35:gamma=1.05" },
    VisualEffectSpec { id: "fx_fuji_velvia", name: "Fuji Velvia 50", category: "Color & LUT", ffmpeg_vf: "eq=contrast=1.20:saturation=1.32,colorbalance=gs=.05:bs=.03" },
    VisualEffectSpec { id: "fx_tokyo_night", name: "Tokyo Neon Night", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.05:gs=.02:bs=.18,eq=contrast=1.22:saturation=1.28" },
    VisualEffectSpec { id: "fx_nordic_cool", name: "Nordic Cool Matte", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.08:gs=.02:bs=.10,eq=saturation=0.78:contrast=1.06" },
    VisualEffectSpec { id: "fx_desert_gold", name: "Desert Cinema", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=.16:gs=.08:bs=-.12,eq=contrast=1.15:saturation=1.12" },
    VisualEffectSpec { id: "fx_emerald_forest", name: "Emerald Forest", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.06:gs=.14:bs=.02,eq=contrast=1.10:saturation=1.15" },
    VisualEffectSpec { id: "fx_pastel_dream", name: "Pastel Dream", category: "Color & LUT", ffmpeg_vf: "eq=contrast=0.88:brightness=0.07:saturation=0.92,colorbalance=rs=.06:bs=.08" },
    VisualEffectSpec { id: "fx_high_key_bw", name: "High-Key B&W", category: "Color & LUT", ffmpeg_vf: "hue=s=0,eq=contrast=1.18:brightness=0.08" },
    VisualEffectSpec { id: "fx_sunset_amber", name: "Sunset Amber", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=.18:gs=.04:bs=-.14,eq=saturation=1.24" },
    VisualEffectSpec { id: "fx_studio_clean", name: "Studio Broadcast", category: "Color & LUT", ffmpeg_vf: "eq=contrast=1.06:saturation=1.08:gamma=1.02,unsharp=3:3:0.5" },
];

pub const OUTRO_TEMPLATES: &[OutroTemplate] = &[
    OutroTemplate {
        id: "outro_yt_sub",
        name: "YouTube Subscribe CTA",
        headline: "THANKS FOR WATCHING",
        cta_text: "LIKE & SUBSCRIBE FOR MORE",
        duration_ms: 5000,
        accent_hex: "#EF4444",
    },
    OutroTemplate {
        id: "outro_ig_reel",
        name: "Instagram Reel Loop",
        headline: "FOLLOW FOR PART 2",
        cta_text: "SAVE & SHARE THIS REEL",
        duration_ms: 4000,
        accent_hex: "#EC4899",
    },
    OutroTemplate {
        id: "outro_neon_cyber",
        name: "Neon Creator End Card",
        headline: "NEXT VIDEO LOADING...",
        cta_text: "TAP THE BELL ICON",
        duration_ms: 5000,
        accent_hex: "#C8FF00",
    },
    OutroTemplate {
        id: "outro_minimal_brand",
        name: "Minimal Brand Sign-Off",
        headline: "CRAFTED IN LUMACUT",
        cta_text: "VISIT OUR WEBSITE",
        duration_ms: 4500,
        accent_hex: "#38BDF8",
    },
    OutroTemplate {
        id: "outro_podcast",
        name: "Podcast Episode Outro",
        headline: "NEW EPISODES WEEKLY",
        cta_text: "LISTEN ON ALL PLATFORMS",
        duration_ms: 5500,
        accent_hex: "#A855F7",
    },
];

pub fn default_export_presets() -> Vec<ExportPreset> {
    vec![
        ExportPreset {
            id: "preset_ig_reel".to_string(),
            name: "Instagram Reel (1080×1920)".to_string(),
            width: 1080,
            height: 1920,
            fps: 60,
            codec: VideoCodec::H264,
            bitrate_kbps: 14_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_yt_4k".to_string(),
            name: "YouTube Landscape (3840×2160)".to_string(),
            width: 3840,
            height: 2160,
            fps: 60,
            codec: VideoCodec::Hevc,
            bitrate_kbps: 38_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_yt_1080".to_string(),
            name: "YouTube 1080p 60fps".to_string(),
            width: 1920,
            height: 1080,
            fps: 60,
            codec: VideoCodec::H264,
            bitrate_kbps: 16_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_tiktok".to_string(),
            name: "TikTok Vertical 1080p".to_string(),
            width: 1080,
            height: 1920,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 10_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_square".to_string(),
            name: "Square Feed (1080×1080)".to_string(),
            width: 1080,
            height: 1080,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 10_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_yt_shorts".to_string(),
            name: "YouTube Shorts (1080×1920)".to_string(),
            width: 1080,
            height: 1920,
            fps: 60,
            codec: VideoCodec::H264,
            bitrate_kbps: 14_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_film_prores".to_string(),
            name: "Film Master ProRes 422 (4K)".to_string(),
            width: 3840,
            height: 2160,
            fps: 24,
            codec: VideoCodec::ProRes,
            bitrate_kbps: 140_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_tv_broadcast".to_string(),
            name: "Broadcast Rec.709 (1080p)".to_string(),
            width: 1920,
            height: 1080,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 24_000,
            is_custom: false,
        },
    ]
}

pub fn find_effect(id: Option<&str>) -> Option<&'static VisualEffectSpec> {
    let target = id?;
    EFFECTS_60.iter().find(|e| e.id == target)
}

pub fn find_transition(id: Option<&str>) -> Option<&'static TransitionSpec> {
    let target = id?;
    TRANSITIONS_50.iter().find(|t| t.id == target)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashSet;

    #[test]
    fn catalog_contains_50_unique_transitions_and_60_unique_effects() {
        assert_eq!(TRANSITIONS_50.len(), 50);
        assert_eq!(EFFECTS_60.len(), 60);

        let tr_ids: HashSet<_> = TRANSITIONS_50.iter().map(|t| t.id).collect();
        assert_eq!(tr_ids.len(), 50);
        for t in TRANSITIONS_50 {
            assert!(!t.xfade_name.is_empty());
            assert!(find_transition(Some(t.id)).is_some());
        }

        let fx_ids: HashSet<_> = EFFECTS_60.iter().map(|e| e.id).collect();
        assert_eq!(fx_ids.len(), 60);
        for e in EFFECTS_60 {
            assert!(!e.ffmpeg_vf.is_empty());
            assert!(find_effect(Some(e.id)).is_some());
        }

        assert!(OUTRO_TEMPLATES.iter().all(|o| !o.id.is_empty()));
        assert!(default_export_presets().len() >= 5);
    }
}

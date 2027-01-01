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

#[derive(Debug, Clone, Copy)]
pub struct VoiceAudioPreset {
    pub id: &'static str,
    pub name: &'static str,
    pub subtitle: &'static str,
    pub pitch_semitones: f32,
    pub volume: f32,
    pub voice_cleanup: bool,
    pub eq_bass_db: f32,
    pub eq_mid_db: f32,
    pub eq_treble_db: f32,
    pub fade_in_ms: u64,
    pub fade_out_ms: u64,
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
    // Expanded Cinematic (6 more → 16 total)
    VisualEffectSpec { id: "fx_portra_400", name: "Portra 400 Film", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=.05:gs=.03:bs=-.03:rm=.04,eq=contrast=1.06:saturation=0.96:brightness=0.03" },
    VisualEffectSpec { id: "fx_cinestill_800t", name: "CineStill 800T", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=-.04:gs=.02:bs=.14:rh=.10,eq=contrast=1.18:saturation=1.16" },
    VisualEffectSpec { id: "fx_silver_gelatin", name: "Silver Gelatin", category: "Cinematic", ffmpeg_vf: "hue=s=0,eq=contrast=1.42:brightness=-0.03:gamma=0.95" },
    VisualEffectSpec { id: "fx_shadow_indigo", name: "Shadow Indigo", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=-.09:gs=-.05:bs=.15,eq=contrast=1.15:brightness=-0.04" },
    VisualEffectSpec { id: "fx_crimson_dusk", name: "Crimson Dusk", category: "Cinematic", ffmpeg_vf: "colorbalance=rs=.18:gs=-.06:bs=.04,eq=contrast=1.14:saturation=1.12" },
    VisualEffectSpec { id: "fx_amber_noir", name: "Amber Noir", category: "Cinematic", ffmpeg_vf: "colorchannelmixer=.9:.15:0:0:.1:.8:0:0:.05:.05:.5,eq=contrast=1.28" },
    // Expanded Camera (6 more → 16 total)
    VisualEffectSpec { id: "fx_drift_float", name: "Slow Float Drift", category: "Camera", ffmpeg_vf: "crop=iw*0.95:ih*0.95:(iw*0.025)+sin(t*2)*iw*0.015:(ih*0.025)+cos(t*1.5)*ih*0.015,scale=iw:ih" },
    VisualEffectSpec { id: "fx_whip_crop", name: "Dynamic Punch In", category: "Camera", ffmpeg_vf: "scale=iw*1.20:ih*1.20,crop=iw/1.20:ih/1.20" },
    VisualEffectSpec { id: "fx_tilt_neg6", name: "Reverse Dutch -6°", category: "Camera", ffmpeg_vf: "rotate=-6*PI/180:fillcolor=black" },
    VisualEffectSpec { id: "fx_cinema_crop", name: "4:3 Academy Gate", category: "Camera", ffmpeg_vf: "drawbox=x=0:y=0:w=iw*0.12:h=ih:color=black:t=fill,drawbox=x=iw*0.88:y=0:w=iw*0.12:h=ih:color=black:t=fill" },
    VisualEffectSpec { id: "fx_ultra_sharp", name: "Micro Detail Crisp", category: "Camera", ffmpeg_vf: "unsharp=7:7:1.8:5:5:0.0" },
    VisualEffectSpec { id: "fx_wide_barrel", name: "Super Wide Barrel", category: "Camera", ffmpeg_vf: "lenscorrection=k1=-0.34:k2=-0.08" },
    // Expanded Glitch & Retro (6 more → 16 total)
    VisualEffectSpec { id: "fx_super_8", name: "Super 8 Home Film", category: "Glitch & Retro", ffmpeg_vf: "colorbalance=rs=.10:gs=.04:bs=-.09,noise=alls=20:allf=t+u,vignette=PI/3.8" },
    VisualEffectSpec { id: "fx_polaroid_600", name: "Polaroid 600 Fade", category: "Glitch & Retro", ffmpeg_vf: "colorbalance=rs=.06:gs=.05:bs=-.06,eq=contrast=0.92:brightness=0.06:saturation=0.90" },
    VisualEffectSpec { id: "fx_heavy_rgb", name: "Extreme RGB Tear", category: "Glitch & Retro", ffmpeg_vf: "rgbashift=rh=-18:bh=18:rv=4:bv=-4,eq=contrast=1.22" },
    VisualEffectSpec { id: "fx_broadcast_scan", name: "Fine Scan Grid", category: "Glitch & Retro", ffmpeg_vf: "drawgrid=w=0:h=6:t=1:c=black@0.24,eq=contrast=1.08" },
    VisualEffectSpec { id: "fx_arcade_4bit", name: "Arcade Pixel 16x", category: "Glitch & Retro", ffmpeg_vf: "scale=iw/16:ih/16:flags=neighbor,scale=iw*16:ih*16:flags=neighbor" },
    VisualEffectSpec { id: "fx_gritty_mono", name: "Gritty Tri-X Grain", category: "Glitch & Retro", ffmpeg_vf: "hue=s=0,noise=alls=24:allf=t,eq=contrast=1.34" },
    // Expanded Glow & Blur (6 more → 16 total)
    VisualEffectSpec { id: "fx_halation_red", name: "Red Film Halation", category: "Glow & Blur", ffmpeg_vf: "colorbalance=rh=.14:gh=-.03:bh=-.06,gblur=sigma=0.9,eq=contrast=1.08" },
    VisualEffectSpec { id: "fx_micro_blur", name: "Subtle Dream Soft", category: "Glow & Blur", ffmpeg_vf: "gblur=sigma=2.5,eq=brightness=0.03" },
    VisualEffectSpec { id: "fx_ultra_blur", name: "Deep Background Blur", category: "Glow & Blur", ffmpeg_vf: "gblur=sigma=26" },
    VisualEffectSpec { id: "fx_soft_boxblur", name: "Silky Box Blur", category: "Glow & Blur", ffmpeg_vf: "boxblur=luma_radius=6:luma_power=2" },
    VisualEffectSpec { id: "fx_morning_glow", name: "Morning Window Glow", category: "Glow & Blur", ffmpeg_vf: "eq=gamma=1.18:brightness=0.06:saturation=0.95,colorbalance=rs=.06:gs=.03" },
    VisualEffectSpec { id: "fx_prism_soft", name: "Soft Prism Drift", category: "Glow & Blur", ffmpeg_vf: "rgbashift=rh=-3:gh=1:bh=4,gblur=sigma=0.8" },
    // Expanded Stylized (6 more → 16 total)
    VisualEffectSpec { id: "fx_cyanotype", name: "Vintage Cyanotype", category: "Stylized", ffmpeg_vf: "hue=s=0,colorbalance=rs=-.18:gs=.06:bs=.24,eq=contrast=1.16" },
    VisualEffectSpec { id: "fx_thermal_cool", name: "Infrared Cool", category: "Stylized", ffmpeg_vf: "pseudocolor=preset=turbo" },
    VisualEffectSpec { id: "fx_edge_white", name: "Chalk Outline", category: "Stylized", ffmpeg_vf: "edgedetect=low=0.06:high=0.22:mode=wires" },
    VisualEffectSpec { id: "fx_amber_mono", name: "Amber Monitor", category: "Stylized", ffmpeg_vf: "hue=s=0,colorbalance=rs=.26:gs=.12:bs=-.28,eq=contrast=1.22" },
    VisualEffectSpec { id: "fx_matrix_green", name: "Phosphor Matrix", category: "Stylized", ffmpeg_vf: "hue=s=0,colorbalance=rs=-.20:gs=.28:bs=-.18,eq=contrast=1.26" },
    VisualEffectSpec { id: "fx_pop_noir", name: "Graphic Novel Ink", category: "Stylized", ffmpeg_vf: "hue=s=0,eq=contrast=1.95:brightness=-0.06,unsharp=5:5:1.5" },
    // Expanded Color & LUT (6 more → 16 total)
    VisualEffectSpec { id: "fx_coastal_breeze", name: "Coastal Breeze", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.04:gs=.04:bs=.12,eq=brightness=0.04:saturation=1.12" },
    VisualEffectSpec { id: "fx_alpine_crisp", name: "Alpine Crisp", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.05:gs=.02:bs=.14,eq=contrast=1.14:saturation=1.10" },
    VisualEffectSpec { id: "fx_autumn_amber", name: "Autumn Amber", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=.15:gs=.03:bs=-.12,eq=contrast=1.12:saturation=1.18" },
    VisualEffectSpec { id: "fx_tropical_lush", name: "Tropical Lush", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=-.04:gs=.14:bs=.02,eq=saturation=1.30:contrast=1.08" },
    VisualEffectSpec { id: "fx_wedding_airy", name: "Wedding Airy", category: "Color & LUT", ffmpeg_vf: "eq=brightness=0.07:contrast=0.92:saturation=0.95,colorbalance=rs=.04:gs=.02:bs=-.02" },
    VisualEffectSpec { id: "fx_skin_warmth", name: "Skin Safe Warmth", category: "Color & LUT", ffmpeg_vf: "colorbalance=rs=.06:gs=.02:bs=-.04,eq=contrast=1.04:saturation=1.05" },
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
    OutroTemplate {
        id: "outro_doc_end",
        name: "Documentary Credits",
        headline: "WRITTEN & EDITED",
        cta_text: "THANK YOU FOR WATCHING",
        duration_ms: 5500,
        accent_hex: "#D97706",
    },
    OutroTemplate {
        id: "outro_gaming_gg",
        name: "Gaming Next Match",
        headline: "GG WP!",
        cta_text: "NEXT MATCH STARTING",
        duration_ms: 4500,
        accent_hex: "#06B6D4",
    },
    OutroTemplate {
        id: "outro_wedding_thanks",
        name: "Wedding Celebration",
        headline: "THANK YOU",
        cta_text: "FOR SHARING OUR STORY",
        duration_ms: 5500,
        accent_hex: "#FBBF24",
    },
    OutroTemplate {
        id: "outro_live_replay",
        name: "Live Stream Replay",
        headline: "STREAM ENDED",
        cta_text: "FULL VOD & CLIPS BELOW",
        duration_ms: 4800,
        accent_hex: "#8B5CF6",
    },
    OutroTemplate {
        id: "outro_newsletter",
        name: "Newsletter Link CTA",
        headline: "GET WEEKLY NOTES",
        cta_text: "LINK IN DESCRIPTION",
        duration_ms: 4500,
        accent_hex: "#10B981",
    },
    OutroTemplate {
        id: "outro_shorts_part2",
        name: "Shorts Part 2 Hook",
        headline: "PART 2 IS PINNED",
        cta_text: "TAP PROFILE TO WATCH",
        duration_ms: 3500,
        accent_hex: "#FACC15",
    },
    OutroTemplate {
        id: "outro_course_next",
        name: "Course Next Lesson",
        headline: "LESSON COMPLETE",
        cta_text: "UP NEXT: MODULE 02",
        duration_ms: 4800,
        accent_hex: "#38BDF8",
    },
    OutroTemplate {
        id: "outro_sponsor_slate",
        name: "Sponsor Thank-You",
        headline: "BROUGHT TO YOU BY",
        cta_text: "OUR CREATIVE PARTNERS",
        duration_ms: 5000,
        accent_hex: "#64748B",
    },
    OutroTemplate {
        id: "outro_bts_teaser",
        name: "Behind The Scenes",
        headline: "BTS BREAKDOWN",
        cta_text: "NEW VIDEO FRIDAY",
        duration_ms: 4600,
        accent_hex: "#F97316",
    },
];

/// Complete catalog of 16 voice & EQ presets applied directly to audio/video clips.
pub const AUDIO_PRESETS_16: &[VoiceAudioPreset] = &[
    VoiceAudioPreset { id: "aud_flat", name: "Reset / Flat", subtitle: "Natural unprocessed", pitch_semitones: 0.0, volume: 1.0, voice_cleanup: false, eq_bass_db: 0.0, eq_mid_db: 0.0, eq_treble_db: 0.0, fade_in_ms: 0, fade_out_ms: 0 },
    VoiceAudioPreset { id: "aud_podcast_warm", name: "Podcast Warm", subtitle: "Rich close-mic", pitch_semitones: -0.3, volume: 1.15, voice_cleanup: true, eq_bass_db: 3.5, eq_mid_db: 1.0, eq_treble_db: 2.0, fade_in_ms: 120, fade_out_ms: 200 },
    VoiceAudioPreset { id: "aud_broadcast", name: "Studio Broadcast", subtitle: "Punchy host voice", pitch_semitones: 0.0, volume: 1.25, voice_cleanup: true, eq_bass_db: 2.5, eq_mid_db: 2.5, eq_treble_db: 3.5, fade_in_ms: 80, fade_out_ms: 150 },
    VoiceAudioPreset { id: "aud_demuddy", name: "De-Muddy Cut", subtitle: "Clean vocal clarity", pitch_semitones: 0.0, volume: 1.10, voice_cleanup: true, eq_bass_db: -4.0, eq_mid_db: 1.5, eq_treble_db: 3.0, fade_in_ms: 60, fade_out_ms: 100 },
    VoiceAudioPreset { id: "aud_deep_bass", name: "Deep Narrator", subtitle: "Trailer baritone", pitch_semitones: -3.5, volume: 1.18, voice_cleanup: true, eq_bass_db: 6.0, eq_mid_db: -1.0, eq_treble_db: 1.5, fade_in_ms: 100, fade_out_ms: 200 },
    VoiceAudioPreset { id: "aud_chipmunk", name: "Chipmunk High", subtitle: "Playful high pitch", pitch_semitones: 7.0, volume: 1.05, voice_cleanup: false, eq_bass_db: -3.0, eq_mid_db: 2.0, eq_treble_db: 4.0, fade_in_ms: 40, fade_out_ms: 60 },
    VoiceAudioPreset { id: "aud_monster", name: "Monster Deep", subtitle: "Ultra-low growl", pitch_semitones: -7.5, volume: 1.20, voice_cleanup: false, eq_bass_db: 8.0, eq_mid_db: 1.5, eq_treble_db: -4.0, fade_in_ms: 50, fade_out_ms: 120 },
    VoiceAudioPreset { id: "aud_radio", name: "Walkie Radio", subtitle: "Mid-band dispatch", pitch_semitones: 0.0, volume: 1.05, voice_cleanup: false, eq_bass_db: -10.0, eq_mid_db: 6.0, eq_treble_db: -8.0, fade_in_ms: 20, fade_out_ms: 40 },
    VoiceAudioPreset { id: "aud_telephone", name: "Telephone", subtitle: "Vintage landline", pitch_semitones: 0.0, volume: 1.02, voice_cleanup: false, eq_bass_db: -11.0, eq_mid_db: 5.5, eq_treble_db: -9.0, fade_in_ms: 20, fade_out_ms: 40 },
    VoiceAudioPreset { id: "aud_megaphone", name: "Megaphone", subtitle: "Horn projection", pitch_semitones: 0.5, volume: 1.22, voice_cleanup: false, eq_bass_db: -9.0, eq_mid_db: 8.0, eq_treble_db: 2.0, fade_in_ms: 10, fade_out_ms: 40 },
    VoiceAudioPreset { id: "aud_asmr", name: "Crisp ASMR", subtitle: "Airy intimate top", pitch_semitones: 0.0, volume: 1.15, voice_cleanup: true, eq_bass_db: -1.5, eq_mid_db: 0.5, eq_treble_db: 6.5, fade_in_ms: 200, fade_out_ms: 350 },
    VoiceAudioPreset { id: "aud_lofi_tape", name: "Lo-Fi Tape", subtitle: "Warm rolled highs", pitch_semitones: -0.6, volume: 0.96, voice_cleanup: false, eq_bass_db: 3.0, eq_mid_db: -1.0, eq_treble_db: -6.5, fade_in_ms: 250, fade_out_ms: 400 },
    VoiceAudioPreset { id: "aud_underwater", name: "Underwater", subtitle: "Submerged muffle", pitch_semitones: -1.2, volume: 0.95, voice_cleanup: false, eq_bass_db: 5.0, eq_mid_db: -6.0, eq_treble_db: -11.0, fade_in_ms: 300, fade_out_ms: 350 },
    VoiceAudioPreset { id: "aud_music_bed", name: "Music Bed", subtitle: "Soft under voice", pitch_semitones: 0.0, volume: 0.35, voice_cleanup: false, eq_bass_db: 1.0, eq_mid_db: -3.5, eq_treble_db: -1.0, fade_in_ms: 600, fade_out_ms: 900 },
    VoiceAudioPreset { id: "aud_trailer_boom", name: "Trailer Impact", subtitle: "Heavy sub punch", pitch_semitones: -2.0, volume: 1.32, voice_cleanup: false, eq_bass_db: 9.0, eq_mid_db: 0.0, eq_treble_db: 3.0, fade_in_ms: 0, fade_out_ms: 500 },
    VoiceAudioPreset { id: "aud_smooth_intro", name: "Smooth Fade In", subtitle: "Gentle 1.2s ramp", pitch_semitones: 0.0, volume: 1.0, voice_cleanup: true, eq_bass_db: 1.0, eq_mid_db: 0.5, eq_treble_db: 1.0, fade_in_ms: 1200, fade_out_ms: 1200 },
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
        ExportPreset {
            id: "preset_vertical_4k".to_string(),
            name: "Vertical 4K 60fps (2160×3840)".to_string(),
            width: 2160,
            height: 3840,
            fps: 60,
            codec: VideoCodec::Hevc,
            bitrate_kbps: 36_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_linkedin_4_5".to_string(),
            name: "LinkedIn / IG Feed (1080×1350)".to_string(),
            width: 1080,
            height: 1350,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 12_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_x_twitter".to_string(),
            name: "X / Twitter HD (1920×1080)".to_string(),
            width: 1920,
            height: 1080,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 10_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_discord_compact".to_string(),
            name: "Discord Compact (1280×720)".to_string(),
            width: 1280,
            height: 720,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 4_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_podcast_light".to_string(),
            name: "Podcast Video Light (1080p 24)".to_string(),
            width: 1920,
            height: 1080,
            fps: 24,
            codec: VideoCodec::H264,
            bitrate_kbps: 6_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_cinema_4k_24".to_string(),
            name: "Cinema 4K 24fps HEVC".to_string(),
            width: 3840,
            height: 2160,
            fps: 24,
            codec: VideoCodec::Hevc,
            bitrate_kbps: 48_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_draft_720".to_string(),
            name: "Fast Draft Preview (720p)".to_string(),
            width: 1280,
            height: 720,
            fps: 30,
            codec: VideoCodec::H264,
            bitrate_kbps: 5_000,
            is_custom: false,
        },
        ExportPreset {
            id: "preset_square_60".to_string(),
            name: "Square Social 60fps".to_string(),
            width: 1080,
            height: 1080,
            fps: 60,
            codec: VideoCodec::H264,
            bitrate_kbps: 14_000,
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
        assert_eq!(EFFECTS_60.len(), 96);

        let tr_ids: HashSet<_> = TRANSITIONS_50.iter().map(|t| t.id).collect();
        assert_eq!(tr_ids.len(), 50);
        for t in TRANSITIONS_50 {
            assert!(!t.xfade_name.is_empty());
            assert!(find_transition(Some(t.id)).is_some());
        }

        let fx_ids: HashSet<_> = EFFECTS_60.iter().map(|e| e.id).collect();
        assert_eq!(fx_ids.len(), 96);
        for e in EFFECTS_60 {
            assert!(!e.ffmpeg_vf.is_empty());
            assert!(find_effect(Some(e.id)).is_some());
        }

        assert_eq!(OUTRO_TEMPLATES.len(), 14);
        assert!(OUTRO_TEMPLATES.iter().all(|o| !o.id.is_empty()));
        assert_eq!(AUDIO_PRESETS_16.len(), 16);
        let aud_ids: HashSet<_> = AUDIO_PRESETS_16.iter().map(|a| a.id).collect();
        assert_eq!(aud_ids.len(), 16);
        assert_eq!(default_export_presets().len(), 16);
    }
}

package com.example.model

/**
 * Comprehensive built-in Studio Help Guide catalog powering the `?` question-mark
 * help button across every feature in LumaCut.
 */
enum class FeatureHelpTopic(
    val title: String,
    val category: String,
    val whatItDoes: String,
    val howToUseSteps: List<String>,
    val proTip: String
) {
    TIMELINE_TRIM(
        title = "Precision Video Timeline & Trim Handles",
        category = "Timeline",
        whatItDoes = "Lets you arrange video, photo, overlay, caption, FX, and audio tracks in time, and trim the exact start or end frame of any clip on the primary V1 track.",
        howToUseSteps = listOf(
            "Tap any clip on the primary V1 track to select it and reveal its amber left and right trim handles.",
            "Drag the left handle right or left to trim the clip's In-point; drag the right handle to trim the Out-point.",
            "Watch the live floating Trim HUD above the timeline to verify exact In/Out timecodes, clip duration, and trim delta.",
            "Use the -1f / +1f nudge buttons or 'Trim In/Out to Playhead' for frame-accurate cuts, or tap Undo anytime to revert."
        ),
        proTip = "Pinch or tap the + zoom button in the transport bar to stretch the timeline for ultra-fine 1-frame trims."
    ),
    RADIAL_MENU(
        title = "Quick Radial Action Menu",
        category = "Editor Controls",
        whatItDoes = "Gives you one-thumb radial access to the most-used clip editing actions (Split, Duplicate, Delete, Transitions, Trim, Audio FX, Visual FX, and Speed) right over the preview stage.",
        howToUseSteps = listOf(
            "Select any video, photo, overlay, or audio clip on the timeline.",
            "Tap the floating amber Radial Menu button in the bottom-right corner of the preview monitor.",
            "Tap any tool around the circular wheel to apply it immediately or jump straight into its inspector.",
            "Tap the center X button or anywhere outside the wheel to close the overlay."
        ),
        proTip = "Use Split in the radial menu right after scrubbing the playhead to create an instant cut point for a transition."
    ),
    TRANSITIONS(
        title = "Transition Picker (50 Effects)",
        category = "Transitions",
        whatItDoes = "Blends smoothly between two adjacent clips on the primary track using Cross-Dissolve, Wipes, Slides, Zooms, 3D Spins, Glitch RGB, Light Leaks, and Geometric Shapes.",
        howToUseSteps = listOf(
            "Place at least two clips on the V1 track (or split one clip into two parts).",
            "Tap the diamond node between two clips—or tap Transition in the Radial Menu or bottom rail—to open the Transition Picker Modal.",
            "Browse categories or search from 50 transitions and watch the live animated dual-clip preview loop.",
            "Adjust the duration slider (0.2s–2.0s), then tap Apply to Cut or Apply to All Cuts."
        ),
        proTip = "Need even more cinematic effects? Tap 'Add-Ons' inside the Transition Picker to download extra 3D Spin, Light Leak, and Glitch transition packs."
    ),
    ADDON_STORE(
        title = "Studio Add-On Packs Store",
        category = "Add-Ons",
        whatItDoes = "Lets you download and install extra creative packs—Text Style presets, Transition packs, Cinema Filter LUT packs, and Audio Mastering Extensions—for 100% offline use.",
        howToUseSteps = listOf(
            "Open the Add-Ons Store from the top bar, bottom tool rail, Transition Picker, Filters, Text Styles, or Audio Mixer.",
            "Filter packs by All, Text Styles, Transitions, Filters, or Audio Extensions.",
            "Tap Download on any pack to install it immediately with live progress feedback.",
            "Installed items automatically unlock inside their matching editor panels and can be removed anytime."
        ),
        proTip = "All installed add-on packs stay saved on your device and work completely offline during editing and 4K export."
    ),
    AUDIO_MIXER(
        title = "Fairlight Audio Mixer & Voiceover",
        category = "Audio",
        whatItDoes = "Controls clip volume, smooth Fade In/Out ramps, 3-Band EQ (Low/Mid/High), Voice Isolation, Broadband Denoise, Noise Gate, Auto-Ducking, live mic voiceover recording, and offline SFX.",
        howToUseSteps = listOf(
            "Select a video clip with sound or an audio track on A1/A2, then open Audio.",
            "Drag Volume, Fade In, and Fade Out sliders to shape audio levels cleanly.",
            "Enable Voice Isolation or raise Denoise to clean up room hiss and background rumble.",
            "Tap Voiceover to record live narration onto a new track, or tap + Add on any Cinema SFX card."
        ),
        proTip = "Turn on 'Auto-Duck Under Voice' on your background music track so music automatically dips whenever narration plays."
    ),
    AUDIO_EXTENSIONS(
        title = "Audio Extensions & Mastering Plugins",
        category = "Audio",
        whatItDoes = "Adds studio-grade DSP audio plugins—Vocal Compressor, De-Esser, Bass Exciter, Stereo Widener, Cathedral/Room Reverb, Slapback Delay, Lo-Fi Vinyl, and Podcast Mastering—directly into your mix and MP4 export.",
        howToUseSteps = listOf(
            "Open the Audio Mixer inspector and scroll to the Audio Extensions section.",
            "Tap any built-in or downloaded Audio Extension chip to activate its DSP chain on the selected clip.",
            "Fine-tune Extension Intensity, Bass Boost, Compressor, Reverb Mix, and Stereo Width sliders.",
            "Tap 'Get More Audio Packs' to download extra Mastering, Spatial Reverb, and Podcast Pro extensions."
        ),
        proTip = "Pair 'Podcast Pro' or 'Vocal Compressor' with a subtle +2 dB High EQ boost for crisp, broadcast-ready dialogue."
    ),
    UNDO_REDO(
        title = "Global Command Manager, History & Checkpoints",
        category = "Workflow",
        whatItDoes = "Routes every timeline edit through a persistent Global Command Manager with cross-session Undo/Redo, grouped multi-step transactions, and named Checkpoints that stay saved even after restarting the app.",
        howToUseSteps = listOf(
            "Tap Undo or Redo in the top bar anytime—even after closing and reopening a project.",
            "Tap the History icon to browse the full Actions log (including grouped batch edits) and tap any step to jump straight to it.",
            "Switch to the Checkpoints tab and tap + Save Checkpoint to bookmark milestones like 'Rough Cut' or 'Before Grade'.",
            "Tap Restore on any checkpoint to load it safely—restoring a checkpoint can itself be undone in one tap."
        ),
        proTip = "Save a checkpoint before running major Smart AI jump-cuts or color experiments so you can compare versions effortlessly."
    ),
    MUTE_ALL_VIDEOS(
        title = "Mute All Imported Videos",
        category = "Audio",
        whatItDoes = "Silences original audio across all existing video clips (primary V1 clips and V2 video overlays) AND automatically mutes every newly imported video while enabled—while keeping your music, voiceovers, AI TTS, and SFX tracks playing cleanly.",
        howToUseSteps = listOf(
            "Tap the 'Mute Videos' pill in the timeline transport bar or inside the Audio Mixer inspector.",
            "All imported video clips immediately mute and display a muted indicator, while music and voiceover tracks remain audible.",
            "Import additional clips from Gallery, Pro Camera, or YouTube—they arrive automatically muted while the toggle is active.",
            "Tap 'Videos Muted' again (or tap Undo) anytime to restore each video clip's previous audio state."
        ),
        proTip = "You can also enable 'Auto-Mute Imported Videos by Default' in Studio Settings so every new project starts with camera audio silenced."
    ),
    EXPORT_RENDER(
        title = "Export MP4 Configuration & Render Queue",
        category = "Export",
        whatItDoes = "Renders your finished timeline locally on-device into an MP4 file with zero watermarks, supporting 720p/1080p/4K resolution, 24/30/60fps, H.264/HEVC/AV1 codecs, 10-bit HDR, and custom bitrate.",
        howToUseSteps = listOf(
            "Tap the amber Export button in the top-right corner of the editor.",
            "Choose your Resolution (720p, 1080p, or 4K), Frame Rate (24, 30, or 60 fps), Codec, and Bitrate (4–60 Mbps).",
            "Check the Estimated MP4 Size preview at the bottom.",
            "Tap 'Render MP4 Now' for immediate export or 'Add to Background Render Queue' to keep editing while rendering."
        ),
        proTip = "Use 1080p at 30/60fps and 16 Mbps H.264 for fast social uploads, or 4K 60fps HEVC at 35+ Mbps for YouTube cinema masters."
    ),
    FILTERS(
        title = "Cinema Filters & Add-On LUT Packs",
        category = "Color",
        whatItDoes = "Applies one-tap cinema color looks (Noir, Teal & Amber, Film Fade, Vintage, Golden, plus downloadable 35mm Film Stock, Cyberpunk Neon, and Travel LUT packs) with adjustable intensity.",
        howToUseSteps = listOf(
            "Select a video or photo clip on the timeline and open Filters.",
            "Tap any filter swatch to preview the look immediately on the monitor.",
            "Slide Intensity from 0% to 100% to dial in the exact strength.",
            "Tap 'Apply All' to match the filter across every clip, or tap 'Add-Ons' to unlock more LUT packs."
        ),
        proTip = "Combine a subtle 40% Cinema Filter with custom Color Wheels in Adjust for a signature film grade."
    ),
    COLOR_GRADING(
        title = "Color Grading Wheels, Curves & .cube LUTs",
        category = "Color",
        whatItDoes = "Provides DaVinci-style primary sliders (Exposure, Contrast, Saturation, Temp, Tint, Highlights, Shadows), Lift/Gamma/Gain color wheels, 5-point RGB tone curves, film grain, halation, and .cube 3D LUT import.",
        howToUseSteps = listOf(
            "Open Adjust while a clip is selected.",
            "Switch between Primaries, Wheels, Curve, and LUT tabs.",
            "Drag any wheel puck to tint shadows (Lift), midtones (Gamma), or highlights (Gain).",
            "Enable Video Scopes to monitor luminance and RGB balance accurately."
        ),
        proTip = "Import any standard .cube 3D LUT file from your device storage and blend its strength with the LUT Intensity slider."
    ),
    TEXT_TITLES(
        title = "Text Styles, Custom Fonts & Motion",
        category = "Titles",
        whatItDoes = "Adds customizable title overlays with stroke, shadow, background pills, bundled + custom .ttf/.otf fonts, kinetic text motion presets, and downloadable Text Style Add-On templates.",
        howToUseSteps = listOf(
            "Tap Text in the tool rail to drop a new title layer at the playhead.",
            "Type your headline, pick a one-tap Text Style preset (or download more from Add-Ons), and customize font and colors.",
            "Switch to the Motion Presets sub-tab to add Typewriter, Bounce Pop, Slide Up, or Cinema Spread animations.",
            "Drag, pinch, or rotate the title directly on the video preview stage."
        ),
        proTip = "Use the Z-layer arrows in the Text header to move a title behind or in front of PNG/video overlays."
    ),
    AUTO_CAPTIONS(
        title = "Auto Captions, 46+ Languages & Phonetic English",
        category = "Captions",
        whatItDoes = "Generates synced karaoke subtitles from your video or mic using Cloud Gemini AI, Personal AI keys, or Offline Speech Models, with translation across 46+ languages and Phonetic English spelling.",
        howToUseSteps = listOf(
            "Open Auto CC and choose the spoken Audio language (or leave on Auto).",
            "Pick an Output mode: Original script, Translate (choose any of 46+ target languages), or English Phonetic (English letters pronouncing the exact spoken words).",
            "Tap AI Transcribe, Offline AI, or Offline Mic to generate timed captions on the CC track.",
            "Already have captions? Switch Output mode and tap Convert/Translate Existing Captions in one tap."
        ),
        proTip = "Phonetic English works even 100% offline for Telugu, Hindi, Tamil, Kannada, Malayalam, and Bengali scripts."
    ),
    VISUAL_FX(
        title = "Visual FX (Magnifier, Mosaic & Blur)",
        category = "Effects",
        whatItDoes = "Places movable, resizable Magnifier lens, Mosaic pixelation, or Gaussian Blur regions anywhere on screen—or across the full frame—to highlight details or censor sensitive areas.",
        howToUseSteps = listOf(
            "Open FX and choose Magnifier, Mosaic, or Blur to add an FX layer on the timeline.",
            "Drag the region directly on the preview monitor to position it over a face, license plate, or detail.",
            "Adjust Intensity, Magnification, Shape (Circle/Rectangle), Feather, or toggle Full Frame mode."
        ),
        proTip = "Trim the FX bar on the timeline so blur or magnification appears only during the exact seconds it is needed."
    ),
    AI_CUTOUT(
        title = "AI Subject Cutout & Background Removal",
        category = "Effects",
        whatItDoes = "Uses on-device ML Kit segmentation to isolate a person from their background and replace the backdrop with transparency, a solid color, Gaussian blur, or a custom image.",
        howToUseSteps = listOf(
            "Select a video or overlay clip and open Cutout.",
            "Toggle AI Cutout ON to run on-device person segmentation.",
            "Adjust Confidence Threshold and Edge Feather to refine hair and shoulder edges.",
            "Pick Transparent, Solid Color, Blur, or Custom Image as your new background."
        ),
        proTip = "Good front lighting and contrast between subject and wall produce the cleanest real-time cutout edges."
    ),
    MASK_TRANSFORM(
        title = "Shape Masks & Freehand Pen",
        category = "Effects",
        whatItDoes = "Reveals or hides parts of a clip or overlay using Rectangle, Circle, Linear Split, or custom Bezier Pen masks with feathering, inversion, and mask keyframes.",
        howToUseSteps = listOf(
            "Open Mask on any selected video or overlay layer.",
            "Choose a shape (Rectangle, Circle, Linear Split, or Pen) and adjust width, height, rotation, and feather.",
            "Toggle Invert to punch a hole instead of keeping the inside.",
            "Add mask keyframes at different timestamps to animate split-screen reveals."
        ),
        proTip = "Use a feathered Linear Split mask on two stacked clips to build seamless clone or before/after comparison shots."
    ),
    TRANSFORM_CROP(
        title = "Crop, Rotate, Mirror, Flip & Zoom",
        category = "Transform",
        whatItDoes = "Crops framing with aspect presets, rotates, mirrors horizontally/vertically, fills full frame, adjusts opacity, and creates smooth Ken Burns pan-and-zoom motion.",
        howToUseSteps = listOf(
            "Select a clip and open Transform / Crop.",
            "Use Crop presets (Free, 16:9, 9:16, 1:1, 4:3) or edge sliders to reframe your shot.",
            "Tap Mirror H, Flip V, Rotate 90°, or Full Frame Fill for instant orientation fixes.",
            "Enable Pan & Zoom to smoothly animate from a Start crop to an End crop across the clip."
        ),
        proTip = "Enable Pan & Zoom on still photos to give documentaries and slideshows smooth cinematic movement."
    ),
    KEYFRAMES(
        title = "Keyframe Motion & Easing Curves",
        category = "Animation",
        whatItDoes = "Animates position (X/Y), scale, rotation, and opacity smoothly over time using Linear, Ease In, Ease Out, Ease In-Out, Spring, or Hold interpolation curves.",
        howToUseSteps = listOf(
            "Scrub the playhead to where your animation should begin and open Keyframes.",
            "Tap the diamond + Keyframe button to record your starting position, scale, rotation, or opacity.",
            "Scrub forward in time, adjust the transform sliders, and choose an easing curve (such as Spring or Ease In-Out).",
            "Play back to watch smooth interpolated motion between every diamond marker on the clip."
        ),
        proTip = "Use Quick Motion Presets inside the Keyframe panel for instant one-tap Ken Burns zoom, slide-in, or fade reveals."
    ),
    SPEED_RAMP(
        title = "Speed, Pitch & Freeze Frame",
        category = "Timing",
        whatItDoes = "Changes clip speed from 0.25x slow-motion up to 4.0x timelapse, shifts audio pitch by semitones, applies dynamic speed ramps, or inserts dramatic freeze frames.",
        howToUseSteps = listOf(
            "Select a video clip on V1 and open Speed.",
            "Slide Speed between 0.25x and 4.0x or pick a speed ramp preset (Hero Slow-Mo, Montage, Bullet Time).",
            "Toggle Preserve Pitch to keep voices natural while speeding up or slowing down.",
            "Tap Freeze Frame to hold the exact playhead frame as a crisp 2-second still cut."
        ),
        proTip = "Shoot at 60fps when possible so 0.5x slow-motion stays silky smooth."
    ),
    CHROMA_KEY(
        title = "Green / Blue Screen Chroma Key",
        category = "Effects",
        whatItDoes = "Keys out green, blue, cyan, magenta, or any eyedropper-sampled color on a video overlay so you can composite subjects cleanly over your main footage.",
        howToUseSteps = listOf(
            "Import a green-screen video onto an overlay layer (V2) and select it.",
            "Open Chroma Key and toggle it ON.",
            "Pick Green/Blue preset or tap Eyedropper to sample the exact backdrop color directly from the preview.",
            "Tune Similarity, Smoothness, and Spill Suppression to eliminate colored fringe."
        ),
        proTip = "Raise Spill Suppression slightly after setting Similarity to remove green bounce light from hair and clothing edges."
    ),
    VOICE_CLONE_TTS(
        title = "AI Voice & Online Voice Cloning",
        category = "Audio",
        whatItDoes = "Converts typed scripts into natural voiceover tracks directly on your timeline using either 100% offline Android TTS or online AI voice cloning APIs (ElevenLabs, OpenAI TTS, Cartesia, or Custom HTTPS).",
        howToUseSteps = listOf(
            "Open AI Voice from the tool rail or Captions panel.",
            "Use the On-Device Offline tab for instant offline narration with pitch, speed, and language controls.",
            "Switch to the Online Voice Clone tab to save your API key, clone a voice from an active timeline clip or audio sample, and synthesize new lines directly onto track A1."
        ),
        proTip = "A clean 15–30 second speech sample with minimal background music yields the highest-fidelity voice clones."
    ),
    CANVAS_ASPECT(
        title = "Canvas Ratio, Backdrop & Safe Zones",
        category = "Project",
        whatItDoes = "Switches project framing between 9:16 (Reels/Shorts), 16:9 (YouTube), and 1:1 (Square), sets solid/blur/gradient backdrops, and toggles platform Safe Zone guides.",
        howToUseSteps = listOf(
            "Tap the aspect ratio pill (e.g., 16:9 or 9:16) in the top bar or open Canvas.",
            "Pick your target ratio and backdrop style (Obsidian, Blurred Video, or Cinema Gradient).",
            "Enable TikTok, Reels, Shorts, or YouTube Safe Zone overlays to ensure text and faces stay outside platform UI buttons."
        ),
        proTip = "Always check the YouTube or Reels Safe Zone overlay before finalizing caption vertical placement."
    ),
    LOWER_THIRDS(
        title = "Lower Thirds & Title Templates",
        category = "Titles",
        whatItDoes = "Inserts ready-made broadcast lower thirds, speaker nameplates, chapter cards, and social handle callouts directly onto your timeline.",
        howToUseSteps = listOf(
            "Open Templates from the tool rail.",
            "Browse broadcast, social, and documentary title templates and tap one to insert it at the playhead.",
            "Edit the headline or subtitle in the Text inspector to match your speaker or topic."
        ),
        proTip = "Reuse the same lower-third template across clips to keep your channel branding consistent."
    ),
    PRO_CAMERA(
        title = "Pro Cinema Camera",
        category = "Capture",
        whatItDoes = "Captures video directly inside LumaCut with live filter LUT preview and inserts the recorded clip straight onto your editing timeline.",
        howToUseSteps = listOf(
            "Tap the Camera icon in the editor top bar.",
            "Grant camera and microphone permissions if prompted, select a live LUT look, and tap Record.",
            "Stop recording to automatically drop the new take into your timeline."
        ),
        proTip = "Use the live LUT preview while filming to judge lighting and contrast before editing."
    ),
    YOUTUBE_STUDIO(
        title = "YouTube Import & Upload Studio",
        category = "Share",
        whatItDoes = "Connects to YouTube so you can pull public video links/content into your project workflow or upload your rendered MP4 directly.",
        howToUseSteps = listOf(
            "Tap the YouTube icon in the top bar (or 'Upload to YouTube' after exporting an MP4).",
            "Follow the guided sign-in / import / upload tabs to link content or publish your finished render."
        ),
        proTip = "Export in 16:9 1080p or 4K at 30/60fps for crisp YouTube playback."
    ),
    SETTINGS_LANGUAGES(
        title = "Language Management & Speech Diagnostics",
        category = "Settings",
        whatItDoes = "Manages offline speech language pack toggles with download progress, inspects Google Speech Services & Telugu pack registration, and stores encrypted Online Voice Clone API keys.",
        howToUseSteps = listOf(
            "Open Settings from the gear icon on the Project Hub or Editor top bar.",
            "Check the Google Speech Services Diagnostics card for device readiness and Telugu pack status.",
            "Toggle switches in Language Management to download or disable offline speech languages.",
            "Scroll down to configure and verify Online AI Voice Clone keys."
        ),
        proTip = "If an OEM device marks a language as Online-Only, LumaCut automatically falls back to live Google Speech Services or Cloud Gemini AI."
    ),
    SMART_EDIT_TOOLS(
        title = "Smart Editing & Automation Suite",
        category = "Smart AI",
        whatItDoes = "Includes Auto Silence Remover (Jump-Cut AI), Object & Face Motion Tracking, Auto-Reframe (16:9 → 9:16), Auto-Beat Sync Editing, Clip Reverse, Compound Clips, Split-Screen Reaction Layouts, and Color Match.",
        howToUseSteps = listOf(
            "Open Smart Tools from the editor tool rail.",
            "Choose Jump-Cut Silence Remover to detect and trim silent pauses automatically, or Beat Sync to align clip cuts to music beats.",
            "Use Auto-Reframe 9:16 to smoothly pan wide footage into vertical Reels/Shorts, or Motion Track to pin overlays/blur onto moving subjects.",
            "Toggle Clip Reverse, group multiple clips into a Compound Clip, apply Split-Screen layouts, or Auto-Match colors from another clip."
        ),
        proTip = "Every smart automation edit pushes a single clean checkpoint to Undo History so you can experiment freely."
    ),
    FILTER_GALLERY(
        title = "Real-Time Visual Filter Gallery",
        category = "Color",
        whatItDoes = "Extracts your exact current video or photo frame at the playhead and renders live thumbnail previews of every color grading preset before you pick one.",
        howToUseSteps = listOf(
            "Open Filters and tap 'Gallery' to launch the real-time Visual Filter Gallery.",
            "Switch category tabs (All, Cinema, Film Stock, Neon, Travel) and compare live previews rendered on your actual playhead frame.",
            "Press and hold the Compare button to inspect Original vs. Graded, adjust Intensity, and tap Apply."
        ),
        proTip = "Use the Before/After split slider directly on the preview monitor to verify skin tones and shadow contrast."
    ),
    THUMBNAIL_DESIGNER(
        title = "YouTube & Reels Thumbnail Designer",
        category = "Creators",
        whatItDoes = "Captures any frame from your timeline, overlays bold headline & subtitle typography, outline glow, accent badge, and color filter, and exports a crisp PNG cover image to your gallery.",
        howToUseSteps = listOf(
            "Scrub the playhead to the exact heroic frame you want as your cover.",
            "Open Thumbnail Studio from the top bar or tool rail.",
            "Choose 16:9 YouTube (1280×720) or 9:16 Reels (1080×1920), enter headline text, pick glow/badge styles, and tap Export PNG Thumbnail."
        ),
        proTip = "Keep thumbnail headlines to 2–4 punchy words with high-contrast amber or white outline glow for maximum click-through rate."
    ),
    DOODLE_CALLOUTS(
        title = "Doodle & Callout Drawing Layer",
        category = "Creators",
        whatItDoes = "Lets you draw freehand Pen strokes, translucent Highlighter marks, Arrows, Circles, and Boxes directly over your video preview for tutorials, sports breakdowns, and reviews.",
        howToUseSteps = listOf(
            "Open Doodle from the tool rail to activate interactive drawing directly on the video preview stage.",
            "Pick a tool (Pen, Highlighter, Arrow, Circle, or Box), color swatch, stroke width, and visible duration.",
            "Draw directly with your finger on the preview monitor; use Undo Stroke or Clear anytime."
        ),
        proTip = "Use the Arrow tool in amber or crimson to point out UI buttons or details during screen-recording tutorials."
    ),
    CHAPTER_MARKERS(
        title = "Timeline Chapter Markers & YouTube Timestamps",
        category = "Workflow",
        whatItDoes = "Drops colored chapter flags onto the timeline ruler to organize scenes and automatically generates copy-ready YouTube description chapters (e.g., 00:00 Intro, 01:24 Demo).",
        howToUseSteps = listOf(
            "Scrub to a scene start and open Chapters from the timeline ruler or top bar.",
            "Type a chapter label, pick a flag color, and tap Add Marker at Playhead.",
            "Tap any chapter row or ruler flag to jump straight to that timestamp, or tap Copy YouTube Chapters to paste into YouTube Studio."
        ),
        proTip = "Start your first chapter at 00:00 (e.g. '00:00 Intro') so YouTube automatically activates timeline scrub chapters."
    ),
    BRAND_KIT(
        title = "Creator Brand Kit",
        category = "Creators",
        whatItDoes = "Saves your channel name, logo image, primary & accent colors, default typography, watermark corner/opacity, and reusable Intro/Outro cards for 1-tap insertion in any project.",
        howToUseSteps = listOf(
            "Open Brand Kit from the top bar or tool rail.",
            "Pick your channel logo from Photos, set brand colors, font, and intro/outro copy, then tap Save Brand Kit.",
            "Tap 'Apply Watermark', 'Insert Intro Card', or 'Insert Outro Card' to drop branded assets straight onto your timeline."
        ),
        proTip = "Set watermark opacity around 55% in the bottom-right corner so your brand stays visible without distracting viewers."
    );

    val purpose: String
        get() = whatItDoes

    val howToSteps: List<String>
        get() = howToUseSteps

    companion object {
        val allTopics: List<FeatureHelpTopic> = entries.toList()
    }
}

package com.lumacut.shared

/**
 * The 7 canonical post-production workspaces shared across Desktop and Android UIs.
 * Switching between pages mutates view state only and never re-initializes the playback
 * or media analysis engine.
 */
enum class SharedWorkspacePage(
    val label: String,
    val subtitle: String,
    val shortcutHint: String
) {
    MEDIA("Media", "Media Pool, Metadata & Local FFmpeg Analysis", "Shift+2"),
    CUT("Cut", "High-Speed Dual-Timeline Assembly & Smart Cuts", "Shift+3"),
    EDIT("Edit", "Multi-Track Non-Linear Editor & Inspector", "Shift+4"),
    FUSION("Fusion", "Node-Based Visual Effects & Motion Compositing", "Shift+5"),
    COLOR("Color", "Primary Grading, Curves, LUTs & Live Scopes", "Shift+6"),
    FAIRLIGHT("Fairlight", "Audio Mixer Console, EQ, Dynamics & Waveforms", "Shift+7"),
    DELIVER("Deliver", "Encoding Presets, Codec Control & Render Queue", "Shift+8");

    companion object {
        val ordered: List<SharedWorkspacePage> = entries
    }
}

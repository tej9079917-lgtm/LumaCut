#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod ai_assistant;
mod app;
mod catalog;
mod editor_state;
mod ffmpeg_engine;
mod models;
mod offline_models;
mod subtitles;
mod theme;
mod thumbnails;
mod ui_audio_deliver;
mod ui_edit_panels;
mod ui_media_cut;
mod ui_outro_builder;
mod ui_panels;
mod ui_timeline;
mod ui_vfx_color;
mod ui_welcome;

use eframe::egui;
use std::sync::Arc;

fn load_app_icon() -> Arc<egui::IconData> {
    const ICON_RGBA: &[u8] = include_bytes!("../assets/lumacut_icon_64.rgba");
    Arc::new(egui::IconData {
        rgba: ICON_RGBA.to_vec(),
        width: 64,
        height: 64,
    })
}

fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        renderer: eframe::Renderer::Glow,
        viewport: egui::ViewportBuilder::default()
            .with_title("LumaCut Studio — Native Rust Windows Pro NLE")
            .with_icon(load_app_icon())
            .with_inner_size([1480.0, 880.0])
            .with_min_inner_size([1024.0, 640.0]),
        ..Default::default()
    };

    eframe::run_native(
        "LumaCut Studio",
        options,
        Box::new(|cc| Ok(Box::new(app::LumaCutApp::new(cc)))),
    )
}

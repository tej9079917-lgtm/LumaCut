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

fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        renderer: eframe::Renderer::Glow,
        viewport: egui::ViewportBuilder::default()
            .with_title("LumaCut Studio — Native Rust Windows Pro NLE")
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

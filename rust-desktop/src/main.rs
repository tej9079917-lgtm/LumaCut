#![cfg_attr(not(debug_assertions), windows_subsystem = "windows")]

mod app;
mod catalog;
mod editor_state;
mod ffmpeg_engine;
mod models;
mod mpv_engine;
mod theme;
mod ui_panels;
mod ui_timeline;

use eframe::egui;

fn main() -> eframe::Result<()> {
    let options = eframe::NativeOptions {
        renderer: eframe::Renderer::Glow,
        viewport: egui::ViewportBuilder::default()
            .with_title("LumaCut Studio — Native Rust Windows Video Editor")
            .with_inner_size([1440.0, 860.0])
            .with_min_inner_size([1024.0, 640.0]),
        ..Default::default()
    };

    eframe::run_native(
        "LumaCut Studio",
        options,
        Box::new(|cc| Ok(Box::new(app::LumaCutApp::new(cc)))),
    )
}

use crate::editor_state::{LumaCutState, SettingsTab};
use crate::ffmpeg_engine::FfmpegService;
use crate::models::{AspectRatio, RecentProjectEntry};
use crate::theme::{
    BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME, ELEVATED_CTRL, GRAPHITE_CANVAS, ON_LIME,
    PANEL_SURFACE, PRO_CRIMSON, SILVER_MUTED, SLATE_DIM, TRACK_OVERLAY_CYAN, TRACK_VFX_VIOLET,
};
use crate::ui_panels::tab_chip;
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use std::path::PathBuf;
use std::time::{SystemTime, UNIX_EPOCH};

/// Full-screen modern "Welcome back" Project Hub inspired by Screenshot 2.
pub fn render_welcome_hub_screen(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    ffmpeg: &FfmpegService,
) {
    let hub_bg = Color32::from_rgb(0x0B, 0x0C, 0x0F);

    egui::CentralPanel::default()
        .frame(egui::Frame::new().fill(hub_bg).inner_margin(egui::Margin::same(0)))
        .show(ctx, |ui| {
            // Subtle top utility strip (Continue to Editor, Settings, Shortcuts)
            egui::Frame::new()
                .fill(Color32::from_rgb(0x0D, 0x0E, 0x12))
                .inner_margin(egui::Margin::symmetric(28, 10))
                .show(ui, |ui| {
                    ui.horizontal(|ui| {
                        ui.label(
                            RichText::new("◆ LumaCut Studio")
                                .strong()
                                .color(CHALK_WHITE)
                                .size(13.0),
                        );
                        ui.label(
                            RichText::new("v7 • Pro NLE")
                                .color(Color32::from_rgb(0xD4, 0xF5, 0x8C))
                                .size(11.0),
                        );
                        ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                            if ui
                                .add(
                                    egui::Button::new(
                                        RichText::new("⚙ Settings & AI")
                                            .color(CHALK_WHITE)
                                            .size(11.5),
                                    )
                                    .fill(Color32::from_rgb(0x19, 0x1B, 0x20))
                                    .corner_radius(CornerRadius::same(8)),
                                )
                                .clicked()
                            {
                                state.show_settings_modal = true;
                            }
                            if ui
                                .add(
                                    egui::Button::new(
                                        RichText::new("Continue Current Workspace →")
                                            .color(SILVER_MUTED)
                                            .size(11.5),
                                    )
                                    .fill(Color32::TRANSPARENT),
                                )
                                .clicked()
                            {
                                state.show_welcome_hub = false;
                            }
                        });
                    });
                });

            egui::ScrollArea::vertical()
                .id_salt("welcome_hub_scroll")
                .show(ui, |ui| {
                    let avail_w = ui.available_width();
                    let content_w = avail_w.min(1180.0);
                    let side_margin = ((avail_w - content_w) * 0.5).max(28.0);

                    ui.add_space(26.0);
                    ui.horizontal(|ui| {
                        ui.add_space(side_margin);
                        ui.vertical(|ui| {
                            ui.set_width((content_w - 16.0).max(600.0));

                            // Editorial two-tone "Welcome back" title matching Screenshot 2
                            ui.horizontal(|ui| {
                                ui.spacing_mut().item_spacing.x = 0.0;
                                ui.label(
                                    RichText::new("Welcome")
                                        .size(46.0)
                                        .strong()
                                        .color(CHALK_WHITE),
                                );
                                ui.label(
                                    RichText::new(" back")
                                        .size(46.0)
                                        .strong()
                                        .color(Color32::from_rgb(0xD6, 0xF4, 0x8E)),
                                );
                            });
                            ui.add_space(6.0);
                            ui.label(
                                RichText::new("Pick up where you left off, or start something new.")
                                    .size(13.5)
                                    .color(SILVER_MUTED),
                            );
                            ui.add_space(24.0);

                            // Main 2-column split: Left workspace actions + recents (~67%), Right promo + community (~31%)
                            let total_w = ui.available_width();
                            let right_w = (total_w * 0.30).clamp(250.0, 325.0);
                            let left_w = (total_w - right_w - 28.0).max(400.0);

                            ui.horizontal_top(|ui| {
                                // LEFT COLUMN: Action cards + Recent projects grid
                                ui.vertical(|ui| {
                                    ui.set_width(left_w);

                                    // Action Cards Row: Bright White "New project" + Dark "Open project"
                                    let card_gap = 14.0;
                                    let action_card_w = ((left_w - card_gap) * 0.5).max(185.0);
                                    let action_card_h = 84.0;

                                    ui.horizontal(|ui| {
                                        // Card 1: Bright White "New project"
                                        let (new_rect, new_resp) = ui.allocate_exact_size(
                                            Vec2::new(action_card_w, action_card_h),
                                            egui::Sense::click(),
                                        );
                                        let p = ui.painter_at(new_rect);
                                        let bg = if new_resp.hovered() {
                                            Color32::from_rgb(0xFF, 0xFF, 0xFF)
                                        } else {
                                            Color32::from_rgb(0xF3, 0xF4, 0xF6)
                                        };
                                        p.rect(
                                            new_rect,
                                            CornerRadius::same(16),
                                            bg,
                                            Stroke::new(
                                                1.5_f32,
                                                if state.welcome_new_project_open {
                                                    ELECTRIC_LIME
                                                } else {
                                                    Color32::from_rgb(0xE0, 0xE2, 0xE8)
                                                },
                                            ),
                                            StrokeKind::Inside,
                                        );
                                        let circle_c =
                                            Pos2::new(new_rect.left() + 34.0, new_rect.center().y);
                                        p.circle_filled(
                                            circle_c,
                                            17.0,
                                            Color32::from_rgb(0xE3, 0xE5, 0xEA),
                                        );
                                        p.text(
                                            circle_c,
                                            Align2::CENTER_CENTER,
                                            "+",
                                            FontId::proportional(20.0),
                                            Color32::from_rgb(0x11, 0x12, 0x15),
                                        );
                                        p.text(
                                            Pos2::new(new_rect.left() + 64.0, new_rect.center().y - 9.0),
                                            Align2::LEFT_CENTER,
                                            "New project",
                                            FontId::proportional(14.0),
                                            Color32::from_rgb(0x11, 0x12, 0x15),
                                        );
                                        p.text(
                                            Pos2::new(new_rect.left() + 64.0, new_rect.center().y + 11.0),
                                            Align2::LEFT_CENTER,
                                            "Pick a shape and a frame rate",
                                            FontId::proportional(11.0),
                                            Color32::from_rgb(0x5B, 0x60, 0x6A),
                                        );
                                        if new_resp.clicked() {
                                            state.welcome_new_project_open =
                                                !state.welcome_new_project_open;
                                        }

                                        ui.add_space(card_gap);

                                        // Card 2: Dark Elevated "Open project"
                                        let (open_rect, open_resp) = ui.allocate_exact_size(
                                            Vec2::new(action_card_w, action_card_h),
                                            egui::Sense::click(),
                                        );
                                        let p2 = ui.painter_at(open_rect);
                                        let bg2 = if open_resp.hovered() {
                                            Color32::from_rgb(0x1B, 0x1D, 0x22)
                                        } else {
                                            Color32::from_rgb(0x13, 0x15, 0x19)
                                        };
                                        p2.rect(
                                            open_rect,
                                            CornerRadius::same(16),
                                            bg2,
                                            Stroke::new(
                                                1.0_f32,
                                                if open_resp.hovered() {
                                                    Color32::from_rgb(0x3A, 0x3E, 0x48)
                                                } else {
                                                    Color32::from_rgb(0x22, 0x25, 0x2C)
                                                },
                                            ),
                                            StrokeKind::Inside,
                                        );
                                        let circle2 = Pos2::new(
                                            open_rect.left() + 34.0,
                                            open_rect.center().y,
                                        );
                                        p2.circle_filled(
                                            circle2,
                                            17.0,
                                            Color32::from_rgb(0x23, 0x26, 0x2D),
                                        );
                                        p2.text(
                                            circle2,
                                            Align2::CENTER_CENTER,
                                            "📁",
                                            FontId::proportional(14.0),
                                            CHALK_WHITE,
                                        );
                                        p2.text(
                                            Pos2::new(
                                                open_rect.left() + 64.0,
                                                open_rect.center().y - 9.0,
                                            ),
                                            Align2::LEFT_CENTER,
                                            "Open project",
                                            FontId::proportional(14.0),
                                            CHALK_WHITE,
                                        );
                                        p2.text(
                                            Pos2::new(
                                                open_rect.left() + 64.0,
                                                open_rect.center().y + 11.0,
                                            ),
                                            Align2::LEFT_CENTER,
                                            "A project file from this machine",
                                            FontId::proportional(11.0),
                                            SLATE_DIM,
                                        );
                                        if open_resp.clicked() {
                                            if let Some(p) = rfd::FileDialog::new()
                                                .add_filter("LumaCut Project", &["json", "lumacut"])
                                                .pick_file()
                                            {
                                                state.open_project_file(p);
                                            }
                                        }
                                    });

                                    // Inline New Project Configuration Drawer
                                    if state.welcome_new_project_open {
                                        ui.add_space(12.0);
                                        egui::Frame::new()
                                            .fill(Color32::from_rgb(0x14, 0x16, 0x1B))
                                            .stroke(Stroke::new(1.0_f32, Color32::from_rgb(0x2A, 0x2E, 0x38)))
                                            .corner_radius(CornerRadius::same(14))
                                            .inner_margin(egui::Margin::same(14))
                                            .show(ui, |ui| {
                                                ui.horizontal_wrapped(|ui| {
                                                    ui.label(
                                                        RichText::new("Project Name:")
                                                            .color(SILVER_MUTED)
                                                            .size(11.5),
                                                    );
                                                    ui.add(
                                                        egui::TextEdit::singleline(
                                                            &mut state.welcome_new_title,
                                                        )
                                                        .desired_width(210.0)
                                                        .hint_text("My Cinema Edit"),
                                                    );
                                                    ui.add_space(10.0);
                                                    ui.label(
                                                        RichText::new("Shape:")
                                                            .color(SILVER_MUTED)
                                                            .size(11.5),
                                                    );
                                                    for asp in AspectRatio::ALL {
                                                        if tab_chip(
                                                            ui,
                                                            asp.label(),
                                                            state.welcome_new_aspect == asp,
                                                        ) {
                                                            state.welcome_new_aspect = asp;
                                                        }
                                                    }
                                                });
                                                ui.add_space(8.0);
                                                ui.horizontal(|ui| {
                                                    ui.label(
                                                        RichText::new("Frame Rate:")
                                                            .color(SILVER_MUTED)
                                                            .size(11.5),
                                                    );
                                                    for fps in [24u32, 30, 60] {
                                                        if tab_chip(
                                                            ui,
                                                            &format!("{fps} fps"),
                                                            state.welcome_new_fps == fps,
                                                        ) {
                                                            state.welcome_new_fps = fps;
                                                        }
                                                    }
                                                    ui.with_layout(
                                                        egui::Layout::right_to_left(
                                                            egui::Align::Center,
                                                        ),
                                                        |ui| {
                                                            if ui
                                                                .add(
                                                                    egui::Button::new(
                                                                        RichText::new(
                                                                            "Create & Open Editor →",
                                                                        )
                                                                        .strong()
                                                                        .color(ON_LIME)
                                                                        .size(12.0),
                                                                    )
                                                                    .fill(ELECTRIC_LIME)
                                                                    .corner_radius(
                                                                        CornerRadius::same(8),
                                                                    ),
                                                                )
                                                                .clicked()
                                                            {
                                                                let title = state
                                                                    .welcome_new_title
                                                                    .clone();
                                                                let asp = state.welcome_new_aspect;
                                                                let fps = state.welcome_new_fps;
                                                                state.new_project_configured(
                                                                    title, asp, fps,
                                                                );
                                                            }
                                                        },
                                                    );
                                                });
                                            });
                                    }

                                    // Optional Crash Recovery Strip
                                    if state.recovery_available {
                                        ui.add_space(12.0);
                                        egui::Frame::new()
                                            .fill(Color32::from_rgb(0x22, 0x15, 0x18))
                                            .stroke(Stroke::new(1.0_f32, PRO_CRIMSON))
                                            .corner_radius(CornerRadius::same(10))
                                            .inner_margin(egui::Margin::symmetric(12, 8))
                                            .show(ui, |ui| {
                                                ui.horizontal(|ui| {
                                                    ui.label(
                                                        RichText::new(
                                                            "↺ Unsaved autosave recovery snapshot found.",
                                                        )
                                                        .color(CHALK_WHITE)
                                                        .size(11.5),
                                                    );
                                                    ui.with_layout(
                                                        egui::Layout::right_to_left(
                                                            egui::Align::Center,
                                                        ),
                                                        |ui| {
                                                            if ui
                                                                .add(
                                                                    egui::Button::new(
                                                                        RichText::new("Restore Now")
                                                                            .color(CHALK_WHITE)
                                                                            .strong()
                                                                            .size(11.0),
                                                                    )
                                                                    .fill(PRO_CRIMSON),
                                                                )
                                                                .clicked()
                                                            {
                                                                state.restore_autosave_recovery();
                                                            }
                                                        },
                                                    );
                                                });
                                            });
                                    }

                                    ui.add_space(28.0);

                                    // Recent Projects Header + Count Pill
                                    let entries = build_recent_entries(state);
                                    ui.horizontal(|ui| {
                                        ui.label(
                                            RichText::new("Recent projects")
                                                .strong()
                                                .color(CHALK_WHITE)
                                                .size(15.0),
                                        );
                                        ui.add_space(6.0);
                                        egui::Frame::new()
                                            .fill(Color32::from_rgb(0x1E, 0x20, 0x26))
                                            .corner_radius(CornerRadius::same(10))
                                            .inner_margin(egui::Margin::symmetric(7, 2))
                                            .show(ui, |ui| {
                                                ui.label(
                                                    RichText::new(format!("{}", entries.len()))
                                                        .color(SILVER_MUTED)
                                                        .size(10.5)
                                                        .strong(),
                                                );
                                            });
                                    });
                                    ui.add_space(12.0);

                                    if entries.is_empty() {
                                        egui::Frame::new()
                                            .fill(Color32::from_rgb(0x13, 0x15, 0x19))
                                            .stroke(Stroke::new(
                                                1.0_f32,
                                                Color32::from_rgb(0x22, 0x25, 0x2C),
                                            ))
                                            .corner_radius(CornerRadius::same(14))
                                            .inner_margin(egui::Margin::same(22))
                                            .show(ui, |ui| {
                                                ui.set_min_width(left_w - 44.0);
                                                ui.label(
                                                    RichText::new("No recent projects yet")
                                                        .strong()
                                                        .color(CHALK_WHITE)
                                                        .size(13.0),
                                                );
                                                ui.add_space(4.0);
                                                ui.label(
                                                    RichText::new("Click \"New project\" above to pick a resolution and frame rate, or save your active timeline to see 16:9 video preview cards here.")
                                                        .color(SILVER_MUTED)
                                                        .size(11.5),
                                                );
                                            });
                                    } else {
                                        let mut open_path: Option<PathBuf> = None;
                                        let mut remove_path: Option<String> = None;

                                        ui.horizontal_wrapped(|ui| {
                                            ui.spacing_mut().item_spacing = Vec2::new(14.0, 14.0);
                                            for entry in &entries {
                                                let thumb_tex = entry
                                                    .thumbnail_path
                                                    .as_deref()
                                                    .and_then(|p| {
                                                        state.thumbnails.get_cached_ppm(ctx, p)
                                                    })
                                                    .or_else(|| {
                                                        entry.preview_media_path.as_deref().and_then(
                                                            |mp| {
                                                                state.thumbnails.get_or_request(
                                                                    ctx, ffmpeg, mp,
                                                                )
                                                            },
                                                        )
                                                    });

                                                let card_w = 224.0;
                                                let card_h = 188.0;
                                                let (card_rect, card_resp) = ui
                                                    .allocate_exact_size(
                                                        Vec2::new(card_w, card_h),
                                                        egui::Sense::click(),
                                                    );
                                                let cp = ui.painter_at(card_rect);
                                                cp.rect(
                                                    card_rect,
                                                    CornerRadius::same(14),
                                                    if card_resp.hovered() {
                                                        Color32::from_rgb(0x19, 0x1B, 0x20)
                                                    } else {
                                                        Color32::from_rgb(0x13, 0x15, 0x19)
                                                    },
                                                    Stroke::new(
                                                        1.0_f32,
                                                        if card_resp.hovered() {
                                                            Color32::from_rgb(0x3B, 0x3F, 0x4A)
                                                        } else {
                                                            Color32::from_rgb(0x20, 0x23, 0x2A)
                                                        },
                                                    ),
                                                    StrokeKind::Inside,
                                                );

                                                // 16:9 Video Preview Thumbnail Frame
                                                let thumb_rect = Rect::from_min_size(
                                                    Pos2::new(
                                                        card_rect.left() + 8.0,
                                                        card_rect.top() + 8.0,
                                                    ),
                                                    Vec2::new(card_w - 16.0, 116.0),
                                                );
                                                if let Some(tex_id) = thumb_tex {
                                                    cp.image(
                                                        tex_id,
                                                        thumb_rect,
                                                        Rect::from_min_max(
                                                            Pos2::ZERO,
                                                            Pos2::new(1.0, 1.0),
                                                        ),
                                                        Color32::WHITE,
                                                    );
                                                    cp.rect_stroke(
                                                        thumb_rect,
                                                        CornerRadius::same(10),
                                                        Stroke::new(
                                                            1.0_f32,
                                                            Color32::from_rgba_unmultiplied(
                                                                255, 255, 255, 22,
                                                            ),
                                                        ),
                                                        StrokeKind::Inside,
                                                    );
                                                } else {
                                                    cp.rect_filled(
                                                        thumb_rect,
                                                        CornerRadius::same(10),
                                                        Color32::from_rgb(0x1D, 0x21, 0x2A),
                                                    );
                                                    cp.text(
                                                        thumb_rect.center(),
                                                        Align2::CENTER_CENTER,
                                                        format!(
                                                            "▶  {}×{}",
                                                            entry.width, entry.height
                                                        ),
                                                        FontId::proportional(11.5),
                                                        SILVER_MUTED,
                                                    );
                                                }

                                                // Bottom-right duration pill (e.g. 3:25)
                                                let dur_lbl = format_short_duration(entry.duration_ms);
                                                let pill_rect = Rect::from_min_size(
                                                    Pos2::new(
                                                        thumb_rect.right() - 44.0,
                                                        thumb_rect.bottom() - 22.0,
                                                    ),
                                                    Vec2::new(38.0, 17.0),
                                                );
                                                cp.rect_filled(
                                                    pill_rect,
                                                    CornerRadius::same(5),
                                                    Color32::from_rgba_unmultiplied(8, 10, 14, 210),
                                                );
                                                cp.text(
                                                    pill_rect.center(),
                                                    Align2::CENTER_CENTER,
                                                    dur_lbl,
                                                    FontId::monospace(9.5),
                                                    CHALK_WHITE,
                                                );

                                                // Top-right hover Remove button
                                                let del_circle = Rect::from_center_size(
                                                    Pos2::new(
                                                        thumb_rect.right() - 16.0,
                                                        thumb_rect.top() + 16.0,
                                                    ),
                                                    Vec2::new(22.0, 22.0),
                                                );
                                                let mut clicked_remove = false;
                                                if card_resp.hovered() {
                                                    cp.circle_filled(
                                                        del_circle.center(),
                                                        11.0,
                                                        Color32::from_rgba_unmultiplied(
                                                            16, 18, 22, 200,
                                                        ),
                                                    );
                                                    cp.text(
                                                        del_circle.center(),
                                                        Align2::CENTER_CENTER,
                                                        "✕",
                                                        FontId::proportional(10.0),
                                                        CHALK_WHITE,
                                                    );
                                                    if card_resp.clicked() {
                                                        if let Some(pos) =
                                                            card_resp.interact_pointer_pos()
                                                        {
                                                            if del_circle.contains(pos) {
                                                                clicked_remove = true;
                                                            }
                                                        }
                                                    }
                                                }

                                                // Card Title & Metadata line
                                                cp.text(
                                                    Pos2::new(
                                                        card_rect.left() + 12.0,
                                                        thumb_rect.bottom() + 20.0,
                                                    ),
                                                    Align2::LEFT_CENTER,
                                                    truncate_label(&entry.title, 26),
                                                    FontId::proportional(12.5),
                                                    CHALK_WHITE,
                                                );
                                                let meta = format!(
                                                    "{} • {} × {} • {} fps",
                                                    format_relative_age(entry.updated_epoch_secs),
                                                    entry.width,
                                                    entry.height,
                                                    entry.fps
                                                );
                                                cp.text(
                                                    Pos2::new(
                                                        card_rect.left() + 12.0,
                                                        thumb_rect.bottom() + 40.0,
                                                    ),
                                                    Align2::LEFT_CENTER,
                                                    meta,
                                                    FontId::proportional(10.0),
                                                    SLATE_DIM,
                                                );

                                                if clicked_remove {
                                                    remove_path = Some(entry.path.clone());
                                                } else if card_resp.clicked() {
                                                    open_path = Some(PathBuf::from(&entry.path));
                                                }
                                            }
                                        });

                                        if let Some(rem) = remove_path {
                                            state.remove_recent_project(&rem);
                                        }
                                        if let Some(op) = open_path {
                                            state.open_project_file(op);
                                        }
                                    }
                                });

                                ui.add_space(24.0);

                                // RIGHT SIDEBAR: Gradient "What's new" Card + "Learn and community" Card
                                ui.vertical(|ui| {
                                    ui.set_width(right_w);

                                    // Warm Coral -> Magenta -> Deep Violet Gradient Feature Card (Screenshot 2)
                                    let promo_h = 192.0;
                                    let (promo_rect, promo_resp) = ui.allocate_exact_size(
                                        Vec2::new(right_w, promo_h),
                                        egui::Sense::click(),
                                    );
                                    paint_whats_new_gradient_card(
                                        &ui.painter_at(promo_rect),
                                        promo_rect,
                                        promo_resp.hovered(),
                                    );
                                    if promo_resp.clicked() {
                                        state.settings_tab = SettingsTab::OfflineModels;
                                        state.show_settings_modal = true;
                                    }

                                    ui.add_space(16.0);

                                    // Dark "Learn and community" Card
                                    egui::Frame::new()
                                        .fill(Color32::from_rgb(0x13, 0x15, 0x19))
                                        .stroke(Stroke::new(
                                            1.0_f32,
                                            Color32::from_rgb(0x20, 0x23, 0x2A),
                                        ))
                                        .corner_radius(CornerRadius::same(16))
                                        .inner_margin(egui::Margin::same(16))
                                        .show(ui, |ui| {
                                            ui.set_width((right_w - 32.0).max(200.0));
                                            ui.label(
                                                RichText::new("Learn and community")
                                                    .strong()
                                                    .color(CHALK_WHITE)
                                                    .size(13.5),
                                            );
                                            ui.add_space(10.0);

                                            if community_row(
                                                ui,
                                                "⌨",
                                                "Keyboard shortcuts",
                                                "See every key across all 7 workspaces",
                                            ) {
                                                state.show_shortcuts_modal = true;
                                            }
                                            if community_row(
                                                ui,
                                                "✦",
                                                "Cloud AI API Keys",
                                                "Gemini, OpenAI, Claude & DeepSeek BYOK",
                                            ) {
                                                state.settings_tab = SettingsTab::CloudAiKeys;
                                                state.show_settings_modal = true;
                                            }
                                            if community_row(
                                                ui,
                                                "⬇",
                                                "Offline AI Models",
                                                &format!(
                                                    "{} downloaded • Whisper & GGUF LLMs",
                                                    state.offline_models.downloaded_count()
                                                ),
                                            ) {
                                                state.settings_tab = SettingsTab::OfflineModels;
                                                state.show_settings_modal = true;
                                            }
                                            if community_row(
                                                ui,
                                                "⚡",
                                                "Hardware & GPU Acceleration",
                                                "Direct3D 11, Vulkan & 720p Proxies",
                                            ) {
                                                state.settings_tab = SettingsTab::Hardware;
                                                state.show_settings_modal = true;
                                            }
                                            if community_row(
                                                ui,
                                                "▶",
                                                "Resume Active Timeline",
                                                "Jump straight into Edit workspace",
                                            ) {
                                                state.show_welcome_hub = false;
                                            }
                                        });
                                });
                            });
                            ui.add_space(36.0);
                        });
                    });
                });
        });
}

fn paint_whats_new_gradient_card(painter: &egui::Painter, rect: Rect, hovered: bool) {
    // Draw smooth vertical-diagonal multi-band gradient (Coral-Orange -> Magenta -> Deep Violet)
    let bands = 24usize;
    let band_h = rect.height() / bands as f32;
    for i in 0..bands {
        let t = i as f32 / (bands - 1) as f32;
        let col = if t < 0.5 {
            let u = t * 2.0;
            lerp_color(
                Color32::from_rgb(0xEC, 0x6F, 0x56),
                Color32::from_rgb(0xC6, 0x35, 0x8F),
                u,
            )
        } else {
            let u = (t - 0.5) * 2.0;
            lerp_color(
                Color32::from_rgb(0xC6, 0x35, 0x8F),
                Color32::from_rgb(0x5E, 0x22, 0xE2),
                u,
            )
        };
        let y0 = rect.top() + i as f32 * band_h;
        let y1 = if i + 1 == bands {
            rect.bottom()
        } else {
            y0 + band_h + 1.0
        };
        let r = Rect::from_min_max(Pos2::new(rect.left(), y0), Pos2::new(rect.right(), y1));
        let cr = if i == 0 {
            CornerRadius {
                nw: 16,
                ne: 16,
                sw: 0,
                se: 0,
            }
        } else if i + 1 == bands {
            CornerRadius {
                nw: 0,
                ne: 0,
                sw: 16,
                se: 16,
            }
        } else {
            CornerRadius::ZERO
        };
        painter.rect_filled(r, cr, col);
    }

    painter.rect_stroke(
        rect,
        CornerRadius::same(16),
        Stroke::new(
            if hovered { 1.5_f32 } else { 1.0_f32 },
            if hovered {
                Color32::from_rgba_unmultiplied(255, 255, 255, 130)
            } else {
                Color32::from_rgba_unmultiplied(255, 255, 255, 36)
            },
        ),
        StrokeKind::Inside,
    );

    painter.text(
        Pos2::new(rect.left() + 20.0, rect.top() + 36.0),
        Align2::LEFT_CENTER,
        "What's new in v7.0",
        FontId::proportional(24.0),
        Color32::WHITE,
    );
    painter.text(
        Pos2::new(rect.left() + 20.0, rect.top() + 72.0),
        Align2::LEFT_TOP,
        "Upright 4K GPU playback, real\nMedia Pool video thumbnails,\nCustom YT/IG Outros & Offline AI.",
        FontId::proportional(11.5),
        Color32::from_rgba_unmultiplied(255, 255, 255, 225),
    );
    painter.text(
        Pos2::new(rect.left() + 20.0, rect.bottom() - 24.0),
        Align2::LEFT_CENTER,
        "Configure AI & Offline Models",
        FontId::proportional(11.5),
        Color32::WHITE,
    );
    painter.text(
        Pos2::new(rect.right() - 20.0, rect.bottom() - 24.0),
        Align2::RIGHT_CENTER,
        "↗",
        FontId::proportional(14.0),
        Color32::WHITE,
    );
}

fn community_row(ui: &mut egui::Ui, icon: &str, title: &str, subtitle: &str) -> bool {
    let w = ui.available_width();
    let (rect, resp) = ui.allocate_exact_size(Vec2::new(w, 46.0), egui::Sense::click());
    let p = ui.painter_at(rect);
    if resp.hovered() {
        p.rect_filled(rect, CornerRadius::same(10), Color32::from_rgb(0x1B, 0x1E, 0x25));
    }
    let icon_r = Rect::from_min_size(Pos2::new(rect.left() + 4.0, rect.center().y - 14.0), Vec2::new(28.0, 28.0));
    p.rect_filled(icon_r, CornerRadius::same(7), Color32::from_rgb(0x1E, 0x21, 0x28));
    p.text(
        icon_r.center(),
        Align2::CENTER_CENTER,
        icon,
        FontId::proportional(12.5),
        CHALK_WHITE,
    );
    p.text(
        Pos2::new(icon_r.right() + 10.0, rect.center().y - 7.0),
        Align2::LEFT_CENTER,
        title,
        FontId::proportional(12.0),
        CHALK_WHITE,
    );
    p.text(
        Pos2::new(icon_r.right() + 10.0, rect.center().y + 9.0),
        Align2::LEFT_CENTER,
        subtitle,
        FontId::proportional(10.0),
        SLATE_DIM,
    );
    p.text(
        Pos2::new(rect.right() - 8.0, rect.center().y),
        Align2::RIGHT_CENTER,
        "↗",
        FontId::proportional(11.0),
        SLATE_DIM,
    );
    ui.add_space(2.0);
    resp.clicked()
}

fn build_recent_entries(state: &LumaCutState) -> Vec<RecentProjectEntry> {
    let mut out = state.settings.recent_project_entries.clone();
    for legacy_path in &state.settings.recent_projects {
        if !out.iter().any(|e| &e.path == legacy_path) {
            let title = std::path::Path::new(legacy_path)
                .file_stem()
                .and_then(|s| s.to_str())
                .unwrap_or("LumaCut Project")
                .trim_end_matches(".lumacut")
                .to_string();
            out.push(RecentProjectEntry {
                path: legacy_path.clone(),
                title,
                width: 1920,
                height: 1080,
                fps: 30,
                duration_ms: 0,
                updated_epoch_secs: 0,
                thumbnail_path: None,
                preview_media_path: None,
            });
        }
    }
    out
}

fn format_short_duration(ms: u64) -> String {
    let total_secs = ms / 1000;
    let mins = total_secs / 60;
    let secs = total_secs % 60;
    format!("{mins}:{secs:02}")
}

fn format_relative_age(epoch_secs: u64) -> String {
    if epoch_secs == 0 {
        return "Saved locally".to_string();
    }
    let now = SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_secs())
        .unwrap_or(epoch_secs);
    let diff = now.saturating_sub(epoch_secs);
    if diff < 120 {
        "Just now".to_string()
    } else if diff < 3600 {
        format!("{}m ago", diff / 60)
    } else if diff < 86_400 {
        format!("{}h ago", diff / 3600)
    } else {
        format!("{} days ago", diff / 86_400)
    }
}

fn truncate_label(s: &str, max_chars: usize) -> String {
    if s.chars().count() <= max_chars {
        s.to_string()
    } else {
        let mut out: String = s.chars().take(max_chars.saturating_sub(1)).collect();
        out.push('…');
        out
    }
}

fn lerp_color(a: Color32, b: Color32, t: f32) -> Color32 {
    let u = t.clamp(0.0, 1.0);
    let r = (a.r() as f32 + (b.r() as f32 - a.r() as f32) * u).round() as u8;
    let g = (a.g() as f32 + (b.g() as f32 - a.g() as f32) * u).round() as u8;
    let bl = (a.b() as f32 + (b.b() as f32 - a.b() as f32) * u).round() as u8;
    Color32::from_rgb(r, g, bl)
}

/// Interactive Keyboard Shortcuts Reference Window (accessible from Welcome Hub & Settings).
pub fn render_shortcuts_modal(ctx: &egui::Context, state: &mut LumaCutState) {
    if !state.show_shortcuts_modal {
        return;
    }
    let mut open = state.show_shortcuts_modal;
    egui::Window::new("LumaCut Studio — Keyboard Shortcuts")
        .open(&mut open)
        .collapsible(false)
        .resizable(false)
        .anchor(Align2::CENTER_CENTER, Vec2::ZERO)
        .fixed_size(Vec2::new(500.0, 410.0))
        .show(ctx, |ui| {
            let rows = [
                ("Space / K", "Play / Pause timeline"),
                ("J / L", "Shuttle Backward / Forward 1s"),
                ("← / →", "Step -1 / +1 Frame"),
                ("S", "Blade Split active clip at playhead"),
                ("A / T / B / R", "Select / Trim / Blade / Range Tool"),
                ("I / O", "Mark In / Out Render Range"),
                ("Ctrl + Z / Ctrl + Y", "Undo / Redo"),
                ("Ctrl + D", "Duplicate selected clip or title"),
                ("Del / Backspace", "Delete selected item"),
                ("Ctrl + Scroll", "Zoom Timeline In / Out"),
                ("Alt + 1..7", "Switch Media, Cut, Edit, Fusion, Color, Fairlight, Deliver"),
            ];
            egui::ScrollArea::vertical().show(ui, |ui| {
                for (key, desc) in rows {
                    egui::Frame::new()
                        .fill(GRAPHITE_CANVAS)
                        .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
                        .corner_radius(CornerRadius::same(6))
                        .inner_margin(egui::Margin::symmetric(10, 6))
                        .show(ui, |ui| {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new(key)
                                        .monospace()
                                        .strong()
                                        .color(ELECTRIC_LIME)
                                        .size(11.5),
                                );
                                ui.with_layout(
                                    egui::Layout::right_to_left(egui::Align::Center),
                                    |ui| {
                                        ui.label(
                                            RichText::new(desc).color(CHALK_WHITE).size(11.5),
                                        );
                                    },
                                );
                            });
                        });
                    ui.add_space(4.0);
                }
            });
            ui.add_space(8.0);
            ui.horizontal(|ui| {
                ui.label(
                    RichText::new("Tip: Switch workspaces anytime without losing timeline state.")
                        .color(TRACK_OVERLAY_CYAN)
                        .size(10.5),
                );
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    if ui
                        .add(
                            egui::Button::new(RichText::new("Done").color(ON_LIME).strong())
                                .fill(ELECTRIC_LIME),
                        )
                        .clicked()
                    {
                        state.show_shortcuts_modal = false;
                    }
                });
            });
            let _ = (PANEL_SURFACE, ELEVATED_CTRL, TRACK_VFX_VIOLET);
        });
    state.show_shortcuts_modal = open;
}

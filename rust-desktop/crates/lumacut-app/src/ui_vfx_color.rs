use crate::editor_state::{ColorToolTab, LumaCutState, ScopeKind, Selection};
use crate::models::{
    ColorNode, ColorSpace, CompositeMode, PowerWindowShape, VfxNodeKind, HSL_BAND_LABELS,
};
use crate::theme::{
    inset_panel_frame, studio_card_frame, BORDER_HAIRLINE, CHALK_WHITE, ELECTRIC_LIME,
    ELEVATED_CTRL, ERROR_CRIMSON, GRAPHITE_CANVAS, ON_LIME, PANEL_SURFACE, PRO_CRIMSON,
    SILVER_MUTED, SLATE_DIM, TRACK_AUDIO_EMERALD, TRACK_OVERLAY_CYAN, TRACK_TITLE_AMBER,
    TRACK_VFX_VIOLET, TRACK_VIDEO_BLUE,
};
use crate::ui_panels::{pill_badge, render_center_preview_card, tab_chip};
use eframe::egui::{
    self, Align2, Color32, CornerRadius, FontId, Pos2, Rect, RichText, Stroke, StrokeKind, Vec2,
};
use lumacut_mpv::{MpvGpuPlayer, MpvTelemetry};
use std::sync::{Arc, Mutex};

/// Workspace 4: FUSION / VFX — Interactive Node-Based Compositor with Live GPU Preview & Parameter Inspector.
pub fn render_vfx_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    ensure_clip_selected_for_grade_or_vfx(state);

    // Bottom Interactive VFX Node Graph Canvas
    egui::TopBottomPanel::bottom("ws_vfx_node_graph")
        .resizable(true)
        .default_height(290.0)
        .min_height(200.0)
        .max_height(460.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(6, 4)),
        )
        .show(ctx, |ui| {
            render_vfx_node_graph_panel(ui, state);
        });

    // Right VFX Node Parameter Inspector
    egui::SidePanel::right("ws_vfx_inspector")
        .resizable(true)
        .default_width(310.0)
        .min_width(250.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_vfx_inspector_panel(ui, state);
        });

    // Center Live GPU Viewer
    egui::CentralPanel::default()
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, false);
        });
}

fn render_vfx_node_graph_panel(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());

        // Toolbar to insert nodes
        ui.horizontal_wrapped(|ui| {
            ui.label(
                RichText::new("✦ Fusion VFX Node Compositor")
                    .strong()
                    .color(TRACK_VFX_VIOLET)
                    .size(12.0),
            );
            ui.separator();
            for kind in VfxNodeKind::ADDABLE {
                if ui
                    .small_button(RichText::new(format!("+ {}", kind.label())).color(CHALK_WHITE))
                    .clicked()
                {
                    state.push_undo_snapshot();
                    if let Some(clip) = state.selected_video_clip_mut() {
                        let new_id = clip.vfx_graph.insert_node_before_output(kind);
                        state.selected_vfx_node_id = Some(new_id);
                        state.status_banner = format!("Inserted '{}' VFX node", kind.label());
                    }
                }
            }
        });
        ui.add_space(5.0);

        let Some(clip_id) = state.selected_video_id() else {
            ui.label(
                RichText::new("Add a video clip to the timeline to build a VFX node graph.")
                    .color(SILVER_MUTED),
            );
            return;
        };

        let avail = ui.available_size();
        let (canvas_rect, _) =
            ui.allocate_exact_size(Vec2::new(avail.x, avail.y.max(130.0)), egui::Sense::hover());
        let painter = ui.painter_at(canvas_rect);
        painter.rect(
            canvas_rect,
            CornerRadius::same(4),
            Color32::from_rgb(0x10, 0x11, 0x15),
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        // Subtle node grid lines
        let step = 28.0;
        let mut gx = canvas_rect.left() + step;
        while gx < canvas_rect.right() {
            painter.line_segment(
                [Pos2::new(gx, canvas_rect.top()), Pos2::new(gx, canvas_rect.bottom())],
                Stroke::new(1.0_f32, Color32::from_rgba_unmultiplied(0x2A, 0x2E, 0x36, 55)),
            );
            gx += step;
        }
        let mut gy = canvas_rect.top() + step;
        while gy < canvas_rect.bottom() {
            painter.line_segment(
                [Pos2::new(canvas_rect.left(), gy), Pos2::new(canvas_rect.right(), gy)],
                Stroke::new(1.0_f32, Color32::from_rgba_unmultiplied(0x2A, 0x2E, 0x36, 55)),
            );
            gy += step;
        }

        let Some(clip) = state
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        else {
            return;
        };

        let node_size = Vec2::new(124.0, 44.0);
        // Draw connections first
        for conn in &clip.vfx_graph.connections {
            let from_n = clip.vfx_graph.nodes.iter().find(|n| n.id == conn.from_node_id);
            let to_n = clip.vfx_graph.nodes.iter().find(|n| n.id == conn.to_node_id);
            if let (Some(a), Some(b)) = (from_n, to_n) {
                let p0 = Pos2::new(
                    canvas_rect.left() + a.pos_x + node_size.x,
                    canvas_rect.top() + a.pos_y + node_size.y * 0.5,
                );
                let p1 = Pos2::new(
                    canvas_rect.left() + b.pos_x,
                    canvas_rect.top() + b.pos_y + node_size.y * 0.5,
                );
                let mid_x = (p0.x + p1.x) * 0.5;
                let pts = [
                    p0,
                    Pos2::new(mid_x, p0.y),
                    Pos2::new(mid_x, p1.y),
                    p1,
                ];
                painter.line_segment([pts[0], pts[1]], Stroke::new(2.0_f32, TRACK_VFX_VIOLET));
                painter.line_segment([pts[1], pts[2]], Stroke::new(2.0_f32, TRACK_VFX_VIOLET));
                painter.line_segment([pts[2], pts[3]], Stroke::new(2.0_f32, TRACK_VFX_VIOLET));
            }
        }

        // Draw draggable VFX nodes
        for node in &mut clip.vfx_graph.nodes {
            let rect = Rect::from_min_size(
                Pos2::new(canvas_rect.left() + node.pos_x, canvas_rect.top() + node.pos_y),
                node_size,
            );
            let id = ui.make_persistent_id(format!("vfx_node_{}", node.id));
            let resp = ui.interact(rect, id, egui::Sense::click_and_drag());
            if resp.clicked() || resp.dragged() {
                state.selected_vfx_node_id = Some(node.id.clone());
            }
            if resp.dragged() {
                let d = resp.drag_delta();
                node.pos_x = (node.pos_x + d.x).clamp(8.0, (canvas_rect.width() - node_size.x - 8.0).max(16.0));
                node.pos_y = (node.pos_y + d.y).clamp(8.0, (canvas_rect.height() - node_size.y - 8.0).max(16.0));
            }

            let selected = state.selected_vfx_node_id.as_deref() == Some(node.id.as_str());
            let accent = match node.kind {
                VfxNodeKind::MediaIn => TRACK_VIDEO_BLUE,
                VfxNodeKind::MediaOut => ELECTRIC_LIME,
                _ => TRACK_VFX_VIOLET,
            };
            painter.rect(
                rect,
                CornerRadius::same(5),
                if node.enabled { ELEVATED_CTRL } else { GRAPHITE_CANVAS },
                Stroke::new(if selected { 2.0_f32 } else { 1.0_f32 }, if selected { ELECTRIC_LIME } else { accent }),
                StrokeKind::Inside,
            );
            painter.rect_filled(
                Rect::from_min_size(rect.min, Vec2::new(rect.width(), 4.0)),
                CornerRadius::ZERO,
                accent,
            );
            // Input & output pins
            painter.circle_filled(Pos2::new(rect.left(), rect.center().y), 3.5, TRACK_OVERLAY_CYAN);
            painter.circle_filled(Pos2::new(rect.right(), rect.center().y), 3.5, ELECTRIC_LIME);
            painter.text(
                Pos2::new(rect.center().x, rect.center().y - 4.0),
                Align2::CENTER_CENTER,
                &node.label,
                FontId::proportional(10.5),
                if node.enabled { CHALK_WHITE } else { SLATE_DIM },
            );
            painter.text(
                Pos2::new(rect.center().x, rect.center().y + 11.0),
                Align2::CENTER_CENTER,
                if node.enabled { node.kind.label() } else { "BYPASSED" },
                FontId::proportional(8.5),
                if node.enabled { SILVER_MUTED } else { PRO_CRIMSON },
            );
        }
    });
}

fn render_vfx_inspector_panel(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.label(
            RichText::new("VFX Node Inspector")
                .strong()
                .color(CHALK_WHITE)
                .size(12.5),
        );
        ui.add_space(4.0);

        let sel_node_id = state.selected_vfx_node_id.clone();
        let mut remove_node_id: Option<String> = None;
        let mut clear_selected_vfx = false;

        if let Some(clip) = state.selected_video_clip_mut() {
            if let Some(ref nid) = sel_node_id {
                if let Some(node) = clip.vfx_graph.nodes.iter_mut().find(|n| &n.id == nid) {
                    inset_panel_frame().show(ui, |ui| {
                        ui.horizontal(|ui| {
                            ui.label(
                                RichText::new(&node.label)
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(12.0),
                            );
                            pill_badge(ui, node.kind.label(), TRACK_VFX_VIOLET, ELEVATED_CTRL);
                        });
                        ui.add_space(4.0);
                        ui.checkbox(&mut node.enabled, "Node Enabled (Uncheck to Bypass)");

                        if !matches!(node.kind, VfxNodeKind::MediaIn | VfxNodeKind::MediaOut) {
                            ui.add(
                                egui::Slider::new(&mut node.amount, 0.0..=1.0)
                                    .text("Intensity / Radius"),
                            );
                            ui.add(
                                egui::Slider::new(&mut node.secondary, 0.0..=1.0)
                                    .text("Softness / Blend"),
                            );
                            egui::ComboBox::from_id_salt("vfx_blend_mode_combo")
                                .selected_text(format!("Blend: {}", node.blend_mode.label()))
                                .show_ui(ui, |ui| {
                                    for bm in CompositeMode::ALL {
                                        ui.selectable_value(&mut node.blend_mode, bm, bm.label());
                                    }
                                });
                            ui.checkbox(&mut node.invert_mask, "Invert Mask / Matte");
                            if matches!(
                                node.kind,
                                VfxNodeKind::CameraShake
                                    | VfxNodeKind::GlitchVhs
                                    | VfxNodeKind::LightLeak
                                    | VfxNodeKind::Kaleidoscope
                                    | VfxNodeKind::MotionBlur
                            ) {
                                ui.add(
                                    egui::Slider::new(&mut node.anim_speed, 0.1..=4.0)
                                        .text("Anim Speed"),
                                );
                            }
                            if matches!(
                                node.kind,
                                VfxNodeKind::Glow
                                    | VfxNodeKind::LightLeak
                                    | VfxNodeKind::DuotoneHalftone
                            ) {
                                ui.horizontal(|ui| {
                                    ui.label("Accent Hex:");
                                    ui.text_edit_singleline(&mut node.accent_hex);
                                });
                            }
                            if matches!(node.kind, VfxNodeKind::ChromaKey | VfxNodeKind::Text3D) {
                                ui.horizontal(|ui| {
                                    ui.label(if node.kind == VfxNodeKind::ChromaKey {
                                        "Key Hex:"
                                    } else {
                                        "3D Text:"
                                    });
                                    ui.text_edit_singleline(&mut node.text_param);
                                });
                            }
                            ui.add_space(6.0);
                            if ui
                                .button(RichText::new("🗑 Delete Node").color(ERROR_CRIMSON))
                                .clicked()
                            {
                                remove_node_id = Some(node.id.clone());
                            }
                        }
                    });
                }
            } else {
                ui.label(
                    RichText::new("Click any node in the graph below to edit its parameters, or add a new effect node.")
                        .color(SILVER_MUTED)
                        .size(11.0),
                );
            }

            if let Some(rid) = remove_node_id {
                let prev = clip
                    .vfx_graph
                    .connections
                    .iter()
                    .find(|e| e.to_node_id == rid)
                    .map(|e| e.from_node_id.clone());
                let next = clip
                    .vfx_graph
                    .connections
                    .iter()
                    .find(|e| e.from_node_id == rid)
                    .map(|e| e.to_node_id.clone());
                clip.vfx_graph
                    .connections
                    .retain(|e| e.from_node_id != rid && e.to_node_id != rid);
                if let (Some(p), Some(n)) = (prev, next) {
                    clip.vfx_graph.connections.push(crate::models::VfxConnection {
                        from_node_id: p,
                        to_node_id: n,
                    });
                }
                clip.vfx_graph.nodes.retain(|n| n.id != rid);
                clear_selected_vfx = true;
            }

            ui.add_space(10.0);
            ui.separator();
            ui.add_space(6.0);
            ui.label(
                RichText::new("One-Click VFX Templates")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(11.5),
            );
            ui.add_space(4.0);
            if ui.button("✦ Cinema Halation (Glow + Grain + Vignette)").clicked() {
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::Glow);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::FilmGrain);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::Vignette);
            }
            if ui.button("✦ Green Screen Key + Soft Edge").clicked() {
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::ChromaKey);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::Sharpen);
            }
            if ui.button("✦ Retro Chromatic Shift + Letterbox Mask").clicked() {
                clip.vfx_graph
                    .insert_node_before_output(VfxNodeKind::ChromaticAberration);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::ShapeMask);
            }
            if ui.button("✦ Cyberpunk Glitch (VHS + Chromatic + Vignette)").clicked() {
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::GlitchVhs);
                clip.vfx_graph
                    .insert_node_before_output(VfxNodeKind::ChromaticAberration);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::Vignette);
            }
            if ui.button("✦ Action Handheld (Shake + Light Leak + Motion Blur)").clicked() {
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::CameraShake);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::LightLeak);
                clip.vfx_graph.insert_node_before_output(VfxNodeKind::MotionBlur);
            }
            if ui.button("↺ Reset Node Graph").clicked() {
                clip.vfx_graph = crate::models::VfxNodeGraph::default();
                clear_selected_vfx = true;
            }
        }
        if clear_selected_vfx {
            state.selected_vfx_node_id = None;
        }
    });
}

/// Workspace 5: COLOR — Modeled on Screenshot 4:
/// Gallery Stills + .cube LUTs (Left), Viewer with Compare Bypass (Center), Interactive Color Node Graph (Right),
/// Clip Filmstrip, Bottom Grading Deck (Primary Wheels / Log-HDR / Curves / HSL Qualifier + Matte Finesse / Power Windows)
/// + Live Video Scopes (Waveform, RGB Parade, Vectorscope, Histogram).
pub fn render_color_workspace(
    ctx: &egui::Context,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
    mpv_telemetry: Option<&MpvTelemetry>,
    mpv_error: Option<&str>,
) {
    ensure_clip_selected_for_grade_or_vfx(state);

    // Bottom Grading Deck + Live Scopes (matching Screenshot 4)
    egui::TopBottomPanel::bottom("ws_color_deck")
        .resizable(true)
        .default_height(300.0)
        .min_height(235.0)
        .max_height(430.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(6, 4)),
        )
        .show(ctx, |ui| {
            render_color_bottom_deck(ui, state);
        });

    // Clip Filmstrip Bar directly above grading deck (matching Screenshot 4 `01 V1 | 02 V1`)
    egui::TopBottomPanel::bottom("ws_color_filmstrip")
        .resizable(false)
        .exact_height(46.0)
        .frame(
            egui::Frame::new()
                .fill(PANEL_SURFACE)
                .stroke(Stroke::new(1.0_f32, BORDER_HAIRLINE))
                .inner_margin(egui::Margin::symmetric(8, 5)),
        )
        .show(ctx, |ui| {
            render_color_clip_filmstrip(ui, state, mpv_arc);
        });

    // Top Left: Gallery Stills & LUT Library
    egui::SidePanel::left("ws_color_gallery")
        .resizable(true)
        .default_width(245.0)
        .min_width(195.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_color_gallery_and_luts(ui, state);
        });

    // Top Right: Interactive Color Grading Node Graph
    egui::SidePanel::right("ws_color_nodes")
        .resizable(true)
        .default_width(310.0)
        .min_width(245.0)
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(5, 4)),
        )
        .show(ctx, |ui| {
            render_color_node_graph_panel(ui, state);
        });

    // Top Center: Color Viewer + Compare/Bypass Toolbar
    egui::CentralPanel::default()
        .frame(
            egui::Frame::new()
                .fill(GRAPHITE_CANVAS)
                .inner_margin(egui::Margin::symmetric(2, 4)),
        )
        .show(ctx, |ui| {
            ui.horizontal(|ui| {
                if let Some(clip) = state.selected_video_clip_mut() {
                    if tab_chip(ui, "◧ Compare Original", clip.color_graph.compare_split) {
                        clip.color_graph.compare_split = !clip.color_graph.compare_split;
                    }
                    if tab_chip(ui, "⊘ Bypass Grade", clip.color_graph.bypass_all) {
                        clip.color_graph.bypass_all = !clip.color_graph.bypass_all;
                    }
                }
                ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                    let seq = state.project.active_seq_mut();
                    egui::ComboBox::from_id_salt("color_space_combo")
                        .selected_text(seq.color_space.label())
                        .show_ui(ui, |ui| {
                            for cs in ColorSpace::ALL {
                                ui.selectable_value(&mut seq.color_space, cs, cs.label());
                            }
                        });
                });
            });
            ui.add_space(3.0);
            render_center_preview_card(ui, state, mpv_arc, mpv_telemetry, mpv_error, true);
        });
}

fn render_color_gallery_and_luts(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.label(
            RichText::new("Gallery Stills & 3D LUTs")
                .strong()
                .color(CHALK_WHITE)
                .size(12.0),
        );
        ui.add_space(4.0);
        ui.horizontal(|ui| {
            ui.add(
                egui::TextEdit::singleline(&mut state.new_still_name)
                    .desired_width((ui.available_width() - 80.0).max(80.0))
                    .hint_text("Look name…"),
            );
            if ui
                .add(
                    egui::Button::new(RichText::new("Grab Still").strong().color(ON_LIME))
                        .fill(ELECTRIC_LIME),
                )
                .clicked()
            {
                state.save_current_grade_as_still();
            }
        });
        ui.add_space(6.0);

        let stills = state.project.gallery_stills.clone();
        egui::ScrollArea::vertical()
            .id_salt("color_stills_scroll")
            .max_height((ui.available_height() * 0.45).max(80.0))
            .show(ui, |ui| {
                if stills.is_empty() {
                    ui.label(
                        RichText::new("No stills created — click Grab Still to save a grading preset.")
                            .color(SLATE_DIM)
                            .size(10.5),
                    );
                } else {
                    for s in stills {
                        ui.horizontal(|ui| {
                            if ui
                                .add_sized(
                                    [ui.available_width() - 26.0, 22.0],
                                    egui::Button::new(
                                        RichText::new(format!("◎ Apply '{}'", s.name))
                                            .color(CHALK_WHITE)
                                            .size(10.5),
                                    )
                                    .fill(ELEVATED_CTRL),
                                )
                                .clicked()
                            {
                                state.push_undo_snapshot();
                                if let Some(c) = state.selected_video_clip_mut() {
                                    c.color_graph = s.graph.clone();
                                    state.status_banner = format!("Applied grade still '{}'", s.name);
                                }
                            }
                            if ui.small_button("✕").clicked() {
                                state.project.gallery_stills.retain(|x| x.id != s.id);
                            }
                        });
                        ui.add_space(2.0);
                    }
                }
            });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(4.0);
        ui.label(
            RichText::new("One-Tap Cinematic Looks (12)")
                .strong()
                .color(TRACK_TITLE_AMBER)
                .size(11.0),
        );
        ui.add_space(3.0);
        let look_node_idx = state.selected_color_node_idx;
        let looks: [(&str, fn(&mut ColorNode)); 12] = [
            ("Teal & Orange", |n| {
                n.contrast = 1.18;
                n.saturation = 1.15;
                n.vibrance = 0.20;
                n.split_shadow_hue = 200.0;
                n.split_shadow_amt = 0.45;
                n.split_highlight_hue = 36.0;
                n.split_highlight_amt = 0.40;
            }),
            ("Kodak 2383", |n| {
                n.contrast = 1.24;
                n.saturation = 1.08;
                n.temperature = 0.14;
                n.split_shadow_hue = 215.0;
                n.split_shadow_amt = 0.28;
                n.split_highlight_hue = 44.0;
                n.split_highlight_amt = 0.26;
                n.vignette_strength = 0.22;
            }),
            ("Fuji Eterna", |n| {
                n.contrast = 0.96;
                n.saturation = 0.90;
                n.tint = -0.10;
                n.shadows = 0.14;
                n.split_shadow_hue = 165.0;
                n.split_shadow_amt = 0.24;
            }),
            ("Noir B&W", |n| {
                n.saturation = 0.0;
                n.contrast = 1.42;
                n.clarity = 0.35;
                n.vignette_strength = 0.38;
            }),
            ("Cyber Neon", |n| {
                n.contrast = 1.28;
                n.saturation = 1.35;
                n.vibrance = 0.35;
                n.split_shadow_hue = 275.0;
                n.split_shadow_amt = 0.50;
                n.split_highlight_hue = 185.0;
                n.split_highlight_amt = 0.42;
            }),
            ("Golden Hour", |n| {
                n.temperature = 0.38;
                n.exposure = 0.12;
                n.saturation = 1.16;
                n.split_highlight_hue = 40.0;
                n.split_highlight_amt = 0.45;
            }),
            ("Arctic Blue", |n| {
                n.temperature = -0.36;
                n.contrast = 1.12;
                n.dehaze = 0.24;
                n.split_shadow_hue = 210.0;
                n.split_shadow_amt = 0.40;
            }),
            ("Vintage 70s", |n| {
                n.contrast = 0.92;
                n.saturation = 0.86;
                n.temperature = 0.24;
                n.shadows = 0.20;
                n.vignette_strength = 0.30;
            }),
            ("Bleach Bypass", |n| {
                n.saturation = 0.48;
                n.contrast = 1.46;
                n.clarity = 0.45;
                n.dehaze = 0.22;
            }),
            ("Emerald Cinema", |n| {
                n.contrast = 1.16;
                n.tint = -0.18;
                n.split_shadow_hue = 155.0;
                n.split_shadow_amt = 0.38;
                n.split_highlight_hue = 48.0;
                n.split_highlight_amt = 0.20;
            }),
            ("Warm Portrait", |n| {
                n.temperature = 0.18;
                n.vibrance = 0.22;
                n.clarity = -0.12;
                n.highlights = -0.10;
            }),
            ("Moody Matte", |n| {
                n.contrast = 0.94;
                n.exposure = -0.14;
                n.saturation = 0.78;
                n.shadows = 0.18;
                n.vignette_strength = 0.32;
            }),
        ];
        ui.horizontal_wrapped(|ui| {
            for (name, apply_fn) in looks {
                if ui
                    .small_button(RichText::new(name).color(CHALK_WHITE).size(9.5))
                    .clicked()
                {
                    state.push_undo_snapshot();
                    if let Some(c) = state.selected_video_clip_mut() {
                        if c.color_graph.nodes.is_empty() {
                            c.color_graph
                                .nodes
                                .push(ColorNode::new_corrector(0, "01 Primary"));
                        }
                        let idx = look_node_idx.min(c.color_graph.nodes.len() - 1);
                        let label = c.color_graph.nodes[idx].label.clone();
                        let mut fresh = ColorNode::new_corrector(idx, label);
                        apply_fn(&mut fresh);
                        c.color_graph.nodes[idx] = fresh;
                        state.status_banner = format!("Applied '{name}' cinematic look");
                    }
                }
            }
        });

        ui.add_space(6.0);
        ui.separator();
        ui.add_space(5.0);

        ui.horizontal(|ui| {
            ui.label(
                RichText::new(".cube 3D LUT Library")
                    .strong()
                    .color(ELECTRIC_LIME)
                    .size(11.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui.small_button("+ Import .cube").clicked() {
                    if let Some(p) = rfd::FileDialog::new()
                        .add_filter("3D LUT", &["cube", "3dl"])
                        .pick_file()
                    {
                        let s = p.to_string_lossy().to_string();
                        if !state.project.lut_library.contains(&s) {
                            state.project.lut_library.push(s.clone());
                        }
                        let idx = state.selected_color_node_idx;
                        if let Some(c) = state.selected_video_clip_mut() {
                            if let Some(node) = c.color_graph.nodes.get_mut(idx) {
                                node.lut_path = Some(s);
                            }
                        }
                        state.status_banner = "Loaded & applied .cube 3D LUT".to_string();
                    }
                }
            });
        });

        let luts = state.project.lut_library.clone();
        let node_idx = state.selected_color_node_idx;
        egui::ScrollArea::vertical()
            .id_salt("color_luts_scroll")
            .show(ui, |ui| {
                if ui.small_button("Clear Node LUT").clicked() {
                    if let Some(c) = state.selected_video_clip_mut() {
                        if let Some(n) = c.color_graph.nodes.get_mut(node_idx) {
                            n.lut_path = None;
                        }
                    }
                }
                for lut in luts {
                    let fname = std::path::Path::new(&lut)
                        .file_name()
                        .and_then(|n| n.to_str())
                        .unwrap_or(&lut);
                    if ui
                        .add_sized(
                            [ui.available_width(), 22.0],
                            egui::Button::new(RichText::new(fname).color(CHALK_WHITE).size(10.5))
                                .fill(ELEVATED_CTRL),
                        )
                        .clicked()
                    {
                        if let Some(c) = state.selected_video_clip_mut() {
                            if let Some(n) = c.color_graph.nodes.get_mut(node_idx) {
                                n.lut_path = Some(lut.clone());
                            }
                        }
                        state.status_banner = format!("Applied LUT '{fname}'");
                    }
                    ui.add_space(2.0);
                }
            });
    });
}

fn render_color_node_graph_panel(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal(|ui| {
            ui.label(
                RichText::new("Color Nodes")
                    .strong()
                    .color(CHALK_WHITE)
                    .size(12.0),
            );
            ui.with_layout(egui::Layout::right_to_left(egui::Align::Center), |ui| {
                if ui
                    .small_button(RichText::new("+ Serial").color(ELECTRIC_LIME))
                    .clicked()
                {
                    state.add_serial_color_node();
                }
                if ui.small_button("Reset Node").clicked() {
                    let idx = state.selected_color_node_idx;
                    if let Some(c) = state.selected_video_clip_mut() {
                        if let Some(n) = c.color_graph.nodes.get_mut(idx) {
                            let label = n.label.clone();
                            *n = ColorNode::new_corrector(idx, label);
                        }
                    }
                }
            });
        });
        ui.add_space(4.0);

        let node_idx = state.selected_color_node_idx;
        let Some(clip_id) = state.selected_video_id() else {
            ui.label(RichText::new("No clip selected").color(SLATE_DIM));
            return;
        };
        let Some(clip) = state
            .project
            .active_seq_mut()
            .video_clips
            .iter_mut()
            .find(|c| c.id == clip_id)
        else {
            return;
        };
        if clip.color_graph.nodes.is_empty() {
            clip.color_graph
                .nodes
                .push(ColorNode::new_corrector(0, "01 Primary"));
        }
        let clamped_idx = node_idx.min(clip.color_graph.nodes.len() - 1);
        state.selected_color_node_idx = clamped_idx;

        let avail = ui.available_size();
        let canvas_h = (avail.y - 30.0).max(100.0);
        let (rect, _) =
            ui.allocate_exact_size(Vec2::new(avail.x, canvas_h), egui::Sense::hover());
        let p = ui.painter_at(rect);
        p.rect(
            rect,
            CornerRadius::same(4),
            Color32::from_rgb(0x10, 0x11, 0x14),
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        let src_pt = Pos2::new(rect.left() + 14.0, rect.center().y);
        let dst_pt = Pos2::new(rect.right() - 14.0, rect.center().y);
        p.circle_filled(src_pt, 4.5, TRACK_AUDIO_EMERALD);
        p.circle_filled(dst_pt, 4.5, ELECTRIC_LIME);

        let count = clip.color_graph.nodes.len();
        let node_w = 74.0;
        let node_h = 46.0;
        let spacing = ((rect.width() - 50.0) / (count as f32).max(1.0)).min(94.0);
        let mut prev_out = src_pt;

        for (i, node) in clip.color_graph.nodes.iter_mut().enumerate() {
            let cx = rect.left() + 34.0 + (i as f32 + 0.5) * spacing;
            let cy = rect.center().y;
            let nr = Rect::from_center_size(Pos2::new(cx, cy), Vec2::new(node_w, node_h));
            let in_pt = Pos2::new(nr.left(), nr.center().y);
            let out_pt = Pos2::new(nr.right(), nr.center().y);
            p.line_segment([prev_out, in_pt], Stroke::new(1.8_f32, SILVER_MUTED));
            prev_out = out_pt;

            let resp = ui.interact(
                nr,
                ui.make_persistent_id(format!("clr_node_{}", node.id)),
                egui::Sense::click(),
            );
            if resp.clicked() {
                state.selected_color_node_idx = i;
            }
            let is_sel = i == state.selected_color_node_idx;
            p.rect(
                nr,
                CornerRadius::same(4),
                if node.enabled { ELEVATED_CTRL } else { GRAPHITE_CANVAS },
                Stroke::new(
                    if is_sel { 2.0_f32 } else { 1.0_f32 },
                    if is_sel { PRO_CRIMSON } else { BORDER_HAIRLINE },
                ),
                StrokeKind::Inside,
            );
            p.text(
                Pos2::new(nr.center().x, nr.center().y - 6.0),
                Align2::CENTER_CENTER,
                format!("{:02}", i + 1),
                FontId::monospace(11.0),
                if is_sel { ELECTRIC_LIME } else { CHALK_WHITE },
            );
            p.text(
                Pos2::new(nr.center().x, nr.center().y + 10.0),
                Align2::CENTER_CENTER,
                if node.enabled { &node.label } else { "Bypassed" },
                FontId::proportional(8.5),
                if node.enabled { SILVER_MUTED } else { PRO_CRIMSON },
            );
        }
        p.line_segment([prev_out, dst_pt], Stroke::new(1.8_f32, SILVER_MUTED));

        ui.add_space(4.0);
        ui.horizontal(|ui| {
            let cur = state.selected_color_node_idx;
            if let Some(n) = clip.color_graph.nodes.get_mut(cur) {
                ui.checkbox(&mut n.enabled, "Active");
            }
            if cur > 0 && ui.small_button("◀").on_hover_text("Move Node Earlier").clicked() {
                clip.color_graph.nodes.swap(cur, cur - 1);
                state.selected_color_node_idx = cur - 1;
            }
            if cur + 1 < clip.color_graph.nodes.len()
                && ui.small_button("▶").on_hover_text("Move Node Later").clicked()
            {
                clip.color_graph.nodes.swap(cur, cur + 1);
                state.selected_color_node_idx = cur + 1;
            }
            if clip.color_graph.nodes.len() > 1
                && ui
                    .small_button(RichText::new("🗑").color(ERROR_CRIMSON))
                    .on_hover_text("Delete Selected Node")
                    .clicked()
            {
                clip.color_graph.nodes.remove(cur);
                state.selected_color_node_idx = cur.saturating_sub(1);
            }
        });
    });
}

fn render_color_clip_filmstrip(
    ui: &mut egui::Ui,
    state: &mut LumaCutState,
    mpv_arc: &Arc<Mutex<Option<MpvGpuPlayer>>>,
) {
    let placed = state.project.active_seq().placed_video_clips();
    egui::ScrollArea::horizontal()
        .id_salt("color_filmstrip_hscroll")
        .show(ui, |ui| {
            ui.horizontal(|ui| {
                for (i, p) in placed.iter().enumerate() {
                    let sel = matches!(&state.selection, Selection::Video(id) if id == &p.clip.id);
                    let graded = p.clip.color_graph.has_active_grade();
                    let label = format!(
                        "{:02} V{} • {}{}",
                        i + 1,
                        p.clip.track_index + 1,
                        p.clip.display_name,
                        if graded { " ◎" } else { "" }
                    );
                    let btn = egui::Button::new(
                        RichText::new(label)
                            .size(10.5)
                            .color(if sel { CHALK_WHITE } else { SILVER_MUTED }),
                    )
                    .fill(if sel { ELEVATED_CTRL } else { GRAPHITE_CANVAS })
                    .stroke(Stroke::new(
                        if sel { 1.6_f32 } else { 1.0_f32 },
                        if sel { PRO_CRIMSON } else { BORDER_HAIRLINE },
                    ))
                    .corner_radius(CornerRadius::same(4));
                    if ui.add(btn).clicked() {
                        state.selection = Selection::Video(p.clip.id.clone());
                        state.selected_color_node_idx = 0;
                        if let Ok(mut g) = mpv_arc.lock() {
                            state.scrub_to(p.start_ms + 50, false, g.as_mut());
                        }
                    }
                }
                if placed.is_empty() {
                    ui.label(
                        RichText::new("Add clips on the Media or Edit page to grade them here.")
                            .color(SLATE_DIM)
                            .size(11.0),
                    );
                }
            });
        });
}

fn render_color_bottom_deck(ui: &mut egui::Ui, state: &mut LumaCutState) {
    let avail_w = ui.available_width();
    let scopes_w = (avail_w * 0.34).clamp(260.0, 420.0);
    let tools_w = (avail_w - scopes_w - 8.0).max(340.0);

    ui.horizontal_top(|ui| {
        // Left: Color Wheels / Log-HDR / Curves / HSL Qualifier / Power Windows
        ui.allocate_ui(Vec2::new(tools_w, ui.available_height()), |ui| {
            studio_card_frame().show(ui, |ui| {
                ui.set_min_size(ui.available_size());
                ui.horizontal_wrapped(|ui| {
                    let tabs = [
                        (ColorToolTab::PrimaryWheels, "Primary Wheels"),
                        (ColorToolTab::LogHdr, "Log / HDR"),
                        (ColorToolTab::Curves, "Curves"),
                        (ColorToolTab::QualifierHsl, "Qualifier"),
                        (ColorToolTab::HslSecondary, "8-Band HSL"),
                        (ColorToolTab::SplitToningOptics, "Split Tone & Optics"),
                        (ColorToolTab::PowerWindows, "Power Windows"),
                    ];
                    for (t, lbl) in tabs {
                        if tab_chip(ui, lbl, state.color_tool_tab == t) {
                            state.color_tool_tab = t;
                        }
                    }
                });
                ui.add_space(6.0);

                let node_idx = state.selected_color_node_idx;
                let tool_tab = state.color_tool_tab;
                let mut sel_hsl_band = state.selected_hsl_band_idx.min(7);
                let Some(clip) = state.selected_video_clip_mut() else {
                    ui.label(RichText::new("Select a video clip above to start grading.").color(SLATE_DIM));
                    return;
                };
                if clip.color_graph.nodes.is_empty() {
                    clip.color_graph
                        .nodes
                        .push(ColorNode::new_corrector(0, "01 Primary"));
                }
                let clamped_idx = node_idx.min(clip.color_graph.nodes.len() - 1);
                let node = &mut clip.color_graph.nodes[clamped_idx];

                egui::ScrollArea::vertical()
                    .id_salt("color_tools_scroll")
                    .show(ui, |ui| match tool_tab {
                        ColorToolTab::PrimaryWheels => {
                            ui.horizontal(|ui| {
                                render_color_wheel_widget(ui, "Lift", &mut node.lift_rgb);
                                render_color_wheel_widget(ui, "Gamma", &mut node.gamma_rgb);
                                render_color_wheel_widget(ui, "Gain", &mut node.gain_rgb);
                                render_color_wheel_widget(ui, "Offset", &mut node.offset_rgb);
                            });
                            ui.add_space(6.0);
                            egui::Grid::new("primary_sliders_grid")
                                .num_columns(3)
                                .spacing([12.0, 4.0])
                                .show(ui, |ui| {
                                    ui.add(egui::Slider::new(&mut node.contrast, 0.3..=2.2).text("Contrast"));
                                    ui.add(egui::Slider::new(&mut node.pivot, 0.1..=0.9).text("Pivot"));
                                    ui.add(egui::Slider::new(&mut node.saturation, 0.0..=2.2).text("Sat"));
                                    ui.end_row();
                                    ui.add(egui::Slider::new(&mut node.temperature, -1.0..=1.0).text("Temp"));
                                    ui.add(egui::Slider::new(&mut node.tint, -1.0..=1.0).text("Tint"));
                                    ui.add(egui::Slider::new(&mut node.exposure, -2.0..=2.0).text("Exp EV"));
                                    ui.end_row();
                                });
                        }
                        ColorToolTab::LogHdr => {
                            ui.label(
                                RichText::new("HDR / Log Zone Grading")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(11.5),
                            );
                            ui.add(egui::Slider::new(&mut node.exposure, -2.0..=2.0).text("Global Exposure (EV)"));
                            ui.add(egui::Slider::new(&mut node.shadows, -1.0..=1.0).text("HDR Shadows"));
                            ui.add(egui::Slider::new(&mut node.highlights, -1.0..=1.0).text("HDR Highlights"));
                            ui.add(egui::Slider::new(&mut node.contrast, 0.3..=2.2).text("S-Curve Contrast"));
                            ui.add(egui::Slider::new(&mut node.pivot, 0.1..=0.9).text("Pivot Point"));
                            ui.add(egui::Slider::new(&mut node.temperature, -1.0..=1.0).text("White Balance Temp"));
                            ui.add(egui::Slider::new(&mut node.tint, -1.0..=1.0).text("White Balance Tint"));
                        }
                        ColorToolTab::Curves => {
                            render_interactive_curve_editor(ui, node);
                        }
                        ColorToolTab::QualifierHsl => {
                            render_hsl_qualifier_panel(ui, node);
                        }
                        ColorToolTab::HslSecondary => {
                            ui.horizontal(|ui| {
                                ui.label(
                                    RichText::new("8-Band Secondary HSL Mixer")
                                        .strong()
                                        .color(ELECTRIC_LIME)
                                        .size(11.5),
                                );
                                if ui.small_button("Reset Band").clicked() {
                                    node.hsl_bands[sel_hsl_band] = [0.0, 0.0, 0.0];
                                }
                                if ui.small_button("Reset All 8 Bands").clicked() {
                                    node.hsl_bands = [[0.0; 3]; 8];
                                }
                            });
                            ui.add_space(4.0);
                            ui.horizontal_wrapped(|ui| {
                                for (idx, name) in HSL_BAND_LABELS.iter().enumerate() {
                                    if tab_chip(ui, name, sel_hsl_band == idx) {
                                        sel_hsl_band = idx;
                                    }
                                }
                            });
                            ui.add_space(6.0);
                            let band_name = HSL_BAND_LABELS[sel_hsl_band];
                            let band = &mut node.hsl_bands[sel_hsl_band];
                            ui.add(
                                egui::Slider::new(&mut band[0], -30.0..=30.0)
                                    .text(format!("{band_name} Hue (°)")),
                            );
                            ui.add(
                                egui::Slider::new(&mut band[1], -1.0..=1.0)
                                    .text(format!("{band_name} Saturation")),
                            );
                            ui.add(
                                egui::Slider::new(&mut band[2], -1.0..=1.0)
                                    .text(format!("{band_name} Luminance")),
                            );
                        }
                        ColorToolTab::SplitToningOptics => {
                            ui.label(
                                RichText::new("Pro Optics & Dual Split Toning")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(11.5),
                            );
                            ui.add_space(4.0);
                            egui::Grid::new("optics_split_grid")
                                .num_columns(2)
                                .spacing([14.0, 4.0])
                                .show(ui, |ui| {
                                    ui.add(egui::Slider::new(&mut node.vibrance, -1.0..=1.0).text("Vibrance"));
                                    ui.add(egui::Slider::new(&mut node.clarity, -1.0..=1.0).text("Clarity"));
                                    ui.end_row();
                                    ui.add(egui::Slider::new(&mut node.dehaze, -1.0..=1.0).text("Dehaze"));
                                    ui.add(egui::Slider::new(&mut node.vignette_strength, 0.0..=1.0).text("Vignette"));
                                    ui.end_row();
                                    ui.add(egui::Slider::new(&mut node.split_shadow_hue, 0.0..=360.0).text("Shadow Hue °"));
                                    ui.add(egui::Slider::new(&mut node.split_shadow_amt, 0.0..=1.0).text("Shadow Tint Amt"));
                                    ui.end_row();
                                    ui.add(egui::Slider::new(&mut node.split_highlight_hue, 0.0..=360.0).text("Highlight Hue °"));
                                    ui.add(egui::Slider::new(&mut node.split_highlight_amt, 0.0..=1.0).text("Highlight Amt"));
                                    ui.end_row();
                                    ui.add(egui::Slider::new(&mut node.split_balance, -1.0..=1.0).text("Split Balance"));
                                    if ui.small_button("Reset Optics & Split").clicked() {
                                        node.vibrance = 0.0;
                                        node.clarity = 0.0;
                                        node.dehaze = 0.0;
                                        node.vignette_strength = 0.0;
                                        node.split_shadow_amt = 0.0;
                                        node.split_highlight_amt = 0.0;
                                        node.split_balance = 0.0;
                                    }
                                    ui.end_row();
                                });
                        }
                        ColorToolTab::PowerWindows => {
                            ui.label(
                                RichText::new("Power Windows & Mask Vignette")
                                    .strong()
                                    .color(ELECTRIC_LIME)
                                    .size(11.5),
                            );
                            ui.horizontal_wrapped(|ui| {
                                for shape in PowerWindowShape::ALL {
                                    if tab_chip(ui, shape.label(), node.window_shape == shape) {
                                        node.window_shape = shape;
                                    }
                                }
                            });
                            ui.add_space(6.0);
                            ui.add(egui::Slider::new(&mut node.window_feather, 0.0..=1.0).text("Mask Feather"));
                            ui.checkbox(&mut node.window_invert, "Invert Power Window Mask");
                        }
                    });
                state.selected_hsl_band_idx = sel_hsl_band;
            });
        });

        ui.add_space(6.0);

        // Right: Live Scopes (RGB Parade, Waveform, Vectorscope, Histogram)
        ui.allocate_ui(Vec2::new(scopes_w, ui.available_height()), |ui| {
            render_live_video_scopes(ui, state);
        });
    });
}

fn render_color_wheel_widget(ui: &mut egui::Ui, label: &str, rgb: &mut [f32; 3]) {
    ui.vertical(|ui| {
        ui.horizontal(|ui| {
            ui.label(RichText::new(label).strong().color(CHALK_WHITE).size(10.5));
            if ui.small_button("↺").on_hover_text("Reset wheel").clicked() {
                *rgb = [0.0, 0.0, 0.0];
            }
        });
        let size = 94.0;
        let (rect, resp) = ui.allocate_exact_size(Vec2::splat(size), egui::Sense::click_and_drag());
        let painter = ui.painter_at(rect);
        let center = rect.center();
        let rad = size * 0.44;

        painter.circle(
            center,
            rad,
            Color32::from_rgb(0x14, 0x16, 0x1B),
            Stroke::new(1.5_f32, BORDER_HAIRLINE),
        );
        // Subtle RGB color ring dots around perimeter
        for deg in (0..360).step_by(15) {
            let a = (deg as f32).to_radians();
            let pt = Pos2::new(center.x + a.cos() * (rad - 3.0), center.y + a.sin() * (rad - 3.0));
            let col = hsv_to_color32(deg as f32 / 360.0, 0.85, 0.85);
            painter.circle_filled(pt, 2.2, col);
        }
        // Crosshairs
        painter.line_segment(
            [Pos2::new(center.x - rad, center.y), Pos2::new(center.x + rad, center.y)],
            Stroke::new(0.8_f32, Color32::from_rgba_unmultiplied(0x5E, 0x65, 0x73, 90)),
        );
        painter.line_segment(
            [Pos2::new(center.x, center.y - rad), Pos2::new(center.x, center.y + rad)],
            Stroke::new(0.8_f32, Color32::from_rgba_unmultiplied(0x5E, 0x65, 0x73, 90)),
        );

        if resp.dragged() || resp.clicked() {
            if let Some(pos) = resp.interact_pointer_pos() {
                let dx = ((pos.x - center.x) / rad).clamp(-1.0, 1.0);
                let dy = ((pos.y - center.y) / rad).clamp(-1.0, 1.0);
                // Map wheel XY into RGB delta (-0.45..0.45)
                rgb[0] = (dx * 0.42 - dy * 0.18).clamp(-0.45, 0.45);
                rgb[1] = (-dy * 0.35).clamp(-0.45, 0.45);
                rgb[2] = (-dx * 0.42 + dy * 0.22).clamp(-0.45, 0.45);
            }
        }

        let dot_x = center.x + ((rgb[0] - rgb[2]) / 0.84).clamp(-1.0, 1.0) * (rad - 6.0);
        let dot_y = center.y + (-rgb[1] / 0.35).clamp(-1.0, 1.0) * (rad - 6.0);
        painter.circle(
            Pos2::new(dot_x, dot_y),
            5.0,
            ELECTRIC_LIME,
            Stroke::new(1.5_f32, Color32::BLACK),
        );
        ui.label(
            RichText::new(format!("R{:+.2} G{:+.2} B{:+.2}", rgb[0], rgb[1], rgb[2]))
                .monospace()
                .color(SILVER_MUTED)
                .size(8.5),
        );
    });
}

fn render_interactive_curve_editor(ui: &mut egui::Ui, node: &mut ColorNode) {
    ui.horizontal(|ui| {
        let (rect, resp) = ui.allocate_exact_size(Vec2::new(220.0, 138.0), egui::Sense::click_and_drag());
        let p = ui.painter_at(rect);
        p.rect(
            rect,
            CornerRadius::same(4),
            Color32::from_rgb(0x10, 0x11, 0x14),
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );
        // 4x4 grid + diagonal reference
        for i in 1..4 {
            let fx = rect.left() + rect.width() * (i as f32 / 4.0);
            let fy = rect.top() + rect.height() * (i as f32 / 4.0);
            p.line_segment([Pos2::new(fx, rect.top()), Pos2::new(fx, rect.bottom())], Stroke::new(0.7_f32, BORDER_HAIRLINE));
            p.line_segment([Pos2::new(rect.left(), fy), Pos2::new(rect.right(), fy)], Stroke::new(0.7_f32, BORDER_HAIRLINE));
        }
        p.line_segment(
            [Pos2::new(rect.left(), rect.bottom()), Pos2::new(rect.right(), rect.top())],
            Stroke::new(1.0_f32, SLATE_DIM),
        );

        let pts: Vec<Pos2> = (0..5)
            .map(|i| {
                let x = rect.left() + (i as f32 / 4.0) * rect.width();
                let y = rect.bottom() - node.master_curve[i].clamp(0.0, 1.0) * rect.height();
                Pos2::new(x, y)
            })
            .collect();
        for w in pts.windows(2) {
            p.line_segment([w[0], w[1]], Stroke::new(2.0_f32, ELECTRIC_LIME));
        }
        for pt in &pts {
            p.circle(*pt, 4.5, CHALK_WHITE, Stroke::new(1.5_f32, PRO_CRIMSON));
        }

        if resp.dragged() || resp.clicked() {
            if let Some(pos) = resp.interact_pointer_pos() {
                let norm_x = ((pos.x - rect.left()) / rect.width()).clamp(0.0, 1.0);
                let idx = (norm_x * 4.0).round() as usize;
                let norm_y = ((rect.bottom() - pos.y) / rect.height()).clamp(0.0, 1.0);
                node.master_curve[idx.min(4)] = norm_y;
            }
        }

        ui.vertical(|ui| {
            ui.label(RichText::new("Master Tone Curve").strong().color(CHALK_WHITE).size(11.0));
            ui.label(RichText::new("Drag any of the 5 spline points directly on the graph.").color(SILVER_MUTED).size(10.0));
            ui.add_space(4.0);
            if ui.small_button("Film S-Curve").clicked() {
                node.master_curve = [0.02, 0.20, 0.50, 0.80, 0.98];
            }
            if ui.small_button("Matte Lifted Blacks").clicked() {
                node.master_curve = [0.08, 0.27, 0.52, 0.77, 0.95];
            }
            if ui.small_button("High Punch Contrast").clicked() {
                node.master_curve = [0.0, 0.15, 0.50, 0.86, 1.0];
            }
            if ui.small_button("Reset Linear").clicked() {
                node.master_curve = [0.0, 0.25, 0.50, 0.75, 1.0];
            }
        });
    });
}

/// HSL Qualifier + Matte Finesse panel modeled directly on Screenshot 4!
fn render_hsl_qualifier_panel(ui: &mut egui::Ui, node: &mut ColorNode) {
    ui.horizontal_top(|ui| {
        ui.vertical(|ui| {
            ui.set_width((ui.available_width() - 185.0).max(200.0));
            ui.checkbox(&mut node.qualifier_enabled, "Enable HSL Qualifier");
            draw_gradient_bar(ui, "Hue", true);
            ui.horizontal(|ui| {
                ui.add(egui::DragValue::new(&mut node.qual_hue_center).range(0.0..=100.0).prefix("Center "));
                ui.add(egui::DragValue::new(&mut node.qual_hue_width).range(1.0..=100.0).prefix("Width "));
                ui.add(egui::DragValue::new(&mut node.qual_hue_soft).range(0.0..=100.0).prefix("Soft "));
            });
            ui.add_space(4.0);
            draw_gradient_bar(ui, "Saturation", false);
            ui.horizontal(|ui| {
                ui.add(egui::DragValue::new(&mut node.qual_sat_low).range(0.0..=100.0).prefix("Low "));
                ui.add(egui::DragValue::new(&mut node.qual_sat_high).range(0.0..=100.0).prefix("High "));
            });
            ui.add_space(4.0);
            draw_gradient_bar(ui, "Luminance", false);
            ui.horizontal(|ui| {
                ui.add(egui::DragValue::new(&mut node.qual_luma_low).range(0.0..=100.0).prefix("Low "));
                ui.add(egui::DragValue::new(&mut node.qual_luma_high).range(0.0..=100.0).prefix("High "));
            });
        });

        ui.separator();

        ui.vertical(|ui| {
            ui.label(RichText::new("Matte Finesse").strong().color(CHALK_WHITE).size(11.0));
            ui.add(egui::Slider::new(&mut node.matte_blur, 0.0..=20.0).text("Blur"));
            ui.add(egui::Slider::new(&mut node.window_feather, 0.0..=1.0).text("Clean"));
            ui.checkbox(&mut node.window_invert, "Invert Matte");
        });
    });
}

fn draw_gradient_bar(ui: &mut egui::Ui, title: &str, rainbow: bool) {
    ui.label(RichText::new(title).color(SILVER_MUTED).size(10.0));
    let (rect, _) = ui.allocate_exact_size(Vec2::new(ui.available_width().min(320.0), 12.0), egui::Sense::hover());
    let p = ui.painter_at(rect);
    let steps = 28usize;
    let sw = rect.width() / steps as f32;
    for s in 0..steps {
        let f = s as f32 / (steps as f32 - 1.0);
        let col = if rainbow {
            hsv_to_color32(f, 0.85, 0.85)
        } else if title == "Saturation" {
            let g = (110.0 + f * 120.0) as u8;
            Color32::from_rgb((110.0 - f * 40.0) as u8, g, (110.0 - f * 70.0) as u8)
        } else {
            let v = (35.0 + f * 185.0) as u8;
            Color32::from_rgb(v, v, v)
        };
        p.rect_filled(
            Rect::from_min_size(Pos2::new(rect.left() + s as f32 * sw, rect.top()), Vec2::new(sw + 1.0, rect.height())),
            CornerRadius::ZERO,
            col,
        );
    }
    p.rect_stroke(rect, CornerRadius::same(2), Stroke::new(1.0_f32, BORDER_HAIRLINE), StrokeKind::Inside);
}

/// Live Video Scopes Panel (RGB Parade, Waveform, Vectorscope, Histogram) reflecting live ColorNode grading.
fn render_live_video_scopes(ui: &mut egui::Ui, state: &mut LumaCutState) {
    studio_card_frame().show(ui, |ui| {
        ui.set_min_size(ui.available_size());
        ui.horizontal_wrapped(|ui| {
            ui.label(RichText::new("Scopes").strong().color(CHALK_WHITE).size(11.0));
            for (sc, lbl) in [
                (ScopeKind::RgbParade, "Parade"),
                (ScopeKind::Waveform, "Wave"),
                (ScopeKind::Vectorscope, "Vector"),
                (ScopeKind::Histogram, "Histo"),
            ] {
                if tab_chip(ui, lbl, state.active_scope == sc) {
                    state.active_scope = sc;
                }
            }
        });
        ui.add_space(5.0);

        let node = state
            .selected_video_clip()
            .and_then(|c| c.color_graph.nodes.get(state.selected_color_node_idx).or_else(|| c.color_graph.nodes.first()))
            .cloned()
            .unwrap_or_else(|| ColorNode::new_corrector(0, "01"));

        let avail = ui.available_size();
        let (rect, _) = ui.allocate_exact_size(Vec2::new(avail.x, avail.y.max(120.0)), egui::Sense::hover());
        let p = ui.painter_at(rect);
        p.rect(
            rect,
            CornerRadius::same(4),
            Color32::from_rgb(0x0B, 0x0C, 0x0F),
            Stroke::new(1.0_f32, BORDER_HAIRLINE),
            StrokeKind::Inside,
        );

        // IRE graticule lines (0, 25, 50, 75, 100)
        for i in 1..4 {
            let y = rect.top() + rect.height() * (i as f32 / 4.0);
            p.line_segment([Pos2::new(rect.left(), y), Pos2::new(rect.right(), y)], Stroke::new(0.8_f32, Color32::from_rgba_unmultiplied(0x3B, 0x41, 0x4E, 100)));
        }

        let phase = (state.playhead_ms as f32) * 0.002;
        let r_gain = (1.0 + node.gain_rgb[0] + node.temperature * 0.35 + node.exposure * 0.25).clamp(0.2, 1.8);
        let g_gain = (1.0 + node.gain_rgb[1] - node.tint * 0.25 + node.exposure * 0.25).clamp(0.2, 1.8);
        let b_gain = (1.0 + node.gain_rgb[2] - node.temperature * 0.35 + node.exposure * 0.25).clamp(0.2, 1.8);

        match state.active_scope {
            ScopeKind::RgbParade => {
                let ch_w = rect.width() / 3.0;
                let channels = [
                    (0, r_gain, node.lift_rgb[0], Color32::from_rgb(0xEF, 0x44, 0x44)),
                    (1, g_gain, node.lift_rgb[1], Color32::from_rgb(0x22, 0xC5, 0x5E)),
                    (2, b_gain, node.lift_rgb[2], Color32::from_rgb(0x3B, 0x82, 0xF6)),
                ];
                for (ci, gain, lift, col) in channels {
                    let x0 = rect.left() + ci as f32 * ch_w + 4.0;
                    let cols = 22usize;
                    let step = (ch_w - 8.0) / cols as f32;
                    for s in 0..cols {
                        let f = s as f32 / cols as f32;
                        let base = 0.25 + 0.45 * ((f * 5.2 + phase + ci as f32).sin() * 0.5 + 0.5);
                        let lo = ((base * 0.55 + lift * 0.3) * node.contrast).clamp(0.05, 0.92);
                        let hi = ((base * gain) * node.contrast).clamp(lo + 0.05, 0.97);
                        let x = x0 + s as f32 * step;
                        p.line_segment(
                            [
                                Pos2::new(x, rect.bottom() - lo * rect.height()),
                                Pos2::new(x, rect.bottom() - hi * rect.height()),
                            ],
                            Stroke::new(2.0_f32, col),
                        );
                    }
                }
            }
            ScopeKind::Waveform => {
                let cols = 52usize;
                let step = rect.width() / cols as f32;
                let avg = (r_gain + g_gain + b_gain) / 3.0;
                for s in 0..cols {
                    let f = s as f32 / cols as f32;
                    let wave = 0.2 + 0.5 * ((f * 7.0 + phase).sin() * 0.5 + 0.5);
                    let hi = (wave * avg * node.contrast).clamp(0.08, 0.96);
                    let lo = (hi * 0.35).clamp(0.04, hi - 0.04);
                    let x = rect.left() + s as f32 * step + 1.0;
                    p.line_segment(
                        [
                            Pos2::new(x, rect.bottom() - lo * rect.height()),
                            Pos2::new(x, rect.bottom() - hi * rect.height()),
                        ],
                        Stroke::new(1.8_f32, Color32::from_rgba_unmultiplied(0xC8, 0xFF, 0x00, 175)),
                    );
                }
            }
            ScopeKind::Vectorscope => {
                let c = rect.center();
                let rad = rect.height().min(rect.width()) * 0.43;
                p.circle_stroke(c, rad, Stroke::new(1.0_f32, BORDER_HAIRLINE));
                p.circle_stroke(c, rad * 0.5, Stroke::new(0.8_f32, Color32::from_rgba_unmultiplied(0x3B, 0x41, 0x4E, 100)));
                // Skin-tone line
                let skin_a = (-123.0_f32).to_radians();
                p.line_segment(
                    [c, Pos2::new(c.x + skin_a.cos() * rad, c.y + skin_a.sin() * rad)],
                    Stroke::new(1.0_f32, TRACK_TITLE_AMBER),
                );
                let sat = node.saturation.clamp(0.0, 2.2) * 0.45;
                for i in 0..36 {
                    let a = (i as f32 * 0.31 + phase + node.temperature) % std::f32::consts::TAU;
                    let d = rad * sat * (0.35 + 0.55 * ((i as f32 * 1.7).sin().abs()));
                    let pt = Pos2::new(
                        c.x + a.cos() * d + node.temperature * 14.0,
                        c.y + a.sin() * d - node.tint * 14.0,
                    );
                    p.circle_filled(pt, 2.2, TRACK_OVERLAY_CYAN);
                }
            }
            ScopeKind::Histogram => {
                let bins = 32usize;
                let bw = rect.width() / bins as f32;
                for b in 0..bins {
                    let f = b as f32 / bins as f32;
                    let bell = (-((f - (0.48 + node.exposure * 0.12)) * 3.4).powi(2)).exp();
                    let h = (bell * rect.height() * 0.85 * node.contrast.clamp(0.5, 1.4)).clamp(4.0, rect.height() - 6.0);
                    let r = Rect::from_min_max(
                        Pos2::new(rect.left() + b as f32 * bw + 1.0, rect.bottom() - h),
                        Pos2::new(rect.left() + (b + 1) as f32 * bw - 1.0, rect.bottom()),
                    );
                    p.rect_filled(r, CornerRadius::ZERO, Color32::from_rgba_unmultiplied(0xEC, 0xEE, 0xF2, 130));
                }
            }
        }
    });
}

fn ensure_clip_selected_for_grade_or_vfx(state: &mut LumaCutState) {
    if state.selected_video_id().is_none() {
        if let Some(first_id) = state
            .project
            .active_seq()
            .video_clips
            .first()
            .map(|c| c.id.clone())
        {
            state.selection = Selection::Video(first_id);
        }
    }
}

fn hsv_to_color32(h: f32, s: f32, v: f32) -> Color32 {
    let h6 = (h.rem_euclid(1.0)) * 6.0;
    let c = v * s;
    let x = c * (1.0 - ((h6 % 2.0) - 1.0).abs());
    let m = v - c;
    let (r, g, b) = match h6 as i32 {
        0 => (c, x, 0.0),
        1 => (x, c, 0.0),
        2 => (0.0, c, x),
        3 => (0.0, x, c),
        4 => (x, 0.0, c),
        _ => (c, 0.0, x),
    };
    Color32::from_rgb(
        ((r + m) * 255.0) as u8,
        ((g + m) * 255.0) as u8,
        ((b + m) * 255.0) as u8,
    )
}

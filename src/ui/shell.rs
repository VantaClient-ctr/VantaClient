//! Górny pasek, powiadomienia i obsługa okna bez systemowej ramki.
use super::{theme::*, widgets::*, TOP};
use crate::app::{App, Page};
use eframe::egui::{self, pos2, vec2, Align2, Color32, CornerRadius, Id, Rect, Sense, Ui, ViewportCommand};
use egui_phosphor::regular as ph;

const TABS: [(Page, &str); 4] =
    [(Page::Home, "Graj"), (Page::Instances, "Instancje"), (Page::Mods, "Mody"), (Page::Servers, "Serwery")];

pub fn top_bar(app: &mut App, ui: &mut Ui, screen: Rect, intro: f32) {
    let ctx = ui.ctx().clone();
    let bar = Rect::from_min_size(screen.min, vec2(screen.width(), TOP));
    let drag = ui.interact(bar, Id::new("drag"), Sense::click_and_drag());
    let maximized = ctx.input(|i| i.viewport().maximized.unwrap_or(false));
    if drag.drag_started_by(egui::PointerButton::Primary) {
        ctx.send_viewport_cmd(ViewportCommand::StartDrag);
    }
    if drag.double_clicked() {
        ctx.send_viewport_cmd(ViewportCommand::Maximized(!maximized));
    }

    // Logo z ekranu startowego odpływa na swoje miejsce w pasku.
    let m = &app.motion;
    let fly = ease((m.intro - 1.15) / 0.85);
    let from = screen.center() - vec2(0.0, 20.0);
    let to = pos2(screen.left() + 40.0, bar.center().y);
    let c = from + (to - from) * fly;
    let size = lerp(168.0, 32.0, fly);
    let reveal = (m.intro / 0.75).clamp(0.0, 1.0);
    let fill = if m.intro < 2.2 { ease((m.intro - 0.35) / 0.95) * 0.62 } else { m.level.x.clamp(0.1, 0.95) };
    let tilt = m.slosh[0].x * 0.9 + (1.0 - fly) * 0.10 * (m.intro * 5.0).sin() * (-m.intro * 1.6).exp();
    app.gfx.logo(ui.painter(), c, size, fill, tilt, reveal, 1.0);

    ui.scope(|ui| {
        ui.set_opacity(intro);
        if intro < 0.5 {
            return;
        }
        ui.painter().text(pos2(screen.left() + 66.0, bar.center().y), Align2::LEFT_CENTER, "Vanta Client", display(15.0), TEXT);

        let y = bar.center().y;
        let mut right = screen.right() - 14.0;
        for (glyph, tip, cmd) in [
            (ph::X, "Zamknij", ViewportCommand::Close),
            (if maximized { ph::CORNERS_IN } else { ph::SQUARE }, "Zmień rozmiar", ViewportCommand::Maximized(!maximized)),
            (ph::MINUS, "Zminimalizuj", ViewportCommand::Minimized(true)),
        ] {
            let r = Rect::from_center_size(pos2(right - 16.0, y), vec2(32.0, 32.0));
            let resp = ui.interact(r, Id::new(tip), Sense::click());
            resp.widget_info(|| egui::WidgetInfo::labeled(egui::WidgetType::Button, true, tip));
            let h = hover_t(ui, &resp);
            let bg = if glyph == ph::X { Color32::from_rgb(214, 48, 62) } else { Color32::from_white_alpha(34) };
            ui.painter().rect_filled(r, CornerRadius::same(10), bg.gamma_multiply(h));
            ui.painter().text(r.center(), Align2::CENTER_CENTER, glyph, icon(15.0), SOFT.lerp_to_gamma(TEXT, h));
            if resp.clicked() {
                ctx.send_viewport_cmd(cmd);
            }
            right -= 33.0;
        }
        right -= 12.0;

        account(app, ui, &mut right, y);

        for (page, glyph, tip) in [(Page::Settings, ph::GEAR_SIX, "Ustawienia"), (Page::Console, ph::TERMINAL_WINDOW, "Konsola")] {
            let r = Rect::from_center_size(pos2(right - 20.0, y), vec2(40.0, 40.0));
            if icon_button(ui, &app.gfx, r, glyph, tip, app.page == page).clicked() {
                app.go(page);
            }
            right -= 46.0;
        }

        // Zakładki: soczewka goni wybraną pozycję i rozciąga się w ruchu.
        let lo = screen.left() + 208.0;
        let hi = right - 6.0;
        let w = ((hi - lo - 10.0) / 4.0).clamp(84.0, 98.0);
        let total = w * TABS.len() as f32 + 10.0;
        let cx = screen.center().x.clamp(lo + total / 2.0, (hi - total / 2.0).max(lo + total / 2.0));
        let pill = Rect::from_center_size(pos2(cx, y), vec2(total, 44.0));
        glass(ui, &app.gfx, pill, 22.0, 0.0);
        let active = TABS.iter().any(|t| t.0 == app.page);
        let show = ctx.animate_bool_with_time(Id::new("lens"), active, 0.2);
        let nav = app.motion.nav;
        let stretch = (nav.v.abs() * 2.2).min(26.0);
        let lens = Rect::from_center_size(
            pos2(pill.left() + 5.0 + w * (nav.x + 0.5), y),
            vec2(w + stretch, 34.0 - stretch * 0.18),
        );
        ui.scope(|ui| {
            ui.multiply_opacity(show);
            glass_fill(ui, &app.gfx, lens, 17.0, 1.0, 1.0, [1.0, 1.0, 1.0, 0.10]);
        });
        for (i, (page, name)) in TABS.iter().enumerate() {
            let r = Rect::from_min_size(pos2(pill.left() + 5.0 + w * i as f32, pill.top() + 4.0), vec2(w, 36.0));
            let resp = ui.interact(r, Id::new(("tab", i)), Sense::click());
            resp.widget_info(|| egui::WidgetInfo::selected(egui::WidgetType::SelectableLabel, true, app.page == *page, *name));
            let near = (1.0 - (nav.x - i as f32).abs()).clamp(0.0, 1.0) * show;
            let col = SOFT.lerp_to_gamma(TEXT, near.max(hover_t(ui, &resp)));
            ui.painter().text(r.center(), Align2::CENTER_CENTER, name, bold(14.5), col);
            if resp.has_focus() {
                ui.painter().rect_stroke(r, CornerRadius::same(16), (2.0, TEXT), egui::StrokeKind::Inside);
            }
            if resp.clicked() && app.modal.is_none() {
                app.go(*page);
            }
        }
    });
}

fn account(app: &mut App, ui: &mut Ui, right: &mut f32, y: f32) {
    let name = match (&app.session, app.restoring) {
        (Some(s), _) => s.name.clone(),
        (None, true) => "Łączę…".into(),
        (None, false) => "Zaloguj".into(),
    };
    let tw = ui.fonts_mut(|f| f.layout_no_wrap(name.clone(), bold(14.0), TEXT).size().x).min(120.0);
    let r = Rect::from_min_size(pos2(*right - tw - 54.0, y - 20.0), vec2(tw + 54.0, 40.0));
    let resp = ui.interact(r, Id::new("account"), Sense::click());
    resp.widget_info(|| egui::WidgetInfo::labeled(egui::WidgetType::Button, true, &name));
    let h = hover_t(ui, &resp);
    glass(ui, &app.gfx, r, 13.0, h);
    let head = Rect::from_center_size(pos2(r.left() + 22.0, y), vec2(24.0, 24.0));
    let skin = app.session.as_ref().and_then(|s| s.skin.clone());
    match skin.and_then(|u| app.image(&u)) {
        Some(t) => egui::Image::new(&t).corner_radius(6).paint_at(ui, head),
        None => {
            ui.painter().text(head.center(), Align2::CENTER_CENTER, ph::USER_CIRCLE, icon(23.0), SOFT);
        }
    }
    line(ui, pos2(r.left() + 41.0, y), Align2::LEFT_CENTER, &name, bold(14.0), TEXT, 120.0);
    if resp.clicked() && app.modal.is_none() {
        if app.session.is_some() {
            app.go(Page::Settings);
        } else if !app.restoring {
            app.login();
        }
    }
    *right = r.left() - 6.0;
}

pub fn toasts(app: &mut App, ctx: &egui::Context) {
    let screen = ctx.content_rect();
    let mut y = screen.top() + TOP + 8.0;
    let mut close = None;
    for (i, t) in app.toasts.iter().enumerate() {
        let age = t.born.elapsed().as_secs_f32();
        let life = if t.error { 8.0 } else { 4.0 };
        let a = ease(age / 0.35) * ((life - age) / 0.3).clamp(0.0, 1.0);
        let area = egui::Area::new(Id::new(("toast", i))).order(egui::Order::Tooltip).fixed_pos(screen.min);
        area.interactable(false).show(ctx, |ui| {
            ui.set_opacity(a);
            let g = ui.fonts_mut(|f| f.layout(t.text.clone(), body(14.5), TEXT, 340.0));
            let size = g.size() + vec2(62.0, 24.0);
            let r = Rect::from_min_size(pos2(screen.right() - 18.0 - size.x + (1.0 - a) * 40.0, y), size);
            glass_fill(ui, &app.gfx, r, 15.0, 0.0, 0.0, [0.03, 0.03, 0.04, 0.80]);
            let (glyph, c) = if t.error { (ph::WARNING, WARN) } else { (ph::CHECK_CIRCLE, color(app.gfx.frame.tint)) };
            ui.painter().text(pos2(r.left() + 16.0, r.center().y), Align2::LEFT_CENTER, glyph, icon(20.0), c);
            ui.painter().galley(pos2(r.left() + 46.0, r.top() + 12.0), g, TEXT);
            if ui.input(|i| i.pointer.primary_clicked() && i.pointer.interact_pos().is_some_and(|p| r.contains(p))) {
                close = Some(i);
            }
            y += (size.y + 8.0) * a;
        });
    }
    if let Some(i) = close {
        app.toasts.remove(i);
    }
}

/// Zmiana rozmiaru przez złapanie krawędzi, bo okno nie ma systemowej ramki.
pub fn resize_edges(ctx: &egui::Context) {
    use egui::{viewport::ResizeDirection as D, CursorIcon as C};
    let screen = ctx.content_rect();
    let (pos, pressed, maximized) =
        ctx.input(|i| (i.pointer.latest_pos(), i.pointer.primary_pressed(), i.viewport().maximized.unwrap_or(false)));
    let Some(p) = pos.filter(|p| screen.contains(*p) && !maximized) else { return };
    let e = 6.0;
    let (l, r) = (p.x < screen.left() + e, p.x > screen.right() - e);
    let (t, b) = (p.y < screen.top() + e, p.y > screen.bottom() - e);
    let (dir, cur) = match (l, r, t, b) {
        (true, _, true, _) => (D::NorthWest, C::ResizeNwSe),
        (_, true, true, _) => (D::NorthEast, C::ResizeNeSw),
        (true, _, _, true) => (D::SouthWest, C::ResizeNeSw),
        (_, true, _, true) => (D::SouthEast, C::ResizeNwSe),
        (true, ..) => (D::West, C::ResizeHorizontal),
        (_, true, ..) => (D::East, C::ResizeHorizontal),
        (_, _, true, _) => (D::North, C::ResizeVertical),
        (.., true) => (D::South, C::ResizeVertical),
        _ => return,
    };
    ctx.set_cursor_icon(cur);
    if pressed {
        ctx.send_viewport_cmd(ViewportCommand::BeginResize(dir));
    }
}

use super::{pages, theme::*, widgets::*};
use crate::app::{App, Page, Run};
use crate::core::model::Loader;
use crate::gfx::Tumbler;
use eframe::egui::{self, pos2, vec2, Align2, Id, Rect, Sense, Ui, UiBuilder};
use egui_phosphor::regular as ph;

const SHELF: f32 = 74.0;

pub fn tumbler(app: &App, ui: &Ui, screen: Rect, intro: f32) {
    let m = &app.motion;
    let vis = m.home.x.clamp(0.0, 1.0);
    let h = (screen.height() - super::TOP - SHELF - 30.0).max(100.0);
    let w = (screen.width() * 0.44).max(h * 0.86);
    let rise = (1.0 - intro) * 60.0;
    let x = screen.right() - w - 6.0 + (1.0 - vis) * 190.0;
    let rect = Rect::from_min_size(pos2(x, screen.top() + super::TOP + rise - 4.0), vec2(w, h + 8.0)).intersect(screen);
    app.gfx.tumbler(
        ui.painter(),
        Tumbler {
            rect,
            level: m.level.x.clamp(0.0, 1.0),
            look: vec2(m.look[0].x, m.look[1].x),
            slosh: vec2(m.slosh[0].x, m.slosh[1].x),
            alpha: vis * vis * intro,
        },
    );
}

pub fn show(app: &mut App, ui: &mut Ui, area: Rect) {
    let left = area.left() + 56.0;
    let col = (area.width() * 0.54).min(620.0);
    let Some(inst) = app.current().cloned() else {
        ui.painter().text(pos2(left, area.top() + 150.0), Align2::LEFT_TOP, "Czym gramy?", display(40.0), TEXT);
        let r = Rect::from_min_size(pos2(left, area.top() + 220.0), vec2(300.0, 60.0));
        ui.scope_builder(UiBuilder::new().max_rect(r), |ui| {
            if text_button(ui, &app.gfx, ph::PLUS, "Utwórz instancję", true).clicked() {
                pages::open_editor(app, None);
            }
        });
        return;
    };

    // Tytuł zmniejsza się tylko wtedy, gdy nazwa jest długa.
    let mid = area.top() + (area.height() - SHELF - 24.0) * 0.5;
    let mut size = 50.0;
    while size > 26.0 && ui.fonts_mut(|f| f.layout_no_wrap(inst.name.clone(), display(size), TEXT).size().x) > col - 20.0 {
        size -= 2.0;
    }
    line(ui, pos2(left - 2.0, mid - 62.0), Align2::LEFT_CENTER, &inst.name, display(size), TEXT, col);

    let mut x = left;
    for (glyph, s) in [
        (ph::CUBE, inst.version.clone()),
        (ph::STACK, inst.loader.label().into()),
        (ph::MEMORY, format!("{:.1} GB RAM", inst.ram_mb as f32 / 1024.0).replace(".0 ", " ").replace('.', ",")),
        (ph::CLOCK, inst.playtime()),
    ] {
        ui.painter().text(pos2(x, mid - 10.0), Align2::LEFT_CENTER, glyph, icon(17.0), DIM);
        x = line(ui, pos2(x + 22.0, mid - 10.0), Align2::LEFT_CENTER, &s, body(15.0), SOFT, 220.0).right() + 20.0;
    }

    play_button(app, ui, Rect::from_min_size(pos2(left, mid + 26.0), vec2(272.0, 64.0)));

    let mut r = Rect::from_min_size(pos2(left + 284.0, mid + 26.0), vec2(64.0, 64.0));
    if app.run == Run::Idle {
        if icon_button(ui, &app.gfx, r.shrink(4.0), ph::FOLDER_OPEN, "Otwórz folder gry", false).clicked() {
            pages::open_folder(app, app.settings.selected);
        }
        r = r.translate(vec2(62.0, 0.0));
        if icon_button(ui, &app.gfx, r.shrink(4.0), ph::PENCIL_SIMPLE, "Edytuj instancję", false).clicked() {
            pages::open_editor(app, Some(app.settings.selected));
        }
    } else {
        let tip = if matches!(app.run, Run::Playing { .. }) { "Zamknij grę" } else { "Przerwij pobieranie" };
        if icon_button(ui, &app.gfx, r.shrink(4.0), ph::STOP, tip, false).clicked() {
            app.stop();
        }
        r = r.translate(vec2(62.0, 0.0));
        if icon_button(ui, &app.gfx, r.shrink(4.0), ph::TERMINAL_WINDOW, "Zobacz konsolę", false).clicked() {
            app.go(Page::Console);
        }
    }

    let note = match &app.run {
        Run::Installing { .. } => "Szklanka napełnia się razem z postępem.",
        Run::Playing { .. } => "Miłej gry.",
        Run::Idle => match &app.session {
            None => "Bez konta Microsoft uruchomi się oficjalne demo. Nick zmienisz w ustawieniach.",
            Some(s) if s.offline => "Brak internetu. Zagrasz w świecie jednoosobowym.",
            Some(_) => "",
        },
    };
    ui.painter().text(pos2(left, mid + 112.0), Align2::LEFT_CENTER, note, body(14.0), DIM);

    shelf(app, ui, Rect::from_min_max(pos2(area.left(), area.bottom() - SHELF - 22.0), area.max));
}

fn play_button(app: &mut App, ui: &mut Ui, rect: Rect) {
    let resp = ui.interact(rect, Id::new("play"), Sense::click());
    let h = hover_t(ui, &resp);
    let press = ui.ctx().animate_bool_with_time(resp.id.with("p"), resp.is_pointer_button_down_on(), 0.09);
    let (text, level) = match &app.run {
        Run::Idle => ("Graj".to_owned(), 1.0),
        Run::Installing { stage, progress } => (format!("{stage}, {}%", (progress * 100.0) as u32), *progress),
        Run::Playing { since } => {
            let s = since.elapsed().as_secs();
            (format!("W grze {}:{:02}", s / 60, s % 60), 1.0)
        }
    };
    resp.widget_info(|| egui::WidgetInfo::labeled(egui::WidgetType::Button, true, &text));
    let level = ui.ctx().animate_value_with_time(Id::new("fill"), level, 0.5);
    let r = rect.shrink(press * 2.5).expand(h * 1.5 * (1.0 - press));
    app.gfx.liquid(ui.painter(), r, level, h, press, ui.opacity());

    let idle = app.run == Run::Idle;
    let font = if idle { display(19.0) } else { bold(16.0) };
    // Tekst jest ciemny nad napojem i jasny nad pustym szkłem.
    let edge = r.left() + r.width() * (level * 1.12 - 0.06);
    let paint = |clip: Rect, c| {
        let p = ui.painter().with_clip_rect(clip.intersect(ui.clip_rect()));
        if idle {
            p.text(pos2(r.center().x - 42.0, r.center().y), Align2::CENTER_CENTER, egui_phosphor::fill::PLAY, icon_fill(20.0), c);
            p.text(pos2(r.center().x + 14.0, r.center().y), Align2::CENTER_CENTER, &text, font.clone(), c);
        } else {
            p.text(r.center(), Align2::CENTER_CENTER, &text, font.clone(), c);
        }
    };
    paint(Rect::everything_left_of(edge), DARK);
    paint(Rect::everything_right_of(edge), TEXT);
    if resp.has_focus() {
        ui.painter().rect_stroke(rect.expand(4.0), 26, (2.0, TEXT), egui::StrokeKind::Outside);
    }
    if resp.clicked() && idle {
        app.motion.slosh[1].v += 1.4;
        app.play(app.settings.selected, None);
    }
}

/// Półka z instancjami. Kliknięcie zmienia to, co uruchomi przycisk „Graj”.
fn shelf(app: &mut App, ui: &mut Ui, rect: Rect) {
    ui.scope_builder(UiBuilder::new().max_rect(rect), |ui| {
        egui::ScrollArea::horizontal().auto_shrink(false).show(ui, |ui| {
            ui.horizontal(|ui| {
                ui.spacing_mut().item_spacing.x = 10.0;
                ui.add_space(46.0);
                for i in 0..app.instances.len() {
                    let (name, version, fabric) = {
                        let x = &app.instances[i];
                        (x.name.clone(), x.version.clone(), x.loader == Loader::Fabric)
                    };
                    let (r, resp) = ui.allocate_exact_size(vec2(196.0, SHELF), Sense::click());
                    let on = i == app.settings.selected;
                    resp.widget_info(|| egui::WidgetInfo::selected(egui::WidgetType::RadioButton, true, on, &name));
                    let sel = ui.ctx().animate_bool_with_time(resp.id.with("s"), on, 0.25);
                    let h = hover_t(ui, &resp);
                    let rr = r.translate(vec2(0.0, -3.0 * h.max(sel * 0.6)));
                    glass_fill(ui, &app.gfx, rr, 18.0, h.max(sel * 0.8), sel * 0.5, [0.0, 0.0, 0.0, 0.20]);
                    let c = pos2(rr.left() + 32.0, rr.center().y);
                    // Mały znak napełnia się tylko w wybranej instancji.
                    app.gfx.logo(ui.painter(), c, 30.0, 0.03 + 0.62 * sel, app.motion.slosh[0].x * sel, 1.0, ui.opacity() * (0.55 + 0.45 * sel.max(h)));
                    line(ui, pos2(rr.left() + 60.0, rr.center().y - 10.0), Align2::LEFT_CENTER, &name, bold(15.0), TEXT, 122.0);
                    let sub = if fabric { format!("{version}, Fabric") } else { version };
                    line(ui, pos2(rr.left() + 60.0, rr.center().y + 11.0), Align2::LEFT_CENTER, &sub, body(13.5), SOFT, 122.0);
                    if resp.clicked() && app.run == Run::Idle {
                        app.select(i);
                    }
                }
                let (r, resp) = ui.allocate_exact_size(vec2(SHELF, SHELF), Sense::click());
                resp.widget_info(|| egui::WidgetInfo::labeled(egui::WidgetType::Button, true, "Nowa instancja"));
                let h = hover_t(ui, &resp);
                glass(ui, &app.gfx, r.translate(vec2(0.0, -3.0 * h)), 18.0, h);
                ui.painter().text(r.center() - vec2(0.0, 3.0 * h), Align2::CENTER_CENTER, ph::PLUS, icon(24.0), SOFT.lerp_to_gamma(TEXT, h));
                if resp.on_hover_text("Nowa instancja").clicked() {
                    pages::open_editor(app, None);
                }
                ui.add_space(20.0);
            });
        });
    });
}

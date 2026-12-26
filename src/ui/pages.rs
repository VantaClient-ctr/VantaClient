use super::{theme::*, widgets::*};
use crate::app::{App, Modal, Page, Ping, Run};
use crate::core::model::*;
use crate::core::{mods as modrinth, net};
use eframe::egui::{self, pos2, vec2, Align, Align2, Color32, Id, Layout, Rect, Sense, Ui, UiBuilder};
use egui_phosphor::regular as ph;

fn page(ui: &mut Ui, area: Rect, add: impl FnOnce(&mut Ui)) {
    let w = (area.width() - 88.0).min(1060.0);
    let r = Rect::from_min_max(pos2(area.center().x - w / 2.0, area.top() + 14.0), pos2(area.center().x + w / 2.0, area.bottom()));
    ui.scope_builder(UiBuilder::new().max_rect(r).layout(Layout::top_down(Align::Min)), add);
}

fn head(ui: &mut Ui, title: &str, right: impl FnOnce(&mut Ui)) {
    ui.horizontal(|ui| {
        ui.set_height(46.0);
        ui.label(egui::RichText::new(title).font(display(26.0)));
        ui.with_layout(Layout::right_to_left(Align::Center), right);
    });
    ui.add_space(8.0);
}

fn empty(ui: &mut Ui, text: &str) {
    ui.add_space(70.0);
    ui.vertical_centered(|ui| {
        ui.set_max_width(460.0);
        label(ui, text, body(16.0), SOFT);
    });
}

fn scroll(ui: &mut Ui, id: &str, add: impl FnOnce(&mut Ui)) {
    egui::ScrollArea::vertical().id_salt(id).auto_shrink(false).show(ui, |ui| {
        add(ui);
        ui.add_space(26.0);
    });
}

pub fn open_folder(app: &mut App, i: usize) {
    let Some(inst) = app.instances.get(i) else { return };
    let dir = app.paths.game_dir(inst);
    if let Err(e) = std::fs::create_dir_all(&dir).and_then(|_| open::that_detached(&dir)) {
        app.toast(format!("Nie udało się otworzyć folderu: {e}"), true);
    }
}

pub fn open_editor(app: &mut App, index: Option<usize>) {
    let draft = match index.and_then(|i| app.instances.get(i)) {
        Some(i) => i.clone(),
        None => {
            let latest = app.versions.iter().find(|v| v.kind == "release").map_or("1.21.4", |v| v.id.as_str());
            let mut i = Instance::new("", latest, Loader::Fabric, 4096.min(app.total_ram / 2 / 512 * 512).max(1024));
            i.fps_pack = true;
            i
        }
    };
    if app.versions.is_empty() {
        app.refresh_versions();
    }
    let snapshots = app.versions.iter().any(|v| v.id == draft.version && v.kind == "snapshot");
    app.modal = Some(Modal::Edit { index, draft, snapshots });
}

// Instancje

pub fn instances(app: &mut App, ui: &mut Ui, area: Rect) {
    page(ui, area, |ui| {
        head(ui, "Instancje", |ui| {
            if text_button(ui, &app.gfx, ph::PLUS, "Nowa instancja", true).clicked() {
                open_editor(app, None);
            }
        });
        if app.instances.is_empty() {
            empty(ui, "Instancja to osobna gra z własną wersją, światami i modami. Utwórz pierwszą.");
            return;
        }
        scroll(ui, "inst", |ui| {
            let gap = 14.0;
            let cols = (ui.available_width() / 330.0).floor().max(1.0);
            let w = (ui.available_width() - gap * (cols - 1.0)) / cols;
            ui.spacing_mut().item_spacing = vec2(gap, gap);
            let n = app.instances.len();
            for row in 0..n.div_ceil(cols as usize) {
                ui.horizontal(|ui| {
                    for i in row * cols as usize..((row + 1) * cols as usize).min(n) {
                        instance_card(app, ui, i, w);
                    }
                });
            }
        });
    });
}

fn instance_card(app: &mut App, ui: &mut Ui, i: usize, w: f32) {
    let inst = app.instances[i].clone();
    let (r, resp) = ui.allocate_exact_size(vec2(w, 176.0), Sense::hover());
    let h = ui.ctx().animate_bool_with_time(resp.id, ui.rect_contains_pointer(r), 0.18);
    glass(ui, &app.gfx, r, 22.0, h * 0.6);
    let running = app.running_id.as_deref() == Some(&inst.id);
    let level = ui.ctx().animate_value_with_time(resp.id.with("l"), if running { 0.9 } else { 0.18 + 0.42 * h }, 0.35);
    app.gfx.logo(ui.painter(), r.min + vec2(42.0, 46.0), 42.0, level, app.motion.slosh[0].x, 1.0, ui.opacity());
    line(ui, r.min + vec2(80.0, 36.0), Align2::LEFT_CENTER, &inst.name, bold(18.0), TEXT, w - 100.0);
    let sub = format!("{}, {}", inst.version, inst.loader.label());
    line(ui, r.min + vec2(80.0, 60.0), Align2::LEFT_CENTER, &sub, body(14.5), SOFT, w - 100.0);
    line(ui, r.min + vec2(22.0, 96.0), Align2::LEFT_CENTER, &inst.playtime(), body(14.0), DIM, w - 40.0);

    let y = r.bottom() - 58.0;
    let play = Rect::from_min_size(pos2(r.left() + 20.0, y), vec2(110.0, 40.0));
    ui.scope_builder(UiBuilder::new().max_rect(play).id_salt(&inst.id), |ui| {
        ui.add_enabled_ui(app.run == Run::Idle, |ui| {
            if text_button(ui, &app.gfx, ph::PLAY, "Graj", true).clicked() {
                app.select(i);
                app.play(i, None);
            }
        });
    });
    let mut x = r.right() - 20.0;
    let mut small = |ui: &mut Ui, app: &App, g: &str, tip: &str| {
        x -= 40.0;
        let b = Rect::from_min_size(pos2(x, y), vec2(40.0, 40.0));
        x -= 8.0;
        icon_button(ui, &app.gfx, b, g, tip, false).clicked()
    };
    if small(ui, app, ph::TRASH, "Usuń") {
        if running {
            app.toast("Najpierw zamknij tę grę", true);
        } else {
            app.modal = Some(Modal::Delete { index: i });
        }
    }
    if small(ui, app, ph::PENCIL_SIMPLE, "Edytuj") {
        open_editor(app, Some(i));
    }
    if small(ui, app, ph::FOLDER_OPEN, "Otwórz folder") {
        open_folder(app, i);
    }
}

// Mody

pub fn mods(app: &mut App, ui: &mut Ui, area: Rect) {
    page(ui, area, |ui| {
        let Some(inst) = app.current().cloned() else {
            empty(ui, "Utwórz najpierw instancję, a potem dodasz do niej mody.");
            return;
        };
        head(ui, "Mody", |ui| {
            if inst.loader == Loader::Fabric {
                let busy = app.busy_mods.contains("fps");
                ui.add_enabled_ui(!busy, |ui| {
                    let l = if busy { "Dodaję…" } else { "Dodaj zestaw FPS" };
                    if text_button(ui, &app.gfx, ph::LIGHTNING, l, true).clicked() {
                        app.install_mods("fps", "zestaw FPS", modrinth::FPS_PACK.iter().map(|s| s.to_string()).collect());
                    }
                });
            }
            line(ui, ui.max_rect().right_center() - vec2(ui.min_rect().width() + 16.0, 0.0), Align2::RIGHT_CENTER,
                 &format!("{}, {}", inst.name, inst.version), body(15.0), SOFT, 320.0);
        });
        if inst.loader != Loader::Fabric {
            empty(ui, "Ta instancja działa bez modów. Przełącz ją na Fabric, żeby je dodawać.");
            ui.add_space(12.0);
            ui.vertical_centered(|ui| {
                if text_button(ui, &app.gfx, ph::STACK, "Przełącz na Fabric", true).clicked() {
                    app.instances[app.settings.selected].loader = Loader::Fabric;
                    app.save();
                    app.search_mods();
                }
            });
            return;
        }
        ui.horizontal(|ui| {
            let mut tab = app.mods_tab;
            let installed = format!("Zainstalowane ({})", app.local_mods.len());
            if segments(ui, &app.gfx, "modtab", &mut tab, &["Odkrywaj", &installed]) {
                app.mods_tab = tab;
                app.reload_mods();
            }
            if app.mods_tab == 0 {
                let w = ui.available_width() - 28.0;
                if field(ui, &mut app.query, "Szukaj na Modrinth", w).changed() {
                    app.query_at = Some(std::time::Instant::now());
                }
            }
        });
        ui.add_space(6.0);
        if app.mods_tab == 0 { discover(app, ui) } else { installed(app, ui) }
    });
}

fn discover(app: &mut App, ui: &mut Ui) {
    let hits = match &app.hits {
        None => {
            skeleton(app, ui);
            return;
        }
        Some(Err(e)) => {
            let e = e.clone();
            empty(ui, &e);
            ui.vertical_centered(|ui| {
                if text_button(ui, &app.gfx, ph::ARROW_CLOCKWISE, "Spróbuj ponownie", false).clicked() {
                    app.search_mods();
                }
            });
            return;
        }
        Some(Ok(h)) if h.is_empty() => {
            empty(ui, "Nic nie pasuje. Spróbuj krótszej nazwy.");
            return;
        }
        Some(Ok(h)) => h.clone(),
    };
    scroll(ui, "hits", |ui| {
        for h in hits {
            let (r, _) = ui.allocate_exact_size(vec2(ui.available_width(), 78.0), Sense::hover());
            if !ui.is_rect_visible(r) {
                continue;
            }
            let hv = ui.ctx().animate_bool_with_time(Id::new(&h.project_id), ui.rect_contains_pointer(r), 0.16);
            glass(ui, &app.gfx, r, 18.0, hv * 0.6);
            let ic = Rect::from_center_size(pos2(r.left() + 40.0, r.center().y), vec2(48.0, 48.0));
            match h.icon_url.as_deref().and_then(|u| app.image(u)) {
                Some(t) => egui::Image::new(&t).corner_radius(12).paint_at(ui, ic),
                None => {
                    ui.painter().rect_filled(ic, 12, Color32::from_white_alpha(14));
                    ui.painter().text(ic.center(), Align2::CENTER_CENTER, ph::PUZZLE_PIECE, icon(24.0), DIM);
                }
            }
            let w = r.width() - 250.0;
            let t = line(ui, pos2(r.left() + 80.0, r.top() + 27.0), Align2::LEFT_CENTER, &h.title, bold(16.0), TEXT, w * 0.7);
            line(ui, pos2(t.right() + 10.0, r.top() + 28.0), Align2::LEFT_CENTER, &h.author, body(13.5), DIM, 160.0);
            line(ui, pos2(r.left() + 80.0, r.top() + 51.0), Align2::LEFT_CENTER, &h.description, body(14.0), SOFT, w);
            let x = r.right() - 78.0;
            line(ui, pos2(x, r.center().y), Align2::RIGHT_CENTER, &format!("{} pobrań", short(h.downloads)), body(13.5), DIM, 130.0);
            let b = Rect::from_center_size(pos2(r.right() - 40.0, r.center().y), vec2(42.0, 42.0));
            if app.busy_mods.contains(&h.project_id) {
                ui.put(b.shrink(9.0), egui::Spinner::new().color(color(app.gfx.frame.tint)));
            } else if app.mod_registry.contains_key(&h.project_id) {
                ui.painter().text(b.center(), Align2::CENTER_CENTER, ph::CHECK, icon(22.0), color(app.gfx.frame.tint));
            } else {
                ui.scope_builder(UiBuilder::new().max_rect(b).id_salt(&h.project_id), |ui| {
                    if icon_button(ui, &app.gfx, b, ph::DOWNLOAD_SIMPLE, "Zainstaluj", false).clicked() {
                        app.install_mods(&h.project_id, &h.title, vec![h.project_id.clone()]);
                    }
                });
            }
        }
    });
}

fn skeleton(app: &App, ui: &mut Ui) {
    for i in 0..5 {
        let (r, _) = ui.allocate_exact_size(vec2(ui.available_width(), 78.0), Sense::hover());
        let a = 0.5 + 0.3 * (app.motion.time * 2.4 - i as f32 * 0.6).sin();
        ui.scope(|ui| {
            ui.multiply_opacity(a);
            glass(ui, &app.gfx, r, 18.0, 0.0);
            let c = Color32::from_white_alpha(18);
            ui.painter().rect_filled(Rect::from_min_size(r.min + vec2(16.0, 15.0), vec2(48.0, 48.0)), 12, c);
            ui.painter().rect_filled(Rect::from_min_size(r.min + vec2(80.0, 20.0), vec2(160.0, 13.0)), 6, c);
            ui.painter().rect_filled(Rect::from_min_size(r.min + vec2(80.0, 45.0), vec2(330.0, 11.0)), 5, c);
        });
    }
}

fn short(n: u64) -> String {
    match n {
        0..=999 => n.to_string(),
        1_000..=999_999 => format!("{} tys.", n / 1000),
        _ => format!("{:.1} mln", n as f64 / 1e6).replace('.', ","),
    }
}

fn installed(app: &mut App, ui: &mut Ui) {
    if app.local_mods.is_empty() {
        empty(ui, "Nie masz jeszcze żadnych modów. Znajdź je w zakładce Odkrywaj albo dodaj zestaw FPS.");
        return;
    }
    let mut action = None;
    scroll(ui, "local", |ui| {
        for (i, m) in app.local_mods.iter().enumerate() {
            let (r, _) = ui.allocate_exact_size(vec2(ui.available_width(), 56.0), Sense::hover());
            glass(ui, &app.gfx, r, 16.0, 0.0);
            let c = if m.enabled { TEXT } else { DIM };
            line(ui, pos2(r.left() + 20.0, r.center().y), Align2::LEFT_CENTER, &m.name, bold(15.0), c, r.width() - 170.0);
            let t = Rect::from_center_size(pos2(r.right() - 90.0, r.center().y), vec2(50.0, 28.0));
            ui.scope_builder(UiBuilder::new().max_rect(t).id_salt(("t", &m.name)), |ui| {
                let mut on = m.enabled;
                if toggle(ui, &app.gfx, &mut on, &format!("Włącz {}", m.name)).changed() {
                    action = Some((i, false));
                }
            });
            let b = Rect::from_center_size(pos2(r.right() - 32.0, r.center().y), vec2(38.0, 38.0));
            if icon_button(ui, &app.gfx, b, ph::TRASH, "Usuń mod", false).clicked() {
                action = Some((i, true));
            }
        }
    });
    if let Some((i, delete)) = action {
        let m = app.local_mods[i].clone();
        let r = if delete { std::fs::remove_file(&m.path).map_err(Into::into) } else { modrinth::toggle(&m) };
        if r.is_err() {
            app.toast("Plik jest używany. Zamknij grę i spróbuj ponownie", true);
        }
        app.reload_mods();
    }
}

// Serwery

pub fn servers(app: &mut App, ui: &mut Ui, area: Rect) {
    page(ui, area, |ui| {
        head(ui, "Serwery", |ui| {
            if text_button(ui, &app.gfx, ph::ARROW_CLOCKWISE, "Odśwież", false).clicked() {
                app.ping_all();
            }
        });
        ui.horizontal(|ui| {
            field(ui, &mut app.new_server.name, "Nazwa", 220.0);
            let w = ui.available_width() - 134.0;
            let f = field(ui, &mut app.new_server.address, "Adres, na przykład play.serwer.pl", w);
            let enter = f.lost_focus() && ui.input(|i| i.key_pressed(egui::Key::Enter));
            let ok = !app.new_server.address.trim().is_empty();
            let add = ui.add_enabled_ui(ok, |ui| text_button(ui, &app.gfx, ph::PLUS, "Dodaj", true).clicked()).inner;
            if ok && (add || enter) {
                let address = app.new_server.address.trim().to_owned();
                if app.servers.iter().any(|s| s.address == address) {
                    app.toast("Ten serwer jest już na liście", true);
                } else {
                    let name = app.new_server.name.trim();
                    let name = if name.is_empty() { address.clone() } else { name.to_owned() };
                    app.servers.push(Server { name, address: address.clone() });
                    app.save();
                    app.ping(&address);
                }
                app.new_server = Server { name: String::new(), address: String::new() };
            }
        });
        ui.add_space(6.0);
        if app.servers.is_empty() {
            empty(ui, "Dodaj adres serwera, a zobaczysz, kto gra, i dołączysz jednym kliknięciem.");
            return;
        }
        let (mut join, mut remove) = (None, None);
        scroll(ui, "srv", |ui| {
            for (i, s) in app.servers.iter().enumerate() {
                let (r, _) = ui.allocate_exact_size(vec2(ui.available_width(), 78.0), Sense::hover());
                let hv = ui.ctx().animate_bool_with_time(Id::new(("srv", &s.address)), ui.rect_contains_pointer(r), 0.16);
                glass(ui, &app.gfx, r, 18.0, hv * 0.6);
                let tint = color(app.gfx.frame.tint);
                let c = pos2(r.left() + 30.0, r.center().y);
                let (sub, right) = match app.pings.get(&s.address) {
                    Some(Ping::Up(st)) => {
                        let pulse = (app.motion.time * 0.6 + i as f32 * 0.3).fract();
                        ui.painter().circle_stroke(c, 5.0 + pulse * 9.0, (1.5, tint.gamma_multiply(1.0 - pulse)));
                        ui.painter().circle_filled(c, 5.0, tint);
                        let sub = if st.motd.is_empty() { st.version.clone() } else { st.motd.clone() };
                        (sub, format!("{} z {} graczy, {} ms", st.online, st.max, st.ms))
                    }
                    Some(Ping::Down(e)) => {
                        ui.painter().circle_stroke(c, 5.0, (1.5, DIM));
                        (e.clone(), String::new())
                    }
                    _ => {
                        ui.painter().circle_filled(c, 5.0, DIM.gamma_multiply(0.6));
                        ("Sprawdzam…".into(), String::new())
                    }
                };
                line(ui, pos2(r.left() + 58.0, r.top() + 27.0), Align2::LEFT_CENTER, &s.name, bold(16.0), TEXT, r.width() * 0.4);
                line(ui, pos2(r.left() + 58.0, r.top() + 51.0), Align2::LEFT_CENTER, &sub, body(14.0), SOFT, r.width() - 480.0);
                line(ui, pos2(r.right() - 200.0, r.center().y), Align2::RIGHT_CENTER, &right, body(14.0), SOFT, 230.0);
                let b = Rect::from_min_size(pos2(r.right() - 184.0, r.center().y - 20.0), vec2(120.0, 40.0));
                ui.scope_builder(UiBuilder::new().max_rect(b).id_salt(("j", i)), |ui| {
                    if text_button(ui, &app.gfx, ph::SIGN_IN, "Dołącz", false).clicked() {
                        join = Some(s.address.clone());
                    }
                });
                let b = Rect::from_center_size(pos2(r.right() - 36.0, r.center().y), vec2(40.0, 40.0));
                if icon_button(ui, &app.gfx, b, ph::TRASH, "Usuń serwer", false).clicked() {
                    remove = Some(i);
                }
            }
        });
        if let Some(a) = join {
            app.play(app.settings.selected, Some(a));
        }
        if let Some(i) = remove {
            app.servers.remove(i);
            app.save();
        }
    });
}

// Konsola

pub fn console(app: &mut App, ui: &mut Ui, area: Rect) {
    page(ui, area, |ui| {
        head(ui, "Konsola", |ui| {
            if text_button(ui, &app.gfx, ph::BROOM, "Wyczyść", false).clicked() {
                app.log.clear();
            }
            if text_button(ui, &app.gfx, ph::COPY, "Kopiuj", false).clicked() {
                let all: Vec<&str> = app.log.iter().map(String::as_str).collect();
                ui.ctx().copy_text(all.join("\n"));
                app.toast("Skopiowano konsolę", false);
            }
        });
        let mut r = ui.available_rect_before_wrap();
        r.max.y -= 22.0;
        glass_fill(ui, &app.gfx, r, 20.0, 0.0, 0.0, [0.0, 0.0, 0.0, 0.55]);
        ui.scope_builder(UiBuilder::new().max_rect(r.shrink(18.0)), |ui| {
            if app.log.is_empty() {
                empty(ui, "Tu pojawią się komunikaty gry po jej uruchomieniu.");
                return;
            }
            let font = egui::FontId::monospace(13.0);
            let h = ui.fonts_mut(|f| f.row_height(&font));
            ui.spacing_mut().item_spacing.y = 3.0;
            egui::ScrollArea::both().auto_shrink(false).stick_to_bottom(true).show_rows(ui, h, app.log.len(), |ui, rows| {
                for l in app.log.range(rows) {
                    let c = if l.contains("ERROR") || l.contains("FATAL") || l.contains("Exception") {
                        Color32::from_rgb(255, 140, 140)
                    } else if l.contains("WARN") {
                        WARN
                    } else {
                        SOFT
                    };
                    let t = egui::RichText::new(l).font(font.clone()).color(c);
                    ui.add(egui::Label::new(t).extend().selectable(true));
                }
            });
        });
    });
}

// Ustawienia

fn row(ui: &mut Ui, title: &str, hint: &str, add: impl FnOnce(&mut Ui)) {
    ui.horizontal(|ui| {
        ui.set_min_height(46.0);
        ui.vertical(|ui| {
            ui.set_width(330.0);
            ui.spacing_mut().item_spacing.y = 2.0;
            label(ui, title, bold(15.5), TEXT);
            if !hint.is_empty() {
                label(ui, hint, body(13.5), DIM);
            }
        });
        ui.with_layout(Layout::right_to_left(Align::Center), add);
    });
    ui.add_space(8.0);
}

fn card(app: &App, ui: &mut Ui, id: &str, add: impl FnOnce(&mut Ui)) {
    // Wysokość karty znamy dopiero po ułożeniu treści, więc bierzemy ją z poprzedniej klatki.
    let id = Id::new(id);
    let (pad, w) = (24.0, ui.available_width());
    let h: f32 = ui.data(|d| d.get_temp(id)).unwrap_or(120.0);
    let r = Rect::from_min_size(ui.cursor().min, vec2(w, h));
    glass(ui, &app.gfx, r, 22.0, 0.0);
    let inner = Rect::from_min_size(r.min + vec2(pad, pad), vec2(w - 2.0 * pad, 2000.0));
    let out = ui.scope_builder(UiBuilder::new().max_rect(inner).id_salt(id), add);
    let new = out.response.rect.height() + 2.0 * pad - 8.0;
    ui.data_mut(|d| d.insert_temp(id, new));
    ui.advance_cursor_after_rect(Rect::from_min_size(r.min, vec2(w, new)));
    ui.add_space(4.0);
}

pub fn settings(app: &mut App, ui: &mut Ui, area: Rect) {
    page(ui, area, |ui| {
        head(ui, "Ustawienia", |_| {});
        let mut s = app.settings.clone();
        let mut dirty = false;
        scroll(ui, "set", |ui| {
            let app = &mut *app;
            let mut login = false;
            let mut logout = false;
            card(app, ui, "look", |ui| {
                label(ui, "Smak napoju", bold(15.5), TEXT);
                ui.add_space(4.0);
                ui.horizontal(|ui| {
                    for (i, f) in FLAVORS.iter().enumerate() {
                        let (r, resp) = ui.allocate_exact_size(vec2(118.0, 104.0), Sense::click());
                        let on = s.flavor == i;
                        resp.widget_info(|| egui::WidgetInfo::selected(egui::WidgetType::RadioButton, true, on, f.name));
                        let h = hover_t(ui, &resp);
                        let t = ui.ctx().animate_bool_with_time(resp.id.with("s"), on, 0.3);
                        glass_fill(ui, &app.gfx, r, 16.0, h.max(t), t * 0.6, [f.deep[0], f.deep[1], f.deep[2], 0.35 + 0.3 * t]);
                        let c = r.center_top() + vec2(0.0, 40.0);
                        ui.painter().circle_filled(c, 19.0 + 3.0 * t, color(f.tint));
                        ui.painter().circle_filled(c - vec2(6.0, 7.0), 4.5, Color32::from_white_alpha(150));
                        if on {
                            ui.painter().text(c, Align2::CENTER_CENTER, ph::CHECK, icon(18.0), DARK);
                        }
                        ui.painter().text(r.center_bottom() - vec2(0.0, 18.0), Align2::CENTER_CENTER, f.name, bold(13.5), TEXT);
                        if resp.clicked() {
                            s.flavor = i;
                            dirty = true;
                        }
                    }
                });
                ui.add_space(14.0);
                row(ui, "Animacje", "Wyłącz, żeby launcher stał w miejscu.", |ui| {
                    dirty |= toggle(ui, &app.gfx, &mut s.animations, "Animacje").changed();
                });
                row(ui, "Jakość grafiki", "Niższa odciąża kartę graficzną.", |ui| {
                    let mut q = s.quality as usize;
                    if segments(ui, &app.gfx, "quality", &mut q, &["Niska", "Średnia", "Wysoka"]) {
                        s.quality = q as u8;
                        dirty = true;
                    }
                });
            });
            card(app, ui, "game", |ui| {
                row(ui, "Minimalizuj po starcie gry", "Okno wróci, gdy zamkniesz grę.", |ui| {
                    dirty |= toggle(ui, &app.gfx, &mut s.minimize_on_launch, "Minimalizuj po starcie gry").changed();
                });
                row(ui, "Argumenty Javy", "Zostaw puste, jeśli nie wiesz, co wpisać.", |ui| {
                    dirty |= field(ui, &mut s.jvm_args, "-XX:+UseZGC", 340.0).changed();
                });
                row(ui, "Dane launchera", &app.paths.root.display().to_string(), |ui| {
                    if text_button(ui, &app.gfx, ph::FOLDER_OPEN, "Otwórz folder", false).clicked() {
                        let _ = open::that_detached(&app.paths.root);
                    }
                });
            });
            card(app, ui, "account", |ui| {
                let (title, hint) = match &app.session {
                    Some(s) if s.offline => (s.name.clone(), "Brak internetu. Konto potwierdzone wcześniej."),
                    Some(s) => (s.name.clone(), "Zalogowano kontem Microsoft."),
                    None => ("Konto Microsoft".into(), "Potrzebne do pełnej gry i serwerów."),
                };
                row(ui, &title, hint, |ui| {
                    if app.session.is_some() {
                        logout = text_button(ui, &app.gfx, ph::SIGN_OUT, "Wyloguj", false).clicked();
                    } else {
                        login = text_button(ui, &app.gfx, ph::SIGN_IN, "Zaloguj przez Microsoft", true).clicked();
                    }
                });
                if app.session.is_none() {
                    row(ui, "Nick w demo", "Demo jest oficjalne: jeden świat, limit czasu, bez serwerów.", |ui| {
                        let r = field(ui, &mut s.demo_name, "Player", 220.0);
                        s.demo_name.retain(|c| c.is_ascii_alphanumeric() || c == '_');
                        s.demo_name.truncate(16);
                        dirty |= r.changed();
                    });
                }
            });
            if dirty {
                app.settings = s;
                app.save();
            }
            if login {
                app.login();
            }
            if logout {
                app.logout();
            }
        });
    });
}

// Okna dialogowe

pub fn modal(app: &mut App, ctx: &egui::Context) {
    let open = ctx.animate_bool_with_time(Id::new("modal"), app.modal.is_some(), 0.22);
    let Some(mut m) = app.modal.take() else { return };
    let screen = ctx.content_rect();
    let mut keep = true;
    let t = if app.settings.animations { ease(open) } else { 1.0 };
    let size = match &m {
        Modal::Edit { .. } => vec2(520.0, 530.0),
        Modal::Delete { .. } => vec2(440.0, 210.0),
        Modal::Login { .. } => vec2(480.0, 290.0),
    };
    egui::Area::new(Id::new("modal-area")).order(egui::Order::Foreground).fixed_pos(screen.min).show(ctx, |ui| {
        ui.set_opacity(t);
        let back = ui.interact(screen, Id::new("modal-back"), Sense::click());
        ui.painter().rect_filled(screen, app.gfx.frame.radius as u8, Color32::from_black_alpha(150));
        let r = Rect::from_center_size(screen.center() + vec2(0.0, (1.0 - t) * 26.0), size * (0.96 + 0.04 * t));
        ui.interact(r, Id::new("modal-box"), Sense::click());
        glass_fill(ui, &app.gfx, r, 26.0, 0.0, 0.0, [0.028, 0.030, 0.036, 0.84]);
        ui.scope_builder(UiBuilder::new().max_rect(r.shrink(28.0)).layout(Layout::top_down(Align::Min)), |ui| {
            keep = match &mut m {
                Modal::Edit { index, draft, snapshots } => edit(app, ui, *index, draft, snapshots),
                Modal::Delete { index } => delete(app, ui, *index),
                Modal::Login { url } => login(app, ui, url),
            };
        });
        let esc = ui.input(|i| i.key_pressed(egui::Key::Escape)) && !egui::Popup::is_any_open(ui.ctx());
        if back.clicked() || esc {
            keep = false;
        }
    });
    if keep {
        app.modal = Some(m);
    } else if matches!(m, Modal::Login { .. }) {
        app.cancel_login();
    }
}

fn footer(ui: &mut Ui, add: impl FnOnce(&mut Ui)) {
    let r = Rect::from_min_max(pos2(ui.max_rect().left(), ui.max_rect().bottom() - 40.0), ui.max_rect().max);
    ui.scope_builder(UiBuilder::new().max_rect(r).layout(Layout::right_to_left(Align::Center)), add);
}

fn edit(app: &mut App, ui: &mut Ui, index: Option<usize>, d: &mut Instance, snapshots: &mut bool) -> bool {
    let mut keep = true;
    label(ui, if index.is_some() { "Edytuj instancję" } else { "Nowa instancja" }, display(21.0), TEXT);
    ui.add_space(8.0);
    let w = ui.available_width();
    let f = field(ui, &mut d.name, "Nazwa, na przykład Survival", w - 28.0);
    if index.is_none() && ui.memory(|m| m.focused().is_none()) {
        f.request_focus();
    }
    ui.add_space(4.0);
    ui.horizontal(|ui| {
        label(ui, "Wersja", bold(15.0), TEXT);
        ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
            toggle(ui, &app.gfx, snapshots, "Pokaż snapshoty");
            label(ui, "Snapshoty", body(14.0), SOFT);
            ui.add_space(8.0);
            egui::ComboBox::from_id_salt("ver").selected_text(&d.version).width(150.0).height(280.0).show_ui(ui, |ui| {
                ui.spacing_mut().interact_size.y = 30.0;
                if let Some(e) = &app.versions_error {
                    label(ui, e, body(13.5), WARN);
                }
                for v in app.versions.iter().filter(|v| v.kind == "release" || (*snapshots && v.kind == "snapshot")) {
                    ui.selectable_value(&mut d.version, v.id.clone(), &v.id);
                }
            });
        });
    });
    ui.add_space(4.0);
    ui.horizontal(|ui| {
        label(ui, "Mody", bold(15.0), TEXT);
        ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
            let mut l = (d.loader == Loader::Fabric) as usize;
            if segments(ui, &app.gfx, "loader", &mut l, &["Bez modów", "Fabric"]) {
                d.loader = if l == 1 { Loader::Fabric } else { Loader::Vanilla };
            }
        });
    });
    ui.add_space(4.0);
    ui.horizontal(|ui| {
        label(ui, "Pamięć RAM", bold(15.0), TEXT);
        ui.with_layout(Layout::right_to_left(Align::Center), |ui| {
            label(ui, &format!("{} MB", d.ram_mb), body(14.5), SOFT);
        });
    });
    tube(ui, &app.gfx, &mut d.ram_mb, 1024, (app.total_ram * 3 / 4) / 512 * 512, 512, w, "Pamięć RAM");
    ui.add_space(6.0);
    if d.loader == Loader::Fabric {
        ui.horizontal(|ui| {
            ui.vertical(|ui| {
                ui.set_width(w - 60.0);
                ui.spacing_mut().item_spacing.y = 2.0;
                label(ui, "Zestaw FPS", bold(15.0), TEXT);
                label(ui, "Sodium, Lithium i inne mody, które przyspieszają grę.", body(13.5), DIM);
            });
            toggle(ui, &app.gfx, &mut d.fps_pack, "Zestaw FPS");
        });
        let ok = crate::core::client::supports(&d.version);
        ui.horizontal(|ui| {
            ui.vertical(|ui| {
                ui.set_width(w - 60.0);
                ui.spacing_mut().item_spacing.y = 2.0;
                label(ui, "Klient Vanty", bold(15.0), TEXT);
                let hint = if ok { "HUD, tekst piosenek i menu pod prawym Shiftem." } else { "Na razie tylko dla wersji 1.21.4." };
                label(ui, hint, body(13.5), DIM);
            });
            ui.add_enabled_ui(ok, |ui| {
                let mut on = d.vanta && ok;
                if toggle(ui, &app.gfx, &mut on, "Klient Vanty").changed() {
                    d.vanta = on;
                }
            });
        });
    }
    footer(ui, |ui| {
        let ok = !d.name.trim().is_empty();
        ui.add_enabled_ui(ok, |ui| {
            let l = if index.is_some() { "Zapisz" } else { "Utwórz" };
            if text_button(ui, &app.gfx, ph::CHECK, l, true).clicked() {
                keep = false;
                d.name = d.name.trim().to_owned();
                match index {
                    Some(i) if i < app.instances.len() => {
                        // Czas gry mógł się zmienić, gdy okno było otwarte.
                        d.play_secs = app.instances[i].play_secs;
                        app.instances[i] = d.clone();
                        app.hits = None;
                        app.save();
                        app.toast("Zapisano", false);
                    }
                    _ => {
                        let i = Instance { id: Instance::new(&d.name, "", d.loader, 0).id, ..d.clone() };
                        app.instances.push(i);
                        if app.run == Run::Idle {
                            app.settings.selected = app.instances.len() - 1;
                        }
                        app.hits = None;
                        app.motion.slosh[0].v += 1.5;
                        app.save();
                        app.reload_mods();
                        app.toast(format!("Utworzono: {}", d.name), false);
                    }
                }
                if app.page == Page::Mods {
                    app.search_mods();
                }
            }
        });
        if text_button(ui, &app.gfx, "", "Anuluj", false).clicked() {
            keep = false;
        }
    });
    keep
}

fn delete(app: &mut App, ui: &mut Ui, index: usize) -> bool {
    let Some(inst) = app.instances.get(index).cloned() else { return false };
    let mut keep = true;
    label(ui, &format!("Usunąć „{}”?", inst.name), bold(20.0), TEXT);
    label(ui, "Znikną też światy, zrzuty ekranu i mody z tej instancji. Tego nie da się cofnąć.", body(15.0), SOFT);
    footer(ui, |ui| {
        if text_button(ui, &app.gfx, ph::TRASH, "Usuń na zawsze", true).clicked() {
            keep = false;
            let dir = net::safe_join(&app.paths.root.join("instances"), &inst.id);
            let gone = dir.is_ok_and(|d| !d.exists() || std::fs::remove_dir_all(d).is_ok());
            if gone {
                app.instances.remove(index);
                if app.settings.selected > index {
                    app.settings.selected -= 1;
                }
                app.save();
                app.reload_mods();
                app.hits = None;
                app.toast(format!("Usunięto: {}", inst.name), false);
            } else {
                app.toast("Nie udało się usunąć plików. Zamknij grę i spróbuj ponownie", true);
            }
        }
        if text_button(ui, &app.gfx, "", "Anuluj", false).clicked() {
            keep = false;
        }
    });
    keep
}

fn login(app: &mut App, ui: &mut Ui, url: &Option<String>) -> bool {
    let mut keep = true;
    label(ui, "Zaloguj się", display(21.0), TEXT);
    label(ui, "Otworzyliśmy stronę Microsoftu w przeglądarce. Zaloguj się tam, a launcher sam przejdzie dalej.", body(15.0), SOFT);
    ui.add_space(26.0);
    ui.vertical_centered(|ui| ui.add(egui::Spinner::new().size(34.0).color(color(app.gfx.frame.tint))));
    footer(ui, |ui| {
        if let Some(u) = url {
            if text_button(ui, &app.gfx, ph::BROWSER, "Otwórz stronę jeszcze raz", true).clicked() {
                let _ = open::that_detached(u);
            }
        }
        if text_button(ui, &app.gfx, "", "Anuluj", false).clicked() {
            keep = false;
        }
    });
    keep
}

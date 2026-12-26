pub mod home;
pub mod pages;
pub mod shell;
pub mod theme;
pub mod widgets;

use crate::app::{App, Page};
use eframe::egui::{self, pos2, vec2, Rect, UiBuilder};
use widgets::ease;

pub const TOP: f32 = 68.0;

pub fn show(app: &mut App, ctx: &egui::Context) {
    let screen = ctx.content_rect();
    shell::resize_edges(ctx);
    egui::CentralPanel::default().frame(egui::Frame::NONE).show(ctx, |ui| {
        app.gfx.background(ui.painter());
        let intro = ease((app.motion.intro - 1.25) / 0.8);

        // Szklanka zostaje na scenie przy zmianie widoku, tylko odjeżdża na bok.
        home::tumbler(app, ui, screen, intro);

        let t = ease(app.motion.page_t);
        let dx = (1.0 - t) * 54.0 * app.motion.page_dir;
        let body = Rect::from_min_max(pos2(screen.left(), screen.top() + TOP), screen.max).translate(vec2(dx, (1.0 - intro) * 26.0));
        ui.scope_builder(UiBuilder::new().max_rect(body).id_salt(app.page as u8), |ui| {
            ui.set_opacity(t * intro);
            if app.modal.is_some() || intro < 0.5 {
                ui.disable();
                ui.set_opacity(t * intro);
            }
            match app.page {
                Page::Home => home::show(app, ui, body),
                Page::Instances => pages::instances(app, ui, body),
                Page::Mods => pages::mods(app, ui, body),
                Page::Servers => pages::servers(app, ui, body),
                Page::Console => pages::console(app, ui, body),
                Page::Settings => pages::settings(app, ui, body),
            }
        });
        shell::top_bar(app, ui, screen, intro);
    });
    pages::modal(app, ctx);
    shell::toasts(app, ctx);
}

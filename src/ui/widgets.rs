use super::theme::*;
use crate::gfx::{Gfx, Panel};
use eframe::egui::{self, pos2, vec2, Align2, Color32, CornerRadius, FontId, Id, Rect, Response, Sense, Stroke, StrokeKind, Ui};

pub fn ease(t: f32) -> f32 {
    1.0 - (1.0 - t.clamp(0.0, 1.0)).powi(4)
}
pub fn lerp(a: f32, b: f32, t: f32) -> f32 {
    a + (b - a) * t
}

pub fn hover_t(ui: &Ui, r: &Response) -> f32 {
    ui.ctx().animate_bool_with_time(r.id.with("h"), (r.hovered() || r.has_focus()) && ui.is_enabled(), 0.16)
}

pub fn glass(ui: &Ui, gfx: &Gfx, rect: Rect, radius: f32, hover: f32) {
    glass_fill(ui, gfx, rect, radius, hover, 0.0, [0.0, 0.0, 0.0, 0.18]);
}

pub fn glass_fill(ui: &Ui, gfx: &Gfx, rect: Rect, radius: f32, hover: f32, lens: f32, fill: [f32; 4]) {
    gfx.panel(ui.painter(), Panel { rect, radius, fill, hover, lens, alpha: ui.opacity() });
}

/// Tekst w jednym wierszu, skracany wielokropkiem.
pub fn line(ui: &Ui, pos: egui::Pos2, align: Align2, s: &str, font: FontId, color: Color32, max: f32) -> Rect {
    let mut job = egui::text::LayoutJob::simple_singleline(s.to_owned(), font, color);
    job.wrap = egui::text::TextWrapping::truncate_at_width(max);
    let g = ui.fonts_mut(|f| f.layout_job(job));
    let r = align.anchor_size(pos, g.size());
    ui.painter().galley(r.min, g, color);
    r
}

fn a11y(r: &Response, label: &str) {
    let (on, label) = (r.enabled(), label.to_owned());
    r.widget_info(move || egui::WidgetInfo::labeled(egui::WidgetType::Button, on, &label));
}

fn focus_ring(ui: &Ui, r: &Response, radius: f32) {
    if r.has_focus() {
        ui.painter().rect_stroke(r.rect.expand(3.0), CornerRadius::same(radius as u8 + 3), Stroke::new(2.0_f32, TEXT), StrokeKind::Outside);
    }
}

/// Kwadratowy przycisk z ikoną i podpowiedzią.
pub fn icon_button(ui: &mut Ui, gfx: &Gfx, rect: Rect, glyph: &str, tip: &str, active: bool) -> Response {
    let r = ui.interact(rect, ui.id().with(("ib", tip, rect.left() as i32, rect.top() as i32)), Sense::click());
    a11y(&r, tip);
    let h = hover_t(ui, &r);
    let on = ui.ctx().animate_bool_with_time(r.id.with("a"), active, 0.2);
    let shrink = if r.is_pointer_button_down_on() { 1.5 } else { 0.0 };
    glass_fill(ui, gfx, rect.shrink(shrink), 13.0, h.max(on), on * 0.6, [0.0, 0.0, 0.0, 0.18]);
    let c = if active { TEXT } else { SOFT.lerp_to_gamma(TEXT, h) };
    ui.painter().text(rect.center(), Align2::CENTER_CENTER, glyph, icon(rect.height() * 0.46), c);
    focus_ring(ui, &r, 13.0);
    r.on_hover_text(tip)
}

/// Szklany przycisk z tekstem. Szerokość dopasowuje się do treści.
pub fn text_button(ui: &mut Ui, gfx: &Gfx, glyph: &str, label: &str, strong: bool) -> Response {
    let font = bold(14.5);
    let w = ui.fonts_mut(|f| f.layout_no_wrap(label.to_owned(), font.clone(), TEXT).size().x);
    let gw = if glyph.is_empty() { 0.0 } else { 25.0 };
    let (rect, r) = ui.allocate_exact_size(vec2(w + gw + 32.0, 40.0), Sense::click());
    a11y(&r, label);
    let h = hover_t(ui, &r);
    let rr = rect.shrink(if r.is_pointer_button_down_on() { 1.5 } else { 0.0 });
    let fade = if ui.is_enabled() { 1.0 } else { 0.45 };
    let fg = if strong {
        gfx.liquid(ui.painter(), rr, 1.0, h, 0.0, ui.opacity() * fade);
        DARK
    } else {
        glass(ui, gfx, rr, 13.0, h);
        TEXT.gamma_multiply(fade)
    };
    let x = rect.left() + 16.0;
    if gw > 0.0 {
        ui.painter().text(pos2(x, rect.center().y), Align2::LEFT_CENTER, glyph, icon(17.0), fg);
    }
    ui.painter().text(pos2(x + gw, rect.center().y), Align2::LEFT_CENTER, label, font, fg);
    focus_ring(ui, &r, 13.0);
    r
}

pub fn toggle(ui: &mut Ui, gfx: &Gfx, on: &mut bool, label: &str) -> Response {
    let (rect, mut r) = ui.allocate_exact_size(vec2(50.0, 28.0), Sense::click());
    if r.clicked() {
        *on = !*on;
        r.mark_changed();
    }
    let (v, l) = (*on, label.to_owned());
    r.widget_info(move || egui::WidgetInfo::selected(egui::WidgetType::Checkbox, true, v, &l));
    let t = ui.ctx().animate_bool_with_time_and_easing(r.id, *on, 0.28, egui::emath::easing::back_out);
    let h = hover_t(ui, &r);
    gfx.liquid(ui.painter(), rect, t.clamp(0.0, 1.0), h, 0.0, ui.opacity());
    let c = pos2(lerp(rect.left() + 14.0, rect.right() - 14.0, t), rect.center().y);
    ui.painter().circle_filled(c, 9.5, if *on { TEXT } else { SOFT });
    focus_ring(ui, &r, 14.0);
    r
}

/// Przełącznik kilku opcji. Zaznaczenie przesuwa się jak soczewka.
pub fn segments(ui: &mut Ui, gfx: &Gfx, id: impl std::hash::Hash, sel: &mut usize, items: &[&str]) -> bool {
    let font = bold(14.0);
    let w: Vec<f32> =
        items.iter().map(|s| ui.fonts_mut(|f| f.layout_no_wrap(s.to_string(), font.clone(), TEXT).size().x) + 30.0).collect();
    let (rect, _) = ui.allocate_exact_size(vec2(w.iter().sum::<f32>() + 8.0, 40.0), Sense::hover());
    let id = Id::new(id);
    glass(ui, gfx, rect, 14.0, 0.0);
    let left = |i: usize| rect.left() + 4.0 + w[..i].iter().sum::<f32>();
    let x = ui.ctx().animate_value_with_time(id.with("x"), left(*sel) - rect.left(), 0.22) + rect.left();
    let ww = ui.ctx().animate_value_with_time(id.with("w"), w[*sel], 0.22);
    glass_fill(ui, gfx, Rect::from_min_size(pos2(x, rect.top() + 4.0), vec2(ww, 32.0)), 10.0, 1.0, 0.8, [1.0, 1.0, 1.0, 0.09]);
    let mut changed = false;
    for (i, s) in items.iter().enumerate() {
        let r = Rect::from_min_size(pos2(left(i), rect.top() + 4.0), vec2(w[i], 32.0));
        let resp = ui.interact(r, id.with(i), Sense::click());
        a11y(&resp, s);
        if resp.clicked() && *sel != i {
            *sel = i;
            changed = true;
        }
        let h = hover_t(ui, &resp);
        let c = if *sel == i { TEXT } else { SOFT.lerp_to_gamma(TEXT, h) };
        ui.painter().text(r.center(), Align2::CENTER_CENTER, s, font.clone(), c);
        focus_ring(ui, &resp, 10.0);
    }
    changed
}

/// Suwak w postaci rurki z napojem.
pub fn tube(ui: &mut Ui, gfx: &Gfx, value: &mut u32, min: u32, max: u32, step: u32, width: f32, label: &str) -> Response {
    let (rect, mut r) = ui.allocate_exact_size(vec2(width, 26.0), Sense::click_and_drag());
    let track = Rect::from_center_size(rect.center(), vec2(width, 18.0));
    let max = max.max(min + step);
    let old = *value;
    if let Some(p) = r.interact_pointer_pos() {
        let t = ((p.x - track.left() - 9.0) / (track.width() - 18.0)).clamp(0.0, 1.0);
        *value = min + (t * ((max - min) / step) as f32).round() as u32 * step;
    }
    if r.has_focus() {
        ui.input(|i| {
            if i.key_pressed(egui::Key::ArrowRight) {
                *value += step;
            }
            if i.key_pressed(egui::Key::ArrowLeft) {
                *value = value.saturating_sub(step);
            }
        });
    }
    *value = (*value).clamp(min, max);
    if *value != old {
        r.mark_changed();
    }
    let (v, l) = (*value as f64, label.to_owned());
    r.widget_info(move || egui::WidgetInfo::slider(true, v, &l));
    let t = ui.ctx().animate_value_with_time(r.id.with("v"), (*value - min) as f32 / (max - min) as f32, 0.12);
    let x = lerp(track.left() + 9.0, track.right() - 9.0, t);
    let h = hover_t(ui, &r);
    gfx.liquid(ui.painter(), track, ((x - track.left()) / track.width() + 0.06) / 1.12, h, 0.0, ui.opacity());
    ui.painter().circle_filled(pos2(x, track.center().y), 10.0 + h * 1.5, TEXT);
    focus_ring(ui, &r, 13.0);
    r
}

pub fn field(ui: &mut Ui, value: &mut String, hint: &str, width: f32) -> Response {
    ui.add(
        egui::TextEdit::singleline(value)
            .hint_text(egui::RichText::new(hint).color(DIM))
            .desired_width(width)
            .margin(egui::Margin::symmetric(14, 10))
            .font(body(15.0)),
    )
}

pub fn label(ui: &mut Ui, s: &str, font: FontId, color: Color32) -> Response {
    ui.add(egui::Label::new(egui::RichText::new(s).font(font).color(color)).wrap())
}

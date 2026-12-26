use crate::app::Spring;
use crate::gfx::Rgb;
use eframe::egui::{self, Color32, CornerRadius, FontData, FontDefinitions, FontFamily, FontId, Stroke};
use std::sync::Arc;

pub const TEXT: Color32 = Color32::from_rgb(242, 245, 247);
pub const SOFT: Color32 = Color32::from_rgb(176, 185, 193);
pub const DIM: Color32 = Color32::from_rgb(136, 146, 155);
pub const DARK: Color32 = Color32::from_rgb(5, 6, 8);
pub const WARN: Color32 = Color32::from_rgb(255, 196, 92);

pub struct Flavor {
    pub name: &'static str,
    pub tint: Rgb,
    pub deep: Rgb,
}

/// Smaki napoju. Zmieniają kolor szklanki, tła, logo i przycisków.
pub const FLAVORS: &[Flavor] = &[
    Flavor { name: "Malina", tint: [1.0, 0.30, 0.48], deep: [0.30, 0.02, 0.11] },
    Flavor { name: "Lód", tint: [0.62, 0.90, 1.0], deep: [0.03, 0.15, 0.23] },
    Flavor { name: "Brzoskwinia", tint: [1.0, 0.62, 0.36], deep: [0.27, 0.08, 0.02] },
    Flavor { name: "Mięta", tint: [0.42, 0.95, 0.72], deep: [0.01, 0.20, 0.14] },
    Flavor { name: "Jeżyna", tint: [0.68, 0.52, 1.0], deep: [0.12, 0.05, 0.30] },
];

pub fn flavor_target(i: usize) -> [f32; 6] {
    let f = &FLAVORS[i.min(FLAVORS.len() - 1)];
    [f.tint[0], f.tint[1], f.tint[2], f.deep[0], f.deep[1], f.deep[2]]
}
pub fn flavor_springs(i: usize) -> [Spring; 6] {
    flavor_target(i).map(Spring::at)
}
pub fn colors(s: &[Spring; 6]) -> (Rgb, Rgb) {
    let c = |i: usize| s[i].x.clamp(0.0, 1.0);
    ([c(0), c(1), c(2)], [c(3), c(4), c(5)])
}
pub fn color(c: Rgb) -> Color32 {
    Color32::from_rgb((c[0] * 255.0) as u8, (c[1] * 255.0) as u8, (c[2] * 255.0) as u8)
}

pub fn display(size: f32) -> FontId {
    FontId::new(size, FontFamily::Name("display".into()))
}
pub fn bold(size: f32) -> FontId {
    FontId::new(size, FontFamily::Name("bold".into()))
}
pub fn body(size: f32) -> FontId {
    FontId::proportional(size)
}
pub fn icon(size: f32) -> FontId {
    FontId::new(size, FontFamily::Name("phosphor".into()))
}

pub fn icon_fill(size: f32) -> FontId {
    FontId::new(size, FontFamily::Name("fill".into()))
}

pub fn install(ctx: &egui::Context) {
    let mut f = FontDefinitions::default();
    for (n, d) in [
        ("display", include_bytes!("../../assets/fonts/Unbounded_500Medium.ttf").as_slice()),
        ("bold", include_bytes!("../../assets/fonts/Onest_600SemiBold.ttf").as_slice()),
        ("body", include_bytes!("../../assets/fonts/Onest_400Regular.ttf").as_slice()),
    ] {
        f.font_data.insert(n.into(), Arc::new(FontData::from_static(d)));
    }
    f.font_data.insert("phosphor".into(), Arc::new(egui_phosphor::Variant::Regular.font_data()));
    f.font_data.insert("fill".into(), Arc::new(egui_phosphor::Variant::Fill.font_data()));
    f.families.get_mut(&FontFamily::Proportional).unwrap().insert(0, "body".into());
    let fallback = f.families[&FontFamily::Proportional].clone();
    for n in ["display", "bold", "phosphor", "fill"] {
        let mut list = vec![n.to_owned()];
        list.extend(fallback.clone());
        f.families.insert(FontFamily::Name(n.into()), list);
    }
    ctx.set_fonts(f);

    ctx.set_theme(egui::Theme::Dark);
    ctx.style_mut_of(egui::Theme::Dark, |s| {
        use egui::TextStyle::*;
        for (t, size) in [(Body, 15.0), (Button, 15.0), (Heading, 22.0), (Small, 13.0)] {
            s.text_styles.insert(t, body(size));
        }
        s.interaction.selectable_labels = false;
        s.spacing.item_spacing = egui::vec2(10.0, 10.0);
        s.spacing.button_padding = egui::vec2(14.0, 9.0);
        s.spacing.interact_size.y = 40.0;
        s.spacing.scroll = egui::style::ScrollStyle::floating();
        let v = &mut s.visuals;
        v.override_text_color = Some(TEXT);
        v.window_fill = Color32::from_rgb(16, 17, 20);
        v.panel_fill = Color32::TRANSPARENT;
        v.extreme_bg_color = Color32::from_rgba_unmultiplied(255, 255, 255, 14);
        v.window_stroke = Stroke::new(1.0_f32, Color32::from_white_alpha(28));
        v.menu_corner_radius = CornerRadius::same(14);
        v.window_corner_radius = CornerRadius::same(18);
        v.text_cursor.stroke = Stroke::new(2.0_f32, TEXT);
        v.selection.bg_fill = Color32::from_white_alpha(56);
        v.selection.stroke = Stroke::new(1.0_f32, Color32::from_white_alpha(120));
        for (w, a, b) in [
            (&mut v.widgets.inactive, 14, 26),
            (&mut v.widgets.hovered, 24, 60),
            (&mut v.widgets.active, 34, 90),
            (&mut v.widgets.open, 24, 60),
        ] {
            w.weak_bg_fill = Color32::from_white_alpha(a);
            w.bg_fill = Color32::from_white_alpha(a);
            w.bg_stroke = Stroke::new(1.0_f32, Color32::from_white_alpha(b));
            w.corner_radius = CornerRadius::same(12);
            w.expansion = 0.0;
        }
        v.widgets.noninteractive.corner_radius = CornerRadius::same(12);
    });
}

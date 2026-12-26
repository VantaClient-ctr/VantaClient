#![cfg_attr(all(windows, not(debug_assertions)), windows_subsystem = "windows")]

use eframe::egui;

fn main() -> eframe::Result {
    let icon = eframe::icon_data::from_png_bytes(include_bytes!("../assets/icon.png")).unwrap_or_default();
    let options = eframe::NativeOptions {
        viewport: egui::ViewportBuilder::default()
            .with_title("Vanta Client")
            .with_app_id("vanta-client")
            .with_inner_size([1120.0, 680.0])
            .with_min_inner_size([980.0, 620.0])
            .with_decorations(false)
            .with_transparent(true)
            .with_icon(icon),
        renderer: eframe::Renderer::Glow,
        centered: true,
        ..Default::default()
    };
    eframe::run_native(
        "Vanta Client",
        options,
        Box::new(|cc| Ok(Box::new(vanta::app::App::new(cc)?))),
    )
}

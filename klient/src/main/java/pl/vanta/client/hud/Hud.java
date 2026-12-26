package pl.vanta.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import pl.vanta.client.Config;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

import java.util.List;

public final class Hud {
    public static final int MARGIN = 6;
    public static final List<HudPart> PARTS = List.of(
        new Parts.Info("fps", "FPS", "Liczba klatek na sekundę", 0, 0, mc -> mc.getFps() + " FPS"),
        new Parts.Info("ping", "Ping", "Opóźnienie do serwera", 0, 0.065f, Parts::ping),
        new Parts.Info("coords", "Współrzędne", "Pozycja i kierunek", 0, 0.13f, Parts::coords),
        new Parts.Keys(),
        new Parts.Armor(),
        new Parts.Effects());

    private Hud() {}

    public static float x(HudPart p, int screen) {
        Config.Place c = p.place();
        return MARGIN + c.x * Math.max(0, screen - 2 * MARGIN - p.width() * c.scale);
    }

    public static float y(HudPart p, int screen) {
        Config.Place c = p.place();
        return MARGIN + c.y * Math.max(0, screen - 2 * MARGIN - p.height() * c.scale);
    }

    public static void render(GuiGraphics g, boolean preview) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        for (HudPart p : PARTS) {
            if (!Vanta.config.on(p.id) || !p.visible(preview)) {
                continue;
            }
            Draw.push(g);
            Draw.translate(g, x(p, g.guiWidth()), y(p, g.guiHeight()));
            Draw.scale(g, p.place().scale);
            p.draw(g, preview);
            Draw.pop(g);
        }
    }
}

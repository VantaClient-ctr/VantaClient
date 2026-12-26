package pl.vanta.client.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import pl.vanta.client.Config;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.play.Fight;

import java.util.List;

public final class Hud {
    public static final int MARGIN = 6;
    public static final List<HudPart> PARTS = List.of(
        new Parts.Info("fps", 0, mc -> mc.getFps() + " FPS"),
        new Parts.Info("ping", 20, Parts::ping),
        new Parts.Info("coords", 40, Parts::coords),
        new Parts.Info("clock", 60, mc -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))),
        new Parts.Info("session", 80, Parts::session),
        new Parts.Info("speed", 100, Parts::speed),
        new Parts.Info("biome", 120, Parts::biome),
        new Parts.Info("day", 140, mc -> "Dzień " + (mc.level.getDayTime() / 24000 + 1)),
        new Parts.Info("server", 160, mc -> mc.getCurrentServer() == null ? "Świat solo" : mc.getCurrentServer().ip),
        new Parts.Info("memory", 180, Parts::memory),
        new Parts.Info("combo", 200, mc -> "Combo " + Fight.combo),
        new Parts.Info("reach", 220, mc -> String.format(java.util.Locale.ROOT, "%.2f bl.", Fight.reach).replace('.', ',').replace("bl,", "bl.")),
        new Parts.Compass(),
        new Parts.Graph(),
        new Parts.Held(),
        new Parts.Stock(),
        new Parts.Keys(),
        new Parts.Armor(),
        new Parts.Effects(),
        new Parts.Song(),
        new Parts.LoreText());

    private Hud() {}

    public static HudPart part(String id) {
        return PARTS.stream().filter(p -> p.id.equals(id)).findFirst().orElseThrow();
    }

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

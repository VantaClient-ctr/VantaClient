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
        new Parts.Info("fps", mc -> mc.getFps() + " FPS"),
        new Parts.Info("ping", Parts::ping),
        new Parts.Info("coords", Parts::coords),
        new Parts.Info("clock", mc -> java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))),
        new Parts.Info("session", Parts::session),
        new Parts.Info("speed", Parts::speed),
        new Parts.Info("biome", Parts::biome),
        new Parts.Info("day", mc -> "Dzień " + (mc.level.getDayTime() / 24000 + 1)),
        new Parts.Info("server", mc -> mc.getCurrentServer() == null ? "Świat solo" : Vanta.config.on("stream") ? "Serwer ukryty" : mc.getCurrentServer().ip),
        new Parts.Info("memory", Parts::memory),
        new Parts.Info("combo", mc -> "Combo " + Fight.combo),
        new Parts.Info("reach", mc -> String.format(java.util.Locale.ROOT, "%.2f bl.", Fight.reach).replace('.', ',').replace("bl,", "bl.")),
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

    private static final List<float[]> AREAS = new java.util.ArrayList<>();

    /** Prostokąty narysowanych elementów, z małym zapasem na poświatę. */
    static List<float[]> areas() {
        return AREAS;
    }

    public static void render(GuiGraphics g, boolean preview) {
        if (Minecraft.getInstance().player == null) {
            return;
        }
        if (preview || !Vanta.config.on("hudrate") || !Cache.works()) {
            for (HudPart p : PARTS) {
                draw(g, p, preview, false);
            }
            return;
        }
        Cache.draw(g, () -> {
            AREAS.clear();
            for (HudPart p : PARTS) {
                if (!p.smooth()) {
                    draw(g, p, false, true);
                }
            }
        });
        for (HudPart p : PARTS) {
            if (p.smooth()) {
                draw(g, p, false, false);
            }
        }
    }

    private static void draw(GuiGraphics g, HudPart p, boolean preview, boolean note) {
        if (!Vanta.config.on(p.id) || !p.visible(preview)) {
            return;
        }
        float x = x(p, g.guiWidth()), y = y(p, g.guiHeight()), s = p.place().scale;
        if (note) {
            AREAS.add(new float[] {x - 4, y - 4, x + p.width() * s + 4, y + p.height() * s + 4});
        }
        Draw.push(g);
        Draw.translate(g, x, y);
        Draw.scale(g, s);
        p.draw(g, preview);
        Draw.pop(g);
    }
}

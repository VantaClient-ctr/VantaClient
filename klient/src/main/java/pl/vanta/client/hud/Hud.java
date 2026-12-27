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
        new Parts.Info("tps", mc -> pl.vanta.client.play.Tps.show()),
        new Parts.Info("food", mc -> "Nasycenie " + Math.round(mc.player.getFoodData().getSaturationLevel())),
        new Parts.Info("xp", mc -> "Poziom " + mc.player.experienceLevel + ", brakuje " + Math.max(0, Math.round((1 - mc.player.experienceProgress) * mc.player.getXpNeededForNextLevel()))),
        new Parts.Info("online", mc -> mc.getConnection() == null ? "Graczy: 1" : "Graczy: " + mc.getConnection().getOnlinePlayers().size()),
        new Parts.Info("stoper", Parts::stoper),
        new Parts.Info("pack", pl.vanta.client.play.Extras::pack),
        new Parts.Island(),
        new Parts.Worn(),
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
        if (Minecraft.getInstance().player != null) {
            PARTS.forEach(p -> draw(g, p, preview));
        }
    }

    private static void draw(GuiGraphics g, HudPart p, boolean preview) {
        if (!Vanta.config.on(p.id) || !p.visible(preview)) {
            return;
        }
        float x = x(p, g.guiWidth()), y = y(p, g.guiHeight()), s = p.place().scale;
        Draw.push(g);
        Draw.translate(g, x, y);
        Draw.scale(g, s);
        p.draw(g, preview);
        Draw.pop(g);
    }
}

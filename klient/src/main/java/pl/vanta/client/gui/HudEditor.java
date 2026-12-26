package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import pl.vanta.client.Config;
import pl.vanta.client.Vanta;
import pl.vanta.client.hud.Hud;
import pl.vanta.client.hud.HudPart;

/** Przesuwanie elementów myszką. Kółko zmienia rozmiar. */
public final class HudEditor extends Screen {
    private static final float SNAP = 5;
    private HudPart held;
    private double grabX, grabY;

    public HudEditor() {
        super(Component.literal("Układ ekranu"));
    }

    private HudPart at(double mx, double my) {
        for (int i = Hud.PARTS.size() - 1; i >= 0; i--) {
            HudPart p = Hud.PARTS.get(i);
            float x = Hud.x(p, width), y = Hud.y(p, height), s = p.place().scale;
            if (Vanta.config.on(p.id) && mx >= x && my >= y && mx < x + p.width() * s && my < y + p.height() * s) {
                return p;
            }
        }
        return null;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x70050608);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        g.fill(width / 2, 0, width / 2 + 1, height, 0x22FFFFFF);
        g.fill(0, height / 2, width, height / 2 + 1, 0x22FFFFFF);
        HudPart hot = held != null ? held : at(mx, my);
        if (hot != null) {
            float s = hot.place().scale;
            Draw.round(g, Hud.x(hot, width) - 2, Hud.y(hot, height) - 2, hot.width() * s + 4, hot.height() * s + 4, 9,
                Draw.alpha(Vanta.config.tint(), 0.8f));
        }
        Hud.render(g, true);
        Component info = Draw.ui("Przeciągnij element. Kółko zmienia rozmiar, prawy przycisk przywraca miejsce.");
        float w = Draw.width(info) * 0.9f + 24;
        Draw.glass(g, (width - w) / 2, height * 0.32f, w, 22, 11, 0);
        Draw.center(g, info, width / 2f, height * 0.32f + 7, 0.9f, Draw.TEXT);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        HudPart p = at(mx, my);
        if (p == null) {
            return super.mouseClicked(mx, my, button);
        }
        if (button == 1) {
            Vanta.config.places.remove(p.id);
        } else {
            held = p;
            grabX = mx - Hud.x(p, width);
            grabY = my - Hud.y(p, height);
        }
        return true;
    }

    private static float free(double pos, float size, int screen) {
        float room = screen - 2 * Hud.MARGIN - size;
        if (room <= 0) {
            return 0;
        }
        double p = pos - Hud.MARGIN;
        if (Math.abs(p - room / 2) < SNAP) {
            p = room / 2;
        }
        return (float) Mth.clamp(p < SNAP ? 0 : p > room - SNAP ? room : p, 0, room) / room;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held == null) {
            return false;
        }
        Config.Place c = held.edit();
        c.x = free(mx - grabX, held.width() * c.scale, width);
        c.y = free(my - grabY, held.height() * c.scale, height);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = null;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        HudPart p = at(mx, my);
        if (p != null) {
            p.edit().scale = Mth.clamp(Math.round((p.place().scale + dy * 0.1) * 10) / 10f, 0.5f, 2.5f);
        }
        return true;
    }

    @Override
    public void onClose() {
        Vanta.config.save();
        minecraft.setScreen(new VantaScreen(null));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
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
        if (guideX >= 0) {
            Draw.round(g, guideX - 0.25f, 0, 0.5f, height, 0, Vanta.config.tint());
        }
        if (guideY >= 0) {
            Draw.round(g, 0, guideY - 0.25f, width, 0.5f, 0, Vanta.config.tint());
        }
        Component info = Draw.ui("Przeciągnij element. Kółko: rozmiar. Strzałki: po jednym punkcie. Prawy przycisk: od nowa.");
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

    private float guideX = -1, guideY = -1;

    /** Przyciąga krawędzie i środek do innych elementów. Zwraca przesunięcie, a linię zapamiętuje do narysowania. */
    private double snap(double pos, float size, boolean across) {
        double best = SNAP, shift = 0;
        float line = -1;
        for (HudPart p : Hud.PARTS) {
            if (p == held || !Vanta.config.on(p.id)) {
                continue;
            }
            float s = p.place().scale, a = across ? Hud.x(p, width) : Hud.y(p, height), l = (across ? p.width() : p.height()) * s;
            float[] theirs = {a, a + l / 2, a + l};
            double[] mine = {pos, pos + size / 2, pos + size};
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    double d = theirs[j] - mine[i];
                    if ((i == 1) == (j == 1) && Math.abs(d) < best) {
                        best = Math.abs(d);
                        shift = d;
                        line = theirs[j];
                    }
                }
            }
        }
        if (across) {
            guideX = line;
        } else {
            guideY = line;
        }
        return pos + shift;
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
        c.x = free(snap(mx - grabX, held.width() * c.scale, true), held.width() * c.scale, width);
        c.y = free(snap(my - grabY, held.height() * c.scale, false), held.height() * c.scale, height);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        last = held != null ? held : last;
        held = null;
        guideX = guideY = -1;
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

    private HudPart last;

    /** Strzałki przesuwają ostatnio dotknięty element o jeden punkt, z Shiftem o dziesięć. */
    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : key == GLFW.GLFW_KEY_RIGHT ? 1 : 0, dy = key == GLFW.GLFW_KEY_UP ? -1 : key == GLFW.GLFW_KEY_DOWN ? 1 : 0;
        if (last == null || dx == 0 && dy == 0) {
            return super.keyPressed(key, scan, mods);
        }
        Config.Place c = last.edit();
        int step = hasShiftDown() ? 10 : 1;
        c.x = Mth.clamp(c.x + dx * step / Math.max(1, width - 2f * Hud.MARGIN - last.width() * c.scale), 0, 1);
        c.y = Mth.clamp(c.y + dy * step / Math.max(1, height - 2f * Hud.MARGIN - last.height() * c.scale), 0, 1);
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

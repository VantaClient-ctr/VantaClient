package pl.vanta.client.skin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

/** Szklane wersje zwykłych elementów gry. */
public final class Widgets {
    private static float slot = -1;

    private Widgets() {}

    public static void button(GuiGraphics g, float x, float y, float w, float h, float hover, boolean active, float a) {
        int tint = Vanta.config.tint();
        float r = Math.min(7, Math.min(w, h) / 2);
        if (hover > 0.02f) {
            Draw.shadow(g, x, y, w, h, 7, Draw.alpha(tint, 0.35f * hover * a));
        }
        Draw.glass(g, x, y, w, h, r, hover * 0.5f, active ? a : a * 0.55f);
        if (hover > 0.02f) {
            float px = 0.5f;
            Draw.round(g, x + px, y + px, w - 1, h - 1, r - px, Draw.alpha(tint, 0.35f * hover * a), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.25f), 0.8f * hover * a));
        }
    }

    public static void slider(GuiGraphics g, float x, float y, float w, float h, float value, float hover, boolean active, float a) {
        int tint = Vanta.config.tint();
        button(g, x, y, w, h, hover * 0.25f, active, a);
        float knob = 3, kx = x + 1.5f + value * (w - knob - 3), r = 6;
        Draw.round(g, x + 1, y + 1, Math.max(2 * r, kx + knob + 0.5f - x), h - 2, r, Draw.alpha(Draw.mix(tint, Draw.DARK, 0.25f), 0.5f * a), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.45f), 0.6f * a));
        Draw.round(g, kx, y + 3.5f, knob, h - 7, 1.5f, Draw.alpha(0xFFFFFFFF, a), Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.65f - 0.4f * hover), a));
    }

    public static void field(GuiGraphics g, float x, float y, float w, float h, boolean focus) {
        int tint = Vanta.config.tint();
        if (focus) {
            Draw.shadow(g, x, y, w, h, 7, Draw.alpha(tint, 0.35f));
            Draw.round(g, x - 0.5f, y - 0.5f, w + 1, h + 1, 6.5f, tint);
        }
        Draw.glass(g, x, y, w, h, 6, 0);
        Draw.round(g, x + 0.5f, y + 0.5f, w - 1, h - 1, 5.5f, 0xC0060709);
    }

    /** Napis czcionką Vanty. Zwraca fałsz, gdy jest za długi i musi się przewijać po staremu. */
    public static boolean label(GuiGraphics g, Component text, float x, float y, float w, float h, boolean active, float a) {
        Component c = text.copy().withStyle((Style s) -> s.withFont(Vanta.id("ui_big")));
        float size = Draw.width(c);
        if (size > w - 6) {
            return false;
        }
        Draw.text(g, c, x + (w - size) / 2, y + h / 2 - 4, 1, Draw.alpha(active ? 0xFFFFFFFF : Draw.DIM, a));
        return true;
    }

    public static void tooltip(GuiGraphics g, int x, int y, int w, int h, int z) {
        Draw.push(g);
        g.pose().translate(0, 0, z);
        Draw.shadow(g, x - 4, y - 4, w + 8, h + 8, 8, 0x90000000);
        Draw.round(g, x - 4.5f, y - 4.5f, w + 9, h + 9, 6.5f, Draw.alpha(Vanta.config.tint(), 0.85f), 0x30FFFFFF);
        Draw.round(g, x - 4, y - 4, w + 8, h + 8, 6, 0xF514161B, 0xF50A0B0E);
        Draw.pop(g);
    }

    /** Części zwykłego paska. Zwraca fałsz dla tych, których Vanta nie rysuje. */
    public static boolean hotbar(GuiGraphics g, String sprite, int x, int y, int w, int h) {
        switch (sprite) {
            case "hud/hotbar" -> {
                Draw.shadow(g, x, y, w, h, 8, 0x60000000);
                Draw.glass(g, x, y, w, h, 7, 0, 0.9f);
                for (int i = 1; i < 9; i++) {
                    Draw.round(g, x + 1 + i * 20 - 0.25f, y + 6, 0.5f, h - 12, 0, 0x1CFFFFFF);
                }
            }
            case "hud/hotbar_selection" -> {
                // Kratka jest o piksel większa niż miejsce na przedmiot.
                float to = x + 1;
                slot = slot < 0 || !Feature.BAR_SMOOTH.on() || Math.abs(slot - to) > 400 ? to : slot + (to - slot) * 0.32f;
                int c = Feature.BAR_COLOR.color();
                Draw.shadow(g, slot + 1, y + 1, 20, 22, 7, Draw.alpha(c, 0.5f));
                Draw.round(g, slot + 1, y + 1, 20, 22, 7, Draw.mix(c, 0xFFFFFFFF, 0.35f), c);
                Draw.round(g, slot + 2, y + 2, 18, 20, 6, 0xE0121418, Draw.alpha(Draw.mix(c, Draw.DARK, 0.55f), 0.92f));
            }
            case "hud/hotbar_offhand_left" -> Draw.glass(g, x, y + 1, 22, 22, 7, 0, 0.9f);
            case "hud/hotbar_offhand_right" -> Draw.glass(g, x + 7, y + 1, 22, 22, 7, 0, 0.9f);
            default -> {
                return false;
            }
        }
        return true;
    }
}

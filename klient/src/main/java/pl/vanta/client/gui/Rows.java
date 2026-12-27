package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Flavor;
import pl.vanta.client.Setting;
import pl.vanta.client.Vanta;

import java.util.List;

import static pl.vanta.client.gui.Motion.in;

/** Przewijana lista ustawień: suwaki, przełączniki, wybór z listy, kolory i tekst. */
public final class Rows {
    private final Motion motion;
    private List<Setting> list = List.of();
    private float x, top, w, bottom, scroll, scrollTo;
    private Setting held, typing, open;
    /** Który pasek koloru jest trzymany: 1 barwa, 2 odcień. */
    private int strip;

    public Rows(Motion motion) {
        this.motion = motion;
    }

    public void show(List<Setting> settings) {
        list = settings;
        held = typing = open = null;
        scroll = scrollTo = 0;
    }

    public void place(float x, float top, float w, float bottom) {
        this.x = x;
        this.top = top;
        this.w = w;
        this.bottom = bottom;
    }

    private float tall(Setting s) {
        return switch (s.kind) {
            case COLOR -> s.custom() ? 82 : 48;
            case SWITCH -> 28;
            case CHOICE -> s == open ? 40 + s.options.length * 17 : 40;
            default -> 38;
        };
    }

    public float height() {
        float h = 0;
        for (Setting s : list) {
            h += tall(s);
        }
        return h;
    }

    public float scroll() {
        return scroll;
    }

    /** `extra` to miejsce na dodatkową treść pod listą. */
    public void draw(GuiGraphics g, int mx, int my, float extra) {
        float view = bottom - top, content = height() + extra, max = Math.max(0, content - view);
        scrollTo = Mth.clamp(scrollTo, 0, max);
        scroll = max == 0 ? 0 : scroll + (scrollTo - scroll) * (1 - (float) Math.exp(-motion.dt * 16));
        boolean inside = my >= top && my < bottom;
        float y = top - scroll;
        for (Setting s : list) {
            float t = tall(s);
            if (y + t > top && y < bottom) {
                row(g, s, y, inside ? mx : -1, my);
            }
            y += t;
        }
        if (max > 0) {
            float h = view * view / content;
            Draw.round(g, x + w + 5, top, 3, view, 1.5f, 0x14FFFFFF);
            Draw.round(g, x + w + 5, top + (view - h) * scroll / max, 3, h, 1.5f, 0x70FFFFFF);
        }
    }

    private void row(GuiGraphics g, Setting s, float y, int mx, int my) {
        int tint = Vanta.config.tint();
        Draw.text(g, Draw.fit(s.label, w - 46), x, y + 5, 0.98f, Draw.TEXT);
        switch (s.kind) {
            case SLIDER -> {
                Component v = Draw.ui(s.show());
                float vw = Draw.width(v) * 0.88f + 10;
                Draw.round(g, x + w - vw, y + 2, vw, 14, 5, 0x22FFFFFF);
                Draw.text(g, v, x + w - vw + 5, y + 5.5f, 0.88f, Draw.TEXT);
                float t = (s.get() - s.min) / (s.max - s.min), k = x + 5 + t * (w - 10);
                Draw.round(g, x, y + 22, w, 5, 2.5f, 0x26FFFFFF);
                Draw.round(g, x, y + 22, k - x, 5, 2.5f, Draw.mix(tint, 0xFFFFFFFF, 0.25f), tint);
                float hot = motion.to("s" + s.key, held == s || in(mx, my, x, y + 17, w, 15)), r = 5 + hot;
                Draw.shadow(g, k - r, y + 24.5f - r, 2 * r, 2 * r, 5, Draw.alpha(tint, 0.6f * hot));
                Draw.round(g, k - r, y + 24.5f - r, 2 * r, 2 * r, r, 0xFFFFFFFF, 0xFFE2E6EA);
            }
            case SWITCH -> Draw.toggle(g, x + w - 24, y + 4, motion.to("w" + s.key, s.on()));
            case CHOICE -> {
                float h = motion.to("c" + s.key, s == open || in(mx, my, x, y + 17, w, 18));
                float all = s == open ? 18 + s.options.length * 17 : 18;
                Draw.glass(g, x, y + 17, w, all, 7, h);
                Draw.text(g, Draw.ui(s.options[s.index()]), x + 8, y + 22.5f, 0.98f, Draw.TEXT);
                Draw.center(g, Draw.icon(s == open ? Icon.CARET_DOWN : Icon.CARET_UP_DOWN), x + w - 11, y + 21.5f, 0.75f, Draw.SOFT);
                for (int i = 0; s == open && i < s.options.length; i++) {
                    float oy = y + 35 + i * 17;
                    boolean over = in(mx, my, x, oy, w, 17), on = s.index() == i;
                    if (on || over) {
                        Draw.round(g, x + 3, oy, w - 6, 16, 5, on ? Draw.alpha(tint, 0.85f) : 0x22FFFFFF);
                    }
                    Draw.text(g, Draw.ui(s.options[i]), x + 9, oy + 4.5f, 0.92f, on ? 0xFF14060B : Draw.SOFT);
                }
            }
            case COLOR -> color(g, s, y, mx, my);
            case TEXT -> {
                boolean on = typing == s;
                Draw.glass(g, x, y + 17, w, 18, 7, on ? 1 : motion.to("e" + s.key, in(mx, my, x, y + 17, w, 18)));
                String v = s.text();
                while (!v.isEmpty() && Draw.width(Draw.wide(v)) * 0.95f > w - 18) {
                    v = v.substring(1);
                }
                Draw.text(g, Draw.wide(v), x + 7, y + 22.5f, 0.95f, Draw.TEXT);
                if (on && System.currentTimeMillis() / 500 % 2 == 0) {
                    Draw.round(g, x + 8 + Draw.width(Draw.wide(v)) * 0.95f, y + 21, 1, 10, 0, tint);
                }
            }
        }
    }

    private void color(GuiGraphics g, Setting s, float y, int mx, int my) {
        int n = Setting.PALETTE.length;
        Component hex = Draw.ui(String.format("#%06X", s.color() & 0xFFFFFF));
        float hw = Draw.width(hex) * 0.8f + 8;
        Draw.round(g, x + w - hw, y + 3, hw, 13, 4, 0x22FFFFFF);
        Draw.text(g, hex, x + w - hw + 4, y + 6.5f, 0.8f, Draw.SOFT);
        for (int i = 0; i < n; i++) {
            float cx = x + w * (i + 0.5f) / n, cy = y + 29, r = 5.6f + motion.to("q" + s.key + i, in(mx, my, cx - w / n / 2, y + 19, w / n, 20));
            int c = i == Setting.CUSTOM ? s.picked() : Setting.swatch(i);
            if (s.index() == i) {
                Draw.round(g, cx - 8, cy - 8, 16, 16, 8, 0xFFFFFFFF);
                Draw.round(g, cx - 7, cy - 7, 14, 14, 7, 0xFF101216);
                r = 5.6f;
            }
            if (i == Setting.RAINBOW) {
                Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Flavor.rainbow(0), Flavor.rainbow(0.45f));
            } else {
                Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Draw.mix(c, 0xFFFFFFFF, 0.2f), Draw.mix(c, Draw.DARK, 0.08f));
            }
            if (i == 0 || i == Setting.CUSTOM) {
                int lum = (c >> 16 & 255) * 3 + (c >> 8 & 255) * 6 + (c & 255);
                Draw.center(g, Draw.icon(i == 0 ? Icon.HOURGLASS_HIGH : Icon.PAINT_BRUSH), cx, cy - 4.2f, 0.6f, lum > 1100 ? 0xFF14060B : 0xFFFFFFFF);
            }
        }
        if (s.custom()) {
            float[] hsv = s.hsv();
            int cells = 48;
            for (int i = 0; i < cells; i++) {
                float a = i / (float) (cells - 1), px = x + 2 + (w - 4) * i / cells, pw = (w - 4) / cells + 0.4f;
                Draw.round(g, px, y + 44, pw, 10, 0, Flavor.hue(a, 1, 1));
                Draw.round(g, px, y + 61, pw, 10, 0, tone(hsv[0], a));
            }
            mark(g, x + 2 + (w - 4) * hsv[0], y + 49, Flavor.hue(hsv[0], 1, 1));
            mark(g, x + 2 + (w - 4) * hsv[1], y + 66, s.picked());
        }
    }

    private void mark(GuiGraphics g, float cx, float cy, int c) {
        Draw.round(g, cx - 6.5f, cy - 6.5f, 13, 13, 6.5f, 0xFFFFFFFF);
        Draw.round(g, cx - 5, cy - 5, 10, 10, 5, c);
    }

    /** Od bieli przez czysty kolor do czerni. */
    static int tone(float hue, float t) {
        return t < 0.5f ? Flavor.hue(hue, t * 2, 1) : Flavor.hue(hue, 1, 2 - t * 2);
    }

    private void slide(double mx) {
        if (strip > 0) {
            float t = (float) Mth.clamp((mx - x - 2) / (w - 4), 0, 1);
            float[] hsv = held.hsv();
            held.pick(strip == 1 ? Math.min(t, 0.999f) : hsv[0], strip == 2 ? t : hsv[1]);
        } else {
            held.set(held.min + (float) Mth.clamp((mx - x - 5) / (w - 10), 0, 1) * (held.max - held.min));
        }
    }

    public boolean click(double mx, double my) {
        typing = null;
        Setting was = open;
        open = null;
        if (my < top || my >= bottom || mx < x - 4 || mx > x + w + 4) {
            return false;
        }
        // Lista była rozwinięta w chwili kliknięcia, więc wysokości liczymy tak samo.
        open = was;
        float y = top - scroll;
        for (Setting s : list) {
            float t = tall(s);
            if (my >= y && my < y + t) {
                open = null;
                switch (s.kind) {
                    case SLIDER -> {
                        held = s;
                        strip = 0;
                        slide(mx);
                    }
                    case SWITCH -> s.set(s.on() ? 0 : 1);
                    case CHOICE -> {
                        int i = (int) Math.floor((my - y - 35) / 17);
                        if (was == s && i >= 0 && i < s.options.length) {
                            s.set(i);
                        } else if (was != s) {
                            open = s;
                        }
                    }
                    case COLOR -> {
                        if (s.custom() && my > y + 41) {
                            held = s;
                            strip = my < y + 57 ? 1 : 2;
                            slide(mx);
                        } else if (my > y + 17) {
                            s.set((int) Mth.clamp((mx - x) / w * Setting.PALETTE.length, 0, Setting.PALETTE.length - 1));
                        }
                    }
                    case TEXT -> typing = s;
                }
                Vanta.config.save();
                return true;
            }
            y += t;
        }
        open = null;
        return false;
    }

    public boolean drag(double mx) {
        if (held == null) {
            return false;
        }
        slide(mx);
        return true;
    }

    public void release() {
        if (held != null) {
            held = null;
            Vanta.config.save();
        }
    }

    public void wheel(double dy) {
        scrollTo -= (float) dy * 38;
    }

    public boolean typing() {
        return typing != null;
    }

    public boolean chars(char c) {
        if (typing != null && c >= ' ' && typing.text().length() < 80) {
            typing.setText(typing.text() + c);
            return true;
        }
        return false;
    }

    public boolean key(int key, boolean all) {
        if (typing == null) {
            return false;
        }
        String v = typing.text();
        if (key == GLFW.GLFW_KEY_BACKSPACE && !v.isEmpty()) {
            typing.setText(all ? "" : v.substring(0, v.length() - 1));
        } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
            typing = null;
            Vanta.config.save();
        }
        return true;
    }
}

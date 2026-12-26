package pl.vanta.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import pl.vanta.client.Vanta;

/** Rysowanie w stylu launchera. Cały kod zależny od wersji gry trzymamy w jednym miejscu. */
public final class Draw {
    public static final int TEXT = 0xFFF2F5F7, SOFT = 0xFFB0B9C1, DIM = 0xFF88929B, DARK = 0xFF050608;
    private static final Style UI = Style.EMPTY.withFont(Vanta.id("ui"));
    private static final Style TITLE = Style.EMPTY.withFont(Vanta.id("title"));

    private Draw() {}

    public static int alpha(int color, float a) {
        return (color & 0xFFFFFF) | Math.round((color >>> 24) * Math.clamp(a, 0f, 1f)) << 24;
    }

    public static int mix(int a, int b, float t) {
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            out |= Math.round(x + (y - x) * Math.clamp(t, 0f, 1f)) << s;
        }
        return out;
    }

    /** Powiększenie całego menu. Dzięki niemu rogi liczą się w prawdziwych pikselach ekranu. */
    public static float zoom = 1;

    private static float pixels() {
        return (float) Minecraft.getInstance().getWindow().getGuiScale() * zoom;
    }

    /** Zaokrąglony prostokąt z wygładzonymi rogami, liczony w pikselach ekranu. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        round(g, x, y, w, h, r, color, color);
    }

    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int top, int bottom) {
        round(g, x, y, w, h, r, r, top, bottom);
    }

    /** Osobne zaokrąglenie góry i dołu. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float up, float down, int top, int bottom) {
        if (w <= 0 || h <= 0 || (top >>> 24) + (bottom >>> 24) == 0) {
            return;
        }
        float s = pixels();
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        int hh = y1 - y0, most = Math.min(x1 - x0, hh) / 2, a = Math.min(Math.round(up * s), most), b = Math.min(Math.round(down * s), most);
        push(g);
        scale(g, 1 / s);
        for (int i = 0; i < a; i++) {
            arc(g, x0, x1, y0 + i, a, i, mix(top, bottom, i / (float) hh));
        }
        for (int i = 0; i < b; i++) {
            arc(g, x0, x1, y1 - 1 - i, b, i, mix(top, bottom, (hh - 1 - i) / (float) hh));
        }
        if (hh > a + b) {
            if (top == bottom) {
                g.fill(x0, y0 + a, x1, y1 - b, top);
            } else {
                g.fillGradient(x0, y0 + a, x1, y1 - b, mix(top, bottom, a / (float) hh), mix(top, bottom, 1 - b / (float) hh));
            }
        }
        pop(g);
    }

    private static void arc(GuiGraphics g, int x0, int x1, int y, int rad, int i, int c) {
        double dy = rad - i - 0.5, inset = rad - Math.sqrt((double) rad * rad - dy * dy);
        // Blisko szczytu łuku krawędź jest prawie pozioma, więc wygładzamy ją na kilku pikselach.
        double dyIn = Math.max(0, dy - 0.5), dyOut = Math.min(rad, dy + 0.5);
        double in = rad - Math.sqrt((double) rad * rad - dyIn * dyIn), outEdge = rad - Math.sqrt((double) rad * rad - dyOut * dyOut);
        int from = (int) Math.floor(in), to = (int) Math.ceil(Math.max(outEdge, inset));
        for (int p = from; p < to; p++) {
            double dx = rad - p - 0.5, d = rad - Math.sqrt(dx * dx + dy * dy) + 0.5;
            if (d > 0.03) {
                int e = alpha(c, (float) Math.min(1, d));
                g.fill(x0 + p, y, x0 + p + 1, y + 1, e);
                g.fill(x1 - p - 1, y, x1 - p, y + 1, e);
            }
        }
        g.fill(x0 + to, y, x1 - to, y + 1, c);
    }

    /** Ciemne szkło z jaśniejszą krawędzią u góry. */
    public static void glass(GuiGraphics g, float x, float y, float w, float h, float r, float hover) {
        glass(g, x, y, w, h, r, hover, 1);
    }

    public static void glass(GuiGraphics g, float x, float y, float w, float h, float r, float hover, float a) {
        float px = 1 / pixels();
        round(g, x, y, w, h, r, alpha(mix(0x48FFFFFF, 0x90FFFFFF, hover), a), alpha(mix(0x14FFFFFF, 0x34FFFFFF, hover), a));
        round(g, x + px, y + px, w - 2 * px, h - 2 * px, r - px, alpha(mix(0xDC13151A, 0xDC1F2229, hover), a), alpha(mix(0xDC090A0D, 0xDC14161B, hover), a));
    }

    /** Miękki cień albo poświata za panelem. */
    public static void shadow(GuiGraphics g, float x, float y, float w, float h, float spread, int color) {
        float[] xs = {x - spread, x + spread, x + w - spread, x + w + spread}, ys = {y - spread, y + spread, y + h - spread, y + h + spread};
        int[] t = {0, 60, 68, 128};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                part(g, SHADOW, xs[i], ys[j], xs[i + 1] - xs[i], ys[j + 1] - ys[j], t[i], t[j], t[i + 1] - t[i], t[j + 1] - t[j], 128, 128, color);
            }
        }
    }

    private static final ResourceLocation SHADOW = Vanta.id("textures/art/shadow.png"), WAVE = Vanta.id("textures/art/wave.png");

    /** Wycinek obrazka rozciągnięty na dowolny prostokąt. */
    public static void part(GuiGraphics g, ResourceLocation tex, float x, float y, float w, float h, float u, float v, int uw, int vh, int tw, int th, int color) {
        if (w <= 0 || h <= 0 || color >>> 24 == 0) {
            return;
        }
        push(g);
        translate(g, x, y);
        g.pose().scale(w / uw, h / vh, 1);
        g.blit(RenderType::guiTextured, tex, 0, 0, u, v, uw, vh, tw, th, color);
        pop(g);
    }

    /** Napój z falującą powierzchnią. `level` to wysokość od dołu. */
    public static void liquid(GuiGraphics g, float x, float y, float w, float h, float r, float level, float phase, int top, int bottom) {
        float crest = 7, body = Math.max(r, level - crest);
        double t = System.currentTimeMillis() % 3600000 / 1000.0;
        float shift = (float) ((t * 13 + phase * 97) % 256), s = pixels();
        // Oba kawałki stykają się dokładnie na granicy piksela, inaczej widać między nimi kreskę.
        float x0 = Math.round(x * s) / s, x1 = Math.round((x + w) * s) / s, edge = Math.round((y + h - body) * s) / s;
        part(g, WAVE, x0, edge - crest, x1 - x0, crest, shift, 0, Math.max(1, Math.round(w * 1.6f)), 16, 256, 16, top);
        round(g, x, edge, w, y + h - edge, 0, r, top, bottom);
    }

    /** Klatka z arkusza animacji. */
    public static void frame(GuiGraphics g, ResourceLocation tex, int cols, int rows, int i, int fw, int fh, float x, float y, float h, int color) {
        part(g, tex, x, y, h * fw / fh, h, i % cols * fw, i / cols * fh, fw, fh, cols * fw, rows * fh, color);
    }

    public static void toggle(GuiGraphics g, float x, float y, float t) {
        int tint = Vanta.config.tint();
        round(g, x, y, 24, 13, 6.5f, mix(0x34FFFFFF, mix(tint, 0xFFFFFFFF, 0.15f), t), mix(0x24FFFFFF, tint, t));
        round(g, x + 1.5f + 11 * t, y + 1.5f, 10, 10, 5, mix(SOFT, 0xFFFFFFFF, t));
    }

    public static Component ui(String s) {
        return Component.literal(s).withStyle(UI);
    }

    /** Zapas z czcionki gry, gdy brakuje liter, na przykład w japońskich tytułach. */
    public static Component wide(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(Vanta.id("ui_big")));
    }

    public static Component icon(String s) {
        return Component.literal(s).withStyle(Style.EMPTY.withFont(Vanta.id("icons")));
    }

    /** Skraca tekst wielokropkiem do podanej szerokości. */
    public static Component fit(String s, float max) {
        if (width(wide(s)) <= max) {
            return wide(s);
        }
        while (!s.isEmpty() && width(wide(s + "…")) > max) {
            s = s.substring(0, s.length() - 1);
        }
        return wide(s.stripTrailing() + "…");
    }

    public static Component title(String s) {
        return Component.literal(s).withStyle(TITLE);
    }

    public static int width(Component c) {
        return Minecraft.getInstance().font.width(c);
    }

    public static void text(GuiGraphics g, Component c, float x, float y, float size, int color) {
        push(g);
        translate(g, x, y);
        scale(g, size);
        g.drawString(Minecraft.getInstance().font, c, 0, 0, color, false);
        pop(g);
    }

    public static void center(GuiGraphics g, Component c, float x, float y, float size, int color) {
        text(g, c, x - width(c) * size / 2, y, size, color);
    }

    /** Fragment obrazka od wysokości `from` do `to` (0..1). */
    public static void image(GuiGraphics g, ResourceLocation tex, float x, float y, float size, float from, float to, int color) {
        picture(g, tex, x, y, size, 256, from, to, color);
    }

    /** `n` to bok obrazka w pikselach. */
    public static void picture(GuiGraphics g, ResourceLocation tex, float x, float y, float size, int n, float from, float to, int color) {
        int a = Math.round(n * from), b = Math.round(n * to);
        if (b <= a) {
            return;
        }
        push(g);
        translate(g, x, y);
        scale(g, size / n);
        g.blit(RenderType::guiTextured, tex, 0, a, 0, a, n, b - a, n, n, color);
        pop(g);
    }

    public static void push(GuiGraphics g) {
        g.pose().pushPose();
    }

    public static void pop(GuiGraphics g) {
        g.pose().popPose();
    }

    public static void translate(GuiGraphics g, float x, float y) {
        g.pose().translate(x, y, 0);
    }

    public static void scale(GuiGraphics g, float s) {
        g.pose().scale(s, s, 1);
    }
}

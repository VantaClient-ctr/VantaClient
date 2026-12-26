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

    /** Zaokrąglony prostokąt z wygładzonymi rogami, liczony w pikselach ekranu. */
    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int color) {
        round(g, x, y, w, h, r, color, color);
    }

    public static void round(GuiGraphics g, float x, float y, float w, float h, float r, int top, int bottom) {
        if (w <= 0 || h <= 0) {
            return;
        }
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        int x0 = Math.round(x * s), y0 = Math.round(y * s), x1 = Math.round((x + w) * s), y1 = Math.round((y + h) * s);
        int hh = y1 - y0, rad = Math.min(Math.round(r * s), Math.min(x1 - x0, hh) / 2);
        push(g);
        scale(g, 1 / s);
        for (int i = 0; i < hh; i++) {
            int d = Math.min(i, hh - 1 - i);
            if (d >= rad) {
                int end = top == bottom ? hh - rad : i + 1;
                g.fill(x0, y0 + i, x1, y0 + end, mix(top, bottom, i / (float) hh));
                i = end - 1;
                continue;
            }
            double dy = rad - d - 0.5, inset = rad - Math.sqrt((double) rad * rad - dy * dy);
            int full = (int) Math.ceil(inset), c = mix(top, bottom, i / (float) hh);
            float edge = (float) (full - inset);
            g.fill(x0 + full, y0 + i, x1 - full, y0 + i + 1, c);
            if (edge > 0.04f && full > 0) {
                g.fill(x0 + full - 1, y0 + i, x0 + full, y0 + i + 1, alpha(c, edge));
                g.fill(x1 - full, y0 + i, x1 - full + 1, y0 + i + 1, alpha(c, edge));
            }
        }
        pop(g);
    }

    /** Słupek o dokładności jednego piksela ekranu, do rysowania fal. */
    public static void column(GuiGraphics g, float x, float top, float w, float bottom, int color) {
        float s = (float) Minecraft.getInstance().getWindow().getGuiScale();
        push(g);
        scale(g, 1 / s);
        g.fill(Math.round(x * s), Math.round(top * s), Math.round((x + w) * s), Math.round(bottom * s), color);
        pop(g);
    }

    /** Ciemne szkło z jaśniejszą krawędzią u góry. */
    public static void glass(GuiGraphics g, float x, float y, float w, float h, float r, float hover) {
        float px = 1 / (float) Minecraft.getInstance().getWindow().getGuiScale();
        round(g, x, y, w, h, r, mix(0x50FFFFFF, 0x90FFFFFF, hover), mix(0x16FFFFFF, 0x30FFFFFF, hover));
        round(g, x + px, y + px, w - 2 * px, h - 2 * px, r - px, mix(0xD8101216, 0xD81B1D23, hover), mix(0xD808090B, 0xD8121317, hover));
    }

    public static void toggle(GuiGraphics g, float x, float y, float t) {
        int tint = Vanta.config.tint();
        round(g, x, y, 24, 13, 6.5f, mix(0x30FFFFFF, tint, t));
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

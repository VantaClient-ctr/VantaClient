package pl.vanta.client.skin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

/** Tło z zasłoną światła i szklanka, wspólne dla ładowania i menu głównego. */
public final class Backdrop {
    public static final int FW = 400, FH = 452;

    private Backdrop() {}

    public static double time() {
        return System.nanoTime() / 1e9 % 100000;
    }

    /** Tło wypełnia cały ekran, powoli płynie i lekko ucieka przed myszą. */
    public static void draw(GuiGraphics g, float mx, float my, float alpha) {
        int w = g.guiWidth(), h = g.guiHeight();
        double t = time();
        float k = Math.max(w / 1280f, h / 720f) * (1.12f + 0.03f * (float) Math.sin(t * 0.11));
        float bw = 1280 * k, bh = 720 * k;
        float x = (w - bw) / 2 - (mx - 0.5f) * w * 0.02f + (float) Math.sin(t * 0.07) * w * 0.015f;
        float y = (h - bh) / 2 - (my - 0.5f) * h * 0.02f + (float) Math.cos(t * 0.09) * h * 0.015f;
        g.fill(0, 0, w, h, Draw.alpha(0xFF050608, alpha));
        Draw.part(g, Art.colored("art/bg"), x, y, bw, bh, 0, 0, 1280, 720, 1280, 720, Draw.alpha(0xFFFFFFFF, alpha));
        sparks(g, w, h, t, alpha);
    }

    /** Bąbelki światła unoszące się do góry. */
    private static void sparks(GuiGraphics g, int w, int h, double t, float alpha) {
        int tint = Draw.mix(Vanta.config.tint(), 0xFFFFFFFF, 0.35f);
        for (int i = 0; i < 26; i++) {
            float a = frac(Mth.sin(i * 12.99f) * 43758.5f), b = frac(Mth.sin(i * 78.23f) * 12543.7f), speed = 0.012f + 0.03f * b;
            float life = (float) ((t * speed + a) % 1), size = h * (0.008f + 0.02f * a * b);
            float px = w * b + (float) Math.sin(t * 0.4 + i) * h * 0.03f, py = h * (1.05f - life * 1.1f);
            glow(g, px, py, size, Draw.alpha(tint, alpha * 0.55f * Mth.sin(life * Mth.PI)));
        }
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    public static void glow(GuiGraphics g, float cx, float cy, float r, int color) {
        Draw.part(g, Art.plain("fx/spark"), cx - r, cy - r, 2 * r, 2 * r, 0, 0, 128, 128, 128, 128, color);
    }

    private static void under(GuiGraphics g, float x, float y, float size, float alpha) {
        float w = size * 1.3f, h = size * 0.24f;
        Draw.part(g, Art.plain("fx/glow"), x + size * FW / FH / 2 - w / 2, y + size * 0.90f - h / 2, w, h, 0, 0, 128, 128, 128, 128, Draw.alpha(Vanta.config.tint(), 0.6f * alpha));
        float big = size * 1.7f;
        Draw.part(g, Art.plain("fx/glow"), x + size * FW / FH / 2 - big / 2, y + size / 2 - big / 2, big, big, 0, 0, 128, 128, 128, 128, Draw.alpha(Vanta.config.tint(), 0.20f * alpha));
    }

    private static void blend(GuiGraphics g, net.minecraft.resources.ResourceLocation tex, int rows, int count, float at, boolean loop, float x, float y, float size, float alpha) {
        int i = Math.min((int) at, count - 1), next = loop ? (i + 1) % count : Math.min(i + 1, count - 1);
        Draw.frame(g, tex, 8, rows, i, FW, FH, x, y, size, Draw.alpha(0xFFFFFFFF, alpha));
        Draw.frame(g, tex, 8, rows, next, FW, FH, x, y, size, Draw.alpha(0xFFFFFFFF, alpha * (at - (int) at)));
    }

    /** Szklanka napełniona do części `level`. */
    public static void filling(GuiGraphics g, float cx, float y, float size, float level, float alpha) {
        float x = cx - size * FW / FH / 2;
        under(g, x, y, size, alpha * (0.35f + 0.65f * level));
        blend(g, Art.colored("art/glass_load"), 3, 24, Mth.clamp(level, 0, 1) * 23, false, x, y, size, alpha);
    }

    /** Szklanka z kołyszącym się napojem. */
    public static void swaying(GuiGraphics g, float cx, float y, float size, float alpha) {
        float x = cx - size * FW / FH / 2;
        under(g, x, y, size, alpha);
        blend(g, Art.colored("art/glass_loop"), 5, 40, (float) (time() / 4 % 1 * 40), true, x, y, size, alpha);
    }

    public static float[] mouse() {
        Minecraft mc = Minecraft.getInstance();
        return new float[] {Mth.clamp((float) (mc.mouseHandler.xpos() / Math.max(1, mc.getWindow().getScreenWidth())), 0, 1),
            Mth.clamp((float) (mc.mouseHandler.ypos() / Math.max(1, mc.getWindow().getScreenHeight())), 0, 1)};
    }
}

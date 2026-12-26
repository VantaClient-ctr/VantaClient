package pl.vanta.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.skin.Art;
import pl.vanta.client.skin.Backdrop;

/** Szklanka, która napełnia się razem z ładowaniem gry albo świata. */
public final class LoadingScreen {
    private static final int TIPS = 5;
    private static float shown;
    private static long last;
    private static double born;

    private LoadingScreen() {}

    public static boolean on() {
        return Vanta.config != null && Vanta.config.on("loading");
    }

    /** `progress` poniżej zera oznacza, że nie wiadomo, ile zostało. */
    public static void draw(GuiGraphics g, float progress, float alpha) {
        if (!on() || alpha <= 0.01f) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - last > 1500) {
            shown = Math.max(0, progress);
            born = Backdrop.time();
        }
        float dt = Math.min(0.1f, (now - last) / 1000f);
        last = now;
        if (progress >= 0) {
            // Poziom dogania postęp płynnie, zamiast skakać.
            shown += (Mth.clamp(progress, 0, 1) - shown) * (1 - (float) Math.exp(-dt * (progress > 0.98f ? 14 : 5)));
        }
        int w = g.guiWidth(), h = g.guiHeight();
        Backdrop.draw(g, 0.5f, 0.5f, alpha);
        float size = h * 0.44f, cx = w / 2f, top = h * 0.12f;
        if (progress < 0) {
            Backdrop.swaying(g, cx, top, size, alpha);
        } else {
            Backdrop.filling(g, cx, top, size, shown, alpha);
        }
        float wh = h * 0.13f, ww = wh * 4;
        Draw.part(g, Art.plain("art/word"), cx - ww / 2, h * 0.585f, ww, wh, 0, 0, 1024, 256, 1024, 256, Draw.alpha(0xFFFFFFFF, alpha));

        float bw = h * 0.46f, bh = Math.max(3, h * 0.009f), bx = cx - bw / 2, by = h * 0.755f;
        int tint = Vanta.config.tint();
        Draw.round(g, bx, by, bw, bh, bh / 2, Draw.alpha(0x2CFFFFFF, alpha));
        if (progress >= 0) {
            float fill = Math.max(bh, bw * shown);
            Draw.shadow(g, bx, by, fill, bh, h * 0.018f, Draw.alpha(tint, 0.5f * alpha));
            Draw.round(g, bx, by, fill, bh, bh / 2, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.35f), alpha), Draw.alpha(tint, alpha));
            Backdrop.glow(g, bx + fill - bh / 2, by + bh / 2, bh * 3.2f, Draw.alpha(0xFFFFFFFF, 0.9f * alpha));
        } else {
            float part = bw * 0.3f, t = 0.5f - 0.5f * Mth.cos((float) (Backdrop.time() % 2.4 / 2.4) * Mth.TWO_PI), fx = bx + (bw - part) * t;
            Draw.shadow(g, fx, by, part, bh, h * 0.018f, Draw.alpha(tint, 0.5f * alpha));
            Draw.round(g, fx, by, part, bh, bh / 2, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.35f), alpha), Draw.alpha(tint, alpha));
        }

        // Porady zmieniają się co kilka sekund.
        double at = (Backdrop.time() - born + 100000) % 100000 / 4.5;
        int tip = (int) at % TIPS;
        float part = (float) (at - Math.floor(at)), fade = Mth.clamp(Math.min(part, 1 - part) * 8, 0, 1);
        float th = h * 0.042f, tw = th * 16;
        Draw.part(g, Art.plain("art/tips"), cx - tw / 2, h * 0.80f, tw, th, 0, tip * 64, 1024, 64, 1024, 64 * TIPS, Draw.alpha(0xFFB9C2CA, fade * alpha));
        g.flush();
    }
}

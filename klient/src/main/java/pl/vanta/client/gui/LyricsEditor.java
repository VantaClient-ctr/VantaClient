package pl.vanta.client.gui;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import pl.vanta.client.Feature;
import pl.vanta.client.Perf;
import pl.vanta.client.Setting;
import pl.vanta.client.Vanta;
import pl.vanta.client.mixin.BuffersMixin;
import pl.vanta.client.music.Lyrics;
import pl.vanta.client.music.LyricsWorld;
import pl.vanta.client.music.Music;
import pl.vanta.client.skin.Backdrop;

import java.util.List;
import java.util.Map;

import static pl.vanta.client.Feature.*;
import static pl.vanta.client.gui.Motion.in;

/** Edytor tekstu piosenki: ustawienia po lewej, żywy podgląd 3D po prawej. */
public final class LyricsEditor extends Screen {
    private static final int W = 700, H = 420, PAD = 18, LEFT = 268, HEAD = 48, TABS = 26;
    private static final String[] NAMES = {"Wygląd", "Ruch", "Animacje", "Historia", "Synchronizacja"};
    private static final List<List<Setting>> PAGES = List.of(
        List.of(L_FONT, L_COLOR, L_ONE, L_TWO, L_SIZE, L_ALPHA, L_DEPTH, L_GLOW, L_OUTLINE, L_COMETS),
        List.of(L_FOLLOW, L_DISTANCE, L_HEIGHT, L_TURN, L_TILT, L_SMOOTH, L_WALLS),
        List.of(L_STYLE, L_IN, L_OUT, L_TIME, L_POP),
        List.of(L_HISTORY, L_OLD),
        List.of(L_OFFSET));
    /** Gotowe wyglądy tekstu. */
    public static final Map<String, Map<Setting, Float>> LOOKS = looks();

    private final Motion motion = new Motion();
    private final Rows rows = new Rows(motion);
    private final Screen parent;
    private final long opened = System.currentTimeMillis();
    private int tab;
    private float turnX, turnY, zoom = 1;
    private boolean spinning, seeking, paused;
    private double clock;

    public LyricsEditor(Screen parent) {
        super(Component.literal("Edytor tekstu piosenki"));
        this.parent = parent;
        tab(0);
    }

    private static Map<String, Map<Setting, Float>> looks() {
        Map<String, Map<Setting, Float>> m = new java.util.LinkedHashMap<>();
        m.put("Klasyczny", Map.of(L_STYLE, 0f, L_FONT, 0f, L_COLOR, 5f, L_GLOW, 0.2f, L_COMETS, 0f, L_DEPTH, 1f, L_IN, 0f, L_OUT, 0f, L_HISTORY, 1f));
        m.put("Neon", Map.of(L_STYLE, 1f, L_FONT, 1f, L_COLOR, 0f, L_GLOW, 1f, L_COMETS, 3f, L_DEPTH, 3f, L_IN, 1f, L_OUT, 1f, L_HISTORY, 1f));
        m.put("Rozsypany", Map.of(L_STYLE, 2f, L_FONT, 0f, L_COLOR, 3f, L_GLOW, 0.6f, L_COMETS, 0f, L_DEPTH, 5f, L_IN, 2f, L_OUT, 3f, L_HISTORY, 0f));
        return m;
    }

    public static void look(String name) {
        LOOKS.get(name).forEach(Setting::set);
        Vanta.config.save();
    }

    public void tab(int i) {
        tab = i;
        rows.show(PAGES.get(i));
    }

    private float fit() {
        return Math.min(width * 0.92f / W, height * 0.92f / H);
    }

    private float x() {
        return (width / fit() - W) / 2f;
    }

    private float y() {
        return (height / fit() - H) / 2f;
    }

    private float viewX() {
        return x() + PAD + LEFT + 22;
    }

    private float viewW() {
        return W - 2 * PAD - LEFT - 22;
    }

    private float viewY() {
        return y() + HEAD + TABS + 34;
    }

    private float viewH() {
        return H - HEAD - TABS - 34 - 78;
    }

    private boolean live() {
        return !paused && !seeking && Music.track() != null && Music.track().playing && !Lyrics.lines.isEmpty();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        if (minecraft.level == null) {
            float[] m = Backdrop.mouse();
            Backdrop.draw(g, m[0], m[1], 1);
        } else if (MENU_BLUR.on()) {
            renderBlurredBackground();
        }
        g.fill(0, 0, width, height, 0x80050608);
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float pt) {
        motion.frame();
        super.render(g, sx, sy, pt);
        long timer = Perf.start();
        float k = fit(), in = Motion.out(opened, 300);
        int mx = (int) (sx / k), my = (int) (sy / k), tint = Vanta.config.tint();
        Draw.push(g);
        Draw.translate(g, 0, (1 - in) * 10);
        Draw.scale(g, k);
        Draw.zoom = k;
        float x = x(), y = y();
        Draw.shadow(g, x, y, W, H, 30, 0xC0000000);
        Draw.glass(g, x, y, W, H, 18, 0);
        Draw.text(g, Draw.title("Tekst 3D"), x + PAD, y + 17, 1.3f, Draw.TEXT);
        Draw.text(g, Draw.ui(live() ? "Podgląd leci razem z piosenką" : "Podgląd na przykładowym tekście"), x + PAD + 104, y + 20, 0.92f, Draw.SOFT);
        Draw.toggle(g, x + W - 78, y + 17, motion.to("on", Vanta.config.on("lyrics")));
        Draw.round(g, x + W - 42, y + 11, 24, 24, 8, Draw.alpha(0x30FFFFFF, motion.to("x", in(mx, my, x + W - 42, y + 11, 24, 24))));
        Draw.center(g, Draw.icon(Icon.X), x + W - 30, y + 18, 1, Draw.SOFT);

        float tw = (W - 2 * PAD - 4 * 6) / 5f;
        for (int i = 0; i < NAMES.length; i++) {
            float tx = x + PAD + i * (tw + 6), on = motion.to("t" + i, tab == i), h = motion.to("th" + i, in(mx, my, tx, y + HEAD, tw, TABS));
            Draw.round(g, tx, y + HEAD, tw, TABS, 9, Draw.mix(Draw.mix(0x14FFFFFF, 0x28FFFFFF, h), Draw.mix(tint, 0xFFFFFFFF, 0.12f), on), Draw.mix(Draw.mix(0x0CFFFFFF, 0x1CFFFFFF, h), Draw.mix(tint, Draw.DARK, 0.15f), on));
            Draw.center(g, Draw.ui(NAMES[i]), tx + tw / 2, y + HEAD + 9, 1, Draw.mix(Draw.SOFT, 0xFF14060B, on));
        }
        int n = 0;
        float lw = (LEFT - 2 * 6) / 3f, ly = y + HEAD + TABS + 9;
        for (String name : LOOKS.keySet()) {
            float lx = x + PAD + n * (lw + 6);
            Draw.glass(g, lx, ly, lw, 20, 7, motion.to("l" + n, in(mx, my, lx, ly, lw, 20)));
            Draw.center(g, Draw.ui(name), lx + lw / 2, ly + 6.5f, 0.92f, Draw.TEXT);
            n++;
        }
        float bottom = y + H - 46;
        rows.place(x + PAD + 2, viewY(), LEFT - 6, bottom);
        g.enableScissor((int) (x + PAD - 6), (int) viewY() - 1, (int) (x + PAD + LEFT + 8), (int) bottom + 1);
        rows.draw(g, mx, my, 0);
        g.disableScissor();
        float ry = y + H - 38;
        Draw.glass(g, x + PAD, ry, LEFT, 22, 8, motion.to("r", in(mx, my, x + PAD, ry, LEFT, 22)));
        Draw.center(g, Draw.ui("Przywróć domyślne na tej karcie"), x + PAD + LEFT / 2f, ry + 7.5f, 0.92f, Draw.SOFT);

        view(g, mx, my, tint, k, (1 - in) * 10);
        Draw.zoom = 1;
        Draw.pop(g);
        Perf.stop("edytor", timer);
    }

    private void view(GuiGraphics g, int mx, int my, int tint, float k, float slide) {
        float x = viewX(), y = viewY(), w = viewW(), h = viewH();
        Draw.text(g, Draw.ui("Podgląd"), x, y - 19, 1.05f, Draw.TEXT);
        Draw.round(g, x, y, w, h, 14, 0xFF0B0C10, 0xFF14161C);
        // Delikatna siatka, żeby było widać obrót i odległość.
        for (int i = 1; i < 12; i++) {
            Draw.round(g, x + w * i / 12, y + 6, 0.5f, h - 12, 0, 0x0CFFFFFF);
        }
        for (int i = 1; i < 8; i++) {
            Draw.round(g, x + 6, y + h * i / 8, w - 12, 0.5f, 0, 0x0CFFFFFF);
        }

        List<Lyrics.Line> lines = live() ? Lyrics.lines : LyricsWorld.SAMPLE;
        if (!paused && !seeking) {
            clock = (clock + motion.dt * 1000) % 8000;
        }
        long now = live() ? Music.position() + Math.round(L_OFFSET.get() * 1000) : (long) clock;
        int at = Lyrics.at(lines, now);
        if (at >= 0) {
            g.flush();
            g.enableScissor((int) x, (int) y, (int) (x + w), (int) (y + h));
            Draw.push(g);
            g.pose().translate(x + w / 2, y + h / 2, 200);
            g.pose().mulPose(Axis.XP.rotationDegrees(turnY));
            g.pose().mulPose(Axis.YP.rotationDegrees(-turnX));
            LyricsWorld.turn(g.pose());
            float s = 1.12f * zoom * (float) Math.sqrt(L_SIZE.get());
            g.pose().scale(s, s, s);
            LyricsWorld.scene(g.pose(), ((BuffersMixin) g).vanta$buffers(), lines, at, now);
            g.flush();
            Draw.pop(g);
            g.disableScissor();
        }

        float by = y + h + 10, bw = (w - 12) / 3;
        String[] names = {paused ? "Wznów" : "Pauza", "Odtwórz od początku", "Wyprostuj widok"}, icons = {paused ? Icon.PLAY : Icon.PAUSE, Icon.ARROW_COUNTER_CLOCKWISE, Icon.CUBE};
        for (int i = 0; i < 3; i++) {
            float bx = x + i * (bw + 6);
            Draw.glass(g, bx, by, bw, 22, 8, motion.to("b" + i, in(mx, my, bx, by, bw, 22)));
            Component c = Draw.ui(names[i]);
            float all = Draw.width(c) * 0.94f + 15;
            Draw.center(g, Draw.icon(icons[i]), bx + bw / 2 - all / 2 + 5, by + 6.5f, 0.9f, Draw.SOFT);
            Draw.text(g, c, bx + bw / 2 - all / 2 + 15, by + 7.2f, 0.94f, Draw.TEXT);
        }
        float part = live() ? Mth.clamp(Music.position() / (float) Math.max(1, Music.track().duration), 0, 1) : (float) (clock / 8000);
        Draw.round(g, x, by + 31, w, 4, 2, 0x26FFFFFF);
        Draw.round(g, x, by + 31, Math.max(4, w * part), 4, 2, Draw.mix(tint, 0xFFFFFFFF, 0.3f), tint);
        Draw.round(g, x + w * part - 4, by + 29, 8, 8, 4, 0xFFFFFFFF);
        Draw.center(g, Draw.ui("Przeciągnij, żeby obrócić. Kółko przybliża."), x + w / 2, by + 43, 0.88f, Draw.DIM);
    }

    private void seek(double mx) {
        clock = Mth.clamp((mx - viewX()) / viewW(), 0, 0.999) * 8000;
    }

    @Override
    public boolean mouseClicked(double sx, double sy, int button) {
        double mx = sx / fit(), my = sy / fit();
        float x = x(), y = y();
        if (rows.click(mx, my)) {
            return true;
        }
        if (in(mx, my, x + W - 42, y + 11, 24, 24)) {
            onClose();
            return true;
        }
        if (in(mx, my, x + W - 84, y + 10, 38, 26)) {
            Vanta.config.toggle("lyrics");
            return true;
        }
        float tw = (W - 2 * PAD - 4 * 6) / 5f;
        for (int i = 0; i < NAMES.length; i++) {
            if (in(mx, my, x + PAD + i * (tw + 6), y + HEAD, tw, TABS)) {
                tab(i);
                return true;
            }
        }
        int n = 0;
        float lw = (LEFT - 2 * 6) / 3f, ly = y + HEAD + TABS + 9;
        for (String name : LOOKS.keySet()) {
            if (in(mx, my, x + PAD + n++ * (lw + 6), ly, lw, 20)) {
                look(name);
                clock = 0;
                return true;
            }
        }
        if (in(mx, my, x + PAD, y + H - 38, LEFT, 22)) {
            PAGES.get(tab).forEach(Setting::reset);
            Vanta.config.save();
            return true;
        }
        float vx = viewX(), vy = viewY(), vw = viewW(), vh = viewH(), by = vy + vh + 10, bw = (vw - 12) / 3;
        if (in(mx, my, vx, vy, vw, vh)) {
            spinning = true;
            return true;
        }
        if (in(mx, my, vx, by, bw, 22)) {
            paused = !paused;
            return true;
        }
        if (in(mx, my, vx + bw + 6, by, bw, 22)) {
            clock = 0;
            paused = false;
            return true;
        }
        if (in(mx, my, vx + 2 * (bw + 6), by, bw, 22)) {
            turnX = turnY = 0;
            zoom = 1;
            return true;
        }
        if (in(mx, my, vx - 4, by + 25, vw + 8, 16)) {
            seeking = true;
            seek(mx);
            return true;
        }
        return super.mouseClicked(sx, sy, button);
    }

    @Override
    public boolean mouseDragged(double sx, double sy, int button, double dx, double dy) {
        if (spinning) {
            turnX = Mth.clamp(turnX - (float) (dx / fit()) * 0.5f, -80, 80);
            turnY = Mth.clamp(turnY - (float) (dy / fit()) * 0.5f, -60, 60);
            return true;
        }
        if (seeking) {
            seek(sx / fit());
            return true;
        }
        return rows.drag(sx / fit());
    }

    @Override
    public boolean mouseReleased(double sx, double sy, int button) {
        spinning = seeking = false;
        rows.release();
        return super.mouseReleased(sx, sy, button);
    }

    @Override
    public boolean mouseScrolled(double sx, double sy, double dx, double dy) {
        if (sx / fit() > viewX() - 10) {
            zoom = Mth.clamp(zoom * (float) Math.pow(1.12, dy), 0.4f, 3);
        } else {
            rows.wheel(dy);
        }
        return true;
    }

    @Override
    public void removed() {
        Vanta.config.save();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Feature;
import pl.vanta.client.Flavor;
import pl.vanta.client.Setting;
import pl.vanta.client.Vanta;
import pl.vanta.client.music.Lyrics;
import pl.vanta.client.music.Music;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Menu pod prawym Shiftem. Lista funkcji otwiera się na środku, a ustawienia jednej funkcji
 * z boku, żeby zmiany było od razu widać w grze.
 */
public final class VantaScreen extends Screen {
    private static final int W = 480, H = 282, RAIL = 118, CARD = 46, GAP = 8;
    private static final int SIDE = 214, ROW = 30;

    private final Map<String, Float> anim = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private static int tab;
    private float lens = tab, scroll, scrollTo, side;
    private Feature detail;
    private Setting held, typing;
    private long changed = opened;

    public VantaScreen() {
        super(Component.literal("Vanta Client"));
    }

    public void tab(int i) {
        if (i != tab) {
            changed = System.currentTimeMillis();
        }
        tab = i;
        scroll = scrollTo = 0;
        detail = null;
        typing = null;
    }

    public void open(String id) {
        detail = Feature.of(id);
        scroll = scrollTo = 0;
    }

    public boolean editing(String id) {
        return detail != null && detail.id().equals(id);
    }

    /** Podgląd na żywo: gra i elementy ekranu są wtedy widoczne obok menu. */
    public boolean live() {
        return detail != null;
    }

    private List<Feature> cards() {
        return Feature.ALL.stream().filter(f -> f.tab() == tab).toList();
    }

    /** W małym oknie całe menu się zmniejsza, zamiast wychodzić poza ekran. */
    private float fit() {
        return Math.min(1, Math.min((width - 12f) / W, (height - 12f) / H));
    }

    private float left() {
        return detail != null ? 8 : (width / fit() - W) / 2f;
    }

    private float top() {
        return (height / fit() - H) / 2f;
    }

    private float cardWidth() {
        return (W - RAIL - 16 - 14 - GAP) / 2f;
    }

    private float bodyTop() {
        return detail != null ? top() + 58 : top() + (tab == 4 ? 104 : 50);
    }

    private float bodyBottom() {
        return detail != null ? top() + H - 42 : top() + H - 12;
    }

    private float cardX(int i) {
        return left() + RAIL + 16 + (i % 2) * (cardWidth() + GAP);
    }

    private float cardY(int i) {
        return bodyTop() + (i / 2) * (CARD + GAP) - scroll;
    }

    private static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private float ease(String key, boolean on) {
        float v = anim.getOrDefault(key, on ? 1f : 0f);
        v += ((on ? 1 : 0) - v) * 0.25f;
        anim.put(key, v);
        return v;
    }

    private static float out(long since, float ms) {
        float t = Math.min(1, (System.currentTimeMillis() - since) / ms);
        return 1 - (float) Math.pow(1 - t, 4);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        if (minecraft.level == null) {
            renderPanorama(g, pt);
        }
        side += ((detail != null ? 1 : 0) - side) * 0.25f;
        if (detail == null) {
            renderBlurredBackground();
        }
        g.fill(0, 0, width, height, Draw.alpha(0x8C050608, 1 - side));
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float pt) {
        super.render(g, sx, sy, pt);
        float k = fit(), in = out(opened, 260);
        int mx = (int) (sx / k), my = (int) (sy / k);
        Draw.push(g);
        Draw.translate(g, 0, (1 - in) * 14);
        Draw.scale(g, k);
        if (detail != null) {
            detail(g, mx, my);
        } else {
            list(g, mx, my);
        }
        Draw.pop(g);
    }

    private void scroll(float content) {
        float max = Math.max(0, content - (bodyBottom() - bodyTop()));
        scrollTo = Mth.clamp(scrollTo, 0, max);
        scroll += (scrollTo - scroll) * 0.3f;
        if (max == 0) {
            scroll = 0;
        }
    }

    private void bar(GuiGraphics g, float x, float content) {
        float view = bodyBottom() - bodyTop();
        if (content > view + 1) {
            float h = view * view / content;
            Draw.round(g, x, bodyTop(), 3, view, 1.5f, 0x14FFFFFF);
            Draw.round(g, x, bodyTop() + (view - h) * scroll / (content - view), 3, h, 1.5f, 0x60FFFFFF);
        }
    }

    // Lista funkcji

    private void list(GuiGraphics g, int mx, int my) {
        float x = left(), y = top();
        int tint = Vanta.config.tint();
        Draw.glass(g, x, y, W, H, 18, 0);
        rail(g, mx, my, x, y, tint);

        float cx = x + RAIL + 16;
        Draw.text(g, Draw.title(Feature.TABS[tab]), cx, y + 16, 1.25f, Draw.TEXT);
        Draw.text(g, Draw.ui(Feature.TAB_ABOUT[tab]), cx, y + 32, 0.8f, Draw.SOFT);
        if (tab == 1) {
            song(g, x + W - 14, y + 18);
        }
        if (tab == 4) {
            flavors(g, mx, my);
        }

        List<Feature> cards = cards();
        float content = (cards.size() + 1) / 2 * (CARD + GAP) - GAP;
        scroll(content);
        float slide = 1 - out(changed, 240);
        g.enableScissor((int) (cx - 2), (int) bodyTop() - 1, (int) (x + W - 6), (int) bodyBottom() + 1);
        for (int i = 0; i < cards.size(); i++) {
            Feature f = cards.get(i);
            card(g, f, cardX(i), cardY(i) + slide * (10 + 6 * (i / 2)), mx, my, tint);
        }
        g.disableScissor();
        bar(g, x + W - 9, content);
    }

    private void card(GuiGraphics g, Feature f, float x, float y, int mx, int my, int tint) {
        float w = cardWidth();
        boolean over = my >= bodyTop() && my < bodyBottom() && in(mx, my, x, y, w, CARD);
        float h = ease("h" + f.id(), over), on = ease("t" + f.id(), Vanta.config.on(f.id()));
        Draw.glass(g, x, y, w, CARD, 12, h);
        Draw.round(g, x + 8, y + 9, 28, 28, 9, Draw.mix(0x18FFFFFF, Draw.mix(tint, 0xFFFFFFFF, 0.12f), on), Draw.mix(0x0CFFFFFF, Draw.mix(tint, Draw.DARK, 0.22f), on));
        Draw.center(g, Draw.icon(f.icon()), x + 22, y + 17, 1.1f, Draw.mix(Draw.SOFT, Draw.DARK, on));
        boolean gear = !f.settings().isEmpty();
        float room = w - 44 - 36;
        Draw.text(g, Draw.fit(f.name(), room), x + 43, y + 12, 1, Draw.mix(Draw.SOFT, Draw.TEXT, 0.4f + 0.6f * on));
        Draw.text(g, Draw.fit(f.hint(), (w - 43 - (gear ? 32 : 8)) / 0.72f), x + 43, y + 26, 0.72f, Draw.DIM);
        Draw.toggle(g, x + w - 32, y + 8, on);
        if (gear) {
            boolean hot = over && in(mx, my, x + w - 30, y + 24, 24, 20);
            Draw.center(g, Draw.icon("\uE272"), x + w - 20, y + 27, 0.95f, Draw.mix(Draw.SOFT, 0xFFFFFFFF, ease("g" + f.id(), hot)));
        }
    }

    private void rail(GuiGraphics g, int mx, int my, float x, float y, int tint) {
        // Boczny pasek to szklanka: napój faluje na jej dnie.
        float px = 1f / (float) minecraft.getWindow().getGuiScale();
        Draw.round(g, x + 1, y + 1, RAIL, H - 2, 17, 0x12FFFFFF, 0x08FFFFFF);
        double t = System.currentTimeMillis() % 1000000 / 1000.0;
        for (int layer = 0; layer < 2; layer++) {
            int c = Draw.alpha(Draw.mix(tint, Draw.DARK, layer == 0 ? 0.55f : 0.2f), layer == 0 ? 0.5f : 0.75f);
            for (float i = 0; i < RAIL - 1; i += i < 17 ? 0.5f : 2) {
                float wide = i < 17 ? 0.5f : 2;
                // Dół ma zaokrąglony róg, więc skrajne kolumny kończą się wyżej.
                double cut = i < 17 ? 17 - Math.sqrt(17 * 17 - (16.75 - i) * (16.75 - i)) : 0;
                double wave = 30 - layer * 7 + 3.2 * Math.sin(i * 0.06 + t * (1.1 + layer * 0.5) + layer * 2) + 1.6 * Math.sin(i * 0.13 - t * 1.6);
                float top = (float) (y + H - 1 - wave), bottom = (float) (y + H - 1 - cut);
                if (bottom > top) {
                    Draw.column(g, x + 1 + i, top, wide, bottom, c);
                }
            }
        }
        Draw.round(g, x + RAIL + 1, y + 14, px, H - 28, 0, 0x22FFFFFF);
        Draw.image(g, Vanta.id("textures/logo.png"), x + 10, y + 11, 28, 0, 1, 0xFFFFFFFF);
        Draw.text(g, Draw.title("Vanta"), x + 42, y + 20, 1.1f, Draw.TEXT);

        lens += (tab - lens) * 0.28f;
        Draw.round(g, x + 8, y + 52 + lens * 28, RAIL - 14, 25, 9, Draw.alpha(tint, 0.95f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.18f), 0.95f));
        for (int i = 0; i < Feature.TABS.length; i++) {
            float ty = y + 52 + i * 28, near = Math.max(0, 1 - Math.abs(lens - i));
            float h = ease("r" + i, in(mx, my, x + 8, ty, RAIL - 14, 25));
            Draw.round(g, x + 8, ty, RAIL - 14, 25, 9, Draw.alpha(0x20FFFFFF, h * (1 - near)));
            int c = Draw.mix(Draw.mix(Draw.SOFT, Draw.TEXT, h), Draw.DARK, near);
            Draw.center(g, Draw.icon(Feature.TAB_ICONS[i]), x + 22, ty + 7, 1, c);
            Draw.text(g, Draw.ui(Feature.TABS[i]), x + 34, ty + 8, 1, c);
        }
        float by = y + H - 66, h = ease("edit", in(mx, my, x + 8, by, RAIL - 14, 24));
        Draw.glass(g, x + 8, by, RAIL - 14, 24, 9, h);
        Draw.center(g, Draw.icon("\uE0A4"), x + 21, by + 7, 0.9f, Draw.TEXT);
        Draw.text(g, Draw.ui("Ułóż ekran"), x + 33, by + 8, 0.95f, Draw.TEXT);
    }

    /** Krótki stan muzyki w rogu zakładki. */
    private void song(GuiGraphics g, float right, float y) {
        Music.Track t = Music.track();
        String s = t == null ? "Nic teraz nie gra" : switch (Lyrics.state) {
            case LOADING -> "Szukam tekstu…";
            case READY -> "Tekst gotowy";
            case MISSING -> "Brak tekstu z czasem";
            default -> "Gra muzyka";
        };
        float w = Draw.width(Draw.ui(s)) * 0.85f + 32;
        Draw.glass(g, right - w, y, w, 20, 10, 0);
        Draw.center(g, Draw.icon("\uE340"), right - w + 13, y + 5, 0.85f, t == null ? Draw.DIM : Vanta.config.tint());
        Draw.text(g, Draw.ui(s), right - w + 23, y + 6.5f, 0.85f, t == null ? Draw.SOFT : Draw.TEXT);
    }

    private float flavorX(int i) {
        return left() + RAIL + 16 + i * 66;
    }

    private void flavors(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < Flavor.ALL.length; i++) {
            Flavor f = Flavor.ALL[i];
            float x = flavorX(i), y = top() + 48;
            boolean on = Vanta.config.flavor == i;
            float s = ease("f" + i, on), h = ease("fh" + i, in(mx, my, x, y, 60, 46));
            Draw.glass(g, x, y, 60, 46, 12, Math.max(s, h));
            Draw.round(g, x + 21 - s, y + 7 - s, 18 + 2 * s, 18 + 2 * s, 10, Draw.mix(f.tint(), 0xFFFFFFFF, 0.2f), Draw.mix(f.tint(), Draw.DARK, 0.15f));
            Draw.center(g, Draw.ui(f.name()), x + 30, y + 33, 0.75f, on ? Draw.TEXT : Draw.SOFT);
        }
    }

    // Ustawienia jednej funkcji

    private void detail(GuiGraphics g, int mx, int my) {
        float x = left(), y = top();
        int tint = Vanta.config.tint();
        Draw.round(g, x, y, SIDE, H, 18, 0xF20C0D10);
        Draw.glass(g, x, y, SIDE, H, 18, 0);
        Draw.glass(g, x + 10, y + 12, 26, 26, 9, ease("back", in(mx, my, x + 10, y + 12, 26, 26)));
        Draw.center(g, Draw.icon("\uE058"), x + 23, y + 20, 1, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.name(), SIDE - 90), x + 44, y + 15, 1.05f, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.hint(), (SIDE - 90) / 0.72f), x + 44, y + 28, 0.72f, Draw.DIM);
        Draw.toggle(g, x + SIDE - 38, y + 18, ease("t" + detail.id(), Vanta.config.on(detail.id())));

        List<Setting> list = detail.settings();
        scroll(list.size() * ROW);
        g.enableScissor((int) x + 4, (int) bodyTop() - 1, (int) x + SIDE - 4, (int) bodyBottom() + 1);
        for (int i = 0; i < list.size(); i++) {
            row(g, list.get(i), x + 14, bodyTop() + i * ROW - scroll, SIDE - 32, mx, my, tint);
        }
        g.disableScissor();
        bar(g, x + SIDE - 9, list.size() * ROW);

        float by = y + H - 34;
        Draw.glass(g, x + 14, by, SIDE - 28, 24, 10, ease("reset", in(mx, my, x + 14, by, SIDE - 28, 24)));
        Draw.center(g, Draw.ui("Przywróć domyślne"), x + SIDE / 2f, by + 8, 0.95f, Draw.TEXT);
    }

    private void row(GuiGraphics g, Setting s, float x, float y, float w, int mx, int my, int tint) {
        Draw.text(g, Draw.ui(s.label), x, y + 2, 0.9f, Draw.TEXT);
        switch (s.kind) {
            case SLIDER -> {
                Component v = Draw.ui(s.show());
                Draw.text(g, v, x + w - Draw.width(v) * 0.85f, y + 2, 0.85f, Draw.SOFT);
                float t = (s.get() - s.min) / (s.max - s.min), k = x + 5 + t * (w - 10);
                Draw.round(g, x, y + 16, w, 5, 2.5f, 0x26FFFFFF);
                Draw.round(g, x, y + 16, k - x, 5, 2.5f, Draw.mix(tint, 0xFFFFFFFF, 0.2f), tint);
                float r = 4.5f + ease("s" + s.key, held == s || in(mx, my, x, y + 11, w, 15));
                Draw.round(g, k - r, y + 18.5f - r, 2 * r, 2 * r, r, 0xFFFFFFFF);
            }
            case SWITCH -> Draw.toggle(g, x + w - 24, y, ease("w" + s.key, s.on()));
            case CHOICE -> {
                float h = ease("c" + s.key, in(mx, my, x, y + 11, w, 16));
                Draw.glass(g, x, y + 11, w, 16, 7, h);
                Draw.center(g, Draw.ui(s.options[s.index()]), x + w / 2, y + 15, 0.9f, Draw.TEXT);
                Draw.center(g, Draw.ui("‹"), x + 9, y + 14, 1, Draw.SOFT);
                Draw.center(g, Draw.ui("›"), x + w - 9, y + 14, 1, Draw.SOFT);
            }
            case TEXT -> {
                boolean on = typing == s;
                Draw.glass(g, x, y + 11, w, 16, 7, on ? 1 : ease("e" + s.key, in(mx, my, x, y + 11, w, 16)));
                String v = s.text();
                while (!v.isEmpty() && Draw.width(Draw.wide(v)) * 0.9f > w - 18) {
                    v = v.substring(1);
                }
                boolean caret = on && System.currentTimeMillis() / 500 % 2 == 0;
                Draw.text(g, Draw.wide(v), x + 7, y + 15, 0.9f, Draw.TEXT);
                if (caret) {
                    Draw.round(g, x + 8 + Draw.width(Draw.wide(v)) * 0.9f, y + 14, 1, 10, 0, tint);
                }
            }
        }
    }

    // Mysz i klawiatura

    private void slide(double mx) {
        float x = left() + 14, w = SIDE - 32;
        held.set(held.min + (float) Mth.clamp((mx - x - 5) / (w - 10), 0, 1) * (held.max - held.min));
    }

    private boolean clickDetail(double mx, double my) {
        float x = left(), y = top();
        typing = null;
        if (in(mx, my, x + 10, y + 12, 26, 26)) {
            back();
            return true;
        }
        if (in(mx, my, x + SIDE - 44, y + 12, 36, 26)) {
            Vanta.config.toggle(detail.id());
            return true;
        }
        if (in(mx, my, x + 14, y + H - 34, SIDE - 28, 24)) {
            detail.settings().forEach(Setting::reset);
            Vanta.config.save();
            return true;
        }
        if (my < bodyTop() || my >= bodyBottom() || mx < x || mx >= x + SIDE) {
            return false;
        }
        int i = (int) ((my - bodyTop() + scroll) / ROW);
        if (i < 0 || i >= detail.settings().size()) {
            return false;
        }
        Setting s = detail.settings().get(i);
        switch (s.kind) {
            case SLIDER -> {
                held = s;
                slide(mx);
            }
            case SWITCH -> s.set(s.on() ? 0 : 1);
            case CHOICE -> {
                int n = s.options.length, step = mx < x + 14 + (SIDE - 32) / 3f ? n - 1 : 1;
                s.set((s.index() + step) % n);
            }
            case TEXT -> typing = s;
        }
        Vanta.config.save();
        return true;
    }

    private void back() {
        Vanta.config.save();
        detail = null;
        typing = null;
        scroll = scrollTo = 0;
        changed = System.currentTimeMillis();
    }

    @Override
    public boolean mouseClicked(double sx, double sy, int button) {
        double mx = sx / fit(), my = sy / fit();
        if (button != 0) {
            return super.mouseClicked(sx, sy, button);
        }
        if (detail != null) {
            return clickDetail(mx, my) || super.mouseClicked(sx, sy, button);
        }
        float x = left(), y = top();
        for (int i = 0; i < Feature.TABS.length; i++) {
            if (in(mx, my, x + 8, y + 52 + i * 28, RAIL - 14, 25)) {
                tab(i);
                return true;
            }
        }
        if (in(mx, my, x + 8, y + H - 66, RAIL - 14, 24)) {
            minecraft.setScreen(new HudEditor());
            return true;
        }
        for (int i = 0; tab == 4 && i < Flavor.ALL.length; i++) {
            if (in(mx, my, flavorX(i), y + 48, 60, 46)) {
                Vanta.config.flavor = i;
                Vanta.config.save();
                return true;
            }
        }
        List<Feature> cards = cards();
        for (int i = 0; i < cards.size() && my >= bodyTop() && my < bodyBottom(); i++) {
            Feature f = cards.get(i);
            float cx = cardX(i), cy = cardY(i), w = cardWidth();
            if (in(mx, my, cx, cy, w, CARD)) {
                if (!f.settings().isEmpty() && in(mx, my, cx + w - 32, cy + 23, 32, 23)) {
                    open(f.id());
                } else {
                    Vanta.config.toggle(f.id());
                }
                return true;
            }
        }
        return super.mouseClicked(sx, sy, button);
    }

    @Override
    public boolean mouseDragged(double sx, double sy, int button, double dx, double dy) {
        if (held == null) {
            return false;
        }
        slide(sx / fit());
        return true;
    }

    @Override
    public boolean mouseReleased(double sx, double sy, int button) {
        if (held != null) {
            held = null;
            Vanta.config.save();
        }
        return super.mouseReleased(sx, sy, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scrollTo -= (float) dy * 26;
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (typing != null && c >= ' ' && typing.text().length() < 80) {
            typing.setText(typing.text() + c);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (typing != null) {
            String v = typing.text();
            if (key == GLFW.GLFW_KEY_BACKSPACE && !v.isEmpty()) {
                typing.setText(hasControlDown() ? "" : v.substring(0, v.length() - 1));
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_ESCAPE) {
                typing = null;
                Vanta.config.save();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && detail != null) {
            back();
            return true;
        }
        if (Vanta.menuKey.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void onClose() {
        Vanta.config.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

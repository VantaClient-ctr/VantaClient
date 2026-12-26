package pl.vanta.client.gui;

import net.minecraft.client.CameraType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Config;
import pl.vanta.client.Feature;
import pl.vanta.client.Flavor;
import pl.vanta.client.Preset;
import pl.vanta.client.Setting;
import pl.vanta.client.Speed;
import pl.vanta.client.Vanta;
import pl.vanta.client.fx.Quality;
import pl.vanta.client.music.Lyrics;
import pl.vanta.client.music.Music;
import pl.vanta.client.play.Hotkeys;
import pl.vanta.client.play.Points;
import pl.vanta.client.skin.Backdrop;

import java.text.Normalizer;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Menu pod prawym Shiftem. Włączona karta napełnia się napojem. Ustawienia jednej funkcji
 * otwierają się z boku, żeby zmiany było od razu widać w grze.
 */
public final class VantaScreen extends Screen {
    public static final String VERSION = "0.4.1";
    private static final int W = 660, H = 384, RAIL = 142, CARD = 68, GAP = 8, HEAD = 62, PAD = 18;
    private static final int SIDE = 236, SET = 98;

    private final Map<String, Float> anim = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private final Screen parent;
    private static int tab;
    private float lens = tab, scroll, scrollTo, side;
    private Feature detail;
    private Setting held, typing;
    private String query = "";
    private boolean searching, binding;
    private long changed = opened, frame;
    private float dt;
    private CameraType camera;
    private Runnable undo;
    private String applied = "";

    public VantaScreen(Screen parent) {
        super(Component.literal("Vanta Client"));
        this.parent = parent;
    }

    public void tab(int i) {
        if (i != tab || !query.isEmpty()) {
            changed = System.currentTimeMillis();
        }
        tab = i;
        query = "";
        searching = false;
        scroll = scrollTo = 0;
        typing = null;
        close();
    }

    public void search(String s) {
        query = s;
        searching = true;
        scroll = scrollTo = 0;
        changed = System.currentTimeMillis();
    }

    /** Efekty na postaci widać dopiero z przodu, więc kamera na chwilę wychodzi przed gracza. */
    public void open(String id) {
        close();
        detail = Feature.of(id);
        scroll = scrollTo = 0;
        if (minecraft.player != null && detail.tab() == Feature.SELF && !List.of("arm", "swing").contains(id)) {
            camera = minecraft.options.getCameraType();
            boolean behind = List.of("wings", "cape", "trail", "pet").contains(id);
            minecraft.options.setCameraType(behind ? CameraType.THIRD_PERSON_BACK : CameraType.THIRD_PERSON_FRONT);
        }
    }

    private void close() {
        detail = null;
        binding = false;
        if (camera != null) {
            minecraft.options.setCameraType(camera);
            camera = null;
        }
    }

    public boolean editing(String id) {
        return detail != null && detail.id().equals(id);
    }

    /** Podgląd na żywo: gra i elementy ekranu są wtedy widoczne obok menu. */
    public boolean live() {
        return detail != null;
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private List<Feature> cards() {
        if (!query.isBlank()) {
            String q = plain(query.trim());
            return Feature.ALL.stream().filter(f -> plain(f.name() + " " + f.about() + " " + Feature.TABS[f.tab()]).contains(q)).toList();
        }
        return Feature.ALL.stream().filter(f -> f.tab() == tab).toList();
    }

    private boolean sets() {
        return query.isBlank() && tab == Feature.SETS;
    }

    private boolean fast() {
        return query.isBlank() && tab == Feature.SPEED;
    }

    private boolean player() {
        return query.isBlank() && tab == Feature.MUSIC;
    }

    /** Menu zajmuje zawsze tę samą część ekranu, niezależnie od skali interfejsu. */
    private float fit() {
        return Math.min(width * 0.90f / W, height * 0.90f / H);
    }

    private float left() {
        return detail != null ? 12 : (width / fit() - W) / 2f;
    }

    private float top() {
        return (height / fit() - H) / 2f;
    }

    private float inner() {
        return left() + RAIL + PAD;
    }

    private float cardWidth() {
        return (W - RAIL - 2 * PAD - 2 * GAP) / 3f;
    }

    private float setWidth() {
        return (W - RAIL - 2 * PAD - GAP) / 2f;
    }

    private float bodyTop() {
        return detail != null ? top() + 58 : top() + HEAD + (fast() ? 66 : player() ? 82 : 0);
    }

    private float bodyBottom() {
        return detail != null ? top() + H - 44 : top() + H - 14;
    }

    private float cardX(int i) {
        return inner() + (i % 3) * (cardWidth() + GAP);
    }

    private float cardY(int i) {
        return bodyTop() + 2 + (i / 3) * (CARD + GAP) - scroll;
    }

    private static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private float ease(String key, boolean on) {
        return ease(key, on, 14);
    }

    private float ease(String key, boolean on, float speed) {
        float v = anim.getOrDefault(key, on ? 1f : 0f);
        v += ((on ? 1 : 0) - v) * (1 - (float) Math.exp(-dt * speed));
        anim.put(key, v);
        return v;
    }

    private static float out(long since, float ms) {
        float t = Mth.clamp((System.currentTimeMillis() - since) / ms, 0, 1);
        return 1 - (float) Math.pow(1 - t, 4);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        side += ((detail != null ? 1 : 0) - side) * 0.25f;
        if (minecraft.level == null) {
            float[] m = Backdrop.mouse();
            Backdrop.draw(g, m[0], m[1], 1);
        } else if (detail == null) {
            renderBlurredBackground();
        }
        g.fill(0, 0, width, height, Draw.alpha(0x70050608, 1 - side));
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float pt) {
        long now = System.nanoTime();
        dt = frame == 0 ? 0.016f : Math.min(0.1f, (now - frame) / 1e9f);
        frame = now;
        super.render(g, sx, sy, pt);
        g.flush();
        long timer = pl.vanta.client.Perf.start();
        float k = fit(), in = out(opened, 320), grow = 0.96f + 0.04f * in;
        int mx = (int) (sx / k), my = (int) (sy / k);
        Draw.push(g);
        Draw.translate(g, width / 2f * (1 - grow), height / 2f * (1 - grow) + (1 - in) * 10);
        Draw.scale(g, k * grow);
        Draw.zoom = k * grow;
        if (detail != null) {
            detail(g, mx, my);
        } else {
            list(g, mx, my);
        }
        Draw.zoom = 1;
        Draw.pop(g);
        if (pl.vanta.client.Perf.EXACT) {
            g.flush();
        }
        pl.vanta.client.Perf.stop("menu", timer);
    }

    private void scroll(float content) {
        float max = Math.max(0, content - (bodyBottom() - bodyTop()));
        scrollTo = Mth.clamp(scrollTo, 0, max);
        scroll = max == 0 ? 0 : scroll + (scrollTo - scroll) * (1 - (float) Math.exp(-dt * 16));
    }

    private void bar(GuiGraphics g, float x, float content) {
        float view = bodyBottom() - bodyTop();
        if (content > view + 1) {
            float h = view * view / content;
            Draw.round(g, x, bodyTop(), 3, view, 1.5f, 0x14FFFFFF);
            Draw.round(g, x, bodyTop() + (view - h) * scroll / (content - view), 3, h, 1.5f, 0x70FFFFFF);
        }
    }

    private void clip(GuiGraphics g, float x0, float x1) {
        g.enableScissor((int) Math.floor(x0), (int) bodyTop() - 1, (int) Math.ceil(x1), (int) bodyBottom() + 1);
    }

    // Lista funkcji

    private void list(GuiGraphics g, int mx, int my) {
        float x = left(), y = top(), cx = inner(), right = x + W - PAD;
        int tint = Vanta.config.tint();
        Draw.shadow(g, x, y, W, H, 34, 0xC0000000);
        Draw.shadow(g, x, y, W, H, 26, Draw.alpha(tint, 0.10f));
        Draw.glass(g, x, y, W, H, 20, 0);
        rail(g, mx, my, x, y, tint);

        boolean found = !query.isBlank();
        List<Feature> cards = cards();
        float fresh = out(changed, 260);
        String about = found ? (cards.isEmpty() ? "Spróbuj innego słowa" : "Znalezione: " + cards.size()) : Feature.TAB_ABOUT[tab];
        Draw.text(g, Draw.title(found ? "Szukaj" : Feature.TABS[tab]), cx + (1 - fresh) * -8, y + 18, 1.45f, Draw.alpha(Draw.TEXT, 0.2f + 0.8f * fresh));
        Draw.text(g, Draw.ui(about), cx, y + 37, 0.9f, Draw.SOFT);
        flavors(g, mx, my, right, y);
        field(g, mx, my, right, y, tint);

        if (sets()) {
            presets(g, mx, my, fresh);
            return;
        }
        if (fast()) {
            speed(g, mx, my, tint);
        } else if (player()) {
            playing(g, tint);
        }
        float content = (cards.size() + 2) / 3 * (CARD + GAP) - GAP + 4;
        scroll(content);
        clip(g, cx - 6, x + W - 8);
        // Najpierw wszystkie kształty, potem wszystkie ikony i napisy: karta graficzna dostaje trzy paczki zamiast stu.
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < cards.size(); i++) {
                // Karty wchodzą jedna po drugiej.
                float late = Mth.clamp((System.currentTimeMillis() - changed - i * 22) / 260f, 0, 1), in = 1 - (1 - late) * (1 - late) * (1 - late);
                float cy = cardY(i) + (1 - in) * 14;
                if (in > 0.01f && cy < bodyBottom() && cy + CARD > bodyTop()) {
                    card(g, cards.get(i), cardX(i), cy, mx, my, tint, in, pass);
                }
            }
        }
        g.disableScissor();
        bar(g, x + W - 10, content);
        if (cards.isEmpty()) {
            Draw.center(g, Draw.icon(Icon.MAGNIFYING_GLASS), cx + (right - cx) / 2, y + H / 2f - 14, 2, Draw.DIM);
            Draw.center(g, Draw.fit("Nic nie pasuje do „" + query.trim() + "”", 300), cx + (right - cx) / 2, y + H / 2f + 18, 1, Draw.SOFT);
        }
    }

    private void card(GuiGraphics g, Feature f, float x, float y, int mx, int my, int tint, float a, int pass) {
        float w = cardWidth();
        boolean over = my >= bodyTop() && my < bodyBottom() && in(mx, my, x, y, w, CARD), hot = over && in(mx, my, x + w - 58, y + 5, 22, 22);
        float h = seen("h" + f.id(), over, pass, 14), on = seen("t" + f.id(), Vanta.config.on(f.id()), pass, 7), s = seen("g" + f.id(), hot, pass, 14);
        y -= h * 1.5f;
        if (pass == 0) {
            if (h > 0.02f) {
                Draw.shadow(g, x, y, w, CARD, 9, Draw.alpha(Draw.mix(0xFF000000, tint, 0.35f + 0.5f * on), 0.5f * h * a));
            }
            Draw.glass(g, x, y, w, CARD, 13, h * 0.7f, a);
            if (on > 0.02f) {
                float level = 14 + 14 * on + 5 * h;
                Draw.liquid(g, x + 0.5f, y, w - 1, CARD - 0.5f, 12.5f, level, f.id().hashCode() % 50, Draw.alpha(tint, 0.42f * on * a), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.45f), 0.50f * on * a));
            }
            Draw.round(g, x + 9, y + 9, 25, 25, 8, Draw.alpha(Draw.mix(0x22FFFFFF, Draw.mix(tint, 0xFFFFFFFF, 0.2f), on), a), Draw.alpha(Draw.mix(0x10FFFFFF, Draw.mix(tint, Draw.DARK, 0.18f), on), a));
            Draw.toggle(g, x + w - 33, y + 9, on);
            Draw.round(g, x + w - 56, y + 7.5f, 17, 17, 6, Draw.alpha(0x30FFFFFF, s * a));
        } else if (pass == 1) {
            Draw.center(g, Draw.icon(f.icon()), x + 21.5f, y + 15.5f, 1.05f, Draw.alpha(Draw.mix(Draw.SOFT, 0xFF14060B, on), a));
            Draw.center(g, Draw.icon(Icon.GEAR_SIX), x + w - 47.5f, y + 10.5f, 0.9f, Draw.alpha(Draw.mix(f.settings().isEmpty() ? 0xFF5B636B : Draw.SOFT, 0xFFFFFFFF, s), a));
        } else {
            Draw.text(g, Draw.fit(f.name(), w - 18), x + 10, y + 41, 1, Draw.alpha(Draw.mix(0xFFD3D9DF, 0xFFFFFFFF, on), a));
            Draw.text(g, Draw.fit(f.hint(), (w - 20) / 0.76f), x + 10, y + 53.5f, 0.76f, Draw.alpha(Draw.mix(0xFF98A2AB, 0xFFE3D5DA, on), a));
            Integer key = Vanta.config.keys.get(f.id());
            if (key != null) {
                Component k = Draw.ui(Hotkeys.name(f.id()));
                Draw.text(g, k, x + 40, y + 17, 0.8f, Draw.alpha(Draw.SOFT, a));
            }
        }
    }

    /** Animacja przesuwa się raz na klatkę, choć karta rysuje się w trzech przejściach. */
    private float seen(String key, boolean on, int pass, float speed) {
        return pass == 0 ? ease(key, on, speed) : anim.getOrDefault(key, on ? 1f : 0f);
    }

    private void rail(GuiGraphics g, int mx, int my, float x, float y, int tint) {
        // Boczny pasek to szklanka: napój faluje na jej dnie.
        Draw.round(g, x + 1, y + 1, RAIL, H - 2, 19, 0x12FFFFFF, 0x08FFFFFF);
        Draw.liquid(g, x + 1, y, RAIL, H - 1, 19, 34, 3, Draw.alpha(tint, 0.35f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.4f), 0.5f));
        Draw.liquid(g, x + 1, y, RAIL, H - 1, 19, 25, 1, Draw.alpha(tint, 0.85f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.45f), 0.9f));
        Draw.image(g, Vanta.id("textures/logo.png"), x + 13, y + 14, 30, 0, 1, 0xFFFFFFFF);
        Draw.text(g, Draw.title("Vanta"), x + 49, y + 24, 1.25f, Draw.TEXT);

        lens += (tab - lens) * (1 - (float) Math.exp(-dt * 15));
        boolean pick = query.isBlank();
        float show = ease("lens", pick), ly = y + 58 + lens * 26;
        Draw.shadow(g, x + 10, ly, RAIL - 18, 23, 9, Draw.alpha(tint, 0.4f * show));
        Draw.round(g, x + 10, ly, RAIL - 18, 23, 9, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.14f), show), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.14f), show));
        for (int i = 0; i < Feature.TABS.length; i++) {
            float ty = y + 58 + i * 26, near = Math.max(0, 1 - Math.abs(lens - i)) * show;
            float h = ease("r" + i, in(mx, my, x + 10, ty, RAIL - 18, 23));
            Draw.round(g, x + 10, ty, RAIL - 18, 23, 9, Draw.alpha(0x22FFFFFF, h * (1 - near)));
            int c = Draw.mix(Draw.mix(Draw.SOFT, Draw.TEXT, h), 0xFF14060B, near);
            Draw.center(g, Draw.icon(Feature.TAB_ICONS[i]), x + 25, ty + 5.5f, 1.05f, c);
            Draw.text(g, Draw.ui(Feature.TABS[i]), x + 39 + h * 1.5f, ty + 7, 1.05f, c);
        }
        float by = y + H - 72, h = ease("edit", in(mx, my, x + 10, by, RAIL - 18, 26));
        Draw.glass(g, x + 10, by, RAIL - 18, 26, 9, h);
        Draw.center(g, Draw.icon(Icon.ARROWS_OUT_CARDINAL), x + 25, by + 7, 1, Draw.TEXT);
        Draw.text(g, Draw.ui("Ułóż ekran"), x + 39, by + 8.5f, 1.05f, Draw.TEXT);
    }

    private static String song() {
        return Music.track() == null ? "Włącz coś na Spotify" : switch (Lyrics.state) {
            case LOADING -> "Szukam tekstu piosenki…";
            case READY -> "Tekst tej piosenki jest gotowy";
            case MISSING -> "Tej piosenki nie ma w bazie tekstów";
            default -> "Gra muzyka";
        };
    }

    private static float flavorX(float right, int i) {
        return right - 142 - 10 - (Flavor.ALL.length - i) * 17;
    }

    private void flavors(GuiGraphics g, int mx, int my, float right, float y) {
        for (int i = 0; i < Flavor.ALL.length; i++) {
            float x = flavorX(right, i), cy = y + 24;
            boolean on = Vanta.config.flavor == i, over = in(mx, my, x, cy - 3, 17, 18);
            float s = ease("f" + i, on), h = ease("fh" + i, over), r = 5 + h;
            int c = Flavor.of(i);
            Draw.round(g, x + 6 - 7.5f, cy + 6 - 7.5f, 15, 15, 7.5f, Draw.alpha(0xFFFFFFFF, s * 0.9f));
            Draw.round(g, x + 6 - 6.5f, cy + 6 - 6.5f, 13, 13, 6.5f, Draw.alpha(0xFF101216, s));
            Draw.round(g, x + 6 - r, cy + 6 - r, 2 * r, 2 * r, r, Draw.mix(c, 0xFFFFFFFF, 0.25f), Draw.mix(c, Draw.DARK, 0.12f));
            if (i == Flavor.CUSTOM) {
                Draw.center(g, Draw.icon(Icon.PAINT_BRUSH), x + 6, cy + 2.6f, 0.55f, 0xFF14060B);
            } else if (i == Flavor.RAINBOW) {
                Draw.center(g, Draw.icon(Icon.RAINBOW), x + 6, cy + 2.6f, 0.55f, 0xFF14060B);
            }
            if (h > 0.05f) {
                Component n = Draw.ui(Flavor.ALL[i].name());
                Draw.center(g, n, x + 6, cy + 17, 0.72f, Draw.alpha(Draw.TEXT, h));
            }
        }
    }

    private void field(GuiGraphics g, int mx, int my, float right, float y, int tint) {
        float x = right - 142, fy = y + 18, h = ease("find", searching || in(mx, my, x, fy, 142, 24));
        if (searching) {
            Draw.round(g, x - 0.6f, fy - 0.6f, 143.2f, 25.2f, 10.6f, Draw.alpha(tint, 0.9f));
        }
        Draw.glass(g, x, fy, 142, 24, 10, h);
        Draw.center(g, Draw.icon(Icon.MAGNIFYING_GLASS), x + 14, fy + 6.5f, 0.95f, h > 0.5f ? Draw.TEXT : Draw.SOFT);
        boolean caret = searching && System.currentTimeMillis() / 500 % 2 == 0;
        String v = query;
        while (!v.isEmpty() && Draw.width(Draw.wide(v)) > 88) {
            v = v.substring(1);
        }
        Draw.text(g, v.isEmpty() ? Draw.ui(searching ? "" : "Szukaj funkcji") : Draw.wide(v), x + 26, fy + 8, 1, v.isEmpty() ? Draw.DIM : Draw.TEXT);
        if (caret) {
            Draw.round(g, x + 27 + Draw.width(Draw.wide(v)), fy + 6.5f, 1, 11, 0, tint);
        }
        if (!query.isEmpty()) {
            Draw.center(g, Draw.icon(Icon.X), x + 129, fy + 7, 0.8f, Draw.SOFT);
        }
    }

    /** Duży odtwarzacz: okładka, postęp i śpiewany właśnie wers. */
    private void playing(GuiGraphics g, int tint) {
        float x = inner(), y = top() + HEAD + 2, w = W - RAIL - 2 * PAD, h = 72;
        Music.Track t = Music.track();
        Draw.glass(g, x, y, w, h, 14, 0);
        if (t == null) {
            Draw.round(g, x + 10, y + 10, 52, 52, 10, 0x24FFFFFF, 0x10FFFFFF);
            Draw.center(g, Draw.icon(Icon.MUSIC_NOTES), x + 36, y + 27, 1.9f, Draw.DIM);
            Draw.text(g, Draw.ui("Cicho tu"), x + 74, y + 21, 1.25f, Draw.TEXT);
            Draw.text(g, Draw.ui("Włącz piosenkę na Spotify albo w przeglądarce, a pojawi się tutaj."), x + 74, y + 40, 0.92f, Draw.SOFT);
            return;
        }
        float all = Math.max(1, t.duration), part = Mth.clamp(Music.position() / all, 0, 1);
        // Napój w tle płynie do miejsca, w którym jest piosenka.
        Draw.liquid(g, x + 0.5f, y, w - 1, h - 0.5f, 13.5f, t.playing ? 20 : 15, 5, Draw.alpha(tint, 0.28f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.45f), 0.38f));
        if (Music.hasCover()) {
            Draw.shadow(g, x + 10, y + 10, 52, 52, 8, 0x90000000);
            Draw.picture(g, Music.COVER, x + 10, y + 10, 52, 128, 0, 1, 0xFFFFFFFF);
        } else {
            Draw.round(g, x + 10, y + 10, 52, 52, 10, Draw.mix(tint, 0xFFFFFFFF, 0.2f), Draw.mix(tint, Draw.DARK, 0.4f));
            Draw.center(g, Draw.icon(Icon.MUSIC_NOTES), x + 36, y + 27, 1.9f, 0xFF14060B);
        }
        float half = 170;
        Draw.text(g, Draw.fit(t.title, half / 1.25f), x + 74, y + 13, 1.25f, 0xFFFFFFFF);
        Draw.text(g, Draw.fit(t.artist, half / 0.95f), x + 74, y + 29, 0.95f, Draw.SOFT);
        Draw.round(g, x + 74, y + 49, half, 4, 2, 0x30FFFFFF);
        Draw.round(g, x + 74, y + 49, Math.max(4, half * part), 4, 2, Draw.mix(tint, 0xFFFFFFFF, 0.35f), tint);
        long now = Music.position() / 1000, end = t.duration / 1000;
        Draw.text(g, Draw.ui(String.format("%d:%02d", now / 60, now % 60)), x + 74, y + 57, 0.8f, Draw.SOFT);
        Component e = Draw.ui(t.playing ? String.format("%d:%02d", end / 60, end % 60) : "Pauza");
        Draw.text(g, e, x + 74 + half - Draw.width(e) * 0.8f, y + 57, 0.8f, Draw.SOFT);

        int at = Lyrics.at(Lyrics.lines, Music.position());
        float cx = x + 74 + half + (w - 74 - half) / 2, room = w - 74 - half - 24;
        for (int i = -1; i <= 1; i++) {
            int n = at + i;
            if (at < 0 || n < 0 || n >= Lyrics.lines.size()) {
                continue;
            }
            StringBuilder b = new StringBuilder();
            Lyrics.lines.get(n).words().forEach(word -> b.append(word.text()).append(' '));
            float size = i == 0 ? 1.05f : 0.82f;
            Component c = Draw.fit(b.toString().strip(), room / size);
            Draw.center(g, c, cx, y + 31 + i * 17, size, i == 0 ? 0xFFFFFFFF : 0xFF98A2AB);
        }
        if (at < 0) {
            Draw.center(g, Draw.ui(song()), cx, y + 31, 0.92f, Draw.SOFT);
        }
    }

    // Wydajność

    private static final String[] LEVELS = {"Najwięcej FPS", "Pół na pół", "Najładniej"}, LEVEL_ABOUT = {"Mało szczegółów", "Dobre do gry", "Mocny komputer"};
    private static final String[] LEVEL_ICONS = {Icon.ROCKET_LAUNCH, Icon.GAUGE, Icon.SPARKLE};
    private static Runnable slower;

    private float levelX(int i) {
        return inner() + 162 + i * ((W - RAIL - 2 * PAD - 162 + GAP) / 3f);
    }

    private float levelWidth() {
        return (W - RAIL - 2 * PAD - 162 + GAP) / 3f - GAP;
    }

    private void speed(GuiGraphics g, int mx, int my, int tint) {
        float x = inner(), y = top() + HEAD + 2;
        Draw.glass(g, x, y, 154, 56, 13, 0);
        int fps = minecraft.getFps(), worst = Quality.worst();
        Component n = Draw.title(String.valueOf(fps));
        Draw.text(g, n, x + 12, y + 11, 1.7f, 0xFFFFFFFF);
        Draw.text(g, Draw.ui("FPS"), x + 16 + Draw.width(n) * 1.7f, y + 18, 0.9f, Draw.SOFT);
        Draw.text(g, Draw.ui(slower != null ? "Cofnij zmiany" : worst > 0 ? "Najsłabsze klatki: " + worst : "Mierzę…"), x + 12, y + 40, 0.8f,
            slower != null && in(mx, my, x, y + 34, 100, 20) ? 0xFFFFFFFF : slower != null ? Draw.mix(tint, 0xFFFFFFFF, 0.3f) : Draw.SOFT);
        for (int i = 0; i < 44; i++) {
            float v = Quality.time(43 - i), h = Mth.clamp(v / 33 * 26, 1, 26);
            Draw.round(g, x + 98 + i, y + 32 - h, 0.7f, h, 0, v < 9 ? 0xFF5CF27A : v < 20 ? 0xFFFFC45C : 0xFFFF5C5C);
        }
        for (int i = 0; i < 3; i++) {
            float lx = levelX(i), w = levelWidth(), h = ease("lv" + i, in(mx, my, lx, y, w, 56));
            Draw.glass(g, lx, y, w, 56, 13, h * 0.7f);
            Draw.liquid(g, lx + 0.5f, y, w - 1, 55.5f, 12.5f, 14 + 8 * h + 7 * (2 - i), i * 9, Draw.alpha(tint, 0.5f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.45f), 0.6f));
            Draw.center(g, Draw.icon(LEVEL_ICONS[i]), lx + 16, y + 9, 1.1f, 0xFFFFFFFF);
            Draw.text(g, Draw.fit(LEVELS[i], (w - 30) / 0.95f), lx + 28, y + 11, 0.95f, 0xFFFFFFFF);
            Draw.text(g, Draw.fit(LEVEL_ABOUT[i], (w - 16) / 0.76f), lx + 10, y + 40, 0.76f, 0xFFE3D5DA);
        }
    }

    private boolean clickSpeed(double mx, double my) {
        float y = top() + HEAD + 2;
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, levelX(i), y, levelWidth(), 56)) {
                Runnable back = Speed.apply(Speed.Level.values()[i]);
                slower = slower == null ? back : slower;
                return true;
            }
        }
        if (slower != null && in(mx, my, inner(), y + 34, 100, 20)) {
            slower.run();
            slower = null;
            return true;
        }
        return false;
    }

    // Zestawy

    private float setX(int i) {
        return inner() + (i % 2) * (setWidth() + GAP);
    }

    private float setY(int i) {
        return top() + HEAD + 2 + (i / 2) * (SET - 8);
    }

    private void presets(GuiGraphics g, int mx, int my, float fresh) {
        for (int i = 0; i < Preset.ALL.size(); i++) {
            Preset p = Preset.ALL.get(i);
            float x = setX(i), y = setY(i) + (1 - fresh) * (10 + i * 4), w = setWidth(), t = SET - 16;
            float h = ease("p" + i, in(mx, my, x, y, w, t)), on = ease("pa" + i, applied.equals(p.name()));
            y -= h * 1.5f;
            Draw.shadow(g, x, y, w, t, 11, Draw.alpha(p.to(), 0.7f * h));
            Draw.glass(g, x, y, w, t, 15, h * 0.6f);
            Draw.liquid(g, x + 0.5f, y, w - 1, t - 0.5f, 14.5f, 32 + 5 * h + 5 * on, i * 7, Draw.alpha(p.from(), 0.85f), Draw.alpha(p.to(), 0.9f));
            Draw.round(g, x + 12, y + 12, 30, 30, 10, p.from(), p.to());
            Draw.center(g, Draw.icon(p.icon()), x + 27, y + 20, 1.25f, 0xFF101014);
            Draw.text(g, Draw.title(p.name()), x + 52, y + 15, 1.05f, 0xFFFFFFFF);
            Draw.text(g, Draw.fit(p.about(), (w - 62) / 0.8f), x + 52, y + 29, 0.8f, 0xFFC4CBD2);
            String s = applied.equals(p.name()) ? "Włączony" : "Włącz zestaw";
            Draw.text(g, Draw.ui(s), x + 14, y + t - 17, 0.95f, 0xFF0C0C10);
            Draw.center(g, Draw.icon(applied.equals(p.name()) ? Icon.CHECK : Icon.CARET_RIGHT), x + w - 17 + h * 2, y + t - 18, 1, 0xFF0C0C10);
        }
        float y = top() + H - 42, x = inner(), w = W - RAIL - 2 * PAD;
        if (undo != null) {
            Draw.glass(g, x, y, w, 24, 10, ease("undo", in(mx, my, x, y, w, 24)));
            Draw.center(g, Draw.ui("Cofnij i wróć do poprzednich ustawień"), x + w / 2, y + 8, 1, Draw.TEXT);
        } else {
            Draw.center(g, Draw.ui("Zestaw zmienia tylko Vantę. Układ ekranu i klawisze zostają."), x + w / 2, y + 8, 0.9f, Draw.DIM);
        }
    }

    // Ustawienia jednej funkcji

    private static float tall(Setting s) {
        return s.kind == Setting.Kind.COLOR ? 46 : s.kind == Setting.Kind.SWITCH ? 26 : 34;
    }

    private float rows() {
        float h = 0;
        for (Setting s : detail.settings()) {
            h += tall(s);
        }
        return h + (listing() ? 26 + Points.here().size() * 26 : 0);
    }

    private boolean listing() {
        return detail.id().equals("points") && minecraft.player != null;
    }

    /** Lista zapisanych miejsc z koszem przy każdym. */
    private void points(GuiGraphics g, float x, float y, float w, int mx, int my) {
        if (!listing()) {
            return;
        }
        List<Config.Point> all = Points.here();
        Draw.text(g, Draw.ui(all.isEmpty() ? "Naciśnij " + Vanta.keyName(Vanta.pointKey) + " w grze, żeby dodać" : "Zapisane w tym świecie"), x, y + 8, 0.9f, Draw.SOFT);
        for (int i = 0; i < all.size(); i++) {
            Config.Point p = all.get(i);
            float py = y + 24 + i * 26;
            Draw.glass(g, x, py, w, 22, 8, 0);
            Draw.round(g, x + 8, py + 7, 8, 8, 4, p.color);
            Draw.text(g, Draw.fit(p.name, 100), x + 22, py + 7, 0.95f, Draw.TEXT);
            Component d = Draw.ui(Points.near(p) ? Math.round(Points.distance(p)) + " m" : "inny wymiar");
            Draw.text(g, d, x + w - 26 - Draw.width(d) * 0.85f, py + 7.5f, 0.85f, Draw.SOFT);
            Draw.center(g, Draw.icon(Icon.TRASH), x + w - 12, py + 6, 0.9f, in(mx, my, x + w - 22, py, 22, 22) ? 0xFFFF6B6B : Draw.DIM);
        }
    }

    private void detail(GuiGraphics g, int mx, int my) {
        float x = left(), y = top();
        int tint = Vanta.config.tint();
        Draw.shadow(g, x, y, SIDE, H, 26, 0xB0000000);
        Draw.round(g, x, y, SIDE, H, 20, 0xF20C0D10);
        Draw.glass(g, x, y, SIDE, H, 20, 0);
        Draw.glass(g, x + 12, y + 13, 28, 28, 10, ease("back", in(mx, my, x + 12, y + 13, 28, 28)));
        Draw.center(g, Draw.icon(Icon.ARROW_LEFT), x + 26, y + 21, 1.05f, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.name(), (SIDE - 100) / 1.15f), x + 49, y + 16, 1.15f, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.hint(), (SIDE - 100) / 0.8f), x + 49, y + 30, 0.8f, Draw.DIM);
        Draw.toggle(g, x + SIDE - 40, y + 20, ease("t" + detail.id(), Vanta.config.on(detail.id())));

        scroll(rows());
        clip(g, x + 4, x + SIDE - 4);
        float ry = bodyTop() - scroll;
        for (Setting s : detail.settings()) {
            if (ry > bodyTop() - 50 && ry < bodyBottom()) {
                row(g, s, x + 16, ry, SIDE - 36, mx, my, tint);
            }
            ry += tall(s);
        }
        points(g, x + 16, ry, SIDE - 36, mx, my);
        g.disableScissor();
        bar(g, x + SIDE - 10, rows());

        float by = y + H - 36;
        float half = (SIDE - 38) / 2f;
        Draw.glass(g, x + 16, by, half, 24, 10, binding ? 1 : ease("bind", in(mx, my, x + 16, by, half, 24)));
        Draw.center(g, Draw.ui(binding ? "Naciśnij klawisz" : "Klawisz: " + Hotkeys.name(detail.id())), x + 16 + half / 2, by + 8, 0.92f, binding ? tint : Draw.TEXT);
        Draw.glass(g, x + 22 + half, by, half, 24, 10, ease("reset", in(mx, my, x + 22 + half, by, half, 24)));
        Draw.center(g, Draw.ui("Domyślne"), x + 22 + half * 1.5f, by + 8, 0.92f, Draw.TEXT);
        if (detail.settings().isEmpty()) {
            Draw.center(g, Draw.ui("Ta funkcja nie ma ustawień."), x + SIDE / 2f, bodyTop() + 14, 0.95f, Draw.SOFT);
            Draw.center(g, Draw.ui("Możesz przypisać jej klawisz na dole."), x + SIDE / 2f, bodyTop() + 28, 0.95f, Draw.DIM);
        }
    }

    private void row(GuiGraphics g, Setting s, float x, float y, float w, int mx, int my, int tint) {
        Draw.text(g, Draw.ui(s.label), x, y + 4, 0.98f, Draw.TEXT);
        switch (s.kind) {
            case SLIDER -> {
                Component v = Draw.ui(s.show());
                Draw.text(g, v, x + w - Draw.width(v) * 0.95f, y + 4, 0.95f, Draw.SOFT);
                float t = (s.get() - s.min) / (s.max - s.min), k = x + 5 + t * (w - 10);
                Draw.round(g, x, y + 19, w, 5, 2.5f, 0x26FFFFFF);
                Draw.round(g, x, y + 19, k - x, 5, 2.5f, Draw.mix(tint, 0xFFFFFFFF, 0.25f), tint);
                float hot = ease("s" + s.key, held == s || in(mx, my, x, y + 14, w, 15)), r = 5 + hot;
                Draw.shadow(g, k - r, y + 21.5f - r, 2 * r, 2 * r, 5, Draw.alpha(tint, 0.6f * hot));
                Draw.round(g, k - r, y + 21.5f - r, 2 * r, 2 * r, r, 0xFFFFFFFF, 0xFFE2E6EA);
            }
            case SWITCH -> Draw.toggle(g, x + w - 24, y + 2, ease("w" + s.key, s.on()));
            case CHOICE -> {
                float h = ease("c" + s.key, in(mx, my, x, y + 14, w, 17));
                Draw.glass(g, x, y + 14, w, 17, 7, h);
                Draw.center(g, Draw.ui(s.options[s.index()]), x + w / 2, y + 19, 0.98f, Draw.TEXT);
                Draw.center(g, Draw.icon(Icon.CARET_LEFT), x + 10, y + 18.5f, 0.7f, Draw.SOFT);
                Draw.center(g, Draw.icon(Icon.CARET_RIGHT), x + w - 10, y + 18.5f, 0.7f, Draw.SOFT);
            }
            case COLOR -> {
                int n = Setting.PALETTE.length;
                for (int i = 0; i < n; i++) {
                    float cx = x + w * (i + 0.5f) / n, cy = y + 26, r = 6 + ease("q" + s.key + i, in(mx, my, cx - w / n / 2, y + 16, w / n, 20));
                    int c = Setting.swatch(i);
                    if (s.index() == i) {
                        Draw.round(g, cx - 8.5f, cy - 8.5f, 17, 17, 8.5f, 0xFFFFFFFF);
                        Draw.round(g, cx - 7.5f, cy - 7.5f, 15, 15, 7.5f, 0xFF101216);
                        r = 6;
                    }
                    if (i == n - 1) {
                        Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Flavor.rainbow(0), Flavor.rainbow(0.45f));
                    } else {
                        Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Draw.mix(c, 0xFFFFFFFF, 0.2f), Draw.mix(c, Draw.DARK, 0.08f));
                    }
                    if (i == 0) {
                        Draw.center(g, Draw.icon(Icon.HOURGLASS_HIGH), cx, cy - 4.2f, 0.62f, 0xFF14060B);
                    }
                }
            }
            case TEXT -> {
                boolean on = typing == s;
                Draw.glass(g, x, y + 14, w, 17, 7, on ? 1 : ease("e" + s.key, in(mx, my, x, y + 14, w, 17)));
                String v = s.text();
                while (!v.isEmpty() && Draw.width(Draw.wide(v)) * 0.95f > w - 18) {
                    v = v.substring(1);
                }
                Draw.text(g, Draw.wide(v), x + 7, y + 19, 0.95f, Draw.TEXT);
                if (on && System.currentTimeMillis() / 500 % 2 == 0) {
                    Draw.round(g, x + 8 + Draw.width(Draw.wide(v)) * 0.95f, y + 17.5f, 1, 10, 0, tint);
                }
            }
        }
    }

    // Mysz i klawiatura

    private void slide(double mx) {
        float x = left() + 16, w = SIDE - 36;
        held.set(held.min + (float) Mth.clamp((mx - x - 5) / (w - 10), 0, 1) * (held.max - held.min));
    }

    private boolean clickDetail(double mx, double my) {
        float x = left(), y = top();
        typing = null;
        if (in(mx, my, x + 12, y + 13, 28, 28)) {
            back();
            return true;
        }
        if (in(mx, my, x + SIDE - 48, y + 13, 42, 28)) {
            Vanta.config.toggle(detail.id());
            return true;
        }
        float half = (SIDE - 38) / 2f;
        if (in(mx, my, x + 16, y + H - 36, half, 24)) {
            binding = !binding;
            return true;
        }
        binding = false;
        if (in(mx, my, x + 22 + half, y + H - 36, half, 24)) {
            Vanta.config.keys.remove(detail.id());
            detail.settings().forEach(Setting::reset);
            Vanta.config.save();
            return true;
        }
        if (my < bodyTop() || my >= bodyBottom() || mx < x || mx >= x + SIDE) {
            return false;
        }
        float ry = bodyTop() - scroll, w = SIDE - 36;
        for (Setting s : detail.settings()) {
            if (my >= ry && my < ry + tall(s)) {
                switch (s.kind) {
                    case SLIDER -> {
                        held = s;
                        slide(mx);
                    }
                    case SWITCH -> s.set(s.on() ? 0 : 1);
                    case CHOICE -> {
                        int n = s.options.length, step = mx < x + 16 + w / 3f ? n - 1 : 1;
                        s.set((s.index() + step) % n);
                    }
                    case COLOR -> s.set((int) Mth.clamp((mx - x - 16) / w * Setting.PALETTE.length, 0, Setting.PALETTE.length - 1));
                    case TEXT -> typing = s;
                }
                Vanta.config.save();
                return true;
            }
            ry += tall(s);
        }
        int i = (int) Math.floor((my - ry - 24) / 26);
        if (listing() && i >= 0 && i < Points.here().size() && mx > x + SIDE - 42) {
            Points.here().remove(i);
            Vanta.config.save();
            return true;
        }
        return false;
    }

    private void back() {
        Vanta.config.save();
        close();
        typing = null;
        scroll = scrollTo = 0;
        changed = System.currentTimeMillis();
    }

    @Override
    public boolean mouseClicked(double sx, double sy, int button) {
        double mx = sx / fit(), my = sy / fit();
        if (detail != null) {
            return button == 0 && clickDetail(mx, my) || super.mouseClicked(sx, sy, button);
        }
        float x = left(), y = top(), right = x + W - PAD;
        if (button == 0) {
            searching = in(mx, my, right - 142, y + 18, 142, 24);
            if (searching) {
                if (mx > right - 24) {
                    search("");
                }
                return true;
            }
            for (int i = 0; i < Feature.TABS.length; i++) {
                if (in(mx, my, x + 10, y + 58 + i * 26, RAIL - 18, 23)) {
                    tab(i);
                    return true;
                }
            }
            if (in(mx, my, x + 10, y + H - 72, RAIL - 18, 26) && minecraft.player != null) {
                minecraft.setScreen(new HudEditor());
                return true;
            }
            for (int i = 0; i < Flavor.ALL.length; i++) {
                if (in(mx, my, flavorX(right, i) - 2, y + 20, 17, 20)) {
                    boolean again = Vanta.config.flavor == i;
                    Vanta.config.flavor = i;
                    Vanta.config.save();
                    if (i == Flavor.CUSTOM && again) {
                        open("tint");
                    }
                    return true;
                }
            }
            if (sets()) {
                return clickSets(mx, my);
            }
            if (fast() && clickSpeed(mx, my)) {
                return true;
            }
        }
        List<Feature> cards = cards();
        for (int i = 0; !sets() && i < cards.size() && my >= bodyTop() && my < bodyBottom(); i++) {
            Feature f = cards.get(i);
            float cx = cardX(i), cy = cardY(i), w = cardWidth();
            if (in(mx, my, cx, cy, w, CARD)) {
                // Prawy przycisk na karcie też otwiera ustawienia.
                if (button == 1 || in(mx, my, cx + w - 58, cy + 3, 21, 24)) {
                    open(f.id());
                } else if (button == 0) {
                    Vanta.config.toggle(f.id());
                }
                return true;
            }
        }
        return super.mouseClicked(sx, sy, button);
    }

    private boolean clickSets(double mx, double my) {
        for (int i = 0; i < Preset.ALL.size(); i++) {
            if (in(mx, my, setX(i), setY(i), setWidth(), SET - 16)) {
                Runnable before = Preset.ALL.get(i).apply();
                undo = undo == null ? before : undo;
                applied = Preset.ALL.get(i).name();
                return true;
            }
        }
        if (undo != null && in(mx, my, inner(), top() + H - 42, W - RAIL - 2 * PAD, 24)) {
            undo.run();
            undo = null;
            applied = "";
            return true;
        }
        return false;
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
        scrollTo -= (float) dy * 38;
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (typing != null && c >= ' ' && typing.text().length() < 80) {
            typing.setText(typing.text() + c);
            return true;
        }
        // Pisanie w dowolnym miejscu listy od razu szuka.
        if (typing == null && detail == null && c >= ' ' && query.length() < 30 && !(c == ' ' && query.isEmpty())) {
            search(query + c);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (binding && detail != null) {
            // Escape zdejmuje klawisz, każdy inny go ustawia.
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                Vanta.config.keys.remove(detail.id());
            } else {
                Vanta.config.keys.put(detail.id(), key);
            }
            Vanta.config.save();
            binding = false;
            return true;
        }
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
        if (detail == null && !query.isEmpty() && (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_BACKSPACE)) {
            search(key == GLFW.GLFW_KEY_ESCAPE || hasControlDown() ? "" : query.substring(0, query.length() - 1));
            return true;
        }
        if (Vanta.menuKey.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void removed() {
        close();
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

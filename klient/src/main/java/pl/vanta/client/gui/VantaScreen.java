package pl.vanta.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Config;
import pl.vanta.client.Feature;
import pl.vanta.client.Flavor;
import pl.vanta.client.Preset;
import pl.vanta.client.Profiles;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static pl.vanta.client.gui.Motion.in;

/**
 * Menu pod prawym Shiftem: profile z boku, karty funkcji w środku, skróty na dole.
 * Ustawienia jednej funkcji otwierają się z boku ekranu, żeby zmiany było od razu widać w grze.
 */
public final class VantaScreen extends Screen {
    public static final String VERSION = "0.5";
    private static final int W = 720, H = 408, RAIL = 168, PAD = 16, GAP = 8, TOP = 46, PILLS = 34, HEAD = TOP + PILLS;
    private static final int CARD = 98, ROW = 34, SIDE = 240, TALL = 400, DOCK = 40;
    private static final int GREY = 0xFF2A2E35;

    /** Strony górnego paska. */
    public static final int MODS = 0, OPTIONS = 1, POINTS = 2;
    private static final String[] PAGES = {"Mody", "Ustawienia", "Punkty"};
    /** Kategorie spoza spisu funkcji. */
    private static final int ALL = -1, NEW = -2, STARS = -3;
    private static final int[] CATS = {ALL, STARS, NEW, 0, 1, 2, 3, 4, 5, 6, 7};
    private static final String[] CAT_NAMES = {"Wszystko", "Ulubione", "Nowe", "Ekran", "Muzyka", "Walka", "Postać", "Świat", "Wygląd", "Gracze", "FPS"};

    private static final String[] DOCK_NAMES = {"Mody", "Twoja postać", "Tekst piosenki", "Punkty na mapie", "Wydajność", "Zrzuty ekranu", "Ustawienia"};
    private static final String[] DOCK_ICONS = {Icon.GRID_FOUR, Icon.T_SHIRT, Icon.MICROPHONE_STAGE, Icon.MAP_PIN, Icon.GAUGE, Icon.CAMERA, Icon.GEAR_SIX};

    private final Motion motion = new Motion();
    private final Rows rows = new Rows(motion);
    private final long opened = System.currentTimeMillis();
    private final Screen parent;
    private static int page = MODS, tab = ALL;
    private float scroll, scrollTo, side, barX = -1, barW;
    private Feature detail;
    private String query = "", naming, note = "", doomed = "";
    private boolean searching, binding;
    private KeyMapping rebind;
    private long changed = opened, noteAt;
    private CameraType camera;
    private Runnable undo;

    public VantaScreen(Screen parent) {
        super(Component.literal("Vanta Client"));
        this.parent = parent;
    }

    public void page(int p) {
        close();
        page = p;
        fresh();
        if (p == OPTIONS) {
            rows.show(List.of(Feature.MENU_SIZE, Feature.MENU_BLUR, Feature.PANEL, Feature.PANEL_ALPHA, Feature.PANEL_ROUND, Feature.PANEL_TEXT));
        }
    }

    public void tab(int i) {
        page(MODS);
        tab = i;
    }

    private void fresh() {
        changed = System.currentTimeMillis();
        query = "";
        searching = false;
        naming = null;
        rebind = null;
        scroll = scrollTo = 0;
    }

    public void search(String s) {
        page = MODS;
        query = s;
        searching = true;
        scroll = scrollTo = 0;
        changed = System.currentTimeMillis();
    }

    /** Efekty na postaci widać dopiero z zewnątrz, więc kamera na chwilę wychodzi przed gracza. */
    public void open(String id) {
        close();
        detail = Feature.of(id);
        rows.show(detail.settings());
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

    private void say(String s) {
        note = s;
        noteAt = System.currentTimeMillis();
    }

    private static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    private List<Feature> cards() {
        if (!query.isBlank()) {
            String q = plain(query.trim());
            return Feature.ALL.stream().filter(f -> plain(f.name() + " " + f.about() + " " + Feature.TABS[f.tab()]).contains(q)).toList();
        }
        return Feature.ALL.stream().filter(f -> switch (tab) {
            case ALL -> true;
            case NEW -> Feature.FRESH.contains(f.id());
            case STARS -> Vanta.config.stars.contains(f.id());
            default -> f.tab() == tab;
        }).toList();
    }

    private boolean fast() {
        return page == MODS && query.isBlank() && tab == Feature.SPEED;
    }

    private boolean player() {
        return page == MODS && query.isBlank() && tab == Feature.MUSIC;
    }

    private static boolean list() {
        return Vanta.config.rows;
    }

    /** Menu zajmuje zawsze tę samą część ekranu, niezależnie od skali interfejsu. */
    private float fit() {
        return Math.min(width * 0.94f / W, height * 0.95f / (H + DOCK + 12)) * Feature.MENU_SIZE.get();
    }

    private float left() {
        return detail != null ? 12 : (width / fit() - W) / 2f;
    }

    private float top() {
        return detail != null ? (height / fit() - TALL) / 2f : (height / fit() - H - DOCK - 12) / 2f;
    }

    private float inner() {
        return left() + RAIL + PAD;
    }

    private float wide() {
        return W - RAIL - 2 * PAD;
    }

    private float cardWidth() {
        return (wide() - 2 * GAP) / 3f;
    }

    private float bodyTop() {
        return top() + HEAD + (page != MODS ? -PILLS + 12 : fast() ? 66 : player() ? 82 : 0);
    }

    private float bodyBottom() {
        return top() + H - 12;
    }

    private float cardX(int i) {
        return list() ? inner() : inner() + (i % 3) * (cardWidth() + GAP);
    }

    private float cardY(int i) {
        return bodyTop() + 2 + (list() ? i * (ROW + 5) : i / 3 * (CARD + GAP)) - scroll;
    }

    private float cardTall() {
        return list() ? ROW : CARD;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        side += ((detail != null ? 1 : 0) - side) * 0.25f;
        if (minecraft.level == null) {
            float[] m = Backdrop.mouse();
            Backdrop.draw(g, m[0], m[1], 1);
        } else if (detail == null && Feature.MENU_BLUR.on()) {
            renderBlurredBackground();
        }
        g.fill(0, 0, width, height, Draw.alpha(0x70050608, 1 - side));
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float pt) {
        motion.frame();
        super.render(g, sx, sy, pt);
        g.flush();
        long timer = pl.vanta.client.Perf.start();
        float k = fit(), in = Motion.out(opened, 320), grow = 0.96f + 0.04f * in;
        int mx = (int) (sx / k), my = (int) (sy / k);
        Draw.push(g);
        Draw.translate(g, width / 2f * (1 - grow), height / 2f * (1 - grow) + (1 - in) * 10);
        Draw.scale(g, k * grow);
        Draw.zoom = k * grow;
        if (detail != null) {
            detail(g, mx, my);
        } else {
            window(g, mx, my);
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
        scroll = max == 0 ? 0 : scroll + (scrollTo - scroll) * (1 - (float) Math.exp(-motion.dt * 16));
    }

    private void bar(GuiGraphics g, float content) {
        float view = bodyBottom() - bodyTop(), x = left() + W - 10;
        if (content > view + 1) {
            float h = view * view / content;
            Draw.round(g, x, bodyTop(), 3, view, 1.5f, 0x14FFFFFF);
            Draw.round(g, x, bodyTop() + (view - h) * scroll / (content - view), 3, h, 1.5f, 0x70FFFFFF);
        }
    }

    private void clip(GuiGraphics g, float x0, float x1) {
        g.enableScissor((int) Math.floor(x0), (int) bodyTop() - 1, (int) Math.ceil(x1), (int) bodyBottom() + 1);
    }

    // Okno

    private void window(GuiGraphics g, int mx, int my) {
        float x = left(), y = top();
        int tint = Vanta.config.tint();
        Draw.shadow(g, x, y, W, H, 34, 0xC0000000);
        Draw.shadow(g, x, y, W, H, 26, Draw.alpha(tint, 0.10f));
        Draw.glass(g, x, y, W, H, 18, 0);
        header(g, mx, my, x, y, tint);
        rail(g, mx, my, x, y, tint);
        dock(g, mx, my, tint);
        switch (page) {
            case OPTIONS -> options(g, mx, my, tint);
            case POINTS -> places(g, mx, my, tint);
            default -> mods(g, mx, my, tint);
        }
        float left = Mth.clamp(1 - (System.currentTimeMillis() - noteAt - 2200) / 400f, 0, 1);
        if (!note.isEmpty() && left > 0) {
            Component c = Draw.ui(note);
            float w = Draw.width(c) + 28, nx = x + W / 2f - w / 2, ny = y - 10;
            Draw.shadow(g, nx, ny, w, 24, 10, Draw.alpha(0xB0000000, left));
            Draw.round(g, nx, ny, w, 24, 12, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.2f), left), Draw.alpha(tint, left));
            Draw.center(g, c, x + W / 2f, ny + 8, 1, Draw.alpha(0xFF14060B, left));
        }
    }

    private float pageX(int i) {
        return left() + W / 2f - 141 + i * 96;
    }

    private void header(GuiGraphics g, int mx, int my, float x, float y, int tint) {
        Draw.image(g, Vanta.id("textures/logo.png"), x + 13, y + 9, 28, 0, 1, 0xFFFFFFFF);
        Draw.text(g, Draw.title("Vanta"), x + 47, y + 18, 1.2f, Draw.TEXT);
        Draw.round(g, x + 1, y + TOP - 0.5f, W - 2, 0.5f, 0, 0x22FFFFFF);
        for (int i = 0; i < PAGES.length; i++) {
            float px = pageX(i), on = motion.to("pg" + i, page == i), h = motion.to("pgh" + i, in(mx, my, px, y + 11, 90, 24));
            if (on > 0.02f) {
                Draw.shadow(g, px, y + 11, 90, 24, 8, Draw.alpha(tint, 0.35f * on));
            }
            Draw.round(g, px, y + 11, 90, 24, 9, Draw.mix(Draw.mix(0x16FFFFFF, 0x2CFFFFFF, h), Draw.mix(tint, 0xFFFFFFFF, 0.14f), on), Draw.mix(Draw.mix(0x0CFFFFFF, 0x1CFFFFFF, h), Draw.mix(tint, Draw.DARK, 0.14f), on));
            Draw.center(g, Draw.ui(PAGES[i]), px + 45, y + 19, 1, Draw.mix(Draw.SOFT, 0xFF14060B, on));
        }
        field(g, mx, my, x + W - 46, y + 11, tint);
        Draw.round(g, x + W - 38, y + 11, 24, 24, 9, Draw.alpha(0x34FFFFFF, motion.to("close", in(mx, my, x + W - 38, y + 11, 24, 24))));
        Draw.center(g, Draw.icon(Icon.X), x + W - 26, y + 18, 0.95f, Draw.SOFT);
    }

    private void field(GuiGraphics g, int mx, int my, float right, float fy, int tint) {
        float x = right - 136, h = motion.to("find", searching || in(mx, my, x, fy, 136, 24));
        if (searching) {
            Draw.round(g, x - 0.6f, fy - 0.6f, 137.2f, 25.2f, 9.6f, Draw.alpha(tint, 0.9f));
        }
        Draw.glass(g, x, fy, 136, 24, 9, h);
        Draw.center(g, Draw.icon(Icon.MAGNIFYING_GLASS), x + 14, fy + 7, 0.9f, h > 0.5f ? Draw.TEXT : Draw.SOFT);
        String v = query;
        while (!v.isEmpty() && Draw.width(Draw.wide(v)) > 84) {
            v = v.substring(1);
        }
        Draw.text(g, v.isEmpty() ? Draw.ui(searching ? "" : "Szukaj moda") : Draw.wide(v), x + 26, fy + 8.3f, 0.96f, v.isEmpty() ? Draw.DIM : Draw.TEXT);
        if (searching && System.currentTimeMillis() / 500 % 2 == 0) {
            Draw.round(g, x + 27 + Draw.width(Draw.wide(v)) * 0.96f, fy + 6.5f, 1, 11, 0, tint);
        }
        if (!query.isEmpty()) {
            Draw.center(g, Draw.icon(Icon.X), x + 124, fy + 7.5f, 0.75f, Draw.SOFT);
        }
    }

    // Profile

    private record Slot(String name, String icon, boolean own) {}

    private static List<Slot> slots() {
        List<Slot> out = new ArrayList<>();
        Preset.ALL.forEach(p -> out.add(new Slot(p.name(), p.icon(), false)));
        Vanta.config.profiles.keySet().forEach(n -> out.add(new Slot(n, Icon.USER, true)));
        return out;
    }

    private static final String[] SIDE_NAMES = {"Wczytaj z kodu", "Udostępnij profil", "Zapisz jako nowy", "Ułóż ekran"};
    private static final String[] SIDE_ICONS = {Icon.DOWNLOAD_SIMPLE, Icon.SHARE_NETWORK, Icon.FLOPPY_DISK, Icon.ARROWS_OUT_CARDINAL};

    private float railY(int i) {
        return top() + H - 12 - (4 - i) * 26;
    }

    private float slotTall() {
        // Przy wielu profilach wiersze robią się niższe, zamiast wychodzić na przyciski.
        return Math.min(27, (railY(0) - 10 - (top() + TOP + 26)) / Math.max(1, slots().size()));
    }

    private void rail(GuiGraphics g, int mx, int my, float x, float y, int tint) {
        Draw.round(g, x + 1, y + TOP, RAIL, H - TOP - 1, 0, 17, 0x0CFFFFFF, 0x12FFFFFF);
        Draw.text(g, Draw.ui("Profile"), x + 14, y + TOP + 11, 0.92f, Draw.DIM);
        if (undo != null) {
            Component c = Draw.ui("Cofnij");
            boolean over = in(mx, my, x + RAIL - 48, y + TOP + 5, 44, 18);
            Draw.text(g, c, x + RAIL - 12 - Draw.width(c) * 0.92f, y + TOP + 11, 0.92f, over ? 0xFFFFFFFF : Draw.mix(tint, 0xFFFFFFFF, 0.25f));
        }
        float t = slotTall(), sy = y + TOP + 26;
        for (Slot s : slots()) {
            boolean over = in(mx, my, x + 10, sy, RAIL - 18, t - 4);
            float on = motion.to("pr" + s.name, Vanta.config.profile.equals(s.name)), h = motion.to("prh" + s.name, over);
            Draw.round(g, x + 10, sy, RAIL - 18, t - 4, 8, Draw.mix(Draw.mix(0x0EFFFFFF, 0x24FFFFFF, h), Draw.alpha(tint, 0.42f), on), Draw.mix(Draw.mix(0x08FFFFFF, 0x18FFFFFF, h), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.35f), 0.5f), on));
            float ty = sy + (t - 4) / 2;
            Draw.center(g, Draw.icon(on > 0.5f ? Icon.CHECK : s.icon), x + 24, ty - 4.5f, 0.9f, Draw.mix(Draw.SOFT, 0xFFFFFFFF, on));
            Draw.text(g, Draw.fit(s.name, 94), x + 37, ty - 3.6f, 0.98f, Draw.mix(Draw.SOFT, 0xFFFFFFFF, Math.max(on, h)));
            if (s.own && over) {
                boolean sure = doomed.equals(s.name);
                Draw.center(g, Draw.icon(Icon.TRASH), x + RAIL - 20, ty - 4.5f, 0.9f, sure || mx > x + RAIL - 32 ? 0xFFFF6B6B : Draw.DIM);
            }
            sy += t;
        }
        for (int i = 0; i < 4; i++) {
            float by = railY(i), h = motion.to("sd" + i, in(mx, my, x + 10, by, RAIL - 18, 22));
            boolean main = i == 3;
            if (main) {
                Draw.round(g, x + 10, by, RAIL - 18, 22, 8, Draw.mix(tint, 0xFFFFFFFF, 0.16f + 0.14f * h), Draw.mix(tint, Draw.DARK, 0.12f - 0.1f * h));
            } else {
                Draw.glass(g, x + 10, by, RAIL - 18, 22, 8, h);
            }
            if (i == 2 && naming != null) {
                Draw.text(g, naming.isEmpty() ? Draw.ui("Nazwa, potem Enter") : Draw.wide(naming), x + 18, by + 7.4f, 0.95f, naming.isEmpty() ? Draw.DIM : Draw.TEXT);
                if (System.currentTimeMillis() / 500 % 2 == 0) {
                    Draw.round(g, x + 19 + Draw.width(Draw.wide(naming)) * 0.95f, by + 5.5f, 1, 11, 0, tint);
                }
                continue;
            }
            Component c = Draw.ui(SIDE_NAMES[i]);
            float all = Draw.width(c) * 0.96f + 16, cx = x + 10 + (RAIL - 18) / 2f - all / 2;
            int color = main ? 0xFF14060B : Draw.TEXT;
            Draw.center(g, Draw.icon(SIDE_ICONS[i]), cx + 5, by + 6.5f, 0.92f, color);
            Draw.text(g, c, cx + 16, by + 7.4f, 0.96f, color);
        }
    }

    private boolean clickRail(double mx, double my) {
        float x = left(), y = top();
        if (undo != null && in(mx, my, x + RAIL - 48, y + TOP + 5, 44, 18)) {
            undo.run();
            undo = null;
            say("Przywrócono poprzednie ustawienia");
            return true;
        }
        float t = slotTall(), sy = y + TOP + 26;
        for (Slot s : slots()) {
            if (in(mx, my, x + 10, sy, RAIL - 18, t - 4)) {
                if (s.own && mx > x + RAIL - 32) {
                    if (doomed.equals(s.name)) {
                        Vanta.config.profiles.remove(s.name);
                        Vanta.config.profile = Vanta.config.profile.equals(s.name) ? "" : Vanta.config.profile;
                        Vanta.config.save();
                        doomed = "";
                        say("Usunięto profil");
                    } else {
                        doomed = s.name;
                        say("Kliknij kosz jeszcze raz, żeby usunąć");
                    }
                    return true;
                }
                doomed = "";
                use(s);
                return true;
            }
            sy += t;
        }
        doomed = "";
        for (int i = 0; i < 4; i++) {
            if (in(mx, my, x + 10, railY(i), RAIL - 18, 22)) {
                side(i);
                return true;
            }
        }
        return false;
    }

    private void use(Slot s) {
        if (Vanta.config.profile.equals(s.name)) {
            return;
        }
        if (s.own) {
            undo = Profiles.use(Vanta.config.profiles.get(s.name), s.name);
        } else {
            Config.Profile before = Profiles.snapshot();
            String old = Vanta.config.profile;
            Vanta.config.profile = "";
            Preset.ALL.stream().filter(p -> p.name().equals(s.name)).forEach(Preset::apply);
            Vanta.config.profile = s.name;
            Vanta.config.save();
            undo = () -> Profiles.use(before, old);
        }
        say("Włączony profil: " + s.name);
    }

    private void side(int i) {
        switch (i) {
            case 0 -> {
                Config.Profile p = Profiles.read(minecraft.keyboardHandler.getClipboard());
                if (p == null) {
                    say("Najpierw skopiuj kod profilu Vanty");
                } else {
                    String n = Profiles.save("Od znajomego", p);
                    undo = Profiles.use(p, n);
                    say("Wczytano profil: " + n);
                }
            }
            case 1 -> {
                minecraft.keyboardHandler.setClipboard(Profiles.code());
                say("Skopiowano kod. Wyślij go znajomemu");
            }
            case 2 -> naming = naming == null ? "" : null;
            default -> {
                if (minecraft.player != null) {
                    minecraft.setScreen(new HudEditor());
                } else {
                    say("Najpierw wejdź do świata");
                }
            }
        }
    }

    // Pasek na dole

    private float dockX(int i) {
        return left() + W / 2f - DOCK_NAMES.length * 38 / 2f + i * 38;
    }

    private int docked() {
        return page == OPTIONS ? 6 : page == POINTS ? 3 : tab == Feature.SELF ? 1 : tab == Feature.SPEED ? 4 : 0;
    }

    private void dock(GuiGraphics g, int mx, int my, int tint) {
        float x = dockX(0) - 5, y = top() + H + 12, w = DOCK_NAMES.length * 38 + 10;
        Draw.shadow(g, x, y, w, DOCK, 18, 0xA0000000);
        Draw.glass(g, x, y, w, DOCK, 14, 0);
        for (int i = 0; i < DOCK_NAMES.length; i++) {
            float dx = dockX(i), h = motion.to("dk" + i, in(mx, my, dx, y, 38, DOCK)), on = motion.to("dko" + i, docked() == i);
            Draw.round(g, dx + 4, y + 5, 30, 30, 10, Draw.mix(Draw.alpha(0x2CFFFFFF, h), Draw.mix(tint, 0xFFFFFFFF, 0.14f), on), Draw.mix(Draw.alpha(0x1CFFFFFF, h), Draw.mix(tint, Draw.DARK, 0.14f), on));
            Draw.center(g, Draw.icon(DOCK_ICONS[i]), dx + 19, y + 14 - h * 1.5f, 1.2f, Draw.mix(Draw.mix(Draw.SOFT, 0xFFFFFFFF, h), 0xFF14060B, on));
            if (h > 0.05f) {
                Component c = Draw.ui(DOCK_NAMES[i]);
                float tw = Draw.width(c) * 0.9f + 14;
                Draw.round(g, dx + 19 - tw / 2, y - 15 - 3 * h, tw, 16, 6, Draw.alpha(0xF0181B21, h));
                Draw.center(g, c, dx + 19, y - 10.5f - 3 * h, 0.9f, Draw.alpha(Draw.TEXT, h));
            }
        }
    }

    private boolean clickDock(double mx, double my) {
        for (int i = 0; i < DOCK_NAMES.length; i++) {
            if (in(mx, my, dockX(i), top() + H + 12, 38, DOCK)) {
                switch (i) {
                    case 0 -> tab(ALL);
                    case 1 -> tab(Feature.SELF);
                    case 2 -> minecraft.setScreen(new LyricsEditor(this));
                    case 3 -> page(POINTS);
                    case 4 -> tab(Feature.SPEED);
                    case 5 -> {
                        var dir = new java.io.File(minecraft.gameDirectory, "screenshots");
                        dir.mkdirs();
                        Util.getPlatform().openFile(dir);
                    }
                    default -> page(OPTIONS);
                }
                return true;
            }
        }
        return false;
    }

    // Mody

    private float pillWidth(int i) {
        return Draw.width(Draw.ui(CAT_NAMES[i])) * 0.86f + 10.5f;
    }

    private void pills(GuiGraphics g, int mx, int my, int tint) {
        float x = inner(), y = top() + TOP + 9;
        boolean found = !query.isBlank();
        for (int i = 0; i < CATS.length; i++) {
            float w = pillWidth(i);
            boolean on = !found && CATS[i] == tab;
            if (on) {
                barX = barX < 0 ? x : barX + (x - barX) * (1 - (float) Math.exp(-motion.dt * 18));
                barW = barW == 0 ? w : barW + (w - barW) * (1 - (float) Math.exp(-motion.dt * 18));
            }
            Draw.round(g, x, y, w, 18, 7, Draw.mix(0x14FFFFFF, 0x30FFFFFF, motion.to("pl" + i, in(mx, my, x, y, w, 18))));
            x += w + 3;
        }
        if (!found && barX >= 0) {
            Draw.round(g, barX, y, barW, 18, 7, 0xFFFFFFFF, 0xFFE4E8EC);
        }
        x = inner();
        for (int i = 0; i < CATS.length; i++) {
            float w = pillWidth(i);
            Draw.center(g, Draw.ui(CAT_NAMES[i]), x + w / 2, y + 5.8f, 0.86f, !found && CATS[i] == tab ? 0xFF14161B : Draw.SOFT);
            x += w + 3;
        }
        float vx = inner() + wide() - 40;
        for (int i = 0; i < 2; i++) {
            boolean on = list() == (i == 1);
            Draw.round(g, vx + i * 21, y, 19, 18, 6, on ? Draw.alpha(tint, 0.85f) : Draw.mix(0x14FFFFFF, 0x30FFFFFF, motion.to("vw" + i, in(mx, my, vx + i * 21, y, 19, 18))));
            Draw.center(g, Draw.icon(i == 0 ? Icon.GRID_FOUR : Icon.ROWS), vx + i * 21 + 9.5f, y + 4.6f, 0.86f, on ? 0xFF14060B : Draw.SOFT);
        }
    }

    private void mods(GuiGraphics g, int mx, int my, int tint) {
        pills(g, mx, my, tint);
        if (fast()) {
            speed(g, mx, my, tint);
        } else if (player()) {
            playing(g, tint);
        }
        List<Feature> cards = cards();
        float content = list() ? cards.size() * (ROW + 5) : (cards.size() + 2) / 3 * (CARD + GAP);
        scroll(content);
        clip(g, inner() - 6, left() + W - 11);
        // Najpierw wszystkie kształty, potem wszystkie ikony i napisy: karta graficzna dostaje trzy paczki zamiast stu.
        for (int pass = 0; pass < 3; pass++) {
            for (int i = 0; i < cards.size(); i++) {
                // Karty wchodzą jedna po drugiej.
                float late = Mth.clamp((System.currentTimeMillis() - changed - Math.min(i, 14) * 20) / 240f, 0, 1), in = 1 - (1 - late) * (1 - late) * (1 - late);
                float cy = cardY(i) + (1 - in) * 12;
                if (in > 0.01f && cy < bodyBottom() && cy + cardTall() > bodyTop()) {
                    if (list()) {
                        line(g, cards.get(i), cardX(i), cy, mx, my, tint, in, pass);
                    } else {
                        card(g, cards.get(i), cardX(i), cy, mx, my, tint, in, pass);
                    }
                }
            }
        }
        g.disableScissor();
        bar(g, content);
        if (cards.isEmpty()) {
            float cx = inner() + wide() / 2, cy = top() + H / 2f;
            boolean stars = query.isBlank();
            Draw.center(g, Draw.icon(stars ? Icon.STAR : Icon.MAGNIFYING_GLASS), cx, cy - 14, 2, Draw.DIM);
            Draw.center(g, stars ? Draw.ui("Najedź na kartę i kliknij gwiazdkę, a pojawi się tutaj.") : Draw.fit("Nic nie pasuje do „" + query.trim() + "”", 300), cx, cy + 18, 1, Draw.SOFT);
        }
    }

    private float seen(String key, boolean on, int pass, float speed) {
        return pass == 0 ? motion.to(key, on, speed) : motion.get(key, on);
    }

    private boolean inBody(int my) {
        return my >= bodyTop() && my < bodyBottom();
    }

    /** Karta: ikona i nazwa, pasek opcji, a na dole włącznik napełniony napojem. */
    private void card(GuiGraphics g, Feature f, float x, float y, int mx, int my, int tint, float a, int pass) {
        float w = cardWidth(), cx = x + w / 2;
        boolean over = inBody(my) && in(mx, my, x, y, w, CARD), star = Vanta.config.stars.contains(f.id());
        float h = seen("h" + f.id(), over, pass, 14), on = seen("t" + f.id(), Vanta.config.on(f.id()), pass, 8);
        float gear = seen("g" + f.id(), over && in(mx, my, x, y + 56, w, 20), pass, 14), lever = seen("l" + f.id(), over && my >= y + 76, pass, 14);
        if (pass == 0) {
            if (h > 0.02f) {
                Draw.shadow(g, x, y, w, CARD, 9, Draw.alpha(Draw.mix(0xFF000000, tint, 0.3f + 0.5f * on), 0.45f * h * a));
            }
            Draw.glass(g, x, y, w, CARD, 11, h * 0.6f, a);
            // Kolorowa poświata za ikoną włączonej funkcji.
            Draw.round(g, x + 0.5f, y + 0.5f, w - 1, 55.5f, 10.5f, 0, Draw.alpha(tint, 0.05f * a), Draw.alpha(tint, 0.24f * on * a));
            Draw.round(g, x + 0.5f, y + 56, w - 1, 20, 0, Draw.alpha(Draw.mix(0x18FFFFFF, 0x38FFFFFF, gear), a));
            Draw.round(g, x + 0.5f, y + 76, w - 1, CARD - 76.5f, 0, 10.5f, Draw.alpha(Draw.mix(GREY, 0xFF3A3F48, lever), a), Draw.alpha(Draw.mix(0xFF202329, 0xFF30343C, lever), a));
            if (on > 0.02f) {
                int top = Draw.mix(tint, 0xFFFFFFFF, 0.12f + 0.12f * lever), low = Draw.mix(tint, Draw.DARK, 0.2f - 0.1f * lever);
                Draw.round(g, x + 0.5f, y + 76, w - 1, CARD - 76.5f, 0, 10.5f, Draw.alpha(top, on * a), Draw.alpha(low, on * a));
                Shapes.begin(g);
                Shapes.wave(x + 0.5f, x + w - 0.5f, y + 71.5f, y + 76, (float) ((System.currentTimeMillis() % 3600000 / 1000.0 * 13 + Math.abs(f.id().hashCode() % 200)) % 256), 1.6f, Draw.alpha(top, on * a));
            }
            if (Feature.FRESH.contains(f.id())) {
                Draw.round(g, x + 6, y + 6, 27, 12, 4, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.2f), a), Draw.alpha(tint, a));
            }
        } else if (pass == 1) {
            Draw.center(g, Draw.icon(f.icon()), cx, y + 13 - h, 1.75f, Draw.alpha(Draw.mix(0xFFB9C1C9, 0xFFFFFFFF, Math.max(on, h)), a));
            Draw.center(g, Draw.icon(Icon.GEAR_SIX), x + w - 12, y + 61.5f, 0.82f, Draw.alpha(Draw.mix(f.settings().isEmpty() ? 0xFF6B737B : Draw.SOFT, 0xFFFFFFFF, gear), a));
            if (star || h > 0.05f) {
                boolean hot = over && in(mx, my, x + w - 22, y, 22, 20);
                Draw.center(g, Draw.icon(Icon.STAR), x + w - 12, y + 7, 0.85f, Draw.alpha(star ? 0xFFFFD75E : hot ? 0xFFFFFFFF : 0xFF7B848D, star ? a : h * a));
            }
        } else {
            Draw.center(g, Draw.fit(f.name(), w - 12), cx, y + 39, 1, Draw.alpha(Draw.mix(0xFFD3D9DF, 0xFFFFFFFF, on), a));
            Integer key = Vanta.config.keys.get(f.id());
            Draw.text(g, Draw.ui(key == null ? "Opcje" : "Opcje, klawisz " + Hotkeys.name(f.id())), x + 9, y + 62.6f, 0.82f, Draw.alpha(Draw.mix(Draw.SOFT, 0xFFFFFFFF, gear), a));
            Draw.center(g, Draw.ui(on > 0.5f ? "Włączony" : "Wyłączony"), cx, y + 83, 0.94f, Draw.alpha(Draw.mix(0xFF9AA3AC, 0xFF14060B, on), a));
            if (Feature.FRESH.contains(f.id())) {
                Draw.center(g, Draw.ui("Nowe"), x + 19.5f, y + 9, 0.74f, Draw.alpha(0xFF14060B, a));
            }
        }
    }

    /** Ta sama funkcja jako wiersz listy, z opisem. */
    private void line(GuiGraphics g, Feature f, float x, float y, int mx, int my, int tint, float a, int pass) {
        float w = wide();
        boolean over = inBody(my) && in(mx, my, x, y, w, ROW), star = Vanta.config.stars.contains(f.id());
        float h = seen("h" + f.id(), over, pass, 14), on = seen("t" + f.id(), Vanta.config.on(f.id()), pass, 8);
        if (pass == 0) {
            Draw.glass(g, x, y, w, ROW, 10, h * 0.6f, a);
            Draw.round(g, x + 0.5f, y + 0.5f, w - 1, ROW - 1, 9.5f, Draw.alpha(tint, 0.13f * on * a));
            Draw.toggle(g, x + w - 34, y + 10, on);
        } else if (pass == 1) {
            Draw.center(g, Draw.icon(f.icon()), x + 19, y + 11, 1.15f, Draw.alpha(Draw.mix(Draw.SOFT, 0xFFFFFFFF, on), a));
            Draw.center(g, Draw.icon(Icon.GEAR_SIX), x + w - 50, y + 12.5f, 0.92f, Draw.alpha(Draw.mix(Draw.DIM, 0xFFFFFFFF, h), a));
            if (star || h > 0.05f) {
                Draw.center(g, Draw.icon(Icon.STAR), x + w - 70, y + 12.5f, 0.85f, Draw.alpha(star ? 0xFFFFD75E : 0xFF7B848D, star ? a : h * a));
            }
        } else {
            Draw.text(g, Draw.fit(f.name(), 200), x + 37, y + 7.5f, 1, Draw.alpha(Draw.TEXT, a));
            Draw.text(g, Draw.fit(f.hint(), (w - 140) / 0.82f), x + 37, y + 19.5f, 0.82f, Draw.alpha(Draw.DIM, a));
        }
    }

    private static String song() {
        return Music.track() == null ? "Włącz coś na Spotify" : switch (Lyrics.state) {
            case LOADING -> "Szukam tekstu piosenki…";
            case READY -> "Tekst tej piosenki jest gotowy";
            case MISSING -> "Tej piosenki nie ma w bazie tekstów";
            default -> "Gra muzyka";
        };
    }

    /** Duży odtwarzacz: okładka, postęp i śpiewany właśnie wers. */
    private void playing(GuiGraphics g, int tint) {
        float x = inner(), y = top() + HEAD + 2, w = wide(), h = 72;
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

    private static final String[] LEVELS = {"Najwięcej FPS", "Pół na pół", "Najładniej"}, LEVEL_ABOUT = {"Mało szczegółów", "Dobre do gry", "Mocny komputer"};
    private static final String[] LEVEL_ICONS = {Icon.ROCKET_LAUNCH, Icon.GAUGE, Icon.SPARKLE};
    private static Runnable slower;

    private float levelX(int i) {
        return inner() + 162 + i * ((wide() - 162 + GAP) / 3f);
    }

    private float levelWidth() {
        return (wide() - 162 + GAP) / 3f - GAP;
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
            float lx = levelX(i), w = levelWidth(), h = motion.to("lv" + i, in(mx, my, lx, y, w, 56));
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

    private boolean clickMods(double mx, double my, int button) {
        float x = inner(), y = top() + TOP + 9;
        for (int i = 0; i < CATS.length; i++) {
            float w = pillWidth(i);
            if (in(mx, my, x, y, w, 18)) {
                tab(CATS[i]);
                return true;
            }
            x += w + 3;
        }
        float vx = inner() + wide() - 40;
        if (in(mx, my, vx, y, 40, 18)) {
            Vanta.config.rows = mx > vx + 20;
            Vanta.config.save();
            changed = System.currentTimeMillis();
            scroll = scrollTo = 0;
            return true;
        }
        if (fast() && clickSpeed(mx, my)) {
            return true;
        }
        List<Feature> cards = cards();
        for (int i = 0; i < cards.size() && my >= bodyTop() && my < bodyBottom(); i++) {
            Feature f = cards.get(i);
            float cx = cardX(i), cy = cardY(i), w = list() ? wide() : cardWidth();
            if (in(mx, my, cx, cy, w, cardTall())) {
                boolean star = list() ? in(mx, my, cx + w - 80, cy, 20, ROW) : in(mx, my, cx + w - 22, cy, 22, 20);
                boolean gear = button == 1 || (list() ? in(mx, my, cx + w - 60, cy, 20, ROW) : in(mx, my, cx, cy + 56, w, 20));
                if (star && button == 0) {
                    if (!Vanta.config.stars.remove(f.id())) {
                        Vanta.config.stars.add(f.id());
                    }
                    Vanta.config.save();
                } else if (gear && f.id().equals("lyrics")) {
                    minecraft.setScreen(new LyricsEditor(this));
                } else if (gear) {
                    open(f.id());
                } else if (button == 0) {
                    Vanta.config.toggle(f.id());
                }
                return true;
            }
        }
        return false;
    }

    // Ustawienia ogólne

    private static KeyMapping[] keys() {
        return new KeyMapping[] {Vanta.menuKey, Vanta.zoomKey, Vanta.hideKey, Vanta.loreKey, Vanta.pointKey};
    }

    private static final String[] KEY_NAMES = {"Otwiera to menu", "Zoom", "Ukrywa graczy", "Cały opis broni", "Dodaje punkt"};

    private float flavorX(int i) {
        return inner() + 2 + i * 33;
    }

    private void options(GuiGraphics g, int mx, int my, int tint) {
        float x = inner(), y = top() + TOP + 14, half = (wide() - 24) / 2;
        Draw.text(g, Draw.ui("Smak, czyli kolor całego klienta"), x, y, 1.02f, Draw.TEXT);
        for (int i = 0; i < Flavor.ALL.length; i++) {
            float cx = flavorX(i) + 14, cy = y + 31;
            boolean over = in(mx, my, flavorX(i), y + 14, 32, 38);
            float s = motion.to("f" + i, Vanta.config.flavor == i), h = motion.to("fh" + i, over), r = 9.5f + h;
            int c = Flavor.of(i);
            Draw.round(g, cx - 13, cy - 13, 26, 26, 13, Draw.alpha(0xFFFFFFFF, s * 0.9f));
            Draw.round(g, cx - 11.8f, cy - 11.8f, 23.6f, 23.6f, 11.8f, Draw.alpha(0xFF101216, s));
            Draw.round(g, cx - r, cy - r, 2 * r, 2 * r, r, Draw.mix(c, 0xFFFFFFFF, 0.25f), Draw.mix(c, Draw.DARK, 0.12f));
            if (i >= Flavor.CUSTOM) {
                Draw.center(g, Draw.icon(i == Flavor.CUSTOM ? Icon.PAINT_BRUSH : Icon.RAINBOW), cx, cy - 5, 0.95f, 0xFF14060B);
            }
        }
        Component name = Draw.ui(Flavor.ALL[Math.floorMod(Vanta.config.flavor, Flavor.ALL.length)].name() + (Vanta.config.flavor == Flavor.CUSTOM ? ", kliknij jeszcze raz, żeby zmienić" : ""));
        Draw.text(g, name, flavorX(Flavor.ALL.length) + 6, y + 27, 0.95f, Draw.SOFT);

        float by = y + 62;
        Draw.text(g, Draw.ui("Menu i elementy ekranu"), x, by, 1.02f, Draw.TEXT);
        rows.place(x + 2, by + 16, half - 8, bodyBottom());
        g.enableScissor((int) x - 4, (int) (by + 15), (int) (x + half + 6), (int) bodyBottom() + 1);
        rows.draw(g, mx, my, 0);
        g.disableScissor();

        float kx = x + half + 24;
        Draw.text(g, Draw.ui("Klawisze"), kx, by, 1.02f, Draw.TEXT);
        for (int i = 0; i < KEY_NAMES.length; i++) {
            float ky = by + 17 + i * 27;
            boolean wait = rebind == keys()[i];
            Draw.text(g, Draw.ui(KEY_NAMES[i]), kx, ky + 7.5f, 0.98f, Draw.SOFT);
            Draw.glass(g, kx + half - 98, ky, 98, 21, 8, wait ? 1 : motion.to("ky" + i, in(mx, my, kx + half - 98, ky, 98, 21)));
            Draw.center(g, Draw.fit(wait ? "Naciśnij klawisz" : Vanta.keyName(keys()[i]), 96), kx + half - 49, ky + 7, 0.92f, wait ? tint : Draw.TEXT);
        }
        float hy = by + 17 + KEY_NAMES.length * 27 + 10;
        String[] help = {"Prawy klawisz myszy na karcie otwiera opcje.", "Pisz w dowolnym miejscu, żeby szukać.", "Komendy: /vanta, /vtlore, /lyrics"};
        for (int i = 0; i < help.length; i++) {
            Draw.text(g, Draw.ui(help[i]), kx, hy + i * 13, 0.86f, Draw.DIM);
        }
    }

    private boolean clickOptions(double mx, double my) {
        float x = inner(), y = top() + TOP + 14, half = (wide() - 24) / 2, by = y + 62, kx = x + half + 24;
        for (int i = 0; i < Flavor.ALL.length; i++) {
            if (in(mx, my, flavorX(i), y + 14, 32, 38)) {
                boolean again = Vanta.config.flavor == i;
                Vanta.config.flavor = i;
                Vanta.config.save();
                if (i == Flavor.CUSTOM && again) {
                    open("tint");
                }
                return true;
            }
        }
        for (int i = 0; i < KEY_NAMES.length; i++) {
            if (in(mx, my, kx + half - 98, by + 17 + i * 27, 98, 21)) {
                rebind = rebind == keys()[i] ? null : keys()[i];
                return true;
            }
        }
        rebind = null;
        return rows.click(mx, my);
    }

    // Punkty na mapie

    private void places(GuiGraphics g, int mx, int my, int tint) {
        float x = inner(), w = wide();
        if (minecraft.player == null) {
            Draw.center(g, Draw.icon(Icon.MAP_PIN), x + w / 2, top() + H / 2f - 14, 2, Draw.DIM);
            Draw.center(g, Draw.ui("Wejdź do świata, żeby zobaczyć jego punkty."), x + w / 2, top() + H / 2f + 18, 1, Draw.SOFT);
            return;
        }
        List<Config.Point> all = Points.here();
        float y = bodyTop();
        Draw.text(g, Draw.ui(all.isEmpty() ? "Nie masz tu jeszcze punktów" : "Punkty w tym świecie: " + all.size()), x, y + 4, 1.05f, Draw.TEXT);
        float h = motion.to("addp", in(mx, my, x + w - 118, y - 3, 118, 22));
        Draw.round(g, x + w - 118, y - 3, 118, 22, 8, Draw.mix(tint, 0xFFFFFFFF, 0.16f + 0.14f * h), Draw.mix(tint, Draw.DARK, 0.12f));
        Draw.center(g, Draw.icon(Icon.PLUS), x + w - 104, y + 3.5f, 0.85f, 0xFF14060B);
        Draw.text(g, Draw.ui("Dodaj to miejsce"), x + w - 94, y + 4.5f, 0.96f, 0xFF14060B);
        for (int i = 0; i < all.size(); i++) {
            float py = y + 28 + i * 34 - scroll;
            if (py < y + 24 || py > bodyBottom() - 28) {
                continue;
            }
            Config.Point p = all.get(i);
            Draw.glass(g, x, py, w, 29, 9, motion.to("pt" + i, in(mx, my, x, py, w, 29)) * 0.5f);
            Draw.round(g, x + 11, py + 9.5f, 10, 10, 5, p.color);
            Draw.text(g, Draw.fit(p.name, 170), x + 30, py + 11, 1, Draw.TEXT);
            Draw.text(g, Draw.ui(Vanta.config.on("stream") ? "współrzędne ukryte" : p.x + "  " + p.y + "  " + p.z), x + 212, py + 11, 0.95f, Draw.SOFT);
            Component d = Draw.ui(Points.near(p) ? Math.round(Points.distance(p)) + " m" : "inny wymiar");
            Draw.text(g, d, x + w - 34 - Draw.width(d) * 0.95f, py + 11, 0.95f, Draw.SOFT);
            Draw.center(g, Draw.icon(Icon.TRASH), x + w - 16, py + 10, 0.95f, in(mx, my, x + w - 30, py, 30, 29) ? 0xFFFF6B6B : Draw.DIM);
        }
        scroll(28 + all.size() * 34);
    }

    private boolean clickPlaces(double mx, double my) {
        if (minecraft.player == null) {
            return false;
        }
        float x = inner(), w = wide(), y = bodyTop();
        if (in(mx, my, x + w - 118, y - 3, 118, 22)) {
            minecraft.setScreen(new PointScreen());
            return true;
        }
        int i = (int) Math.floor((my - y - 28 + scroll) / 34);
        if (i >= 0 && i < Points.here().size() && my > y + 24 && in(mx, my, x + w - 30, y + 28 + i * 34 - scroll, 30, 29)) {
            Points.here().remove(i);
            Vanta.config.save();
            return true;
        }
        return false;
    }

    // Ustawienia jednej funkcji

    private void detail(GuiGraphics g, int mx, int my) {
        float x = left(), y = top();
        int tint = Vanta.config.tint();
        Draw.shadow(g, x, y, SIDE, TALL, 26, 0xB0000000);
        Draw.round(g, x, y, SIDE, TALL, 18, 0xF20C0D10);
        Draw.glass(g, x, y, SIDE, TALL, 18, 0);
        Draw.glass(g, x + 12, y + 13, 28, 28, 10, motion.to("back", in(mx, my, x + 12, y + 13, 28, 28)));
        Draw.center(g, Draw.icon(Icon.ARROW_LEFT), x + 26, y + 21, 1.05f, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.name(), (SIDE - 100) / 1.15f), x + 49, y + 16, 1.15f, Draw.TEXT);
        Draw.text(g, Draw.fit(detail.hint(), (SIDE - 100) / 0.8f), x + 49, y + 30, 0.8f, Draw.DIM);
        Draw.toggle(g, x + SIDE - 40, y + 20, motion.to("t" + detail.id(), Vanta.config.on(detail.id())));

        rows.place(x + 16, y + 56, SIDE - 36, y + TALL - 44);
        g.enableScissor((int) x + 4, (int) y + 55, (int) (x + SIDE - 4), (int) (y + TALL - 43));
        rows.draw(g, mx, my, 0);
        g.disableScissor();

        float by = y + TALL - 36, half = (SIDE - 38) / 2f;
        Draw.glass(g, x + 16, by, half, 24, 10, binding ? 1 : motion.to("bind", in(mx, my, x + 16, by, half, 24)));
        Draw.center(g, Draw.ui(binding ? "Naciśnij klawisz" : "Klawisz: " + Hotkeys.name(detail.id())), x + 16 + half / 2, by + 8, 0.92f, binding ? tint : Draw.TEXT);
        Draw.glass(g, x + 22 + half, by, half, 24, 10, motion.to("reset", in(mx, my, x + 22 + half, by, half, 24)));
        Draw.center(g, Draw.ui("Domyślne"), x + 22 + half * 1.5f, by + 8, 0.92f, Draw.TEXT);
        if (detail.settings().isEmpty()) {
            Draw.center(g, Draw.ui("Ta funkcja nie ma ustawień."), x + SIDE / 2f, y + 72, 0.95f, Draw.SOFT);
            Draw.center(g, Draw.ui("Możesz przypisać jej klawisz na dole."), x + SIDE / 2f, y + 86, 0.95f, Draw.DIM);
        }
    }

    private boolean clickDetail(double mx, double my) {
        float x = left(), y = top(), half = (SIDE - 38) / 2f;
        if (in(mx, my, x + 12, y + 13, 28, 28)) {
            back();
            return true;
        }
        if (in(mx, my, x + SIDE - 48, y + 13, 42, 28)) {
            Vanta.config.toggle(detail.id());
            return true;
        }
        if (in(mx, my, x + 16, y + TALL - 36, half, 24)) {
            binding = !binding;
            return true;
        }
        binding = false;
        if (in(mx, my, x + 22 + half, y + TALL - 36, half, 24)) {
            Vanta.config.keys.remove(detail.id());
            detail.settings().forEach(Setting::reset);
            Vanta.config.save();
            return true;
        }
        return rows.click(mx, my);
    }

    private void back() {
        Vanta.config.save();
        close();
        if (page == OPTIONS) {
            page(OPTIONS);
        }
        changed = System.currentTimeMillis();
    }

    // Mysz i klawiatura

    @Override
    public boolean mouseClicked(double sx, double sy, int button) {
        double mx = sx / fit(), my = sy / fit();
        if (detail != null) {
            return button == 0 && clickDetail(mx, my) || super.mouseClicked(sx, sy, button);
        }
        float x = left(), y = top();
        if (button == 0) {
            searching = in(mx, my, x + W - 182, y + 11, 136, 24);
            if (searching) {
                if (mx > x + W - 66) {
                    search("");
                }
                return true;
            }
            if (in(mx, my, x + W - 38, y + 11, 24, 24)) {
                onClose();
                return true;
            }
            for (int i = 0; i < PAGES.length; i++) {
                if (in(mx, my, pageX(i), y + 11, 90, 24)) {
                    page(i);
                    return true;
                }
            }
            if (clickRail(mx, my) || clickDock(mx, my)) {
                return true;
            }
        }
        boolean done = switch (page) {
            case OPTIONS -> button == 0 && clickOptions(mx, my);
            case POINTS -> button == 0 && clickPlaces(mx, my);
            default -> clickMods(mx, my, button);
        };
        return done || super.mouseClicked(sx, sy, button);
    }

    @Override
    public boolean mouseDragged(double sx, double sy, int button, double dx, double dy) {
        return rows.drag(sx / fit());
    }

    @Override
    public boolean mouseReleased(double sx, double sy, int button) {
        rows.relmotion.to();
        return super.mouseReleased(sx, sy, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (detail != null || page == OPTIONS) {
            rows.wheel(dy);
        } else {
            scrollTo -= (float) dy * 44;
        }
        return true;
    }

    @Override
    public boolean charTyped(char c, int mods) {
        if (naming != null) {
            naming = c >= ' ' && naming.length() < 18 ? naming + c : naming;
            return true;
        }
        if (rows.chars(c)) {
            return true;
        }
        // Pisanie w dowolnym miejscu listy od razu szuka.
        if (!rows.typing() && detail == null && rebind == null && c >= ' ' && query.length() < 30 && !(c == ' ' && query.isEmpty())) {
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
        if (rebind != null) {
            rebind.setKey(key == GLFW.GLFW_KEY_ESCAPE && rebind != Vanta.menuKey ? InputConstants.UNKNOWN : key == GLFW.GLFW_KEY_ESCAPE ? rebind.getDefaultKey() : InputConstants.getKey(key, scan));
            KeyMapping.resetMapping();
            minecraft.options.save();
            rebind = null;
            return true;
        }
        if (naming != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !naming.isEmpty()) {
                naming = naming.substring(0, naming.length() - 1);
            } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                Vanta.config.profile = Profiles.save(naming, Profiles.snapshot());
                Vanta.config.save();
                say("Zapisano profil: " + Vanta.config.profile);
                naming = null;
            } else if (key == GLFW.GLFW_KEY_ESCAPE) {
                naming = null;
            }
            return true;
        }
        if (rows.key(key, hasControlDown())) {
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
    protected void init() {
        if (page == OPTIONS && detail == null) {
            page(OPTIONS);
        }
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

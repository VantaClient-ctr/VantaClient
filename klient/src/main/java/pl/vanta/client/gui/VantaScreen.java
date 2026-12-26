package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import pl.vanta.client.Flavor;
import pl.vanta.client.Vanta;
import pl.vanta.client.hud.Hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Menu pod prawym Shiftem. */
public final class VantaScreen extends Screen {
    private static final int W = 400, H = 250, CARD = 42, GAP = 8;
    private static final String[] TABS = {"Ekran", "Funkcje", "Wygląd"};

    private record Card(String id, String name, String about) {}

    private final Map<String, Float> anim = new HashMap<>();
    private final long opened = System.currentTimeMillis();
    private int tab;
    private float lens, scroll, scrollTo;

    public VantaScreen() {
        super(Component.literal("Vanta Client"));
    }

    public void tab(int i) {
        tab = i;
        scroll = scrollTo = 0;
    }

    private List<Card> cards() {
        List<Card> out = new ArrayList<>();
        switch (tab) {
            case 0 -> Hud.PARTS.forEach(p -> out.add(new Card(p.id, p.name, p.about)));
            case 1 -> {
                out.add(new Card("zoom", "Zoom", "Trzymaj " + Vanta.zoomKey.getTranslatedKeyMessage().getString() + ", kółkiem zmieniasz zbliżenie"));
                out.add(new Card("crosshair", "Własny celownik", "Krzyżyk w kolorze Twojego smaku"));
            }
            default -> {
                out.add(new Card("hits", "Cząsteczki uderzeń", "Kolorowy pył przy trafieniu"));
                out.add(new Card("trail", "Smuga za graczem", "Widoczna w widoku z tyłu"));
                out.add(new Card("outline", "Kolor obrysu bloku", "Blok, na który patrzysz"));
                out.add(new Card("cape", "Peleryna Vanty", "Widzisz ją tylko Ty"));
                out.add(new Card("loading", "Ekran ładowania", "Logo napełnia się podczas ładowania"));
            }
        }
        return out;
    }

    /** W małym oknie całe menu się zmniejsza, zamiast wychodzić poza ekran. */
    private float fit() {
        return Math.min(1, Math.min((width - 12f) / W, (height - 12f) / H));
    }

    private float left() {
        return (width / fit() - W) / 2f;
    }

    private float top() {
        return (height / fit() - H) / 2f;
    }

    private float cardWidth() {
        return (W - 32 - GAP) / 2f;
    }

    private float bodyTop() {
        return top() + (tab == 2 ? 104 : 50);
    }

    private float cardX(int i) {
        return left() + 16 + (i % 2) * (cardWidth() + GAP);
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

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        if (minecraft.level == null) {
            renderPanorama(g, pt);
        }
        renderBlurredBackground();
        g.fill(0, 0, width, height, 0x80050608);
    }

    @Override
    public void render(GuiGraphics g, int sx, int sy, float pt) {
        super.render(g, sx, sy, pt);
        float k = fit();
        int mx = (int) (sx / k), my = (int) (sy / k);
        float t = Math.min(1, (System.currentTimeMillis() - opened) / 220f);
        float in = 1 - (float) Math.pow(1 - t, 4);
        Draw.push(g);
        Draw.translate(g, 0, (1 - in) * 14);
        Draw.scale(g, k);

        float x = left(), y = top();
        Draw.glass(g, x, y, W, H, 16, 0);
        Draw.image(g, Vanta.id("textures/logo.png"), x + 12, y + 9, 28, 0, 1, 0xFFFFFFFF);
        Draw.text(g, Draw.title("Vanta"), x + 44, y + 18, 1.1f, Draw.TEXT);

        lens += (tab - lens) * 0.25f;
        float tx = x + W - 16 - 3 * 64 - 6;
        Draw.glass(g, tx, y + 11, 3 * 64 + 6, 24, 12, 0);
        Draw.round(g, tx + 3 + lens * 64, y + 14, 64, 18, 9, Draw.alpha(Vanta.config.tint(), 0.9f));
        for (int i = 0; i < 3; i++) {
            float near = Math.max(0, 1 - Math.abs(lens - i));
            Draw.center(g, Draw.ui(TABS[i]), tx + 3 + i * 64 + 32, y + 19, 0.95f, Draw.mix(Draw.SOFT, Draw.DARK, near));
        }
        if (tab == 2) {
            flavors(g, mx, my);
        }

        List<Card> cards = cards();
        float bottom = y + H - 44;
        int rows = (cards.size() + 1) / 2;
        float max = Math.max(0, rows * (CARD + GAP) - GAP - (bottom - bodyTop()));
        scrollTo = Mth.clamp(scrollTo, 0, max);
        scroll += (scrollTo - scroll) * 0.3f;
        g.enableScissor((int) x, (int) bodyTop() - 1, (int) x + W, (int) bottom + 1); // Gra sama uwzględnia skalę.
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            float cx = cardX(i), cy = cardY(i);
            boolean hover = my < bottom && in(mx, my, cx, cy, cardWidth(), CARD);
            Draw.glass(g, cx, cy, cardWidth(), CARD, 11, ease("h" + c.id, hover));
            Draw.text(g, Draw.ui(c.name), cx + 12, cy + 10, 1.05f, Draw.TEXT);
            Draw.text(g, Draw.ui(c.about), cx + 12, cy + 24, 0.72f, Draw.SOFT);
            Draw.toggle(g, cx + cardWidth() - 35, cy + 9, ease("t" + c.id, Vanta.config.on(c.id)));
        }
        g.disableScissor();

        boolean hover = in(mx, my, x + 16, y + H - 36, 110, 24);
        int tint = Vanta.config.tint();
        Draw.round(g, x + 16, y + H - 36, 110, 24, 12, Draw.mix(tint, 0xFFFFFFFF, ease("edit", hover) * 0.25f));
        Draw.center(g, Draw.ui("Ułóż elementy"), x + 71, y + H - 28, 1, Draw.DARK);
        String note = "Klawisze zmienisz w ustawieniach sterowania";
        Draw.text(g, Draw.ui(note), x + W - 16 - Draw.width(Draw.ui(note)) * 0.75f, y + H - 27, 0.75f, Draw.DIM);
        Draw.pop(g);
    }

    private float flavorX(int i) {
        return left() + 16 + i * 74;
    }

    private void flavors(GuiGraphics g, int mx, int my) {
        for (int i = 0; i < Flavor.ALL.length; i++) {
            Flavor f = Flavor.ALL[i];
            float x = flavorX(i), y = top() + 50;
            boolean on = Vanta.config.flavor == i;
            float s = ease("f" + i, on);
            Draw.glass(g, x, y, 68, 44, 11, Math.max(s, ease("fh" + i, in(mx, my, x, y, 68, 44))));
            Draw.round(g, x + 26 - s, y + 7 - s, 16 + 2 * s, 16 + 2 * s, 9, f.tint());
            Draw.center(g, Draw.ui(f.name()), x + 34, y + 30, 0.8f, on ? Draw.TEXT : Draw.SOFT);
        }
    }

    @Override
    public boolean mouseClicked(double sx, double sy, int button) {
        double mx = sx / fit(), my = sy / fit();
        float x = left(), y = top();
        if (button != 0) {
            return super.mouseClicked(sx, sy, button);
        }
        float tx = x + W - 16 - 3 * 64 - 3;
        for (int i = 0; i < 3; i++) {
            if (in(mx, my, tx + i * 64, y + 11, 64, 24)) {
                tab(i);
                return true;
            }
        }
        if (in(mx, my, x + 16, y + H - 36, 110, 24)) {
            minecraft.setScreen(new HudEditor());
            return true;
        }
        for (int i = 0; tab == 2 && i < Flavor.ALL.length; i++) {
            if (in(mx, my, flavorX(i), y + 50, 68, 44)) {
                Vanta.config.flavor = i;
                Vanta.config.save();
                return true;
            }
        }
        List<Card> cards = cards();
        for (int i = 0; i < cards.size() && my >= bodyTop() && my < y + H - 44; i++) {
            if (in(mx, my, cardX(i), cardY(i), cardWidth(), CARD)) {
                Vanta.config.toggle(cards.get(i).id);
                return true;
            }
        }
        return super.mouseClicked(sx, sy, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scrollTo -= (float) dy * 24;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (Vanta.menuKey.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

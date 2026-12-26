package pl.vanta.client.skin;

import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.gui.Icon;
import pl.vanta.client.gui.VantaScreen;
import pl.vanta.client.hud.Hud;

/** Menu główne Vanty. Dziedziczy po zwykłym, dzięki czemu gra i inne mody traktują je tak samo. */
public final class Title extends TitleScreen {
    private static final String DEMO = "Demo_World";
    private final long born = System.currentTimeMillis();

    /** Duży przycisk z ikoną. Pierwszy na liście jest wypełniony napojem. */
    private static final class Big extends AbstractButton {
        private final String icon;
        private final Runnable run;
        private final boolean main;
        private float hover;

        Big(float x, float y, float w, float h, String icon, String name, boolean main, Runnable run) {
            super(Math.round(x), Math.round(y), Math.round(w), Math.round(h), Component.literal(name));
            this.icon = icon;
            this.main = main;
            this.run = run;
        }

        @Override
        public void onPress() {
            run.run();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean on = active && isHoveredOrFocused();
            hover += ((on ? 1 : 0) - hover) * 0.22f;
            float x = getX() + hover * 3, y = getY(), w = width, h = height, r = h * 0.36f, k = h / 26f;
            int tint = Vanta.config.tint();
            if (hover > 0.02f || main) {
                Draw.shadow(g, x, y, w, h, 12 * k, Draw.alpha(tint, 0.18f + 0.3f * hover));
            }
            Draw.glass(g, x, y, w, h, r, hover * 0.7f);
            float level = main ? h * (0.62f + 0.38f * hover) : h * 0.9f * hover;
            if (level > r) {
                Draw.liquid(g, x + 0.5f, y, w - 1, h - 0.5f, r, level, y, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.12f), 0.92f), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.3f), 0.92f));
            }
            int c = active ? 0xFFFFFFFF : Draw.DIM;
            Draw.center(g, Draw.icon(icon), x + 17 * k, y + h / 2 - 6 * k, 1.15f * k, c);
            Draw.text(g, Draw.ui(getMessage().getString()), x + 32 * k, y + h / 2 - 4.6f * k, 1.12f * k, c);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    @Override
    protected void init() {
        float k = unit(), w = 158 * k, h = 26 * k, x = left(), y = height * 0.40f;
        int n = 0;
        boolean demo = minecraft.isDemo();
        float step = 31 * k;
        if (demo) {
            boolean has = has();
            add(x, y + step * n++, w, h, Icon.PLAY, has ? "Graj dalej w demo" : "Zagraj w demo", true, this::demo);
            if (has) {
                add(x, y + step * n++, w, h, Icon.ARROW_COUNTER_CLOCKWISE, "Zacznij demo od nowa", false, this::again);
            }
        } else {
            add(x, y + step * n++, w, h, Icon.PLAY, "Graj solo", true, () -> minecraft.setScreen(new SelectWorldScreen(this)));
            Big servers = add(x, y + step * n++, w, h, Icon.USERS_THREE, "Serwery", false, () -> minecraft.setScreen(new JoinMultiplayerScreen(this)));
            servers.active = minecraft.allowsMultiplayer();
        }
        add(x, y + step * n++, w, h, Icon.SPARKLE, "Ustaw Vantę", false, () -> minecraft.setScreen(new VantaScreen(this)));
        add(x, y + step * n++, w, h, Icon.GEAR_SIX, "Opcje gry", false, () -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)));
        add(x, y + step * n, w, h, Icon.SIGN_OUT, "Wyjdź", false, minecraft::stop);
    }

    private float unit() {
        return Math.min(height / 300f, width / 420f);
    }

    private float left() {
        return Math.max(14, width * 0.09f);
    }

    private Big add(float x, float y, float w, float h, String icon, String name, boolean main, Runnable run) {
        return addRenderableWidget(new Big(x, y, w, h, icon, name, main, run));
    }

    private boolean has() {
        try (var access = minecraft.getLevelSource().createAccess(DEMO)) {
            return access.getSummary() != null;
        } catch (Exception e) {
            return false;
        }
    }

    private void demo() {
        if (has()) {
            minecraft.createWorldOpenFlows().openWorld(DEMO, () -> minecraft.setScreen(this));
        } else {
            minecraft.createWorldOpenFlows().createFreshLevel(DEMO, MinecraftServer.DEMO_SETTINGS, WorldOptions.DEMO_OPTIONS, WorldPresets::createNormalWorldDimensions, this);
        }
    }

    private void again() {
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                try (var access = minecraft.getLevelSource().createAccess(DEMO)) {
                    access.deleteLevel();
                } catch (Exception e) {
                    Vanta.LOG.warn("Nie udało się usunąć świata demo", e);
                }
            }
            minecraft.setScreen(this);
        }, Component.literal("Zacząć demo od nowa?"), Component.literal("Obecny świat demo zostanie usunięty na zawsze."), Component.literal("Usuń i zacznij"), CommonComponents.GUI_CANCEL));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        float[] m = Backdrop.mouse();
        Backdrop.draw(g, m[0], m[1], 1);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g, mx, my, pt);
        float in = 1 - (float) Math.pow(1 - Mth.clamp((System.currentTimeMillis() - born) / 900f, 0, 1), 4), k = unit(), x = left();
        float[] m = Backdrop.mouse();
        float size = Math.min(height * 0.78f, width * 0.5f);
        Backdrop.swaying(g, width * 0.70f + (m[0] - 0.5f) * width * 0.025f, (height - size) / 2 + (m[1] - 0.5f) * height * 0.03f + (1 - in) * height * 0.06f, size, in);

        // Znak ma w pliku margines po bokach, więc wycinamy sam napis.
        float wh = 64 * k, ww = wh * 600 / 256;
        Draw.part(g, Art.plain("art/word"), x - 4 * k, height * 0.40f - 78 * k, ww, wh, 212, 0, 600, 256, 1024, 256, Draw.alpha(0xFFFFFFFF, in));
        Draw.text(g, Draw.ui(minecraft.isDemo() ? "Wersja demo, Minecraft " + version() : "Minecraft " + version()), x + 2 * k, height * 0.40f - 21 * k, 1.05f * k, Draw.alpha(0xFFC9D0D7, in));

        Draw.push(g);
        Draw.translate(g, (1 - in) * -16, 0);
        for (var w : renderables) {
            w.render(g, mx, my, pt);
        }
        Draw.pop(g);

        var song = Hud.part("song");
        if (Vanta.config.on("song") && song.visible(false)) {
            Draw.push(g);
            Draw.translate(g, width - (song.width() + 12) * k, 12 * k);
            Draw.scale(g, k);
            song.draw(g, false);
            Draw.pop(g);
        }
        float s = 0.8f * k;
        Component c = Draw.ui("Copyright Mojang AB. Do not distribute!"), who = Draw.ui("Vanta Client " + VantaScreen.VERSION);
        Draw.text(g, c, width - Draw.width(c) * s - 8 * k, height - 13 * k, s, 0xFF9AA3AB);
        Draw.text(g, who, x + 2 * k, height - 13 * k, s, 0xFF9AA3AB);
    }

    private static String version() {
        return SharedConstants.getCurrentVersion().getName();
    }

    /** Zamienia zwykłe menu główne na menu Vanty. */
    public static Screen swap(Screen s) {
        return s != null && s.getClass() == TitleScreen.class && Vanta.config != null && Vanta.config.on("title") ? new Title() : s;
    }
}

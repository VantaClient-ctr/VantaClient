package pl.vanta.client.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.vanta.client.Config;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.fx.Quality;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.music.Music;
import pl.vanta.client.play.Fight;
import pl.vanta.client.play.Lore;

import java.util.List;
import java.util.function.Function;

final class Parts {
    private Parts() {}

    static String ping(Minecraft mc) {
        var net = mc.getConnection();
        var info = net == null ? null : net.getPlayerInfo(mc.player.getUUID());
        return (info == null ? 0 : info.getLatency()) + " ms";
    }

    static String coords(Minecraft mc) {
        if (Vanta.config.on("stream")) {
            return "Pozycja ukryta";
        }
        String side = switch (mc.player.getDirection()) {
            case NORTH -> "płn.";
            case SOUTH -> "płd.";
            case WEST -> "zach.";
            default -> "wsch.";
        };
        var p = mc.player.blockPosition();
        return p.getX() + "  " + p.getY() + "  " + p.getZ() + "  " + side;
    }

    static int text() {
        return Vanta.config.on("panel") ? Feature.PANEL_TEXT.color() : Draw.TEXT;
    }

    /** Tło elementu w stylu wybranym w menu. */
    static void panel(GuiGraphics g, float x, float y, float w, float h) {
        if (!Vanta.config.on("panel")) {
            Draw.glass(g, x, y, w, h, 6, 0);
            return;
        }
        float r = Feature.PANEL_ROUND.get(), a = Feature.PANEL_ALPHA.get();
        int tint = Vanta.config.tint();
        switch (Feature.PANEL.index()) {
            case 1 -> Draw.round(g, x, y, w, h, r, Draw.alpha(Draw.mix(tint, Draw.DARK, 0.35f), a), Draw.alpha(Draw.mix(tint, Draw.DARK, 0.7f), a));
            case 2 -> {
                Draw.round(g, x, y, w, h, r, Draw.alpha(0xE0101216, a));
                Draw.round(g, x, y + 2, 2, h - 4, 1, Draw.mix(tint, 0xFFFFFFFF, 0.2f), tint);
            }
            case 3 -> { }
            default -> Draw.glass(g, x, y, w, h, r, 0, a);
        }
    }

    private static long joined;
    private static Object joinedTo;

    static String session(Minecraft mc) {
        // Wymiary mają osobne światy, ale połączenie zostaje to samo.
        if (joinedTo != mc.getConnection()) {
            joinedTo = mc.getConnection();
            joined = System.currentTimeMillis();
        }
        long s = (System.currentTimeMillis() - joined) / 1000;
        return s < 3600 ? String.format("%d:%02d", s / 60, s % 60) : String.format("%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60);
    }

    static String stoper(Minecraft mc) {
        long ms = Fight.started == 0 ? 0 : System.currentTimeMillis() - Fight.started;
        return String.format("%d:%02d,%d", ms / 60000, ms / 1000 % 60, ms / 100 % 10);
    }

    static String speed(Minecraft mc) {
        double d = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) * 20;
        return String.format(java.util.Locale.ROOT, "%.1f", d).replace('.', ',') + " bl./s";
    }

    static String biome(Minecraft mc) {
        return mc.level.getBiome(mc.player.blockPosition()).unwrapKey()
            .map(k -> Component.translatable(k.location().toLanguageKey("biome")).getString()).orElse("Nieznany biom");
    }

    static String memory(Minecraft mc) {
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / 1048576 + " / " + r.maxMemory() / 1048576 + " MB";
    }

    /** Mała pigułka u góry ekranu. Rozszerza się, gdy zaczyna grać piosenka. */
    static final class Island extends HudPart {
        private float wide = 60;
        private long at;

        Island() {
            super("island", 0.5f, 0);
        }

        private static String left() {
            String t = java.time.LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
            return Feature.ISLAND_FPS.on() ? t + "   " + Minecraft.getInstance().getFps() + " FPS" : t;
        }

        private static Component song() {
            Music.Track t = Music.track();
            return t == null || !t.playing || !Feature.ISLAND_SONG.on() ? null : Draw.fit(t.title, 110);
        }

        @Override
        public int width() {
            return Math.round(wide);
        }

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            Component left = Draw.ui(left()), song = song();
            float want = Draw.width(left) + 34 + (song == null ? 0 : Draw.width(song) + 36);
            long now = System.nanoTime();
            wide += (want - wide) * (1 - (float) Math.exp(-Math.min(0.1f, (now - at) / 1e9f) * 9));
            at = now;
            int tint = Vanta.config.tint();
            Draw.shadow(g, 0, 0, wide, 22, 8, 0x70000000);
            Draw.round(g, 0, 0, wide, 22, 11, 0xF2121419, 0xF2070809);
            Draw.image(g, Vanta.id("textures/logo.png"), 5, 4, 14, 0, 1, 0xFFFFFFFF);
            Draw.text(g, left, 24, 7.2f, 1, 0xFFFFFFFF);
            float x = 24 + Draw.width(left) + 9, show = song == null ? 0 : Math.clamp(1 - (want - wide) / 40, 0, 1);
            if (show > 0.05f) {
                Draw.round(g, x, 6, 0.5f, 10, 0, Draw.alpha(0x50FFFFFF, show));
                // Słupki tańczą, póki piosenka gra.
                for (int i = 0; i < 4; i++) {
                    float h = 3 + 7 * (float) Math.abs(Math.sin(System.currentTimeMillis() % 100000 / 260.0 * (1 + i * 0.23) + i * 1.7));
                    Draw.round(g, x + 7 + i * 3.2f, 11 - h / 2, 2, h, 1, Draw.alpha(Draw.mix(tint, 0xFFFFFFFF, 0.2f), show));
                }
                Draw.text(g, song, x + 23, 7.2f, 1, Draw.alpha(0xFFFFFFFF, show));
            }
        }
    }

    /** Ostrzeżenie o zbroi albo narzędziu, które zaraz się zepsuje. */
    static final class Worn extends HudPart {
        private static final ItemStack SAMPLE = new ItemStack(Items.DIAMOND_CHESTPLATE);

        Worn() {
            super("worn", 0.5f, 0.72f);
        }

        private static ItemStack item(boolean preview) {
            var p = Minecraft.getInstance().player;
            for (EquipmentSlot s : EquipmentSlot.values()) {
                ItemStack i = p.getItemBySlot(s);
                if (i.isDamageableItem() && left(i) <= Feature.WORN_AT.get()) {
                    return i;
                }
            }
            return preview ? SAMPLE : ItemStack.EMPTY;
        }

        private static float left(ItemStack i) {
            return 100f * (i.getMaxDamage() - i.getDamageValue()) / i.getMaxDamage();
        }

        private static Component label(ItemStack i) {
            return Draw.ui("Zaraz się zepsuje: " + Math.max(0, Math.round(left(i))) + "%");
        }

        @Override
        public boolean visible(boolean preview) {
            return !item(preview).isEmpty();
        }

        @Override
        public int width() {
            return Draw.width(label(item(true))) + 34;
        }

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            ItemStack i = item(true);
            float beat = 0.5f + 0.5f * (float) Math.sin(System.currentTimeMillis() % 100000 / 220.0);
            Draw.shadow(g, 0, 0, width(), 22, 8, Draw.alpha(0xFFFF3B3B, 0.25f + 0.3f * beat));
            Draw.round(g, 0, 0, width(), 22, 8, 0xF0401318, 0xF0240A0D);
            g.renderItem(i, 5, 3);
            Draw.text(g, label(i), 26, 7.2f, 1, 0xFFFFC9C9);
        }
    }

    /** Pasek z kierunkami świata. */
    static final class Compass extends HudPart {
        private static final String[] MARKS = {"PŁD.", "", "ZACH.", "", "PŁN.", "", "WSCH.", ""};

        Compass() {
            super("compass", 0.5f, 0);
        }

        /** Gdy wyspa jest włączona, kompas zjeżdża pod nią. */
        @Override
        public Config.Place place() {
            if (!Vanta.config.on("island") || Vanta.config.places.containsKey(id)) {
                return super.place();
            }
            float h = Minecraft.getInstance().getWindow().getGuiScaledHeight() - 2f * Hud.MARGIN - height();
            return new Config.Place(0.5f, 27 / Math.max(1, h));
        }

        @Override
        public int width() {
            return 160;
        }

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, 160, 22);
            float yaw = Minecraft.getInstance().gameRenderer.getMainCamera().getYRot();
            for (int i = 0; i < 24; i++) {
                float off = net.minecraft.util.Mth.wrapDegrees(i * 15 - yaw), x = 80 + off * 0.88f;
                float a = Math.min(1, (90 - Math.abs(off)) / 28f);
                if (a <= 0.03f) {
                    continue;
                }
                if (i % 6 == 0) {
                    Component c = Draw.ui(MARKS[i / 3]);
                    Draw.center(g, c, x, 6.5f, 0.95f, Draw.alpha(i == 12 ? Draw.mix(Vanta.config.tint(), 0xFFFFFFFF, 0.2f) : text(), a));
                } else {
                    float h = i % 3 == 0 ? 7 : 4;
                    Draw.round(g, x - 0.5f, 11 - h / 2, 1, h, 0, Draw.alpha(0xFFA9B2BA, a));
                }
            }
            Draw.round(g, 79, 0, 2, 4, 1, Vanta.config.tint());
        }
    }

    /** Ostatnie klatki jako słupki. Wysoki słupek to długa klatka, czyli ścięcie. */
    static final class Graph extends HudPart {
        private static final int N = 80;

        Graph() {
            super("graph", 0.5f, 0.14f);
        }

        @Override
        public int width() {
            return N + 12;
        }

        @Override
        public int height() {
            return 34;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), 34);
            for (int i = 0; i < N; i++) {
                float v = Quality.time(N - 1 - i), h = Math.clamp(v / 50 * 24, 1, 24);
                int c = v < 17.5f ? 0xFF5CF27A : v < 34 ? 0xFFFFC45C : 0xFFFF5C5C;
                Draw.round(g, 6 + i, 29 - h, 1, h, 0, c);
            }
        }
    }

    static final class Held extends HudPart {
        private static final ItemStack SAMPLE = new ItemStack(Items.DIAMOND_SWORD);

        Held() {
            super("held", 0.72f, 1);
        }

        private static ItemStack item(boolean preview) {
            ItemStack s = Minecraft.getInstance().player.getMainHandItem();
            return s.isEmpty() && preview ? SAMPLE : s;
        }

        @Override
        public boolean visible(boolean preview) {
            return !item(preview).isEmpty();
        }

        private static String label() {
            ItemStack s = item(true);
            return s.isDamageableItem() ? s.getMaxDamage() - s.getDamageValue() + " / " + s.getMaxDamage() : "x" + count(s.getItem());
        }

        @Override
        public int width() {
            return Draw.width(Draw.ui(label())) + 32;
        }

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), 22);
            g.renderItem(item(true), 4, 3);
            Draw.text(g, Draw.ui(label()), 25, 7, 1, text());
        }
    }

    private static int count(net.minecraft.world.item.Item item) {
        return Minecraft.getInstance().player.getInventory().countItem(item);
    }

    /** Rzeczy, których ubywa w walce. */
    static final class Stock extends HudPart {
        private static final net.minecraft.world.item.Item[] ITEMS = {Items.TOTEM_OF_UNDYING, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW};

        Stock() {
            super("stock", 0.28f, 1);
        }

        private List<net.minecraft.world.item.Item> list(boolean preview) {
            return java.util.Arrays.stream(ITEMS).filter(i -> preview || count(i) > 0).toList();
        }

        @Override
        public boolean visible(boolean preview) {
            return !list(preview).isEmpty();
        }

        @Override
        public int width() {
            return Math.max(1, list(false).isEmpty() ? ITEMS.length : list(false).size()) * 34 + 6;
        }

        @Override
        public int height() {
            return 22;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), 22);
            int x = 4;
            for (var i : list(list(false).isEmpty())) {
                g.renderItem(new ItemStack(i), x, 3);
                Draw.text(g, Draw.ui(String.valueOf(count(i))), x + 18, 7, 1, text());
                x += 34;
            }
        }
    }

    /** Pojedyncza linia tekstu na szklanej płytce. */
    static final class Info extends HudPart {
        private final Function<Minecraft, String> source;

        Info(String id, Function<Minecraft, String> value) {
            super(id, 0, 0);
            this.source = value;
        }

        /** Linie bez własnego miejsca układają się jedna pod drugą, bez dziur po wyłączonych. */
        @Override
        public Config.Place place() {
            if (Vanta.config.places.containsKey(id)) {
                return super.place();
            }
            int slot = 0;
            for (HudPart p : Hud.PARTS) {
                if (p == this) {
                    break;
                }
                if (p instanceof Info && Vanta.config.on(p.id) && !Vanta.config.places.containsKey(p.id)) {
                    slot++;
                }
            }
            var win = Minecraft.getInstance().getWindow();
            float w = win.getGuiScaledWidth() - 2f * Hud.MARGIN - width(), h = win.getGuiScaledHeight() - 2f * Hud.MARGIN - height();
            int rows = Math.max(3, (int) ((h - 88) / 20));
            return new Config.Place(Math.clamp(slot / rows * 92 / Math.max(1, w), 0, 1), Math.clamp(slot % rows * 20 / Math.max(1, h), 0, 1));
        }

        private Component value() {
            return Draw.ui(source.apply(Minecraft.getInstance()));
        }

        @Override
        public int width() {
            return Draw.width(value()) + 14;
        }

        @Override
        public int height() {
            return 17;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), height());
            Draw.text(g, value(), 7, 4, 1, Parts.text());
        }
    }

    static final class Keys extends HudPart {
        private static final int S = 22, GAP = 2;
        private final float[] glow = new float[7];

        Keys() {
            super("keys", 0, 1);
        }

        @Override
        public int width() {
            return 3 * S + 2 * GAP;
        }

        @Override
        public int height() {
            return 2 * S + GAP + (Feature.KEYS_MOUSE.on() ? S + GAP : 0) + (Feature.KEYS_SPACE.on() ? 12 + GAP : 0);
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            var o = Minecraft.getInstance().options;
            int step = S + GAP, half = (width() - GAP) / 2;
            key(g, 0, o.keyUp, step, 0, S, S, null);
            key(g, 1, o.keyLeft, 0, step, S, S, null);
            key(g, 2, o.keyDown, step, step, S, S, null);
            key(g, 3, o.keyRight, 2 * step, step, S, S, null);
            int y = 2 * step;
            if (Feature.KEYS_MOUSE.on()) {
                key(g, 4, o.keyAttack, 0, y, half, S, "LMB " + Clicks.count(0));
                key(g, 5, o.keyUse, half + GAP, y, half, S, "RMB " + Clicks.count(1));
                y += step;
            }
            if (Feature.KEYS_SPACE.on()) {
                key(g, 6, o.keyJump, 0, y, width(), 12, "");
            }
        }

        private void key(GuiGraphics g, int i, KeyMapping k, int x, int y, int w, int h, String label) {
            glow[i] += ((k.isDown() ? 1 : 0) - glow[i]) * 0.3f;
            panel(g, x, y, w, h);
            Draw.round(g, x, y, w, h, Vanta.config.on("panel") ? Feature.PANEL_ROUND.get() : 6, Draw.alpha(Feature.KEYS_COLOR.color(i * 0.08f), glow[i]));
            int color = Draw.mix(text(), Draw.DARK, glow[i]);
            if (label == null) {
                Draw.center(g, Draw.ui(k.getTranslatedKeyMessage().getString().toUpperCase()), x + w / 2f, y + 6.5f, 1, color);
            } else if (label.isEmpty()) {
                Draw.round(g, x + w / 2f - 12, y + 5, 24, 2, 1, color);
            } else {
                Draw.center(g, Draw.ui(label), x + w / 2f, y + 8, 0.75f, color);
            }
        }
    }

    static final class Armor extends HudPart {
        private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        private static final List<ItemStack> SAMPLE = List.of(new ItemStack(Items.DIAMOND_HELMET),
            new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS));

        Armor() {
            super("armor", 1, 1);
        }

        private List<ItemStack> items() {
            var p = Minecraft.getInstance().player;
            return java.util.Arrays.stream(SLOTS).map(p::getItemBySlot).filter(s -> !s.isEmpty()).toList();
        }

        @Override
        public boolean visible(boolean preview) {
            return preview || !items().isEmpty();
        }

        @Override
        public int width() {
            return 54;
        }

        @Override
        public int height() {
            int n = items().size();
            return (n == 0 ? 4 : n) * 18 + 4;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            List<ItemStack> list = items().isEmpty() ? SAMPLE : items();
            panel(g, 0, 0, width(), height());
            int y = 3;
            for (ItemStack s : list) {
                g.renderItem(s, 4, y);
                if (s.isDamageableItem()) {
                    float left = 1 - s.getDamageValue() / (float) s.getMaxDamage();
                    int c = left > 0.5f ? text() : left > 0.2f ? 0xFFFFC45C : 0xFFFF6B6B;
                    Draw.text(g, Draw.ui(Math.round(left * 100) + "%"), 24, y + 4, 0.9f, c);
                }
                y += 18;
            }
        }
    }

    static final class Effects extends HudPart {
        Effects() {
            super("effects", 1, 0.35f);
        }

        private List<MobEffectInstance> list() {
            return Minecraft.getInstance().player.getActiveEffects().stream().sorted().toList();
        }

        @Override
        public boolean visible(boolean preview) {
            return preview || !list().isEmpty();
        }

        @Override
        public int width() {
            int w = 60;
            for (MobEffectInstance e : list()) {
                w = Math.max(w, Math.round(Draw.width(name(e)) * 0.85f) + 32);
            }
            return w;
        }

        @Override
        public int height() {
            return Math.max(1, list().size()) * 23 + 3;
        }

        private static Component name(MobEffectInstance e) {
            String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
            return Draw.ui(e.getEffect().value().getDisplayName().getString() + level);
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), height());
            var mc = Minecraft.getInstance();
            if (list().isEmpty()) {
                Draw.text(g, Draw.ui("Mikstury"), 8, 9, 0.85f, Draw.SOFT);
                return;
            }
            int y = 3;
            for (MobEffectInstance e : list()) {
                g.blitSprite(RenderType::guiTextured, mc.getMobEffectTextures().get(e.getEffect()), 4, y + 1, 18, 18);
                Draw.text(g, name(e), 26, y + 2, 0.85f, text());
                float rate = mc.level.tickRateManager().tickrate();
                Draw.text(g, Draw.ui(MobEffectUtil.formatDuration(e, 1, rate).getString()), 26, y + 11, 0.8f, Draw.SOFT);
                y += 23;
            }
        }
    }

    /** Okładka, tytuł, wykonawca i pasek postępu. */
    static final class Song extends HudPart {
        Song() {
            super("song", 1, 0);
        }

        @Override
        public boolean visible(boolean preview) {
            return preview || Music.track() != null;
        }

        @Override
        public int width() {
            return 150;
        }

        @Override
        public int height() {
            return 40;
        }

        private static String clock(long ms) {
            return ms / 60000 + ":" + String.format("%02d", ms / 1000 % 60);
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            Music.Track t = Music.track();
            int tint = Vanta.config.tint();
            panel(g, 0, 0, 150, 40);
            if (t != null && Music.hasCover()) {
                Draw.picture(g, Music.COVER, 5, 5, 30, 128, 0, 1, 0xFFFFFFFF);
            } else {
                Draw.round(g, 5, 5, 30, 30, 6, Draw.mix(tint, 0xFFFFFFFF, 0.15f), Draw.mix(tint, Draw.DARK, 0.45f));
                Draw.center(g, Draw.icon("\uE340"), 20, 13, 1.2f, Draw.DARK);
            }
            Draw.text(g, Draw.fit(t == null ? "Tytuł piosenki" : t.title, 104), 41, 7, 1, text());
            Draw.text(g, Draw.fit(t == null ? "Wykonawca" : t.artist, 100 / 0.8f), 41, 18, 0.8f, Draw.SOFT);
            long now = t == null ? 62000 : Music.position(), all = t == null ? 184000 : t.duration;
            Draw.round(g, 41, 30, 78, 3, 1.5f, 0x30FFFFFF);
            Draw.round(g, 41, 30, all > 0 ? 78 * Math.min(1, now / (float) all) : 0, 3, 1.5f, tint);
            if (t != null && !t.playing) {
                Draw.text(g, Draw.icon("\uE39E"), 128, 27, 0.7f, Draw.SOFT);
            } else {
                Draw.text(g, Draw.ui(clock(now)), 124, 28, 0.75f, Draw.SOFT);
            }
        }
    }

    /** Statystyka z przedmiotu gracza, na którego patrzysz. */
    static final class LoreText extends HudPart {
        private static final List<Component> SAMPLE = List.of(Component.literal("Dodatkowe obrażenia: +12").withColor(0xFFFF7B6B));

        LoreText() {
            super("lore", 0.5f, 0.62f);
        }

        private List<Component> lines(boolean preview) {
            return Lore.lines.isEmpty() && preview ? SAMPLE : Lore.lines;
        }

        @Override
        public boolean visible(boolean preview) {
            return !lines(preview).isEmpty();
        }

        @Override
        public int width() {
            int w = 0;
            for (Component c : lines(true)) {
                w = Math.max(w, Draw.width(c));
            }
            return w + 16;
        }

        @Override
        public int height() {
            return lines(true).size() * 10 + 10;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            panel(g, 0, 0, width(), height());
            int y = 6;
            for (Component c : lines(true)) {
                Draw.center(g, c, width() / 2f, y, 1, text());
                y += 10;
            }
        }
    }
}

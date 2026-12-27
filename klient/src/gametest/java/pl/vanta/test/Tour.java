package pl.vanta.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import com.mojang.authlib.GameProfile;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.HudEditor;
import pl.vanta.client.gui.VantaScreen;
import pl.vanta.client.music.Lyrics;
import pl.vanta.client.music.Music;

import java.util.List;
import java.util.UUID;

/** Przechodzi przez klienta i robi zrzuty ekranu. */
@SuppressWarnings("UnstableApiUsage")
public class Tour implements FabricClientGameTest {
    private static Music.Track song() {
        Music.Track s = new Music.Track();
        s.title = "Szklanka światła";
        s.artist = "Próbny zespół";
        s.playing = true;
        s.duration = 60000;
        s.at = System.currentTimeMillis();
        return s;
    }

    private static java.util.Map<String, Boolean> clean(java.util.Map<String, Boolean> m) {
        var out = new java.util.HashMap<>(m);
        out.keySet().removeIf(k -> Feature.ALL.stream().noneMatch(f -> f.id().equals(k)));
        return out;
    }

    private static void big(ClientGameTestContext t, String name) {
        t.takeScreenshot(name);
    }

    private static void measure(ClientGameTestContext t, String name) {
        t.waitTicks(15);
        t.runOnClient(mc -> pl.vanta.client.Perf.reset());
        t.waitTicks(40);
        t.runOnClient(mc -> Vanta.LOG.info("POMIAR {}: fps={}{}", name, mc.getFps(), pl.vanta.client.Perf.report()));
    }

    /** Te same sceny za każdym razem, żeby dało się porównać wersje. */
    private static void perf(ClientGameTestContext t) {
        t.runOnClient(mc -> {
            mc.options.guiScale().set(4);
            mc.resizeDisplay();
            Vanta.config.flavor = 0;
            Vanta.config.numbers.clear();
            Feature.ALL.forEach(f -> Vanta.config.features.put(f.id(), false));
            mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            Music.set(song());
        });
        t.waitTicks(20);
        t.waitFor(mc -> Lyrics.state != Lyrics.State.LOADING, 400);
        t.runOnClient(mc -> {
            Lyrics.lines = Lyrics.parse("[00:01]To jest próbny wers napisany do testu\n[00:02]A to drugi wers, trochę dłuższy, żeby sprawdzić łamanie linii w świecie gry\n[09:40]", 600000);
            Lyrics.state = Lyrics.State.READY;
            Music.track().duration = 600000;
        });
        measure(t, "wylaczone");
        t.runOnClient(mc -> {
            Vanta.config.features.clear();
            Vanta.config.features.put("lyrics", false);
        });
        measure(t, "ekran-wprost");
        t.runOnClient(mc -> {
            Vanta.config.features.put("song", false);
            Vanta.config.features.put("lyrics", true);
        });
        measure(t, "tekst");
        t.runOnClient(mc -> Vanta.config.features.clear());
        measure(t, "domyslne");
        t.runOnClient(mc -> Feature.ALL.forEach(f -> Vanta.config.features.put(f.id(), !f.id().equals("hide") && !f.id().equals("blur"))));
        measure(t, "wszystko");
        t.runOnClient(mc -> Vanta.config.features.clear());
        t.setScreen(() -> new VantaScreen(null));
        measure(t, "menu");
        t.setScreen(() -> null);
        t.runOnClient(mc -> {
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            Lyrics.lines = List.of();
        });
    }

    @Override
    public void runTest(ClientGameTestContext t) {
        t.runOnClient(mc -> {
            mc.options.guiScale().set(3);
            mc.getWindow().setWindowed(1600, 900);
            mc.options.particles().set(net.minecraft.server.level.ParticleStatus.ALL);
        });
        if (Boolean.getBoolean("vanta.tylkoPomiar")) {
            try (var world = t.worldBuilder().create()) {
                world.getClientWorld().waitForChunksRender();
                t.waitTicks(60);
                perf(t);
            }
            return;
        }
        t.waitTicks(30);
        big(t, "0-menu-glowne");
        t.setScreen(() -> new net.minecraft.client.gui.screens.options.OptionsScreen(null, net.minecraft.client.Minecraft.getInstance().options));
        t.waitTicks(10);
        t.takeScreenshot("0-opcje");
        t.setScreen(() -> new net.minecraft.client.gui.screens.options.VideoSettingsScreen(null, net.minecraft.client.Minecraft.getInstance(), net.minecraft.client.Minecraft.getInstance().options));
        t.waitTicks(10);
        t.takeScreenshot("0-grafika");
        t.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
        t.waitTicks(5);
        try (var world = t.worldBuilder().create()) {
            world.getClientWorld().waitForChunksRender();
            t.runOnClient(mc -> {
                var p = mc.player;
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
                p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
                p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 4000, 0));
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1));
                Vanta.config.features.put("crosshair", true);
                Vanta.config.features.put("trail", true);
            });
            world.getServer().runCommand("execute at @p run setblock ~ ~ ~3 minecraft:gold_block");
            world.getServer().runCommand("execute at @p run setblock ~3 ~ ~8 minecraft:oak_log");
            world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 25");
            t.waitTicks(20);
            t.takeScreenshot("1-hud");
            t.getInput().pressKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
            t.waitForScreen(VantaScreen.class);
            t.waitTicks(15);
            big(t, "2-menu-hud");
            for (int i = 1; i < Feature.TABS.length; i++) {
                int n = i;
                t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(n));
                t.waitTicks(16);
                big(t, "3-menu-" + i);
            }
            t.runOnClient(mc -> ((VantaScreen) mc.screen).search("snieg"));
            t.waitTicks(12);
            t.takeScreenshot("3-szukanie");
            t.runOnClient(mc -> ((VantaScreen) mc.screen).search("kolor"));
            t.waitTicks(12);
            t.takeScreenshot("3-szukanie-2");
            t.runOnClient(mc -> {
                Vanta.config.stars.add("wings");
                Vanta.config.profiles.put("Mój profil", pl.vanta.client.Profiles.snapshot());
                ((VantaScreen) mc.screen).tab(-1);
                Vanta.config.toggle("clock");
                if (!pl.vanta.client.Profiles.snapshot().features.get("clock")) {
                    throw new AssertionError("Profil nie pamięta zmiany");
                }
                Vanta.config.toggle("clock");
            });
            t.waitTicks(16);
            big(t, "3-wszystko");
            t.runOnClient(mc -> Vanta.config.rows = true);
            t.waitTicks(6);
            big(t, "3-lista");
            t.runOnClient(mc -> {
                Vanta.config.rows = false;
                ((VantaScreen) mc.screen).page(1);
            });
            t.waitTicks(10);
            big(t, "3-ustawienia");
            t.runOnClient(mc -> ((VantaScreen) mc.screen).page(2));
            t.waitTicks(8);
            big(t, "3-punkty");
            t.runOnClient(mc -> {
                String code = pl.vanta.client.Profiles.code();
                var back = pl.vanta.client.Profiles.read(code);
                if (back == null || !back.features.equals(clean(Vanta.config.features)) || pl.vanta.client.Profiles.read("VANTA1.abc") != null || pl.vanta.client.Profiles.read(null) != null) {
                    throw new AssertionError("Kod profilu nie wrócił taki sam: " + code);
                }
                pl.vanta.client.Profiles.use(back, "Test").run();
                mc.setScreen(new pl.vanta.client.gui.LyricsEditor(null));
            });
            for (int i = 0; i < 5; i++) {
                int n = i;
                t.runOnClient(mc -> {
                    ((pl.vanta.client.gui.LyricsEditor) mc.screen).tab(n);
                    Feature.L_COLOR.set(n == 0 ? 7 : 0);
                    Feature.L_ONE.set(n == 0 ? pl.vanta.client.Setting.CUSTOM : 1);
                    if (n > 0 && n < 4) {
                        pl.vanta.client.gui.LyricsEditor.look(new java.util.ArrayList<>(pl.vanta.client.gui.LyricsEditor.LOOKS.keySet()).get(n - 1));
                    }
                });
                t.waitTicks(24);
                big(t, "4-tekst-" + i);
            }
            t.runOnClient(mc -> {
                Vanta.config.profiles.clear();
                Vanta.config.profile = "";
                Vanta.config.numbers.keySet().removeIf(k -> k.startsWith("lyrics."));
                mc.setScreen(new VantaScreen(null));
            });
            t.runOnClient(mc -> {
                for (String f : new String[] {"wings", "halo", "orbit", "feet", "compass", "island", "tps", "food", "xp", "online", "stoper", "graph", "held", "stock", "clock", "session", "speed", "biome", "day", "server", "memory", "combo", "reach"}) {
                    Vanta.config.features.put(f, true);
                }
            });
            for (String f : new String[] {"wings", "halo", "sky"}) {
                t.runOnClient(mc -> ((VantaScreen) mc.screen).open(f));
                t.waitTicks(14);
                big(t, "4-edytor-" + f);
            }
            t.runOnClient(mc -> ((VantaScreen) mc.screen).open("lyrics"));
            t.waitTicks(20);
            t.takeScreenshot("4-edytor-tekstu");
            t.runOnClient(mc -> ((VantaScreen) mc.screen).open("crosshair"));
            t.waitTicks(12);
            t.takeScreenshot("4-edytor-celownika");
            t.runOnClient(mc -> Music.set(song()));
            t.setScreen(HudEditor::new);
            t.waitTicks(10);
            t.takeScreenshot("5-edytor");
            t.setScreen(() -> null);
            t.waitTicks(5);
            big(t, "5b-hud-pelny");
            t.runOnClient(mc -> {
                for (String f : new String[] {"compass", "island", "tps", "food", "xp", "online", "stoper", "graph", "held", "stock", "clock", "session", "speed", "biome", "day", "server", "memory", "combo", "reach", "wings", "halo", "orbit"}) {
                    Vanta.config.features.put(f, false);
                }
                Vanta.config.features.put("hat", true);
                Vanta.config.features.put("time", true);
                Vanta.config.features.put("sky", true);
                Vanta.config.features.put("air", true);
                Feature.AIR_KIND.set(1);
                Feature.AIR_COLOR.set(9);
                Feature.TIME.set(18);
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            });
            t.getInput().holdKey(GLFW.GLFW_KEY_D);
            t.waitTicks(25);
            t.takeScreenshot("6-peleryna");
            t.getInput().releaseKey(GLFW.GLFW_KEY_D);
            t.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 20");
            world.getServer().runCommand("execute at @p run summon cow ~ ~ ~2.2 {NoAI:1b}");
            t.waitTicks(15);
            t.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            t.waitTicks(2);
            t.takeScreenshot("6b-uderzenie");
            t.runOnClient(mc -> {
                Vanta.config.flavor = 1;
                Vanta.config.features.put("air", false);
                Vanta.config.features.put("weather", true);
                Vanta.config.features.put("time", false);
                Vanta.config.features.put("sky", false);
                Vanta.config.features.put("blur", true);
                Vanta.config.features.put("bright", true);
                Vanta.config.features.put("arm", true);
                Feature.WEATHER.set(2);
                mc.player.getInventory().setItem(3, new ItemStack(Items.DIAMOND_SWORD));
                mc.player.getInventory().selected = 3;
            });
            t.waitTicks(25);
            t.takeScreenshot("6c-snieg-lod");
            t.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
            t.waitTicks(12);
            t.takeScreenshot("6d-pauza");
            t.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            t.waitTicks(5);
            t.runOnClient(mc -> mc.gameRenderer.getMainCamera());
            t.getInput().setCursorPos(640, 520);
            t.waitTicks(5);
            big(t, "6e-ekwipunek");
            world.getServer().runCommand("item replace entity @p container.0 with minecraft:shulker_box[container=[{slot:0,item:{id:diamond,count:12}},{slot:4,item:{id:golden_apple,count:5}},{slot:13,item:{id:ender_pearl,count:16}}]]");
            t.waitTicks(4);
            t.getInput().setCursorPos(656, 584);
            t.waitTicks(4);
            t.takeScreenshot("6e-shulker");
            t.setScreen(() -> null);
            t.runOnClient(mc -> {
                for (String f : new String[] {"titles", "boxes", "tnt", "chunks", "pack", "island", "compass"}) {
                    Vanta.config.features.put(f, true);
                }
            });
            world.getServer().runCommand("title @a times 5 40 5");
            world.getServer().runCommand("title @a title \"Duży napis\"");
            world.getServer().runCommand("execute at @p run summon tnt ^2 ^ ^7 {fuse:100}");
            world.getServer().runCommand("item replace entity @p armor.head with minecraft:diamond_helmet[damage=345]");
            t.waitTicks(18);
            big(t, "6f-dodatki");
            t.waitTicks(100);
            world.getServer().runCommand("item replace entity @p armor.head with minecraft:diamond_helmet");
            t.runOnClient(mc -> {
                for (String f : new String[] {"titles", "boxes", "tnt", "chunks", "pack", "island", "compass"}) {
                    Vanta.config.features.put(f, false);
                }
            });
            t.runOnClient(mc -> {
                Vanta.config.flavor = 0;
                Vanta.config.features.put("weather", false);
                Vanta.config.features.put("bright", false);
            });
            t.runOnClient(mc -> {
                Lyrics.lines = Lyrics.parse("[00:01]To jest próbny wers napisany do testu\n[00:20]A to drugi wers, trochę dłuższy, żeby sprawdzić łamanie linii w świecie gry\n[00:40]", 60000);
                Lyrics.state = Lyrics.State.READY;
                mc.player.setXRot(0);
            });
            for (int style = 0; style < 3; style++) {
                int n = style;
                t.runOnClient(mc -> {
                    Feature.L_STYLE.set(n);
                    Feature.L_FONT.set(n * 2 + (n == 2 ? 0 : 1));
                    Feature.L_COLOR.set(n);
                    Music.track().at = System.currentTimeMillis() - (n == 1 ? 21500 : 23500);
                    Music.track().position = 0;
                });
                t.waitTicks(15);
                t.takeScreenshot("9-tekst-" + style);
            }
            // Inny gracz z mieczem, którego opis zawiera szukaną statystykę.
            t.runOnClient(mc -> {
                Lyrics.lines = List.of();
                var other = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "Przeciwnik"));
                Vec3 at = mc.player.position().add(0, 0, 5);
                other.moveTo(at.x + 0.2, at.y, at.z, 180, 0);
                ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
                sword.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Legendarny miecz").withStyle(ChatFormatting.GRAY),
                    Component.literal("Dodatkowe obrażenia: +12").withStyle(ChatFormatting.RED))));
                other.setItemSlot(EquipmentSlot.MAINHAND, sword);
                mc.level.addEntity(other);
            });
            t.runOnClient(mc -> mc.player.setYRot(0));
            t.waitTicks(10);
            t.takeScreenshot("10-opis-broni");
            t.getInput().pressKey(GLFW.GLFW_KEY_H);
            t.waitTicks(10);
            t.takeScreenshot("11-gracze-ukryci");
            t.getInput().pressKey(GLFW.GLFW_KEY_H);
            // Prawdziwe zapytanie do bazy tekstów, do dziennika trafia tylko liczba wersów.
            t.runOnClient(mc -> {
                var real = song();
                real.title = "Bohemian Rhapsody (Official Video)";
                real.artist = "Queen";
                real.duration = 354000;
                Music.set(real);
            });
            t.waitFor(mc -> Lyrics.state != Lyrics.State.LOADING, 600);
            t.runOnClient(mc -> Vanta.LOG.info("BAZA TEKSTOW: {} wersow={}", Lyrics.state, Lyrics.lines.size()));
            t.runOnClient(mc -> Lyrics.lines = List.of());
            t.getInput().holdKey(GLFW.GLFW_KEY_Z);
            t.waitTicks(20);
            t.takeScreenshot("7-zoom");
            t.getInput().releaseKey(GLFW.GLFW_KEY_Z);
            t.waitTicks(10);
            t.takeScreenshot("7b-bez-zoomu");
            t.runOnClient(mc -> {
                Music.set(song());
                Lyrics.lines = Lyrics.parse("[00:00]Pierwszy próbny wers\n[00:02]Drugi wers do testu wyglądu\n[00:30]A to już ostatni\n[00:58]", 60000);
                Lyrics.state = Lyrics.State.READY;
                Music.track().position = 21000;
            });
            t.setScreen(() -> new VantaScreen(null));
            t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(Feature.MUSIC));
            t.waitTicks(20);
            t.takeScreenshot("7b-odtwarzacz");
            t.setScreen(() -> null);
            perf(t);
            t.setScreen(() -> new VantaScreen(null));
            t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(Feature.SPEED));
            t.waitTicks(25);
            t.takeScreenshot("7c-wydajnosc");
            t.setScreen(() -> null);
            t.runOnClient(mc -> {
                pl.vanta.client.play.Points.add("Dom", 0xFFFFE066);
                mc.player.setYRot(0);
                mc.player.setXRot(8);
                Vanta.config.features.put("pet", true);
                Vanta.config.features.put("lying", true);
                Vanta.config.features.put("kill", true);
                Vanta.config.features.put("nick", true);
            });
            world.getServer().runCommand("gamemode survival @p");
            world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~-9");
            world.getServer().runCommand("execute at @p run summon item ~1 ~1 ~3 {Item:{id:\"minecraft:diamond_sword\",count:1}}");
            world.getServer().runCommand("execute at @p run summon item ~-1 ~1 ~3 {Item:{id:\"minecraft:grass_block\",count:5}}");
            t.waitTicks(25);
            t.takeScreenshot("7d-punkt");
            t.runOnClient(mc -> {
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                pl.vanta.client.fx.Visuals.killed(mc.player);
            });
            t.waitTicks(8);
            t.takeScreenshot("7e-towarzysz");
            t.setScreen(() -> new VantaScreen(null));
            t.runOnClient(mc -> ((VantaScreen) mc.screen).open("points"));
            t.waitTicks(12);
            t.takeScreenshot("7f-punkty");
            t.setScreen(pl.vanta.client.gui.PointScreen::new);
            t.waitTicks(6);
            t.takeScreenshot("7g-nowy-punkt");
            t.setScreen(() -> null);
            for (int i = 1; i < 5; i++) {
                int n = i;
                t.runOnClient(mc -> {
                    mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                    Vanta.config.features.put("swing", true);
                    Feature.SWING_STYLE.set(n);
                    mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                });
                t.waitTicks(4);
            }
            for (pl.vanta.client.Speed.Level l : pl.vanta.client.Speed.Level.values()) {
                t.runOnClient(mc -> pl.vanta.client.Speed.apply(l).run());
            }
            t.runOnClient(mc -> Vanta.config.features.clear());
            t.runOnClient(mc -> mc.reloadResourcePacks());
            t.waitTicks(4);
            t.takeScreenshot("8-ladowanie");
            t.waitTicks(15);
            t.takeScreenshot("8-ladowanie-2");
            t.waitFor(mc -> mc.getOverlay() == null, 1200);
            t.setScreen(() -> new net.minecraft.client.gui.screens.ReceivingLevelScreen(() -> false, net.minecraft.client.gui.screens.ReceivingLevelScreen.Reason.OTHER));
            t.waitTicks(8);
            big(t, "8-teren");
            t.setScreen(() -> new net.minecraft.client.gui.screens.Screen(Component.empty()) {
                @Override
                public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                    pl.vanta.client.LoadingScreen.draw(g, 0.62f, 1);
                }
            });
            t.waitTicks(40);
            big(t, "8-postep");
            // Efekty z bliska: kostki lodu, motyl, nocne niebo i świetliki.
            t.setScreen(() -> null);
            t.runOnClient(mc -> {
                Vanta.config.flavor = 4;
                for (String f : new String[] {"wings", "orbit", "feet", "air", "time"}) {
                    Vanta.config.features.put(f, true);
                }
                Vanta.config.features.put("hat", false);
                Feature.WING_STYLE.set(1);
                Feature.ORBIT_SHAPE.set(5);
                Feature.AIR_KIND.set(0);
                Feature.TIME.set(22);
                Feature.CAPE.set(3);
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
            });
            t.waitTicks(30);
            big(t, "8b-noc");
            t.runOnClient(mc -> mc.player.removeAllEffects());
            for (pl.vanta.client.Preset set : pl.vanta.client.Preset.ALL) {
                t.runOnClient(mc -> {
                    Vanta.config.flavor = 0;
                    set.apply();
                });
                t.getInput().holdKey(GLFW.GLFW_KEY_W);
                t.getInput().holdKey(GLFW.GLFW_KEY_SPACE);
                t.waitTicks(20);
                t.takeScreenshot("9z-" + set.name().split(" ")[0]);
                t.getInput().releaseKey(GLFW.GLFW_KEY_W);
                t.getInput().releaseKey(GLFW.GLFW_KEY_SPACE);
            }
            // Wszystko naraz, z każdym ustawieniem po kolei.
            t.runOnClient(mc -> Feature.ALL.forEach(f -> Vanta.config.features.put(f.id(), !f.id().equals("hide"))));
            for (int i = 0; i < 12; i++) {
                int n = i;
                t.runOnClient(mc -> {
                    Vanta.config.flavor = n % pl.vanta.client.Flavor.ALL.length;
                    for (Feature f : Feature.ALL) {
                        for (pl.vanta.client.Setting x : f.settings()) {
                            if (x.kind != pl.vanta.client.Setting.Kind.TEXT && f.tab() != Feature.MUSIC) {
                                x.set(x.min + (x.max - x.min) * (x.options.length > 0 || x.kind == pl.vanta.client.Setting.Kind.COLOR ? n % (x.max + 1) / Math.max(1, x.max) : n / 11f));
                            }
                        }
                    }
                    mc.options.setCameraType(net.minecraft.client.CameraType.values()[n % 3]);
                    mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                });
                t.waitTicks(8);
                if (n % 4 == 1) {
                    t.takeScreenshot("9y-wszystko-" + n);
                }
            }
            t.runOnClient(mc -> {
                Vanta.config.features.clear();
                Vanta.config.numbers.clear();
                Vanta.config.flavor = 0;
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
            });
            world.getServer().runCommand("gamemode creative @p");
            t.waitTicks(5);
            t.setScreen(() -> {
                var mc = net.minecraft.client.Minecraft.getInstance();
                return new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true);
            });
            t.getInput().setCursorPos(800, 420);
            t.waitTicks(8);
            t.takeScreenshot("9x-kreatywny");
            t.setScreen(() -> null);
        }
    }
}

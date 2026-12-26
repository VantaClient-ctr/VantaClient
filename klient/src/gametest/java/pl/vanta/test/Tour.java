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

    @Override
    public void runTest(ClientGameTestContext t) {
        t.runOnClient(mc -> {
            mc.options.guiScale().set(2);
            mc.options.particles().set(net.minecraft.server.level.ParticleStatus.ALL);
        });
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
            t.takeScreenshot("2-menu-hud");
            String[] names = {"3-menu-muzyka", "3-menu-funkcje", "3-menu-swiat", "4-menu-wyglad"};
            for (int i = 0; i < 4; i++) {
                int n = i + 1;
                t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(n));
                t.waitTicks(12);
                t.takeScreenshot(names[i]);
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
            t.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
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
            t.runOnClient(mc -> mc.reloadResourcePacks());
            t.waitTicks(4);
            t.takeScreenshot("8-ladowanie");
            t.waitFor(mc -> mc.getOverlay() == null, 1200);
        }
    }
}

package pl.vanta.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.HudEditor;
import pl.vanta.client.gui.VantaScreen;

/** Przechodzi przez klienta i robi zrzuty ekranu. */
@SuppressWarnings("UnstableApiUsage")
public class Tour implements FabricClientGameTest {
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
            t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(1));
            t.waitTicks(10);
            t.takeScreenshot("3-menu-funkcje");
            t.runOnClient(mc -> ((VantaScreen) mc.screen).tab(2));
            t.waitTicks(10);
            t.takeScreenshot("4-menu-wyglad");
            t.setScreen(HudEditor::new);
            t.waitTicks(10);
            t.takeScreenshot("5-edytor");
            t.setScreen(() -> null);
            t.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK));
            t.getInput().holdKey(GLFW.GLFW_KEY_S);
            t.waitTicks(25);
            t.takeScreenshot("6-peleryna");
            t.getInput().releaseKey(GLFW.GLFW_KEY_S);
            t.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
            world.getServer().runCommand("execute as @p at @s run tp @s ~ ~ ~ 0 20");
            world.getServer().runCommand("execute at @p run summon cow ~ ~ ~2.2 {NoAI:1b}");
            t.waitTicks(15);
            t.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            t.waitTicks(2);
            t.takeScreenshot("6b-uderzenie");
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

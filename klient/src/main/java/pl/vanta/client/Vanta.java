package pl.vanta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pl.vanta.client.gui.HudEditor;
import pl.vanta.client.gui.VantaScreen;
import pl.vanta.client.hud.Hud;

public final class Vanta implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Vanta");
    public static Config config;
    public static KeyMapping menuKey, zoomKey;

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("vanta", path);
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        zoomKey = key("zoom", GLFW.GLFW_KEY_Z);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Zoom.tick(mc);
            Visuals.tick(mc);
            while (menuKey.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new VantaScreen());
                }
            }
        });
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (level.isClientSide) {
                Visuals.hit(target);
            }
            return InteractionResult.PASS;
        });
        HudRenderCallback.EVENT.register((g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            boolean own = mc.screen instanceof VantaScreen || mc.screen instanceof HudEditor;
            if (!mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen() && !own) {
                Hud.render(g, false);
            }
        });
    }

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.vanta." + name, InputConstants.Type.KEYSYM, code, "key.categories.vanta"));
    }
}

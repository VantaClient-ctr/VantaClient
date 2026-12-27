package pl.vanta.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import pl.vanta.client.fx.Quality;
import pl.vanta.client.fx.Visuals;
import pl.vanta.client.gui.HudEditor;
import pl.vanta.client.gui.LyricsEditor;
import pl.vanta.client.gui.PointScreen;
import pl.vanta.client.gui.VantaScreen;
import pl.vanta.client.hud.Hud;
import pl.vanta.client.music.LyricsWorld;
import pl.vanta.client.music.Music;
import pl.vanta.client.play.Extras;
import pl.vanta.client.play.Fight;
import pl.vanta.client.play.Hotkeys;
import pl.vanta.client.play.Lore;
import pl.vanta.client.play.Points;
import pl.vanta.client.skin.Shulker;
import pl.vanta.client.skin.Veil;

public final class Vanta implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Vanta");
    public static Config config;
    public static KeyMapping menuKey, zoomKey, hideKey, loreKey, pointKey;

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("vanta", path);
    }

    @Override
    public void onInitializeClient() {
        config = Config.load();
        menuKey = key("menu", GLFW.GLFW_KEY_RIGHT_SHIFT);
        zoomKey = key("zoom", GLFW.GLFW_KEY_Z);
        hideKey = key("hide", GLFW.GLFW_KEY_H);
        pointKey = key("point", GLFW.GLFW_KEY_B);
        loreKey = key("lore", GLFW.GLFW_KEY_UNKNOWN);
        WorldRenderEvents.LAST.register(ctx -> {
            long t = Perf.start();
            Visuals.draw(ctx.camera(), ctx.tickCounter().getGameTimeDeltaPartialTick(true));
            Perf.stop("efekty", t);
            t = Perf.start();
            LyricsWorld.draw(ctx.camera());
            Points.draw(ctx.camera(), 1);
            Perf.stop("tekst", t);
        });
        // Zwykły obrys bloku znika, gdy rysuje go Vanta.
        WorldRenderEvents.BLOCK_OUTLINE.register((ctx, block) -> !config.on("outline"));
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> Visuals.broken(pos));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            Zoom.tick(mc);
            Visuals.tick(mc);
            Music.tick(mc);
            Fight.tick(mc);
            Veil.tick(mc);
            Quality.tick(mc);
            Perf.tick(mc);
            Hotkeys.tick(mc);
            Commands.tick(mc);
            Extras.tick(mc);
            Points.tick(mc);
            while (pointKey.consumeClick()) {
                if (mc.screen == null && config.on("points")) {
                    mc.setScreen(new PointScreen());
                }
            }
            Lore.tick(mc);
            while (hideKey.consumeClick()) {
                config.toggle("hide");
                mc.gui.setOverlayMessage(Component.literal(config.on("hide") ? "Gracze ukryci" : "Gracze widoczni"), false);
            }
            while (loreKey.consumeClick()) {
                Feature.LORE_FULL.set(Feature.LORE_FULL.on() ? 0 : 1);
                config.save();
            }
            while (menuKey.consumeClick()) {
                if (mc.screen == null) {
                    mc.setScreen(new VantaScreen(null));
                }
            }
        });
        Commands.register();
        net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback.EVENT.register(d -> d instanceof Shulker s ? new Shulker.View(s) : null);
        AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
            if (level.isClientSide) {
                Visuals.hit(target);
                Fight.hit(player, target);
            }
            return InteractionResult.PASS;
        });
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(mc -> Speed.first());
        HudRenderCallback.EVENT.register((g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            boolean own = mc.screen instanceof VantaScreen s && !s.live() || mc.screen instanceof HudEditor || mc.screen instanceof LyricsEditor;
            if (!mc.options.hideGui && !mc.getDebugOverlay().showDebugScreen() && !own) {
                g.flush();
                long t = Perf.start();
                Hud.render(g, false);
                if (Perf.EXACT) {
                    g.flush();
                }
                Perf.stop("ekran", t);
            }
        });
    }

    /** Polska nazwa klawisza, bo gra bez polskiego języka pokazuje angielską. */
    public static String keyName(InputConstants.Key k) {
        return k == null ? "Brak" : switch (k.getName()) {
            case "key.keyboard.right.shift" -> "Prawy Shift";
            case "key.keyboard.left.shift" -> "Lewy Shift";
            case "key.keyboard.right.control" -> "Prawy Ctrl";
            case "key.keyboard.left.control" -> "Lewy Ctrl";
            case "key.keyboard.right.alt" -> "Prawy Alt";
            case "key.keyboard.left.alt" -> "Lewy Alt";
            case "key.keyboard.space" -> "Spacja";
            case "key.keyboard.up" -> "Strzałka w górę";
            case "key.keyboard.down" -> "Strzałka w dół";
            case "key.keyboard.left" -> "Strzałka w lewo";
            case "key.keyboard.right" -> "Strzałka w prawo";
            case "key.mouse.middle" -> "Kółko myszy";
            default -> k.getDisplayName().getString().toUpperCase();
        };
    }

    public static String keyName(KeyMapping k) {
        return keyName(k.isUnbound() ? null : InputConstants.getKey(k.saveString()));
    }

    private static KeyMapping key(String name, int code) {
        return KeyBindingHelper.registerKeyBinding(
            new KeyMapping("key.vanta." + name, InputConstants.Type.KEYSYM, code, "key.categories.vanta"));
    }
}

package pl.vanta.client;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

public final class Zoom {
    private static float level = 1, previous = 1;
    private static float factor = 4;

    private Zoom() {}

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return Vanta.config != null && Vanta.config.on("zoom") && mc.screen == null && mc.player != null && Vanta.zoomKey.isDown();
    }

    static void tick(Minecraft mc) {
        previous = level;
        if (!active()) {
            factor = Feature.ZOOM.get();
        }
        float target = active() ? 1 / factor : 1;
        level += (target - level) * 0.55f;
        if (Math.abs(target - level) < 0.001f) {
            level = target;
        }
    }

    /** Kółko myszy zmienia przybliżenie, dopóki trzymasz klawisz. */
    public static void scroll(double amount) {
        factor = Mth.clamp(factor * (amount > 0 ? 1.2f : 1 / 1.2f), 1.5f, 30);
    }

    public static float apply(float fov, float partialTick) {
        return fov * Mth.lerp(partialTick, previous, level);
    }
}

package pl.vanta.client.play;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Vanta;

/** Trafienia pod rząd, odległość ostatniego ciosu i stały sprint. */
public final class Fight {
    public static int combo;
    public static double reach;
    public static long hitAt;

    private Fight() {}

    public static void hit(Player player, Entity target) {
        long now = System.currentTimeMillis();
        combo = now - hitAt > 3000 ? 1 : combo + 1;
        hitAt = now;
        Vec3 eye = player.getEyePosition();
        var b = target.getBoundingBox();
        reach = eye.distanceTo(new Vec3(Math.clamp(eye.x, b.minX, b.maxX), Math.clamp(eye.y, b.minY, b.maxY), Math.clamp(eye.z, b.minZ, b.maxZ)));
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            combo = 0;
            return;
        }
        if (mc.player.hurtTime == 9 || System.currentTimeMillis() - hitAt > 3000) {
            combo = 0;
        }
        if (Vanta.config.on("sprint") && mc.screen == null) {
            mc.options.keySprint.setDown(true);
        }
    }
}

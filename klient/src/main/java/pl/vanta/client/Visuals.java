package pl.vanta.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/** Cząsteczki widoczne tylko dla gracza z klientem. */
public final class Visuals {
    private Visuals() {}

    private static DustParticleOptions dust(float size) {
        return new DustParticleOptions(Vanta.config.tint() & 0xFFFFFF, size);
    }

    static void hit(Entity target) {
        Minecraft mc = Minecraft.getInstance();
        if (!Vanta.config.on("hits") || mc.level == null) {
            return;
        }
        RandomSource r = mc.level.random;
        for (int i = 0; i < Feature.HITS_COUNT.index(); i++) {
            double x = target.getX() + (r.nextDouble() - 0.5) * target.getBbWidth() * 1.4;
            double y = target.getY() + r.nextDouble() * target.getBbHeight();
            double z = target.getZ() + (r.nextDouble() - 0.5) * target.getBbWidth() * 1.4;
            mc.level.addParticle(dust(0.9f), x, y, z, 0, 0.05, 0);
        }
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.isPaused() || !Vanta.config.on("trail") || mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        var move = mc.player.position().subtract(mc.player.xo, mc.player.yo, mc.player.zo);
        if (move.horizontalDistanceSqr() > 0.004) {
            for (int i = 0; i < 2; i++) {
                double t = i / 2.0;
                mc.level.addParticle(dust(Feature.TRAIL_SIZE.get()), mc.player.getX() - move.x * t, mc.player.getY() + 0.12, mc.player.getZ() - move.z * t, 0, 0, 0);
            }
        }
    }
}

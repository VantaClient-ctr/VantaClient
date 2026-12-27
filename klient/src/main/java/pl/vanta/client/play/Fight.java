package pl.vanta.client.play;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.fx.Visuals;

/** Trafienia pod rząd, odległość ostatniego ciosu i stały sprint. */
public final class Fight {
    private static boolean sneaking;
    /** Kiedy ruszył stoper. Zero, gdy stoi. */
    public static long started;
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
        Fight.target = target instanceof net.minecraft.world.entity.LivingEntity l ? l : null;
        sound();
        reach = eye.distanceTo(new Vec3(Math.clamp(eye.x, b.minX, b.maxX), Math.clamp(eye.y, b.minY, b.maxY), Math.clamp(eye.z, b.minZ, b.maxZ)));
    }

    private static net.minecraft.world.entity.LivingEntity target;

    private static void sound() {
        if (!Vanta.config.on("sound")) {
            return;
        }
        var kind = switch (Feature.SOUND_KIND.index()) {
            case 1 -> SoundEvents.NOTE_BLOCK_BELL.value();
            case 2 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 3 -> SoundEvents.ARROW_HIT_PLAYER;
            case 4 -> SoundEvents.NOTE_BLOCK_BASS.value();
            default -> SoundEvents.AMETHYST_BLOCK_CHIME;
        };
        float pitch = Feature.SOUND_RISE.on() ? Math.min(2, 0.85f + combo * 0.08f) : 1;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(kind, pitch, Feature.SOUND_LOUD.get()));
    }

    public static void tick(Minecraft mc) {
        if (target != null && target.isDeadOrDying()) {
            Visuals.killed(target);
            target = null;
        } else if (target != null && (target.isRemoved() || System.currentTimeMillis() - hitAt > 5000)) {
            target = null;
        }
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
        boolean sneak = Vanta.config.on("sneak") && mc.screen == null;
        if (sneak || sneaking) {
            mc.options.keyShift.setDown(sneak);
        }
        sneaking = sneak;
        started = !Vanta.config.on("stoper") ? 0 : started == 0 ? System.currentTimeMillis() : started;
    }
}

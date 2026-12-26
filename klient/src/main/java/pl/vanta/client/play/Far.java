package pl.vanta.client.play;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

/** Pomija rysowanie tego, co i tak jest daleko. Gracze i bossowie są zawsze widoczni. */
public final class Far {
    private Far() {}

    public static boolean skip(Entity e, double x, double y, double z) {
        if (Vanta.config == null || !Vanta.config.on("far") || e instanceof Player || e.isVehicle()) {
            return false;
        }
        float limit;
        if (e instanceof ItemEntity) {
            limit = Feature.FAR_ITEMS.get();
        } else if (e instanceof HangingEntity || e instanceof ArmorStand) {
            // Stojak z nazwą to zwykle napis serwera, więc zostaje.
            limit = e.hasCustomName() ? 1e6f : Feature.FAR_DECOR.get();
        } else if (e instanceof LivingEntity && !(e instanceof EnderDragon) && !(e instanceof WitherBoss)) {
            limit = Feature.FAR_MOBS.get();
        } else {
            return false;
        }
        return e.distanceToSqr(x, y, z) > limit * limit;
    }

    public static boolean skip(BlockEntity b, Vec3 cam) {
        if (!Vanta.config.on("blocks") || b instanceof BeaconBlockEntity || b instanceof TheEndPortalBlockEntity) {
            return false;
        }
        float d = Feature.FAR_BLOCKS.get();
        return b.getBlockPos().distToCenterSqr(cam) > d * d;
    }
}

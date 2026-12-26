package pl.vanta.client.play;

import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Opis przedmiotu w ręce gracza, na którego patrzysz. */
public final class Lore {
    /** Linie do pokazania, w oryginalnych kolorach. */
    public static List<Component> lines = List.of();
    private static int keep;

    private Lore() {}

    public static void tick(Minecraft mc) {
        if (mc.player == null || !Vanta.config.on("lore")) {
            lines = List.of();
            return;
        }
        Player target = target(mc);
        List<Component> now = target == null ? List.of() : read(target.getMainHandItem());
        if (!now.isEmpty()) {
            lines = now;
            keep = 12; // Krótkie zejście z celu nie chowa napisu.
        } else if (--keep <= 0) {
            lines = List.of();
        }
    }

    private static Player target(Minecraft mc) {
        Vec3 from = mc.player.getEyePosition(), look = mc.player.getViewVector(1);
        double range = Feature.LORE_RANGE.get();
        Vec3 to = from.add(look.scale(range));
        HitResult wall = mc.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        double limit = wall.getType() == HitResult.Type.MISS ? range * range : from.distanceToSqr(wall.getLocation());
        var hit = ProjectileUtil.getEntityHitResult(mc.player, from, to, mc.player.getBoundingBox().expandTowards(look.scale(range)).inflate(1),
            e -> e instanceof Player && !e.isSpectator() && !Hidden.is(e), limit);
        return hit == null ? null : (Player) hit.getEntity();
    }

    public static List<Component> read(ItemStack stack) {
        var lore = stack.isEmpty() ? null : stack.get(DataComponents.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return List.of();
        }
        if (Feature.LORE_FULL.on()) {
            List<Component> out = new ArrayList<>();
            out.add(stack.getHoverName());
            out.addAll(lore.lines().subList(0, Math.min(24, lore.lines().size())));
            return out;
        }
        String word = Feature.LORE_WORD.text().strip().toLowerCase(Locale.ROOT);
        return word.isEmpty() ? List.of()
            : lore.lines().stream().filter(l -> l.getString().toLowerCase(Locale.ROOT).contains(word)).limit(3).toList();
    }
}

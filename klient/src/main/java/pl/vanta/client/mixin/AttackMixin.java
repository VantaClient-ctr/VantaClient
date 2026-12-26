package pl.vanta.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

/** Własne ruchy ręki. Liczba i siła ciosów się nie zmienia. */
@Mixin(ItemInHandRenderer.class)
abstract class AttackMixin {
    @Inject(method = "swingArm", at = @At("HEAD"), cancellable = true)
    private void vanta$style(float swing, float equip, PoseStack pose, int side, HumanoidArm arm, CallbackInfo ci) {
        int style = Vanta.config.on("swing") ? Feature.SWING_STYLE.index() : 0;
        if (style == 0) {
            return;
        }
        ci.cancel();
        float hit = Mth.sin(Mth.sqrt(swing) * Mth.PI);
        pose.translate(side * 0.56f, -0.52f + equip * -0.6f, -0.72f);
        switch (style) {
            case 1 -> {
                pose.translate(side * -0.25f * hit, 0.12f * hit, -0.55f * hit);
                pose.mulPose(Axis.XP.rotationDegrees(-38 * hit));
            }
            case 2 -> {
                pose.translate(side * -0.1f * hit, 0.12f * hit, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(side * 360 * swing * swing * (3 - 2 * swing)));
            }
            case 3 -> {
                pose.translate(side * -0.12f * hit, 0.28f * Mth.sin(swing * Mth.PI) - 0.12f * hit, -0.15f * hit);
                pose.mulPose(Axis.XP.rotationDegrees(-95 * hit));
            }
            default -> pose.mulPose(Axis.XP.rotationDegrees(-14 * hit));
        }
    }
}

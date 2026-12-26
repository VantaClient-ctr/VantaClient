package pl.vanta.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(ItemInHandRenderer.class)
abstract class HandMixin {
    @Inject(method = "renderArmWithItem", at = @At("HEAD"))
    private void vanta$place(AbstractClientPlayer player, float pt, float pitch, InteractionHand hand, float swing, ItemStack item, float equip, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        pose.pushPose();
        if (Vanta.config.on("arm") && !item.isEmpty()) {
            float side = (hand == InteractionHand.MAIN_HAND) == (player.getMainArm() == HumanoidArm.RIGHT) ? 1 : -1, s = Feature.ARM_SIZE.get();
            pose.translate(side * Feature.ARM_X.get() * 0.6f, Feature.ARM_Y.get() * 0.6f, -Feature.ARM_Z.get() * 0.6f);
            // Obrót i skala wokół dłoni, a nie wokół oka.
            pose.translate(side * 0.56f, -0.52f, -0.72f);
            pose.mulPose(Axis.YP.rotationDegrees(side * Feature.ARM_TURN.get()));
            pose.scale(s, s, s);
            pose.translate(side * -0.56f, 0.52f, 0.72f);
        }
    }

    @Inject(method = "renderArmWithItem", at = @At("RETURN"))
    private void vanta$restore(AbstractClientPlayer player, float pt, float pitch, InteractionHand hand, float swing, ItemStack item, float equip, PoseStack pose, MultiBufferSource buffers, int light, CallbackInfo ci) {
        pose.popPose();
    }
}

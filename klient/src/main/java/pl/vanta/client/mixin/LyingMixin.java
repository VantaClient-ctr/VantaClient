package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.vanta.client.Vanta;

@Mixin(ItemEntityRenderer.class)
abstract class LyingMixin {
    @WrapOperation(method = "render(Lnet/minecraft/client/renderer/entity/state/ItemEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;mulPose(Lorg/joml/Quaternionf;)V"))
    private void vanta$lie(PoseStack pose, Quaternionf spin, Operation<Void> old, @Local(argsOnly = true) ItemEntityRenderState state) {
        if (!Vanta.config.on("lying")) {
            old.call(pose, spin);
            return;
        }
        // Cofamy falowanie w górę i w dół, a obrót wybieramy raz na przedmiot.
        float bob = Mth.sin(state.ageInTicks / 10 + state.bobOffset) * 0.1f + 0.1f;
        boolean block = state.item.isGui3d();
        pose.translate(0, -bob - (block ? 0 : 0.25f * state.item.transform().scale.y() - 0.03f), 0);
        old.call(pose, Axis.YP.rotation(state.bobOffset));
        if (!block) {
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
    }
}

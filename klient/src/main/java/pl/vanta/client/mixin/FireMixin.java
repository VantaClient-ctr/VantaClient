package pl.vanta.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(ScreenEffectRenderer.class)
abstract class FireMixin {
    @Inject(method = "renderFire", at = @At("HEAD"))
    private static void vanta$lower(PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
        pose.pushPose();
        pose.translate(0, Vanta.config.on("fire") ? -Feature.FIRE.get() : 0, 0);
    }

    @Inject(method = "renderFire", at = @At("RETURN"))
    private static void vanta$restore(PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
        pose.popPose();
    }
}

package pl.vanta.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(GameRenderer.class)
abstract class WideMixin {
    @Inject(method = "getProjectionMatrix", at = @At("RETURN"), cancellable = true)
    private void vanta$wide(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        if (Vanta.config.on("wide")) {
            cir.setReturnValue(new Matrix4f(cir.getReturnValue()).scaleLocal(Feature.WIDE.get(), 1, 1));
        }
    }
}

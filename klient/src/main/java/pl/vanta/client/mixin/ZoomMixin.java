package pl.vanta.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.Zoom;

@Mixin(GameRenderer.class)
abstract class ZoomMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void vanta$zoom(Camera camera, float partialTick, boolean useSetting, CallbackInfoReturnable<Float> cir) {
        if (useSetting) {
            cir.setReturnValue(Zoom.apply(cir.getReturnValue(), partialTick));
        }
    }
}

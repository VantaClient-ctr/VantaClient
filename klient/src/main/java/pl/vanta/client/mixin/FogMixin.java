package pl.vanta.client.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Sky;

@Mixin(FogRenderer.class)
abstract class FogMixin {
    @Inject(method = "computeFogColor", at = @At("RETURN"), cancellable = true)
    private static void vanta$fog(Camera camera, float pt, ClientLevel level, int distance, float dark, CallbackInfoReturnable<Vector4f> cir) {
        cir.setReturnValue(Sky.fog(camera, cir.getReturnValue()));
    }
}

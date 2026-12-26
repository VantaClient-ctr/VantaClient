package pl.vanta.client.mixin;

import net.minecraft.client.renderer.texture.TextureAtlas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;

@Mixin(TextureAtlas.class)
abstract class StillMixin {
    @Inject(method = "cycleAnimationFrames", at = @At("HEAD"), cancellable = true)
    private void vanta$still(CallbackInfo ci) {
        if (Vanta.config != null && Vanta.config.on("still")) {
            ci.cancel();
        }
    }
}

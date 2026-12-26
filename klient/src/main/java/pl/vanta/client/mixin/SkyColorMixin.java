package pl.vanta.client.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Sky;

@Mixin(ClientLevel.class)
abstract class SkyColorMixin {
    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void vanta$sky(Vec3 pos, float pt, CallbackInfoReturnable<Integer> cir) {
        cir.setReturnValue(Sky.sky(cir.getReturnValueI()));
    }
}

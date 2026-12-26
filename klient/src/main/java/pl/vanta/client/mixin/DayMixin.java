package pl.vanta.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Sky;

/** Pora dnia widoczna tylko u gracza. Świat i serwer mają swoją. */
@Mixin(targets = "net.minecraft.client.multiplayer.ClientLevel$ClientLevelData")
abstract class DayMixin {
    @Inject(method = "getDayTime", at = @At("RETURN"), cancellable = true)
    private void vanta$time(CallbackInfoReturnable<Long> cir) {
        cir.setReturnValue(Sky.time(cir.getReturnValueJ()));
    }
}

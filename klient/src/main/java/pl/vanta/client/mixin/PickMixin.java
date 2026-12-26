package pl.vanta.client.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Hidden;

/** Ukryty gracz nie zasłania NPC ani bloków przed kliknięciem. */
@Mixin(LivingEntity.class)
abstract class PickMixin {
    @Inject(method = "isPickable", at = @At("HEAD"), cancellable = true)
    private void vanta$pick(CallbackInfoReturnable<Boolean> cir) {
        if (Hidden.is((LivingEntity) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}

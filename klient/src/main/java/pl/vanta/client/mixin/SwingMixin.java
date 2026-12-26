package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(LivingEntity.class)
abstract class SwingMixin {
    @Inject(method = "getCurrentSwingDuration", at = @At("RETURN"), cancellable = true)
    private void vanta$swing(CallbackInfoReturnable<Integer> cir) {
        if (((LivingEntity) (Object) this).level().isClientSide && (Object) this == Minecraft.getInstance().player && Vanta.config.on("swing")) {
            cir.setReturnValue(Math.max(2, Math.round(cir.getReturnValueI() / Feature.SWING.get())));
        }
    }
}

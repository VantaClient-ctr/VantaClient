package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.Vanta;

@Mixin(LivingEntityRenderer.class)
abstract class NickMixin {
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void vanta$own(LivingEntity e, double distance, CallbackInfoReturnable<Boolean> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (e == mc.player && Vanta.config.on("stream")) {
            cir.setReturnValue(false);
        } else if (e == mc.player && mc.screen == null && !mc.options.hideGui && Vanta.config.on("nick")) {
            cir.setReturnValue(true);
        }
    }
}

package pl.vanta.client.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(ParticleEngine.class)
abstract class ParticleMixin {
    @Inject(method = "add", at = @At("HEAD"), cancellable = true)
    private void vanta$fewer(Particle p, CallbackInfo ci) {
        if (Vanta.config.on("dust") && Math.random() >= Feature.DUST.get()) {
            ci.cancel();
        }
    }
}

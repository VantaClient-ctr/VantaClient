package pl.vanta.client.mixin;

import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Sky;

@Mixin(Level.class)
abstract class WeatherMixin {
    @Shadow protected float rainLevel;
    @Shadow protected float thunderLevel;

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void vanta$rain(float pt, CallbackInfoReturnable<Float> cir) {
        if (((Level) (Object) this).isClientSide && Sky.weather() >= 0) {
            cir.setReturnValue(Sky.weather() == 0 ? 0f : 1f);
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void vanta$thunder(float pt, CallbackInfoReturnable<Float> cir) {
        if (((Level) (Object) this).isClientSide && Sky.weather() >= 0) {
            cir.setReturnValue(Sky.weather() == 3 ? 1f : 0f);
        }
    }

    /** Zasady gry dalej patrzą na prawdziwą pogodę, zmienia się tylko obraz. */
    @Inject(method = "isRaining", at = @At("HEAD"), cancellable = true)
    private void vanta$real(CallbackInfoReturnable<Boolean> cir) {
        Level me = (Level) (Object) this;
        if (me.isClientSide && Sky.weather() >= 0) {
            cir.setReturnValue(me.dimensionType().hasSkyLight() && !me.dimensionType().hasCeiling() && rainLevel > 0.2);
        }
    }

    @Inject(method = "isThundering", at = @At("HEAD"), cancellable = true)
    private void vanta$storm(CallbackInfoReturnable<Boolean> cir) {
        Level me = (Level) (Object) this;
        if (me.isClientSide && Sky.weather() >= 0) {
            cir.setReturnValue(me.dimensionType().hasSkyLight() && !me.dimensionType().hasCeiling() && thunderLevel * rainLevel > 0.9);
        }
    }
}

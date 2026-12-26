package pl.vanta.client.mixin;

import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.play.Sky;

@Mixin(WeatherEffectRenderer.class)
abstract class PrecipitationMixin {
    @Inject(method = "getPrecipitationAt", at = @At("RETURN"), cancellable = true)
    private void vanta$snow(Level level, BlockPos pos, CallbackInfoReturnable<Biome.Precipitation> cir) {
        int w = Sky.weather();
        if (w > 0) {
            cir.setReturnValue(w == 2 ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN);
        }
    }
}

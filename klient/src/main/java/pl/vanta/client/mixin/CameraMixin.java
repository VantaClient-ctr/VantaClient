package pl.vanta.client.mixin;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(Camera.class)
abstract class CameraMixin {
    @ModifyVariable(method = "getMaxZoom", at = @At("HEAD"), argsOnly = true)
    private float vanta$back(float far) {
        return Vanta.config.on("back") ? far / 4 * Feature.BACK.get() : far;
    }
}

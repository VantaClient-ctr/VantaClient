package pl.vanta.client.mixin;

import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.vanta.client.Vanta;

@Mixin(LevelRenderer.class)
abstract class OutlineMixin {
    @ModifyVariable(method = "renderHitOutline", at = @At("HEAD"), argsOnly = true)
    private int vanta$color(int color) {
        return Vanta.config.on("outline") ? Vanta.config.tint() : color;
    }
}

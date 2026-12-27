package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;

@Mixin(BossHealthOverlay.class)
abstract class BossMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vanta$boss(GuiGraphics g, CallbackInfo ci) {
        if (Vanta.config.on("boss")) {
            ci.cancel();
        }
    }
}

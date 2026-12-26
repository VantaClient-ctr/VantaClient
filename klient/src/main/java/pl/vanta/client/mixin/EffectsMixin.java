package pl.vanta.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;

/** Chowa zwykłe ikony mikstur, gdy pokazuje je Vanta. */
@Mixin(Gui.class)
abstract class EffectsMixin {
    @Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
    private void vanta$hide(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (Vanta.config.on("effects")) {
            ci.cancel();
        }
    }
}

package pl.vanta.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.hud.Crosshair;

@Mixin(Gui.class)
abstract class CrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void vanta$crosshair(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        if (Crosshair.draw(g)) {
            ci.cancel();
        }
    }
}

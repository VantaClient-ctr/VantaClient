package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Backdrop;

@Mixin(Screen.class)
abstract class ScreenMixin {
    @Inject(method = "renderPanorama", at = @At("HEAD"), cancellable = true)
    private void vanta$backdrop(GuiGraphics g, float pt, CallbackInfo ci) {
        if (Vanta.config.on("backdrop")) {
            float[] m = Backdrop.mouse();
            Backdrop.draw(g, m[0], m[1], 1);
            g.flush();
            ci.cancel();
        }
    }
}

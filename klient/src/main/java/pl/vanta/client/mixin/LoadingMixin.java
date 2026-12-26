package pl.vanta.client.mixin;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.LoadingScreen;

@Mixin(LoadingOverlay.class)
abstract class LoadingMixin {
    @Shadow private float currentProgress;
    @Shadow private long fadeOutStart;
    @Shadow private long fadeInStart;
    @Shadow @Final private boolean fadeIn;

    @Inject(method = "render", at = @At("TAIL"))
    private void vanta$draw(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        long now = Util.getMillis();
        float out = fadeOutStart > -1 ? (now - fadeOutStart) / 1000f - 1 : 0;
        float in = fadeIn && fadeInStart > -1 ? (now - fadeInStart) / 400f : 1;
        LoadingScreen.draw(g, currentProgress, Math.min(in, 1 - Math.max(0, out)));
    }
}

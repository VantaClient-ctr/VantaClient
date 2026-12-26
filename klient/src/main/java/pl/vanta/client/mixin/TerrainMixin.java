package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.LoadingScreen;

@Mixin(ReceivingLevelScreen.class)
abstract class TerrainMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vanta$draw(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (LoadingScreen.on()) {
            LoadingScreen.draw(g, -1, 1);
            ci.cancel();
        }
    }
}

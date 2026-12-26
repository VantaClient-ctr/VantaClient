package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.LoadingScreen;

@Mixin(LevelLoadingScreen.class)
abstract class WorldLoadMixin {
    @Shadow @Final private StoringChunkProgressListener progressListener;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vanta$draw(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (LoadingScreen.on()) {
            LoadingScreen.draw(g, progressListener.getProgress() / 100f, 1);
            ci.cancel();
        }
    }
}

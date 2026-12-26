package pl.vanta.client.mixin;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

@Mixin(Gui.class)
abstract class CrosshairMixin {
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void vanta$crosshair(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (!Vanta.config.on("crosshair") || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        ci.cancel();
        if (!mc.options.getCameraType().isFirstPerson()) {
            return;
        }
        float cx = g.guiWidth() / 2f, cy = g.guiHeight() / 2f;
        int size = Vanta.config.crosshairSize, gap = Vanta.config.crosshairGap;
        for (int pass = 0; pass < 2; pass++) {
            float o = pass == 0 ? 0.5f : 0; // Ciemny obrys, żeby było widać na śniegu.
            int c = pass == 0 ? 0x90000000 : Vanta.config.tint();
            Draw.round(g, cx - gap - size - o, cy - 0.5f - o, size + 2 * o, 1 + 2 * o, 0, c);
            Draw.round(g, cx + gap - o, cy - 0.5f - o, size + 2 * o, 1 + 2 * o, 0, c);
            Draw.round(g, cx - 0.5f - o, cy - gap - size - o, 1 + 2 * o, size + 2 * o, 0, c);
            Draw.round(g, cx - 0.5f - o, cy + gap - o, 1 + 2 * o, size + 2 * o, 0, c);
        }
    }
}

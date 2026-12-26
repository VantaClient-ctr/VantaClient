package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.TooltipRenderUtil;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Widgets;

@Mixin(TooltipRenderUtil.class)
abstract class TooltipMixin {
    @Inject(method = "renderTooltipBackground", at = @At("HEAD"), cancellable = true)
    private static void vanta$tooltip(GuiGraphics g, int x, int y, int w, int h, int z, ResourceLocation style, CallbackInfo ci) {
        // Przedmioty z własnym wyglądem dymka zostają bez zmian.
        if (style == null && Vanta.config.on("tooltip")) {
            Widgets.tooltip(g, x, y, w, h, z);
            ci.cancel();
        }
    }
}

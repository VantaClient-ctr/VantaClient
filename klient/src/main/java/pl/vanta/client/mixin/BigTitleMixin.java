package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(Gui.class)
abstract class BigTitleMixin {
    @WrapMethod(method = "renderTitle")
    private void vanta$smaller(GuiGraphics g, DeltaTracker delta, Operation<Void> old) {
        float s = Vanta.config.on("titles") ? Feature.TITLE_SIZE.get() : 1;
        if (s < 0.05f) {
            return;
        }
        g.pose().pushPose();
        // Napis kurczy się do punktu trochę nad celownikiem, żeby go nie zasłaniać.
        g.pose().translate(g.guiWidth() / 2f * (1 - s), g.guiHeight() * 0.38f * (1 - s), 0);
        g.pose().scale(s, s, 1);
        old.call(g, delta);
        g.pose().popPose();
    }
}

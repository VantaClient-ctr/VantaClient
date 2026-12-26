package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Widgets;

@Mixin(AbstractSliderButton.class)
abstract class SliderMixin extends AbstractWidget {
    @Shadow protected double value;
    @Unique
    private float vanta$hover;

    private SliderMixin(int x, int y, int w, int h, Component c) {
        super(x, y, w, h, c);
    }

    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void vanta$slider(GuiGraphics g, int mx, int my, float pt, CallbackInfo ci) {
        if (Vanta.config.on("buttons")) {
            vanta$hover += ((active && isHoveredOrFocused() ? 1 : 0) - vanta$hover) * 0.25f;
            Widgets.slider(g, getX(), getY(), width, height, (float) value, vanta$hover, active, alpha);
            if (!Widgets.label(g, getMessage(), getX(), getY(), width, height, active, alpha)) {
                renderScrollingString(g, Minecraft.getInstance().font, 2, 0xFFFFFF | Math.round(alpha * 255) << 24);
            }
            ci.cancel();
        }
    }
}

package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.vanta.client.skin.Dark;

@Mixin(AbstractContainerScreen.class)
abstract class ContainerMixin {
    @WrapOperation(method = "renderBackground", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderBg(Lnet/minecraft/client/gui/GuiGraphics;FII)V"))
    private void vanta$dark(AbstractContainerScreen<?> screen, GuiGraphics g, float pt, int mx, int my, Operation<Void> old) {
        if (Dark.on()) {
            Dark.begin(g);
            old.call(screen, g, pt, mx, my);
            Dark.end(g);
        } else {
            old.call(screen, g, pt, mx, my);
        }
    }
}

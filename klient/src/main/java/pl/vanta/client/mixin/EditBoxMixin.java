package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Widgets;

import java.util.function.Function;

@Mixin(EditBox.class)
abstract class EditBoxMixin {
    @WrapOperation(method = "renderWidget", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void vanta$field(GuiGraphics g, Function<ResourceLocation, RenderType> type, ResourceLocation sprite, int x, int y, int w, int h, Operation<Void> old) {
        if (Vanta.config.on("buttons")) {
            Widgets.field(g, x, y, w, h, ((EditBox) (Object) this).isFocused());
        } else {
            old.call(g, type, sprite, x, y, w, h);
        }
    }
}

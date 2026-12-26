package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.scores.Objective;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Veil;
import pl.vanta.client.skin.Widgets;

import java.util.function.Function;

@Mixin(Gui.class)
abstract class HotbarMixin {
    @WrapOperation(method = "renderItemHotbar", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
    private void vanta$bar(GuiGraphics g, Function<ResourceLocation, RenderType> type, ResourceLocation sprite, int x, int y, int w, int h, Operation<Void> old) {
        if (!Vanta.config.on("hotbar") || !Widgets.hotbar(g, sprite.getPath(), x, y, w, h)) {
            old.call(g, type, sprite, x, y, w, h);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void vanta$veil(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
        Veil.draw(g);
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"), cancellable = true)
    private void vanta$board(GuiGraphics g, Objective objective, CallbackInfo ci) {
        if (Vanta.config.on("board")) {
            ci.cancel();
        }
    }
}

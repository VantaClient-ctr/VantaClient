package pl.vanta.client.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.skin.Dark;

@Mixin(InventoryScreen.class)
abstract class DollMixin {
    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("HEAD"))
    private static void vanta$doll(GuiGraphics g, int a, int b, int c, int d, int e, float f, float mx, float my, LivingEntity who, CallbackInfo ci) {
        Dark.pause(g);
    }

    @Inject(method = "renderEntityInInventoryFollowsMouse", at = @At("RETURN"))
    private static void vanta$dollDone(GuiGraphics g, int a, int b, int c, int d, int e, float f, float mx, float my, LivingEntity who, CallbackInfo ci) {
        Dark.resume(g);
    }
}

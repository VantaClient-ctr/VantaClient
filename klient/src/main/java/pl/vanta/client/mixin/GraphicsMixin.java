package pl.vanta.client.mixin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.skin.Dark;

@Mixin(GuiGraphics.class)
abstract class GraphicsMixin {
    @Inject(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V", at = @At("HEAD"))
    private void vanta$item(LivingEntity e, Level level, ItemStack s, int x, int y, int seed, int z, CallbackInfo ci) {
        Dark.pause((GuiGraphics) (Object) this);
    }

    @Inject(method = "renderItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;IIII)V", at = @At("RETURN"))
    private void vanta$itemDone(LivingEntity e, Level level, ItemStack s, int x, int y, int seed, int z, CallbackInfo ci) {
        Dark.resume((GuiGraphics) (Object) this);
    }

    @ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int vanta$label(int color) {
        return Dark.label(color);
    }
}

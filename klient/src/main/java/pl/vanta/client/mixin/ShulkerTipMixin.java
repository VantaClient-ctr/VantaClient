package pl.vanta.client.mixin;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.skin.Shulker;

import java.util.Optional;

@Mixin(ItemStack.class)
abstract class ShulkerTipMixin {
    @Inject(method = "getTooltipImage", at = @At("RETURN"), cancellable = true)
    private void vanta$peek(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
        if (cir.getReturnValue().isEmpty()) {
            Shulker box = Shulker.of((ItemStack) (Object) this);
            if (box != null) {
                cir.setReturnValue(Optional.of(box));
            }
        }
    }
}

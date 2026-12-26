package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

@Mixin(GameRenderer.class)
abstract class ShakeMixin {
    @WrapOperation(method = "bobHurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    private Object vanta$shake(OptionInstance<?> option, Operation<Object> old) {
        Object v = old.call(option);
        return v instanceof Double d && Vanta.config.on("shake") ? (Object) (d * Feature.SHAKE.get()) : v;
    }
}

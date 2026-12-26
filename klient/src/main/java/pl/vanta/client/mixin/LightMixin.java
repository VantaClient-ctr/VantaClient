package pl.vanta.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import pl.vanta.client.Vanta;

@Mixin(LightTexture.class)
abstract class LightMixin {
    @WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/OptionInstance;get()Ljava/lang/Object;"))
    private Object vanta$bright(OptionInstance<?> option, Operation<Object> old) {
        return Vanta.config.on("bright") && option == Minecraft.getInstance().options.gamma() ? (Object) 15.0 : old.call(option);
    }
}

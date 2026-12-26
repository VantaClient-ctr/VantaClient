package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.skin.Art;

@Mixin(AbstractClientPlayer.class)
abstract class CapeMixin {
    @Unique
    private static final String[] VANTA$CAPES = {"cape", "cape2", "cape3", "cape4"};

    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void vanta$cape(CallbackInfoReturnable<PlayerSkin> cir) {
        if ((Object) this == Minecraft.getInstance().player && Vanta.config.on("cape")) {
            PlayerSkin s = cir.getReturnValue();
            cir.setReturnValue(new PlayerSkin(s.texture(), s.textureUrl(), Art.colored(VANTA$CAPES[Feature.CAPE.index()]), s.elytraTexture(), s.model(), s.secure()));
        }
    }
}

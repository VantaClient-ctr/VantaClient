package pl.vanta.client.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.play.Tps;

@Mixin(ClientPacketListener.class)
abstract class TpsMixin {
    @Inject(method = "handleSetTime", at = @At("RETURN"))
    private void vanta$time(ClientboundSetTimePacket packet, CallbackInfo ci) {
        Tps.packet();
    }
}

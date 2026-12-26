package pl.vanta.client.mixin;

import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.vanta.client.Vanta;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

@Mixin(ChatComponent.class)
abstract class StampMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), argsOnly = true)
    private Component vanta$time(Component text) {
        return Vanta.config.on("stamp")
            ? Component.empty().append(Component.literal(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")) + "  ").withColor(0x88929B)).append(text) : text;
    }
}

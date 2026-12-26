package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import pl.vanta.client.skin.Title;

/** Gra ustawia menu główne na dwa sposoby: z zewnątrz albo sama, gdy zamyka się ostatni ekran. */
@Mixin(Minecraft.class)
abstract class TitleMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen vanta$given(Screen s) {
        return Title.swap(s);
    }

    @ModifyVariable(method = "setScreen", at = @At("STORE"), argsOnly = true)
    private Screen vanta$made(Screen s) {
        return Title.swap(s);
    }
}

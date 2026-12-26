package pl.vanta.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.Zoom;
import pl.vanta.client.hud.Clicks;

@Mixin(MouseHandler.class)
abstract class MouseMixin {
    @Inject(method = "onPress", at = @At("HEAD"))
    private void vanta$click(long window, int button, int action, int mods, CallbackInfo ci) {
        if (action == 1 && Minecraft.getInstance().screen == null) {
            Clicks.add(button);
        }
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void vanta$scroll(long window, double dx, double dy, CallbackInfo ci) {
        if (dy != 0 && Zoom.active()) {
            Zoom.scroll(dy);
            ci.cancel();
        }
    }
}

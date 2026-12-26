package pl.vanta.client.mixin;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import pl.vanta.client.skin.Veil;

@Mixin(OverlayTexture.class)
abstract class OverlayMixin implements Veil.Tinted {
    @Shadow @Final private DynamicTexture texture;
    @Unique
    private int vanta$old;

    @Override
    public void vanta$tint(int color) {
        var image = texture.getPixels();
        if (vanta$old == 0) {
            vanta$old = image.getPixel(0, 0);
        }
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) {
                image.setPixel(x, y, color == 0 ? vanta$old : color);
            }
        }
        texture.upload();
    }
}

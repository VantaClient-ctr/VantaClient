package pl.vanta.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.vanta.client.play.Far;

@Mixin(BlockEntityRenderDispatcher.class)
abstract class ChestMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void vanta$far(BlockEntity b, float pt, PoseStack pose, MultiBufferSource buffers, CallbackInfo ci) {
        if (Far.skip(b, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())) {
            ci.cancel();
        }
    }
}

package pl.vanta.client.hud;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.CoreShaders;
import org.lwjgl.opengl.GL11;
import pl.vanta.client.Feature;

/**
 * Ekran Vanty narysowany do osobnego obrazka. Odświeża się kilkadziesiąt razy na sekundę,
 * a w pozostałych klatkach gra tylko go nakleja.
 */
final class Cache {
    private static TextureTarget target;
    private static long drawn, state;

    private Cache() {}

    /** Zmiana klawisza ma być widoczna od razu, bez czekania na odświeżenie. */
    private static long state(Minecraft mc) {
        var o = mc.options;
        long s = Clicks.count(0) * 31L + Clicks.count(1);
        for (var k : new net.minecraft.client.KeyMapping[] {o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyAttack, o.keyUse}) {
            s = s * 2 + (k.isDown() ? 1 : 0);
        }
        return s * 31 + mc.getWindow().getWidth() * 7919L + mc.getWindow().getHeight() + Math.round(mc.getWindow().getGuiScale() * 1000) * 104729L;
    }

    /** W trybie „Fabulous!” gra sama przełącza obrazki przy rysowaniu przedmiotów, więc tam rysujemy wprost. */
    static boolean works() {
        return !Minecraft.useShaderTransparency();
    }

    static void draw(GuiGraphics g, Runnable paint) {
        Minecraft mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        long now = System.nanoTime(), s = state(mc);
        g.flush();
        if (target == null || target.width != main.width || target.height != main.height) {
            if (target != null) {
                target.destroyBuffers();
            }
            target = new TextureTarget(main.width, main.height, true);
            drawn = 0;
        }
        if (now - drawn > 1e9 / Feature.HUD_RATE.get() || s != state) {
            drawn = now;
            state = s;
            GlStateManager._glBindFramebuffer(org.lwjgl.opengl.GL30.GL_FRAMEBUFFER, target.frameBufferId);
            GlStateManager._viewport(0, 0, target.width, target.height);
            RenderSystem.clearColor(0, 0, 0, 0);
            RenderSystem.clearDepth(1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
            paint.run();
            g.flush();
            main.bindWrite(true);
        }
        float w = g.guiWidth(), h = g.guiHeight();
        // Kolory w obrazku są już pomnożone przez przezroczystość, stąd inny sposób nakładania.
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.setShader(CoreShaders.POSITION_TEX);
        RenderSystem.setShaderTexture(0, target.getColorTextureId());
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        // Naklejamy tylko prostokąty elementów, bo reszta obrazka jest pusta.
        for (float[] r : Hud.areas()) {
            float x0 = Math.max(0, r[0]), y0 = Math.max(0, r[1]), x1 = Math.min(w, r[2]), y1 = Math.min(h, r[3]);
            if (x1 > x0 && y1 > y0) {
                b.addVertex(x0, y0, 0).setUv(x0 / w, 1 - y0 / h);
                b.addVertex(x0, y1, 0).setUv(x0 / w, 1 - y1 / h);
                b.addVertex(x1, y1, 0).setUv(x1 / w, 1 - y1 / h);
                b.addVertex(x1, y0, 0).setUv(x1 / w, 1 - y0 / h);
            }
        }
        var mesh = b.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}

package pl.vanta.client.skin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

/** Nakładki na obraz gry pod elementami ekranu: rozmycie ruchu, winieta i ostrzeżenie o małym życiu. */
public final class Veil {
    private static final ResourceLocation LAST = Vanta.id("dyn/last_frame"), EDGE = Vanta.id("textures/art/vignette.png");
    private static TextureTarget copy;
    private static long frame;
    private static float danger;
    private static int hurt;

    private Veil() {}

    private static final class View extends AbstractTexture {
        @Override
        public int getId() {
            return copy.getColorTextureId();
        }

        @Override
        public void close() {}
    }

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        int w = g.guiWidth(), h = g.guiHeight();
        if (Vanta.config.on("blur") && mc.screen == null) {
            blur(mc, g, w, h);
        } else {
            frame = 0;
        }
        if (Vanta.config.on("vignette")) {
            Draw.part(g, EDGE, 0, 0, w, h, 0, 0, 256, 256, 256, 256, Draw.alpha(Feature.VIGNETTE_COLOR.color(), Feature.VIGNETTE_POWER.get()));
        }
        boolean low = Vanta.config.on("low") && !mc.player.isCreative() && !mc.player.isSpectator() && mc.player.getHealth() <= Feature.LOW_HP.get() * 2;
        danger += ((low ? 1 : 0) - danger) * 0.08f;
        if (danger > 0.02f) {
            float beat = 0.6f + 0.4f * (float) Math.pow(Math.sin(System.currentTimeMillis() % 100000 / 330.0), 2);
            Draw.part(g, EDGE, 0, 0, w, h, 0, 0, 256, 256, 256, 256, Draw.alpha(0xFFFF2038, danger * beat * 0.75f));
        }
    }

    /** Nakłada poprzednią klatkę, a potem zapamiętuje wynik na następną. */
    private static void blur(Minecraft mc, GuiGraphics g, int w, int h) {
        RenderTarget main = mc.getMainRenderTarget();
        g.flush();
        if (copy == null || copy.width != main.width || copy.height != main.height) {
            if (copy != null) {
                copy.destroyBuffers();
            }
            copy = new TextureTarget(main.width, main.height, false);
            mc.getTextureManager().register(LAST, new View());
            frame = 0;
        }
        long now = System.nanoTime();
        if (frame != 0 && now - frame < 200_000_000L) {
            float a = (float) Math.pow(Feature.BLUR.get(), (now - frame) / 1e9 * 60);
            // Obraz z pamięci karty jest odwrócony w pionie.
            // Rysujemy od razu, z pominięciem kolejki, żeby napisy na pewno trafiły na wierzch.
            int c = Draw.alpha(0xFFFFFFFF, Mth.clamp(a, 0, 0.95f));
            BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            b.addVertex(0, 0, 0).setUv(0, 1).setColor(c);
            b.addVertex(0, h, 0).setUv(0, 0).setColor(c);
            b.addVertex(w, h, 0).setUv(1, 0).setColor(c);
            b.addVertex(w, 0, 0).setUv(1, 1).setColor(c);
            RenderType.guiTextured(LAST).draw(b.buildOrThrow());
        }
        frame = now;
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GL30.glBlitFramebuffer(0, 0, main.width, main.height, 0, 0, copy.width, copy.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        // Pełne krycie w całej kopii, bo gra zostawia tam przypadkowe wartości.
        RenderSystem.colorMask(false, false, false, true);
        float[] was = new float[4];
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, was);
        GL11.glClearColor(0, 0, 0, 1);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glClearColor(was[0], was[1], was[2], was[3]);
        RenderSystem.colorMask(true, true, true, true);
        main.bindWrite(true);
    }

    /** Kolor, którym gra oblewa trafione postacie. */
    public static void tick(Minecraft mc) {
        int want = Vanta.config.on("hurt") ? Draw.alpha(Feature.HURT_COLOR.color(), 1 - Feature.HURT_POWER.get()) : 0;
        // Tęcza zmienia się co klatkę, więc zaokrąglamy kolor.
        want &= 0xFFF0F0F0;
        if (want != hurt && mc.gameRenderer != null) {
            hurt = want;
            ((Tinted) mc.gameRenderer.overlayTexture()).vanta$tint(want);
        }
    }

    public interface Tinted {
        /** Zero przywraca zwykły czerwony. */
        void vanta$tint(int color);
    }
}

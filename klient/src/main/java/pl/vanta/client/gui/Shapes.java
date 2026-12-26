package pl.vanta.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import pl.vanta.client.Vanta;
import pl.vanta.client.mixin.BuffersMixin;
import pl.vanta.client.skin.Art;

/**
 * Jeden obrazek ze wszystkimi kształtami interfejsu: ćwiartki kół o każdym promieniu, cień i fala.
 * Karta graficzna dostaje dzięki temu całe menu w kilku paczkach zamiast w setkach kawałków.
 */
final class Shapes {
    private static final int SIZE = 512, MAX = 64;
    private static final ResourceLocation ID = Vanta.id("dyn/shapes");
    private static final int[] U = new int[MAX + 1], V = new int[MAX + 1];
    /** Cień zajmuje 128 na 128, fala 256 na 16. */
    private static final int SHADOW_U = 0, SHADOW_V = 384, WAVE_U = 130, WAVE_V = 386, WHITE_U = 500, WHITE_V = 500;
    private static RenderType type;

    private static VertexConsumer out;
    private static Matrix4f pose;

    private Shapes() {}

    static void begin(GuiGraphics g) {
        if (type == null) {
            build();
        }
        out = ((BuffersMixin) g).vanta$buffers().getBuffer(type);
        pose = g.pose().last().pose();
    }

    private static void build() {
        NativeImage im = new NativeImage(SIZE, SIZE, true);
        int x = 0, y = 0, row = 0;
        for (int r = MAX; r >= 1; r--) {
            int cell = r + 2;
            if (x + cell > SIZE) {
                x = 0;
                y += row;
                row = 0;
            }
            row = Math.max(row, cell);
            U[r] = x + 1;
            V[r] = y + 1;
            for (int j = -1; j <= r; j++) {
                for (int i = -1; i <= r; i++) {
                    // Brzeg powtarza sąsiedni piksel, żeby wygładzanie nie łapało pustki.
                    int ci = Math.clamp(i, 0, r - 1), cj = Math.clamp(j, 0, r - 1), hits = 0;
                    for (int s = 0; s < 64; s++) {
                        double dx = r - ci - (s % 8 + 0.5) / 8, dy = r - cj - (s / 8 + 0.5) / 8;
                        hits += dx * dx + dy * dy <= (double) r * r ? 1 : 0;
                    }
                    im.setPixel(x + 1 + i, y + 1 + j, Math.round(hits * 255 / 64f) << 24 | 0xFFFFFF);
                }
            }
            x += cell;
        }
        paste(im, "art/shadow", SHADOW_U, SHADOW_V, false);
        paste(im, "art/wave", WAVE_U, WAVE_V, true);
        for (int j = -3; j <= 3; j++) {
            for (int i = -3; i <= 3; i++) {
                im.setPixel(WHITE_U + i, WHITE_V + j, 0xFFFFFFFF);
            }
        }
        Minecraft.getInstance().getTextureManager().register(ID, Art.smooth(im));
        type = RenderType.guiTextured(ID);
    }

    private static void paste(NativeImage to, String name, int u, int v, boolean wrap) {
        try (NativeImage from = Art.read(name)) {
            int w = from.getWidth(), h = from.getHeight();
            for (int j = 0; j < h; j++) {
                for (int i = wrap ? -1 : 0; i < (wrap ? w + 1 : w); i++) {
                    to.setPixel(u + i, v + j, from.getPixel(Math.floorMod(i, w), j));
                }
            }
        } catch (Exception e) {
            Vanta.LOG.warn("Brak obrazka {}", name, e);
        }
    }

    private static void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int top, int bottom) {
        out.addVertex(pose, x0, y0, 0).setUv(u0 / SIZE, v0 / SIZE).setColor(top);
        out.addVertex(pose, x0, y1, 0).setUv(u0 / SIZE, v1 / SIZE).setColor(bottom);
        out.addVertex(pose, x1, y1, 0).setUv(u1 / SIZE, v1 / SIZE).setColor(bottom);
        out.addVertex(pose, x1, y0, 0).setUv(u1 / SIZE, v0 / SIZE).setColor(top);
    }

    static void rect(float x0, float y0, float x1, float y1, int top, int bottom) {
        quad(x0, y0, x1, y1, WHITE_U, WHITE_V, WHITE_U, WHITE_V, top, bottom);
    }

    /** Dwa górne albo dolne rogi. Współrzędne w pikselach ekranu, `k` zamienia je na jednostki interfejsu. */
    static void corners(float x0, float x1, float y0, int r, boolean up, float k, int top, int bottom) {
        int c = Math.min(r, MAX);
        float u0 = U[c], u1 = U[c] + c, v0 = up ? V[c] : V[c] + c, v1 = up ? V[c] + c : V[c];
        quad(x0 * k, y0 * k, (x0 + r) * k, (y0 + r) * k, u0, v0, u1, v1, top, bottom);
        quad((x1 - r) * k, y0 * k, x1 * k, (y0 + r) * k, u1, v0, u0, v1, top, bottom);
    }

    static void shadow(float[] xs, float[] ys, int color) {
        int[] t = {0, 60, 68, 128};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                if (xs[i + 1] > xs[i] && ys[j + 1] > ys[j]) {
                    quad(xs[i], ys[j], xs[i + 1], ys[j + 1], SHADOW_U + t[i] + 0.5f, SHADOW_V + t[j] + 0.5f, SHADOW_U + t[i + 1] - 0.5f, SHADOW_V + t[j + 1] - 0.5f, color, color);
                }
            }
        }
    }

    /** Pasek fali. Obrazek ma 256 punktów szerokości, więc dłuższy pasek składa się z kilku kawałków. */
    static void wave(float x0, float x1, float y0, float y1, float shift, float density, int color) {
        float x = x0, u = shift;
        while (x < x1 - 0.001f) {
            float w = Math.min(x1 - x, (256 - u) / density);
            quad(x, y0, x + w, y1, WAVE_U + u, WAVE_V + 0.5f, WAVE_U + u + w * density, WAVE_V + 15.5f, color, color);
            x += w;
            u = 0;
        }
    }
}

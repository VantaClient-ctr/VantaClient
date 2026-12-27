package pl.vanta.client.music;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import pl.vanta.client.gui.Draw;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Słowo z poświatą i obrysem ułożone raz i trzymane w pamięci. Wcześniej gra układała
 * każdą literę kilkadziesiąt razy w każdej klatce.
 */
final class Baked {
    private static final Map<String, Baked> CACHE = new HashMap<>();
    private static final int STRIDE = 5;

    /** Punkty jednego obrazka czcionki: x, y, z, u, v. */
    private static final class Mesh implements VertexConsumer {
        float[] data = new float[STRIDE * 64];
        int n;

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            if ((n + 1) * STRIDE > data.length) {
                data = java.util.Arrays.copyOf(data, data.length * 2);
            }
            data[n * STRIDE] = x;
            data[n * STRIDE + 1] = y;
            data[n * STRIDE + 2] = z;
            n++;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            data[(n - 1) * STRIDE + 3] = u;
            data[(n - 1) * STRIDE + 4] = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            return this;
        }
    }

    private final Map<RenderType, Mesh> meshes = new HashMap<>();
    final float width;

    private Baked(Component text, Font.DisplayMode mode, float width) {
        this.width = width;
        MultiBufferSource into = type -> meshes.computeIfAbsent(type, t -> new Mesh());
        Minecraft.getInstance().font.drawInBatch(text, -width / 2, -4.5f, 0xFFFFFFFF, false, new Matrix4f(), into, mode, 0, 0xF000F0);
    }

    static Baked of(Component text, String key, Font.DisplayMode mode) {
        if (CACHE.size() > 400) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(key + mode, k -> new Baked(text, mode, Minecraft.getInstance().font.width(text)));
    }

    /** Po przeładowaniu zasobów litery leżą już w innych miejscach. */
    static void forget() {
        CACHE.clear();
    }

    private static final int GLOW = 14, EDGE = 8;
    private static final float[] DX = new float[GLOW + EDGE + 1], DY = new float[GLOW + EDGE + 1];

    static {
        for (int i = 0; i < GLOW; i++) {
            float ring = i % 2 == 0 ? 2.3f : 1.1f, a = i * Mth.TWO_PI / GLOW;
            DX[i] = Mth.cos(a) * ring;
            DY[i] = Mth.sin(a) * ring;
        }
        for (int i = 0; i < EDGE; i++) {
            float a = i * Mth.TWO_PI / EDGE;
            DX[GLOW + i] = Mth.cos(a) * 0.45f;
            DY[GLOW + i] = Mth.sin(a) * 0.45f;
        }
    }

    /** Kolor zero oznacza, że danej warstwy nie ma. */
    void draw(PoseStack pose, MultiBufferSource buffers, int depth, int color, int glow, int edge) {
        Matrix4f m = pose.last().pose();
        float[] d;
        for (Map.Entry<RenderType, Mesh> e : meshes.entrySet()) {
            VertexConsumer out = buffers.getBuffer(e.getKey());
            Mesh mesh = e.getValue();
            d = mesh.data;
            for (int step = -depth; step < DX.length; step++) {
                // Najpierw boki litery: ciemniejsze kopie cofnięte w głąb. Potem poświata, obrys i sama litera.
                boolean back = step < 0;
                int pass = back ? 0 : step, c = back ? Draw.mix(color, color & 0xFF000000, 0.62f) : pass < GLOW ? glow : pass < GLOW + EDGE ? edge : color;
                if (c >>> 24 < 5) {
                    continue; // Gra traktuje prawie zerową przezroczystość jak pełny kolor.
                }
                float ox = back ? -step * 0.32f : DX[pass], oy = back ? -step * 0.32f : DY[pass], oz = back ? step * 0.7f : pass * 0.004f;
                for (int i = 0; i < mesh.n * STRIDE; i += STRIDE) {
                    float x = d[i] + ox, y = d[i + 1] + oy, z = d[i + 2] + oz;
                    out.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
                        m.m02() * x + m.m12() * y + m.m22() * z + m.m32()).setColor(c).setUv(d[i + 3], d[i + 4]).setLight(0xF000F0);
                }
            }
        }
    }
}

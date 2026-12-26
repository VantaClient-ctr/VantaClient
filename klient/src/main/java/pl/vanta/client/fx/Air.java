package pl.vanta.client.fx;

import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import pl.vanta.client.gui.Draw;

import static pl.vanta.client.Feature.*;

/**
 * Świetliki, płatki i śnieg wokół gracza. Każda drobina ma stały tor liczony z czasu, a przestrzeń
 * zawija się za plecami, więc nie trzeba niczego tworzyć ani usuwać.
 */
final class Air {
    private static final float WIDE = 26, TALL = 14;
    private static final Fx.Look[] LOOK = {Fx.SPARK, Fx.PETAL, Fx.FLAKE, Fx.SPARK, Fx.STAR, Fx.HEART};
    private static final float[] FALL = {0.05f, -0.75f, -0.9f, 0.7f, -0.12f, 0.28f}, SIZE = {0.16f, 0.075f, 0.065f, 0.09f, 0.2f, 0.075f};

    private static final float[] SEED = new float[400 * 4];

    static {
        for (int i = 0; i < SEED.length; i++) {
            SEED[i] = hash(i / 4, i % 4 + 1);
        }
    }

    private Air() {}

    private static float hash(int i, int k) {
        float v = Mth.sin(i * 127.1f + k * 311.7f) * 43758.547f;
        return v - (float) Math.floor(v);
    }

    private static double wrap(double v, double center, double size) {
        return center + Mth.positiveModulo(v - center + size / 2, size) - size / 2;
    }

    static void draw(Camera camera) {
        int kind = AIR_KIND.index(), n = Math.round(AIR_COUNT.get() * Quality.level());
        double t = System.nanoTime() / 1e9 % 100000;
        float wind = AIR_WIND.get(), scale = AIR_SIZE.get();
        boolean flies = kind == 0;
        for (int i = 0; i < n; i++) {
            float a = SEED[i * 4], b = SEED[i * 4 + 1], c = SEED[i * 4 + 2], d = SEED[i * 4 + 3];
            double sway = flies ? 1.6 : 0.5;
            double x = a * WIDE + wind * t * (0.7 + 0.6 * d) + Math.sin(t * (0.5 + b) + i) * sway;
            double y = b * TALL + FALL[kind] * t * (0.7 + 0.6 * a) + Math.sin(t * (0.4 + c) + i * 2.1) * (flies ? 0.8 : 0.15);
            double z = c * WIDE + wind * 0.4 * t + Math.cos(t * (0.45 + d) + i * 1.3) * sway;
            x = wrap(x, Fx.cam.x, WIDE);
            y = wrap(y, Fx.cam.y + 1, TALL);
            z = wrap(z, Fx.cam.z, WIDE);
            // Przy krawędzi obszaru drobina znika powoli, więc nie widać zawijania.
            double edge = Math.max(Math.max(Math.abs(x - Fx.cam.x), Math.abs(z - Fx.cam.z)) / (WIDE / 2), Math.abs(y - Fx.cam.y - 1) / (TALL / 2));
            float alpha = (float) Mth.clamp((1 - edge) * 5, 0, 1);
            double near = Math.sqrt(Fx.cam.distanceToSqr(x, y, z));
            alpha *= (float) Mth.clamp((near - 0.6) / 1.2, 0, 1);
            if (flies || kind == 3 || kind == 4) {
                alpha *= (float) (0.35 + 0.65 * Math.pow(0.5 + 0.5 * Math.sin(t * (1.2 + 2 * d) + i), 2));
            }
            int color = AIR_COLOR.color(a);
            if (kind == 1 || kind == 2) {
                color = Draw.mix(color, 0xFFFFFFFF, 0.35f * d);
            }
            float spin = kind == 5 ? 0.25f * (float) Math.sin(t + i) : flies || kind >= 3 ? 0 : (float) (t * (d - 0.5) * 3 + i);
            float size = SIZE[kind] * scale * (0.7f + 0.6f * c);
            if (flies || kind == 3) {
                Fx.sprite(Fx.GLOW, x, y, z, size * 1.5f, 0, Draw.alpha(color, alpha * 0.45f));
            }
            Fx.sprite(LOOK[kind], x, y, z, size, spin, Draw.alpha(flies ? Draw.mix(color, 0xFFFFFFFF, 0.3f) : color, alpha));
        }
    }
}

package pl.vanta.client.fx;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.gui.Draw;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Własne cząsteczki Vanty: iskry, serca, płatki i kostki lodu. */
final class Sparks {
    private static final int MAX = 1200;
    static final RandomSource RANDOM = RandomSource.create();

    private static final class One {
        Fx.Look tex;
        double x, y, z, ox, oy, oz, vx, vy, vz;
        float gravity, drag, size, spin, turn;
        int age, life, color;
        double floor;
    }

    private static final Comparator<One> FAR_FIRST = Comparator.comparingDouble(o -> -Fx.cam.distanceToSqr(o.x, o.y, o.z));
    private static final List<One> ALL = new ArrayList<>();

    private Sparks() {}

    static float rnd(float spread) {
        return (RANDOM.nextFloat() - 0.5f) * 2 * spread;
    }

    static void add(int shape, double x, double y, double z, double vx, double vy, double vz, float gravity, float size, int life, int color, double floor) {
        // Gdy gra zwalnia, iskier jest po prostu mniej.
        if (ALL.size() >= MAX * Quality.level() || Quality.level() < 1 && RANDOM.nextFloat() > Quality.level()) {
            return;
        }
        One o = new One();
        o.tex = Fx.shape(shape);
        o.x = o.ox = x;
        o.y = o.oy = y;
        o.z = o.oz = z;
        o.vx = vx;
        o.vy = vy;
        o.vz = vz;
        o.gravity = gravity;
        o.drag = 0.92f;
        // Iskra i gwiazdka mają dużo pustego miejsca wokół środka, więc są rysowane większe.
        o.size = size * (shape == 0 ? 1.5f : shape == 1 ? 1.8f : 0.75f);
        o.spin = shape == 2 ? rnd(0.3f) : rnd(3);
        o.turn = shape == 2 ? 0 : rnd(0.2f);
        o.life = Math.max(3, life + RANDOM.nextInt(Math.max(1, life / 2)));
        o.color = color;
        o.floor = floor;
        ALL.add(o);
    }

    /** Wybuch wokół punktu. */
    static void burst(int shape, Vec3 at, double wide, double tall, int count, float power, float gravity, float size, java.util.function.IntUnaryOperator color, double floor) {
        for (int i = 0; i < count; i++) {
            double a = RANDOM.nextDouble() * Math.PI * 2, up = RANDOM.nextDouble() * 1.6 - 0.4, v = (0.06 + RANDOM.nextDouble() * 0.14) * power;
            add(shape, at.x + rnd(1) * wide * 0.5, at.y + rnd(1) * tall * 0.5, at.z + rnd(1) * wide * 0.5,
                Math.cos(a) * v, up * v + 0.05 * power, Math.sin(a) * v, gravity, size * (0.7f + RANDOM.nextFloat() * 0.6f), 16, color.applyAsInt(i), floor);
        }
    }

    static void tick() {
        ALL.removeIf(o -> ++o.age >= o.life);
        for (One o : ALL) {
            o.ox = o.x;
            o.oy = o.y;
            o.oz = o.z;
            o.vy -= o.gravity;
            o.x += o.vx;
            o.y += o.vy;
            o.z += o.vz;
            if (o.y < o.floor + 0.04) {
                o.y = o.floor + 0.04;
                o.vy = Math.abs(o.vy) * 0.35;
                o.vx *= 0.6;
                o.vz *= 0.6;
            }
            o.vx *= o.drag;
            o.vy *= 0.96;
            o.vz *= o.drag;
            o.spin += o.turn;
        }
    }

    static void clear() {
        ALL.clear();
    }

    static void draw(float pt) {
        ALL.sort(FAR_FIRST);
        for (One o : ALL) {
            float t = (o.age + pt) / o.life, grow = Math.min(1, t * 8), fade = Mth.clamp((1 - t) * 2.2f, 0, 1);
            Fx.sprite(o.tex, Mth.lerp(pt, o.ox, o.x), Mth.lerp(pt, o.oy, o.y), Mth.lerp(pt, o.oz, o.z), o.size * grow * (0.5f + 0.5f * fade), o.spin + o.turn * pt, Draw.alpha(o.color, fade));
        }
    }
}

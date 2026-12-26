package pl.vanta.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pl.vanta.client.Vanta;

/**
 * Rysowanie w świecie gry. Współrzędne są zawsze względem kamery.
 * Wszystkie obrazki leżą w jednym pliku, więc tysiąc iskier to dla karty jedna paczka.
 */
public final class Fx {
    /** Wycinek wspólnego obrazka. */
    record Look(float u0, float v0, float u1, float v1) {}

    static final Look GLOW = small(0), SPARK = small(1), STAR = small(2), RING = small(3), DISC = small(4), HEART = small(5), PETAL = small(6),
        FLAKE = small(7), ICE = small(8), WING = new Look(0, 0.5f, 0.5f, 1), BUTTERFLY = new Look(0.5f, 0.5f, 1, 1);
    /** Kolejność jak na liście kształtów w ustawieniach. */
    private static final Look[] SHAPES = {SPARK, STAR, HEART, PETAL, FLAKE, ICE};
    private static final RenderType TYPE = RenderType.guiTextured(Vanta.id("textures/fx/atlas.png")), SOLID = RenderType.debugQuads();

    static Vec3 cam = Vec3.ZERO;
    private static final Vector3f side = new Vector3f(), up = new Vector3f();
    private static MultiBufferSource.BufferSource buffers;

    private Fx() {}

    private static Look small(int i) {
        // Pół piksela odstępu, żeby sąsiednie obrazki nie zachodziły na siebie.
        float x = i % 8 * 128, y = i / 8 * 128;
        return new Look((x + 0.5f) / 1024, (y + 0.5f) / 1024, (x + 127.5f) / 1024, (y + 127.5f) / 1024);
    }

    static Look shape(int i) {
        return SHAPES[Math.floorMod(i, SHAPES.length)];
    }

    static void begin(Camera camera) {
        cam = camera.getPosition();
        buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        side.set(1, 0, 0).rotate(camera.rotation());
        up.set(0, 1, 0).rotate(camera.rotation());
    }

    static void end() {
        buffers.endBatch();
    }

    private static void v(VertexConsumer c, Vec3 p, float u, float v, int color) {
        c.addVertex((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setUv(u, v).setColor(color);
    }

    /** Obrazek na czworokącie widoczny z obu stron. Rogi idą po kolei wokół krawędzi. */
    static void quad(Look t, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        VertexConsumer out = buffers.getBuffer(TYPE);
        v(out, a, t.u0, t.v0, ca);
        v(out, b, t.u1, t.v0, cb);
        v(out, c, t.u1, t.v1, cc);
        v(out, d, t.u0, t.v1, cd);
        v(out, d, t.u0, t.v1, cd);
        v(out, c, t.u1, t.v1, cc);
        v(out, b, t.u1, t.v0, cb);
        v(out, a, t.u0, t.v0, ca);
    }

    /** Obrazek zwrócony do kamery. */
    static void sprite(Look t, double x, double y, double z, float r, float spin, int color) {
        if (color >>> 24 < 4) {
            return;
        }
        float px = (float) (x - cam.x), py = (float) (y - cam.y), pz = (float) (z - cam.z);
        float cos = spin == 0 ? r : Mth.cos(spin) * r, sin = spin == 0 ? 0 : Mth.sin(spin) * r;
        float ax = side.x * cos + up.x * sin, ay = side.y * cos + up.y * sin, az = side.z * cos + up.z * sin;
        float bx = up.x * cos - side.x * sin, by = up.y * cos - side.y * sin, bz = up.z * cos - side.z * sin;
        VertexConsumer out = buffers.getBuffer(TYPE);
        out.addVertex(px - ax + bx, py - ay + by, pz - az + bz).setUv(t.u0, t.v0).setColor(color);
        out.addVertex(px - ax - bx, py - ay - by, pz - az - bz).setUv(t.u0, t.v1).setColor(color);
        out.addVertex(px + ax - bx, py + ay - by, pz + az - bz).setUv(t.u1, t.v1).setColor(color);
        out.addVertex(px + ax + bx, py + ay + by, pz + az + bz).setUv(t.u1, t.v0).setColor(color);
    }

    /** Klatka animowanej szklanki, stojąca pionowo i zwrócona do kamery. */
    static void glass(Vec3 at, float tall, float frame, float tilt) {
        int i = (int) frame % 40;
        float u0 = i % 8 / 8f, v0 = i / 8 / 5f, w = tall * 400 / 452 / 2, h = tall / 2;
        float px = (float) (at.x - cam.x), py = (float) (at.y - cam.y), pz = (float) (at.z - cam.z), l = Math.max(0.01f, Mth.sqrt(side.x * side.x + side.z * side.z));
        float ax = side.x / l * w, az = side.z / l * w;
        VertexConsumer out = buffers.getBuffer(RenderType.guiTextured(pl.vanta.client.skin.Art.colored("art/glass_loop")));
        out.addVertex(px - ax, py + h + tilt * w, pz - az).setUv(u0, v0).setColor(-1);
        out.addVertex(px - ax, py - h + tilt * w, pz - az).setUv(u0, v0 + 0.2f).setColor(-1);
        out.addVertex(px + ax, py - h - tilt * w, pz + az).setUv(u0 + 0.125f, v0 + 0.2f).setColor(-1);
        out.addVertex(px + ax, py + h - tilt * w, pz + az).setUv(u0 + 0.125f, v0).setColor(-1);
    }

    static void eyes(Vec3 at, float tall, float open) {
        Vec3 near = cam.subtract(at).normalize().scale(0.02);
        for (int k = -1; k <= 1; k += 2) {
            double x = at.x + side.x * 0.13 * tall * k + near.x, y = at.y - 0.08 * tall + near.y, z = at.z + side.z * 0.13 * tall * k + near.z;
            for (int i = 0; i < 2; i++) {
                float w = (i == 0 ? 0.05f : 0.017f) * tall, h = w * 1.5f * (i == 0 ? open : 1);
                double ox = i == 0 ? 0 : side.x * 0.015 * tall + near.x * 0.2, oy = i == 0 ? 0 : 0.03 * tall, oz = i == 0 ? 0 : side.z * 0.015 * tall + near.z * 0.2;
                if (i == 1 && open < 1) {
                    continue;
                }
                Vec3 s = new Vec3(side.x * w, 0, side.z * w), u = new Vec3(0, h, 0), c = new Vec3(x + ox, y + oy, z + oz);
                int color = i == 0 ? 0xFF14060B : 0xFFFFFFFF;
                solid(c.subtract(s).add(u), c.subtract(s).subtract(u), c.add(s).subtract(u), c.add(s).add(u), color, color, color, color);
            }
        }
    }

    /** Obrazek leżący poziomo, na przykład krąg na ziemi. */
    static void flat(Look t, double x, double y, double z, float r, int color) {
        if (color >>> 24 >= 4) {
            quad(t, new Vec3(x - r, y, z - r), new Vec3(x + r, y, z - r), new Vec3(x + r, y, z + r), new Vec3(x - r, y, z + r), color, color, color, color);
        }
    }

    /** Jednolity czworokąt z osobnym kolorem każdego rogu. */
    static void solid(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        VertexConsumer out = buffers.getBuffer(SOLID);
        p(out, a, ca);
        p(out, b, cb);
        p(out, c, cc);
        p(out, d, cd);
    }

    private static void p(VertexConsumer c, Vec3 p, int color) {
        c.addVertex((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(color);
    }
}

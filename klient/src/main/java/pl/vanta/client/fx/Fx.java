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

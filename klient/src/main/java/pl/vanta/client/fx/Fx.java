package pl.vanta.client.fx;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import pl.vanta.client.Vanta;

/** Rysowanie w świecie gry. Współrzędne są zawsze względem kamery. */
public final class Fx {
    public static final ResourceLocation GLOW = tex("glow"), SPARK = tex("spark"), STAR = tex("star"), RING = tex("ring"), DISC = tex("disc"),
        HEART = tex("heart"), PETAL = tex("petal"), FLAKE = tex("flake"), ICE = tex("ice"), WING = tex("wing"), BUTTERFLY = tex("butterfly");
    /** Kolejność jak na liście kształtów w ustawieniach. */
    private static final ResourceLocation[] SHAPES = {SPARK, STAR, HEART, PETAL, FLAKE, ICE};

    static Vec3 cam = Vec3.ZERO;
    private static final Vector3f side = new Vector3f(), up = new Vector3f();
    private static MultiBufferSource.BufferSource buffers;

    private Fx() {}

    private static ResourceLocation tex(String n) {
        return Vanta.id("textures/fx/" + n + ".png");
    }

    static ResourceLocation shape(int i) {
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

    private static void v(VertexConsumer c, double x, double y, double z, float u, float v, int color) {
        c.addVertex((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).setUv(u, v).setColor(color);
    }

    /** Obrazek na czworokącie widoczny z obu stron. Rogi idą po kolei wokół krawędzi. */
    static void quad(ResourceLocation tex, Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        VertexConsumer out = buffers.getBuffer(RenderType.guiTextured(tex));
        v(out, a.x, a.y, a.z, 0, 0, ca);
        v(out, b.x, b.y, b.z, 1, 0, cb);
        v(out, c.x, c.y, c.z, 1, 1, cc);
        v(out, d.x, d.y, d.z, 0, 1, cd);
        v(out, d.x, d.y, d.z, 0, 1, cd);
        v(out, c.x, c.y, c.z, 1, 1, cc);
        v(out, b.x, b.y, b.z, 1, 0, cb);
        v(out, a.x, a.y, a.z, 0, 0, ca);
    }

    /** Obrazek zwrócony do kamery. */
    static void sprite(ResourceLocation tex, double x, double y, double z, float r, float spin, int color) {
        if (color >>> 24 < 4) {
            return;
        }
        float cos = (float) Math.cos(spin) * r, sin = (float) Math.sin(spin) * r;
        float ax = side.x * cos + up.x * sin, ay = side.y * cos + up.y * sin, az = side.z * cos + up.z * sin;
        float bx = up.x * cos - side.x * sin, by = up.y * cos - side.y * sin, bz = up.z * cos - side.z * sin;
        quad(tex, new Vec3(x - ax + bx, y - ay + by, z - az + bz), new Vec3(x + ax + bx, y + ay + by, z + az + bz),
            new Vec3(x + ax - bx, y + ay - by, z + az - bz), new Vec3(x - ax - bx, y - ay - by, z - az - bz), color, color, color, color);
    }

    /** Obrazek leżący poziomo, na przykład krąg na ziemi. */
    static void flat(ResourceLocation tex, double x, double y, double z, float r, float spin, int color) {
        if (color >>> 24 < 4) {
            return;
        }
        double cos = Math.cos(spin) * r, sin = Math.sin(spin) * r;
        quad(tex, new Vec3(x - cos + sin, y, z - sin - cos), new Vec3(x + cos + sin, y, z + sin - cos),
            new Vec3(x + cos - sin, y, z + sin + cos), new Vec3(x - cos - sin, y, z - sin + cos), color, color, color, color);
    }

    /** Jednolity czworokąt z osobnym kolorem każdego rogu. */
    static void solid(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int ca, int cb, int cc, int cd) {
        VertexConsumer out = buffers.getBuffer(RenderType.debugQuads());
        p(out, a, ca);
        p(out, b, cb);
        p(out, c, cc);
        p(out, d, cd);
    }

    private static void p(VertexConsumer c, Vec3 p, int color) {
        c.addVertex((float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z)).setColor(color);
    }
}

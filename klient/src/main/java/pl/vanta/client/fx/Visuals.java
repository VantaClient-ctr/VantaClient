package pl.vanta.client.fx;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import static pl.vanta.client.Feature.*;

/** Efekty w świecie. Rysuje je tylko klient, więc inni gracze ich nie widzą. */
public final class Visuals {
    private record Mark(Vec3 at, long time) {}

    private record Ring(Vec3 at, long born, boolean flat, float size, pl.vanta.client.Setting color) {}

    private static final ArrayDeque<Mark> TRAIL = new ArrayDeque<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    private static boolean grounded = true;
    private static float flap, move, bold;
    private static AABB box;
    private static long frame;
    private static Object level;

    private Visuals() {}

    private static boolean on(String id) {
        return Vanta.config.on(id);
    }

    public static void hit(Entity target) {
        AABB b = target.getBoundingBox();
        if (on("hits")) {
            Sparks.burst(HITS_SHAPE.index(), b.getCenter(), b.getXsize(), b.getYsize(), HITS_COUNT.index(), HITS_POWER.get(), HITS_FALL.on() ? 0.012f : -0.001f,
                0.11f * HITS_SIZE.get(), i -> HITS_COLOR.color(i * 0.05f), HITS_FALL.on() ? target.getY() : -1e9);
        }
        if (on("wave")) {
            RINGS.add(new Ring(b.getCenter(), System.currentTimeMillis(), false, WAVE_SIZE.get(), WAVE_COLOR));
        }
    }

    private record Kill(Vec3 at, long born, int kind, double tall) {}

    private static final List<Kill> KILLS = new ArrayList<>();

    public static void killed(Entity target) {
        if (!on("kill")) {
            return;
        }
        Vec3 at = target.position();
        int kind = KILL_KIND.index();
        KILLS.add(new Kill(at, System.currentTimeMillis(), kind, target.getBbHeight()));
        if (kind == 1) {
            Sparks.burst(HITS_SHAPE.index(), at.add(0, target.getBbHeight() / 2, 0), 0.6, target.getBbHeight(), 70, 2.2f, 0.012f, 0.14f, i -> KILL_COLOR.color(i * 0.02f), at.y);
        }
        RINGS.add(new Ring(at.add(0, 0.05, 0), System.currentTimeMillis(), true, 2.2f, KILL_COLOR));
    }

    private static void kills() {
        long now = System.currentTimeMillis();
        KILLS.removeIf(k -> now - k.born > 1600);
        for (Kill k : KILLS) {
            float t = (now - k.born) / 1600f, a = Mth.clamp((1 - t) * 2, 0, 1) * Mth.clamp(t * 10, 0, 1);
            int c = KILL_COLOR.color(t * 0.3f);
            if (k.kind == 0) {
                Beam.draw(k.at, 0.9 * (1 - 0.6 * t), 14, c, a);
                Beam.draw(k.at, 0.35 * (1 - 0.6 * t), 18, Draw.mix(c, 0xFFFFFFFF, 0.5f), a);
            } else if (k.kind == 2) {
                double y = k.at.y + k.tall * 0.6 + t * t * 5;
                for (int i = 11; i >= 0; i--) {
                    double s = t * 9 - i * 0.22, r = 0.28 * (1 - t * 0.5);
                    Fx.sprite(Fx.GLOW, k.at.x + Math.cos(s) * r, y - i * 0.16, k.at.z + Math.sin(s) * r, 0.34f - i * 0.022f, 0, Draw.alpha(c, a * (1 - i / 12f)));
                }
                Fx.sprite(Fx.SPARK, k.at.x + Math.cos(t * 9) * 0.28 * (1 - t * 0.5), y, k.at.z + Math.sin(t * 9) * 0.28 * (1 - t * 0.5), 0.5f, 0, Draw.alpha(Draw.mix(c, 0xFFFFFFFF, 0.6f), a));
            }
        }
    }

    private static Vec3 petAt;

    /** Mała szklanka z oczami. Goni gracza z opóźnieniem, jakby naprawdę leciała. */
    private static void pet(LocalPlayer p, Vec3 at, float pt, float dt) {
        double time = System.nanoTime() / 1e9 % 10000;
        float yaw = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, s = PET_SIZE.get();
        double k = PET_SIDE.index() == 0 ? -1 : 1;
        Vec3 want = at.add(Math.cos(yaw) * 0.85 * k + Math.sin(yaw) * 0.25, 1.35 + 0.08 * Math.sin(time * 2.2), Math.sin(yaw) * 0.85 * k - Math.cos(yaw) * 0.25);
        petAt = petAt == null || petAt.distanceTo(want) > 6 ? want : petAt.lerp(want, 1 - Math.exp(-dt * 6));
        // Poświata stoi kawałek dalej, bo inaczej zasłaniałaby połowę szklanki.
        Vec3 behind = petAt.subtract(Fx.cam).normalize().scale(0.6 * s).add(petAt);
        Fx.sprite(Fx.GLOW, behind.x, behind.y, behind.z, 0.62f * s, 0, Draw.alpha(Vanta.config.tint(), 0.35f));
        Fx.glass(petAt, 0.62f * s, (float) (time / 4 % 1 * 40), 0.06f * (float) Math.sin(time * 2.2));
        // Oczy mrugają co kilka sekund.
        float blink = time % 3.7 < 0.12 ? 0.25f : 1;
        Fx.eyes(petAt, 0.62f * s, blink);
    }

    public static void broken(BlockPos pos) {
        if (on("break")) {
            Sparks.burst(BREAK_SHAPE.index(), Vec3.atCenterOf(pos), 0.8, 0.8, BREAK_COUNT.index(), 0.9f, 0.01f, 0.1f, i -> BREAK_COLOR.color(i * 0.05f), pos.getY());
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.level != level) {
            level = mc.level;
            Sparks.clear();
            RINGS.clear();
            KILLS.clear();
            petAt = null;
            TRAIL.clear();
            box = null;
        }
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) {
            return;
        }
        Sparks.tick();
        if (on("jump") && grounded && !p.onGround() && p.getDeltaMovement().y > 0.1) {
            RINGS.add(new Ring(new Vec3(p.xo, p.yo + 0.04, p.zo), System.currentTimeMillis(), true, JUMP_SIZE.get(), JUMP_COLOR));
        }
        grounded = p.onGround();
        Vec3 step = p.position().subtract(p.xo, p.yo, p.zo);
        if (on("trail") && TRAIL_STYLE.index() > 0 && step.lengthSqr() > 0.003) {
            for (int i = 0; i < 2; i++) {
                double t = i / 2.0;
                Sparks.add(TRAIL_STYLE.index() - 1, p.getX() - step.x * t + Sparks.rnd(0.2f), p.getY() + 0.15 + Sparks.RANDOM.nextFloat() * 0.9, p.getZ() - step.z * t + Sparks.rnd(0.2f),
                    Sparks.rnd(0.01f), 0.005, Sparks.rnd(0.01f), 0.001f, 0.11f * TRAIL_SIZE.get(), Math.round(TRAIL_TIME.get() * 16), TRAIL_COLOR.color(p.tickCount * 0.02f), -1e9);
            }
        }
    }

    public static void draw(Camera camera, float pt) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level != level) {
            return;
        }
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - frame) / 1e9f);
        frame = now;
        Fx.begin(camera);
        if (!mc.options.hideGui) {
            block(mc, dt);
        }
        Vec3 at = p.getPosition(pt);
        ribbon(at, p, pt);
        rings();
        kills();
        if (!p.isInvisible() && !p.isSpectator()) {
            self(p, at, pt, dt, camera.isDetached());
            if (on("pet") && camera.isDetached()) {
                pet(p, at, pt, dt);
            }
            if (on("orbit")) {
                orbit(at, p.getBbHeight(), System.nanoTime() / 1e9 % 10000);
            }
        }
        // Drobne światełka idą na końcu, bo inaczej wycinałyby dziury w skrzydłach.
        Sparks.draw(pt);
        if (on("air")) {
            Air.draw(camera);
        }
        Fx.end();
    }

    // Efekty na graczu

    private static void self(LocalPlayer p, Vec3 at, float pt, float dt, boolean outside) {
        double time = System.nanoTime() / 1e9 % 10000;
        if (on("feet")) {
            float r = FEET_SIZE.get() * (1 + 0.04f * (float) Math.sin(time * 2));
            Vec3 ground = ground(p, at);
            if (ground != null) {
                float a = Mth.clamp(1 - (float) (at.y - ground.y) / 3, 0, 1);
                Fx.flat(Fx.DISC, ground.x, ground.y + 0.02, ground.z, r, Draw.alpha(FEET_COLOR.color(), 0.85f * a));
                for (int i = 0; i < 3; i++) {
                    double b = time * 1.3 + i * Math.PI * 2 / 3;
                    Fx.flat(Fx.SPARK, ground.x + Math.cos(b) * r * 0.93, ground.y + 0.03, ground.z + Math.sin(b) * r * 0.93, 0.22f * r, Draw.alpha(Draw.mix(FEET_COLOR.color(i * 0.2f), 0xFFFFFFFF, 0.4f), a));
                }
            }
        }
        boolean upright = p.getPose() == Pose.STANDING || p.getPose() == Pose.CROUCHING;
        if (!outside || !upright) {
            return;
        }
        boolean low = p.getPose() == Pose.CROUCHING;
        float body = Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot) * Mth.DEG_TO_RAD, head = Mth.rotLerp(pt, p.yHeadRotO, p.yHeadRot) * Mth.DEG_TO_RAD;
        float pitch = Mth.lerp(pt, p.xRotO, p.getXRot()) * Mth.DEG_TO_RAD;
        Vec3 look = new Vec3(-Math.sin(head), 0, Math.cos(head)), left = new Vec3(Math.cos(head), 0, Math.sin(head));
        // Głowa obraca się w szyi, więc rzeczy nad nią przechylają się razem z nią.
        Vec3 neck = at.add(0, low ? 1.2 : 1.45, 0), axis = look.scale(Math.sin(pitch)).add(0, Math.cos(pitch), 0), ahead = look.scale(Math.cos(pitch)).add(0, -Math.sin(pitch), 0);
        if (on("wings") && !p.isFallFlying()) {
            wings(p, at, body, low, pt, dt);
        }
        if (on("hat")) {
            hat(neck.add(axis.scale(0.50)), axis, ahead, left, time);
        }
        if (on("halo")) {
            float float_ = 0.02f * (float) Math.sin(time * 1.8);
            halo(neck.add(axis.scale(0.62 + HALO_HEIGHT.get() + float_ + (on("hat") ? HAT_TALL.get() * 0.8 : 0))), axis, ahead, left, time);
        }
    }

    private static Vec3 ground(LocalPlayer p, Vec3 at) {
        if (p.onGround()) {
            return at;
        }
        HitResult h = p.level().clip(new net.minecraft.world.level.ClipContext(at.add(0, 0.1, 0), at.add(0, -3, 0),
            net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
        return h.getType() == HitResult.Type.MISS ? null : h.getLocation();
    }

    private static void wings(LocalPlayer p, Vec3 at, float body, boolean low, float pt, float dt) {
        float speed = (float) Math.min(1, p.getDeltaMovement().multiply(1, p.onGround() ? 0 : 0.6, 1).length() * 4);
        move += (speed - move) * Math.min(1, dt * 5);
        flap += dt * (1.6f + 7f * move) * WING_SPEED.get();
        boolean butterfly = WING_STYLE.index() == 1;
        Fx.Look tex = butterfly ? Fx.BUTTERFLY : Fx.WING;
        double root = butterfly ? 0.53 : 0.62, s = (butterfly ? 1.15 : 1.45) * WING_SIZE.get();
        Vec3 fwd = new Vec3(-Math.sin(body), 0, Math.cos(body)), left = new Vec3(Math.cos(body), 0, Math.sin(body));
        Vec3 up = low ? new Vec3(0, 0.88, 0).add(fwd.scale(0.47)) : new Vec3(0, 1, 0);
        Vec3 base = at.add(0, low ? 1.0 : 1.22, 0).subtract(fwd.scale(low ? 0.30 : 0.19));
        double open = Math.toRadians((butterfly ? 34 : 24) + (butterfly ? 26 : 18) * Math.sin(flap) * (0.35 + 0.65 * move)), lift = 0.10 * Math.sin(flap - 0.8) * (0.4 + move);
        int in = Draw.alpha(WING_COLOR.color(), 0.95f), out = Draw.alpha(WING_TIP.color(0.25f), 0.95f);
        for (int k = -1; k <= 1; k += 2) {
            Vec3 along = left.scale(k * Math.cos(open)).subtract(fwd.scale(Math.sin(open))).add(0, lift, 0);
            Vec3 o = base.add(left.scale(k * 0.05));
            Vec3 a = o.add(along.scale(-0.04 * s)).add(up.scale(root * s)), b = o.add(along.scale(0.96 * s)).add(up.scale(root * s));
            Vec3 c = o.add(along.scale(0.96 * s)).add(up.scale((root - 1) * s)), d = o.add(along.scale(-0.04 * s)).add(up.scale((root - 1) * s));
            Fx.quad(tex, a, b, c, d, in, out, out, in);
        }
    }

    private static Vec3 turn(Vec3 a, Vec3 b, double t) {
        return a.scale(Math.cos(t)).add(b.scale(Math.sin(t)));
    }

    private static void halo(Vec3 at, Vec3 axis, Vec3 ahead, Vec3 left, double time) {
        float r = 0.36f * HALO_SIZE.get();
        int style = HALO_STYLE.index(), n = 40;
        // Pierścień z grubością: mocny środek i miękka poświata po obu stronach.
        for (int ring = 0; ring < (style == 1 ? 2 : 1); ring++) {
            float rr = r * (1 + ring * 0.32f);
            Vec3 c = at.add(axis.scale(-ring * 0.05));
            for (int i = 0; i < n; i++) {
                double t0 = i * Math.PI * 2 / n, t1 = (i + 1) * Math.PI * 2 / n;
                Vec3 d0 = turn(ahead, left, t0), d1 = turn(ahead, left, t1);
                int k0 = HALO_COLOR.color(i / (float) n), k1 = HALO_COLOR.color((i + 1) / (float) n);
                strip(c, d0, d1, rr - 0.022, rr + 0.022, Draw.mix(k0, 0xFFFFFFFF, 0.55f), Draw.mix(k1, 0xFFFFFFFF, 0.55f), Draw.mix(k0, 0xFFFFFFFF, 0.55f), Draw.mix(k1, 0xFFFFFFFF, 0.55f));
                strip(c, d0, d1, rr + 0.022, rr + 0.11, Draw.alpha(k0, 0.55f), Draw.alpha(k1, 0.55f), Draw.alpha(k0, 0), Draw.alpha(k1, 0));
                strip(c, d0, d1, rr - 0.022, rr - 0.10, Draw.alpha(k0, 0.55f), Draw.alpha(k1, 0.55f), Draw.alpha(k0, 0), Draw.alpha(k1, 0));
            }
        }
        if (style == 2) {
            for (int i = 0; i < 6; i++) {
                Vec3 s = at.add(turn(ahead, left, time * 0.8 + i * Math.PI / 3).scale(r));
                Fx.sprite(Fx.STAR, s.x, s.y, s.z, 0.15f + 0.03f * (float) Math.sin(time * 3 + i), 0, Draw.mix(HALO_COLOR.color(i / 6f), 0xFFFFFFFF, 0.5f));
            }
        }
    }

    private static void strip(Vec3 c, Vec3 d0, Vec3 d1, double r0, double r1, int a0, int a1, int b0, int b1) {
        Fx.solid(c.add(d0.scale(r0)), c.add(d0.scale(r1)), c.add(d1.scale(r1)), c.add(d1.scale(r0)), a0, b0, b1, a1);
    }

    private static void hat(Vec3 at, Vec3 axis, Vec3 ahead, Vec3 left, double time) {
        double r = HAT_SIZE.get();
        Vec3 top = at.add(axis.scale(HAT_TALL.get()));
        float a = HAT_ALPHA.get();
        int n = 48;
        for (int i = 0; i < n; i++) {
            double t0 = i * Math.PI * 2 / n + time * 0.5, t1 = t0 + Math.PI * 2 / n;
            Vec3 d0 = turn(ahead, left, t0), d1 = turn(ahead, left, t1);
            // Jaśniejsze pasma udają odbicia światła na szkle.
            float s0 = 0.5f + 0.5f * (float) Math.cos(i * Math.PI * 6 / n), s1 = 0.5f + 0.5f * (float) Math.cos((i + 1) * Math.PI * 6 / n);
            int k0 = Draw.mix(HAT_COLOR.color(i / (float) n), 0xFFFFFFFF, 0.45f * s0), k1 = Draw.mix(HAT_COLOR.color((i + 1) / (float) n), 0xFFFFFFFF, 0.45f * s1);
            int peak = Draw.alpha(Draw.mix(HAT_COLOR.color(), 0xFFFFFFFF, 0.6f), a);
            Vec3 e0 = at.add(d0.scale(r)), e1 = at.add(d1.scale(r));
            Fx.solid(top, e0, e1, top, peak, Draw.alpha(k0, a * 0.62f), Draw.alpha(k1, a * 0.62f), peak);
            strip(at, d0, d1, r - 0.018, r + 0.012, Draw.alpha(Draw.mix(k0, 0xFFFFFFFF, 0.5f), a), Draw.alpha(Draw.mix(k1, 0xFFFFFFFF, 0.5f), a), Draw.alpha(Draw.mix(k0, 0xFFFFFFFF, 0.5f), a), Draw.alpha(Draw.mix(k1, 0xFFFFFFFF, 0.5f), a));
        }
    }

    private static void orbit(Vec3 at, float tall, double time) {
        int n = ORBIT_COUNT.index(), shape = ORBIT_SHAPE.index();
        double sp = ORBIT_SPEED.get() * 2.1;
        for (int i = 0; i < n; i++) {
            double phase = i * Math.PI * 2 / n;
            for (int k = ORBIT_TAIL.on() ? 13 : 0; k >= 0; k--) {
                double t = time * sp - k * 0.075, a = t + phase, fade = 1 - k / 14.0;
                double x = at.x + Math.cos(a) * 0.82, z = at.z + Math.sin(a) * 0.82, y = at.y + tall * (0.52 + 0.42 * Math.sin(t * 0.55 + phase * 1.7));
                int c = ORBIT_COLOR.color(i / (float) n);
                if (k == 0) {
                    Fx.sprite(Fx.GLOW, x, y, z, 0.3f, 0, Draw.alpha(c, 0.5f));
                    Fx.sprite(Fx.shape(shape), x, y, z, shape < 2 ? 0.24f : 0.12f, shape == 2 ? 0 : (float) time, Draw.mix(c, 0xFFFFFFFF, 0.35f));
                } else {
                    Fx.sprite(Fx.GLOW, x, y, z, (float) (0.13 * fade + 0.03), 0, Draw.alpha(c, (float) (0.6 * fade * fade)));
                }
            }
        }
    }

    // Ślady i fale

    private static void ribbon(Vec3 at, LocalPlayer p, float pt) {
        long now = System.currentTimeMillis(), life = Math.round(TRAIL_TIME.get() * 1000);
        if (!on("trail") || TRAIL_STYLE.index() != 0) {
            TRAIL.clear();
            return;
        }
        if (!TRAIL.isEmpty() && TRAIL.peekLast().at.distanceTo(at) > 8) {
            TRAIL.clear();
        }
        if (TRAIL.isEmpty() || TRAIL.peekLast().at.distanceToSqr(at) > 0.004) {
            TRAIL.add(new Mark(at, now));
        }
        while (!TRAIL.isEmpty() && now - TRAIL.peek().time > life) {
            TRAIL.poll();
        }
        Mark last = null;
        double tall = p.getBbHeight() * 0.86 * Math.min(1, TRAIL_SIZE.get()), low = 0.08;
        int i = 0;
        for (Mark m : TRAIL) {
            if (last != null) {
                float f0 = 1 - (now - last.time) / (float) life, f1 = 1 - (now - m.time) / (float) life;
                int c0 = TRAIL_COLOR.color(i * 0.012f), c1 = TRAIL_COLOR.color((i + 1) * 0.012f);
                Vec3 a = last.at.add(0, low, 0), b = m.at.add(0, low, 0);
                double h0 = tall * (0.3 + 0.7 * f0), h1 = tall * (0.3 + 0.7 * f1);
                Fx.solid(a, a.add(0, h0, 0), b.add(0, h1, 0), b, Draw.alpha(c0, 0.62f * f0), Draw.alpha(c0, 0.10f * f0), Draw.alpha(c1, 0.10f * f1), Draw.alpha(c1, 0.62f * f1));
                Vec3 e0 = a.add(0, h0, 0), e1 = b.add(0, h1, 0);
                Fx.solid(e0, e0.add(0, 0.03, 0), e1.add(0, 0.03, 0), e1, Draw.alpha(Draw.mix(c0, 0xFFFFFFFF, 0.5f), f0), Draw.alpha(c0, 0.6f * f0), Draw.alpha(c1, 0.6f * f1), Draw.alpha(Draw.mix(c1, 0xFFFFFFFF, 0.5f), f1));
            }
            last = m;
            i++;
        }
    }

    private static void rings() {
        long now = System.currentTimeMillis();
        RINGS.removeIf(r -> now - r.born > 650);
        for (Ring r : RINGS) {
            float t = (now - r.born) / 650f, grow = 1 - (1 - t) * (1 - t) * (1 - t), a = (1 - t) * (1 - t);
            int c = r.color.color(t * 0.3f);
            if (r.flat) {
                Fx.flat(Fx.RING, r.at.x, r.at.y, r.at.z, r.size * (0.2f + grow), Draw.alpha(c, a));
                Fx.flat(Fx.DISC, r.at.x, r.at.y + 0.005, r.at.z, r.size * (0.1f + 0.7f * grow), Draw.alpha(c, a * 0.6f));
            } else {
                Fx.sprite(Fx.RING, r.at.x, r.at.y, r.at.z, r.size * (0.2f + grow), 0, Draw.alpha(c, a));
                Fx.sprite(Fx.GLOW, r.at.x, r.at.y, r.at.z, r.size * (0.9f - 0.4f * t), 0, Draw.alpha(c, a * 0.5f));
            }
        }
    }

    // Obrys bloku

    private static void block(Minecraft mc, float dt) {
        AABB want = null;
        if (on("outline") && mc.hitResult instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK) {
            var shape = mc.level.getBlockState(h.getBlockPos()).getShape(mc.level, h.getBlockPos());
            if (!shape.isEmpty()) {
                want = shape.bounds().move(h.getBlockPos()).inflate(0.003);
            }
        }
        bold += ((want != null ? 1 : 0) - bold) * Math.min(1, dt * 14);
        if (want != null) {
            if (box == null || !LINE_SMOOTH.on() || box.getCenter().distanceTo(want.getCenter()) > 4) {
                box = want;
            } else {
                double k = 1 - Math.exp(-dt * 22);
                box = new AABB(Mth.lerp(k, box.minX, want.minX), Mth.lerp(k, box.minY, want.minY), Mth.lerp(k, box.minZ, want.minZ),
                    Mth.lerp(k, box.maxX, want.maxX), Mth.lerp(k, box.maxY, want.maxY), Mth.lerp(k, box.maxZ, want.maxZ));
            }
        }
        if (bold < 0.02f || box == null) {
            box = want == null ? null : box;
            return;
        }
        // Grubość rośnie z odległością, żeby linia nie znikała daleko od gracza.
        double w = 0.004 * LINE_WIDTH.get() * (0.6 + 0.14 * box.getCenter().distanceTo(Fx.cam));
        double[] x = {box.minX, box.maxX}, y = {box.minY, box.maxY}, z = {box.minZ, box.maxZ};
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                beam(x[0] - w, y[i] - w, z[j] - w, x[1] + w, y[i] + w, z[j] + w);
                beam(x[i] - w, y[0] - w, z[j] - w, x[i] + w, y[1] + w, z[j] + w);
                beam(x[i] - w, y[j] - w, z[0] - w, x[i] + w, y[j] + w, z[1] + w);
            }
        }
        if (LINE_FILL.get() > 0.01f) {
            float pulse = 1 + 0.25f * (float) Math.sin(System.currentTimeMillis() % 100000 / 420.0);
            int c = Draw.alpha(LINE_COLOR.color(), LINE_FILL.get() * bold * pulse);
            cube(x[0], y[0], z[0], x[1], y[1], z[1], c, Draw.alpha(c, 0.45f));
        }
    }

    private static void beam(double x0, double y0, double z0, double x1, double y1, double z1) {
        int a = Draw.alpha(LINE_COLOR.color(0), bold), b = Draw.alpha(LINE_COLOR.color(0.2f), bold);
        cube(x0, y0, z0, x1, y1, z1, a, b);
    }

    private static void cube(double x0, double y0, double z0, double x1, double y1, double z1, int up, int down) {
        Vec3 a = new Vec3(x0, y0, z0), b = new Vec3(x1, y0, z0), c = new Vec3(x1, y0, z1), d = new Vec3(x0, y0, z1);
        Vec3 e = new Vec3(x0, y1, z0), f = new Vec3(x1, y1, z0), g = new Vec3(x1, y1, z1), h = new Vec3(x0, y1, z1);
        Fx.solid(a, b, c, d, down, down, down, down);
        Fx.solid(e, f, g, h, up, up, up, up);
        Fx.solid(a, b, f, e, down, down, up, up);
        Fx.solid(d, c, g, h, down, down, up, up);
        Fx.solid(a, d, h, e, down, down, up, up);
        Fx.solid(b, c, g, f, down, down, up, up);
    }
}

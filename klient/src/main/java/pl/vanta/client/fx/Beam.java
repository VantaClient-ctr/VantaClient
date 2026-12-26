package pl.vanta.client.fx;

import net.minecraft.world.phys.Vec3;
import pl.vanta.client.gui.Draw;

/** Słup światła zwrócony do kamery, coraz słabszy ku górze. */
public final class Beam {
    private Beam() {}

    /** Ustawia kamerę, gdy efekty gracza nic wcześniej nie rysowały. */
    public static boolean ready(net.minecraft.client.Camera camera) {
        Fx.begin(camera);
        return true;
    }

    public static void draw(Vec3 at, double wide, double tall, int color, float alpha) {
        Vec3 d = at.subtract(Fx.cam);
        double len = Math.max(0.01, Math.hypot(d.x, d.z));
        Vec3 side = new Vec3(-d.z / len, 0, d.x / len), up = new Vec3(0, tall, 0);
        int full = Draw.alpha(color, alpha), none = color & 0xFFFFFF, core = Draw.alpha(Draw.mix(color, 0xFFFFFFFF, 0.6f), alpha);
        for (int k = -1; k <= 1; k += 2) {
            Vec3 out = at.add(side.scale(wide * k)), thin = at.add(side.scale(wide * 0.25 * k));
            Fx.solid(at, out, out.add(up), at.add(up), full, none, none, none);
            Fx.solid(at, thin, thin.add(up), at.add(up), core, core, none, none);
        }
    }
}

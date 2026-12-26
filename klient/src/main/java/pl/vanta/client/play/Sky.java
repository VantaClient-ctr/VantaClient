package pl.vanta.client.play;

import net.minecraft.client.Camera;
import net.minecraft.world.level.material.FogType;
import org.joml.Vector4f;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

import static pl.vanta.client.Feature.*;

/** Godzina, pogoda i kolory nieba wybrane w menu. */
public final class Sky {
    private Sky() {}

    public static long time(long real) {
        if (Vanta.config == null || !Vanta.config.on("time")) {
            return real;
        }
        // W grze doba zaczyna się o szóstej rano. Numer dnia zostaje prawdziwy.
        double hour = TIME.get() + (TIME_RUN.on() ? System.currentTimeMillis() % 120000 / 120000.0 * 24 : 0);
        return Math.floorDiv(real, 24000L) * 24000 + Math.floorMod(Math.round((hour - 6) * 1000), 24000L);
    }

    /** Numer wybranej pogody albo -1, gdy zostaje prawdziwa. */
    public static int weather() {
        return Vanta.config != null && Vanta.config.on("weather") ? WEATHER.index() : -1;
    }

    /** Ciemne niebo zostaje ciemne: kolor przyjmuje jasność pory dnia. */
    private static int blend(int real, int want) {
        int top = Math.max(real >> 16 & 255, Math.max(real >> 8 & 255, real & 255));
        return Draw.mix(real, 0xFF000000 | Draw.mix(0xFF000000, want, top / 255f) & 0xFFFFFF, SKY_POWER.get());
    }

    public static int sky(int real) {
        return Vanta.config.on("sky") ? blend(real | 0xFF000000, SKY_COLOR.color()) : real;
    }

    public static Vector4f fog(Camera camera, Vector4f real) {
        if (!Vanta.config.on("sky") || camera.getFluidInCamera() != FogType.NONE) {
            return real;
        }
        int c = 0xFF000000 | Math.round(Math.clamp(real.x, 0f, 1f) * 255) << 16 | Math.round(Math.clamp(real.y, 0f, 1f) * 255) << 8 | Math.round(Math.clamp(real.z, 0f, 1f) * 255);
        c = blend(c, FOG_COLOR.color(0.2f));
        return new Vector4f((c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f, real.w);
    }
}

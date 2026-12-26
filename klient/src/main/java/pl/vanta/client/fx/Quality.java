package pl.vanta.client.fx;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

/** Pilnuje płynności: gdy FPS spada poniżej celu, efekty Vanty same się zmniejszają. */
public final class Quality {
    private static final int N = 240;
    private static final float[] TIMES = new float[N];
    private static int at, filled, ticks;
    private static long last;
    private static float level = 1;

    private Quality() {}

    public static float level() {
        return level;
    }

    /** Woła się raz na klatkę. */
    public static void frame() {
        long now = System.nanoTime();
        if (last != 0 && now - last < 1_000_000_000L) {
            TIMES[at = (at + 1) % N] = (now - last) / 1e6f;
            filled = Math.min(N, filled + 1);
        }
        last = now;
    }

    /** Czas klatki sprzed `back` klatek, w milisekundach. */
    public static float time(int back) {
        return back >= filled ? 0 : TIMES[Math.floorMod(at - back, N)];
    }

    /** FPS liczony z najgorszych klatek. To on pokazuje ścięcia. */
    public static int worst() {
        if (filled < 30) {
            return 0;
        }
        float[] s = java.util.Arrays.copyOf(TIMES, filled);
        java.util.Arrays.sort(s);
        return Math.round(1000 / Math.max(0.1f, s[(int) (filled * 0.98f)]));
    }

    public static void tick(Minecraft mc) {
        if (++ticks % 10 != 0) {
            return;
        }
        if (!Vanta.config.on("auto") || mc.level == null || mc.screen != null) {
            level = Vanta.config.on("auto") ? level : 1;
            return;
        }
        // Cel nie może być wyższy niż limit FPS ustawiony w grze.
        float want = Math.min(Feature.AUTO_FPS.get(), mc.options.framerateLimit().get() * 0.92f);
        float ratio = mc.getFps() / Math.max(1, want);
        level = Mth.clamp(level + (ratio < 0.97f ? -0.12f : ratio > 1.15f ? 0.05f : 0), 0.2f, 1);
    }
}

package pl.vanta.client;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/** Pomiar czasu części klienta. Raz na minutę zostawia w dzienniku krótkie podsumowanie. */
public final class Perf {
    /** Dokładny pomiar do testów: każda część od razu wysyła swoje rysunki do karty. */
    public static final boolean EXACT = Boolean.getBoolean("vanta.perf");
    private static final Map<String, long[]> SUM = new HashMap<>();

    private Perf() {}

    public static long start() {
        return System.nanoTime();
    }

    public static void stop(String name, long from) {
        long[] s = SUM.computeIfAbsent(name, k -> new long[2]);
        s[0] += System.nanoTime() - from;
        s[1]++;
    }

    public static void reset() {
        SUM.clear();
    }

    public static String report() {
        StringBuilder b = new StringBuilder();
        new TreeMap<>(SUM).forEach((k, v) -> b.append(String.format(java.util.Locale.ROOT, " %s=%.3fms(x%d)", k, v[0] / 1e6 / v[1], v[1])));
        return b.toString();
    }

    private static int ticks, seconds;
    private static long fps;

    public static void tick(net.minecraft.client.Minecraft mc) {
        if (EXACT || mc.level == null || mc.isPaused() || !mc.isWindowActive()) {
            return;
        }
        if (++ticks % 20 == 0) {
            fps += mc.getFps();
            if (++seconds == 60) {
                Vanta.LOG.info("Wydajność: średnio {} FPS, najsłabsze klatki {} FPS,{}", fps / 60, pl.vanta.client.fx.Quality.worst(), report());
                fps = seconds = 0;
                reset();
            }
        }
    }
}

package pl.vanta.client;

import java.util.Map;
import java.util.TreeMap;

/** Pomiar czasu części klienta. Działa tylko w testach, z -Dvanta.perf=true. */
public final class Perf {
    public static final boolean ON = Boolean.getBoolean("vanta.perf");
    private static final Map<String, long[]> SUM = new TreeMap<>();

    private Perf() {}

    public static long start() {
        return ON ? System.nanoTime() : 0;
    }

    public static void stop(String name, long from) {
        if (ON) {
            long[] s = SUM.computeIfAbsent(name, k -> new long[2]);
            s[0] += System.nanoTime() - from;
            s[1]++;
        }
    }

    public static void reset() {
        SUM.clear();
    }

    public static String report() {
        StringBuilder b = new StringBuilder();
        SUM.forEach((k, v) -> b.append(String.format(java.util.Locale.ROOT, " %s=%.3fms(x%d)", k, v[0] / 1e6 / v[1], v[1])));
        return b.toString();
    }
}

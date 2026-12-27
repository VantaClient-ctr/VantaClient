package pl.vanta.client.play;

import java.util.Locale;

/** Serwer wysyła godzinę co 20 swoich taktów, więc odstęp między nimi zdradza jego prędkość. */
public final class Tps {
    private static final double[] LAST = new double[8];
    private static int n;
    private static long at;

    private Tps() {}

    public static void packet() {
        long now = System.nanoTime();
        double s = (now - at) / 1e9;
        at = now;
        if (s > 0.2 && s < 20) {
            LAST[n++ % LAST.length] = Math.min(20, 20 / s);
        }
    }

    public static String show() {
        int c = Math.min(n, LAST.length);
        double sum = 0;
        for (int i = 0; i < c; i++) {
            sum += LAST[i];
        }
        return c == 0 ? "TPS: mierzę" : String.format(Locale.ROOT, "%.1f", sum / c).replace('.', ',') + " TPS";
    }
}

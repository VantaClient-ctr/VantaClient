package pl.vanta.client.hud;

import java.util.ArrayDeque;

/** Kliknięcia z ostatniej sekundy, osobno dla lewego i prawego przycisku. */
public final class Clicks {
    private static final ArrayDeque<Long> LEFT = new ArrayDeque<>(), RIGHT = new ArrayDeque<>();

    private Clicks() {}

    public static void add(int button) {
        if (button == 0 || button == 1) {
            (button == 0 ? LEFT : RIGHT).add(System.currentTimeMillis());
        }
    }

    public static int count(int button) {
        ArrayDeque<Long> q = button == 0 ? LEFT : RIGHT;
        long limit = System.currentTimeMillis() - 1000;
        while (!q.isEmpty() && q.peek() < limit) {
            q.poll();
        }
        return q.size();
    }
}

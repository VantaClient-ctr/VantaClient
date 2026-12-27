package pl.vanta.client.gui;

import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/** Płynne przejścia: każda nazwa pamięta swoją wartość od 0 do 1. */
public final class Motion {
    private final Map<String, Float> values = new HashMap<>();
    private long frame;
    public float dt;

    public void frame() {
        long now = System.nanoTime();
        dt = frame == 0 ? 0.016f : Math.min(0.1f, (now - frame) / 1e9f);
        frame = now;
    }

    public float to(String key, boolean on) {
        return to(key, on, 14);
    }

    public float to(String key, boolean on, float speed) {
        float v = values.getOrDefault(key, on ? 1f : 0f);
        v += ((on ? 1 : 0) - v) * (1 - (float) Math.exp(-dt * speed));
        values.put(key, v);
        return v;
    }

    /** Ostatnia wartość bez przesuwania, dla kolejnych przejść tego samego elementu. */
    public float get(String key, boolean on) {
        return values.getOrDefault(key, on ? 1f : 0f);
    }

    public static float out(long since, float ms) {
        float t = Mth.clamp((System.currentTimeMillis() - since) / ms, 0, 1);
        return 1 - (float) Math.pow(1 - t, 4);
    }

    public static boolean in(double mx, double my, float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }
}

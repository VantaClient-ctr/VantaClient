package pl.vanta.client;

import net.minecraft.util.Mth;

/** Smaki, czyli kolory klienta. Pierwsze pięć jest takie samo jak w launcherze. */
public record Flavor(String name, int tint) {
    public static final Flavor[] ALL = {
        new Flavor("Malina", 0xFFFF4D7A),
        new Flavor("Lód", 0xFF9EE6FF),
        new Flavor("Brzoskwinia", 0xFFFF9E5C),
        new Flavor("Mięta", 0xFF6BF2B8),
        new Flavor("Jeżyna", 0xFFAD85FF),
        new Flavor("Cytryna", 0xFFFFE066),
        new Flavor("Własny", 0),
        new Flavor("Tęcza", 0),
    };
    public static final int CUSTOM = 6, RAINBOW = 7;

    public static int hue(float h, float s, float v) {
        return 0xFF000000 | Mth.hsvToRgb(Mth.positiveModulo(h, 1f), s, v);
    }

    /** Kolor tęczy o danym przesunięciu, płynący w czasie. */
    public static int rainbow(float shift) {
        return hue((System.currentTimeMillis() % 8000) / 8000f + shift, 0.62f, 1);
    }

    public static int of(int i) {
        return switch (i) {
            case CUSTOM -> hue(Feature.HUE.get() / 360f, Feature.HUE_SAT.get(), 1);
            case RAINBOW -> rainbow(0);
            default -> ALL[Math.floorMod(i, ALL.length)].tint;
        };
    }
}

package pl.vanta.client;

/** Te same smaki co w launcherze. */
public record Flavor(String name, int tint) {
    public static final Flavor[] ALL = {
        new Flavor("Malina", 0xFFFF4D7A),
        new Flavor("Lód", 0xFF9EE6FF),
        new Flavor("Brzoskwinia", 0xFFFF9E5C),
        new Flavor("Mięta", 0xFF6BF2B8),
        new Flavor("Jeżyna", 0xFFAD85FF),
    };
}

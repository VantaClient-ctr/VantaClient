package pl.vanta.client;

import pl.vanta.client.gui.Icon;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Gotowy zestaw: co ma być włączone i z jakimi ustawieniami. */
public record Preset(String name, String about, String icon, int from, int to, List<String> on, Map<Setting, Integer> values) {
    private static final List<String> BASE = List.of("panel", "effects", "song", "lyrics", "zoom", "cape", "title", "loading", "backdrop", "buttons", "hotbar", "dark", "tooltip", "shulker", "worn", "lore", "outline");

    private static final List<String> KEEP = List.of("unlock", "auto", "far", "blocks", "dust", "still", "points", "stream", "stamp", "back", "wide", "tint");

    public static final List<Preset> ALL = List.of(
        new Preset("Domyślny", "Tak jak po zainstalowaniu", Icon.HOURGLASS_HIGH, 0xFFFF7A9C, 0xFFB31E4A, null, Map.of()),
        new Preset("PvP", "Celownik, combo i nic, co zasłania", Icon.SWORD, 0xFFFF6B5C, 0xFF8F1D2C,
            List.of("fps", "ping", "keys", "armor", "stock", "crosshair", "mark", "hits", "combo", "reach", "sound", "shake", "sprint", "fire", "swing"), Map.of()),
        new Preset("Visuale", "Zachód słońca, płatki i ciepłe niebo", Icon.FLOWER_LOTUS, 0xFFFFB36B, 0xFFB3447A,
            List.of("fps", "island", "time", "sky", "air", "vignette", "blur", "break", "hits", "wave", "trail", "orbit"),
            Map.of(Feature.AIR_KIND, 1, Feature.AIR_COLOR, 9, Feature.SKY_COLOR, 9, Feature.FOG_COLOR, 3)),
        new Preset("Anioł", "Skrzydła, aureola i gwiazdki", Icon.BUTTERFLY, 0xFFE9F2FF, 0xFF6C86C9,
            List.of("fps", "keys", "wings", "halo", "feet", "jump", "hits", "wave", "trail", "mark", "kill"),
            Map.of(Feature.HITS_SHAPE, 1, Feature.TRAIL_STYLE, 2, Feature.TRAIL_COLOR, 1, Feature.HITS_COLOR, 1)),
        new Preset("Zima", "Śnieg w powietrzu i kostki lodu", Icon.SNOWFLAKE, 0xFFBFEFFF, 0xFF2F6E9E,
            List.of("fps", "weather", "air", "hits", "break", "orbit", "sky"),
            Map.of(Feature.WEATHER, 2, Feature.AIR_KIND, 2, Feature.AIR_COLOR, 1, Feature.HITS_SHAPE, 5, Feature.HITS_COLOR, 6, Feature.BREAK_SHAPE, 4,
                Feature.BREAK_COLOR, 1, Feature.ORBIT_SHAPE, 5, Feature.ORBIT_COLOR, 6, Feature.SKY_COLOR, 6)),
        new Preset("Czysty ekran", "Tylko wygląd, bez napisów", Icon.EYE, 0xFFA9B4BF, 0xFF39424C, List.of("low"), Map.of()));

    /** Włącza zestaw i oddaje poprzedni stan, żeby dało się go cofnąć. */
    public Runnable apply() {
        Config c = Vanta.config;
        Map<String, Boolean> features = new HashMap<>(c.features);
        Map<String, Float> numbers = new HashMap<>(c.numbers);
        if (on == null) {
            c.features.keySet().removeIf(id -> !KEEP.contains(id));
        } else {
            // Wydajność i rzeczy osobiste zostają tak, jak ustawił je gracz.
            Consumer<Feature> set = f -> {
                if (!KEEP.contains(f.id())) {
                    c.features.put(f.id(), BASE.contains(f.id()) && !(f.id().equals("song") && on.contains("island")) || on.contains(f.id()));
                }
            };
            Feature.ALL.forEach(set);
        }
        values.forEach((s, v) -> s.set(v));
        c.save();
        return () -> {
            c.features = features;
            c.numbers = numbers;
            c.save();
        };
    }
}

package pl.vanta.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ustawienia zapisywane w config/vanta.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("vanta.json");

    /** Położenie jako część wolnego miejsca (0..1), żeby pasowało do każdej rozdzielczości. */
    public static final class Place {
        public float x, y;
        public float scale = 1;

        public Place() {}

        public Place(float x, float y) {
            this.x = x;
            this.y = y;
        }
    }

    public static final class Point {
        public String name = "", dimension = "";
        public int x, y, z, color;
    }

    /** Zapisany stan klienta. */
    public static final class Profile {
        public int flavor;
        public Map<String, Boolean> features = new HashMap<>();
        public Map<String, Place> places = new HashMap<>();
        public Map<String, Float> numbers = new HashMap<>();
        public Map<String, String> texts = new HashMap<>();
    }

    public int flavor = 0;
    public Map<String, Boolean> features = new HashMap<>();
    public Map<String, Place> places = new HashMap<>();
    public Map<String, Float> numbers = new HashMap<>();
    public Map<String, String> texts = new HashMap<>();
    /** Klawisze przypisane do funkcji, numery z GLFW. */
    public Map<String, Integer> keys = new HashMap<>();
    /** Punkty na mapie, osobno dla każdego świata i serwera. */
    public Map<String, List<Point>> points = new HashMap<>();
    /** Własne profile gracza i nazwa włączonego. */
    public Map<String, Profile> profiles = new java.util.LinkedHashMap<>();
    public String profile = "";
    /** Funkcje oznaczone gwiazdką. */
    public List<String> stars = new java.util.ArrayList<>();
    public boolean rows = false;
    /** Która wersja ustawień wydajności była już zastosowana. */
    public int tuned = 0;

    public boolean on(String id) {
        if (id.equals("tint")) {
            return flavor == Flavor.CUSTOM;
        }
        if (id.equals("unlock")) {
            return Speed.unlocked();
        }
        Boolean v = features.get(id);
        return v != null ? v : Feature.of(id).start();
    }

    public void toggle(String id) {
        if (id.equals("tint")) {
            flavor = on(id) ? 0 : Flavor.CUSTOM;
        } else if (id.equals("unlock")) {
            Speed.unlock(!on(id));
        } else {
            features.put(id, !on(id));
        }
        save();
    }

    public int tint() {
        return Flavor.of(flavor);
    }

    public static Config load() {
        try {
            if (Files.exists(FILE)) {
                Config c = GSON.fromJson(Files.readString(FILE), Config.class);
                if (c != null && c.features != null && c.places != null && c.numbers != null && c.texts != null && c.keys != null && c.points != null && c.profiles != null && c.profile != null && c.stars != null) {
                    return c;
                }
            }
        } catch (Exception e) {
            Vanta.LOG.warn("Nie udało się wczytać ustawień, używam domyślnych", e);
        }
        return new Config();
    }

    public void save() {
        // Zmiany od razu trafiają do włączonego własnego profilu.
        profiles.computeIfPresent(profile, (n, p) -> Profiles.snapshot());
        try {
            Path tmp = FILE.resolveSibling("vanta.json.tmp");
            Files.writeString(tmp, GSON.toJson(this));
            Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Vanta.LOG.warn("Nie udało się zapisać ustawień", e);
        }
    }
}

package pl.vanta.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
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

    public int flavor = 0;
    public Map<String, Boolean> features = new HashMap<>();
    public Map<String, Place> places = new HashMap<>();
    public Map<String, Float> numbers = new HashMap<>();
    public Map<String, String> texts = new HashMap<>();

    public boolean on(String id) {
        if (id.equals("tint")) {
            return flavor == Flavor.CUSTOM;
        }
        Boolean v = features.get(id);
        return v != null ? v : Feature.of(id).start();
    }

    public void toggle(String id) {
        if (id.equals("tint")) {
            flavor = on(id) ? 0 : Flavor.CUSTOM;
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
                if (c != null && c.features != null && c.places != null && c.numbers != null && c.texts != null) {
                    return c;
                }
            }
        } catch (Exception e) {
            Vanta.LOG.warn("Nie udało się wczytać ustawień, używam domyślnych", e);
        }
        return new Config();
    }

    public void save() {
        try {
            Path tmp = FILE.resolveSibling("vanta.json.tmp");
            Files.writeString(tmp, GSON.toJson(this));
            Files.move(tmp, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Vanta.LOG.warn("Nie udało się zapisać ustawień", e);
        }
    }
}

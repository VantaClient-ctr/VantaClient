package pl.vanta.client;

import com.google.gson.Gson;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** Własne profile: zapis, włączanie i kod do wysłania znajomemu. */
public final class Profiles {
    private static final Gson GSON = new Gson();
    private static final String START = "VANTA1.";
    /** Kod przychodzi od obcych, więc nie może się rozpakować do ogromnych rozmiarów. */
    private static final int LIMIT = 200_000;

    private Profiles() {}

    public static Config.Profile snapshot() {
        Config c = Vanta.config;
        Config.Profile p = new Config.Profile();
        p.flavor = c.flavor;
        p.features = new HashMap<>(c.features);
        p.numbers = new HashMap<>(c.numbers);
        p.texts = new HashMap<>(c.texts);
        c.places.forEach((id, at) -> p.places.put(id, copy(at)));
        return p;
    }

    private static Config.Place copy(Config.Place at) {
        Config.Place n = new Config.Place(at.x, at.y);
        n.scale = at.scale;
        return n;
    }

    public static Runnable use(Config.Profile p, String name) {
        Config c = Vanta.config;
        Config.Profile before = snapshot();
        String old = c.profile;
        put(p);
        c.profile = name;
        c.save();
        return () -> {
            c.profile = "";
            put(before);
            c.profile = old;
            c.save();
        };
    }

    private static void put(Config.Profile p) {
        Config c = Vanta.config;
        c.flavor = p.flavor;
        c.features = new HashMap<>(p.features);
        c.numbers = new HashMap<>(p.numbers);
        c.texts = new HashMap<>(p.texts);
        c.places = new HashMap<>();
        p.places.forEach((id, at) -> c.places.put(id, copy(at)));
    }

    /** Zapisuje obecny stan pod wolną nazwą i ją zwraca. */
    public static String save(String name, Config.Profile p) {
        String base = name.strip().isEmpty() ? "Mój profil" : name.strip(), n = base;
        for (int i = 2; taken(n); i++) {
            n = base + " " + i;
        }
        Vanta.config.profiles.put(n, p);
        return n;
    }

    private static boolean taken(String n) {
        return Vanta.config.profiles.containsKey(n) || Preset.ALL.stream().anyMatch(p -> p.name().equals(n));
    }

    public static String code() {
        try {
            var out = new ByteArrayOutputStream();
            try (var d = new DeflaterOutputStream(out)) {
                d.write(GSON.toJson(snapshot()).getBytes(StandardCharsets.UTF_8));
            }
            return START + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Odczytuje kod. Zwraca null, gdy to nie jest poprawny profil Vanty. */
    public static Config.Profile read(String code) {
        try {
            String s = code == null ? "" : code.strip();
            if (!s.startsWith(START) || s.length() > LIMIT) {
                return null;
            }
            byte[] raw;
            try (var in = new InflaterInputStream(new ByteArrayInputStream(Base64.getUrlDecoder().decode(s.substring(START.length()))))) {
                raw = in.readNBytes(LIMIT + 1);
            }
            Config.Profile p = raw.length > LIMIT ? null : GSON.fromJson(new String(raw, StandardCharsets.UTF_8), Config.Profile.class);
            return p == null ? null : clean(p);
        } catch (Exception e) {
            return null;
        }
    }

    /** Zostawia tylko to, co klient zna, i tylko rozsądne wartości. */
    private static Config.Profile clean(Config.Profile p) {
        Config.Profile out = new Config.Profile();
        out.flavor = Math.clamp(p.flavor, 0, Flavor.ALL.length - 1);
        Map<String, Setting> known = new HashMap<>();
        for (Feature f : Feature.ALL) {
            f.settings().forEach(s -> known.put(s.key, s));
            Boolean on = p.features == null ? null : p.features.get(f.id());
            if (on != null) {
                out.features.put(f.id(), on);
            }
            Config.Place at = p.places == null ? null : p.places.get(f.id());
            if (at != null && Float.isFinite(at.x + at.y + at.scale)) {
                Config.Place n = new Config.Place(Math.clamp(at.x, 0, 1), Math.clamp(at.y, 0, 1));
                n.scale = Math.clamp(at.scale, 0.5f, 3);
                out.places.put(f.id(), n);
            }
        }
        if (p.numbers != null) {
            p.numbers.forEach((k, v) -> {
                String base = k.endsWith(".hue") || k.endsWith(".tone") ? k.substring(0, k.lastIndexOf('.')) : k;
                if (v != null && Float.isFinite(v) && (known.containsKey(k) || known.containsKey(base))) {
                    out.numbers.put(k, v);
                }
            });
        }
        if (p.texts != null) {
            p.texts.forEach((k, v) -> {
                if (v != null && known.containsKey(k)) {
                    out.texts.put(k, v.substring(0, Math.min(80, v.length())));
                }
            });
        }
        return out;
    }
}

package pl.vanta.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import pl.vanta.client.Flavor;
import pl.vanta.client.Vanta;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Obrazki czytane prosto z pliku moda i przefarbowane na wybrany smak. Działają też, zanim gra wczyta zasoby. */
public final class Art {
    private static final int BASE = 0xFFFF4D7A;

    private static final class Smooth extends DynamicTexture {
        Smooth(NativeImage image, boolean repeat) {
            super(image);
            defaultBlur = true;
            setFilter(true, false);
            if (!repeat) {
                setClamp(true);
            }
        }
    }

    public static DynamicTexture smooth(NativeImage image) {
        return new Smooth(image, false);
    }

    public static NativeImage read(String name) throws java.io.IOException {
        try (InputStream in = Art.class.getResourceAsStream("/assets/vanta/textures/" + name + ".png")) {
            return NativeImage.read(in);
        }
    }

    private record Loaded(ResourceLocation id, int tint) {}

    private static final Map<String, Loaded> ALL = new HashMap<>();
    private static int wanted = BASE;
    private static long wantedAt;

    private Art() {}

    /** Kolor, w którym mają być obrazki. Czeka chwilę, żeby nie farbować przy każdym ruchu suwaka. */
    private static int tint(boolean first) {
        int now = Vanta.config.flavor == Flavor.RAINBOW ? BASE : Vanta.config.tint();
        if (now != wanted) {
            wanted = now;
            wantedAt = System.currentTimeMillis();
        }
        return first || System.currentTimeMillis() - wantedAt > 350 ? wanted : 0;
    }

    public static ResourceLocation colored(String name) {
        Loaded have = ALL.get(name);
        int tint = tint(have == null);
        return have != null && (tint == 0 || have.tint == tint) ? have.id : load(name, tint);
    }

    /** Biały obrazek, którego kolor podaje się przy rysowaniu. */
    public static ResourceLocation plain(String name) {
        Loaded have = ALL.get(name);
        return have != null ? have.id : load(name, BASE);
    }

    private static ResourceLocation load(String name, int tint) {
        ResourceLocation id = Vanta.id("dyn/" + name);
        try {
            NativeImage image = read(name);
            if (tint != BASE) {
                paint(image, tint);
            }
            Minecraft.getInstance().getTextureManager().register(id, new Smooth(image, false));
        } catch (Exception e) {
            Vanta.LOG.warn("Nie udało się wczytać obrazka {}", name, e);
        }
        ALL.put(name, new Loaded(id, tint));
        return id;
    }

    /** Rozdziela każdy piksel na szarość i czysty kolor, a kolor podmienia. */
    private static void paint(NativeImage image, int tint) {
        float r = tint >> 16 & 255, g = tint >> 8 & 255, b = tint & 255;
        float lo = Math.min(r, Math.min(g, b)), span = Math.max(1, Math.max(r, Math.max(g, b)) - lo);
        // Blade smaki zostają blade: część koloru wraca jako jasność.
        float pale = lo / 255f * 0.8f;
        float kr = (r - lo) / span * (1 - pale) + pale, kg = (g - lo) / span * (1 - pale) + pale, kb = (b - lo) / span * (1 - pale) + pale;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int c = image.getPixel(x, y);
                if (c >>> 24 == 0) {
                    continue;
                }
                int cr = c >> 16 & 255, cg = c >> 8 & 255, cb = c & 255;
                int min = Math.min(cr, Math.min(cg, cb)), pure = Math.max(cr, Math.max(cg, cb)) - min;
                image.setPixel(x, y, c & 0xFF000000 | clip(min + pure * kr) << 16 | clip(min + pure * kg) << 8 | clip(min + pure * kb));
            }
        }
    }

    private static int clip(float v) {
        return Math.min(255, Math.round(v));
    }
}

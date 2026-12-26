package pl.vanta.client.music;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import pl.vanta.client.Vanta;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Piosenka, którą launcher odczytał z systemu. */
public final class Music {
    /** Ten sam układ co w src/core/music.rs. */
    public static final class Track {
        public String title = "", artist = "", album = "", app = "";
        public boolean playing;
        public long duration, position, at;
        public int cover;
    }

    public static final ResourceLocation COVER = Vanta.id("cover");
    private static final Path DIR = FabricLoader.getInstance().getConfigDir();
    private static final Gson GSON = new Gson();
    private static Track track;
    private static long stamp;
    private static int ticks, cover = -1;
    private static boolean hasCover;

    private Music() {}

    /** `null`, gdy nic nie gra. */
    public static Track track() {
        return track == null || track.title.isBlank() ? null : track;
    }

    public static long position() {
        Track t = track;
        if (t == null) {
            return 0;
        }
        long p = t.position + (t.playing ? Math.max(0, System.currentTimeMillis() - t.at) : 0);
        return t.duration > 0 ? Math.min(p, t.duration) : p;
    }

    public static boolean hasCover() {
        return hasCover;
    }

    public static void tick(Minecraft mc) {
        if (++ticks % 5 != 0) {
            return;
        }
        Path file = DIR.resolve("vanta-music.json");
        try {
            if (!Files.exists(file)) {
                if (stamp != 0) {
                    stamp = 0;
                    set(null);
                }
                return;
            }
            long m = Files.getLastModifiedTime(file).toMillis();
            if (m != stamp) {
                stamp = m;
                set(GSON.fromJson(Files.readString(file), Track.class));
            }
        } catch (Exception e) {
            stamp = -1; // Plik był właśnie zapisywany, spróbujemy za chwilę.
        }
    }

    public static void set(Track t) {
        track = t;
        Lyrics.follow(track());
        if (t != null && t.cover != cover) {
            cover = t.cover;
            loadCover();
        }
    }

    private static void loadCover() {
        hasCover = false;
        Path file = DIR.resolve("vanta-cover.png");
        if (!Files.exists(file)) {
            return;
        }
        try (InputStream in = Files.newInputStream(file)) {
            DynamicTexture tex = new DynamicTexture(NativeImage.read(in));
            tex.setFilter(true, false);
            Minecraft.getInstance().getTextureManager().register(COVER, tex);
            hasCover = true;
        } catch (Exception e) {
            Vanta.LOG.debug("Okładka nie dała się wczytać", e);
        }
    }
}

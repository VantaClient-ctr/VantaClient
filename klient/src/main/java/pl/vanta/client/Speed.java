package pl.vanta.client;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.util.HashMap;
import java.util.Map;

/** Ustawienia gry, które najmocniej wpływają na FPS. */
public final class Speed {
    /** Gra uznaje tę wartość za brak limitu. */
    private static final int FREE = 260;

    private Speed() {}

    private static Options options() {
        return Minecraft.getInstance().options;
    }

    public static boolean unlocked() {
        Options o = options();
        return o != null && !o.enableVsync().get() && o.framerateLimit().get() >= FREE;
    }

    public static void unlock(boolean on) {
        Options o = options();
        o.enableVsync().set(!on);
        o.framerateLimit().set(on ? FREE : 120);
        o.save();
    }

    /** Przy pierwszym starcie nowej wersji zdejmuje blokadę FPS. Potem nic nie zmienia samo. */
    public static void first() {
        if (Vanta.config.tuned < 1) {
            Vanta.config.tuned = 1;
            unlock(true);
            Vanta.config.save();
        }
    }

    public enum Level { FAST, BALANCED, PRETTY }

    /** Ustawia grę i Vantę na raz. Zwraca sposób na cofnięcie. */
    public static Runnable apply(Level l) {
        Options o = options();
        Map<String, Boolean> features = new HashMap<>(Vanta.config.features);
        var old = new Object() {
            final GraphicsStatus graphics = o.graphicsMode().get();
            final CloudStatus clouds = o.cloudStatus().get();
            final ParticleStatus particles = o.particles().get();
            final boolean shadows = o.entityShadows().get(), ao = o.ambientOcclusion().get(), vsync = o.enableVsync().get();
            final int limit = o.framerateLimit().get(), blend = o.biomeBlendRadius().get(), view = o.renderDistance().get(), sim = o.simulationDistance().get();
        };
        boolean fast = l == Level.FAST, pretty = l == Level.PRETTY;
        o.graphicsMode().set(fast ? GraphicsStatus.FAST : GraphicsStatus.FANCY);
        o.cloudStatus().set(fast ? CloudStatus.OFF : pretty ? CloudStatus.FANCY : CloudStatus.FAST);
        o.particles().set(fast ? ParticleStatus.DECREASED : ParticleStatus.ALL);
        o.entityShadows().set(!fast);
        o.ambientOcclusion().set(!fast);
        o.biomeBlendRadius().set(fast ? 0 : pretty ? 3 : 1);
        o.renderDistance().set(fast ? 7 : pretty ? 16 : 10);
        o.simulationDistance().set(fast ? 5 : pretty ? 10 : 7);
        o.enableVsync().set(false);
        o.framerateLimit().set(FREE);
        put("hudrate", true);
        put("auto", !pretty);
        put("far", !pretty);
        put("blocks", !pretty);
        put("dust", fast);
        put("still", fast);
        if (fast) {
            put("blur", false);
        }
        done(o);
        return () -> {
            Vanta.config.features = features;
            o.graphicsMode().set(old.graphics);
            o.cloudStatus().set(old.clouds);
            o.particles().set(old.particles);
            o.entityShadows().set(old.shadows);
            o.ambientOcclusion().set(old.ao);
            o.biomeBlendRadius().set(old.blend);
            o.renderDistance().set(old.view);
            o.simulationDistance().set(old.sim);
            o.enableVsync().set(old.vsync);
            o.framerateLimit().set(old.limit);
            done(o);
        };
    }


    private static void put(String id, boolean on) {
        Vanta.config.features.put(id, on);
    }

    private static void done(Options o) {
        o.save();
        Vanta.config.save();
        var level = Minecraft.getInstance().levelRenderer;
        if (Minecraft.getInstance().level != null) {
            level.allChanged();
        }
    }
}

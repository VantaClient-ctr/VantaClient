package pl.vanta.client.play;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

import java.util.HashSet;
import java.util.Set;

/** Klawisze, które gracz przypisał do funkcji w menu. */
public final class Hotkeys {
    private static final Set<Integer> DOWN = new HashSet<>();

    private Hotkeys() {}

    public static String name(String id) {
        Integer k = Vanta.config.keys.get(id);
        return k == null ? "brak" : InputConstants.Type.KEYSYM.getOrCreate(k).getDisplayName().getString().toUpperCase();
    }

    public static void tick(Minecraft mc) {
        if (Vanta.config.keys.isEmpty()) {
            return;
        }
        long window = mc.getWindow().getWindow();
        Set<Integer> now = new HashSet<>();
        for (int k : Vanta.config.keys.values()) {
            if (InputConstants.isKeyDown(window, k)) {
                now.add(k);
            }
        }
        if (mc.screen == null && mc.player != null) {
            Vanta.config.keys.forEach((id, k) -> {
                if (now.contains(k) && !DOWN.contains(k) && Feature.ALL.stream().anyMatch(f -> f.id().equals(id))) {
                    Vanta.config.toggle(id);
                    mc.gui.setOverlayMessage(Component.literal(Feature.of(id).name() + (Vanta.config.on(id) ? ": włączone" : ": wyłączone")), false);
                }
            });
        }
        DOWN.clear();
        DOWN.addAll(now);
    }
}

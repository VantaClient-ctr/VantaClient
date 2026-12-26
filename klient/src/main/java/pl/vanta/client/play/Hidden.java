package pl.vanta.client.play;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;

import java.util.Locale;

/** Ukrywanie innych graczy. NPC z pluginów zostają. */
public final class Hidden {
    private Hidden() {}

    public static boolean is(Entity e) {
        return Vanta.config != null && e instanceof AbstractClientPlayer p && p != Minecraft.getInstance().player
            && Vanta.config.on("hide") && !npc(p);
    }

    /** Prawdziwe konta mają UUID w wersji 4, serwery offline w wersji 3, a pluginy NPC nadają wersję 2. */
    private static boolean npc(AbstractClientPlayer p) {
        if (p.getUUID().version() == 2) {
            return true;
        }
        String name = (p.getName().getString() + " " + p.getDisplayName().getString()).toUpperCase(Locale.ROOT);
        for (String w : Feature.NPC_WORDS.text().split(",")) {
            if (!w.isBlank() && name.contains(w.strip().toUpperCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}

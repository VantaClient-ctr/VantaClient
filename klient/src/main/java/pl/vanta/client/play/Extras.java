package pl.vanta.client.play;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.PrimedTnt;
import pl.vanta.client.Vanta;

/** Drobne podglądy, które gra ma już w sobie: hitboxy, granice chunków i czas do wybuchu. */
public final class Extras {
    private static boolean boxes, chunks, tnt;

    private Extras() {}

    public static void tick(Minecraft mc) {
        if (mc.level == null) {
            return;
        }
        // Przełączamy tylko przy zmianie, żeby F3+B i F3+G dalej działały.
        boolean b = Vanta.config.on("boxes");
        if (b != boxes) {
            mc.getEntityRenderDispatcher().setRenderHitBoxes(b);
            boxes = b;
        }
        boolean c = Vanta.config.on("chunks");
        if (c != chunks) {
            if (mc.debugRenderer.switchRenderChunkborder() != c) {
                mc.debugRenderer.switchRenderChunkborder();
            }
            chunks = c;
        }
        boolean t = Vanta.config.on("tnt");
        if (t || tnt) {
            for (var e : mc.level.entitiesForRendering()) {
                if (e instanceof PrimedTnt p) {
                    p.setCustomNameVisible(t);
                    p.setCustomName(!t ? null : Component.literal(String.format("%.1f s", p.getFuse() / 20f)).withStyle(p.getFuse() < 20 ? ChatFormatting.RED : ChatFormatting.WHITE));
                }
            }
        }
        tnt = t;
    }

    public static String pack(Minecraft mc) {
        String name = "Bez paczki";
        for (var p : mc.getResourcePackRepository().getSelectedPacks()) {
            if (p.getId().startsWith("file/")) {
                name = p.getTitle().getString();
            }
        }
        return name.length() > 26 ? name.substring(0, 25) + "…" : name;
    }
}

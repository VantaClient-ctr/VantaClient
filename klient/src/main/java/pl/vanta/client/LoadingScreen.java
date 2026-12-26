package pl.vanta.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import pl.vanta.client.gui.Draw;

import java.io.InputStream;

/** Logo, które napełnia się razem z ładowaniem gry. */
public final class LoadingScreen {
    private static final ResourceLocation GLASS = Vanta.id("boot/glass"), DRINK = Vanta.id("boot/drink");
    private static boolean ready;

    private LoadingScreen() {}

    /** Zasoby gry jeszcze się nie wczytały, więc obrazki bierzemy prosto z pliku moda. */
    private static void prepare() throws Exception {
        for (String n : new String[] {"glass", "drink"}) {
            try (InputStream in = LoadingScreen.class.getResourceAsStream("/assets/vanta/textures/logo_" + n + ".png")) {
                DynamicTexture t = new DynamicTexture(NativeImage.read(in));
                t.setFilter(true, false);
                Minecraft.getInstance().getTextureManager().register(n.equals("glass") ? GLASS : DRINK, t);
            }
        }
        ready = true;
    }

    public static void draw(GuiGraphics g, float progress, float alpha) {
        if (Vanta.config == null || !Vanta.config.on("loading") || alpha <= 0.01f) {
            return;
        }
        if (!ready) {
            try {
                prepare();
            } catch (Exception e) {
                Vanta.LOG.warn("Brak obrazków ekranu ładowania", e);
                Vanta.config.features.put("loading", false);
                return;
            }
        }
        int w = g.guiWidth(), h = g.guiHeight(), white = Draw.alpha(0xFFFFFFFF, alpha);
        g.fillGradient(0, 0, w, h, Draw.alpha(0xFF0A0B0E, alpha), Draw.alpha(0xFF020203, alpha));
        float size = Math.min(w, h) * 0.42f, x = (w - size) / 2, y = (h - size) / 2 - h * 0.03f;
        // Napój zajmuje na obrazku wysokość od 0,17 do 0,76.
        float level = 0.76f - 0.52f * Math.clamp(progress, 0f, 1f);
        int tint = Draw.mix(0xFFFFFFFF, Vanta.config.tint(), Vanta.config.flavor == 0 ? 0 : 1);
        Draw.image(g, DRINK, x, y, size, level, 1, Draw.alpha(tint, alpha));
        Draw.image(g, GLASS, x, y, size, 0, 1, white);
        float bw = size * 0.8f;
        Draw.round(g, (w - bw) / 2, y + size + 8, bw, 3, 1.5f, Draw.alpha(0x30FFFFFF, alpha));
        Draw.round(g, (w - bw) / 2, y + size + 8, bw * progress, 3, 1.5f, Draw.alpha(Vanta.config.tint(), alpha));
    }
}

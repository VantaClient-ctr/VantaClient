package pl.vanta.client.skin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import pl.vanta.client.Vanta;

/** Przyciemnia tła skrzyń i ekwipunku. Przedmioty i postać zostają w zwykłych kolorach. */
public final class Dark {
    public static final int LABEL = 4210752;
    private static boolean tinted;
    private static int paused;

    private Dark() {}

    public static boolean on() {
        return Vanta.config != null && Vanta.config.on("dark");
    }

    private static void color(GuiGraphics g, boolean dark) {
        g.flush();
        if (dark) {
            RenderSystem.setShaderColor(0.21f, 0.22f, 0.26f, 1);
        } else {
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    public static void begin(GuiGraphics g) {
        tinted = true;
        paused = 0;
        color(g, true);
    }

    public static void end(GuiGraphics g) {
        if (tinted) {
            tinted = false;
            color(g, false);
        }
    }

    public static void pause(GuiGraphics g) {
        if (tinted && paused++ == 0) {
            color(g, false);
        }
    }

    public static void resume(GuiGraphics g) {
        if (tinted && --paused == 0) {
            color(g, true);
        }
    }

    /** Ciemne podpisy na ciemnym tle byłyby niewidoczne. */
    public static int label(int c) {
        return (c & 0xFFFFFF) == LABEL && on() && Minecraft.getInstance().screen instanceof AbstractContainerScreen<?> ? 0xFFD5DBE1 : c;
    }
}

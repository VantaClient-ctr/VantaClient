package pl.vanta.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import pl.vanta.client.Setting;
import pl.vanta.client.play.Points;

/** Małe okienko do zapisania miejsca, w którym stoisz. */
public final class PointScreen extends Screen {
    private EditBox name;
    private int color = 4;

    public PointScreen() {
        super(Component.literal("Nowy punkt"));
    }

    private int x() {
        return width / 2 - 100;
    }

    private int y() {
        return height / 2 - 52;
    }

    @Override
    protected void init() {
        String old = name == null ? "" : name.getValue();
        name = new EditBox(font, x() + 12, y() + 28, 176, 18, Component.literal("Nazwa"));
        name.setMaxLength(24);
        name.setValue(old);
        name.setHint(Component.literal("Na przykład Dom"));
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(Component.literal("Zapisz punkt"), b -> save()).bounds(x() + 12, y() + 76, 176, 18).build());
    }

    private void save() {
        String n = name.getValue().strip();
        Points.add(n.isEmpty() ? "Punkt " + (Points.here().size() + 1) : n, Setting.swatch(color));
        onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x60050608);
        Draw.shadow(g, x(), y(), 200, 104, 16, 0xA0000000);
        Draw.glass(g, x(), y(), 200, 104, 14, 0);
        Draw.text(g, Draw.ui("Nowy punkt"), x() + 12, y() + 11, 1.15f, Draw.TEXT);
        String at = pl.vanta.client.Vanta.config.on("stream") ? "" : minecraft.player.getBlockX() + "  " + minecraft.player.getBlockY() + "  " + minecraft.player.getBlockZ();
        Component c = Draw.ui(at);
        Draw.text(g, c, x() + 188 - Draw.width(c) * 0.9f, y() + 13, 0.9f, Draw.DIM);
        for (int i = 1; i < 10; i++) {
            float cx = x() + 12 + (i - 0.5f) * 176 / 9f, cy = y() + 61;
            if (i == color) {
                Draw.round(g, cx - 8, cy - 8, 16, 16, 8, 0xFFFFFFFF);
                Draw.round(g, cx - 7, cy - 7, 14, 14, 7, 0xFF101216);
            }
            Draw.round(g, cx - 5.5f, cy - 5.5f, 11, 11, 5.5f, Setting.PALETTE[i]);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (my > y() + 50 && my < y() + 72 && mx > x() + 12 && mx < x() + 188) {
            color = Math.clamp((int) ((mx - x() - 12) / 176 * 9) + 1, 1, 9);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

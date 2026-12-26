package pl.vanta.client.hud;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.HitResult;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.play.Fight;

import static pl.vanta.client.Feature.*;

/** Własny celownik i znacznik trafienia. */
public final class Crosshair {
    private static float spread;

    private Crosshair() {}

    /** Zwraca prawdę, gdy zwykły celownik ma zniknąć. */
    public static boolean draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.getDebugOverlay().showDebugScreen() || mc.options.hideGui) {
            return false;
        }
        boolean first = mc.options.getCameraType().isFirstPerson(), own = Vanta.config.on("crosshair");
        if (first && own) {
            boolean enemy = CROSS_ENEMY.on() && mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.ENTITY;
            cross(g, mc, enemy ? 0xFFFF4040 : CROSS_COLOR.color());
        }
        long since = System.currentTimeMillis() - Fight.hitAt;
        if (first && Vanta.config.on("mark") && since < 260) {
            float t = since / 260f, s = MARK_SIZE.get();
            Draw.push(g);
            Draw.translate(g, g.guiWidth() / 2f, g.guiHeight() / 2f);
            g.pose().mulPose(Axis.ZP.rotationDegrees(45));
            arms(g, 4 + 3 * (1 - t), s, 1, Draw.alpha(MARK_COLOR.color(), 1 - t * t), true);
            Draw.pop(g);
        }
        return own;
    }

    private static void cross(GuiGraphics g, Minecraft mc, int color) {
        double speed = Math.hypot(mc.player.getX() - mc.player.xo, mc.player.getZ() - mc.player.zo) + (mc.player.onGround() ? 0 : 0.2);
        spread += ((CROSS_MOVE.on() ? (float) Math.min(7, speed * 18) : 0) - spread) * 0.18f;
        float size = CROSS_SIZE.get(), gap = CROSS_GAP.get() + spread, w = CROSS_WIDTH.get();
        int shape = CROSS_SHAPE.index();
        Draw.push(g);
        Draw.translate(g, g.guiWidth() / 2f, g.guiHeight() / 2f);
        if (shape == 4) {
            g.pose().mulPose(Axis.ZP.rotationDegrees(45));
        }
        for (int pass = CROSS_EDGE.on() ? 0 : 1; pass < 2; pass++) {
            float o = pass == 0 ? 0.5f : 0; // Ciemny obrys, żeby było widać na śniegu.
            int c = pass == 0 ? 0x90000000 : color;
            if (shape == 2) {
                float r = size + gap * 0.5f;
                int n = 36;
                for (int i = 0; i < n; i++) {
                    Draw.push(g);
                    g.pose().mulPose(Axis.ZP.rotationDegrees(i * 360f / n));
                    float len = (float) (2 * Math.PI * r / n) + 0.25f;
                    Draw.round(g, -len / 2 - o * 0.3f, -r - w / 2 - o, len + 0.6f * o, w + 2 * o, 0, c);
                    Draw.pop(g);
                }
            }
            if (CROSS_DOT.on() || shape == 3) {
                float d = shape == 3 ? w + 1 : w;
                Draw.round(g, -d / 2 - o, -d / 2 - o, d + 2 * o, d + 2 * o, shape == 3 ? d : 0, c);
            }
            if (shape != 2 && shape != 3) {
                arms(g, gap, size, w, c, shape != 1, o);
            }
        }
        Draw.pop(g);
    }

    private static void arms(GuiGraphics g, float gap, float size, float w, int c, boolean top) {
        arms(g, gap, size, w, c, top, 0);
    }

    private static void arms(GuiGraphics g, float gap, float size, float w, int c, boolean top, float o) {
        Draw.round(g, -gap - size - o, -w / 2 - o, size + 2 * o, w + 2 * o, 0, c);
        Draw.round(g, gap - o, -w / 2 - o, size + 2 * o, w + 2 * o, 0, c);
        Draw.round(g, -w / 2 - o, gap - o, w + 2 * o, size + 2 * o, 0, c);
        if (top) {
            Draw.round(g, -w / 2 - o, -gap - size - o, w + 2 * o, size + 2 * o, 0, c);
        }
    }
}

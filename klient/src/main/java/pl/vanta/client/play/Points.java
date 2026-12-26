package pl.vanta.client.play;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.phys.Vec3;
import pl.vanta.client.Config;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Własne punkty w świecie i miejsce ostatniej śmierci. */
public final class Points {
    private static final int RED = 0xFFFF5C5C;
    private static boolean dead;

    private Points() {}

    private static String world(Minecraft mc) {
        if (mc.getCurrentServer() != null) {
            return mc.getCurrentServer().ip;
        }
        var solo = mc.getSingleplayerServer();
        return solo == null ? "?" : "solo/" + solo.getWorldData().getLevelName();
    }

    /** Punkty z tego świata, ze wszystkich wymiarów. */
    public static List<Config.Point> here() {
        return Vanta.config.points.computeIfAbsent(world(Minecraft.getInstance()), k -> new ArrayList<>());
    }

    public static boolean near(Config.Point p) {
        return Minecraft.getInstance().level != null && p.dimension.equals(Minecraft.getInstance().level.dimension().location().toString());
    }

    public static double distance(Config.Point p) {
        return Minecraft.getInstance().player.position().distanceTo(new Vec3(p.x + 0.5, p.y, p.z + 0.5));
    }

    public static void add(String name, int color) {
        Minecraft mc = Minecraft.getInstance();
        Config.Point p = new Config.Point();
        p.name = name;
        p.color = color;
        p.dimension = mc.level.dimension().location().toString();
        p.x = mc.player.getBlockX();
        p.y = mc.player.getBlockY();
        p.z = mc.player.getBlockZ();
        here().add(p);
        Vanta.config.save();
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        boolean now = mc.player.isDeadOrDying();
        if (now && !dead && Vanta.config.on("points")) {
            here().removeIf(p -> p.color == RED && p.name.startsWith("Śmierć"));
            add("Śmierć " + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")), RED);
            mc.gui.getChat().addMessage(Component.literal(Vanta.config.on("stream") ? "Vanta zapisała miejsce śmierci jako punkt." :
                "Miejsce śmierci: " + mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()).withColor(RED & 0xFFFFFF));
        }
        dead = now;
    }

    public static void draw(Camera camera, float pt) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !Vanta.config.on("points") || mc.options.hideGui || here().isEmpty()) {
            return;
        }
        var buffers = mc.renderBuffers().bufferSource();
        Vec3 cam = camera.getPosition();
        for (Config.Point p : here()) {
            if (!near(p)) {
                continue;
            }
            Vec3 to = new Vec3(p.x + 0.5, p.y, p.z + 0.5).subtract(cam);
            double far = to.length();
            if (Feature.POINT_BEAM.on() && far < 160 && pl.vanta.client.fx.Beam.ready(camera)) {
                pl.vanta.client.fx.Beam.draw(new Vec3(p.x + 0.5, p.y, p.z + 0.5), 0.22, 40, p.color, 0.55f);
            }
            // Dalekie punkty rysujemy bliżej, bo inaczej ucięłaby je granica widoku.
            Vec3 up = to.add(0, 1.9, 0);
            double real = up.length(), shown = Math.min(real, 60);
            Vec3 at = real < 0.1 ? up : up.scale(shown / real);
            float size = (float) (0.0055 * Math.max(3, shown)) * Feature.POINT_SIZE.get() * 0.8f;
            PoseStack pose = new PoseStack();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(camera.rotation());
            pose.scale(size, -size, size);
            Component c = Component.literal(p.name + "  " + Math.round(far) + " m").withStyle(Style.EMPTY.withFont(Vanta.id("ui_big")));
            float w = mc.font.width(c);
            mc.font.drawInBatch(c, -w / 2, 0, Draw.mix(p.color, 0xFFFFFFFF, 0.35f), false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0xA0101216, 0xF000F0);
            // Tło zasłania litery z tego samego rysowania, więc napis idzie drugi raz na wierzch.
            pose.translate(0, 0, 0.05f);
            mc.font.drawInBatch(c, -w / 2, 0, Draw.mix(p.color, 0xFFFFFFFF, 0.35f), false, pose.last().pose(), buffers, Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        }
        buffers.endBatch();
    }
}

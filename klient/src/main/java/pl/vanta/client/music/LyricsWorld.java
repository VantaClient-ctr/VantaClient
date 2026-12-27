package pl.vanta.client.music;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import pl.vanta.client.Feature;
import pl.vanta.client.Vanta;
import pl.vanta.client.fx.Quality;
import pl.vanta.client.gui.Draw;
import pl.vanta.client.gui.LyricsEditor;
import pl.vanta.client.gui.VantaScreen;

import java.util.ArrayList;
import java.util.List;

/** Rysuje tekst piosenki w świecie gry. */
public final class LyricsWorld {
    private static final String[] FONTS = {"ui_big", "title_big", "caveat_big", "playfair_big", "oswald_big", null};
    private static final int[][] COLORS = {null, {0xFFFFD166, 0xFFFF4D2E}, {0xFF8BE9FF, 0xFF3D7BFF}, {0xFF7CFFCB, 0xFFB388FF},
        {0xFFFFF1B8, 0xFFE0A030}, {0xFFFFFFFF, 0xFFD6DEE6}};
    private static final int WRAP = 230, ROW = 15;
    /** Zdanie pokazywane w edytorze, gdy nic nie gra. */
    public static final List<Lyrics.Line> SAMPLE = Lyrics.parse("[00:00]Tak będzie wyglądał tekst piosenki\n[00:04]Zmień ustawienia i patrz na podgląd\n[00:08]", 8000);

    private static float yaw, pitch;
    private static Vec3 anchor;
    private static Object anchorFor;
    private static long lastFrame;

    private LyricsWorld() {}

    private record Spot(Lyrics.Word word, float x, float y, float width, float mid) {}

    public static void draw(Camera camera) {
        Minecraft mc = Minecraft.getInstance();
        if (!Vanta.config.on("lyrics") || mc.player == null || mc.options.hideGui) {
            return;
        }
        List<Lyrics.Line> lines = Lyrics.lines;
        long now = Music.position() + Math.round(Feature.L_OFFSET.get() * 1000);
        if (mc.screen instanceof LyricsEditor) {
            return; // Edytor ma własny podgląd.
        }
        boolean editing = mc.screen instanceof VantaScreen s && s.editing("lyrics");
        if (lines.isEmpty() && editing) {
            lines = SAMPLE;
            now = System.currentTimeMillis() % 8000;
        }
        int i = Lyrics.at(lines, now);
        if (i < 0) {
            return;
        }

        long frame = System.nanoTime();
        float dt = Math.min(0.1f, (frame - lastFrame) / 1e9f);
        lastFrame = frame;
        boolean fixed = Feature.L_FOLLOW.index() == 1;
        float dist = Feature.L_DISTANCE.get(), height = Feature.L_HEIGHT.get();
        Vec3 cam = camera.getPosition();
        if (!fixed || anchor == null || anchorFor != lines || anchor.distanceTo(cam) > dist + 24) {
            // Tekst dogania wzrok z lekkim opóźnieniem, dzięki czemu nie drży.
            float k = fixed ? 1 : 1 - (float) Math.exp(-dt * Feature.L_SMOOTH.get());
            yaw += Mth.wrapDegrees(camera.getYRot() - yaw) * k;
            pitch += (camera.getXRot() * 0.8f - pitch) * k;
            anchor = cam.add(Vec3.directionFromRotation(pitch, yaw).scale(dist)).add(0, height, 0);
            anchorFor = lines;
        }

        PoseStack pose = new PoseStack();
        Vec3 at = anchor.subtract(cam);
        pose.translate(at.x, at.y, at.z);
        pose.mulPose(new Quaternionf().rotationYXZ((180 - yaw) * Mth.DEG_TO_RAD, -pitch * Mth.DEG_TO_RAD, 0));
        turn(pose);
        float s = 0.011f * Feature.L_SIZE.get() * (float) Math.sqrt(dist / 4) * 1.6f;
        pose.scale(s, -s, s);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        scene(pose, buffers, lines, i, now);
        buffers.endBatch();
    }

    /** Ustawiony obrót i przechylenie całego napisu. */
    public static void turn(PoseStack pose) {
        pose.mulPose(Axis.YP.rotationDegrees(Feature.L_TURN.get()));
        pose.mulPose(Axis.ZP.rotationDegrees(-Feature.L_TILT.get()));
    }

    /** Wers z historią, efektami i kometami. Używa go też podgląd w edytorze. */
    public static void scene(PoseStack pose, MultiBufferSource buffers, List<Lyrics.Line> lines, int i, long now) {
        float FADE = Feature.L_TIME.get() * 1000;
        Lyrics.Line line = lines.get(i);
        float in = ease((now - line.start()) / FADE);
        boolean ended = now > line.end();
        int history = Feature.L_HISTORY.index();

        // Poprzednie wersy odsuwają się w górę, a ostatni z nich znika wybranym efektem.
        if (Feature.L_STYLE.index() != 2) {
            float up = 0;
            for (int k = 1; k <= history + 1 && i - k >= 0; k++) {
                Lyrics.Line old = lines.get(i - k);
                float h = rows(old) * ROW * 0.72f + 5;
                up += k == 1 ? (rows(line) - 1) * ROW * 0.5f + ROW * 0.9f + (rows(old) - 1) * ROW * 0.36f : h;
                float fade = k == history + 1 ? 1 - in : 1;
                if (fade > 0.01f && now - old.end() < 12000) {
                    pose.pushPose();
                    pose.translate(0, -Mth.lerp(in, up - h, up), 0);
                    pose.scale(0.72f, 0.72f, 1);
                    effect(pose, Feature.L_OUT.index(), 1 - fade, -1);
                    line(pose, buffers, old, Long.MAX_VALUE / 2, Feature.L_OLD.get() * Feature.L_ALPHA.get() * fade / k, 0);
                    pose.popPose();
                }
            }
        }
        float out = ended ? 1 - ease((now - line.end()) / FADE) : 1;
        if (out > 0.01f) {
            pose.pushPose();
            effect(pose, Feature.L_IN.index(), 1 - in, 1);
            effect(pose, Feature.L_OUT.index(), 1 - out, -1);
            float a = in * out * Feature.L_ALPHA.get();
            if (Feature.L_STYLE.index() == 2) {
                scattered(pose, buffers, line, now, a);
            } else {
                line(pose, buffers, line, now, a, Feature.L_GLOW.get());
                comets(pose, buffers, line, a);
            }
            pose.popPose();
        }
    }

    private static float ease(float t) {
        t = Mth.clamp(t, 0, 1);
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }

    private static void effect(PoseStack pose, int kind, float t, int dir) {
        switch (kind) {
            case 1 -> pose.translate(0, dir * 14 * t, 0);
            case 2 -> pose.scale(1 - 0.5f * t, 1 - 0.5f * t, 1);
            case 3 -> pose.translate(0, 0, dir * -90 * t);
            default -> { }
        }
    }

    private static Baked baked(String text) {
        return Baked.of(styled(text), text + '\0' + Feature.L_FONT.index(), Feature.L_WALLS.on() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.POLYGON_OFFSET);
    }

    private static float space() {
        return baked(" ").width;
    }

    private static Component styled(String text) {
        String font = FONTS[Feature.L_FONT.index()];
        return font == null ? Component.literal(text) : Component.literal(text).withStyle(Style.EMPTY.withFont(Vanta.id(font)));
    }

    private static int color(float t) {
        int mode = Feature.L_COLOR.index();
        if (mode == 6) {
            return Feature.L_ONE.color(t * 0.3f);
        }
        int[] c = mode == 7 ? new int[] {Feature.L_ONE.color(), Feature.L_TWO.color(0.4f)} : COLORS[mode];
        int tint = Vanta.config.tint();
        int a = c == null ? Draw.mix(tint, 0xFFFFFFFF, 0.45f) : c[0], b = c == null ? tint : c[1];
        // Przejście powoli płynie, żeby kolory żyły.
        float wave = 0.5f + 0.5f * Mth.sin(t * 3.1f + (System.currentTimeMillis() % 100000) / 900f);
        return Draw.mix(a, b, wave);
    }

    private static List<List<Lyrics.Word>> split(Lyrics.Line line) {
        List<List<Lyrics.Word>> rows = new ArrayList<>();
        List<Lyrics.Word> row = new ArrayList<>();
        float w = 0, space = space();
        for (Lyrics.Word word : line.words()) {
            float ww = baked(word.text()).width;
            if (!row.isEmpty() && w + space + ww > WRAP) {
                rows.add(row);
                row = new ArrayList<>();
                w = 0;
            }
            row.add(word);
            w += ww + space;
        }
        rows.add(row);
        return rows;
    }

    private static int rows(Lyrics.Line line) {
        List<Spot> l = layout(line);
        return l.isEmpty() ? 1 : Math.round((l.getLast().y - l.getFirst().y) / ROW) + 1;
    }

    private static final java.util.Map<Lyrics.Line, List<Spot>> LAYOUTS = new java.util.HashMap<>();
    private static int layoutFont = -1;

    private static List<Spot> layout(Lyrics.Line line) {
        if (layoutFont != Feature.L_FONT.index() || LAYOUTS.size() > 40) {
            layoutFont = Feature.L_FONT.index();
            LAYOUTS.clear();
        }
        return LAYOUTS.computeIfAbsent(line, LyricsWorld::place);
    }

    /** Po przeładowaniu zasobów czcionki są nowe. */
    public static void forget() {
        LAYOUTS.clear();
        Baked.forget();
    }

    private static List<Spot> place(Lyrics.Line line) {
        List<List<Lyrics.Word>> rows = split(line);
        List<Spot> out = new ArrayList<>();
        float space = space();
        float y = -(rows.size() - 1) * ROW / 2f;
        for (List<Lyrics.Word> row : rows) {
            float w = -space;
            for (Lyrics.Word word : row) {
                w += baked(word.text()).width + space;
            }
            float x = -w / 2;
            for (Lyrics.Word word : row) {
                float ww = baked(word.text()).width;
                out.add(new Spot(word, x, y, ww, (x + ww / 2) / 120));
                x += ww + space;
            }
            y += ROW;
        }
        return out;
    }

    private static void line(PoseStack pose, MultiBufferSource buffers, Lyrics.Line line, long now, float alpha, float glow) {
        boolean byWord = Feature.L_STYLE.index() == 1;
        for (Spot s : layout(line)) {
            float sung = byWord ? ease((now - s.word.start()) / 220f) : 1;
            float pop = byWord ? sung * (1 - Mth.clamp((now - s.word.end()) / 260f, 0, 1)) : 0;
            pose.pushPose();
            pop *= Feature.L_POP.get();
            pose.translate(s.x + s.width / 2, s.y - pop * 1.6f, 0);
            pose.scale(1 + pop * 0.07f, 1 + pop * 0.07f, 1);
            int c = Draw.mix(0xFFDDE3E8, color(s.mid), sung);
            word(pose, buffers, s.word.text(), c, alpha * Mth.lerp(sung, 0.42f, 1), glow * sung);
            pose.popPose();
        }
    }

    /** Słowa wpadają po kolei w różne miejsca wokół środka. */
    private static void scattered(PoseStack pose, MultiBufferSource buffers, Lyrics.Line line, long now, float alpha) {
        List<Lyrics.Word> words = line.words();
        int n = words.size(), cols = n <= 4 ? 2 : 3, count = (n + cols - 1) / cols;
        for (int i = 0; i < n; i++) {
            Lyrics.Word w = words.get(i);
            float t = ease((now - w.start()) / 260f);
            if (t <= 0) {
                continue;
            }
            // Stałe ziarno, żeby słowo nie skakało między klatkami.
            java.util.Random r = new java.util.Random(line.start() * 31 + i * 7919L);
            r.nextFloat();
            float x = (i % cols - (cols - 1) / 2f) * 78 + (r.nextFloat() - 0.5f) * 26;
            float y = (i / cols - (count - 1) / 2f) * 24 + (r.nextFloat() - 0.5f) * 10;
            float size = 1 + r.nextFloat() * 0.5f;
            pose.pushPose();
            pose.translate(x, y, (r.nextFloat() - 0.5f) * 24);
            pose.mulPose(Axis.ZP.rotationDegrees((r.nextFloat() - 0.5f) * 22));
            float k = size * (1.5f - 0.5f * t);
            pose.scale(k, k, 1);
            word(pose, buffers, w.text(), color(i * 0.4f), alpha * t, Feature.L_GLOW.get());
            pose.popPose();
        }
    }

    private static void comets(PoseStack pose, MultiBufferSource buffers, Lyrics.Line line, float alpha) {
        int n = Feature.L_COMETS.index();
        if (n == 0) {
            return;
        }
        float half = 0;
        for (Spot s : layout(line)) {
            half = Math.max(half, Math.abs(s.x) + 14);
        }
        float tall = rows(line) * ROW / 2f + 9, time = (System.currentTimeMillis() % 1000000) / 1000f;
        Baked dot = Baked.of(Component.literal("•").withStyle(Style.EMPTY.withFont(Vanta.id("ui_big"))), "\0dot",
            Feature.L_WALLS.on() ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.POLYGON_OFFSET);
        for (int i = 0; i < n; i++) {
            for (int k = 0; k < 16; k++) {
                float a = time * 1.5f + i * Mth.TWO_PI / n - k * 0.05f, fade = 1 - k / 16f;
                pose.pushPose();
                pose.translate(Mth.cos(a) * half, Mth.sin(a) * tall, Mth.sin(a) * 10);
                pose.scale(0.5f + 0.9f * fade, 0.5f + 0.9f * fade, 1);
                dot.draw(pose, buffers, 0, Draw.alpha(color(i * 0.7f), alpha * fade * fade), 0, 0);
                pose.popPose();
            }
        }
    }

    private static void word(PoseStack pose, MultiBufferSource buffers, String text, int color, float alpha, float glow) {
        baked(text).draw(pose, buffers, Feature.L_DEPTH.index(), Draw.alpha(color, alpha), glow > 0.01f && Quality.level() > 0.5f ? Draw.alpha(color, alpha * glow * 0.24f) : 0,
            Feature.L_OUTLINE.on() ? Draw.alpha(0xFF08090C, alpha * 0.26f) : 0);
    }
}

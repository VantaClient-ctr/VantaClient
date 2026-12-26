package pl.vanta.client.hud;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

import java.util.List;
import java.util.function.Function;

final class Parts {
    private Parts() {}

    static String ping(Minecraft mc) {
        var net = mc.getConnection();
        var info = net == null ? null : net.getPlayerInfo(mc.player.getUUID());
        return (info == null ? 0 : info.getLatency()) + " ms";
    }

    static String coords(Minecraft mc) {
        String side = switch (mc.player.getDirection()) {
            case NORTH -> "płn.";
            case SOUTH -> "płd.";
            case WEST -> "zach.";
            default -> "wsch.";
        };
        var p = mc.player.blockPosition();
        return p.getX() + "  " + p.getY() + "  " + p.getZ() + "  " + side;
    }

    /** Pojedyncza linia tekstu na szklanej płytce. */
    static final class Info extends HudPart {
        private final Function<Minecraft, String> value;
        private final int stack;

        Info(String id, String name, String about, int stack, Function<Minecraft, String> value) {
            super(id, name, about, 0, 0);
            this.stack = stack;
            this.value = value;
        }

        @Override
        protected int stack() {
            return stack;
        }

        private Component text() {
            return Draw.ui(value.apply(Minecraft.getInstance()));
        }

        @Override
        public int width() {
            return Draw.width(text()) + 14;
        }

        @Override
        public int height() {
            return 17;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            Draw.glass(g, 0, 0, width(), height(), 6, 0);
            Draw.text(g, text(), 7, 4, 1, Draw.TEXT);
        }
    }

    static final class Keys extends HudPart {
        private static final int S = 22, GAP = 2;
        private final float[] glow = new float[7];

        Keys() {
            super("keys", "Klawisze i CPS", "WASD, spacja i kliknięcia na sekundę", 0, 1);
        }

        @Override
        public int width() {
            return 3 * S + 2 * GAP;
        }

        @Override
        public int height() {
            return 3 * S + 3 * GAP + 12;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            var o = Minecraft.getInstance().options;
            int step = S + GAP, half = (width() - GAP) / 2;
            key(g, 0, o.keyUp, step, 0, S, S, null);
            key(g, 1, o.keyLeft, 0, step, S, S, null);
            key(g, 2, o.keyDown, step, step, S, S, null);
            key(g, 3, o.keyRight, 2 * step, step, S, S, null);
            key(g, 4, o.keyAttack, 0, 2 * step, half, S, "LMB " + Clicks.count(0));
            key(g, 5, o.keyUse, half + GAP, 2 * step, half, S, "RMB " + Clicks.count(1));
            key(g, 6, o.keyJump, 0, 3 * step, width(), 12, "");
        }

        private void key(GuiGraphics g, int i, KeyMapping k, int x, int y, int w, int h, String label) {
            glow[i] += ((k.isDown() ? 1 : 0) - glow[i]) * 0.3f;
            Draw.glass(g, x, y, w, h, 6, 0);
            Draw.round(g, x, y, w, h, 6, Draw.alpha(Vanta.config.tint(), glow[i]));
            int color = Draw.mix(Draw.TEXT, Draw.DARK, glow[i]);
            if (label == null) {
                Draw.center(g, Draw.ui(k.getTranslatedKeyMessage().getString().toUpperCase()), x + w / 2f, y + 6.5f, 1, color);
            } else if (label.isEmpty()) {
                Draw.round(g, x + w / 2f - 12, y + 5, 24, 2, 1, color);
            } else {
                Draw.center(g, Draw.ui(label), x + w / 2f, y + 8, 0.75f, color);
            }
        }
    }

    static final class Armor extends HudPart {
        private static final EquipmentSlot[] SLOTS =
            {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        private static final List<ItemStack> SAMPLE = List.of(new ItemStack(Items.DIAMOND_HELMET),
            new ItemStack(Items.DIAMOND_CHESTPLATE), new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS));

        Armor() {
            super("armor", "Zbroja", "Założona zbroja i jej wytrzymałość", 1, 1);
        }

        private List<ItemStack> items() {
            var p = Minecraft.getInstance().player;
            return java.util.Arrays.stream(SLOTS).map(p::getItemBySlot).filter(s -> !s.isEmpty()).toList();
        }

        @Override
        public boolean visible(boolean preview) {
            return preview || !items().isEmpty();
        }

        @Override
        public int width() {
            return 54;
        }

        @Override
        public int height() {
            int n = items().size();
            return (n == 0 ? 4 : n) * 18 + 4;
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            List<ItemStack> list = items().isEmpty() ? SAMPLE : items();
            Draw.glass(g, 0, 0, width(), height(), 8, 0);
            int y = 3;
            for (ItemStack s : list) {
                g.renderItem(s, 4, y);
                if (s.isDamageableItem()) {
                    float left = 1 - s.getDamageValue() / (float) s.getMaxDamage();
                    int c = left > 0.5f ? Draw.TEXT : left > 0.2f ? 0xFFFFC45C : 0xFFFF6B6B;
                    Draw.text(g, Draw.ui(Math.round(left * 100) + "%"), 24, y + 4, 0.9f, c);
                }
                y += 18;
            }
        }
    }

    static final class Effects extends HudPart {
        Effects() {
            super("effects", "Mikstury", "Działające efekty i pozostały czas", 1, 0.35f);
        }

        private List<MobEffectInstance> list() {
            return Minecraft.getInstance().player.getActiveEffects().stream().sorted().toList();
        }

        @Override
        public boolean visible(boolean preview) {
            return preview || !list().isEmpty();
        }

        @Override
        public int width() {
            int w = 60;
            for (MobEffectInstance e : list()) {
                w = Math.max(w, Math.round(Draw.width(name(e)) * 0.85f) + 32);
            }
            return w;
        }

        @Override
        public int height() {
            return Math.max(1, list().size()) * 23 + 3;
        }

        private static Component name(MobEffectInstance e) {
            String level = e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : "";
            return Draw.ui(e.getEffect().value().getDisplayName().getString() + level);
        }

        @Override
        public void draw(GuiGraphics g, boolean preview) {
            Draw.glass(g, 0, 0, width(), height(), 8, 0);
            var mc = Minecraft.getInstance();
            if (list().isEmpty()) {
                Draw.text(g, Draw.ui("Mikstury"), 8, 9, 0.85f, Draw.SOFT);
                return;
            }
            int y = 3;
            for (MobEffectInstance e : list()) {
                g.blitSprite(RenderType::guiTextured, mc.getMobEffectTextures().get(e.getEffect()), 4, y + 1, 18, 18);
                Draw.text(g, name(e), 26, y + 2, 0.85f, Draw.TEXT);
                float rate = mc.level.tickRateManager().tickrate();
                Draw.text(g, Draw.ui(MobEffectUtil.formatDuration(e, 1, rate).getString()), 26, y + 11, 0.8f, Draw.SOFT);
                y += 23;
            }
        }
    }
}

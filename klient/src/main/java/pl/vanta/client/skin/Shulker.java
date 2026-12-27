package pl.vanta.client.skin;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import pl.vanta.client.Vanta;
import pl.vanta.client.gui.Draw;

/** Zawartość shulkera pokazana w dymku. Dane są już w przedmiocie, więc nic nie trzeba otwierać. */
public record Shulker(NonNullList<ItemStack> items) implements TooltipComponent {
    public static Shulker of(ItemStack s) {
        var box = s.get(DataComponents.CONTAINER);
        if (box == null || !Vanta.config.on("shulker") || !(s.getItem() instanceof BlockItem b && b.getBlock() instanceof ShulkerBoxBlock)) {
            return null;
        }
        NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
        box.copyInto(items);
        return items.stream().allMatch(ItemStack::isEmpty) ? null : new Shulker(items);
    }

    public record View(Shulker box) implements ClientTooltipComponent {
        @Override
        public int getHeight(Font font) {
            return 60;
        }

        @Override
        public int getWidth(Font font) {
            return 9 * 18;
        }

        @Override
        public void renderImage(Font font, int x, int y, int w, int h, GuiGraphics g) {
            for (int i = 0; i < 27; i++) {
                int sx = x + i % 9 * 18, sy = y + 2 + i / 9 * 18;
                Draw.round(g, sx, sy, 17, 17, 4, 0x1EFFFFFF);
            }
            for (int i = 0; i < 27; i++) {
                ItemStack s = box.items.get(i);
                if (!s.isEmpty()) {
                    int sx = x + i % 9 * 18, sy = y + 2 + i / 9 * 18;
                    g.renderItem(s, sx, sy, i);
                    g.renderItemDecorations(font, s, sx, sy);
                }
            }
        }
    }
}

package dev.aleksey.survival.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** How our screens look: flat, dark, thin lines. Every color of them is here. */
final class Look {
    static final int CELL = 18;
    static final int PANEL = 0xF0121314, LINE = 0xFF3A3D40, CELL_FILL = 0xFF1C1E20, CELL_LINE = 0xFF33373A, HOVER = 0x30FFFFFF,
            FITS = 0x5040A050, NO = 0x50B03030, TEXT = 0xFFC8CCC8, DIM = 0xFF7C8280, ACCENT = 0xFFB9A46A, BAD = 0xFFD06050;

    private Look() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        g.renderOutline(x, y, w, h, LINE);
    }

    static void cell(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CELL_FILL);
        g.renderOutline(x, y, w, h, CELL_LINE);
    }

    static void label(GuiGraphics g, Component text, int x, int y, int color) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(0.75f, 0.75f, 1);
        g.drawString(Minecraft.getInstance().font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    static int labelWidth(Component text) { return Math.round(Minecraft.getInstance().font.width(text) * 0.75f); }

    /** An item in the middle of a field of any size, larger in a larger field, on its side when turned. */
    static void item(GuiGraphics g, ItemStack stack, int x, int y, int w, int h, boolean turned) {
        float scale = Math.max(1, Math.min(w, h) / (float) CELL);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + h / 2f, 0);
        if (turned) g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        g.pose().scale(scale, scale, 1);
        g.renderItem(stack, -8, -8);
        g.pose().popPose();
        g.pose().pushPose();
        g.renderItemDecorations(Minecraft.getInstance().font, stack, x + w - 17, y + h - 17);
        g.pose().popPose();
    }
}

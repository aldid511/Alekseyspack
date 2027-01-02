package dev.aleksey.survival.client;

import dev.aleksey.survival.gear.Load;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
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

    /** A worn place: its piece, or the start of its name; lit when the mouse is on it, red if what is in the hand can't go there. */
    static void place(GuiGraphics g, Player player, Place place, int x, int y, boolean hover, ItemStack held) {
        cell(g, x, y, CELL, CELL);
        ItemStack worn = Worn.get(player, place);
        if (worn.isEmpty()) {
            placeName(g, place, x, y);
        } else if (!(place.vanilla != null && Minecraft.getInstance().screen instanceof GearScreen)) item(g, worn, x, y, CELL, CELL, false); // vanilla draws its own slots
        if (hover) g.fill(x + 1, y + 1, x + 17, y + 17, held.isEmpty() || Worn.fits(player, place, held) ? HOVER : NO);
    }

    /** The start of its name, on an empty place. */
    static void placeName(GuiGraphics g, Place place, int x, int y) {
        String name = place.title().getString();
        label(g, Component.literal(name.substring(0, Math.min(3, name.length()))), x + 3, y + 6, LINE);
    }

    static void weight(GuiGraphics g, Player player, int x, int y) {
        Load.Level level = Load.level(player);
        Component text = Component.translatable("screen.alekseyssurvival.load." + level.name().toLowerCase(Locale.ROOT), String.format(Locale.ROOT, "%.1f", Load.kg(player)));
        label(g, text, x, y, level == Load.Level.LIGHT ? DIM : level == Load.Level.MEDIUM ? ACCENT : BAD);
    }

    static int labelWidth(Component text) { return Math.round(Minecraft.getInstance().font.width(text) * 0.75f); }

    /** An item in the middle of a field of any size, larger in a larger field, on its side when turned. */
    static void item(GuiGraphics g, ItemStack stack, int x, int y, int w, int h, boolean turned) {
        float scale = Math.max(1, Math.min(w, h) / (float) CELL);
        // tools and weapons are drawn corner to corner: straightened, they fill a long field
        int length = Math.max(w, h);
        boolean straight = Math.min(w, h) == CELL && length > CELL && stack.isDamageableItem();
        if (straight) scale = length / 25f;
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + h / 2f, 0);
        if (turned) g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(90));
        if (straight) g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-45));
        g.pose().scale(scale, scale, 1);
        g.renderItem(stack, -8, -8);
        g.pose().popPose();
        g.pose().pushPose();
        g.renderItemDecorations(Minecraft.getInstance().font, stack, x + w - 17, y + h - 17);
        g.pose().popPose();
    }
}

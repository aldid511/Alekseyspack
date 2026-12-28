package dev.aleksey.survival.client;

import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.Grid;
import dev.aleksey.survival.gear.GridContents.Placed;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** One bag's grid on the screen: draws it, and turns clicks into GearAction. Works in any screen with an open menu. */
final class BagPanel {
    static final int RIFLE = 86;
    private static final int TITLE = 8;
    /** Turned with R while something is in the hand. */
    static boolean turned;

    final int bag, x, y, width, height;
    final Grid grid;
    private final ItemStack stack;
    final int rifleX, rifleY;

    /** Rifle slots under the grid. */
    BagPanel(int bag, ItemStack stack, int x, int y) { this(bag, stack, x, y, x, y + TITLE + new Grid(stack).height * Look.CELL + 2); }

    BagPanel(int bag, ItemStack stack, int x, int y, int rifleX, int rifleY) {
        this.bag = bag;
        this.stack = stack;
        this.x = x;
        this.y = y;
        grid = new Grid(stack);
        this.rifleX = rifleX;
        this.rifleY = rifleY;
        int w = grid.width * Look.CELL, h = grid.height * Look.CELL;
        boolean under = grid.rifles > 0 && rifleX == x && rifleY > y;
        width = under ? Math.max(w, RIFLE) : w;
        height = TITLE + (under ? h + 2 + grid.rifles * Look.CELL : h);
    }

    /** The cell under the mouse as {x, y}; y = -1 for a rifle slot. */
    private @Nullable int[] cell(double mx, double my) {
        int cx = (int) Math.floor((mx - x) / Look.CELL), cy = (int) Math.floor((my - y - TITLE) / Look.CELL);
        if (cx >= 0 && cy >= 0 && cx < grid.width && cy < grid.height) return new int[] {cx, cy};
        int r = (int) Math.floor((my - rifleY) / Look.CELL);
        return mx >= rifleX && mx < rifleX + RIFLE && r >= 0 && r < grid.rifles ? new int[] {r, -1} : null;
    }

    boolean over(double mx, double my) { return mx >= x && my >= y && mx < x + width && my < y + height || cell(mx, my) != null; }

    @Nullable Placed hovered(double mx, double my) {
        int[] c = cell(mx, my);
        return c == null ? null : grid.at(c[0], c[1]);
    }

    void draw(GuiGraphics g, int mx, int my, ItemStack held) {
        Look.label(g, stack.getHoverName(), x, y + 1, Look.DIM);
        for (int i = 0; i < grid.width * grid.height; i++)
            Look.cell(g, x + i % grid.width * Look.CELL, y + TITLE + i / grid.width * Look.CELL, Look.CELL, Look.CELL);
        for (int i = 0; i < grid.rifles; i++) {
            Look.cell(g, rifleX, rifleY + i * Look.CELL, RIFLE, Look.CELL);
            if (grid.at(i, -1) == null) rifle(g, rifleX + RIFLE / 2 - 20, rifleY + i * Look.CELL + 5);
        }
        for (Placed p : grid.items()) {
            if (p.rifle()) Look.item(g, p.stack(), rifleX, rifleY + p.x() * Look.CELL, RIFLE, Look.CELL, false);
            else {
                int w = p.width() * Look.CELL, h = p.height() * Look.CELL, px = x + p.x() * Look.CELL, py = y + TITLE + p.y() * Look.CELL;
                if (p.width() * p.height() > 1) Look.cell(g, px, py, w, h);
                Look.item(g, p.stack(), px, py, w, h, p.turned());
            }
        }
        int[] c = cell(mx, my);
        if (c == null) return;
        Placed on = grid.at(c[0], c[1]);
        int px = c[1] < 0 ? rifleX : x + c[0] * Look.CELL, py = c[1] < 0 ? rifleY + c[0] * Look.CELL : y + TITLE + c[1] * Look.CELL;
        int w = c[1] < 0 ? RIFLE : Look.CELL, h = Look.CELL, color = Look.HOVER;
        if (!held.isEmpty()) {
            Placed there = new Placed(c[0], c[1], turned, held);
            if (c[1] >= 0) {
                w = Math.min(there.width(), grid.width - c[0]) * Look.CELL;
                h = Math.min(there.height(), grid.height - c[1]) * Look.CELL;
            }
            // an item in the way is swapped, which the server decides
            color = grid.fits(held, c[0], c[1], turned) || on != null && grid.takes(held, c[1] < 0) ? Look.FITS : Look.NO;
        } else if (on != null && c[1] >= 0) {
            px = x + on.x() * Look.CELL;
            py = y + TITLE + on.y() * Look.CELL;
            w = on.width() * Look.CELL;
            h = on.height() * Look.CELL;
        }
        g.pose().pushPose();
        g.pose().translate(0, 0, 200);
        g.fill(px + 1, py + 1, px + w - 1, py + h - 1, color);
        g.pose().popPose();
    }

    /** The outline of a long gun, so the slot explains itself. */
    private static void rifle(GuiGraphics g, int x, int y) {
        int c = Look.CELL_LINE;
        g.fill(x, y + 2, x + 9, y + 6, c);
        g.fill(x + 8, y + 1, x + 26, y + 5, c);
        g.fill(x + 13, y + 5, x + 16, y + 9, c);
        g.fill(x + 19, y + 5, x + 22, y + 8, c);
        g.fill(x + 26, y + 2, x + 40, y + 4, c);
    }

    boolean click(double mx, double my, int button) {
        if (!over(mx, my)) return false;
        int[] c = cell(mx, my);
        if (c == null || button > 1) return true;
        var kind = Screen.hasShiftDown() || Screen.hasControlDown() ? GearAction.Kind.TO_INVENTORY : button == 0 ? GearAction.Kind.TAKE_OR_PUT : GearAction.Kind.HALF_OR_ONE;
        boolean free = Minecraft.getInstance().player.containerMenu.getCarried().isEmpty();
        if (button == 1 && free && SidePanels.menuWanted()) {
            Placed on = grid.at(c[0], c[1]);
            if (on != null) ItemMenu.cell(Minecraft.getInstance().screen, bag, on, mx, my);
            return true;
        }
        if (button == 1 && Screen.hasControlDown()) kind = GearAction.Kind.HALF_OR_ONE;
        if (free) turned = false;
        PacketDistributor.sendToServer(new GearAction(kind, bag, c[0], c[1], turned));
        return true;
    }
}

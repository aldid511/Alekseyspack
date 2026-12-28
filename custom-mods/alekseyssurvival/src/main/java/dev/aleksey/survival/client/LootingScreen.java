package dev.aleksey.survival.client;

import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.PocketCraft;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Any chest, box or body: what you wear and the 2x2 crafting on the left, your bags and rows in the middle, and what you
 * search on the right. The menu is a plain chest menu with its slots moved.
 */
public class LootingScreen extends ContainerScreen implements Spots {
    private static final int LEFT = 4 * Look.CELL, WIDE = 9 * Look.CELL, EDGE = 6, GAP = 6, TOP = 6, CRAFT_Y = 101;
    private static final int MID = EDGE + LEFT + GAP, BOX = MID + WIDE + GAP;
    private static final Place[][] COLUMNS = {{Place.HEAD, Place.TOP, Place.BODY, Place.PANTS}, {Place.GLOVES, Place.BACK, Place.SHOES}};

    private final Player player;

    public LootingScreen(ChestMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        player = inv.player;
        imageWidth = BOX + WIDE + EDGE;
    }

    /** Upper left corner of the searched box's slots on the screen. */
    protected final int boxX() { return leftPos + BOX; }
    protected final int boxY() { return topPos + TOP + 8; }

    @Override
    protected void init() {
        Emi.hidden(true);
        layout();
        super.init();
    }

    @Override
    public void removed() {
        Emi.hidden(false);
        super.removed();
    }

    private void layout() {
        int rows = 146 - 82, box = menu.getRowCount() * 9;
        for (BagPanel b : BagPanel.column(player, 0, TOP)) rows = Math.max(rows, b.y + b.height + 4);
        imageHeight = Math.max(rows + 82, TOP + 8 + menu.getRowCount() * Look.CELL + EDGE);
        topPos = (height - imageHeight) / 2;
        for (Slot slot : menu.slots) {
            int i = slot.index - box, row = i / 9;
            slot.x = 1 + (i < 0 ? BOX : MID) + slot.index % 9 * Look.CELL;
            slot.y = 1 + (i < 0 ? TOP + 8 + slot.index / 9 * Look.CELL : rows + 4 + row * Look.CELL + (row == 3 ? 3 : 0));
        }
    }

    List<BagPanel> bags() { return BagPanel.column(player, leftPos + MID, topPos + TOP); }

    private static int[] place(Place place) {
        for (int c = 0; c < 2; c++) for (int r = 0; r < COLUMNS[c].length; r++)
            if (COLUMNS[c][r] == place) return new int[] {EDGE + c * 3 * Look.CELL, TOP + 8 + r * Look.CELL};
        throw new IllegalArgumentException(place.id());
    }

    /** Corner of a crafting cell; 0 = the result. */
    private static int[] craft(int n) { return n == 0 ? new int[] {EDGE + 3 * Look.CELL, CRAFT_Y + 9} : new int[] {EDGE + (n - 1) % 2 * Look.CELL, CRAFT_Y + (n - 1) / 2 * Look.CELL}; }

    private boolean over(int[] at, double mx, double my) {
        double x = mx - leftPos - at[0], y = my - topPos - at[1];
        return x >= 0 && y >= 0 && x < Look.CELL && y < Look.CELL;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        layout();
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || ItemMenu.showing(this)) return;
        for (Place place : Place.values()) {
            if (!over(place(place), mouseX, mouseY)) continue;
            ItemStack worn = Worn.get(player, place);
            if (worn.isEmpty()) g.renderTooltip(font, place.title(), mouseX, mouseY);
            else g.renderTooltip(font, worn, mouseX, mouseY);
        }
        for (int i = 0; i < 5; i++) if (over(craft(i), mouseX, mouseY) && !PocketCraft.shown(i).isEmpty()) g.renderTooltip(font, PocketCraft.shown(i), mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        Look.panel(g, leftPos, topPos, imageWidth, imageHeight);
        Look.label(g, title, leftPos + BOX, topPos + TOP + 1, Look.ACCENT);
        for (Slot slot : menu.slots) Look.cell(g, leftPos + slot.x - 1, topPos + slot.y - 1, Look.CELL, Look.CELL);
        for (Place place : Place.values()) {
            Look.place(g, player, place, leftPos + place(place)[0], topPos + place(place)[1], over(place(place), mouseX, mouseY), menu.getCarried());
        }
        int x0 = leftPos + EDGE + Look.CELL + 1, x1 = leftPos + EDGE + 3 * Look.CELL - 1, y0 = topPos + TOP + 8;
        g.fill(x0, y0, x1, y0 + 72, 0xFF0A0B0C);
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x0, y0, x1, y0 + 72, 27, 0.0625f, mouseX, mouseY, player);
        Look.weight(g, player, leftPos + EDGE, topPos + 92);
        for (int i = 0; i < 5; i++) {
            int x = leftPos + craft(i)[0], y = topPos + craft(i)[1];
            Look.cell(g, x, y, Look.CELL, Look.CELL);
            if (!PocketCraft.shown(i).isEmpty()) Look.item(g, PocketCraft.shown(i), x, y, Look.CELL, Look.CELL, false);
            if (over(craft(i), mouseX, mouseY)) g.fill(x + 1, y + 1, x + 17, y + 17, Look.HOVER);
        }
        g.drawString(font, "→", leftPos + EDGE + 41, topPos + CRAFT_Y + 14, Look.DIM, false);
        for (BagPanel panel : bags()) panel.draw(g, mouseX, mouseY, menu.getCarried());
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button > 1) return super.mouseClicked(mx, my, button);
        for (Place place : Place.values()) {
            if (!over(place(place), mx, my)) continue;
            if (button == 0) PacketDistributor.sendToServer(new GearAction(GearAction.Kind.WEAR, place.ordinal(), 0, 0, false));
            else if (menu.getCarried().isEmpty() && !Worn.get(player, place).isEmpty()) ItemMenu.worn(this, place, mx, my);
            return true;
        }
        for (int i = 0; i < 5; i++) {
            if (!over(craft(i), mx, my)) continue;
            PacketDistributor.sendToServer(new GearAction(GearAction.Kind.CRAFT, 0, i, hasShiftDown() ? 2 : button, false));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public int[] spot(String[] what) {
        int[] at = what[0].equals("place") ? place(Place.valueOf(what[1].toUpperCase(Locale.ROOT))) : what[0].equals("craft") ? craft(Integer.parseInt(what[1])) : null;
        return at == null ? BagPanel.spot(bags(), what) : new int[] {leftPos + at[0] + 9, topPos + at[1] + 9};
    }
}

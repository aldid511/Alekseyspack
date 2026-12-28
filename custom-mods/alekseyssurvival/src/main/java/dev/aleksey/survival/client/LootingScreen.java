package dev.aleksey.survival.client;

import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.PocketCraft;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.world.SearchMenu;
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

    /** Over the boxes while something is still searched, and over the question of the trash can. */
    private static final int VEIL = 0x90303030, BACKING = 0xC0101010, FOUND = 0xFFE8E0C8;

    private final Player player;
    /** What is searched wears something or can be thrown away; null for a chest. */
    private final SearchMenu search;
    /** Its bags are on a page of their own when all of it is too tall for the window. */
    private boolean paged, bagsPage;
    private boolean asking;
    private int looseY;

    public LootingScreen(ChestMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        player = inv.player;
        search = menu instanceof SearchMenu s ? s : null;
        imageWidth = BOX + WIDE + EDGE;
    }

    /** Upper left corner of the searched box's slots on the screen. */
    protected final int boxX() { return leftPos + BOX; }
    protected final int boxY() { return topPos + looseY; }

    /** Things are still turning up. */
    protected boolean searching() { return search != null && search.searching(); }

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
        int right = TOP + 8, loose = menu.getRowCount() * Look.CELL, bags = 0;
        if (search != null && search.shown != 0) right += Look.CELL + 5;
        for (BagPanel b : theirs(0, 0)) bags = Math.max(bags, b.y + b.height + 5);
        paged = bags > 0 && loose > 0 && right + bags + loose + EDGE > height;
        if (!paged) bagsPage = false;
        looseY = paged ? right : right + bags;
        boolean showLoose = !(paged && bagsPage);
        imageHeight = Math.max(rows + 82, (paged ? right + Math.max(bags, loose) : looseY + loose) + EDGE);
        topPos = (height - imageHeight) / 2;
        for (Slot slot : menu.slots) {
            int i = slot.index - box, row = i / 9;
            if (row >= 4 && i >= 0) {
                slot.x = 1 + BOX + piece(slot.index - box - 36) * Look.CELL;
                slot.y = 1 + TOP + 8;
                continue;
            }
            slot.x = i < 0 && !showLoose ? -2000 : 1 + (i < 0 ? BOX : MID) + slot.index % 9 * Look.CELL;
            slot.y = 1 + (i < 0 ? looseY + slot.index / 9 * Look.CELL : rows + 4 + row * Look.CELL + (row == 3 ? 3 : 0));
        }
    }

    /** Column of a worn piece: a body shows all its places, a dropped bag only itself. */
    private int piece(int place) { return search != null && Integer.bitCount(search.shown) == 1 ? 0 : place; }

    private List<BagPanel> theirs(int x, int y) { return search == null || search.shown == 0 ? List.of() : BagPanel.column(player, GearAction.THEIRS, x, y); }

    List<BagPanel> bags() {
        List<BagPanel> out = new java.util.ArrayList<>(BagPanel.column(player, leftPos + MID, topPos + TOP));
        if (!paged || bagsPage) out.addAll(theirs(leftPos + BOX, topPos + TOP + 8 + Look.CELL + 4));
        return out;
    }

    private Component pageName() { return Component.translatable("screen.alekseyssurvival." + (bagsPage ? "to_pockets" : "to_bags")); }

    private boolean overPage(double mx, double my) {
        int x = leftPos + BOX + WIDE - Look.labelWidth(pageName());
        return paged && mx >= x - 2 && mx < leftPos + BOX + WIDE + 2 && my >= topPos + 2 && my < topPos + TOP + 7;
    }

    private boolean overTrash(double mx, double my) {
        int x = leftPos + BOX + WIDE - 10;
        return search != null && search.trashable && mx >= x - 2 && mx < x + 11 && my >= topPos + 2 && my < topPos + TOP + 7;
    }

    /** A little bin with a lid. */
    private void trashCan(GuiGraphics g, boolean lit) {
        int x = leftPos + BOX + WIDE - 9, y = topPos + 3, c = lit ? Look.BAD : Look.DIM;
        g.fill(x, y + 1, x + 9, y + 2, c);
        g.fill(x + 3, y, x + 6, y + 1, c);
        g.fill(x + 1, y + 3, x + 8, y + 10, c);
        g.fill(x + 3, y + 4, x + 4, y + 9, Look.PANEL);
        g.fill(x + 5, y + 4, x + 6, y + 9, Look.PANEL);
    }

    /** A line on a dark strip in the middle of the box. */
    private void across(GuiGraphics g, int veil, String text, int width) {
        int x = boxX(), y = boxY(), h = Math.max(18, menu.getRowCount() * Look.CELL), cx = x + WIDE / 2, ty = y + h / 2 - 4;
        g.pose().pushPose();
        g.pose().translate(0, 0, 300);
        g.fill(x, y, x + WIDE, y + h, veil);
        g.fill(cx - width / 2 - 4, ty - 3, cx + width / 2 + 4, ty + 11, BACKING);
        g.drawString(font, text, cx - width / 2, ty, FOUND);
        g.pose().popPose();
    }

    private void throwAway() {
        asking = false;
        PacketDistributor.sendToServer(new GearAction(GearAction.Kind.TRASH, 0, 0, 0, false));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (!asking) return super.keyPressed(key, scan, mods);
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || key == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) throwAway();
        else asking = false;
        return true;
    }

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
        if (searching() && !(paged && bagsPage)) {
            String word = Component.translatable("screen.alekseyssurvival.searching").getString();
            // the dots count up; the word stays put
            across(g, VEIL, word + ".".repeat((int) (System.currentTimeMillis() / 400 % 4)), font.width(word + "..."));
        }
        if (asking) {
            String ask = Component.translatable("screen.alekseyssurvival.trash_sure").getString();
            across(g, 0xC0401010, ask, font.width(ask));
            return;
        }
        if (overTrash(mouseX, mouseY)) g.renderTooltip(font, Component.translatable("screen.alekseyssurvival.trash"), mouseX, mouseY);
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
        for (Slot slot : menu.slots) {
            if (slot.x < 0 || !slot.isActive() && search != null && slot.index >= search.firstPiece()) continue;
            Look.cell(g, leftPos + slot.x - 1, topPos + slot.y - 1, Look.CELL, Look.CELL);
            int place = search == null ? -1 : slot.index - search.firstPiece();
            if (place >= 0 && place < Place.values().length && !slot.hasItem()) Look.placeName(g, Place.values()[place], leftPos + slot.x - 1, topPos + slot.y - 1);
        }
        if (paged) Look.label(g, pageName(), leftPos + BOX + WIDE - Look.labelWidth(pageName()), topPos + TOP + 1, overPage(mouseX, mouseY) ? Look.ACCENT : Look.TEXT);
        if (search != null && search.trashable) trashCan(g, asking || overTrash(mouseX, mouseY));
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
        if (asking) {
            boolean yes = mx >= boxX() && mx < boxX() + WIDE && my >= boxY() && my < boxY() + menu.getRowCount() * Look.CELL;
            asking = false;
            if (yes) throwAway();
            return true;
        }
        if (overTrash(mx, my)) {
            asking = true;
            return true;
        }
        if (overPage(mx, my)) {
            bagsPage = !bagsPage;
            return true;
        }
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
        if (what[0].equals("trash")) return new int[] {leftPos + BOX + WIDE - 5, topPos + 7};
        if (what[0].equals("page")) return new int[] {leftPos + BOX + WIDE - 8, topPos + 9};
        int[] at = what[0].equals("place") ? place(Place.valueOf(what[1].toUpperCase(Locale.ROOT))) : what[0].equals("craft") ? craft(Integer.parseInt(what[1])) : null;
        return at == null ? BagPanel.spot(bags(), what) : new int[] {leftPos + at[0] + 9, topPos + at[1] + 9};
    }
}

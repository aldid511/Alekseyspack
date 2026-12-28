package dev.aleksey.survival.client;

import dev.aleksey.survival.gear.Carrier;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.Load;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.WorkBagItem;
import dev.aleksey.survival.gear.Worn;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The inventory: you and what you wear on the left with the 2x2 crafting under it, rig, backpack and the main rows on the
 * right. The second tab shows your body and the medicine for it instead of the clothes and bags. It is still vanilla's inventory menu with its slots moved, so EMI, Client Sort and the like keep working.
 */
public final class GearScreen extends InventoryScreen {
    private static final int LEFT = 100, MIDDLE = 9 * Look.CELL, GAP = 8, EDGE = 6, TOP = 6, TAB = 30, FIGURE_X = EDGE + 26;
    /** Far off the screen: for slots the open tab does not show. */
    private static final int AWAY = -5000;
    /** Our worn places and vanilla's armor and offhand slots, left column then right column. */
    private static final Place[][] COLUMNS = {{Place.HEAD, Place.TOP, Place.BODY, Place.PANTS}, {Place.GLOVES, Place.BACK, Place.SHOES}};

    private final Player player;
    private final int[][] vanillaSpots;
    private final BodyPanel body;
    private boolean bodyTab;
    private int rows;

    public GearScreen(Player player) { this(player, false); }

    public GearScreen(Player player, boolean bodyTab) {
        super(player);
        this.bodyTab = bodyTab;
        body = new BodyPanel(player);
        this.player = player;
        vanillaSpots = menu.slots.stream().map(s -> new int[] {s.x, s.y}).toArray(int[][]::new);
        imageWidth = EDGE + LEFT + GAP + MIDDLE + EDGE;
        imageHeight = 226;
    }

    @Override
    protected void init() {
        EmiBar.aside(true);
        layout();
        super.init();
        if (getRecipeBookComponent().isVisible()) getRecipeBookComponent().toggleVisibility();
        renderables.removeIf(w -> w instanceof ImageButton);
        children().removeIf(w -> w instanceof ImageButton);
        leftPos = (width - imageWidth) / 2;
    }

    /** Bags change while the screen is open, and the window shrinks and grows with them. */
    private void layout() {
        int bags = TOP;
        int side = 146;
        for (BagPanel b : bags(0, 0)) {
            if (b.x > EDGE) bags = Math.max(bags, b.y + b.height + 4);
            else side = b.y + b.height + 4;
            if (b.rifleX == EDGE) side = Math.max(side, b.rifleY + b.grid.rifles * Look.CELL + 4);
        }
        rows = bodyTab ? BodyPanel.HEIGHT + TOP : Math.max(bags, side - 82);
        imageHeight = rows + 82;
        topPos = (height - imageHeight) / 2;
        int mid = EDGE + LEFT + GAP;
        body.at(leftPos + mid, topPos + TOP, leftPos + FIGURE_X, topPos + TOP + 11);
        for (Slot slot : menu.slots) {
            int i = slot.index;
            if (i == 0) spot(slot, EDGE + 74, 101 + 9);
            else if (i < 5) spot(slot, EDGE + 8 + (i - 1) % 2 * Look.CELL, 101 + (i - 1) / 2 * Look.CELL);
            else if (i < 9) {
                Place place = List.of(Place.HEAD, Place.BODY, Place.PANTS, Place.SHOES).get(i - 5);
                int[] at = place(place);
                spot(slot, bodyTab ? AWAY : at[0], at[1]);
            } else if (i < 45) {
                // the open row right above the hotbar, then what the top opens, then what the pants open
                int row = i >= 36 ? 3 : (i - 9) / 9;
                spot(slot, mid + (i % 9) * Look.CELL, rows + 4 + row * Look.CELL + (row == 3 ? 3 : 0));
            } else spot(slot, bodyTab ? AWAY : EDGE + LEFT - Look.CELL, TOP + 8 + 3 * Look.CELL);
        }
    }

    private static void spot(Slot slot, int x, int y) {
        slot.x = x + 1;
        slot.y = y + 1;
    }

    /** Corner of a worn place, from the window's corner. */
    private static int[] place(Place place) {
        for (int c = 0; c < 2; c++) for (int r = 0; r < COLUMNS[c].length; r++)
            if (COLUMNS[c][r] == place) return new int[] {c == 0 ? EDGE : EDGE + LEFT - Look.CELL, TOP + 8 + r * Look.CELL};
        throw new IllegalArgumentException(place.id());
    }

    List<BagPanel> bags() { return bags(leftPos, topPos); }

    /** Middle of "place top" or "bag 1 X Y" on the screen, for the pictures test. */
    public int[] spot(String[] what) {
        if (what[0].equals("line") || what[0].equals("med")) return body.spot(what[0], Integer.parseInt(what[1]));
        if (what[0].equals("option")) return ItemMenu.spot(Integer.parseInt(what[1]));
        if (what[0].equals("tab")) return new int[] {leftPos + EDGE + Integer.parseInt(what[1]) * TAB + 10, topPos + TOP + 2};
        if (what[0].equals("place")) {
            int[] at = place(Place.valueOf(what[1].toUpperCase(Locale.ROOT)));
            return new int[] {leftPos + at[0] + 9, topPos + at[1] + 9};
        }
        for (BagPanel b : bags()) if (b.bag == Integer.parseInt(what[1])) return new int[] {b.x + Integer.parseInt(what[2]) * Look.CELL + 9, b.y + 8 + Integer.parseInt(what[3]) * Look.CELL + 9};
        return new int[2];
    }

    /** Adds a bag if there is one and returns its height. */
    private int add(List<BagPanel> out, int bag, int x, int y, int rifleX, int rifleY) {
        ItemStack stack = GearAction.bag(player, bag);
        if (stack.isEmpty()) return 0;
        BagPanel panel = new BagPanel(bag, stack, x, y, rifleX, rifleY);
        out.add(panel);
        return panel.height;
    }

    private List<BagPanel> bags(int left, int top) {
        List<BagPanel> out = new ArrayList<>();
        if (bodyTab) return out;
        int x = left + EDGE + LEFT + GAP, y = top + TOP;
        int beltX = x, beltY = y, rifleX = x + MIDDLE - BagPanel.RIFLE, rifleY = y + 8;
        boolean workBag = player.getMainHandItem().getItem() instanceof WorkBagItem;
        if (workBag) { // it takes the rig's place; rig and rifles move under the crafting
            y += add(out, GearAction.IN_HAND, x, y, 0, 0) + 3;
            beltX = rifleX = left + EDGE;
            beltY = top + 141;
        }
        // rifle slots of the backpack beside the rig, so the biggest pack still fits a small window
        int rifles = GearAction.bag(player, Place.BACK.ordinal()).getItem() instanceof Carrier c ? c.rifleSlots() : 0;
        int belt = add(out, Place.BODY.ordinal(), beltX, beltY, 0, 0);
        if (workBag) rifleY = beltY + (belt == 0 ? 0 : belt + 3);
        else {
            belt = Math.max(belt, rifles > 0 ? 8 + rifles * Look.CELL : 0);
            y += belt == 0 ? 0 : belt + 3;
        }
        add(out, Place.BACK.ordinal(), x, y, rifleX, rifleY);
        return out;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        layout();
        super.render(g, mouseX, mouseY, partialTick);
        if (!menu.getCarried().isEmpty() || ItemMenu.showing(this)) return;
        if (bodyTab) {
            body.tooltip(g, mouseX, mouseY);
            return;
        }
        for (Place place : Place.values()) {
            if (!over(place, mouseX, mouseY)) continue;
            ItemStack worn = Worn.get(player, place);
            if (!worn.isEmpty() && place.vanilla == null) g.renderTooltip(font, worn, mouseX, mouseY);
            else if (worn.isEmpty()) g.renderTooltip(font, place.title(), mouseX, mouseY);
        }
    }

    private boolean over(Place place, double mx, double my) {
        int[] at = place(place);
        double x = mx - leftPos - at[0], y = my - topPos - at[1];
        return x >= 0 && y >= 0 && x < Look.CELL && y < Look.CELL;
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {}

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        Look.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (Slot slot : menu.slots) if (slot.x > 0) Look.cell(g, leftPos + slot.x - 1, topPos + slot.y - 1, Look.CELL, Look.CELL);
        tab(g, 0, "gear", !bodyTab);
        tab(g, 1, "body", bodyTab);
        weight(g);
        g.drawString(font, "→", leftPos + EDGE + 54, topPos + 101 + 14, Look.DIM, false);
        if (bodyTab) {
            body.draw(g, mouseX, mouseY);
            return;
        }
        for (Place place : Place.values()) {
            int x = leftPos + place(place)[0], y = topPos + place(place)[1];
            Look.cell(g, x, y, Look.CELL, Look.CELL);
            ItemStack worn = Worn.get(player, place);
            if (worn.isEmpty()) {
                Component name = place.title();
                Look.label(g, Component.literal(name.getString().substring(0, Math.min(3, name.getString().length()))), x + 3, y + 6, Look.LINE);
            }
            if (place.vanilla != null) continue;
            if (!worn.isEmpty()) Look.item(g, worn, x, y, Look.CELL, Look.CELL, false);
            if (over(place, mouseX, mouseY)) g.fill(x + 1, y + 1, x + 17, y + 17, menu.getCarried().isEmpty() || Worn.fits(player, place, menu.getCarried()) ? Look.HOVER : Look.NO);
        }
        int x0 = leftPos + EDGE + Look.CELL + 2, x1 = leftPos + EDGE + LEFT - Look.CELL - 2, y0 = topPos + TOP + 8;
        g.fill(x0, y0, x1, y0 + 76, 0xFF0A0B0C);
        renderEntityInInventoryFollowsMouse(g, x0, y0, x1, y0 + 76, 32, 0.0625f, mouseX, mouseY, player);
        for (BagPanel panel : bags()) panel.draw(g, mouseX, mouseY, menu.getCarried());
    }

    private void tab(GuiGraphics g, int n, String id, boolean open) {
        int x = leftPos + EDGE + n * TAB, y = topPos + TOP - 3;
        Look.label(g, Component.translatable("screen.alekseyssurvival.tab." + id), x + 1, y + 2, open ? Look.ACCENT : Look.DIM);
        if (open) g.fill(x, y + 9, x + TAB - 6, y + 10, Look.ACCENT);
    }

    private void weight(GuiGraphics g) {
        Load.Level level = Load.level(player);
        Component text = Component.translatable("screen.alekseyssurvival.load." + level.name().toLowerCase(Locale.ROOT), String.format(Locale.ROOT, "%.1f", Load.kg(player)));
        Look.label(g, text, leftPos + EDGE + 8, topPos + 94, level == Load.Level.LIGHT ? Look.DIM : level == Load.Level.MEDIUM ? Look.ACCENT : Look.BAD);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int tab = (int) Math.floor((mx - leftPos - EDGE) / TAB);
        if (button == 0 && tab >= 0 && tab < 2 && my >= topPos && my < topPos + TOP + 8) {
            bodyTab = tab == 1;
            layout();
            return true;
        }
        if (bodyTab) return button == 0 && menu.getCarried().isEmpty() && body.click(mx, my) || super.mouseClicked(mx, my, button);
        for (Place place : Place.values()) {
            if (place.vanilla != null || !over(place, mx, my) || button > 1) continue;
            if (button == 1 && menu.getCarried().isEmpty()) {
                if (!Worn.get(player, place).isEmpty()) ItemMenu.worn(this, place, mx, my);
                return true;
            }
            PacketDistributor.sendToServer(new GearAction(GearAction.Kind.WEAR, place.ordinal(), 0, 0, false));
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    /** The slots belong to the menu, which lives on: give them back as they were. */
    @Override
    public void removed() {
        for (int i = 0; i < vanillaSpots.length && i < menu.slots.size(); i++) {
            menu.slots.get(i).x = vanillaSpots[i][0];
            menu.slots.get(i).y = vanillaSpots[i][1];
        }
        EmiBar.aside(false);
        super.removed();
    }
}

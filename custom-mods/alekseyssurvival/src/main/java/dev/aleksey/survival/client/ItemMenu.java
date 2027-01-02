package dev.aleksey.survival.client;

import dev.aleksey.survival.food.CanItem;
import dev.aleksey.survival.gear.GearAction;
import dev.aleksey.survival.gear.GearAction.Kind;
import dev.aleksey.survival.gear.GridContents.Placed;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.PlateItem;
import dev.aleksey.survival.gear.Rip;
import dev.aleksey.survival.gear.WorkBagItem;
import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.med.Treatment;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** The little list of things to do with an item, on right-click: use, put on, move, take half, drop. */
final class ItemMenu {
    private record Option(Component label, Runnable run) {}

    private static final int LINE = 11;
    /** The open one, or null. */
    private static ItemMenu open;

    private final Screen screen;
    private final int x, y, width;
    private final List<Option> options;

    private ItemMenu(Screen screen, double mx, double my, List<Option> options) {
        this.screen = screen;
        this.options = options;
        width = 10 + options.stream().mapToInt(o -> Look.labelWidth(o.label)).max().orElse(0);
        x = (int) Math.min(mx, screen.width - width - 2);
        y = (int) Math.min(my, screen.height - options.size() * LINE - 4);
    }

    static boolean showing(Screen screen) { return open != null && open.screen == screen; }
    static void close() { open = null; }

    static void draw(Screen screen, GuiGraphics g, int mx, int my) {
        if (!showing(screen)) return;
        g.pose().pushPose();
        g.pose().translate(0, 0, 400);
        Look.panel(g, open.x, open.y, open.width, open.options.size() * LINE + 2);
        int on = open.at(mx, my);
        for (int i = 0; i < open.options.size(); i++) {
            int ly = open.y + 1 + i * LINE;
            if (i == on) g.fill(open.x + 1, ly, open.x + open.width - 1, ly + LINE, Look.HOVER);
            Look.label(g, open.options.get(i).label, open.x + 5, ly + 3, i == on ? Look.ACCENT : Look.TEXT);
        }
        g.pose().popPose();
    }

    private int at(double mx, double my) {
        int i = (int) Math.floor((my - y - 1) / LINE);
        return mx >= x && mx < x + width && i >= 0 && i < options.size() ? i : -1;
    }

    /** Any click ends it; one on a line also does it. */
    static void click(double mx, double my) {
        ItemMenu m = open;
        open = null;
        int i = m.at(mx, my);
        if (i >= 0) m.options.get(i).run.run();
    }

    /** Middle of a line, for the pictures test. */
    static int[] spot(int line) { return open == null ? new int[2] : new int[] {open.x + 6, open.y + 6 + line * LINE}; }

    private static Runnable send(Kind kind, int bag, int x, int y) { return () -> PacketDistributor.sendToServer(new GearAction(kind, bag, x, y, false)); }

    private static void add(List<Option> out, String id, Runnable run) { out.add(new Option(Component.translatable("menu.alekseyssurvival." + id), run)); }

    private static void useAndWear(List<Option> out, ItemStack stack, int bag, int x, int y, boolean mine) {
        Player p = Minecraft.getInstance().player;
        if (mine && Treatment.usable(stack)) add(out, stack.getItem() instanceof CanItem ? "open_can" : switch (stack.getUseAnimation()) {
            case EAT -> "eat";
            case DRINK -> "drink";
            default -> "use";
        }, send(Kind.USE, bag, x, y));
        if (Worn.placeOf(p, stack) != null) add(out, "wear", send(Kind.EQUIP, bag, x, y));
        if (stack.getItem() instanceof PlateItem && PlateItem.holder(Worn.get(p, Place.BODY))) add(out, "insert_plate", send(Kind.EQUIP, bag, x, y));
        if (Rip.strips(stack) > 0) add(out, "rip", send(Kind.RIP, bag, x, y));
    }

    /** False if this slot has no menu, so the click does what it always did. */
    static boolean slot(AbstractContainerScreen<?> screen, Slot slot, double mx, double my) {
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        boolean mine = slot.container instanceof Inventory;
        if (!mine && !(screen.getMenu() instanceof ChestMenu) || !slot.hasItem() || !slot.mayPickup(p)) return false;
        ItemStack stack = slot.getItem();
        int n = screen.getMenu().slots.indexOf(slot), id = screen.getMenu().containerId;
        boolean worn = mine && slot.getContainerSlot() >= 36 && slot.getContainerSlot() < 40;
        List<Option> out = new ArrayList<>();
        if (!worn) useAndWear(out, stack, GearAction.SLOT, n, 0, mine);
        if (stack.getItem() instanceof WorkBagItem && mine && slot.getContainerSlot() < 9) add(out, "open_bag", () -> {
            p.getInventory().selected = slot.getContainerSlot();
            if (!(mc.screen instanceof GearScreen)) WorkBagItem.openScreen.run();
        });
        add(out, worn ? "take_off" : screen instanceof GearScreen ? "move" : mine ? "store" : "take", () -> mc.gameMode.handleInventoryMouseClick(id, n, 0, ClickType.QUICK_MOVE, p));
        if (worn && !PlateItem.in(stack).isEmpty()) add(out, "take_plate", send(Kind.TAKE_PLATE, 0, 0, 0));
        if (!worn && !(Worn.get(p, Place.BACK).isEmpty() && Worn.get(p, Place.BODY).isEmpty())) add(out, "stow", send(Kind.STOW, 0, n, 0));
        if (stack.getCount() > 1) add(out, "half", () -> mc.gameMode.handleInventoryMouseClick(id, n, 1, ClickType.PICKUP, p));
        add(out, "drop", () -> mc.gameMode.handleInventoryMouseClick(id, n, 1, ClickType.THROW, p));
        open = new ItemMenu(screen, mx, my, out);
        return true;
    }

    static void cell(Screen screen, int bag, Placed on, double mx, double my) {
        List<Option> out = new ArrayList<>();
        useAndWear(out, on.stack(), bag, on.x(), on.y(), true);
        add(out, "to_inventory", send(Kind.TO_INVENTORY, bag, on.x(), on.y()));
        if (on.stack().getCount() > 1) add(out, "half", send(Kind.HALF_OR_ONE, bag, on.x(), on.y()));
        add(out, "drop", send(Kind.DROP, bag, on.x(), on.y()));
        open = new ItemMenu(screen, mx, my, out);
    }

    static void worn(Screen screen, Place place, double mx, double my) {
        List<Option> out = new ArrayList<>();
        add(out, "take_off", send(Kind.TAKE_OFF, place.ordinal(), 0, 0));
        if (place == Place.BODY && !PlateItem.in(Worn.get(Minecraft.getInstance().player, place)).isEmpty()) add(out, "take_plate", send(Kind.TAKE_PLATE, 0, 0, 0));
        add(out, "drop", send(Kind.DROP, GearAction.WORN, place.ordinal(), 0));
        open = new ItemMenu(screen, mx, my, out);
    }
}

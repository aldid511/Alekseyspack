package dev.aleksey.survival.gear;

import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.GridContents.Placed;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

/** The rules of a bag's grid: what fits where. Works on a copy; {@link #save} writes it back to the bag. Knows nothing about screens. */
public final class Grid {
    public final int width, height, rifles;
    private final Carrier carrier;
    private final List<Placed> items;

    public Grid(ItemStack bag) {
        carrier = (Carrier) bag.getItem();
        width = carrier.gridWidth();
        height = carrier.gridHeight();
        rifles = carrier.rifleSlots();
        items = new ArrayList<>();
        List<Placed> homeless = new ArrayList<>();
        for (Placed p : GridContents.of(bag).items()) (free(p.stack(), p.x(), p.y(), p.turned()) ? items : homeless).add(p);
        // sizes have changed since it was packed: to a free spot, or if there is none it stays, under what is on top of it
        for (Placed p : homeless) {
            Placed spot = spot(p.stack(), p.rifle());
            items.add(spot == null ? p : spot);
        }
    }

    public void save(ItemStack bag) {
        if (items.isEmpty()) bag.remove(Gear.GRID.get());
        else bag.set(Gear.GRID.get(), new GridContents(List.copyOf(items)));
    }

    public List<Placed> items() { return items; }

    /** No bag inside a bag, except an empty rig; no clothes with full pockets; nothing that is itself a filled box. */
    public static boolean storable(ItemStack stack) {
        if (stack.getItem() instanceof WorkBagItem || stack.getItem() instanceof WearItem w && w.wear.place == Place.BACK) return false;
        return !Pockets.full(stack) && stack.getItem().canFitInsideContainerItems() && SurvivalHooks.get().storable(stack);
    }

    public boolean takes(ItemStack stack, boolean rifleSlot) {
        return storable(stack) && carrier.takes(stack) && rifleSlot == SurvivalHooks.get().longGun(stack);
    }

    public @Nullable Placed at(int x, int y) {
        for (Placed p : items) {
            if (p.rifle() ? y < 0 && p.x() == x : x >= p.x() && y >= p.y() && x < p.x() + p.width() && y < p.y() + p.height()) return p;
        }
        return null;
    }

    /** Everything in the way of an item put there, or null when it would stick out. */
    private @Nullable List<Placed> inTheWay(ItemStack stack, int x, int y, boolean turned) {
        List<Placed> out = new ArrayList<>();
        Placed there = new Placed(x, y, turned, stack);
        if (there.rifle()) {
            if (x < 0 || x >= rifles) return null;
            Placed p = at(x, y);
            if (p != null) out.add(p);
            return out;
        }
        if (x < 0 || x + there.width() > width || y + there.height() > height) return null;
        for (Placed p : items) {
            if (!p.rifle() && p.x() < x + there.width() && x < p.x() + p.width() && p.y() < y + there.height() && y < p.y() + p.height()) out.add(p);
        }
        return out;
    }

    private boolean free(ItemStack stack, int x, int y, boolean turned) {
        List<Placed> way = inTheWay(stack, x, y, turned);
        return way != null && way.isEmpty();
    }

    public boolean fits(ItemStack stack, int x, int y, boolean turned) { return free(stack, x, y, turned) && takes(stack, y < 0); }

    /** The first free spot, either way round, with the stack in it; null = none. */
    private @Nullable Placed spot(ItemStack stack, boolean rifle) {
        for (int i = 0; i < (rifle ? rifles : width * height); i++) {
            int x = rifle ? i : i % width, y = rifle ? -1 : i / width;
            for (boolean turned : new boolean[] {false, true}) if (free(stack, x, y, turned)) return new Placed(x, y, turned, stack);
        }
        return null;
    }

    /** Takes up to count out of the stack there. */
    public ItemStack take(Placed p, int count) {
        if (!items.remove(p)) return ItemStack.EMPTY;
        ItemStack out = p.stack().copyWithCount(Math.min(count, p.stack().getCount()));
        int left = p.stack().getCount() - out.getCount();
        if (left > 0) items.add(new Placed(p.x(), p.y(), p.turned(), p.stack().copyWithCount(left)));
        return out;
    }

    /**
     * Puts count of held onto a cell, as a click does: into free space, onto the same item, or in exchange for the one
     * item in the way. Never more than {@link Carry#most} in one place. Returns what is in the hand afterwards.
     */
    public ItemStack put(ItemStack held, int x, int y, boolean turned, int count) {
        if (!takes(held, y < 0)) return held;
        Placed on = at(x, y);
        if (on != null && ItemStack.isSameItemSameComponents(on.stack(), held)) {
            int more = Math.min(count, Carry.most(held) - on.stack().getCount());
            if (more <= 0) return held;
            grow(on, more);
            return held.copyWithCount(held.getCount() - more);
        }
        List<Placed> way = inTheWay(held, x, y, turned);
        if (way == null || way.size() > 1) return held;
        if (way.isEmpty()) {
            int n = Math.min(count, Carry.most(held));
            items.add(new Placed(x, y, turned, held.copyWithCount(n)));
            return held.copyWithCount(held.getCount() - n);
        }
        if (held.getCount() > Carry.most(held)) return held;
        items.remove(way.getFirst());
        items.add(new Placed(x, y, turned, held.copy()));
        return way.getFirst().stack().copy();
    }

    private void grow(Placed p, int more) {
        items.set(items.indexOf(p), new Placed(p.x(), p.y(), p.turned(), p.stack().copyWithCount(p.stack().getCount() + more)));
    }

    /** Adds what fits, same items first, then the first free spot either way round. Returns the rest. */
    public ItemStack insert(ItemStack stack) {
        ItemStack left = stack.copy();
        boolean rifle = SurvivalHooks.get().longGun(stack);
        if (stack.isEmpty() || !takes(stack, rifle)) return left;
        for (Placed p : List.copyOf(items)) {
            int more = Math.min(left.getCount(), Carry.most(left) - p.stack().getCount());
            if (more <= 0 || !ItemStack.isSameItemSameComponents(p.stack(), left)) continue;
            grow(p, more);
            left.shrink(more);
        }
        for (Placed spot; !left.isEmpty() && (spot = spot(left, rifle)) != null; ) {
            int n = Math.min(left.getCount(), Carry.most(left));
            items.add(new Placed(spot.x(), spot.y(), spot.turned(), left.copyWithCount(n)));
            left.shrink(n);
        }
        return left;
    }
}

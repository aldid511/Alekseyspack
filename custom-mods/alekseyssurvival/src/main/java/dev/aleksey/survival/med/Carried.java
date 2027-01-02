package dev.aleksey.survival.med;

import dev.aleksey.survival.gear.Grid;
import dev.aleksey.survival.gear.GridContents;
import dev.aleksey.survival.gear.GridContents.Placed;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The medicine someone carries: hotbar, main rows, rig, and the backpack when there is time to open it. Works on both sides. */
public final class Carried {
    private Carried() {}

    public static Map<Med, Integer> count(Player p, boolean backpack) {
        Map<Med, Integer> out = new EnumMap<>(Med.class);
        for (ItemStack s : p.getInventory().items) add(out, s);
        for (ItemStack s : p.getInventory().offhand) add(out, s);
        for (Placed in : GridContents.of(Worn.get(p, Place.BODY)).items()) add(out, in.stack());
        if (backpack) for (Placed in : GridContents.of(Worn.get(p, Place.BACK)).items()) add(out, in.stack());
        return out;
    }

    private static void add(Map<Med, Integer> out, ItemStack s) { if (s.getItem() instanceof MedItem m) out.merge(m.med, s.getCount(), Integer::sum); }

    static boolean has(Player p, ItemStack what) { return !find(p, what, false).isEmpty(); }

    /** Takes one away: from the inventory first, then rig, then backpack. Empty if there is none left. */
    static ItemStack take(Player p, ItemStack what) { return find(p, what, true); }

    private static ItemStack find(Player p, ItemStack what, boolean take) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (ItemStack.isSameItemSameComponents(inv.getItem(i), what)) return take ? inv.removeItem(i, 1) : inv.getItem(i);
        }
        for (Place place : new Place[] {Place.BODY, Place.BACK}) {
            ItemStack bag = Worn.get(p, place);
            Grid grid = new Grid(bag);
            for (Placed in : java.util.List.copyOf(grid.items())) {
                if (!ItemStack.isSameItemSameComponents(in.stack(), what)) continue;
                if (!take) return in.stack();
                ItemStack one = grid.take(in, 1);
                grid.save(bag);
                return one;
            }
        }
        return ItemStack.EMPTY;
    }
}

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

    /** Uses one up. False if there is none left. */
    static boolean take(Player p, Med med) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (!(inv.getItem(i).getItem() instanceof MedItem m) || m.med != med) continue;
            inv.removeItem(i, 1);
            return true;
        }
        for (Place place : new Place[] {Place.BODY, Place.BACK}) {
            ItemStack bag = Worn.get(p, place);
            Grid grid = new Grid(bag);
            for (Placed in : java.util.List.copyOf(grid.items())) {
                if (!(in.stack().getItem() instanceof MedItem m) || m.med != med) continue;
                grid.take(in, 1);
                grid.save(bag);
                return true;
            }
        }
        return false;
    }
}

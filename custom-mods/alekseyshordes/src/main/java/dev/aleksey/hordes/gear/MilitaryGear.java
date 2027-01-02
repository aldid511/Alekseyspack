package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.Gear;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Wear;
import dev.aleksey.survival.gear.WearItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Police and army gear is the Survival mod's (scripts/data/gear.csv). Here: what zombies wear of it, and what became of the old military sets. */
public final class MilitaryGear {
    private MilitaryGear() {}

    public static final int MAX_TIER = 5;
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Place[] PLACES = {Place.HEAD, Place.BODY, Place.PANTS, Place.SHOES};
    private static final String[] OLD = {"helmet", "chestplate", "leggings", "boots"};

    /** Called from ModRegistry. Pieces of the old sets in a world become the new piece of their place and tier. */
    public static void init() {
        for (int t = 1; t <= MAX_TIER; t++) for (int i = 0; i < OLD.length; i++)
            ModRegistry.ITEMS.addAlias(AlekseysHordes.id("military_h" + t + "_" + OLD[i]), AlekseysSurvival.id(Wear.best(PLACES[i], t).id));
    }

    public static Place place(EquipmentSlot slot) {
        for (int i = 0; i < SLOTS.length; i++) if (SLOTS[i] == slot) return PLACES[i];
        throw new IllegalArgumentException(slot.getName());
    }

    /** The piece of this tier for a zombie; carriers come without a plate, as plates are worth more than the rest. */
    public static ItemStack piece(EquipmentSlot slot, int tier) { return Gear.stack(Wear.best(place(slot), tier)); }

    /** How many of its four places wear police or army gear. */
    public static int pieces(LivingEntity e) {
        int n = 0;
        for (EquipmentSlot slot : SLOTS) if (is(e.getItemBySlot(slot))) n++;
        return n;
    }

    public static boolean is(ItemStack stack) { return stack.getItem() instanceof WearItem w && w.wear.armor; }
}

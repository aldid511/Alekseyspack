package dev.aleksey.survival.gear;

import net.minecraft.world.item.ItemStack;

/** An item with a grid of its own: chest rigs, backpacks and work bags. */
public interface Carrier {
    int gridWidth();
    int gridHeight();
    default int rifleSlots() { return 0; }
    /** What this kind of bag is for; what no bag takes is in {@link Grid#storable}. */
    default boolean takes(ItemStack stack) { return true; }

    static boolean is(ItemStack stack) { return stack.getItem() instanceof Carrier c && c.gridWidth() > 0; }
}

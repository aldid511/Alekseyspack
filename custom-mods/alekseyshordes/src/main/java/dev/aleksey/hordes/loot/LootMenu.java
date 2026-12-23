package dev.aleksey.hordes.loot;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DataSlot;

/** A chest window that also tells the client whether the container is still being searched. */
public final class LootMenu extends ChestMenu {
    private final DataSlot searching;

    private LootMenu(int id, Inventory inv, Container box, int rows, DataSlot flag) {
        super(LootRegistry.MENUS.get(rows - 1).get(), id, inv, box, rows);
        searching = addDataSlot(flag);
    }

    /** Server side. */
    static LootMenu open(int id, Inventory inv, SupplyCrateBlockEntity box, int rows) {
        return new LootMenu(id, inv, box, rows, new DataSlot() {
            @Override
            public int get() { return box.searching() ? 1 : 0; }

            @Override
            public void set(int value) {}
        });
    }

    /** Client side: the contents and the flag arrive from the server. */
    static LootMenu client(int id, Inventory inv, int rows) {
        return new LootMenu(id, inv, new SimpleContainer(rows * 9), rows, DataSlot.standalone());
    }

    public boolean searching() { return searching.get() != 0; }
}

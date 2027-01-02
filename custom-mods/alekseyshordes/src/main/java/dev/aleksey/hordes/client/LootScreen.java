package dev.aleksey.hordes.client;

import dev.aleksey.hordes.loot.LootMenu;
import dev.aleksey.survival.client.LootingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;

/**
 * The chest window of a loot container, under a grey veil while it is searched.
 */
public final class LootScreen extends LootingScreen {
    public LootScreen(ChestMenu menu, Inventory inv, Component title) { super(menu, inv, title); }

    @Override
    protected boolean searching() { return menu instanceof LootMenu loot && loot.searching(); }
}

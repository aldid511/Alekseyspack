package dev.aleksey.hordes.ammo;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;

/**
 * TaCZ writes a max stack size onto ammo once it is in an inventory, but rounds from our loot don't carry it yet, so
 * they can't join the player's stacks. Before a pickup, or when a box is opened, copy it over from a stack of the
 * same ammo the player already holds.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class AmmoStacks {
    private static final ResourceLocation AMMO = ResourceLocation.fromNamespaceAndPath("tacz", "ammo");

    private AmmoStacks() {}

    @SubscribeEvent
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        match(event.getPlayer().getInventory(), event.getItemEntity().getItem());
    }

    @SubscribeEvent
    public static void onOpen(PlayerContainerEvent.Open event) {
        Inventory inventory = event.getEntity().getInventory();
        for (Slot slot : event.getContainer().slots) {
            if (slot.container != inventory && match(inventory, slot.getItem())) slot.setChanged();
        }
    }

    /** True if {@code stack} was changed. */
    private static boolean match(Inventory inventory, ItemStack stack) {
        if (stack.isEmpty() || !AMMO.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) return false;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack held = inventory.getItem(i);
            if (!held.is(stack.getItem())
                    || !Objects.equals(held.get(DataComponents.CUSTOM_DATA), stack.get(DataComponents.CUSTOM_DATA))) continue;
            int size = held.getMaxStackSize();
            if (size > stack.getMaxStackSize() && stack.getCount() <= size) {
                stack.set(DataComponents.MAX_STACK_SIZE, size);
                return true;
            }
        }
        return false;
    }
}

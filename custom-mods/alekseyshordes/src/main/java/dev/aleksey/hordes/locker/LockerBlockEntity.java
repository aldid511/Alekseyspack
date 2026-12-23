package dev.aleksey.hordes.locker;

import dev.aleksey.hordes.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * One full loadout, laid out like the player's own screen so the plain five-row chest screen shows it:
 * 0-3 head to feet, 4 offhand, 5-8 blocked, 9-35 main inventory, 36-44 hotbar.
 */
public class LockerBlockEntity extends BaseContainerBlockEntity {
    public static final int SIZE = 45;
    private static final int OFFHAND = 4, MAIN = 9, HOTBAR = 36;
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);

    public LockerBlockEntity(BlockPos pos, BlockState state) { super(ModRegistry.LOCKER_BE.get(), pos, state); }

    /** The slot of the player's inventory that a locker slot stands for, or -1 for a blocked one. */
    private static int playerSlot(int slot) {
        if (slot < OFFHAND) return Inventory.INVENTORY_SIZE + 3 - slot; // the inventory counts armor from the feet up
        if (slot == OFFHAND) return Inventory.SLOT_OFFHAND;
        if (slot < MAIN) return -1;
        return slot < HOTBAR ? slot : slot - HOTBAR;
    }

    /** Trades everything the player wears and carries for what is in the locker. Cursed armor stays on. */
    public void swap(ServerPlayer player) {
        Inventory inv = player.getInventory();
        boolean wasEmpty = isEmpty();
        if (wasEmpty && inv.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.alekseyshordes.locker_empty"), true);
            return;
        }
        for (int i = 0; i < SIZE; i++) {
            int slot = playerSlot(i);
            if (slot < 0) continue;
            ItemStack worn = inv.getItem(slot);
            if (i < OFFHAND && !player.isCreative()
                    && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) continue;
            ItemStack stored = items.get(i);
            items.set(i, worn);
            inv.setItem(slot, stored);
        }
        inv.setChanged();
        setChanged();
        player.displayClientMessage(Component.translatable("message.alekseyshordes.locker_" + (wasEmpty ? "stored" : "equipped"), getName()), true);
        level.playSound(null, worldPosition, SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.BLOCKS, 1f, 1f);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < OFFHAND ? armorSlot(stack) == ARMOR[slot] : playerSlot(slot) >= 0;
    }

    private static EquipmentSlot armorSlot(ItemStack stack) {
        EquipmentSlot special = stack.getEquipmentSlot();
        if (special != null) return special;
        Equipable equipable = Equipable.get(stack);
        return equipable == null ? null : equipable.getEquipmentSlot();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new Menu(id, inv, this); }

    /** The client shows an ordinary chest; the server refuses items in the wrong slot. */
    private static final class Menu extends ChestMenu {
        Menu(int id, Inventory inv, Container locker) {
            super(MenuType.GENERIC_9x5, id, inv, locker, 5);
            for (int i = 0; i < MAIN; i++) {
                Slot old = slots.get(i);
                Slot slot = new Slot(locker, i, old.x, old.y) {
                    @Override
                    public boolean mayPlace(ItemStack stack) { return container.canPlaceItem(getContainerSlot(), stack); }

                    @Override
                    public int getMaxStackSize() { return getContainerSlot() < OFFHAND ? 1 : super.getMaxStackSize(); }
                };
                slot.index = i;
                slots.set(i, slot);
            }
        }
    }

    @Override
    public int getContainerSize() { return SIZE; }

    @Override
    protected NonNullList<ItemStack> getItems() { return items; }

    @Override
    protected void setItems(NonNullList<ItemStack> list) { items = list; }

    @Override
    protected Component getDefaultName() { return Component.translatable("block.alekseyshordes.loadout_locker"); }

    @Override
    public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
    }
}

package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** 27-slot crate. Contents are rolled once, on first open, from the current H tier. */
public class SupplyCrateBlockEntity extends RandomizableContainerBlockEntity {
    private static final int SIZE = 27;
    private NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private boolean rolled;

    public SupplyCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.SUPPLY_CRATE_BE.get(), pos, state);
    }

    @Override
    public int getContainerSize() {
        return SIZE;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> list) {
        items = list;
    }

    @Override
    protected Component getDefaultName() {
        return Component.literal("Supply Crate");
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        roll();
        return ChestMenu.threeRows(id, inv, this);
    }

    private void roll() {
        if (rolled || !(level instanceof ServerLevel sl)) return;
        rolled = true;
        CrateKind preferred = getBlockState().getValue(SupplyCrateBlock.KIND);
        List<ItemStack> loot = CrateLoot.roll(sl, preferred);
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) free.add(i);
        for (ItemStack s : loot) {
            if (free.isEmpty()) break;
            items.set(free.remove(sl.getRandom().nextInt(free.size())), s);
        }
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items, registries);
        rolled = tag.getBoolean("Rolled");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putBoolean("Rolled", rolled);
    }
}

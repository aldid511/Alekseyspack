package dev.aleksey.survival.gear;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.INBTSerializable;

/** The top, the gloves and the backpack a player wears: the places Minecraft has no slot for. Saved with the player. */
public final class Worn implements INBTSerializable<CompoundTag> {
    private final NonNullList<ItemStack> own = NonNullList.withSize(Place.values().length, ItemStack.EMPTY);

    public static ItemStack get(Player p, Place place) {
        return place.vanilla != null ? p.getInventory().armor.get(place.vanilla.getIndex()) : p.getData(Gear.WORN).own.get(place.ordinal());
    }

    /** No pockets are moved: for the client's copy, death and loading. */
    public static void setRaw(Player p, Place place, ItemStack stack) {
        if (place.vanilla != null) p.getInventory().armor.set(place.vanilla.getIndex(), stack);
        else p.getData(Gear.WORN).own.set(place.ordinal(), stack);
    }

    /** Puts a piece on (or nothing) and returns the old one with its contents. */
    public static ItemStack swap(Player p, Place place, ItemStack piece) {
        ItemStack old = get(p, place);
        // vanilla's slots do this by themselves (InventoryMixin), for whatever way the piece comes and goes
        if (place.vanilla != null) {
            p.getInventory().setItem(36 + place.vanilla.getIndex(), piece);
            return old;
        }
        Pockets.pack(p, place, old);
        setRaw(p, place, piece);
        Pockets.unpack(p, place, piece);
        return old;
    }

    /** Seconds of searching saved by gloves, as a factor on the time. */
    public static float searchTime(Player p) { return get(p, Place.GLOVES).getItem() instanceof WearItem w ? 100f / (100 + w.wear.search) : 1; }

    /** Where this would be worn, or null. */
    public static @javax.annotation.Nullable Place placeOf(Player p, ItemStack stack) {
        for (Place place : Place.values()) if (!stack.isEmpty() && fits(p, place, stack)) return place;
        return null;
    }

    /** Whether this can be worn there; other mods' armor fits its vanilla slot. */
    public static boolean fits(Player p, Place place, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof WearItem w) return w.wear.place == place;
        return place.vanilla != null && p.getEquipmentSlotForItem(stack) == place.vanilla && stack.canEquip(place.vanilla, p);
    }

    @Override
    public CompoundTag serializeNBT(HolderLookup.Provider reg) { return ContainerHelper.saveAllItems(new CompoundTag(), own, reg); }

    @Override
    public void deserializeNBT(HolderLookup.Provider reg, CompoundTag tag) {
        own.clear();
        ContainerHelper.loadAllItems(tag, own, reg);
    }
}

package dev.aleksey.hordes.defense;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** Keeps a picked-up defense block's health on the item, so moving it doesn't heal it. */
public final class DefenseItemData {
    private static final String KEY = "alekseyshordes_health";

    private DefenseItemData() {}

    public static void setHealth(ItemStack stack, int health) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt(KEY, health));
    }

    public static int health(ItemStack stack, int fallback) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(KEY) ? tag.getInt(KEY) : fallback;
    }
}

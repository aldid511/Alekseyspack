package dev.aleksey.survival.gear;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;

/** The seven places you wear something. Four are Minecraft's own armor slots, so jetpacks and power armor keep working; three are ours (Worn). */
public enum Place {
    HEAD(EquipmentSlot.HEAD), TOP(null), BODY(EquipmentSlot.CHEST), PANTS(EquipmentSlot.LEGS), GLOVES(null), SHOES(EquipmentSlot.FEET), BACK(null);

    /** Null for our own places. */
    public final @Nullable EquipmentSlot vanilla;

    Place(@Nullable EquipmentSlot vanilla) { this.vanilla = vanilla; }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public Component title() { return Component.translatable("alekseyssurvival.place." + id()); }
}

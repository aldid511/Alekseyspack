package dev.aleksey.hordes.melee;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** How far a shot carries, as a share of an unsilenced one (balancing.md, "Melee"). */
public final class GunNoise {
    public static final double SILENCED = 0.375;

    private GunNoise() {}

    /** Whether the shooter's TaCZ gun has a silencer on its muzzle. */
    public static boolean silenced(Entity shooter) {
        if (!(shooter instanceof LivingEntity living)) return false;
        ItemStack gun = living.getMainHandItem();
        if (!"tacz".equals(BuiltInRegistries.ITEM.getKey(gun.getItem()).getNamespace())) return false;
        String muzzle = gun.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag()
                .getCompound("AttachmentMUZZLE").getCompound("components").getCompound("minecraft:custom_data").getString("AttachmentId");
        return muzzle.contains("silencer");
    }
}

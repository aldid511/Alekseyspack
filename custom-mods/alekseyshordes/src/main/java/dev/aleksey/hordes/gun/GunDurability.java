package dev.aleksey.hordes.gun;

import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * Gun wear, stored in vanilla damage components. Guns from crates spawn damaged; the repair kit restores some of it.
 * Wear has no firing penalty yet; it only shows on the durability bar.
 */
public final class GunDurability {
    private GunDurability() {}

    public static final int MAX = 600;

    /** Gives the gun a durability bar and spawns it worn by min to max percent. */
    public static void wear(ItemStack gun, RandomSource rnd, int min, int max) {
        gun.set(DataComponents.MAX_DAMAGE, MAX);
        gun.set(DataComponents.DAMAGE, MAX * (min + rnd.nextInt(max - min + 1)) / 100);
    }

    /** @return true when a worn gun was repaired by up to {@code amount}. Guns without a bar are left alone. */
    public static boolean repair(ItemStack gun, int amount) {
        if (gun.isEmpty() || !gun.isDamageableItem() || gun.getDamageValue() == 0) return false;
        gun.setDamageValue(Math.max(0, gun.getDamageValue() - amount));
        return true;
    }
}

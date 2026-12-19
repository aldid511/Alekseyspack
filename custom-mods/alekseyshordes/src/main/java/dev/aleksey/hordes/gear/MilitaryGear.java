package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.ModRegistry;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Military armor set. Placeholder material (iron) until a custom ArmorMaterial and textures land.
 * Zombie hits ignore regular armor almost entirely and only partly respect this armor (see {@link GearDamage}).
 */
public final class MilitaryGear {
    private MilitaryGear() {}

    public static final DeferredItem<ArmorItem> HELMET = reg("military_helmet", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> CHEST = reg("military_chestplate", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGS = reg("military_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS = reg("military_boots", ArmorItem.Type.BOOTS);

    /** Called from ModRegistry so the items register with the rest of the mod. */
    public static void init() {}

    private static DeferredItem<ArmorItem> reg(String id, ArmorItem.Type type) {
        return ModRegistry.ITEMS.register(id, () -> new ArmorItem(ArmorMaterials.IRON, type,
                new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(1)));
    }
}

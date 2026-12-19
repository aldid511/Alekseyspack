package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.ModRegistry;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Military armor, 4 pieces per H tier (H1-H5). Placeholder material (iron) until custom textures land.
 * Use {@link #piece(int, ArmorItem.Type)} to get a piece; tier is 1-based.
 */
public final class MilitaryGear {
    private MilitaryGear() {}

    public static final int MAX_TIER = 5;
    private static final ArmorItem.Type[] TYPES = {ArmorItem.Type.HELMET, ArmorItem.Type.CHESTPLATE,
            ArmorItem.Type.LEGGINGS, ArmorItem.Type.BOOTS};
    private static final String[] SUFFIX = {"helmet", "chestplate", "leggings", "boots"};

    private static final List<DeferredItem<MilitaryArmorItem>> PIECES = new ArrayList<>();

    static {
        for (int t = 1; t <= MAX_TIER; t++) {
            for (int i = 0; i < TYPES.length; i++) {
                final int tier = t;
                final ArmorItem.Type type = TYPES[i];
                PIECES.add(ModRegistry.ITEMS.register("military_h" + t + "_" + SUFFIX[i],
                        () -> new MilitaryArmorItem(ArmorMaterials.IRON, type, tier,
                                new Item.Properties().rarity(Rarity.UNCOMMON).stacksTo(1))));
            }
        }
    }

    /** Called from ModRegistry so the static block runs with the rest of the mod. */
    public static void init() {}

    /** The military piece of the given tier and slot type. */
    public static MilitaryArmorItem piece(int tier, ArmorItem.Type type) {
        int idx = (tier - 1) * TYPES.length + List.of(TYPES).indexOf(type);
        return PIECES.get(idx).get();
    }

    /** All military pieces, for creative tabs. */
    public static List<DeferredItem<MilitaryArmorItem>> all() { return PIECES; }
}

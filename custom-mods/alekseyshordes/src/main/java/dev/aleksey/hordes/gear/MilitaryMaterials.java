package dev.aleksey.hordes.gear;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.EnumMap;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * One armor material per H tier so each tier has its own worn texture
 * (textures/models/armor/military_h&lt;N&gt;_layer_1/2.png, made by scripts/gen-military-armor.py).
 * Protection values match the iron placeholder this replaces; balance lives in {@link GearTuning}.
 */
public final class MilitaryMaterials {
    private MilitaryMaterials() {}

    public static final DeferredRegister<ArmorMaterial> MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, AlekseysHordes.MODID);

    @SuppressWarnings("unchecked")
    private static final DeferredHolder<ArmorMaterial, ArmorMaterial>[] TIERS = new DeferredHolder[MilitaryGear.MAX_TIER];

    static {
        for (int t = 1; t <= MilitaryGear.MAX_TIER; t++) {
            String name = "military_h" + t;
            TIERS[t - 1] = MATERIALS.register(name, () -> {
                EnumMap<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
                defense.put(ArmorItem.Type.BOOTS, 2);
                defense.put(ArmorItem.Type.LEGGINGS, 5);
                defense.put(ArmorItem.Type.CHESTPLATE, 6);
                defense.put(ArmorItem.Type.HELMET, 2);
                defense.put(ArmorItem.Type.BODY, 5);
                return new ArmorMaterial(defense, 9, SoundEvents.ARMOR_EQUIP_IRON, () -> Ingredient.of(Items.IRON_INGOT),
                        List.of(new ArmorMaterial.Layer(AlekseysHordes.id(name))), 0f, 0f);
            });
        }
    }

    /** Material of the given tier (1-5). */
    public static Holder<ArmorMaterial> of(int tier) {
        return TIERS[tier - 1];
    }
}

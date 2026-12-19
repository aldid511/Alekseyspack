package dev.aleksey.hordes.village;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Worldgen types for generated houses and villages. Biome hookup is in data/alekseyshordes/neoforge/biome_modifier. */
public final class VillageRegistry {
    private VillageRegistry() {}

    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, AlekseysHordes.MODID);
    public static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, AlekseysHordes.MODID);

    public static final DeferredHolder<Feature<?>, VillageFeature> VILLAGE =
            FEATURES.register("village", () -> new VillageFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<SpacingPlacement>> SPACING =
            PLACEMENTS.register("village_spacing", VillageRegistry::spacingType);

    private static PlacementModifierType<SpacingPlacement> spacingType() {
        return () -> SpacingPlacement.CODEC;
    }

    public static void register(IEventBus modBus) {
        FEATURES.register(modBus);
        PLACEMENTS.register(modBus);
    }
}

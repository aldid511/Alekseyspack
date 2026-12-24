package dev.aleksey.hordes.landmark;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.den.DenPlacement;
import dev.aleksey.hordes.den.DenSites;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Nine district starts around every city site, with or without a den tower. It has the same spread as the dens, so /locate finds the middle district. */
public class CityPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<CityPlacement> CODEC = DenPlacement.CODEC.xmap(CityPlacement::new, p -> p.dens);

    private static final DeferredRegister<StructurePlacementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, AlekseysHordes.MODID);
    private static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<CityPlacement>> TYPE =
            TYPES.register("around_dens", CityPlacement::placementType);

    private static StructurePlacementType<CityPlacement> placementType() { return () -> CODEC; }

    public static void register(IEventBus modBus) {
        TYPES.register(modBus);
        CityClimate.register(modBus);
        OutsideCities.register(modBus);
    }

    /** A copy of the dens' own numbers; the generator writes both. */
    private final DenPlacement dens;

    public CityPlacement(DenPlacement dens) {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, dens.salt(), Optional.empty(), dens.spacing(), dens.separation(), RandomSpreadType.LINEAR);
        this.dens = dens;
    }

    DenPlacement dens() { return dens; }

    @Override
    public ChunkPos getPotentialStructureChunk(long seed, int x, int z) {
        return CityPlan.around(seed, dens.getPotentialStructureChunk(seed, x, z)).base();
    }

    /** No towers in this dimension, no cities. */
    private static boolean hasDens(ChunkGeneratorStructureState state) {
        for (Holder<StructureSet> set : state.possibleStructureSets()) if (set.is(DenSites.DENS)) return true;
        return false;
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        CityPlan plan = CityPlan.find(dens, state.getLevelSeed(), x, z);
        return plan != null && hasDens(state) && CityGround.accepts(state.getLevelSeed(), plan.den(), state.randomState());
    }

    @Override
    public StructurePlacementType<?> type() { return TYPE.get(); }
}

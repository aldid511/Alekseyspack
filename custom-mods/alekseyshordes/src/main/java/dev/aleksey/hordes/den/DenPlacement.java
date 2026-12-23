package dev.aleksey.hordes.den;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Vanilla random spread (spacing and separation in chunks), but never within min_distance blocks of 0, 0 or near the sets in avoid. */
public class DenPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<DenPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(2, 4096).fieldOf("spacing").forGetter(DenPlacement::spacing),
            Codec.intRange(0, 4095).fieldOf("separation").forGetter(DenPlacement::separation),
            Codec.INT.fieldOf("salt").forGetter(p -> p.seedSalt),
            Codec.INT.fieldOf("min_distance").forGetter(p -> p.minDistance),
            ExclusionZone.CODEC.listOf().optionalFieldOf("avoid", List.of()).forGetter(p -> p.avoid)
    ).apply(i, DenPlacement::new));

    private final int seedSalt;
    private final int minDistance;
    private final List<ExclusionZone> avoid;

    public DenPlacement(int spacing, int separation, int salt, int minDistance, List<ExclusionZone> avoid) {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, salt, Optional.empty(), spacing, separation, RandomSpreadType.LINEAR);
        this.seedSalt = salt;
        this.minDistance = minDistance;
        this.avoid = avoid;
    }

    public boolean farEnough(int chunkX, int chunkZ) {
        double x = chunkX * 16.0, z = chunkZ * 16.0;
        return x * x + z * z >= (double) minDistance * minDistance;
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        if (!farEnough(x, z) || !super.isPlacementChunk(state, x, z)) return false;
        for (ExclusionZone a : avoid) if (state.hasStructureChunkInRange(a.otherSet(), x, z, a.chunkCount())) return false;
        return true;
    }

    @Override
    public StructurePlacementType<?> type() {
        return DenSites.SPREAD.get();
    }
}

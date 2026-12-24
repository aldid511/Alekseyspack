package dev.aleksey.hordes.den;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.landmark.CityGround;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryFileCodec;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Vanilla random spread (spacing and separation in chunks), but never within min_distance blocks of 0, 0 or near the sets in avoid. */
public class DenPlacement extends RandomSpreadStructurePlacement {
    /** Like vanilla's exclusion zone, which stops at 16 chunks: a city is wider than that. */
    private static final Codec<ExclusionZone> AVOID = RecordCodecBuilder.create(i -> i.group(
            RegistryFileCodec.create(Registries.STRUCTURE_SET, StructureSet.DIRECT_CODEC, false).fieldOf("other_set").forGetter(ExclusionZone::otherSet),
            Codec.intRange(1, 48).fieldOf("chunk_count").forGetter(ExclusionZone::chunkCount)
    ).apply(i, ExclusionZone::new));

    /** For city sites: which of them have a den tower. None of them within min_distance blocks of 0, 0. */
    private record Towers(float chance, int minDistance) {
        static final Codec<Towers> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.floatRange(0, 1).fieldOf("chance").forGetter(Towers::chance),
                Codec.INT.fieldOf("min_distance").forGetter(Towers::minDistance)
        ).apply(i, Towers::new));
    }

    public static final MapCodec<DenPlacement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(2, 4096).fieldOf("spacing").forGetter(DenPlacement::spacing),
            Codec.intRange(0, 4095).fieldOf("separation").forGetter(DenPlacement::separation),
            Codec.INT.fieldOf("salt").forGetter(p -> p.seedSalt),
            Codec.INT.fieldOf("min_distance").forGetter(p -> p.minDistance),
            AVOID.listOf().optionalFieldOf("avoid", List.of()).forGetter(p -> p.avoid),
            Towers.CODEC.optionalFieldOf("towers").forGetter(p -> p.towers)
    ).apply(i, DenPlacement::new));

    private final int seedSalt;
    private final int minDistance;
    private final List<ExclusionZone> avoid;
    private final Optional<Towers> towers;

    public DenPlacement(int spacing, int separation, int salt, int minDistance, List<ExclusionZone> avoid, Optional<Towers> towers) {
        super(Vec3i.ZERO, FrequencyReductionMethod.DEFAULT, 1.0F, salt, Optional.empty(), spacing, separation, RandomSpreadType.LINEAR);
        this.seedSalt = salt;
        this.minDistance = minDistance;
        this.avoid = avoid;
        this.towers = towers;
    }

    /** The salt; the one in the parent class is protected. */
    public int salt() { return seedSalt; }

    /** Whether the city at this site has a den tower. It says nothing about the land, see {@link CityGround#accepts}. */
    public boolean hasTower(long seed, ChunkPos site) {
        if (towers.isEmpty()) return true;
        if (!fartherThan(towers.get().minDistance, site.x, site.z)) return false;
        long mixed = RandomSupport.mixStafford13(seed ^ RandomSupport.mixStafford13(site.toLong() + seedSalt));
        return (mixed >>> 40) * 0x1p-24 < towers.get().chance;
    }

    public boolean farEnough(int chunkX, int chunkZ) { return fartherThan(minDistance, chunkX, chunkZ); }

    private static boolean fartherThan(int distance, int chunkX, int chunkZ) {
        double x = chunkX * 16.0, z = chunkZ * 16.0;
        return x * x + z * z >= (double) distance * distance;
    }

    @Override
    protected boolean isPlacementChunk(ChunkGeneratorStructureState state, int x, int z) {
        if (!farEnough(x, z) || !super.isPlacementChunk(state, x, z)) return false;
        ChunkPos here = new ChunkPos(x, z);
        if (towers.isPresent() && !(hasTower(state.getLevelSeed(), here) && CityGround.accepts(state.getLevelSeed(), here, state.randomState()))) return false;
        for (ExclusionZone a : avoid) if (state.hasStructureChunkInRange(a.otherSet(), x, z, a.chunkCount())) return false;
        return true;
    }

    @Override
    public StructurePlacementType<?> type() {
        return DenSites.SPREAD.get();
    }
}

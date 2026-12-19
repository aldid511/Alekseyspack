package dev.aleksey.hordes.village;

import dev.aleksey.hordes.loot.CrateKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import com.mojang.serialization.Codec;

/**
 * Places 1-4 small houses around a spaced village origin. Worldgen may only write about one chunk beyond the chunk
 * being generated, so every house footprint must stay inside that reach or it is skipped.
 */
public class VillageFeature extends Feature<NoneFeatureConfiguration> {
    /** Nine 13-block grid slots, so neighbouring 9x9 house footprints keep a 4-block gap. */
    private static final int[][] GRID = {
            {0, 0}, {13, 0}, {-13, 0}, {0, 13}, {0, -13}, {13, 13}, {-13, -13}, {13, -13}, {-13, 13}};

    public VillageFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource rnd = ctx.random();
        BlockPos o = ctx.origin();
        int chunkX = o.getX() >> 4;
        int chunkZ = o.getZ() >> 4;
        int houses = 1 + rnd.nextInt(3) + (rnd.nextFloat() < 0.5f ? 1 : 0);
        List<int[]> spots = new ArrayList<>(List.of(GRID));
        boolean any = false;
        for (int i = 0; i < houses && !spots.isEmpty(); i++) {
            int[] s = spots.remove(rnd.nextInt(spots.size()));
            int x = o.getX() + s[0];
            int z = o.getZ() + s[1];
            if (!inReach(x, z, chunkX, chunkZ)) continue;
            CrateKind kind = CrateKind.values()[rnd.nextInt(CrateKind.values().length)];
            any |= HouseBuilder.build(level, x, z, kind, rnd);
        }
        return any;
    }

    private static boolean inReach(int x, int z, int chunkX, int chunkZ) {
        return Math.abs(((x - 4) >> 4) - chunkX) <= 1 && Math.abs(((x + 4) >> 4) - chunkX) <= 1
                && Math.abs(((z - 4) >> 4) - chunkZ) <= 1 && Math.abs(((z + 4) >> 4) - chunkZ) <= 1;
    }
}

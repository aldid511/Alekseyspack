package dev.aleksey.hordes.village;

import com.mojang.serialization.Codec;
import dev.aleksey.hordes.loot.CrateKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Places 1-4 small houses around a spaced village origin. Worldgen may only write about one chunk beyond the chunk
 * being generated, so during worldgen every footprint must stay inside that reach or it is skipped.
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
        BlockPos o = ctx.origin();
        return build(ctx.level(), o.getX(), o.getZ(), ctx.random(), true, o.getX() >> 4, o.getZ() >> 4) > 0;
    }

    /**
     * Builds a village centred on (ox, oz). Houses are picked from the grid; about one in four houses is a complex,
     * a second house of the same kind right beside it.
     *
     * @param reachChunkX chunk coordinates for the worldgen reach check; pass {@code worldgen=false} to skip it.
     * @return number of houses placed (complexes count as two).
     */
    public static int build(LevelAccessor level, int ox, int oz, RandomSource rnd, boolean worldgen,
                            int chunkX, int chunkZ) {
        int houses = 1 + rnd.nextInt(3) + (rnd.nextFloat() < 0.5f ? 1 : 0);
        List<int[]> spots = new ArrayList<>(List.of(GRID));
        int placed = 0;
        for (int i = 0; i < houses && !spots.isEmpty(); i++) {
            int[] s = spots.remove(rnd.nextInt(spots.size()));
            int x = ox + s[0];
            int z = oz + s[1];
            if (worldgen && !inReach(x, z, chunkX, chunkZ)) continue;
            Building type = Building.pick(rnd);
            CrateKind kind = type.kind() != null ? type.kind() : CrateKind.values()[rnd.nextInt(CrateKind.values().length)];
            boolean complex = type == Building.HOUSE && rnd.nextFloat() < 0.25f;
            // Complexes stay on the 9x9 lot so the twin cannot tear down the first house's walls.
            int floorY = HouseBuilder.build(level, x, z, kind, type, rnd, worldgen,
                    type == Building.HOUSE && !complex && rnd.nextBoolean());
            if (floorY == HouseBuilder.FAILED) continue;
            placed++;
            if (complex && (!worldgen || inReach(x + 8, z, chunkX, chunkZ))) {
                int twin = HouseBuilder.build(level, x + 8, z, kind, Building.HOUSE, rnd, worldgen, false);
                if (twin != HouseBuilder.FAILED) {
                    // Complex: a breezeway at x+4 joins the two houses (walls at x+3 and x+5).
                    HouseBuilder.connect(level, x + 3, x + 4, x + 5, z, floorY);
                    placed++;
                }
            }
        }
        return placed;
    }

    private static boolean inReach(int x, int z, int chunkX, int chunkZ) {
        return Math.abs(((x - 6) >> 4) - chunkX) <= 1 && Math.abs(((x + 6) >> 4) - chunkX) <= 1
                && Math.abs(((z - 6) >> 4) - chunkZ) <= 1 && Math.abs(((z + 6) >> 4) - chunkZ) <= 1;
    }
}

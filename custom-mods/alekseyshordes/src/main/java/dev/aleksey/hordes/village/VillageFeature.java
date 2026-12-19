package dev.aleksey.hordes.village;

import com.mojang.serialization.Codec;
import dev.aleksey.hordes.loot.CrateKind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * Places a village around a spaced origin: a plaza with a well at the centre, houses on a 13-block grid (small,
 * medium or large by size roll), and gravel streets in the gaps between lots. Worldgen may only write about one chunk
 * beyond the chunk being generated, so every write is checked against that reach.
 */
public class VillageFeature extends Feature<NoneFeatureConfiguration> {
    /** Eight 13-block grid slots around the plaza. Adjacent 9x9 lots keep a 4-block gap for streets. */
    private static final int[][] GRID = {
            {-13, -13}, {0, -13}, {13, -13}, {-13, 0}, {13, 0}, {-13, 13}, {0, 13}, {13, 13}};

    public VillageFeature(Codec<NoneFeatureConfiguration> codec) {
        super(codec);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        BlockPos o = ctx.origin();
        return build(ctx.level(), o.getX(), o.getZ(), ctx.random(), true, o.getX() >> 4, o.getZ() >> 4) > 0;
    }

    /** Village size: small 1-3 houses (half of villages), medium 4-6, large 7-8. */
    private static int housesFor(RandomSource rnd) {
        float r = rnd.nextFloat();
        return r < 0.5f ? 1 + rnd.nextInt(3) : r < 0.85f ? 4 + rnd.nextInt(3) : 7 + rnd.nextInt(2);
    }

    /**
     * Builds a village centred on (ox, oz).
     *
     * @param worldgen false for the /hordevillage command, which skips the worldgen reach checks.
     * @param chunkX   chunk of the feature origin, for the reach check during worldgen.
     * @return number of buildings placed (a complex counts as two).
     */
    public static int build(LevelAccessor level, int ox, int oz, RandomSource rnd, boolean worldgen,
                            int chunkX, int chunkZ) {
        int houses = housesFor(rnd);
        boolean large = houses >= 7;
        List<int[]> spots = new ArrayList<>(List.of(GRID));
        List<int[]> lots = new ArrayList<>(); // {x, z, half-size} of every built lot, used to route streets
        int placed = 0;
        for (int i = 0; i < houses && !spots.isEmpty(); i++) {
            int[] s = spots.remove(rnd.nextInt(spots.size()));
            int x = ox + s[0];
            int z = oz + s[1];
            if (worldgen && !inReach(x, z, chunkX, chunkZ)) continue;
            Building type = Building.pick(rnd, large);
            CrateKind kind = type.kind() != null ? type.kind() : CrateKind.values()[rnd.nextInt(CrateKind.values().length)];
            boolean complex = type == Building.HOUSE && rnd.nextFloat() < 0.25f;
            // Complexes stay on the 9x9 lot so the twin cannot tear down the first house's walls.
            boolean yard = type == Building.HOUSE && !complex && rnd.nextBoolean();
            int floorY = HouseBuilder.build(level, x, z, kind, type, rnd, worldgen, yard);
            if (floorY == HouseBuilder.FAILED) continue;
            placed++;
            lots.add(new int[] {x, z, yard ? 6 : 4});
            if (complex && (!worldgen || inReach(x + 8, z, chunkX, chunkZ))) {
                int twin = HouseBuilder.build(level, x + 8, z, kind, Building.HOUSE, rnd, worldgen, false);
                if (twin != HouseBuilder.FAILED) {
                    // Complex: a breezeway at x+4 joins the two houses (walls at x+3 and x+5).
                    HouseBuilder.connect(level, x + 3, x + 4, x + 5, z, floorY);
                    lots.add(new int[] {x + 8, z, 4});
                    placed++;
                }
            }
        }
        if (placed > 0) {
            plaza(level, ox, oz, worldgen, chunkX, chunkZ);
            streets(level, ox, oz, worldgen, chunkX, chunkZ, lots);
        }
        return placed;
    }

    /** Gravel plaza, 5x5, with a stone-brick well at the centre (water in the shaft). */
    private static void plaza(LevelAccessor level, int ox, int oz, boolean worldgen, int chunkX, int chunkZ) {
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();
        BlockState brick = Blocks.STONE_BRICKS.defaultBlockState();
        int hc = HouseBuilder.surface(level, ox, oz, worldgen);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int x = ox + dx, z = oz + dz;
                if (!writable(x, z, worldgen, chunkX, chunkZ)) continue;
                int h = HouseBuilder.surface(level, x, z, worldgen);
                place(level, x, h - 1, z, gravel);
            }
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!writable(ox + dx, oz + dz, worldgen, chunkX, chunkZ)) continue;
                if (dx == 0 && dz == 0) {
                    place(level, ox, hc - 1, oz, Blocks.WATER.defaultBlockState());
                } else {
                    place(level, ox + dx, hc, oz + dz, brick);
                }
            }
        }
    }

    /** Gravel streets on the lines 6 mod 13 from the origin, where no lot is built. */
    private static void streets(LevelAccessor level, int ox, int oz, boolean worldgen, int chunkX, int chunkZ,
                                List<int[]> lots) {
        BlockState gravel = Blocks.GRAVEL.defaultBlockState();
        for (int dx = -20; dx <= 20; dx++) {
            for (int dz = -20; dz <= 20; dz++) {
                boolean onStreet = Math.floorMod(dx - 6, 13) == 0 || Math.floorMod(dz - 6, 13) == 0;
                if (!onStreet) continue;
                int x = ox + dx, z = oz + dz;
                if (!writable(x, z, worldgen, chunkX, chunkZ) || inAnyLot(x, z, lots)) continue;
                int h = HouseBuilder.surface(level, x, z, worldgen);
                place(level, x, h - 1, z, gravel);
            }
        }
    }

    private static boolean inAnyLot(int x, int z, List<int[]> lots) {
        for (int[] l : lots) {
            if (Math.abs(x - l[0]) <= l[2] && Math.abs(z - l[1]) <= l[2]) return true;
        }
        return false;
    }

    private static boolean writable(int x, int z, boolean worldgen, int chunkX, int chunkZ) {
        return !worldgen || (Math.abs((x >> 4) - chunkX) <= 1 && Math.abs((z >> 4) - chunkZ) <= 1);
    }

    private static boolean inReach(int x, int z, int chunkX, int chunkZ) {
        return Math.abs(((x - 6) >> 4) - chunkX) <= 1 && Math.abs(((x + 6) >> 4) - chunkX) <= 1
                && Math.abs(((z - 6) >> 4) - chunkZ) <= 1 && Math.abs(((z + 6) >> 4) - chunkZ) <= 1;
    }

    private static void place(LevelAccessor level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }
}

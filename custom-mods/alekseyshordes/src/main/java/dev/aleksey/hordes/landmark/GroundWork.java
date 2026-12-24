package dev.aleksey.hordes.landmark;

import java.util.Arrays;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Prepares land that already exists for buildings placed by command: takes trees away and, for a city, levels the
 * ground and slopes the edge back to the land around. New worlds do not need it, see {@link CityGround}.
 */
public final class GroundWork {
    /** The edge around the levelled land, in blocks. */
    private static final int EDGE = 32;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private GroundWork() {}

    /** Levels the footprint of /hordecity around this chunk. Returns the first free height. */
    public static int levelCity(ServerLevel level, int middleX, int middleZ) {
        int x0 = middleX - CityPlan.CELL * 3 / 2, z0 = middleZ - CityPlan.CELL * 3 / 2, size = 3 * CityPlan.CELL + CityPlan.STREET;
        return prepare(level, x0, z0, x0 + size - 1, z0 + size - 1, true);
    }

    public static void clearTrees(ServerLevel level, int middleX, int middleZ, int radius) {
        prepare(level, middleX - radius, middleZ - radius, middleX + radius, middleZ + radius, false);
    }

    private static int prepare(ServerLevel level, int x0, int z0, int x1, int z1, boolean flat) {
        int edge = flat ? EDGE : 0, w = x1 - x0 + 1 + 2 * edge, d = z1 - z0 + 1 + 2 * edge;
        int[] ground = new int[w * d];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < w; i++) for (int j = 0; j < d; j++) ground[i * d + j] = ground(level, p, x0 - edge + i, z0 - edge + j);
        int[] sorted = ground.clone();
        Arrays.sort(sorted);
        int target = Math.max(sorted[sorted.length / 2], level.getSeaLevel());
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < d; j++) {
                int x = x0 - edge + i, z = z0 - edge + j, was = ground[i * d + j], now = was;
                if (flat) {
                    double out = Math.max(Math.max(x0 - x, x - x1), Math.max(z0 - z, z - z1)), t = out <= 0 ? 0 : Math.min(1, out / (edge + 1));
                    now = (int) Math.round(target + (was - target) * t * t * (3 - 2 * t));
                }
                column(level, p.set(x, was, z), was, now);
                boolean edgeOnly = x < x0 || x > x1 || z < z0 || z > z1; // the city lays its own ground
                if (edgeOnly && level.getBlockState(p.setY(now)).isSolidRender(level, p) && level.getBlockState(p.setY(now + 1)).isAir()
                        && level.getBiome(p).value().coldEnoughToSnow(p)) level.setBlock(p, Blocks.SNOW.defaultBlockState(), FLAGS);
            }
        }
        for (int cx = (x0 - edge) >> 4; cx <= (x1 + edge) >> 4; cx++) { // streets are laid on this height map, which nothing updates later
            for (int cz = (z0 - edge) >> 4; cz <= (z1 + edge) >> 4; cz++) {
                LevelChunk chunk = level.getChunk(cx, cz);
                Heightmap.primeHeightmaps(chunk, EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
            }
        }
        return target + 1;
    }

    /** The top block of the land or water, below trees and plants. */
    private static int ground(ServerLevel level, BlockPos.MutableBlockPos p, int x, int z) {
        int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        while (y > level.getMinBuildHeight() && !isGround(level.getBlockState(p.set(x, y, z)))) y--;
        return y;
    }

    private static boolean isGround(BlockState s) {
        if (s.is(Blocks.WATER) || s.is(Blocks.LAVA)) return true;
        return !s.isAir() && s.blocksMotion() && !s.is(BlockTags.LOGS) && !s.is(BlockTags.LEAVES) && !s.is(Blocks.BEE_NEST) && !s.is(Blocks.BAMBOO)
                && !s.is(Blocks.CACTUS) && !s.is(Blocks.MUSHROOM_STEM) && !s.is(Blocks.RED_MUSHROOM_BLOCK) && !s.is(Blocks.BROWN_MUSHROOM_BLOCK)
                && !s.is(Blocks.PUMPKIN) && !s.is(Blocks.MELON);
    }

    private static void column(ServerLevel level, BlockPos.MutableBlockPos p, int was, int now) {
        BlockState top = level.getBlockState(p.setY(was));
        boolean wet = !top.getFluidState().isEmpty();
        for (int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) - 1; y > now; y--) {
            if (!level.getBlockState(p.setY(y)).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
        if (now == was) return; // also keeps the water at the outer edge
        BlockState cover = wet || top.is(BlockTags.BASE_STONE_OVERWORLD) ? Blocks.GRASS_BLOCK.defaultBlockState() : top;
        BlockState fill = cover.is(BlockTags.DIRT) ? Blocks.DIRT.defaultBlockState() : cover.is(Blocks.SAND) ? Blocks.SANDSTONE.defaultBlockState() : cover;
        for (int y = now - 1; y >= Math.min(was, now - 3); y--) level.setBlock(p.setY(y), fill, FLAGS);
        for (int y = Math.min(was, now - 3) - 1; !level.getBlockState(p.setY(y)).getFluidState().isEmpty() && y > level.getMinBuildHeight(); y--) level.setBlock(p, fill, FLAGS);
        level.setBlock(p.setY(now), cover, FLAGS);
    }
}

package dev.aleksey.hordes.atlanta;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Lays the roads of one chunk: old asphalt with worn lines, soft edges, and the decks, railings and piers of bridges. */
final class RoadPainter {
    private static final BlockState ASPHALT = Blocks.GRAY_CONCRETE.defaultBlockState(), PATCH = Blocks.CYAN_TERRACOTTA.defaultBlockState(), WHITE = Blocks.WHITE_CONCRETE.defaultBlockState(),
            YELLOW = Blocks.YELLOW_TERRACOTTA.defaultBlockState(), CONCRETE = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), STONE = Blocks.ANDESITE.defaultBlockState(),
            RAIL = Blocks.ANDESITE_WALL.defaultBlockState(), GRAVEL = Blocks.GRAVEL.defaultBlockState(), DIRT = Blocks.COARSE_DIRT.defaultBlockState();
    private static final BlockState[] CRACKS = {Blocks.TUFF.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), STONE, GRAVEL};
    /** Piers stand this far apart along a bridge. */
    private static final int SPAN = 20;

    private RoadPainter() {}

    static void paint(ChunkAccess chunk) {
        AtlantaMap map = AtlantaMap.get();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        AtlantaMap.Ground g = map.ground(x0 >> 4, z0 >> 4);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i >> 4), z = z0 + (i & 15);
            if (g.surface[i] == 0) {
                if (g.edge[i] < 2 && g.free[i] > AtlantaMap.WATER) { // the edge crumbles into the grass
                    float r = random(x, z, 1);
                    if (r < 0.7F - g.edge[i] * 0.25F) set(chunk, p, x, g.free[i] - 1, z, r < 0.35F ? GRAVEL : DIRT);
                }
                continue;
            }
            AtlantaMap.Road road = map.roads.get(g.road[i]);
            int free = g.surface[i] >> 1;
            boolean half = (g.surface[i] & 1) != 0;
            BlockState top = asphalt(road, g, i, x, z);
            set(chunk, p, x, free - 1, z, half ? ASPHALT : top);
            if (half) set(chunk, p, x, free, z, slab(top));
            clear(chunk, p, x, free + (half ? 1 : 0), z);
            if (g.bridge[i]) bridge(chunk, p, road, g, i, x, z, free, half);
        }
    }

    /** Buildings nearby can push the land up a little; not onto a road. */
    static void clear(ChunkAccess chunk, BlockPos.MutableBlockPos p, int x, int from, int z) {
        for (int y = from; y < from + 6; y++) if (!chunk.getBlockState(p.set(x, y, z)).isAir()) set(chunk, p, x, y, z, Blocks.AIR.defaultBlockState());
    }

    private static BlockState asphalt(AtlantaMap.Road road, AtlantaMap.Ground g, int i, int x, int z) {
        float a = Math.abs(g.across[i]), r = random(x, z, 2);
        double worn = noise(x, z, 5, 3) * 0.7 + noise(x, z, 17, 4) * 0.3;
        if (worn > 0.8) return CRACKS[(int) (random(x, z, 5) * CRACKS.length)];
        if (!g.joint[i] && r < 0.8F) {
            float along = g.along[i];
            if (road.highway()) {
                if (a >= 0.5F && a < 1.5F) return YELLOW;
                if (a >= 9 && a < 10) return WHITE;
                if (a >= 5 && a < 6 && along % 10 < 4) return WHITE;
            } else if (a < 0.6F && along % 8 < 5) return YELLOW;
        }
        if (r > 0.97F) return CRACKS[0];
        return noise(x, z, 9, 6) > 0.62 ? PATCH : ASPHALT;
    }

    private static BlockState slab(BlockState full) {
        Block b = full == PATCH ? RoadBlocks.PATCH_SLAB.get() : full == WHITE ? RoadBlocks.WHITE_SLAB.get() : full == YELLOW ? RoadBlocks.YELLOW_SLAB.get() : full == CRACKS[0] ? Blocks.TUFF_SLAB
                : full == CRACKS[1] ? Blocks.COBBLED_DEEPSLATE_SLAB : full == STONE ? Blocks.ANDESITE_SLAB : RoadBlocks.ASPHALT_SLAB.get();
        return b.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
    }

    private static void bridge(ChunkAccess chunk, BlockPos.MutableBlockPos p, AtlantaMap.Road road, AtlantaMap.Ground g, int i, int x, int z, int free, boolean half) {
        float a = Math.abs(g.across[i]), at = g.along[i] % SPAN;
        set(chunk, p, x, free - 2, z, CONCRETE);
        boolean edge = a > road.half() - 1.05F, beam = edge || Math.abs(a - road.half() / 2) < 1;
        if (beam && g.free[i] < free - 3) set(chunk, p, x, free - 3, z, STONE);
        if (edge && !g.joint[i]) {
            set(chunk, p, x, free, z, CONCRETE);
            if (random(x, z, 7) > 0.12F) set(chunk, p, x, free + 1, z, RAIL);
        }
        // a wall of concrete under the deck every SPAN blocks, with a foot in the bed
        if (at < 2 && a < road.half() - 1) for (int y = free - 3; y >= g.free[i] - 2; y--) set(chunk, p, x, y, z, y < AtlantaMap.WATER ? STONE : CONCRETE);
    }

    private static void set(ChunkAccess chunk, BlockPos.MutableBlockPos p, int x, int y, int z, BlockState state) { chunk.setBlockState(p.set(x, y, z), state, false); }

    /** The same number between 0 and 1 for the same column in every world. */
    static float random(int x, int z, int salt) {
        long h = (x * 341873128712L + z * 132897987541L) ^ salt * 0x9E3779B97F4A7C15L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return ((h ^ h >>> 31) >>> 40) / (float) (1 << 24);
    }

    /** Soft patches of about this size, 0 to 1. */
    static double noise(int x, int z, int size, int salt) {
        int i = Math.floorDiv(x, size), j = Math.floorDiv(z, size);
        double s = Math.floorMod(x, size) / (double) size, t = Math.floorMod(z, size) / (double) size;
        s = s * s * (3 - 2 * s);
        t = t * t * (3 - 2 * t);
        return (random(i, j, salt) * (1 - s) + random(i + 1, j, salt) * s) * (1 - t) + (random(i, j + 1, salt) * (1 - s) + random(i + 1, j + 1, salt) * s) * t;
    }
}

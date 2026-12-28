package dev.aleksey.hordes.atlanta;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** The dead farm fields beside the country roads: wide tilled land, old rows, a broken fence, bales and bare orchards. Nothing here can be harvested. */
final class FieldPainter {
    private static final BlockState COARSE = Blocks.COARSE_DIRT.defaultBlockState(), DIRT = Blocks.DIRT.defaultBlockState(), PATH = Blocks.DIRT_PATH.defaultBlockState(),
            CLAY = Blocks.TERRACOTTA.defaultBlockState(), MUD = Blocks.PACKED_MUD.defaultBlockState(), GRASS = Blocks.GRASS_BLOCK.defaultBlockState(), BUSH = Blocks.DEAD_BUSH.defaultBlockState(),
            WEED = Blocks.SHORT_GRASS.defaultBlockState(), BALE = Blocks.HAY_BLOCK.defaultBlockState(), FENCE = Blocks.SPRUCE_FENCE.defaultBlockState(),
            LOG = Blocks.OAK_LOG.defaultBlockState(), LEAVES = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
    /** Blocks between two trees of an orchard. */
    private static final int TREES = 8;

    private FieldPainter() {}

    static void paint(ChunkAccess chunk) {
        AtlantaMap map = AtlantaMap.get();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        List<AtlantaMap.Field> near = map.fieldsNear(chunk.getPos());
        if (near.isEmpty()) return;
        boolean yards = false; // rarely: only then every column is asked
        for (int k = 0; k < 9 && !yards; k++) yards = map.yard(x0 + k % 3 * 8, z0 + k / 3 * 8);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = x0 + (i >> 4), z = z0 + (i & 15), free = map.free(x, z);
            AtlantaMap.Field f = AtlantaMap.field(near, x + 0.5, z + 0.5);
            if (f == null || yards && map.yard(x + 0.5, z + 0.5) || free <= AtlantaMap.WATER || map.ground(x >> 4, z >> 4).edge[i] < 3) continue;
            if (fence(near, x, z)) {
                BlockState s = FENCE;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    int nx = x + d.getStepX(), nz = z + d.getStepZ();
                    if (fence(near, nx, nz) && map.free(nx, nz) == free) s = s.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), true);
                }
                chunk.setBlockState(p.set(x, free, z), s, false);
                continue;
            }
            float r = RoadPainter.random(x, z, 11);
            int row = Math.floorMod((int) Math.floor(f.b(x + 0.5, z + 0.5)), 4);
            boolean wild = RoadPainter.noise(x, z, 13, 12) > (f.kind() == 1 ? 0.88 : 0.72); // weeds have taken this patch back
            BlockState ground = GRASS, on = null;
            switch (f.kind()) {
                case 0 -> { // stubble
                    ground = row < 2 ? PATH : COARSE;
                    if (row >= 2 && r < 0.12F) on = BUSH;
                }
                case 1 -> ground = RoadBlocks.TILLED_SOIL.get().defaultBlockState(); // tilled, never sown
                case 2 -> { // red clay
                    ground = row < 2 ? CLAY : MUD;
                    if (row < 2 && r < 0.04F) on = BUSH;
                }
                case 3 -> { // overgrown rows
                    ground = row == 0 ? COARSE : GRASS;
                    if (row != 0 && r < 0.55F) on = WEED;
                }
                case 4 -> { // orchard
                    ground = r < 0.2F ? COARSE : GRASS;
                    if (r > 0.75F) on = WEED;
                }
                default -> { // hay meadow
                    ground = r < 0.25F ? COARSE : r < 0.4F ? PATH : GRASS;
                    if (r > 0.8F) on = WEED;
                }
            }
            if (wild) {
                ground = GRASS;
                on = r < 0.6F ? WEED : null;
            }
            boolean bale = (f.kind() == 0 || f.kind() == 5) && RoadPainter.random(Math.floorDiv(x, 2), Math.floorDiv(z, 2), 13) < 0.004F;
            chunk.setBlockState(p.set(x, free - 1, z), bale && ground == PATH ? DIRT : ground, false);
            if (f.kind() == 4) tree(chunk, p, f, x, z, free);
            else if (bale) for (int y = 0; y < 2; y++) chunk.setBlockState(p.set(x, free + y, z), BALE.setValue(RotatedPillarBlock.AXIS, Direction.Axis.X), false);
            if (on != null && chunk.getBlockState(p.set(x, free, z)).isAir()) chunk.setBlockState(p, on, false);
        }
    }

    /** The field's outline, with holes where it fell over and an opening toward the road. */
    private static boolean fence(List<AtlantaMap.Field> near, int x, int z) {
        AtlantaMap.Field f = AtlantaMap.field(near, x + 0.5, z + 0.5);
        if (f == null) return false;
        double a = f.a(x + 0.5, z + 0.5), b = f.b(x + 0.5, z + 0.5);
        if (Math.min(Math.min(a, b), Math.min(f.length() - a, f.deep() - b)) >= 1.2) return false;
        // no fence between two plots of the same farm
        double ax = a < 1.2 ? -8 : f.length() - a < 1.2 ? 8 : 0, bx = b < 1.2 ? -8 : f.deep() - b < 1.2 ? 8 : 0;
        if (AtlantaMap.field(near, x + 0.5 + f.ux() * ax + f.vx() * bx, z + 0.5 + f.uz() * ax + f.vz() * bx) != null) return false;
        return !(b < 1.2 && Math.abs(a - f.length() / 2) < 4) && RoadPainter.noise(x, z, 7, 14) < 0.6;
    }

    /** The part of an orchard tree that is in this column: a trunk, a few last leaves around its top. */
    private static void tree(ChunkAccess chunk, BlockPos.MutableBlockPos p, AtlantaMap.Field f, int x, int z, int free) {
        double a = Math.round(f.a(x + 0.5, z + 0.5) / TREES) * TREES, b = Math.round(f.b(x + 0.5, z + 0.5) / TREES) * TREES;
        if (a < 4 || b < 4 || a > f.length() - 4 || b > f.deep() - 4) return;
        int tx = (int) Math.floor(f.x() + f.ux() * a + f.vx() * b), tz = (int) Math.floor(f.z() + f.uz() * a + f.vz() * b);
        float kind = RoadPainter.random(tx, tz, 15);
        int off = Math.abs(x - tx) + Math.abs(z - tz), high = kind < 0.2F ? 1 : 3;
        if (kind > 0.9F || off > 2) return;
        if (off == 0) for (int y = 0; y < high; y++) chunk.setBlockState(p.set(x, free + y, z), LOG, false);
        if (kind < 0.55F) return; // a stump, or bare
        for (int y = 2; y <= 4; y++) {
            if (off + Math.abs(y - 3) <= 2 && !(off == 0 && y < 3) && RoadPainter.random(x * 31 + y, z, 16) < 0.6F) chunk.setBlockState(p.set(x, free + y, z), LEAVES, false);
        }
    }
}

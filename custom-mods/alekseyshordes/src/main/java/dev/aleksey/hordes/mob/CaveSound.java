package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.caves.CaveScaling;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * How a noise spreads through caves: along open space, never through thick rock. Works in cells of 2x2x2 blocks to stay
 * cheap, so a wall one block thick can let it through.
 */
final class CaveSound {
    private static final int MAX_CELLS = 5000;
    /** A hearer walks this share of the way towards the noise, at most this many cells (24 blocks). */
    private static final double SHARE = 0.7;
    private static final int MAX_LEG = 12;

    private final ServerLevel level;
    private final Long2LongOpenHashMap from = new Long2LongOpenHashMap();
    private final Long2IntOpenHashMap steps = new Long2IntOpenHashMap();
    private final Long2BooleanOpenHashMap open = new Long2BooleanOpenHashMap();
    @Nullable private LevelChunk chunk;

    CaveSound(ServerLevel level, BlockPos source, double radius) {
        this.level = level;
        int far = (int) (radius / 2);
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        long start = cell(source);
        steps.put(start, 0);
        from.put(start, start);
        queue.enqueue(start);
        while (!queue.isEmpty() && steps.size() < MAX_CELLS) {
            long c = queue.dequeueLong();
            int n = steps.get(c) + 1;
            if (n > far) break;
            for (Direction d : Direction.values()) {
                long next = BlockPos.offset(c, d);
                if (steps.containsKey(next) || !isOpen(next)) continue;
                steps.put(next, n);
                from.put(next, c);
                queue.enqueue(next);
            }
        }
    }

    static boolean underground(ServerLevel level, BlockPos p) {
        return CaveScaling.blocksBelowSurface(level, p) >= CaveScaling.MIN_BELOW && !level.canSeeSky(p);
    }

    /** Where a mob standing there goes when it hears the noise, or null if the noise does not reach it. */
    @Nullable
    BlockPos towards(BlockPos hearer) {
        long c = cell(hearer);
        if (!steps.containsKey(c)) return null;
        int leg = Math.min(MAX_LEG, (int) Math.ceil(steps.get(c) * SHARE));
        for (int i = 0; i < leg; i++) c = from.get(c);
        BlockPos at = new BlockPos(BlockPos.getX(c) * 2, BlockPos.getY(c) * 2 + 1, BlockPos.getZ(c) * 2);
        for (BlockPos p : BlockPos.betweenClosed(at.below(), at.offset(1, 0, 1))) if (passable(p)) { at = p.immutable(); break; }
        for (int i = 0; i < 8 && passable(at.below()); i++) at = at.below();
        return at;
    }

    private static long cell(BlockPos p) {
        return BlockPos.asLong(p.getX() >> 1, p.getY() >> 1, p.getZ() >> 1);
    }

    private boolean isOpen(long c) {
        if (open.containsKey(c)) return open.get(c);
        int x = BlockPos.getX(c) * 2, y = BlockPos.getY(c) * 2, z = BlockPos.getZ(c) * 2;
        boolean found = false;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 8 && !found; i++) found = passable(p.set(x + (i & 1), y + (i >> 1 & 1), z + (i >> 2)));
        open.put(c, found);
        return found;
    }

    private boolean passable(BlockPos p) {
        int cx = p.getX() >> 4, cz = p.getZ() >> 4;
        if (chunk == null || chunk.getPos().x != cx || chunk.getPos().z != cz) chunk = level.getChunkSource().getChunkNow(cx, cz);
        return chunk != null && chunk.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }
}

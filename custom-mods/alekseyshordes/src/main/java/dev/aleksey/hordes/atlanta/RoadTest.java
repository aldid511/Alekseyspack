package dev.aleksey.hordes.atlanta;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Drives a road without a car: makes the land along it and looks for a way for something 3 wide and 3 high that climbs
 * half a block at a time and moves sideways at most one block every two. Also times how fast the land is made.
 */
public final class RoadTest {
    private static final int WIDE = 3, HIGH = 3;

    private RoadTest() {}

    /** @param stops where nothing could get through: x, z */
    public record Result(String road, int length, int chunks, List<int[]> stops, double steepest, int narrowest) {}

    /** Roads of the map whose name holds this text, or all for "all", or every fourth from the third on for "3/4". */
    public static List<Integer> find(String name) {
        List<Integer> out = new ArrayList<>();
        AtlantaMap map = AtlantaMap.get();
        if (name.matches("\\d{1,2}/\\d{1,2}")) {
            int slash = name.indexOf('/'), every = Integer.parseInt(name.substring(slash + 1));
            for (int r = Integer.parseInt(name.substring(0, slash)) - 1; r >= 0 && every > 0 && r < map.roads.size(); r += every) out.add(r);
            return out;
        }
        for (int r = 0; r < map.roads.size(); r++) if (name.equals("all") || map.roads.get(r).name().contains(name)) out.add(r);
        return out;
    }

    public static Result drive(ServerLevel level, int index) {
        AtlantaMap.Road road = AtlantaMap.get().roads.get(index);
        int side = (int) road.half(), lanes = 2 * side + 1, length = 0, narrowest = lanes;
        double[] at = null;             // height at each lane that can be reached, NaN if it can't
        double[] window = new double[9];
        double steepest = 0;
        List<int[]> stops = new ArrayList<>();
        Set<Long> chunks = new HashSet<>();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int k = 0; k + 1 < road.points(); k++) {
            double dx = road.x()[k + 1] - road.x()[k], dz = road.z()[k + 1] - road.z()[k], len = Math.sqrt(dx * dx + dz * dz);
            for (int s = 0; s < Math.round(len); s++) {
                double t = s / len, x = road.x()[k] + t * dx, z = road.z()[k] + t * dz, h = road.height()[k] + t * (road.height()[k + 1] - road.height()[k]);
                double[] ground = new double[lanes], next = new double[lanes];
                for (int a = 0; a < lanes; a++) {
                    int bx = (int) Math.floor(x - dz / len * (a - side)), bz = (int) Math.floor(z + dx / len * (a - side));
                    chunks.add(ChunkPos.asLong(bx >> 4, bz >> 4));
                    ground[a] = stand(level.getChunk(bx >> 4, bz >> 4), p, bx, bz, h);
                }
                int reached = 0;
                for (int a = 0; a < lanes; a++) {
                    next[a] = Double.NaN;
                    if (a < WIDE / 2 || a + WIDE / 2 >= lanes) continue;
                    double low = Math.min(ground[a - 1], Math.min(ground[a], ground[a + 1])), top = Math.max(ground[a - 1], Math.max(ground[a], ground[a + 1]));
                    if (Double.isNaN(low) || Double.isNaN(top) || top - low > 0.5) continue;
                    boolean ok = at == null;
                    for (int from = a - (length % 2); !ok && from <= a + length % 2; from++) ok = from >= 0 && from < lanes && !Double.isNaN(at[from]) && Math.abs(at[from] - top) <= 0.51;
                    if (ok) {
                        next[a] = top;
                        reached++;
                    }
                }
                if (reached == 0) {
                    if (at != null) stops.add(new int[] {(int) x, (int) z});
                    at = null;
                } else {
                    at = next;
                    narrowest = Math.min(narrowest, reached);
                }
                if (at != null) {
                    double[] open = Arrays.stream(at).filter(v -> !Double.isNaN(v)).sorted().toArray();
                    double here = open[open.length / 2];
                    if (length >= 8 && window[(length - 8) % 9] > 0) steepest = Math.max(steepest, Math.abs(here - window[(length - 8) % 9]));
                    window[length % 9] = here;
                } else window[length % 9] = 0;
                length++;
            }
        }
        return new Result(road.name(), length, chunks.size(), stops, steepest, narrowest);
    }

    /** Height something could stand at here, near the height the map says, with room above; NaN if there is none. */
    private static double stand(LevelChunk chunk, BlockPos.MutableBlockPos p, int x, int z, double about) {
        int from = (int) Math.floor(about) + 1;
        double top = Double.NaN;
        for (int y = from + HIGH + 1; y >= from - 4; y--) {
            BlockState s = chunk.getBlockState(p.set(x, y, z));
            VoxelShape shape = s.getCollisionShape(chunk, p);
            if (shape.isEmpty() && s.getFluidState().isEmpty()) continue;
            if (shape.isEmpty()) return Double.NaN; // water
            top = y + shape.max(Direction.Axis.Y);
            return top > about + 1.1 ? Double.NaN : top;
        }
        return top;
    }

    /** Makes a strip of land the way a player with this view distance would need it. Returns chunks made and seconds. */
    public static double[] rush(ServerLevel level, int index, int point, int along, int view) {
        AtlantaMap.Road road = AtlantaMap.get().roads.get(index);
        Set<Long> want = new HashSet<>();
        for (int k = point; k < Math.min(road.points(), point + along / 8); k++) {
            int cx = (int) Math.floor(road.x()[k]) >> 4, cz = (int) Math.floor(road.z()[k]) >> 4;
            for (int a = -view; a <= view; a++) for (int b = -view; b <= view; b++) if (a * a + b * b <= view * view) want.add(ChunkPos.asLong(cx + a, cz + b));
        }
        long start = System.nanoTime();
        List<CompletableFuture<?>> all = new ArrayList<>();
        for (long c : want) all.add(level.getChunkSource().getChunkFuture(ChunkPos.getX(c), ChunkPos.getZ(c), ChunkStatus.FULL, true));
        for (long c : want) level.getChunk(ChunkPos.getX(c), ChunkPos.getZ(c));
        CompletableFuture.allOf(all.toArray(CompletableFuture[]::new)).join();
        return new double[] {want.size(), (System.nanoTime() - start) / 1e9};
    }
}

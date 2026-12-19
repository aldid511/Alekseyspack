package dev.aleksey.hordes.breach;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Breach routes shared between mobs going for the same target. One mob pays for the route search; every mob that
 * comes along within {@link #JOIN_RANGE} blocks of a recent route to the same target joins it instead of searching.
 * Mobs on one route also break the same wall blocks, so their hits stack.
 */
public final class RouteCache {
    /** A route is reused for this many ticks. */
    public static final int TTL = 300;
    /** A mob this close (blocks) to any step of a cached route joins it. */
    public static final double JOIN_RANGE = 10;
    private static final int PER_TARGET = 6;

    private record Cached(BreachPath path, long made) {}

    private static final Map<ServerLevel, Map<Long, List<Cached>>> CACHE = new java.util.WeakHashMap<>();

    private RouteCache() {}

    /** A recent route to target that passes near from, or null. */
    @Nullable
    public static BreachPath find(ServerLevel level, BlockPos from, BlockPos target) {
        List<Cached> list = CACHE.computeIfAbsent(level, l -> new HashMap<>()).get(target.asLong());
        if (list == null) return null;
        long now = level.getGameTime();
        list.removeIf(c -> now - c.made > TTL);
        for (Cached c : list) if (dist2(c.path, from) <= JOIN_RANGE * JOIN_RANGE) return c.path;
        return null;
    }

    /** Forget every cached route to this target (a route block was sealed: the old routes lead nowhere). */
    public static void invalidate(ServerLevel level, BlockPos target) {
        Map<Long, List<Cached>> m = CACHE.get(level);
        if (m != null) m.remove(target.asLong());
    }

    public static void put(ServerLevel level, BreachPath path) {
        List<Cached> list = CACHE.computeIfAbsent(level, l -> new HashMap<>())
                .computeIfAbsent(path.target().asLong(), k -> new ArrayList<>());
        if (list.size() >= PER_TARGET) list.remove(0);
        list.add(new Cached(path, level.getGameTime()));
    }

    /** Index of the step nearest to pos (-1 for an empty route). */
    public static int nearestStep(BreachPath path, BlockPos pos) {
        int best = -1;
        double bestD = Double.MAX_VALUE;
        List<BreachPath.Step> steps = path.steps();
        for (int i = 0; i < steps.size(); i++) {
            double d = steps.get(i).feet().distSqr(pos);
            if (d < bestD) { bestD = d; best = i; }
        }
        return best;
    }

    private static double dist2(BreachPath path, BlockPos pos) {
        int i = nearestStep(path, pos);
        return i < 0 ? Double.MAX_VALUE : path.steps().get(i).feet().distSqr(pos);
    }
}

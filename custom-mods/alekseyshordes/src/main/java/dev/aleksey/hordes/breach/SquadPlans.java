package dev.aleksey.hordes.breach;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;

/**
 * One breach plan per squad. The first squad member that needs a route plans it (the leader); every other member
 * joins that route at its nearest step and breaks the same blocks, so the whole squad commits to one target and the
 * group pays for a single search. Squads are tagged ah_squad:&lt;id&gt; by the horde director.
 */
public final class SquadPlans {
    public static final String PREFIX = "ah_squad:";
    private static final int TTL = 1200, PROVEN_TTL = 6000;

    private record Entry(BreachPath path, long made, boolean proven) {}

    private static final Map<ServerLevel, Map<String, Entry>> PLANS = new java.util.WeakHashMap<>();

    private SquadPlans() {}

    @Nullable
    public static String squadOf(net.minecraft.world.entity.Entity e) {
        for (String t : e.getTags()) if (t.startsWith(PREFIX)) return t;
        return null;
    }

    @Nullable
    public static BreachPath get(ServerLevel level, String squad) {
        Map<String, Entry> m = PLANS.get(level);
        Entry e = m == null ? null : m.get(squad);
        if (e == null) return null;
        if (level.getGameTime() - e.made > (e.proven ? PROVEN_TTL : TTL)) { m.remove(squad); return null; }
        return e.path;
    }

    public static void put(ServerLevel level, String squad, BreachPath path) {
        Map<String, Entry> m = PLANS.computeIfAbsent(level, l -> new HashMap<>());
        Entry old = m.get(squad);
        if (old != null && old.proven && level.getGameTime() - old.made <= PROVEN_TTL) return; // a proven route is not replaced
        m.put(squad, new Entry(path, level.getGameTime(), false));
    }

    /** A squad member reached the target and hit it with this route: it becomes the squad's priority route. */
    public static void prove(ServerLevel level, String squad, BreachPath path) {
        Map<String, Entry> m = PLANS.computeIfAbsent(level, l -> new HashMap<>());
        Entry old = m.get(squad);
        if (old != null && old.proven && old.path == path) return;
        m.put(squad, new Entry(path, level.getGameTime(), true));
    }

    /** True when the squad has a proven route that is not the given one. */
    public static boolean hasBetter(ServerLevel level, String squad, BreachPath path) {
        Map<String, Entry> m = PLANS.get(level);
        Entry e = m == null ? null : m.get(squad);
        return e != null && e.proven && e.path != path && level.getGameTime() - e.made <= PROVEN_TTL;
    }

    public static void drop(ServerLevel level, String squad) {
        Map<String, Entry> m = PLANS.get(level);
        if (m != null) m.remove(squad);
    }
}

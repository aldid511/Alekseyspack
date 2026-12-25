package dev.aleksey.hordes.breach;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

/**
 * 7 Days to Die style route search. Walking one block costs 1; walking through a solid block
 * costs its hit points divided by {@link #HP_PER_STEP}. So the horde walks around a wall when
 * the detour is short, and otherwise breaks through wherever the wall is weakest.
 */
public final class BreachPathfinder {
    /** Hit points that count as much as walking one block. */
    public static final float HP_PER_STEP = 10f;
    private static final int MAX_NODES = 6000;
    private static final int MAX_FALL = 3;
    /** Longest ladder shaft a route may descend. */
    private static final int MAX_CLIMB_DOWN = 40;
    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};

    /** Set while searching a route for a mob wider than one block: ladders are then ordinary blocks to it. */
    private static final ThreadLocal<Boolean> NO_LADDERS = ThreadLocal.withInitial(() -> false);

    /** Cells of headroom the mob being routed needs (2 for a person, 3 for a 2.4-block screamer). */
    private static final ThreadLocal<Integer> TALL = ThreadLocal.withInitial(() -> 2);

    /**
     * Horde night routes ignore how tough walls are and differ a little per mob: seed 0-5 picks one of six slightly
     * different route preferences, so a squad spreads over the whole base instead of all taking the single best
     * route. -1 is the normal hit-point-weighted search.
     */
    private static final ThreadLocal<Integer> SEED = ThreadLocal.withInitial(() -> -1);

    private BreachPathfinder() {}

    /** 1.0 to 1.6, fixed for a seed and a cell: the personal "taste" of one route group. */
    private static float taste(BlockPos p) {
        int sd = SEED.get();
        if (sd < 0) return 1f;
        int h = (p.getX() * 73856093) ^ (p.getZ() * 19349663) ^ (sd * 83492791);
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return 1f + 0.6f * ((h & 0xffff) / 65535f);
    }

    /** Flat break cost of a cell on horde night. A 2-high wall costs about 5 steps (2 cells, times taste), so a zombie walks only about 5 extra steps to use a hole that already exists rather than break its own spot. */
    private static final float FLAT_BREAK = 2.5f;

    /** The defense block a horde search goes for, whichever end it starts from; null for other searches. */
    private static final ThreadLocal<BlockPos> BASE = new ThreadLocal<>();

    /**
     * Break cost of a cell for the current search: the real one, or a flat one with taste on horde night. The flat one is
     * for the base's walls. Farther out than that is mostly hillside, where digging through stone takes minutes and the
     * way round takes seconds, so the real cost counts there.
     */
    private static float bc(ServerLevel level, BlockPos p) {
        float c = breakCost(level, p);
        if (c > 0 && SEED.get() < 0) {
            BlockState s = level.getBlockState(p);
            boolean door = s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
            // Nobody breaks a door that stands open, unless too wide for it.
            if (door && !WIDE.get() && s.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) return 0;
            var avoid = AVOID.get();
            return avoid != null && (door || avoid.contains(p)) ? c + AVOID_COST : c;
        }
        if (c > 0) {
            BlockPos base = BASE.get();
            boolean far = base != null && Math.hypot(p.getX() - base.getX(), p.getZ() - base.getZ()) > GREEDY_BEYOND;
            return (far ? Math.max(FLAT_BREAK, c) : FLAT_BREAK) * taste(p);
        }
        return c;
    }

    /** Like the 6-argument findSiege, for a horde-night mob: seed 0-5, flat break cost, per-group route taste. */
    public static BreachPath findSiegeSpread(ServerLevel level, BlockPos lead, BlockPos target, boolean canClimb, int tall, boolean wide, int seed) {
        SEED.set(seed);
        BASE.set(target);
        try { return findSiege(level, lead, target, canClimb, tall, wide); } finally { SEED.set(-1); BASE.remove(); }
    }

    /** Blocks of a first way in that a second one keeps off, like every door; null for other searches. */
    private static final ThreadLocal<java.util.Set<BlockPos>> AVOID = new ThreadLocal<>();
    /** Extra cost of those: a plank, cobble or brick wall is then as good as a wooden door, a concrete one is not. */
    private static final float AVOID_COST = 60f;

    /** Another way in than that one: through a window or a wall instead of a door, unless the walls are far tougher. */
    public static BreachPath findAround(ServerLevel level, BlockPos lead, BlockPos target, boolean canClimb, BreachPath first) {
        java.util.Set<BlockPos> used = new java.util.HashSet<>();
        for (BreachPath.Step step : first.steps()) used.addAll(step.breaks());
        AVOID.set(used);
        try { return findSiege(level, lead, target, canClimb); } finally { AVOID.remove(); }
    }

    /** Cells a mob of this height needs to stand in: its body size decides which doorways it fits through. */
    public static int cellsTall(net.minecraft.world.entity.Entity e) {
        return Math.max(2, (int) Math.ceil(e.getBbHeight() - 0.02));
    }

    /** Like {@link #findSiege(ServerLevel, BlockPos, BlockPos, boolean)} for a mob that needs {@code tall} cells of headroom. */
    public static BreachPath findSiege(ServerLevel level, BlockPos lead, BlockPos target, boolean canClimb, int tall) {
        return findSiege(level, lead, target, canClimb, tall, false);
    }

    /** As above, and {@code wide} mobs (more than a block wide) also clear a second column beside their path. */
    public static BreachPath findSiege(ServerLevel level, BlockPos lead, BlockPos target, boolean canClimb, int tall, boolean wide) {
        if (tall <= 2 && !wide) return findSiege(level, lead, target, canClimb);
        TALL.set(tall);
        WIDE.set(wide);
        try { return findSiege(level, lead, target, canClimb); } finally { TALL.set(2); WIDE.set(false); }
    }

    public static boolean isWide(net.minecraft.world.entity.Entity e) { return e.getBbWidth() > 1.0f; }

    /** Set while routing a mob wider than one block: it needs a second column beside the one it walks through. */
    private static final ThreadLocal<Boolean> WIDE = ThreadLocal.withInitial(() -> false);

    /** Cheapest extra column (left or right of the step) a wide mob must clear, added to {@code breaks}. Returns the cost, or -1 if neither side can be cleared. */
    private static float widen(ServerLevel level, BlockPos from, BlockPos m, List<BlockPos> breaks) {
        boolean alongX = m.getX() != from.getX();
        BlockPos left = alongX ? m.north() : m.west(), right = alongX ? m.south() : m.east();
        float best = Float.MAX_VALUE;
        List<BlockPos> pick = null;
        for (BlockPos side : new BlockPos[] {left, right}) {
            float cost = 0;
            List<BlockPos> list = new ArrayList<>(3);
            boolean ok = true;
            for (int i = 0; i < TALL.get(); i++) {
                BlockPos p = side.above(i);
                float c = bc(level, p);
                if (c < 0) { ok = false; break; }
                if (c > 0) { cost += c; list.add(p); }
            }
            if (ok && cost < best) { best = cost; pick = list; }
        }
        if (pick == null) return -1;
        breaks.addAll(pick);
        return best;
    }

    private static boolean clearAbove(ServerLevel level, BlockPos base, int from) {
        for (int i = from; i < TALL.get(); i++) if (breakCost(level, base.above(i)) != 0) return false;
        return true;
    }

    private static boolean climbOk(BlockState s) { return !NO_LADDERS.get() && s.is(BlockTags.CLIMBABLE); }

    /** Siege route that only uses ladders when the walker fits a 1x1 shaft. */
    public static BreachPath findSiege(ServerLevel level, BlockPos lead, BlockPos target, boolean canClimb) {
        if (canClimb) return findSiege(level, lead, target);
        NO_LADDERS.set(true);
        try { return findSiege(level, lead, target); } finally { NO_LADDERS.set(false); }
    }

    /** Mobs up to one block wide fit a ladder shaft. */
    public static boolean fitsLadder(net.minecraft.world.entity.Entity e) { return e.getBbWidth() <= 1.0f; }

    private static final class Node {
        final BlockPos pos;
        final float g;
        final float f;
        final Node parent;
        final List<BlockPos> breaks;

        Node(BlockPos pos, float g, float h, Node parent, List<BlockPos> breaks) {
            this.pos = pos;
            this.g = g;
            this.f = g + h;
            this.parent = parent;
            this.breaks = breaks;
        }
    }

    /** Finds the cheapest route from start to a spot next to target. Partial if the search runs out. */
    public static BreachPath find(ServerLevel level, BlockPos start, BlockPos target) {
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Float.compare(a.f, b.f));
        Map<Long, Float> best = new HashMap<>();
        Node first = new Node(start, 0, h(start, target), null, List.of());
        open.add(first);
        best.put(start.asLong(), 0f);
        Node closest = first;
        float closestH = h(start, target);
        int expanded = 0;

        while (!open.isEmpty() && expanded < MAX_NODES) {
            Node n = open.poll();
            if (n.g > best.getOrDefault(n.pos.asLong(), Float.MAX_VALUE)) continue;
            expanded++;
            if (reached(n.pos, target)) return build(n, target, true);
            float nh = h(n.pos, target);
            if (nh < closestH) { closestH = nh; closest = n; }

            // Ladders and other climbables: go up the column (down is handled as a fall through climbable cells).
            if (isClimbable(level, n.pos)) {
                BlockPos up = n.pos.above();
                if (breakCost(level, up) == 0) push(n, up, 1f, List.of(), target, open, best);
            }
            for (Direction dir : HORIZONTAL) {
                BlockPos m = n.pos.relative(dir);
                // Walk (or break through) at the same height.
                tryLevel(level, n, m, target, open, best);
                // Step up onto the block in front.
                tryStepUp(level, n, m, target, open, best);
                // Horde night: dig a step down a cliff that is too high to jump off.
                if (SEED.get() >= 0 && n.pos.getY() > target.getY()) tryStepDown(level, n, m, target, open, best);
            }
        }
        return build(closest, target, false);
    }

    /**
     * Route for a whole group besieging target (usually a walled-in player). Searches forward from the group's lead
     * first. A forward search from outside often runs out of nodes before it pays to break the wall (it explores
     * the whole open area around the base first), so if it comes back partial, search backwards: from the target
     * out to the lead. From inside a sealed base the only way out is through the wall, so that search is short.
     * The backward route is turned around; each step keeps the blocks that must be broken to stand on it.
     */
    public static BreachPath findSiege(ServerLevel level, BlockPos lead, BlockPos target) {
        BreachPath forward = find(level, lead, target);
        if (forward.complete()) return forward;
        // Horde night, still a long way out: walk the part that leads closer and plan on from there.
        if (SEED.get() >= 0 && worthWalking(lead, target, forward) && lastDistance(forward) > GREEDY_BEYOND) return forward;
        BreachPath back = find(level, target, lead);
        if (back.steps().isEmpty() && SEED.get() < 0) return forward;
        List<BreachPath.Step> steps = new ArrayList<>(back.steps());
        Collections.reverse(steps);
        BreachPath turned = new BreachPath(steps, target, back.complete());
        return SEED.get() < 0 || back.complete() ? turned : partial(level, lead, target, forward, turned);
    }

    /** Stairs and single slabs: partial blocks a mob walks over (step height) instead of breaking or climbing around. */
    private static boolean walkOver(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof net.minecraft.world.level.block.StairBlock) return true;
        return s.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
                && s.getValue(net.minecraft.world.level.block.SlabBlock.TYPE) != net.minecraft.world.level.block.state.properties.SlabType.DOUBLE;
    }

    private static void tryLevel(ServerLevel level, Node n, BlockPos m, BlockPos target, PriorityQueue<Node> open, Map<Long, Float> best) {
        // Walk up or down stairs and slabs: stand in the stair cell itself, no breaking.
        if (walkOver(level, m) && clearAbove(level, m, 1) && breakCost(level, m.above(TALL.get())) == 0) {
            push(n, m, 1.2f, List.of(), target, open, best);
            return;
        }
        List<BlockPos> breaks = new ArrayList<>(2);
        float cost = taste(m);
        for (int i = 0; i < TALL.get(); i++) {
            BlockPos p = m.above(i);
            float c = bc(level, p);
            if (c < 0) return;
            if (c > 0) { cost += c; breaks.add(p); }
        }
        if (WIDE.get()) {
            float extra = widen(level, n.pos, m, breaks);
            if (extra < 0) return;
            cost += extra;
        }
        if (solid(level, m.below())) {
            push(n, m, cost, breaks, target, open, best);
            return;
        }
        // Open floor: fall to the first solid block below, if the drop is short.
        if (!breaks.isEmpty()) return;
        BlockPos land = m;
        int fall = 0;
        for (int i = 0; i < MAX_CLIMB_DOWN; i++) {
            land = land.below();
            if (!loadedOpen(level, land)) return;
            if (solid(level, land.below())) {
                push(n, land, cost + i + 1, breaks, target, open, best);
                return;
            }
            // Climbable cells (ladders) are walked down for free of fall limits, and zombies sink to the bottom of
            // water unhurt; plain air counts as a fall.
            if (!isClimbable(level, land) && level.getFluidState(land).isEmpty() && ++fall > MAX_FALL) return;
        }
    }

    /** Break the floor one block ahead and stand in the hole: one step of a staircase down. */
    private static void tryStepDown(ServerLevel level, Node n, BlockPos m, BlockPos target, PriorityQueue<Node> open, Map<Long, Float> best) {
        BlockPos down = m.below();
        if (!solid(level, down) || !solid(level, down.below())) return;
        List<BlockPos> breaks = new ArrayList<>(3);
        float cost = 1.5f * taste(m);
        for (int i = 0; i <= TALL.get(); i++) {
            BlockPos p = down.above(i);
            float c = bc(level, p);
            if (c < 0) return;
            if (c > 0) { cost += c; breaks.add(p); }
        }
        if (WIDE.get()) {
            float extra = widen(level, n.pos, down, breaks);
            if (extra < 0) return;
            cost += extra;
        }
        push(n, down, cost, breaks, target, open, best);
    }

    private static void tryStepUp(ServerLevel level, Node n, BlockPos m, BlockPos target, PriorityQueue<Node> open, Map<Long, Float> best) {
        if (!solid(level, m)) return;
        BlockPos up = m.above();
        List<BlockPos> breaks = new ArrayList<>(3);
        float cost = 1.5f * taste(m);
        java.util.List<BlockPos> cells = new ArrayList<>();
        cells.add(n.pos.above(TALL.get()));
        for (int i = 0; i < TALL.get(); i++) cells.add(up.above(i));
        for (BlockPos p : cells) {
            float c = bc(level, p);
            if (c < 0) return;
            if (c > 0) { cost += c; breaks.add(p); }
        }
        push(n, up, cost, breaks, target, open, best);
    }

    private static void push(Node n, BlockPos to, float cost, List<BlockPos> breaks, BlockPos target, PriorityQueue<Node> open, Map<Long, Float> best) {
        float g = n.g + cost;
        long key = to.asLong();
        if (g >= best.getOrDefault(key, Float.MAX_VALUE)) return;
        best.put(key, g);
        open.add(new Node(to, g, h(to, target), n, breaks.isEmpty() ? List.of() : List.copyOf(breaks)));
    }

    /** 0 if open, the break cost if solid and breakable, -1 if it can't be passed. */
    public static float breakCost(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return -1;
        BlockState s = level.getBlockState(p);
        if (s.getFluidState().is(Fluids.LAVA) || s.getFluidState().is(Fluids.FLOWING_LAVA)) return -1;
        if (s.getCollisionShape(level, p).isEmpty() || climbOk(s)) return 0;
        int hp = BlockHealth.INSTANCE.hp(s);
        if (hp < 0) return -1;
        // Already damaged blocks are cheaper to break through, so the horde reuses weak spots.
        return Math.max(1, hp - BlockDamage.damageAt(level, p)) / HP_PER_STEP;
    }

    private static boolean loadedOpen(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && breakCost(level, p) == 0 && breakCost(level, p.above()) == 0;
    }

    static boolean solid(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState s = level.getBlockState(p);
        return !climbOk(s) && !s.getCollisionShape(level, p).isEmpty();
    }

    /** Ladder, vines, scaffolding: a block mobs that fit one block can climb. */
    static boolean isClimbable(ServerLevel level, BlockPos p) {
        return level.isLoaded(p) && climbOk(level.getBlockState(p));
    }

    /** Close enough to hit the target block. */
    public static boolean reached(BlockPos feet, BlockPos target) {
        int dx = Math.abs(feet.getX() - target.getX());
        int dz = Math.abs(feet.getZ() - target.getZ());
        int dy = target.getY() - feet.getY();
        return dx <= 1 && dz <= 1 && dx + dz > 0 && dy >= -1 && dy <= 1;
    }

    /** Beyond this distance a horde search heads for the target greedily, so 80 blocks of hills fit in the node budget. */
    private static final float GREEDY_BEYOND = 32f;

    private static float h(BlockPos a, BlockPos b) {
        float d = (float) Math.sqrt(a.distSqr(b));
        return SEED.get() >= 0 && d > GREEDY_BEYOND ? d + 0.8f * (d - GREEDY_BEYOND) : d;
    }

    /** Least distance (blocks) a partial route must bring a horde mob closer to be worth walking. */
    private static final int WORTH_WALKING = 8;
    /** A partial route that was searched from the target is only usable by a mob this close to where it starts. */
    private static final int JOIN = 6;

    private static double lastDistance(BreachPath path) {
        return Math.sqrt(path.steps().get(path.steps().size() - 1).feet().distSqr(path.target()));
    }

    private static boolean worthWalking(BlockPos lead, BlockPos target, BreachPath path) {
        return !path.steps().isEmpty() && Math.sqrt(lead.distSqr(target)) - lastDistance(path) >= WORTH_WALKING;
    }

    /**
     * Neither search found the whole way. Walk the part that does lead closer from here; if there is none, take the end
     * found from the target when it starts beside the mob; else dig straight there. Never a route that starts somewhere
     * the mob is not: it would wait for a wall it can't reach.
     */
    private static BreachPath partial(ServerLevel level, BlockPos lead, BlockPos target, BreachPath forward, BreachPath back) {
        if (worthWalking(lead, target, forward)) return forward;
        if (!back.steps().isEmpty() && back.steps().get(0).feet().distSqr(lead) <= JOIN * JOIN) return back;
        return tunnel(level, lead, target);
    }

    /**
     * The straight way to the target, digging through whatever is in it: one block forward per step, and one up or down
     * while the target is higher or lower (round in a tight spiral when it is right above or below). Needs no search.
     */
    public static BreachPath tunnel(ServerLevel level, BlockPos start, BlockPos target) {
        List<BreachPath.Step> steps = new ArrayList<>();
        BlockPos at = start;
        int tall = TALL.get(), turn = 0;
        while (steps.size() < 200 && !reached(at, target)) {
            int dx = target.getX() - at.getX(), dz = target.getZ() - at.getZ(), dy = target.getY() - at.getY();
            Direction dir;
            if (Math.abs(dy) > Math.abs(dx) + Math.abs(dz)) dir = Direction.from2DDataValue(turn++ / 2);
            else if (Math.abs(dx) >= Math.abs(dz)) dir = dx > 0 ? Direction.EAST : Direction.WEST;
            else dir = dz > 0 ? Direction.SOUTH : Direction.NORTH;
            int up = Integer.signum(dy);
            BlockPos to = at.relative(dir).above(up);
            if (to.equals(target)) to = at.relative(dir);
            List<BlockPos> breaks = new ArrayList<>();
            // Room to stand there, plus the cell above the lower of the two spots, which the step up or down passes.
            int cells = up < 0 ? tall + 1 : tall;
            if (up > 0 && !dig(level, at.above(tall), breaks)) return new BreachPath(steps, target, false);
            for (int i = 0; i < cells; i++) if (!dig(level, to.above(i), breaks)) return new BreachPath(steps, target, false);
            if (WIDE.get() && widen(level, at, to, breaks) < 0) return new BreachPath(steps, target, false);
            steps.add(new BreachPath.Step(to, List.copyOf(breaks)));
            at = to;
        }
        return new BreachPath(steps, target, reached(at, target));
    }

    private static boolean dig(ServerLevel level, BlockPos p, List<BlockPos> breaks) {
        float c = breakCost(level, p);
        if (c > 0) breaks.add(p);
        return c >= 0;
    }

    private static BreachPath build(Node end, BlockPos target, boolean complete) {
        List<BreachPath.Step> steps = new ArrayList<>();
        for (Node n = end; n != null && n.parent != null; n = n.parent) steps.add(new BreachPath.Step(n.pos, n.breaks));
        Collections.reverse(steps);
        return new BreachPath(steps, target, complete);
    }
}

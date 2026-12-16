package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BreachEvents;
import dev.aleksey.hordes.breach.BreachGoal;
import dev.aleksey.hordes.breach.BreachPath;
import dev.aleksey.hordes.breach.BreachPathfinder;
import dev.aleksey.hordes.breach.FarmMobs;
import dev.aleksey.hordes.mob.GravewardenEntity;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Group AI for hostile mobs (hordes and awake den mobs): many mobs, one brain per group.
 *
 * Twice a second every hostile mob within {@link #GROUP_RADIUS} blocks of a survival player joins that player's
 * group. The group decides; the mobs mostly just carry it out:
 *
 * - Open ground: the whole group advances on the player. The {@link #FRONT} nearest are the FRONT: they target
 *   the player with their own melee/ranged AI and may use extra AI (mining, climbing, mounting). Everyone behind
 *   them is the PACK: no targeting and no route search of its own; within {@link #PUSH_RANGE} blocks it is steered
 *   straight at the player (a crowd pushing in), further out it gets a budgeted route toward the player.
 * - Siege: every {@link #SIEGE_CHECK} ticks the group plans one breach route from its front mob to the player
 *   ({@link BreachPathfinder}, cheapest way through walls). If the route has blocks to break, the player is walled
 *   in: every breacher in the group switches to SIEGE, follows that one shared route and hits the same wall block,
 *   so their damage stacks. Mobs that get within {@link #CLOSE} blocks of the player fight normally.
 *
 * Throttling: a mob's own AI (goal and target selectors, sensing) runs every few ticks by role; within
 * {@link #CLOSE} blocks of a player, or for a ranged mob within {@link #RANGED_RANGE} blocks of its target, it runs
 * every tick. Movement always runs every tick, and wall hits are timed by game time, not by AI ticks.
 *
 * Sleep is not decided here: den mobs that {@link Sleepers#isInactive} reports as asleep, getting up or dormant are
 * left alone (they have NoAI anyway) and join their group once they are awake.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Swarm {
    public enum Role { FREE, IDLE, FRONT, PACK, SIEGE }

    /** Mobs per player group that run their own chase AI on open ground. */
    public static final int FRONT = 48;
    /** Blocks from a player within which a mob belongs to that player's group. */
    public static final double GROUP_RADIUS = 64;
    /** A mob this close to a player always thinks every tick and fights normally. */
    public static final double CLOSE = 5;
    /** A ranged mob this close to its target thinks every tick. */
    public static final double RANGED_RANGE = 16;
    /** The pack is steered straight at the player inside this distance, and gets routes further out. */
    public static final double PUSH_RANGE = 24;
    public static final int FRONT_INTERVAL = 4, SIEGE_INTERVAL = 4, PACK_INTERVAL = 20, IDLE_INTERVAL = 40;
    /** Ticks between two group passes, and between two breach plans of one group. */
    public static final int PASS_EVERY = 10, SIEGE_CHECK = 100;
    /** Pack route searches per pass (all groups), and the least ticks between two for one mob. */
    private static final int PACK_ROUTES_PER_PASS = 12, PACK_ROUTE_COOLDOWN = 60;

    /** EnhancedAI goals that count as extra AI: mining, climbing, mounting, pillaring and the like. */
    private static final Pattern EXTRA = Pattern.compile("(?i)min(e|er|ing)|climb|mount|riding|pillar|bridge|ladder|dig");

    private static final Map<ServerLevel, Set<Mob>> MOBS = new WeakHashMap<>();
    private static final Set<Mob> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Stats> STATS = new WeakHashMap<>();
    /** Each player's current breach plan, while the group besieges them. */
    private static final Map<UUID, Siege> SIEGES = new HashMap<>();

    /** Switched by /hordeswarm on|off, to compare tick times. Not saved: on after every restart. */
    public static boolean enabled = true;
    /** The last siege planning result, for /hordeswarm. */
    public static String lastPlan = "none yet";

    private Swarm() {}

    private record Siege(@Nullable BreachPath plan, long planned, BlockPos target) {}

    /** Counts from the last pass, for /hordeswarm. */
    public record Stats(int front, int pack, int siege, int idle, int inactive, int groups, int sieges, long nanos) {}

    public static Stats stats(ServerLevel level) {
        return STATS.getOrDefault(level, new Stats(0, 0, 0, 0, 0, 0, 0, 0));
    }

    // ---- throttle, called from MobMixin -------------------------------------------------------------------

    /** Whether this mob runs its own AI this tick. {@code target}: the call is for the target selector. */
    public static boolean shouldThink(Mob mob, boolean target) {
        if (!enabled) return true;
        SwarmMob s = (SwarmMob) mob;
        Role role = s.ah$role();
        if (role == Role.FREE) return true;
        int interval = s.ah$interval();
        if (target && (role == Role.PACK || (role == Role.SIEGE && interval > 1))) return false;
        return interval <= 1 || (mob.tickCount + mob.getId()) % interval == 0;
    }

    /** Whether this mob may run extra AI goals (EnhancedAI mining, climbing, mounting). */
    public static boolean allowsExtras(Mob mob) {
        if (!enabled) return true;
        Role role = ((SwarmMob) mob).ah$role();
        return role == Role.FREE || role == Role.IDLE || role == Role.FRONT;
    }

    /** The shared breach route this mob's group is following, or null when its group is not besieging. */
    @Nullable
    public static BreachPath siegePlan(Mob mob) {
        if (!enabled) return null;
        SwarmMob s = (SwarmMob) mob;
        return s.ah$role() == Role.SIEGE ? s.ah$plan() : null;
    }

    // ---- membership --------------------------------------------------------------------------------------

    public static boolean manages(Mob mob) {
        return mob instanceof PathfinderMob && mob instanceof Enemy
                && !(mob instanceof GravewardenEntity) && !mob.getType().is(Tags.EntityTypes.BOSSES)
                && !FarmMobs.isFarmMob(mob);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob && manages(mob)) {
            MOBS.computeIfAbsent(level, l -> Collections.newSetFromMap(new IdentityHashMap<>())).add(mob);
        }
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof Mob mob) {
            Set<Mob> set = MOBS.get(level);
            if (set != null) set.remove(mob);
            free((SwarmMob) mob);
        }
    }

    private static void free(SwarmMob s) {
        s.ah$set(Role.FREE, 1);
        s.ah$setPlan(null);
    }

    // ---- the group pass ----------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!enabled || !(event.getLevel() instanceof ServerLevel level)) return;
        if (level.getGameTime() % PASS_EVERY != 0) return;
        Set<Mob> mobs = MOBS.get(level);
        if (mobs == null || mobs.isEmpty()) return;
        long start = System.nanoTime();
        long now = level.getGameTime();

        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative()) players.add(p);

        Map<ServerPlayer, List<Ranked>> groups = new HashMap<>();
        int idle = 0, inactive = 0;
        for (Mob mob : mobs) {
            if (mob.isRemoved()) continue;
            SwarmMob s = (SwarmMob) mob;
            if (Sleepers.isInactive(mob) || mob.isNoAi()) {
                free(s);
                inactive++;
                continue;
            }
            wrapExtras(mob);
            ServerPlayer nearest = null;
            double best = GROUP_RADIUS * GROUP_RADIUS;
            for (ServerPlayer p : players) {
                double d = p.distanceToSqr(mob);
                if (d < best) { best = d; nearest = p; }
            }
            if (nearest == null) {
                s.ah$set(Role.IDLE, IDLE_INTERVAL);
                s.ah$setPlan(null);
                idle++;
                continue;
            }
            groups.computeIfAbsent(nearest, p -> new ArrayList<>()).add(new Ranked(mob, Math.sqrt(best)));
        }

        int front = 0, pack = 0, siege = 0, sieges = 0, routes = 0;
        for (Map.Entry<ServerPlayer, List<Ranked>> group : groups.entrySet()) {
            ServerPlayer player = group.getKey();
            List<Ranked> ranked = group.getValue();
            ranked.sort((a, b) -> Double.compare(a.dist, b.dist));
            BreachPath plan = siegePlan(level, player, ranked, now);
            if (plan != null) sieges++;

            int chasing = 0;
            for (Ranked r : ranked) {
                Mob mob = r.mob;
                double d = r.dist;
                SwarmMob s = (SwarmMob) mob;
                boolean close = d <= CLOSE;
                if (plan != null && mob.getType().is(BreachEvents.BREACHERS)) {
                    siege++;
                    s.ah$set(Role.SIEGE, close ? 1 : SIEGE_INTERVAL);
                    s.ah$setPlan(plan);
                    if (!close && mob.getTarget() instanceof Player) mob.setTarget(null);
                    continue;
                }
                s.ah$setPlan(null);
                if (chasing < FRONT || close) {
                    chasing++;
                    front++;
                    s.ah$set(Role.FRONT, thinksEveryTick(mob, d) ? 1 : FRONT_INTERVAL);
                    if (mob.getTarget() == null) mob.setTarget(player);
                    continue;
                }
                pack++;
                s.ah$set(Role.PACK, PACK_INTERVAL);
                if (mob.getTarget() instanceof Player) mob.setTarget(null);
                if (d <= PUSH_RANGE) {
                    // Crowd: walk straight in, no route search. Bodies in front stop them, which is the point.
                    Mob walker = mob.getRootVehicle() instanceof Mob mount ? mount : mob;
                    walker.getNavigation().stop();
                    walker.getMoveControl().setWantedPosition(player.getX(), player.getY(), player.getZ(), 1.0);
                } else if (routes < PACK_ROUTES_PER_PASS && now - s.ah$lastMove() >= PACK_ROUTE_COOLDOWN) {
                    routes++;
                    s.ah$setLastMove(now);
                    mob.getNavigation().moveTo(player, 1.0);
                }
            }
        }
        // Forget plans of players in this level who have no group any more (the cache also holds "not walled in").
        for (ServerPlayer p : level.players()) if (!groups.containsKey(p)) SIEGES.remove(p.getUUID());
        STATS.put(level, new Stats(front, pack, siege, idle, inactive, groups.size(), sieges, System.nanoTime() - start));
    }

    /**
     * The group's breach plan if its player is walled in, else null. Re-planned every {@link #SIEGE_CHECK} ticks
     * (or when the player has moved a few blocks) from the group's nearest breacher.
     */
    @Nullable
    private static BreachPath siegePlan(ServerLevel level, ServerPlayer player, List<Ranked> ranked, long now) {
        BlockPos target = player.blockPosition();
        Siege old = SIEGES.get(player.getUUID());
        if (old != null && now - old.planned < SIEGE_CHECK && old.target.distManhattan(target) <= 3) return old.plan;
        Mob lead = null;
        for (Ranked r : ranked) {
            // The nearest breacher that is not already at the player: mobs that got in fight normally, and the plan
            // is for everyone still outside. If the way in is open by now, the plan has nothing to break.
            if (r.dist > CLOSE && r.mob.getType().is(BreachEvents.BREACHERS) && !r.mob.getType().is(BreachEvents.CLIMBERS)) { lead = r.mob; break; }
        }
        BreachPath plan = null;
        if (lead != null) {
            BreachPath route = BreachPathfinder.findSiege(level, lead.getRootVehicle().blockPosition(), target);
            if (route.blocksToBreak() > 0) plan = route;
            lastPlan = String.format("lead %s at %.1f blocks; route %d steps, %d blocks to break, %s",
                    lead.getRootVehicle().blockPosition().toShortString(), lead.distanceTo(player), route.steps().size(),
                    route.blocksToBreak(), route.complete() ? "complete" : "partial");
        } else {
            lastPlan = "no breacher outside " + (int) CLOSE + " blocks";
        }
        SIEGES.put(player.getUUID(), new Siege(plan, now, target));
        return plan;
    }

    private static boolean thinksEveryTick(Mob mob, double distToPlayer) {
        if (distToPlayer <= CLOSE) return true;
        LivingEntity target = mob.getTarget();
        return mob instanceof RangedAttackMob && target != null && mob.distanceTo(target) <= RANGED_RANGE;
    }

    /**
     * Once per mob, the first time the swarm sees it (late, so other mods' goals are in):
     * - wrap its extra AI goals so only FRONT (and idle) mobs run them;
     * - zombies (not drowned, which need their water AI): drop the vanilla goals the swarm replaces. Wandering,
     *   looking around, turtle-egg hunting and village walking each search the world on their own; the group now
     *   decides where zombies go. Targeting villagers, golems and turtles goes too: horde zombies only hunt players.
     *   Kept: swimming, melee, fighting back, targeting players, door breaking, BreachGoal and EnhancedAI's goals.
     */
    private static void wrapExtras(Mob mob) {
        if (!WRAPPED.add(mob)) return;
        List<WrappedGoal> extras = new ArrayList<>();
        List<Goal> drop = new ArrayList<>();
        boolean zombie = mob instanceof Zombie && !(mob instanceof Drowned);
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) {
            Goal g = w.getGoal();
            if (zombie && isVanillaIdle(g)) drop.add(g);
            else if (isExtra(g)) extras.add(w);
        }
        for (Goal g : drop) mob.goalSelector.removeGoal(g);
        for (WrappedGoal w : extras) {
            mob.goalSelector.removeGoal(w.getGoal());
            mob.goalSelector.addGoal(w.getPriority(), new GatedGoal(w.getGoal(), mob));
        }
        if (zombie) {
            List<Goal> targets = new ArrayList<>();
            for (WrappedGoal w : mob.targetSelector.getAvailableGoals()) {
                if (w.getGoal().getClass() == NearestAttackableTargetGoal.class) targets.add(w.getGoal());
            }
            for (Goal g : targets) mob.targetSelector.removeGoal(g);
            mob.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, true));
        }
    }

    /** Vanilla zombie goals the group AI replaces. */
    private static boolean isVanillaIdle(Goal g) {
        return g instanceof RandomStrollGoal || g instanceof RandomLookAroundGoal || g instanceof LookAtPlayerGoal
                || g instanceof RemoveBlockGoal || g instanceof MoveThroughVillageGoal;
    }

    /** EnhancedAI mining, climbing and mounting goals. Our BreachGoal is not one: the swarm drives it. */
    static boolean isExtra(Goal goal) {
        if (goal instanceof GatedGoal || goal instanceof BreachGoal) return false;
        Class<?> c = goal.getClass();
        return c.getName().startsWith("insane96mcp.enhancedai") && EXTRA.matcher(c.getSimpleName()).find();
    }

    private record Ranked(Mob mob, double dist) {}
}

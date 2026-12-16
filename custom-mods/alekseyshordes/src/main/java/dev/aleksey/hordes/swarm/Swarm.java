package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BreachGoal;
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
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Group AI for hostile mobs (hordes and awake den mobs).
 *
 * The decisions are made here, for a whole group at once, twice a second: every hostile mob near a player
 * belongs to that player's group. The group picks the target (that player), ranks its mobs by distance and
 * gives each one a role:
 * - CHASER: the {@link #CHASERS} nearest mobs. They attack, run the extra AI (mining, climbing, mounting,
 *   breaching) and think every {@link #CHASER_INTERVAL} ticks.
 * - FOLLOWER: the rest. They wait at the edge of the fight ({@link #WAIT_MIN}-{@link #WAIT_MAX} blocks out),
 *   don't pick targets, run no extra AI and think every {@link #FOLLOWER_INTERVAL} ticks. When a chaser dies,
 *   the nearest follower takes its place at the next pass.
 * - IDLE: no player within {@link #GROUP_RADIUS} blocks. They think every {@link #IDLE_INTERVAL} ticks.
 * Any mob within {@link #CLOSE} blocks of a player thinks every tick, and so does a ranged mob (skeletons,
 * drowned) within {@link #RANGED_RANGE} blocks of its target, whatever its role.
 *
 * Sleep is not decided here: den mobs that {@link Sleepers#isInactive} reports as asleep, getting up or dormant
 * are left alone (they have NoAI anyway) and join their group once they are awake.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Swarm {
    public enum Role { FREE, IDLE, CHASER, FOLLOWER }

    /** Mobs per player group that may attack at once. */
    public static final int CHASERS = 32;
    /** Blocks from a player within which a mob belongs to that player's group. */
    public static final double GROUP_RADIUS = 64;
    /** A mob this close to a player always thinks every tick. */
    public static final double CLOSE = 5;
    /** A ranged mob this close to its target thinks every tick. */
    public static final double RANGED_RANGE = 16;
    /** A chaser without a target is pointed at its group's player only within this distance. */
    public static final double ASSIGN_RANGE = 32;
    /** Followers walk up to WAIT_MAX blocks from the player and stop closer than WAIT_MIN. */
    public static final double WAIT_MIN = 16, WAIT_MAX = 24;
    public static final int CHASER_INTERVAL = 4, FOLLOWER_INTERVAL = 20, IDLE_INTERVAL = 40;
    /** Ticks between two group passes. */
    public static final int PASS_EVERY = 10;
    /** Follower moves (one route search each) per pass, and the least ticks between two moves of one follower. */
    private static final int FOLLOWER_MOVES_PER_PASS = 8, FOLLOWER_MOVE_COOLDOWN = 60;

    /** EnhancedAI goals that count as extra AI: mining, climbing, mounting, pillaring and the like. */
    private static final Pattern EXTRA = Pattern.compile("(?i)min(e|er|ing)|climb|mount|riding|pillar|bridge|ladder|dig");

    private static final Map<ServerLevel, Set<Mob>> MOBS = new WeakHashMap<>();
    private static final Set<Mob> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Stats> STATS = new WeakHashMap<>();

    /** Switched by /hordeswarm on|off, to compare tick times. Not saved: on after every restart. */
    public static boolean enabled = true;

    private Swarm() {}

    /** Counts from the last pass, for /hordeswarm. */
    public record Stats(int chasers, int followers, int idle, int inactive, int groups, long nanos) {}

    public static Stats stats(ServerLevel level) {
        return STATS.getOrDefault(level, new Stats(0, 0, 0, 0, 0, 0));
    }

    // ---- throttle, called from MobMixin -------------------------------------------------------------------

    /** Whether this mob runs its own AI this tick. {@code target}: the call is for the target selector. */
    public static boolean shouldThink(Mob mob, boolean target) {
        if (!enabled) return true;
        SwarmMob s = (SwarmMob) mob;
        Role role = s.ah$role();
        if (role == Role.FREE) return true;
        if (target && role == Role.FOLLOWER) return false;
        int interval = s.ah$interval();
        return interval <= 1 || (mob.tickCount + mob.getId()) % interval == 0;
    }

    /** Whether this mob may run extra AI goals (only chasers and unmanaged mobs). */
    public static boolean allowsExtras(Mob mob) {
        if (!enabled) return true;
        Role role = ((SwarmMob) mob).ah$role();
        return role == Role.FREE || role == Role.CHASER;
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
            ((SwarmMob) mob).ah$set(Role.FREE, 1);
        }
    }

    // ---- the group pass ----------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!enabled || level.getGameTime() % PASS_EVERY != 0) return;
        Set<Mob> mobs = MOBS.get(level);
        if (mobs == null || mobs.isEmpty()) return;
        long start = System.nanoTime();

        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && !p.isCreative()) players.add(p);

        Map<ServerPlayer, List<Ranked>> groups = new HashMap<>();
        int idle = 0, inactive = 0;
        for (Mob mob : mobs) {
            if (mob.isRemoved()) continue;
            SwarmMob s = (SwarmMob) mob;
            if (Sleepers.isInactive(mob) || mob.isNoAi()) {
                s.ah$set(Role.FREE, 1);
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
                idle++;
                continue;
            }
            groups.computeIfAbsent(nearest, p -> new ArrayList<>()).add(new Ranked(mob, Math.sqrt(best)));
        }

        int chasers = 0, followers = 0, moves = 0;
        long now = level.getGameTime();
        for (Map.Entry<ServerPlayer, List<Ranked>> group : groups.entrySet()) {
            ServerPlayer player = group.getKey();
            List<Ranked> ranked = group.getValue();
            ranked.sort((a, b) -> Double.compare(a.dist, b.dist));
            for (int i = 0; i < ranked.size(); i++) {
                Mob mob = ranked.get(i).mob;
                double d = ranked.get(i).dist;
                SwarmMob s = (SwarmMob) mob;
                if (i < CHASERS || d <= CLOSE) {
                    chasers++;
                    s.ah$set(Role.CHASER, thinksEveryTick(mob, d) ? 1 : CHASER_INTERVAL);
                    if (mob.getTarget() == null && d <= ASSIGN_RANGE) mob.setTarget(player);
                } else {
                    followers++;
                    s.ah$set(Role.FOLLOWER, FOLLOWER_INTERVAL);
                    if (mob.getTarget() instanceof Player) mob.setTarget(null);
                    if (d < WAIT_MIN) {
                        mob.getNavigation().stop();
                    } else if (d > WAIT_MAX && moves < FOLLOWER_MOVES_PER_PASS
                            && now - s.ah$lastMove() >= FOLLOWER_MOVE_COOLDOWN) {
                        moves++;
                        s.ah$setLastMove(now);
                        mob.getNavigation().moveTo(player, 1.0);
                    }
                }
            }
        }
        STATS.put(level, new Stats(chasers, followers, idle, inactive, groups.size(), System.nanoTime() - start));
    }

    private static boolean thinksEveryTick(Mob mob, double distToPlayer) {
        if (distToPlayer <= CLOSE) return true;
        LivingEntity target = mob.getTarget();
        return mob instanceof RangedAttackMob && target != null && mob.distanceTo(target) <= RANGED_RANGE;
    }

    /** Once per mob: wrap its extra AI goals so only chasers run them. Done late so other mods' goals are in. */
    private static void wrapExtras(Mob mob) {
        if (!WRAPPED.add(mob)) return;
        List<WrappedGoal> extras = new ArrayList<>();
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) if (isExtra(w.getGoal())) extras.add(w);
        for (WrappedGoal w : extras) {
            mob.goalSelector.removeGoal(w.getGoal());
            mob.goalSelector.addGoal(w.getPriority(), new GatedGoal(w.getGoal(), mob));
        }
    }

    static boolean isExtra(Goal goal) {
        if (goal instanceof GatedGoal) return false;
        if (goal instanceof BreachGoal) return true;
        Class<?> c = goal.getClass();
        return c.getName().startsWith("insane96mcp.enhancedai") && EXTRA.matcher(c.getSimpleName()).find();
    }

    private record Ranked(Mob mob, double dist) {}
}

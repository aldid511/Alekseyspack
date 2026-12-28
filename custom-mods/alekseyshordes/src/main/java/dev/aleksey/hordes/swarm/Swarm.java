package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.breach.BreachEvents;
import dev.aleksey.hordes.breach.BreachGoal;
import dev.aleksey.hordes.breach.BreachPath;
import dev.aleksey.hordes.breach.BreachPathfinder;
import dev.aleksey.hordes.breach.FarmMobs;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.GravewardenEntity;
import dev.aleksey.hordes.mob.Lure;
import dev.aleksey.hordes.sleep.DenCombat;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Group AI for hostile mobs (hordes and awake den mobs): many mobs, one brain per group.
 *
 * Twice a second every hostile mob within {@link #GROUP_RADIUS} blocks of a survival player joins that player's
 * group, and the group pass decides what each one does.
 *
 * Sight and losing track: a mob hunts a player only after it has noticed them ({@link Senses}), been hit by them, or
 * seen a zombie near it that has them in sight. It remembers when and where, and that place is all it knows: it is
 * updated by sight (windows included), by footsteps close by and by a blood trail. While it can see the player it
 * chases with full AI, up to {@link #CHASE_RANGE} blocks. Out of sight it goes to the last known place, breaks in if
 * that is inside a building, and then searches around it. After {@link #memory} ticks with no sign of the player it
 * gives up and goes back to where it came from. Horde-night mobs and mobs that are not ours (see {@link #hunter}) keep
 * the older, shorter rules: {@link #LOSE_TRACK}, and the horde goes for the Home Block first.
 *
 * - Open ground, in sight: the {@link #FRONT} nearest mobs that see the player are the FRONT and chase with their
 *   own AI and may use extra AI (mining, climbing, mounting). The rest that see the player are the PACK, steered
 *   straight in within {@link #PUSH_RANGE} blocks and given budgeted routes further out.
 * - Siege: if the player is walled in, the mobs that know about them plan one shared breach route
 *   ({@link BreachPathfinder}) and every breacher among them hits the same wall blocks.
 *
 * Throttling: a mob's own AI (goal and target selectors, sensing) runs every few ticks by role; within
 * {@link #CLOSE} blocks of a player, or for a ranged mob within {@link #RANGED_RANGE} blocks of its target, it runs
 * every tick. Movement always runs every tick, and wall hits are timed by game time, not by AI ticks.
 *
 * Sleep, waking, roaming and shuffling belong to the den code: mobs that {@link Sleepers#isInactive} reports are left
 * alone and join their group once they have spotted the player.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Swarm {
    public enum Role { FREE, IDLE, FRONT, PACK, SIEGE, SEARCH }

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
    /** Farthest a mob sees, chases and searches for a route while the player is in sight (its follow range). */
    public static final double CHASE_RANGE = 40;
    /** Out of sight, mobs that are no {@link #hunter}: follow range, and the farthest last-known spot they walk to. */
    public static final double SEARCH_RANGE = 16;
    /** Route search budget out of sight, as a share of the normal one. */
    private static final float BLIND_NODES = 0.25F, HUNTER_NODES = 0.5F;
    /** Ticks without seeing the player before a mob that is no {@link #hunter} gives up (20 s). */
    public static final int LOSE_TRACK = 400;
    /** Ticks a hunter keeps searching: 80 to 120 seconds, and 45 to 70 in a den tower, where a player must be able to rest. */
    private static final int SEARCH_TICKS = 1600, DEN_SEARCH_TICKS = 900;
    private static final int LOOK_AROUND = 600;
    /** A hunter still knows where its player is for this long after they step out of sight: it sees which way they went. */
    private static final int GRACE = 15;
    /** A hunter that has not had its player in sight for this long is searching, and can be sneaked past again. */
    private static final int LOST_SIGHT = 60;
    /** Mobs with the player in sight tell the ones that can see them, up to this far, with this many checks per group. */
    private static final double SHARE_RANGE = 16;
    private static final int SHARE_FROM = 8, SHARE_CHECKS = 48;
    /** A mob whose last known place is this close to the group's breach plan works on that plan. */
    private static final int SAME_PLACE = 6;
    /** One in this many breaks in somewhere else than through the door. */
    private static final int WALL_BREAKERS = 4;
    private static final String HOME = "ah_home";
    /** A player within this many blocks of where they were last seen is still heard by mobs within HEAR_RANGE. */
    private static final int HIDING = 4;
    private static final double HEAR_RANGE = 24;
    public static final int FRONT_INTERVAL = 4, SIEGE_INTERVAL = 4, PACK_INTERVAL = 20, SEARCH_INTERVAL = 10,
            IDLE_INTERVAL = 20, FAR_INTERVAL = 40;
    /** Ticks between two group passes, and between two breach plans of one group. */
    public static final int PASS_EVERY = 10, SIEGE_CHECK = 100;
    /** Route searches per pass (all groups), and the least ticks between two for one mob. */
    private static final int ROUTES_PER_PASS = 12, ROUTE_COOLDOWN = 60;
    /** Line-of-sight checks per pass (all groups), nearest mobs first. */
    private static final int SIGHT_CHECKS_PER_PASS = 256;

    private static final ResourceLocation RANGE_LIMIT = AlekseysHordes.id("swarm_range_limit");

    /** EnhancedAI goals that count as extra AI: mining, climbing, mounting, pillaring and the like. */
    private static final Pattern EXTRA = Pattern.compile("(?i)min(e|er|ing)|climb|mount|riding|pillar|bridge|ladder|dig");

    private static final Map<ServerLevel, Set<Mob>> MOBS = new WeakHashMap<>();
    private static final Set<Mob> WRAPPED = Collections.newSetFromMap(new WeakHashMap<>());
    /** Mobs with The Hordes' horde-night tracking goal: they always come for their player. */
    private static final Set<Mob> HORDE = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerLevel, Stats> STATS = new WeakHashMap<>();
    /** Each player's current breach plan, while the group besieges them. */
    private static final Map<UUID, Siege> SIEGES = new HashMap<>();

    /** Switched by /hordeswarm on|off, to compare tick times. Not saved: on after every restart. */
    public static boolean enabled = true;
    /** The last siege planning result, for /hordeswarm. */
    public static String lastPlan = "none yet";

    private Swarm() {}

    /** @param around a second way in that avoids the doors and the first way, or null. */
    private record Siege(@Nullable BreachPath plan, @Nullable BreachPath around, long planned, BlockPos target) {}

    private static final Siege NO_SIEGE = new Siege(null, null, 0, BlockPos.ZERO);

    /** Counts from the last pass, for /hordeswarm. */
    public record Stats(int front, int pack, int siege, int search, int unaware, int idle, int inactive, int groups,
            int sieges, long nanos) {}

    public static Stats stats(ServerLevel level) {
        return STATS.getOrDefault(level, new Stats(0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
    }

    // ---- throttle and gates, called from MobMixin and GatedGoal --------------------------------------------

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

    /**
     * Whether this mob is hunting a player: it had a sign of them within the last {@link #memory} ticks. Once this
     * turns false the mob has lost track, and the den code may send it back to roaming.
     */
    public static boolean isHunting(Mob mob) {
        long seen = ((SwarmMob) mob).ah$seenAt();
        return seen > 0 && mob.level().getGameTime() - seen <= memory(mob);
    }

    /** Whether this mob is out to find a player it can't see: other jobs wait. */
    public static boolean searching(Mob mob) {
        return enabled && ((SwarmMob) mob).ah$role() == Role.SEARCH && hunter(mob);
    }

    /** Whether this mob has not noticed anyone, asleep or awake: the moment for a quiet kill. */
    public static boolean unaware(Mob mob) {
        return mob.getTarget() == null && !isHunting(mob);
    }

    /** Our own zombies and the den mobs hunt by {@link Senses}. Not on horde night: those have their own rules. */
    public static boolean hunter(Mob mob) {
        return (mob instanceof BlightedZombie || mob.getTags().contains(Sleepers.TAG_SLEEPER))
                && !mob.getTags().contains(HordeDirector.TAG) && !HORDE.contains(mob);
    }

    /** Ticks without a sign of the player after which this mob gives up. Differs per mob, so a crowd thins out slowly. */
    private static int memory(Mob mob) {
        if (!hunter(mob)) return LOSE_TRACK;
        boolean tower = mob.getTags().contains(Sleepers.TAG_SLEEPER) && !mob.getTags().contains(DenCombat.RUIN);
        int base = tower ? DEN_SEARCH_TICKS : SEARCH_TICKS;
        return base + Math.floorMod(mob.getId() * 37, base / 2);
    }

    /** Something (a shot in a building, a zombie that sees them) tells this mob that a player is there: it goes and looks. */
    public static void suspect(Mob mob, BlockPos where) {
        if (hunter(mob)) learn(mob, mob.level().getGameTime(), where);
    }

    private static void learn(Mob mob, long now, BlockPos where) {
        SwarmMob s = (SwarmMob) mob;
        // where it goes back to when it gives up; sleepers know their own place
        if (s.ah$seenAt() == 0 && !mob.getPersistentData().contains(HOME) && !mob.getTags().contains(Sleepers.TAG_SLEEPER)) {
            mob.getPersistentData().putLong(HOME, mob.blockPosition().asLong());
        }
        s.ah$setSeen(now, where);
    }

    /** A hunter only goes for a player it has just had in sight, or who just hit it: no knowing by other means. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (!enabled || !(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof Player p)) return;
        if (mob.level().isClientSide() || !hunter(mob) || mob.getTags().contains(Sleepers.TAG_ALERT) && !isHunting(mob)) return;
        if (mob.getLastHurtByMob() == p && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100) return;
        long saw = ((SwarmMob) mob).ah$sawAt();
        if (saw == 0 || mob.level().getGameTime() - saw > 2 * GRACE) event.setCanceled(true);
    }

    /** Whether this mob may wander: only while it is not hunting anyone. */
    public static boolean allowsWander(Mob mob) {
        if (!enabled) return true;
        Role role = ((SwarmMob) mob).ah$role();
        return role == Role.FREE || role == Role.IDLE;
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

    private static final double FORGET = 16;

    /** A stand-in survival player for server tests with nobody connected (/horde testplayer). */
    @Nullable public static ServerPlayer testPlayer;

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
        if (testPlayer != null && testPlayer.level() == level) players.add(testPlayer);
        for (ServerPlayer p : players) {
            if (!Senses.down(p)) DOWN.remove(p.getUUID());
            else if (DOWN.add(p.getUUID())) forget(level, mobs, p);
        }
        players.removeIf(Senses::down);

        Map<ServerPlayer, List<Ranked>> groups = new HashMap<>();
        int idle = 0, inactive = 0, search = 0;
        int[] budget = { ROUTES_PER_PASS, SIGHT_CHECKS_PER_PASS };
        for (Mob mob : mobs) {
            if (mob.isRemoved()) continue;
            SwarmMob s = (SwarmMob) mob;
            if (Sleepers.isInactive(mob) || mob.isNoAi()) {
                free(s);
                inactive++;
                continue;
            }
            wrapGoals(mob);
            ServerPlayer nearest = null;
            double best = GROUP_RADIUS * GROUP_RADIUS;
            for (ServerPlayer p : players) {
                double d = p.distanceToSqr(mob);
                if (d < best) { best = d; nearest = p; }
            }
            if (nearest == null) {
                if (hunter(mob) && s.ah$seenAt() > 0) {
                    if (isHunting(mob)) {
                        search(level, mob, s, now, budget);
                        search++;
                        continue;
                    }
                    loseTrack(mob, s);
                }
                // Horde-night mobs far from any survival player (or with only a creative tester around) still have a
                // job, heading for the Home Block, so they think every few ticks instead of every two seconds.
                s.ah$set(Role.IDLE, mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG) ? 4 : FAR_INTERVAL);
                s.ah$setPlan(null);
                limitRange(mob, s, 1);
                idle++;
                continue;
            }
            groups.computeIfAbsent(nearest, p -> new ArrayList<>()).add(new Ranked(mob, Math.sqrt(best)));
        }

        int front = 0, pack = 0, siege = 0, sieges = 0, unaware = 0;
        for (Map.Entry<ServerPlayer, List<Ranked>> group : groups.entrySet()) {
            ServerPlayer player = group.getKey();
            List<Ranked> ranked = group.getValue();
            ranked.sort((a, b) -> Double.compare(a.dist, b.dist));

            // Who knows about the player, and who can see them right now.
            List<Ranked> aware = new ArrayList<>();
            for (Ranked r : ranked) {
                r.sees = sees(r.mob, player, r.dist, budget, now);
                SwarmMob s = (SwarmMob) r.mob;
                boolean hunter = hunter(r.mob);
                if (r.sees) {
                    if (hunter) learn(r.mob, now, player.blockPosition());
                    else s.ah$setSeen(now, player.blockPosition());
                    s.ah$setSaw(now);
                } else if (hunter) {
                    if (s.ah$sawAt() > 0 && now - s.ah$sawAt() <= GRACE && r.dist <= CHASE_RANGE) {
                        r.sees = true;
                        s.ah$setSeen(now, player.blockPosition());
                    } else if (isHunting(r.mob)) {
                        BlockPos trail = Senses.trail(player, r.dist);
                        if (Senses.hears(r.mob, player, r.dist)) s.ah$setSeen(now, player.blockPosition());
                        else if (trail != null) s.ah$setSeen(now, trail);
                    }
                } else if (HORDE.contains(r.mob) && (heard(s, player, r.dist, now) || s.ah$seenAt() == 0 || r.dist <= CHASE_RANGE)) {
                    // Horde night: they came for this player and know roughly where they are. Everyone else gives
                    // up once the player is out of sight long enough, even if the player just stays put: resting
                    // behind a door in the den has to be possible.
                    s.ah$setSeen(now, s.ah$known());
                }
                r.aware = isHunting(r.mob);
                if (r.aware) aware.add(r);
                else if (s.ah$seenAt() > 0) loseTrack(r.mob, s);
            }
            share(ranked, aware, player, now);

            Siege ways = siege(level, player, aware, now);
            BreachPath plan = ways.plan;
            if (plan != null) sieges++;

            int chasing = 0;
            for (Ranked r : ranked) {
                Mob mob = r.mob;
                double d = r.dist;
                SwarmMob s = (SwarmMob) mob;
                boolean hunter = hunter(mob);
                boolean close = d <= CLOSE && (r.sees || !hunter);
                if (TargetChoice.homeFirst(mob, player)) {
                    // Horde night, Home Block first: this player is not this mob's job right now.
                    if (mob.getTarget() == player) mob.setTarget(null);
                    s.ah$set(Role.IDLE, 4);
                    s.ah$setPlan(null);
                    limitRange(mob, s, 1);
                    unaware++;
                    continue;
                }
                if (!r.aware && !close) {
                    // Never saw the player, or lost them: its own AI, wandering allowed; it spots the player by sight.
                    unaware++;
                    s.ah$set(Role.IDLE, IDLE_INTERVAL);
                    s.ah$setPlan(null);
                    limitRange(mob, s, 1);
                    continue;
                }
                BlockPos believed = s.ah$known();
                if (r.sees) ChaseUnstick.reach(mob, player, player.position());
                else if (believed != null) ChaseUnstick.reach(mob, player, Vec3.atBottomCenterOf(believed));
                if (plan != null && mob.getType().is(BreachEvents.BREACHERS) && (!hunter || joins(mob, s, ways.target, r.sees))) {
                    siege++;
                    s.ah$set(Role.SIEGE, close ? 1 : SIEGE_INTERVAL);
                    boolean around = hunter && ways.around != null && Math.floorMod(mob.getId() * 31 >> 3, WALL_BREAKERS) == 0;
                    s.ah$setPlan(around ? ways.around : plan);
                    limitRange(mob, s, close ? 1 : 2);
                    if (!close && mob.getTarget() instanceof Player) mob.setTarget(null);
                    continue;
                }
                s.ah$setPlan(null);
                if (hunter && !r.sees) {
                    search++;
                    search(level, mob, s, now, budget);
                    continue;
                }
                if (!r.sees && !close) {
                    // Out of sight: no target, no live position. Walk to where it last saw the player, if near.
                    search++;
                    s.ah$set(Role.SEARCH, SEARCH_INTERVAL);
                    // Horde-night mobs keep their full follow range and walk to the last known spot even from far away;
                    // once they reach it (or lose track) the director marches them home.
                    boolean night = mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG);
                    limitRange(mob, s, night ? 1 : 2);
                    if (HORDE.contains(mob)) continue; // The Hordes' own goal walks it toward its player
                    if (mob.getTarget() == player) mob.setTarget(null);
                    BlockPos known = s.ah$known();
                    if (known != null) {
                        double toKnown = Math.sqrt(mob.distanceToSqr(known.getX() + 0.5, known.getY(), known.getZ() + 0.5));
                        if (toKnown > 2 && toKnown <= (night ? CHASE_RANGE : SEARCH_RANGE)
                                && !onTrack(mob, s, now, known.getX() + 0.5, known.getY(), known.getZ() + 0.5) && route(s, now, budget)) {
                            mob.getNavigation().moveTo(known.getX() + 0.5, known.getY(), known.getZ() + 0.5, 1.0);
                        }
                        // Stuck on the way to the last spot it saw the player: break what is in the way.
                        if (toKnown > 2.5) ChaseUnstick.tick(mob, new net.minecraft.world.phys.Vec3(known.getX() + 0.5, known.getY(), known.getZ() + 0.5), null);
                    }
                    continue;
                }
                limitRange(mob, s, 1);
                if (chasing < FRONT || close) {
                    chasing++;
                    front++;
                    s.ah$set(Role.FRONT, thinksEveryTick(mob, d) ? 1 : FRONT_INTERVAL);
                    if (mob.getTarget() == null && d <= CHASE_RANGE) mob.setTarget(player);
                    continue;
                }
                pack++;
                s.ah$set(Role.PACK, PACK_INTERVAL);
                if (mob.getTarget() instanceof Player) mob.setTarget(null);
                // walking straight at the player would take a climber off its ladder
                if (d <= PUSH_RANGE && !mob.onClimbable()) {
                    // Crowd: walk straight in, no route search. Bodies in front stop them, which is the point.
                    Mob walker = mob.getRootVehicle() instanceof Mob mount ? mount : mob;
                    walker.getNavigation().stop();
                    walker.getMoveControl().setWantedPosition(player.getX(), player.getY(), player.getZ(), 1.0);
                    ChaseUnstick.tick(mob, player);
                } else if (d <= CHASE_RANGE && !onTrack(mob, s, now, player.getX(), player.getY(), player.getZ()) && route(s, now, budget)) {
                    mob.getNavigation().moveTo(player, 1.0);
                }
            }
        }
        // Forget plans of players in this level who have no group any more (the cache also holds "not walled in").
        for (ServerPlayer p : level.players()) if (!groups.containsKey(p)) SIEGES.remove(p.getUUID());
        STATS.put(level, new Stats(front, pack, siege, search, unaware, idle, inactive, groups.size(), sieges,
                System.nanoTime() - start));
    }

    /** Players who were already down on the last pass. */
    private static final Set<java.util.UUID> DOWN = new java.util.HashSet<>();

    /** A player just went down: whoever was on them drops it and goes back, rather than searching the spot. */
    private static void forget(ServerLevel level, Set<Mob> mobs, ServerPlayer player) {
        for (Mob mob : mobs) {
            if (mob.isRemoved()) continue;
            SwarmMob s = (SwarmMob) mob;
            BlockPos known = s.ah$known();
            if (mob.getTarget() != player && (s.ah$seenAt() == 0 || known == null || !known.closerThan(player.blockPosition(), FORGET))) continue;
            loseTrack(mob, s);
            free(s);
        }
        // bosses and others the group AI doesn't run
        for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CHASE_RANGE), m -> m.getTarget() == player)) {
            mob.setTarget(null);
        }
    }

    /** Whether the mob sees (or was just hit by) the player. Line-of-sight checks are budgeted, nearest first. */
    private static boolean sees(Mob mob, ServerPlayer player, double dist, int[] budget, long now) {
        if (mob.getLastHurtByMob() == player && mob.tickCount - mob.getLastHurtByMobTimestamp() < 2 * PASS_EVERY) return true;
        if (dist > CHASE_RANGE) return false;
        // Horde night: always the Home Block, unless the way to the player breaks fewer blocks (see TargetChoice).
        if (mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG) && !TargetChoice.preferPlayer(mob, player)) return false;
        if (mob.getTarget() == player && mob.getSensing().hasLineOfSight(player)) return true;
        boolean hunter = hunter(mob);
        if (hunter) {
            long saw = ((SwarmMob) mob).ah$sawAt();
            boolean chasing = saw > 0 && now - saw <= LOST_SIGHT;
            if (!chasing && !Senses.inView(mob, player, dist, isHunting(mob))) return false;
        }
        if (budget[1] <= 0) return !hunter && dist <= CLOSE;
        budget[1]--;
        return Senses.clear(mob, player);
    }

    /** A player who stays near where they were last seen is still heard by mobs nearby (they are holed up). */
    private static boolean heard(SwarmMob s, ServerPlayer player, double dist, long now) {
        if (s instanceof Mob m && m.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG) && !TargetChoice.preferPlayer(m, player)) return false;
        BlockPos known = s.ah$known();
        return s.ah$seenAt() > 0 && now - s.ah$seenAt() <= LOSE_TRACK && known != null && dist <= HEAR_RANGE
                && player.blockPosition().distManhattan(known) <= HIDING;
    }

    /** The mob has gone {@link #memory} ticks without a sign of its player: it forgets them and goes back. */
    private static void loseTrack(Mob mob, SwarmMob s) {
        s.ah$setSeen(0, null);
        s.ah$setSaw(0);
        if (mob.getTarget() instanceof Player) mob.setTarget(null);
        mob.getNavigation().stop();
        Sleepers.lostTrack(mob);
        var data = mob.getPersistentData();
        if (data.contains(HOME) && mob instanceof BlightedZombie z) Lure.goBack(z, BlockPos.of(data.getLong(HOME)));
        data.remove(HOME);
    }

    /** Zombies that can see one that has the player in sight learn where it is looking. One hop per pass. */
    private static void share(List<Ranked> ranked, List<Ranked> aware, ServerPlayer player, long now) {
        int from = 0, checks = SHARE_CHECKS;
        List<Ranked> told = new ArrayList<>();
        for (Ranked seer : ranked) {
            if (!seer.sees || !hunter(seer.mob)) continue;
            if (++from > SHARE_FROM) break;
            for (Ranked r : ranked) {
                if (r.aware || seer.mob.distanceToSqr(r.mob) > SHARE_RANGE * SHARE_RANGE || !hunter(r.mob)) continue;
                if (checks-- <= 0) break;
                if (!Senses.clear(r.mob, seer.mob)) continue;
                learn(r.mob, now, player.blockPosition());
                r.aware = true;
                told.add(r);
            }
        }
        aware.addAll(told);
    }

    /** Whether a hunter works on the group's breach plan: it leads to the place it knows, and it is not there yet. */
    private static boolean joins(Mob mob, SwarmMob s, BlockPos target, boolean sees) {
        BlockPos known = s.ah$known();
        return known != null && known.distManhattan(target) <= SAME_PLACE && (sees || !at(mob, target));
    }

    private static boolean at(Mob mob, BlockPos place) {
        if (Math.abs(mob.getY() - place.getY()) >= 2 || !place.closerToCenterThan(mob.position(), 3)) return false;
        // Right outside the wall is not there.
        return mob.level().clip(new ClipContext(mob.getEyePosition(), Vec3.atBottomCenterOf(place).add(0, mob.getEyeHeight(), 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob)).getType() == HitResult.Type.MISS;
    }

    /**
     * A hunter that can't see its player: walk to the last known place, breaking what is in the way, then look around
     * there, wider the longer it takes. It never uses where the player really is.
     */
    private static void search(ServerLevel level, Mob mob, SwarmMob s, long now, int[] budget) {
        if (s.ah$role() != Role.SEARCH) s.ah$setLastMove(0); // just lost sight: go on at once
        s.ah$set(Role.SEARCH, SEARCH_INTERVAL);
        s.ah$setPlan(null);
        limitRange(mob, s, 2);
        if (mob.getTarget() instanceof Player) mob.setTarget(null);
        BlockPos known = s.ah$known();
        if (known == null) return;
        BlockPos spot = s.ah$spot();
        BlockPos to = spot != null ? spot : known;
        boolean cantGetThere = spot != null && mob.getNavigation().isDone() && now - s.ah$lastMove() > ROUTE_COOLDOWN;
        if (at(mob, to) || cantGetThere) {
            if (mob.getRandom().nextInt(4) == 0) {
                mob.getLookControl().setLookAt(mob.getX() + mob.getRandom().nextGaussian() * 4, mob.getEyeY(), mob.getZ() + mob.getRandom().nextGaussian() * 4);
            }
            if (now - s.ah$lastMove() > ROUTE_COOLDOWN + Math.floorMod(mob.getId() * 13, 60)) {
                BlockPos next = spotNear(level, mob, known, now - s.ah$seenAt());
                // Breaking in may have taken most of its time: once there it looks around for a minute at least.
                if (spot == null) s.ah$setSeen(Math.max(s.ah$seenAt(), now - memory(mob) + LOOK_AROUND), known);
                s.ah$setSpot(next != null ? next : known);
            }
            return;
        }
        double x = to.getX() + 0.5, y = to.getY(), z = to.getZ() + 0.5;
        if (!onTrack(mob, s, now, x, y, z) && route(s, now, budget)) mob.getNavigation().moveTo(x, y, z, spot != null ? 0.8 : 1.0);
        if (spot == null) ChaseUnstick.tick(mob, new Vec3(x, y, z), null);
    }

    /** A place to stand 4 to 14 blocks around the last known one. */
    @Nullable
    private static BlockPos spotNear(ServerLevel level, Mob mob, BlockPos known, long since) {
        int radius = 4 + (int) Math.min(10, since / 200);
        for (int i = 0; i < 8; i++) {
            BlockPos at = known.offset(mob.getRandom().nextInt(radius * 2 + 1) - radius, 0, mob.getRandom().nextInt(radius * 2 + 1) - radius);
            if (!level.isLoaded(at)) continue;
            for (int dy : new int[] {0, 1, -1, 2, -2}) {
                BlockPos p = at.above(dy);
                if (empty(level, p) && empty(level, p.above()) && !empty(level, p.below())) return p;
            }
        }
        return null;
    }

    private static boolean empty(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    /** Spends one route search on this mob, if the pass has one left and the mob has not had one lately. */
    /**
     * Event trigger instead of a timer: a mob keeps its current path while that path still ends within 6 blocks of
     * where it should go. It is re-routed only when the goal moved away, the path ended, or 10 s passed without a
     * new route (safety net for a mob stuck on a stale path).
     */
    private static boolean onTrack(Mob mob, SwarmMob s, long now, double x, double y, double z) {
        var nav = mob.getNavigation();
        if (nav.isDone() || nav.getTargetPos() == null || now - s.ah$lastMove() > 200) return false;
        BlockPos end = nav.getTargetPos();
        double dx = end.getX() + 0.5 - x, dy = end.getY() - y, dz = end.getZ() + 0.5 - z;
        return dx * dx + dy * dy + dz * dz < 36;
    }

    private static boolean route(SwarmMob s, long now, int[] budget) {
        if (budget[0] <= 0 || now - s.ah$lastMove() < ROUTE_COOLDOWN) return false;
        budget[0]--;
        s.ah$setLastMove(now);
        return true;
    }

    /**
     * Pathfinding limits. Follow range caps how far a mob tracks a target and how far a route may go; the node
     * multiplier caps how much of the world one route search may look at. 1 = in sight, 2 = out of sight.
     */
    private static void limitRange(Mob mob, SwarmMob s, int sight) {
        if (s.ah$sight() == sight) return;
        s.ah$setSight(sight);
        AttributeInstance range = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (range != null) {
            range.removeModifier(RANGE_LIMIT);
            double cap = sight == 2 && !hunter(mob) ? SEARCH_RANGE : CHASE_RANGE;
            // Horde-night mobs spawn 66+ blocks from the base: their follow range must cover the whole way, or vanilla
            // navigation cannot path home and they fall back to slow step-by-step walking.
            if (mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)) cap = Math.max(cap, 110);
            double value = range.getValue();
            if (value > cap) {
                range.addTransientModifier(new AttributeModifier(RANGE_LIMIT, cap - value, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        mob.getNavigation().setMaxVisitedNodesMultiplier(sight != 2 ? 1.0F : hunter(mob) ? HUNTER_NODES : BLIND_NODES);
    }

    /**
     * The group's ways in if the player (as far as the group knows) is walled in. Re-planned every {@link #SIEGE_CHECK}
     * ticks, or when that place has moved a few blocks, from the nearest breacher that knows about it.
     */
    private static Siege siege(ServerLevel level, ServerPlayer player, List<Ranked> aware, long now) {
        if (aware.isEmpty()) return NO_SIEGE;
        // The newest place any of them knows. Mobs with the older rules know where their player is.
        BlockPos target = null;
        long newest = 0;
        for (Ranked r : aware) {
            SwarmMob s = (SwarmMob) r.mob;
            if (!hunter(r.mob)) { target = player.blockPosition(); break; }
            if (s.ah$known() != null && s.ah$seenAt() > newest) { newest = s.ah$seenAt(); target = s.ah$known(); }
        }
        if (target == null) return NO_SIEGE;
        Siege old = SIEGES.get(player.getUUID());
        if (old != null && now - old.planned < SIEGE_CHECK * 2 && old.target.distManhattan(target) <= 3) return old;
        Mob lead = null;
        double nearest = Double.MAX_VALUE;
        for (Ranked r : aware) {
            // The nearest breacher that is not already there: mobs that got in fight normally, and the plan is for
            // everyone still outside. If the way in is open by now, the plan has nothing to break.
            if (!r.mob.getType().is(BreachEvents.BREACHERS) || r.mob.getType().is(BreachEvents.CLIMBERS)) continue;
            boolean outside = hunter(r.mob) ? joins(r.mob, (SwarmMob) r.mob, target, false)
                    : r.dist > CLOSE || Math.abs(r.mob.getY() - player.getY()) >= 2;
            double d = r.mob.distanceToSqr(Vec3.atBottomCenterOf(target));
            if (outside && d < nearest) { nearest = d; lead = r.mob; }
        }
        BreachPath plan = null, around = null;
        if (lead != null) {
            BlockPos from = lead.getRootVehicle().blockPosition();
            boolean climbs = BreachPathfinder.fitsLadder(lead);
            BreachPath route = BreachPathfinder.findSiege(level, from, target, climbs);
            // A walkable route counts too when the player stands higher than the mob: vanilla navigation clumps
            // mobs under a raised spot instead of finding the stairs or ladder up to it.
            boolean elevated = target.getY() - lead.getY() >= 2;
            if (route.blocksToBreak() > 0 || (elevated && route.complete() && route.steps().size() > 2)) plan = route;
            // Not while the player runs about and every few steps bring a new plan: it is a second search.
            boolean settled = old == null || old.target.distManhattan(target) <= 3 || now - old.planned >= SIEGE_CHECK;
            if (route.blocksToBreak() > 0 && settled && hunter(lead)) {
                BreachPath other = BreachPathfinder.findAround(level, from, target, climbs, route);
                if (other.complete()) around = other;
            }
            lastPlan = String.format("lead %s, %.1f blocks from %s; route %d steps, %d blocks to break, %s%s",
                    from.toShortString(), Math.sqrt(nearest), target.toShortString(), route.steps().size(),
                    route.blocksToBreak(), route.complete() ? "complete" : "partial",
                    around == null ? "" : ", other way in with " + around.blocksToBreak());
        } else {
            lastPlan = "no breacher outside that knows about the player";
        }
        Siege next = new Siege(plan, around, now, target);
        SIEGES.put(player.getUUID(), next);
        return next;
    }

    private static boolean thinksEveryTick(Mob mob, double distToPlayer) {
        if (distToPlayer <= CLOSE) return true;
        LivingEntity target = mob.getTarget();
        return mob instanceof RangedAttackMob && target != null && mob.distanceTo(target) <= RANGED_RANGE;
    }

    /**
     * Once per mob, the first time the swarm sees it (late, so other mods' goals are in):
     * - wrap its extra AI goals so only FRONT (and idle) mobs run them;
     * - zombies (not drowned, which need their water AI): wandering only runs while the mob is not hunting; looking
     *   around, turtle-egg hunting and village walking go. Targeting villagers, golems and turtles goes too: horde
     *   zombies only hunt players. Kept: swimming, melee, fighting back, targeting players, door breaking,
     *   BreachGoal and EnhancedAI's goals.
     */
    private static void wrapGoals(Mob mob) {
        if (!WRAPPED.add(mob)) return;
        List<WrappedGoal> extras = new ArrayList<>(), strolls = new ArrayList<>();
        List<Goal> drop = new ArrayList<>();
        boolean zombie = mob instanceof Zombie && !(mob instanceof Drowned);
        for (WrappedGoal w : mob.goalSelector.getAvailableGoals()) {
            Goal g = w.getGoal();
            if (g.getClass().getSimpleName().equals("HordeTrackPlayerGoal")) HORDE.add(mob);
            if (zombie && g instanceof RandomStrollGoal) strolls.add(w);
            else if (zombie && isVanillaIdle(g)) drop.add(g);
            else if (isExtra(g)) extras.add(w);
        }
        for (Goal g : drop) mob.goalSelector.removeGoal(g);
        for (WrappedGoal w : extras) {
            mob.goalSelector.removeGoal(w.getGoal());
            mob.goalSelector.addGoal(w.getPriority(), new GatedGoal(w.getGoal(), mob, Swarm::allowsExtras));
        }
        for (WrappedGoal w : strolls) {
            mob.goalSelector.removeGoal(w.getGoal());
            mob.goalSelector.addGoal(w.getPriority(), new GatedGoal(w.getGoal(), mob, Swarm::allowsWander));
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
        return g instanceof RandomLookAroundGoal || g instanceof LookAtPlayerGoal
                || g instanceof RemoveBlockGoal || g instanceof MoveThroughVillageGoal;
    }

    /** EnhancedAI mining, climbing and mounting goals. Our BreachGoal is not one: the swarm drives it. */
    static boolean isExtra(Goal goal) {
        if (goal instanceof GatedGoal || goal instanceof BreachGoal) return false;
        Class<?> c = goal.getClass();
        return c.getName().startsWith("insane96mcp.enhancedai") && EXTRA.matcher(c.getSimpleName()).find();
    }

    private static final class Ranked {
        final Mob mob;
        final double dist;
        boolean sees, aware;

        Ranked(Mob mob, double dist) {
            this.mob = mob;
            this.dist = dist;
        }
    }
}

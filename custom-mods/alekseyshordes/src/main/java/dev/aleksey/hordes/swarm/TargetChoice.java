package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.breach.BreachEvents;
import dev.aleksey.hordes.breach.BreachPath;
import dev.aleksey.hordes.breach.BreachPathfinder;
import dev.aleksey.hordes.breach.SquadPlans;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractSkeleton;

/**
 * Horde night target choice: always the Home Block, unless the way to the player breaks fewer blocks. Decided once
 * per 8-block patch and player every 5-7 s (not per mob), reusing the squad's own route to the base when it has one.
 * Comparing routes is costly, so it is queued and worked off at most one route search per tick; meanwhile a mob keeps
 * its last answer (or goes for the Home Block). Only the decision waits, never the walking.
 * Turrets are only fought when the mob can walk to them.
 */
@net.neoforged.fml.common.EventBusSubscriber(modid = dev.aleksey.hordes.AlekseysHordes.MODID)
public final class TargetChoice {
    private record Choice(boolean player, long expires) {}
    private record Home(int breaks, long expires) {}
    private record Job(ServerLevel level, Mob mob, ServerPlayer player) {}

    private static final Map<String, Choice> CACHE = new HashMap<>();
    /** Blocks to break on the way from a patch to its Home Block: it does not move, so this is kept longer. */
    private static final Map<String, Home> HOMES = new HashMap<>();
    private static final Map<String, Job> QUEUE = new LinkedHashMap<>();
    private static final Map<Integer, Boolean> LAST = new HashMap<>(); // mob id -> last answer it got
    private static final int TTL = 100, STAGGER = 40, HOME_TTL = 200, MAX_RANGE = 48;
    private static long resumeAt;

    private TargetChoice() {}

    private static long statsTick, tickNanos, worstNanos, totalNanos;
    private static int searches;

    private static void timed(long gameTime, long nanos, int ran) {
        if (gameTime != statsTick) { statsTick = gameTime; tickNanos = 0; }
        tickNanos += nanos;
        totalNanos += nanos;
        worstNanos = Math.max(worstNanos, tickNanos);
        searches += ran;
    }

    /** Route-search cost of the target choice since the last call, for /horde testplayer stats. */
    public static String takeStats() {
        String s = "searches " + searches + ", total " + totalNanos / 1_000_000 + " ms, worst tick " + worstNanos / 1_000_000 + " ms";
        searches = 0;
        totalNanos = worstNanos = 0;
        return s;
    }

    /** Horde-night mobs may only take a player as target when TargetChoice allows it (or the player just hit them). */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob)) return;
        if (!mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)) return;
        LivingEntity next = event.getNewAboutToBeSetTarget();
        // A turret that shot the mob from a tower would otherwise stay its target for good: it stands underneath
        // looking up, and its breach goal (which only runs without a target) never takes it to the Home Block.
        if (next != null && !(mob instanceof AbstractSkeleton) && BreachEvents.isTurret(next) && !canWalkTo(mob, next)) {
            if (mob.getTarget() == next) event.setNewAboutToBeSetTarget(null);
            else event.setCanceled(true); // keep whatever it was after
            return;
        }
        if (!(next instanceof ServerPlayer p)) return;
        if (mob.getLastHurtByMob() == p && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100) return;
        if (!preferPlayer(mob, p)) event.setCanceled(true);
    }

    private static final Map<Integer, long[]> OPEN = new HashMap<>(); // mob id -> {valid until tick, 1 if open}

    private static boolean openWay(Mob mob, ServerPlayer player) {
        long now = mob.level().getGameTime();
        long[] c = OPEN.get(mob.getId());
        if (c != null && now < c[0]) return c[1] == 1;
        if (OPEN.size() > 4000) OPEN.clear();
        boolean open;
        if (dev.aleksey.hordes.breach.BreachBudget.tryTake()) {
            var path = mob.getNavigation().createPath(player, 0);
            open = path != null && path.canReach() && path.getNodeCount() <= 10; // 10 blocks of walking, not straight-line
        } else {
            open = mob.distanceTo(player) < 10 && mob.hasLineOfSight(player);
        }
        OPEN.put(mob.getId(), new long[] {now + 20, open ? 1 : 0});
        return open;
    }

    private static final Map<Integer, long[]> TURRET_WAY = new HashMap<>(); // mob id -> {valid until, turret id, 1 if open}

    /** True if the mob has a walkable path of at most 10 steps to a turret about level with it. */
    private static boolean canWalkTo(Mob mob, LivingEntity turret) {
        if (Math.abs(turret.getY() - mob.getY()) > 1.5 || mob.distanceTo(turret) >= 12) return false;
        long now = mob.level().getGameTime();
        long[] c = TURRET_WAY.get(mob.getId());
        if (c != null && now < c[0] && c[1] == turret.getId()) return c[2] == 1;
        if (!dev.aleksey.hordes.breach.BreachBudget.tryTake()) return false;
        if (TURRET_WAY.size() > 4000) TURRET_WAY.clear();
        var path = mob.getNavigation().createPath(turret, 0);
        boolean open = path != null && path.canReach() && path.getNodeCount() <= 10;
        TURRET_WAY.put(mob.getId(), new long[] {now + 20, turret.getId(), open ? 1 : 0});
        return open;
    }

    /** True when a horde-night mob should ignore this player for now (the Home Block comes first). */
    public static boolean homeFirst(Mob mob, ServerPlayer p) {
        return mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)
                && !(mob.getLastHurtByMob() == p && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100)
                && !preferPlayer(mob, p);
    }

    public static boolean preferPlayer(Mob mob, ServerPlayer player) {
        if (!(mob.level() instanceof ServerLevel level) || mob.distanceTo(player) > MAX_RANGE) return false;
        // A walkable path of at most 10 steps to the player (nothing in the way): attack the player. Checked per mob
        // once a second at most, with a cheap line-of-sight test when the path-search budget is used up.
        if (mob.distanceTo(player) < 12 && openWay(mob, player)) return true;
        var home = DefenseRegistry.get(level.getServer()).nearest(level, mob.position());
        if (home.isEmpty()) return true; // no base: players are the only target
        long now = level.getGameTime();
        String key = patch(level, mob.getRootVehicle().blockPosition()) + "|" + player.getUUID();
        Choice c = CACHE.get(key);
        boolean expired = c == null || now >= c.expires;
        if (expired) QUEUE.putIfAbsent(key, new Job(level, mob, player));
        if (LAST.size() > 4000) LAST.clear();
        // Cheap answer while waiting: the patch's old one, else this mob's last one, else the Home Block.
        boolean answer = c != null ? c.player : LAST.getOrDefault(mob.getId(), false);
        LAST.put(mob.getId(), answer);
        return answer;
    }

    private static String patch(ServerLevel level, BlockPos p) {
        return level.dimension().location() + " " + (p.getX() >> 3) + " " + (p.getY() >> 2) + " " + (p.getZ() >> 3);
    }

    /** Works off one waiting route search. A slow one is paid back by idle ticks, so it averages 10 ms a tick at most. */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        var jobs = QUEUE.entrySet().iterator();
        while (jobs.hasNext()) {
            var next = jobs.next();
            Job job = next.getValue();
            long now = job.level.getGameTime();
            if (now < resumeAt) return;
            jobs.remove();
            if (!job.mob.isAlive() || job.mob.level() != job.level || job.player.isRemoved() || job.player.level() != job.level) continue;
            long start = System.nanoTime();
            if (!decide(job, next.getKey(), now)) continue;
            long nanos = System.nanoTime() - start;
            timed(now, nanos, 1);
            resumeAt = now + 1 + nanos / 10_000_000L;
            return;
        }
    }

    /** Runs at most one route search for this job. False if it needed none. */
    private static boolean decide(Job job, String key, long now) {
        ServerLevel level = job.level;
        Mob mob = job.mob;
        var home = DefenseRegistry.get(level.getServer()).nearest(level, mob.position());
        if (home.isEmpty()) return false;
        BlockPos from = mob.getRootVehicle().blockPosition();
        boolean climbs = BreachPathfinder.fitsLadder(mob);
        String squad = SquadPlans.squadOf(mob);
        BreachPath squadPlan = squad == null ? null : SquadPlans.get(level, squad);
        String homeKey = patch(level, from) + " " + home.get().pos().asLong();
        int homeBreaks;
        if (squadPlan != null) {
            homeBreaks = squadPlan.blocksToBreak();
        } else {
            Home known = HOMES.get(homeKey);
            if (known == null || now >= known.expires) {
                // This search first; the player's route gets its own turn.
                if (HOMES.size() > 2000) HOMES.clear();
                HOMES.put(homeKey, new Home(BreachPathfinder.findSiege(level, from, home.get().pos(), climbs).blocksToBreak(),
                        now + HOME_TTL + mob.getRandom().nextInt(STAGGER)));
                QUEUE.put(key, job);
                return true;
            }
            homeBreaks = known.breaks;
        }
        boolean pick = false;
        boolean searched = homeBreaks > 0; // with nothing to break on the way home, the player's route can't break fewer
        if (searched) {
            BreachPath toPlayer = BreachPathfinder.findSiege(level, from, job.player.blockPosition(), climbs);
            pick = toPlayer.complete() && toPlayer.blocksToBreak() < homeBreaks;
        }
        if (CACHE.size() > 2000) CACHE.clear();
        CACHE.put(key, new Choice(pick, now + TTL + mob.getRandom().nextInt(STAGGER)));
        return searched;
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onServerStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event) {
        QUEUE.clear();
        CACHE.clear();
        HOMES.clear();
        LAST.clear();
        OPEN.clear();
        TURRET_WAY.clear();
        resumeAt = 0;
    }
}

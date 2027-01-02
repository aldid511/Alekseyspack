package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.director.DirectorConfig;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.swarm.Swarm;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Breaking into bases.
 * - Siege: when the swarm says this mob's group is besieging a walled-in player ({@link Swarm#siegePlan}), the
 *   mob follows the group's one shared breach route and hits the same wall blocks as the rest of the group.
 * - Otherwise, when the mob has no player to chase, it heads for the nearest Home Block or refractory, breaking
 *   through whatever is cheapest on the way, then attacks the defense block itself. Routes to the same defense
 *   block are shared through {@link RouteCache}, so a horde pays for a few searches, not one per mob.
 * All timers run on game time, so a mob whose AI the swarm throttles still hits and walks at full speed.
 */
public class BreachGoal extends Goal {
    /** Mobs further than this from every defense block ignore them. */
    public static final double RANGE = 96;
    private static final int HIT_INTERVAL = 20;
    private static final int REPATH_INTERVAL = 1200;
    private static final int STUCK_TICKS = 80;
    /** Least ticks between two vanilla route searches while walking to a far route step. */
    private static final int FAR_MOVE_INTERVAL = 20;

    private final PathfinderMob mob;
    /** Climbers (spiders) go straight over walls and only break what stops them, like overhangs. */
    private final boolean climber;
    @Nullable private BlockPos target;
    @Nullable private BreachPath path;
    private int index;
    private long nextHit;
    private long repathAt;
    private long stuckSince = -1;
    /** Vanilla navigation can reach the target: it walks the mob instead of the step planner. */
    private boolean vanilla;
    private long vanillaCheck;
    private long nextFarMove;
    private int checkIn;
    /** Far out: times in a row this mob got stuck, and where it last was. It plans for itself and in the end digs straight. */
    private int stuckFar;
    private static final int DIG_AFTER = 5;
    private Vec3 stuckFarAt = Vec3.ZERO;
    /** A mob farther than this from its target (sideways) is still on its way, not at the walls. */
    private static final int FAR = 32;
    private Vec3 lastPos = Vec3.ZERO;

    public BreachGoal(PathfinderMob mob) {
        this.mob = mob;
        this.climber = mob.getType().is(BreachEvents.CLIMBERS);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!(mob.level() instanceof ServerLevel level)) return false;
        BreachPath plan = Swarm.siegePlan(mob);
        if (plan != null && !climber) {
            target = plan.target();
            return true;
        }
        if (mob.getTarget() != null || Swarm.searching(mob)) return false;
        // Look for a target about once a second, spread across mobs. (The old tickCount % 20 == id % 20 check
        // never passed for about half of all mobs: vanilla only calls canUse every other tick, on a parity that
        // doesn't line up with tickCount for those mobs.)
        if (--checkIn > 0) return false;
        checkIn = 10 + mob.getRandom().nextInt(10);
        target = nearestTarget(level);
        return target != null;
    }

    @Override
    public boolean canContinueToUse() {
        if (!climber && Swarm.siegePlan(mob) != null) return mob.getTarget() == null;
        return mob.getTarget() == null && target != null && !Swarm.searching(mob)
                && mob.level().getBlockEntity(target) instanceof DefenseBlockEntity;
    }

    @Override
    public void start() {
        gap = null;
        path = null;
        index = 0;
        stuckFar = 0;
        repathAt = 0;
        nextHit = now() + HIT_INTERVAL;
        stuckSince = -1;
        nextFarMove = 0;
        lastPos = mob.position();
    }

    private static final String TOLD = "ah_told";
    private long seenTold;
    private boolean keepIfNotMuchShorter;
    private boolean wasLost;
    private static final int TELL_RANGE = 5, TELL_COUNT = 8;

    /** A zombie broke a block: tell the nearest few horde zombies within 5 blocks to look for a shorter way. */
    private void tellNearby(ServerLevel level, BlockPos broken) {
        var near = level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(broken).inflate(TELL_RANGE),
                m -> m != mob && m.distanceToSqr(Vec3.atCenterOf(broken)) <= TELL_RANGE * TELL_RANGE && m.isAlive() && m.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG));
        near.sort(java.util.Comparator.comparingDouble(m -> m.distanceToSqr(Vec3.atCenterOf(broken))));
        long t = now();
        for (int i = 0; i < Math.min(TELL_COUNT, near.size()); i++) near.get(i).getPersistentData().putLong(TOLD, t);
    }

    private boolean horde() {
        return mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG);
    }

    /** The squad's key; on horde night each squad splits into 6 route groups that plan differently, so it spreads over the base. */
    private String squadKey() {
        String sq = SquadPlans.squadOf(mob);
        return sq != null && horde() ? sq + "#" + (mob.getId() % 6) : sq;
    }

    /** Ticks between wall hits: brutes swing slowly, runners and screamers fast. */
    private int wallInterval() {
        if (mob instanceof dev.aleksey.hordes.mob.BlightedZombie bz) {
            switch (bz.kind()) {
                case BRUTE: case REGULAR_BRUTE: return 32;
                case STEED: return 50;
                case RUNNER: case SCREAMER: case REGULAR_RUNNER: case REGULAR_SCREAMER: return 12;
                default: break;
            }
        }
        return HIT_INTERVAL;
    }

    private long now() {
        return mob.level().getGameTime();
    }

    @Override
    public void stop() {
        path = null;
        target = null;
        mob.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        ServerLevel level = (ServerLevel) mob.level();
        long told = mob.getPersistentData().getLong(TOLD);
        if (told > seenTold) {
            // A zombie nearby broke through: look again for a much shorter way, unless the current one is almost as good.
            seenTold = told;
            keepIfNotMuchShorter = true;
            repathAt = 0;
            String sq0 = squadKey();
            if (sq0 != null) SquadPlans.drop(level, sq0);
        }
        // Its last leader died: forget the clever route.
        boolean lost = mob.getTags().contains(dev.aleksey.hordes.mob.Squads.LEADERLESS);
        if (lost && !wasLost) {
            wasLost = true;
            path = null;
        }
        CrowdControl.tick(mob, target);
        if (CrowdControl.yielding(mob)) { bestAt = now(); return; }
        if (gap != null && walkGap(level)) return;
        watchdog(level);
        if (gap != null) return;
        if (climber) {
            tickClimber(level);
            return;
        }

        BreachPath plan = Swarm.siegePlan(mob);
        if (plan != null) {
            // Siege: follow the group's route. Join it at the step nearest to us whenever the group re-plans.
            if (path != plan) {
                path = plan;
                target = plan.target();
                index = Math.max(0, RouteCache.nearestStep(plan, body().blockPosition()));
                stuckSince = -1;
            }
        } else if (path == null || now() >= repathAt) {
            BlockPos nearest = nearestTarget(level);
            if (nearest == null) { target = null; return; }
            boolean climbs = BreachPathfinder.fitsLadder(body());
            // Routes shared through the cache may use ladders, so wide mobs (brutes) search on their own.
            String squad = climbs && BreachPathfinder.cellsTall(body()) <= 2 && !BreachPathfinder.isWide(body()) ? squadKey() : null;
            if (stuckFar > 0 || wasLost) squad = null; // the squad's route did not work for this one, or there is no squad left
            BreachPath shared = null;
            if (squad != null) {
                // Squad brain: join the leader's route and target; if its target is gone, plan anew.
                BreachPath sp = SquadPlans.get(level, squad);
                int ns = sp == null ? -1 : RouteCache.nearestStep(sp, body().blockPosition());
                boolean onRoute = ns >= 0 && sp.steps().get(ns).feet().distSqr(body().blockPosition()) <= 12 * 12;
                if (sp != null && level.getBlockEntity(sp.target()) instanceof DefenseBlockEntity && onRoute) {
                    shared = sp;
                    nearest = sp.target();
                } else if (sp != null && !onRoute) {
                    // Far from the squad route (e.g. it was sealed or this mob wandered off): plan from here instead of
                    // walking back to the start of a route that was made somewhere else.
                    shared = null;
                } else if (sp != null) {
                    SquadPlans.drop(level, squad);
                }
            }
            int tall = BreachPathfinder.cellsTall(body());
            // Shared routes are planned for ordinary 2-high mobs; taller ones (screamers, brutes) plan their own.
            boolean wide = BreachPathfinder.isWide(body());
            boolean shareable = climbs && tall <= 2 && !wide && !horde();
            int index0 = path == null ? -1 : index; // where this mob was on its old route
            if (shared == null && shareable) shared = RouteCache.find(level, body().blockPosition(), nearest);
            if (shared == null) {
                if (!BreachBudget.trySearch()) { // too many searches just now; try next tick
                    if (horde() && far()) moveTo(nearest.getX() + 0.5, nearest.getY(), nearest.getZ() + 0.5); // and start walking
                    return;
                }
                long began = System.nanoTime();
                shared = horde()
                        ? stuckFar >= DIG_AFTER || wasLost && !far() ? BreachPathfinder.tunnel(level, standing(level), nearest)
                        : BreachPathfinder.findSiegeSpread(level, standing(level), nearest, climbs, tall, wide, (mob.getId() + stuckFar) % 6)
                        : BreachPathfinder.findSiege(level, body().blockPosition(), nearest, climbs, tall, wide);
                BreachBudget.searched(System.nanoTime() - began);
                if (stuckFar >= DIG_AFTER) stuckFar = 0; // dig for a while; when that ends or fails, look for a way round again
                if (shareable) RouteCache.put(level, shared);
                if (squad != null && tall <= 2 && !wide) SquadPlans.put(level, squad, shared);
                index = 0;
            } else {
                index = Math.max(0, RouteCache.nearestStep(shared, body().blockPosition()));
            }
            target = nearest;
            if (keepIfNotMuchShorter) {
                keepIfNotMuchShorter = false;
                // Only switch for a breach that opened a significantly shorter way (under 70% of what is left).
                if (path != null && path != shared && index0 >= 0 && shared.steps().size() >= 0.7 * Math.max(1, path.steps().size() - index0)) {
                    index = index0;
                    repathAt = now() + 60;
                    return;
                }
            }
            path = shared;
            repathAt = now() + REPATH_INTERVAL + mob.getRandom().nextInt(40);
            stuckSince = -1;
        }
        if (BreachDebug.anyWatching(level, mob)) BreachDebug.show(level, mob, path, index);

        // Vanilla walking first: when the planned route needs no wall breaking (or no complete route was found) but
        // ordinary navigation can reach the target (stairs, ramps, doors), let it walk the mob there. It handles
        // stairs and odd terrain better than the step planner. Checked once a second.
        if (plan == null && target != null && (path.blocksToBreak() == 0 || !path.complete())) {
            if (now() >= vanillaCheck && BreachBudget.tryTake()) {
                vanillaCheck = now() + 40 + mob.getRandom().nextInt(20);
                Mob walker = body() instanceof Mob m ? m : mob;
                var vp = walker.getNavigation().createPath(target, 1);
                boolean was = vanilla;
                vanilla = vp != null && vp.canReach();
                if (was && !vanilla) {
                    // The walkable way just got sealed: stop walking, forget the dead routes and plan a breach.
                    repathAt = 0;
                    String sq = squadKey();
                    if (sq != null) SquadPlans.drop(level, sq);
                    RouteCache.invalidate(level, target);
                    walker.getNavigation().stop();
                }
                if (vanilla && !closeTo(target) && !BreachPathfinder.reached(body().blockPosition(), target)) {
                    walker.getNavigation().moveTo(vp, 1.0);
                }
            }
            if (vanilla) {
                if (closeTo(target) || BreachPathfinder.reached(body().blockPosition(), target)) {
                    dismount();
                    mob.getNavigation().stop();
                    mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
                    if (now() >= nextHit && level.getBlockEntity(target) instanceof DefenseBlockEntity be) {
                        nextHit = now() + HIT_INTERVAL;
                        mob.swing(InteractionHand.MAIN_HAND);
                        be.damage(Math.max(1, Math.round(attackDamage())));
                        String sq = squadKey();
                        if (sq != null) SquadPlans.prove(level, sq, path);
                    }
                }
                return;
            }
        } else {
            vanilla = false;
        }

        // At the end of the route: hit the defense block, or (siege) fight the player we broke in on.
        if (index >= path.steps().size()) {
            if (plan != null) {
                Player victim = level.getNearestPlayer(mob, 6);
                if (victim != null && !victim.isSpectator() && !victim.isCreative()) mob.setTarget(victim);
                return;
            }
            if (BreachPathfinder.reached(body().blockPosition(), target) || closeTo(target)) {
                dismount();
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
                if (now() >= nextHit && level.getBlockEntity(target) instanceof DefenseBlockEntity be) {
                    nextHit = now() + HIT_INTERVAL;
                    mob.swing(InteractionHand.MAIN_HAND);
                    be.damage(Math.max(1, Math.round(attackDamage())));
                    String sq = squadKey();
                    if (sq != null && path.complete()) SquadPlans.prove(level, sq, path);
                }
            } else if (!path.complete() && !path.steps().isEmpty() && horde() && far()) {
                // Walked the first leg of a long way: plan the next one from here.
                dropSquadRoute(level);
                repathAt = 0;
                return;
            } else if (!path.complete() || mob.getNavigation().isDone()) {
                repathAt = Math.max(repathAt, now() + 100);
                // No way to the target (a floating fort): chew at the nearest block of the structure overhead or
                // beside the mob instead of standing in a clump, so the base takes damage and may open a way.
                if (!path.complete() && now() >= nextHit) {
                    BlockPos b = body().blockPosition();
                    for (BlockPos q : new BlockPos[] {b.above(2), b.above(3), b.north(), b.south(), b.east(), b.west(),
                            b.above().north(), b.above().south(), b.above().east(), b.above().west()}) {
                        if (BreachPathfinder.breakCost(level, q) > 0) {
                            nextHit = now() + HIT_INTERVAL;
                            mob.swing(InteractionHand.MAIN_HAND);
                            mob.getLookControl().setLookAt(Vec3.atCenterOf(q));
                            BlockDamage.hit(level, q, attackDamage());
                            break;
                        }
                    }
                }
            }
            return;
        }

        BreachPath.Step step = path.steps().get(index);
        // Event trigger: a cheap check ten times a second; the route is only re-planned when something changed,
        // here when a block that was open on the route became solid (placed wall, rebuilt gate).
        // Squad trigger: a squadmate reached the target; its route now has priority, so switch to it.
        if (plan == null && mob.tickCount % 20 == 0) {
            String sq = squadKey();
            if (sq != null && SquadPlans.hasBetter(level, sq, path)) repathAt = 0;
        }
        // Another trigger: the nearest defense block changed (a Home Block was placed or fell), checked twice a second.
        if (plan == null && mob.tickCount % 10 == 0 && target != null && squadKey() == null && !target.equals(nearestTarget(level))) repathAt = 0;
        if (plan == null && mob.tickCount % 2 == 0) {
            BlockPos f = step.feet();
            if ((BreachPathfinder.breakCost(level, f) > 0 && !step.breaks().contains(f))
                    || (BreachPathfinder.breakCost(level, f.above()) > 0 && !step.breaks().contains(f.above()))) {
                repathAt = 0;
                // The way is sealed: the squad's and the cache's routes through it are dead. Drop them so the next
                // plan breaks through the wall instead of joining a route that leads nowhere.
                String sq = squadKey();
                if (sq != null) SquadPlans.drop(level, sq);
                if (target != null) RouteCache.invalidate(level, target);
                vanilla = false;
                vanillaCheck = 0;
                mob.getNavigation().stop();
            }
        }
        BlockPos wall = firstStanding(level, step);
        if (wall != null) {
            // Already an open way through beside this spot: walk through it instead of widening it.
            BlockPos from = index > 0 ? path.steps().get(index - 1).feet() : mob.blockPosition();
            int gx = Integer.signum(step.feet().getX() - from.getX()), gz = Integer.signum(step.feet().getZ() - from.getZ());
            if (useGap(level, step.feet(), gx, gz)) return;
            // Horde zombies each take their own column of this wall instead of all queuing for the route's one spot.
            BreachPath.Step lane = !far() && from.getY() == step.feet().getY() ? lane(level, step.feet(), gx, gz) : null;
            if (lane != null) wall = firstStanding(level, lane);
            // Break the next block in the way, standing where we are. Out of reach: keep walking there. (Stopping here as
            // well cancelled every route the same tick, so mobs with a wall far ahead of them stood still.)
            boolean outOfReach = mob.position().distanceToSqr(Vec3.atCenterOf(wall)) > REACH * REACH;
            if (!outOfReach) {
                dismount(); // riders get off at the wall and break in on foot
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(Vec3.atCenterOf(wall));
            }
            if (lane != null) {
                // Walk right up to its own column, hitting it on the way once in reach, rather than stopping 4 blocks
                // back behind the others.
                if (outOfReach || !atLane(lane.feet())) {
                    moveTo(lane.feet().getX() + 0.5, lane.feet().getY(), lane.feet().getZ() + 0.5);
                }
                if (outOfReach) {
                    trackStuck();
                    return;
                }
            } else if (outOfReach) {
                BlockPos stand = index > 0 ? path.steps().get(index - 1).feet() : step.feet();
                // Spread out along the wall: each mob takes its own slot beside the standing cell, so a crowd hits the
                // wall block together instead of queuing behind the two zombies that fit in front of it.
                BlockPos slotted = slotted(level, stand, wall);
                moveTo(slotted.getX() + 0.5, slotted.getY(), slotted.getZ() + 0.5);
                trackStuck();
                return;
            }
            if (now() >= nextHit) {
                nextHit = now() + wallInterval();
                mob.getPersistentData().putLong(WORKED, now());
                mob.swing(InteractionHand.MAIN_HAND);
                float dmg = (float) (attackDamage() * DirectorConfig.blockDamageMult());
                boolean steed = mob instanceof dev.aleksey.hordes.mob.BlightedZombie sz0 && sz0.kind() == dev.aleksey.hordes.mob.BlightedKind.STEED;
                if (steed) dmg *= 1.5f;
                // Someone else is already on this block: hit a neighbouring wall block instead, which widens the opening
                // so the crowd spreads along the wall instead of all working on one block.
                BlockPos hitAt = wall;
                if (BreakClaims.takenByOther(wall, mob.getId(), now())) {
                    BlockPos alt = neighbourWall(level, wall);
                    if (alt != null) hitAt = alt;
                }
                BreakClaims.claim(hitAt, mob.getId(), now());
                if (BlockDamage.hit(level, hitAt, dmg) && horde()) tellNearby(level, hitAt);
                if (mob instanceof dev.aleksey.hordes.mob.BlightedZombie bz && bz.kind() == dev.aleksey.hordes.mob.BlightedKind.BRUTE) {
                    // Brutes smash an area: the blocks around the one they hit take 60%, in the wall's plane.
                    boolean alongX = Math.abs(wall.getX() + 0.5 - mob.getX()) > Math.abs(wall.getZ() + 0.5 - mob.getZ());
                    for (int dy = -1; dy <= 1; dy++) {
                        for (int dh = -1; dh <= 1; dh++) {
                            if (dy == 0 && dh == 0) continue;
                            BlockPos q = alongX ? wall.offset(0, dy, dh) : wall.offset(dh, dy, 0);
                            if (q.getY() < mob.blockPosition().getY()) continue; // never the ground it stands on
                            if (BreachPathfinder.breakCost(level, q) > 0) BlockDamage.hit(level, q, dmg * 0.6f);
                        }
                    }
                }
                if (mob instanceof dev.aleksey.hordes.mob.BlightedZombie st && st.kind() == dev.aleksey.hordes.mob.BlightedKind.STEED) {
                    // Cavalry crash through walls: a slow, heavy blow 3 wide, 2 high and 2 deep, 1.5x damage (already in dmg) on every block.
                    boolean alongX = Math.abs(wall.getX() + 0.5 - mob.getX()) > Math.abs(wall.getZ() + 0.5 - mob.getZ());
                    int sx = Integer.signum((int) Math.signum(wall.getX() + 0.5 - mob.getX())),
                        sz = Integer.signum((int) Math.signum(wall.getZ() + 0.5 - mob.getZ()));
                    for (int depth = 0; depth <= 1; depth++) {
                        for (int dy = 0; dy <= 1; dy++) {
                            for (int dh = -1; dh <= 1; dh++) {
                                if (depth == 0 && dy == 0 && dh == 0) continue; // already hit above
                                BlockPos q = alongX ? wall.offset(depth * sx, dy, dh) : wall.offset(dh, dy, depth * sz);
                                if (BreachPathfinder.breakCost(level, q) > 0) BlockDamage.hit(level, q, dmg);
                            }
                        }
                    }
                }
            }
            stuckSince = -1;
            return;
        }

        {
            // Walking straight lines (lookahead) can pass beside several steps without touching their centres: if we are
            // already at a later step of the next few, jump the index there instead of turning back for the earlier ones.
            Entity b0 = body();
            var all = path.steps();
            int reach = 0;
            while (reach < 4 && index + reach + 1 < all.size() && all.get(index + reach + 1).breaks().isEmpty()) reach++;
            for (int k = reach; k >= 1; k--) {
                Vec3 sc = Vec3.atBottomCenterOf(all.get(index + k).feet());
                double ddx = b0.getX() - sc.x, ddz = b0.getZ() - sc.z;
                if (ddx * ddx + ddz * ddz < 1.0 && atHeight(b0, sc)) {
                    index += k;
                    stuckSince = -1;
                    return;
                }
            }
        }
        BlockPos feet = step.feet();
        Vec3 c = Vec3.atBottomCenterOf(feet);
        Entity body = body();
        double dx = body.getX() - c.x, dz = body.getZ() - c.z;
        // Throttled mobs check less often, so they may already be a little past the step: accept a wider circle,
        // and skip ahead over steps already behind us.
        if (dx * dx + dz * dz < 0.9 * 0.9 && atHeight(body, c)) {
            index++;
            stuckSince = -1;
            return;
        }
        // On a ladder (or vines) with the next step above: climb it directly. Vanilla zombies never climb on their own,
        // and a path-less mob only jumps, which does not carry it up a shaft.
        if (body instanceof Mob climberMob && c.y > body.getY() + 0.3 && BreachPathfinder.fitsLadder(body)
                && level.getBlockState(body.blockPosition()).is(net.minecraft.tags.BlockTags.CLIMBABLE)) {
            Vec3 mv = climberMob.getDeltaMovement();
            climberMob.getNavigation().stop();
            climberMob.setDeltaMovement(mv.x * 0.5 + (c.x - body.getX()) * 0.15, 0.22, mv.z * 0.5 + (c.z - body.getZ()) * 0.15);
            stuckSince = -1;
            return;
        }
        Vec3 aim = lookahead(level, body, c);
        moveTo(aim.x, aim.y, aim.z);
        trackStuck();
    }

    /**
     * Routes step along block edges (north, east, south, west), so a diagonal trip is a staircase and a mob that
     * walks to each step centre zig-zags. Aim instead at a step up to 4 ahead when the straight line to it is clear
     * (flat, nothing to break, solid floor), so the mob holds a straight diagonal.
     */
    private Vec3 lookahead(ServerLevel level, Entity body, Vec3 current) {
        var steps = path.steps();
        int best = -1;
        for (int k = 1; k <= 4 && index + k < steps.size(); k++) {
            BreachPath.Step st = steps.get(index + k);
            if (!st.breaks().isEmpty() || st.feet().getY() != steps.get(index).feet().getY()) break;
            if (!clearLine(level, body.position(), Vec3.atBottomCenterOf(st.feet()))) break;
            best = index + k;
        }
        return best < 0 ? current : Vec3.atBottomCenterOf(steps.get(best).feet());
    }

    private static boolean clearLine(ServerLevel level, Vec3 from, Vec3 to) {
        int n = (int) Math.ceil(from.distanceTo(to) * 3);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 1; i <= n; i++) {
            double f = i / (double) n;
            int x = Mth.floor(from.x + (to.x - from.x) * f), z = Mth.floor(from.z + (to.z - from.z) * f);
            m.set(x, Mth.floor(from.y + 0.1), z);
            if (BreachPathfinder.breakCost(level, m) != 0 || BreachPathfinder.breakCost(level, m.above()) != 0) return false;
            if (!BreachPathfinder.solid(level, m.below())) return false;
        }
        return true;
    }

    /**
     * Spiders: walk and climb straight at the target with their own wall-climbing navigation.
     * When they stop making progress (a 1-block overhang, a roof), break the block above or ahead.
     */
    private void tickClimber(ServerLevel level) {
        if (closeTo(target)) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
            if (now() >= nextHit && level.getBlockEntity(target) instanceof DefenseBlockEntity be) {
                nextHit = now() + HIT_INTERVAL;
                mob.swing(InteractionHand.MAIN_HAND);
                be.damage(Math.max(1, Math.round(attackDamage())));
            }
            return;
        }
        if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        if (mob.position().distanceToSqr(lastPos) > 0.25) {
            lastPos = mob.position();
            stuckSince = -1;
            return;
        }
        if (stuckSince < 0) stuckSince = now();
        if (now() - stuckSince < STUCK_TICKS / 2) return;
        BlockPos block = blockingClimber(level);
        if (block == null) return;
        mob.getLookControl().setLookAt(Vec3.atCenterOf(block));
        if (now() >= nextHit) {
            nextHit = now() + HIT_INTERVAL;
            mob.swing(InteractionHand.MAIN_HAND);
            BlockDamage.hit(level, block, (float) (attackDamage() * DirectorConfig.blockDamageMult()));
        }
    }

    /** The block most likely stopping a climber: right above its head, else ahead toward the target. */
    @Nullable
    private BlockPos blockingClimber(ServerLevel level) {
        BlockPos head = BlockPos.containing(mob.getX(), mob.getBoundingBox().maxY + 0.1, mob.getZ());
        if (BreachPathfinder.breakCost(level, head) > 0) return head;
        Vec3 to = Vec3.atCenterOf(target).subtract(mob.position());
        Vec3 dir = new Vec3(to.x, 0, to.z).normalize();
        for (double y : new double[] {mob.getBoundingBox().maxY + 0.1, mob.getEyeY(), mob.getY() + 0.1}) {
            BlockPos ahead = BlockPos.containing(mob.getX() + dir.x, y, mob.getZ() + dir.z);
            if (BreachPathfinder.breakCost(level, ahead) > 0) return ahead;
        }
        return null;
    }

    /** The entity that actually walks: the mount if the mob is riding one. */
    private Entity body() {
        return mob.getRootVehicle();
    }

    /**
     * Walk toward a route step. Steps are usually the very next block, and vanilla navigation treats any
     * target within 1 block as already reached, so for nearby steps we steer the move control directly
     * (it also jumps up single blocks). Far targets still use real navigation, with exact accuracy.
     */
    private void moveTo(double x, double y, double z) {
        Mob walker = body() instanceof Mob mount ? mount : mob;
        double dx = walker.getX() - x, dz = walker.getZ() - z;
        if (dx * dx + dz * dz <= 3 * 3) {
            walker.getNavigation().stop();
            walker.getMoveControl().setWantedPosition(x, y, z, 1.0);
        } else {
            // Keep walking the current path: only issue a new one when it is nearly finished (or 5 s old), so the
            // mob does not restart its path every second.
            var cur = walker.getNavigation().getPath();
            if (cur != null && !walker.getNavigation().isDone() && cur.getNodeCount() - cur.getNextNodeIndex() > 3
                    && now() < nextFarMove + 100) return;
            if (now() < nextFarMove || !BreachBudget.tryTake()) return;
            nextFarMove = now() + FAR_MOVE_INTERVAL;
            // Route searches are capped by follow range (about 30 blocks). For a far target, walk to a waypoint
            // 24 blocks along the straight line first, so horde squads spawned 66+ blocks out still come in.
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist > 30 && walker.level() instanceof ServerLevel wl) {
                int wx = Mth.floor(walker.getX() - dx / dist * 24), wz = Mth.floor(walker.getZ() - dz / dist * 24);
                if (wl.hasChunk(wx >> 4, wz >> 4)) {
                    x = wx + 0.5;
                    z = wz + 0.5;
                    y = wl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                }
            }
            var nav = walker.getNavigation();
            var route = nav.createPath(BlockPos.containing(x, y, z), 0);
            if (route != null) nav.moveTo(route, 1.0);
            else walker.getMoveControl().setWantedPosition(x, y, z, 1.0);
        }
    }

    private void dismount() {
        if (mob.isPassenger()) mob.stopRiding();
    }

    private boolean closeTo(BlockPos pos) {
        return mob.position().distanceToSqr(Vec3.atCenterOf(pos)) <= 2.5 * 2.5;
    }

    private double bestDist = Double.MAX_VALUE;
    private long bestAt, chewAt;

    /**
     * Progress watchdog: a mob that gets no closer to its target for 2 s attacks the block in its way (toward the
     * target, at its feet or head), whatever the route says.
     */
    private void watchdog(ServerLevel level) {
        if (target == null) return;
        Vec3 t = Vec3.atCenterOf(target);
        double d = Math.hypot(mob.getX() - t.x, mob.getZ() - t.z) + Math.abs(mob.getY() - t.y) * 0.5;
        long now = now();
        if (d < bestDist - 0.5 || d < 2.0) {
            bestDist = d;
            bestAt = now;
            return;
        }
        if (now - bestAt < 40 || now < chewAt) return;
        // Far out, the way round a hill leads away from the target for a while: stay on it. trackStuck notices standing still.
        if (horde() && far()) return;
        Vec3 dir = new Vec3(t.x - mob.getX(), 0, t.z - mob.getZ()).normalize();
        boolean alongX = Math.abs(dir.x) > Math.abs(dir.z);
        BlockPos front = mob.blockPosition().offset(alongX ? (int) Math.signum(dir.x) : 0, 0, alongX ? 0 : (int) Math.signum(dir.z));
        if (BreachPathfinder.breakCost(level, front) > 0 || BreachPathfinder.breakCost(level, front.above()) > 0) {
            if (useGap(level, front, front.getX() - mob.getBlockX(), front.getZ() - mob.getBlockZ())) return;
        }
        for (double y : new double[] {0.1, 1.1}) {
            BlockPos ahead = BlockPos.containing(mob.getX() + dir.x * 0.9, mob.getY() + y, mob.getZ() + dir.z * 0.9);
            if (BreachPathfinder.breakCost(level, ahead) > 0) {
                chewAt = now + wallInterval();
                mob.getPersistentData().putLong(WORKED, now);
                mob.getLookControl().setLookAt(Vec3.atCenterOf(ahead));
                mob.swing(InteractionHand.MAIN_HAND);
                BlockDamage.hit(level, ahead, (float) (attackDamage() * DirectorConfig.blockDamageMult()));
                return;
            }
        }
    }

    /** Places along a wall, as offsets from the route's crossing: thickest in the middle, thinning out to 8 either side. */
    private static final int[] LANES = {0, 0, 1, -1, 2, -2, 3, -3, 4, -4, 6, -6, 8, -8};
    private Vec3 lanePos = Vec3.ZERO;
    private long laneMovedAt, laneOffUntil;

    /**
     * This horde mob's own column of the wall crossed at {@code wallFeet} (entered in direction dx,dz), as a step whose
     * feet are where to stand and whose breaks are the blocks to hit. Null if there is no wall to break there or the
     * mob can't walk straight to it: it then works on the route's own blocks.
     */
    @Nullable
    private BreachPath.Step lane(ServerLevel level, BlockPos wallFeet, int dx, int dz) {
        if (!horde() || now() < laneOffUntil || Math.abs(dx) + Math.abs(dz) != 1 || BreachPathfinder.isWide(body())) return null;
        int k = LANES[Math.floorMod(mob.getId(), LANES.length)];
        BreachPath.Step far = column(level, wallFeet, dx, dz, k);
        // Past the end of a short wall (or blocked): take a place half as far out.
        return far != null || Math.abs(k) < 2 ? far : column(level, wallFeet, dx, dz, k / 2);
    }

    /** The column {@code k} blocks along the wall from {@code wallFeet}, or null; see {@link #lane}. */
    @Nullable
    private BreachPath.Step column(ServerLevel level, BlockPos wallFeet, int dx, int dz, int k) {
        int tall = BreachPathfinder.cellsTall(body());
        // Thick walls: the column may already be dug a block or two in.
        for (int depth = 0; depth <= 2; depth++) {
            BlockPos at = wallFeet.offset(dz * k + dx * depth, 0, dx * k + dz * depth);
            BlockPos stand = at.offset(-dx, 0, -dz);
            if (!openCell(level, stand, tall)) return null;
            List<BlockPos> cells = new ArrayList<>(tall);
            for (int i = 0; i < tall; i++) {
                float c = BreachPathfinder.breakCost(level, at.above(i));
                if (c < 0) return null;
                if (c > 0) cells.add(at.above(i));
            }
            if (cells.isEmpty()) continue;
            return clearLine(level, body().position(), Vec3.atBottomCenterOf(stand)) ? new BreachPath.Step(stand, cells) : null;
        }
        return null;
    }

    /** Standing at its column. A mob that has not moved for 2 s on the way gives up on the column for 10 s. */
    private boolean atLane(BlockPos stand) {
        Vec3 c = Vec3.atBottomCenterOf(stand);
        Entity b = body();
        if (Math.hypot(b.getX() - c.x, b.getZ() - c.z) <= 0.8) return true;
        if (b.position().distanceToSqr(lanePos) > 0.25 || now() - laneMovedAt > 100) {
            lanePos = b.position();
            laneMovedAt = now();
        } else if (now() - laneMovedAt > 40) {
            laneOffUntil = now() + 200;
        }
        return false;
    }

    /** How far a zombie notices a way through a fresh breach (blocks). */
    private static final int NOTICE = 5;

    /** An open way through the wall being walked to, the direction through it, and when to give up on it. */
    @Nullable private BlockPos gap;
    private int gapDx, gapDz;
    private long gapUntil, noGapUntil;

    /**
     * Looks along the wall at {@code wallFeet} (entered in direction dx,dz) for an opening within {@link #NOTICE} blocks
     * of this mob that it fits through and can walk straight to. If there is one, starts walking through it.
     * Breaches farther away change nothing, so zombies along the rest of the wall keep their own spot.
     */
    private boolean useGap(ServerLevel level, BlockPos wallFeet, int dx, int dz) {
        if (now() < noGapUntil || Math.abs(dx) + Math.abs(dz) != 1 || BreachPathfinder.isWide(body())) return false;
        int tall = BreachPathfinder.cellsTall(body());
        for (int k : new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4, 5, -5}) {
            BlockPos c = wallFeet.offset(dz * k, 0, dx * k);
            if (body().position().distanceToSqr(Vec3.atBottomCenterOf(c)) > NOTICE * NOTICE) continue;
            BlockPos before = c.offset(-dx, 0, -dz);
            if (!openCell(level, before, tall) || !openCell(level, c, tall) || !openCell(level, c.offset(dx, 0, dz), tall)) continue;
            if (!clearLine(level, body().position(), Vec3.atBottomCenterOf(before))) continue;
            gap = c;
            gapDx = dx;
            gapDz = dz;
            gapUntil = now() + 60;
            stuckSince = -1;
            return walkGap(level);
        }
        return false;
    }

    private static boolean openCell(ServerLevel level, BlockPos feet, int tall) {
        for (int i = 0; i < tall; i++) if (BreachPathfinder.breakCost(level, feet.above(i)) != 0) return false;
        return BreachPathfinder.solid(level, feet.below());
    }

    /** Walk up to the opening, then straight through it. False once through (or given up): normal routing resumes. */
    private boolean walkGap(ServerLevel level) {
        Entity b = body();
        Vec3 mid = Vec3.atBottomCenterOf(gap);
        double along = (b.getX() - mid.x) * gapDx + (b.getZ() - mid.z) * gapDz;
        double side = Math.abs((b.getX() - mid.x) * gapDz + (b.getZ() - mid.z) * gapDx);
        boolean sealed = !openCell(level, gap, BreachPathfinder.cellsTall(b));
        if (along > 0.8 || sealed || now() > gapUntil) {
            if (along <= 0.8) noGapUntil = now() + 100;
            gap = null;
            repathAt = 0; // plan afresh from here
            bestDist = Double.MAX_VALUE;
            return false;
        }
        // Line up in front of the opening first, so the mob does not snag on its edges.
        double ahead = side > 0.3 && along < -0.6 ? -1 : 1;
        moveTo(mid.x + gapDx * ahead, mid.y, mid.z + gapDz * ahead);
        return true;
    }

    /** Persistent data: game time of this mob's last hit on a wall. One that digs far out is busy, not lost. */
    public static final String WORKED = "ah_worked";

    private boolean far() {
        return target != null && Math.hypot(body().getX() - target.getX(), body().getZ() - target.getZ()) > FAR;
    }

    /** Forget the squad's route if it is the one this mob just used up or got stuck on. */
    private void dropSquadRoute(ServerLevel level) {
        String sq = squadKey();
        if (sq != null && path != null && SquadPlans.get(level, sq) == path) SquadPlans.drop(level, sq);
    }

    /**
     * High enough to count as standing on this step. A mob still below it has not climbed it yet: taking the step as done
     * there aimed it at the next one, too far off to jump for, and it pushed against the hillside for good. The same
     * happened when the top of a jump that then fell short counted, so it has to have landed.
     */
    private static boolean atHeight(Entity b, Vec3 step) {
        double dy = b.getY() - step.y;
        return dy > -0.6 && dy < 1.2 && (b.onGround() || b.isInWater() || b instanceof net.minecraft.world.entity.LivingEntity l && l.onClimbable());
    }

    /** The cell this mob stands in, or will land in when it is in the middle of a jump: where its routes start. */
    private BlockPos standing(ServerLevel level) {
        BlockPos at = body().blockPosition();
        if (body().onGround() || body().isInWater()) return at;
        for (int i = 0; i < 3 && !BreachPathfinder.solid(level, at.below()) && BreachPathfinder.breakCost(level, at.below()) == 0; i++) at = at.below();
        return at;
    }

    private void trackStuck() {
        // Hopping on the spot is not getting anywhere, so height only counts from 1.5 blocks.
        Vec3 at = body().position();
        if (Math.hypot(at.x - lastPos.x, at.z - lastPos.z) > 0.5 || Math.abs(at.y - lastPos.y) > 1.5) {
            lastPos = body().position();
            stuckSince = -1;
        } else if (stuckSince < 0) {
            stuckSince = now();
        } else if (now() - stuckSince > STUCK_TICKS) {
            stuckSince = -1;
            if (horde() && far()) {
                stuckFar = body().position().distanceToSqr(stuckFarAt) > 8 * 8 ? 1 : stuckFar + 1;
                stuckFarAt = body().position();
                if (mob.level() instanceof ServerLevel level) dropSquadRoute(level);
            } else {
                stuckFar = 0;
            }
            // Stuck on a shared siege route: rejoin at the nearest step. Alone: search a new route.
            if (Swarm.siegePlan(mob) != null && path != null) index = Math.max(0, RouteCache.nearestStep(path, body().blockPosition()));
            else repathAt = 0;
        }
    }

    /** A breakable, unclaimed block beside {@code wall} in the wall's plane that this mob can reach, or null. */
    @Nullable
    private BlockPos neighbourWall(ServerLevel level, BlockPos wall) {
        boolean alongX = Math.abs(wall.getX() + 0.5 - mob.getX()) > Math.abs(wall.getZ() + 0.5 - mob.getZ());
        int[] sides = {1, -1, 2, -2};
        int[] ups = {0, 1, -1};
        for (int dh : sides) {
            for (int dy : ups) {
                BlockPos q = alongX ? wall.offset(0, dy, dh) : wall.offset(dh, dy, 0);
                if (q.getY() < mob.blockPosition().getY()) continue; // not the ground
                if (BreachPathfinder.breakCost(level, q) <= 0 || BreakClaims.takenByOther(q, mob.getId(), now())) continue;
                if (mob.distanceToSqr(Vec3.atCenterOf(q)) > REACH * REACH) continue;
                return q;
            }
        }
        return null;
    }

    private BlockPos firstStanding(ServerLevel level, BreachPath.Step step) {
        BlockPos fallback = null;
        for (BlockPos p : step.breaks()) {
            if (BreachPathfinder.breakCost(level, p) == 0) continue;
            if (!BreakClaims.takenByOther(p, mob.getId(), now())) return p;
            if (fallback == null) fallback = p;
        }
        return fallback; // every block of this step is being broken by someone else: join in rather than stand idle
    }

    /** How far a mob can hit a wall block from (blocks). */
    private static final double REACH = 4.4;

    /** A standing cell next to {@code stand}, along the wall, chosen by the mob's id; falls back to {@code stand}. */
    private BlockPos slotted(ServerLevel level, BlockPos stand, BlockPos wall) {
        int dx = Integer.signum(wall.getX() - stand.getX()), dz = Integer.signum(wall.getZ() - stand.getZ());
        if (dx != 0 && dz != 0) return stand;
        int slot = Math.floorMod(mob.getId(), 7) - 3; // -3..3
        if (slot == 0) return stand;
        BlockPos c = stand.offset(dz * slot, 0, dx * slot); // perpendicular to the wall direction
        boolean free = BreachPathfinder.breakCost(level, c) == 0 && BreachPathfinder.breakCost(level, c.above()) == 0
                && BreachPathfinder.solid(level, c.below());
        return free && c.distSqr(wall) <= REACH * REACH - 1 ? c : stand;
    }

    private float attackDamage() {
        var attr = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        return attr != null ? (float) attr.getValue() : 2f;
    }

    @Nullable
    private BlockPos nearestTarget(ServerLevel level) {
        return defenseInRange(level, mob);
    }

    /** The defense block this mob goes for by itself, or null when all are out of range. Height does not count. */
    @Nullable
    public static BlockPos defenseInRange(ServerLevel level, Mob mob) {
        return DefenseRegistry.get(level.getServer()).nearest(level, mob.position())
                .map(DefenseRegistry.Entry::pos)
                .filter(p -> Math.hypot(p.getX() + 0.5 - mob.getX(), p.getZ() + 0.5 - mob.getZ()) <= RANGE)
                .orElse(null);
    }

    @Nullable public BreachPath path() { return path; }

    /** What this mob is doing on its way in, in one line, for /horde far. Null when it is not far out. */
    @Nullable
    public String describeFar() {
        if (!far() || !(mob.level() instanceof ServerLevel level)) return null;
        StringBuilder s = new StringBuilder(mob.blockPosition().toShortString()).append(" -> ").append(target.toShortString());
        s.append(": ").append(vanilla ? "walking" : path == null ? "no route" : "step " + index + "/" + path.steps().size() + (path.complete() ? "" : " partial"));
        s.append(", stuck ").append(stuckFar).append(gap != null ? ", gap" : "");
        if (path != null && index < path.steps().size()) {
            BreachPath.Step step = path.steps().get(index);
            BlockPos wall = firstStanding(level, step);
            s.append(", next ").append(step.feet().toShortString());
            if (wall != null) s.append(", breaking ").append(level.getBlockState(wall).getBlock().getName().getString())
                    .append(" at ").append(wall.toShortString()).append(" damage ").append(BlockDamage.damageAt(level, wall));
            int digs = 0;
            for (int i = index; i < path.steps().size(); i++) digs += path.steps().get(i).breaks().size();
            s.append(", ").append(digs).append(" blocks to dig");
        }
        return s.toString();
    }
}

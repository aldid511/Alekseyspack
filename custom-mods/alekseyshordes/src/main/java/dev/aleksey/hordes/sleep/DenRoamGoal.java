package dev.aleksey.hordes.sleep;

import dev.aleksey.hordes.swarm.Senses;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.Path;

/**
 * A woken den mob that has not seen anyone yet.
 * <ul>
 * <li>ROAMING: drifts around the area it slept in (8 blocks, same floor), and likes to stop next to walls and
 *     door jambs, facing the open side: the zombie waiting around the corner.</li>
 * <li>SHUFFLING: it hears a player walking (7 blocks) or sprinting (16) with a short path (24 steps) to them: it shuffles toward
 *     them at half speed. Out of reach again: back home.</li>
 * <li>Spotting: a player in its view cone (140 degrees) with line of sight within 20 blocks (10 if sneaking),
 *     or within 2.5 blocks any way round. Then it hunts at full speed for good (Sleepers.spot), and the swarm
 *     AI takes it from there.</li>
 * </ul>
 * Priority 0 with MOVE and LOOK flags, so while it runs the attack and stroll goals cannot.
 */
public class DenRoamGoal extends Goal {
    private static final int HOME_RADIUS = 8;
    private static final double SHUFFLE_RANGE = 16, SPOT_RANGE = 20, SPOT_RANGE_SNEAK = 10;
    private static final int SHUFFLE_PATH_MAX = 24;
    /** A lurking mob in a quiet building hears steps this much farther than a hunting one: 7 blocks walking, 16 sprinting. */
    private static final double HEARS = 1.5;
    private static final double ROAM_SPEED = 0.55, SHUFFLE_SPEED = 0.5;

    private final Mob mob;
    private int idle;
    private int nextPath;
    private Player shuffleTarget;
    private BlockPos check;

    public DenRoamGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Adds the goal once per mob object (goals are not saved, so this runs again after a reload). */
    public static void attach(Mob m) {
        for (WrappedGoal w : m.goalSelector.getAvailableGoals()) if (w.getGoal() instanceof DenRoamGoal) return;
        m.goalSelector.addGoal(0, new DenRoamGoal(m));
    }

    /** Sends a mob that just woke up to see what made the noise. Its home stays where it slept. */
    static void lookAt(Mob m, BlockPos where) {
        for (WrappedGoal w : m.goalSelector.getAvailableGoals()) if (w.getGoal() instanceof DenRoamGoal g) g.check = where;
    }

    private boolean active() {
        int st = Sleepers.state(mob);
        return st == Sleepers.ROAMING || st == Sleepers.SHUFFLING;
    }

    @Override
    public boolean canUse() {
        return active() && mob.level() instanceof ServerLevel;
    }

    @Override
    public boolean canContinueToUse() {
        return active();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        idle = 20 + mob.getRandom().nextInt(40);
        nextPath = 0;
    }

    @Override
    public void stop() {
        shuffleTarget = null;
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        // vanilla targeting may grab a player it cannot "see" by our rules: drop it until spotted
        if (mob.getTarget() instanceof Player) mob.setTarget(null);

        if ((mob.tickCount + mob.getId()) % 5 == 0) {
            Player seen = spotted(level);
            if (seen != null) {
                Sleepers.spot(level, mob, seen);
                return;
            }
        }
        if (--nextPath <= 0) {
            nextPath = 40;
            Player p = reachable(level);
            if (p != null) {
                Sleepers.setState(mob, Sleepers.SHUFFLING);
                shuffleTarget = p;
            } else if (Sleepers.state(mob) == Sleepers.SHUFFLING) {
                Sleepers.setState(mob, Sleepers.ROAMING);
                shuffleTarget = null;
                BlockPos h = Sleepers.home(mob);
                mob.getNavigation().moveTo(h.getX() + 0.5, h.getY(), h.getZ() + 0.5, ROAM_SPEED);
                idle = 60;
            }
        }
        if (Sleepers.state(mob) == Sleepers.SHUFFLING && shuffleTarget != null) {
            mob.getLookControl().setLookAt(shuffleTarget, 20f, 20f);
            return;
        }
        roam(level);
    }

    private void roam(ServerLevel level) {
        if (check != null) {
            mob.getNavigation().moveTo(check.getX() + 0.5, check.getY(), check.getZ() + 0.5, SHUFFLE_SPEED);
            check = null;
            idle = 100;
            return;
        }
        if (!mob.getNavigation().isDone()) return;
        if (--idle > 0) {
            if (mob.getRandom().nextInt(80) == 0) {
                mob.getLookControl().setLookAt(mob.getX() + mob.getRandom().nextGaussian() * 4, mob.getEyeY(),
                        mob.getZ() + mob.getRandom().nextGaussian() * 4);
            }
            return;
        }
        BlockPos spot = pickSpot(level);
        idle = 100 + mob.getRandom().nextInt(200);
        if (spot != null) mob.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, ROAM_SPEED);
    }

    /** A random spot near home on the same floor; walls on two sides (a corner or a door jamb) score best. */
    private BlockPos pickSpot(ServerLevel level) {
        BlockPos home = Sleepers.home(mob);
        BlockPos best = null;
        int bestScore = -1;
        for (int i = 0; i < 8; i++) {
            BlockPos p = home.offset(mob.getRandom().nextInt(HOME_RADIUS * 2 + 1) - HOME_RADIUS, 0,
                    mob.getRandom().nextInt(HOME_RADIUS * 2 + 1) - HOME_RADIUS);
            if (!level.isLoaded(p)) continue;
            if (!level.getBlockState(p).isAir() || !level.getBlockState(p.above()).isAir()) continue;
            if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
            int score = 0;
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos w = p.relative(d);
                if (level.getBlockState(w).isCollisionShapeFullBlock(level, w)) score++;
            }
            score = score >= 3 ? 0 : score;   // dead ends are not corners
            if (score > bestScore) { bestScore = score; best = p; }
        }
        return best;
    }

    private Player spotted(ServerLevel level) {
        for (Player p : level.players()) {
            if (p.isCreative() || p.isSpectator() || !p.isAlive()) continue;
            double d = p.distanceTo(mob);
            if (Senses.inView(mob, p, d, SPOT_RANGE, SPOT_RANGE_SNEAK) && Senses.clear(mob, p)) return p;
        }
        return null;
    }

    private Player reachable(ServerLevel level) {
        if (!(mob instanceof PathfinderMob)) return null;
        Player near = level.getNearestPlayer(mob, SHUFFLE_RANGE);
        if (near == null || near.isCreative() || near.isSpectator()) return null;
        // it listens: a player who sneaks or stands still is not heard
        if (near.distanceTo(mob) > Senses.loudness(near) * HEARS) return null;
        if (Math.abs(near.getY() - mob.getY()) > 6) return null;   // other floors: too far by stairs
        Path path = mob.getNavigation().createPath(near, 1);
        if (path == null || !path.canReach() || path.getNodeCount() > SHUFFLE_PATH_MAX) return null;
        mob.getNavigation().moveTo(path, SHUFFLE_SPEED);
        return near;
    }
}

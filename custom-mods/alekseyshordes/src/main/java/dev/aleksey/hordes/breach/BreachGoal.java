package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

/**
 * When a horde mob has no player to chase, it heads for the nearest Home Block or refractory,
 * breaking through whatever is cheapest on the way, then attacks the defense block itself.
 */
public class BreachGoal extends Goal {
    /** Mobs further than this from every defense block ignore them. */
    public static final double RANGE = 96;
    private static final int HIT_INTERVAL = 20;
    private static final int REPATH_INTERVAL = 200;
    private static final int STUCK_TICKS = 80;

    private final PathfinderMob mob;
    /** Climbers (spiders) go straight over walls and only break what stops them, like overhangs. */
    private final boolean climber;
    @Nullable private BlockPos target;
    @Nullable private BreachPath path;
    private int index;
    private int hitCooldown;
    private int repathIn;
    private int stuckTicks;
    private int checkIn;
    private Vec3 lastPos = Vec3.ZERO;

    public BreachGoal(PathfinderMob mob) {
        this.mob = mob;
        this.climber = mob.getType().is(BreachEvents.CLIMBERS);
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || !(mob.level() instanceof ServerLevel level)) return false;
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
        return mob.getTarget() == null && target != null
                && mob.level().getBlockEntity(target) instanceof DefenseBlockEntity;
    }

    @Override
    public void start() {
        path = null;
        index = 0;
        repathIn = 0;
        hitCooldown = HIT_INTERVAL;
        stuckTicks = 0;
        lastPos = mob.position();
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
        if (hitCooldown > 0) hitCooldown--;
        if (climber) {
            tickClimber(level);
            return;
        }

        if (path == null || --repathIn <= 0) {
            BlockPos nearest = nearestTarget(level);
            if (nearest == null) { target = null; return; }
            if (!BreachBudget.tryTake()) return; // too many searches this tick; try next tick
            target = nearest;
            path = BreachPathfinder.find(level, body().blockPosition(), target);
            index = 0;
            repathIn = REPATH_INTERVAL + mob.getRandom().nextInt(40);
            stuckTicks = 0;
        }
        if (BreachDebug.anyWatching(level, mob)) BreachDebug.show(level, mob, path, index);

        // At the end of the route: hit the defense block.
        if (index >= path.steps().size()) {
            if (BreachPathfinder.reached(body().blockPosition(), target) || closeTo(target)) {
                dismount();
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
                if (hitCooldown == 0 && level.getBlockEntity(target) instanceof DefenseBlockEntity be) {
                    hitCooldown = HIT_INTERVAL;
                    mob.swing(InteractionHand.MAIN_HAND);
                    be.damage(Math.max(1, Math.round(attackDamage())));
                }
            } else if (!path.complete() || mob.getNavigation().isDone()) {
                repathIn = 0;
            }
            return;
        }

        BreachPath.Step step = path.steps().get(index);
        BlockPos wall = firstStanding(level, step);
        if (wall != null) {
            // Riders get off at the wall and break in on foot.
            dismount();
            // Break the next block in the way, standing where we are.
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(wall));
            if (mob.position().distanceToSqr(Vec3.atCenterOf(wall)) > 3.5 * 3.5) {
                BlockPos stand = index > 0 ? path.steps().get(index - 1).feet() : mob.blockPosition();
                moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
                trackStuck();
                return;
            }
            if (hitCooldown == 0) {
                hitCooldown = HIT_INTERVAL;
                mob.swing(InteractionHand.MAIN_HAND);
                BlockDamage.hit(level, wall, attackDamage());
            }
            stuckTicks = 0;
            return;
        }

        BlockPos feet = step.feet();
        Vec3 c = Vec3.atBottomCenterOf(feet);
        Entity body = body();
        double dx = body.getX() - c.x, dz = body.getZ() - c.z;
        if (dx * dx + dz * dz < 0.6 * 0.6 && Math.abs(body.getY() - c.y) < 1.2) {
            index++;
            stuckTicks = 0;
            return;
        }
        moveTo(c.x, c.y, c.z);
        trackStuck();
    }

    /**
     * Spiders: walk and climb straight at the target with their own wall-climbing navigation.
     * When they stop making progress (a 1-block overhang, a roof), break the block above or ahead.
     */
    private void tickClimber(ServerLevel level) {
        if (closeTo(target)) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(target));
            if (hitCooldown == 0 && level.getBlockEntity(target) instanceof DefenseBlockEntity be) {
                hitCooldown = HIT_INTERVAL;
                mob.swing(InteractionHand.MAIN_HAND);
                be.damage(Math.max(1, Math.round(attackDamage())));
            }
            return;
        }
        if (mob.tickCount % 10 == 0) mob.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 1.0);
        if (mob.position().distanceToSqr(lastPos) > 0.25) {
            lastPos = mob.position();
            stuckTicks = 0;
            return;
        }
        if (++stuckTicks < STUCK_TICKS / 2) return;
        BlockPos block = blockingClimber(level);
        if (block == null) return;
        mob.getLookControl().setLookAt(Vec3.atCenterOf(block));
        if (hitCooldown == 0) {
            hitCooldown = HIT_INTERVAL;
            mob.swing(InteractionHand.MAIN_HAND);
            BlockDamage.hit(level, block, attackDamage());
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

    private void trackStuck() {
        if (body().position().distanceToSqr(lastPos) > 0.25) {
            lastPos = body().position();
            stuckTicks = 0;
        } else if (++stuckTicks > STUCK_TICKS) {
            repathIn = 0;
        }
    }

    @Nullable
    private static BlockPos firstStanding(ServerLevel level, BreachPath.Step step) {
        for (BlockPos p : step.breaks()) {
            if (BreachPathfinder.breakCost(level, p) != 0) return p;
        }
        return null;
    }

    private float attackDamage() {
        var attr = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        return attr != null ? (float) attr.getValue() : 2f;
    }

    @Nullable
    private BlockPos nearestTarget(ServerLevel level) {
        return DefenseRegistry.get(level.getServer()).nearest(level, mob.position())
                .map(DefenseRegistry.Entry::pos)
                .filter(p -> p.getCenter().distanceToSqr(mob.position()) <= RANGE * RANGE)
                .orElse(null);
    }

    @Nullable public BreachPath path() { return path; }
}

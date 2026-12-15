package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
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
    @Nullable private BlockPos target;
    @Nullable private BreachPath path;
    private int index;
    private int hitCooldown;
    private int repathIn;
    private int stuckTicks;
    private Vec3 lastPos = Vec3.ZERO;

    public BreachGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (mob.getTarget() != null || !(mob.level() instanceof ServerLevel level)) return false;
        if (mob.tickCount % 20 != mob.getId() % 20) return false;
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

        if (path == null || --repathIn <= 0) {
            BlockPos nearest = nearestTarget(level);
            if (nearest == null) { target = null; return; }
            if (!BreachBudget.tryTake()) return; // too many searches this tick; try next tick
            target = nearest;
            path = BreachPathfinder.find(level, mob.blockPosition(), target);
            index = 0;
            repathIn = REPATH_INTERVAL + mob.getRandom().nextInt(40);
            stuckTicks = 0;
        }
        if (BreachDebug.anyWatching(level, mob)) BreachDebug.show(level, mob, path, index);

        // At the end of the route: hit the defense block.
        if (index >= path.steps().size()) {
            if (BreachPathfinder.reached(mob.blockPosition(), target)) {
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
            // Break the next block in the way, standing where we are.
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(Vec3.atCenterOf(wall));
            if (mob.position().distanceToSqr(Vec3.atCenterOf(wall)) > 3.5 * 3.5) {
                BlockPos stand = index > 0 ? path.steps().get(index - 1).feet() : mob.blockPosition();
                mob.getNavigation().moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, 1.0);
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
        double dx = mob.getX() - c.x, dz = mob.getZ() - c.z;
        if (dx * dx + dz * dz < 0.6 * 0.6 && Math.abs(mob.getY() - c.y) < 1.2) {
            index++;
            stuckTicks = 0;
            return;
        }
        mob.getNavigation().moveTo(c.x, c.y, c.z, 1.0);
        trackStuck();
    }

    private void trackStuck() {
        if (mob.position().distanceToSqr(lastPos) > 0.25) {
            lastPos = mob.position();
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

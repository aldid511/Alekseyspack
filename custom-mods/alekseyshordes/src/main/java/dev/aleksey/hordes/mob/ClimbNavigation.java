package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.Vec3;

/**
 * Ground navigation that also goes up and down ladders and vines: vanilla routes know nothing of them, so a zombie
 * chasing a player up one stood at the bottom. Breach routes climb by themselves (BreachGoal).
 */
public class ClimbNavigation extends GroundPathNavigation {
    private static final double CLIMB = 0.2;

    public ClimbNavigation(Mob mob, Level level) { super(mob, level); }

    @Override
    protected PathFinder createPathFinder(int maxVisitedNodes) {
        nodeEvaluator = new Climbing();
        nodeEvaluator.setCanPassDoors(true);
        return new PathFinder(nodeEvaluator, maxVisitedNodes);
    }

    /** Also on a ladder, where it is neither on the ground nor swimming. */
    @Override
    protected boolean canUpdatePath() { return super.canUpdatePath() || mob.onClimbable(); }

    /** Going up right now, and which way it was leaning: kept while the route is being thought about again. */
    private boolean up;
    private double leanX, leanZ;
    /** Knocked off: does not take hold again before this tick. */
    private int letGoUntil;

    @Override
    public void tick() {
        super.tick();
        if (!mob.onClimbable() || mob.tickCount < letGoUntil) {
            up = false;
            return;
        }
        Path path = getPath();
        if (path != null && !path.isDone()) {
            Vec3 next = path.getNextEntityPos(mob);
            up = next.y >= mob.getY() + 0.1;
            leanX = clamp(next.x - mob.getX());
            leanZ = clamp(next.z - mob.getZ());
        }
        // without this it slides down, and off, whenever its route is dropped or not found halfway
        if (!up) return;
        if (!mob.onGround() && (mob.tickCount + mob.getId()) % 10 == 0 && jostled()) {
            // backwards off the rungs, the way it came
            letGoUntil = mob.tickCount + 20;
            mob.setDeltaMovement(leanX > 0 ? -0.15 : leanX < 0 ? 0.15 : 0, 0, leanZ > 0 ? -0.15 : leanZ < 0 ? 0.15 : 0);
            mob.hasImpulse = true;
            return;
        }
        mob.setDeltaMovement(leanX, CLIMB, leanZ);
        mob.hasImpulse = true;
        mob.fallDistance = 0;
    }

    /** Zombies knock each other off now and then, when they are crowded on the same climb. */
    private boolean jostled() {
        return !level.getEntitiesOfClass(BlightedZombie.class, mob.getBoundingBox().inflate(0.1), o -> o != mob && o.isAlive()).isEmpty()
                && mob.getRandom().nextDouble() < WorldConfig.CLIMB_KNOCK_OFF.get();
    }

    private static double clamp(double toward) { return Math.max(-0.08, Math.min(0.08, toward * 0.3)); }

    private static final class Climbing extends WalkNodeEvaluator {
        /** Vanilla starts a route from mid-air at the ground below, which sent a climber back down. */
        @Override
        public Node getStart() {
            return mob.onClimbable() ? getStartNode(mob.blockPosition()) : super.getStart();
        }

        @Override
        public int getNeighbors(Node[] out, Node node) {
            int n = super.getNeighbors(out, node);
            BlockPos at = new BlockPos(node.x, node.y, node.z);
            boolean here = climbable(at);
            if (here) n = add(out, n, node.x, node.y + 1, node.z);
            if (climbable(at.below())) n = add(out, n, node.x, node.y - 1, node.z);
            return n;
        }

        private boolean climbable(BlockPos pos) { return currentContext.getBlockState(pos).is(BlockTags.CLIMBABLE); }

        private int add(Node[] out, int n, int x, int y, int z) {
            if (n >= out.length || getCachedPathType(x, y, z) == PathType.BLOCKED || getCachedPathType(x, y + 1, z) == PathType.BLOCKED) return n;
            Node next = getNode(x, y, z);
            if (next.closed) return n;
            next.type = PathType.WALKABLE;
            next.costMalus = Math.max(next.costMalus, 0);
            out[n] = next;
            return n + 1;
        }
    }
}

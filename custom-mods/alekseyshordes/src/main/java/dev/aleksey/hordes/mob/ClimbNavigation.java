package dev.aleksey.hordes.mob;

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

    @Override
    public void tick() {
        super.tick();
        Path path = getPath();
        if (path == null || path.isDone() || !mob.onClimbable()) return;
        Vec3 next = path.getNextEntityPos(mob);
        if (next.y < mob.getY() + 0.1) return; // level or down: walking and gravity do it
        mob.setDeltaMovement(clamp(next.x - mob.getX()), CLIMB, clamp(next.z - mob.getZ()));
        mob.hasImpulse = true;
    }

    private static double clamp(double toward) { return Math.max(-0.08, Math.min(0.08, toward * 0.3)); }

    private static final class Climbing extends WalkNodeEvaluator {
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

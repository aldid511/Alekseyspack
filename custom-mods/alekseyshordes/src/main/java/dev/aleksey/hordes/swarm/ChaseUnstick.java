package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.breach.BlockDamage;
import dev.aleksey.hordes.breach.BreachPathfinder;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Idea borrowed from zombie-tactics style mods: a zombie that chases a player but stops making progress (a wall, a
 * door, a fence between them) breaks the block in the way toward the player instead of standing still. Call this
 * from the chase branch; it checks the mob's progress every 2 s and hits one blocking block per second.
 */
public final class ChaseUnstick {
    private static final String X = "cu_x", Z = "cu_z", T = "cu_t";

    private ChaseUnstick() {}

    /**
     * Each zombie may place exactly one block in its life: when the player is 2+ blocks above and close, it jumps
     * and sets a dirt block under its feet. Later zombies climb the earlier ones' blocks and add their own,
     * so how high the horde reaches depends on how many zombies there are.
     */
    private static void pillar(Mob mob, ServerLevel level, Player player, CompoundTag data) {
        if (data.getBoolean("cu_placed") || player.getY() - mob.getY() < 2 || Math.hypot(player.getX() - mob.getX(), player.getZ() - mob.getZ()) > 6) return;
        if (mob.onGround()) {
            mob.getJumpControl().jump();
            return;
        }
        if (mob.getDeltaMovement().y > 0.05) return; // wait for the top of the jump
        BlockPos under = mob.blockPosition().below();
        if (!level.getBlockState(under).canBeReplaced() || level.getBlockState(under.below()).canBeReplaced()
                || !level.getBlockState(mob.blockPosition().above()).canBeReplaced()) return;
        level.setBlock(under, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState(), 3);
        data.putBoolean("cu_placed", true);
    }

    /**
     * Boost: a stuck zombie standing right behind another zombie (the one closer to the higher-up player) hops up
     * onto its shoulders: an upward push of about two blocks, like climbing a living ladder. Cheap, no blocks.
     */
    private static boolean boost(Mob mob, ServerLevel level, Player player) {
        if (player.getY() - mob.getY() < 1.5 || !mob.onGround()) return false;
        double mine = mob.distanceToSqr(player.getX(), mob.getY(), player.getZ());
        for (Mob other : level.getEntitiesOfClass(dev.aleksey.hordes.mob.BlightedZombie.class, mob.getBoundingBox().inflate(1.2, 0.5, 1.2))) {
            if (other == mob || Math.abs(other.getY() - mob.getY()) > 0.6) continue;
            double theirs = other.distanceToSqr(player.getX(), mob.getY(), player.getZ());
            if (theirs > mine - 0.3) continue; // the other one must be closer to the player
            Vec3 toward = new Vec3(other.getX() - mob.getX(), 0, other.getZ() - mob.getZ()).normalize();
            mob.setDeltaMovement(toward.x * 0.15, 0.62, toward.z * 0.15);
            mob.hurtMarked = true;
            mob.setOnGround(false);
            return true;
        }
        return false;
    }

    /** Close to the player: this far along the ground, and this far up, it claws at blocks instead of walking. */
    private static final double NEAR = 6, ABOVE = 6, BELOW = -4, ARM = 4.5;

    /**
     * The last few blocks: a mob that knows where the player is, can't hit them and has not got closer for 2 s breaks
     * what is between, up and down too, so standing on a tree or a low roof is no shelter. {@code goal} is where the
     * mob believes the player's feet are.
     */
    public static void reach(Mob mob, Player player, Vec3 goal) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        double flat = Math.hypot(goal.x - mob.getX(), goal.z - mob.getZ()), up = goal.y - mob.getY();
        if (flat > NEAR || up > ABOVE || up < BELOW || flat < 1.5 && Math.abs(up) < 1 && goal.distanceToSqr(player.position()) > 4) return;
        CompoundTag data = mob.getPersistentData();
        long now = level.getGameTime();
        double d = mob.position().distanceTo(goal);
        boolean hits = mob.isWithinMeleeAttackRange(player) && mob.getSensing().hasLineOfSight(player);
        // not looked at for a while: a new chase, start the two seconds now
        if (hits || now - data.getLong("cu_rt") > 60) {
            data.putLong("cu_rt", now);
            data.putDouble("cu_rd", d);
            data.putDouble(X + "r", mob.getX());
            data.putDouble(Z + "r", mob.getZ());
            return;
        }
        if (now - data.getLong("cu_rt") < 40) return;
        double closer = data.getDouble("cu_rd") - d;
        double moved = Math.hypot(mob.getX() - data.getDouble(X + "r"), mob.getZ() - data.getDouble(Z + "r"));
        data.putLong("cu_rt", now);
        data.putDouble("cu_rd", d);
        data.putDouble(X + "r", mob.getX());
        data.putDouble(Z + "r", mob.getZ());
        var path = mob.getNavigation().getPath();
        // closer, or on the move along a way that does lead there
        if (closer > 0.5 || moved > 0.8 && path != null && !path.isDone() && path.canReach()) return;
        // what is between it and the player's body first, then what the player stands on
        if (!claw(level, mob, mob.getEyePosition(), goal.add(0, 1, 0), now)
                && !claw(level, mob, mob.position().add(0, 0.5, 0), goal.add(0, 0.5, 0), now)) {
            claw(level, mob, mob.getEyePosition(), goal.add(0, -0.5, 0), now);
        }
    }

    /** Hits the first breakable block on the line, within arm's reach of its start. */
    private static boolean claw(ServerLevel level, Mob mob, Vec3 from, Vec3 to, long now) {
        Vec3 line = to.subtract(from);
        Vec3 step = line.normalize().scale(0.25);
        Vec3 at = from;
        for (double done = 0; done <= Math.min(ARM, line.length()); done += 0.25, at = at.add(step)) {
            if (hit(level, mob, BlockPos.containing(at), now)) return true;
        }
        return false;
    }

    private static boolean hit(ServerLevel level, Mob mob, BlockPos pos, long now) {
        if (BreachPathfinder.breakCost(level, pos) <= 0 || dev.aleksey.hordes.breach.BreakClaims.takenByOther(pos, mob.getId(), now)) return false;
        dev.aleksey.hordes.breach.BreakClaims.claim(pos, mob.getId(), now);
        mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        mob.swing(InteractionHand.MAIN_HAND);
        BlockDamage.hit(level, pos, (float) (Math.max(2.0, mob.getAttributeValue(Attributes.ATTACK_DAMAGE)) * 4));
        return true;
    }

    public static void tick(Mob mob, Player player) {
        tick(mob, player.position(), player);
    }

    /** Chases a spot (the last place a player was seen) the same way: stuck for 2 s means break what is in the way. */
    public static void tick(Mob mob, Vec3 goal, Player player) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        double d = mob.position().distanceTo(goal);
        if (d < 2.5 || d > 20) return;
        CompoundTag data = mob.getPersistentData();
        if (player != null) pillar(mob, level, player, data);
        long now = level.getGameTime();
        if (now - data.getLong(T) < 40) return;
        double moved = Math.hypot(mob.getX() - data.getDouble(X), mob.getZ() - data.getDouble(Z));
        data.putLong(T, now);
        data.putDouble(X, mob.getX());
        data.putDouble(Z, mob.getZ());
        if (moved > 0.8) return; // still making progress
        if (player != null && boost(mob, level, player)) return;
        Vec3 to = goal.subtract(mob.position());
        Vec3 dir = new Vec3(to.x, 0, to.z).normalize();
        // The first wall between the mob and its goal: look along the line at feet and head height, up to 3 blocks.
        for (double dist = 0.9; dist <= 3.0; dist += 0.5) {
            for (double y : new double[] {0.1, 1.1}) {
                BlockPos ahead = BlockPos.containing(mob.getX() + dir.x * dist, mob.getY() + y, mob.getZ() + dir.z * dist);
                if (hit(level, mob, ahead, now)) return;
            }
        }
    }
}

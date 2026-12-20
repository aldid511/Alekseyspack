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
        double dmg = Math.max(2.0, mob.getAttributeValue(Attributes.ATTACK_DAMAGE));
        // The first wall between the mob and its goal: look along the line at feet and head height, up to 3 blocks.
        for (double dist = 0.9; dist <= 3.0; dist += 0.5) {
            for (double y : new double[] {0.1, 1.1}) {
                BlockPos ahead = BlockPos.containing(mob.getX() + dir.x * dist, mob.getY() + y, mob.getZ() + dir.z * dist);
                if (BreachPathfinder.breakCost(level, ahead) > 0 && !dev.aleksey.hordes.breach.BreakClaims.takenByOther(ahead, mob.getId(), now)) {
                    dev.aleksey.hordes.breach.BreakClaims.claim(ahead, mob.getId(), now);
                    mob.getLookControl().setLookAt(Vec3.atCenterOf(ahead));
                    mob.swing(InteractionHand.MAIN_HAND);
                    BlockDamage.hit(level, ahead, (float) (dmg * 4));
                    return;
                }
            }
        }
    }
}

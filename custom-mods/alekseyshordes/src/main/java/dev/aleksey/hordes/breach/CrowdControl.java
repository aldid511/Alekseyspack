package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.mob.BlightedZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Anti-collision for zombies crowding a narrow gap: when a mob is packed in with others and is not at the front
 * (it is farther from the target than at least two of them), it holds back and steps off for a second so the ones
 * at the front can get through, instead of everyone stacking in the opening. A mob standing on another zombie's
 * head is nudged off to the side.
 */
public final class CrowdControl {
    private static final String UNTIL = "ah_yield";
    private static final int CHECK_EVERY = 10, YIELD_TICKS = 25;

    private CrowdControl() {}

    /** True while this mob is holding back; the caller should skip its own movement. */
    public static boolean yielding(Mob mob) {
        return mob.getPersistentData().getLong(UNTIL) > mob.level().getGameTime();
    }

    /** Run every tick from a goal; does its work every {@link #CHECK_EVERY} ticks. */
    public static void tick(Mob mob, BlockPos target) {
        if (mob.tickCount % CHECK_EVERY != 0 || target == null) return;
        Vec3 t = Vec3.atCenterOf(target);
        double mine = mob.position().distanceToSqr(t);
        int packed = 0, closer = 0;
        BlightedZombie below = null;
        for (BlightedZombie o : mob.level().getEntitiesOfClass(BlightedZombie.class, mob.getBoundingBox().inflate(0.9, 1.2, 0.9))) {
            if (o == mob) continue;
            packed++;
            if (o.position().distanceToSqr(t) < mine - 0.2) closer++;
            double dy = mob.getY() - o.getY();
            if (dy > 0.7 && dy < 2.3 && Math.hypot(mob.getX() - o.getX(), mob.getZ() - o.getZ()) < 0.7) below = o;
        }
        if (below != null) {
            // Standing on a zombie's head: slide off sideways.
            Vec3 side = new Vec3(-(t.z - mob.getZ()), 0, t.x - mob.getX()).normalize().scale(mob.getRandom().nextBoolean() ? 0.3 : -0.3);
            mob.setDeltaMovement(side.x, 0.2, side.z);
            mob.hurtMarked = true;
            return;
        }
        if (packed >= 3 && closer >= 2) {
            CompoundTag d = mob.getPersistentData();
            d.putLong(UNTIL, mob.level().getGameTime() + YIELD_TICKS);
            mob.getNavigation().stop();
            Vec3 away = new Vec3(mob.getX() - t.x, 0, mob.getZ() - t.z).normalize().scale(0.18);
            mob.setDeltaMovement(away.x, mob.getDeltaMovement().y, away.z);
            mob.hurtMarked = true;
        }
    }
}

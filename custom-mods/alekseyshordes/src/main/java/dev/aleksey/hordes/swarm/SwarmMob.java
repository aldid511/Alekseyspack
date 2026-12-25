package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.breach.BreachPath;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/**
 * Per-mob swarm state, added to every {@link net.minecraft.world.entity.Mob} by {@code MobMixin}.
 * Not saved: after a load every mob has forgotten the player, and the swarm re-ranks it within half a second.
 */
public interface SwarmMob {
    /** The role the group brain gave this mob. */
    Swarm.Role ah$role();

    /** Ticks between two runs of this mob's own AI (goal and target selectors, sensing). 1 = every tick. */
    int ah$interval();

    /** Game time of the last route search the swarm spent on this mob. */
    long ah$lastMove();

    /** The group's shared breach route while the group is besieging (SIEGE role), else null. */
    @Nullable BreachPath ah$plan();

    /** Game time this mob last saw (or was hit by) its player; 0 = never. */
    long ah$seenAt();

    /** Where this mob last saw its player, or null. */
    @Nullable BlockPos ah$known();

    /** Which pathfinding limit is applied: 0 none, 1 in sight, 2 out of sight. */
    int ah$sight();

    void ah$set(Swarm.Role role, int interval);

    void ah$setLastMove(long time);

    void ah$setPlan(@Nullable BreachPath plan);

    void ah$setSeen(long time, @Nullable BlockPos where);

    void ah$setSight(int sight);

    /** Game time this mob last had its player in sight itself (not told, not heard); 0 = never. */
    long ah$sawAt();

    void ah$setSaw(long time);

    /** While it searches: the spot near the last known place it is checking now, or null while it still walks there. */
    @Nullable BlockPos ah$spot();

    void ah$setSpot(@Nullable BlockPos spot);
}

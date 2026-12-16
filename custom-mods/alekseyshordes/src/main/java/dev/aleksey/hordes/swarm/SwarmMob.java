package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.breach.BreachPath;
import javax.annotation.Nullable;

/**
 * Per-mob swarm state, added to every {@link net.minecraft.world.entity.Mob} by {@code MobMixin}.
 * Not saved: the swarm re-ranks every mob within half a second after a load.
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

    void ah$set(Swarm.Role role, int interval);

    void ah$setLastMove(long time);

    void ah$setPlan(@Nullable BreachPath plan);
}

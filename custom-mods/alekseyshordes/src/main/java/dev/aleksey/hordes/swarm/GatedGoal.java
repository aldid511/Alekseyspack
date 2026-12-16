package dev.aleksey.hordes.swarm;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Wraps an "extra" goal (mining, climbing, mounting, breaching) so only chasers run it.
 * A follower that was running it stops at once.
 */
public final class GatedGoal extends Goal {
    final Goal delegate;
    private final Mob mob;

    GatedGoal(Goal delegate, Mob mob) {
        this.delegate = delegate;
        this.mob = mob;
        setFlags(delegate.getFlags());
    }

    private boolean open() { return Swarm.allowsExtras(mob); }

    @Override public boolean canUse() { return open() && delegate.canUse(); }
    @Override public boolean canContinueToUse() { return open() && delegate.canContinueToUse(); }
    @Override public boolean isInterruptable() { return delegate.isInterruptable(); }
    @Override public void start() { delegate.start(); }
    @Override public void stop() { delegate.stop(); }
    @Override public boolean requiresUpdateEveryTick() { return delegate.requiresUpdateEveryTick(); }
    @Override public void tick() { delegate.tick(); }
    @Override public String toString() { return "Gated[" + delegate + "]"; }
}

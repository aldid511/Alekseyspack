package dev.aleksey.hordes.swarm;

import java.util.function.Predicate;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Wraps a goal so it only runs while the swarm allows it: extra AI (mining, climbing, mounting) only for the
 * front of a hunt, wandering only while a mob is not hunting. A mob that was running it stops at once.
 */
public final class GatedGoal extends Goal {
    final Goal delegate;
    private final Mob mob;
    private final Predicate<Mob> gate;

    GatedGoal(Goal delegate, Mob mob, Predicate<Mob> gate) {
        this.delegate = delegate;
        this.mob = mob;
        this.gate = gate;
        setFlags(delegate.getFlags());
    }

    private boolean open() { return gate.test(mob); }

    @Override public boolean canUse() { return open() && delegate.canUse(); }
    @Override public boolean canContinueToUse() { return open() && delegate.canContinueToUse(); }
    @Override public boolean isInterruptable() { return delegate.isInterruptable(); }
    @Override public void start() { delegate.start(); }
    @Override public void stop() { delegate.stop(); }
    @Override public boolean requiresUpdateEveryTick() { return delegate.requiresUpdateEveryTick(); }
    @Override public void tick() { delegate.tick(); }
    @Override public String toString() { return "Gated[" + delegate + "]"; }
}

package dev.aleksey.hordes.mixin;

import com.llamalad7.mixinextras.injector.WrapWithCondition;
import dev.aleksey.hordes.breach.BreachPath;
import dev.aleksey.hordes.swarm.Swarm;
import dev.aleksey.hordes.swarm.SwarmMob;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.sensing.Sensing;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Swarm throttling: on a mob's off ticks its goal selector, target selector and sensing are skipped.
 * Navigation, movement, look and jump controls still run every tick, so a mob keeps walking the path
 * it already has and moves smoothly; it just decides less often.
 */
@Mixin(Mob.class)
public abstract class MobMixin implements SwarmMob {
    @Shadow public GoalSelector goalSelector;
    @Shadow public GoalSelector targetSelector;

    @Unique private Swarm.Role ah$role = Swarm.Role.FREE;
    @Unique private int ah$interval = 1;
    @Unique private long ah$lastMove;
    @Unique private BreachPath ah$plan;

    @Override public Swarm.Role ah$role() { return ah$role; }
    @Override public int ah$interval() { return ah$interval; }
    @Override public long ah$lastMove() { return ah$lastMove; }
    @Override public BreachPath ah$plan() { return ah$plan; }
    @Override public void ah$set(Swarm.Role role, int interval) { ah$role = role; ah$interval = Math.max(1, interval); }
    @Override public void ah$setLastMove(long time) { ah$lastMove = time; }
    @Override public void ah$setPlan(BreachPath plan) { ah$plan = plan; }

    @Unique private long ah$seenAt;
    @Unique private BlockPos ah$known;
    @Unique private int ah$sight;

    @Override public long ah$seenAt() { return ah$seenAt; }
    @Override public BlockPos ah$known() { return ah$known; }
    @Override public int ah$sight() { return ah$sight; }
    @Override public void ah$setSeen(long time, BlockPos where) { ah$seenAt = time; ah$known = where; }
    @Override public void ah$setSight(int sight) { ah$sight = sight; }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tick()V"))
    private boolean ah$gateTick(GoalSelector selector) {
        return Swarm.shouldThink((Mob) (Object) this, selector == targetSelector);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/goal/GoalSelector;tickRunningGoals(Z)V"))
    private boolean ah$gateRunning(GoalSelector selector, boolean everyTick) {
        return Swarm.shouldThink((Mob) (Object) this, selector == targetSelector);
    }

    @WrapWithCondition(method = "serverAiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ai/sensing/Sensing;tick()V"))
    private boolean ah$gateSensing(Sensing sensing) {
        return Swarm.shouldThink((Mob) (Object) this, false);
    }
}

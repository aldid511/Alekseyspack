package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.melee.Stun;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A stunned mob decides nothing and goes nowhere (melee/Stun). */
@Mixin(Mob.class)
public abstract class StunMixin implements Stun.Stunned {
    @Unique private long ah$stunEnd;
    @Unique private long ah$stunSafe;

    @Override public long ah$stunEnd() { return ah$stunEnd; }
    @Override public long ah$stunSafe() { return ah$stunSafe; }
    @Override public void ah$stun(long end, long safe) { ah$stunEnd = end; ah$stunSafe = safe; }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void ah$stunned(CallbackInfo ci) {
        if (ah$stunEnd == 0) return;
        Mob mob = (Mob) (Object) this;
        if (ah$stunEnd <= mob.level().getGameTime()) {
            ah$stunEnd = 0;
            return;
        }
        mob.setXxa(0);
        mob.setZza(0);
        mob.setJumping(false);
        ci.cancel();
    }
}

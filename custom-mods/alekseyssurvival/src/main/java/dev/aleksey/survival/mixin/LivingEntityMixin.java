package dev.aleksey.survival.mixin;

import dev.aleksey.survival.world.Corpses;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A dead mob whose body lies there already is gone at once: no second one falling over, no puff of smoke. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @Inject(method = "tickDeath", at = @At("HEAD"), cancellable = true)
    private void as$leaveBody(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || !self.getPersistentData().getBoolean(Corpses.LEFT_BODY)) return;
        self.remove(Entity.RemovalReason.KILLED);
        ci.cancel();
    }
}

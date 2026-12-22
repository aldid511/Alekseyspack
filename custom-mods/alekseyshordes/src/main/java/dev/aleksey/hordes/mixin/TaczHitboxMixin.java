package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.HitShape;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Lets TaCZ bullets hit the whole Blighted model. Skipped when TaCZ is not installed. */
@Pseudo
@Mixin(targets = "com.tacz.guns.util.HitboxHelper", remap = false)
public class TaczHitboxMixin {
    @Inject(method = "getFixedBoundingBox", at = @At("RETURN"), cancellable = true, require = 0)
    private static void ah$fitModel(Entity entity, Entity owner, CallbackInfoReturnable<AABB> cir) {
        if (entity instanceof BlightedZombie zombie && zombie.isAlive()) {
            cir.setReturnValue(HitShape.of(zombie, cir.getReturnValue(),
                    owner == null ? null : owner.getEyePosition()));
        }
    }
}

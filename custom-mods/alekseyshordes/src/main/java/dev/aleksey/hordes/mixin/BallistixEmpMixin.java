package dev.aleksey.hordes.mixin;

import net.neoforged.neoforge.energy.IEnergyStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ballistix 1.3.0 takes it for granted that every chest and every item near an EMP holds power, and crashes the world when one doesn't. */
@Pseudo
@Mixin(targets = "ballistix.common.blast.tier3.BlastEMP", remap = false)
public abstract class BallistixEmpMixin {
    @Inject(method = "drainEnergy(Lnet/neoforged/neoforge/energy/IEnergyStorage;)V", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ah$nothingToDrain(IEnergyStorage storage, CallbackInfo ci) {
        if (storage == null) ci.cancel();
    }
}

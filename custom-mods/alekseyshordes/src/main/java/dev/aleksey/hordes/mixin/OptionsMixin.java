package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.client.hotzone.HotZoneFx;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** No white clouds in front of the hot zone's sky. */
@Mixin(Options.class)
public abstract class OptionsMixin {
    @Inject(method = "getCloudsType", at = @At("HEAD"), cancellable = true)
    private void ah$noClouds(CallbackInfoReturnable<CloudStatus> cir) {
        if (HotZoneFx.hidesClouds()) cir.setReturnValue(CloudStatus.OFF);
    }
}

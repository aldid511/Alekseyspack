package dev.aleksey.hordes.mixin;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Turns Triage's effects off while keeping the mod loaded (items, recipes and loot depend on it).
 * Every Triage damage, healing and body tick handler asks {@code Body.tracks} first and leaves an
 * untracked player to vanilla, as it does in creative. Triage has no config switch for this.
 */
@Pseudo
@Mixin(targets = "com.claudemods.triage.body.Body", remap = false)
public class TriageBodyMixin {
    @Inject(method = "tracks", at = @At("HEAD"), cancellable = true)
    private static void ah$vanillaHearts(Player player, CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(false);
    }
}

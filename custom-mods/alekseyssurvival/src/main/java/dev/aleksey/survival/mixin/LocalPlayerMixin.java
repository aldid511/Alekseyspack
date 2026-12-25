package dev.aleksey.survival.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aleksey.survival.client.ClientBody;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla asks this both to start and to keep sprinting, so the server can stop a sprint without touching the keys. */
@Mixin(LocalPlayer.class)
public class LocalPlayerMixin {
    @ModifyReturnValue(method = "hasEnoughFoodToStartSprinting", at = @At("RETURN"))
    private boolean as$tooStressed(boolean enough) {
        return enough && !ClientBody.sprintBlocked();
    }
}

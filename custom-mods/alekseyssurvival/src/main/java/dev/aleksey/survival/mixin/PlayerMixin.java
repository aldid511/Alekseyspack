package dev.aleksey.survival.mixin;

import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.SurvivalConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** A hurt stomach makes you hungry much faster. */
@Mixin(Player.class)
public class PlayerMixin {
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float as$lostStomach(float exhaustion) {
        if (!((Object) this instanceof ServerPlayer p) || !Body.tracks(p) || Body.of(p).trouble(BodyPart.STOMACH) == 0f) return exhaustion;
        return exhaustion * (1f + (SurvivalConfig.LOST_STOMACH_HUNGER.get().floatValue() - 1f) * Body.of(p).trouble(BodyPart.STOMACH));
    }
}

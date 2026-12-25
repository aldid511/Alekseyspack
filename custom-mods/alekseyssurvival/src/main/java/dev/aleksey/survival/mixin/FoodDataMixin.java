package dev.aleksey.survival.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aleksey.survival.body.Body;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Food no longer heals by itself: hearts come back by the body's own rules (body.Hearts). Starving stays vanilla. */
@Mixin(FoodData.class)
public class FoodDataMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean as$noFoodHealing(boolean naturalRegeneration, Player player) {
        return naturalRegeneration && !Body.tracks(player);
    }
}

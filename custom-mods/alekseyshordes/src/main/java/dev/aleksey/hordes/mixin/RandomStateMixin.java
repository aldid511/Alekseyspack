package dev.aleksey.hordes.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import dev.aleksey.hordes.landmark.CityGround;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Level ground for the cities: they depend on the world seed, which the noise settings themselves never see. */
@Mixin(RandomState.class)
public abstract class RandomStateMixin {
    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/levelgen/NoiseGeneratorSettings;noiseRouter()Lnet/minecraft/world/level/levelgen/NoiseRouter;"))
    private NoiseRouter ah$cities(NoiseRouter router, @Local(argsOnly = true) long seed) {
        return CityGround.wire(router, seed);
    }
}

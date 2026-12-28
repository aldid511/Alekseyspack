package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps trees, plants and lakes off the roads and fields of the Atlanta map while land is made. What players plant still grows. */
@Mixin(ConfiguredFeature.class)
public abstract class ConfiguredFeatureMixin {
    @Shadow @Final private Feature<?> feature;

    @Inject(method = "place", at = @At("HEAD"), cancellable = true)
    private void ah$notOnRoads(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (generator instanceof AtlantaGenerator && level instanceof WorldGenRegion && AtlantaGenerator.keepsOut(pos, feature)) cir.setReturnValue(false);
    }
}

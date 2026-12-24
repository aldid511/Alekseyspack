package dev.aleksey.hordes.mixin;

import dev.aleksey.hordes.landmark.CityGround;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No ravines and carved cave mouths through the streets of a city. The big noise caves below it stay. */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class CarverMixin {
    @Inject(method = "applyCarvers", at = @At("HEAD"), cancellable = true)
    private void ah$notInCities(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures,
                                ChunkAccess chunk, GenerationStep.Carving step, CallbackInfo ci) {
        if (level.getLevel().dimension() == net.minecraft.world.level.Level.OVERWORLD && CityGround.covers(level.getSeed(), chunk.getPos())) ci.cancel();
    }
}

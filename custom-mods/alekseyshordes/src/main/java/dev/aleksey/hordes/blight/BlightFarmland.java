package dev.aleksey.hordes.blight;

import dev.aleksey.hordes.crops.MedCrops;
import dev.aleksey.hordes.hotzone.HotZoneConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Blight fertilized farmland. It stays tilled and wet for good. Medicine herbs live on it at any light level: in the
 * dark it grows them itself, in the light it helps them along.
 */
public final class BlightFarmland extends FarmBlock {
    /** About what a herb on wet farmland does by itself, each time the game ticks it. */
    private static final float GROWTH = 1f / 6;

    BlightFarmland(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MOISTURE, MAX_MOISTURE));
    }

    @Override
    public TriState canSustainPlant(BlockState state, BlockGetter level, BlockPos soil, Direction facing, BlockState plant) {
        return plant.getBlock() instanceof MedCrops.MedCrop ? TriState.TRUE : TriState.DEFAULT;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd) {
        BlockPos above = pos.above();
        BlockState plant = level.getBlockState(above);
        if (!(plant.getBlock() instanceof MedCrops.MedCrop crop) || crop.isMaxAge(plant)) return;
        float bonus = HotZoneConfig.FERTILE_BONUS.get() / 100f;
        // a crop only grows by itself from light 9 up: in the dark all of it is ours
        float chance = level.getRawBrightness(above, 0) >= 9 ? GROWTH * bonus : GROWTH * (1 + bonus);
        if (rnd.nextFloat() < chance) level.setBlock(above, crop.getStateForAge(crop.getAge(plant) + 1), 2);
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        entity.causeFallDamage(distance, 1, entity.damageSources().fall());
    }
}

package dev.aleksey.hordes.blight;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;

/** Right-click farmland, or the crop on it, to turn it into blight fertilized farmland. One per block. */
public final class BlightFertilizerItem extends Item {
    BlightFertilizerItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level level = c.getLevel();
        BlockPos pos = c.getClickedPos();
        if (!(level.getBlockState(pos).getBlock() instanceof FarmBlock)) pos = pos.below();
        var block = level.getBlockState(pos).getBlock();
        if (!(block instanceof FarmBlock) || block instanceof BlightFarmland) return InteractionResult.PASS;
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, Blight.FARMLAND.get().defaultBlockState());
            level.playSound(null, pos, SoundEvents.BONE_MEAL_USE, SoundSource.BLOCKS, 1f, 0.7f);
            level.levelEvent(1505, pos.above(), 8);
            c.getItemInHand().consume(1, c.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}

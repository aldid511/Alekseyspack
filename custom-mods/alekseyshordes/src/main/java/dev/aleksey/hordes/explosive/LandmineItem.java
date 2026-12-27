package dev.aleksey.hordes.explosive;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** Right-click on a block places it there; right-click while running, or into the air, drops it where you stand. */
public class LandmineItem extends BlockItem {
    public LandmineItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isSprinting()) return drop(context.getLevel(), player, context.getItemInHand());
        return super.useOn(context);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return new InteractionResultHolder<>(drop(level, player, stack), stack);
    }

    /** At the player's feet, or on the ground just under them (mid-jump, a step down). */
    private InteractionResult drop(Level level, Player player, ItemStack stack) {
        if (!player.mayBuild()) return InteractionResult.FAIL;
        BlockPos pos = player.blockPosition();
        BlockState mine = getBlock().defaultBlockState();
        for (int down = 0; down <= 2; down++, pos = pos.below()) {
            BlockState there = level.getBlockState(pos);
            if (!there.canBeReplaced() || !there.getFluidState().isEmpty() || !level.mayInteract(player, pos)) return InteractionResult.FAIL;
            if (!mine.canSurvive(level, pos)) continue;
            if (!level.isClientSide) {
                level.setBlock(pos, mine, Block.UPDATE_ALL);
                SoundType sound = mine.getSoundType(level, pos, player);
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, 0.8f, 0.8f);
                stack.consume(1, player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.FAIL;
    }
}

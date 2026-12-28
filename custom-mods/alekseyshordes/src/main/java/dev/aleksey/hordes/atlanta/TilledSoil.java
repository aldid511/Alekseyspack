package dev.aleksey.hordes.atlanta;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

/**
 * The dead fields of the Atlanta map: dry farmland that stays tilled for good. Time, dry air and feet do nothing to it.
 * Only somebody working on it does: planted or hoed it becomes ordinary farmland, built over it becomes dirt.
 */
public final class TilledSoil extends FarmBlock {
    TilledSoil(Properties properties) { super(properties); }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return false; }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, float distance) {
        entity.causeFallDamage(distance, 1, entity.damageSources().fall());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (from == Direction.UP && neighbour.getBlock() instanceof BushBlock) return Blocks.FARMLAND.defaultBlockState();
        return super.updateShape(state, from, neighbour, level, pos, neighbourPos);
    }

    @Override
    @Nullable
    public BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility ability, boolean simulate) {
        return ability == ItemAbilities.HOE_TILL ? Blocks.FARMLAND.defaultBlockState() : super.getToolModifiedState(state, context, ability, simulate);
    }
}

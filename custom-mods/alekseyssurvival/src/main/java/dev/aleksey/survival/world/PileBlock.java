package dev.aleksey.survival.world;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A pile of things that were left lying ({@link Piles}). Nothing breaks it: you empty it, or throw it away on its screen. Everyone walks through. */
public final class PileBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    /** What it mostly holds. Models: scripts/gen-piles.py. */
    public enum Look implements StringRepresentable {
        WOOD, METAL, INDUSTRIAL, RUBBLE, WEAPONS, BAG;

        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Look> LOOK = EnumProperty.create("look", Look.class);
    private static final VoxelShape SHAPE = box(1, 0, 1, 15, 6, 15);

    public PileBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(LOOK, Look.BAG).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(BlockStateProperties.WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LOOK, BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.WATERLOGGED); }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PileEntity(pos, state); }
    @Override protected VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override protected FluidState getFluidState(BlockState s) { return s.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(s); }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && !sp.isSpectator() && level.getBlockEntity(pos) instanceof PileEntity pile) Searched.open(sp, pile, pile.title());
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction from, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        if (state.getValue(BlockStateProperties.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        if (from == Direction.DOWN) level.scheduleTick(pos, this, 2);
        return state;
    }

    static boolean stands(BlockGetter level, BlockPos pos) { return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP); }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof PileEntity pile)) return;
        if (!stands(level, pos)) level.removeBlock(pos, false); // what is in it falls down and piles up there
        else pile.check(level);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof PileEntity pile) pile.spill();
        super.onRemove(state, level, pos, now, moved);
    }
}

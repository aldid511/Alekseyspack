package dev.aleksey.hordes.loot;

import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A container two blocks long. The left half (as you stand in front of it) holds the block entity. */
public class LongContainerBlock extends ContainerBlock {
    public enum Part implements StringRepresentable {
        LEFT, RIGHT;

        @Override
        public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private final Map<Direction, VoxelShape> rightShapes;

    public LongContainerBlock(ContainerType type) {
        super(type, shapes(type, type.left, 16));
        rightShapes = shapes(type, 0, type.right - 16);
        registerDefaultState(defaultBlockState().setValue(PART, Part.LEFT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LOOTED, PART); }

    /** Where the right half of a container with this facing goes, seen from the left half. */
    public static Direction toRight(Direction facing) { return facing.getCounterClockWise(); }

    private static BlockPos other(BlockState state, BlockPos pos) {
        Direction right = toRight(state.getValue(FACING));
        return pos.relative(state.getValue(PART) == Part.LEFT ? right : right.getOpposite());
    }

    private boolean isOtherHalf(BlockState state, BlockState other) {
        return other.is(this) && other.getValue(FACING) == state.getValue(FACING) && other.getValue(PART) != state.getValue(PART);
    }

    @Override
    protected BlockPos main(BlockState state, BlockPos pos) { return state.getValue(PART) == Part.LEFT ? pos : other(state, pos); }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return state.getValue(PART) == Part.LEFT ? super.newBlockEntity(pos, state) : null; }

    @Override
    public void setLooted(Level level, BlockPos pos, BlockState state, boolean looted) {
        super.setLooted(level, pos, state, looted);
        BlockPos at = other(state, pos);
        BlockState there = level.getBlockState(at);
        if (isOtherHalf(state, there)) super.setLooted(level, at, there, looted);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return state.getValue(PART) == Part.LEFT && super.isRandomlyTicking(state); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(PART) == Part.LEFT ? super.getShape(state, level, pos, ctx) : rightShapes.get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = super.getStateForPlacement(ctx);
        return state != null && ctx.getLevel().getBlockState(other(state, ctx.getClickedPos())).canBeReplaced(ctx) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(other(state, pos), state.setValue(PART, Part.RIGHT), Block.UPDATE_ALL);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        super.onRemove(state, level, pos, newState, moved);
        if (state.is(newState.getBlock())) return;
        BlockPos at = other(state, pos);
        if (isOtherHalf(state, level.getBlockState(at))) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }
}

package dev.aleksey.hordes.scenery;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Army tent canvas: a thin sheet, not a full block of wool. A wall stands against the side it faces, a slope rises
 * towards the side it faces, a top lies along the top of its block. Breaking it gives nothing.
 * Models and textures: scripts/gen-canvas.py.
 */
public final class CanvasBlock extends HorizontalDirectionalBlock {
    public enum Kind { WALL, SLOPE, TOP }

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysHordes.MODID);

    static {
        for (String colour : new String[]{"", "white_"}) {
            for (Kind kind : Kind.values()) {
                BLOCKS.register(colour + "canvas_" + kind.name().toLowerCase(java.util.Locale.ROOT), () -> new CanvasBlock(kind,
                        Properties.of().mapColor(MapColor.COLOR_GREEN).strength(0.8F).sound(SoundType.WOOL).noOcclusion().ignitedByLava()));
            }
        }
    }

    private final Kind kind;

    private CanvasBlock(Kind kind, Properties props) {
        super(props);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return simpleCodec(p -> new CanvasBlock(kind, p));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        return switch (kind) {
            case WALL -> slab(facing, 14, 0, 16);
            case TOP -> Block.box(0, 14, 0, 16, 16, 16);
            case SLOPE -> Shapes.or(slab(facing.getOpposite(), 8, 0, 8), slab(facing, 8, 8, 16));
        };
    }

    /** The part of the block from {@code in} pixels towards {@code side} to that face, between two heights. */
    private static VoxelShape slab(Direction side, int in, int low, int high) {
        int out = 16 - in;
        return switch (side) {
            case NORTH -> Block.box(0, low, 0, 16, high, out);
            case SOUTH -> Block.box(0, low, in, 16, high, 16);
            case WEST -> Block.box(0, low, 0, out, high, 16);
            default -> Block.box(in, low, 0, 16, high, 16);
        };
    }
}

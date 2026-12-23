package dev.aleksey.hordes.loot;

import java.util.EnumMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A themed loot container one block long. FACING is the side its front looks at. */
public class ContainerBlock extends LootBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public final ContainerType type;
    private final Map<Direction, VoxelShape> shapes;

    public ContainerBlock(ContainerType type) {
        this(type, shapes(type, type.left, type.right));
    }

    protected ContainerBlock(ContainerType type, Map<Direction, VoxelShape> shapes) {
        super(Properties.of().strength(type.hardness, 6f).sound(type.sound).noOcclusion().noLootTable());
        this.type = type;
        this.shapes = shapes;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LOOTED, false));
    }

    /** The outline for each facing; left and right count from the left as you stand in front of it. */
    protected static Map<Direction, VoxelShape> shapes(ContainerType t, int left, int right) {
        Map<Direction, VoxelShape> m = new EnumMap<>(Direction.class);
        m.put(Direction.NORTH, Block.box(16 - right, 0, t.front, 16 - left, t.height, t.back));
        m.put(Direction.SOUTH, Block.box(left, 0, 16 - t.back, right, t.height, 16 - t.front));
        m.put(Direction.EAST, Block.box(16 - t.back, 0, 16 - right, 16 - t.front, t.height, 16 - left));
        m.put(Direction.WEST, Block.box(t.front, 0, left, t.back, t.height, right));
        return m;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, LOOTED); }

    @Override
    public String table(BlockState state) { return type.id(); }

    @Override
    public int rows() { return type.rows; }

    @Override
    public int lockTicks() { return type.lockTicks(); }

    @Override
    public int minDanger() { return type.minDanger(); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shapes.get(state.getValue(FACING)); }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    /** An airdrop smokes until somebody has searched it, so it can be found from far away. */
    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> be) {
        if (!level.isClientSide || type != ContainerType.AIRDROP_CRATE || state.getValue(LOOTED)) return null;
        return (l, pos, s, e) -> {
            RandomSource r = l.random;
            if (r.nextInt(3) == 0) l.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, pos.getX() + 0.3 + r.nextDouble() * 0.4,
                    pos.getY() + 1.1, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.09, 0);
        };
    }
}

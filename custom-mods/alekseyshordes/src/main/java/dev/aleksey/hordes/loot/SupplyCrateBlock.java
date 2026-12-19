package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Mod-controlled supply crate. KIND is the building's preferred category; contents roll on first open. */
public class SupplyCrateBlock extends Block implements EntityBlock {
    public static final EnumProperty<CrateKind> KIND = EnumProperty.create("kind", CrateKind.class);

    public SupplyCrateBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(KIND, CrateKind.UTILITY));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupplyCrateBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity be) {
            sp.openMenu(be); // rolls the loot on first open (see SupplyCrateBlockEntity.createMenu)
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof Container c) {
            Containers.dropContents(level, pos, c);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    public static BlockState withKind(CrateKind kind) {
        return ModRegistry.SUPPLY_CRATE.get().defaultBlockState().setValue(KIND, kind);
    }

    public static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.WOOD);
    }
}

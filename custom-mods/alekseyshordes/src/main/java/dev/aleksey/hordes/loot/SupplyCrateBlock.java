package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.ModRegistry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** The plain supply crate in four kinds. Quest rewards hand it out, so players can place it themselves. */
public class SupplyCrateBlock extends LootBlock {
    public static final EnumProperty<CrateKind> KIND = EnumProperty.create("kind", CrateKind.class);

    public SupplyCrateBlock(BlockBehaviour.Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(KIND, CrateKind.UTILITY).setValue(LOOTED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(KIND, LOOTED); }

    @Override
    public String table(BlockState state) { return "supply_crate_" + state.getValue(KIND).getSerializedName(); }

    @Override
    public int rows() { return 3; }

    public static BlockState withKind(CrateKind kind) {
        return ModRegistry.SUPPLY_CRATE.get().defaultBlockState().setValue(KIND, kind);
    }

    public static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().strength(3.0f).sound(SoundType.WOOD).noOcclusion();
    }
}

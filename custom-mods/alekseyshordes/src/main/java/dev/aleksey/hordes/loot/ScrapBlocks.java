package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Metal in ruins: the same look, shape and states as the vanilla block, but broken it gives a few nuggets, so
 * stripping a building never beats looting it. Ruins are built with these (tools/minecraft-builder/packs/horde/scrap.py);
 * anything a player crafts stays vanilla. Models, drops and tags: scripts/gen-scrap-blocks.py.
 */
public final class ScrapBlocks {
    private ScrapBlocks() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysHordes.MODID);

    private static Properties like(Block vanilla) { return Properties.ofFullCopy(vanilla); }

    public static final DeferredBlock<Block> IRON_BLOCK = BLOCKS.register("rusted_iron_block",
            () -> new Block(like(Blocks.IRON_BLOCK)));
    public static final DeferredBlock<Block> IRON_BARS = BLOCKS.register("rusted_iron_bars",
            () -> new IronBarsBlock(like(Blocks.IRON_BARS)) {});
    /** Like iron: only redstone opens the door and the trapdoor. */
    public static final DeferredBlock<Block> IRON_DOOR = BLOCKS.register("rusted_iron_door",
            () -> new DoorBlock(BlockSetType.IRON, like(Blocks.IRON_DOOR)) {});
    public static final DeferredBlock<Block> IRON_TRAPDOOR = BLOCKS.register("rusted_iron_trapdoor",
            () -> new TrapDoorBlock(BlockSetType.IRON, like(Blocks.IRON_TRAPDOOR)) {});
    public static final DeferredBlock<Block> CHAIN = BLOCKS.register("rusted_chain",
            () -> new ChainBlock(like(Blocks.CHAIN)) {});
    public static final DeferredBlock<Block> CAULDRON = BLOCKS.register("rusted_cauldron",
            () -> new Cauldron(like(Blocks.CAULDRON)));
    public static final DeferredBlock<Block> HOPPER = BLOCKS.register("rusted_hopper",
            () -> new Hopper(like(Blocks.HOPPER)));
    public static final DeferredBlock<Block> ANVIL = BLOCKS.register("rusted_anvil",
            () -> new Anvil(like(Blocks.ANVIL)));
    public static final DeferredBlock<Block> DAMAGED_ANVIL = BLOCKS.register("rusted_damaged_anvil",
            () -> new Anvil(like(Blocks.DAMAGED_ANVIL)));
    public static final DeferredBlock<Block> COAL_BLOCK = BLOCKS.register("spent_coal_block",
            () -> new Block(like(Blocks.COAL_BLOCK)));
    public static final DeferredBlock<Block> GOLD_BLOCK = BLOCKS.register("tarnished_gold_block",
            () -> new Block(like(Blocks.GOLD_BLOCK)));
    public static final DeferredBlock<Block> RAW_GOLD_BLOCK = BLOCKS.register("tarnished_raw_gold_block",
            () -> new Block(like(Blocks.RAW_GOLD_BLOCK)));

    public static final DeferredBlock<Block> LAMP = BLOCKS.register("dead_redstone_lamp",
            () -> new Lamp(like(Blocks.REDSTONE_LAMP).lightLevel(s -> s.getValue(Lamp.LIT) ? 15 : 0)));
    /** The wire strewn about as litter: it lies where it was put and gives no dust. */
    public static final DeferredBlock<Block> WIRE = BLOCKS.register("dead_wire",
            () -> new Wire(like(Blocks.REDSTONE_WIRE)));

    static final class Lamp extends Block {
        static final BooleanProperty LIT = BlockStateProperties.LIT;

        Lamp(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(LIT, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LIT); }
    }

    static final class Wire extends Block {
        static final EnumProperty<RedstoneSide> NORTH = BlockStateProperties.NORTH_REDSTONE;
        static final EnumProperty<RedstoneSide> EAST = BlockStateProperties.EAST_REDSTONE;
        static final EnumProperty<RedstoneSide> SOUTH = BlockStateProperties.SOUTH_REDSTONE;
        static final EnumProperty<RedstoneSide> WEST = BlockStateProperties.WEST_REDSTONE;

        Wire(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(NORTH, RedstoneSide.NONE).setValue(EAST, RedstoneSide.NONE)
                    .setValue(SOUTH, RedstoneSide.NONE).setValue(WEST, RedstoneSide.NONE));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(NORTH, EAST, SOUTH, WEST);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Block.box(0, 0, 0, 16, 1, 16);
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            BlockState out = state;
            for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(side(rotation.rotate(d)), state.getValue(side(d)));
            return out;
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            BlockState out = state;
            for (Direction d : Direction.Plane.HORIZONTAL) out = out.setValue(side(mirror.mirror(d)), state.getValue(side(d)));
            return out;
        }

        private static EnumProperty<RedstoneSide> side(Direction d) {
            return switch (d) { case NORTH -> NORTH; case EAST -> EAST; case SOUTH -> SOUTH; default -> WEST; };
        }
    }

    /** A cauldron with water in it or not. Just scenery: a vanilla one would turn back into seven ingots. */
    static final class Cauldron extends Block {
        static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 3);

        Cauldron(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(LEVEL, 0));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(LEVEL); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Blocks.CAULDRON.defaultBlockState().getShape(level, pos);
        }
    }

    static final class Hopper extends Block {
        static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;

        Hopper(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, state.getValue(FACING)).getShape(level, pos);
        }

        @Override
        protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
        }

        @Override
        protected BlockState mirror(BlockState state, Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(FACING)));
        }
    }

    static final class Anvil extends HorizontalDirectionalBlock {
        Anvil(Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        }

        @Override
        protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(Anvil::new); }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getClockWise());
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, state.getValue(FACING)).getShape(level, pos);
        }
    }
}

package dev.aleksey.hordes.loot;

import com.mojang.serialization.Codec;
import dev.aleksey.hordes.mob.WorldSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * A small find in the wild, between the buildings: somebody's last camp, a dropped military load, a picnic nobody finished.
 * Only on natural ground, so never on a roof or a street. How often: worldgen/placed_feature/cache.json.
 */
public class CacheFeature extends Feature<NoneFeatureConfiguration> {
    public CacheFeature(Codec<NoneFeatureConfiguration> codec) { super(codec); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource rnd = ctx.random();
        BlockPos at = ctx.origin();
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(rnd);
        int roll = rnd.nextInt(100);
        if (roll < 40) { // last camp
            if (!container(level, at, ContainerType.DUFFEL_BAG, facing)) return false;
            set(level, at.relative(facing, 2), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
            set(level, at.relative(facing).relative(facing.getClockWise()), Blocks.SKELETON_SKULL.defaultBlockState().setValue(SkullBlock.ROTATION, rnd.nextInt(16)));
        } else if (roll < 60) { // picnic
            if (!container(level, at, ContainerType.COOLER, facing)) return false;
            container(level, at.relative(facing.getClockWise(), 2), ContainerType.TRASH_PILE, facing);
        } else if (roll < 80) { // dropped military load
            if (!container(level, at, ContainerType.MILITARY_CRATE, facing)) return false;
            container(level, at.relative(facing.getClockWise()), ContainerType.AMMO_BOX, facing);
        } else if (roll < 90) { // first aid post
            if (!container(level, at, ContainerType.MEDICAL_CHEST, facing)) return false;
            set(level, at.relative(facing.getClockWise()), Blocks.WHITE_WOOL.defaultBlockState());
            set(level, at.relative(facing.getClockWise(), 2), Blocks.WHITE_CARPET.defaultBlockState());
        } else { // lost cargo
            if (!container(level, at, ContainerType.PARTS_CRATE, facing)) return false;
            set(level, at.relative(facing.getClockWise()), Blocks.BARREL.defaultBlockState());
        }
        return true;
    }

    private static boolean container(WorldGenLevel level, BlockPos at, ContainerType type, Direction facing) {
        BlockState state = LootRegistry.BLOCKS.get(type).get().defaultBlockState().setValue(ContainerBlock.FACING, facing);
        BlockPos left = ground(level, at);
        if (left == null) return false;
        if (type.isLong) {
            BlockPos right = left.relative(LongContainerBlock.toRight(facing));
            BlockPos ground = ground(level, right);
            if (ground == null || ground.getY() != left.getY()) return false;
            level.setBlock(right, state.setValue(LongContainerBlock.PART, LongContainerBlock.Part.RIGHT), Block.UPDATE_CLIENTS);
        }
        level.setBlock(left, state, Block.UPDATE_CLIENTS);
        return true;
    }

    private static void set(WorldGenLevel level, BlockPos at, BlockState state) {
        BlockPos p = ground(level, at);
        if (p != null) level.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    /** The free block on natural ground in this column, looking a little up and down, or null. */
    private static BlockPos ground(WorldGenLevel level, BlockPos at) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, at.getX(), at.getZ());
        for (int y = top + 1; y >= top - 2; y--) {
            BlockPos p = new BlockPos(at.getX(), y, at.getZ());
            BlockState here = level.getBlockState(p);
            if (here.canBeReplaced() && here.getFluidState().isEmpty() && level.getBlockState(p.above()).getFluidState().isEmpty()
                    && level.getBlockState(p.below()).is(WorldSpawner.GROUND)) return p;
        }
        return null;
    }
}

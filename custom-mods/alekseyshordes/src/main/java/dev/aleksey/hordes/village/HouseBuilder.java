package dev.aleksey.hordes.village;

import dev.aleksey.hordes.loot.CrateKind;
import dev.aleksey.hordes.loot.SupplyCrateBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Builds one 7x7 cobblestone or wood house on flat ground. The 9x9 area around it is levelled: low columns get a
 * cobblestone foundation, high columns and trees are cut down to floor height. Houses whose ground differs by more
 * than 2 blocks, or that sit on water, are skipped.
 */
public final class HouseBuilder {
    private HouseBuilder() {}

    /** @return true when a house was placed. (cx, cz) is the centre; the floor sits at the surface height there. */
    public static boolean build(WorldGenLevel level, int cx, int cz, CrateKind kind, RandomSource rnd) {
        int floorY = surface(level, cx, cz);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z);
                if (Math.abs(h - floorY) > 2) return false;
                if (!level.getBlockState(new BlockPos(x, h - 1, z)).getFluidState().isEmpty()) return false;
            }
        }

        boolean wood = rnd.nextBoolean();
        BlockState wall = (wood ? Blocks.OAK_PLANKS : Blocks.COBBLESTONE).defaultBlockState();
        BlockState corner = (wood ? Blocks.OAK_LOG : Blocks.STONE_BRICKS).defaultBlockState();
        BlockState floor = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Level the 9x9 margin: foundation under low ground, cut everything (ground, trees) from floor height up.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z);
                for (int y = h; y < floorY; y++) set(level, x, y, z, Blocks.COBBLESTONE.defaultBlockState());
                for (int y = floorY; y <= floorY + 8; y++) set(level, x, y, z, air);
            }
        }

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, cx + dx, floorY, cz + dz, floor);
                set(level, cx + dx, floorY + 4, cz + dz, floor); // roof
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;
                boolean isCorner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                for (int y = floorY + 1; y <= floorY + 3; y++) {
                    set(level, cx + dx, y, cz + dz, isCorner ? corner : wall);
                }
            }
        }

        // Door on the south wall, windows on the other three sides, one torch inside.
        set(level, cx, floorY + 1, cz + 3, air);
        set(level, cx, floorY + 2, cz + 3, air);
        BlockState pane = Blocks.GLASS_PANE.defaultBlockState();
        set(level, cx + 3, floorY + 2, cz, pane);
        set(level, cx - 3, floorY + 2, cz, pane);
        set(level, cx, floorY + 2, cz - 3, pane);
        set(level, cx - 2, floorY + 1, cz - 2, Blocks.TORCH.defaultBlockState());

        // One to three supply crates on the interior floor, kept clear of the door and torch.
        List<int[]> spots = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == -2 && dz == -2) continue;
                spots.add(new int[] {dx, dz});
            }
        }
        int crates = 1 + rnd.nextInt(3);
        BlockState crate = SupplyCrateBlock.withKind(kind);
        for (int i = 0; i < crates && !spots.isEmpty(); i++) {
            int[] s = spots.remove(rnd.nextInt(spots.size()));
            set(level, cx + s[0], floorY + 1, cz + s[1], crate);
        }
        return true;
    }

    /** Heightmap value: the first air block above the terrain, ignoring trees, so the floor sits on bare ground. */
    private static int surface(WorldGenLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
    }

    private static void set(WorldGenLevel level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }
}

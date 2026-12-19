package dev.aleksey.hordes.village;

import dev.aleksey.hordes.loot.CrateKind;
import dev.aleksey.hordes.loot.SupplyCrateBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Builds one 7x7 house on flat ground. The 9x9 area around it is levelled: low columns get a cobblestone foundation,
 * high columns and trees are cut down to floor height. Houses whose ground differs by more than 2 blocks, or that sit
 * on water, are skipped. Each crate kind gets its own look: furniture, roof accent and window style.
 */
public final class HouseBuilder {
    private HouseBuilder() {}

    /** Per-kind look: two interior pieces, the corner block, the window block and the roof's middle row. */
    private record Style(BlockState a, BlockState b, BlockState corner, BlockState window, BlockState roofMid) {}

    /**
     * @param worldgen true during chunk generation (uses the worldgen heightmap); false for live placement (scans down
     *                 past logs and leaves so trees do not raise the floor).
     * @return the floor height when a house was placed, or {@link #FAILED}. (cx, cz) is the centre.
     */
    public static final int FAILED = Integer.MIN_VALUE;

    public static int build(LevelAccessor level, int cx, int cz, CrateKind kind, RandomSource rnd, boolean worldgen) {
        int floorY = surface(level, cx, cz, worldgen);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z, worldgen);
                if (Math.abs(h - floorY) > 2) return FAILED;
                if (!level.getFluidState(new BlockPos(x, h, z)).isEmpty()) return FAILED;
                if (!level.getFluidState(new BlockPos(x, h - 1, z)).isEmpty()) return FAILED;
            }
        }

        boolean wood = rnd.nextBoolean();
        Style st = style(kind, wood);
        BlockState wall = (wood ? Blocks.OAK_PLANKS : Blocks.COBBLESTONE).defaultBlockState();
        BlockState floor = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Level the 9x9 margin: foundation under low ground, cut everything (ground, trees) from floor height up.
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z, worldgen);
                for (int y = h; y < floorY; y++) set(level, x, y, z, Blocks.COBBLESTONE.defaultBlockState());
                for (int y = floorY; y <= floorY + 8; y++) set(level, x, y, z, air);
            }
        }

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, cx + dx, floorY, cz + dz, floor);
                set(level, cx + dx, floorY + 4, cz + dz, dz == 0 ? st.roofMid() : floor); // roof
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;
                boolean isCorner = Math.abs(dx) == 3 && Math.abs(dz) == 3;
                for (int y = floorY + 1; y <= floorY + 3; y++) {
                    set(level, cx + dx, y, cz + dz, isCorner ? st.corner() : wall);
                }
            }
        }

        // Door on the south wall, windows on the other three sides, one torch inside.
        set(level, cx, floorY + 1, cz + 3, air);
        set(level, cx, floorY + 2, cz + 3, air);
        set(level, cx + 3, floorY + 2, cz, st.window());
        set(level, cx - 3, floorY + 2, cz, st.window());
        set(level, cx, floorY + 2, cz - 3, st.window());
        set(level, cx - 2, floorY + 1, cz - 2, Blocks.TORCH.defaultBlockState());

        // Furniture takes two interior spots; crates go on the rest, never on the furniture or the torch.
        set(level, cx + 2, floorY + 1, cz + 2, st.a());
        set(level, cx + 2, floorY + 1, cz - 1, st.b());
        List<int[]> spots = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if ((dx == -2 && dz == -2) || (dx == 2 && dz == 2) || (dx == 2 && dz == -1)) continue;
                spots.add(new int[] {dx, dz});
            }
        }
        int crates = 1 + rnd.nextInt(3);
        BlockState crate = SupplyCrateBlock.withKind(kind);
        for (int i = 0; i < crates && !spots.isEmpty(); i++) {
            int[] s = spots.remove(rnd.nextInt(spots.size()));
            set(level, cx + s[0], floorY + 1, cz + s[1], crate);
        }
        return floorY;
    }

    /** Opens a two-block doorway between the shared walls of a complex, at the given x columns and z. */
    public static void doorway(LevelAccessor level, int xWest, int xEast, int z, int floorY) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int y = floorY + 1; y <= floorY + 2; y++) {
            set(level, xWest, y, z, air);
            set(level, xEast, y, z, air);
        }
    }

    private static Style style(CrateKind kind, boolean wood) {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState bricks = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState glass = Blocks.GLASS_PANE.defaultBlockState();
        return switch (kind) {
            case MEDICAL -> new Style(Blocks.CAULDRON.defaultBlockState(), Blocks.BARREL.defaultBlockState(),
                    wood ? log : bricks, glass, Blocks.WHITE_WOOL.defaultBlockState());
            case WEAPONS -> new Style(Blocks.ANVIL.defaultBlockState(), Blocks.BARREL.defaultBlockState(),
                    Blocks.IRON_BLOCK.defaultBlockState(), Blocks.IRON_BARS.defaultBlockState(), planks);
            case FOOD -> new Style(Blocks.HAY_BLOCK.defaultBlockState(), Blocks.COMPOSTER.defaultBlockState(),
                    wood ? log : bricks, glass, planks);
            case UTILITY -> new Style(Blocks.CRAFTING_TABLE.defaultBlockState(), Blocks.FURNACE.defaultBlockState(),
                    wood ? log : bricks, glass, planks);
        };
    }

    /**
     * Ground height. Worldgen uses the noise heightmap (trees not counted). Live placement scans down from the live
     * surface past logs and leaves, so a tree never counts as ground.
     */
    private static int surface(LevelAccessor level, int x, int z, boolean worldgen) {
        if (worldgen) return level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
        for (int y = top - 1; y > top - 40; y--) {
            BlockPos p = new BlockPos(x, y, z);
            var state = level.getBlockState(p);
            if (state.isAir() || state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) continue;
            return y + 1;
        }
        return top;
    }

    private static void set(LevelAccessor level, int x, int y, int z, BlockState state) {
        level.setBlock(new BlockPos(x, y, z), state, 2);
    }
}

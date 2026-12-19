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
import net.minecraft.world.level.block.LeavesBlock;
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

    public static int build(LevelAccessor level, int cx, int cz, CrateKind kind, Building type, RandomSource rnd,
                            boolean worldgen, boolean yard) {
        int m = yard ? 6 : 4; // lot half-size: 13x13 with a fenced yard, else 9x9
        int floorY = surface(level, cx, cz, worldgen);
        for (int dx = -m; dx <= m; dx++) {
            for (int dz = -m; dz <= m; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z, worldgen);
                if (Math.abs(h - floorY) > 2) return FAILED;
                if (!level.getFluidState(new BlockPos(x, h, z)).isEmpty()) return FAILED;
                if (!level.getFluidState(new BlockPos(x, h - 1, z)).isEmpty()) return FAILED;
            }
        }

        boolean wood = rnd.nextBoolean();
        Style st = style(kind, wood);
        BlockState wall = type == Building.CLINIC ? Blocks.WHITE_WOOL.defaultBlockState()
                : type == Building.ARMORY ? Blocks.IRON_BLOCK.defaultBlockState()
                : (wood ? Blocks.OAK_PLANKS : Blocks.COBBLESTONE).defaultBlockState();
        BlockState floor = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        // Level the 9x9 margin: foundation under low ground, cut everything (ground, trees) from floor height up.
        for (int dx = -m; dx <= m; dx++) {
            for (int dz = -m; dz <= m; dz++) {
                int x = cx + dx, z = cz + dz;
                int h = surface(level, x, z, worldgen);
                for (int y = h; y < floorY; y++) set(level, x, y, z, Blocks.COBBLESTONE.defaultBlockState());
                for (int y = floorY; y <= floorY + 8; y++) set(level, x, y, z, air);
            }
        }

        if (yard) yard(level, cx, cz, floorY, rnd);

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                set(level, cx + dx, floorY, cz + dz, floor);
                set(level, cx + dx, floorY + 4, cz + dz, dz == 0 ? st.roofMid() : floor); // roof
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                if (!edge) continue;
                if (type == Building.GAS_STATION && dz == 3) continue; // open front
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
        if (type == Building.GAS_STATION) { // fuel pump islands on the open front
            for (int y = floorY + 1; y <= floorY + 2; y++) {
                set(level, cx - 2, y, cz + 3, Blocks.SMOOTH_STONE.defaultBlockState());
                set(level, cx + 2, y, cz + 3, Blocks.SMOOTH_STONE.defaultBlockState());
            }
        }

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

    /**
     * Joins a complex: the two houses' shared walls at xWest and xEast get a two-block doorway, and the one-block gap
     * column between them (xGap) gets floor and roof so the breezeway is covered.
     */
    public static void connect(LevelAccessor level, int xWest, int xGap, int xEast, int cz, int floorY) {
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        for (int y = floorY + 1; y <= floorY + 2; y++) {
            set(level, xWest, y, cz, air);
            set(level, xEast, y, cz, air);
        }
        for (int dz = -3; dz <= 3; dz++) {
            set(level, xGap, floorY, cz + dz, planks);
            set(level, xGap, floorY + 4, cz + dz, planks);
        }
    }

    /**
     * Fenced yard for a 13x13 lot: fence ring at +-6, gate on the south side, and two small oak trees in the back
     * corners. The yard is the ring between the house walls (+-3) and the fence.
     */
    private static void yard(LevelAccessor level, int cx, int cz, int floorY, RandomSource rnd) {
        BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
        for (int d = -6; d <= 6; d++) {
            set(level, cx + d, floorY, cz - 6, fence);
            set(level, cx + d, floorY, cz + 6, fence);
            set(level, cx - 6, floorY, cz + d, fence);
            set(level, cx + 6, floorY, cz + d, fence);
        }
        set(level, cx, floorY, cz + 6, Blocks.AIR.defaultBlockState()); // gate
        tree(level, cx - 5, cz - 5, floorY, cx, cz);
        if (rnd.nextBoolean()) tree(level, cx + 5, cz - 5, floorY, cx, cz);
    }

    /** Small oak: four-block trunk and a leaf crown kept inside the yard ring (never on the fence). */
    private static void tree(LevelAccessor level, int tx, int tz, int floorY, int cx, int cz) {
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int y = floorY; y <= floorY + 3; y++) set(level, tx, y, tz, log);
        for (int y = floorY + 3; y <= floorY + 4; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (y == floorY + 3 && dx == 0 && dz == 0) continue; // trunk
                    int x = tx + dx, z = tz + dz;
                    if (Math.abs(x - cx) >= 6 || Math.abs(z - cz) >= 6) continue; // keep off the fence
                    set(level, x, y, z, leaves);
                }
            }
        }
        set(level, tx, floorY + 5, tz, leaves);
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
<<<<<<< HEAD
    public static int surface(LevelAccessor level, int x, int z, boolean worldgen) {
=======
    private static int surface(LevelAccessor level, int x, int z, boolean worldgen) {
>>>>>>> origin/main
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

package dev.aleksey.hordes.den;

import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.mob.ArenaBounds;
import dev.aleksey.hordes.mob.GravewardenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * /hordeden arena: a small stand-in for the skyscraper's boss floor, for testing the Gravewarden
 * before the real tower is done. Three floors in a 32x32 footprint around you: you stand on the
 * bottom floor (5 headroom), the boss floor above it (9 tall, reinforced deepslate shell, stone
 * brick pillars, 2-thick concrete walls, 8 cement pallet stacks) and a floor above that.
 * 3-wide stairs link them. Four sleeping tower zombies wait on the outer floors.
 */
public final class BossArenaMock {
    private static final int SIZE = 32, BELOW_H = 6, BOSS_H = 9, ABOVE_H = 6;

    private BossArenaMock() {}

    public static GravewardenEntity build(ServerLevel level, BlockPos standing) {
        int x0 = standing.getX() - 6, z0 = standing.getZ() - 16;
        int x1 = x0 + SIZE - 1, z1 = z0 + SIZE - 1;
        int below = standing.getY() - 1, floor = below + BELOW_H, above = floor + BOSS_H, roof = above + ABOVE_H;

        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState slab = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState wall = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState shell = Blocks.REINFORCED_DEEPSLATE.defaultBlockState();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
            for (int y = below; y <= roof; y++) {
                BlockState s;
                if (y == below || y == above || y == roof) s = slab;
                else if (y == floor) s = edge ? shell : slab;
                else if (edge) s = y > floor && y < above ? shell : wall;
                else s = air;
                set(level, x, y, z, s);
            }
        }
        // The boss floor's slab and ceiling edges are shell too, so nothing breaks out sideways.
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (x == x0 || x == x1 || z == z0 || z == z1) set(level, x, above, z, shell);
        }

        // Stairs: bottom floor -> boss floor along the north edge, boss floor -> top floor along the south edge.
        stairs(level, x0 + 3, z0 + 2, below + 1, BELOW_H);
        stairs(level, x0 + 3, z1 - 4, floor + 1, BOSS_H);

        // Cover: four 3x3 stone brick pillars and two 2-thick concrete walls, 3 high.
        BlockState pillar = Blocks.STONE_BRICKS.defaultBlockState();
        int[][] pillars = {{x0 + 9, z0 + 9}, {x0 + 20, z0 + 9}, {x0 + 9, z0 + 20}, {x0 + 20, z0 + 20}};
        for (int[] p : pillars) for (int dx = 0; dx < 3; dx++) for (int dz = 0; dz < 3; dz++) for (int y = floor + 1; y < above; y++) {
            set(level, p[0] + dx, y, p[1] + dz, pillar);
        }
        for (int i = 0; i < 7; i++) for (int t = 0; t < 2; t++) for (int y = floor + 1; y <= floor + 3; y++) {
            set(level, x0 + 13 + i, y, z0 + 13 + t, wall);
            set(level, x0 + 5 + t, y, z0 + 13 + i, wall);
        }

        // Pallet stacks: 2x2 spruce slab base, two layers of light gray concrete powder.
        int[][] pallets = {{4, 9}, {14, 5}, {25, 6}, {25, 15}, {14, 24}, {25, 25}, {4, 21}, {16, 18}};
        BlockState spruce = Blocks.SPRUCE_SLAB.defaultBlockState();
        BlockState powder = Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState();
        for (int[] p : pallets) for (int dx = 0; dx < 2; dx++) for (int dz = 0; dz < 2; dz++) {
            set(level, x0 + p[0] + dx, floor + 1, z0 + p[1] + dz, spruce);
            set(level, x0 + p[0] + dx, floor + 2, z0 + p[1] + dz, powder);
            set(level, x0 + p[0] + dx, floor + 3, z0 + p[1] + dz, powder);
        }

        // Iron bar vents between the floors.
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        for (int[] v : new int[][] {{x0 + 27, z0 + 14}, {x0 + 15, z0 + 27}}) {
            set(level, v[0], floor, v[1], bars);
            set(level, v[0], above, v[1], bars);
        }

        // Sleeping tower zombies, two on each outer floor.
        sleeper(level, x0 + 20, below + 1, z0 + 20);
        sleeper(level, x0 + 26, below + 1, z0 + 8);
        sleeper(level, x0 + 20, above + 1, z0 + 10);
        sleeper(level, x0 + 26, above + 1, z0 + 24);

        GravewardenEntity boss = ModEntities.GRAVEWARDEN.get().create(level);
        if (boss == null) return null;
        boss.moveTo(x0 + 16.5, floor + 1, z0 + 16.5, 180f, 0);
        boss.setArena(new ArenaBounds(x0, z0, x1, z1, floor, BOSS_H, below, above));
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), MobSpawnType.COMMAND, null);
        level.addFreshEntity(boss);
        return boss;
    }

    /**
     * 3-wide stairs climbing east from (x, z..z+2), starting at y and rising `rise` blocks, so the top
     * step sits in the next floor's slab. The slab over the run is cut away for 5 blocks of headroom.
     */
    private static void stairs(ServerLevel level, int x, int z, int y, int rise) {
        BlockState step = Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST);
        BlockState fill = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int i = 0; i < rise; i++) for (int w = 0; w < 3; w++) {
            for (int yy = y; yy < y + i; yy++) set(level, x + i, yy, z + w, fill);
            set(level, x + i, y + i, z + w, step);
            for (int yy = y + i + 1; yy <= y + i + 5; yy++) {
                BlockPos p = new BlockPos(x + i, yy, z + w);
                if (level.getBlockState(p).is(Blocks.SMOOTH_STONE)) set(level, x + i, yy, z + w, air);
            }
        }
    }

    private static void sleeper(ServerLevel level, int x, int y, int z) {
        Zombie zombie = EntityType.ZOMBIE.create(level);
        if (zombie == null) return;
        zombie.moveTo(x + 0.5, y, z + 0.5, level.random.nextFloat() * 360f, 0);
        zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(zombie.blockPosition()), MobSpawnType.COMMAND, null);
        zombie.setPersistenceRequired();
        zombie.addTag("den_sleeper");
        zombie.addTag(GravewardenEntity.TAG_TOWER);
        zombie.addTag(GravewardenEntity.TAG_ASLEEP);
        zombie.setNoAi(true);
        zombie.setSilent(true);
        level.addFreshEntity(zombie);
    }

    private static void set(ServerLevel level, int x, int y, int z, BlockState s) {
        level.setBlock(new BlockPos(x, y, z), s, Block.UPDATE_CLIENTS);
    }
}

package dev.aleksey.hordes.hotzone.arena;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.loot.ContainerType;
import dev.aleksey.hordes.loot.LootRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The round hall a miniboss waits in, one per zone, side by side in the arena dimension. Nothing in it can be broken:
 * a stone floor, a low wall, six pillars up to an unseen ceiling (low enough that nobody flies out of reach).
 */
final class ArenaRoom {
    static final int RADIUS = 20, FLOOR = 64, HEIGHT = 6;
    private static final int WALL = 2, LOW_WALL = 3, APART = 512, PILLARS = 6, PILLAR_RING = 11;
    /** Bumping into something this far from the middle was the outer wall, not a pillar. */
    static final double PILLARS_END = 16;

    private ArenaRoom() {}

    /** The block of air over the middle of the floor. */
    static BlockPos middle(int zone) { return new BlockPos((zone + 1) * APART, FLOOR + 1, 0); }

    static int zoneAt(double x) { return (int) Math.round(x / APART) - 1; }

    static Vec3 entrance(int zone) { return middle(zone).offset(0, 0, RADIUS - 3).getBottomCenter(); }

    static Vec3 bossSpot(int zone) { return middle(zone).offset(0, 0, 5 - RADIUS).getBottomCenter(); }

    static BlockPos pillar(int zone, int i) {
        double angle = i * 2 * Math.PI / PILLARS; // none between the entrance (south) and the miniboss (north)
        return middle(zone).offset((int) Math.round(Math.cos(angle) * PILLAR_RING), 0, (int) Math.round(Math.sin(angle) * PILLAR_RING));
    }

    static AABB box(int zone) { return new AABB(middle(zone)).inflate(RADIUS + WALL, HEIGHT + 2, RADIUS + WALL); }

    /** Builds it, or puts it back as it was. */
    static void build(ServerLevel level, int zone) {
        BlockPos mid = middle(zone);
        BlockState stone = ModRegistry.RIFT_STONE.get().defaultBlockState(), light = ModRegistry.RIFT_LIGHT.get().defaultBlockState(),
                air = Blocks.AIR.defaultBlockState(), barrier = Blocks.BARRIER.defaultBlockState();
        int out = RADIUS + WALL;
        for (int x = -out; x <= out; x++) for (int z = -out; z <= out; z++) {
            double far = Math.sqrt(x * x + z * z);
            if (far > out) continue;
            boolean wall = far > RADIUS;
            Portals.put(level, mid.offset(x, -1, z), !wall && Math.floorMod(x, 6) == 0 && Math.floorMod(z, 6) == 0 ? light : stone);
            for (int y = 0; y < HEIGHT; y++) Portals.put(level, mid.offset(x, y, z), !wall ? air : y < LOW_WALL ? stone : barrier);
            Portals.put(level, mid.offset(x, HEIGHT, z), barrier);
        }
        for (int i = 0; i < PILLARS; i++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) for (int y = 0; y < HEIGHT; y++)
            Portals.put(level, pillar(zone, i).offset(x, y, z), y == 2 && (x == 0) != (z == 0) ? light : stone);
    }

    /** The way out and the prize, once it is won. */
    static void reward(ServerLevel level, int zone, int crates) {
        BlockPos mid = middle(zone);
        for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) Portals.put(level, mid.offset(x, y, 0), ModRegistry.RIFT.get().defaultBlockState());
        for (int i = 0; i < crates; i++) Portals.put(level, mid.offset(2 * i - crates + 1, 0, 4), LootRegistry.BLOCKS.get(ContainerType.AIRDROP_CRATE).get().defaultBlockState());
    }
}

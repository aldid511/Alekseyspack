package dev.aleksey.hordes.hotzone.arena;

import dev.aleksey.hordes.ModRegistry;
import dev.aleksey.hordes.hotzone.HotZone;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The portal of a cleared zone in the overworld: a frame on a small platform, looking south. It stands where the map says
 * even if the ground there is gone, and grows back whatever takes it apart. Once the miniboss is dead the frame stays, empty.
 */
final class Portals {
    /** The frame is 5 wide and 5 high; the platform reaches this far to the north and south of it. */
    private static final int HALF = 2, HIGH = 4, NORTH = -1, SOUTH = 2;

    private Portals() {}

    /** Makes room and puts it up. Things in the way drop what they hold. */
    static void open(ServerLevel level, BlockPos at, boolean lit) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-HALF, -1, NORTH), at.offset(HALF, HIGH, SOUTH))) {
            BlockState s = level.getBlockState(p);
            if (!s.isAir() && !ours(s) && s.getDestroySpeed(level, p) >= 0) level.destroyBlock(p, p.getY() >= at.getY());
        }
        keep(level, at, lit);
        level.playSound(null, at, SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 4f, 0.7f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, at.getX() + 0.5, at.getY() + 2, at.getZ() + 0.5, 200, 1.5, 1.5, 0.5, 0.4);
    }

    /** Puts back what is missing. */
    static void keep(ServerLevel level, BlockPos at, boolean lit) {
        BlockState stone = ModRegistry.RIFT_STONE.get().defaultBlockState(), light = ModRegistry.RIFT_LIGHT.get().defaultBlockState();
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = NORTH; z <= SOUTH; z++) put(level, at.offset(x, -1, z), stone);
            for (int y = 0; y <= HIGH; y++) {
                boolean side = Math.abs(x) == HALF, top = y == HIGH;
                put(level, at.offset(x, y, 0), side && top ? light : side || top ? stone : lit ? ModRegistry.RIFT.get().defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        }
    }

    /** Only for the test commands that put a zone back. */
    static void remove(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-HALF, -1, NORTH), at.offset(HALF, HIGH, SOUTH)))
            if (ours(level.getBlockState(p))) level.setBlock(p, (p.getY() < at.getY() ? Blocks.GRAY_CONCRETE : Blocks.AIR).defaultBlockState(), Block.UPDATE_ALL);
    }

    /** Where somebody who comes out stands: on the platform, before the frame or else behind it. */
    static Vec3 before(ServerLevel level, BlockPos at) {
        for (int z : new int[] {1, 2, -1}) for (int x : new int[] {0, -1, 1, -2, 2}) {
            BlockPos p = at.offset(x, 0, z);
            if (free(level, p) && free(level, p.above()) && level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) return p.getBottomCenter();
        }
        return at.offset(0, 0, 1).getBottomCenter();
    }

    private static boolean free(ServerLevel level, BlockPos p) { return level.getBlockState(p).getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty(); }

    static boolean ours(BlockState s) { return s.is(ModRegistry.RIFT_STONE.get()) || s.is(ModRegistry.RIFT_LIGHT.get()) || s.is(ModRegistry.RIFT.get()); }

    static void put(ServerLevel level, BlockPos p, BlockState s) {
        if (level.getBlockState(p) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** The spot the map gives the zone; a test zone without a tower has it a few steps north of its middle. */
    static BlockPos spot(ServerLevel level, HotZone zone) {
        BlockPos at = zone.tower != null ? zone.portalSpot() : zone.portalSpot().north(8);
        level.getChunk(at); // there has to be land first
        return zone.tower != null ? at : level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
    }
}

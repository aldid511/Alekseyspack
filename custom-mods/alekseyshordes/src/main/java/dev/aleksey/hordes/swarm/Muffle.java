package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.WorldConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HalfTransparentBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * How much the walls between a noise and a listener swallow, as blocks taken off how far it carries. One straight
 * line: an open door, a hole or an open window on it lets the noise through. Numbers: WorldConfig "sound".
 */
public final class Muffle {
    /** Every further block of the same solid stretch (a thick wall, the ground). */
    private static final double THICKER = 3;

    private Muffle() {}

    /** Stops counting once past {@code budget}: the noise is not heard anyway. */
    public static double cost(ServerLevel level, Vec3 from, Vec3 to, double budget) {
        double wall = WorldConfig.SOUND_WALL.get(), door = WorldConfig.SOUND_DOOR.get(), glass = WorldConfig.SOUND_GLASS.get();
        double[] sum = {0};
        boolean[] inWall = {false};
        BlockGetter.traverseBlocks(from, to, level, (lvl, pos) -> {
            BlockState state = lvl.getBlockState(pos);
            boolean solid = false;
            if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock) {
                if (!state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)) sum[0] += door;
            } else if (state.getBlock() instanceof HalfTransparentBlock || state.getBlock() instanceof IronBarsBlock && !state.is(Blocks.IRON_BARS)) {
                sum[0] += glass;
            } else if (state.canOcclude()) {
                solid = true;
                sum[0] += inWall[0] ? Math.min(THICKER, wall) : wall;
            }
            inWall[0] = solid;
            return sum[0] > budget ? Boolean.TRUE : null;
        }, lvl -> Boolean.FALSE);
        return sum[0];
    }
}

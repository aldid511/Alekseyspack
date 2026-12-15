package dev.aleksey.hordes.breach;

import java.util.List;
import net.minecraft.core.BlockPos;

/**
 * A route to a defense block. Each step is a spot the mob stands on (feet position), with the
 * blocks it has to break before it can move there.
 */
public record BreachPath(List<Step> steps, BlockPos target, boolean complete) {
    public record Step(BlockPos feet, List<BlockPos> breaks) {}

    public int blocksToBreak() {
        return steps.stream().mapToInt(s -> s.breaks().size()).sum();
    }
}

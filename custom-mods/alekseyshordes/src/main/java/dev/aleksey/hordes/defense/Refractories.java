package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.director.DirectorConfig;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Refractories widen the safe ground around a Home Block, so they only work near it. One that is further away than
 * the configured range, or whose owner has no Home Block standing, is dark: no horde spawns are kept off it.
 */
public final class Refractories {
    private Refractories() {}

    /** The owner's Home Block in this dimension, or null. */
    @Nullable
    public static BlockPos home(DefenseRegistry reg, UUID owner, ResourceKey<Level> dimension) {
        for (DefenseRegistry.Entry e : reg.ownedBy(owner)) if (e.kind().isHome() && e.dimension().equals(dimension)) return e.pos();
        return null;
    }

    /** Sideways distance in blocks. Height does not count. */
    public static int distance(BlockPos a, BlockPos b) {
        return (int) Math.round(Math.hypot(a.getX() - b.getX(), a.getZ() - b.getZ()));
    }

    public static boolean inRange(BlockPos home, BlockPos pos) {
        int range = DirectorConfig.refractoryRange();
        return range == 0 || distance(home, pos) <= range;
    }

    /** Whether this block keeps horde spawns away. Home Blocks and test targets always do. */
    public static boolean lit(DefenseRegistry reg, DefenseRegistry.Entry e) {
        if (e.kind().isHome() || e.owner().equals(DefenseRegistry.TEST_OWNER) || DirectorConfig.refractoryRange() == 0) return true;
        BlockPos home = home(reg, e.owner(), e.dimension());
        return home != null && inRange(home, e.pos());
    }
}

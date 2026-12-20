package dev.aleksey.hordes.breach;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;

/**
 * Zombies try not to break a block another zombie is already breaking: a mob that hits a block claims it for
 * 1.5 s, and others pick a different block of their route (or another wall block) when they can. Never applies to
 * the Home Block, which everyone may hit.
 */
public final class BreakClaims {
    private static final int HOLD = 30;
    private static final Map<Long, long[]> CLAIMS = new HashMap<>(); // pos -> {mob id, until tick}

    private BreakClaims() {}

    public static void claim(BlockPos pos, int mobId, long now) {
        if (CLAIMS.size() > 2000) CLAIMS.values().removeIf(c -> c[1] < now);
        CLAIMS.put(pos.asLong(), new long[] {mobId, now + HOLD});
    }

    /** True if another mob claimed this block within the last 1.5 s. */
    public static boolean takenByOther(BlockPos pos, int mobId, long now) {
        long[] c = CLAIMS.get(pos.asLong());
        return c != null && c[1] >= now && c[0] != mobId;
    }
}

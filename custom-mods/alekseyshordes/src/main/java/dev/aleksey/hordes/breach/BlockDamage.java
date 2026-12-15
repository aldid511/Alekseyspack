package dev.aleksey.hordes.breach;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Damage the horde has done to world blocks. Kept in memory; a block that changes is fully healed. */
public final class BlockDamage {
    private record Hit(BlockState state, float damage, long lastTick) {}

    private static final Map<ResourceKey<Level>, Map<Long, Hit>> DAMAGE = new HashMap<>();
    /** Damaged blocks heal after this many ticks without a hit (5 minutes). */
    private static final long FORGET_AFTER = 6000;

    private BlockDamage() {}

    /** Hits a block. Returns true if it broke. */
    public static boolean hit(ServerLevel level, BlockPos pos, float amount) {
        BlockState state = level.getBlockState(pos);
        int hp = BlockHealth.INSTANCE.hp(state);
        if (hp <= 0) return hp == 0;
        Map<Long, Hit> map = DAMAGE.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        long key = pos.asLong();
        long now = level.getGameTime();
        Hit old = map.get(key);
        float done = (old != null && old.state() == state && now - old.lastTick() < FORGET_AFTER) ? old.damage() : 0;
        done += amount;
        int breakerId = breakerId(pos);
        if (done >= hp) {
            map.remove(key);
            level.destroyBlockProgress(breakerId, pos, -1);
            level.destroyBlock(pos, false);
            return true;
        }
        map.put(key, new Hit(state, done, now));
        level.destroyBlockProgress(breakerId, pos, Math.min(9, (int) (done / hp * 10)));
        return false;
    }

    /** Hit points left on a block, for debug output. */
    public static int remaining(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        int hp = BlockHealth.INSTANCE.hp(state);
        if (hp <= 0) return hp;
        Hit h = DAMAGE.getOrDefault(level.dimension(), Map.of()).get(pos.asLong());
        if (h == null || h.state() != state) return hp;
        return Math.max(0, Math.round(hp - h.damage()));
    }

    private static int breakerId(BlockPos pos) {
        // Any id that is not a real entity; negative ids never are.
        return -1 - (int) (pos.asLong() & 0x3fffffff);
    }
}

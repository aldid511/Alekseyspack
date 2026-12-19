package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.breach.BreachPath;
import dev.aleksey.hordes.breach.BreachPathfinder;
import dev.aleksey.hordes.breach.SquadPlans;
import dev.aleksey.hordes.defense.DefenseRegistry;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/**
 * Horde night target choice: always the Home Block, unless the way to the player breaks fewer blocks. Decided once
 * per squad and player every 5 s (not per mob), reusing the squad's own route to the base when it has one.
 */
public final class TargetChoice {
    private record Choice(boolean player, long made) {}

    private static final Map<String, Choice> CACHE = new HashMap<>();
    private static final int TTL = 100, MAX_RANGE = 48;

    private TargetChoice() {}

    public static boolean preferPlayer(Mob mob, ServerPlayer player) {
        if (!(mob.level() instanceof ServerLevel level) || mob.distanceTo(player) > MAX_RANGE) return false;
        var home = DefenseRegistry.get(level.getServer()).nearest(level, mob.position());
        if (home.isEmpty()) return true; // no base: players are the only target
        String squad = SquadPlans.squadOf(mob);
        String key = (squad != null ? squad : "m" + mob.getId()) + "|" + player.getUUID();
        long now = level.getGameTime();
        Choice c = CACHE.get(key);
        if (c != null && now - c.made < TTL) return c.player;
        if (CACHE.size() > 2000) CACHE.clear();
        BlockPos from = mob.getRootVehicle().blockPosition();
        boolean climbs = BreachPathfinder.fitsLadder(mob);
        BreachPath toHome = squad == null ? null : SquadPlans.get(level, squad);
        if (toHome == null) toHome = BreachPathfinder.findSiege(level, from, home.get().pos(), climbs);
        BreachPath toPlayer = BreachPathfinder.findSiege(level, from, player.blockPosition(), climbs);
        boolean pick = toPlayer.complete() && toPlayer.blocksToBreak() < toHome.blocksToBreak();
        CACHE.put(key, new Choice(pick, now));
        return pick;
    }
}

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
@net.neoforged.fml.common.EventBusSubscriber(modid = dev.aleksey.hordes.AlekseysHordes.MODID)
public final class TargetChoice {
    private record Choice(boolean player, long made) {}

    private static final Map<String, Choice> CACHE = new HashMap<>();
    private static final int TTL = 100, MAX_RANGE = 48;

    private TargetChoice() {}

    /** Horde-night mobs may only take a player as target when TargetChoice allows it (or the player just hit them). */
    @net.neoforged.bus.api.SubscribeEvent
    public static void onTarget(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(event.getNewAboutToBeSetTarget() instanceof ServerPlayer p)) return;
        if (!mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)) return;
        if (mob.getLastHurtByMob() == p && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100) return;
        if (!preferPlayer(mob, p)) event.setCanceled(true);
    }

    private static final Map<Integer, long[]> OPEN = new HashMap<>(); // mob id -> {valid until tick, 1 if open}

    private static boolean openWay(Mob mob, ServerPlayer player) {
        long now = mob.level().getGameTime();
        long[] c = OPEN.get(mob.getId());
        if (c != null && now < c[0]) return c[1] == 1;
        if (OPEN.size() > 4000) OPEN.clear();
        boolean open;
        if (dev.aleksey.hordes.breach.BreachBudget.tryTake()) {
            var path = mob.getNavigation().createPath(player, 0);
            open = path != null && path.canReach() && path.getNodeCount() <= 10; // 10 blocks of walking, not straight-line
        } else {
            open = mob.distanceTo(player) < 10 && mob.hasLineOfSight(player);
        }
        OPEN.put(mob.getId(), new long[] {now + 20, open ? 1 : 0});
        return open;
    }

    /** True when a horde-night mob should ignore this player for now (the Home Block comes first). */
    public static boolean homeFirst(Mob mob, ServerPlayer p) {
        return mob.getTags().contains(dev.aleksey.hordes.director.HordeDirector.TAG)
                && !(mob.getLastHurtByMob() == p && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100)
                && !preferPlayer(mob, p);
    }

    public static boolean preferPlayer(Mob mob, ServerPlayer player) {
        if (!(mob.level() instanceof ServerLevel level) || mob.distanceTo(player) > MAX_RANGE) return false;
        // A walkable path of at most 10 steps to the player (nothing in the way): attack the player. Checked per mob
        // once a second at most, with a cheap line-of-sight test when the path-search budget is used up.
        if (mob.distanceTo(player) < 12 && openWay(mob, player)) return true;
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

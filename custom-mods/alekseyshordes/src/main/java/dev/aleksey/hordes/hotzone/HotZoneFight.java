package dev.aleksey.hordes.hotzone;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.mob.Lure;
import dev.aleksey.hordes.mob.RegularMix;
import dev.aleksey.hordes.mob.WorldSpawner;
import dev.aleksey.hordes.mob.WorldWalkers;
import dev.aleksey.hordes.swarm.Senses;
import dev.aleksey.hordes.swarm.Swarm;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The zombies of the hot zones. Only a few dozen of a zone's zombies stand in the world at a time, near its players:
 * in the streets in squads led by a blighted, and on the floors of the tower or bunker around whoever is in it. Ones that are
 * left behind go back to the zone's count, and only dying takes them off it. From time to time the zone sends the
 * ones nearby at a player.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HotZoneFight {
    /** On every zombie of a zone; ones of the tower have both. */
    public static final String TAG = "hot_zone", INSIDE = "hot_zone_tower";
    private static final String ZONE = "hot_zone_id";
    static final int PERIOD = 40;
    /** A street zombie this far from every player, or a tower one this many blocks above or below, goes back to the count. */
    private static final int GONE = 112, FLOORS = 20;
    /** So does one that found nobody for this long: it may be stuck in a closed room. */
    private static final int IDLE_TICKS = 2400;
    private static final int SQUAD_MIN = 4, SQUAD_SPREAD = 4, TOWER_PER_PASS = 4, TOWER_TRIES = 24, TOWER_NEAR = 9;
    private static final int PUSH_RANGE = 80, PUSH_TICKS = 1200;

    /** Game time of a zone's next attack and next street squad. Not saved: after a restart they begin anew. */
    private static final Map<HotZone, long[]> NEXT = new HashMap<>();

    private HotZoneFight() {}

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD || level.getGameTime() % PERIOD != 13) return;
        HotZones data = HotZones.get(level.getServer());
        if (data.zones.isEmpty()) return;
        List<ServerPlayer> players = Senses.players(level);
        players.removeIf(ServerPlayer::isSpectator);
        for (HotZone zone : List.copyOf(data.zones)) if (!zone.cleared()) tick(level, data, zone, players);
        HotZoneView.update(level, data);
    }

    private static void tick(ServerLevel level, HotZones data, HotZone zone, List<ServerPlayer> all) {
        long now = level.getGameTime();
        if (zone.calendar(level.getDayTime() / 24000L)) data.setDirty();
        List<ServerPlayer> here = all.stream().filter(p -> zone.holds(p.getX(), p.getZ())).toList();
        List<BlightedZombie> streets = new ArrayList<>(), inside = new ArrayList<>();
        for (BlightedZombie z : alive(level, zone)) {
            boolean tower = z.getTags().contains(INSIDE);
            if (leftBehind(z, tower, all)) z.discard();
            else {
                z.setNoActionTime(0); // vanilla would remove idle ones more than 32 blocks away after half a minute
                (tower ? inside : streets).add(z);
            }
        }
        trim(streets, zone.streets());
        trim(inside, zone.inside());
        if (here.isEmpty()) {
            NEXT.remove(zone);
            if (now - zone.visited > HotZoneConfig.HEAL_AFTER.get() * 1200L && zone.share() < 1 && zone.heals()) {
                zone.heal(PERIOD / 1200.0);
                data.setDirty();
            }
            return;
        }
        zone.visited = now;
        data.setDirty();
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        long[] next = NEXT.computeIfAbsent(zone, q -> new long[] {now + attackGap(zone), now});
        RandomSource rnd = level.getRandom();
        ServerPlayer p = here.get(rnd.nextInt(here.size()));
        if (zone.inside() > 0 && zone.atTower(p.blockPosition(), 6)) {
            int room = Math.min(Math.min(HotZoneConfig.LIVE_TOWER.get(), zone.inside()) - inside.size(), TOWER_PER_PASS);
            for (int i = 0; i < room; i++) {
                BlockPos at = floor(level, zone, p.blockPosition(), rnd);
                if (at != null) add(inside, spawn(level, zone, at, rnd, false, true));
            }
        } else if (now >= next[1]) {
            int cap = Math.min(HotZoneConfig.LIVE_STREETS.get(), zone.streets()), room = cap - streets.size();
            BlockPos at = room > 0 ? WorldSpawner.hidden(level, p, zone::holds) : null;
            if (at != null) squad(level, zone, at, Math.min(room, SQUAD_MIN + rnd.nextInt(SQUAD_SPREAD)), streets, rnd);
            if (streets.size() * 2 > cap) next[1] = now + HotZoneConfig.SQUAD_SECONDS.get() * 20L; // while half of them are missing, they come quickly
        }
        boolean last = zone.streets() + zone.inside() <= HotZoneConfig.LAST_ONES.get();
        if (!last && now < next[0]) return;
        next[0] = now + attackGap(zone);
        attack(level, p, zone.atTower(p.blockPosition(), 6) ? inside : streets, last ? Integer.MAX_VALUE : HotZoneConfig.PUSH_SIZE.get() + 2 * WorldWalkers.pickTier(level, rnd));
    }

    /** The weaker the zone, the more often it attacks. */
    private static long attackGap(HotZone zone) { return Math.round(HotZoneConfig.PUSH_SECONDS.get() * 20 * Mth.lerp(zone.share(), 0.4, 1.0)); }

    /** Sends the closest idle ones to where the player is now. */
    private static void attack(ServerLevel level, ServerPlayer p, List<BlightedZombie> from, int size) {
        from.stream().filter(z -> idle(z) && z.distanceToSqr(p) < PUSH_RANGE * PUSH_RANGE)
                .sorted(Comparator.comparingDouble(z -> z.distanceToSqr(p))).limit(size)
                .forEach(z -> Lure.send(level, z, p.blockPosition(), PUSH_TICKS));
    }

    private static boolean idle(BlightedZombie z) { return z.getTarget() == null && !Swarm.isHunting(z); }

    private static boolean leftBehind(BlightedZombie z, boolean tower, List<ServerPlayer> players) {
        if (!idle(z)) return false;
        if (z.tickCount > IDLE_TICKS && z.tickCount % IDLE_TICKS < PERIOD) return true;
        return players.stream().noneMatch(p -> tower ? Math.abs(p.getY() - z.getY()) < FLOORS && p.distanceToSqr(z) < 64 * 64 : p.distanceToSqr(z) < GONE * GONE);
    }

    private static void trim(List<BlightedZombie> mobs, int most) {
        while (mobs.size() > most) mobs.remove(mobs.size() - 1).discard();
    }

    private static void add(List<BlightedZombie> to, @Nullable BlightedZombie z) { if (z != null) to.add(z); }

    static List<? extends BlightedZombie> alive(ServerLevel level, HotZone zone) {
        return level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), z -> z.isAlive() && z.getTags().contains(TAG) && z.getPersistentData().getInt(ZONE) == zone.id);
    }

    /** Takes all of a zone's zombies out of the world. They stay in its count. */
    static void remove(ServerLevel level, HotZone zone) {
        for (BlightedZombie z : alive(level, zone)) z.discard();
        NEXT.remove(zone);
    }

    // ---- putting them in the world ----------------------------------------------------------------------

    private static void squad(ServerLevel level, HotZone zone, BlockPos at, int size, List<BlightedZombie> to, RandomSource rnd) {
        boolean leader = true;
        for (int i = 0, n = 0; i < size * 3 && n < size; i++) {
            BlockPos q = WorldSpawner.near(level, at, rnd);
            BlightedZombie z = q == null ? null : spawn(level, zone, q, rnd, leader, false);
            if (z == null) continue;
            to.add(z);
            leader = false;
            n++;
        }
    }

    @Nullable
    private static BlightedZombie spawn(ServerLevel level, HotZone zone, BlockPos at, RandomSource rnd, boolean leader, boolean tower) {
        int tier = WorldWalkers.pickTier(level, rnd);
        boolean blighted = leader || rnd.nextInt(100) < RegularMix.percent(HotZoneConfig.BLIGHTED.get(), tier);
        EntityType<BlightedZombie> type = blighted ? WorldSpawner.blighted(tier, rnd) : RegularMix.pick(tier, RegularMix.HORDE, rnd);
        if (tower && type == ModEntities.BLIGHTED_STEED.get()) type = ModEntities.BLIGHTED_ARMORED.get(); // no horses upstairs
        return WorldSpawner.place(level, at, type, tier, z -> {
            z.addTag(TAG);
            if (tower) z.addTag(INSIDE);
            z.getPersistentData().putInt(ZONE, zone.id);
        });
    }

    /** A spot to stand inside the tower, a few floors up or down from the player at most, and not right beside anybody. */
    @Nullable
    static BlockPos floor(ServerLevel level, HotZone zone, BlockPos from, RandomSource rnd) {
        var box = zone.tower;
        if (box == null) return null;
        for (int i = 0; i < TOWER_TRIES; i++) {
            int x = Mth.nextInt(rnd, box.minX() + 1, box.maxX() - 1), z = Mth.nextInt(rnd, box.minZ() + 1, box.maxZ() - 1);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos at = new BlockPos(x, Mth.clamp(from.getY() + rnd.nextInt(15) - 5, box.minY() + 1, box.maxY()), z);
            for (int down = 0; down < 5 && level.getBlockState(at.below()).getCollisionShape(level, at.below()).isEmpty(); down++) at = at.below();
            if (at.getY() <= box.minY() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)
                    || zone.bunker && level.getBlockState(at.below()).is(BlockTags.BASE_STONE_OVERWORLD) // a cave beside it, shut off
                    || !level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
            if (i < TOWER_TRIES / 2 && level.canSeeSky(at)) continue; // on the roof or in the yard only if there is hardly a floor left
            BlockPos spot = at;
            if (Senses.players(level).stream().anyMatch(p -> !p.isSpectator() && (p.blockPosition().closerThan(spot, TOWER_NEAR) || WorldSpawner.sees(level, p, spot)))) continue;
            return at;
        }
        return null;
    }

    /** True for a zombie a hot zone put in the world, also after its death was counted. */
    public static boolean fromZone(BlightedZombie z) { return z.getPersistentData().contains(ZONE); }

    // ---- killing them -----------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.level() instanceof ServerLevel level) died(level, z);
    }

    /** One is dead. A bloater that bursts calls this itself, because it never gets a death of its own. */
    public static void died(ServerLevel level, BlightedZombie z) {
        if (!z.removeTag(TAG)) return; // not ours, or counted already
        HotZones data = HotZones.get(level.getServer());
        int id = z.getPersistentData().getInt(ZONE);
        for (HotZone zone : List.copyOf(data.zones)) {
            if (zone.id != id || zone.cleared()) continue;
            boolean tower = z.getTags().contains(INSIDE);
            int before = zone.inside();
            boolean done = zone.kill(tower);
            data.setDirty();
            if (done) data.onCleared(level, zone);
            else if (tower && before > 0 && zone.inside() == 0) HotZoneView.towerEmpty(level, zone);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { NEXT.clear(); }
}

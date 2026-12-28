package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.melee.GunNoise;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.WorldConfig;
import dev.aleksey.hordes.director.HordeDirector;
import dev.aleksey.hordes.sleep.Sleepers;
import dev.aleksey.hordes.swarm.Muffle;
import dev.aleksey.hordes.swarm.Senses;
import dev.aleksey.hordes.swarm.Swarm;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Sends world zombies somewhere: a herd to where it is heading, and anything in earshot to gunfire or an explosion.
 * They walk there and look around; they still have to see a player to attack. Horde-night mobs go for the Home Block
 * and den mobs have their own hearing (Sleepers), so both are left alone.
 * A shot inside a building makes them search that building, breaking in if they must. Underground a noise follows the
 * open caves, and they only walk in the direction it came from.
 * Sustained shooting by one player also draws a new herd (WorldSpawner).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Lure {
    private static final double ARRIVED = 6;
    private static final int NOISE_TICKS = 1200, ROUTES_PER_PASS = 12, SHOT_GAP = 10;
    /** Shots count towards a herd at most once every 2 ticks (shotgun pellets), and fade by one a second. */
    private static final int HEAT_GAP = 2, HERD_COOLDOWN = 7200;

    /** Beyond this many blocks per block of distance a noise is placed wrong, up to the maximum. */
    private static final double BLUR = 0.12, MAX_BLUR = 8;
    /** From this close to a building with a shot in it, a mob searches the building. */
    private static final double AT_BUILDING = 24;
    private static final int GO_BACK_TICKS = 2400, CAVE_SOUND_TICKS = 60;

    private enum Why { ERRAND, NOISE, NOISE_INDOORS }

    private record Order(BlockPos to, long until, Why why) {}

    private record Spread(ServerLevel level, BlockPos at, double radius, long time, CaveSound sound) {}
    private static Spread lastSpread;

    private static final class Heat {
        double shots;
        long last, quietUntil;
    }

    private static final Map<UUID, Order> ORDERS = new HashMap<>();
    private static final Map<UUID, Long> LAST_NOISE = new HashMap<>();
    private static final Map<UUID, Heat> HEAT = new HashMap<>();

    private Lure() {}

    public static void send(ServerLevel level, BlightedZombie mob, BlockPos to, int ticks) {
        ORDERS.put(mob.getUUID(), new Order(to, level.getGameTime() + ticks, Why.ERRAND));
    }

    /** It lost its player: on with the herd it belongs to, or back to where it was before. */
    public static void goBack(BlightedZombie mob, BlockPos home) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        Order o = ORDERS.get(mob.getUUID());
        if (o == null || o.why() != Why.ERRAND || level.getGameTime() > o.until()) send(level, mob, home, GO_BACK_TICKS);
    }

    /** Calls every idle world or cave zombie in earshot. Returns how many heard it. */
    public static int noise(ServerLevel level, Vec3 at, double radius) {
        return noise(level, at, radius, 1);
    }

    /** @param walls how much of the usual {@link Muffle} cost counts: a blast goes through walls better than a shot. */
    private static int noise(ServerLevel level, Vec3 at, double radius, double walls) {
        BlockPos to = BlockPos.containing(at);
        int n = 0;
        boolean cave = CaveSound.underground(level, to);
        boolean indoors = !cave && level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ()) > to.getY() + 1;
        CaveSound sound = cave ? spread(level, to, radius) : null;
        long until = level.getGameTime() + NOISE_TICKS;
        for (BlightedZombie z : level.getEntitiesOfClass(BlightedZombie.class, AABB.ofSize(at, radius * 2, cave ? radius : 32, radius * 2))) {
            if (!z.isAlive() || z.isNoAi() || z.getTarget() != null || z.distanceToSqr(at) > radius * radius) continue;
            if (z.getTags().contains(HordeDirector.TAG) || Sleepers.isInactive(z)) continue;
            boolean hunting = Swarm.isHunting(z);
            if (!hunting && z.getPersistentData().contains(Sleepers.KEY)) continue;
            if (!cave) { // caves follow their tunnels instead
                double spare = radius - Math.sqrt(z.distanceToSqr(at));
                if (walls * Muffle.cost(level, at.add(0, 1.5, 0), z.getEyePosition(), spare / walls) > spare) continue;
            }
            BlockPos goal = to;
            if (cave) goal = sound.towards(z.blockPosition());
            else if (CaveSound.underground(level, z.blockPosition())) goal = null;
            else if (!indoors) goal = blur(z, to);
            if (goal == null) continue;
            if (hunting) Swarm.suspect(z, goal);
            else ORDERS.put(z.getUUID(), new Order(goal, until, indoors ? Why.NOISE_INDOORS : Why.NOISE));
            n++;
        }
        return n;
    }

    /** The farther away, the less exactly a mob can tell where a noise came from. */
    private static BlockPos blur(BlightedZombie z, BlockPos at) {
        double off = Math.min(MAX_BLUR, BLUR * Math.sqrt(z.blockPosition().distSqr(at)));
        return at.offset((int) Math.round((z.getRandom().nextDouble() * 2 - 1) * off), 0, (int) Math.round((z.getRandom().nextDouble() * 2 - 1) * off));
    }

    /** Steady fire from one place reuses the last answer for a few seconds. */
    private static CaveSound spread(ServerLevel level, BlockPos at, double radius) {
        Spread s = lastSpread;
        long now = level.getGameTime();
        if (s == null || s.level() != level || s.radius() != radius || now - s.time() > CAVE_SOUND_TICKS || s.at().distManhattan(at) > 6) {
            lastSpread = s = new Spread(level, at, radius, now, new CaveSound(level, at, radius));
        }
        return s.sound();
    }

    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Projectile p)) return;
        if (!"tacz".equals(BuiltInRegistries.ENTITY_TYPE.getKey(p.getType()).getNamespace())) return;
        Entity owner = p.getOwner();
        if (owner == null || Senses.down(owner)) return;
        boolean silenced = GunNoise.silenced(owner);
        long now = level.getGameTime();
        Long last = LAST_NOISE.get(owner.getUUID());
        if (last == null || now - last >= SHOT_GAP) {
            LAST_NOISE.put(owner.getUUID(), now);
            noise(level, owner.position(), WorldConfig.GUN_NOISE.get() * (silenced ? GunNoise.SILENCED : 1));
        }
        if (!silenced && owner instanceof ServerPlayer player) heat(level, player, now);
    }

    private static void heat(ServerLevel level, ServerPlayer player, long now) {
        int limit = WorldConfig.GUNFIRE_HERD.get();
        if (limit <= 0) return;
        Heat h = HEAT.computeIfAbsent(player.getUUID(), id -> new Heat());
        if (now < h.quietUntil || now - h.last < HEAT_GAP) return;
        h.shots = Math.max(0, h.shots - (now - h.last) / 20.0) + 1;
        h.last = now;
        if (h.shots < limit) return;
        h.shots = 0;
        if (WorldSpawner.gunfireHerd(level, player)) h.quietUntil = now + HERD_COOLDOWN;
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) noise(level, event.getExplosion().center(), WorldConfig.GUN_NOISE.get() * 1.5, 0.5);
    }

    /** Who is on the way where, for /horde walkers orders. */
    public static java.util.List<String> describe(ServerLevel level) {
        java.util.List<String> all = new java.util.ArrayList<>();
        ORDERS.forEach((id, o) -> {
            if (level.getEntity(id) instanceof BlightedZombie z) all.add(z.blockPosition().toShortString() + " -> " + o.to().toShortString() + " " + o.why()
                    + ", " + (o.until() - level.getGameTime()) / 20 + " s left" + (z.getNavigation().isDone() ? ", standing" : ", walking to " + z.getNavigation().getTargetPos()));
        });
        return all;
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % 20 != 11 || ORDERS.isEmpty()) return;
        long now = level.getGameTime();
        int routes = 0;
        for (Iterator<Map.Entry<UUID, Order>> it = ORDERS.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            Order o = e.getValue();
            if (now > o.until()) { it.remove(); continue; }
            if (!(level.getEntity(e.getKey()) instanceof BlightedZombie z)) continue; // other dimension or unloaded
            if (z.isAlive() && (z.getTarget() != null || Swarm.isHunting(z))) {
                if (o.why() != Why.ERRAND) it.remove(); // a herd goes on once the hunt is over
                continue;
            }
            if (z.isAlive() && o.why() == Why.NOISE_INDOORS && o.to().closerToCenterThan(z.position(), AT_BUILDING)) {
                it.remove();
                Swarm.suspect(z, o.to());
                continue;
            }
            if (!z.isAlive() || o.to().closerToCenterThan(z.position(), ARRIVED)) { it.remove(); continue; }
            if (routes < ROUTES_PER_PASS && z.getNavigation().isDone()) {
                routes++;
                // Too far for one route: it ends at the closest point in range, and the next pass goes on from there.
                z.getNavigation().moveTo(o.to().getX() + 0.5, o.to().getY(), o.to().getZ() + 0.5, 1.0);
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ORDERS.clear();
        LAST_NOISE.clear();
        HEAT.clear();
        lastSpread = null;
    }
}

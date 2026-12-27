package dev.aleksey.hordes.swarm;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.survival.body.Body;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * What a hunting zombie can notice of a player: sight (through glass and bars, not through walls), footsteps and a
 * blood trail. {@link Swarm} and the sleepers ask here; nothing here moves a mob.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Senses {
    /** How far a mob that has noticed nobody spots a player in front of it, standing and sneaking. */
    public static final double SPOT = Swarm.CHASE_RANGE, SPOT_SNEAKING = 12;
    /** The same for one that is searching: it is on its guard. */
    private static final double SEARCHING_SNEAKING = 20;
    /** Outside its field of view a mob only notices a player this close. */
    private static final double BEHIND = 2.5, BEHIND_SNEAKING = 1.5;
    /** Blocks footsteps carry. Sneaking and standing still make no sound. */
    private static final double WALK = 5, SPRINT = 12;
    /** Cosine of half the field of view: 70 degrees to each side, 90 while searching. */
    private static final double VIEW = Math.cos(Math.toRadians(70)), VIEW_SEARCHING = 0;

    /** A blood trail is this many ticks behind the player and is followed from this many blocks away. */
    private static final int SAMPLE = 10, TRAIL_SAMPLES = 6;
    private static final double TRAIL_RANGE = 24;
    private static final int HURT_TRAIL = 200;

    private static final class Track {
        final Deque<Vec3> places = new ArrayDeque<>();
        double loudness;
        long bleedsUntil;
    }

    private static final Map<UUID, Track> TRACKS = new HashMap<>();

    private Senses() {}

    /** Knocked down (Survival mod): zombies take no notice of them until they are up again. */
    public static boolean down(@Nullable Entity e) {
        return e instanceof ServerPlayer p && Body.of(p).down();
    }

    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Enemy && down(event.getNewAboutToBeSetTarget())) event.setCanceled(true);
    }

    /** Whether nothing opaque stands between the eyes of the two. Glass, panes and bars do not count. */
    public static boolean clear(Entity from, Entity to) {
        return from.level().clip(new ClipContext(from.getEyePosition(), to.getEyePosition(), ClipContext.Block.VISUAL,
                ClipContext.Fluid.NONE, from)).getType() == HitResult.Type.MISS;
    }

    /** Whether a player at this distance is close and visible enough to be noticed if nothing is in the way. */
    public static boolean inView(Mob mob, Player player, double dist, boolean searching) {
        return inView(mob, player, dist, SPOT, searching ? SEARCHING_SNEAKING : SPOT_SNEAKING, searching ? VIEW_SEARCHING : VIEW);
    }

    public static boolean inView(Mob mob, Player player, double dist, double range, double sneakRange) {
        return inView(mob, player, dist, range, sneakRange, VIEW);
    }

    private static boolean inView(Mob mob, Player player, double dist, double range, double sneakRange, double view) {
        if (down(player)) return false;
        boolean sneaking = player.isShiftKeyDown();
        if (dist > (sneaking ? sneakRange : range)) return false;
        if (dist <= (sneaking ? BEHIND_SNEAKING : Math.max(BEHIND, loudness(player)))) return true;
        Vec3 to = player.getEyePosition().subtract(mob.getEyePosition()).normalize();
        return to.dot(mob.getViewVector(1f)) >= view;
    }

    /** Whether a mob that has noticed nobody notices this player now. */
    public static boolean notices(Mob mob, Player player) {
        return inView(mob, player, mob.distanceTo(player), false) && clear(mob, player);
    }

    /** Blocks this player's footsteps carry right now in the open. */
    public static double loudness(Player player) {
        Track t = TRACKS.get(player.getUUID());
        return t == null || player.isShiftKeyDown() ? 0 : t.loudness;
    }

    /** Whether a mob this far off hears their footsteps: walls and doors swallow them. */
    static boolean hears(Mob mob, Player player, double dist) {
        double spare = loudness(player) - dist;
        return spare >= 0 && Muffle.cost((ServerLevel) mob.level(), player.getEyePosition(), mob.getEyePosition(), spare) <= spare;
    }

    /** The player leaves a blood trail for this long. For wounds: call it again while they bleed. */
    public static void bleed(ServerPlayer player, int ticks) {
        Track t = TRACKS.computeIfAbsent(player.getUUID(), id -> new Track());
        t.bleedsUntil = Math.max(t.bleedsUntil, player.level().getGameTime() + ticks);
    }

    /** Where the blood trail leads a mob this far from the player: where they were 3 seconds ago. Null without one. */
    @Nullable
    static BlockPos trail(Player player, double dist) {
        Track t = TRACKS.get(player.getUUID());
        if (t == null || t.places.isEmpty() || dist > TRAIL_RANGE || player.level().getGameTime() >= t.bleedsUntil) return null;
        return BlockPos.containing(t.places.peekFirst());
    }

    @SubscribeEvent
    public static void onHurt(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getNewDamage() < 1) return;
        if (event.getSource().getEntity() != null || event.getSource().is(DamageTypeTags.IS_FALL)) bleed(player, HURT_TRAIL);
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % SAMPLE != 0) return;
        for (ServerPlayer p : players(level)) {
            Track t = TRACKS.computeIfAbsent(p.getUUID(), id -> new Track());
            Vec3 now = p.position();
            double moved = t.places.isEmpty() ? 0 : now.distanceTo(t.places.peekLast());
            if (moved > 16) t.places.clear(); // teleported: no steps, no trail
            t.loudness = down(p) || moved < 0.3 || moved > 16 ? 0 : p.isSprinting() ? SPRINT : WALK;
            if (down(p)) t.places.clear(); // crawling leaves no trail to follow
            t.places.addLast(now);
            if (t.places.size() > TRAIL_SAMPLES) t.places.removeFirst();
        }
    }

    /** The players of a level, with the stand-in of /horde testplayer. */
    public static List<ServerPlayer> players(ServerLevel level) {
        List<ServerPlayer> all = new ArrayList<>(level.players());
        if (Swarm.testPlayer != null && Swarm.testPlayer.level() == level) all.add(Swarm.testPlayer);
        return all;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { TRACKS.clear(); }
}

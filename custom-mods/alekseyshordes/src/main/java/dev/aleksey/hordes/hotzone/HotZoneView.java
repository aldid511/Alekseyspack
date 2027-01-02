package dev.aleksey.hordes.hotzone;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** What a player sees of the hot zones: tells their game where the nearest one is, when to ripple and pulse, and keeps the bar. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HotZoneView {
    /** A player's game learns of a zone this far outside its border. */
    private static final int REACH = 48;
    private static final int STRONG_NEAR = 16, SCREAM_NEAR = 48, CLEARED_NEAR = 300, PULSE_NEAR = 30;
    /** Ripples near a strong blighted: once per blighted, and never more often than this. */
    private static final int RIPPLE_GAP = 900;
    private static final String SEEN = "hot_zone_seen";

    private record Shown(HotZone zone, double radius) {}

    private static final Map<UUID, Shown> SHOWN = new HashMap<>();
    private static final Map<UUID, Long> RIPPLED = new HashMap<>();
    private static final Map<HotZone, ServerBossEvent> BARS = new HashMap<>();

    private HotZoneView() {}

    static void update(ServerLevel level, HotZones data) {
        for (Iterator<Map.Entry<UUID, Shown>> it = SHOWN.entrySet().iterator(); it.hasNext();) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(it.next().getKey());
            if (p != null && p.level() == level) continue;
            if (p != null) HotZonePayload.send(p, HotZonePayload.NONE, Vec3.ZERO, 0);
            it.remove();
        }
        for (ServerPlayer p : level.players()) {
            HotZone near = null;
            for (HotZone z : data.zones) if (z.shows() && z.distance(p.getX(), p.getZ()) < z.radius() + REACH) near = z;
            Shown had = SHOWN.get(p.getUUID());
            if (near == null) {
                if (had != null) HotZonePayload.send(p, HotZonePayload.NONE, Vec3.ZERO, 0);
                SHOWN.remove(p.getUUID());
            } else if (had == null || had.zone != near || Math.abs(had.radius - near.radius()) > 0.5) {
                HotZonePayload.send(p, HotZonePayload.ZONE, new Vec3(near.x + 0.5, 0, near.z + 0.5), near.radius());
                SHOWN.put(p.getUUID(), new Shown(near, near.radius()));
            }
            if (near != null) ripple(level, p);
        }
        BARS.keySet().removeIf(z -> {
            if (!z.cleared() && data.zones.contains(z)) return false;
            BARS.get(z).removeAllPlayers();
            return true;
        });
        for (HotZone z : data.zones) if (!z.cleared()) bar(level, z);
    }

    private static void bar(ServerLevel level, HotZone zone) {
        ServerBossEvent bar = BARS.computeIfAbsent(zone, z -> new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS));
        for (ServerPlayer p : java.util.List.copyOf(bar.getPlayers())) if (p.level() != level || !HotZoneConfig.BAR.get() || !zone.holds(p.getX(), p.getZ())) bar.removePlayer(p);
        if (HotZoneConfig.BAR.get()) for (ServerPlayer p : level.players()) if (zone.holds(p.getX(), p.getZ())) bar.addPlayer(p);
        if (bar.getPlayers().isEmpty()) return;
        bar.setName(zone.tower == null ? Component.translatable("message.alekseyshordes.hot_zone.bar_streets", zone.name, zone.streets())
                : Component.translatable(zone.bunker ? "message.alekseyshordes.hot_zone.bar_bunker" : "message.alekseyshordes.hot_zone.bar", zone.name, zone.streets(), zone.inside()));
        bar.setProgress((float) zone.share());
    }

    /** One burst of green when a player first comes close to one of the blighted. */
    private static void ripple(ServerLevel level, ServerPlayer p) {
        long now = level.getGameTime();
        if (now - RIPPLED.getOrDefault(p.getUUID(), -(long) RIPPLE_GAP) < RIPPLE_GAP) return;
        for (BlightedZombie z : level.getEntitiesOfClass(BlightedZombie.class, p.getBoundingBox().inflate(STRONG_NEAR),
                z -> z.isAlive() && !z.kind().world() && z.getTags().contains(HotZoneFight.TAG) && !z.getTags().contains(SEEN))) {
            if (!z.hasLineOfSight(p)) continue;
            z.addTag(SEEN);
            RIPPLED.put(p.getUUID(), now);
            HotZonePayload.send(p, HotZonePayload.GREEN, z.getEyePosition(), 0);
            return;
        }
    }

    /** A blighted screamer of a zone lets go: red ripples for everybody close. */
    public static void screamed(ServerLevel level, BlightedZombie z) {
        if (!z.getTags().contains(HotZoneFight.TAG)) return;
        for (ServerPlayer p : level.players()) if (p.distanceToSqr(z) < SCREAM_NEAR * SCREAM_NEAR) HotZonePayload.send(p, HotZonePayload.RED, z.getEyePosition(), 0);
    }

    static void towerEmpty(ServerLevel level, HotZone zone) { tell(level, zone, Component.translatable(zone.bunker ? "message.alekseyshordes.hot_zone.bunker_empty" : "message.alekseyshordes.hot_zone.tower_empty")); }

    static void cleared(ServerLevel level, HotZone zone) {
        tell(level, zone, Component.translatable("message.alekseyshordes.hot_zone.cleared", zone.name));
        if (!zone.shows()) pulse(level, zone);
    }

    /** Its energy has become the portal: one green ripple from there. */
    public static void portalOpen(ServerLevel level, HotZone zone) {
        BlockPos at = zone.portal();
        tell(level, zone, Component.translatable(zone.bunker ? "message.alekseyshordes.arena.open_bunker" : "message.alekseyshordes.arena.open", at.getX(), at.getY(), at.getZ()));
        for (ServerPlayer p : level.players()) if (zone.distance(p.getX(), p.getZ()) < CLEARED_NEAR) HotZonePayload.send(p, HotZonePayload.GREEN, at.getCenter(), 0);
    }

    /** The miniboss is dead: the zone is over for those outside. */
    public static void beaten(ServerLevel level, HotZone zone) {
        tell(level, zone, Component.translatable("message.alekseyshordes.arena.beaten", zone.name));
        if (HotZoneConfig.LOOK_UNTIL_BOSS.get()) pulse(level, zone);
    }

    /** Back from a won fight: they see the last of the zone, and the pulse that ends it ({@link #update} takes it away). */
    public static void comesBack(ServerPlayer p, HotZone zone) {
        if (!HotZoneConfig.LOOK_UNTIL_BOSS.get() || zone.distance(p.getX(), p.getZ()) >= CLEARED_NEAR) return;
        HotZonePayload.send(p, HotZonePayload.ZONE, new Vec3(zone.x + 0.5, 0, zone.z + 0.5), zone.radius());
        SHOWN.put(p.getUUID(), new Shown(zone, zone.radius()));
        HotZonePayload.send(p, HotZonePayload.PULSE, p.position(), 0);
    }

    private static void pulse(ServerLevel level, HotZone zone) {
        for (ServerPlayer p : level.players()) {
            double far = zone.distance(p.getX(), p.getZ());
            if (far >= CLEARED_NEAR) continue;
            // from the middle of the zone, but close enough to be seen wherever they stand
            Vec3 middle = new Vec3(zone.x + 0.5, p.getY(), zone.z + 0.5);
            HotZonePayload.send(p, HotZonePayload.PULSE, far <= PULSE_NEAR ? middle : p.position().add(middle.subtract(p.position()).scale(PULSE_NEAR / far)), 0);
        }
    }

    private static void tell(ServerLevel level, HotZone zone, Component text) {
        for (ServerPlayer p : level.players()) if (zone.distance(p.getX(), p.getZ()) < CLEARED_NEAR) p.sendSystemMessage(text);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
        RIPPLED.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer p) BARS.values().forEach(b -> b.removePlayer(p));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SHOWN.clear();
        RIPPLED.clear();
        BARS.clear();
    }
}

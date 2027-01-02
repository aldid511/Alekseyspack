package dev.aleksey.hordes.hotzone.arena;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.hotzone.HotZone;
import dev.aleksey.hordes.hotzone.HotZoneClearedEvent;
import dev.aleksey.hordes.hotzone.HotZoneConfig;
import dev.aleksey.hordes.hotzone.HotZoneView;
import dev.aleksey.hordes.hotzone.HotZones;
import dev.aleksey.hordes.swarm.Senses;
import dev.aleksey.survival.body.Body;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Behind the portal of a cleared hot zone: a hall of its own with a miniboss ({@link OutriderEntity}).
 * <ul>
 * <li>Standing in the portal for a few seconds takes you in. Inside there is no way out until the miniboss is dead.
 * <li>The fight belongs to whoever is inside. When nobody alive is left in there, it starts over from nothing.
 * <li>Dying inside costs everything you carried.
 * <li>Nobody gets stuck: who logs in inside an arena (after a logout, a crash or a restart) comes out at the portal with
 * everything they had, and a miniboss that is gone without dying comes back.
 * </ul>
 * Only whether the portal is open and the miniboss beaten is saved, with the zone. A fight is not: after a restart nobody is inside.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class Arenas {
    public static final ResourceKey<Level> ARENA = ResourceKey.create(Registries.DIMENSION, AlekseysHordes.id("arena"));
    private static final int KEEP_EVERY = 40, OUT_TICKS = 20, MOST_CRATES = 4;

    enum Stage { EMPTY, COUNTDOWN, FIGHT, WON }

    /** One fight, as long as somebody is in there. */
    private static final class Fight {
        Stage stage = Stage.EMPTY;
        int ticks, most;
        @Nullable OutriderEntity boss;
        final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.alekseyshordes.outrider"), BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.PROGRESS);
    }

    private static final Map<Integer, Fight> FIGHTS = new HashMap<>();
    /** How long a player has been standing in a portal, and when they were last seen in it. */
    private static final Map<UUID, long[]> ENTERING = new HashMap<>();

    private Arenas() {}

    public static boolean inside(Entity e) { return e.level().dimension() == ARENA; }

    /** The zone whose arena this spot is in, or null. */
    @Nullable
    public static HotZone zoneOf(ServerLevel level, double x) { return level.dimension() == ARENA ? zone(level.getServer(), ArenaRoom.zoneAt(x)) : null; }

    @Nullable
    private static HotZone zone(MinecraftServer server, int id) {
        for (HotZone z : HotZones.get(server).all()) if (z.id == id) return z;
        return null;
    }

    // ---- the portal -------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (level.dimension() == ARENA) tickArena(level);
        else if (level.dimension() == Level.OVERWORLD && level.getGameTime() % KEEP_EVERY == 27) {
            for (HotZone z : List.copyOf(HotZones.get(level.getServer()).all())) {
                if (!z.cleared()) continue;
                if (z.portal() == null) open(level, z);
                else if (level.isLoaded(z.portal())) Portals.keep(level, z.portal(), !z.beaten());
            }
        }
    }

    @SubscribeEvent
    public static void onCleared(HotZoneClearedEvent event) { open(event.level, event.zone); }

    /** Opens the portal of a cleared zone. Called when its last zombie dies, and for zones cleared before there were portals. */
    public static void open(ServerLevel level, HotZone zone) {
        BlockPos at = zone.portal() != null ? zone.portal() : Portals.spot(level, zone);
        zone.openPortal(at);
        HotZones.get(level.getServer()).setDirty();
        Portals.open(level, at, true);
        HotZoneView.portalOpen(level, zone);
    }

    /** Takes the portal away and ends the fight behind it: the zone starts over. */
    public static void close(ServerLevel overworld, HotZone zone) {
        ServerLevel arena = overworld.getServer().getLevel(ARENA);
        if (arena != null) {
            for (ServerPlayer p : List.copyOf(arena.players())) if (ArenaRoom.zoneAt(p.getX()) == zone.id) sendHome(p);
            reset(arena, zone.id);
        }
        if (zone.portal() == null) return;
        overworld.getChunk(zone.portal());
        Portals.remove(overworld, zone.portal());
    }

    /** Every tick a player stands in one. */
    static void inRift(ServerPlayer p) {
        if (p.isSpectator() || !p.isAlive() || p.isPassenger()) return;
        long now = p.serverLevel().getGameTime();
        long[] since = ENTERING.computeIfAbsent(p.getUUID(), q -> new long[] {now, now});
        if (since[1] == now && since[0] != now) return; // more than one block of it
        if (now - since[1] > 5) since[0] = now;
        since[1] = now;
        boolean out = inside(p);
        int need = out ? OUT_TICKS : HotZoneConfig.ENTER_SECONDS.get() * 20;
        long left = need - (now - since[0]);
        if (left > 0) {
            if (!out && left % 10 == 0) p.displayClientMessage(Component.translatable(costsGear(p) ? "message.alekseyshordes.arena.entering" : "message.alekseyshordes.arena.entering_kept",
                    (left + 19) / 20).withStyle(ChatFormatting.GREEN), true);
            return;
        }
        ENTERING.remove(p.getUUID());
        if (out) sendHome(p);
        else for (HotZone z : HotZones.get(p.server).all()) if (z.portal() != null && !z.beaten() && z.portal().closerToCenterThan(p.position(), 8)) enter(p, z);
    }

    private static boolean costsGear(ServerPlayer p) {
        return HotZoneConfig.DEATH_COSTS_GEAR.get() && !p.serverLevel().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
    }

    public static void enter(ServerPlayer p, HotZone zone) {
        ServerLevel arena = p.server.getLevel(ARENA);
        if (arena == null) return;
        if (fight(zone.id).stage == Stage.EMPTY) ArenaRoom.build(arena, zone.id);
        Vec3 at = ArenaRoom.entrance(zone.id);
        p.stopRiding();
        p.teleportTo(arena, at.x, at.y, at.z, 180f, 0f);
        p.fallDistance = 0;
        arena.playSound(null, p.blockPosition(), SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.4f, 0.8f);
    }

    /** Out of an arena, to its portal. Without one (the zone is gone) to the spawn of the world. */
    public static void sendHome(ServerPlayer p) {
        ServerLevel over = p.server.overworld();
        HotZone zone = zone(p.server, ArenaRoom.zoneAt(p.getX()));
        Vec3 to;
        if (zone != null && zone.portal() != null) {
            over.getChunk(zone.portal());
            Portals.keep(over, zone.portal(), !zone.beaten());
            to = Portals.before(over, zone.portal());
        } else {
            BlockPos spawn = over.getSharedSpawnPos();
            over.getChunk(spawn);
            to = over.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, spawn).getBottomCenter();
        }
        p.stopRiding();
        p.teleportTo(over, to.x, to.y, to.z, 0f, 0f);
        p.fallDistance = 0;
        if (zone != null && zone.beaten()) HotZoneView.comesBack(p, zone);
    }

    /** Where in the overworld the door of the arena is that this player stands in, or null. */
    @Nullable
    public static BlockPos door(ServerPlayer p) {
        HotZone zone = inside(p) ? zone(p.server, ArenaRoom.zoneAt(p.getX())) : null;
        return zone == null ? null : zone.portal();
    }

    // ---- the fight --------------------------------------------------------------------------------------

    private static Fight fight(int zone) { return FIGHTS.computeIfAbsent(zone, z -> new Fight()); }

    private static List<ServerPlayer> alive(ServerLevel arena, int zone) {
        return Senses.players(arena).stream().filter(p -> p.isAlive() && !p.isSpectator() && ArenaRoom.zoneAt(p.getX()) == zone).toList();
    }

    private static void tickArena(ServerLevel arena) {
        for (ServerPlayer p : Senses.players(arena)) if (zone(arena.getServer(), ArenaRoom.zoneAt(p.getX())) != null) fight(ArenaRoom.zoneAt(p.getX()));
        for (Map.Entry<Integer, Fight> e : Map.copyOf(FIGHTS).entrySet()) {
            HotZone zone = zone(arena.getServer(), e.getKey());
            if (zone != null) tick(arena, zone, e.getValue());
        }
        // fell or glitched out of the hall: back to the door of it
        for (ServerPlayer p : List.copyOf(arena.players())) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
            int id = ArenaRoom.zoneAt(p.getX());
            if (zone(arena.getServer(), id) == null) sendHome(p);
            else if (!ArenaRoom.box(id).contains(p.position())) {
                Vec3 at = ArenaRoom.entrance(id);
                p.teleportTo(at.x, at.y, at.z);
                p.fallDistance = 0;
            }
        }
    }

    private static void tick(ServerLevel arena, HotZone zone, Fight f) {
        List<ServerPlayer> here = alive(arena, zone.id);
        for (ServerPlayer p : List.copyOf(f.bar.getPlayers())) if (!here.contains(p)) f.bar.removePlayer(p);
        if (here.isEmpty()) {
            if (f.stage != Stage.EMPTY) reset(arena, zone.id);
            return;
        }
        switch (f.stage) {
            case EMPTY -> {
                ArenaRoom.build(arena, zone.id);
                if (zone.beaten()) { // only by command, or too late: nothing to fight, and the way out is open
                    won(arena, zone, f, 0);
                    return;
                }
                f.boss = summon(arena, zone.id);
                if (f.boss == null) return;
                f.stage = Stage.COUNTDOWN;
                f.ticks = HotZoneConfig.COUNTDOWN.get() * 20;
                f.most = 0;
            }
            case COUNTDOWN -> {
                if (f.ticks % 20 == 0 && f.ticks > 0) for (ServerPlayer p : here)
                    p.displayClientMessage(Component.translatable("message.alekseyshordes.arena.countdown", f.ticks / 20).withStyle(ChatFormatting.RED), true);
                if (gone(f.boss)) f.stage = Stage.EMPTY;
                else if (--f.ticks <= 0) begin(f, here);
            }
            case FIGHT -> {
                if (f.boss != null && f.boss.isDeadOrDying()) {
                    beaten(arena, zone, f, here);
                    return;
                }
                if (gone(f.boss)) { // taken away by something, not killed: start over, or nobody gets out
                    f.stage = Stage.EMPTY;
                    return;
                }
                if (here.size() > f.most) f.boss.scaleTo(f.most = here.size());
                for (ServerPlayer p : here) f.bar.addPlayer(p);
                f.bar.setProgress(f.boss.getHealth() / f.boss.getMaxHealth());
            }
            case WON -> { }
        }
    }

    private static boolean gone(@Nullable OutriderEntity boss) { return boss == null || boss.isRemoved() || boss.isDeadOrDying(); }

    @Nullable
    private static OutriderEntity summon(ServerLevel arena, int zone) {
        OutriderEntity boss = ModEntities.OUTRIDER.get().create(arena);
        if (boss == null) return null;
        Vec3 at = ArenaRoom.bossSpot(zone);
        boss.moveTo(at.x, at.y, at.z, 0f, 0f);
        boss.setYHeadRot(0f);
        boss.setYBodyRot(0f);
        boss.middle = ArenaRoom.middle(zone).getBottomCenter();
        boss.scaleTo(1);
        return arena.addFreshEntity(boss) ? boss : null;
    }

    private static void begin(Fight f, List<ServerPlayer> here) {
        f.stage = Stage.FIGHT;
        f.boss.wakeUp();
        for (ServerPlayer p : here) p.sendSystemMessage(Component.translatable("message.alekseyshordes.arena.begin").withStyle(ChatFormatting.GREEN));
    }

    private static void beaten(ServerLevel arena, HotZone zone, Fight f, List<ServerPlayer> here) {
        zone.beat();
        HotZones.get(arena.getServer()).setDirty();
        for (ServerPlayer p : here) {
            Body body = Body.of(p);
            if (body.down()) dev.aleksey.survival.body.Down.standUp(p, body, p.getMaxHealth() / 2); // won is won
            p.sendSystemMessage(Component.translatable("message.alekseyshordes.arena.won").withStyle(ChatFormatting.GREEN));
            p.giveExperiencePoints(HotZoneConfig.BOSS_XP.get());
            dev.aleksey.hordes.blight.Blight.reward(p);
        }
        ServerLevel over = arena.getServer().overworld();
        if (zone.portal() != null && over.isLoaded(zone.portal())) Portals.keep(over, zone.portal(), false);
        HotZoneView.beaten(over, zone);
        won(arena, zone, f, HotZoneConfig.CRATES.get() ? Math.min(MOST_CRATES, Math.max(1, f.most)) : 0);
    }

    private static void won(ServerLevel arena, HotZone zone, Fight f, int crates) {
        f.stage = Stage.WON;
        f.bar.removeAllPlayers();
        ArenaRoom.reward(arena, zone.id, crates);
        arena.playSound(null, ArenaRoom.middle(zone.id), SoundEvents.END_PORTAL_SPAWN, SoundSource.BLOCKS, 2f, 1.2f);
    }

    /** As if nobody had been there. What lies around in it is gone. */
    private static void reset(ServerLevel arena, int zone) {
        Fight f = FIGHTS.remove(zone);
        if (f != null) {
            f.bar.removeAllPlayers();
            if (f.boss != null) f.boss.discard();
        }
        arena.getChunk(ArenaRoom.middle(zone));
        ArenaRoom.build(arena, zone);
        for (Entity e : arena.getEntities((Entity) null, ArenaRoom.box(zone), e -> !(e instanceof Player))) e.discard();
    }

    // ---- dying, leaving, building -----------------------------------------------------------------------

    /** After everybody who adds drops, before the body that would keep them. The Home Block is already safe by then. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !inside(p)) return;
        BlockPos door = door(p);
        if (!HotZoneConfig.DEATH_COSTS_GEAR.get() && door != null) {
            ServerLevel over = p.server.overworld();
            over.getChunk(door);
            Vec3 at = Portals.before(over, door);
            for (ItemEntity drop : event.getDrops()) {
                ItemEntity saved = new ItemEntity(over, at.x, at.y + 0.3, at.z, drop.getItem().copy());
                saved.setUnlimitedLifetime();
                over.addFreshEntity(saved);
            }
        } else if (!event.getDrops().isEmpty()) p.sendSystemMessage(Component.translatable("message.alekseyshordes.arena.gear_lost").withStyle(ChatFormatting.RED));
        event.getDrops().clear();
    }

    /** They were inside when they left, or when the server stopped. Whoever still fights in there goes on without them. */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !inside(p) || !p.isAlive()) return;
        sendHome(p);
        p.sendSystemMessage(Component.translatable("message.alekseyshordes.arena.logged_out").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ENTERING.remove(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer p) FIGHTS.values().forEach(f -> f.bar.removePlayer(p));
    }

    /** Nobody builds themselves a safe spot. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != ARENA || event.getEntity() instanceof Player p && p.isCreative()) return;
        event.setCanceled(true);
        if (event.getEntity() instanceof Player p) p.displayClientMessage(Component.translatable("message.alekseyshordes.arena.no_building").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FIGHTS.clear();
        ENTERING.clear();
    }

    // ---- for the commands -------------------------------------------------------------------------------

    /** Starts the fight at once if somebody is inside. */
    static String start(ServerLevel arena, HotZone zone) {
        List<ServerPlayer> here = alive(arena, zone.id);
        Fight f = fight(zone.id);
        if (here.isEmpty()) return "Nobody is inside. Go in first: /hordezone portal enter";
        if (f.stage == Stage.EMPTY) tick(arena, zone, f);
        if (f.stage == Stage.COUNTDOWN) begin(f, here);
        return describe(arena, zone);
    }

    /** From the start, with whoever is inside. */
    static String again(ServerLevel arena, HotZone zone) {
        zone.openPortal(zone.portal());
        HotZones.get(arena.getServer()).setDirty();
        reset(arena, zone.id);
        return "The fight starts over.";
    }

    @Nullable
    static OutriderEntity boss(HotZone zone) { return fight(zone.id).boss; }

    static String describe(ServerLevel arena, HotZone zone) {
        Fight f = fight(zone.id);
        String boss = gone(f.boss) ? "no miniboss" : f.boss.describe();
        BlockPos at = zone.portal();
        return "Arena of " + zone.name + ": " + (at == null ? "no portal" : "portal at " + at.getX() + " " + at.getY() + " " + at.getZ()) + (zone.beaten() ? ", miniboss beaten" : "")
                + ", " + f.stage + ", players " + alive(arena, zone.id).size() + ", " + boss + ".";
    }
}

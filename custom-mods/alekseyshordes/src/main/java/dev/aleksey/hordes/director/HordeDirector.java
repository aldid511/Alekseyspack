package dev.aleksey.hordes.director;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.hud.HordeStatusPayload;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.story.Hardcore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The horde night director (design: docs/HORDE-NIGHT.md). The first night comes on day 21, then every 7 days: warning the evening
 * before, queue of Blighted mobs per team spawned around the team's Home Block (live cap per team), leftovers burn at
 * dawn, survivors get a congratulation. Week, tier and class shares come from {@link NightPlan}.
 * Which mob a class sends (campaign mix and endless ladders) is in {@link HordeUnits}.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HordeDirector {
    public static final String TAG = "horde_night";
    private static final String TEAM_PREFIX = "ah_team:";
    /** Persistent data key on horde mobs: the week they spawned in. */
    public static final String WEEK_KEY = "ah_week";
    private static final int PASS_EVERY = 20;
    private static final int SPAWN_EVERY = 40;
    /** Spawn events per pass; one squad (5-10 mobs by tier) counts as one event. */
    /** No horde mob spawns closer than this to any Home Block or refractory. */
    private static final int SPAWN_RING_MAX = 84;
    /** How far below the base a squad is put, unless there is nowhere else. */
    private static final int MAX_BELOW = 40;
    private static final int DAWN_TOD = 23000;
    private static final int DUSK_TOD = 13000;
    /** Skies are still bright at 13000, and zombies burn in daylight, so the night itself starts later. */
    public static final int NIGHT_TOD = 14000;
    /** Horde mobs glow so they can be seen (and counted) through walls while testing. */
    private static final int DAWN_BURN_TICKS = 600;
    /** Ticks after a world load before "no horde mobs left" is believed. */
    private static final int LOAD_GRACE = 400;

    private static long burnUntil = -1;
    private static final Map<UUID, HordeStatusPayload> LAST_SENT = new HashMap<>();

    private HordeDirector() {}

    // ---- tick ---------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        long gt = level.getGameTime();
        MinecraftServer server = level.getServer();
        HordeState st = HordeState.get(server);
        if (st.loadedAt < 0) { st.loadedAt = gt; burnUntil = -1; holdAnnounced = false; LAST_SENT.clear(); st.touch(); }
        if (burnUntil > gt && gt % PASS_EVERY == 0) burnLeftovers(level);
        if (gt % PASS_EVERY != 0) return;
        sendHud(level, st);
        updateAiInfo(level);
        HordeUnits.removeStrayMounts(level);
        if (!st.enabled) return;

        long dayTime = level.getDayTime();
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;

        if (st.night) {
            if (!holdAnnounced) { holdProgressGt = gt; holdLowest = Integer.MAX_VALUE; }
            else {
                int left = remaining(level, st);
                if (left < holdLowest) { holdLowest = left; holdProgressGt = gt; }
            }
            // Safety: stop holding after 20 minutes in which the horde did not shrink (e.g. a squad that cannot find
            // ground to spawn on). A big horde may take much longer than that in total.
            boolean pending = DirectorConfig.holdNight() && !teams(level).isEmpty() && tod >= DAWN_TOD - 200 && day == st.nightDay
                    && (!holdAnnounced || gt - holdProgressGt < HOLD_STALL) && hordePending(level, st);
            if (pending) {
                // The night holds until the horde is dead: keep the clock just before dawn.
                level.setDayTime(day * 24000L + DAWN_TOD - 200);
                if (!holdAnnounced) { holdAnnounced = true; broadcast(server, Component.literal("The night will not end until the horde is dead.").withStyle(ChatFormatting.DARK_RED)); }
            }
            if (st.spawned && gt - st.nightStart > 400 && day == st.nightDay && !hordePending(level, st)) {
                // The last horde mob is dead and nothing is left to spawn: the night is won right now.
                holdAnnounced = false;
                broadcast(server, Component.literal("Horde cleared! Week " + st.week + " survived.").withStyle(ChatFormatting.GREEN));
                endNight(level, st);
                if (tod < DAWN_TOD) level.setDayTime(day * 24000L + DAWN_TOD);
                return;
            }
            if (day > st.nightDay || (tod >= DAWN_TOD && !pending)) { holdAnnounced = false; endNight(level, st); }
            else {
                extinguish(level);
                keepLoaded(level);
                if (gt % 100 == 0) rescueStranded(level);
                if (gt % SPAWN_EVERY == 0) spawnPass(level, st);
                if (gt % 20 == 0) march(level);
                if (gt % 100 == 0) hunt(level);
            }
            return;
        }
        if (day > st.nightDay) { st.nightDay = day; st.touch(); } // slept or time-set past the night
        // The quiet weeks have no horde night to count them, so the days left do.
        if (NightPlan.isQuiet(st.week)) {
            int week = (int) Math.max(1, NightPlan.FIRST_WEEK - (st.nightDay - day) / HordeState.DAYS_PER_WEEK);
            if (week != st.week) { st.week = week; st.touch(); }
        }
        if (day == st.nightDay - 1 && tod >= DUSK_TOD && st.warnedFor != st.nightDay) warn(server, st);
        if (day == st.nightDay && tod >= NIGHT_TOD && tod < DAWN_TOD) {
            Hardcore.begin(st);
            startNight(level, st);
            Hardcore.warnHomeless(server, st);
        }
    }

    // ---- phases -------------------------------------------------------------------------------------------

    public static void warn(MinecraftServer server, HordeState st) {
        st.warnedFor = st.nightDay;
        st.touch();
        String theme = NightPlan.theme(st.week, server.overworld().getSeed());
        broadcast(server, Component.literal("A horde is coming tomorrow night: week " + st.week + ", \"" + theme
                + "\" (about " + NightPlan.count(st.week) + " mobs per base). You have a day to prepare your defenses.")
                .withStyle(ChatFormatting.GOLD));
    }

    public static void startNight(ServerLevel level, HordeState st) {
        MinecraftServer server = level.getServer();
        st.night = true;
        st.touch();
        st.resetNight();
        st.nightStart = level.getGameTime();
        int total = NightPlan.count(st.week);
        for (UUID team : teams(level).keySet()) st.queue.put(team, total);
        moon(server, "blood_moon");
        String theme = NightPlan.theme(st.week, level.getSeed());
        broadcast(server, Component.literal("The blood moon rises. Week " + st.week + ": \"" + theme + "\".")
                .withStyle(ChatFormatting.DARK_RED));
    }

    public static void endNight(ServerLevel level, HordeState st) {
        MinecraftServer server = level.getServer();
        int survived = st.week;
        st.night = false;
        DefenseRegistry reg = DefenseRegistry.get(server);
        boolean any = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (reg.hasLost(p.getUUID())) continue;
            any = true;
            p.sendSystemMessage(Component.literal("Dawn breaks. Week " + survived + " survived, well done!")
                    .withStyle(ChatFormatting.GREEN));
            report(p, st);
            if (st.spawned) Milestones.grant(p, "night_" + NightPlan.nightNumber(survived));
        }
        if (!any) broadcast(server, Component.literal("Dawn breaks. Nobody is left standing.").withStyle(ChatFormatting.GRAY));
        st.resetNight();
        burnUntil = level.getGameTime() + DAWN_BURN_TICKS;
        moon(server, "default");
        burnLeftovers(level);
        st.week++;
        long day = level.getDayTime() / 24000L;
        st.nightDay = Math.max(st.nightDay + HordeState.DAYS_PER_WEEK, day + 1);
        st.touch();
    }

    /**
     * Sets Enhanced Celestials' moon. Its own random blood moons are
     * practically off (kubejs/data/enhancedcelestials), so red means horde. The blood moon keeps a tiny non-zero chance:
     * at 0 Enhanced Celestials drops it from the overworld's events and this command throws. */
    private static void moon(MinecraftServer server, String event) {
        if (!net.neoforged.fml.ModList.get().isLoaded("enhancedcelestials")) return;
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),
                "enhancedcelestials setLunarEvent enhancedcelestials:" + event);
    }

    /** Dawn report: the team's kills and what each defense block took. */
    private static void report(ServerPlayer p, HordeState st) {
        UUID id = p.getUUID();
        p.sendSystemMessage(Component.literal("Horde mobs killed: " + st.kills.getOrDefault(id, 0)).withStyle(ChatFormatting.GRAY));
        Map<String, Integer> taken = st.damage.getOrDefault(id, Map.of());
        if (taken.isEmpty()) {
            p.sendSystemMessage(Component.literal("Your defense blocks took no damage.").withStyle(ChatFormatting.GRAY));
            return;
        }
        taken.forEach((kindId, amount) -> {
            DefenseKind kind = DefenseKind.byId(kindId);
            Component name = kind == null ? Component.literal(kindId) : Component.translatable("block.alekseyshordes." + kind.blockId());
            p.sendSystemMessage(Component.literal("  ").append(name).append(" took " + amount + " damage").withStyle(ChatFormatting.GRAY));
        });
    }

    /** Called by a defense block when it is hit, for the dawn report. */
    public static void recordDefenseDamage(MinecraftServer server, UUID owner, DefenseKind kind, int amount) {
        HordeState st = HordeState.get(server);
        if (!st.night || owner == null) return;
        st.damage.computeIfAbsent(owner, k -> new java.util.TreeMap<>()).merge(kind.id(), amount, Integer::sum);
        st.touch();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof BlightedZombie z) || !(z.level() instanceof ServerLevel level) || !z.getTags().contains(TAG)) return;
        HordeState st = HordeState.get(level.getServer());
        if (!st.night) return;
        for (String t : z.getTags()) {
            if (!t.startsWith(TEAM_PREFIX)) continue;
            try { st.kills.merge(UUID.fromString(t.substring(TEAM_PREFIX.length())), 1, Integer::sum); } catch (IllegalArgumentException ignored) {}
        }
        st.touch();
    }

    /** From dusk of the horde day until the night is over. */
    public static boolean hordeTonight(net.minecraft.server.MinecraftServer server, long dayTime) {
        HordeState st = HordeState.get(server);
        boolean tonight = dayTime / 24000L == st.nightDay && dayTime % 24000L >= 12000 && dayTime % 24000L < DAWN_TOD;
        return st.enabled && (st.night || tonight);
    }

    /**
     * Zombies near the bed don't stop anyone lying down: a hit wakes the sleeper, and if nothing reaches them in time the
     * night skips. Runs first, so the refusals below and for a boss call still see a bed with no other problem.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onSleepNearMonsters(CanPlayerSleepEvent event) {
        if (event.getProblem() == Player.BedSleepingProblem.NOT_SAFE) event.setProblem(null);
    }

    /** Nobody sleeps through a horde night: beds refuse from dusk of the horde day until the night is over. */
    @SubscribeEvent
    public static void onSleep(CanPlayerSleepEvent event) {
        ServerPlayer p = event.getEntity();
        if (p.level().dimension() != Level.OVERWORLD) return;
        if (!hordeTonight(p.server, p.level().getDayTime())) return;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        p.displayClientMessage(Component.literal("You can't sleep tonight. The horde is coming.").withStyle(ChatFormatting.RED), true);
    }

    /** A returning player's screen starts empty, so the next HUD update must be sent even if nothing changed. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
    }

    /**
     * Drives horde mobs home from far away: route searches are capped by follow range (about 30 blocks), so a mob
     * 70 blocks out would stand still. Idle mobs with no target walk to a waypoint 24 blocks toward their team's
     * Home Block; once a defense block is in range the breach and swarm AI take over.
     */
    private static void march(ServerLevel level) {
        Map<UUID, BlockPos> teams = teams(level);
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            net.minecraft.world.entity.LivingEntity tg = z.getTarget();
            // never re-issue a path that is still being walked: restarting navigation every second made mobs stutter
            if ((tg != null && z.distanceToSqr(tg) < 20 * 20) || walking(z)) continue;
            BlockPos home = homeOf(z, teams);
            if (home == null) continue;
            // In the breach goal's range the BreachGoal walks the mob itself; the director only steps in beyond it. Both
            // steering the same navigator made mobs stutter. Asked, not measured again here: when the two measured the
            // distance differently, mobs far above or below the Home Block belonged to neither and stood still.
            if (dev.aleksey.hordes.breach.BreachGoal.defenseInRange(level, z) != null) continue;
            home = nearestDefense(level, z, home);
            double dx = home.getX() + 0.5 - z.getX(), dz = home.getZ() + 0.5 - z.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist < 14) continue;
            double step = Math.min(40, dist - 8);
            int wx = (int) Math.floor(z.getX() + dx / dist * step), wz = (int) Math.floor(z.getZ() + dz / dist * step);
            if (level.getChunkSource().getChunkNow(wx >> 4, wz >> 4) == null) continue;
            int wy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
            z.getNavigation().moveTo(wx + 0.5, wy, wz + 0.5, 1.0);
        }
    }

    /** How near a mob has to be to a player without a base to be told where they are. */
    private static final int HUNT_RANGE = 48;

    /** Without a Home Block the horde comes for the player: mobs that got close know where they are, and break in. */
    private static void hunt(ServerLevel level) {
        DefenseRegistry reg = DefenseRegistry.get(level.getServer());
        for (ServerPlayer p : level.players()) {
            if (p.isCreative() || p.isSpectator() || reg.hasLost(p.getUUID()) || !reg.ownedBy(p.getUUID()).isEmpty()) continue;
            String team = TEAM_PREFIX + p.getUUID();
            for (BlightedZombie z : level.getEntitiesOfClass(BlightedZombie.class, p.getBoundingBox().inflate(HUNT_RANGE), m -> isHorde(m) && m.getTags().contains(team))) {
                ((dev.aleksey.hordes.swarm.SwarmMob) z).ah$setSeen(level.getGameTime(), p.blockPosition());
            }
        }
    }

    private static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> NIGHT_TICKET =
            net.minecraft.server.level.TicketType.create("alekseyshordes_night",
                    java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 100);

    /**
     * Keeps the land around each loaded base running during the night, spawn ring included. Without it a zombie that
     * spawned outside the player's simulation distance is frozen where it stands, and holds the night open.
     */
    private static void keepLoaded(ServerLevel level) {
        int chunks = (SPAWN_RING_MAX >> 4) + 1;
        for (BlockPos home : teams(level).values()) {
            net.minecraft.world.level.ChunkPos c = new net.minecraft.world.level.ChunkPos(home);
            if (level.getChunkSource().getChunkNow(c.x, c.z) == null) continue;
            level.getChunkSource().addRegionTicket(NIGHT_TICKET, c, chunks + 2, c); // +2: mobs move in the outermost chunk too
        }
    }

    /** Persistent data: where a horde mob was when it last got anywhere, and when that was. */
    private static final String STAND_X = "ah_stand_x", STAND_Z = "ah_stand_z", STAND_SINCE = "ah_stand_since";
    /** Ticks without getting anywhere before a far-off mob is moved, how far off that is, and how near no player may be. */
    private static final int STRANDED_TICKS = 1200, DIGGING_TICKS = 3600, STRANDED_DIST = 40, UNSEEN = 32;

    /**
     * Last resort, so a night never waits for a zombie that can't get out of where it is (a pit, an islet): one that is
     * far from the base, fights nobody and has not moved 4 blocks in a minute (3 minutes if it is digging) starts over
     * from another place in the spawn ring. Not while a player is close to it.
     */
    private static void rescueStranded(ServerLevel level) {
        Map<UUID, BlockPos> teams = teams(level);
        List<BlockPos> safe = defenses(level);
        long now = level.getGameTime();
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            BlockPos home = homeOf(z, teams);
            if (home == null) continue;
            home = nearestDefense(level, z, home);
            var data = z.getPersistentData();
            boolean moved = !data.contains(STAND_SINCE) || Math.hypot(z.getX() - data.getDouble(STAND_X), z.getZ() - data.getDouble(STAND_Z)) > 4;
            boolean busy = z.getTarget() != null || Math.hypot(z.getX() - home.getX(), z.getZ() - home.getZ()) < STRANDED_DIST;
            if (moved || busy) {
                data.putDouble(STAND_X, z.getX());
                data.putDouble(STAND_Z, z.getZ());
                data.putLong(STAND_SINCE, now);
                continue;
            }
            boolean digging = now - data.getLong(dev.aleksey.hordes.breach.BreachGoal.WORKED) < 200;
            if (now - data.getLong(STAND_SINCE) < (digging ? DIGGING_TICKS : STRANDED_TICKS) || level.hasNearbyAlivePlayer(z.getX(), z.getY(), z.getZ(), UNSEEN)) continue;
            BlockPos to = findSpawn(level, home, safe, level.getRandom(), Double.NaN);
            if (to == null) continue;
            data.remove(STAND_SINCE);
            // Its squad is elsewhere: it plans its own way from the new place.
            for (String t : new ArrayList<>(z.getTags())) if (t.startsWith(dev.aleksey.hordes.breach.SquadPlans.PREFIX)) z.removeTag(t);
            z.goalSelector.getAvailableGoals().forEach(g -> { if (g.isRunning()) g.stop(); });
            z.getNavigation().stop();
            z.getRootVehicle().teleportTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
            com.mojang.logging.LogUtils.getLogger().info("Horde mob {} was stranded, moved it to {}", z.getId(), to.toShortString());
        }
    }

    /** The blocks no horde mob spawns near: Home Blocks and the refractories that are lit. */
    private static List<BlockPos> defenses(ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        DefenseRegistry reg = DefenseRegistry.get(level.getServer());
        for (DefenseRegistry.Entry en : reg.entries()) {
            if (en.dimension().equals(level.dimension()) && dev.aleksey.hordes.defense.Refractories.lit(reg, en)) out.add(en.pos());
        }
        return out;
    }

    /** The base of the team this mob was sent against, or null. */
    private static BlockPos homeOf(BlightedZombie z, Map<UUID, BlockPos> teams) {
        BlockPos home = null;
        for (String t : z.getTags()) {
            if (!t.startsWith(TEAM_PREFIX)) continue;
            try { home = teams.get(UUID.fromString(t.substring(TEAM_PREFIX.length()))); } catch (IllegalArgumentException ignored) {}
        }
        return home;
    }

    /** True while the mob is mid-path; the next waypoint is issued when under 4 path nodes remain, so it never pauses. */
    private static boolean walking(BlightedZombie z) {
        var path = z.getNavigation().getPath();
        if (z.getNavigation().isDone() || path == null) return false;
        return path.getNodeCount() - path.getNextNodeIndex() > 3;
    }

    /** The mob's team defense (Home Block or refractory) closest to it, so every mob is drawn to the nearest one at any range. */
    private static BlockPos nearestDefense(ServerLevel level, BlightedZombie z, BlockPos fallback) {
        BlockPos best = fallback;
        double bd = fallback.distSqr(z.blockPosition());
        DefenseRegistry reg = DefenseRegistry.get(level.getServer());
        for (DefenseRegistry.Entry e : reg.entries()) {
            if (!e.dimension().equals(level.dimension()) || reg.hasLost(e.owner())) continue;
            if (!z.getTags().contains(TEAM_PREFIX + e.owner())) continue;
            double d = e.pos().distSqr(z.blockPosition());
            if (d < bd) { bd = d; best = e.pos(); }
        }
        return best;
    }

    private static boolean holdAnnounced;
    /** While the night is held: the fewest horde mobs left so far, and the game time that number last went down. */
    private static int holdLowest;
    private static long holdProgressGt;
    private static final int HOLD_STALL = 24000;

    /** Horde mobs still alive, or still waiting to spawn. */
    private static boolean hordePending(ServerLevel level, HordeState st) {
        if (level.getGameTime() - st.loadedAt < LOAD_GRACE) return true; // the horde's chunks may still be loading
        return remaining(level, st) > 0;
    }

    /** Horde mobs waiting to spawn plus those alive, all teams, without den raiders. */
    private static int remaining(ServerLevel level, HordeState st) {
        return queued(st) + level.getEntities(EntityTypeTest.forClass(BlightedZombie.class),
                z -> isHorde(z) && !z.getTags().contains(dev.aleksey.hordes.den.DenRaids.TAG)).size();
    }

    /** During the night horde mobs must not catch fire from the sun at dusk. */
    private static void extinguish(ServerLevel level) {
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            if (z.isOnFire()) z.clearFire();
        }
    }

    private static void burnLeftovers(ServerLevel level) {
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            if (!z.isOnFire()) z.setRemainingFireTicks(200);
        }
    }

    // ---- spawning -----------------------------------------------------------------------------------------

    /** Team key to anchor position: each team's Home Block, and each online player who has none (before hardcore: only when nobody placed one). */
    private static Map<UUID, BlockPos> teams(ServerLevel level) {
        MinecraftServer server = level.getServer();
        DefenseRegistry reg = DefenseRegistry.get(server);
        Map<UUID, BlockPos> out = new LinkedHashMap<>();
        Map<UUID, BlockPos> fallback = new HashMap<>();
        for (DefenseRegistry.Entry e : reg.entries()) {
            if (!e.dimension().equals(level.dimension()) || reg.hasLost(e.owner()) || e.owner().equals(DefenseRegistry.TEST_OWNER)) continue;
            if (e.kind() == DefenseKind.HOME) out.put(e.owner(), e.pos());
            else fallback.putIfAbsent(e.owner(), e.pos());
        }
        for (Map.Entry<UUID, BlockPos> f : fallback.entrySet()) out.putIfAbsent(f.getKey(), f.getValue());
        boolean nobody = out.isEmpty(), hardcore = HordeState.get(server).hardcore;
        if (nobody || hardcore) {
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || reg.hasLost(p.getUUID()) || !nobody && Hardcore.sheltered(p)) continue;
                out.putIfAbsent(p.getUUID(), p.blockPosition());
            }
        }
        return out;
    }

    /** Teams that placed a Home Block or refractory, with the block they defend. */
    public static Map<UUID, BlockPos> homes(ServerLevel level) {
        Map<UUID, BlockPos> out = teams(level);
        DefenseRegistry reg = DefenseRegistry.get(level.getServer());
        out.keySet().removeIf(id -> reg.ownedBy(id).isEmpty());
        return out;
    }

    /** One den raiding party (see DenRaids), from the given side of the base. Returns the number of mobs spawned. */
    public static int spawnRaid(ServerLevel level, HordeState st, UUID team, BlockPos home, double angle, int size) {
        return spawnSquad(level, st, team, home, defenses(level), size, level.getRandom(), angle);
    }

    /** Marks the blighted scout that leads a scouting party. */
    public static final String SCOUT = "ah_scout";

    /**
     * A scouting party: one outlined blighted scout and some regular zombies, all at the week's tier. It marches and
     * breaches like a den raid and does not count for a horde night. The extra tag goes on every member. Returns the
     * number of mobs spawned, 0 when there is no ground for them right now.
     */
    public static int spawnScouts(ServerLevel level, HordeState st, UUID team, BlockPos home, double angle, int size, String tag) {
        RandomSource rnd = level.getRandom();
        BlockPos center = findSpawn(level, home, defenses(level), rnd, angle);
        if (center == null) center = findSpawn(level, home, defenses(level), rnd, Double.NaN);
        if (center == null) return 0;
        int tier = NightPlan.tier(st.week), spawned = 0;
        for (int i = 0; i < size; i++) {
            BlockPos pos = i == 0 ? center : ground(level, center.getX() + rnd.nextInt(7) - 3, center.getZ() + rnd.nextInt(7) - 3);
            if (pos == null) pos = center;
            var type = i == 0 ? dev.aleksey.hordes.ModEntities.BLIGHTED_WALKER.get()
                    : dev.aleksey.hordes.mob.RegularMix.pick(tier, dev.aleksey.hordes.mob.RegularMix.WORLD, rnd);
            BlightedZombie mob = type.create(level);
            if (mob == null) continue;
            joinHorde(level, mob, team, pos, rnd, st.week);
            mob.addTag(dev.aleksey.hordes.den.DenRaids.TAG);
            mob.addTag(tag);
            mob.setWorldTier(tier, dev.aleksey.hordes.mob.RegularMix.steps(mob.kind(), tier));
            if (i == 0) {
                mob.addTag(SCOUT);
                mob.setGlowingTag(true);
                mob.setCustomName(Component.translatable("entity.alekseyshordes.blighted_scout"));
            }
            if (level.addFreshEntity(mob)) spawned++;
        }
        return spawned;
    }

    private static boolean isHorde(BlightedZombie z) { return z.isAlive() && z.getTags().contains(TAG); }

    private static void spawnPass(ServerLevel level, HordeState st) {
        Map<UUID, BlockPos> teams = teams(level);
        Map<UUID, Integer> live = liveByTeam(level);
        RandomSource rnd = level.getRandom();
        List<BlockPos> safe = defenses(level);
        for (Map.Entry<UUID, BlockPos> e : teams.entrySet()) {
            int queued = st.queue.getOrDefault(e.getKey(), 0);
            int room = DirectorConfig.liveCap() - live.getOrDefault(e.getKey(), 0);
            for (int k = 0; k < DirectorConfig.squadsPerPass() && queued > 0 && room > 0; k++) {
                int size = Math.min(Math.min(NightPlan.squadSize(st.week), queued), room);
                // Each squad aims at a random one of the team's defense blocks (Home Block or refractory), so
                // refractories take attacks too. Teams without placed blocks use their fallback anchor.
                List<BlockPos> owned = new ArrayList<>();
                for (DefenseRegistry.Entry en : DefenseRegistry.get(level.getServer()).ownedBy(e.getKey())) {
                    if (en.dimension().equals(level.dimension())) owned.add(en.pos());
                }
                BlockPos anchor = owned.isEmpty() ? e.getValue() : owned.get(rnd.nextInt(owned.size()));
                boolean first = queued == NightPlan.count(st.week);
                int spawned = spawnSquad(level, st, e.getKey(), anchor, safe, size, rnd, Double.NaN);
                if (spawned == 0) break;
                if (first && NightPlan.tier(st.week) == 0) leadScout(level, e.getKey());
                queued -= spawned;
                room -= spawned;
            }
            if (!Integer.valueOf(queued).equals(st.queue.put(e.getKey(), queued))) st.touch();
        }
    }

    /** A place to spawn at: in the ring around the anchor, on open ground, clear of every defense block. Null if none turned up. */
    private static BlockPos findSpawn(ServerLevel level, BlockPos anchor, List<BlockPos> safe, RandomSource rnd, double side) {
        boolean raid = !Double.isNaN(side);
        BlockPos center = null;
        for (int attempt = 0; attempt < 24 && center == null; attempt++) {
            double ang = raid ? side + (rnd.nextDouble() - 0.5) * 0.8 : rnd.nextDouble() * Math.PI * 2;
            double dist = DirectorConfig.safeRadius() + 2 + rnd.nextDouble() * (SPAWN_RING_MAX - DirectorConfig.safeRadius());
            BlockPos c = ground(level, anchor.getX() + (int) Math.round(Math.cos(ang) * dist),
                    anchor.getZ() + (int) Math.round(Math.sin(ang) * dist));
            if (c == null || !level.isPositionEntityTicking(c)) continue; // a mob in a frozen chunk would never move
            // A squad at the bottom of a canyon takes minutes to dig up. Only when no other spot turns up.
            if (attempt < 16 && anchor.getY() - c.getY() > MAX_BELOW) continue;
            boolean ok = true;
            for (BlockPos d : safe) {
                if (d.distSqr(c) < (double) DirectorConfig.safeRadius() * DirectorConfig.safeRadius()) { ok = false; break; }
            }
            if (ok) center = c;
        }
        return center;
    }

    /**
     * One squad: a centre 64+ blocks from every defense block, members within 3 blocks of it. Horde squads come from
     * any side (side = NaN); a raid comes from its den's side (radians from +x) and does not count for the horde night.
     */
    private static int spawnSquad(ServerLevel level, HordeState st, UUID team, BlockPos anchor, List<BlockPos> safe,
                                  int size, RandomSource rnd, double side) {
        boolean raid = !Double.isNaN(side);
        BlockPos center = findSpawn(level, anchor, safe, rnd, side);
        if (center == null) return 0;
        int spawned = 0;
        String squad = dev.aleksey.hordes.breach.SquadPlans.PREFIX + Long.toHexString(rnd.nextLong());
        // Blighted lead: the first ones of a squad, as many as the tier's share gives (mob.Squads).
        double share = blightedShare(st.week) * size;
        int leaders = (int) share + (rnd.nextDouble() < share - (int) share ? 1 : 0);
        for (int i = 0; i < size; i++) {
            BlockPos p = ground(level, center.getX() + rnd.nextInt(7) - 3, center.getZ() + rnd.nextInt(7) - 3);
            if (p == null) p = center;
            if (spawnMob(level, st, team, p, rnd, squad, raid, i < leaders)) spawned++;
        }
        return spawned;
    }

    /** Standing spot at x,z in a loaded chunk, or null if the ground is water or blocked. */
    private static BlockPos ground(ServerLevel level, int x, int z) {
        // Only fully generated chunks have a trustworthy heightmap (others read as bedrock level = underground spawns).
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) return null;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        BlockPos pos = new BlockPos(x, y, z);
        if (y <= level.getMinBuildHeight() + 1) return null;
        if (!level.getFluidState(pos.below()).isEmpty() || level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()) return null;
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) return null;
        if (!level.canSeeSky(pos)) return null;
        return pos;
    }

    /** Part of a horde that is Blighted, 0 to 1. */
    private static double blightedShare(int week) {
        return dev.aleksey.hordes.mob.RegularMix.percent(dev.aleksey.hordes.WorldConfig.HORDE_BLIGHTED.get(), NightPlan.tier(week)) / 100.0;
    }

    /** The first horde night has a single Blighted: a scout beside the first of its zombies, on top of the count. */
    private static void leadScout(ServerLevel level, UUID team) {
        HordeState st = HordeState.get(level.getServer());
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            if (!z.getTags().contains(TEAM_PREFIX + team)) continue;
            BlightedZombie scout = dev.aleksey.hordes.ModEntities.BLIGHTED_WALKER.get().create(level);
            if (scout == null) return;
            joinHorde(level, scout, team, z.blockPosition(), level.getRandom(), st.week);
            String squad = dev.aleksey.hordes.breach.SquadPlans.squadOf(z);
            if (squad != null) scout.addTag(squad);
            scout.setGlowingTag(true);
            scout.setCustomName(Component.translatable("entity.alekseyshordes.blighted_scout"));
            level.addFreshEntity(scout);
            return;
        }
    }

    private static boolean spawnMob(ServerLevel level, HordeState st, UUID team, BlockPos pos, RandomSource rnd, String squad, boolean raid, boolean blighted) {
        if (!blighted) {
            int tier = NightPlan.tier(st.week);
            BlightedZombie mob = dev.aleksey.hordes.mob.RegularMix.pick(tier, dev.aleksey.hordes.mob.RegularMix.HORDE, rnd).create(level);
            if (mob == null) return false;
            prepare(level, mob, st, team, pos, rnd, squad, raid);
            mob.setWorldTier(tier, dev.aleksey.hordes.mob.RegularMix.hordeSteps(mob.kind(), tier));
            level.addFreshEntity(mob);
            if (!raid) st.spawned = true;
            return true;
        }
        NightPlan.HordeClass cls = NightPlan.pick(st.week, NightPlan.theme(st.week, level.getSeed()), rnd.nextInt(100));
        HordeUnits.Unit unit = HordeUnits.pick(cls, st.week, rnd);
        if (!(unit.type().create(level) instanceof BlightedZombie mob)) return false;
        prepare(level, mob, st, team, pos, rnd, squad, raid);
        HordeUnits.applyRank(mob, unit);
        if (unit.mount() == HordeUnits.Mount.NONE) level.addFreshEntity(mob);
        else HordeUnits.addMounted(level, mob, unit.mount());
        if (!raid) st.spawned = true;
        return true;
    }

    /** Puts a new mob in its place and makes it one that goes for this team's base. It is not in the world yet. */
    private static void prepare(ServerLevel level, BlightedZombie mob, HordeState st, UUID team, BlockPos pos, RandomSource rnd, String squad, boolean raid) {
        joinHorde(level, mob, team, pos, rnd, st.week);
        if (raid) mob.addTag(dev.aleksey.hordes.den.DenRaids.TAG);
        if (DirectorConfig.glow()) mob.setGlowingTag(true);
        if (squad != null) mob.addTag(squad);
        applyDrift(mob, st.week);
    }

    private static void joinHorde(ServerLevel level, BlightedZombie mob, UUID team, BlockPos pos, RandomSource rnd, int week) {
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        mob.addTag(TEAM_PREFIX + team);
        mob.getPersistentData().putInt(WEEK_KEY, week);
        var follow = mob.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null && follow.getValue() < 110) {
            follow.addPermanentModifier(new AttributeModifier(AlekseysHordes.id("horde_follow"), 110 - follow.getValue(), AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static Map<UUID, Integer> liveByTeam(ServerLevel level) {
        Map<UUID, Integer> live = new HashMap<>();
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            for (String t : z.getTags()) {
                if (t.startsWith(TEAM_PREFIX)) {
                    try { live.merge(UUID.fromString(t.substring(TEAM_PREFIX.length())), 1, Integer::sum); } catch (IllegalArgumentException ignored) {}
                }
            }
        }
        return live;
    }

    /** Sends each player their team's "THE HORDE" counter (alive, still to spawn); inactive when no night runs. */
    private static void sendHud(ServerLevel level, HordeState st) {
        Map<UUID, Integer> live = st.night ? liveByTeam(level) : Map.of();
        String next = "Week " + Math.max(st.week, NightPlan.FIRST_WEEK) + "  H" + NightPlan.tier(st.week) + "  " + NightPlan.theme(st.week, level.getSeed());
        int days = st.enabled ? (int) Math.max(0, st.nightDay - level.getDayTime() / 24000L) : -1;
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            HordeStatusPayload payload = st.night
                    ? new HordeStatusPayload(true, live.getOrDefault(id, 0), st.queue.getOrDefault(id, 0), next, 0)
                    : new HordeStatusPayload(false, 0, 0, next, days);
            if (!payload.equals(LAST_SENT.put(id, payload))) PacketDistributor.sendToPlayer(p, payload);
        }
    }

    /** Endless stat drift: HP no cap, armor +1 per two weeks, damage capped (resistance is applied on hurt). */
    private static void applyDrift(BlightedZombie mob, int week) {
        if (!NightPlan.isEndless(week)) return;
        add(mob.getAttribute(Attributes.ARMOR), "drift_armor", NightPlan.extraArmor(week), AttributeModifier.Operation.ADD_VALUE);
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null && health.hasModifier(BlightedZombie.WEEK_HEALTH)) return; // regular ones already grew in finalizeSpawn
        add(health, "drift_hp", NightPlan.hpMultiplier(week) - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        add(mob.getAttribute(Attributes.ATTACK_DAMAGE), "drift_damage", NightPlan.damageMultiplier(week) - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mob.setHealth(mob.getMaxHealth());
    }

    static void add(AttributeInstance inst, String name, double value, AttributeModifier.Operation op) {
        if (inst == null || value == 0) return;
        ResourceLocation id = AlekseysHordes.id(name);
        if (inst.getModifier(id) == null) inst.addPermanentModifier(new AttributeModifier(id, value, op));
    }

    /** Endless damage resistance (cap 60%) for horde mobs. */
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof BlightedZombie z) || !z.getTags().contains(TAG)) return;
        double r = NightPlan.resistance(z.getPersistentData().getInt(WEEK_KEY));
        if (r > 0) event.setAmount((float) (event.getAmount() * (1.0 - r)));
    }

    // ---- helpers used by the command ---------------------------------------------------------------------

    public static int liveCount(ServerLevel level) {
        return level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde).size();
    }

    public static int queued(HordeState st) { return st.queue.values().stream().mapToInt(Integer::intValue).sum(); }

    private static void broadcast(MinecraftServer server, Component c) {
        server.getPlayerList().broadcastSystemMessage(c, false);
    }

    /** Fills the synced AI debug text of Blighted mobs within 32 blocks of a player (shown by the mob info overlay). */
    private static void updateAiInfo(ServerLevel level) {
        for (ServerPlayer p : level.players()) {
            for (BlightedZombie z : level.getEntitiesOfClass(BlightedZombie.class, p.getBoundingBox().inflate(32))) {
                z.setAiInfo(describe(z));
            }
        }
    }

    private static String describe(BlightedZombie z) {
        if (dev.aleksey.hordes.sleep.Sleepers.isAsleep(z)) return "Asleep (den)|none";
        String role = z.getTags().contains(TAG) ? "horde" : "den";
        String state;
        String target = "none";
        var plan = dev.aleksey.hordes.swarm.Swarm.siegePlan(z);
        var sm = (dev.aleksey.hordes.swarm.SwarmMob) z;
        if (z.getTarget() != null) {
            state = "Hunting";
            target = z.getTarget().getName().getString();
        } else if (plan != null) {
            state = "Breaching in (group plan)";
            BlockPos t = plan.target();
            target = t.getX() + " " + t.getY() + " " + t.getZ();
        } else if (sm.ah$known() != null && sm.ah$seenAt() > 0) {
            BlockPos k = sm.ah$known();
            state = "Searching last seen spot";
            target = k.getX() + " " + k.getY() + " " + k.getZ();
        } else if (z.getTags().contains(TAG)) {
            state = "Marching home";
            target = "Home Block";
        } else {
            state = "Idle";
        }
        return state + " (" + role + ", " + sm.ah$role().name().toLowerCase(java.util.Locale.ROOT) + ")|" + target;
    }

    /** Test: n mobs of the given week at a spot, picked like on that week's horde night. They belong to no team. */
    /** @param blighted true for only Blighted, false for only regular ones, null for the mix of that week. */
    public static int testSquad(ServerLevel level, int week, BlockPos pos, int n, @javax.annotation.Nullable Boolean blighted) {
        HordeState st = new HordeState(); // a throwaway state, so the real night is not touched
        st.week = week;
        RandomSource rnd = level.getRandom();
        int spawned = 0;
        for (int i = 0; i < n; i++) {
            BlockPos p = ground(level, pos.getX() + rnd.nextInt(9) - 4, pos.getZ() + rnd.nextInt(9) - 4);
            if (spawnMob(level, st, new UUID(0, 0), p == null ? pos : p, rnd, null, true, blighted != null ? blighted : rnd.nextDouble() < blightedShare(week))) spawned++;
        }
        return spawned;
    }

    /**
     * Test: one Blighted of a kind at a spot with three regulars in its squad, all after the given victim. They belong
     * to no team and are at week 9 (H5).
     */
    public static boolean testPower(ServerLevel level, EntityType<BlightedZombie> type, BlockPos pos, @javax.annotation.Nullable LivingEntity victim) {
        RandomSource rnd = level.getRandom();
        String squad = dev.aleksey.hordes.breach.SquadPlans.PREFIX + Long.toHexString(rnd.nextLong());
        for (int i = 0; i < 4; i++) {
            BlightedZombie mob = (i == 0 ? type : dev.aleksey.hordes.ModEntities.REGULAR_WALKER.get()).create(level);
            if (mob == null) return false;
            joinHorde(level, mob, new UUID(0, 0), i == 0 ? pos : pos.offset(i - 2, 0, -2), rnd, 9);
            mob.addTag(squad);
            mob.addTag(dev.aleksey.hordes.den.DenRaids.TAG);
            if (!level.addFreshEntity(mob)) return false;
            if (victim != null) mob.setTarget(victim);
        }
        return true;
    }

    /** Test: one line for each horde mob that is still far from the base it goes for. */
    public static List<String> farMobs(ServerLevel level) {
        List<String> out = new ArrayList<>();
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            for (var g : z.goalSelector.getAvailableGoals()) {
                if (!(g.getGoal() instanceof dev.aleksey.hordes.breach.BreachGoal b)) continue;
                String line = b.describeFar();
                if (line != null) out.add(z.kind().id + " " + line + (g.isRunning() ? "" : " (goal off)")
                        + (z.getTarget() == null ? "" : " (hunting " + z.getTarget().getName().getString() + ")"));
            }
        }
        return out;
    }

    /** Test: remove every horde mob. */
    public static int clear(ServerLevel level) {
        List<? extends BlightedZombie> all = level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde);
        for (BlightedZombie z : all) z.discard();
        return all.size();
    }
}

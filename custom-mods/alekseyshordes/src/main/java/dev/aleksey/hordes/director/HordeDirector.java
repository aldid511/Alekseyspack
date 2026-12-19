package dev.aleksey.hordes.director;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.hud.HordeStatusPayload;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The horde night director (design: docs/HORDE-NIGHT.md). Every 7th day evening a night starts: warning the evening
 * before, queue of Blighted mobs per team spawned around the team's Home Block (live cap per team), leftovers burn at
 * dawn, survivors get a congratulation. Week, tier and class shares come from {@link NightPlan}.
 * Mobs not built yet (Commander, Ranged, Breacher classes) fall back to the closest existing Blighted type.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HordeDirector {
    public static final String TAG = "horde_night";
    private static final String TEAM_PREFIX = "ah_team:";
    private static final String WEEK_KEY = "ah_week";
    private static final int PASS_EVERY = 20;
    private static final int SPAWN_EVERY = 40;
    /** Spawn events per pass; one squad (5-10 mobs by tier) counts as one event. */
    /** No horde mob spawns closer than this to any Home Block or refractory. */
    private static final int SPAWN_RING_MAX = 84;
    private static final int DAWN_TOD = 23000;
    private static final int DUSK_TOD = 13000;
    /** Skies are still bright at 13000, and zombies burn in daylight, so the night itself starts later. */
    public static final int NIGHT_TOD = 14000;
    /** Horde mobs glow so they can be seen (and counted) through walls while testing. */
    private static final int DAWN_BURN_TICKS = 600;

    /** Mobs still to spawn this night, per team key (owner or player uuid). Lost on restart by design. */
    private static final Map<UUID, Integer> QUEUE = new LinkedHashMap<>();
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
        if (burnUntil > gt && gt % PASS_EVERY == 0) burnLeftovers(level);
        if (gt % PASS_EVERY != 0) return;
        dev.aleksey.hordes.hud.HudState.setHordeServerActive(st.night);
        sendHud(level, st);
        updateAiInfo(level);
        if (!st.enabled) return;

        long dayTime = level.getDayTime();
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;

        if (st.night) {
            if (!holdAnnounced) holdStartGt = gt;
            // Safety: never hold longer than 20 minutes (e.g. a squad that cannot find ground to spawn on).
            boolean pending = DirectorConfig.holdNight() && tod >= DAWN_TOD - 200 && day == st.nightDay
                    && (!holdAnnounced || gt - holdStartGt < 24000) && hordePending(level);
            if (pending) {
                // The night holds until the horde is dead: keep the clock just before dawn.
                level.setDayTime(day * 24000L + DAWN_TOD - 200);
                if (!holdAnnounced) { holdAnnounced = true; broadcast(server, Component.literal("The night will not end until the horde is dead.").withStyle(ChatFormatting.DARK_RED)); }
            }
            if (spawnedThisNight && gt - nightStartGt > 400 && day == st.nightDay && !hordePending(level)) {
                // The last horde mob is dead and nothing is left to spawn: the night is won right now.
                holdAnnounced = false;
                spawnedThisNight = false;
                broadcast(server, Component.literal("Horde cleared! Week " + st.week + " survived.").withStyle(ChatFormatting.GREEN));
                endNight(level, st);
                if (tod < DAWN_TOD) level.setDayTime(day * 24000L + DAWN_TOD);
                return;
            }
            if (day > st.nightDay || (tod >= DAWN_TOD && !pending)) { holdAnnounced = false; endNight(level, st); }
            else {
                extinguish(level);
                if (gt % SPAWN_EVERY == 0) spawnPass(level, st);
                if (gt % 20 == 0) march(level);
            }
            return;
        }
        if (day > st.nightDay) { st.nightDay = day; st.touch(); } // slept or time-set past the night
        if (day == st.nightDay - 1 && tod >= DUSK_TOD && st.warnedFor != st.nightDay) warn(server, st);
        if (day == st.nightDay && tod >= NIGHT_TOD && tod < DAWN_TOD) startNight(level, st);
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
        spawnedThisNight = false;
        nightStartGt = level.getGameTime();
        QUEUE.clear();
        int total = NightPlan.count(st.week);
        for (UUID team : teams(level).keySet()) QUEUE.put(team, total);
        String theme = NightPlan.theme(st.week, level.getSeed());
        broadcast(server, Component.literal("The blood moon rises. Week " + st.week + ": \"" + theme + "\".")
                .withStyle(ChatFormatting.DARK_RED));
    }

    public static void endNight(ServerLevel level, HordeState st) {
        MinecraftServer server = level.getServer();
        int survived = st.week;
        st.night = false;
        QUEUE.clear();
        DefenseRegistry reg = DefenseRegistry.get(server);
        boolean any = false;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (reg.hasLost(p.getUUID())) continue;
            any = true;
            p.sendSystemMessage(Component.literal("Dawn breaks. Week " + survived + " survived, well done!")
                    .withStyle(ChatFormatting.GREEN));
        }
        if (!any) broadcast(server, Component.literal("Dawn breaks. Nobody is left standing.").withStyle(ChatFormatting.GRAY));
        burnUntil = level.getGameTime() + DAWN_BURN_TICKS;
        burnLeftovers(level);
        st.week++;
        long day = level.getDayTime() / 24000L;
        st.nightDay = Math.max(st.nightDay + HordeState.DAYS_PER_WEEK, day + 1);
        st.touch();
    }

    /**
     * Drives horde mobs home from far away: route searches are capped by follow range (about 30 blocks), so a mob
     * 70 blocks out would stand still. Idle mobs with no target walk to a waypoint 24 blocks toward their team's
     * Home Block; inside 14 blocks the breach and swarm AI take over.
     */
    private static void march(ServerLevel level) {
        Map<UUID, BlockPos> teams = teams(level);
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            net.minecraft.world.entity.LivingEntity tg = z.getTarget();
            // never re-issue a path that is still being walked: restarting navigation every second made mobs stutter
            if ((tg != null && z.distanceToSqr(tg) < 20 * 20) || walking(z)) continue;
            BlockPos home = null;
            for (String t : z.getTags()) {
                if (!t.startsWith(TEAM_PREFIX)) continue;
                try { home = teams.get(UUID.fromString(t.substring(TEAM_PREFIX.length()))); } catch (IllegalArgumentException ignored) {}
            }
            if (home == null) continue;
            home = nearestDefense(level, z, home);
            double dx = home.getX() + 0.5 - z.getX(), dz = home.getZ() + 0.5 - z.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            // Inside the breach goal's range (96) the BreachGoal walks the mob itself; the director only steps in
            // beyond it. Both steering the same navigator made mobs stutter once a Home Block existed.
            if (dist < dev.aleksey.hordes.breach.BreachGoal.RANGE - 6) continue;
            double step = Math.min(40, dist - 8);
            int wx = (int) Math.floor(z.getX() + dx / dist * step), wz = (int) Math.floor(z.getZ() + dz / dist * step);
            if (level.getChunkSource().getChunkNow(wx >> 4, wz >> 4) == null) continue;
            int wy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
            z.getNavigation().moveTo(wx + 0.5, wy, wz + 0.5, 1.0);
        }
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

    private static boolean holdAnnounced, spawnedThisNight;
    private static long nightStartGt, holdStartGt;

    /** Horde mobs still alive, or still waiting to spawn. */
    private static boolean hordePending(ServerLevel level) {
        for (int q : QUEUE.values()) if (q > 0) return true;
        return !level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde).isEmpty();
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

    /** Team key to anchor position: each team's Home Block, or each online player when nobody placed one. */
    private static Map<UUID, BlockPos> teams(ServerLevel level) {
        MinecraftServer server = level.getServer();
        DefenseRegistry reg = DefenseRegistry.get(server);
        Map<UUID, BlockPos> out = new LinkedHashMap<>();
        Map<UUID, BlockPos> fallback = new HashMap<>();
        for (DefenseRegistry.Entry e : reg.entries()) {
            if (!e.dimension().equals(level.dimension()) || reg.hasLost(e.owner())) continue;
            if (e.kind() == DefenseKind.HOME) out.put(e.owner(), e.pos());
            else fallback.putIfAbsent(e.owner(), e.pos());
        }
        for (Map.Entry<UUID, BlockPos> f : fallback.entrySet()) out.putIfAbsent(f.getKey(), f.getValue());
        if (out.isEmpty()) {
            for (ServerPlayer p : level.players()) {
                if (p.isSpectator() || reg.hasLost(p.getUUID())) continue;
                out.put(p.getUUID(), p.blockPosition());
            }
        }
        return out;
    }

    private static boolean isHorde(BlightedZombie z) { return z.isAlive() && z.getTags().contains(TAG); }

    private static void spawnPass(ServerLevel level, HordeState st) {
        Map<UUID, BlockPos> teams = teams(level);
        Map<UUID, Integer> live = liveByTeam(level);
        RandomSource rnd = level.getRandom();
        List<BlockPos> safe = new ArrayList<>();
        for (DefenseRegistry.Entry en : DefenseRegistry.get(level.getServer()).entries()) {
            if (en.dimension().equals(level.dimension())) safe.add(en.pos());
        }
        for (Map.Entry<UUID, BlockPos> e : teams.entrySet()) {
            int queued = QUEUE.getOrDefault(e.getKey(), 0);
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
                int spawned = spawnSquad(level, st, e.getKey(), anchor, safe, size, rnd);
                if (spawned == 0) break;
                queued -= spawned;
                room -= spawned;
            }
            QUEUE.put(e.getKey(), queued);
        }
    }

    /** One squad: a centre 64+ blocks from every defense block, members within 3 blocks of it. */
    private static int spawnSquad(ServerLevel level, HordeState st, UUID team, BlockPos anchor, List<BlockPos> safe,
                                  int size, RandomSource rnd) {
        BlockPos center = null;
        for (int attempt = 0; attempt < 12 && center == null; attempt++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = DirectorConfig.safeRadius() + 2 + rnd.nextDouble() * (SPAWN_RING_MAX - DirectorConfig.safeRadius());
            BlockPos c = ground(level, anchor.getX() + (int) Math.round(Math.cos(ang) * dist),
                    anchor.getZ() + (int) Math.round(Math.sin(ang) * dist));
            if (c == null) continue;
            boolean ok = true;
            for (BlockPos d : safe) {
                if (d.distSqr(c) < (double) DirectorConfig.safeRadius() * DirectorConfig.safeRadius()) { ok = false; break; }
            }
            if (ok) center = c;
        }
        if (center == null) return 0;
        int spawned = 0;
        String squad = dev.aleksey.hordes.breach.SquadPlans.PREFIX + Long.toHexString(rnd.nextLong());
        for (int i = 0; i < size; i++) {
            BlockPos p = ground(level, center.getX() + rnd.nextInt(7) - 3, center.getZ() + rnd.nextInt(7) - 3);
            if (p == null) p = center;
            if (spawnMob(level, st, team, p, rnd, squad)) spawned++;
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

    private static boolean spawnMob(ServerLevel level, HordeState st, UUID team, BlockPos pos, RandomSource rnd, String squad) {
        NightPlan.HordeClass cls = NightPlan.pick(st.week, rnd.nextInt(100));
        EntityType<?> type = typeFor(cls, NightPlan.tier(st.week), rnd);
        if (!(type.create(level) instanceof BlightedZombie mob)) return false;
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        var follow = mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.FOLLOW_RANGE);
        if (follow != null && follow.getValue() < 110) {
            follow.addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    AlekseysHordes.id("horde_follow"), 110 - follow.getValue(),
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
        if (DirectorConfig.glow()) mob.setGlowingTag(true);
        mob.addTag(TEAM_PREFIX + team);
        if (squad != null) mob.addTag(squad);
        mob.getPersistentData().putInt(WEEK_KEY, st.week);
        applyDrift(mob, st.week);
        level.addFreshEntity(mob);
        spawnedThisNight = true;
        return true;
    }

    /** Mob type for a class at a tier. New kinds are looked up by id so the director works with or without them. */
    private static EntityType<?> typeFor(NightPlan.HordeClass cls, int tier, RandomSource rnd) {
        String id = switch (cls) {
            case CAVALRY -> tier >= 4 ? "blighted_steed" : "blighted_runner";
            case TANK -> tier >= 5 && rnd.nextInt(100) < 6 ? "blighted_juggernaut" : "blighted_brute";
            case SOLDIER -> tier >= 1 && rnd.nextInt(100) < 40 ? "blighted_armored" : "blighted_walker";
            case RANGED -> "blighted_spitter";
            case COMMANDER -> tier >= 4 && rnd.nextInt(100) < 40 ? "blighted_captain" : "blighted_screamer";
            case BREACHER -> tier >= 2 && rnd.nextBoolean() ? "blighted_bloater" : "blighted_miner";
        };
        return BuiltInRegistries.ENTITY_TYPE.getOptional(AlekseysHordes.id(id))
                .or(() -> BuiltInRegistries.ENTITY_TYPE.getOptional(AlekseysHordes.id("blighted_walker")))
                .orElseGet(() -> ModEntities.BLIGHTED_WALKER.get());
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
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            UUID id = p.getUUID();
            HordeStatusPayload payload = st.night
                    ? new HordeStatusPayload(true, live.getOrDefault(id, 0), QUEUE.getOrDefault(id, 0))
                    : new HordeStatusPayload(false, 0, 0);
            if (!payload.equals(LAST_SENT.put(id, payload))) PacketDistributor.sendToPlayer(p, payload);
        }
    }

    /** Endless stat drift: HP no cap, armor +1 per two weeks, damage capped (resistance is applied on hurt). */
    private static void applyDrift(BlightedZombie mob, int week) {
        if (!NightPlan.isEndless(week)) return;
        add(mob.getAttribute(Attributes.MAX_HEALTH), "drift_hp", NightPlan.hpMultiplier(week) - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        add(mob.getAttribute(Attributes.ARMOR), "drift_armor", NightPlan.extraArmor(week), AttributeModifier.Operation.ADD_VALUE);
        add(mob.getAttribute(Attributes.ATTACK_DAMAGE), "drift_damage", NightPlan.damageMultiplier(week) - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void add(AttributeInstance inst, String name, double value, AttributeModifier.Operation op) {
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

    public static int queued() { return QUEUE.values().stream().mapToInt(Integer::intValue).sum(); }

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

    /** Test: remove every horde mob. */
    public static int clear(ServerLevel level) {
        List<? extends BlightedZombie> all = level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde);
        for (BlightedZombie z : all) z.discard();
        return all.size();
    }
}

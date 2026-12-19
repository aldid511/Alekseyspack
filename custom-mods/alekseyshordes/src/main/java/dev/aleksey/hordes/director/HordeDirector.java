package dev.aleksey.hordes.director;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.mob.BlightedZombie;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
    private static final int MAX_PER_SPAWN_PASS = 10;
    private static final int DAWN_TOD = 23000;
    private static final int DUSK_TOD = 13000;
    /** Skies are still bright at 13000, and zombies burn in daylight, so the night itself starts later. */
    public static final int NIGHT_TOD = 14000;
    /** Horde mobs glow so they can be seen (and counted) through walls while testing. */
    private static final boolean GLOW = true;
    private static final int DAWN_BURN_TICKS = 600;

    /** Mobs still to spawn this night, per team key (owner or player uuid). Lost on restart by design. */
    private static final Map<UUID, Integer> QUEUE = new LinkedHashMap<>();
    private static long burnUntil = -1;

    private HordeDirector() {}

    // ---- tick ---------------------------------------------------------------------------------------------

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        long gt = level.getGameTime();
        MinecraftServer server = level.getServer();
        HordeState st = HordeState.get(server);
        if (burnUntil > gt && gt % PASS_EVERY == 0) burnLeftovers(level);
        if (gt % PASS_EVERY != 0 || !st.enabled) return;

        long dayTime = level.getDayTime();
        long day = dayTime / 24000L;
        long tod = dayTime % 24000L;

        if (st.night) {
            if (day > st.nightDay || tod >= DAWN_TOD) endNight(level, st);
            else {
                extinguish(level);
                if (gt % SPAWN_EVERY == 0) spawnPass(level, st);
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
        Map<UUID, Integer> live = new HashMap<>();
        for (BlightedZombie z : level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde)) {
            for (String t : z.getTags()) {
                if (t.startsWith(TEAM_PREFIX)) {
                    try { live.merge(UUID.fromString(t.substring(TEAM_PREFIX.length())), 1, Integer::sum); } catch (IllegalArgumentException ignored) {}
                }
            }
        }
        RandomSource rnd = level.getRandom();
        for (Map.Entry<UUID, BlockPos> e : teams.entrySet()) {
            int queued = QUEUE.getOrDefault(e.getKey(), 0);
            if (queued <= 0) continue;
            int room = NightPlan.LIVE_CAP - live.getOrDefault(e.getKey(), 0);
            int n = Math.min(Math.min(queued, room), MAX_PER_SPAWN_PASS);
            int spawned = 0;
            for (int i = 0; i < n; i++) {
                if (spawnOne(level, st, e.getKey(), e.getValue(), rnd)) spawned++;
            }
            QUEUE.put(e.getKey(), queued - spawned);
        }
    }

    private static boolean spawnOne(ServerLevel level, HordeState st, UUID team, BlockPos anchor, RandomSource rnd) {
        NightPlan.HordeClass cls = NightPlan.pick(st.week, rnd.nextInt(100));
        EntityType<BlightedZombie> type = switch (cls) {
            case CAVALRY -> ModEntities.BLIGHTED_RUNNER.get();
            case TANK -> ModEntities.BLIGHTED_BRUTE.get();
            default -> ModEntities.BLIGHTED_WALKER.get(); // Commander, Ranged, Breacher not built yet
        };
        for (int attempt = 0; attempt < 8; attempt++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = 40 + rnd.nextDouble() * 30;
            int x = anchor.getX() + (int) Math.round(Math.cos(ang) * dist);
            int z = anchor.getZ() + (int) Math.round(Math.sin(ang) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (!level.getFluidState(pos.below()).isEmpty() || !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) continue;
            BlightedZombie mob = type.create(level);
            if (mob == null) return false;
            mob.moveTo(x + 0.5, y, z + 0.5, rnd.nextFloat() * 360f, 0f);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
            mob.setPersistenceRequired();
            mob.addTag(TAG);
            if (GLOW) mob.setGlowingTag(true);
            mob.addTag(TEAM_PREFIX + team);
            mob.getPersistentData().putInt(WEEK_KEY, st.week);
            applyDrift(mob, st.week);
            level.addFreshEntity(mob);
            return true;
        }
        return false;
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

    /** Test: remove every horde mob. */
    public static int clear(ServerLevel level) {
        List<? extends BlightedZombie> all = level.getEntities(EntityTypeTest.forClass(BlightedZombie.class), HordeDirector::isHorde);
        for (BlightedZombie z : all) z.discard();
        return all.size();
    }
}

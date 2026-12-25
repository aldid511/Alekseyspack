package dev.aleksey.hordes.caves;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.BlightedZombie;
import dev.aleksey.hordes.swarm.Senses;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Custom cave spawns, replacing the blocked vanilla ones: every 10 s each survival player underground (below y 48, no
 * sky) may get one zombie in a dark spot 20-36 blocks away. Cap 4 + horde night number/2 (max 10) cave mobs within 64 blocks.
 * A killed one counts towards that cap for 10 minutes, so a cave you cleared stays quiet until you move on.
 * Deeper and later weeks give tougher kinds and more health. Tagged cave_blighted (not horde_night).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class CaveSpawner {
    public static final String TAG = "cave_blighted";
    private static final ResourceLocation HP = AlekseysHordes.id("cave_spawn_hp");

    /** How long a kill keeps its place empty, and how far around it. */
    private static final int QUIET_TICKS = 12000;
    private static final double QUIET_RANGE = 48;

    private record Kill(BlockPos at, long time) {}
    private static final List<Kill> KILLS = new ArrayList<>();

    private CaveSpawner() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof BlightedZombie z && z.level() instanceof ServerLevel level && z.getTags().contains(TAG)) {
            KILLS.add(new Kill(z.blockPosition(), level.getGameTime()));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { KILLS.clear(); }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % 200 != 0) return;
        // Cleanup: cave mobs far from every survival player (or older than 10 min) go away, so they never pile up.
        for (BlightedZombie z : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(BlightedZombie.class),
                e -> e.getTags().contains(TAG))) {
            ServerPlayer near = null;
            for (ServerPlayer p : Senses.players(level)) if (!p.isSpectator() && p.distanceToSqr(z) < 80 * 80) { near = p; break; }
            boolean onSurface = level.canSeeSky(z.blockPosition())
                    || level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, z.getBlockX(), z.getBlockZ()) - z.getBlockY() < 4;
            boolean watched = false;
            if (onSurface) for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(z) < 24 * 24) { watched = true; break; }
            // Cave mobs that wandered up to the surface go away once no player is close.
            // Also after 30 s on the surface unless it is fighting someone close, so they never pile up at a base.
            var pd = z.getPersistentData();
            if (!onSurface) pd.putLong("cave_surf", 0);
            else if (pd.getLong("cave_surf") == 0) pd.putLong("cave_surf", level.getGameTime());
            boolean stale = onSurface && pd.getLong("cave_surf") > 0 && level.getGameTime() - pd.getLong("cave_surf") > 600
                    && (z.getTarget() == null || z.distanceToSqr(z.getTarget()) > 64);
            if (near == null || z.tickCount > 12000 || (onSurface && !watched) || stale) z.discard();
        }
        int week = HordeState.get(level.getServer()).week;
        KILLS.removeIf(k -> level.getGameTime() - k.time() > QUIET_TICKS);
        for (ServerPlayer p : Senses.players(level)) {
            if (p.isSpectator()) continue;
            BlockPos pp = p.blockPosition();
            if (CaveScaling.blocksBelowSurface(level, pp) < CaveScaling.MIN_BELOW || level.canSeeSky(pp)) continue;
            int cap = Math.min(10, 4 + dev.aleksey.hordes.director.NightPlan.nightNumber(week) / 2);
            int near = level.getEntitiesOfClass(BlightedZombie.class, new AABB(pp).inflate(64), z -> z.getTags().contains(TAG)).size();
            long killed = KILLS.stream().filter(k -> k.at().closerThan(pp, QUIET_RANGE)).count();
            if (near + killed >= cap) continue;
            trySpawn(level, p, week);
        }
    }

    private static void trySpawn(ServerLevel level, ServerPlayer p, int week) {
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < 8; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2, d = 20 + rnd.nextInt(17);
            BlockPos base = p.blockPosition().offset((int) (Math.cos(ang) * d), rnd.nextInt(17) - 8, (int) (Math.sin(ang) * d));
            if (level.getChunkSource().getChunkNow(base.getX() >> 4, base.getZ() >> 4) == null) continue;
            BlockPos pos = base;
            if (!level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
            if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                    || !level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()) continue;
            if (level.canSeeSky(pos) || level.getBrightness(LightLayer.BLOCK, pos) > 7 || CaveScaling.blocksBelowSurface(level, pos) < CaveScaling.MIN_BELOW) continue;
            // The real current surface (hills, builds) must be well above the spot too, not just the natural terrain height.
            if (level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - pos.getY() < 8) continue;
            double depth = Math.min(1.0, CaveScaling.blocksBelowSurface(level, pos) / 100.0);
            int tier = caveTier(week, depth);
            if (!(typeFor(tier, rnd).create(level) instanceof BlightedZombie mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
            if (!level.noCollision(mob)) continue; // big kinds need more room than the 2-block check above
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            mob.setWorldTier(tier, dev.aleksey.hordes.mob.RegularMix.steps(mob.kind(), tier));
            mob.addTag(TAG);
            level.addFreshEntity(mob);
            return;
        }
    }

    /** Blighted kinds by the H tier they appear at, for worldBlighted in the config (none by default). */
    private static final String[][] BY_TIER = {
        {"blighted_walker"},
        {"blighted_runner"},
        {"blighted_spitter", "blighted_armored", "blighted_miner"},
        {"blighted_brute", "blighted_bloater", "blighted_screamer"},
        {"blighted_captain", "blighted_steed", "blighted_brute"},
        {"blighted_juggernaut", "blighted_captain"}};

    /** Cave tier: the horde's current H tier plus a bonus for depth (up to +2), at most H5. */
    static int caveTier(int week, double depth) {
        int base = dev.aleksey.hordes.director.NightPlan.tier(week);
        return Math.min(5, base + (depth > 0.7 ? 2 : depth > 0.35 ? 1 : 0));
    }

    private static EntityType<?> typeFor(int tier, RandomSource rnd) {
        // Mostly the cave's own tier, sometimes one or two below it.
        int t = Math.max(0, tier - (rnd.nextInt(3) == 0 ? 1 + rnd.nextInt(2) : 0));
        if (rnd.nextInt(100) >= dev.aleksey.hordes.WorldConfig.WORLD_BLIGHTED.get()) {
            return dev.aleksey.hordes.mob.RegularMix.pick(t, dev.aleksey.hordes.mob.RegularMix.CAVES, rnd);
        }
        String[] ids = BY_TIER[t];
        String id = ids[rnd.nextInt(ids.length)];
        return BuiltInRegistries.ENTITY_TYPE.getOptional(AlekseysHordes.id(id))
                .orElseGet(() -> BuiltInRegistries.ENTITY_TYPE.get(AlekseysHordes.id("blighted_walker")));
    }
}

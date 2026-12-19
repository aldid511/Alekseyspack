package dev.aleksey.hordes.caves;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.director.HordeState;
import dev.aleksey.hordes.mob.BlightedZombie;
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
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Custom cave spawns, replacing the blocked vanilla ones: every 10 s each survival player underground (below y 48, no
 * sky) may get one Blighted mob in a dark spot 20-36 blocks away. Cap 4 + week/2 (max 10) cave mobs within 64 blocks.
 * Deeper and later weeks give tougher kinds and more health. Tagged cave_blighted (not horde_night).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class CaveSpawner {
    public static final String TAG = "cave_blighted";
    private static final ResourceLocation HP = AlekseysHordes.id("cave_spawn_hp");

    private CaveSpawner() {}

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % 200 != 0) return;
        // Cleanup: cave mobs far from every survival player (or older than 10 min) go away, so they never pile up.
        for (BlightedZombie z : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(BlightedZombie.class),
                e -> e.getTags().contains(TAG))) {
            ServerPlayer near = null;
            for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(z) < 80 * 80) { near = p; break; }
            if (near == null || z.tickCount > 12000) z.discard();
        }
        int week = HordeState.get(level.getServer()).week;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            BlockPos pp = p.blockPosition();
            if (CaveScaling.blocksBelowSurface(level, pp) < CaveScaling.MIN_BELOW || level.canSeeSky(pp)) continue;
            int cap = Math.min(10, 4 + week / 2);
            int near = level.getEntitiesOfClass(BlightedZombie.class, new AABB(pp).inflate(64), z -> z.getTags().contains(TAG)).size();
            if (near >= cap) continue;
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
            double depth = Math.min(1.0, CaveScaling.blocksBelowSurface(level, pos) / 100.0);
            if (!(typeFor(week, depth, rnd).create(level) instanceof BlightedZombie mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            mob.addTag(TAG);
            var hp = mob.getAttribute(Attributes.MAX_HEALTH);
            if (hp != null) {
                double bonus = Math.max(0, week - 1) * 0.15 * (0.4 + depth);
                hp.addPermanentModifier(new AttributeModifier(HP, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
                mob.setHealth(mob.getMaxHealth());
            }
            level.addFreshEntity(mob);
            return;
        }
    }

    private static EntityType<?> typeFor(int week, double depth, RandomSource rnd) {
        int r = rnd.nextInt(100);
        String id = "blighted_walker";
        if (r < 15) id = "blighted_miner";
        else if (week >= 3 && r < 35) id = "blighted_armored";
        else if (week >= 4 && depth > 0.5 && r < 50) id = "blighted_brute";
        else if (week >= 3 && r < 60) id = "blighted_spitter";
        return BuiltInRegistries.ENTITY_TYPE.getOptional(AlekseysHordes.id(id))
                .orElseGet(() -> BuiltInRegistries.ENTITY_TYPE.get(AlekseysHordes.id("blighted_walker")));
    }
}

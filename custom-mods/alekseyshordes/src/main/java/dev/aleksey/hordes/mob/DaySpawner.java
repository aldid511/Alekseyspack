package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Daytime world walkers: vanilla zombies cannot spawn in sunlight, so this spawns them on the surface in any sky light,
 * but never in player-lit areas (block light 5 or more). They do not burn. Cap 5 within 80 blocks of each player;
 * walkers far from every player or older than 10 minutes go away. Tagged day_walker.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class DaySpawner {
    public static final String TAG = "day_walker";
    private static final int CAP = 5;

    private DaySpawner() {}

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (level.getGameTime() % 200 != 0 || !level.isDay()) return;
        if (!dev.aleksey.hordes.WorldConfig.REPLACE_NATURAL.get()) return;
        for (BlightedZombie z : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(BlightedZombie.class),
                e -> e.getTags().contains(TAG))) {
            boolean near = false;
            for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(z) < 80 * 80) { near = true; break; }
            if (!near || z.tickCount > 12000) z.discard();
        }
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) continue;
            BlockPos pp = p.blockPosition();
            if (!level.canSeeSky(pp)) continue; // underground has its own spawner
            int n = level.getEntitiesOfClass(BlightedZombie.class, new AABB(pp).inflate(80), z -> z.getTags().contains(TAG)).size();
            if (n >= CAP) continue;
            trySpawn(level, p);
        }
    }

    private static void trySpawn(ServerLevel level, ServerPlayer p) {
        RandomSource rnd = level.getRandom();
        for (int i = 0; i < 6; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2, d = 28 + rnd.nextInt(24);
            int x = p.blockPosition().getX() + (int) (Math.cos(ang) * d), z = p.blockPosition().getZ() + (int) (Math.sin(ang) * d);
            if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) continue;
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (!level.getBlockState(pos.below()).isSolidRender(level, pos.below())) continue;
            if (level.getBrightness(LightLayer.BLOCK, pos) >= WorldWalkers.LIT_BLOCK_LIGHT) continue;
            if (!(WorldWalkers.typeFor(level.getBiome(pos)).create(level) instanceof BlightedZombie mob)) return;
            mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, rnd.nextFloat() * 360f, 0f);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            mob.setWorldTier(WorldWalkers.pickTier(level, level.getRandom()));
            mob.addTag(TAG);
            level.addFreshEntity(mob);
            return;
        }
    }
}

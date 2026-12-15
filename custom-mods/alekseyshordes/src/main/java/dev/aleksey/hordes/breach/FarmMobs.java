package dev.aleksey.hordes.breach;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Keeps mob farms and the horde apart:
 * - Mobs from spawners, spawn eggs or Tainted Dirt are "farm mobs": they never get the breaching AI.
 * - Mob Grinding Utils spikes and the mob masher do only a fifth of their damage to horde mobs,
 *   so they work in farms but are no cheap wall or turret.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class FarmMobs {
    public static final String FARM_TAG = AlekseysHordes.MODID + "_farm";
    private static final String MGU = "mob_grinding_utils";
    private static final float HORDE_DAMAGE_FACTOR = 0.2f;

    private FarmMobs() {}

    public static boolean isFarmMob(Entity e) {
        return e.getPersistentData().getBoolean(FARM_TAG);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        MobSpawnType type = event.getSpawnType();
        // Mobs placed during world generation (village zombies etc.) are never farm mobs. Checking blocks for
        // them through the ServerLevel waits on the chunk that is still being generated and freezes world gen.
        if (type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.STRUCTURE) return;
        boolean farm = type == MobSpawnType.SPAWNER || type == MobSpawnType.TRIAL_SPAWNER
                || type == MobSpawnType.SPAWN_EGG || onTaintedDirt(event.getLevel(), mob);
        if (farm) mob.getPersistentData().putBoolean(FARM_TAG, true);
    }

    private static boolean onTaintedDirt(LevelReader level, Mob mob) {
        BlockPos at = mob.blockPosition();
        if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4)) return false;
        BlockPos below = BlockPos.containing(mob.getX(), mob.getY() - 0.5, mob.getZ());
        return BuiltInRegistries.BLOCK.getKey(level.getBlockState(below).getBlock()).getPath().contains("tainted");
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide() || isFarmMob(target) || !target.getType().is(BreachEvents.BREACHERS)) return;
        var source = event.getSource();
        boolean mguType = source.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals(MGU)).orElse(false);
        boolean fake = source.getEntity() instanceof FakePlayer || source.getDirectEntity() instanceof FakePlayer;
        if (!mguType && !fake) return;
        if (mguType || nearMguBlock(target)) event.setAmount(event.getAmount() * HORDE_DAMAGE_FACTOR);
    }

    /** True if a Mob Grinding Utils block (spikes, masher) is touching or right next to the mob. */
    private static boolean nearMguBlock(LivingEntity e) {
        AABB box = e.getBoundingBox().inflate(2);
        Level level = e.level();
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(p).getBlock()).getNamespace().equals(MGU)) return true;
        }
        return false;
    }
}

package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModEntities;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Natural zombie spawns (night spawns, chunk generation) become the world walker that fits the biome:
 * parched (dry), frostbitten (cold), sodden (wet) or tattered (everything else). Spawns from commands, spawn eggs,
 * structures (dens), the horde director and reinforcements are left alone.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class WorldWalkers {
    private static final TagKey<Biome> DRY = tag("c:is_desert"), BADLANDS = tag("c:is_badlands"), SAVANNA = tag("c:is_savanna"),
            COLD = tag("c:is_cold"), SNOWY = tag("c:is_snowy"), SWAMP = tag("c:is_swamp"), JUNGLE = tag("c:is_jungle");

    /** Block light at or above this counts as a lit area (a torch lights about 8 blocks around it). */
    static final int LIT_BLOCK_LIGHT = 5;

    private WorldWalkers() {}

    private static TagKey<Biome> tag(String id) {
        return TagKey.create(Registries.BIOME, ResourceLocation.parse(id));
    }

    static EntityType<BlightedZombie> typeFor(Holder<Biome> biome) {
        if (biome.is(DRY) || biome.is(BADLANDS) || biome.is(SAVANNA)) return ModEntities.PARCHED_WALKER.get();
        if (biome.is(COLD) || biome.is(SNOWY)) return ModEntities.FROSTBITTEN_WALKER.get();
        if (biome.is(SWAMP) || biome.is(JUNGLE)) return ModEntities.SODDEN_WALKER.get();
        return ModEntities.TATTERED_WALKER.get();
    }

    /**
     * H tier of a natural spawn. Over the week the mix slides from mostly last night's tier to tonight's:
     * the share of tonight's tier goes 1:100 on the day after a horde night up to 100:1, and on the day before the
     * next horde night it is 100%.
     */
    static int pickTier(net.minecraft.server.level.ServerLevel level, net.minecraft.util.RandomSource random) {
        var st = dev.aleksey.hordes.director.HordeState.get(level.getServer());
        int now = dev.aleksey.hordes.director.NightPlan.tier(st.week);
        int prev = dev.aleksey.hordes.director.NightPlan.tier(Math.max(1, st.week - 1));
        if (now == prev) return now;
        long d = level.getDayTime() / 24000L - (st.nightDay - dev.aleksey.hordes.director.HordeState.DAYS_PER_WEEK);
        if (d >= dev.aleksey.hordes.director.HordeState.DAYS_PER_WEEK - 1) return now;
        double p = Math.max(0, d) / (double) (dev.aleksey.hordes.director.HordeState.DAYS_PER_WEEK - 1);
        double wNew = Math.pow(100, p), wOld = Math.pow(100, 1 - p);
        return random.nextDouble() < wNew / (wNew + wOld) ? now : prev;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onFinalize(FinalizeSpawnEvent event) {
        if (!dev.aleksey.hordes.WorldConfig.REPLACE_NATURAL.get()) return;
        Mob mob = event.getEntity();
        EntityType<?> t = mob.getType();
        if (t != EntityType.ZOMBIE && t != EntityType.HUSK && t != EntityType.ZOMBIE_VILLAGER) return;
        MobSpawnType spawn = event.getSpawnType();
        if (spawn != MobSpawnType.NATURAL && spawn != MobSpawnType.CHUNK_GENERATION) return;
        ServerLevelAccessor level = event.getLevel();
        // Player-lit compounds are safe: no natural zombie ever spawns where placed lights shine.
        if (spawn == MobSpawnType.NATURAL
                && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mob.blockPosition()) >= LIT_BLOCK_LIGHT) {
            event.setSpawnCancelled(true);
            return;
        }
        BlightedZombie walker = typeFor(level.getBiome(mob.blockPosition())).create(level.getLevel());
        if (walker == null) return;
        walker.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0);
        walker.finalizeSpawn(level, event.getDifficulty(), spawn, null);
        walker.setWorldTier(pickTier(level.getLevel(), level.getRandom()));
        level.addFreshEntity(walker);
        event.setSpawnCancelled(true);
    }
}

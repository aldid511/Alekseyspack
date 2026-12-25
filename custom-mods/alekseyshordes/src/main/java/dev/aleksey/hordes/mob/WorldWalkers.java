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
 * Natural zombie spawns outside the overworld and from chunk generation (WorldSpawner does the overworld) become regular
 * infected ({@link RegularMix}). With biomeWalkers in the config, plain walkers look like their biome instead: parched
 * (dry), frostbitten (cold), sodden (wet) or tattered (everything else). Spawns from commands, spawn eggs,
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

    /** A zombie for above ground: a regular one, mostly a walker. */
    public static EntityType<BlightedZombie> typeFor(Holder<Biome> biome, int tier, net.minecraft.util.RandomSource rnd) {
        EntityType<BlightedZombie> type = RegularMix.pick(tier, RegularMix.WORLD, rnd);
        return type == ModEntities.REGULAR_WALKER.get() && dev.aleksey.hordes.WorldConfig.BIOME_WALKERS.get() ? biomeWalker(biome) : type;
    }

    private static EntityType<BlightedZombie> biomeWalker(Holder<Biome> biome) {
        if (biome.is(DRY) || biome.is(BADLANDS) || biome.is(SAVANNA)) return ModEntities.PARCHED_WALKER.get();
        if (biome.is(COLD) || biome.is(SNOWY)) return ModEntities.FROSTBITTEN_WALKER.get();
        if (biome.is(SWAMP) || biome.is(JUNGLE)) return ModEntities.SODDEN_WALKER.get();
        return ModEntities.TATTERED_WALKER.get();
    }

    /** H tier of a natural spawn: over the week the mix slides from last night's tier to tonight's (WorldPlan.newTierShare). */
    public static int pickTier(net.minecraft.server.level.ServerLevel level, net.minecraft.util.RandomSource random) {
        var st = dev.aleksey.hordes.director.HordeState.get(level.getServer());
        int now = dev.aleksey.hordes.director.NightPlan.tier(st.week);
        int prev = dev.aleksey.hordes.director.NightPlan.tier(Math.max(1, st.week - 1));
        return now == prev || random.nextDouble() < WorldPlan.newTierShare(WorldSpawner.daysToNight(level, st)) ? now : prev;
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
        // The overworld has its own spawners, above ground (WorldSpawner) and below (CaveSpawner). Vanilla would add up to
        // its full monster cap of zombies to both, from the first night on.
        if (spawn == MobSpawnType.NATURAL && level.getLevel().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            event.setSpawnCancelled(true);
            return;
        }
        // Player-lit compounds are safe: no natural zombie ever spawns where placed lights shine.
        if (spawn == MobSpawnType.NATURAL
                && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, mob.blockPosition()) >= LIT_BLOCK_LIGHT) {
            event.setSpawnCancelled(true);
            return;
        }
        int tier = pickTier(level.getLevel(), level.getRandom());
        BlightedZombie walker = typeFor(level.getBiome(mob.blockPosition()), tier, level.getRandom()).create(level.getLevel());
        if (walker == null) return;
        walker.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0);
        walker.finalizeSpawn(level, event.getDifficulty(), spawn, null);
        walker.setWorldTier(tier, RegularMix.steps(walker.kind(), tier));
        level.addFreshEntity(walker);
        event.setSpawnCancelled(true);
    }
}

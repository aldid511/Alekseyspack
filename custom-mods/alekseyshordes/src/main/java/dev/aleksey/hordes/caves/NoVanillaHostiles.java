package dev.aleksey.hordes.caves;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Vanilla hostile mobs (zombies, spiders, slimes, creepers, ...) never spawn on their own: only the horde director,
 * dens, spawners, eggs and commands create enemies. Blocks natural, chunk-generation, patrol and reinforcement spawns
 * of any hostile (Enemy) mob from the minecraft namespace. Passive animals are untouched.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class NoVanillaHostiles {
    private NoVanillaHostiles() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (!(mob instanceof Enemy)) return;
        if (!"minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace())) return;
        MobSpawnType t = event.getSpawnType();
        if (t == MobSpawnType.NATURAL || t == MobSpawnType.CHUNK_GENERATION || t == MobSpawnType.PATROL
                || t == MobSpawnType.REINFORCEMENT) {
            event.setSpawnCancelled(true);
        }
    }
}

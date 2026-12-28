package dev.aleksey.hordes.atlanta;

import com.google.gson.JsonArray;
import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

/** A new Atlanta world starts at one of the map's starting places for week 1, on the far outskirts. */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
final class AtlantaSpawn {
    private AtlantaSpawn() {}

    @SubscribeEvent
    static void onCreateSpawn(LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(level.getChunkSource().getGenerator() instanceof AtlantaGenerator)) return;
        AtlantaMap map = AtlantaMap.get();
        JsonArray starts = map.data.getAsJsonObject("starts").getAsJsonArray("1"), at = starts.get((int) Math.floorMod(level.getSeed(), (long) starts.size())).getAsJsonArray();
        int x = at.get(0).getAsInt(), z = at.get(1).getAsInt();
        event.getSettings().setSpawn(new BlockPos(x, map.free(x, z), z), 0);
        event.setCanceled(true);
    }
}

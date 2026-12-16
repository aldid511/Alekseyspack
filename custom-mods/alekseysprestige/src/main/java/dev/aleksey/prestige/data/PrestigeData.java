package dev.aleksey.prestige.data;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** All players' prestige data, saved with the world (overworld data storage), keyed by player UUID. */
public final class PrestigeData extends SavedData {
    private static final String NAME = "alekseysprestige";
    private final Map<UUID, PlayerPrestige> players = new HashMap<>();
    /** Number of fresh prestige islands placed so far; the next one goes in the next slot. */
    public int islandCounter;

    public static final SavedData.Factory<PrestigeData> FACTORY =
            new SavedData.Factory<>(PrestigeData::new, PrestigeData::load, null);

    public static PrestigeData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public PlayerPrestige of(UUID id) {
        return players.computeIfAbsent(id, k -> new PlayerPrestige());
    }

    private static PrestigeData load(CompoundTag tag, HolderLookup.Provider registries) {
        PrestigeData data = new PrestigeData();
        data.islandCounter = tag.getInt("islandCounter");
        ListTag list = tag.getList("players", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            data.players.put(entry.getUUID("id"), PlayerPrestige.load(entry.getCompound("data")));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        players.forEach((id, p) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", id);
            entry.put("data", p.save());
            list.add(entry);
        });
        tag.put("players", list);
        tag.putInt("islandCounter", islandCounter);
        return tag;
    }
}

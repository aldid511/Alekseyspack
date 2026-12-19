package dev.aleksey.hordes.infection;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** World backup of every Revenant's items, keyed by the Revenant's UUID, so a lost entity can never eat a player's gear. */
public class RevenantVault extends SavedData {
    private static final String NAME = "alekseyshordes_revenants";
    private static final Factory<RevenantVault> FACTORY = new Factory<>(RevenantVault::new, RevenantVault::load, null);

    private final Map<UUID, ListTag> items = new HashMap<>();

    public static RevenantVault get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public void put(UUID revenant, ListTag stacks) { items.put(revenant, stacks); setDirty(); }

    /** Returns and forgets the stored items (null if none). */
    public ListTag take(UUID revenant) {
        ListTag t = items.remove(revenant);
        if (t != null) setDirty();
        return t;
    }

    public Map<UUID, ListTag> all() { return Map.copyOf(items); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag all = new CompoundTag();
        items.forEach((id, list) -> all.put(id.toString(), list));
        tag.put("Items", all);
        return tag;
    }

    public static RevenantVault load(CompoundTag tag, HolderLookup.Provider registries) {
        RevenantVault v = new RevenantVault();
        CompoundTag all = tag.getCompound("Items");
        for (String key : all.getAllKeys()) {
            try { v.items.put(UUID.fromString(key), all.getList(key, Tag.TAG_COMPOUND)); } catch (IllegalArgumentException ignored) {}
        }
        return v;
    }
}

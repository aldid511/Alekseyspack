package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.defense.DefenseRegistry;
import dev.aleksey.hordes.director.HordeState;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The buildings with random loot spots, one list per dimension. After a horde night a building that somebody searched
 * deals its loot out anew, with fewer containers, once it is loaded and nobody is near. What players built stays.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class LootBuildings extends SavedData {
    private static final String NAME = "alekseyshordes_loot_buildings";
    private static final Factory<LootBuildings> FACTORY = new Factory<>(LootBuildings::new, LootBuildings::load, null);
    private static final int PERIOD = 100, PHASE = 61;
    /** No new loot with a player this close, or this close to a Home Block or refractory. */
    private static final int WATCHED = 40, HOME = 64;

    static final class Building {
        final String kinds, fills;
        final BoundingBox box;
        /** Where each spot is; null while its marker has not reported yet. */
        final BlockPos[] spots;
        int week;

        Building(String kinds, String fills, BoundingBox box, int week) {
            this.kinds = kinds;
            this.fills = fills;
            this.box = box;
            this.week = week;
            spots = new BlockPos[kinds.length()];
        }
    }

    private final Map<String, Building> buildings = new LinkedHashMap<>();

    static LootBuildings get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(FACTORY, NAME); }

    /** A marker reports its spot the first time the building loads. */
    void note(ServerLevel level, BlockPos origin, String kinds, String fills, BoundingBox box, int index, BlockPos pos) {
        Building b = buildings.computeIfAbsent(origin.asLong() + " " + kinds.hashCode(), k -> new Building(kinds, fills, box, HordeState.get(level.getServer()).week));
        if (index < b.spots.length) b.spots[index] = pos;
        setDirty();
    }

    @SubscribeEvent
    public static void onTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % PERIOD != PHASE || LootConfig.RESTOCK.get() <= 0) return;
        LootBuildings data = get(level);
        int week = HordeState.get(level.getServer()).week;
        for (Building b : data.buildings.values()) {
            if (b.week >= week || !ready(level, b.box)) continue;
            b.week = week;
            data.setDirty();
            if (LootSpots.dealAgain(level, b, week)) return; // one building at a time
        }
    }

    private static boolean ready(ServerLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) if (level.getChunkSource().getChunkNow(x, z) == null) return false;
        }
        if (level.players().stream().anyMatch(p -> !p.isSpectator() && near(box, p.blockPosition(), WATCHED))) return false;
        return DefenseRegistry.get(level.getServer()).entries().stream().noneMatch(e -> e.dimension().equals(level.dimension()) && near(box, e.pos(), HOME));
    }

    private static boolean near(BoundingBox box, BlockPos p, int range) { return box.inflatedBy(range).isInside(p); }

    /** Lets the buildings within a range think a week has passed. For tests. */
    public int nextWeek(BlockPos at, int range) {
        int n = 0;
        for (Building b : buildings.values()) if (near(b.box, at, range)) { b.week = -1; n++; }
        setDirty();
        return n;
    }

    // ---------------------------------------------------------------- saving

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        buildings.forEach((key, b) -> {
            CompoundTag t = new CompoundTag();
            t.putString("key", key);
            t.putString("kinds", b.kinds);
            t.putString("fills", b.fills);
            t.putInt("week", b.week);
            t.putIntArray("box", new int[] {b.box.minX(), b.box.minY(), b.box.minZ(), b.box.maxX(), b.box.maxY(), b.box.maxZ()});
            long[] at = new long[b.spots.length];
            for (int i = 0; i < at.length; i++) at[i] = b.spots[i] == null ? Long.MIN_VALUE : b.spots[i].asLong();
            t.putLongArray("spots", at);
            list.add(t);
        });
        tag.put("buildings", list);
        tag.putInt(HordeState.CALENDAR_KEY, HordeState.CALENDAR);
        return tag;
    }

    private static LootBuildings load(CompoundTag tag, HolderLookup.Provider registries) {
        LootBuildings data = new LootBuildings();
        int shift = HordeState.weekShift(tag);
        for (Tag e : tag.getList("buildings", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) e;
            int[] b = t.getIntArray("box");
            long[] at = t.getLongArray("spots");
            if (b.length != 6) continue;
            Building made = new Building(t.getString("kinds"), t.getString("fills"), new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]), t.getInt("week") + shift);
            for (int i = 0; i < Math.min(at.length, made.spots.length); i++) if (at[i] != Long.MIN_VALUE) made.spots[i] = BlockPos.of(at[i]);
            data.buildings.put(t.getString("key"), made);
        }
        return data;
    }
}

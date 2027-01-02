package dev.aleksey.hordes.hotzone;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaMap;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;

/**
 * The hot zones of this world, saved with the overworld. Which ones are real is in the config; the map says where they
 * are, and each centers on the office tower or bunker standing in it. Numbers and rules: {@link HotZone}; the fight:
 * {@link HotZoneFight}; what players see: {@link HotZoneView}.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HotZones extends SavedData {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NAME = "alekseyshordes_hot_zones";
    /** The buildings a zone can center on, and how far from the planned middle one may stand. */
    private static final String TOWER = "city/headquarters", BUNKER = "landmark/bunker";
    private static final int HEART_NEAR = 150;
    /** The tower's box: from its basement to above its roof. The bunker's: from its lower level to above its hatch house. */
    static final int BELOW = 8, BUNKER_BELOW = 18;
    private static final int ABOVE = 92, BUNKER_ABOVE = 8;

    final List<HotZone> zones = new ArrayList<>();

    public static HotZones get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(HotZones::new, HotZones::load), NAME);
    }

    private static HotZones load(CompoundTag tag, HolderLookup.Provider registries) {
        HotZones h = new HotZones();
        for (Tag t : tag.getList("Zones", Tag.TAG_COMPOUND)) h.zones.add(HotZone.load((CompoundTag) t));
        return h;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (HotZone z : zones) list.add(z.save());
        tag.put("Zones", list);
        return tag;
    }

    public List<HotZone> all() { return java.util.Collections.unmodifiableList(zones); }

    /** The zone whose ground this is, cleared ones included, or null. */
    @Nullable
    public static HotZone at(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return null;
        for (HotZone z : get(level.getServer()).zones) if (z.holds(pos.getX(), pos.getZ())) return z;
        return null;
    }

    /** True where the ordinary walkers and herds stay out: a zone has its own zombies, and a cleared one stays clean. */
    public static boolean ownsSpawns(ServerLevel level, BlockPos pos) {
        HotZone z = at(level, pos);
        return z != null && (!z.cleared() || HotZoneConfig.CLEAN_STAYS_CLEAN.get());
    }

    // ---- the zones of the map ---------------------------------------------------------------------------

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (level.getChunkSource().getGenerator() instanceof AtlantaGenerator) get(event.getServer()).fromMap();
    }

    /** Adds the zones the config switches on and this world does not have yet. They have been growing since day 1. */
    private void fromMap() {
        JsonArray planned = AtlantaMap.get().data.getAsJsonArray("hot_zones");
        for (int id : HotZoneConfig.ACTIVE.get()) {
            if (id >= planned.size() || zones.stream().anyMatch(z -> z.id == id)) continue;
            HotZone z = fromMap(id, planned.get(id).getAsJsonObject());
            if (z == null) LOG.warn("Hot zone {} has no tower or bunker yet, so it stays off", id);
            else {
                zones.add(z);
                setDirty();
            }
        }
    }

    @Nullable
    private static HotZone fromMap(int id, JsonObject o) {
        int x = o.get("x").getAsInt(), z = o.get("z").getAsInt();
        boolean bunker = o.get("heart").getAsString().equals("bunker");
        int[] lot = AtlantaPlaces.get().nearestLot(bunker ? BUNKER : TOWER, x, z, HEART_NEAR);
        if (lot == null) return null;
        int mx = (lot[0] + lot[2]) / 2, mz = (lot[1] + lot[3]) / 2, ground = AtlantaMap.get().free(mx, mz);
        // the bunker's yard is wider than its rooms by a block, and the land beside them is not part of it
        int in = bunker ? 1 : 0;
        BoundingBox heart = new BoundingBox(lot[0] + in, ground - (bunker ? BUNKER_BELOW : BELOW), lot[1] + in, lot[2] - 1 - in, ground + (bunker ? BUNKER_ABOVE : ABOVE), lot[3] - 1 - in);
        return new HotZone(id, place(x, z), mx, mz, o.get("radius").getAsInt(), heart, bunker, lot[4], 0);
    }

    /** The city or town it is in. */
    private static String place(int x, int z) {
        String best = "";
        double near = Double.MAX_VALUE;
        for (String kind : new String[] {"cities", "towns"}) {
            for (var e : AtlantaMap.get().data.getAsJsonArray(kind)) {
                JsonObject o = e.getAsJsonObject();
                double d = Math.hypot(o.get("x").getAsInt() - x, o.get("z").getAsInt() - z);
                if (d >= near) continue;
                near = d;
                best = o.get("name").getAsString();
            }
        }
        return best;
    }

    /** Puts a zone back to day 1 of today. */
    HotZone renew(HotZone old, long today) {
        HotZone z = new HotZone(old.id, old.name, old.x, old.z, old.save().getInt("Planned"), old.tower, old.bunker, old.save().getInt("Front"), today);
        zones.replaceAll(o -> o == old ? z : o);
        setDirty();
        return z;
    }

    // ---- the end of one ---------------------------------------------------------------------------------

    void onCleared(ServerLevel level, HotZone zone) {
        setDirty();
        LOG.info("Hot zone {} cleared after {} days of growth", zone.name, zone.days());
        HotZoneFight.remove(level, zone);
        HotZoneView.cleared(level, zone);
        NeoForge.EVENT_BUS.post(new HotZoneClearedEvent(level, zone));
    }
}

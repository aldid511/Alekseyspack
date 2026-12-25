package dev.aleksey.hordes.director;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Saved director state: which week we are on, the day of the next night, and what has been announced. */
public class HordeState extends SavedData {
    private static final String NAME = "alekseyshordes_director";
    private static final Factory<HordeState> FACTORY = new Factory<>(HordeState::new, HordeState::load, null);

    public static final long DAYS_PER_WEEK = 7;
    /** The first horde night is the evening of day 21 (20 when counted from 0). */
    public static final long FIRST_NIGHT_DAY = NightPlan.FIRST_WEEK * DAYS_PER_WEEK - 1;

    /**
     * Version of the week numbers in saved data. Until 0.7.75 (no version saved) week 1 was the first horde night;
     * now that is week 3. Old numbers are moved up on loading, so an old world keeps its tier and its next night.
     */
    public static final int CALENDAR = 2;
    public static final String CALENDAR_KEY = "Calendar";

    /** What to add to a week number that was saved in this tag. */
    public static int weekShift(CompoundTag tag) { return tag.getInt(CALENDAR_KEY) >= CALENDAR ? 0 : NightPlan.FIRST_WEEK - 1; }

    /** 1-based calendar week. From week 3 on: the week of the NEXT or CURRENT horde night. */
    public int week = 1;
    /** 0-based day number whose evening starts the night. */
    public long nightDay = FIRST_NIGHT_DAY;
    public boolean night = false;
    /** Night day for which the warning was already sent, -1 for none. */
    public long warnedFor = -1;
    public boolean enabled = true;
    /**
     * The world began on the calendar with the first horde night in week 3. Worlds from before that never get the calls
     * that lead up to it, and never turn hardcore by themselves.
     */
    public boolean story = true;
    /** From the first horde night on: a player without a placed Home Block who dies stays dead. */
    public boolean hardcore = false;
    /** Mobs still to spawn this night, per team key (owner or player uuid). Saved, so quitting mid-night skips nothing. */
    public final Map<UUID, Integer> queue = new LinkedHashMap<>();
    /** True once this night's first horde mob spawned (a night is only won after that). */
    public boolean spawned = false;
    /** Game time this night started. */
    public long nightStart = 0;
    /** For the dawn report: horde mobs killed per team, and damage taken per team and defense block kind. */
    public final Map<UUID, Integer> kills = new LinkedHashMap<>();
    public final Map<UUID, Map<String, Integer>> damage = new LinkedHashMap<>();
    /** Day of the last den raid roll. */
    public long lastRaidDay = -1;
    /** No den raids before this day (an EMP hit the tower). */
    public long raidsOffUntil = -1;
    /** Game time of the first director pass after loading; not saved. Horde mobs in chunks still loading are not counted yet. */
    public transient long loadedAt = -1;

    /** Clears the per-night data. */
    public void resetNight() {
        queue.clear();
        kills.clear();
        damage.clear();
        spawned = false;
        setDirty();
    }

    public static HordeState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public void touch() { setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(CALENDAR_KEY, CALENDAR);
        tag.putBoolean("Story", story);
        tag.putBoolean("Hardcore", hardcore);
        tag.putInt("Week", week);
        tag.putLong("NightDay", nightDay);
        tag.putBoolean("Night", night);
        tag.putLong("WarnedFor", warnedFor);
        tag.putBoolean("Enabled", enabled);
        tag.putLong("LastRaidDay", lastRaidDay);
        tag.putLong("RaidsOffUntil", raidsOffUntil);
        tag.putBoolean("Spawned", spawned);
        tag.putLong("NightStart", nightStart);
        tag.put("Queue", counts(queue));
        tag.put("Kills", counts(kills));
        CompoundTag dmg = new CompoundTag();
        damage.forEach((team, byKind) -> {
            CompoundTag t = new CompoundTag();
            byKind.forEach(t::putInt);
            dmg.put(team.toString(), t);
        });
        tag.put("Damage", dmg);
        return tag;
    }

    public static HordeState load(CompoundTag tag, HolderLookup.Provider registries) {
        HordeState s = new HordeState();
        s.week = Math.max(1, tag.getInt("Week")) + weekShift(tag);
        s.story = tag.getBoolean("Story");
        s.hardcore = tag.getBoolean("Hardcore");
        s.nightDay = tag.contains("NightDay") ? tag.getLong("NightDay") : FIRST_NIGHT_DAY;
        s.night = tag.getBoolean("Night");
        s.warnedFor = tag.contains("WarnedFor") ? tag.getLong("WarnedFor") : -1;
        s.enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        s.lastRaidDay = tag.contains("LastRaidDay") ? tag.getLong("LastRaidDay") : -1;
        s.raidsOffUntil = tag.contains("RaidsOffUntil") ? tag.getLong("RaidsOffUntil") : -1;
        s.spawned = tag.getBoolean("Spawned");
        s.nightStart = tag.getLong("NightStart");
        read(tag.getCompound("Queue"), s.queue);
        read(tag.getCompound("Kills"), s.kills);
        CompoundTag dmg = tag.getCompound("Damage");
        for (String key : dmg.getAllKeys()) {
            CompoundTag t = dmg.getCompound(key);
            Map<String, Integer> byKind = new TreeMap<>();
            for (String kind : t.getAllKeys()) byKind.put(kind, t.getInt(kind));
            try { s.damage.put(UUID.fromString(key), byKind); } catch (IllegalArgumentException ignored) {}
        }
        return s;
    }

    private static CompoundTag counts(Map<UUID, Integer> map) {
        CompoundTag t = new CompoundTag();
        map.forEach((id, n) -> t.putInt(id.toString(), n));
        return t;
    }

    private static void read(CompoundTag t, Map<UUID, Integer> into) {
        for (String key : t.getAllKeys()) {
            try { into.put(UUID.fromString(key), t.getInt(key)); } catch (IllegalArgumentException ignored) {}
        }
    }
}

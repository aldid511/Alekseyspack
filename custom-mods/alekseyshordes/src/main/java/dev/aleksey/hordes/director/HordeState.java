package dev.aleksey.hordes.director;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Saved director state: which week we are on, the day of the next night, and what has been announced. */
public class HordeState extends SavedData {
    private static final String NAME = "alekseyshordes_director";
    private static final Factory<HordeState> FACTORY = new Factory<>(HordeState::new, HordeState::load, null);

    /** First blood moon night is the evening of day 6 (0-based), so players get six days. */
    public static final long FIRST_NIGHT_DAY = 6;
    public static final long DAYS_PER_WEEK = 7;

    /** 1-based week of the NEXT or CURRENT night. */
    public int week = 1;
    /** 0-based day number whose evening starts the night. */
    public long nightDay = FIRST_NIGHT_DAY;
    public boolean night = false;
    /** Night day for which the warning was already sent, -1 for none. */
    public long warnedFor = -1;
    public boolean enabled = true;

    public static HordeState get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public void touch() { setDirty(); }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Week", week);
        tag.putLong("NightDay", nightDay);
        tag.putBoolean("Night", night);
        tag.putLong("WarnedFor", warnedFor);
        tag.putBoolean("Enabled", enabled);
        return tag;
    }

    public static HordeState load(CompoundTag tag, HolderLookup.Provider registries) {
        HordeState s = new HordeState();
        s.week = Math.max(1, tag.getInt("Week"));
        s.nightDay = tag.contains("NightDay") ? tag.getLong("NightDay") : FIRST_NIGHT_DAY;
        s.night = tag.getBoolean("Night");
        s.warnedFor = tag.contains("WarnedFor") ? tag.getLong("WarnedFor") : -1;
        s.enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        return s;
    }
}

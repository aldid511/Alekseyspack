package dev.aleksey.survival.client;

import java.util.HashMap;
import java.util.Map;
import net.neoforged.fml.ModList;

/** What our screens ask of EMI, by its own settings and only while they are open. */
final class Emi {
    private static final Map<String, Boolean> BEFORE = new HashMap<>();

    private Emi() {}

    /** The search bar sits at the bottom middle, on top of our hotbar row: it goes to the side. */
    static void barAside(boolean on) { set("centerSearchBar", on); }

    /** Searching a box takes the whole width, and there is no time for recipes. */
    static void hidden(boolean on) { set("enabled", on); }

    /** Turns a setting off, or gives it back as it was. */
    private static void set(String setting, boolean off) {
        if (!ModList.get().isLoaded("emi") || off == BEFORE.containsKey(setting)) return;
        try {
            var field = Class.forName("dev.emi.emi.config.EmiConfig").getField(setting);
            if (off) BEFORE.put(setting, field.getBoolean(null));
            field.setBoolean(null, !off && BEFORE.remove(setting));
        } catch (ReflectiveOperationException e) {
            com.mojang.logging.LogUtils.getLogger().warn("[alekseyssurvival] EMI's setting {} can't be changed", setting, e);
        }
    }
}

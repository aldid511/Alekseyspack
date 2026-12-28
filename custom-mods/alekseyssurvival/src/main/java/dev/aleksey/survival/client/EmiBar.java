package dev.aleksey.survival.client;

import java.lang.reflect.Field;
import net.neoforged.fml.ModList;

/** EMI's search bar sits at the bottom middle, on top of our hotbar row. While our screen is open it goes to the side, by EMI's own setting. */
final class EmiBar {
    private static Boolean before;

    private EmiBar() {}

    static void aside(boolean on) {
        if (!ModList.get().isLoaded("emi") || on == (before != null)) return;
        try {
            Field middle = Class.forName("dev.emi.emi.config.EmiConfig").getField("centerSearchBar");
            if (on) {
                before = middle.getBoolean(null);
                middle.setBoolean(null, false);
            } else {
                middle.setBoolean(null, before);
                before = null;
            }
        } catch (ReflectiveOperationException e) {
            com.mojang.logging.LogUtils.getLogger().warn("[alekseyssurvival] EMI's search bar can't be moved", e);
            before = on ? Boolean.TRUE : null;
        }
    }
}

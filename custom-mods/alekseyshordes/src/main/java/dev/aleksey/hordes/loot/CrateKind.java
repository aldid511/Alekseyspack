package dev.aleksey.hordes.loot;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** Crate categories. The block state holds the building's preferred kind; the kind is rolled again on open. */
public enum CrateKind implements StringRepresentable {
    MEDICAL, WEAPONS, FOOD, UTILITY;

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}

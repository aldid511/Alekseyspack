package dev.aleksey.hordes.village;

import dev.aleksey.hordes.loot.CrateKind;
import net.minecraft.util.RandomSource;

/** Building types for village lots. Non-house types use a fixed crate kind and their own walls or layout. */
public enum Building {
    HOUSE(null), CLINIC(CrateKind.MEDICAL), ARMORY(CrateKind.WEAPONS), GAS_STATION(CrateKind.FOOD);

    private final CrateKind kind;

    Building(CrateKind kind) {
        this.kind = kind;
    }

    /** Fixed crate kind for this building, or null for a house (its kind is rolled). */
    public CrateKind kind() {
        return kind;
    }

<<<<<<< HEAD
    /** Small village mix: houses 55%, clinic 15%, armory 15%, gas station 15%. */
    public static Building pick(RandomSource rnd, boolean large) {
        float r = rnd.nextFloat();
        if (large) return r < 0.35f ? HOUSE : r < 0.60f ? CLINIC : r < 0.85f ? ARMORY : GAS_STATION;
=======
    /** Houses 55%, clinic 15%, armory 15%, gas station 15%. */
    public static Building pick(RandomSource rnd) {
        float r = rnd.nextFloat();
>>>>>>> origin/main
        return r < 0.55f ? HOUSE : r < 0.70f ? CLINIC : r < 0.85f ? ARMORY : GAS_STATION;
    }
}

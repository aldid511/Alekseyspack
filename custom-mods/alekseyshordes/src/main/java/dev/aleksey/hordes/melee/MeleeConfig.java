package dev.aleksey.hordes.melee;

import net.neoforged.neoforge.common.ModConfigSpec;

/** What a melee hit is worth by where it was aimed (config/alekseyshordes-melee.toml). The head is full damage. */
public final class MeleeConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.DoubleValue TORSO, ARM, LEG;
    public static final ModConfigSpec.BooleanValue SHOW_HIT;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.push("aim");
        TORSO = b.comment("Share of head damage for a hit on the torso").defineInRange("torso", 0.7, 0.0, 1.0);
        ARM = b.comment("Share of head damage for a hit on an arm").defineInRange("arm", 0.5, 0.0, 1.0);
        LEG = b.comment("Share of head damage for a hit on the legs").defineInRange("leg", 0.5, 0.0, 1.0);
        SHOW_HIT = b.comment("Show above the hotbar which part each melee swing hit").define("showHit", true);
        b.pop();
        SPEC = b.build();
    }

    private MeleeConfig() {}
}

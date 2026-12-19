package dev.aleksey.hordes.director;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Tunables of the horde night director (config/alekseyshordes-director.toml). Read live, no restart needed. */
public final class DirectorConfig {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue LIVE_CAP;
    private static final ModConfigSpec.IntValue SAFE_RADIUS;
    private static final ModConfigSpec.IntValue MAX_SPAWNS_PER_PASS;
    private static final ModConfigSpec.BooleanValue GLOW;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        LIVE_CAP = b.comment("Most horde mobs alive per team at once").defineInRange("liveCap", 100, 10, 1000);
        SAFE_RADIUS = b.comment("No horde mob spawns within this many blocks of a Home Block or refractory").defineInRange("safeRadius", 64, 16, 128);
        MAX_SPAWNS_PER_PASS = b.comment("Squads (spawn events) per spawn pass, per team").defineInRange("squadsPerPass", 5, 1, 20);
        GLOW = b.comment("Highlight horde mobs with the glowing outline").define("glow", true);
        SPEC = b.build();
    }

    private DirectorConfig() {}

    public static int liveCap() { return SPEC.isLoaded() ? LIVE_CAP.get() : 100; }
    public static int safeRadius() { return SPEC.isLoaded() ? SAFE_RADIUS.get() : 64; }
    public static int squadsPerPass() { return SPEC.isLoaded() ? MAX_SPAWNS_PER_PASS.get() : 5; }
    public static boolean glow() { return !SPEC.isLoaded() || GLOW.get(); }
}

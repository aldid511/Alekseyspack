package dev.aleksey.hordes.director;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Tunables of the horde night director (config/alekseyshordes-director.toml). Read live, no restart needed. */
public final class DirectorConfig {
    public static final ModConfigSpec SPEC;
    /** Provisional until tested in game (/horde cap). To raise it for existing worlds too, rename the config key: files keep their old value. */
    private static final int DEFAULT_LIVE_CAP = 100;
    private static final ModConfigSpec.IntValue LIVE_CAP;
    private static final ModConfigSpec.IntValue SAFE_RADIUS;
    private static final ModConfigSpec.IntValue MAX_SPAWNS_PER_PASS;
    private static final ModConfigSpec.IntValue REFRACTORY_RANGE;
    private static final ModConfigSpec.BooleanValue GLOW;
    private static final ModConfigSpec.DoubleValue BLOCK_DAMAGE;
    private static final ModConfigSpec.BooleanValue HOLD_NIGHT;
    private static final ModConfigSpec.DoubleValue DEFENSE_DAMAGE;
    private static final ModConfigSpec.BooleanValue DEN_RAIDS;
    private static final ModConfigSpec.BooleanValue HOMELESS_HARDCORE;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        LIVE_CAP = b.comment("Most horde mobs alive per team at once. The rest of the night's horde waits and spawns as these die. In game: /horde cap <n>")
                .defineInRange("liveCap", DEFAULT_LIVE_CAP, 10, 1000);
        SAFE_RADIUS = b.comment("No horde mob spawns within this many blocks of a Home Block or refractory").defineInRange("safeRadius", 64, 16, 128);
        REFRACTORY_RANGE = b.comment("A refractory must stand within this many blocks (sideways) of its owner's Home Block. Further off, or with no Home Block, it is dark and keeps no horde spawns away. 0 = no limit")
                .defineInRange("refractoryRange", 128, 0, 1024);
        MAX_SPAWNS_PER_PASS = b.comment("Squads (spawn events) per spawn pass, per team").defineInRange("squadsPerPass", 5, 1, 20);
        GLOW = b.comment("Highlight horde mobs with the glowing outline").define("glow", true);
        DEFENSE_DAMAGE = b.comment("Multiplier on all damage to Home Blocks and refractories. 1 = normal, 0 = invulnerable (for tests)").defineInRange("defenseDamage", 1.0, 0.0, 10.0);
        HOLD_NIGHT = b.comment("Night does not turn to day until every horde mob is dead").define("holdNight", true);
        BLOCK_DAMAGE = b.comment("Multiplier on the damage horde mobs do to walls (on top of their attack damage)").defineInRange("blockDamageMultiplier", 3.0, 0.1, 50.0);
        DEN_RAIDS = b.comment("Uncleared dens near a base send raiding parties between horde nights").define("denRaids", true);
        HOMELESS_HARDCORE = b.comment("From the first horde night on, a player without a placed Home Block who dies stays dead (spectator). Worlds from before the day 21 calendar are never affected")
                .define("homelessHardcore", true);
        SPEC = b.build();
    }

    private DirectorConfig() {}

    public static int liveCap() { return SPEC.isLoaded() ? LIVE_CAP.get() : DEFAULT_LIVE_CAP; }
    /** Changes the live cap and saves it to the config file. */
    public static void setLiveCap(int cap) { LIVE_CAP.set(cap); LIVE_CAP.save(); }
    public static int safeRadius() { return SPEC.isLoaded() ? SAFE_RADIUS.get() : 64; }
    public static int refractoryRange() { return SPEC.isLoaded() ? REFRACTORY_RANGE.get() : 128; }
    public static int squadsPerPass() { return SPEC.isLoaded() ? MAX_SPAWNS_PER_PASS.get() : 5; }
    public static double defenseDamage() { return SPEC.isLoaded() ? DEFENSE_DAMAGE.get() : 1.0; }
    public static boolean holdNight() { return !SPEC.isLoaded() || HOLD_NIGHT.get(); }
    public static double blockDamageMult() { return SPEC.isLoaded() ? BLOCK_DAMAGE.get() : 3.0; }
    public static boolean denRaids() { return !SPEC.isLoaded() || DEN_RAIDS.get(); }
    public static boolean homelessHardcore() { return !SPEC.isLoaded() || HOMELESS_HARDCORE.get(); }
    public static boolean glow() { return !SPEC.isLoaded() || GLOW.get(); }
}

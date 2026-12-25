package dev.aleksey.hordes;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Tuning for the world walkers (config/alekseyshordes-world-walkers.toml). Base stats per biome type live in
 * BlightedKind; these knobs scale them for the whole pack without touching code. Read when a walker spawns,
 * except the replacement switch and attack recovery which are read live.
 */
public final class WorldConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue REPLACE_NATURAL;
    public static final ModConfigSpec.IntValue GUNFIRE_HERD;
    public static final ModConfigSpec.DoubleValue WALKER_COUNT, TOWN_CROWD, GUN_NOISE;
    public static final ModConfigSpec.DoubleValue HEALTH_MULT, DAMAGE_MULT, SPEED_MULT, ATTACK_RECOVERY_MULT;
    public static final ModConfigSpec.DoubleValue WEEK_HEALTH, WEEK_DAMAGE, DAMAGE_CAP;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("World walkers: biome zombies that replace natural zombie spawns").push("world_walkers");
        REPLACE_NATURAL = b.comment("Zombies above ground: our own walkers and herds instead of vanilla spawns. false = none at all in the overworld")
                .define("replaceNaturalZombies", true);
        WALKER_COUNT = b.comment("Multiplies how many walkers may be around a player (WorldPlan has the numbers per week)").defineInRange("countMultiplier", 1.0, 0.0, 5.0);
        TOWN_CROWD = b.comment("Multiplies how much more crowded villages, towns and cities are than open country. 0 = no difference")
                .defineInRange("townCrowdMultiplier", 1.0, 0.0, 5.0);
        GUN_NOISE = b.comment("Blocks from which zombies come to a gunshot; half as far again for explosions").defineInRange("gunfireRange", 64.0, 0.0, 128.0);
        GUNFIRE_HERD = b.comment("Shots in a row that draw a new herd; one is forgotten every second. 0 = never").defineInRange("gunfireHerdShots", 90, 0, 10000);
        HEALTH_MULT = b.comment("Multiplies base health of every world walker").defineInRange("healthMultiplier", 1.0, 0.1, 20.0);
        DAMAGE_MULT = b.comment("Multiplies base damage").defineInRange("damageMultiplier", 1.0, 0.0, 20.0);
        SPEED_MULT = b.comment("Multiplies movement speed").defineInRange("speedMultiplier", 1.0, 0.2, 3.0);
        ATTACK_RECOVERY_MULT = b.comment("Multiplies the time between attacks (above 1 = slower)").defineInRange("attackRecoveryMultiplier", 1.0, 0.25, 5.0);
        WEEK_HEALTH = b.comment("Extra health per endless week (from week 10), as a fraction (0.10 = +10% per week), uncapped").defineInRange("weeklyHealthBonus", 0.10, 0.0, 2.0);
        WEEK_DAMAGE = b.comment("Extra damage per endless week, as a fraction").defineInRange("weeklyDamageBonus", 0.04, 0.0, 2.0);
        DAMAGE_CAP = b.comment("Cap on the weekly damage bonus, as a fraction").defineInRange("weeklyDamageCap", 0.60, 0.0, 10.0);
        b.pop();
        SPEC = b.build();
    }

    private WorldConfig() {}
}

package dev.aleksey.hordes;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Tuning for the world walkers (config/alekseyshordes-world-walkers.toml). Base stats per biome type live in
 * BlightedKind; these knobs scale them for the whole pack without touching code. Read when a walker spawns,
 * except the replacement switch and attack recovery which are read live.
 */
public final class WorldConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue REPLACE_NATURAL, STRESS_ENABLED;
    public static final ModConfigSpec.DoubleValue STRESS_DARK, STRESS_HORDE_NIGHT, STRESS_NEAR_ZOMBIES, STRESS_HIT, STRESS_ZOMBIE_HIT, STRESS_CALM, STRESS_SWAY;
    public static final ModConfigSpec.IntValue STRESS_ONSET_SECONDS, STRESS_SWAY_FROM, STRESS_WEAKNESS_FROM, INFECTION_MINUTES, INFECTION_FROM_DAY, GUNFIRE_HERD;
    public static final ModConfigSpec.DoubleValue INFECTION_CHANCE, WALKER_COUNT, TOWN_CROWD, GUN_NOISE;
    public static final ModConfigSpec.DoubleValue HEALTH_MULT, DAMAGE_MULT, SPEED_MULT, ATTACK_RECOVERY_MULT;
    public static final ModConfigSpec.DoubleValue WEEK_HEALTH, WEEK_DAMAGE, DAMAGE_CAP;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        // Named stress_meter, not stress: installs from before 0.7.51 have [stress] enabled = false saved on disk.
        b.comment("Stress meter, 0 to 100. Gains are points per second unless they say otherwise").push("stress_meter");
        STRESS_ENABLED = b.comment("Turn the stress meter on").define("enabled", true);
        STRESS_ONSET_SECONDS = b.comment("How long you must be in the dark, near zombies or in a horde night before stress starts to build")
                .defineInRange("onsetSeconds", 45, 0, 3600);
        STRESS_DARK = b.comment("Gain in the dark (light 4 or less); half as much again below Y 0").defineInRange("darkGain", 0.06, 0.0, 10.0);
        STRESS_HORDE_NIGHT = b.comment("Gain during a horde night").defineInRange("hordeNightGain", 0.06, 0.0, 10.0);
        STRESS_NEAR_ZOMBIES = b.comment("Gain while a blighted zombie is within 10 blocks").defineInRange("nearZombiesGain", 0.05, 0.0, 10.0);
        STRESS_HIT = b.comment("Points gained per hit taken").defineInRange("hitGain", 0.5, 0.0, 100.0);
        STRESS_ZOMBIE_HIT = b.comment("Points gained per hit from a blighted zombie").defineInRange("zombieHitGain", 1.5, 0.0, 100.0);
        STRESS_CALM = b.comment("Loss in light 12 or more; double beside a lit campfire, a fifth in dim light").defineInRange("calmLoss", 0.3, 0.0, 10.0);
        STRESS_SWAY_FROM = b.comment("Stress at which the camera starts to sway (101 = never)").defineInRange("swayFrom", 75, 1, 101);
        STRESS_SWAY = b.comment("Camera sway at 100 stress, in degrees").defineInRange("swayDegrees", 0.3, 0.0, 5.0);
        STRESS_WEAKNESS_FROM = b.comment("Stress at which you get Weakness I (101 = never)").defineInRange("weaknessFrom", 95, 1, 101);
        b.pop();
        b.comment("Zombie infection").push("infection");
        INFECTION_CHANCE = b.comment("Chance in percent that a blighted zombie's hit infects you").defineInRange("chancePercent", 2.0, 0.0, 100.0);
        INFECTION_FROM_DAY = b.comment("First day of the world on which a hit can infect: time to grow the first cure")
                .defineInRange("fromDay", 4, 1, 1000);
        INFECTION_MINUTES = b.comment("Minutes from infection to turning; herbal antibiotics only work in the first half")
                .defineInRange("minutes", 10, 2, 120);
        b.pop();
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

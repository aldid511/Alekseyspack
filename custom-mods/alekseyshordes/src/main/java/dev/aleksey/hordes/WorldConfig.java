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
    public static final ModConfigSpec.DoubleValue SOUND_WALL, SOUND_DOOR, SOUND_GLASS;
    public static final ModConfigSpec.DoubleValue HEALTH_MULT, DAMAGE_MULT, SPEED_MULT, ATTACK_RECOVERY_MULT;
    public static final ModConfigSpec.DoubleValue WEEK_HEALTH, WEEK_DAMAGE, DAMAGE_CAP;

    public static final ModConfigSpec.BooleanValue BIOME_WALKERS;
    public static final ModConfigSpec.IntValue WORLD_BLIGHTED;
    public static final ModConfigSpec.DoubleValue SCREAM_RANGE;
    public static final ModConfigSpec.DoubleValue CLIMB_KNOCK_OFF;
    /** Percent per H tier, H0 to H5. */
    public static final ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> RUNNERS, BRUTES, SCREAMERS, HORDE_BLIGHTED;

    private static ModConfigSpec.ConfigValue<java.util.List<? extends Integer>> percents(ModConfigSpec.Builder b, String name, Integer... values) {
        return b.defineList(name, java.util.List.of(values), () -> 0, o -> o instanceof Integer i && i >= 0 && i <= 100);
    }

    public static final ModConfigSpec.BooleanValue POWERS, LEADERLESS;
    public static final ModConfigSpec.IntValue MARK_WARNING, MARK_SECONDS, MARK_COOLDOWN, LEAP_WARNING, LEAP_COOLDOWN, SCREAM_BREATH,
            SCREAM_STRESS, RAGE_SECONDS, TURN_SECONDS, TURN_COOLDOWN, TURN_LIMIT, GROUND_SECONDS;
    public static final ModConfigSpec.DoubleValue SCREAM_RADIUS, SCREAM_DAMAGE, GROUND_INFECTION, TURRET_ACID;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        b.comment("World walkers: biome zombies that replace natural zombie spawns").push("world_walkers");
        REPLACE_NATURAL = b.comment("Zombies above ground: our own walkers and herds instead of vanilla spawns. false = none at all in the overworld")
                .define("replaceNaturalZombies", true);
        WALKER_COUNT = b.comment("Multiplies how many walkers may be around a player (WorldPlan has the numbers per week)").defineInRange("countMultiplier", 1.0, 0.0, 5.0);
        TOWN_CROWD = b.comment("Multiplies how much more crowded villages, towns and cities are than open country. 0 = no difference")
                .defineInRange("townCrowdMultiplier", 1.0, 0.0, 5.0);
        GUN_NOISE = b.comment("Blocks from which zombies come to a gunshot; half as far again for explosions").defineInRange("gunshotRange", 48.0, 0.0, 128.0);
        SOUND_WALL = b.comment("Sound: blocks of range a shot loses in each wall or floor on the way").defineInRange("soundWall", 12.0, 0.0, 128.0);
        SOUND_DOOR = b.comment("Sound: the same for a closed door or trapdoor (open ones cost nothing)").defineInRange("soundDoor", 6.0, 0.0, 128.0);
        SOUND_GLASS = b.comment("Sound: the same for a window").defineInRange("soundGlass", 4.0, 0.0, 128.0);
        GUNFIRE_HERD = b.comment("Shots in a row that draw a new herd; one is forgotten every second. 0 = never").defineInRange("gunfireHerdShots", 90, 0, 10000);
        HEALTH_MULT = b.comment("Multiplies base health of every world walker").defineInRange("healthMultiplier", 1.0, 0.1, 20.0);
        DAMAGE_MULT = b.comment("Multiplies base damage").defineInRange("damageMultiplier", 1.0, 0.0, 20.0);
        SPEED_MULT = b.comment("Multiplies movement speed").defineInRange("speedMultiplier", 1.0, 0.2, 3.0);
        ATTACK_RECOVERY_MULT = b.comment("Multiplies the time between attacks (above 1 = slower)").defineInRange("attackRecoveryMultiplier", 1.0, 0.25, 5.0);
        WEEK_HEALTH = b.comment("Extra health per endless week (from week 10), as a fraction (0.10 = +10% per week), uncapped").defineInRange("weeklyHealthBonus", 0.10, 0.0, 2.0);
        WEEK_DAMAGE = b.comment("Extra damage per endless week, as a fraction").defineInRange("weeklyDamageBonus", 0.04, 0.0, 2.0);
        DAMAGE_CAP = b.comment("Cap on the weekly damage bonus, as a fraction").defineInRange("weeklyDamageCap", 0.60, 0.0, 10.0);
        BIOME_WALKERS = b.comment("Walkers above ground look like their biome (parched, tattered, frostbitten, sodden), as before the regular infected")
                .define("biomeWalkers", false);
        SCREAM_RANGE = b.comment("Blocks from which zombies come to a regular screamer").defineInRange("screamRange", 64.0, 0.0, 128.0);
        CLIMB_KNOCK_OFF = b.comment("Chance, twice a second, that a zombie climbing a ladder or vine against another one is knocked off. 0 = never")
                .defineInRange("climbKnockOffChance", 0.10, 0.0, 1.0);
        b.pop();
        b.comment("Who is who, in percent per tier H0 to H5. The rest are regular walkers").push("zombie_mix");
        RUNNERS = percents(b.comment("Runners among the regular infected of a horde. Above ground half as many"), "runners", 0, 20, 24, 22, 22, 24);
        BRUTES = percents(b.comment("Brutes, the same way"), "brutes", 0, 0, 2, 10, 20, 20);
        SCREAMERS = percents(b.comment("Screamers, the same way"), "screamers", 0, 2, 2, 3, 4, 4);
        HORDE_BLIGHTED = percents(b.comment("Blighted on a horde night; they lead the squads. The first horde night has one scout on top"), "hordeBlighted", 0, 8, 12, 16, 20, 25);
        WORLD_BLIGHTED = b.comment("Blighted among the zombies above ground and in caves. They belong to horde nights and hot zones, so 0")
                .defineInRange("worldBlighted", 0, 0, 100);
        b.pop();
        b.comment("What the Blighted can do besides hitting you").push("blighted_powers");
        POWERS = b.comment("The signature powers: marking, leaping, the psychic scream, turning regulars, blighted ground, hanging back")
                .define("enabled", true);
        LEADERLESS = b.comment("A squad whose Blighted are all dead stops sharing plans and digs straight at the base").define("leaderlessSquads", true);
        MARK_WARNING = b.comment("Scout: ticks it must keep you in sight before the mark lands").defineInRange("markWarningTicks", 30, 10, 200);
        MARK_SECONDS = b.comment("Scout: seconds you stay marked").defineInRange("markSeconds", 10, 1, 120);
        MARK_COOLDOWN = b.comment("Scout: seconds between marks").defineInRange("markCooldownSeconds", 20, 1, 600);
        LEAP_WARNING = b.comment("Stalker: ticks of hiss before it leaps").defineInRange("leapWarningTicks", 16, 5, 100);
        LEAP_COOLDOWN = b.comment("Stalker: seconds between leaps").defineInRange("leapCooldownSeconds", 8, 1, 600);
        SCREAM_BREATH = b.comment("Screamer: ticks of breath before the scream").defineInRange("screamBreathTicks", 35, 15, 200);
        SCREAM_RADIUS = b.comment("Screamer: blocks the scream hurts within, not through walls").defineInRange("screamRadius", 16.0, 0.0, 64.0);
        SCREAM_DAMAGE = b.comment("Screamer: health taken (2 = one heart), through armor, never your last one").defineInRange("screamDamage", 4.0, 0.0, 40.0);
        SCREAM_STRESS = b.comment("Screamer: stress added").defineInRange("screamStress", 8, 0, 100);
        RAGE_SECONDS = b.comment("Screamer: seconds the zombies around her run faster").defineInRange("rageSeconds", 8, 0, 120);
        TURN_SECONDS = b.comment("Captain: seconds of the warning before regulars turn; kill or stun it to stop").defineInRange("turnWarningSeconds", 4, 1, 60);
        TURN_COOLDOWN = b.comment("Captain: seconds between turnings, two regulars each time").defineInRange("turnCooldownSeconds", 25, 1, 600);
        TURN_LIMIT = b.comment("Captain: most regulars one captain ever turns").defineInRange("turnLimit", 6, 0, 100);
        GROUND_SECONDS = b.comment("Bloater: seconds its blighted ground stays. 0 = none").defineInRange("groundSeconds", 15, 0, 600);
        GROUND_INFECTION = b.comment("Bloater: infection per second standing in it").defineInRange("groundInfection", 1.0, 0.0, 20.0);
        TURRET_ACID = b.comment("Acid: share of a turret's health one splash eats").defineInRange("turretAcidShare", 0.10, 0.0, 1.0);
        b.pop();
        SPEC = b.build();
    }

    private WorldConfig() {}
}

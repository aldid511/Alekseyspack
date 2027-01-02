package dev.aleksey.hordes.hotzone;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Everything there is to tune about hot zones (config/alekseyshordes-hotzones.toml). Read live. First guesses, not played yet. */
public final class HotZoneConfig {
    public static final ModConfigSpec SPEC;
    /** Places in the map's hot_zones list (map.json), from 0. 10 = Athens, 12 = the bunker. */
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> ACTIVE;
    public static final ModConfigSpec.DoubleValue START_SHARE, MOST_SHARE, GROW_BLOCKS, PUSHED_BACK;
    public static final ModConfigSpec.IntValue STREETS, STREETS_PER_DAY, STREETS_MOST, TOWER, TOWER_PER_DAY, TOWER_MOST;
    public static final ModConfigSpec.IntValue PEACE_KILLS, HEAL_AFTER;
    public static final ModConfigSpec.DoubleValue HEAL_PER_MINUTE;
    public static final ModConfigSpec.IntValue LIVE_STREETS, LIVE_TOWER, SQUAD_SECONDS, PUSH_SECONDS, PUSH_SIZE, LAST_ONES;
    /** Percent per H tier, H0 to H5, on top of the one that leads each squad. */
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> BLIGHTED;
    public static final ModConfigSpec.BooleanValue BAR, CLEAN_STAYS_CLEAN, LOOK_UNTIL_BOSS, DEATH_COSTS_GEAR, CRATES;
    public static final ModConfigSpec.IntValue ENTER_SECONDS, COUNTDOWN, BOSS_XP, CHARGE_REST;
    public static final ModConfigSpec.IntValue STRONG_SAMPLE, CAPTAIN_SAMPLE, JUGGERNAUT_SAMPLES, BOSS_SAMPLES, FLESH_CHANCE, FERTILE_BONUS;
    public static final ModConfigSpec.DoubleValue BOSS_HEALTH, BOSS_HEALTH_PER_PLAYER, ARMORED_SHARE, STUNNED_SHARE, HIT_MOST, CHARGE_DAMAGE, LANCE_DAMAGE, CHARGE_SPEED, WARN_SECONDS, STUN_SECONDS;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ACTIVE = b.comment("Which hot zones of the Atlanta map are real: their places in the map's list, from 0. 10 = the tower in Athens, 12 = the bunker in the south. Only zones with a tower or bunker standing in them work")
                .defineList("activeZones", List.of(10, 12), () -> 0, o -> o instanceof Integer i && i >= 0);
        b.comment("How big a zone is and how fast it grows").push("growth");
        START_SHARE = b.comment("Radius on day 1, as a share of the radius planned on the map (Athens: 210 blocks)").defineInRange("startShare", 0.6, 0.1, 2.0);
        MOST_SHARE = b.comment("Largest radius, as a share of the planned one").defineInRange("largestShare", 1.25, 0.1, 3.0);
        GROW_BLOCKS = b.comment("Blocks of radius gained per day on which nobody fights the zone").defineInRange("blocksPerDay", 4.0, 0.0, 100.0);
        PUSHED_BACK = b.comment("Killing its zombies pulls the border in: the share of the radius left when none are left. 1 = the border does not move").defineInRange("pushedBackShare", 0.6, 0.1, 1.0);
        STREETS = b.comment("Zombies in the streets on day 1, in all (not at once)").defineInRange("streetZombies", 90, 0, 5000);
        STREETS_PER_DAY = b.comment("More of them per day of growth").defineInRange("streetZombiesPerDay", 5, 0, 500);
        STREETS_MOST = b.comment("Never more than this").defineInRange("streetZombiesMost", 240, 0, 5000);
        TOWER = b.comment("Zombies inside the tower or bunker on day 1, in all").defineInRange("towerZombies", 40, 1, 5000);
        TOWER_PER_DAY = b.defineInRange("towerZombiesPerDay", 2, 0, 500);
        TOWER_MOST = b.defineInRange("towerZombiesMost", 100, 1, 5000);
        PEACE_KILLS = b.comment("The zone does not grow on a day on which at least this many of its zombies died").defineInRange("killsThatStopGrowth", 10, 0, 1000);
        b.pop();
        b.comment("The zone recovers while nobody is in it. It stops for good once the tower or bunker is empty").push("healing");
        HEAL_AFTER = b.comment("Minutes without a player in the zone before it starts").defineInRange("startsAfterMinutes", 5, 0, 1000);
        HEAL_PER_MINUTE = b.comment("Percent of its full numbers that come back per minute").defineInRange("percentPerMinute", 3.0, 0.0, 100.0);
        b.pop();
        b.comment("The fight. These decide the server load").push("fight");
        LIVE_STREETS = b.comment("Most street zombies alive at once").defineInRange("aliveInStreets", 45, 1, 300);
        LIVE_TOWER = b.comment("Most tower zombies alive at once").defineInRange("aliveInTower", 20, 1, 300);
        SQUAD_SECONDS = b.comment("Seconds between new squads once the streets have filled up").defineInRange("secondsBetweenSquads", 8, 2, 600);
        PUSH_SECONDS = b.comment("Seconds between attacks: zombies nearby are sent at a player. Down to less than half of it as the zone weakens").defineInRange("secondsBetweenAttacks", 90, 4, 3600);
        PUSH_SIZE = b.comment("Zombies in an attack in week 1; 2 more per H tier").defineInRange("attackSize", 6, 0, 100);
        LAST_ONES = b.comment("When only this many are left, all of them come, so nobody has to search for the last one").defineInRange("lastOnesCome", 10, 0, 1000);
        BLIGHTED = b.comment("Blighted among them in percent, per tier H0 to H5. Every street squad also has one as its leader")
                .defineList("blighted", List.of(10, 15, 18, 22, 26, 30), () -> 0, o -> o instanceof Integer i && i >= 0 && i <= 100);
        b.pop();
        BAR = b.comment("A bar at the top of the screen with what is left of the zone").define("bar", true);
        CLEAN_STAYS_CLEAN = b.comment("No ordinary zombies appear in the streets of a cleared zone").define("cleanZonesStayClean", true);
        LOOK_UNTIL_BOSS = b.comment("The sky and fog of a cleared zone stay until the miniboss behind its portal is dead. false = they end when its last zombie dies").define("lookLastsUntilMiniboss", true);
        b.comment("The portal of a cleared zone and the arena behind it").push("arena");
        ENTER_SECONDS = b.comment("Seconds to stand in the portal before it takes you in").defineInRange("enterSeconds", 3, 0, 60);
        COUNTDOWN = b.comment("Seconds between the first player's arrival and the fight").defineInRange("countdownSeconds", 8, 0, 300);
        DEATH_COSTS_GEAR = b.comment("Dying in the arena destroys everything you carried. false = it lies at the portal outside. The gamerule keepInventory wins over both").define("deathCostsGear", true);
        CRATES = b.comment("An airdrop crate for each player (4 at most) when the miniboss dies").define("rewardCrates", true);
        BOSS_XP = b.comment("Experience points for everybody who is there").defineInRange("rewardExperience", 300, 0, 100000);
        b.pop();
        b.comment("The first miniboss, the Outrider: it charges in a straight line, and is open to damage only after it hit a pillar").push("outrider");
        BOSS_HEALTH = b.defineInRange("health", 600.0, 1.0, 1024.0);
        BOSS_HEALTH_PER_PLAYER = b.comment("More health per player after the first, as a share of it. The game allows 1024 in all").defineInRange("healthPerPlayer", 0.35, 0.0, 10.0);
        ARMORED_SHARE = b.comment("Share of the damage it takes while it is not stunned").defineInRange("armoredShare", 0.2, 0.0, 10.0);
        STUNNED_SHARE = b.comment("And while it is").defineInRange("stunnedShare", 1.5, 0.0, 10.0);
        HIT_MOST = b.comment("Most damage a single hit counts for, before the share").defineInRange("mostPerHit", 75.0, 1.0, 10000.0);
        CHARGE_DAMAGE = b.comment("A player has 20 health; armor lowers it").defineInRange("chargeDamage", 14.0, 0.0, 1000.0);
        LANCE_DAMAGE = b.comment("Its lance, for who stands right beside it").defineInRange("lanceDamage", 8.0, 0.0, 1000.0);
        CHARGE_SPEED = b.comment("Blocks per tick. Sprinting is 0.28").defineInRange("chargeSpeed", 0.8, 0.1, 3.0);
        WARN_SECONDS = b.comment("How long it rears up before a charge: your time to get behind a pillar. 30% shorter below half health").defineInRange("warningSeconds", 1.6, 0.1, 30.0);
        STUN_SECONDS = b.comment("How long a pillar stuns it").defineInRange("stunSeconds", 5.0, 0.0, 60.0);
        CHARGE_REST = b.comment("Seconds between charges").defineInRange("secondsBetweenCharges", 4, 0, 60);
        b.pop();
        b.comment("Blight samples (blight/Blight.java) and blight fertilized farmland").push("samples");
        STRONG_SAMPLE = b.comment("Percent chance that a brute, spitter or screamer of a hot zone carries a blight sample").defineInRange("strongChance", 25, 0, 100);
        CAPTAIN_SAMPLE = b.comment("The same for a captain of a hot zone").defineInRange("captainChance", 60, 0, 100);
        JUGGERNAUT_SAMPLES = b.comment("Samples a hot zone juggernaut always carries").defineInRange("juggernautSamples", 2, 0, 64);
        BOSS_SAMPLES = b.comment("Samples for each player who is there when a miniboss dies").defineInRange("minibossSamples", 4, 0, 64);
        FLESH_CHANCE = b.comment("Percent chance that any zombie carries a piece of rotten flesh, which grows into samples").defineInRange("fleshChance", 35, 0, 100);
        FERTILE_BONUS = b.comment("How much faster medicine herbs grow on blight fertilized farmland, in percent").defineInRange("fertileBonus", 20, 0, 500);
        b.pop();
        SPEC = b.build();
    }

    private HotZoneConfig() {}
}

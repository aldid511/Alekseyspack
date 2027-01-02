package dev.aleksey.hordes.hotzone;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Everything there is to tune about hot zones (config/alekseyshordes-hotzones.toml). Read live. First guesses, not played yet. */
public final class HotZoneConfig {
    public static final ModConfigSpec SPEC;
    /** Places in the map's hot_zones list (map.json), from 0. 10 = Athens. */
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> ACTIVE;
    public static final ModConfigSpec.DoubleValue START_SHARE, MOST_SHARE, GROW_BLOCKS, PUSHED_BACK;
    public static final ModConfigSpec.IntValue STREETS, STREETS_PER_DAY, STREETS_MOST, TOWER, TOWER_PER_DAY, TOWER_MOST;
    public static final ModConfigSpec.IntValue PEACE_KILLS, HEAL_AFTER;
    public static final ModConfigSpec.DoubleValue HEAL_PER_MINUTE;
    public static final ModConfigSpec.IntValue LIVE_STREETS, LIVE_TOWER, SQUAD_SECONDS, PUSH_SECONDS, PUSH_SIZE, LAST_ONES;
    /** Percent per H tier, H0 to H5, on top of the one that leads each squad. */
    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> BLIGHTED;
    public static final ModConfigSpec.BooleanValue BAR, CLEAN_STAYS_CLEAN;

    static {
        ModConfigSpec.Builder b = new ModConfigSpec.Builder();
        ACTIVE = b.comment("Which hot zones of the Atlanta map are real: their places in the map's list, from 0. 10 = the tower in Athens. Only zones with a tower standing in them work")
                .defineList("activeZones", List.of(10), () -> 0, o -> o instanceof Integer i && i >= 0);
        b.comment("How big a zone is and how fast it grows").push("growth");
        START_SHARE = b.comment("Radius on day 1, as a share of the radius planned on the map (Athens: 210 blocks)").defineInRange("startShare", 0.6, 0.1, 2.0);
        MOST_SHARE = b.comment("Largest radius, as a share of the planned one").defineInRange("largestShare", 1.25, 0.1, 3.0);
        GROW_BLOCKS = b.comment("Blocks of radius gained per day on which nobody fights the zone").defineInRange("blocksPerDay", 4.0, 0.0, 100.0);
        PUSHED_BACK = b.comment("Killing its zombies pulls the border in: the share of the radius left when none are left. 1 = the border does not move").defineInRange("pushedBackShare", 0.6, 0.1, 1.0);
        STREETS = b.comment("Zombies in the streets on day 1, in all (not at once)").defineInRange("streetZombies", 90, 0, 5000);
        STREETS_PER_DAY = b.comment("More of them per day of growth").defineInRange("streetZombiesPerDay", 5, 0, 500);
        STREETS_MOST = b.comment("Never more than this").defineInRange("streetZombiesMost", 240, 0, 5000);
        TOWER = b.comment("Zombies inside the tower on day 1, in all").defineInRange("towerZombies", 40, 1, 5000);
        TOWER_PER_DAY = b.defineInRange("towerZombiesPerDay", 2, 0, 500);
        TOWER_MOST = b.defineInRange("towerZombiesMost", 100, 1, 5000);
        PEACE_KILLS = b.comment("The zone does not grow on a day on which at least this many of its zombies died").defineInRange("killsThatStopGrowth", 10, 0, 1000);
        b.pop();
        b.comment("The zone recovers while nobody is in it. It stops for good once the tower is empty").push("healing");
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
        SPEC = b.build();
    }

    private HotZoneConfig() {}
}

package dev.aleksey.hordes.director;

import dev.aleksey.hordes.mob.BlightedKind;
import java.util.List;

/** Display data for the mob info overlay: tier, class and abilities per Blighted type (client reads it, no server sync). */
public final class MobInfo {
    private MobInfo() {}

    public record Info(String type, int tier, NightPlan.HordeClass cls, List<String> abilities) {}

    public static Info of(BlightedKind kind) {
        return switch (kind) {
            case WALKER -> new Info("Blighted Scout", 0, NightPlan.HordeClass.SOLDIER, List.of("Bite grab", "Overhand claw"));
            case RUNNER -> new Info("Blighted Stalker", 1, NightPlan.HordeClass.CAVALRY, List.of("Sprints", "Double slash", "Pounce"));
            case BRUTE -> new Info("Blighted Brute", 3, NightPlan.HordeClass.TANK, List.of("Slow, tough", "Smash", "Backhand knockback"));
            case ARMORED -> new Info("Blighted Armored", 2, NightPlan.HordeClass.SOLDIER, List.of("Armor 8", "Rebar club", "Shoulder shove"));
            case MINER -> new Info("Blighted Miner", 2, NightPlan.HordeClass.BREACHER, List.of("Digs through blocks", "Pick swing", "Pick jab"));
            case SPITTER -> new Info("Blighted Spitter", 2, NightPlan.HordeClass.RANGED, List.of("Spits acid", "Keeps its distance", "Claw"));
            case BLOATER -> new Info("Blighted Bloater", 2, NightPlan.HordeClass.TANK, List.of("Bursts at walls", "Poison cloud", "Slow"));
            case SCREAMER -> new Info("Blighted Screamer", 3, NightPlan.HordeClass.COMMANDER, List.of("Scream rallies the horde", "Wakes den mobs", "Priority target"));
            case CAPTAIN -> new Info("Blighted Captain", 4, NightPlan.HordeClass.COMMANDER, List.of("Leads a squad", "Rally buff", "Saber and thrust"));
            case JUGGERNAUT -> new Info("Blighted Juggernaut", 5, NightPlan.HordeClass.TANK, List.of("Knockback immune", "Sledgehammer", "Riot shield bash"));
            case STEED -> new Info("Blighted Steed", 4, NightPlan.HordeClass.CAVALRY, List.of("Gallops, fast", "Lance thrust", "Rears and tramples"));
            case PARCHED -> new Info("Parched Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Grab and bite", "Pouncing lunge", "Does not burn"));
            case TATTERED -> new Info("Tattered Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Grab and bite", "Backhand swipe"));
            case FROSTBITTEN -> new Info("Frostbitten Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Two-fisted slam", "Backhand swipe", "Frozen hide"));
            case SODDEN -> new Info("Sodden Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Pouncing lunge", "Grab and bite"));
            case REGULAR_WALKER -> new Info("Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Bite grab", "Claw"));
            case REGULAR_RUNNER -> new Info("Runner", 1, NightPlan.HordeClass.CAVALRY, List.of("Sprints", "Slash", "Pounce"));
            case REGULAR_BRUTE -> new Info("Brute", 2, NightPlan.HordeClass.TANK, List.of("Slow, tough", "Smash", "Backhand knockback"));
            case REGULAR_SCREAMER -> new Info("Screamer", 1, NightPlan.HordeClass.COMMANDER, List.of("Scream brings others", "Weak by herself"));
        };
    }
}

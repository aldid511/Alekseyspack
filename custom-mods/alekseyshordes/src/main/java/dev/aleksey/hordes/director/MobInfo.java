package dev.aleksey.hordes.director;

import dev.aleksey.hordes.mob.BlightedKind;
import java.util.List;

/** Display data for the mob info overlay: tier, class and abilities per Blighted type (client reads it, no server sync). */
public final class MobInfo {
    private MobInfo() {}

    public record Info(String type, int tier, NightPlan.HordeClass cls, List<String> abilities) {}

    public static Info of(BlightedKind kind) {
        return switch (kind) {
            case WALKER -> new Info("Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Bite grab", "Overhand claw"));
            case RUNNER -> new Info("Runner", 1, NightPlan.HordeClass.CAVALRY, List.of("Sprints", "Double slash", "Pounce"));
            case BRUTE -> new Info("Brute", 3, NightPlan.HordeClass.TANK, List.of("Slow, tough", "Smash", "Backhand knockback"));
            case PARCHED -> new Info("Parched Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Grab and bite", "Pouncing lunge", "Does not burn"));
            case TATTERED -> new Info("Tattered Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Grab and bite", "Backhand swipe"));
            case FROSTBITTEN -> new Info("Frostbitten Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Two-fisted slam", "Backhand swipe", "Frozen hide"));
            case SODDEN -> new Info("Sodden Walker", 0, NightPlan.HordeClass.SOLDIER, List.of("Pouncing lunge", "Grab and bite"));
        };
    }
}

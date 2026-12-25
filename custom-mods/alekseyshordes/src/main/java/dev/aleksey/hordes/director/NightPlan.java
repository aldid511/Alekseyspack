package dev.aleksey.hordes.director;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure data for the horde night: week table (docs: night-loop-design.md drafts 14-15), class shares, theme names
 * and the endless stat drift. No Minecraft types, so it can be unit-checked and tuned in one place.
 */
public final class NightPlan {
    private NightPlan() {}

    /** The six classes the director plans by (Boss is parked and not part of night hordes). */
    public enum HordeClass { SOLDIER, CAVALRY, TANK, COMMANDER, RANGED, BREACHER }

    /** Calendar week of the first horde night (its evening is day 21). The weeks before it are H0 without a horde night. */
    public static final int FIRST_WEEK = 3;
    /** The last campaign week; endless starts the week after. */
    public static final int CAMPAIGN_WEEKS = 9;
    /** One row per campaign night, weeks 3..9. Count per night (per team), fed in under the live cap. Endless keeps the last count: it never adds mobs. */
    private static final int[] COUNT = {40, 80, 150, 250, 400, 650, 1000};
    /** Tier H0..H5 per campaign night. */
    private static final int[] TIER = {0, 1, 2, 2, 3, 4, 5};
    private static final String[] THEME = {"Shamblers", "Rush", "Acid rain", "Bloat night", "Heavies", "Warband", "Juggernaut"};
    /** Class shares of the Blighted, who lead the squads, in percent (the rest of a horde is regular, see RegularMix): Soldier, Cavalry, Tank, Commander, Ranged, Breacher. Each row sums to 100. */
    private static final int[][] SHARES = {
            {100, 0, 0, 0, 0, 0},
            {65, 35, 0, 0, 0, 0},
            {50, 20, 0, 0, 20, 10},
            {45, 15, 0, 0, 15, 25},
            {35, 10, 25, 10, 12, 8},
            {20, 25, 20, 15, 12, 8},
            {20, 25, 25, 10, 12, 8},
    };
    private static final String[] ENDLESS_THEMES = {"Rush", "Acid rain", "Bloat night", "Heavies", "Warband", "Juggernaut", "Screaming night"};

    /** Squad size 5-10 by tier (H0 5 .. H5 10). One squad is one spawn event. */
    public static int squadSize(int week) { return Math.min(10, 5 + tier(week)); }

    public static boolean isEndless(int week) { return week > CAMPAIGN_WEEKS; }

    /** Which horde night a week has: 1 for week 3. The quiet weeks before it count as 1 too. */
    public static int nightNumber(int week) { return Math.max(1, week - FIRST_WEEK + 1); }

    /** True in the weeks before the first horde night. */
    public static boolean isQuiet(int week) { return week < FIRST_WEEK; }

    private static int row(int week) { return Math.min(nightNumber(week), TIER.length) - 1; }

    public static int tier(int week) { return TIER[row(week)]; }

    public static int count(int week) { return COUNT[row(week)]; }

    /** Class shares in percent for a week (endless keeps the last campaign week's shares). */
    public static int[] shares(int week) { return SHARES[row(week)]; }

    /** Endless week number: 1 for week 10. */
    public static int endlessWeek(int week) { return Math.max(0, week - CAMPAIGN_WEEKS); }

    /** Name of the theme, announced the day before. Endless rotates a seeded shuffle with no repeat in a cycle. */
    public static String theme(int week, long seed) {
        if (!isEndless(week)) return THEME[row(week)];
        int n = endlessWeek(week) - 1;
        List<String> order = new ArrayList<>(List.of(ENDLESS_THEMES));
        Collections.shuffle(order, new Random(seed + 31L * (n / ENDLESS_THEMES.length)));
        return order.get(n % ENDLESS_THEMES.length);
    }

    /** Endless HP multiplier: x(1 + 0.10 n), no cap. */
    public static double hpMultiplier(int week) { return 1.0 + 0.10 * endlessWeek(week); }

    /** Endless damage multiplier: +4% per week, capped at +60%. */
    public static double damageMultiplier(int week) { return 1.0 + Math.min(0.60, 0.04 * endlessWeek(week)); }

    /** Endless extra armor points: +1 per two weeks, no cap. */
    public static double extraArmor(int week) { return endlessWeek(week) / 2; }

    /** Endless damage resistance, 0..0.60 (+2% per week, cap 60%). Applied by the director's hurt hook. */
    public static double resistance(int week) { return Math.min(0.60, 0.02 * endlessWeek(week)); }

    /** Points an endless theme moves from Soldier to its own class, so the announced theme is what shows up. */
    private static final int THEME_ACCENT = 12;

    /** Class shares for a night. Campaign: the week table. Endless: the last week's shares plus the theme's accent. */
    public static int[] shares(int week, String theme) {
        int[] s = shares(week).clone();
        if (!isEndless(week)) return s;
        HordeClass accent = switch (theme) {
            case "Rush", "Warband" -> HordeClass.CAVALRY;
            case "Acid rain" -> HordeClass.RANGED;
            case "Bloat night" -> HordeClass.BREACHER;
            case "Screaming night" -> HordeClass.COMMANDER;
            default -> HordeClass.TANK; // Heavies, Juggernaut
        };
        int move = Math.min(THEME_ACCENT, s[HordeClass.SOLDIER.ordinal()]);
        s[HordeClass.SOLDIER.ordinal()] -= move;
        s[accent.ordinal()] += move;
        return s;
    }

    /** Endless ladder rungs: every two endless weeks each class moves one step up its own ladder. */
    public static int rungs(int week) { return endlessWeek(week) / 2; }

    /** Picks a class by the night's shares; roll is 0..99. */
    public static HordeClass pick(int week, String theme, int roll) {
        int[] s = shares(week, theme);
        int acc = 0;
        for (int i = 0; i < s.length; i++) {
            acc += s[i];
            if (roll < acc) return HordeClass.values()[i];
        }
        return HordeClass.SOLDIER;
    }
}

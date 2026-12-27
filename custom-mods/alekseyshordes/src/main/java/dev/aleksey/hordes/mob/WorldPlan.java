package dev.aleksey.hordes.mob;

/**
 * Every number for zombies above ground between horde nights: how many, how often a herd passes (which kinds: RegularMix).
 * No Minecraft types, so it can be checked and tuned in one place. Targets: balancing.md, "Life between horde nights".
 */
public final class WorldPlan {
    private WorldPlan() {}

    /** Walkers around one player at the start of week 1..9 and from week 10 on. In between it slides day by day. */
    private static final int[] DAY_CAP = {3, 4, 4, 5, 7, 9, 11, 13, 15, 16};
    private static final int[] NIGHT_CAP = {8, 10, 12, 14, 20, 25, 30, 35, 40, 40};
    /**
     * Early relief at night in small places (open country, roadside, trailer park): the share of the climb from the day cap
     * to the night cap that applies in weeks 1..4. From week 5 the full night cap. 1 everywhere turns it off.
     */
    private static final double[] SMALL_NIGHT = {0.4, 0.4, 0.6, 0.8};
    /** Never more walkers than this around one player, however crowded the district: they are all awake and cost server time. */
    private static final int CROWD_LIMIT = 70;
    /** Average real minutes between two herds, and mobs per herd, in weeks 1..9. */
    private static final int[] HERD_MINUTES = {15, 15, 15, 10, 8, 7, 6, 5, 5};
    private static final int[] HERD_SIZE = {4, 4, 4, 6, 7, 8, 10, 12, 14};
    /** New walkers per player in one day or one night: this many times the cap. After that the area stays quiet. */
    private static final int BUDGET = 3;
    /** Week 1 has no herds before this many of its 7 days are over. */
    private static final int HERD_FREE_DAYS = 3;

    /** 0 on the first day after a horde night, 1 on the day of the next one. */
    public static double progress(long daysToNight) {
        return clamp((6 - daysToNight) / 6.0);
    }

    /** Share of tonight's tier: 1:100 on the first day, 100:1 two days before the horde night, then everything. */
    public static double newTierShare(long daysToNight) {
        if (daysToNight <= 1) return 1;
        double p = clamp((6 - daysToNight) / 4.0);
        double fresh = Math.pow(100, p), old = Math.pow(100, 1 - p);
        return fresh / (fresh + old);
    }

    public static int cap(int week, double progress, boolean night) {
        int[] t = night ? NIGHT_CAP : DAY_CAP;
        int i = Math.min(Math.max(week, 1), t.length) - 1, next = Math.min(i + 1, t.length - 1);
        return (int) Math.round(t[i] + (t[next] - t[i]) * progress);
    }

    public static int smallPlaceNightCap(int week, double progress) {
        double share = week <= SMALL_NIGHT.length ? SMALL_NIGHT[Math.max(week, 1) - 1] : 1;
        int day = cap(week, progress, false);
        return (int) Math.round(day + (cap(week, progress, true) - day) * share);
    }

    /** The cap in a village, town or city: percent of the open country's (Districts.Kind). */
    public static int crowd(int cap, int percent) { return percent <= 100 ? cap : Math.max(cap, Math.min(CROWD_LIMIT, Math.round(cap * percent / 100f))); }

    public static int budget(int cap) { return cap * BUDGET; }

    /** Average minutes between herds, or 0 while there are none. */
    public static int herdMinutes(int week, double progress) {
        if (week <= 1 && progress < HERD_FREE_DAYS / 6.0) return 0;
        return HERD_MINUTES[row(week)];
    }

    public static int herdSize(int week) { return HERD_SIZE[row(week)]; }

    private static int row(int week) { return Math.min(Math.max(week, 1), HERD_SIZE.length) - 1; }

    private static double clamp(double v) { return Math.max(0, Math.min(1, v)); }

    /** Prints the week table for balancing.md. */
    public static void main(String[] args) {
        for (int w = 1; w <= 10; w++) {
            StringBuilder s = new StringBuilder("week " + w + ":");
            for (int left = 6; left >= 0; left--) {
                double p = progress(left);
                s.append(String.format("  %d/%d (%.0f%%)", cap(w, p, false), cap(w, p, true), 100 * newTierShare(left)));
            }
            System.out.println(s + "  herd " + herdSize(w) + " every " + herdMinutes(w, 1) + " min");
        }
    }
}

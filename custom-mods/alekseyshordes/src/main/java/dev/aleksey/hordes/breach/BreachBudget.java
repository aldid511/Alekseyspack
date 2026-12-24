package dev.aleksey.hordes.breach;

/** Caps route searches per server tick so a big horde can't stall the server. */
public final class BreachBudget {
    public static final int PER_TICK = 4;
    private static int used;

    private BreachBudget() {}

    public static boolean tryTake() {
        if (used >= PER_TICK) return false;
        used++;
        return true;
    }

    /** Longest average time per tick that long route searches (whole ways to a base) may take. */
    private static final long SEARCH_NANOS_PER_TICK = 10_000_000L;
    private static int pause;

    /** Like {@link #tryTake} for a long search. A slow one is paid back by ticks without any: report it to {@link #searched}. */
    static boolean trySearch() { return pause <= 0 && tryTake(); }

    static void searched(long nanos) { pause += (int) (nanos / SEARCH_NANOS_PER_TICK); }

    static void reset() {
        used = 0;
        if (pause > 0) pause--;
    }
}

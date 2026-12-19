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

    static void reset() { used = 0; }
}

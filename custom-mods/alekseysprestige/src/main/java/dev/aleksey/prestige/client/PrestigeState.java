package dev.aleksey.prestige.client;

import dev.aleksey.prestige.net.PrestigeSyncPayload;

/** Client copy of the player's prestige numbers. Plain data, safe to load on either side. */
public final class PrestigeState {
    private static volatile PrestigeSyncPayload current =
            new PrestigeSyncPayload(0, 100, 0, 0, 0, 0, 1, 0);

    private PrestigeState() {}

    public static void update(PrestigeSyncPayload payload) {
        current = payload;
    }

    public static PrestigeSyncPayload get() {
        return current;
    }

    public static void clear() {
        current = new PrestigeSyncPayload(0, 100, 0, 0, 0, 0, 1, 0);
    }

    public static float fraction() {
        PrestigeSyncPayload p = current;
        if (p.xpNeeded() <= 0) return 0f;
        return Math.max(0f, Math.min(1f, (float) p.xp() / p.xpNeeded()));
    }
}

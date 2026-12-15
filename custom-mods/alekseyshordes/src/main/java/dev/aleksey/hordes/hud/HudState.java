package dev.aleksey.hordes.hud;

import java.util.List;

/** Client copy of the defense panel and the current alert. Plain data, safe to load on either side. */
public final class HudState {
    private static volatile List<DefenseStatusPayload.Line> lines = List.of();
    private static volatile String alertKind = "";
    private static volatile long alertUntil;

    private HudState() {}

    public static final long ALERT_MILLIS = 4000;

    static void update(DefenseStatusPayload payload) {
        lines = List.copyOf(payload.lines());
        if (!payload.alert().isEmpty()) {
            alertKind = payload.alert();
            alertUntil = System.currentTimeMillis() + ALERT_MILLIS;
        }
    }

    public static List<DefenseStatusPayload.Line> lines() { return lines; }
    public static String alertKind() { return alertKind; }
    public static long alertUntil() { return alertUntil; }

    public static void clear() {
        lines = List.of();
        alertKind = "";
        alertUntil = 0;
    }
}

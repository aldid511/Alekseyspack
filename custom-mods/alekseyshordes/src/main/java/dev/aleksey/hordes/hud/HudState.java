package dev.aleksey.hordes.hud;

import java.util.List;

/** Client copy of the defense panel and the current alert. Plain data, safe to load on either side. */
public final class HudState {
    private static volatile List<DefenseStatusPayload.Line> lines = List.of();
    private static volatile String alertKind = "";
    private static volatile long alertUntil;

    private static volatile boolean hordeActive;
    private static volatile int stress;
    /** Server side only: whether a horde night is running (set by the director), read by the stress meter. */
    private static volatile boolean hordeServer;

    static void updateStress(StressPayload p) { stress = p.stress(); }
    public static int stress() { return stress; }
    public static boolean hordeServerActive() { return hordeServer; }
    public static void setHordeServerActive(boolean on) { hordeServer = on; }
    private static volatile int hordeAlive, hordeLeft, hordeDays = -1;
    private static volatile String hordeNext = "";

    private HudState() {}

    static void updateHorde(HordeStatusPayload p) {
        hordeActive = p.active();
        hordeAlive = p.alive();
        hordeLeft = p.left();
        hordeNext = p.next();
        hordeDays = p.days();
    }

    public static boolean hordeActive() { return hordeActive; }
    public static int hordeAlive() { return hordeAlive; }
    public static int hordeLeft() { return hordeLeft; }
    /** Week, tier and theme of the running or next horde night. */
    public static String hordeNext() { return hordeNext; }
    /** Days until the next horde night, 0 = tonight, -1 = unknown or switched off. */
    public static int hordeDays() { return hordeDays; }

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
        hordeActive = false;
        hordeDays = -1;
    }
}

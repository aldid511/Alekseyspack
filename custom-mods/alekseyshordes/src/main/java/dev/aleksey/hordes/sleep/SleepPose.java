package dev.aleksey.hordes.sleep;

/**
 * How a sleeping den mob is posed. Lying sleepers sleep deep (hear less, take longer to get up);
 * slumped, hunched and standing ones sleep light.
 */
public enum SleepPose {
    LYING_BACK(true, 70),
    LYING_FACE(true, 70),
    LYING_SIDE(true, 65),
    SLUMPED_WALL(false, 60),
    HUNCHED(false, 55),
    STANDING(false, 50);

    public final boolean deep;
    /** Ticks it takes to get up once woken. */
    public final int wakeTicks;

    SleepPose(boolean deep, int wakeTicks) {
        this.deep = deep;
        this.wakeTicks = wakeTicks;
    }

    public boolean lying() {
        return this == LYING_BACK || this == LYING_FACE || this == LYING_SIDE;
    }

    public static SleepPose byId(int i) {
        SleepPose[] v = values();
        return i >= 0 && i < v.length ? v[i] : STANDING;
    }
}

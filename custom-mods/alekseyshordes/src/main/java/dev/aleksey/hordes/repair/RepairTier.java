package dev.aleksey.hordes.repair;

/**
 * Repair kit tiers. A kit can repair any block whose horde hit points are at most {@code maxHp}.
 * Higher tiers carry more materials (inventory rows).
 */
public enum RepairTier {
    BASIC("basic", 500, 1),
    REINFORCED("reinforced", 1600, 2),
    HEAVY("heavy", 6400, 3),
    MILITARY("military", Integer.MAX_VALUE, 6);

    private final String id;
    private final int maxHp;
    private final int rows;

    RepairTier(String id, int maxHp, int rows) {
        this.id = id;
        this.maxHp = maxHp;
        this.rows = rows;
    }

    public String id() { return id; }
    public int maxHp() { return maxHp; }
    public int rows() { return rows; }
    public int slots() { return rows * 9; }
    public String itemId() { return id + "_repair_kit"; }

    /** The lowest tier that can repair a block with this many hit points. */
    public static RepairTier needed(int hp) {
        for (RepairTier t : values()) if (hp <= t.maxHp) return t;
        return MILITARY;
    }
}

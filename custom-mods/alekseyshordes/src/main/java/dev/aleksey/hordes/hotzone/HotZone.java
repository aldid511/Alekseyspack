package dev.aleksey.hordes.hotzone;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * One hot zone: how big it is and how many zombies it has left, in the streets and in its heart, an office tower or a bunker
 * (the code calls either one the tower). A zombie counts until
 * it is killed, whether it stands in the world right now or not ({@link HotZones} puts them there).
 */
public final class HotZone {
    /** A zone made by hand for tests, not on the map. */
    static final int TEST = -1;
    private static final int MOST_DAYS_AT_ONCE = 1000;

    /** Its place in the map's hot_zones list. */
    public final int id;
    public final String name;
    public final int x, z;
    /** The radius planned on the map. */
    private final int planned;
    /** The lot of the tower with its height, or null for a test zone without one. */
    @Nullable public final BoundingBox tower;
    /** Whether that building is a bunker, and where its door looks: 0 south, 1 west, 2 north, 3 east. */
    public final boolean bunker;
    private final int front;

    private int days;
    private double streets, inside;
    private long today;
    private int killsToday;
    private boolean cleared;
    /** Where its portal stands once it is cleared, and whether the miniboss behind it is dead. */
    @Nullable private BlockPos portal;
    private boolean beaten;
    /** Game time when a player was last in it. */
    long visited;

    HotZone(int id, String name, int x, int z, int planned, @Nullable BoundingBox tower, boolean bunker, int front, long today) {
        this.id = id;
        this.name = name;
        this.x = x;
        this.z = z;
        this.planned = planned;
        this.tower = tower;
        this.bunker = bunker;
        this.front = front;
        this.today = today;
        streets = streetsFull();
        inside = insideFull();
    }

    // ---- how it stands ----------------------------------------------------------------------------------

    public boolean cleared() { return cleared; }

    /** Null until it opens. It stays where it is afterwards. */
    @Nullable public BlockPos portal() { return portal; }

    public boolean beaten() { return beaten; }

    /** Opens it there, or opens it again for another fight. */
    public void openPortal(@Nullable BlockPos at) {
        portal = at;
        beaten = false;
    }

    public void beat() { beaten = true; }

    /** Whether its sky and fog are still there. */
    public boolean shows() { return !cleared || !beaten && HotZoneConfig.LOOK_UNTIL_BOSS.get(); }

    public int days() { return days; }

    /** Zombies left to kill outside the tower, and in it. */
    public int streets() { return (int) Math.ceil(streets); }

    public int inside() { return (int) Math.ceil(inside); }

    public int streetsFull() { return grown(HotZoneConfig.STREETS.get(), HotZoneConfig.STREETS_PER_DAY.get(), HotZoneConfig.STREETS_MOST.get()); }

    public int insideFull() { return tower == null ? 0 : grown(HotZoneConfig.TOWER.get(), HotZoneConfig.TOWER_PER_DAY.get(), HotZoneConfig.TOWER_MOST.get()); }

    private int grown(int start, int perDay, int most) { return (int) Math.max(start, Math.min(most, start + (long) days * perDay)); }

    /** 1 = at full strength, 0 = nothing left. */
    public double share() { return Mth.clamp((streets + inside) / Math.max(1, streetsFull() + insideFull()), 0, 1); }

    /** Where the border is now: it grows by the day, and killing pulls it in. */
    public double radius() {
        double start = planned * HotZoneConfig.START_SHARE.get();
        double full = Math.max(start, Math.min(planned * HotZoneConfig.MOST_SHARE.get(), start + days * HotZoneConfig.GROW_BLOCKS.get()));
        return full * Mth.lerp(share(), HotZoneConfig.PUSHED_BACK.get(), 1.0);
    }

    public double distance(double px, double pz) { return Math.hypot(px - x, pz - z); }

    public boolean holds(double px, double pz) { return distance(px, pz) <= radius(); }

    /** In the tower or right at its walls. */
    boolean atTower(BlockPos p, int near) {
        return tower != null && p.getX() >= tower.minX() - near && p.getX() <= tower.maxX() + near && p.getZ() >= tower.minZ() - near && p.getZ() <= tower.maxZ() + near
                && p.getY() >= tower.minY() && p.getY() <= tower.maxY();
    }

    /** An emptied tower never fills again, and the streets then stop healing too. */
    public boolean heals() { return !cleared && (tower == null || inside > 0); }

    /** Where its portal belongs: the same spot for everybody, just outside the lot on the side of the door. */
    public BlockPos portalSpot() { return beforeDoor(5); }

    /** This far outside the lot, in front of the door, at the building's ground. */
    BlockPos beforeDoor(int far) {
        if (tower == null) return new BlockPos(x, 0, z);
        int y = tower.minY() + (bunker ? HotZones.BUNKER_BELOW : HotZones.BELOW);
        return switch (front) {
            case 1 -> new BlockPos(tower.minX() - far, y, z);
            case 2 -> new BlockPos(x, y, tower.minZ() - far);
            case 3 -> new BlockPos(tower.maxX() + far, y, z);
            default -> new BlockPos(x, y, tower.maxZ() + far);
        };
    }

    // ---- what happens to it -----------------------------------------------------------------------------

    /** One zombie fewer. True if that was the last one: the zone is cleared, for good. */
    boolean kill(boolean fromTower) {
        if (cleared) return false;
        killsToday++;
        if (fromTower) inside = Math.max(0, inside() - 1);
        else streets = Math.max(0, streets() - 1);
        return check();
    }

    private boolean check() {
        if (cleared || streets > 0 || inside > 0) return false;
        return cleared = true;
    }

    /** Looks at the calendar. A day without a fight makes the zone grow. */
    boolean calendar(long day) {
        if (day == today) return false;
        long passed = Math.min(day - today, MOST_DAYS_AT_ONCE);
        if (killsToday >= HotZoneConfig.PEACE_KILLS.get() && passed > 0) passed--;
        today = day;
        killsToday = 0;
        if (passed > 0) grow((int) passed);
        return true;
    }

    /** Days of growth: a bigger radius and more zombies. */
    void grow(int more) {
        if (!heals()) return;
        int s = streetsFull(), i = insideFull();
        days += more;
        streets += streetsFull() - s;
        inside += insideFull() - i;
    }

    /** What comes back in this many minutes alone. */
    void heal(double minutes) {
        if (!heals()) return;
        double part = minutes * HotZoneConfig.HEAL_PER_MINUTE.get() / 100;
        streets = Math.min(streetsFull(), streets + part * streetsFull());
        inside = Math.min(insideFull(), inside + part * insideFull());
    }

    /** For tests: leaves only this many. True if that cleared it. */
    boolean leave(int inStreets, int inTower) {
        if (cleared) return false;
        streets = inStreets;
        inside = tower == null ? 0 : inTower;
        return check();
    }

    // ---- saving -----------------------------------------------------------------------------------------

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("Id", id);
        t.putString("Name", name);
        t.putInt("X", x);
        t.putInt("Z", z);
        t.putInt("Planned", planned);
        if (tower != null) t.putIntArray("Tower", new int[] {tower.minX(), tower.minY(), tower.minZ(), tower.maxX(), tower.maxY(), tower.maxZ()});
        t.putBoolean("Bunker", bunker);
        t.putInt("Front", front);
        t.putInt("Days", days);
        t.putDouble("Streets", streets);
        t.putDouble("Inside", inside);
        t.putLong("Today", today);
        t.putInt("KillsToday", killsToday);
        t.putBoolean("Cleared", cleared);
        t.putLong("Visited", visited);
        if (portal != null) t.putLong("Portal", portal.asLong());
        t.putBoolean("Beaten", beaten);
        return t;
    }

    static HotZone load(CompoundTag t) {
        int[] b = t.getIntArray("Tower");
        HotZone h = new HotZone(t.getInt("Id"), t.getString("Name"), t.getInt("X"), t.getInt("Z"), t.getInt("Planned"),
                b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : null,
                t.getBoolean("Bunker"), t.getInt("Front"), t.getLong("Today"));
        h.days = t.getInt("Days");
        h.streets = t.getDouble("Streets");
        h.inside = t.getDouble("Inside");
        h.killsToday = t.getInt("KillsToday");
        h.cleared = t.getBoolean("Cleared");
        h.visited = t.getLong("Visited");
        if (t.contains("Portal")) h.portal = BlockPos.of(t.getLong("Portal"));
        h.beaten = t.getBoolean("Beaten");
        return h;
    }
}

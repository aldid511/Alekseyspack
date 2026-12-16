package dev.aleksey.hordes.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The tower a Gravewarden fights in, as the den builder writes it into the boss NBT:
 * Arena:{minX, minZ, maxX, maxZ, floorY, floorHeight, belowY, aboveY}. The y values are the
 * floor slab y of the boss floor and of the floors below and above it.
 * A boss spawned without one (spawn egg) gets a box around where it first stood.
 */
public record ArenaBounds(int minX, int minZ, int maxX, int maxZ, int floorY, int floorHeight, int belowY, int aboveY) {
    /** Height of the floor above the boss floor, from its slab to the next slab. */
    private static final int ABOVE_FLOOR_HEIGHT = 7;

    public static ArenaBounds load(CompoundTag t) {
        int floorY = t.getInt("floorY");
        int h = t.contains("floorHeight") ? t.getInt("floorHeight") : 9;
        return new ArenaBounds(
                Math.min(t.getInt("minX"), t.getInt("maxX")), Math.min(t.getInt("minZ"), t.getInt("maxZ")),
                Math.max(t.getInt("minX"), t.getInt("maxX")), Math.max(t.getInt("minZ"), t.getInt("maxZ")),
                floorY, h,
                t.contains("belowY") ? t.getInt("belowY") : floorY - 6,
                t.contains("aboveY") ? t.getInt("aboveY") : floorY + h);
    }

    /** A 48x48 box centred on a point, for a boss with no tower data. */
    public static ArenaBounds around(BlockPos home) {
        int floorY = home.getY() - 1;
        return new ArenaBounds(home.getX() - 24, home.getZ() - 24, home.getX() + 24, home.getZ() + 24, floorY, 9, floorY - 6, floorY + 9);
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putInt("minX", minX);
        t.putInt("minZ", minZ);
        t.putInt("maxX", maxX);
        t.putInt("maxZ", maxZ);
        t.putInt("floorY", floorY);
        t.putInt("floorHeight", floorHeight);
        t.putInt("belowY", belowY);
        t.putInt("aboveY", aboveY);
        return t;
    }

    /** Inside the tower's footprint, at any height. */
    public boolean inFootprint(Vec3 p) {
        return p.x >= minX && p.x < maxX + 1 && p.z >= minZ && p.z < maxZ + 1;
    }

    public boolean inFootprint(Entity e) {
        return inFootprint(e.position());
    }

    /** The whole tower column, for waking every zombie in the building. */
    public AABB column(int minY, int maxY) {
        return new AABB(minX, minY, minZ, maxX + 1, maxY, maxZ + 1);
    }

    /** The dust zone: the floor below, the boss floor and the floor above. */
    public AABB dustZone() {
        return new AABB(minX, belowY, minZ, maxX + 1, aboveY + ABOVE_FLOOR_HEIGHT, maxZ + 1);
    }

    /** True if y is on the boss floor itself (between its slab and its ceiling). */
    public boolean onBossFloor(double y) {
        return y > floorY && y < floorY + floorHeight;
    }
}

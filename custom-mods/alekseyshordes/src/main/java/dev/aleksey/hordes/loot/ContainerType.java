package dev.aleksey.hordes.loot;

import net.minecraft.world.level.block.SoundType;

/**
 * The loot containers: block id = pool name, size in pixels (length from the left as you face it, height, depth from the
 * front), menu rows, hardness. Models: scripts/gen-loot-containers.py. Pools: scripts/gen-loot-tables.py.
 */
public enum ContainerType {
    MILITARY_CRATE(true, 1, 31, 11, 1, 15, 3, 3f, SoundType.METAL),
    ORDNANCE_CRATE(true, 1, 31, 8, 2, 14, 2, 3f, SoundType.WOOD),
    RIFLE_CASE(true, 2, 30, 5, 3, 13, 1, 2f, SoundType.METAL),
    AMMO_BOX(false, 3, 13, 7, 5, 11, 1, 2f, SoundType.METAL),
    MEDICAL_CHEST(false, 1, 15, 9, 3, 13, 2, 2f, SoundType.METAL),
    RATION_CRATE(false, 1, 15, 8, 1, 15, 2, 1f, SoundType.WOOD),
    PARTS_CRATE(true, 1, 31, 12, 1, 15, 3, 2.5f, SoundType.WOOD),
    COOLER(false, 1, 15, 9, 3, 12, 1, 1f, SoundType.WOOD),
    KITCHEN_CABINET(false, 0, 16, 16, 0, 16, 2, 2f, SoundType.WOOD),
    FRIDGE(false, 1, 15, 16, 1, 15, 2, 3f, SoundType.METAL),
    MEDICINE_CABINET(false, 2, 14, 15, 11, 16, 1, 1f, SoundType.METAL),
    TOOL_CHEST(false, 0, 16, 14, 3, 14, 2, 3f, SoundType.METAL),
    DRESSER(true, 1, 31, 14, 3, 15, 2, 2f, SoundType.WOOD),
    FILING_CABINET(false, 3, 13, 16, 2, 14, 1, 2f, SoundType.METAL),
    GUN_SAFE(false, 1, 15, 16, 2, 15, 2, 40f, SoundType.NETHERITE_BLOCK),
    DUFFEL_BAG(false, 1, 15, 7, 4, 12, 2, .6f, SoundType.WOOL),
    TRASH_PILE(false, 1, 15, 6, 2, 14, 1, .5f, SoundType.GRAVEL),
    AIRDROP_CRATE(false, 0, 16, 16, 0, 16, 3, 3f, SoundType.METAL),
    WARDROBE(false, 1, 15, 16, 2, 16, 2, 2f, SoundType.WOOD),
    LOCKER(false, 2, 14, 16, 4, 16, 2, 3f, SoundType.METAL);

    /** Two blocks long. */
    public final boolean isLong;
    final int left, right, height, front, back;
    public final int rows;
    public final float hardness;
    public final SoundType sound;

    ContainerType(boolean isLong, int left, int right, int height, int front, int back, int rows, float hardness, SoundType sound) {
        this.isLong = isLong;
        this.left = left;
        this.right = right;
        this.height = height;
        this.front = front;
        this.back = back;
        this.rows = rows;
        this.hardness = hardness;
        this.sound = sound;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** Ticks it takes to force the lock, 0 for everything that just opens. */
    public int lockTicks() { return this == GUN_SAFE ? 120 : 0; }

    /** The loot is at least this good wherever it stands. */
    public int minDanger() { return this == AIRDROP_CRATE ? 2 : 0; }
}

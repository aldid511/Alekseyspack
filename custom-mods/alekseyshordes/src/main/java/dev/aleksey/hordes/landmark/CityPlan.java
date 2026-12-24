package dev.aleksey.hordes.landmark;

import dev.aleksey.hordes.den.DenPlacement;
import javax.annotation.Nullable;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;

/**
 * Where a city lies: around a site of the den towers. If the site has one, it stands on the middle block. A structure may only reach 8 chunks from
 * its start, so a city is 3 x 3 structures ("districts") of 3 x 3 blocks each, all drawn on one street grid.
 *
 * @param x0 north-west corner of block (0, 0), the one with the tower, on the crossing
 */
record CityPlan(ChunkPos den, int x0, int z0, int denMidX, int denMidZ, ChunkPos base, int districtX, int districtZ) {
    /** Street and block together, in blocks. */
    static final int CELL = 64;
    static final int STREET = 11;
    static final int LOT = CELL - STREET;
    /** Distance between district starts, in chunks: three cells. */
    static final int STEP = 3 * CELL / 16;
    /** The tower is 48 x 48; its crane sticks out to 70 high above the street. */
    private static final int DEN_BODY = 48, DEN_LENGTH = 70;

    static CityPlan around(long seed, ChunkPos den) {
        // the den's jigsaw takes its rotation first from this random, and turns around its own corner
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(0L));
        random.setLargeFeatureSeed(seed, den.x, den.z);
        Rotation turn = Rotation.getRandom(random);
        boolean west = turn == Rotation.CLOCKWISE_90 || turn == Rotation.CLOCKWISE_180;
        boolean north = turn == Rotation.CLOCKWISE_180 || turn == Rotation.COUNTERCLOCKWISE_90;
        boolean across = turn == Rotation.CLOCKWISE_90 || turn == Rotation.COUNTERCLOCKWISE_90;
        int bodyX = den.getMinBlockX() - (west ? DEN_BODY - 1 : 0), bodyZ = den.getMinBlockZ() - (north ? DEN_BODY - 1 : 0);
        int lengthX = across ? DEN_BODY : DEN_LENGTH, lengthZ = across ? DEN_LENGTH : DEN_BODY;
        int midX = den.getMinBlockX() + (west ? -1 : 1) * (lengthX - 1) / 2, midZ = den.getMinBlockZ() + (north ? -1 : 1) * (lengthZ - 1) / 2;
        int gap = (LOT - DEN_BODY) / 2;
        return at(den, bodyX - gap - STREET, bodyZ - gap - STREET, midX, midZ);
    }

    static CityPlan at(ChunkPos den, int x0, int z0, int midX, int midZ) {
        ChunkPos base = new ChunkPos((x0 + CELL / 2) >> 4, (z0 + CELL / 2) >> 4);
        return new CityPlan(den, x0, z0, midX, midZ, base, 0, 0);
    }

    /** The city that has a district starting in this chunk. */
    @Nullable
    static CityPlan find(DenPlacement dens, long seed, int x, int z) {
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) { // the tower may stand just inside the next region
                ChunkPos den = dens.getPotentialStructureChunk(seed, x + dx * 2 * STEP, z + dz * 2 * STEP);
                if (Math.abs(den.x - x) > STEP + 4 || Math.abs(den.z - z) > STEP + 4 || !dens.farEnough(den.x, den.z)) continue;
                CityPlan p = around(seed, den);
                int a = x - p.base.x, b = z - p.base.z;
                if (a % STEP != 0 || b % STEP != 0 || Math.abs(a) > STEP || Math.abs(b) > STEP) continue;
                return new CityPlan(den, p.x0, p.z0, p.denMidX, p.denMidZ, p.base, a / STEP, b / STEP);
            }
        }
        return null;
    }
}

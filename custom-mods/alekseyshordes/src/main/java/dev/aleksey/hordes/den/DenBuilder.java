package dev.aleksey.hordes.den;

import dev.aleksey.hordes.ModEntities;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;

/**
 * Builds a den around a point: Gravewarden on the street floor with a cleared crater, and a horde around him.
 * Rules learned from the Gravewarden city test world (see docs/TESTWORLDS.md):
 * the chunks must already be generated (forceload is asynchronous, so a column of "unloaded" air is not a floor),
 * the floor is the LOWEST landing height over a lattice of columns (rooftops are higher, streets are the minimum),
 * the boss gets a 7x7x7 crater, and each horde mob is kept only where there is floor and two blocks of head room.
 */
public final class DenBuilder {
    private DenBuilder() {}

    /** Lattice of columns scanned for the street level: +-RADIUS blocks, every STEP blocks. */
    public static final int RADIUS = 24, STEP = 6;
    /** Mob spots are tried on square rings: {min, max, step} in blocks from the boss; dense near him, thinner outward. */
    public static final int[][] RINGS = {{4, 10, 3}, {10, 22, 4}, {22, 34, 6}};

    private static final String P = "PersistenceRequired:1b";
    private static String armor(String m) {
        return "ArmorItems:[{id:\"minecraft:" + m + "_boots\",count:1},{id:\"minecraft:" + m + "_leggings\",count:1},"
                + "{id:\"minecraft:" + m + "_chestplate\",count:1},{id:\"minecraft:" + m + "_helmet\",count:1}]";
    }
    /** H3 den mix, cycled in order: {entity id, nbt}. Same shape as the horde table. */
    private static final String[][] MIX = new String[20][];
    static {
        int n = 0;
        for (int i = 0; i < 10; i++) MIX[n++] = new String[] {"minecraft:zombie", "{" + P + "}"};
        for (int i = 0; i < 4; i++) MIX[n++] = new String[] {"minecraft:husk", "{" + P + "}"};
        for (int i = 0; i < 3; i++) MIX[n++] = new String[] {"minecraft:zombie_villager", "{" + P + "}"};
        for (int i = 0; i < 1; i++) MIX[n++] = new String[] {"minecraft:zombie", "{" + P + "," + armor("iron") + "}"};
        MIX[n++] = new String[] {"minecraft:zombie", "{" + P + "," + armor("diamond") + "}"};
        MIX[n++] = new String[] {"minecraft:zombie_horse", "{" + P + ",Passengers:[{id:\"minecraft:zombie\"," + armor("iron") + "}]}"};
    }

    private static boolean free(ServerLevel l, BlockPos p) {
        return l.isLoaded(p) && l.getBlockState(p).isAir() && l.getBlockState(p.above()).isAir()
                && !l.getBlockState(p.below()).isAir();
    }

    /** Street floor near a point: lowest standing height over the lattice, or null if chunks are not loaded. */
    public static BlockPos findStreet(ServerLevel l, BlockPos origin) {
        BlockPos best = null;
        int top = Math.min(l.getMaxBuildHeight() - 2, origin.getY() + 120);
        for (int dx = -RADIUS; dx <= RADIUS; dx += STEP) {
            for (int dz = -RADIUS; dz <= RADIUS; dz += STEP) {
                int x = origin.getX() + dx, z = origin.getZ() + dz;
                if (!l.isLoaded(new BlockPos(x, top, z))) continue;
                for (int y = top; y > l.getMinBuildHeight() + 1; y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!l.getBlockState(p.below()).isAir()) {
                        if (l.getBlockState(p).isAir() && (best == null || y < best.getY()
                                || (y == best.getY() && p.distSqr(origin) < best.distSqr(origin)))) best = p;
                        break;
                    }
                }
            }
        }
        return best;
    }

    /** Places the den; returns the number of horde mobs placed, or -1 if no street floor was found (chunks not generated). */
    public static int build(ServerLevel l, BlockPos origin) {
        BlockPos boss = findStreet(l, origin);
        if (boss == null) return -1;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = 0; dy <= 7; dy++)
            l.setBlock(boss.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), 2);
        Entity gw = ModEntities.GRAVEWARDEN.get().create(l);
        if (gw instanceof Mob m) {
            m.moveTo(boss.getX() + 0.5, boss.getY(), boss.getZ() + 0.5, 0, 0);
            m.setPersistenceRequired();
            l.addFreshEntity(m);
        }
        int placed = 0, i = 0;
        List<BlockPos> spots = new ArrayList<>();
        for (int[] r : RINGS)
            for (int dx = -r[1]; dx <= r[1]; dx += r[2])
                for (int dz = -r[1]; dz <= r[1]; dz += r[2]) {
                    int d = Math.max(Math.abs(dx), Math.abs(dz));
                    if (d >= r[0] && d < r[1]) spots.add(boss.offset(dx, 0, dz));
                }
        for (BlockPos p : spots) {
            String[] mob = MIX[i++ % MIX.length];
            if (!free(l, p)) continue;
            try {
                CompoundTag tag = TagParser.parseTag(mob[1]);
                tag.putString("id", mob[0]);
                Entity e = EntityType.loadEntityRecursive(tag, l, x -> {
                    x.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0, 0);
                    return x;
                });
                if (e != null) { l.addFreshEntityWithPassengers(e); placed++; }
            } catch (Exception ex) { /* bad nbt for this mob: skip */ }
        }
        return placed;
    }
}

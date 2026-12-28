package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

/**
 * Cars, trucks and rubble on the roads between the places, different in every world. A lane winds along every road that
 * nothing may stand in ({@link #lane}), so a road can always be driven from end to end.
 */
final class Wrecks {
    private static final ResourceKey<StructureTemplatePool> SMALL = pool("town/props"), BIG = pool("town/props_big");
    /** Half the width of the free lane, with room for the blocks of a slanted road. */
    private static final double FREE = 3.2;

    private Wrecks() {}

    private static ResourceKey<StructureTemplatePool> pool(String name) { return ResourceKey.create(Registries.TEMPLATE_POOL, AlekseysHordes.id(name)); }

    /** Where the free lane is, in blocks from the middle of the road. It moves at most about one block in seven. */
    static double lane(AtlantaMap.Road road, int index, double along) {
        if (!road.highway()) return RoadPainter.random(index, 0, 21) < 0.5F ? -1.5 : 1.5;
        double t = along / 110;
        int k = (int) Math.floor(t);
        double f = t - k, a = RoadPainter.random(index, k, 22), b = RoadPainter.random(index, k + 1, 22);
        return (a + (b - a) * f * f * (3 - 2 * f) - 0.5) * 13;
    }

    static void place(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, ChunkGenerator generator) {
        AtlantaMap map = AtlantaMap.get();
        ChunkPos pos = chunk.getPos();
        int[] pieces = map.pieces(pos.x, pos.z);
        if (pieces.length == 0) return;
        BoundingBox here = new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight() - 1, pos.getMaxBlockZ());
        LongOpenHashSet done = new LongOpenHashSet();
        for (int k = 0; k < pieces.length; k += 2) {
            AtlantaMap.Road road = map.roads.get(pieces[k]);
            int every = road.highway() ? 3 : 6, slot = pieces[k + 1] / every;
            if (done.add((long) pieces[k] << 32 | slot)) wreck(level, structures, generator, map, road, pieces[k], slot * every, here, pos);
        }
    }

    private static void wreck(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, AtlantaMap map, AtlantaMap.Road road, int index, int point, BoundingBox here, ChunkPos pos) {
        if (point < 3 || point + 3 >= road.points()) return;
        RandomSource random = RandomSource.create(level.getSeed() ^ index * 341873128712L ^ point * 132897987541L);
        random.nextInt();
        double dx = road.x()[point + 1] - road.x()[point], dz = road.z()[point + 1] - road.z()[point], len = Math.hypot(dx, dz);
        double ux = dx / len, uz = dz / len, x = road.x()[point], z = road.z()[point];
        int[] around = map.pieces((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4);
        for (int k = 0; k < around.length; k += 2) if (around[k] != index) return; // crossings stay open
        if (map.roadblock(x, z)) return;
        boolean city = map.cover((int) x, (int) z) == AtlantaMap.Cover.TOWN;
        if (random.nextFloat() > (city ? 0.75F : 0.4F)) return;
        Holder<StructureTemplatePool> pool = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).getHolder(road.highway() && random.nextFloat() < 0.35F ? BIG : SMALL).orElse(null);
        if (pool == null) return;
        StructurePoolElement e = pool.value().getRandomTemplate(random);
        if (e == EmptyPoolElement.INSTANCE) return;
        var templates = level.getLevel().getStructureManager();
        Rotation turn = random.nextBoolean() ? Rotation.NONE : Rotation.CLOCKWISE_180; // long side along the road, more or less
        BoundingBox size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
        if ((size.getXSpan() > size.getZSpan()) == (Math.abs(uz) > Math.abs(ux))) {
            turn = turn.getRotated(Rotation.CLOCKWISE_90);
            size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
        }
        // how far it reaches across the road, and where it leaves the lane free
        double wide = (Math.abs(uz) * size.getXSpan() + Math.abs(ux) * size.getZSpan()) / 2, lane = lane(road, index, point * 8);
        double outer = road.half() + (road.highway() || city ? 1 : 4) - wide, left = lane - FREE - wide, right = lane + FREE + wide, across;
        boolean canLeft = left >= -outer, canRight = right <= outer;
        if (canLeft && (!canRight || random.nextBoolean())) across = left - random.nextDouble() * (left + outer);
        else if (canRight) across = right + random.nextDouble() * (outer - right);
        else return;
        int midX = (int) Math.round(x - uz * across), midZ = (int) Math.round(z + ux * across), minX = midX - size.getXSpan() / 2, minZ = midZ - size.getZSpan() / 2;
        int free = (int) Math.floor(road.height()[point] + 0.25);
        BlockPos at = new BlockPos(minX - size.minX(), free - e.getGroundLevelDelta(), minZ - size.minZ());
        BoundingBox box = e.getBoundingBox(templates, at, turn);
        if (!box.intersects(here)) return;
        new PoolElementStructurePiece(templates, e, at, e.getGroundLevelDelta(), turn, box, LiquidSettings.APPLY_WATERLOGGING).postProcess(level, structures, generator, random, here, pos, at);
    }
}

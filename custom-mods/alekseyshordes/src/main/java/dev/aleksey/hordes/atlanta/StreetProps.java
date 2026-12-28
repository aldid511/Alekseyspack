package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Lamps, cars and rubble in the streets of cities and towns, different in every world. Along a whole street they stand
 * on the same side, so the other side can always be driven.
 */
final class StreetProps {
    /** Streets are this wide; a wreck may take the first WRECK blocks of them. */
    private static final int STREET = 11, WRECK = 6;

    private final WorldGenLevel level;
    private final ChunkPos pos;
    private final BoundingBox here;
    private final StructureManager structures;
    private final ChunkGenerator generator;
    private final StructureTemplateManager templates;

    private StreetProps(WorldGenLevel level, ChunkPos pos, StructureManager structures, ChunkGenerator generator) {
        this.level = level;
        this.pos = pos;
        this.structures = structures;
        this.generator = generator;
        this.templates = level.getLevel().getStructureManager();
        this.here = new BoundingBox(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(), pos.getMaxBlockX(), level.getMaxBuildHeight() - 1, pos.getMaxBlockZ());
    }

    static void place(WorldGenLevel level, ChunkAccess chunk, StructureManager structures, ChunkGenerator generator) {
        AtlantaPlaces places = AtlantaPlaces.get();
        AtlantaPlaces.Rect[] streets = places.streets(chunk.getPos().x, chunk.getPos().z);
        if (streets.length == 0) return;
        StreetProps p = new StreetProps(level, chunk.getPos(), structures, generator);
        for (AtlantaPlaces.Rect r : streets) {
            String look = places.tiles[r.kind()];
            if (!look.contains("cross") && !look.endsWith("way")) p.street(r, look.equals("city"));
        }
    }

    private void street(AtlantaPlaces.Rect r, boolean city) {
        boolean eastWest = r.x1() - r.x0() > r.z1() - r.z0();
        int length = eastWest ? r.x1() - r.x0() : r.z1() - r.z0(), line = eastWest ? r.z0() : r.x0();
        if (length < 25) return;
        RandomSource random = RandomSource.create(level.getSeed() ^ r.x0() * 341873128712L ^ r.z0() * 132897987541L ^ 91);
        random.nextInt();
        boolean high = RoadPainter.random(line, eastWest ? 1 : 0, 61) < 0.5F; // the side of the wrecks
        for (int k = 0; 6 + 13 * k < length; k++) { // lamps left and right in turn, their arms over the road
            StructurePoolElement e = pick(city ? "city/lamps" : "town/lamps", random);
            if (e == null) continue;
            boolean far = k % 2 == 1;
            Rotation turn = eastWest ? (far ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90) : (far ? Rotation.CLOCKWISE_180 : Rotation.NONE);
            BoundingBox size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
            int along = 6 + 13 * k, across = far ? STREET - 1 : 0, x = eastWest ? r.x0() + along : r.x0() + across, z = eastWest ? r.z0() + across : r.z0() + along;
            put(e, turn, far ? x - size.getXSpan() + 1 : x, far ? z - size.getZSpan() + 1 : z, AtlantaMap.get().free(x, z), random.nextLong());
        }
        for (int from = 3; from + 16 < length; from += 17) {
            StructurePoolElement e = pick(random.nextInt(4) == 0 ? "town/props_big" : "town/props", random);
            int shift = random.nextInt(4);
            boolean back = random.nextBoolean();
            long seed = random.nextLong();
            if (e == null) continue;
            Rotation turn = back ? Rotation.CLOCKWISE_180 : Rotation.NONE;
            BoundingBox size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
            if ((size.getXSpan() > size.getZSpan()) != eastWest) {
                turn = turn.getRotated(Rotation.CLOCKWISE_90);
                size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
            }
            int wide = eastWest ? size.getZSpan() : size.getXSpan();
            if (wide > WRECK - 1) continue;
            int across = high ? STREET - 1 - wide : 1, x = eastWest ? r.x0() + from + shift : r.x0() + across, z = eastWest ? r.z0() + across : r.z0() + from + shift;
            put(e, turn, x, z, AtlantaMap.get().free(x + size.getXSpan() / 2, z + size.getZSpan() / 2), seed);
        }
    }

    private StructurePoolElement pick(String pool, RandomSource random) {
        var found = level.registryAccess().registryOrThrow(Registries.TEMPLATE_POOL).get(ResourceKey.create(Registries.TEMPLATE_POOL, AlekseysHordes.id(pool)));
        StructurePoolElement e = found == null ? EmptyPoolElement.INSTANCE : found.getRandomTemplate(random);
        return e == EmptyPoolElement.INSTANCE ? null : e;
    }

    private void put(StructurePoolElement e, Rotation turn, int minX, int minZ, int free, long seed) {
        BoundingBox size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
        BlockPos at = new BlockPos(minX - size.minX(), free - e.getGroundLevelDelta(), minZ - size.minZ());
        BoundingBox box = e.getBoundingBox(templates, at, turn);
        if (!box.intersects(here)) return;
        for (int a = 0; a <= 2; a++) { // nothing on or right beside a road
            for (int b = 0; b <= 2; b++) {
                int x = box.minX() + (box.getXSpan() - 1) * a / 2, z = box.minZ() + (box.getZSpan() - 1) * b / 2;
                if (AtlantaMap.get().ground(x >> 4, z >> 4).edge[(x & 15) << 4 | z & 15] < 3) return;
            }
        }
        new PoolElementStructurePiece(templates, e, at, e.getGroundLevelDelta(), turn, box, LiquidSettings.APPLY_WATERLOGGING)
                .postProcess(level, structures, generator, RandomSource.create(seed), here, pos, at);
    }
}

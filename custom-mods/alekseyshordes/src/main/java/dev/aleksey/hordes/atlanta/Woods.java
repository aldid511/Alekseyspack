package dev.aleksey.hordes.atlanta;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.placement.TreePlacements;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** More trees than vanilla's biomes give: thick woods, and lone trees and small groups in the open. Base spots, towns and fields stay clear. */
final class Woods {
    /** Extra trees per chunk in the woods, on top of about ten. */
    private static final int THICK = 7;

    private Woods() {}

    static void grow(WorldGenLevel level, ChunkAccess chunk, AtlantaGenerator generator) {
        AtlantaMap map = AtlantaMap.get();
        int x0 = chunk.getPos().getMinBlockX(), z0 = chunk.getPos().getMinBlockZ();
        RandomSource random = RandomSource.create(level.getSeed() ^ x0 * 341873128712L ^ z0 * 132897987541L ^ 77);
        random.nextInt();
        // groups stand where this soft noise is high, most open land gets a tree here and there or none
        double group = RoadPainter.noise(x0 >> 4, z0 >> 4, 5, 41);
        int open = group > 0.7 ? 3 : random.nextFloat() < 0.35F ? 1 : 0;
        for (int k = 0; k < THICK; k++) {
            int x = x0 + random.nextInt(16), z = z0 + random.nextInt(16);
            AtlantaMap.Cover cover = map.cover(x, z);
            if (cover == AtlantaMap.Cover.OPEN && AtlantaPlaces.get().zoneAt(x, z) != null) continue;
            boolean woods = cover == AtlantaMap.Cover.OAK || cover == AtlantaMap.Cover.PINE;
            if (!woods && (cover != AtlantaMap.Cover.OPEN || k >= open) || map.baseSpot(x, z) || map.yard(x, z)) continue;
            float kind = random.nextFloat();
            ResourceKey<PlacedFeature> tree = cover == AtlantaMap.Cover.PINE ? kind < 0.6F ? TreePlacements.SPRUCE_CHECKED : TreePlacements.PINE_CHECKED
                    : kind < 0.15F ? TreePlacements.FANCY_OAK_CHECKED : kind < 0.3F ? TreePlacements.BIRCH_CHECKED : TreePlacements.OAK_CHECKED;
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), z);
            if (level.getFluidState(at).isEmpty()) level.registryAccess().registryOrThrow(Registries.PLACED_FEATURE).getOrThrow(tree).place(level, generator, random, at);
        }
    }
}

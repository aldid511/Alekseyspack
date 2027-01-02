package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import dev.aleksey.hordes.sleep.Sleepers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

/**
 * /horde loot zone &lt;radius&gt;: what really stands in the buildings around a spot: how many buildings, how many sleeping
 * zombies and which loot pools their containers roll, at which danger. Also written to the log as one line starting
 * "ZONECOUNT", which tools/loot/report.sh zones turns into the worth per building with the game's own roller.
 */
final class ZoneCount {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private ZoneCount() {}

    static int report(CommandSourceStack s, int r) {
        ServerLevel level = s.getLevel();
        BlockPos at = BlockPos.containing(s.getPosition());
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        BoundingBox area = new BoundingBox(at.getX() - r, level.getMinBuildHeight(), at.getZ() - r, at.getX() + r, level.getMaxBuildHeight(), at.getZ() + r);
        List<BoundingBox> buildings = new ArrayList<>();
        List<SupplyCrateBlockEntity> crates = new ArrayList<>();
        for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++) for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++) {
            var chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            chunk.getBlockEntities().values().forEach(be -> { if (be instanceof SupplyCrateBlockEntity crate) crates.add(crate); });
            chunk.getAllStarts().forEach((structure, start) -> {
                ResourceLocation id = structures.getKey(structure);
                // the den tower is a place of its own with hundreds of sleepers, not a building of a zone
                if (id == null || !id.getNamespace().equals(AlekseysHordes.MODID) || id.getPath().equals("den_skyscraper") || !start.isValid()) return;
                for (StructurePiece piece : ((StructureStart) start).getPieces()) {
                    BlockPos mid = piece.getBoundingBox().getCenter();
                    if (area.isInside(mid)) buildings.add(piece.getBoundingBox());
                }
            });
        }
        int sleepers = 0;
        for (BoundingBox b : buildings) sleepers += level.getEntitiesOfClass(Mob.class, AABB.of(b), m -> m.getTags().contains(Sleepers.TAG_SLEEPER)).size();
        Map<String, Integer> pools = new TreeMap<>();
        int containers = 0;
        for (SupplyCrateBlockEntity crate : crates) {
            BlockPos p = crate.getBlockPos();
            if (buildings.stream().noneMatch(b -> b.isInside(p))) continue;
            containers++;
            int danger = LootDanger.at(level, p);
            pools.merge(Scavenge.pool(level, p, crate.table()) + "@" + danger + (crate.hasBonus() ? "+" : ""), 1, Integer::sum);
            if (crate.extra() != null) pools.merge(Scavenge.pool(level, p, crate.extra()) + "@" + danger, 1, Integer::sum);
        }
        String zone = AtlantaPlaces.get().zoneAt(at.getX(), at.getZ());
        StringBuilder line = new StringBuilder();
        pools.forEach((k, n) -> line.append(line.isEmpty() ? "" : ",").append(k).append(':').append(n));
        String head = "ZONECOUNT zone=" + (zone == null ? "outskirts" : zone) + " buildings=" + buildings.size() + " sleepers=" + sleepers + " containers=" + containers;
        LOG.info("{} pools={}", head, line);
        s.sendSuccess(() -> Component.literal(head), false);
        return buildings.size();
    }
}

package dev.aleksey.hordes.mob;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaMap;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/**
 * Villages, towns and cities as {@link WorldSpawner} sees them: how crowded a spot is, and whether it is a street.
 * Structures are known by id (town_*, city), the parts of a city by the paving its generator lays (city/yard_core,
 * city/yard_mid, nothing further out), so the structures need no extra data and may be missing.
 */
public final class Districts {
    /** Crowding is in percent of the open country; see WorldPlan. */
    public enum Kind {
        WILD("open country", 100), ROADSIDE("roadside", 130), TRAILERS("trailer park", 160), SUBURB("suburb", 190),
        TOWN("town", 240), OUTSKIRTS("city outskirts", 240), MIDTOWN("midtown", 320), DOWNTOWN("downtown", 400);

        public final String label;
        public final int percent;

        Kind(String label, int percent) {
            this.label = label;
            this.percent = percent;
        }
    }

    public record Place(Kind kind, boolean street) {}

    private static final Place NOWHERE = new Place(Kind.WILD, false);
    /** The crowd shows before the player is in it: how far around them the most crowded part counts. */
    private static final int LOOK = 48;

    private Districts() {}

    private static Kind kindOf(ResourceLocation id) {
        if (id == null || !id.getNamespace().equals(AlekseysHordes.MODID)) return Kind.WILD;
        return switch (id.getPath()) {
            case "town_roadside" -> Kind.ROADSIDE;
            case "town_trailer_park" -> Kind.TRAILERS;
            case "town_suburb" -> Kind.SUBURB;
            case "town_main" -> Kind.TOWN;
            case "city" -> Kind.OUTSKIRTS;
            default -> Kind.WILD;
        };
    }

    /** The place at that column. Height does not count: streets follow the land, their boxes do not. */
    public static Place at(ServerLevel level, int x, int z) {
        if (level.getChunkSource().getGenerator() instanceof AtlantaGenerator) return onMap(x, z);
        ChunkPos chunk = new ChunkPos(x >> 4, z >> 4);
        if (level.getChunkSource().getChunkNow(chunk.x, chunk.z) == null) return NOWHERE;
        Registry<Structure> ids = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        Kind best = Kind.WILD;
        boolean street = false;
        for (StructureStart start : level.structureManager().startsForStructure(chunk, s -> kindOf(ids.getKey(s)) != Kind.WILD)) {
            Kind kind = kindOf(ids.getKey(start.getStructure()));
            boolean inside = false;
            for (StructurePiece piece : start.getPieces()) {
                BoundingBox box = piece.getBoundingBox();
                if (x < box.minX() || x > box.maxX() || z < box.minZ() || z > box.maxZ()) continue;
                inside = true;
                if (!(piece instanceof PoolElementStructurePiece p) || p.getElement().getProjection() != StructureTemplatePool.Projection.TERRAIN_MATCHING) continue;
                street = true;
                if (kind != Kind.OUTSKIRTS) continue;
                String template = p.getElement().toString(); // Single[Left[alekseyshordes:city/yard_core_1]]
                if (template.contains("city/yard_core")) kind = Kind.DOWNTOWN;
                else if (template.contains("city/yard_mid")) kind = Kind.MIDTOWN;
            }
            if (inside && kind.percent > best.percent) best = kind;
        }
        return best == Kind.WILD ? NOWHERE : new Place(best, street);
    }

    /** The same on the fixed Atlanta map, which knows its own zones. */
    private static Place onMap(int x, int z) {
        String zone = AtlantaPlaces.get().zoneAt(x, z);
        if (zone == null) return NOWHERE;
        Kind kind = switch (zone) {
            case "downtown" -> Kind.DOWNTOWN;
            case "offices", "army" -> Kind.MIDTOWN;
            case "suburb" -> Kind.SUBURB;
            case "village", "farm" -> Kind.ROADSIDE;
            case "town", "airport", "base", "prison", "power_plant" -> Kind.TOWN;
            default -> Kind.OUTSKIRTS;
        };
        return new Place(kind, AtlantaPlaces.get().street(x, z) || AtlantaMap.get().keepClear(x, z, 0));
    }

    /** The most crowded place at a player and {@value #LOOK} blocks to each side. */
    public static Kind around(ServerLevel level, BlockPos pos) {
        Kind best = at(level, pos.getX(), pos.getZ()).kind();
        for (int[] d : new int[][] {{LOOK, 0}, {-LOOK, 0}, {0, LOOK}, {0, -LOOK}}) {
            Kind k = at(level, pos.getX() + d[0], pos.getZ() + d[1]).kind();
            if (k.percent > best.percent) best = k;
        }
        return best;
    }
}

package dev.aleksey.hordes.sleep;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import dev.aleksey.hordes.loot.LootDanger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/**
 * How many of a building template's sleeping zombies stay, by the zone of the Atlanta map it stands in. A template says
 * where they can sleep; this decides which of those places are used, once, when the zombie is first loaded. Some
 * buildings get none at all. Preppers in their own closed room and the den tower keep theirs. Other worlds are untouched.
 * The numbers are the table in balancing.md section 12a; tools/worldgen/atlanta/zone_report.py reads {@link #RULES}.
 */
public final class ZoneSleepers {
    /** quiet = share of buildings with nobody inside; keep = share of the design's sleepers in the other buildings. */
    private record Rule(String zone, double quiet, double keep) {}

    private static final Rule[] RULES = {
            new Rule("outskirts", 0.30, 0.60),
            new Rule("farm", 0.20, 0.60),
            new Rule("village", 0.30, 0.55),
            new Rule("town", 0.25, 0.50),
            new Rule("suburb", 0.30, 0.60),
            new Rule("homes", 0.15, 0.45),
            new Rule("offices", 0.10, 0.50),
            new Rule("downtown", 0.10, 0.40),
            new Rule("shops", 0.30, 0.30),
            new Rule("industry", 0.30, 0.25),
            new Rule("airport", 0.20, 0.40),
            new Rule("landmark", 0.00, 0.40),
            new Rule("military", 0.00, 0.80),
    };

    private ZoneSleepers() {}

    /** Whether this fresh template sleeper is one too many for where it is. */
    static boolean surplus(ServerLevel level, Mob m) {
        if (!(level.getChunkSource().getGenerator() instanceof AtlantaGenerator) || !m.getTags().contains(Sleepers.TAG_SLEEPER)
                || m.getTags().contains("ah_owner") || m.isPassenger() || m.isVehicle()) return false;
        BlockPos at = m.blockPosition();
        StructureStart start = level.structureManager().getStructureWithPieceAt(at, holder -> holder.unwrapKey()
                .map(k -> k.location().getNamespace().equals(AlekseysHordes.MODID)).orElse(false));
        if (!start.isValid()) return false;
        ResourceLocation id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
        if (id == null || id.getPath().equals("den_skyscraper")) return false;
        Rule rule = rule(level, at, id.getPath());
        for (StructurePiece piece : start.getPieces()) {
            BoundingBox box = piece.getBoundingBox();
            if (!box.isInside(at)) continue;
            RandomSource building = RandomSource.create(level.getSeed() ^ BlockPos.asLong(box.minX(), 0, box.minZ()) * 0x9E3779B97F4A7C15L);
            if (building.nextDouble() < rule.quiet) return true;
            break;
        }
        return RandomSource.create(level.getSeed() ^ at.asLong() * 0x632BE59BD9B4E019L).nextDouble() >= rule.keep;
    }

    private static Rule rule(ServerLevel level, BlockPos at, String structure) {
        String name;
        if (structure.startsWith("military/") || LootDanger.at(level, at) >= LootDanger.MAX) name = "military";
        else if (structure.startsWith("landmark_")) name = "landmark";
        else name = AtlantaPlaces.get().zoneAt(at.getX(), at.getZ());
        for (Rule r : RULES) if (r.zone.equals(name)) return r;
        return RULES[0];
    }
}

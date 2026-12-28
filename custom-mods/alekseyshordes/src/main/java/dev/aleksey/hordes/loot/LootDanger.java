package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * How dangerous a place is, 0 to 3: more and better loot. 0 = homes and shops, 1 = ordinary landmarks, 2 = police and
 * hospitals, 3 = military places and den towers. Comes from the structure tags loot_danger_1 to _3; far from spawn
 * everything counts one step higher, up to 2 (not on the Atlanta map).
 */
public final class LootDanger {
    public static final int MAX = 3;
    private static final int FAR = 1500;
    /** Index 0 = danger 1. */
    private static final List<TagKey<Structure>> TAGS = List.of(tag(1), tag(2), tag(3));

    /** Military places with pools of their own, "<place>-<container>": the structures in tag loot_site/<place>. */
    private static final List<String> SITES = List.of("street_roadblock", "tent_camp", "town_checkpoint",
            "street_outpost", "command_post", "city_fob");

    private LootDanger() {}

    /** The military place this position is part of, or null. */
    @javax.annotation.Nullable
    static String site(ServerLevel level, BlockPos pos) {
        for (String s : SITES) {
            TagKey<Structure> tag = TagKey.create(Registries.STRUCTURE, AlekseysHordes.id("loot_site/" + s));
            if (level.structureManager().getStructureWithPieceAt(pos, tag).isValid()) return s;
        }
        return null;
    }

    private static TagKey<Structure> tag(int n) { return TagKey.create(Registries.STRUCTURE, AlekseysHordes.id("loot_danger_" + n)); }

    public static int at(ServerLevel level, BlockPos pos) {
        int danger = 0;
        for (int d = MAX; d > 0 && danger == 0; d--) {
            if (level.structureManager().getStructureWithPieceAt(pos, TAGS.get(d - 1)).isValid()) danger = d;
        }
        // the Atlanta map says how dangerous a place is by what stands there, not by how far it is
        if (level.getChunkSource().getGenerator() instanceof dev.aleksey.hordes.atlanta.AtlantaGenerator) return danger;
        boolean far = pos.distSqr(level.getSharedSpawnPos()) > (double) FAR * FAR;
        return far && danger < 2 ? danger + 1 : danger;
    }

    /** Danger of a structure by id. Template ids work too: landmark/gas_station is structure landmark_gas_station. */
    public static int of(ServerLevel level, ResourceLocation id) {
        ResourceLocation structure = id.withPath(id.getPath().replace('/', '_'));
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(ResourceKey.create(Registries.STRUCTURE, structure));
        for (int d = MAX; d > 0; d--) if (holder.isPresent() && ((Holder<Structure>) holder.get()).is(TAGS.get(d - 1))) return d;
        return 0;
    }
}

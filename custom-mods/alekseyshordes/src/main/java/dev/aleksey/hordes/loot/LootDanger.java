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
 * everything counts one step higher, up to 2.
 */
public final class LootDanger {
    public static final int MAX = 3;
    private static final int FAR = 1500;
    /** Index 0 = danger 1. */
    private static final List<TagKey<Structure>> TAGS = List.of(tag(1), tag(2), tag(3));

    private LootDanger() {}

    private static TagKey<Structure> tag(int n) { return TagKey.create(Registries.STRUCTURE, AlekseysHordes.id("loot_danger_" + n)); }

    public static int at(ServerLevel level, BlockPos pos) {
        int danger = 0;
        for (int d = MAX; d > 0 && danger == 0; d--) {
            if (level.structureManager().getStructureWithPieceAt(pos, TAGS.get(d - 1)).isValid()) danger = d;
        }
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

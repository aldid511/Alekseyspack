package dev.aleksey.hordes.story;

import com.mojang.datafixers.util.Pair;
import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.den.DenRaids;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.levelgen.structure.Structure;

/**
 * The trail of clues, as books. Only the first one exists yet: the scout of the first party drops it, and it leads to a
 * bunker. The text is a draft and lives in the language file (clue.alekseyshordes.1.*), so it can be changed there.
 */
final class Clues {
    private static final ResourceKey<Structure> BUNKER = ResourceKey.create(Registries.STRUCTURE, AlekseysHordes.id("landmark_bunker"));
    /** How far to look for the bunker, in steps of its structure grid (about 700 blocks each). */
    private static final int REACH = 4;

    private Clues() {}

    static ItemStack first(ServerLevel level, BlockPos from) {
        BlockPos bunker = find(level, from);
        Component where = bunker == null ? Component.translatable("clue.alekseyshordes.1.nowhere")
                : Component.translatable("clue.alekseyshordes.1.where",
                        Math.round(Math.hypot(bunker.getX() - from.getX(), bunker.getZ() - from.getZ()) / 50) * 50,
                        DenRaids.direction(Math.atan2(bunker.getZ() - from.getZ(), bunker.getX() - from.getX())), bunker.getX(), bunker.getZ());
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Torn evacuation order"), "County Emergency Office", 0,
                List.of(Filterable.passThrough(Component.translatable("clue.alekseyshordes.1.order")), Filterable.passThrough(where)), true));
        return book;
    }

    @javax.annotation.Nullable
    private static BlockPos find(ServerLevel level, BlockPos from) {
        if (!level.structureManager().shouldGenerateStructures()) return null;
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(BUNKER);
        if (holder.isEmpty()) return null;
        Pair<BlockPos, ?> found = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder.get()), from, REACH, false);
        return found == null ? null : found.getFirst();
    }
}

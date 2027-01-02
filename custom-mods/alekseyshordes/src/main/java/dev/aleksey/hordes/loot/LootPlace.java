package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.atlanta.AtlantaGenerator;
import dev.aleksey.hordes.atlanta.AtlantaPlaces;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * What kind of place a spot is: hospital, police, work, school and so on. It decides which clothes and things are found
 * there, in boxes and on the dead. Which building is what: PLACES in scripts/gen-loot-tables.py.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class LootPlace {
    private static final Pattern TEMPLATE = Pattern.compile(AlekseysHordes.MODID + ":([a-z0-9_/]+)");
    /** For tests: every spot is this place (/horde loot as). */
    @Nullable
    private static volatile String forced;

    private LootPlace() {}

    static void force(@Nullable String place) { forced = place; }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { forced = null; }

    public static String at(ServerLevel level, BlockPos pos) {
        String always = forced;
        if (always != null) return always;
        String template = "", structure = "", zone = "";
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, holder -> holder.unwrapKey()
                .map(k -> k.location().getNamespace().equals(AlekseysHordes.MODID)).orElse(false));
        if (start.isValid()) {
            ResourceLocation id = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getKey(start.getStructure());
            if (id != null) structure = id.getPath();
            for (StructurePiece piece : start.getPieces()) {
                if (!(piece instanceof PoolElementStructurePiece p) || !piece.getBoundingBox().isInside(pos)) continue;
                Matcher m = TEMPLATE.matcher(p.getElement().toString()); // Single[Left[alekseyshordes:city/bank_a_looted]]
                if (m.find()) template = m.group(1);
            }
        }
        if (level.getChunkSource().getGenerator() instanceof AtlantaGenerator) {
            String here = AtlantaPlaces.get().zoneAt(pos.getX(), pos.getZ());
            if (here != null) zone = here;
        }
        return Scavenge.roller().placeOf(template, structure, zone);
    }
}

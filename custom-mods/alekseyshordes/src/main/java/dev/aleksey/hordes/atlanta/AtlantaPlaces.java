package dev.aleksey.hordes.atlanta;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aleksey.hordes.AlekseysHordes;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Every building, street and zone of the Atlanta map, from data/alekseyshordes/atlanta/places.json, which
 * tools/worldgen/atlanta/layout.py writes. Buildings are real structures: each chunk starts the ones whose middle it
 * holds, so loot, sleepers and /locate know them like any other structure.
 */
public final class AtlantaPlaces {
    /** Templates that can stand here, with the size of the lot when the front looks south. */
    private record Family(String[] templates, int wide, int deep) {}

    /** x, z = the lot's lowest corner; turn = where the front looks: 0 south, 1 west, 2 north, 3 east. */
    private record Build(int family, int structure, int x, int z, int turn) {}

    /** A rectangle of the ground, x1 and z1 not included. */
    record Rect(int kind, int x0, int z0, int x1, int z1) {
        boolean has(int x, int z) { return x >= x0 && x < x1 && z >= z0 && z < z1; }
    }

    /** What part of town this is, and what the ground between the buildings is paved with ("" = grass). */
    public record Zone(String name, String yard) {}

    /** The den tower sits one block deeper than other buildings, as in the older cities. */
    private static final String TOWER = "den_skyscraper";
    private static final Rect[] NONE = {};
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private static final class Holder { static final AtlantaPlaces PLACES = new AtlantaPlaces(); }

    public static AtlantaPlaces get() { return Holder.PLACES; }

    private final Family[] families;
    private final ResourceLocation[] structures;
    final String[] tiles;
    private final Zone[] zones;
    private final Build[] builds;
    private final Long2ObjectOpenHashMap<int[]> starts = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Rect[]> streets, areas;
    @Nullable private final ChunkPos tower;

    private AtlantaPlaces() {
        JsonObject o;
        try (var in = AtlantaPlaces.class.getResourceAsStream("/data/alekseyshordes/atlanta/places.json")) {
            if (in == null) throw new IOException("missing in the mod: atlanta/places.json");
            o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        JsonArray f = o.getAsJsonArray("families"), s = o.getAsJsonArray("structures"), z = o.getAsJsonArray("zones"), b = o.getAsJsonArray("builds");
        families = new Family[f.size()];
        for (int k = 0; k < families.length; k++) {
            JsonArray e = f.get(k).getAsJsonArray();
            families[k] = new Family(strings(e.get(2).getAsJsonArray()), e.get(0).getAsInt(), e.get(1).getAsInt());
        }
        String[] names = strings(s);
        structures = new ResourceLocation[names.length];
        for (int k = 0; k < names.length; k++) structures[k] = AlekseysHordes.id(names[k]);
        tiles = strings(o.getAsJsonArray("tiles"));
        zones = new Zone[z.size()];
        for (int k = 0; k < zones.length; k++) zones[k] = new Zone(z.get(k).getAsJsonArray().get(0).getAsString(), z.get(k).getAsJsonArray().get(1).getAsString());
        builds = new Build[b.size()];
        ChunkPos den = null;
        Long2ObjectOpenHashMap<IntArrayList> lists = new Long2ObjectOpenHashMap<>();
        for (int k = 0; k < builds.length; k++) {
            JsonArray e = b.get(k).getAsJsonArray();
            Build n = builds[k] = new Build(e.get(0).getAsInt(), e.get(1).getAsInt(), e.get(2).getAsInt(), e.get(3).getAsInt(), e.get(4).getAsInt());
            ChunkPos at = new ChunkPos((n.x + lotX(n) / 2) >> 4, (n.z + lotZ(n) / 2) >> 4);
            lists.computeIfAbsent(at.toLong(), q -> new IntArrayList()).add(k);
            if (names[n.structure].equals(TOWER)) den = at;
        }
        lists.long2ObjectEntrySet().fastForEach(e -> starts.put(e.getLongKey(), e.getValue().toIntArray()));
        tower = den;
        streets = byChunk(o.getAsJsonArray("streets"));
        areas = byChunk(o.getAsJsonArray("areas"));
    }

    private static String[] strings(JsonArray a) {
        String[] out = new String[a.size()];
        for (int k = 0; k < out.length; k++) out[k] = a.get(k).getAsString();
        return out;
    }

    private static Long2ObjectOpenHashMap<Rect[]> byChunk(JsonArray list) {
        Long2ObjectOpenHashMap<Rect[]> out = new Long2ObjectOpenHashMap<>();
        for (JsonElement q : list) {
            JsonArray e = q.getAsJsonArray();
            Rect r = new Rect(e.get(0).getAsInt(), e.get(1).getAsInt(), e.get(2).getAsInt(), e.get(3).getAsInt(), e.get(4).getAsInt());
            for (int cx = r.x0 >> 4; cx <= (r.x1 - 1) >> 4; cx++) {
                for (int cz = r.z0 >> 4; cz <= (r.z1 - 1) >> 4; cz++) {
                    Rect[] had = out.getOrDefault(ChunkPos.asLong(cx, cz), NONE), more = java.util.Arrays.copyOf(had, had.length + 1);
                    more[had.length] = r;
                    out.put(ChunkPos.asLong(cx, cz), more);
                }
            }
        }
        return out;
    }

    private int lotX(Build b) { return b.turn % 2 == 0 ? families[b.family].wide : families[b.family].deep; }

    private int lotZ(Build b) { return b.turn % 2 == 0 ? families[b.family].deep : families[b.family].wide; }

    // ---- the ground --------------------------------------------------------------------------------------

    /** Pieces of street in this chunk. */
    Rect[] streets(int cx, int cz) { return streets.getOrDefault(ChunkPos.asLong(cx, cz), NONE); }

    Rect[] areas(int cx, int cz) { return areas.getOrDefault(ChunkPos.asLong(cx, cz), NONE); }

    Zone zone(Rect area) { return zones[area.kind]; }

    public boolean street(int x, int z) {
        for (Rect r : streets(x >> 4, z >> 4)) if (r.has(x, z)) return true;
        return false;
    }

    /** The part of a city, town, village, farm or lone big place here, or null in the open country. */
    @Nullable
    public String zoneAt(int x, int z) {
        for (Rect r : areas(x >> 4, z >> 4)) if (r.has(x, z)) return zone(r).name;
        return null;
    }

    /** The chunk of the one den tower. */
    @Nullable
    public ChunkPos tower() { return tower; }

    // ---- for spawning and the paper map ------------------------------------------------------------------

    private volatile java.util.List<int[]> lots;

    /** Every building's lot as x0, z0, x1, z1 (x1 and z1 not included). */
    public java.util.List<int[]> lots() {
        java.util.List<int[]> out = lots;
        if (out == null) {
            out = new java.util.ArrayList<>(builds.length);
            for (Build b : builds) out.add(new int[] {b.x, b.z, b.x + lotX(b), b.z + lotZ(b)});
            lots = out = java.util.Collections.unmodifiableList(out);
        }
        return out;
    }

    /** The lot of the building whose templates start with that name and that stands closest to a spot, as in {@link #lots}, and a fifth number: where its front looks; null if none is that near. */
    @Nullable
    public int[] nearestLot(String template, int x, int z, int near) {
        int[] best = null;
        double least = near;
        for (Build b : builds) {
            double d = Math.hypot(b.x + lotX(b) / 2.0 - x, b.z + lotZ(b) / 2.0 - z);
            if (d >= least || !families[b.family].templates[0].startsWith(template)) continue;
            least = d;
            best = new int[] {b.x, b.z, b.x + lotX(b), b.z + lotZ(b), b.turn};
        }
        return best;
    }

    /** Hands over the ground: each zone's rectangles by its name, then the streets as "street". A rectangle may come twice. */
    public void ground(java.util.function.BiConsumer<String, int[]> to) {
        areas.values().forEach(list -> { for (Rect r : list) to.accept(zone(r).name, new int[] {r.x0, r.z0, r.x1, r.z1}); });
        streets.values().forEach(list -> { for (Rect r : list) to.accept("street", new int[] {r.x0, r.z0, r.x1, r.z1}); });
    }

    // ---- the buildings ----------------------------------------------------------------------------------

    /** All our building templates by name, with the right depth for basements; they are listed in the template pools. */
    static Map<String, StructurePoolElement> elements(RegistryAccess registries) {
        Map<String, StructurePoolElement> out = new HashMap<>();
        for (var pool : registries.registryOrThrow(Registries.TEMPLATE_POOL).entrySet()) {
            if (!pool.getKey().location().getNamespace().equals(AlekseysHordes.MODID)) continue;
            for (StructurePoolElement e : pool.getValue().getShuffledTemplates(RandomSource.create(0))) {
                String name = e.toString(); // Single[Left[alekseyshordes:town/ranch_burnt]]
                int a = name.indexOf(AlekseysHordes.MODID + ":"), b = name.indexOf(']', a);
                if (a >= 0 && b > a && e.getProjection() == StructureTemplatePool.Projection.RIGID) out.putIfAbsent(name.substring(a + AlekseysHordes.MODID.length() + 1, b), e);
            }
        }
        return out;
    }

    /** Starts the structures whose buildings have their middle in this chunk. */
    void start(Map<String, StructurePoolElement> elements, RegistryAccess registries, long seed, StructureManager manager, ChunkAccess chunk, StructureTemplateManager templates) {
        int[] here = starts.get(chunk.getPos().toLong());
        if (here == null) return;
        Map<Integer, StructurePiecesBuilder> found = new TreeMap<>();
        for (int k : here) {
            Build b = builds[k];
            String[] all = families[b.family].templates;
            RandomSource random = RandomSource.create(seed ^ b.x * 341873128712L ^ b.z * 132897987541L);
            random.nextInt();
            String name = all[random.nextInt(all.length)];
            StructurePoolElement e = elements.get(name);
            if (e == null) {
                LOG.error("Atlanta map: no template pool holds {}", name);
                continue;
            }
            Rotation turn = Rotation.values()[b.turn]; // NONE, CLOCKWISE_90, ... : south, west, north, east
            BoundingBox size = e.getBoundingBox(templates, BlockPos.ZERO, turn);
            int minX = b.x + (lotX(b) - size.getXSpan()) / 2, minZ = b.z + (lotZ(b) - size.getZSpan()) / 2;
            int free = AtlantaMap.get().free(minX + size.getXSpan() / 2, minZ + size.getZSpan() / 2), ground = e.getGroundLevelDelta();
            int y = free - ground - (name.equals(TOWER) ? 1 : 0);
            BlockPos at = new BlockPos(minX - size.minX(), y, minZ - size.minZ());
            found.computeIfAbsent(b.structure, q -> new StructurePiecesBuilder())
                    .addPiece(new PoolElementStructurePiece(templates, e, at, ground, turn, e.getBoundingBox(templates, at, turn), LiquidSettings.APPLY_WATERLOGGING));
        }
        var known = registries.registryOrThrow(Registries.STRUCTURE);
        found.forEach((id, pieces) -> {
            Structure s = known.get(structures[id]);
            if (s == null) {
                LOG.error("Atlanta map: no structure {}", structures[id]);
                return;
            }
            manager.setStartForStructure(SectionPos.bottomOf(chunk), s, new StructureStart(s, chunk.getPos(), 0, pieces.build()), chunk);
        });
    }

    /** The building of this structure closest to a position, for /locate and the clues; null if the map has none. */
    @Nullable
    BlockPos nearest(ResourceLocation structure, BlockPos from) {
        BlockPos best = null;
        for (Build b : builds) {
            if (!structures[b.structure].equals(structure)) continue;
            int x = b.x + lotX(b) / 2, z = b.z + lotZ(b) / 2;
            if (best == null || Math.hypot(x - from.getX(), z - from.getZ()) < Math.hypot(best.getX() - from.getX(), best.getZ() - from.getZ())) best = new BlockPos(x, 0, z);
        }
        return best;
    }
}

package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;

/** Lays the streets of the cities and towns and the paving of the city blocks, column by column, so they follow the land and end where a road runs. */
final class StreetPainter {
    /** The look of a street: a piece of our older cities and towns, repeated along it. Its length runs along z. */
    private record Tile(int wide, int high, int deep, BlockState[] states) {}

    private static final Map<String, Tile[]> TILES = Map.of(
            "city", load("city/road_", 1, 2, 3, 4), "cross", load("city/crossing_", 5, 6), "main", load("town/main_west_", 1, 2), "homes", load("town/homes_", 1, 2, 3),
            "town_cross", load("town/crossing_town_", 1, 2), "roadside", load("town/roadside_", 1, 2, 3), "yard_core", load("city/yard_core_", 1, 2), "yard_mid", load("city/yard_mid_", 3, 4));
    private static final BlockState ASPHALT = Blocks.GRAY_CONCRETE.defaultBlockState(), OLD = Blocks.CYAN_TERRACOTTA.defaultBlockState(), CRACK = Blocks.TUFF.defaultBlockState(),
            WHITE = Blocks.WHITE_CONCRETE.defaultBlockState(), GRASS = Blocks.GRASS_BLOCK.defaultBlockState();

    private StreetPainter() {}

    private static Tile[] load(String name, int... numbers) {
        Tile[] out = new Tile[numbers.length];
        for (int k = 0; k < numbers.length; k++) {
            String path = "/data/" + AlekseysHordes.MODID + "/structure/" + name + numbers[k] + ".nbt";
            try (var in = StreetPainter.class.getResourceAsStream(path)) {
                if (in == null) throw new IOException("missing in the mod: " + path);
                out[k] = tile(NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return out;
    }

    private static Tile tile(CompoundTag tag) {
        ListTag size = tag.getList("size", Tag.TAG_INT), names = tag.getList("palette", Tag.TAG_COMPOUND), blocks = tag.getList("blocks", Tag.TAG_COMPOUND);
        int w = size.getInt(0), h = size.getInt(1), d = size.getInt(2);
        BlockState[] palette = new BlockState[names.size()], states = new BlockState[w * h * d];
        for (int k = 0; k < palette.length; k++) {
            BlockState s = NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), names.getCompound(k));
            palette[k] = s.isAir() || s.is(Blocks.STRUCTURE_VOID) || s.hasBlockEntity() && !s.is(Blocks.JIGSAW) ? null : s;
        }
        for (int k = 0; k < blocks.size(); k++) {
            CompoundTag b = blocks.getCompound(k);
            ListTag p = b.getList("pos", Tag.TAG_INT);
            BlockState s = palette[b.getInt("state")];
            if (s != null && s.is(Blocks.JIGSAW)) s = p.getInt(1) == 0 ? ASPHALT : null;
            states[(p.getInt(0) * d + p.getInt(2)) * h + p.getInt(1)] = s;
        }
        return new Tile(w, h, d, states);
    }

    static void paint(ChunkAccess chunk) {
        AtlantaPlaces places = AtlantaPlaces.get();
        int cx = chunk.getPos().x, cz = chunk.getPos().z;
        AtlantaPlaces.Rect[] streets = places.streets(cx, cz), areas = places.areas(cx, cz);
        if (streets.length == 0 && areas.length == 0) return;
        AtlantaMap.Ground g = AtlantaMap.get().ground(cx, cz);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 256; i++) {
            int x = (cx << 4) + (i >> 4), z = (cz << 4) + (i & 15);
            if (g.surface[i] != 0 || g.free[i] <= AtlantaMap.WATER) continue;
            AtlantaPlaces.Rect on = null;
            String look = "";
            for (AtlantaPlaces.Rect r : areas) {
                if (!r.has(x, z)) continue;
                on = r;
                look = places.zone(r).yard();
            }
            for (AtlantaPlaces.Rect r : streets) {
                if (!r.has(x, z)) continue;
                on = r;
                look = places.tiles[r.kind()];
                if (look.contains("cross") || look.equals("runway")) break; // nothing lies on top of these
            }
            if (on == null || look.isEmpty()) continue;
            RoadPainter.clear(chunk, p, x, g.free[i], z);
            if (look.endsWith("way")) runway(chunk, p, on, look.equals("runway"), x, z, g.free[i] - 1);
            else column(chunk, p, TILES.get(look), on, look.startsWith("yard"), x, z, g.free[i] - 1);
        }
    }

    private static void column(ChunkAccess chunk, BlockPos.MutableBlockPos p, Tile[] looks, AtlantaPlaces.Rect r, boolean yard, int x, int z, int y) {
        boolean turned = !yard && r.x1() - r.x0() > r.z1() - r.z0();
        int across = turned ? z - r.z0() : x - r.x0(), along = turned ? r.x1() - 1 - x : z - r.z0(), deep = looks[0].deep;
        if (yard) { // the paving covers the block behind its street
            across = Math.max(0, across - 11);
            along = Math.max(0, along - 11);
        }
        Tile t = looks[(int) (RoadPainter.random(r.x0(), r.z0() + along / deep * 7, 51) * looks.length)];
        int at = (Math.min(across, t.wide - 1) * t.deep + along % t.deep) * t.high;
        for (int h = 0; h < t.high; h++) {
            BlockState s = t.states[at + h];
            if (s != null) chunk.setBlockState(p.set(x, y + h, z), turned ? s.rotate(Rotation.CLOCKWISE_90) : s, false);
        }
    }

    /** Wide old concrete with the numbers worn off: dashes along the middle, stripes at both ends. */
    private static void runway(ChunkAccess chunk, BlockPos.MutableBlockPos p, AtlantaPlaces.Rect r, boolean marks, int x, int z, int y) {
        int length = r.x1() - r.x0(), wide = r.z1() - r.z0(), a = x - r.x0(), b = z - r.z0(), end = Math.min(a, length - 1 - a);
        double worn = RoadPainter.noise(x, z, 7, 53);
        BlockState s = worn > 0.82 ? GRASS : worn > 0.72 ? CRACK : RoadPainter.noise(x, z, 11, 54) > 0.6 ? OLD : ASPHALT;
        boolean line = marks && (b == 1 || b == wide - 2 || Math.abs(2 * b + 1 - wide) <= 2 && end > 40 && a % 24 < 14 || end > 6 && end < 28 && b > 4 && b < wide - 5 && b % 4 < 2);
        if (line && worn < 0.72 && RoadPainter.random(x, z, 55) < 0.85F) s = WHITE;
        chunk.setBlockState(p.set(x, y, z), s, false);
    }
}

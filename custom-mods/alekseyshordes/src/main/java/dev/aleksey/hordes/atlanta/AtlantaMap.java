package dev.aleksey.hordes.atlanta;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReferenceArray;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.level.ChunkPos;

/**
 * The one fixed map: Atlanta and everything around it. Land, rivers, roads and every place come from here, for the
 * generator and for whatever else has to know where things are. The data is written by
 * tools/worldgen/atlanta/gen_atlanta.py; positions are changed there, never here. Heights are "first free height": the
 * ground's top block is one lower.
 */
public final class AtlantaMap {
    /** What the land is, in the order of the script's numbers. */
    public enum Cover { OPEN, OAK, PINE, WATER, SWAMP, TOWN, FIELD }

    /** First free height above the rivers. */
    public static final int WATER = 63;
    /** The land beside a road meets the wild land after this many blocks; the first few stay level with the road. */
    private static final int SIDE = 32, VERGE = 3;
    private static final int REACH = 12 + VERGE + SIDE + 2;

    /** One road: points about 8 blocks apart with the height of its surface. bridge[k]: the piece from point k on. */
    public record Road(String name, boolean highway, float half, float[] x, float[] z, float[] height, boolean[] bridge) {
        public int points() { return x.length; }

        /** How wide the road's banks are at a point: narrow at the end of a bridge, so the deck does not end in a long wall. */
        double side(int point) {
            for (int k = 0; k < 5; k++) if (point - k >= 0 && bridge[point - k] || point + 1 + k < bridge.length && bridge[point + 1 + k]) return 4 + (SIDE - 4) * k / 5.0;
            return SIDE;
        }
    }

    /** A farm field: a corner, the direction along its rows with the length, and the direction away from its road with the depth. */
    public record Field(int kind, double x, double z, double ux, double uz, double length, double vx, double vz, double deep) {
        double a(double px, double pz) { return (px - x) * ux + (pz - z) * uz; }

        double b(double px, double pz) { return (px - x) * vx + (pz - z) * vz; }
    }

    /** One chunk of the map, by column (x and z from 0 to 15, index x * 16 + z). */
    public static final class Ground {
        final long key;
        /** First free height of the land, without bridges. */
        final short[] free = new short[256];
        /** Road surface in half blocks, 0 = no road here. */
        final short[] surface = new short[256];
        /** The road, which side of its middle (negative = left), and blocks from its start. */
        final short[] road = new short[256];
        final float[] across = new float[256], along = new float[256];
        final boolean[] bridge = new boolean[256], joint = new boolean[256];
        /** Blocks to the nearest road's edge, 99 if far. */
        final float[] edge = new float[256];
        boolean anyRoad;

        Ground(long key) { this.key = key; }
    }

    private static final class Holder { static final AtlantaMap MAP = load(); }

    public static AtlantaMap get() { return Holder.MAP; }

    private final int n, cell, half;
    private final float[] land;
    private final byte[] cover;
    public final List<Road> roads = new ArrayList<>();
    public final List<Field> fields = new ArrayList<>();
    /** Everything else in the file: cities, towns, villages, places, starts, army, base_spots, packs, fields and so on. */
    public final JsonObject data;
    /** Pieces of road near each chunk: road number and point number in turn. */
    private final Long2ObjectOpenHashMap<int[]> near = new Long2ObjectOpenHashMap<>();
    private final AtomicReferenceArray<Ground> cache = new AtomicReferenceArray<>(1 << 13);

    private AtlantaMap(int n, int cell, int half, float[] land, byte[] cover, JsonObject data) {
        this.n = n;
        this.cell = cell;
        this.half = half;
        this.land = land;
        this.cover = cover;
        this.data = data;
        for (JsonElement e : data.getAsJsonArray("roads")) roads.add(road(e.getAsJsonObject()));
        Long2ObjectOpenHashMap<it.unimi.dsi.fastutil.ints.IntArrayList> lists = new Long2ObjectOpenHashMap<>();
        for (int r = 0; r < roads.size(); r++) {
            Road o = roads.get(r);
            for (int k = 0; k + 1 < o.points(); k++) {
                int x0 = (int) Math.floor(Math.min(o.x[k], o.x[k + 1]) - REACH) >> 4, x1 = (int) Math.floor(Math.max(o.x[k], o.x[k + 1]) + REACH) >> 4;
                int z0 = (int) Math.floor(Math.min(o.z[k], o.z[k + 1]) - REACH) >> 4, z1 = (int) Math.floor(Math.max(o.z[k], o.z[k + 1]) + REACH) >> 4;
                for (int cx = x0; cx <= x1; cx++) {
                    for (int cz = z0; cz <= z1; cz++) {
                        var list = lists.computeIfAbsent(ChunkPos.asLong(cx, cz), q -> new it.unimi.dsi.fastutil.ints.IntArrayList());
                        list.add(r);
                        list.add(k);
                    }
                }
            }
        }
        for (JsonElement e : data.getAsJsonArray("fields")) {
            JsonArray c = e.getAsJsonObject().getAsJsonArray("corners");
            double[] x = new double[4], z = new double[4];
            for (int k = 0; k < 4; k++) {
                x[k] = c.get(k).getAsJsonArray().get(0).getAsDouble();
                z[k] = c.get(k).getAsJsonArray().get(1).getAsDouble();
            }
            double l = Math.hypot(x[1] - x[0], z[1] - z[0]), d = Math.hypot(x[3] - x[0], z[3] - z[0]);
            fields.add(new Field(e.getAsJsonObject().get("kind").getAsInt(), x[0], z[0], (x[1] - x[0]) / l, (z[1] - z[0]) / l, l, (x[3] - x[0]) / d, (z[3] - z[0]) / d, d));
        }
        lists.long2ObjectEntrySet().fastForEach(e -> near.put(e.getLongKey(), e.getValue().toIntArray()));
    }

    private static Road road(JsonObject o) {
        JsonArray p = o.getAsJsonArray("points");
        int m = p.size();
        float[] x = new float[m], z = new float[m], h = new float[m];
        for (int k = 0; k < m; k++) {
            JsonArray q = p.get(k).getAsJsonArray();
            x[k] = q.get(0).getAsFloat();
            z[k] = q.get(1).getAsFloat();
            h[k] = q.get(2).getAsFloat();
        }
        boolean[] bridge = new boolean[m];
        for (JsonElement b : o.getAsJsonArray("bridges")) {
            for (int k = b.getAsJsonArray().get(0).getAsInt(); k <= b.getAsJsonArray().get(1).getAsInt(); k++) bridge[k] = true;
        }
        return new Road(o.get("name").getAsString(), o.get("kind").getAsString().equals("highway"), o.get("width").getAsInt() / 2F, x, z, h, bridge);
    }

    private static InputStream open(String name) throws IOException {
        InputStream in = AtlantaMap.class.getResourceAsStream("/data/alekseyshordes/atlanta/" + name);
        if (in == null) throw new IOException("missing in the mod: atlanta/" + name);
        return in;
    }

    private static AtlantaMap load() {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(open("land.bin.gz"), 1 << 16)); var json = new InputStreamReader(open("map.json"), StandardCharsets.UTF_8)) {
            int n = in.readInt(), cell = in.readInt(), half = in.readInt();
            byte[] high = in.readNBytes(n * n), low = in.readNBytes(n * n), cover = in.readNBytes(n * n);
            // stored as differences along z of differences along x, in 1/16 blocks
            float[] land = new float[n * n];
            int[] before = new int[n];
            for (int i = 0; i < n; i++) {
                int sum = 0;
                for (int j = 0; j < n; j++) {
                    int k = i * n + j;
                    before[j] = (short) (before[j] + (short) (high[k] << 8 | low[k] & 255));
                    sum = (short) (sum + before[j]);
                    land[k] = sum / 16F;
                }
            }
            return new AtlantaMap(n, cell, half, land, cover, JsonParser.parseReader(json).getAsJsonObject());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A road's height in half blocks. Half steps only where they are needed, so level stretches stay whole blocks. scripts/ci/check_roads.py does the same. */
    static short halves(double height) {
        double whole = Math.floor(height), rest = height - whole;
        return (short) (2 * whole + (rest < 0.3 ? 0 : rest <= 0.7 ? 1 : 2));
    }

    /** Beyond its edge the map goes on as its own mirror image. */
    private double fold(double v) {
        if (v >= -half && v <= half) return v;
        double period = 4.0 * half, t = (v + half) % period;
        if (t < 0) t += period;
        return (t > period / 2 ? period - t : t) - half;
    }

    private float land(int i, int j) { return land[Math.clamp(i, 0, n - 1) * n + Math.clamp(j, 0, n - 1)]; }

    private static double cubic(double a, double b, double c, double d, double t) {
        return b + 0.5 * t * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)));
    }

    private double wild(double x, double z) {
        double u = (fold(x) + half) / cell, v = (fold(z) + half) / cell;
        int i = Math.min((int) u, n - 2), j = Math.min((int) v, n - 2);
        double s = u - i, t = v - j;
        double a = cubic(land(i - 1, j - 1), land(i - 1, j), land(i - 1, j + 1), land(i - 1, j + 2), t), b = cubic(land(i, j - 1), land(i, j), land(i, j + 1), land(i, j + 2), t);
        double c = cubic(land(i + 1, j - 1), land(i + 1, j), land(i + 1, j + 1), land(i + 1, j + 2), t), d = cubic(land(i + 2, j - 1), land(i + 2, j), land(i + 2, j + 1), land(i + 2, j + 2), t);
        return cubic(a, b, c, d, s);
    }

    public Cover cover(int x, int z) {
        int i = (int) Math.round((fold(x) + half) / cell), j = (int) Math.round((fold(z) + half) / cell);
        Cover c = Cover.values()[cover[Math.clamp(i, 0, n - 1) * n + Math.clamp(j, 0, n - 1)]];
        boolean outside = Math.abs(x) > half || Math.abs(z) > half;
        return outside && (c == Cover.TOWN || c == Cover.FIELD || c == Cover.OPEN) ? Cover.OAK : c;
    }

    /** The field at this column, or null. */
    @javax.annotation.Nullable
    static Field field(List<Field> among, double x, double z) {
        for (Field f : among) {
            double a = f.a(x, z), b = f.b(x, z);
            if (a > 0 && a < f.length && b > 0 && b < f.deep) return f;
        }
        return null;
    }

    /** Fields that may reach into this chunk or the blocks around it. */
    List<Field> fieldsNear(ChunkPos pos) {
        double x = pos.getMiddleBlockX(), z = pos.getMiddleBlockZ();
        List<Field> out = new ArrayList<>();
        for (Field f : fields) {
            double a = f.a(x, z), b = f.b(x, z);
            if (a > -14 && a < f.length + 14 && b > -14 && b < f.deep + 14) out.add(f);
        }
        return out;
    }

    private boolean near(String list, double x, double z, double reach, boolean square) {
        for (JsonElement e : data.getAsJsonArray(list)) {
            double dx = Math.abs(e.getAsJsonArray().get(0).getAsDouble() - x), dz = Math.abs(e.getAsJsonArray().get(1).getAsDouble() - z);
            if (square ? Math.max(dx, dz) < reach : dx * dx + dz * dz < reach * reach) return true;
        }
        return false;
    }

    /** Whether this is ground kept free for a farmhouse and its barn. */
    public boolean yard(double x, double z) { return near("farmhouses", x, z, data.get("yard").getAsInt(), true); }

    /** Whether this is one of the good places for a base, which stay flat and free of trees. */
    public boolean baseSpot(double x, double z) { return near("base_spots", x, z, 150, false); }

    /** Whether the army has a post on the highway here. */
    boolean roadblock(double x, double z) { return near("roadblocks", x, z, 26, false); }

    /** Pieces of road near a chunk: road number and point number in turn. */
    int[] pieces(int cx, int cz) { return near.getOrDefault(ChunkPos.asLong(cx, cz), NONE); }

    private static final int[] NONE = {};

    /** First free height of the land here, bridges left out. */
    public int free(int x, int z) { return ground(x >> 4, z >> 4).free[(x & 15) << 4 | z & 15]; }

    /** Whether trees, plants and holes have to stay away: on a road, within this many blocks beside one, or on a field. */
    public boolean keepClear(int x, int z, int margin) {
        return ground(x >> 4, z >> 4).edge[(x & 15) << 4 | z & 15] < margin || cover(x, z) == Cover.FIELD;
    }

    public Ground ground(int cx, int cz) {
        long key = ChunkPos.asLong(cx, cz);
        int slot = (cx & 127) << 6 | cz & 63;
        Ground g = cache.get(slot);
        if (g == null || g.key != key) cache.set(slot, g = make(key, cx, cz));
        return g;
    }

    private Ground make(long key, int cx, int cz) {
        Ground g = new Ground(key);
        int[] pieces = near.get(key);
        for (int i = 0; i < 256; i++) {
            double x = (cx << 4) + (i >> 4) + 0.5, z = (cz << 4) + (i & 15) + 0.5, wild = wild(x, z);
            g.edge[i] = 99;
            // every road near here has a say in the height, by how close its edge is, so roads that meet share one surface
            double sum = 0, weights = 0, sumLand = 0, weightsLand = 0, open = 1, top = 0;
            for (int k = 0; pieces != null && k < pieces.length; ) {
                int r = pieces[k];
                Road o = roads.get(r);
                double best = Double.MAX_VALUE, side = 0, along = 0, height = 0, banks = SIDE;
                boolean bridge = false;
                for (; k < pieces.length && pieces[k] == r; k += 2) {
                    int p = pieces[k + 1];
                    double dx = o.x[p + 1] - o.x[p], dz = o.z[p + 1] - o.z[p], ex = x - o.x[p], ez = z - o.z[p], len2 = dx * dx + dz * dz;
                    if (len2 < 1e-6) continue;
                    double t = Math.clamp((ex * dx + ez * dz) / len2, 0, 1), fx = ex - t * dx, fz = ez - t * dz, d2 = fx * fx + fz * fz;
                    if (d2 >= best) continue;
                    best = d2;
                    side = dx * ez - dz * ex;
                    along = (p + t) * 8;
                    height = o.height[p] + t * (o.height[p + 1] - o.height[p]);
                    bridge = o.bridge[p] && o.bridge[p + 1];
                    banks = o.side(p);
                }
                double d = Math.sqrt(best), out = d - o.half;
                if (out > VERGE + SIDE) continue;
                double w = 1 / Math.pow(2 + Math.max(0, out), 2);
                sum += w * height;
                weights += w;
                if (!bridge) {
                    double t = Math.clamp(1 - (out - VERGE) / banks, 0, 1);
                    open *= 1 - t * t * (3 - 2 * t);
                    sumLand += w * height;
                    weightsLand += w;
                }
                if (out < g.edge[i]) g.edge[i] = (float) out;
                if (out >= 0) continue;
                if (g.surface[i] != 0) g.joint[i] = true;
                double claim = (o.highway ? 100 : 0) - out; // highways run through, others end at their edge
                g.surface[i] = 1;
                if (claim <= top) continue;
                top = claim;
                g.road[i] = (short) r;
                g.across[i] = (float) (side < 0 ? -d : d);
                g.along[i] = (float) along;
                g.bridge[i] = bridge;
            }
            wild += (RoadPainter.noise((cx << 4) + (i >> 4), (cz << 4) + (i & 15), 5, 31) - 0.5) * 0.6 * Math.clamp(Math.abs(wild - WATER) / 2, 0, 1); // no clean contour lines
            double height = weightsLand > 0 ? wild * open + sumLand / weightsLand * (1 - open) : wild;
            if (g.surface[i] != 0) {
                g.anyRoad = true;
                g.surface[i] = halves(sum / weights);
                if (weightsLand > 0 && !g.bridge[i]) height = g.surface[i] >> 1;
            }
            g.free[i] = (short) Math.round(height);
        }
        return g;
    }
}

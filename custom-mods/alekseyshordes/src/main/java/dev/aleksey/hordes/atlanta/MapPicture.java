package dev.aleksey.hordes.atlanta;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The paper map, drawn from the same data the world is made of: one dot per 8 blocks, so each map piece is a square of
 * 256 dots. North is up. Colours are 0xAARRGGBB.
 */
public final class MapPicture {
    public static final int SIZE = 1024, BLOCKS = 8;
    private static final int[] LAND = {0xC9BC8C, 0x93A06A, 0x7C8F62, 0x6F93A6, 0x8D9474, 0xB9AF98, 0xD8C77E};
    private static final Map<String, Integer> ZONES = Map.ofEntries(
            Map.entry("downtown", 0x6E6660),
            Map.entry("offices", 0x857C74),
            Map.entry("shops", 0xA98F6E),
            Map.entry("homes", 0xB39A86),
            Map.entry("suburb", 0xBFAE93),
            Map.entry("industry", 0x8A7A6A),
            Map.entry("army", 0x6F7048),
            Map.entry("town", 0xB39A86),
            Map.entry("village", 0xBFAE93),
            Map.entry("airport", 0x9A968C),
            Map.entry("base", 0x6F7048),
            Map.entry("prison", 0x8A8278),
            Map.entry("power_plant", 0x8A7A6A));
    private static final int ROADSIDE = 0x8D8474, HIGHWAY = 0x3A3430, ROAD = 0x7A5A3A, PLACE = 0x55463C, BASE_EDGE = 0x3A2A10, BASE = 0xF2C037;

    private final int[] dots = new int[SIZE * SIZE];
    private final int half;

    private MapPicture(int half) { this.half = half; }

    public static int[] paint() {
        AtlantaMap map = AtlantaMap.get();
        MapPicture m = new MapPicture(map.data.get("half").getAsInt());
        for (int py = 0; py < SIZE; py++) {
            for (int px = 0; px < SIZE; px++) {
                int x = px * BLOCKS - m.half + BLOCKS / 2, z = py * BLOCKS - m.half + BLOCKS / 2;
                AtlantaMap.Cover cover = map.cover(x, z);
                double shade = cover == AtlantaMap.Cover.WATER ? 1 : Math.clamp(1 + (map.free(x + BLOCKS, z + BLOCKS) - map.free(x, z)) * 0.035, 0.75, 1.2);
                int c = LAND[cover.ordinal()];
                m.dots[py * SIZE + px] = 0xFF000000 | channel(c >> 16, shade) << 16 | channel(c >> 8, shade) << 8 | channel(c, shade);
            }
        }
        AtlantaPlaces places = AtlantaPlaces.get();
        List<int[]> streets = new ArrayList<>();
        places.ground((name, r) -> {
            if (name.equals("street")) streets.add(r);
            else if (ZONES.containsKey(name)) m.rect(r, ZONES.get(name));
        });
        streets.forEach(r -> m.rect(r, ROADSIDE));
        places.lots().forEach(r -> m.rect(r, PLACE));
        for (int pass = 0; pass < 2; pass++) { // highways on top
            for (AtlantaMap.Road r : map.roads) {
                if (r.highway() != (pass == 1)) continue;
                for (int k = 0; k + 1 < r.points(); k++) {
                    for (int s = 0; s < 4; s++) {
                        double t = s / 4.0;
                        m.square((int) (r.x()[k] + t * (r.x()[k + 1] - r.x()[k])), (int) (r.z()[k] + t * (r.z()[k + 1] - r.z()[k])), r.highway() ? 12 : 8, r.highway() ? HIGHWAY : ROAD);
                    }
                }
            }
        }
        for (JsonElement e : map.data.getAsJsonArray("base_spots")) {
            int x = x(e), z = z(e); // a little gold house
            for (int k = -12; k <= 0; k++) m.row(x, z + k * BLOCKS, (k + 13) * BLOCKS, BASE_EDGE);
            m.square(x, z + 40, 48, BASE_EDGE);
            for (int k = -10; k <= -1; k++) m.row(x, z + k * BLOCKS, (k + 11) * BLOCKS, BASE);
            m.square(x, z + 36, 36, BASE);
        }
        return m.dots;
    }

    private static int channel(int c, double shade) { return (int) Math.min(255, (c & 255) * shade); }

    private static int x(JsonElement e) { return e.getAsJsonArray().get(0).getAsInt(); }

    private static int z(JsonElement e) { return e.getAsJsonArray().get(1).getAsInt(); }

    /** A square of blocks around a point, at least one dot. */
    private void square(int x, int z, int reach, int colour) {
        int x0 = Math.floorDiv(x - reach + half, BLOCKS), x1 = Math.max(x0 + 1, Math.floorDiv(x + reach + half, BLOCKS));
        int z0 = Math.floorDiv(z - reach + half, BLOCKS), z1 = Math.max(z0 + 1, Math.floorDiv(z + reach + half, BLOCKS));
        for (int py = Math.max(0, z0); py < Math.min(SIZE, z1); py++) {
            for (int px = Math.max(0, x0); px < Math.min(SIZE, x1); px++) dots[py * SIZE + px] = 0xFF000000 | colour;
        }
    }

    /** A rectangle of blocks, x0, z0, x1, z1; at least one dot. */
    private void rect(int[] r, int colour) {
        int x0 = Math.floorDiv(r[0] + half, BLOCKS), x1 = Math.max(x0 + 1, Math.floorDiv(r[2] + half, BLOCKS));
        int z0 = Math.floorDiv(r[1] + half, BLOCKS), z1 = Math.max(z0 + 1, Math.floorDiv(r[3] + half, BLOCKS));
        for (int py = Math.max(0, z0); py < Math.min(SIZE, z1); py++) {
            for (int px = Math.max(0, x0); px < Math.min(SIZE, x1); px++) dots[py * SIZE + px] = 0xFF000000 | colour;
        }
    }

    /** One line of dots, reach blocks to each side. */
    private void row(int x, int z, int reach, int colour) {
        int py = Math.floorDiv(z + half, BLOCKS);
        if (py < 0 || py >= SIZE) return;
        for (int px = Math.max(0, Math.floorDiv(x - reach + half, BLOCKS)); px < Math.min(SIZE, Math.floorDiv(x + reach + half, BLOCKS)); px++) {
            dots[py * SIZE + px] = 0xFF000000 | colour;
        }
    }
}

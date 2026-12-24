package dev.aleksey.hordes.landmark;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.den.DenPlacement;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * Level ground for the cities, made by the terrain generator itself. Inside a city the climate values that shape the
 * land are pulled to "open, flat, inland" ({@link CityClimate}) and the top of the ground is set to one height. Around
 * it both fade back to the wild land over {@link #BLEND} blocks, so hills run out and rivers bend around the city.
 * Sites at sea or in the mountains are given up: no city, no tower, no level ground.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class CityGround {
    /** The first free height in a city; the ground's top block is one lower. */
    public static final int FREE = 72;
    /** A city reaches this far from its middle: along the axes, and to its cut-off corners. */
    static final int HALF = 300, CORNER = 345;
    static final int BLEND = 160;
    /** Climate inside a city: inland, flat, between river and ridge, and dry enough for plains instead of woods. */
    static final double CONTINENTS = 0.1, EROSION = 0.25, RIDGES = 0.33, VEGETATION = -0.2;
    /** Lowest values of the wild land that still take a city: the coast, and the foot of the mountains. */
    private static final double COAST = -0.11, MOUNTAINS = -0.3;

    /** Where the cities may be; read from the structure set when the server starts, before any land is made. */
    @Nullable private static volatile DenPlacement dens;
    private static final Map<Long, CityGround> BY_SEED = new ConcurrentHashMap<>();

    /** @param side the wild land's side of the river line, kept inside the city so no river has to cross its edge */
    record Site(int x, int z, boolean built, int side) {}

    private final long seed;
    private final Map<Long, Site> sites = new ConcurrentHashMap<>();

    private CityGround(long seed) { this.seed = seed; }

    static CityGround of(long seed) { return BY_SEED.computeIfAbsent(seed, CityGround::new); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        BY_SEED.clear();
        StructureSet set = event.getServer().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(CityStructure.CITIES);
        dens = set != null && set.placement() instanceof CityPlacement p ? p.dens() : null;
    }

    /** Hooks the cities into a world's noise. Worlds without our climate functions (superflat, other dimensions) stay as they are. */
    public static NoiseRouter wire(NoiseRouter router, long seed) {
        CityGround ground = of(seed);
        CityClimate[] found = {null};
        NoiseRouter r = router.mapAll(f -> {
            if (!(f instanceof CityClimate c)) return f;
            return found[0] = c.in(ground);
        });
        if (found[0] == null) return router;
        DensityFunction mask = DensityFunctions.flatCache(found[0].part(CityClimate.Part.MASK));
        // deep down the caves stay; near the top the ground is a plane through FREE, without cave mouths
        DensityFunction top = DensityFunctions.mul(mask, DensityFunctions.yClampedGradient(FREE - 20, FREE - 12, 0, 1));
        return new NoiseRouter(r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(), r.temperature(),
                blend(mask, r.vegetation(), DensityFunctions.constant(VEGETATION)), r.continents(), r.erosion(), r.depth(), r.ridges(),
                r.initialDensityWithoutJaggedness(), blend(top, r.finalDensity(), DensityFunctions.yClampedGradient(FREE - 10, FREE + 10, 1, -1)),
                r.veinToggle(), r.veinRidged(), r.veinGap());
    }

    private static DensityFunction blend(DensityFunction share, DensityFunction wild, DensityFunction city) {
        DensityFunction rest = DensityFunctions.add(DensityFunctions.constant(1), DensityFunctions.mul(DensityFunctions.constant(-1), share));
        return DensityFunctions.add(DensityFunctions.mul(rest, wild), DensityFunctions.mul(share, city));
    }

    /** How much of a city this column is: 1 inside, 0 in the wild. Negative on the other side of the river line. */
    double signedMask(int x, int z, CityClimate climate) {
        DenPlacement d = dens;
        if (d == null) return 0;
        int cx = x >> 4, cz = z >> 4, far = (CORNER + BLEND >> 4) + 6, spread = d.spacing() - d.separation();
        double best = 0;
        for (int rx = Math.floorDiv(cx - far - spread, d.spacing()); rx <= Math.floorDiv(cx + far, d.spacing()); rx++) {
            for (int rz = Math.floorDiv(cz - far - spread, d.spacing()); rz <= Math.floorDiv(cz + far, d.spacing()); rz++) {
                Site s = site(d, rx, rz, climate);
                if (!s.built) continue;
                double dx = Math.abs(x - s.x), dz = Math.abs(z - s.z);
                double out = Math.max(Math.max(dx, dz) - HALF, Math.sqrt(dx * dx + dz * dz) - CORNER);
                if (out >= BLEND) continue;
                double t = out <= 0 ? 1 : 1 - out / BLEND, m = t * t * (3 - 2 * t);
                if (m > Math.abs(best)) best = m * s.side;
            }
        }
        return best;
    }

    private Site site(DenPlacement d, int regionX, int regionZ, CityClimate climate) {
        long key = ChunkPos.asLong(regionX, regionZ);
        Site s = sites.get(key);
        if (s == null) sites.put(key, s = survey(d, d.getPotentialStructureChunk(seed, regionX * d.spacing(), regionZ * d.spacing()), climate));
        return s;
    }

    private Site survey(DenPlacement d, ChunkPos den, CityClimate wild) {
        CityPlan plan = CityPlan.around(seed, den);
        int x = plan.x0() + (CityPlan.CELL + CityPlan.STREET) / 2, z = plan.z0() + (CityPlan.CELL + CityPlan.STREET) / 2;
        boolean built = d.farEnough(den.x, den.z);
        int sea = 0;
        for (int dx = -1; built && dx <= 1; dx++) {
            for (int dz = -1; built && dz <= 1; dz++) {
                var at = new DensityFunction.SinglePointContext(x + dx * HALF, 0, z + dz * HALF);
                boolean wet = wild.wild(CityClimate.Part.CONTINENTS, at) < COAST;
                if (wet && (++sea > 2 || dx == 0 && dz == 0) || wild.wild(CityClimate.Part.EROSION, at) < MOUNTAINS) built = false;
            }
        }
        int side = wild.wild(CityClimate.Part.RIDGES, new DensityFunction.SinglePointContext(x, 0, z)) < 0 ? -1 : 1;
        return new Site(x, z, built, side);
    }

    /** Whether the land at this site takes a city. True in worlds without our terrain, which have no opinion. */
    public static boolean accepts(long seed, ChunkPos den, RandomState random) {
        DenPlacement d = dens;
        if (d == null) return true;
        CityGround ground = of(seed);
        long key = ChunkPos.asLong(Math.floorDiv(den.x, d.spacing()), Math.floorDiv(den.z, d.spacing()));
        Site s = ground.sites.get(key);
        if (s == null) { // any look at the climate there makes the survey
            random.router().continents().compute(new DensityFunction.SinglePointContext(den.getMiddleBlockX(), 0, den.getMiddleBlockZ()));
            s = ground.sites.get(key);
        }
        return s == null || s.built;
    }

    /** Whether a chunk of the main world lies in a city, for things that must stay out: ravines, cave mouths, lava lakes. */
    public static boolean covers(long seed, ChunkPos chunk) {
        CityGround ground = BY_SEED.get(seed);
        int x = chunk.getMiddleBlockX(), z = chunk.getMiddleBlockZ();
        if (ground == null) return false;
        for (Site s : ground.sites.values()) {
            if (s.built && Math.max(Math.abs(x - s.x), Math.abs(z - s.z)) < HALF + BLEND / 2) return true;
        }
        return false;
    }
}

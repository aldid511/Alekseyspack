package dev.aleksey.hordes.atlanta;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Chunk generator alekseyshordes:atlanta: vanilla's own generator with the shape of the land taken from
 * {@link AtlantaMap}. Stone, ores, caves and plants stay vanilla's; the roads are laid right after the topsoil, so
 * everything that comes later finds them in place.
 */
public final class AtlantaGenerator extends NoiseBasedChunkGenerator {
    /** The noise values that differ from vanilla's: where the caves' climate comes from, and where there is ground. */
    private record Shape(DensityFunction continents, DensityFunction erosion, DensityFunction depth, DensityFunction roughGround, DensityFunction ground) {
        static final Codec<Shape> CODEC = RecordCodecBuilder.create(i -> i.group(
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("continents").forGetter(Shape::continents),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("erosion").forGetter(Shape::erosion),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("depth").forGetter(Shape::depth),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("rough_ground").forGetter(Shape::roughGround),
                DensityFunction.HOLDER_HELPER_CODEC.fieldOf("ground").forGetter(Shape::ground)
        ).apply(i, Shape::new));

        NoiseRouter in(NoiseRouter v) {
            return new NoiseRouter(v.barrierNoise(), v.fluidLevelFloodednessNoise(), v.fluidLevelSpreadNoise(), v.lavaNoise(), v.temperature(), v.vegetation(),
                    continents, erosion, depth, DensityFunctions.zero(), roughGround, ground, v.veinToggle(), v.veinRidged(), v.veinGap());
        }
    }

    static final MapCodec<AtlantaGenerator> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource),
            NoiseGeneratorSettings.CODEC.fieldOf("settings").forGetter(g -> g.vanilla),
            Shape.CODEC.fieldOf("shape").forGetter(g -> g.shape)
    ).apply(i, AtlantaGenerator::new));

    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> GENERATORS = DeferredRegister.create(Registries.CHUNK_GENERATOR, AlekseysHordes.MODID);
    private static final DeferredRegister<MapCodec<? extends BiomeSource>> BIOMES = DeferredRegister.create(Registries.BIOME_SOURCE, AlekseysHordes.MODID);
    private static final DeferredRegister<MapCodec<? extends DensityFunction>> FUNCTIONS = DeferredRegister.create(Registries.DENSITY_FUNCTION_TYPE, AlekseysHordes.MODID);

    static {
        GENERATORS.register("atlanta", () -> CODEC);
        BIOMES.register("atlanta", () -> AtlantaBiomes.CODEC);
        FUNCTIONS.register("atlanta_land", () -> AtlantaLand.CODEC);
    }

    public static void register(IEventBus modBus) {
        GENERATORS.register(modBus);
        BIOMES.register(modBus);
        FUNCTIONS.register(modBus);
        RoadBlocks.register(modBus);
        PlacedStructure.register(modBus);
    }

    private final Holder<NoiseGeneratorSettings> vanilla;
    private final Shape shape;
    private volatile Holder<NoiseGeneratorSettings> ours;
    /** Our building templates by name, read once per world. */
    private volatile Map<String, StructurePoolElement> elements;

    private AtlantaGenerator(BiomeSource biomes, Holder<NoiseGeneratorSettings> vanilla, Shape shape) {
        super(biomes, vanilla);
        this.vanilla = vanilla;
        this.shape = shape;
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() { return CODEC; }

    /** The world's noise is made from this: vanilla's settings with our land in them. */
    @Override
    public Holder<NoiseGeneratorSettings> generatorSettings() {
        if (vanilla == null || !vanilla.isBound()) return vanilla;
        Holder<NoiseGeneratorSettings> s = ours;
        if (s == null) {
            NoiseGeneratorSettings v = vanilla.value();
            ours = s = Holder.direct(new NoiseGeneratorSettings(v.noiseSettings(), v.defaultBlock(), v.defaultFluid(), shape.in(v.noiseRouter()), v.surfaceRule(), v.spawnTarget(),
                    v.seaLevel(), v.disableMobGeneration(), v.isAquifersEnabled(), v.oreVeinsEnabled(), v.useLegacyRandomSource()));
        }
        return s;
    }

    /** Vanilla's structures stay underground; everything on the surface is placed by the map. */
    @Override
    public ChunkGeneratorStructureState createState(HolderLookup<StructureSet> sets, RandomState random, long seed) {
        return ChunkGeneratorStructureState.createForFlat(random, seed, biomeSource, sets.listElements().filter(AtlantaGenerator::belongs).map(h -> h));
    }

    private static boolean belongs(Holder.Reference<StructureSet> set) {
        var id = set.key().location();
        return id.getNamespace().equals("minecraft") && switch (id.getPath()) {
            case "mineshafts", "strongholds", "trial_chambers", "ancient_cities" -> true;
            default -> false;
        };
    }

    /** Vanilla's structures by chance, then the buildings the map has in this chunk. */
    @Override
    public void createStructures(RegistryAccess registries, ChunkGeneratorStructureState state, StructureManager structures, ChunkAccess chunk, StructureTemplateManager templates) {
        super.createStructures(registries, state, structures, chunk, templates);
        Map<String, StructurePoolElement> e = elements;
        if (e == null) elements = e = AtlantaPlaces.elements(registries);
        AtlantaPlaces.get().start(e, registries, state.getLevelSeed(), structures, chunk, templates);
    }

    @Nullable
    @Override
    public Pair<BlockPos, Holder<Structure>> findNearestMapStructure(ServerLevel level, HolderSet<Structure> wanted, BlockPos from, int radius, boolean skipKnown) {
        Pair<BlockPos, Holder<Structure>> best = null;
        for (Holder<Structure> s : wanted) {
            BlockPos at = s.unwrapKey().map(k -> AtlantaPlaces.get().nearest(k.location(), from)).orElse(null);
            if (at != null && (best == null || at.distSqr(from.atY(0)) < best.getFirst().distSqr(from.atY(0)))) best = Pair.of(at, s);
        }
        return best != null ? best : super.findNearestMapStructure(level, wanted, from, radius, skipKnown);
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        int free = AtlantaMap.get().free(x, z);
        return type == Heightmap.Types.OCEAN_FLOOR || type == Heightmap.Types.OCEAN_FLOOR_WG ? free : Math.max(free, AtlantaMap.WATER);
    }

    @Override
    public void buildSurface(WorldGenRegion level, StructureManager structures, RandomState random, ChunkAccess chunk) {
        super.buildSurface(level, structures, random, chunk);
        FieldPainter.paint(chunk);
        StreetPainter.paint(chunk);
        RoadPainter.paint(chunk);
    }

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structures) {
        super.applyBiomeDecoration(level, chunk, structures);
        Wrecks.place(level, chunk, structures, this);
        StreetProps.place(level, chunk, structures, this);
        Woods.grow(level, chunk, this);
    }

    /** Ravines and cave mouths only open up in the woods, away from roads, water and places. */
    @Override
    public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomes, StructureManager structures, ChunkAccess chunk, GenerationStep.Carving step) {
        if (carved(chunk.getPos())) super.applyCarvers(level, seed, random, biomes, structures, chunk, step);
    }

    private static boolean carved(ChunkPos pos) {
        AtlantaMap map = AtlantaMap.get();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = pos.getMiddleBlockX() + dx * 16, z = pos.getMiddleBlockZ() + dz * 16;
                AtlantaMap.Cover c = map.cover(x, z);
                if (c != AtlantaMap.Cover.OAK && c != AtlantaMap.Cover.PINE || map.keepClear(x, z, 30)) return false;
            }
        }
        return true;
    }

    /** Whether a plant, a tree or a lake that wants to stand here has to stay away. Things deep in the ground may stay. */
    public static boolean keepsOut(BlockPos pos, Feature<?> feature) {
        AtlantaMap map = AtlantaMap.get();
        return pos.getY() > map.free(pos.getX(), pos.getZ()) - 8 && (feature == Feature.LAKE || map.keepClear(pos.getX(), pos.getZ(), 6) || AtlantaPlaces.get().street(pos.getX(), pos.getZ())); // no lava lakes on the surface at all
    }
}

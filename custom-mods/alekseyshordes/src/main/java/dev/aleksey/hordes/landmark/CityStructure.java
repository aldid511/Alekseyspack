package dev.aleksey.hordes.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.pools.EmptyPoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * One district of a city: 3 x 3 blocks on a street grid. What stands on a block depends on how far it is from the den
 * tower in the middle ("zones"). Blocks in water or on steep land stay empty, so a city thins out where the land ends.
 */
public class CityStructure extends Structure {
    /**
     * @param until      this zone ends that many blocks from the middle
     * @param rows       buildings that stand side by side, front to the street, on the north and the south side
     * @param blocks     things that fill a whole block, used with block_chance
     * @param yard       paving under and between the buildings
     */
    record Zone(double until, Holder<StructureTemplatePool> rows, Optional<Holder<StructureTemplatePool>> blocks, float blockChance,
                Optional<Holder<StructureTemplatePool>> yard) {
        static final Codec<Zone> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.fieldOf("until").forGetter(Zone::until),
                StructureTemplatePool.CODEC.fieldOf("rows").forGetter(Zone::rows),
                StructureTemplatePool.CODEC.optionalFieldOf("blocks").forGetter(Zone::blocks),
                Codec.floatRange(0, 1).optionalFieldOf("block_chance", 0F).forGetter(Zone::blockChance),
                StructureTemplatePool.CODEC.optionalFieldOf("yard").forGetter(Zone::yard)
        ).apply(i, Zone::new));
    }

    record Streets(Holder<StructureTemplatePool> road, Holder<StructureTemplatePool> crossing, Holder<StructureTemplatePool> props,
                   Holder<StructureTemplatePool> bigProps, Holder<StructureTemplatePool> lamps, Holder<StructureTemplatePool> signals) {
        static final Codec<Streets> CODEC = RecordCodecBuilder.create(i -> i.group(
                StructureTemplatePool.CODEC.fieldOf("road").forGetter(Streets::road),
                StructureTemplatePool.CODEC.fieldOf("crossing").forGetter(Streets::crossing),
                StructureTemplatePool.CODEC.fieldOf("props").forGetter(Streets::props),
                StructureTemplatePool.CODEC.fieldOf("big_props").forGetter(Streets::bigProps),
                StructureTemplatePool.CODEC.fieldOf("lamps").forGetter(Streets::lamps),
                StructureTemplatePool.CODEC.fieldOf("signals").forGetter(Streets::signals)
        ).apply(i, Streets::new));
    }

    public static final MapCodec<CityStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Zone.CODEC.listOf(1, 8).fieldOf("zones").forGetter(s -> s.zones),
            Streets.CODEC.fieldOf("streets").forGetter(s -> s.streets)
    ).apply(i, CityStructure::new));

    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, AlekseysHordes.MODID);
    private static final DeferredHolder<StructureType<?>, StructureType<CityStructure>> TYPE =
            TYPES.register("city", CityStructure::structureType);

    private static StructureType<CityStructure> structureType() { return () -> CODEC; }

    public static void register(IEventBus modBus) { TYPES.register(modBus); }

    static final ResourceKey<StructureSet> CITIES = ResourceKey.create(Registries.STRUCTURE_SET, AlekseysHordes.id("cities"));
    private static final TagKey<Biome> HAS_DEN = TagKey.create(Registries.BIOME, AlekseysHordes.id("has_den"));
    /** The land may differ this much between the corners of a block, and between the front and the back of a building. */
    private static final int MAX_BLOCK_SLOPE = 18, MAX_LOT_SLOPE = 9;

    /** Set while /hordecity places its city: the first free height of the ground it has levelled there. */
    @Nullable public static volatile Integer preparedGround;

    private final List<Zone> zones;
    private final Streets streets;

    protected CityStructure(StructureSettings settings, List<Zone> zones, Streets streets) {
        super(settings);
        this.zones = zones;
        this.streets = streets;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        boolean forced = LandmarkStructure.forced(ctx);
        CityPlan plan;
        boolean tower = false;
        if (forced) { // by command: the middle district, around the spot
            int x = ctx.chunkPos().getMiddleBlockX(), z = ctx.chunkPos().getMiddleBlockZ();
            plan = CityPlan.at(ctx.chunkPos(), x - CityPlan.CELL / 2, z - CityPlan.CELL / 2, x, z);
        } else {
            StructureSet set = ctx.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(CITIES);
            if (set == null || !(set.placement() instanceof CityPlacement p)) return Optional.empty();
            plan = CityPlan.find(p.dens(), ctx.seed(), ctx.chunkPos().x, ctx.chunkPos().z);
            if (plan == null) return Optional.empty();
            tower = p.dens().hasTower(ctx.seed(), plan.den());
            if (tower && !towerStands(ctx, plan)) return Optional.empty();
        }
        int x = plan.x0() + plan.districtX() * 3 * CityPlan.CELL + CityPlan.CELL / 2, z = plan.z0() + plan.districtZ() * 3 * CityPlan.CELL + CityPlan.CELL / 2;
        Integer level = forced ? preparedGround : null;
        BlockPos middle = new BlockPos(x, level != null ? level : LandmarkStructure.height(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG), z);
        boolean den = tower;
        return Optional.of(new GenerationStub(middle, pieces -> new District(ctx, plan, forced, den, level, pieces).build()));
    }

    /** The den is only built in its own biomes, tested at the middle of its box. */
    private static boolean towerStands(GenerationContext ctx, CityPlan plan) {
        int y = LandmarkStructure.height(ctx, plan.denMidX(), plan.denMidZ(), Heightmap.Types.WORLD_SURFACE_WG) - 1;
        return ctx.biomeSource().getNoiseBiome(plan.denMidX() >> 2, y >> 2, plan.denMidZ() >> 2, ctx.randomState().sampler()).is(HAS_DEN);
    }

    @Override
    public StructureType<?> type() { return TYPE.get(); }

    private final class District {
        private final GenerationContext ctx;
        private final CityPlan plan;
        private final boolean forced;
        /** Whether the middle block belongs to a den tower. */
        private final boolean tower;
        @Nullable private final Integer level;
        private final StructurePiecesBuilder out;
        private final Map<Long, Integer> heights = new HashMap<>();
        /** Buildings go on top of the yards and streets. */
        private final List<PoolElementStructurePiece> upper = new ArrayList<>();

        District(GenerationContext ctx, CityPlan plan, boolean forced, boolean tower, @Nullable Integer level, StructurePiecesBuilder out) {
            this.ctx = ctx;
            this.plan = plan;
            this.forced = forced;
            this.tower = tower;
            this.level = level;
            this.out = out;
        }

        void build() {
            int i0 = plan.districtX() * 3, j0 = plan.districtZ() * 3;
            // the outermost streets have no block of their own: the last district draws them, or the only one
            int iEnd = i0 + 1 + (forced || plan.districtX() == 1 ? 1 : 0), jEnd = j0 + 1 + (forced || plan.districtZ() == 1 ? 1 : 0);
            for (int i = i0 - 1; i <= iEnd; i++) {
                for (int j = j0 - 1; j <= jEnd; j++) {
                    RandomSource random = RandomSource.create(ctx.seed() ^ (plan.x0() + i * 341873128712L + (plan.z0() + j) * 132897987541L));
                    streets(i, j, random);
                    if (i <= i0 + 1 && j <= j0 + 1 && inCity(i, j)) block(i, j, random);
                }
            }
            upper.forEach(out::addPiece);
        }

        private double distance(int i, int j) {
            long h = (i * 73856093L) ^ (j * 19349663L) ^ plan.x0() * 83492791L;
            return Math.sqrt(i * i + j * j) + Math.floorMod(h >> 3, 100L) / 100.0 * 0.7;
        }

        private boolean inCity(int i, int j) {
            if (forced) return Math.abs(i) <= 1 && Math.abs(j) <= 1;
            if (Math.abs(i) > 4 || Math.abs(j) > 4) return false;
            if (i == 0 && j == 0) return true;
            if (distance(i, j) >= zones.getLast().until()) return false;
            int x = plan.x0() + i * CityPlan.CELL, z = plan.z0() + j * CityPlan.CELL, low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            if (water(x + CityPlan.CELL / 2, z + CityPlan.CELL / 2)) return false;
            for (int a = 0; a <= 1; a++) {
                for (int b = 0; b <= 1; b++) {
                    int y = free(x + a * CityPlan.CELL, z + b * CityPlan.CELL);
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                }
            }
            return high - low <= MAX_BLOCK_SLOPE;
        }

        /** The crossing at the north-west corner of a block and the streets along its north and west side. */
        private void streets(int i, int j, RandomSource random) {
            boolean here = inCity(i, j), north = inCity(i, j - 1), west = inCity(i - 1, j);
            int x = plan.x0() + i * CityPlan.CELL, z = plan.z0() + j * CityPlan.CELL;
            if (here || north || west || inCity(i - 1, j - 1)) {
                ground(streets.crossing().value().getRandomTemplate(random), Rotation.getRandom(random), x, z);
                standing(streets.signals(), Rotation.NONE, x + 1, z + 1, false, random);
                standing(streets.signals(), Rotation.CLOCKWISE_180, x + 9, z + 9, true, random);
            }
            if (here || west) street(x, z + CityPlan.STREET, false, random);
            if (here || north) street(x + CityPlan.STREET, z, true, random);
        }

        private void street(int x, int z, boolean eastWest, RandomSource random) {
            ground(streets.road().value().getRandomTemplate(random), eastWest ? Rotation.CLOCKWISE_90 : Rotation.NONE, x, z);
            for (int k = 0; k < 4; k++) { // lamps left and right in turn, their arms over the road
                int along = 6 + 13 * k;
                boolean far = k % 2 == 1;
                int across = far ? CityPlan.STREET - 2 : 1;
                Rotation turn = eastWest ? (far ? Rotation.COUNTERCLOCKWISE_90 : Rotation.CLOCKWISE_90) : (far ? Rotation.CLOCKWISE_180 : Rotation.NONE);
                standing(streets.lamps(), turn, eastWest ? x + along : x + across, eastWest ? z + across : z + along, far, random);
            }
            for (int k = 0; k < 3; k++) {
                StructurePoolElement e = (k == 1 ? streets.bigProps() : streets.props()).value().getRandomTemplate(random);
                if (e == EmptyPoolElement.INSTANCE) continue;
                Rotation turn = Rotation.getRandom(random);
                BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, turn);
                int w = size.getXSpan(), d = size.getZSpan(), wide = eastWest ? d : w;
                if (wide > CityPlan.STREET) { // too long to lie across the street
                    turn = turn.getRotated(Rotation.CLOCKWISE_90);
                    wide = eastWest ? w : d;
                    int t = w;
                    w = d;
                    d = t;
                }
                int along = 9 + 17 * k + random.nextInt(4), across = CityPlan.STREET / 2 + (wide <= 5 ? (random.nextBoolean() ? 2 : -2) : 0);
                int midX = eastWest ? x + along : x + across, midZ = eastWest ? z + across : z + along;
                put(e, turn, midX - w / 2, midZ - d / 2, free(midX, midZ), upper);
            }
        }

        /** A lamp or signal: its post is the end of the template, at x, z. far = the template reaches back from there. */
        private void standing(Holder<StructureTemplatePool> pool, Rotation turn, int x, int z, boolean far, RandomSource random) {
            StructurePoolElement e = pool.value().getRandomTemplate(random);
            if (e == EmptyPoolElement.INSTANCE) return;
            BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, turn);
            put(e, turn, far ? x - size.getXSpan() + 1 : x, far ? z - size.getZSpan() + 1 : z, free(x, z), upper);
        }

        private void ground(StructurePoolElement e, Rotation turn, int minX, int minZ) {
            if (e == EmptyPoolElement.INSTANCE) return;
            BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, turn);
            out.addPiece(piece(e, turn, minX, minZ, free(minX + size.getXSpan() / 2, minZ + size.getZSpan() / 2)));
        }

        private void put(StructurePoolElement e, Rotation turn, int minX, int minZ, int free, List<PoolElementStructurePiece> to) {
            to.add(piece(e, turn, minX, minZ, free));
        }

        private PoolElementStructurePiece piece(StructurePoolElement e, Rotation turn, int minX, int minZ, int free) {
            BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, turn);
            BlockPos pos = new BlockPos(minX - size.minX(), free - e.getGroundLevelDelta(), minZ - size.minZ());
            return new PoolElementStructurePiece(ctx.structureTemplateManager(), e, pos, e.getGroundLevelDelta(), turn,
                    e.getBoundingBox(ctx.structureTemplateManager(), pos, turn), LiquidSettings.APPLY_WATERLOGGING);
        }

        private void block(int i, int j, RandomSource random) {
            boolean middle = i == 0 && j == 0;
            if (middle && tower) return;
            int x = plan.x0() + i * CityPlan.CELL + CityPlan.STREET, z = plan.z0() + j * CityPlan.CELL + CityPlan.STREET;
            Zone zone = zones.getLast();
            double far = distance(i, j);
            for (Zone o : zones) {
                if (far < o.until()) {
                    zone = o;
                    break;
                }
            }
            zone.yard().ifPresent(y -> ground(y.value().getRandomTemplate(random), Rotation.getRandom(random), x, z));
            if (zone.blocks().isPresent() && (middle || random.nextFloat() < zone.blockChance())) {
                StructurePoolElement e = zone.blocks().get().value().getRandomTemplate(random);
                BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, Rotation.NONE);
                int w = size.getXSpan(), d = size.getZSpan();
                if (w <= CityPlan.LOT && d <= CityPlan.LOT) {
                    int minX = x + (CityPlan.LOT - w) / 2, minZ = z + CityPlan.LOT - d; // its front on the south street
                    put(e, Rotation.NONE, minX, minZ, free(minX + w / 2, z + CityPlan.LOT - 1), upper);
                    return;
                }
            }
            Set<StructurePoolElement> used = new HashSet<>();
            int deep = row(zone, x, z, true, 34, used, random);
            row(zone, x, z, false, CityPlan.LOT - deep, used, random);
        }

        /** Fills one side of a block with buildings. Returns the depth of the deepest. */
        private int row(Zone zone, int x, int z, boolean north, int maxDepth, Set<StructurePoolElement> used, RandomSource random) {
            List<StructurePoolElement> picked = new ArrayList<>();
            List<BoundingBox> sizes = new ArrayList<>();
            int left = CityPlan.LOT, deep = 0;
            for (int tries = 0; tries < 14 && left >= CityPlan.STREET; tries++) {
                StructurePoolElement e = zone.rows().value().getRandomTemplate(random);
                if (e == EmptyPoolElement.INSTANCE || used.contains(e)) continue;
                BoundingBox size = e.getBoundingBox(ctx.structureTemplateManager(), BlockPos.ZERO, Rotation.NONE);
                if (size.getXSpan() > left || size.getZSpan() > maxDepth) continue;
                used.add(e);
                picked.add(e);
                sizes.add(size);
                left -= size.getXSpan();
                deep = Math.max(deep, size.getZSpan());
            }
            int gap = left / (picked.size() + 1), at = x + gap;
            for (int k = 0; k < picked.size(); k++) {
                int w = sizes.get(k).getXSpan(), d = sizes.get(k).getZSpan();
                int minZ = north ? z : z + CityPlan.LOT - d, front = north ? minZ : minZ + d - 1, back = north ? minZ + d - 1 : minZ, midX = at + w / 2;
                if (!water(midX, front) && !water(midX, back) && Math.abs(free(midX, front) - free(midX, back)) <= MAX_LOT_SLOPE) {
                    put(picked.get(k), north ? Rotation.CLOCKWISE_180 : Rotation.NONE, at, minZ, free(midX, front), upper);
                }
                at += w + gap;
            }
            return deep;
        }

        private int free(int x, int z) {
            if (level != null) return level;
            return heights.computeIfAbsent(BlockPos.asLong(x, 0, z), k -> LandmarkStructure.height(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG));
        }

        private boolean water(int x, int z) {
            if (level != null) return false;
            return heights.computeIfAbsent(BlockPos.asLong(x, 1, z), k -> LandmarkStructure.height(ctx, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) != free(x, z);
        }
    }
}

package dev.aleksey.hordes.landmark;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One template, or a town grown from its streets, on the surface, but only where the land is dry and flat enough for the whole footprint. */
public class LandmarkStructure extends Structure {
    public static final MapCodec<LandmarkStructure> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.pool),
            Codec.intRange(4, 96).fieldOf("radius").forGetter(s -> s.radius),
            Codec.intRange(0, 64).fieldOf("max_slope").forGetter(s -> s.maxSlope),
            Codec.intRange(1, 20).optionalFieldOf("size", 1).forGetter(s -> s.size),
            Codec.intRange(1, 116).optionalFieldOf("reach", 80).forGetter(s -> s.reach)
    ).apply(i, LandmarkStructure::new));

    private static final DeferredRegister<StructureType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, AlekseysHordes.MODID);
    private static final DeferredHolder<StructureType<?>, StructureType<LandmarkStructure>> TYPE =
            TYPES.register("landmark", LandmarkStructure::structureType);

    private static StructureType<LandmarkStructure> structureType() { return () -> CODEC; }

    public static void register(IEventBus modBus) { TYPES.register(modBus); }

    private final Holder<StructureTemplatePool> pool;
    /** Half the footprint: heights are compared this far from the middle. */
    private final int radius;
    private final int maxSlope;
    /** How many pieces deep the jigsaw goes. */
    private final int size;
    /** No piece sticks out further than this from the middle. */
    private final int reach;

    protected LandmarkStructure(StructureSettings settings, Holder<StructureTemplatePool> pool, int radius, int maxSlope, int size, int reach) {
        super(settings);
        this.pool = pool;
        this.radius = radius;
        this.maxSlope = maxSlope;
        this.size = size;
        this.reach = reach;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        BlockPos start = new BlockPos(ctx.chunkPos().getMinBlockX(), 0, ctx.chunkPos().getMinBlockZ());
        return JigsawPlacement.addPieces(ctx, pool, Optional.empty(), size, start, false, Optional.of(Heightmap.Types.WORLD_SURFACE_WG), reach,
                        PoolAliasLookup.EMPTY, DimensionPadding.ZERO, LiquidSettings.APPLY_WATERLOGGING)
                .filter(stub -> forced(ctx) || goodGround(ctx, stub.position()));
    }

    /** /place accepts every biome, even the void: then the player chose the spot and the ground does not matter. */
    private static boolean forced(GenerationContext ctx) {
        return ctx.validBiome().test(ctx.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.THE_VOID));
    }

    private boolean goodGround(GenerationContext ctx, BlockPos middle) {
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int x = middle.getX() + dx * radius, z = middle.getZ() + dz * radius;
                int top = height(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG);
                if (top != height(ctx, x, z, Heightmap.Types.OCEAN_FLOOR_WG)) return false; // water
                low = Math.min(low, top);
                high = Math.max(high, top);
                if (high - low > maxSlope) return false;
            }
        }
        return true;
    }

    private static int height(GenerationContext ctx, int x, int z, Heightmap.Types type) {
        return ctx.chunkGenerator().getFirstFreeHeight(x, z, type, ctx.heightAccessor(), ctx.randomState());
    }

    @Override
    public StructureType<?> type() { return TYPE.get(); }
}

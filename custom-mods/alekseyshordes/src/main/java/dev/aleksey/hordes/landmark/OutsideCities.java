package dev.aleksey.hordes.landmark;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.AlekseysHordes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Placement modifier alekseyshordes:outside_cities: keeps a feature, such as lava lakes, off the streets. */
public final class OutsideCities extends PlacementFilter {
    private static final OutsideCities INSTANCE = new OutsideCities();
    public static final MapCodec<OutsideCities> CODEC = MapCodec.unit(INSTANCE);

    private static final DeferredRegister<PlacementModifierType<?>> TYPES =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, AlekseysHordes.MODID);
    private static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<OutsideCities>> TYPE =
            TYPES.register("outside_cities", OutsideCities::modifierType);

    private static PlacementModifierType<OutsideCities> modifierType() { return () -> CODEC; }

    static void register(IEventBus modBus) { TYPES.register(modBus); }

    private OutsideCities() {}

    @Override
    protected boolean shouldPlace(PlacementContext ctx, RandomSource random, BlockPos pos) {
        return !CityGround.covers(ctx.getLevel().getSeed(), new ChunkPos(pos));
    }

    @Override
    public PlacementModifierType<?> type() { return TYPE.get(); }
}

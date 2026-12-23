package dev.aleksey.hordes.landmark;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElementType;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A template with a basement: {@code ground} is the number of layers up to and including the surface layer, where
 * vanilla always assumes 1. Both the height of the building and the terrain smoothing around it follow this value.
 */
public class GroundedPoolElement extends SinglePoolElement {
    public static final MapCodec<GroundedPoolElement> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            templateCodec(), processorsCodec(), projectionCodec(), overrideLiquidSettingsCodec(),
            Codec.intRange(1, 64).fieldOf("ground").forGetter(e -> e.ground)
    ).apply(i, GroundedPoolElement::new));

    private static final DeferredRegister<StructurePoolElementType<?>> TYPES =
            DeferredRegister.create(Registries.STRUCTURE_POOL_ELEMENT, AlekseysHordes.MODID);
    private static final DeferredHolder<StructurePoolElementType<?>, StructurePoolElementType<GroundedPoolElement>> TYPE =
            TYPES.register("grounded", GroundedPoolElement::elementType);

    private static StructurePoolElementType<GroundedPoolElement> elementType() { return () -> CODEC; }

    public static void register(IEventBus modBus) { TYPES.register(modBus); }

    private final int ground;

    protected GroundedPoolElement(Either<ResourceLocation, StructureTemplate> template, Holder<StructureProcessorList> processors,
                                  StructureTemplatePool.Projection projection, Optional<LiquidSettings> liquids, int ground) {
        super(template, processors, projection, liquids);
        this.ground = ground;
    }

    @Override
    public int getGroundLevelDelta() { return ground; }

    @Override
    public StructurePoolElementType<?> getType() { return TYPE.get(); }
}

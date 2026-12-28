package dev.aleksey.hordes.atlanta;

import com.mojang.serialization.MapCodec;
import dev.aleksey.hordes.AlekseysHordes;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The ordinary buildings of one zone of the Atlanta map. Only {@link AtlantaPlaces} starts it, never chance. */
public final class PlacedStructure extends Structure {
    private static final MapCodec<PlacedStructure> CODEC = simpleCodec(PlacedStructure::new);
    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, AlekseysHordes.MODID);
    private static final DeferredHolder<StructureType<?>, StructureType<PlacedStructure>> TYPE = TYPES.register("placed", PlacedStructure::structureType);

    private static StructureType<PlacedStructure> structureType() { return () -> CODEC; }

    static void register(IEventBus modBus) { TYPES.register(modBus); }

    private PlacedStructure(StructureSettings settings) { super(settings); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) { return Optional.empty(); }

    @Override
    public StructureType<?> type() { return TYPE.get(); }
}

package dev.aleksey.hordes.loot;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.EnumMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocks and items of the loot containers, and the caches found in the wild. */
public final class LootRegistry {
    public static final Map<ContainerType, DeferredBlock<ContainerBlock>> BLOCKS = new EnumMap<>(ContainerType.class);
    public static final Map<ContainerType, DeferredItem<BlockItem>> ITEMS = new EnumMap<>(ContainerType.class);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, AlekseysHordes.MODID);
    public static final DeferredHolder<Feature<?>, CacheFeature> CACHE = FEATURES.register("cache", () -> new CacheFeature(NoneFeatureConfiguration.CODEC));

    private LootRegistry() {}

    /** Called before the shared block and item registers are handed to the mod bus. */
    public static void register(IEventBus modBus) {
        for (ContainerType t : ContainerType.values()) {
            DeferredBlock<ContainerBlock> block = ModRegistry.BLOCKS.register(t.id(), () -> t.isLong ? new LongContainerBlock(t) : new ContainerBlock(t));
            BLOCKS.put(t, block);
            ITEMS.put(t, ModRegistry.ITEMS.registerSimpleBlockItem(t.id(), block));
        }
        FEATURES.register(modBus);
    }

    /** Every block that uses the shared block entity. */
    public static Block[] all() {
        return Stream.concat(Stream.of(ModRegistry.SUPPLY_CRATE.get()), BLOCKS.values().stream().map(DeferredBlock::get)).toArray(Block[]::new);
    }
}

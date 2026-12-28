package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the roads need and vanilla does not have: a slab as dark as the asphalt, so slopes rise half a block at a time. */
public final class RoadBlocks {
    private RoadBlocks() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysHordes.MODID);
    public static final DeferredBlock<SlabBlock> ASPHALT_SLAB = BLOCKS.register("asphalt_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GRAY_CONCRETE)));

    static {
        ModRegistry.ITEMS.registerSimpleBlockItem("asphalt_slab", ASPHALT_SLAB);
    }

    static void register(IEventBus modBus) { BLOCKS.register(modBus); }
}

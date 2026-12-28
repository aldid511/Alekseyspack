package dev.aleksey.hordes.atlanta;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the roads need and vanilla does not have: slabs that look like the asphalt and its lines, so slopes rise half a block at a time. */
public final class RoadBlocks {
    private RoadBlocks() {}

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysHordes.MODID);
    public static final DeferredBlock<SlabBlock> ASPHALT_SLAB = slab("asphalt_slab", Blocks.GRAY_CONCRETE), PATCH_SLAB = slab("asphalt_patch_slab", Blocks.CYAN_TERRACOTTA),
            WHITE_SLAB = slab("asphalt_white_slab", Blocks.WHITE_CONCRETE), YELLOW_SLAB = slab("asphalt_yellow_slab", Blocks.YELLOW_TERRACOTTA);

    private static DeferredBlock<SlabBlock> slab(String name, Block like) {
        DeferredBlock<SlabBlock> block = BLOCKS.register(name, () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(like)));
        ModRegistry.ITEMS.registerSimpleBlockItem(name, block);
        return block;
    }

    static void register(IEventBus modBus) { BLOCKS.register(modBus); }
}

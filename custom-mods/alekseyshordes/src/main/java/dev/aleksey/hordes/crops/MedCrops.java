package dev.aleksey.hordes.crops;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.List;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Medicine crops: cotton, yarrow, aloe, garlic, medicinal poppy, tobacco. Plain wheat-like crops (8 ages, bonemeal and
 * farmland work); seeds drop rarely from grass. Produce feeds hand-craft recipes for Triage meds and cigarettes
 * (assets and recipes come from scripts/gen-med-crops.py).
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class MedCrops {
    public static final List<String> IDS = List.of("cotton", "yarrow", "aloe", "garlic", "medicinal_poppy", "tobacco");
    /**
     * Bred strains: only the produce is an item here. They grow on AgriCraft crop sticks and are only got by
     * cross-breeding (data/alekseyshordes/agricraft, written by scripts/gen-med-crops.py).
     */
    public static final List<String> STRAIN_IDS = List.of("long_staple_cotton", "surgical_cotton", "healing_yarrow",
            "regenerative_aloe", "black_garlic", "antiseptic_garlic", "opiate_poppy", "cured_tobacco");
    private static final List<DeferredItem<Item>> STRAINS = new java.util.ArrayList<>();
    private static final List<DeferredItem<Item>> SEEDS = new java.util.ArrayList<>();
    private static final List<DeferredBlock<Block>> CROPS = new java.util.ArrayList<>();
    /** Chance (percent) that breaking tall grass or grass drops a seed. */
    private static final int SEED_CHANCE = 6;

    private MedCrops() {}

    /** Called from ModRegistry before the registries are attached to the mod bus. */
    public static void init() {
        for (String id : IDS) {
            DeferredItem<Item> produce = ModRegistry.ITEMS.registerSimpleItem(id, new Item.Properties());
            DeferredBlock<Block>[] holder = new DeferredBlock[1];
            DeferredItem<Item> seeds = ModRegistry.ITEMS.register(id + "_seeds",
                    () -> new ItemNameBlockItem(holder[0].get(), new Item.Properties()));
            holder[0] = ModRegistry.BLOCKS.register(id + "_crop",
                    () -> new MedCrop(BlockBehaviour.Properties.ofFullCopy(Blocks.WHEAT), seeds));
            SEEDS.add(seeds);
            CROPS.add(holder[0]);
        }
        for (String id : STRAIN_IDS) STRAINS.add(ModRegistry.ITEMS.registerSimpleItem(id, new Item.Properties()));
        GardenCrop.init(STRAIN_IDS);
    }

    /** The six wild crops. */
    static List<Block> crops() { return CROPS.stream().<Block>map(DeferredBlock::get).toList(); }

    public static List<DeferredItem<Item>> seeds() { return SEEDS; }

    public static List<DeferredItem<Item>> strains() { return STRAINS; }

    /** A wheat-like crop whose seed item is its own. */
    public static final class MedCrop extends CropBlock {
        private final DeferredItem<Item> seeds;

        MedCrop(Properties props, DeferredItem<Item> seeds) {
            super(props);
            this.seeds = seeds;
        }

        @Override
        protected ItemLike getBaseSeedId() { return seeds.get(); }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level) || event.getPlayer().isCreative()) return;
        BlockState s = event.getState();
        if (!(s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS))) return;
        if (level.getRandom().nextInt(100) >= SEED_CHANCE) return;
        Item seed = SEEDS.get(level.getRandom().nextInt(SEEDS.size())).get();
        level.addFreshEntity(new ItemEntity(level, event.getPos().getX() + 0.5, event.getPos().getY() + 0.3,
                event.getPos().getZ() + 0.5, new ItemStack(seed)));
    }
}

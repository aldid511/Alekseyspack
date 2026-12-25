package dev.aleksey.hordes.crops;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.List;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Medicine crops: cotton, yarrow, aloe, garlic, medicinal poppy, tobacco, sage. Plain wheat-like crops (8 ages, bonemeal and
 * farmland work); seeds are found in structure farm beds ({@link GardenCrop}). Produce feeds hand-craft recipes for the Survival mod's medicines
 * (assets and recipes come from scripts/gen-med-crops.py).
 */
public final class MedCrops {
    public static final List<String> IDS = List.of("cotton", "yarrow", "aloe", "garlic", "medicinal_poppy", "tobacco", "sage");
    /**
     * Bred strains: only the produce is an item here. They grow on AgriCraft crop sticks and are only got by
     * cross-breeding (data/alekseyshordes/agricraft, written by scripts/gen-med-crops.py).
     */
    public static final List<String> STRAIN_IDS = List.of("long_staple_cotton", "surgical_cotton", "healing_yarrow",
            "regenerative_aloe", "wolfsbane", "valerian", "opiate_poppy", "cured_tobacco");
    private static final List<DeferredItem<Item>> STRAINS = new java.util.ArrayList<>();
    private static final List<DeferredItem<Item>> SEEDS = new java.util.ArrayList<>();
    private static final List<DeferredBlock<Block>> CROPS = new java.util.ArrayList<>();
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
        for (String id : STRAIN_IDS) STRAINS.add(ModRegistry.ITEMS.registerSimpleItem(id, id.equals("wolfsbane") ? poisonous() : new Item.Properties()));
        // the garlic strains made way for sage, wolfsbane and valerian
        for (String gone : List.of("black_garlic", "antiseptic_garlic")) {
            ModRegistry.ITEMS.addAlias(AlekseysHordes.id(gone), AlekseysHordes.id("garlic"));
            ModRegistry.BLOCKS.addAlias(AlekseysHordes.id(gone + "_crop"), AlekseysHordes.id("wolfsbane_crop"));
        }
        GardenCrop.init(STRAIN_IDS);
    }

    /** Raw, it makes you ill; as medicine it does not. */
    private static Item.Properties poisonous() {
        return new Item.Properties().food(new FoodProperties.Builder().nutrition(1).alwaysEdible()
                .effect(() -> new MobEffectInstance(MobEffects.POISON, 300, 1), 1f).build());
    }

    /** The wild crops. */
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
}

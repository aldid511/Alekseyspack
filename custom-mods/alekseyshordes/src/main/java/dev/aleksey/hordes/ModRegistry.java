package dev.aleksey.hordes;

import dev.aleksey.hordes.defense.BoundBlockItem;
import dev.aleksey.hordes.defense.DefenseBlock;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseKind;
import dev.aleksey.hordes.defense.SpawnBedBlock;
import dev.aleksey.hordes.kit.KitItem;
import dev.aleksey.hordes.kit.Kits;
import dev.aleksey.hordes.repair.RepairKitItem;
import dev.aleksey.hordes.repair.RepairTier;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysHordes.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlekseysHordes.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AlekseysHordes.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AlekseysHordes.MODID);

    /** Home Block and R1-R7, one block each. */
    public static final Map<DefenseKind, DeferredBlock<DefenseBlock>> DEFENSE_BLOCKS = new EnumMap<>(DefenseKind.class);
    public static final Map<DefenseKind, DeferredItem<?>> DEFENSE_ITEMS = new EnumMap<>(DefenseKind.class);

    static {
        for (DefenseKind kind : DefenseKind.values()) {
            DeferredBlock<DefenseBlock> block = BLOCKS.register(kind.blockId(), () -> new DefenseBlock(kind,
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(-1.0F, 3_600_000.0F) // only the horde (or the owner) can remove it
                            .sound(SoundType.NETHERITE_BLOCK)
                            .lightLevel(s -> 7)
                            .noLootTable()));
            DEFENSE_BLOCKS.put(kind, block);
            DEFENSE_ITEMS.put(kind, kind.isHome()
                    ? ITEMS.register(kind.blockId(), () -> new BoundBlockItem(block.get(), new net.minecraft.world.item.Item.Properties().stacksTo(1)))
                    : ITEMS.registerSimpleBlockItem(kind.blockId(), block));
        }
    }

    /** The spawn point a placed Home Block gives its owner. */
    public static final DeferredBlock<SpawnBedBlock> SPAWN_BED = BLOCKS.register("spawn_bed", () -> new SpawnBedBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(-1.0F, 3_600_000.0F)
                    .sound(SoundType.WOOL)
                    .noOcclusion()
                    .noLootTable()));
    public static final DeferredItem<dev.aleksey.hordes.atlanta.MapPieceItem> MAP_PIECE =
            ITEMS.register("map_piece", () -> new dev.aleksey.hordes.atlanta.MapPieceItem(new net.minecraft.world.item.Item.Properties().stacksTo(1)));
    public static final DeferredItem<BoundBlockItem> SPAWN_BED_ITEM = ITEMS.register("spawn_bed",
            () -> new BoundBlockItem(SPAWN_BED.get(), new net.minecraft.world.item.Item.Properties().stacksTo(1)));

    /** Repair kits, one per tier. */
    public static final Map<RepairTier, DeferredItem<RepairKitItem>> REPAIR_KITS = new EnumMap<>(RepairTier.class);

    static {
        for (RepairTier tier : RepairTier.values()) {
            REPAIR_KITS.put(tier, ITEMS.register(tier.itemId(),
                    () -> new RepairKitItem(tier, new net.minecraft.world.item.Item.Properties().stacksTo(1))));
        }
    }

    /** Dev combat kits, tiers 1-5 (right-click to equip armor and fill the inventory). */
    public static final java.util.List<DeferredItem<KitItem>> KITS = new java.util.ArrayList<>();

    static {
        for (int t = 1; t <= Kits.MAX_TIER; t++) {
            final int tier = t;
            KITS.add(ITEMS.register("combat_kit_t" + t,
                    () -> new KitItem(tier, new net.minecraft.world.item.Item.Properties().stacksTo(1)
                            .rarity(net.minecraft.world.item.Rarity.EPIC))));
        }
    }

    /** Late-game cure-all: heals the whole body, plus hearts and food. Works in any game mode. */
    public static final DeferredItem<dev.aleksey.hordes.kit.PanaceaItem> PANACEA =
            ITEMS.register("panacea_injector", () -> new dev.aleksey.hordes.kit.PanaceaItem(
                    new net.minecraft.world.item.Item.Properties().stacksTo(16)
                            .rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** Dev tool: right-click builds a Gravewarden den around you. */
    public static final DeferredItem<dev.aleksey.hordes.den.DenItem> DEN_STARTER =
            ITEMS.register("den_starter", () -> new dev.aleksey.hordes.den.DenItem(
                    new net.minecraft.world.item.Item.Properties().stacksTo(1)
                            .rarity(net.minecraft.world.item.Rarity.RARE)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DefenseBlockEntity>> DEFENSE_BE =
            BLOCK_ENTITIES.register("defense", () -> BlockEntityType.Builder.of(DefenseBlockEntity::new,
                    DEFENSE_BLOCKS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    /** What a turret becomes when the horde breaks it (no item: it only turns back into its turret). */
    public static final DeferredBlock<dev.aleksey.hordes.defense.TurretWreck> TURRET_WRECK = BLOCKS.register("turret_wreck",
            () -> new dev.aleksey.hordes.defense.TurretWreck(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(-1.0F, 3_600_000.0F).sound(SoundType.METAL).noCollission().noOcclusion().noLootTable()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.aleksey.hordes.defense.TurretWreck.Wreck>> TURRET_WRECK_BE =
            BLOCK_ENTITIES.register("turret_wreck", () -> BlockEntityType.Builder.of(
                    dev.aleksey.hordes.defense.TurretWreck.Wreck::new, TURRET_WRECK.get()).build(null));

    public static final DeferredBlock<dev.aleksey.hordes.loot.SupplyCrateBlock> SUPPLY_CRATE =
            BLOCKS.register("supply_crate", () -> new dev.aleksey.hordes.loot.SupplyCrateBlock(
                    dev.aleksey.hordes.loot.SupplyCrateBlock.props()));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> SUPPLY_CRATE_ITEM =
            ITEMS.registerSimpleBlockItem("supply_crate", SUPPLY_CRATE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.aleksey.hordes.loot.SupplyCrateBlockEntity>> SUPPLY_CRATE_BE =
            BLOCK_ENTITIES.register("supply_crate", () -> BlockEntityType.Builder.of(
                    dev.aleksey.hordes.loot.SupplyCrateBlockEntity::new,
                    dev.aleksey.hordes.loot.LootRegistry.all()).build(null));

    /** Holds one full loadout; right-click swaps it with yours. */
    public static final DeferredBlock<dev.aleksey.hordes.locker.LockerBlock> LOCKER = BLOCKS.register("loadout_locker",
            () -> new dev.aleksey.hordes.locker.LockerBlock(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(5.0F, 6.0F).requiresCorrectToolForDrops().sound(SoundType.METAL)
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> LOCKER_ITEM = ITEMS.registerSimpleBlockItem("loadout_locker", LOCKER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.aleksey.hordes.locker.LockerBlockEntity>> LOCKER_BE =
            BLOCK_ENTITIES.register("loadout_locker", () -> BlockEntityType.Builder.of(
                    dev.aleksey.hordes.locker.LockerBlockEntity::new, LOCKER.get()).build(null));

    public static final DeferredItem<dev.aleksey.hordes.gun.GunRepairKitItem> GUN_REPAIR_KIT =
            ITEMS.register("gun_repair_kit", () -> new dev.aleksey.hordes.gun.GunRepairKitItem(
                    new net.minecraft.world.item.Item.Properties().stacksTo(16)));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.alekseyshordes"))
                    .icon(() -> DEFENSE_ITEMS.get(DefenseKind.HOME).get().getDefaultInstance())
                    .displayItems((params, out) -> {
                        DEFENSE_ITEMS.values().forEach(i -> out.accept(i.get()));
                        out.accept(SPAWN_BED_ITEM.get());
                        REPAIR_KITS.values().forEach(i -> out.accept(i.get()));
                        out.accept(SUPPLY_CRATE_ITEM.get());
                        dev.aleksey.hordes.loot.LootRegistry.ITEMS.values().forEach(i -> out.accept(i.get()));
                        out.accept(LOCKER_ITEM.get());
                        out.accept(GUN_REPAIR_KIT.get());
                        out.accept(ModRegistry.LANDMINE_ITEM.get());
                        out.accept(ModRegistry.FRAG_GRENADE.get());
                        out.accept(ModRegistry.MINE_LIFT_ITEM.get());
                        ModRegistry.MEALS.forEach(i -> out.accept(i.get()));
                        out.accept(ModEntities.GRAVEWARDEN_SPAWN_EGG.get());
                        out.accept(ModEntities.REGULAR_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.REGULAR_RUNNER_SPAWN_EGG.get());
                        out.accept(ModEntities.REGULAR_BRUTE_SPAWN_EGG.get());
                        out.accept(ModEntities.REGULAR_SCREAMER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_RUNNER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_BRUTE_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_ARMORED_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_MINER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_SPITTER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_BLOATER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_SCREAMER_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_CAPTAIN_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_JUGGERNAUT_SPAWN_EGG.get());
                        out.accept(ModEntities.BLIGHTED_STEED_SPAWN_EGG.get());
                        out.accept(ModEntities.PARCHED_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.TATTERED_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.FROSTBITTEN_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.SODDEN_WALKER_SPAWN_EGG.get());
                        out.accept(ModEntities.GRAVEWARDEN_HEART.get());
                    })
                    .build());

    private static void acceptSpecs(CreativeModeTab.ItemDisplayParameters params, CreativeModeTab.Output out,
            java.util.List<String> specs) {
        for (String spec : specs) {
            net.minecraft.world.item.ItemStack st = Kits.parse(params.holders(), spec, 1);
            if (!st.isEmpty()) out.accept(st);
        }
    }

    /** Field hospital block, its entity, the crate shell and the medicine crate (carries "doses" in custom data). */
    public static final DeferredBlock<dev.aleksey.hordes.field.FieldHospitalBlock> FIELD_HOSPITAL = BLOCKS.register("field_hospital",
            () -> new dev.aleksey.hordes.field.FieldHospitalBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties
                    .ofFullCopy(net.minecraft.world.level.block.Blocks.IRON_BLOCK).noOcclusion()));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> FIELD_HOSPITAL_ITEM = ITEMS.registerSimpleBlockItem("field_hospital", FIELD_HOSPITAL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<dev.aleksey.hordes.field.FieldHospitalEntity>> FIELD_HOSPITAL_BE =
            BLOCK_ENTITIES.register("field_hospital", () -> BlockEntityType.Builder.of(dev.aleksey.hordes.field.FieldHospitalEntity::new, FIELD_HOSPITAL.get()).build(null));
    public static final DeferredItem<net.minecraft.world.item.Item> CRATE_SHELL = ITEMS.registerSimpleItem("crate_shell", new net.minecraft.world.item.Item.Properties());
    public static final DeferredItem<net.minecraft.world.item.Item> ALLOY_CRATE_SHELL = ITEMS.registerSimpleItem("alloy_crate_shell", new net.minecraft.world.item.Item.Properties());

    /** Tab 2: kits and the armor each tier equips. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> KIT_TAB = TABS.register("kits",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.alekseyshordes.kits"))
                    .icon(() -> KITS.get(Kits.MAX_TIER - 1).get().getDefaultInstance())
                    .withTabsBefore(TAB.getKey())
                    .displayItems((params, out) -> {
                        KITS.forEach(i -> out.accept(i.get()));
                        out.accept(PANACEA.get());
                        out.accept(FIELD_HOSPITAL_ITEM.get());
                        out.accept(CRATE_SHELL.get());
                        out.accept(ALLOY_CRATE_SHELL.get());
                        dev.aleksey.hordes.field.MedCrate.ITEMS.values().forEach(i -> out.accept(i.get()));
                        out.accept(DEN_STARTER.get());
                        out.accept(ModEntities.GRAVEWARDEN_SPAWN_EGG.get());
                        REPAIR_KITS.values().forEach(i -> out.accept(i.get()));
                        for (int t = 1; t <= Kits.MAX_TIER; t++) acceptSpecs(params, out, Kits.armor(t));
                        dev.aleksey.hordes.gear.MilitaryGear.all().forEach(i -> out.accept(i.get()));
                    })
                    .build());

    /** Tab 3: what the medicines are grown from. The medicines themselves are in the Survival mod's own tab. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MED_TAB = TABS.register("meds",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.alekseyshordes.meds"))
                    .icon(() -> PANACEA.get().getDefaultInstance())
                    .withTabsBefore(KIT_TAB.getKey())
                    .displayItems((params, out) -> {
                        out.accept(PANACEA.get());
                        dev.aleksey.hordes.crops.MedCrops.strains().forEach(i -> out.accept(i.get()));
                    })
                    .build());

    /** Ammo bandoleer: 5 slots for TaCZ ammo, right-click to open. */
    public static final DeferredItem<dev.aleksey.hordes.ammo.BandoleerItem> BANDOLEER = ITEMS.register("bandoleer",
            () -> new dev.aleksey.hordes.ammo.BandoleerItem(new net.minecraft.world.item.Item.Properties().stacksTo(1)));

    /** Endgame: refills the held gun with every shot. */
    public static final DeferredItem<dev.aleksey.hordes.ammo.EndlessMagazineItem> ENDLESS_MAGAZINE = ITEMS.register("endless_magazine",
            () -> new dev.aleksey.hordes.ammo.EndlessMagazineItem(new net.minecraft.world.item.Item.Properties().stacksTo(1)
                    .fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)));

    /** Meals with buffs. */
    public static final java.util.List<DeferredItem<dev.aleksey.hordes.food.MealItem>> MEALS = java.util.List.of(
            ITEMS.register("miners_stew", () -> new dev.aleksey.hordes.food.MealItem(dev.aleksey.hordes.food.MealItem.minersStew())),
            ITEMS.register("sentry_rations", () -> new dev.aleksey.hordes.food.MealItem(dev.aleksey.hordes.food.MealItem.sentryRations())),
            ITEMS.register("field_kit_meal", () -> new dev.aleksey.hordes.food.MealItem(dev.aleksey.hordes.food.MealItem.fieldKitMeal())),
            ITEMS.register("siege_feast", () -> new dev.aleksey.hordes.food.MealItem(dev.aleksey.hordes.food.MealItem.siegeFeast())));

    /** Way to the mining dimension, usable after the campaign. */
    public static final DeferredBlock<dev.aleksey.hordes.mining.MineLift> MINE_LIFT = BLOCKS.register("mine_lift",
            () -> new dev.aleksey.hordes.mining.MineLift(BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(3.0F, 1200.0F).sound(SoundType.METAL).lightLevel(s -> 10)));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> MINE_LIFT_ITEM = ITEMS.registerSimpleBlockItem("mine_lift", MINE_LIFT);

    /** Tab 4: TaCZ guns (full mag), ammo and attachments. */
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> GUN_TAB = TABS.register("guns",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.alekseyshordes.guns"))
                    .icon(() -> KITS.get(0).get().getDefaultInstance())
                    .withTabsBefore(MED_TAB.getKey())
                    .displayItems((params, out) -> {
                        out.accept(BANDOLEER.get());
                        out.accept(ENDLESS_MAGAZINE.get());
                        acceptSpecs(params, out, Kits.gunSpecs());
                    })
                    .build());

    public static final DeferredItem<net.minecraft.world.item.Item> MEDICINE_CRATE = ITEMS.registerSimpleItem("medicine_crate", new net.minecraft.world.item.Item.Properties().stacksTo(8));

    private ModRegistry() {}

    /** What hot zone portals and the arenas behind them are made of. No items: only {@code hotzone.arena} places them. */
    private static BlockBehaviour.Properties rift() { return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0F, 3_600_000.0F).sound(SoundType.DEEPSLATE).noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).isValidSpawn((s, l, p, t) -> false); }
    public static final DeferredBlock<Block> RIFT_STONE = BLOCKS.register("rift_stone", () -> new Block(rift()));
    public static final DeferredBlock<Block> RIFT_LIGHT = BLOCKS.register("rift_light", () -> new Block(rift().lightLevel(s -> 15)));
    public static final DeferredBlock<dev.aleksey.hordes.hotzone.arena.RiftBlock> RIFT = BLOCKS.register("rift",
            () -> new dev.aleksey.hordes.hotzone.arena.RiftBlock(rift().sound(SoundType.GLASS).lightLevel(s -> 13).noCollission().noOcclusion()));

    public static final DeferredBlock<dev.aleksey.hordes.explosive.LandmineBlock> LANDMINE = BLOCKS.register("landmine",
            () -> new dev.aleksey.hordes.explosive.LandmineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .strength(0.3f, 3_600_000.0F).sound(SoundType.METAL).noCollission().noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY)));
    public static final DeferredItem<dev.aleksey.hordes.explosive.LandmineItem> LANDMINE_ITEM = ITEMS.register("landmine",
            () -> new dev.aleksey.hordes.explosive.LandmineItem(LANDMINE.get(), new net.minecraft.world.item.Item.Properties().stacksTo(16)));
    public static final DeferredItem<dev.aleksey.hordes.explosive.FragGrenadeItem> FRAG_GRENADE = ITEMS.register("frag_grenade",
            () -> new dev.aleksey.hordes.explosive.FragGrenadeItem(new net.minecraft.world.item.Item.Properties().stacksTo(8)));

    static void register(IEventBus modBus) {
        dev.aleksey.hordes.crops.MedCrops.init();
        dev.aleksey.hordes.field.MedCrate.init();
        dev.aleksey.hordes.gear.MilitaryGear.init();
        dev.aleksey.hordes.gear.MilitaryMaterials.MATERIALS.register(modBus);
        dev.aleksey.hordes.loot.LootRegistry.register(modBus);
        BLOCKS.register(modBus);
        dev.aleksey.hordes.loot.ScrapBlocks.BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
    }
}

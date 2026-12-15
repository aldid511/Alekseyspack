package dev.aleksey.hordes;

import dev.aleksey.hordes.defense.DefenseBlock;
import dev.aleksey.hordes.defense.DefenseBlockEntity;
import dev.aleksey.hordes.defense.DefenseKind;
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
            DEFENSE_ITEMS.put(kind, ITEMS.registerSimpleBlockItem(kind.blockId(), block));
        }
    }

    /** Repair kits, one per tier. */
    public static final Map<RepairTier, DeferredItem<RepairKitItem>> REPAIR_KITS = new EnumMap<>(RepairTier.class);

    static {
        for (RepairTier tier : RepairTier.values()) {
            REPAIR_KITS.put(tier, ITEMS.register(tier.itemId(),
                    () -> new RepairKitItem(tier, new net.minecraft.world.item.Item.Properties().stacksTo(1))));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DefenseBlockEntity>> DEFENSE_BE =
            BLOCK_ENTITIES.register("defense", () -> BlockEntityType.Builder.of(DefenseBlockEntity::new,
                    DEFENSE_BLOCKS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.alekseyshordes"))
                    .icon(() -> DEFENSE_ITEMS.get(DefenseKind.HOME).get().getDefaultInstance())
                    .displayItems((params, out) -> {
                        DEFENSE_ITEMS.values().forEach(i -> out.accept(i.get()));
                        REPAIR_KITS.values().forEach(i -> out.accept(i.get()));
                        out.accept(ModEntities.GRAVEWARDEN_SPAWN_EGG.get());
                        out.accept(ModEntities.GRAVEWARDEN_HEART.get());
                    })
                    .build());

    private ModRegistry() {}

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
    }
}

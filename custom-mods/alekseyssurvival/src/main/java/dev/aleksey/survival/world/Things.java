package dev.aleksey.survival.world;

import dev.aleksey.survival.AlekseysSurvival;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registers what lies around in the world: bodies, dropped clothes, piles. */
public final class Things {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, AlekseysSurvival.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<Corpse>> CORPSE = ENTITIES.register("body",
            () -> EntityType.Builder.<Corpse>of(Corpse::new, MobCategory.MISC).sized(1.2f, 0.4f).noSummon().fireImmune().clientTrackingRange(4).updateInterval(20).build("body"));

    public static final DeferredHolder<EntityType<?>, EntityType<DroppedGear>> GEAR = ENTITIES.register("dropped_gear",
            () -> EntityType.Builder.<DroppedGear>of(DroppedGear::new, MobCategory.MISC).sized(0.6f, 0.35f).noSummon().fireImmune().clientTrackingRange(4).updateInterval(3).build("dropped_gear"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AlekseysSurvival.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AlekseysSurvival.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AlekseysSurvival.MODID);

    /** No item: it only comes from things left lying. */
    public static final DeferredBlock<PileBlock> PILE = BLOCKS.register("pile", () -> new PileBlock(BlockBehaviour.Properties.of()
            .strength(-1, 3600000).noLootTable().noCollission().noOcclusion().pushReaction(PushReaction.BLOCK).sound(SoundType.GRAVEL)));
    public static final Supplier<BlockEntityType<PileEntity>> PILE_ENTITY = BLOCK_ENTITIES.register("pile", () -> BlockEntityType.Builder.of(PileEntity::new, PILE.get()).build(null));
    /** Not saved: after loading, an item starts to count again. */
    static final Supplier<AttachmentType<Piles.Rest>> REST = ATTACHMENTS.register("rest", () -> AttachmentType.builder(Piles.Rest::new).build());

    private Things() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        SearchMenu.MENUS.register(modBus);
    }

    /** Puts it in, in stacks no larger than they may be, and returns what finds no room. */
    static ItemStack put(net.minecraft.world.SimpleContainer box, ItemStack stack) {
        ItemStack left = stack.copy();
        while (!left.isEmpty()) {
            int n = Math.min(left.getCount(), left.getMaxStackSize());
            ItemStack over = box.addItem(left.copyWithCount(n));
            left.shrink(n - over.getCount());
            if (!over.isEmpty()) break;
        }
        return left;
    }

    /** Slot by slot, also what an item in it holds. */
    static ListTag save(Container box, HolderLookup.Provider reg) {
        ListTag list = new ListTag();
        for (int i = 0; i < box.getContainerSize(); i++) {
            if (box.getItem(i).isEmpty()) continue;
            CompoundTag t = new CompoundTag();
            t.putInt("At", i);
            t.put("Item", box.getItem(i).save(reg));
            list.add(t);
        }
        return list;
    }

    static void load(Container box, ListTag list, HolderLookup.Provider reg) {
        for (Tag t : list) {
            CompoundTag c = (CompoundTag) t;
            int at = c.getInt("At");
            if (at >= 0 && at < box.getContainerSize()) ItemStack.parse(reg, c.getCompound("Item")).ifPresent(s -> box.setItem(at, s));
        }
    }
}

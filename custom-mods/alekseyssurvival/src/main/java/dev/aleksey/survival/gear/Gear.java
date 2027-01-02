package dev.aleksey.survival.gear;

import com.mojang.serialization.Codec;
import dev.aleksey.survival.AlekseysSurvival;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registers clothes, bags and what is saved on them. */
public final class Gear {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AlekseysSurvival.MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AlekseysSurvival.MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, AlekseysSurvival.MODID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AlekseysSurvival.MODID);

    /** What is in a rig, a backpack or a work bag. */
    public static final Supplier<DataComponentType<GridContents>> GRID = COMPONENTS.register("grid",
            () -> DataComponentType.<GridContents>builder().persistent(GridContents.CODEC).networkSynchronized(GridContents.STREAM).cacheEncoding().build());
    /** What was in the inventory slots of a top or pants when it was taken off. */
    public static final Supplier<DataComponentType<ItemContainerContents>> POCKETS = COMPONENTS.register("pockets",
            () -> DataComponentType.<ItemContainerContents>builder().persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).cacheEncoding().build());
    /** The armor plate in a carrier. */
    public static final Supplier<DataComponentType<ItemContainerContents>> PLATE = COMPONENTS.register("plate",
            () -> DataComponentType.<ItemContainerContents>builder().persistent(ItemContainerContents.CODEC).networkSynchronized(ItemContainerContents.STREAM_CODEC).cacheEncoding().build());
    /** Which block a building bag places. */
    public static final Supplier<DataComponentType<Integer>> CHOSEN = COMPONENTS.register("chosen",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** Dropped by hand on death (Worn is not vanilla's inventory), so it is copied only when the rules keep the inventory. */
    public static final Supplier<AttachmentType<Worn>> WORN = ATTACHMENTS.register("worn", () -> AttachmentType.serializable(Worn::new).copyOnDeath().build());

    public static final Map<Wear, DeferredItem<Item>> CLOTHES = new LinkedHashMap<>();
    public static final Map<WorkBag, DeferredItem<WorkBagItem>> BAGS = new EnumMap<>(WorkBag.class);

    /** What clothes rip into ({@link Rip}): bandages and the like are made of it. */
    public static final DeferredItem<Item> CLOTH_STRIP = ITEMS.registerSimpleItem("cloth_strip");

    static {
        for (Wear w : Wear.all()) {
            Item.Properties props = w.lasts > 0 ? new Item.Properties().durability(w.lasts) : new Item.Properties().stacksTo(1);
            CLOTHES.put(w, ITEMS.register(w.id, () -> w.place == null ? new PlateItem(w, props) : new WearItem(w, props)));
        }
        for (WorkBag b : WorkBag.values()) BAGS.put(b, ITEMS.register(b.id, () -> new WorkBagItem(b, new Item.Properties().stacksTo(1))));
        TABS.register("gear", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.alekseyssurvival.gear"))
                .icon(() -> stack("field_pack"))
                .displayItems((params, out) -> {
                    CLOTHES.values().forEach(i -> out.accept(i.get()));
                    BAGS.values().forEach(i -> out.accept(i.get()));
                    out.accept(CLOTH_STRIP.get());
                }).build());
    }

    private Gear() {}

    /** A new piece of this name. */
    public static ItemStack stack(String id) { return stack(Wear.of(id)); }
    public static ItemStack stack(Wear wear) { return new ItemStack(CLOTHES.get(wear).get()); }

    /** The armor somebody of this tier has there, with a plate in it if it takes one; empty if there is none. */
    public static ItemStack armor(Place place, int tier) {
        Wear wear = Wear.best(place, tier), plate = Wear.best(null, tier);
        if (wear == null) return ItemStack.EMPTY;
        ItemStack out = stack(wear);
        if (wear.holdsPlate && plate != null) PlateItem.put(out, stack(plate));
        return out;
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        ATTACHMENTS.register(modBus);
        TABS.register(modBus);
    }
}

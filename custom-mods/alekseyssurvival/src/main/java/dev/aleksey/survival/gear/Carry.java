package dev.aleksey.survival.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.aleksey.survival.AlekseysSurvival;
import net.minecraft.core.registries.Registries;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * How big and how heavy an item is, from data/alekseyssurvival/data_maps/item/carry.json (any pack or mod can add to it;
 * tags work). Size is in cells of our own grids. kg is for one item; without one a guess by kind.
 */
public record Carry(int width, int height, float kg) {
    private static final Codec<Carry> CODEC = RecordCodecBuilder.create(i -> i.group(
            ExtraCodecs.intRange(1, 9).optionalFieldOf("width", 1).forGetter(Carry::width),
            ExtraCodecs.intRange(1, 9).optionalFieldOf("height", 1).forGetter(Carry::height),
            Codec.FLOAT.optionalFieldOf("kg", -1f).forGetter(Carry::kg)).apply(i, Carry::new));
    public static final DataMapType<Item, Carry> TYPE = DataMapType.builder(AlekseysSurvival.id("carry"), Registries.ITEM, CODEC).synced(CODEC, false).build();
    private static final Carry NORMAL = new Carry(1, 1, -1);
    /** A full stack of blocks, a full stack of anything else, and something that doesn't stack. */
    private static final float BLOCKS = 6, STACK = 3, SINGLE = 1.5f;

    public static Carry of(ItemStack stack) {
        Carry c = stack.getItemHolder().getData(TYPE);
        return c == null ? NORMAL : c;
    }

    /** The whole stack, with everything inside it. */
    public static float kg(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        float one = stack.getItem() instanceof WearItem w ? w.wear.kg : stack.getItem() instanceof PlateItem p ? p.wear.kg : of(stack).kg;
        if (one < 0) one = stack.getMaxStackSize() == 1 ? SINGLE : (stack.getItem() instanceof BlockItem ? BLOCKS : STACK) / stack.getMaxStackSize();
        return one * stack.getCount() + GridContents.of(stack).kg() + (PlateItem.holder(stack) ? kg(PlateItem.in(stack)) : 0);
    }

    @EventBusSubscriber(modid = AlekseysSurvival.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterDataMapTypesEvent event) { event.register(TYPE); }
    }
}

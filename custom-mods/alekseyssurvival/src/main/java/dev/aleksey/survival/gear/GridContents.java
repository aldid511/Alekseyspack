package dev.aleksey.survival.gear;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * What lies in a bag, saved on the bag itself: items at a cell of its grid, and long guns in its rifle slots (y = -1,
 * x = which slot). Never changed in place: {@link Grid} makes a new one.
 */
public record GridContents(List<Placed> items) {
    public static final GridContents EMPTY = new GridContents(List.of());

    /** turned = lying on its side, so width and height are swapped. */
    public record Placed(int x, int y, boolean turned, ItemStack stack) {
        static final Codec<Placed> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Placed::x), Codec.INT.fieldOf("y").forGetter(Placed::y),
                Codec.BOOL.optionalFieldOf("turned", false).forGetter(Placed::turned),
                ItemStack.CODEC.fieldOf("item").forGetter(Placed::stack)).apply(i, Placed::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Placed> STREAM = StreamCodec.composite(ByteBufCodecs.VAR_INT, Placed::x, ByteBufCodecs.VAR_INT, Placed::y,
                ByteBufCodecs.BOOL, Placed::turned, ItemStack.STREAM_CODEC, Placed::stack, Placed::new);

        public boolean rifle() { return y < 0; }
        public int width() { return turned ? Carry.of(stack).height() : Carry.of(stack).width(); }
        public int height() { return turned ? Carry.of(stack).width() : Carry.of(stack).height(); }

        @Override
        public boolean equals(Object o) { return o instanceof Placed p && p.x == x && p.y == y && p.turned == turned && ItemStack.matches(p.stack, stack); }

        @Override
        public int hashCode() { return 31 * (31 * x + y) + ItemStack.hashItemAndComponents(stack); }
    }

    public static final Codec<GridContents> CODEC = Placed.CODEC.listOf().xmap(GridContents::new, GridContents::items);
    public static final StreamCodec<RegistryFriendlyByteBuf, GridContents> STREAM = Placed.STREAM.apply(ByteBufCodecs.list()).map(GridContents::new, GridContents::items);

    public static GridContents of(ItemStack bag) { return bag.getOrDefault(Gear.GRID.get(), EMPTY); }

    public boolean isEmpty() { return items.isEmpty(); }

    public float kg() {
        float sum = 0;
        for (Placed p : items) sum += Carry.kg(p.stack);
        return sum;
    }
}

package dev.aleksey.survival.gear;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Tops and pants open real inventory slots, so while you wear them their contents lie in the inventory. Taking the
 * piece off moves them onto the piece, putting it on moves them back. Server only: the client is told the result.
 */
public final class Pockets {
    /** First inventory slot of the row a top opens, and of the one pants open. */
    public static final int TOP = 18, PANTS = 9;

    private Pockets() {}

    public static int first(Place place) { return place == Place.TOP ? TOP : PANTS; }

    /** How many main slots this piece opens. */
    public static int count(ItemStack piece) { return piece.getItem() instanceof WearItem w ? w.wear.slots : 0; }

    public static Stream<ItemStack> stream(ItemStack piece) {
        return piece.getOrDefault(Gear.POCKETS.get(), ItemContainerContents.EMPTY).nonEmptyStream();
    }

    /** Before the piece leaves the body. */
    public static void pack(Player p, Place place, ItemStack piece) {
        int n = count(piece);
        if (p.level().isClientSide || n == 0) return;
        Inventory inv = p.getInventory();
        List<ItemStack> in = new ArrayList<>();
        boolean any = false;
        for (int i = first(place); i < first(place) + n; i++) {
            ItemStack stack = inv.items.get(i);
            // a full bag stays with you: there are no bags in clothes either
            if (!GridContents.of(stack).isEmpty()) stack = ItemStack.EMPTY;
            else inv.items.set(i, ItemStack.EMPTY);
            in.add(stack);
            any |= !stack.isEmpty();
        }
        if (any) piece.set(Gear.POCKETS.get(), ItemContainerContents.fromItems(in));
    }

    /** Once the piece is on the body. What finds its slot taken goes wherever there is room. */
    public static void unpack(Player p, Place place, ItemStack piece) {
        if (p.level().isClientSide || !piece.has(Gear.POCKETS.get())) return;
        ItemContainerContents in = piece.remove(Gear.POCKETS.get());
        Inventory inv = p.getInventory();
        for (int i = 0; i < in.getSlots(); i++) {
            ItemStack stack = in.getStackInSlot(i).copy();
            if (stack.isEmpty()) continue;
            if (i < count(piece) && inv.items.get(first(place) + i).isEmpty()) inv.items.set(first(place) + i, stack);
            else if (!inv.add(stack) || !stack.isEmpty()) p.drop(stack, false);
        }
    }
}

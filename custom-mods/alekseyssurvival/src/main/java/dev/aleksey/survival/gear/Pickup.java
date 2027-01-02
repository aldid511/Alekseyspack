package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.inv.OpenSlots;
import dev.aleksey.survival.med.MedItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** Where things go: work bags first, medicine to the rig, then the open slots, and what doesn't fit there into the backpack. */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class Pickup {
    private Pickup() {}

    /** Into a worn bag, or nowhere (returned). */
    static ItemStack into(ServerPlayer p, Place place, ItemStack stack) {
        ItemStack bag = Worn.get(p, place);
        return stack.isEmpty() || !Carrier.is(bag) ? stack : into(bag, stack);
    }

    public static ItemStack into(ItemStack bag, ItemStack stack) {
        Grid grid = new Grid(bag);
        ItemStack left = grid.insert(stack);
        if (left.getCount() != stack.getCount()) grid.save(bag);
        return left;
    }

    /** By hand (ctrl-click): matching work bag, rig for medicine, backpack, rig. */
    static ItemStack stow(ServerPlayer p, ItemStack stack) {
        ItemStack left = workBags(p, stack);
        if (stack.getItem() instanceof MedItem) left = into(p, Place.BODY, left);
        return into(p, Place.BODY, into(p, Place.BACK, left));
    }

    private static ItemStack workBags(ServerPlayer p, ItemStack stack) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < 9 && !stack.isEmpty(); i++) {
            if (inv.items.get(i).getItem() instanceof WorkBagItem) stack = into(inv.items.get(i), stack);
        }
        return stack;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer p) || p.isCreative()) return;
        ItemEntity item = event.getItemEntity();
        if (item.hasPickUpDelay() || event.canPickup() == TriState.FALSE || item.getItem().isEmpty()) return;
        if (item.getTarget() != null && !item.getTarget().equals(p.getUUID())) return;
        ItemStack stack = item.getItem(), left = workBags(p, stack.copy());
        if (stack.getItem() instanceof MedItem) left = into(p, Place.BODY, left);
        Inventory inv = p.getInventory();
        // vanilla does the open slots after this event; the backpack only gets what they can't take
        if (inv.getSlotWithRemainingSpace(left) < 0 && !OpenSlots.room(p, left)) left = into(p, Place.BACK, left);
        int taken = stack.getCount() - left.getCount();
        if (taken <= 0) return;
        p.take(item, taken);
        item.setItem(left);
        if (left.isEmpty()) {
            item.discard();
            event.setCanPickup(TriState.FALSE);
        }
    }
}

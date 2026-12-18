package dev.aleksey.hordes.ammo;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * One-row chest screen for the bandoleer: slots 0-4 take TaCZ ammo, slots 5-8 are blocked (the plain 9x1 screen is
 * reused so the client needs no custom code). Same save/anti-move rules as the repair kit menu.
 */
public final class BandoleerMenu extends ChestMenu {
    private static final ResourceLocation TACZ_AMMO = ResourceLocation.fromNamespaceAndPath("tacz", "ammo");

    private final Player player;
    private final InteractionHand hand;
    private final ItemStack bandoleer;
    private final Box box;

    private BandoleerMenu(int id, Inventory inv, Box box, InteractionHand hand) {
        super(MenuType.GENERIC_9x1, id, inv, box, 1);
        this.player = inv.player;
        this.hand = hand;
        this.bandoleer = player.getItemInHand(hand);
        this.box = box;
        box.menu = this;
        for (int i = 0; i < 9; i++) {
            AmmoSlot slot = new AmmoSlot(box, i, 8 + i * 18, 18);
            slot.index = i;
            slots.set(i, slot);
        }
    }

    /** Only slots 0-4 exist for use, and only TaCZ ammo may go in (also stops shift-click and drag). */
    private static final class AmmoSlot extends Slot {
        AmmoSlot(SimpleContainer c, int i, int x, int y) { super(c, i, x, y); }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return getContainerSlot() < BandoleerItem.SLOTS && isAmmo(stack);
        }
    }

    public static boolean isAmmo(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(TACZ_AMMO);
    }

    public static BandoleerMenu create(int id, Inventory inv, InteractionHand hand) {
        ItemStack item = inv.player.getItemInHand(hand);
        Box b = new Box();
        NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
        item.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        for (int i = 0; i < BandoleerItem.SLOTS; i++) b.setItem(i, items.get(i));
        return new BandoleerMenu(id, inv, b, hand);
    }

    private void save() {
        if (player.getItemInHand(hand) != bandoleer) return;
        NonNullList<ItemStack> items = NonNullList.withSize(BandoleerItem.SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) items.set(i, box.getItem(i).copy());
        bandoleer.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player p) {
        if (slotId >= 0 && slotId < slots.size()) {
            Slot slot = slots.get(slotId);
            if (slot.getItem() == bandoleer) return;
        }
        if (type == ClickType.SWAP) {
            ItemStack swapped = button == 40 ? p.getOffhandItem() : p.getInventory().getItem(button);
            if (swapped == bandoleer) return;
        }
        super.clicked(slotId, button, type, p);
        save();
    }

    @Override
    public boolean stillValid(Player p) { return p.getItemInHand(hand) == bandoleer; }

    @Override
    public void removed(Player p) {
        super.removed(p);
        save();
    }

    private static final class Box extends SimpleContainer {
        BandoleerMenu menu;

        Box() { super(9); }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return slot < BandoleerItem.SLOTS && isAmmo(stack);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (menu != null) menu.save();
        }
    }
}

package dev.aleksey.hordes.repair;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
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
 * Server side of the repair kit's inventory. The client uses the plain chest screen of the same size.
 * The kit's contents live on the kit item; they are written back whenever they change.
 * Kits can't be put inside kits, and the open kit can't be moved while its inventory is open.
 */
public final class RepairKitMenu extends ChestMenu {
    private final Player player;
    private final InteractionHand hand;
    private final ItemStack kit;
    private final KitContainer container;

    private RepairKitMenu(MenuType<?> type, int id, Inventory inv, KitContainer container, int rows, InteractionHand hand) {
        super(type, id, inv, container, rows);
        this.player = inv.player;
        this.hand = hand;
        this.kit = player.getItemInHand(hand);
        this.container = container;
        container.menu = this;
    }

    public static RepairKitMenu create(int id, Inventory inv, InteractionHand hand, RepairTier tier) {
        ItemStack kit = inv.player.getItemInHand(hand);
        KitContainer c = new KitContainer(tier.slots());
        NonNullList<ItemStack> items = NonNullList.withSize(tier.slots(), ItemStack.EMPTY);
        kit.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
        for (int i = 0; i < items.size(); i++) c.setItem(i, items.get(i));
        MenuType<?> type = switch (tier.rows()) {
            case 1 -> MenuType.GENERIC_9x1;
            case 2 -> MenuType.GENERIC_9x2;
            case 3 -> MenuType.GENERIC_9x3;
            case 4 -> MenuType.GENERIC_9x4;
            case 5 -> MenuType.GENERIC_9x5;
            default -> MenuType.GENERIC_9x6;
        };
        return new RepairKitMenu(type, id, inv, c, tier.rows(), hand);
    }

    private void save() {
        if (player.getItemInHand(hand) != kit) return;
        NonNullList<ItemStack> items = NonNullList.withSize(container.getContainerSize(), ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) items.set(i, container.getItem(i).copy());
        kit.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player p) {
        if (slotId >= 0 && slotId < slots.size()) {
            Slot slot = slots.get(slotId);
            if (slot.getItem() == kit) return;
            // Kits can't go inside a kit.
            boolean kitSlot = slot.container == container;
            if (kitSlot && getCarried().getItem() instanceof RepairKitItem) return;
            if (!kitSlot && type == ClickType.QUICK_MOVE && slot.getItem().getItem() instanceof RepairKitItem) return;
        }
        if (type == ClickType.SWAP) {
            ItemStack swapped = button == 40 ? p.getOffhandItem() : p.getInventory().getItem(button);
            if (swapped == kit || swapped.getItem() instanceof RepairKitItem) return;
        }
        super.clicked(slotId, button, type, p);
        save();
    }

    @Override
    public boolean stillValid(Player p) {
        return p.getItemInHand(hand) == kit;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        save();
    }

    private static final class KitContainer extends SimpleContainer {
        RepairKitMenu menu;

        KitContainer(int size) { super(size); }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return !(stack.getItem() instanceof RepairKitItem);
        }

        @Override
        public void setChanged() {
            super.setChanged();
            if (menu != null) menu.save();
        }
    }
}

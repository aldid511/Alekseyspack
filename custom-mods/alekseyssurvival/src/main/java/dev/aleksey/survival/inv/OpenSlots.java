package dev.aleksey.survival.inv;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

/**
 * Which of a player's 36 slots can be used. The hotbar (0-8) and the row above it (27-35) always can; the two rows above
 * those (9-26) open with clothes. Closed slots are always empty: nothing can be put there (InventoryMixin, SlotMixin), and
 * if another mod does it anyway, {@link #sweep} moves it out the same tick.
 */
@EventBusSubscriber(modid = AlekseysSurvival.MODID)
public final class OpenSlots {
    public static final int FIRST = 9, END = 27;
    /** How often something got into a closed slot past the rules; the pictures test wants 0. */
    public static int swept;

    private OpenSlots() {}

    public static boolean closed(Player p, int slot) {
        return slot >= FIRST && slot < END && !p.isCreative() && !p.isSpectator() && !(p instanceof FakePlayer) && SurvivalConfig.CLOSED_SLOTS.get();
    }

    public static boolean closed(Slot slot) {
        if (slot.container instanceof Inventory inv) return closed(inv.player, slot.getContainerSlot());
        if (!(slot instanceof SlotItemHandler s)) return false;
        Player p = switch (s.getItemHandler()) {
            case PlayerMainInvWrapper w -> w.getInventoryPlayer().player;
            case InvWrapper w when w.getInv() instanceof Inventory inv -> inv.player;
            default -> null;
        };
        return p != null && closed(p, s.getSlotIndex());
    }

    @SubscribeEvent
    public static void sweep(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !p.isAlive()) return;
        Inventory inv = p.getInventory();
        for (int i = FIRST; i < END; i++) {
            ItemStack stack = inv.items.get(i);
            if (stack.isEmpty() || !closed(p, i)) continue;
            swept++;
            inv.items.set(i, ItemStack.EMPTY);
            if (!inv.add(stack) || !stack.isEmpty()) p.drop(stack, false);
        }
    }
}

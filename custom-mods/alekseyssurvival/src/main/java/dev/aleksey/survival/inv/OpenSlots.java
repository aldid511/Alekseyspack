package dev.aleksey.survival.inv;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.gear.Worn;
import javax.annotation.Nullable;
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
        return slot >= FIRST && slot < END && limited(p) && SurvivalConfig.CLOSED_SLOTS.get()
                && !opened(p, slot, Place.TOP) && !opened(p, slot, Place.PANTS);
    }

    private static boolean opened(Player p, int slot, Place place) {
        int first = Pockets.first(place);
        return slot >= first && slot < first + 9 && slot - first < Pockets.count(Worn.get(p, place));
    }

    /** Whether this may lie in that slot: long guns only fit the hotbar. */
    public static boolean allows(Player p, int slot, ItemStack stack) {
        return !closed(p, slot) && (slot < FIRST || slot >= 36 || !limited(p) || !SurvivalHooks.get().longGun(stack));
    }

    /** Whether an open slot is free for it. */
    public static boolean room(Player p, ItemStack stack) {
        for (int i = 0; i < 36; i++) if (p.getInventory().items.get(i).isEmpty() && allows(p, i, stack)) return true;
        return false;
    }

    private static boolean limited(Player p) { return !p.isCreative() && !p.isSpectator() && !(p instanceof FakePlayer); }

    public static boolean closed(Slot slot) {
        Player p = owner(slot);
        return p != null && closed(p, index(slot));
    }

    /** False when the slot is one of the player's own and must not take this. */
    public static boolean allows(Slot slot, ItemStack stack) {
        Player p = owner(slot);
        return p == null || allows(p, index(slot), stack);
    }

    private static int index(Slot slot) { return slot instanceof SlotItemHandler s ? s.getSlotIndex() : slot.getContainerSlot(); }

    /** Whose inventory the slot belongs to, or null for any other container. */
    private static @Nullable Player owner(Slot slot) {
        if (slot.container instanceof Inventory inv) return inv.player;
        if (!(slot instanceof SlotItemHandler s)) return null;
        return switch (s.getItemHandler()) {
            case PlayerMainInvWrapper w -> w.getInventoryPlayer().player;
            case InvWrapper w when w.getInv() instanceof Inventory inv -> inv.player;
            default -> null;
        };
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

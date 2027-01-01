package dev.aleksey.shots;

import dev.aleksey.survival.gear.GridContents;
import dev.aleksey.survival.gear.Load;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.gear.Worn;
import dev.aleksey.survival.inv.OpenSlots;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/** "closed NAME": tries every ordinary click that could put an item into a closed inventory slot of the open screen, and prints what got through. */
final class ClosedSlots {
    /** Runs before the next step, when the server has dealt with the clicks. */
    static Runnable report = () -> {};

    private ClosedSlots() {}

    /** Which of the player's own slots this is, or -1. */
    static int index(Slot slot) {
        if (slot.container instanceof Inventory) return slot.getContainerSlot();
        return slot instanceof SlotItemHandler s && s.getItemHandler().getClass().getSimpleName().startsWith("Player") ? s.getSlotIndex() : -1;
    }

    static int have(Minecraft mc, String name) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            Player p = server.getPlayerList().getPlayers().getFirst();
            StringBuilder s = new StringBuilder("SHOTS HAVE " + name + ": ");
            for (int i = 0; i < 41; i++) if (!p.getInventory().getItem(i).isEmpty()) s.append(i).append('=').append(told(p.getInventory().getItem(i))).append(", ");
            for (Place place : Place.values()) if (place.vanilla == null) s.append(place.id()).append('=').append(told(Worn.get(p, place))).append(", ");
            for (var e : p.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(12))) s.append("ground=").append(told(e.getItem())).append(", ");
            for (var b : p.level().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, p.getBoundingBox().inflate(12))) if (b instanceof dev.aleksey.survival.world.Searched box) s.append(box(b.getType().toShortString(), box));
            for (var q : net.minecraft.core.BlockPos.betweenClosed(p.blockPosition().offset(-8, -3, -8), p.blockPosition().offset(8, 3, 8))) if (p.level().getBlockEntity(q) instanceof dev.aleksey.survival.world.Searched box)
                s.append(box(p.level().getBlockState(q).toString().replaceAll(".*look=(\\w+).*", "pile $1 "), box));
            s.append(String.format("tick %.2f ms, ", server.getAverageTickTimeNanos() / 1e6));
            System.out.println(s + "hand=" + told(p.containerMenu.getCarried()) + String.format(", %.1f kg %s, speed %.4f, swept %d", Load.kg(p), Load.level(p), p.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), OpenSlots.swept));
        });
        return 5;
    }

    private static String box(String name, dev.aleksey.survival.world.Searched box) {
        StringBuilder s = new StringBuilder(name).append('{');
        for (var part : List.of(box.pieces(), box.loose())) for (int i = 0; i < part.getContainerSize(); i++) if (!part.getItem(i).isEmpty()) s.append(told(part.getItem(i))).append("; ");
        return s.append("}, ").toString();
    }

    private static String told(ItemStack stack) {
        if (stack.isEmpty()) return "-";
        StringBuilder s = new StringBuilder(stack.getCount() + " " + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
        for (var in : GridContents.of(stack).items()) s.append(" [").append(in.x()).append(' ').append(in.y()).append(' ').append(told(in.stack())).append(']');
        Pockets.stream(stack).forEach(in -> s.append(" (").append(told(in)).append(')'));
        return s.toString();
    }

    static int check(Minecraft mc, String name) {
        if (!(mc.screen instanceof AbstractContainerScreen<?> screen)) {
            System.out.println("SHOTS CLOSED " + name + ": FAILED no container screen, but " + mc.screen);
            return 2;
        }
        AbstractContainerMenu menu = screen.getMenu();
        Player p = mc.player;
        MultiPlayerGameMode game = mc.gameMode;
        List<Slot> closed = new ArrayList<>();
        Slot hot = null;
        Set<String> wrong = new TreeSet<>(), kinds = new TreeSet<>();
        for (Slot slot : menu.slots) {
            int i = index(slot);
            if (i < 0) continue;
            kinds.add(slot.getClass().getName());
            if (i < 9 && !slot.getItem().isEmpty() && slot.mayPickup(p) && hot == null) hot = slot;
            if (i < OpenSlots.FIRST || i >= OpenSlots.END) continue;
            closed.add(slot);
            if (slot.isActive()) wrong.add("looks open");
            if (slot.mayPlace(new ItemStack(net.minecraft.world.item.Items.DIRT))) wrong.add("takes items");
        }
        int before = OpenSlots.swept;
        if (hot != null) {
            for (Slot slot : closed) {
                game.handleInventoryMouseClick(menu.containerId, slot.index, index(hot), ClickType.SWAP, p);
                if (!slot.getItem().isEmpty()) wrong.add("number key");
            }
            ItemStack held = hot.getItem().copy();
            game.handleInventoryMouseClick(menu.containerId, hot.index, 0, ClickType.PICKUP, p);
            for (Slot slot : closed) {
                game.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.PICKUP, p);
                if (!slot.getItem().isEmpty()) wrong.add("click");
            }
            if (menu.getCarried().getCount() != held.getCount()) wrong.add("click took " + (held.getCount() - menu.getCarried().getCount()));
            game.handleInventoryMouseClick(menu.containerId, hot.index, 0, ClickType.PICKUP, p);
            for (Slot slot : List.copyOf(menu.slots)) {
                int i = index(slot);
                if (i >= 0 && i < 36 && slot.hasItem()) game.handleInventoryMouseClick(menu.containerId, slot.index, 0, ClickType.QUICK_MOVE, p);
            }
            for (Slot slot : closed) if (slot.hasItem()) wrong.add("shift-click");
        } else wrong.add("no hotbar item to try with");
        report = () -> {
            if (OpenSlots.swept != before) wrong.add("server swept " + (OpenSlots.swept - before));
            System.out.println("SHOTS CLOSED " + name + ": " + (wrong.isEmpty() && closed.size() == 18 ? "ok" : "FAILED " + wrong) + ", " + closed.size()
                    + " closed slots, " + menu.getClass().getName() + ", " + kinds);
        };
        return 20;
    }
}

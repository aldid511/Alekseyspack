package dev.aleksey.hordes.ammo;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Reloading from a carried bandoleer. TaCZ guns only reload from loose ammo in the inventory, so while a gun is held
 * the bandoleer keeps one loose stack of each caliber the player carries topped up. Only calibers that are (or just
 * were) loose in the inventory are refilled, so ammo stored for later stays in the bandoleer.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class BandoleerRefill {
    /** Calibers each player had loose at the last check (one sample stack each), so an emptied stack is still refilled. */
    private static final Map<UUID, List<ItemStack>> CARRIED = new HashMap<>();

    private BandoleerRefill() {}

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        CARRIED.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        Inventory inv = p.getInventory();
        List<ItemStack> carried = CARRIED.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        // With a screen open the player is moving items around: only remember what is loose now.
        boolean screen = p.containerMenu != p.inventoryMenu;
        if (screen) carried.clear();
        for (ItemStack s : inv.items) if (BandoleerMenu.isAmmo(s) && !contains(carried, s)) carried.add(s.copyWithCount(1));
        if (screen || carried.isEmpty() || !holdsGun(p)) return;
        for (ItemStack s : inv.items) if (s.is(ModRegistry.BANDOLEER.get())) refill(inv, s, carried);
        ItemStack off = p.getOffhandItem();
        if (off.is(ModRegistry.BANDOLEER.get())) refill(inv, off, carried);
    }

    private static boolean holdsGun(ServerPlayer p) {
        var id = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
        return id.getNamespace().equals("tacz") && id.getPath().equals("modern_kinetic_gun");
    }

    private static boolean contains(List<ItemStack> list, ItemStack s) {
        for (ItemStack c : list) if (ItemStack.isSameItemSameComponents(c, s)) return true;
        return false;
    }

    private static void refill(Inventory inv, ItemStack bandoleer, List<ItemStack> carried) {
        NonNullList<ItemStack> box = NonNullList.withSize(BandoleerItem.SLOTS, ItemStack.EMPTY);
        bandoleer.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(box);
        boolean changed = false;
        for (ItemStack stored : box) {
            if (stored.isEmpty() || !contains(carried, stored)) continue;
            int loose = 0;
            ItemStack partial = ItemStack.EMPTY;
            for (ItemStack s : inv.items) {
                if (!ItemStack.isSameItemSameComponents(s, stored)) continue;
                loose += s.getCount();
                if (s.getCount() < s.getMaxStackSize()) partial = s;
            }
            int want = Math.min(stored.getMaxStackSize() - loose, stored.getCount());
            if (want <= 0) continue;
            if (!partial.isEmpty()) {
                want = Math.min(want, partial.getMaxStackSize() - partial.getCount());
                partial.grow(want);
            } else {
                int free = inv.getFreeSlot();
                if (free < 0) continue;
                inv.setItem(free, stored.copyWithCount(want));
            }
            stored.shrink(want);
            changed = true;
        }
        if (changed) bandoleer.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(box));
    }
}

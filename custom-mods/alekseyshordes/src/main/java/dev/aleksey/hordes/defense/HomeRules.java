package dev.aleksey.hordes.defense;

import dev.aleksey.hordes.AlekseysHordes;
import dev.aleksey.hordes.ModRegistry;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The Home Block (and its Spawn Bed) is only ever in its owner's inventory or placed as a block: it stays through
 * death, comes straight back if thrown or spilled, and is taken back out of chests and other containers. It is never
 * left lying as an item, so zombies can't pick it up. Creative players are exempt.
 *
 * <p>Stacks waiting for a free slot are kept in the player's persisted data, which survives death.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class HomeRules {
    private static final String OWED = "alekseyshordes_owed";

    private HomeRules() {}

    static boolean isHome(ItemStack stack) {
        return stack.is(ModRegistry.DEFENSE_ITEMS.get(DefenseKind.HOME).get().asItem());
    }

    public static boolean isBound(ItemStack stack) {
        return isHome(stack) || stack.is(ModRegistry.SPAWN_BED_ITEM.get());
    }

    /** Puts a bound item in the player's inventory, or holds it until a slot is free. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (player.isAlive() && player.getInventory().add(stack) && stack.isEmpty()) return;
        ListTag owed = owed(player);
        owed.add(stack.save(player.registryAccess()));
        setOwed(player, owed);
    }

    private static ListTag owed(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getList(OWED, Tag.TAG_COMPOUND);
    }

    private static void setOwed(Player player, ListTag owed) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(OWED, owed);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    /** Before the Revenant takes the drops (and before anything else that does). */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeathDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        event.getDrops().removeIf(drop -> {
            if (!isBound(drop.getItem())) return false;
            ListTag owed = owed(player);
            owed.add(drop.getItem().save(player.registryAccess()));
            setOwed(player, owed);
            return true;
        });
    }

    /** A bound item that ends up lying in the world goes back to whoever threw it, or else the nearest player. */
    @SubscribeEvent
    public static void onItemTick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ItemEntity item) || !(item.level() instanceof ServerLevel level)) return;
        ItemStack stack = item.getItem();
        // The short-lived copy /give shows has an age near the despawn limit; leave it alone.
        if (stack.isEmpty() || !isBound(stack) || item.getAge() > 1000 && item.getAge() >= stack.getEntityLifespan(level) - 2) return;
        Entity thrower = item.getOwner();
        ServerPlayer owner = thrower instanceof ServerPlayer p ? p
                : (ServerPlayer) level.getNearestPlayer(item.getX(), item.getY(), item.getZ(), -1, e -> e instanceof ServerPlayer);
        if (owner == null || owner.isCreative()) return;
        item.discard();
        event.setCanceled(true);
        give(owner, stack.copy());
    }

    /** Chests, machines and the like: take bound items back when the screen closes. */
    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        for (Slot slot : event.getContainer().slots) {
            if (slot.container == player.getInventory() || !isBound(slot.getItem())) continue;
            ItemStack stack = slot.getItem().copy();
            slot.set(ItemStack.EMPTY);
            give(player, stack);
        }
    }

    /** No item frames or armor stands. */
    @SubscribeEvent
    public static void onUseEntity(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!event.getEntity().isCreative() && isBound(event.getItemStack())
                && (event.getTarget() instanceof ArmorStand || event.getTarget() instanceof ItemFrame)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onUseFrame(PlayerInteractEvent.EntityInteract event) {
        if (!event.getEntity().isCreative() && isBound(event.getItemStack())
                && (event.getTarget() instanceof ArmorStand || event.getTarget() instanceof ItemFrame)) event.setCanceled(true);
    }

    /** Right-clicking a depot, pot or other block holder with it places it instead of putting it in. */
    @SubscribeEvent
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getEntity().isCreative() && isBound(event.getItemStack())) event.setUseBlock(TriState.FALSE);
    }

    /** Once a second: hand over waiting items, and keep the Spawn Bed in step with the Home Block. */
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) return;
        if (!player.isAlive() || player.isSpectator()) return;
        ListTag owed = owed(player);
        if (!owed.isEmpty()) {
            ListTag still = new ListTag();
            for (Tag t : owed) {
                ItemStack stack = ItemStack.parse(player.registryAccess(), (CompoundTag) t).orElse(ItemStack.EMPTY);
                if (!stack.isEmpty() && !player.getInventory().add(stack)) still.add(t);
            }
            setOwed(player, still);
        }

        DefenseRegistry reg = DefenseRegistry.get(player.server);
        UUID id = player.getUUID();
        GlobalPos bed = reg.bed(id);
        if (bed != null) {
            ServerLevel level = player.server.getLevel(bed.dimension());
            if (level == null || level.isLoaded(bed.pos()) && !level.getBlockState(bed.pos()).is(ModRegistry.SPAWN_BED.get())) {
                reg.forgetBed(id);
                bed = null;
            }
        }
        boolean home = reg.owns(id, DefenseKind.HOME);
        if (!home && bed != null) {
            reg.removeBed(player.server, id);
            bed = null;
        }
        if (player.isCreative()) return;
        boolean wantsBedItem = home && bed == null;
        var bedItem = ModRegistry.SPAWN_BED_ITEM.get();
        int has = player.getInventory().countItem(bedItem) + (player.containerMenu.getCarried().is(bedItem) ? 1 : 0);
        if (wantsBedItem && has == 0 && owed(player).isEmpty()) {
            give(player, new ItemStack(bedItem));
        } else if (!wantsBedItem && has > 0) {
            player.getInventory().clearOrCountMatchingItems(s -> s.is(bedItem), -1, player.inventoryMenu.getCraftSlots());
        }
    }
}

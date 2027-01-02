package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.GridContents.Placed;
import dev.aleksey.survival.med.Treatment;
import dev.aleksey.survival.world.SearchMenu;
import dev.aleksey.survival.world.Searched;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Client to server: a click on something of ours that is not a Minecraft slot, in whatever screen is open. The item in
 * the hand is the open menu's, so moving things between a chest and a backpack just works. The server does it all and
 * the results come back the normal way (WornSync, and the menu for the hand and the hotbar).
 */
public record GearAction(Kind kind, int bag, int x, int y, boolean turned) implements CustomPacketPayload {
    public enum Kind {
        /** Left or right click on a cell; x, y = the cell, or -1 as y for a rifle slot. */
        TAKE_OR_PUT, HALF_OR_ONE,
        /** From a cell into the inventory. */
        TO_INVENTORY,
        /** From slot x of the open menu into the rig or backpack. */
        STOW,
        /** On a worn place (bag = its number). */
        WEAR,
        /** Throws the backpack off, with everything in it. */
        DROP_PACK,
        /** From the item menu (client/ItemMenu), on a cell of a bag or on a slot of the open menu (bag = SLOT, x = its number): eat, drink or treat; put on. */
        USE, EQUIP,
        /** The same places, or bag = WORN and x = the place. */
        DROP,
        /** The piece worn at place bag goes to the inventory. */
        TAKE_OFF,
        /** The plate out of the carrier you wear. */
        TAKE_PLATE,
        /** On field x of your own 2x2 crafting beside another screen; y = button (PocketCraft). */
        CRAFT,
        /** Everything in the open pile, for good. */
        TRASH,
        /** Like USE: tears a piece of clothing into cloth strips. */
        RIP
    }

    /** Which bag: a worn place, or this for the one in the main hand. */
    public static final int IN_HAND = 100, SLOT = 101, WORN = 102;
    /** Plus a place: the bag that the opened body wears there. */
    public static final int THEIRS = 200;

    public static final Type<GearAction> TYPE = new Type<>(AlekseysSurvival.id("gear"));
    public static final StreamCodec<ByteBuf, GearAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), GearAction::kind,
            ByteBufCodecs.VAR_INT, GearAction::bag, ByteBufCodecs.VAR_INT, GearAction::x, ByteBufCodecs.VAR_INT, GearAction::y,
            ByteBufCodecs.BOOL, GearAction::turned, GearAction::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static ItemStack bag(net.minecraft.world.entity.player.Player p, int bag) {
        if (bag >= THEIRS) {
            ItemStack theirs = p.containerMenu instanceof SearchMenu m && bag - THEIRS < Searched.PIECES && m.stillValid(p) ? m.pieces.getItem(bag - THEIRS) : ItemStack.EMPTY;
            return Carrier.is(theirs) ? theirs : ItemStack.EMPTY;
        }
        ItemStack stack = bag == IN_HAND ? p.getMainHandItem() : bag >= 0 && bag < Place.values().length ? Worn.get(p, Place.values()[bag]) : ItemStack.EMPTY;
        return Carrier.is(stack) ? stack : ItemStack.EMPTY;
    }

    public void run(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return;
        AbstractContainerMenu menu = p.containerMenu;
        switch (kind) {
            case WEAR -> wear(p, menu);
            case DROP_PACK -> dropPack(p);
            case STOW -> stow(p, menu);
            case USE, EQUIP, DROP, RIP -> fromMenu(p, menu);
            case TRASH -> {
                if (menu instanceof SearchMenu m && m.what != null && m.trashable && m.stillValid(p)) m.what.trash();
            }
            case CRAFT -> PocketCraft.click(p, menu, x, y);
            case TAKE_OFF -> {
                if (bag >= 0 && bag < Place.values().length) giveBack(p, Worn.swap(p, Place.values()[bag], ItemStack.EMPTY));
            }
            case TAKE_PLATE -> {
                if (PlateItem.holder(Worn.get(p, Place.BODY))) giveBack(p, PlateItem.swap(Worn.get(p, Place.BODY), ItemStack.EMPTY));
            }
            default -> cell(p, menu);
        }
        WornSync.now(p);
        menu.broadcastChanges();
    }

    private void cell(ServerPlayer p, AbstractContainerMenu menu) {
        ItemStack bag = bag(p, this.bag);
        if (bag.isEmpty()) return;
        Grid grid = new Grid(bag);
        ItemStack held = menu.getCarried();
        Placed on = grid.at(x, y);
        if (kind == Kind.TO_INVENTORY) {
            if (on == null) return;
            ItemStack out = grid.take(on, on.stack().getCount());
            p.getInventory().add(out);
            if (!out.isEmpty()) grid.items().add(new Placed(on.x(), on.y(), on.turned(), out));
        } else if (!held.isEmpty()) {
            menu.setCarried(grid.put(held, x, y, turned, kind == Kind.HALF_OR_ONE ? 1 : held.getCount()));
        } else if (on != null) {
            int n = on.stack().getCount();
            menu.setCarried(grid.take(on, kind == Kind.HALF_OR_ONE ? (n + 1) / 2 : n));
        }
        grid.save(bag);
    }

    private void wear(ServerPlayer p, AbstractContainerMenu menu) {
        if (bag < 0 || bag >= Place.values().length) return;
        Place place = Place.values()[bag];
        ItemStack held = menu.getCarried();
        if (place == Place.BODY && held.getItem() instanceof PlateItem && PlateItem.holder(Worn.get(p, place))) {
            menu.setCarried(PlateItem.swap(Worn.get(p, place), held));
            return;
        }
        if (!Worn.fits(p, place, held)) return;
        menu.setCarried(Worn.swap(p, place, held));
    }

    /** Rig first for medicine, else the backpack; the rest stays where it was. */
    private void stow(ServerPlayer p, AbstractContainerMenu menu) {
        if (x < 0 || x >= menu.slots.size()) return;
        Slot slot = menu.slots.get(x);
        if (!slot.hasItem() || !slot.mayPickup(p)) return;
        ItemStack all = slot.getItem(), left = Pickup.stow(p, all.copy());
        int moved = all.getCount() - left.getCount();
        if (moved <= 0) return;
        ItemStack taken = slot.remove(moved);
        slot.onTake(p, taken);
    }

    static void giveBack(ServerPlayer p, ItemStack stack) {
        if (!stack.isEmpty() && !p.getInventory().add(stack)) p.drop(stack, true);
    }

    private void fromMenu(ServerPlayer p, AbstractContainerMenu menu) {
        if (bag == WORN) {
            if (kind == Kind.DROP && x >= 0 && x < Place.values().length) drop(p, Worn.swap(p, Place.values()[x], ItemStack.EMPTY));
            return;
        }
        Slot slot = bag == SLOT && x >= 0 && x < menu.slots.size() ? menu.slots.get(x) : null;
        ItemStack in = slot == null ? bag(p, bag) : ItemStack.EMPTY;
        Grid grid = in.isEmpty() ? null : new Grid(in);
        Placed on = grid == null ? null : grid.at(x, y);
        if (slot == null && on == null || slot != null && !slot.mayPickup(p)) return;
        ItemStack stack = slot != null ? slot.getItem() : on.stack();
        if (stack.isEmpty()) return;
        if (kind == Kind.USE) {
            Treatment.start(p, stack, null);
            return;
        }
        Place place = kind == Kind.EQUIP ? Worn.placeOf(p, stack) : null;
        boolean plate = kind == Kind.EQUIP && stack.getItem() instanceof PlateItem && PlateItem.holder(Worn.get(p, Place.BODY));
        if (kind == Kind.EQUIP && place == null && !plate) return;
        if (kind == Kind.RIP && Rip.strips(stack) == 0) return;
        int count = kind == Kind.EQUIP || kind == Kind.RIP ? 1 : stack.getCount();
        ItemStack taken;
        if (slot != null) {
            taken = slot.remove(count);
            slot.onTake(p, taken);
        } else {
            taken = grid.take(on, count);
            grid.save(in);
        }
        if (kind == Kind.DROP) {
            drop(p, taken);
            return;
        }
        if (kind == Kind.RIP) {
            Rip.rip(p, taken);
            return;
        }
        ItemStack old = plate ? PlateItem.swap(Worn.get(p, Place.BODY), taken) : Worn.swap(p, place, taken);
        // the old piece goes where the new one came from, if it may lie there
        if (slot != null && !slot.hasItem() && slot.mayPlace(old)) slot.set(old);
        else if (grid != null && !old.isEmpty() && (plate || place.ordinal() != bag) && grid.fits(old, x, y, false)) {
            grid.put(old, x, y, false, 1);
            grid.save(in);
        } else giveBack(p, old);
    }

    private static void drop(ServerPlayer p, ItemStack stack) { if (!stack.isEmpty()) p.drop(stack, true); }

    private static void dropPack(ServerPlayer p) {
        ItemStack pack = Worn.get(p, Place.BACK);
        if (pack.isEmpty()) return;
        Worn.setRaw(p, Place.BACK, ItemStack.EMPTY);
        p.drop(pack, true);
    }
}

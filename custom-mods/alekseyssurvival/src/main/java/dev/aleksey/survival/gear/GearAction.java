package dev.aleksey.survival.gear;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.GridContents.Placed;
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
        DROP_PACK
    }

    /** Which bag: a worn place, or this for the one in the main hand. */
    public static final int IN_HAND = 100;

    public static final Type<GearAction> TYPE = new Type<>(AlekseysSurvival.id("gear"));
    public static final StreamCodec<ByteBuf, GearAction> CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(i -> Kind.values()[Math.floorMod(i, Kind.values().length)], Kind::ordinal), GearAction::kind,
            ByteBufCodecs.VAR_INT, GearAction::bag, ByteBufCodecs.VAR_INT, GearAction::x, ByteBufCodecs.VAR_INT, GearAction::y,
            ByteBufCodecs.BOOL, GearAction::turned, GearAction::new);

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static ItemStack bag(net.minecraft.world.entity.player.Player p, int bag) {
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

    private static void dropPack(ServerPlayer p) {
        ItemStack pack = Worn.get(p, Place.BACK);
        if (pack.isEmpty()) return;
        Worn.setRaw(p, Place.BACK, ItemStack.EMPTY);
        p.drop(pack, true);
    }
}

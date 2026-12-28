package dev.aleksey.survival.world;

import dev.aleksey.survival.AlekseysSurvival;
import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Worn;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The menu of a {@link Searched}: a chest menu with the pieces it wears as extra slots after the player's own. */
public final class SearchMenu extends ChestMenu {
    static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, AlekseysSurvival.MODID);
    public static final Supplier<MenuType<ChestMenu>> TYPE = MENUS.register("search", () -> IMenuTypeExtension.<ChestMenu>create(SearchMenu::new));

    /** Null on the client. */
    public final @Nullable Searched what;
    public final Container pieces;
    public final int shown;
    public final boolean trashable;
    private final DataSlot searching;

    SearchMenu(int id, Inventory inv, Searched what) {
        this(id, inv, what, what.loose(), what.pieces(), what.shown(), what.trashable(), new DataSlot() {
            @Override public int get() { return what.searching() ? 1 : 0; }
            @Override public void set(int value) {}
        });
    }

    private SearchMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, null, new SimpleContainer(buf.readVarInt() * 9), new SimpleContainer(Searched.PIECES), buf.readVarInt(), buf.readBoolean(), DataSlot.standalone());
    }

    private SearchMenu(int id, Inventory inv, @Nullable Searched what, Container loose, Container pieces, int shown, boolean trashable, DataSlot searching) {
        super(TYPE.get(), id, inv, loose, loose.getContainerSize() / 9);
        this.what = what;
        this.pieces = pieces;
        this.shown = shown;
        this.trashable = trashable;
        this.searching = addDataSlot(searching);
        for (int i = 0; i < Searched.PIECES; i++) addSlot(new Piece(inv.player, i));
    }

    public boolean searching() { return searching.get() != 0; }

    /** The first slot of the pieces, right after the player's own. */
    public int firstPiece() { return getRowCount() * 9 + 36; }

    private final class Piece extends Slot {
        private final Player player;

        private Piece(Player player, int i) {
            super(pieces, i, 0, 0);
            this.player = player;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            // the client asks too: only a body shows every place
            return what != null ? what.dresses() && fits(stack) : Integer.bitCount(shown) > 1 && fits(stack);
        }

        private boolean fits(ItemStack stack) { return getContainerSlot() != Searched.OTHER && Worn.fits(player, Place.values()[getContainerSlot()], stack); }

        @Override public int getMaxStackSize() { return 1; }
        @Override public boolean isActive() { return (shown >> getContainerSlot() & 1) != 0; }
    }

    @Override
    public boolean stillValid(Player p) { return what == null || what.reachable(p); }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (what != null) what.closed(p);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        int mine = getRowCount() * 9, end = firstPiece();
        boolean toMe = index < mine || index >= end;
        if (toMe ? !moveItemStackTo(stack, mine, end, true) : !moveItemStackTo(stack, 0, mine, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(p, stack);
        return before;
    }
}

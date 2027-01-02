package dev.aleksey.survival.world;

import dev.aleksey.survival.gear.Place;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;

/** Something lying in the world that opens in the looting screen: a body, a dropped bag, a pile. Lives on the server; {@link SearchMenu} shows it. */
public interface Searched {
    /** One slot per {@link Place}, and one for a piece that is worn nowhere (a work bag). */
    int PIECES = Place.values().length + 1, OTHER = PIECES - 1;

    /** What it wears, {@link #PIECES} slots; bags among them open beside it. */
    Container pieces();
    /** Everything else, rows of 9. */
    Container loose();
    /** Which slots of pieces() there are, one bit each. */
    default int shown() { return 0; }
    /** Whether you may put your own clothes on it. */
    default boolean dresses() { return false; }
    /** Whether the screen has a trash can. */
    default boolean trashable() { return false; }
    /** The trash can was confirmed. */
    default void trash() {}
    /** Things are still turning up. */
    default boolean searching() { return false; }
    boolean reachable(Player p);
    /** A player closed the screen. */
    default void closed(Player p) {}

    static void open(ServerPlayer p, Searched what, Component title) {
        p.openMenu(new SimpleMenuProvider((id, inv, player) -> new SearchMenu(id, inv, what), title), buf -> {
            buf.writeVarInt(what.loose().getContainerSize() / 9);
            buf.writeVarInt(what.shown());
            buf.writeBoolean(what.trashable());
        });
    }

    /** Whether anyone has it open. */
    static boolean watched(net.minecraft.world.level.Level level, Searched what) {
        for (Player p : level.players()) if (p.containerMenu instanceof SearchMenu m && m.what == what) return true;
        return false;
    }
}

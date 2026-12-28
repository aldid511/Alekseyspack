package dev.aleksey.survival;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What the horde mod tells this one. The defaults are what happens without it. */
public interface SurvivalHooks {
    /** Near your own light: the Home Block or a refractory within this many blocks. */
    default boolean nearLight(ServerPlayer p, int blocks) { return false; }

    /** A night nobody can sleep through, such as a horde night: staying up costs nothing extra. */
    default boolean noSleepTonight(ServerPlayer p) { return false; }

    /** H tier of a piece of armor, or -1 for ordinary armor. */
    default int armorTier(ItemStack stack) { return -1; }

    /** H tier of whatever hit you. */
    default int attackerTier(Entity attacker) { return 1; }

    /** A gun of any kind: it always counts as weight. */
    default boolean gun(ItemStack stack) { return false; }

    /** A gun too long for the main rows and for a bag's cells: hotbar or a rifle slot only. */
    default boolean longGun(ItemStack stack) { return false; }

    /** False for what must never vanish into a bag, such as a Home Block. */
    default boolean storable(ItemStack stack) { return true; }

    /** In a boss arena, where passing out knocks you down instead of carrying you away. */
    default boolean inArena(ServerPlayer p) { return false; }

    /** A free spot beside the nearest horde, gathering one if there is none; null = pass out where you stand. */
    default @Nullable Vec3 nearestHorde(ServerPlayer p, int within, int distance) { return null; }

    /** The player has just been put down at that spot: every zombie there is awake and knows. */
    default void wakeHorde(ServerPlayer p) {}

    /** Something to add to the last warning before you pass out, such as that dying would end the world. */
    default @Nullable Component collapseWarning(ServerPlayer p) { return null; }

    static SurvivalHooks get() { return Holder.hooks; }
    static void set(SurvivalHooks hooks) { Holder.hooks = hooks; }

    final class Holder {
        private static SurvivalHooks hooks = new SurvivalHooks() {};
        private Holder() {}
    }
}

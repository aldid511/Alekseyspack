package dev.aleksey.survival;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.phys.Vec3;

/** What the horde mod tells this one. The defaults are what happens without it. */
public interface SurvivalHooks {
    /** Near your own light: the Home Block or a refractory within this many blocks. */
    default boolean nearLight(ServerPlayer p, int blocks) { return false; }

    /** A night nobody can sleep through, such as a horde night: staying up costs nothing extra. */
    default boolean noSleepTonight(ServerPlayer p) { return false; }

    /** H tier of a piece of armor, or -1 for ordinary armor. */
    default int armorTier(ItemStack stack) { return -1; }

    /** H tier of whatever hit you; null = nobody, such as a blast. */
    default int attackerTier(@Nullable Entity attacker) { return 1; }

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

    /** What to remember about a dead mob until somebody searches its body; null = it carries nothing but its drops. */
    default @Nullable CompoundTag dead(LivingEntity mob) { return null; }

    /** What it wore and had on it, rolled when the first player opens the body. Clothes among it are worn, the first per place. */
    default List<ItemStack> searchDead(ServerLevel level, BlockPos at, CompoundTag about, @Nullable ServerPlayer who) { return List.of(); }

    /** Whether players put something into this box; false for loot nobody has found, which an explosion simply destroys. */
    default boolean playersBox(BaseContainerBlockEntity box) { return true; }

    static SurvivalHooks get() { return Holder.hooks; }
    static void set(SurvivalHooks hooks) { Holder.hooks = hooks; }

    final class Holder {
        private static SurvivalHooks hooks = new SurvivalHooks() {};
        private Holder() {}
    }
}

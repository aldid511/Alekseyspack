package dev.aleksey.survival.gear;

import dev.aleksey.survival.SurvivalConfig;
import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.body.BodyPart;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * What clothes and armor keep off the part under them. Layers work together up to a limit, and every tier the attacker is
 * ahead of a piece costs that piece a quarter of what it stops. Worn out it stops nothing.
 */
public final class Protection {
    private Protection() {}

    private interface Share { double left(Wear wear, int behind); }

    /** Share of the damage that comes through; shot = a bullet, something thrown or a blast. */
    public static float damage(Player p, BodyPart part, @Nullable Entity attacker, boolean shot) {
        return (float) Math.max(1 - SurvivalConfig.MOST_STOPPED.get(), left(p, part, attacker, (w, behind) -> 1 - (shot ? w.shot : w.melee) / 100.0 * worth(behind)));
    }

    /** Share of bleeds and infections that come through: twice as many per tier behind, until the quarter rule is kinder. */
    public static float wounds(Player p, BodyPart part, @Nullable Entity attacker) {
        return (float) left(p, part, attacker, (w, behind) -> Math.min(1 - w.wounds / 100.0 * worth(behind), (1 - w.wounds / 100.0) * (1 << behind)));
    }

    private static double worth(int behind) { return Math.max(0, 1 - behind * SurvivalConfig.TIER_BEHIND.get()); }

    private static double left(Player p, BodyPart part, @Nullable Entity attacker, Share share) {
        int tier = attacker == null ? 0 : SurvivalHooks.get().attackerTier(attacker);
        double left = 1;
        for (Place place : Place.values()) {
            ItemStack stack = Worn.get(p, place);
            if (!(stack.getItem() instanceof WearItem w)) continue;
            if (w.wear.covers.contains(part) && !WearItem.wornOut(stack)) left *= share.left(w.wear, behind(tier, w.wear));
            // a good plate still works in a torn carrier
            ItemStack plate = w.wear.holdsPlate ? PlateItem.in(stack) : ItemStack.EMPTY;
            if (plate.getItem() instanceof PlateItem in && in.wear.covers.contains(part) && !WearItem.wornOut(plate)) left *= share.left(in.wear, behind(tier, in.wear));
        }
        return left;
    }

    private static int behind(int tier, Wear wear) { return Math.clamp(tier - wear.tier, 0, 8); }

    /** One hit's worth of wear on everything over the part. */
    public static void wear(ServerPlayer p, BodyPart part) {
        for (Place place : Place.values()) {
            ItemStack stack = Worn.get(p, place);
            if (!(stack.getItem() instanceof WearItem w) || !w.wear.covers.contains(part)) continue;
            stack.hurtAndBreak(1, p.serverLevel(), p, item -> {});
            ItemStack plate = w.wear.holdsPlate ? PlateItem.in(stack) : ItemStack.EMPTY;
            if (plate.isEmpty() || WearItem.wornOut(plate)) continue;
            plate.hurtAndBreak(1, p.serverLevel(), p, item -> {});
            PlateItem.put(stack, plate);
            if (WearItem.wornOut(plate)) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.alekseyssurvival.plate_broken").withStyle(net.minecraft.ChatFormatting.RED), true);
        }
    }
}

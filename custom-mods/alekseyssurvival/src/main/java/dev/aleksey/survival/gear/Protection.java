package dev.aleksey.survival.gear;

import dev.aleksey.survival.SurvivalHooks;
import dev.aleksey.survival.body.BodyPart;
import java.util.List;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What clothes keep off the part under them. Little next to military armor, and half as much for every tier the attacker is ahead. */
public final class Protection {
    private Protection() {}

    private static List<Place> over(BodyPart part) {
        return switch (part) {
            case HEAD -> List.of(Place.HEAD);
            case CHEST -> List.of(Place.TOP, Place.BODY);
            case STOMACH -> List.of(Place.TOP);
            case LEFT_ARM, RIGHT_ARM -> List.of(Place.TOP, Place.GLOVES);
            case LEFT_LEG, RIGHT_LEG -> List.of(Place.PANTS, Place.SHOES);
        };
    }

    /** Share of the damage that comes through. */
    public static float damage(Player p, BodyPart part, @Nullable Entity attacker) { return left(p, part, attacker, w -> w.damage); }

    /** Share of bleeds and infections that come through. */
    public static float wounds(Player p, BodyPart part, @Nullable Entity attacker) { return left(p, part, attacker, w -> w.wounds); }

    private static float left(Player p, BodyPart part, @Nullable Entity attacker, ToIntFunction<Wear> percent) {
        int tier = attacker == null ? 0 : SurvivalHooks.get().attackerTier(attacker);
        float left = 1;
        for (Place place : over(part)) {
            ItemStack stack = Worn.get(p, place);
            if (!(stack.getItem() instanceof WearItem w) || WearItem.wornOut(stack)) continue;
            left *= 1 - percent.applyAsInt(w.wear) / 100f / (1 << Math.clamp(tier - w.wear.tier, 0, 8));
        }
        return left;
    }

    /** One hit's worth of wear on everything over the part. */
    public static void wear(ServerPlayer p, BodyPart part) {
        for (Place place : over(part)) {
            ItemStack stack = Worn.get(p, place);
            if (stack.getItem() instanceof WearItem) stack.hurtAndBreak(1, p.serverLevel(), p, item -> {});
        }
    }
}

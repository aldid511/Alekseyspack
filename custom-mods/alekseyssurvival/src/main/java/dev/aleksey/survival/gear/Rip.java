package dev.aleksey.survival.gear;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/** Tearing clothes up into cloth strips, from the item menu. How many: column strips of scripts/data/gear.csv. */
public final class Rip {
    private Rip() {}

    /** What this piece gives: one less when more than half worn, at least one; 0 = it does not rip. */
    public static int strips(ItemStack stack) {
        if (!(stack.getItem() instanceof WearItem w) || w.wear.strips <= 0) return 0;
        boolean worn = stack.isDamageableItem() && stack.getDamageValue() * 2 > stack.getMaxDamage();
        return Math.max(1, w.wear.strips - (worn ? 1 : 0));
    }

    /** The piece is already out of its slot. What was in its pockets or cells comes back first. */
    static void rip(ServerPlayer p, ItemStack piece) {
        int n = strips(piece);
        List<ItemStack> back = new ArrayList<>(Pockets.stream(piece).map(ItemStack::copy).toList());
        GridContents.of(piece).items().forEach(in -> back.add(in.stack().copy()));
        if (!PlateItem.in(piece).isEmpty()) back.add(PlateItem.in(piece).copy());
        back.add(new ItemStack(Gear.CLOTH_STRIP.get(), n));
        back.forEach(stack -> GearAction.giveBack(p, stack));
        p.level().playSound(null, p.blockPosition(), SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 0.7f, 0.7f);
    }
}

package dev.aleksey.survival.mixin;

import dev.aleksey.survival.inv.OpenSlots;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing goes into closed slots (OpenSlots). */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow @Final public Player player;
    @Shadow @Final public NonNullList<ItemStack> items;

    /** What you pick up, are given or get back from a screen goes to the first open free slot. */
    @Inject(method = "getFreeSlot", at = @At("RETURN"), cancellable = true)
    private void as$openSlot(CallbackInfoReturnable<Integer> cir) {
        int slot = cir.getReturnValueI();
        if (slot < 0 || !OpenSlots.closed(player, slot)) return;
        while (++slot < items.size()) {
            if (items.get(slot).isEmpty() && !OpenSlots.closed(player, slot)) {
                cir.setReturnValue(slot);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    /** Overrides Container's "anything goes"; item handlers of other mods ask this. */
    public boolean canPlaceItem(int slot, ItemStack stack) { return !OpenSlots.closed(player, slot); }
}

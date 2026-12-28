package dev.aleksey.survival.mixin;

import dev.aleksey.survival.inv.OpenSlots;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Closed slots take nothing and cannot be pointed at, in every screen that shows the player's own slots. */
@Mixin(Slot.class)
public class SlotMixin {
    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void as$allowed(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!OpenSlots.allows((Slot) (Object) this, stack)) cir.setReturnValue(false);
    }

    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true)
    private void as$closed(CallbackInfoReturnable<Boolean> cir) {
        if (OpenSlots.closed((Slot) (Object) this)) cir.setReturnValue(false);
    }
}

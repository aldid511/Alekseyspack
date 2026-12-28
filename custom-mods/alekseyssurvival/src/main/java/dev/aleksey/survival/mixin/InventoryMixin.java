package dev.aleksey.survival.mixin;

import dev.aleksey.survival.gear.Place;
import dev.aleksey.survival.gear.Pockets;
import dev.aleksey.survival.inv.OpenSlots;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Nothing goes into closed slots and no long gun into the main rows (OpenSlots); pants take the contents of their slots along (Pockets). */
@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Unique private static final int as$PANTS = 37;

    @Shadow @Final public Player player;
    @Shadow @Final public NonNullList<ItemStack> items;
    @Shadow @Final public NonNullList<ItemStack> armor;

    /** What is being added right now, as getFreeSlot does not say what for. */
    @Unique private ItemStack as$adding = ItemStack.EMPTY;

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("HEAD"))
    private void as$add(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) { as$adding = stack; }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"))
    private void as$added(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) { as$adding = ItemStack.EMPTY; }

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("HEAD"))
    private void as$putBack(ItemStack stack, boolean tell, CallbackInfo ci) { as$adding = stack; }

    @Inject(method = "placeItemBackInInventory(Lnet/minecraft/world/item/ItemStack;Z)V", at = @At("RETURN"))
    private void as$putBackDone(ItemStack stack, boolean tell, CallbackInfo ci) { as$adding = ItemStack.EMPTY; }

    /** What you pick up, are given or get back from a screen goes to the first free slot that may hold it. */
    @Inject(method = "getFreeSlot", at = @At("RETURN"), cancellable = true)
    private void as$openSlot(CallbackInfoReturnable<Integer> cir) {
        int slot = cir.getReturnValueI();
        if (slot < 0 || OpenSlots.allows(player, slot, as$adding)) return;
        while (++slot < items.size()) {
            if (items.get(slot).isEmpty() && OpenSlots.allows(player, slot, as$adding)) {
                cir.setReturnValue(slot);
                return;
            }
        }
        cir.setReturnValue(-1);
    }

    /** Overrides Container's "anything goes"; item handlers of other mods ask this. */
    public boolean canPlaceItem(int slot, ItemStack stack) { return OpenSlots.allows(player, slot, stack); }

    @Inject(method = "removeItem(II)Lnet/minecraft/world/item/ItemStack;", at = @At("HEAD"))
    private void as$takeOff(int slot, int count, CallbackInfoReturnable<ItemStack> cir) {
        if (slot == as$PANTS && count > 0) Pockets.pack(player, Place.PANTS, armor.get(1));
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"))
    private void as$takeOffQuietly(int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (slot == as$PANTS) Pockets.pack(player, Place.PANTS, armor.get(1));
    }

    @Inject(method = "setItem", at = @At("HEAD"))
    private void as$change(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot == as$PANTS && armor.get(1) != stack) Pockets.pack(player, Place.PANTS, armor.get(1));
    }

    @Inject(method = "setItem", at = @At("TAIL"))
    private void as$putOn(int slot, ItemStack stack, CallbackInfo ci) {
        if (slot == as$PANTS) Pockets.unpack(player, Place.PANTS, stack);
    }
}

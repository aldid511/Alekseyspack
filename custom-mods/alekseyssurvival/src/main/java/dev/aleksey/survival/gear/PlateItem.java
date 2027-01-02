package dev.aleksey.survival.gear;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;

/** An armor plate. It works inside a carrier: right-click puts it into the one you wear, in exchange for the plate in there. */
public class PlateItem extends Item {
    public final Wear wear;

    public PlateItem(Wear wear, Properties props) {
        super(props);
        this.wear = wear;
    }

    /** The plate in this carrier, a copy. */
    public static ItemStack in(ItemStack carrier) { return carrier.getOrDefault(Gear.PLATE.get(), ItemContainerContents.EMPTY).copyOne(); }

    /** Whether there is a pocket for a plate. */
    public static boolean holder(ItemStack stack) { return stack.getItem() instanceof WearItem w && w.wear.holdsPlate; }

    public static void put(ItemStack carrier, ItemStack plate) {
        if (plate.isEmpty()) carrier.remove(Gear.PLATE.get());
        else carrier.set(Gear.PLATE.get(), ItemContainerContents.fromItems(List.of(plate)));
    }

    public static ItemStack swap(ItemStack carrier, ItemStack plate) {
        ItemStack old = in(carrier);
        put(carrier, plate);
        return old;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand), carrier = Worn.get(player, Place.BODY);
        if (!holder(carrier)) {
            if (level.isClientSide) player.displayClientMessage(Component.translatable("message.alekseyssurvival.no_carrier"), true);
            return InteractionResultHolder.fail(held);
        }
        if (level.isClientSide) return InteractionResultHolder.success(held);
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(), player.getSoundSource(), 0.8f, 1f);
        return InteractionResultHolder.success(swap(carrier, held.copy()));
    }

    @Override
    public <T extends net.minecraft.world.entity.LivingEntity> int damageItem(ItemStack stack, int amount, @Nullable T entity, java.util.function.Consumer<Item> onBroken) {
        return WearItem.keepWhole(stack, amount);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("tooltip.alekseyssurvival.wear.goes_in_carrier").withStyle(ChatFormatting.GRAY));
        WearItem.about(stack, wear, tip, "broken");
    }
}
